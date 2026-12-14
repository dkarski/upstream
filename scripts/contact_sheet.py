#!/usr/bin/env python3
"""Contact sheet of labelled 480x800 screenshots, 1:1 pixels (for reports and reviews).

    python3 scripts/contact_sheet.py OUT.png COLUMNS file1.png:Caption one file2.png:Caption two ...

Used with scripts/scenes_pl.py (research/ux-iteration-8 holds an example of the result).
"""
import sys
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

W, H, GAP, HEAD = 480, 800, 16, 40


def sheet(out, columns, items):
    font = ImageFont.truetype("/System/Library/Fonts/Helvetica.ttc", 22)
    rows = -(-len(items) // columns)
    img = Image.new("RGB", (columns * (W + GAP) - GAP, rows * (H + HEAD + GAP) - GAP), "white")
    draw = ImageDraw.Draw(img)
    for i, (path, caption) in enumerate(items):
        x, y = (i % columns) * (W + GAP), (i // columns) * (H + HEAD + GAP)
        draw.text((x + 4, y + 8), caption, fill="black", font=font)
        img.paste(Image.open(path).convert("RGB"), (x, y + HEAD))
        draw.rectangle([x - 1, y + HEAD - 1, x + W, y + HEAD + H], outline="black")
    img.save(out)


if __name__ == "__main__":
    if len(sys.argv) < 4:
        sys.exit(__doc__)
    pairs = [a.split(":", 1) if ":" in a else (a, Path(a).stem) for a in sys.argv[3:]]
    sheet(sys.argv[1], int(sys.argv[2]), [(p, c) for p, c in pairs])
