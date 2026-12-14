#!/usr/bin/env python3
"""Smoke E2E of Upstream on the device (the .test app: ./gradlew :app:installDebug -PtestInstall).

    python3 scripts/ux_smoke.py [first-launch gesture catalog recovery restart navigation exit language]

Short flows. They check only what the JVM tests cannot: that the layers are wired together on the real screen
(the node labels the UI exposes, a real drag gesture, the saved game surviving a killed process, system Back).
The rules themselves (undo, restart, solved marks, paging, order, persistence formats) are in the JVM tests. One `uiautomator dump` costs ~2.6 s, so a flow gets a screen once and asserts
everything on it; states come from fixtures written by the real PuzzleStore (scripts/fixtures), not from playing.
Function only: legibility, discoverability and ergonomics need a person with the Kompakt.
"""
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from uitest import *  # noqa: F401,F403,E402
import uitest  # noqa: E402
from ux_scenarios import parse, solve  # noqa: E402

# FrameStyle.Fine margins (ui/game/UpstreamPainter.kt): the board node is (6 + L + R) cells wide and
# (6 + T + B) high; the grid starts L cells from its left and T cells from its top.
MARGIN_L, MARGIN_T, MARGIN_R = 0.3, 0.38, 0.54


def node(text):
    return find(text)


def tap_node(n):
    x1, y1, x2, y2 = n["b"]
    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2)); pause(0.3)


def header(place, number):
    return find(f"{place}, puzzle {number}*")


def enabled(text):
    n = find(text)
    return bool(n) and n["e"] == "true"


def is_solved():
    """B1 says it in the subtitle (exposed through the title's description), B2 in the space under the board."""
    n = find("Gdańsk Bay, puzzle*")
    return bool(find("Solved.")) or bool(n and "Solved." in n["d"])


def start_with(fixture, control=None):
    wake(); reset(language="en", intro_seen=True, fixture=fixture, control=control); start()


def saved_board(fixture, puzzle_id):
    """The board code last saved in the fixture (what the app shows when it opens)."""
    text = (FIXTURES / fixture / f"puzzle-{puzzle_id}.txt").read_text()
    return [l for l in text.splitlines() if l.startswith("history")][0].split()[-1].split(",")[-1]


def drag_on_board(code, piece, delta):
    """A real finger gesture; the geometry comes from the board node's own bounds, not from fixed pixels."""
    b = node("Puzzle board")
    assert b, "no board node"
    x1, y1, x2, y2 = b["b"]
    cell = (x2 - x1) / (6 + MARGIN_L + MARGIN_R)
    r, col, n, h = parse(code)[piece]
    cx = x1 + (MARGIN_L + col + (n / 2 if h else .5)) * cell
    cy = y1 + (MARGIN_T + r + (.5 if h else n / 2)) * cell
    ex, ey = (cx + delta * cell, cy) if h else (cx, cy + delta * cell)
    adb("shell", "input", "swipe", str(int(cx)), str(int(cy)), str(int(ex)), str(int(ey)), "250"); pause(0.3)


# ----------------------------------------------------------------------------------------------------- flows

def first_launch():  # UX-01: the illustrated tutorial, skippable, shown once
    wake(); reset(language="en"); start()
    ok(find("Step 1 of 7*") and find("Skip") and find("How to play"), "UX-01 first launch shows the tutorial, step 1, with Skip")
    for n in (2, 3, 4, 5, 6, 7):
        tap_node(node("Next")); ok(find(f"Step {n} of 7*"), f"UX-01 step {n}")
    ok(find("Play") and enabled("Back"), "UX-01 the last step ends with Play")
    ok(find("The place name and icon above the board open all the puzzles.") and find("Gdańsk Bay*"), "the last step shows the header and says what it opens"); shot("tutorial-header")
    tap_node(node("Play"))
    ok(header("Gdańsk Bay", 1) and find("Undo") and not enabled("Undo"), "UX-01 then straight to the first puzzle, nothing to undo")
    kill(); start()
    ok(header("Gdańsk Bay", 1) and not find("Step 1 of 7*"), "UX-01 the tutorial is not shown again")
    wake(); reset(language="en"); start(); tap_node(node("Skip"))
    ok(header("Gdańsk Bay", 1), "Skip leaves the tutorial for the first puzzle")


def gesture():  # UX-03/11/12/13 wiring: a real drag, the solved screen, the next puzzle, the catalog marks
    start_with("one-move-left", control="DragAndTap")
    ok(header("Gdańsk Bay", 1) and enabled("Undo"), "saved attempt shown on start (history kept: Undo active)")
    code = saved_board("one-move-left", 0)
    piece, delta = solve(code)[0]
    drag_on_board(code, piece, delta)
    ok(is_solved() and find("Next puzzle"), "UX-11 a real drag finishes the puzzle: calm message and the next puzzle")
    ok(not find("Level*") and not find("Score*"), "UX-11 no score, counter or reward")
    tap_node(node("Next puzzle"))
    ok(header("Gdańsk Bay", 2) and not enabled("Undo"), "UX-13 the next puzzle opens, from its starting layout")
    kill(); start()
    ok(header("Gdańsk Bay", 2), "UX-02 after the process was killed the same puzzle is open")
    tap_node(find("Gdańsk Bay, puzzle 2*"))
    one, two = find("Puzzle 1*"), find("Puzzle 2*")
    ok(one and "solved before" in one["d"] and two and "open now" in two["d"], "UX-15 the catalog marks the solved and the open puzzle")


def exit_target():  # experiment: leaving is the last move; tap control (select the fish, tap the exit target)
    start_with("one-move-left")
    b = node("Puzzle board"); x1, y1, x2, y2 = b["b"]
    cell = (x2 - x1) / (6 + MARGIN_L + MARGIN_R)
    cy = int(y1 + (MARGIN_T + 2.5) * cell)
    adb("shell", "input", "tap", str(int(x1 + (MARGIN_L + 1) * cell)), str(cy)); pause(0.4)
    ok(not is_solved(), "selecting the fish does not finish the puzzle")
    adb("shell", "input", "tap", str(int(x1 + (MARGIN_L + 6) * cell + 24)), str(cy)); pause(0.5)
    ok(is_solved(), "tapping the exit target finishes the puzzle")
    ok(find("Next puzzle") and not find("Undo"), "a solved puzzle offers only the next puzzle")


def catalog():  # UX-05/06/08/09/10 wiring
    start_with("two-started")
    ok(header("Gdańsk Bay", 1) and enabled("Undo"), "UX-02 the saved puzzle is open with its history")
    tap_node(node("Gdańsk Bay, puzzle 1*"))
    one, two, nxt, prev = find("Puzzle 1*"), find("Puzzle 2*"), find("Next place"), find("Previous place")
    ok(one and "open now" in one["d"] and "started" in one["d"], "UX-08 the catalog opens on the open puzzle, marked open and started")
    ok(two and "started" in two["d"] and "open now" not in two["d"], "UX-05 a second started puzzle shows its own mark")
    ok(nxt and prev, "the place arrows are exposed")
    tap_node(nxt); ok(find("Lower Vistula"), "UX-08 paging goes to the next place")
    tap_node(prev); tap_node(prev); ok(find("Carpathian Streams"), "UX-10 left from the first place wraps to the last")
    tap_node(nxt); ok(find("Gdańsk Bay") and not find("Carpathian Streams"), "UX-10 right from the last place wraps to the first")
    back(); ok(header("Gdańsk Bay", 1) and enabled("Undo"), "UX-09 leaving without choosing: same puzzle, work kept")
    tap_node(node("Gdańsk Bay, puzzle 1*")); tap_node(two); ok(header("Gdańsk Bay", 2) and enabled("Undo"), "UX-05/06 choosing a started puzzle resumes it")


def recovery():  # UX-22 wiring: a damaged file of one puzzle
    start_with("two-started"); kill()
    adb("shell", f"run-as {APP} sh -c 'echo broken > files/puzzles/puzzle-0.txt; rm -f files/puzzles/puzzle-0.txt.bak'")
    start()
    ok(header("Gdańsk Bay", 1) and not enabled("Undo"), "UX-22 the damaged puzzle is back at its start, the pointer is intact")
    tap_node(node("Gdańsk Bay, puzzle 1*"))
    one, two = find("Puzzle 1*"), find("Puzzle 2*")
    ok(one and "started" not in one["d"] and two and "started" in two["d"], "UX-22 only the damaged puzzle lost its attempt")


def restart():  # UX-04 wiring: the confirmation, Cancel, system Back, confirm
    start_with("two-started")
    undo, restart_button = find("Undo"), find("Restart")
    ok(undo and restart_button and undo["e"] == "true", "UX-03 both actions active with a history")
    tap_node(restart_button)
    cancel, confirm = find("Cancel"), find("Restart")
    ok(find("Restart this puzzle?*") and cancel and confirm, "UX-04 restart asks for confirmation")
    tap_node(find("Restart this puzzle?*")); ok(find("Restart this puzzle?*") and find("Cancel"), "UX-04 a tap on the panel's text neither closes it nor reaches the board")
    tap_node(cancel); ok(enabled("Undo") and not find("Restart this puzzle?*"), "UX-04 Cancel keeps the work")
    tap_node(restart_button); back(); ok(enabled("Undo") and not find("Restart this puzzle?*"), "UX-04 system Back closes the question")
    tap_node(restart_button); tap_node(confirm)
    ok(not enabled("Undo") and not enabled("Restart") and not find("Restart this puzzle?*") and not find("Cancel"), "UX-04 confirmed: initial layout, both actions inactive, the question is gone")


def navigation():  # UX-19/20/21 wiring: no menu; Settings from the game's top bar
    start_with("two-started")
    ok(not find("Menu"), "there is no separate menu")
    tap_node(node("Settings"))
    rows = [find(t) for t in ("Controls", "Vibration", "Language", "How to play", "The Real River", "Tip jar", "About")]
    ok(all(rows), "Settings lists controls, vibration, language, how to play, The Real River, tip jar and about")
    ok(find("About")["b"][1] < find("Tip jar")["b"][1], "Tip jar is the last row, below About (the template's order)")
    ok(find("Tap"), "the default control is tap")
    ok(find("Vibration")["b"][1] < find("Controls")["b"][1] < find("Language")["b"][1], "the vibration switch stands above the language")
    tap_node(find("How to play")); ok(find("Step 1 of 7*") and not find("Skip"), "UX-20 the tutorial opens from Settings, without Skip")
    tap_node(node("Next")); tap_node(node("Next")); ok(find("Step 3 of 7*"), "tutorial moved to step 3")
    back(); ok(find("Vibration"), "UX-20 Back from the tutorial returns to Settings")
    tap_node(find("How to play")); ok(find("Step 1 of 7*"), "the tutorial always opens at step 1")
    back()
    tap_node(find("The Real River")); ok(find("1 / 10") or find("Page 1 of 10"), "The Real River opens at page 1")
    tap_node(node("Next")); tap_node(node("Next")); tap_node(node("Next")); tap_node(node("Next")); tap_node(find("Did you know*"))
    ok(find("Did you know*") and not find("The Real River"), "the facts are a page of their own, under their own title")
    ok(find("Despite its many lakes, Poland has little fresh water*") and not node("Next"), "all the facts of a page are on one screen")
    back(); ok(find("The land of the Vistula"), "Back from the facts returns to the page")
    back(); ok(find("Vibration"), "Back from the note returns to Settings")
    tap_node(find("Controls")); ok(find("Both ways*") and find("Tap*"), "controls are one choice on a screen of its own")
    tap_node(find("Tap, *") or find("Tap*")); ok(find("Vibration"), "choosing a control returns to Settings")
    tap_node(find("Vibration")); ok(find("Vibration")["c"] == "false", "the switch turns vibration off"); back()
    ok(header("Gdańsk Bay", 1) and enabled("Undo"), "UX-19 changing a setting keeps the game")
    tap_node(node("Settings")); tap_node(find("About")); ok(find("Privacy"), "about opens")
    back(); back(); ok(header("Gdańsk Bay", 1) and enabled("Undo"), "UX-21 Back through About and Settings loses no work")
    kill(); start(); tap_node(node("Settings"))
    ok(find("Vibration")["c"] == "false", "the choice is kept after a restart")


def language():  # changing the language in the middle of a game recreates the activity and must lose nothing
    start_with("two-started")
    tap_node(node("Settings")); tap_node(find("Language")); assert scroll_to("Polski"), "Polski in the list"; tap_node(find("Polski")); pause(1)
    ok(find("Wibracje") and find("Język"), "the settings follow the chosen language")
    back()
    ok(find("Zatoka Gdańska, łamigłówka 1*") and enabled("Cofnij"), "UX-19 the game and its moves survive a language change")
    kill(); start()
    ok(find("Zatoka Gdańska, łamigłówka 1*") and enabled("Cofnij"), "the language and the game survive a restart")


FLOWS = {"first-launch": first_launch, "gesture": gesture, "catalog": catalog, "recovery": recovery, "restart": restart, "navigation": navigation, "exit": exit_target, "language": language}

if __name__ == "__main__":
    if "package:" not in adb("shell", "pm", "path", APP):
        sys.exit(f"{APP} is not installed: ./gradlew :app:installDebug -PtestInstall")
    chosen = sys.argv[1:] or list(FLOWS)
    began = time.time()
    for name in chosen:
        print("---", name)
        t = time.time()
        try:
            FLOWS[name]()
        except AssertionError as e:
            ok(False, f"{name}: {e}")
        print(f"    ({time.time() - t:.0f} s)")
    kill()
    print(f"{sum(RESULTS)}/{len(RESULTS)} passed in {time.time() - began:.0f} s; {stats()}")
    sys.exit(0 if all(RESULTS) else 1)
