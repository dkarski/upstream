#!/usr/bin/env python3
"""All screens of the app in Polish for review (without About / legal): screenshots from the .test app on the Kompakt.

    python3 scripts/scenes_pl.py OUTDIR [game tutorial catalog]   (sheets: scripts/contact_sheet.py)
"""
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from uitest import *  # noqa: F401,F403,E402

OUT = Path(sys.argv[1]); OUT.mkdir(parents=True, exist_ok=True)
parts = sys.argv[2:] or ["game", "tutorial", "catalog"]


def S(name):
    pause(0.8)
    (OUT / f"{name}.png").write_bytes(subprocess.run(["adb", "exec-out", "screencap", "-p"], capture_output=True).stdout)


def launch(fixture=None, intro=True):
    wake(); reset(language="pl", intro_seen=intro, fixture=fixture); start(); pause(1.2)


def xy(x, y):
    adb("shell", "input", "tap", str(x), str(y)); pause(0.8)


if "game" in parts:
    launch(); S("g01-poczatek")                       # untouched puzzle: Undo / Restart dotted
    xy(265, 380); S("g02-zaznaczona-roslina")         # a plant selected, rings
    launch("two-started"); S("g03-w-trakcie")         # a started puzzle, both actions active
    tap("Od nowa"); S("g04-restart-potwierdzenie")    # the restart panel
    launch("one-move-left"); S("g05-jeden-ruch")
    xy(90, 440); S("g06-zaznaczona-ryba-wyjscie")     # the fish selected, ring at the way out
    xy(465, 440); S("g07-ryba-wyplynela")             # solved, Next puzzle
    launch("solved-open"); S("g08-rozwiazana")
    launch("last-solved"); S("g09-ostatnia-rozwiazana")
    tap("Od nowa"); S("g10-ostatnia-restart")
if "tutorial" in parts:
    launch(intro=False); S("t1")
    for n in range(2, 7):
        tap("Dalej"); S(f"t{n}")
if "catalog" in parts:
    launch("all-states-started"); tap("Zatoka Gdańska, łamigłówka*") if find("Zatoka Gdańska, łamigłówka*") else xy(240, 175)
    pause(1); S("k1")
    for n in range(2, 6):
        tap("Następne miejsce"); S(f"k{n}")
