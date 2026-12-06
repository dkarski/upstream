#!/usr/bin/env python3
"""Checks that the illustration family and launcher icon in this app are byte-identical to the artifacts accepted for this app.

    python3 scripts/provenance_check.py [path/to/assets.sha256]

Default manifest: docs/assets.sha256. Exit 1 on any difference, missing or extra file.
Passing this check proves provenance only (the same files as the accepted ones), not that the screen looks right: look at a screenshot.
"""
import hashlib
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MANIFEST = Path(sys.argv[1]) if len(sys.argv) > 1 else ROOT / "docs/assets.sha256"
FAMILY = ROOT / "app/src/main/assets/chapter-family"
ICON = ROOT / "app/src/main/res/drawable/ic_launcher_foreground.xml"


def sha(p):
    return hashlib.sha256(p.read_bytes()).hexdigest()


def main():
    if not MANIFEST.exists():
        print(f"FAIL: manifest not found: {MANIFEST}")
        return 1
    expected = {}
    for line in MANIFEST.read_text().splitlines():
        if line.strip() and not line.startswith("#"):
            digest, name = line.split("  ", 1)
            expected[name] = digest
    actual = {str(p.relative_to(FAMILY)): sha(p) for p in sorted(FAMILY.rglob("*")) if p.is_file()}
    actual["ICON:ic_launcher_foreground.xml"] = sha(ICON)
    errors = [f"differs: {n}" for n in expected if n in actual and actual[n] != expected[n]]
    errors += [f"missing in the app: {n}" for n in expected if n not in actual]
    errors += [f"not in the accepted set: {n}" for n in actual if n not in expected]
    for e in errors:
        print("FAIL", e)
    print(f"{'FAIL' if errors else 'OK'}: {len(actual)} files checked against {MANIFEST.name}")
    return 1 if errors else 0


sys.exit(main())
