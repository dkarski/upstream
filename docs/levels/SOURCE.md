# Where the 120 levels come from

| | |
|---|---|
| Source | Michael Fogleman, *Rush Hour* database ([article](https://www.michaelfogleman.com/rush/), [solver code](https://github.com/fogleman/rush)) |
| File | `https://www.michaelfogleman.com/static/rush/rush.txt.bz2`, downloaded 2026-12-04, 24,496,788 bytes |
| SHA-256 | `73f382ffe3462cff5fcb9e2eb47cf9d69d7ed3fdf9515c9a5a03c90d3805d64c` |
| Contents | 2,577,412 6×6 puzzles (476,118 without walls), each the hardest position of its cluster of states |

The licence of this repository does not cover the level data; see [NOTICE](../../NOTICE).

Line format of the database: `<minimum moves> <36-character board> <cluster size>`. The board is written row by row:
`o` is an empty cell, `x` a wall, `A` the piece to free (horizontal, third row), `B` to `Z` the other pieces. One move
slides one piece any number of cells.

## Selection rule (`select_levels.py`, seed 20261204)

1. Only boards without walls.
2. Four groups of 30 levels by minimum moves: 4–9, 10–16, 17–27, 28–51. The app keeps this order and shows the 120
   levels as five places of 24 puzzles (`app/src/main/assets/places.txt`).
3. Inside a chapter the 30 slots are spread as evenly as possible over the move values. Slots that lack candidates go to
   the next lower value.
4. Candidates are a seeded reservoir sample (400 per move value). Within one value the picks rotate over piece counts,
   which varies the density of the boards.
5. Inside a chapter the levels are sorted by moves, then by piece count.
6. Every selected level is solved again by an independent breadth-first search; the optimum must equal the database
   value.

To reproduce `app/src/main/assets/levels.txt` (about 7 seconds):

```bash
python3 -I docs/levels/select_levels.py <rush.txt.bz2> levels.txt
```

No level was picked or ordered by hand.
