"""Five views of Upstream for its app page."""
APP = 'dev.dkarski.upstream.test'


def tap(text):
    return lambda ui: ui.tap(text)


def lower_puzzle(number):
    def open_puzzle(ui):
        ui.tap('Gdańsk Bay, puzzle 1*')
        ui.tap('Next place')
        ui.tap(f'Puzzle {number}*')
    return open_puzzle



def make_one_move(ui):
    from pathlib import Path
    from ux_scenarios import parse
    rows = [line.split() for line in (Path(__file__).resolve().parents[1] / 'app/src/main/assets/levels.txt').read_text().splitlines() if line and not line.startswith('#')]
    board = rows[24 + 9][2]  # Lower Vistula, puzzle 10
    for piece, (row, col, length, horizontal) in parse(board).items():
        if piece in ('A', 'x'):
            continue
        for direction in (1, -1):
            target_row = row if horizontal else row + (length if direction > 0 else -1)
            target_col = col + (length if direction > 0 else -1) if horizontal else col
            if not (0 <= target_row < 6 and 0 <= target_col < 6) or board[target_row * 6 + target_col] != 'o':
                continue
            bounds = ui.find('Puzzle board')['b']
            cell = (bounds[2] - bounds[0]) / 6.84
            origin_x, origin_y = bounds[0] + .3 * cell, bounds[1] + .38 * cell
            centre_x = col + (length / 2 if horizontal else .5)
            centre_y = row + (.5 if horizontal else length / 2)
            for x, y in [(centre_x, centre_y), (target_col + .5, target_row + .5)]:
                ui.adb('shell', 'input', 'tap', str(round(origin_x + x * cell)), str(round(origin_y + y * cell)))
                ui.pause(.35)
            assert all(ui.find(label)['e'] == 'true' for label in ('Undo', 'Restart'))
            return
    raise AssertionError('No ordinary move found')


def shot(name, *steps):
    return dict(name=name, reset=dict(language='en', intro_seen=True), steps=list(steps))


SHOTS = [
    shot('01-lower-vistula-10', lower_puzzle(10), make_one_move),
    shot('02-lower-vistula-20', lower_puzzle(20)),
    shot('03-how-to-play', tap('Settings'), tap('How to play')),
    shot('04-real-river', tap('Settings'), tap('The Real River')),
    shot('05-puzzles', lower_puzzle(10), tap('Lower Vistula, puzzle 10*')),
]
