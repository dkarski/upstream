#!/usr/bin/env python3
"""Short UI checks on the device, only in the separate .test app (build assembleDebug -PtestInstall, then install on one serial; docs/DEVICE.md).

    python3 scripts/uitest.py smoke        # first launch > game > menu > settings/language/about pages/licence document and back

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
from kompakt_device import Device

_device = Device()

ROOT = Path(__file__).resolve().parent.parent
import os
APP = os.environ.get("UPSTREAM_APP", "dev.dkarski.upstream.test")  # never .debug: that one may hold the developer's own data; UPSTREAM_APP=dev.dkarski.upstream.b1|b2 tests the compared layouts
ACTIVITY = "dev.dkarski.upstream.MainActivity"
SHOTS = ROOT / "screenshots/uitest"


STATS = {"adb": 0, "dumps": 0, "adb_s": 0.0, "dump_s": 0.0, "sleep_s": 0.0}
_tree = None  # cached nodes of the last dump; any adb call that can change the screen drops it


def _run(args, raw=False):
    t = time.time()
    out = _device.run(*args, raw=True)
    STATS["adb"] += 1; STATS["adb_s"] += time.time() - t
    return out if raw else out.decode(errors="replace")


def adb(*args, raw=False):
    """Any call through here may change the screen, so the cached tree is dropped (nodes() reads through _run)."""
    global _tree
    if not (args[:2] == ("exec-out", "screencap") or args[:3] == ("shell", "pm", "path") or args[:1] == ("devices",)):
        _tree = None
    return _run(args, raw)


def pause(seconds):
    STATS["sleep_s"] += seconds; time.sleep(seconds)


def stats():
    return (f"UI adb calls (readiness checks excluded) {STATS['adb']}, UI dumps {STATS['dumps']} ({STATS['dump_s']:.0f} s), other adb {STATS['adb_s'] - STATS['dump_s']:.0f} s, "
            f"sleeps {STATS['sleep_s']:.0f} s")


def wake():
    _device.ready()


def start():
    adb("shell", "am", "start", "-W", "-n", f"{APP}/{ACTIVITY}"); pause(0.3)


def kill():
    adb("shell", "am", "force-stop", APP)


def nodes(fresh=False):
    """The UI tree. One `uiautomator dump` costs ~2.6 s on the Kompakt whatever the method, so it is the unit of cost:
    the tree is cached until something that can change the screen is sent, and a flow asserts several things per dump."""
    _device.ready(package=APP)
    global _tree
    if _tree is not None and not fresh:
        return _tree
    xml = ""
    for _ in range(4):
        t = time.time()
        xml = _run(["exec-out", "uiautomator", "dump", "/dev/tty"])
        STATS["dumps"] += 1; STATS["dump_s"] += time.time() - t
        if "Swipe Up" in xml:
            wake()
        elif "<node" in xml:
            break
    result = []
    for node in re.findall(r"<node [^>]*>", xml):
        get = lambda key: (re.search(rf' {key}="([^"]*)"', node) or ["", ""])[1]
        result.append(dict(t=get("text"), d=get("content-desc"), c=get("checked"), e=get("enabled"), cls=get("class"), pkg=get("package"),
                           b=list(map(int, re.findall(r"\d+", get("bounds"))))))
    _tree = result
    return result


def find(text):
    prefix = text[:-1] if text.endswith("*") else None
    for n in nodes():
        if text in (n["t"], n["d"]) or prefix and (n["t"].startswith(prefix) or n["d"].startswith(prefix)):
            return n


def _center(text):
    n = find(text)
    if not n:  # the cached tree may be older than the screen: look once more on a fresh dump
        nodes(fresh=True); n = find(text)
    assert n, ("not found", text, [x["t"] or x["d"] for x in nodes() if x["t"] or x["d"]])
    x1, y1, x2, y2 = n["b"]
    return str((x1 + x2) // 2), str((y1 + y2) // 2)


def tap(text):
    adb("shell", "input", "tap", *_center(text)); pause(0.3)


def hold(text):
    x, y = _center(text)
    adb("shell", "input", "swipe", x, y, x, y, "900"); pause(0.5)


def scroll_to(text, swipes=6):
    """Swipe the list up until [text] is on the screen (MMD lists jump a page per swipe)."""
    for _ in range(swipes):
        if find(text):
            return True
        adb("shell", "input", "swipe", "240", "650", "240", "250", "300"); pause(0.5)
    return bool(find(text))


def back():
    adb("shell", "input", "keyevent", "4"); pause(0.3)


def typ(text):
    adb("shell", "input", "text", text.replace(" ", "%s")); pause(0.3)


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
    _device.ready(package=APP, screenshot=path.with_suffix(".png"))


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


FIXTURES = ROOT / "scripts/fixtures"


def reset(language=None, vibration=None, intro_seen=False, fixture=None, control=None):
    """Clears the .test app, writes its settings (data/SettingsStore.kt) and, with [fixture], a saved-game state.

    Fixtures (scripts/fixtures/<name>/) are written by the real PuzzleStore in E2eFixturesTest, never by this script.
    One adb shell call does the clearing and the copying; the files are pushed first."""
    entries = []
    if control is not None:
        assert control in ("Tap", "Drag", "DragAndTap")
        entries.append(f'    <string name="control">{control}</string>')
    if language is not None:
        entries.append(f'    <string name="language">{language}</string>')
    if vibration is not None:
        entries.append(f'    <boolean name="vibration" value="{str(vibration).lower()}" />')
    if intro_seen:
        entries.append('    <boolean name="intro_seen" value="true" />')
    steps = [f"pm clear {APP}", "chmod -R a+rX /data/local/tmp/up_prefs /data/local/tmp/up_fx 2>/dev/null"]
    if entries or fixture:
        steps.append(f"run-as {APP} sh -c 'mkdir -p shared_prefs files/puzzles'")
    with tempfile.TemporaryDirectory() as tmp:
        if entries:
            prefs = Path(tmp) / "settings.xml"
            prefs.write_text("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n" + "\n".join(entries) + "\n</map>\n")
            adb("push", str(prefs), "/data/local/tmp/up_prefs")
            steps.append(f"run-as {APP} sh -c 'cat /data/local/tmp/up_prefs > shared_prefs/settings.xml'")
        if fixture:
            adb("shell", "rm", "-rf", "/data/local/tmp/up_fx"); adb("push", str(FIXTURES / fixture), "/data/local/tmp/up_fx")
            steps.append(f"run-as {APP} sh -c 'cp /data/local/tmp/up_fx/* files/puzzles/'")
        steps.append("rm -rf /data/local/tmp/up_prefs /data/local/tmp/up_fx")
        adb("shell", "; ".join(steps))


def smoke():
    """The shared shell in English: Settings from the top bar, every shared screen opens, and Back returns to the right place."""
    if "package:" not in adb("shell", "pm", "path", APP):
        sys.exit(f"{APP} is not installed: ./gradlew :app:installDebug -PtestInstall")
    wake(); reset(language="en", intro_seen=True); start()
    ok(find("Undo") and find("Settings"), "the game opens with Settings in the top bar"); shot("game")
    tap("Settings"); ok(find("Vibration") and find("About"), "settings"); shot("settings")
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
    back(); back(); ok(find("Undo"), "back to the game (about > settings > game)")
    back(); pause(1)
    # Checked on the resumed activity: another build of the app (e.g. .debug) may sit under this one and show "Undo" itself.
    ok(APP not in adb("shell", "dumpsys", "activity", "activities").split("mResumedActivity", 1)[-1].split("\n", 1)[0],
       "system Back from the game leaves the app (nothing to lose: every move is stored)")
    kill()
    print(f"{sum(RESULTS)}/{len(RESULTS)} passed; {stats()}; screenshots in {SHOTS.relative_to(ROOT)}")
    sys.exit(0 if all(RESULTS) else 1)


if __name__ == "__main__":
    if sys.argv[1:] != ["smoke"]:
        sys.exit(__doc__)
    smoke()
