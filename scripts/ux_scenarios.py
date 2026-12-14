#!/usr/bin/env python3
"""Acceptance scenarios UX-01 ... UX-25 (UX-26 is covered by unit tests) on the device, in the separate .test app (./gradlew :app:installDebug -PtestInstall).

    python3 scripts/ux_scenarios.py [UX-05 ...]     # all scenarios, or the named ones

These check FUNCTION: states, persistence, navigation. They do not judge legibility, discoverability, ergonomics or
comfort: those need a person with the Kompakt in hand.
The board is driven with touch gestures; its origin is read once from the board node's own bounds (margins of the
plain frame, ui/game/UpstreamPainter.kt: .3 left and .38 top of a cell; the node is 6.84 cells wide).
Written for the current screens: no menu, tutorial with Skip, settings from the top bar, bottom-sheet restart,
catalog pager at the bottom, last puzzle ends with an outlined Restart.
"""
import sys
import time
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from uitest import *  # noqa: F401,F403,E402
import uitest  # noqa: E402

MARGIN_L, MARGIN_T = 0.3, 0.38
_ORIGIN = None


def origin():
    """(cell, x0, y0) of the grid from the board node; the game screen's layout is constant, so read once."""
    global _ORIGIN
    if _ORIGIN is None:
        n = find("Puzzle board")
        assert n, "no board"
        x1, y1, x2, _ = n["b"]
        cell = (x2 - x1) / 6.84
        _ORIGIN = (cell, x1 + MARGIN_L * cell, y1 + MARGIN_T * cell)
    return _ORIGIN
LEVELS = [l.split() for l in (ROOT / "app/src/main/assets/levels.txt").read_text().splitlines() if l and not l.startswith("#")]


def parse(code):
    """Pieces of a 36-char board: id -> (row, col, length, horizontal)."""
    cells = {}
    for i, ch in enumerate(code):
        if ch != "o":
            cells.setdefault(ch, []).append((i // 6, i % 6))
    return {k: (v[0][0], v[0][1], len(v), len(v) > 1 and v[0][0] == v[1][0]) for k, v in cells.items()}


def solve(code):
    """Shortest list of (piece id, delta) from [code] (BFS; one move slides a piece any distance)."""
    def moves(c):
        out = []
        for k, (r, col, n, h) in parse(c).items():
            if k == "x":
                continue
            cells = [(r, col + j) if h else (r + j, col) for j in range(n)]
            for d in (-1, 1):
                step = 0
                while True:
                    step += d
                    head = cells[-1] if d > 0 else cells[0]
                    nr, nc = (head[0], head[1] + step) if h else (head[0] + step, head[1])
                    if not (0 <= nr < 6 and 0 <= nc < 6) or c[nr * 6 + nc] != "o":
                        break
                    new = list(c)
                    for (a, b) in cells:
                        new[a * 6 + b] = "o"
                    for (a, b) in cells:
                        new[(a + (0 if h else step)) * 6 + b + (step if h else 0)] = k
                    out.append(("".join(new), (k, step)))
        return out
    seen, queue = {code: None}, [code]
    for c in queue:
        if parse(c)["A"][1] + 2 == 6:
            path = []
            while seen[c]:
                c, m = seen[c]
                path.append(m)
            return path[::-1]
        for n, m in moves(c):
            if n not in seen:
                seen[n] = (c, m)
                queue.append(n)


def drag(code, piece, delta):
    CELL, X0, Y0 = origin()
    r, col, n, h = parse(code)[piece]
    cx = X0 + (col + (n / 2 if h else .5)) * CELL
    cy = Y0 + (r + (.5 if h else n / 2)) * CELL
    ex, ey = (cx + delta * CELL, cy) if h else (cx, cy + delta * CELL)
    adb("shell", "input", "swipe", str(int(cx)), str(int(cy)), str(int(ex)), str(int(ey)), "250"); time.sleep(1.2)


def apply(code, piece, delta):
    drag(code, piece, delta)
    r, col, n, h = parse(code)[piece]
    cells = [(r, col + j) if h else (r + j, col) for j in range(n)]
    new = list(code)
    for a, b in cells:
        new[a * 6 + b] = "o"
    for a, b in cells:
        new[(a + (0 if h else delta)) * 6 + b + (delta if h else 0)] = piece
    return "".join(new)


def play(code, moves):
    for piece, delta in moves:
        code = apply(code, piece, delta)
    return code


def level(i):
    return LEVELS[i][2]


def fresh():
    wake(); reset(control="DragAndTap", language="en", intro_seen=True); start()


def undo_enabled():
    n = find("Undo")
    return bool(n) and n["e"] == "true"


def restart_enabled():
    n = find("Restart")
    return bool(n) and n["e"] == "true"


def is_solved():
    n = find("Gdańsk Bay, puzzle*") or find("Lower Vistula, puzzle*") or find("Middle Vistula, puzzle*") or find("Carpathian Streams, puzzle*")
    return bool(find("Solved.")) or bool(n and "Solved." in n["d"])


def header(place, number):
    return find(f"{place}, puzzle {number}*")


def open_catalog():
    tap("Gdańsk Bay*") if find("Gdańsk Bay*") else None


def go_catalog():
    n = [x for x in nodes() if "Opens the puzzles" in x["d"]]
    assert n, "no header"
    x1, y1, x2, y2 = n[0]["b"]
    adb("shell", "input", "tap", str((x1 + x2) // 2), str((y1 + y2) // 2)); time.sleep(1)


def tile(number):
    return find(f"Puzzle {number}*")


def tile_state(number):
    n = tile(number)
    return n["d"] if n else None


def choose(number):
    tap(f"Puzzle {number}*")


def solve_current(code):
    return play(code, solve(code))


# -------------------------------------------------------------------------------------------------- scenarios

def ux01():
    wake(); reset(control="DragAndTap", language="en"); start()
    ok(find("Step 1 of 7*") and find("Skip") and find("How to play"), "UX-01 first launch: the tutorial with Skip"); shot("ux01-howto")
    for _ in range(6):
        tap("Next")
    tap("Play"); ok(header("Gdańsk Bay", 1) and find("Undo"), "UX-01 then straight to the first puzzle")
    kill(); start()
    ok(header("Gdańsk Bay", 1) and not find("Step 1 of 7*"), "UX-01 the tutorial is not shown again")
    tap("Settings"); tap("How to play"); ok(find("Step 1 of 7*") and not find("Skip"), "UX-20 the tutorial is available from Settings"); shot("ux20-howto-from-settings")
    back(); ok(find("Vibration"), "UX-20 Back returns to Settings")
    back(); ok(header("Gdańsk Bay", 1), "UX-20 and Back returns to the game, state kept")


def ux02_03_04():
    fresh()
    ok(not undo_enabled() and not restart_enabled(), "UX-03 initial layout: Undo and Restart inactive"); shot("ux03-initial")
    code = level(0); first = solve(code)[0]
    after = apply(code, *first)
    ok(undo_enabled() and restart_enabled(), "UX-03 after a move both are active"); shot("ux03-moved")
    tap("Undo"); ok(not undo_enabled() and not restart_enabled(), "UX-03 undo to the start: both inactive again")
    apply(code, *first); kill(); start()
    ok(undo_enabled(), "UX-02 reopened on the same puzzle with its history (the move was stored)")
    tap("Restart"); ok(find("Restart this puzzle?*") and find("Cancel"), "UX-04 restart asks for confirmation (work would be lost)"); shot("ux04-confirm")
    tap("Cancel"); ok(undo_enabled(), "UX-04 cancel keeps the work")
    tap("Restart"); back(); ok(not find("Restart this puzzle?*") and undo_enabled(), "UX-04 system Back closes the question without restarting")
    tap("Restart"); tap("Restart"); time.sleep(1)
    ok(not undo_enabled() and not restart_enabled() and not find("Cancel"), "UX-04 confirmed: initial layout, history cleared, both inactive")
    go_catalog(); ok("started" not in (tile_state(1) or ""), "UX-16 after the restart the dot is gone"); shot("ux16-catalog-after-restart")


def ux05_06_07_08_09_22():
    fresh()
    c0 = level(0); m0 = solve(c0)
    s0 = apply(c0, *m0[0])
    go_catalog(); ok("open now" in (tile_state(1) or ""), "UX-08 the catalog opens on the place of the open puzzle")
    tap("Next place")
    ok(find("Lower Vistula"), "UX-08 paging to another place"); shot("ux08-other-place")
    back(); ok(header("Gdańsk Bay", 1), "UX-08/UX-09 leaving without choosing: the same puzzle is still open")
    go_catalog(); choose(2); ok(header("Gdańsk Bay", 2), "UX-05 another puzzle chosen")
    c1 = level(1); s1 = apply(c1, *solve(c1)[0])
    go_catalog(); ok("started" in tile_state(1) and "started" in tile_state(2), "UX-05 both puzzles show the dot"); shot("ux05-two-dots")
    choose(1); ok(undo_enabled(), "UX-06 puzzle 1 resumed with its history")
    kill(); start(); ok(header("Gdańsk Bay", 1) and undo_enabled(), "UX-07 app closed while playing: work and last puzzle kept")
    # UX-22: the process is killed right after a move; a damaged file of another puzzle only loses that puzzle
    go_catalog(); choose(2); adb("shell", "am", "force-stop", APP); time.sleep(1)
    adb("shell", f"run-as {APP} sh -c 'echo broken > files/puzzles/puzzle-0.txt; rm -f files/puzzles/puzzle-0.txt.bak'")
    start(); ok(header("Gdańsk Bay", 2) and undo_enabled(), "UX-22 after damage to puzzle 1's file, puzzle 2 and the pointer are intact")
    go_catalog(); ok("started" not in tile_state(1) and "started" in tile_state(2), "UX-22 only the damaged puzzle returned to its start"); shot("ux22-recovered")


def ux10():
    fresh(); go_catalog()
    tap("Previous place")
    ok(find("Carpathian Streams"), "UX-10 left from the first place goes to the last"); shot("ux10-wrap-left")
    tap("Next place")
    ok(find("Gdańsk Bay"), "UX-10 right from the last place goes to the first")


def ux11_12_13_14_15_17():
    fresh()
    code = level(0); end = solve_current(code)
    ok(is_solved() and find("Next puzzle") and not find("Undo"), "UX-11 solved board stays visible with a calm message and one action"); shot("ux11-solved")
    ok(not find("Level*") and not find("Score*"), "UX-11 no score, counter or reward")
    kill(); start(); ok(is_solved() and header("Gdańsk Bay", 1), "UX-12 closing on a solved board: it reopens as it was, no automatic continuation")
    go_catalog(); ok("solved before" in tile_state(1), "UX-15 solved mark in the catalog"); shot("ux15-solved-catalog")
    choose(1); ok(is_solved(), "UX-15 choosing the open solved puzzle does not erase it")
    tap("Next puzzle"); ok(header("Gdańsk Bay", 2), "UX-13 conscious step to the next puzzle")
    go_catalog(); choose(1)
    ok(not is_solved() and not undo_enabled(), "UX-23 choosing a solved puzzle from the catalog starts a new attempt (no kept retry)")
    apply(code, *solve(code)[0]); go_catalog()
    ok("started" in tile_state(1) and "solved before" in tile_state(1), "UX-17 both marks together"); shot("ux17-both-marks")
    choose(1); ok(undo_enabled(), "UX-24 a kept retry of a solved puzzle is resumed")
    tap("Restart"); tap("Restart"); time.sleep(1); go_catalog()
    ok("started" not in tile_state(1) and "solved before" in tile_state(1), "UX-16/UX-25 restart: dot gone, solved mark stays")


def ux14_18():
    fresh()
    # puzzle 24 (last of place 1) -> 25 (first of place 2): seed state by solving through the catalog is long; use puzzle 24 directly
    go_catalog(); tap("Next place"); choose(24)
    ok(header("Lower Vistula", 24), "UX-14 puzzle 24 of place 2 opened (id 47)")
    solve_current(level(47)); tap("Next puzzle")
    ok(header("Middle Vistula", 1), "UX-14 next puzzle in another place opens directly, with no intermediate screen"); shot("ux14-next-place")
    # the last puzzle
    go_catalog()
    for _ in range(2):  # the catalog opens on Middle Vistula (place of the open puzzle): two steps right
        tap("Next place")
    ok(find("Carpathian Streams"), "UX-18 catalog at the last place"); choose(24)
    solve_current(level(119))
    ok(is_solved() and not find("Next puzzle") and find("Restart"), "UX-18 the last puzzle ends calmly: no next, no loop, only an outlined Restart"); shot("ux18-last")
    kill(); start(); ok(is_solved() and not find("Next puzzle"), "UX-18 and it stays so after a restart")


def ux19_21():
    fresh()
    code = level(0); apply(code, *solve(code)[0])
    tap("Settings"); tap("Vibration"); back()
    ok(header("Gdańsk Bay", 1) and undo_enabled(), "UX-19 changing a setting keeps the game")
    go_catalog(); ok(find("Puzzle 1*"), "the header opens the catalog"); back()
    ok(header("Gdańsk Bay", 1), "UX-21 Back from the catalog returns to the same puzzle")
    tap("Settings"); tap("About"); back(); back()
    ok(header("Gdańsk Bay", 1) and undo_enabled(), "UX-21 Back through Settings and About: no work lost")


SCENARIOS = {
    "UX-01": ux01, "UX-02": ux02_03_04, "UX-05": ux05_06_07_08_09_22, "UX-10": ux10,
    "UX-11": ux11_12_13_14_15_17, "UX-14": ux14_18, "UX-19": ux19_21,
}

if __name__ == "__main__":
    if "package:" not in adb("shell", "pm", "path", APP):
        sys.exit(f"{APP} is not installed: ./gradlew :app:installDebug -PtestInstall")
    chosen = [SCENARIOS[a] for a in sys.argv[1:]] or list(SCENARIOS.values())
    for scenario in chosen:
        print("---", scenario.__name__)
        try:
            scenario()
        except AssertionError as e:
            ok(False, f"{scenario.__name__}: {e}")
    kill()
    print(f"{sum(RESULTS)}/{len(RESULTS)} passed; screenshots in {SHOTS.relative_to(ROOT)}")
    sys.exit(0 if all(RESULTS) else 1)
