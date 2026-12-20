#!/usr/bin/env python3
"""Adds plain, factual captions to real device screenshots and exports 24-bit RGB PNGs (no alpha)."""

from __future__ import annotations

import sys
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
FONT_LATIN = ROOT / "app/src/main/res/font/plus_jakarta_sans_semibold.ttf"
FONT_BENGALI = ROOT / "app/src/main/res/font/noto_sans_bengali_semibold.ttf"
BG_COLOR = (20, 18, 17)
TEXT_COLOR = (244, 239, 234)
ACCENT_COLOR = (163, 22, 33)


def frame(src_path: Path, dst_path: Path, caption: str, is_bengali: bool) -> None:
    dst_path.parent.mkdir(parents=True, exist_ok=True)
    with Image.open(src_path) as raw:
        shot = raw.convert("RGB")
    sw, sh = shot.size
    header_h = max(90, int(sh * 0.08))
    canvas_w = sw
    canvas_h = min(sh + header_h, 2 * sw)  # Keep Play Store aspect <= 2:1
    if canvas_h < sh + header_h:
        target_sh = canvas_h - header_h
        new_sw = int(sw * (target_sh / sh))
        shot = shot.resize((new_sw, target_sh), Image.Resampling.LANCZOS)
        sw, sh = shot.size
        canvas_w = max(sw, canvas_h // 2)
    else:
        canvas_w = sw

    canvas = Image.new("RGB", (canvas_w, canvas_h), BG_COLOR)
    draw = ImageDraw.Draw(canvas)
    draw.rectangle([(0, 0), (canvas_w, 6)], fill=ACCENT_COLOR)

    font_path = FONT_BENGALI if is_bengali else FONT_LATIN
    font_size = max(24, min(48, int(canvas_w * 0.036)))
    font = ImageFont.truetype(str(font_path), font_size)
    bbox = draw.textbbox((0, 0), caption, font=font)
    tw = bbox[2] - bbox[0]
    th = bbox[3] - bbox[1]
    draw.text(((canvas_w - tw) / 2, (header_h - th) / 2), caption, fill=TEXT_COLOR, font=font)

    paste_x = (canvas_w - sw) // 2
    canvas.paste(shot, (paste_x, header_h))
    canvas.save(dst_path, format="PNG", optimize=True)


def main() -> int:
    if len(sys.argv) < 5:
        print("Usage: frame-screenshots.py <src> <dst> <caption> <en|bn>", file=sys.stderr)
        return 2
    frame(Path(sys.argv[1]), Path(sys.argv[2]), sys.argv[3], sys.argv[4] == "bn")
    return 0


if __name__ == "__main__":
    sys.exit(main())
