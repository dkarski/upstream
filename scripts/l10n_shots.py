#!/usr/bin/env python3
"""Screenshots of the shared screens in chosen languages, for a layout review of translations.

    python3 scripts/l10n_shots.py --plan de ar            # resources only, no device
    python3 scripts/l10n_shots.py --serial SERIAL --reset-test-data en pl ky ml

--plan validates the languages and navigation texts without ADB. Capture is opt-in, uses only the separate .test app
and resets its data (scripts/uitest.py); it never changes the phone language or the .debug app. It supplements, not
replaces, a linguistic review and a check on the Kompakt itself. Add your app's routes to ROUTES.
"""
import argparse
import json
import os
import re
import subprocess
import xml.etree.ElementTree as ET
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
APP = 'dev.dkarski.upstream.test'
# Screen name -> string keys of what to tap from Home (text or content description).
ROUTES = {
    'home': [],
    'settings': ['settings_title'],
    'language': ['settings_title', 'settings_language'],
    'about': ['settings_title', 'settings_about'],
    'privacy': ['settings_title', 'settings_about', 'about_privacy'],
    'terms': ['settings_title', 'settings_about', 'about_terms'],
    'licenses': ['settings_title', 'settings_about', 'about_licenses'],
}


def folder(tag):
    return {'en': 'values', 'he': 'values-iw', 'id': 'values-in', 'fil': 'values-b+fil',
            'zh-Hans': 'values-b+zh+Hans', 'zh-Hant': 'values-b+zh+Hant'}.get(tag, 'values-' + tag)


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('languages', nargs='*', default=['en'])
    parser.add_argument('--plan', action='store_true')
    parser.add_argument('--serial', help='Explicit test device serial (adb devices)')
    parser.add_argument('--out', type=Path, default=ROOT / 'screenshots/l10n')
    parser.add_argument('--reset-test-data', action='store_true')
    args = parser.parse_args()
    lang_file = next((ROOT / 'app/src/main/java').rglob('AppLanguage.kt'))
    available = set(re.findall(r'AppLanguage\("([^"]+)"', lang_file.read_text(encoding='utf-8')))
    texts = {}
    for lang in args.languages:
        if lang not in available:
            parser.error(f'{lang}: not in data/AppLanguage.kt')
        path = ROOT / 'app/src/main/res' / folder(lang) / 'strings.xml'
        texts[lang] = {s.get('name'): ''.join(s.itertext()).replace("\\'", "'").replace('\\"', '"') for s in ET.parse(path).getroot().iter('string')}
        missing = {key for route in ROUTES.values() for key in route} - texts[lang].keys()
        if missing:
            parser.error(f'{lang}: missing navigation keys {sorted(missing)}')
    if args.plan:
        print(json.dumps({'package': APP, 'languages': args.languages, 'routes': ROUTES, 'adbAccess': False}, indent=2))
        return
    if not args.serial or not args.reset_test_data:
        parser.error('Capture requires --serial and --reset-test-data; only the .test app and its data are used')
    os.environ['ANDROID_SERIAL'] = args.serial
    import uitest as ui
    assert ui.APP == APP
    subprocess.run(['adb', '-s', args.serial, 'get-state'], check=True, capture_output=True)
    manifest = []
    for lang in args.languages:
        for name, route in ROUTES.items():
            ui.reset(language=lang)
            ui.wake(); ui.start()
            for key in route:
                ui.tap(texts[lang][key])
            output = args.out / lang / name
            output.parent.mkdir(parents=True, exist_ok=True)
            ui.shot(str(output))
            output.with_suffix('.json').write_text(json.dumps(ui.nodes(), ensure_ascii=False, indent=2) + '\n')
            manifest.append({'language': lang, 'screen': name, 'png': str(output.with_suffix('.png'))})
    (args.out / 'manifest.json').write_text(json.dumps(manifest, indent=2) + '\n')
    ui.kill()


if __name__ == '__main__':
    main()
