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
SHOTS = [
    dict(name='01-home', reset=dict(language='en'), steps=[]),
    dict(name='02-settings', reset=dict(language='en'), steps=[lambda ui: ui.tap('Settings')]),
]
