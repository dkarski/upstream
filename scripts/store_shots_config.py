"""Store screenshots of this app: the only part of the generator that differs between apps.

APP is the .test application id (as in uitest.py). TIME (optional, default 2026-11-30 10:00) is the fixed date and
time of the device clock during a run, restored afterwards. Every entry of SHOTS becomes store/screenshots/<name>.png:
    name    NN-name, the number is the order in the store
    reset   keyword arguments of uitest.reset() (language, settings, your own data)
    prepare optional function(ui) run after reset and before the app starts, e.g. to write a database
    steps   functions(ui) run after the app starts, e.g. lambda ui: ui.tap("Settings")
The set of screens is fixed from the first release; a new screen is added only with a new feature.
"""
APP = 'dev.dkarski.upstream.test'


def shot(name, fixture, *steps):
    return dict(name=name, reset=dict(language='en', intro_seen=True, fixture=fixture), steps=list(steps))


def tap(text):
    return lambda ui: ui.tap(text)


# A game in progress, the solved moment, the puzzles of a place, one page of The Real River and the settings.
SHOTS = [
    shot('01-game', 'two-started'),
    shot('02-solved', 'solved-open'),
    shot('03-puzzles', 'solved-and-retry', tap('Gdańsk Bay, puzzle 2*')),
    shot('04-real-river', 'two-started', tap('Settings'), tap('The Real River'), tap('Next'), tap('Next'), tap('Next')),
    shot('05-settings', 'two-started', tap('Settings')),
]
