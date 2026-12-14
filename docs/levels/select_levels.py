#!/usr/bin/env python3
"""Select the game's level set from Michael Fogleman's Rush Hour-style database.

Usage: python3 -I select_levels.py <path/to/rush.txt.bz2> <out/levels.txt>

Source: https://www.michaelfogleman.com/rush/ (database rush.txt.bz2; solver code at github.com/fogleman/rush).
Line format: "<min_moves> <36-char board> <cluster_size>"; board row-major 6x6,
'o' empty, 'x' wall, 'A' target piece (horizontal, row 3), 'B'..'Z' pieces.

Rule (deterministic, documented in SOURCE.md):
  * no walls;
  * four chapters of 30 levels by minimum moves: I 4-9, II 10-16, III 17-27, IV 28-51;
  * inside a chapter the 30 slots are spread as evenly as possible over the move values,
    and inside one move value the picks rotate over piece counts (variety of density);
  * candidates come from a seeded reservoir sample per move value;
  * every selected level is re-solved by an independent BFS; its optimum must equal the database value.
"""
import bz2
import random
import sys
from collections import defaultdict, deque

SEED = 20261204
RESERVOIR = 400
CHAPTERS = [(4, 9), (10, 16), (17, 27), (28, 51)]
PER_CHAPTER = 30
N = 6


def pieces(board):
    """Return {letter: (cells sorted)}; walls are not pieces."""
    cells = defaultdict(list)
    for i, ch in enumerate(board):
        if ch not in "o.x":
            cells[ch].append(i)
    return {k: sorted(v) for k, v in cells.items()}


def solve(board):
    """BFS; one move = one piece slid any distance along its axis. Solved when A touches the right edge."""
    ps = pieces(board)
    walls = frozenset(i for i, ch in enumerate(board) if ch == "x")
    names = sorted(ps)
    horiz = {k: (v[1] - v[0] == 1) for k, v in ps.items()}
    length = {k: len(v) for k, v in ps.items()}
    start = tuple(ps[k][0] for k in names)
    ai = names.index("A")

    def occupied(state):
        occ = set(walls)
        for k, p in zip(names, state):
            step = 1 if horiz[k] else N
            occ.update(p + step * j for j in range(length[k]))
        return occ

    def solved(state):
        return state[ai] % N + length["A"] == N

    seen = {start: 0}
    q = deque([start])
    while q:
        s = q.popleft()
        d = seen[s]
        if solved(s):
            return d
        occ = occupied(s)
        for idx, k in enumerate(names):
            p = s[idx]
            L = length[k]
            if horiz[k]:
                row, col = divmod(p, N)
                for sign in (-1, 1):
                    c = col
                    while True:
                        c += sign
                        if c < 0 or c + L - 1 >= N:
                            break
                        lead = row * N + (c if sign < 0 else c + L - 1)
                        if lead in occ:
                            break
                        ns = s[:idx] + (row * N + c,) + s[idx + 1:]
                        if ns not in seen:
                            seen[ns] = d + 1
                            q.append(ns)
            else:
                row, col = divmod(p, N)
                for sign in (-1, 1):
                    r = row
                    while True:
                        r += sign
                        if r < 0 or r + L - 1 >= N:
                            break
                        lead = (r if sign < 0 else r + L - 1) * N + col
                        if lead in occ:
                            break
                        ns = s[:idx] + (r * N + col,) + s[idx + 1:]
                        if ns not in seen:
                            seen[ns] = d + 1
                            q.append(ns)
    return None


def main(src, out):
    rng = random.Random(SEED)
    lo, hi = CHAPTERS[0][0], CHAPTERS[-1][1]
    res = defaultdict(list)
    seen_count = defaultdict(int)
    with bz2.open(src, "rt") as f:
        for line in f:
            parts = line.split()
            if len(parts) != 3 or "x" in parts[1]:
                continue
            m = int(parts[0])
            if not lo <= m <= hi:
                continue
            seen_count[m] += 1
            r = res[m]
            if len(r) < RESERVOIR:
                r.append(parts)
            else:
                j = rng.randrange(seen_count[m])
                if j < RESERVOIR:
                    r[j] = parts

    selected = []
    for ci, (a, b) in enumerate(CHAPTERS, 1):
        values = list(range(a, b + 1))
        quota = {v: PER_CHAPTER // len(values) for v in values}
        # Spread the remainder towards the upper end (harder within chapter) but keep every value represented.
        for v in reversed(values[-(PER_CHAPTER % len(values)):] if PER_CHAPTER % len(values) else []):
            quota[v] += 1
        # Move values with fewer candidates than their quota hand the rest to the nearest lower value.
        for v in reversed(values):
            short = quota[v] - len(res[v])
            if short > 0:
                quota[v] -= short
                quota[v - 1] += short
        chapter = []
        for v in values:
            by_count = defaultdict(list)
            for p in res[v]:
                by_count[len(pieces(p[1]))].append(p)
            counts = sorted(by_count)
            if ci == 1:  # gentle start: fewer pieces first
                counts = sorted(counts)
            picks, k = [], 0
            while len(picks) < quota[v]:
                bucket = by_count[counts[k % len(counts)]]
                if bucket:
                    picks.append(bucket.pop(rng.randrange(len(bucket))))
                k += 1
            chapter.extend(sorted(picks, key=lambda p: (int(p[0]), len(pieces(p[1])))))
        selected.append(chapter)

    total = 0
    with open(out, "w") as f:
        f.write("# Levels selected from Michael Fogleman's Rush Hour-style database\n")
        f.write("# https://www.michaelfogleman.com/rush/ . Rule: docs/levels/SOURCE.md\n")
        f.write("# chapter moves board cluster\n")
        for ci, chapter in enumerate(selected, 1):
            for m, board, cluster in chapter:
                got = solve(board)
                if got != int(m):
                    raise SystemExit(f"solver mismatch: {board} db={m} bfs={got}")
                f.write(f"{ci} {m} {board} {cluster}\n")
                total += 1
    print(f"wrote {total} levels, all verified by BFS")
    for ci, chapter in enumerate(selected, 1):
        ms = [int(p[0]) for p in chapter]
        pc = sorted({len(pieces(p[1])) for p in chapter})
        print(f"chapter {ci}: {len(ms)} levels, moves {min(ms)}-{max(ms)}, piece counts {pc}")


if __name__ == "__main__":
    if len(sys.argv) != 3:
        raise SystemExit(__doc__)
    main(sys.argv[1], sys.argv[2])
