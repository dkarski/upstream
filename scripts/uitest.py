#!/usr/bin/env python3
"""Short UI checks on the device, only in the separate .test app (./gradlew :app:installDebug -PtestInstall).

    python3 scripts/uitest.py smoke        # Home > Settings > Language/About pages/licence document and back

As a library for your own checks:

    import sys; sys.path.insert(0, "scripts"); from uitest import *
    wake(); reset(language="pl"); start(); tap("Ustawienia"); ok(find("Wibracje"), "settings"); shot("settings")

Elements are found by text or content description; "Open source*" = starts with. Screenshots go to screenshots/uitest/.
Add a reset of your app's own data (database, files) next to reset(). Remove the app at the end: adb uninstall <APP>
"""
import re
import subprocess
import sys
import tempfile
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
APP = "dev.dkarski.upstream.test"  # never .debug: that one may hold the developer's own data
ACTIVITY = "dev.dkarski.upstream.MainActivity"
SHOTS = ROOT / "screenshots/uitest"


def adb(*args, raw=False):
    out = subprocess.run(["adb", *args], capture_output=True).stdout
    return out if raw else out.decode(errors="replace")


def wake():
    adb("shell", "input", "keyevent", "KEYCODE_WAKEUP"); time.sleep(1)
    adb("shell", "wm", "dismiss-keyguard"); time.sleep(2)


def start():
    adb("shell", "am", "start", "-W", "-n", f"{APP}/{ACTIVITY}"); time.sleep(2)


def kill():
    adb("shell", "am", "force-stop", APP)


def nodes():
    xml = ""
    for _ in range(4):
        adb("shell", "rm", "-f", "/sdcard/u.xml"); adb("shell", "uiautomator", "dump", "/sdcard/u.xml")
        xml = adb("shell", "cat", "/sdcard/u.xml")
        if "Swipe Up" in xml:
            wake()
        elif "<node" in xml:
            break
    result = []
    for node in re.findall(r"<node [^>]*>", xml):
        get = lambda key: (re.search(rf' {key}="([^"]*)"', node) or ["", ""])[1]
        result.append(dict(t=get("text"), d=get("content-desc"), c=get("checked"), e=get("enabled"), cls=get("class"), pkg=get("package"),
                           b=list(map(int, re.findall(r"\d+", get("bounds"))))))
    return result


def find(text):
    prefix = text[:-1] if text.endswith("*") else None
    for n in nodes():
        if text in (n["t"], n["d"]) or prefix and (n["t"].startswith(prefix) or n["d"].startswith(prefix)):
            return n


def _center(text):
    n = find(text)
    assert n, ("not found", text, [x["t"] or x["d"] for x in nodes() if x["t"] or x["d"]])
    x1, y1, x2, y2 = n["b"]
    adb("shell", "input", "keyevent", "KEYCODE_WAKEUP")
    return str((x1 + x2) // 2), str((y1 + y2) // 2)


def tap(text):
    adb("shell", "input", "tap", *_center(text)); time.sleep(0.9)


def hold(text):
    x, y = _center(text)
    adb("shell", "input", "swipe", x, y, x, y, "900"); time.sleep(1)


def scroll_to(text, swipes=6):
    """Swipe the list up until [text] is on the screen (MMD lists jump a page per swipe)."""
    for _ in range(swipes):
        if find(text):
            return True
        adb("shell", "input", "swipe", "240", "650", "240", "250", "300"); time.sleep(1.2)
    return bool(find(text))


def back():
    adb("shell", "input", "keyevent", "4"); time.sleep(0.9)


def typ(text):
    adb("shell", "input", "text", text.replace(" ", "%s")); time.sleep(0.9)


def title():
    return [n["t"] for n in nodes() if n["t"] and n["b"][1] < 150 and n["pkg"] == APP]


def keyboard():
    return "mInputShown=true" in adb("shell", "dumpsys", "input_method")


RESULTS = []


def ok(condition, message):
    RESULTS.append(bool(condition))
    print("PASS" if condition else "FAIL", message)


def shot(name):
    path = Path(name) if "/" in name else SHOTS / name
    path.parent.mkdir(parents=True, exist_ok=True)
    path.with_suffix(".png").write_bytes(adb("exec-out", "screencap", "-p", raw=True))


def sheet(out, *names, columns=5):
    from PIL import Image
    image = Image.new("L", (columns * 330, -(-len(names) // columns) * 550), 128)
    for i, name in enumerate(names):
        image.paste(Image.open(SHOTS / (name + ".png")).convert("L").resize((324, 540)), (i % columns * 330, i // columns * 550))
    image.save(out)


def _put(local, remote):
    adb("push", str(local), "/data/local/tmp/x"); adb("shell", "chmod", "644", "/data/local/tmp/x")
    adb("shell", f"run-as {APP} sh -c 'mkdir -p shared_prefs; cat /data/local/tmp/x > {remote}'")
    adb("shell", "rm", "/data/local/tmp/x")


def reset(language=None, vibration=None):
    """Clears the .test app and writes its settings (data/SettingsStore.kt): language tag, vibration."""
    adb("shell", "pm", "clear", APP)
    entries = []
    if language is not None:
        entries.append(f'    <string name="language">{language}</string>')
    if vibration is not None:
        entries.append(f'    <boolean name="vibration" value="{str(vibration).lower()}" />')
    if entries:
        with tempfile.TemporaryDirectory() as tmp:
            prefs = Path(tmp) / "settings.xml"
            prefs.write_text("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n" + "\n".join(entries) + "\n</map>\n")
            _put(prefs, "shared_prefs/settings.xml")


def smoke():
    """The shared shell in English: every screen opens, and the arrow and system Back return to the right place."""
    if "package:" not in adb("shell", "pm", "path", APP):
        sys.exit(f"{APP} is not installed: ./gradlew :app:installDebug -PtestInstall")
    wake(); reset(language="en"); start()
    ok(find("Settings"), "home shows the Settings action"); shot("home")
    tap("Settings"); ok(find("Vibration"), "settings"); shot("settings")
    tap("Language"); ok(find("System default"), "language"); shot("language")
    back(); ok(find("Vibration"), "system Back from language returns to settings")
    tap("About"); ok(find("Privacy"), "about"); shot("about")
    for page, name in (("Privacy", "privacy"), ("Terms of use", "terms"), ("Open source licenses", "licenses")):
        tap(page); ok(page in title(), f"{name} page"); shot(name)
        if name != "licenses":
            back(); ok(find("Privacy"), f"system Back from {name} returns to about")
    ok(scroll_to("License text: Runtime libraries"), "licenses list the runtime libraries")
    tap("License text: Runtime libraries"); ok("Runtime libraries" in title(), "licence document"); shot("license-document")
    back(); ok("Open source licenses" in title(), "system Back closes the document")
    tap("Back"); ok(find("Privacy"), "the arrow returns from licenses to about")
    back(); back(); ok(find("Settings") and not find("Vibration"), "back to home")
    kill()
    print(f"{sum(RESULTS)}/{len(RESULTS)} passed; screenshots in {SHOTS.relative_to(ROOT)}")
    sys.exit(0 if all(RESULTS) else 1)


if __name__ == "__main__":
    if sys.argv[1:] != ["smoke"]:
        sys.exit(__doc__)
    smoke()
