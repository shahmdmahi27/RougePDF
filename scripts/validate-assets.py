#!/usr/bin/env python3
"""Validate Play Store and website asset sizes, formats, alpha rules, and store copy lengths."""

from __future__ import annotations

import sys
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
PLAY_LISTINGS = ROOT / "app/src/main/play/listings"
EXPORTS = ROOT / "design/exports"


def has_alpha_channel(img: Image.Image) -> bool:
    return img.mode in ("RGBA", "LA") or ("transparency" in img.info)


def check_screenshot(path: Path, errors: list[str]) -> None:
    with Image.open(path) as img:
        w, h = img.size
        if has_alpha_channel(img):
            errors.append(f"{path}: screenshot must not have alpha channel (mode={img.mode})")
        if min(w, h) < 320 or max(w, h) > 3840:
            errors.append(f"{path}: dimensions {w}x{h} outside 320..3840 px")
        if max(w, h) > 2 * min(w, h):
            errors.append(f"{path}: aspect ratio exceeds 2:1 ({w}x{h})")


def main() -> int:
    errors: list[str] = []

    icon = EXPORTS / "play_icon_512.png"
    if not icon.exists():
        errors.append(f"Missing {icon}")
    else:
        size_kb = icon.stat().st_size / 1024
        with Image.open(icon) as img:
            if img.size != (512, 512):
                errors.append(f"{icon}: expected 512x512, got {img.size}")
            if img.mode != "RGBA":
                errors.append(f"{icon}: expected 32-bit RGBA PNG, got {img.mode}")
        if size_kb >= 1024:
            errors.append(f"{icon}: exceeds 1024 KB ({size_kb:.1f} KB)")

    feature = EXPORTS / "feature_graphic_1024x500.png"
    if not feature.exists():
        errors.append(f"Missing {feature}")
    else:
        with Image.open(feature) as img:
            if img.size != (1024, 500):
                errors.append(f"{feature}: expected 1024x500, got {img.size}")
            if has_alpha_channel(img):
                errors.append(f"{feature}: must not contain alpha channel (mode={img.mode})")

    og = EXPORTS / "og_social_1200x630.png"
    if not og.exists():
        errors.append(f"Missing {og}")
    else:
        with Image.open(og) as img:
            if img.size != (1200, 630):
                errors.append(f"{og}: expected 1200x630, got {img.size}")

    for locale in ("en-US", "bn-BD"):
        gfx = PLAY_LISTINGS / locale / "graphics"
        for bucket in ("phone-screenshots", "ten-inch-screenshots"):
            bdir = gfx / bucket
            if bdir.exists():
                shots = sorted(bdir.glob("*.png"))
                for s in shots:
                    check_screenshot(s, errors)
                if 0 < len(shots) < 2:
                    errors.append(f"{bdir}: Play requires at least 2 screenshots, found {len(shots)}")

        limits = {
            "title.txt": 30,
            "short-description.txt": 80,
            "full-description.txt": 4000,
        }
        for fname, max_len in limits.items():
            fpath = PLAY_LISTINGS / locale / fname
            if fpath.exists():
                content = fpath.read_text(encoding="utf-8").strip()
                if len(content) > max_len:
                    errors.append(f"{fpath}: length {len(content)} exceeds limit {max_len}")

    if errors:
        print("Asset validation FAILED:")
        for e in errors:
            print(f"  - {e}")
        return 1

    print("Asset validation PASSED.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
