#!/usr/bin/env python3
"""Smoke-test the template initializer on disposable copies. No device or Gradle needed."""
from pathlib import Path
import shutil
import subprocess
import tempfile
import xml.etree.ElementTree as ET

ROOT = Path(__file__).resolve().parent.parent
IGNORE = shutil.ignore_patterns('.git', '.gradle', '.kotlin', 'build', 'dist', 'local.properties', '__pycache__')

def run(root, *args):
    return subprocess.run(args, cwd=root, text=True, capture_output=True)

def main():
    if not (ROOT / 'app/src/main/java/dev/kompakt/template').is_dir():
        print('Initialized app: template initialization checks skipped.')
        return
    with tempfile.TemporaryDirectory(prefix='kompakt-init-') as folder:
        for index, name in enumerate(['Calm Notes', 'Notes & <Ideas>', 'My "Notes" and Jo\'s']):
            root = Path(folder) / str(index)
            shutil.copytree(ROOT, root, ignore=IGNORE)
            result = run(root, 'bash', 'scripts/init-app.sh', name, 'dev.example.calmnotes', 'calm-notes')
            assert result.returncode == 0, result.stdout + result.stderr
            for source in ('main', 'test'):
                assert (root / f'app/src/{source}/java/dev/example/calmnotes').is_dir(), source
                assert not (root / f'app/src/{source}/java/dev/kompakt/template').exists()
            xml = ET.parse(root / 'app/src/main/res/values/strings.xml')
            app_name = xml.find("string[@name='app_name']").text
            assert app_name.replace('\\"', '"').replace("\\'", "'") == name, app_name
            check = run(root, 'python3', 'scripts/i18n_check.py', '--quiet')
            assert check.returncode == 0, check.stdout + check.stderr
            assert run(root, 'bash', 'scripts/init-app.sh', name, 'dev.example.again').returncode != 0
            assert 'APP_SLUG="calm-notes"' in (root / 'scripts/env.sh').read_text()
            for doc in ('README.md', 'AGENTS.md'):
                assert 'template:start' not in (root / doc).read_text(), doc
            for source in (root / 'app/src').rglob('*.kt'):
                assert 'dev.dkarski.upstream' not in source.read_text(), source
            # Scripts and workflows (UI tests, APK verification, artifact names) follow the new identity.
            for tool in [*(root / 'scripts').glob('*.py'), *(root / '.github').rglob('*.yml')]:
                text = tool.read_text()
                assert 'dev.dkarski.upstream' not in text and 'upstream-test' not in text, tool
            assert 'APP = "dev.example.calmnotes.test"' in (root / 'scripts/uitest.py').read_text()
            # Releases: changelog package, APK names and package checked by the signing job; the template-only guard stays.
            assert '"package-name": "calm-notes"' in (root / 'release-please-config.json').read_text()
            release = (root / '.github/workflows/release.yml').read_text()
            assert 'calm-notes-$VERSION.apk' in release and "name='dev.example.calmnotes'" in release, 'release.yml'
            assert "'/kompakt-app-template'" in release and 'upstream-$' not in release, 'release.yml'
            assert 'archivesName = "calm-notes-' in (root / 'app/build.gradle.kts').read_text()
            assert f'{name} version' in (root / '.github/ISSUE_TEMPLATE/bug_report.md').read_text()
        bad = Path(folder) / 'bad'
        shutil.copytree(ROOT, bad, ignore=IGNORE)
        assert run(bad, 'bash', 'scripts/init-app.sh', 'Notes', 'Bad package').returncode != 0
        assert run(bad, 'bash', 'scripts/init-app.sh', ' ', 'dev.example.notes').returncode != 0
        assert run(bad, 'bash', 'scripts/init-app.sh', 'Notes', 'dev.dkarski.upstream').returncode != 0
        assert run(bad, 'bash', 'scripts/init-app.sh', 'Notes', 'dev.example.notes', '../bad').returncode != 0
    print('Initialization checks passed (3 names, main/test packages, scripts, workflows and release names, i18n, repeat run, invalid identity).')

if __name__ == '__main__':
    main()
