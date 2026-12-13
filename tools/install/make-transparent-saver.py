#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-or-later
"""Convert any transparent PNG into a 1072x1448 RGBA Clara BW transparent screensaver.

Requires Pillow (`pip install pillow`).
Usage:
    python3 make-transparent-saver.py input.png output.png [--align bottom-right|center]
"""

import argparse
from pathlib import Path
from PIL import Image

W, H = 1072, 1448


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument("input", type=Path)
    ap.add_argument("output", type=Path)
    ap.add_argument("--align", choices=("bottom-right", "center", "bottom-center"), default="bottom-right")
    args = ap.parse_args()

    im = Image.open(args.input).convert("RGBA")
    scale = min(W / im.width, H / im.height)
    nw, nh = max(1, round(im.width * scale)), max(1, round(im.height * scale))
    resized = im.resize((nw, nh), Image.Resampling.LANCZOS)

    canvas = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    if args.align == "bottom-right":
        x, y = W - nw, H - nh
    elif args.align == "bottom-center":
        x, y = (W - nw) // 2, H - nh
    else:
        x, y = (W - nw) // 2, (H - nh) // 2
    canvas.paste(resized, (x, y), resized)
    args.output.parent.mkdir(parents=True, exist_ok=True)
    canvas.save(args.output, format="PNG", optimize=True)
    print(f"Saved {W}x{H} RGBA transparent screensaver -> {args.output}")


if __name__ == "__main__":
    main()
