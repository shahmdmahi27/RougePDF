#!/usr/bin/env python3
"""Zero-AI raster export pipeline: renders hand-authored SVGs into Android, Play Store, and site assets."""

from __future__ import annotations

import shutil
from io import BytesIO
from pathlib import Path

import cairosvg
from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
DESIGN = ROOT / "design"
APP_RES = ROOT / "app/src/main/res"
PLAY_LISTINGS = ROOT / "app/src/main/play/listings"
SITE_PUBLIC = ROOT / "site/public"


def render_svg(svg_path: Path, width: int, height: int) -> Image.Image:
    png_bytes = cairosvg.svg2png(url=str(svg_path), output_width=width, output_height=height)
    return Image.open(BytesIO(png_bytes)).convert("RGBA")


def save_rgb_no_alpha(img: Image.Image, dest: Path) -> None:
    dest.parent.mkdir(parents=True, exist_ok=True)
    bg = Image.new("RGB", img.size, (250, 246, 241))
    bg.paste(img, mask=img.split()[-1] if img.mode == "RGBA" else None)
    bg.save(dest, format="PNG", optimize=True)


def write_android_vectors() -> None:
    (APP_RES / "drawable").mkdir(parents=True, exist_ok=True)
    (APP_RES / "mipmap-anydpi-v26").mkdir(parents=True, exist_ok=True)

    (APP_RES / "drawable/ic_launcher_background.xml").write_text(
        """<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="#FAF6F1"
        android:pathData="M0,0h108v108h-108z" />
</vector>
""",
        encoding="utf-8",
    )

    (APP_RES / "drawable/ic_launcher_foreground.xml").write_text(
        """<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="#A31621"
        android:pathData="M34,25H63L75,37V83H34Z" />
    <path
        android:fillColor="#6E0E16"
        android:pathData="M63,25V37H75Z" />
    <path
        android:fillColor="#FAF6F1"
        android:pathData="M34,55h41v4h-41z" />
    <path
        android:fillColor="#E0FAF6F1"
        android:pathData="M42,67h25v3.5h-25z" />
    <path
        android:fillColor="#C7FAF6F1"
        android:pathData="M42,74.5h16v3.5h-16z" />
</vector>
""",
        encoding="utf-8",
    )

    (APP_RES / "drawable/ic_launcher_monochrome.xml").write_text(
        """<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="#000000"
        android:fillType="evenOdd"
        android:pathData="M34,25H63V37H75V55H34ZM34,59H75V83H34ZM42,67V70.5H67V67ZM42,74.5V78H58V74.5Z" />
    <path
        android:fillColor="#000000"
        android:pathData="M65,25L75,35H65Z" />
</vector>
""",
        encoding="utf-8",
    )

    (APP_RES / "drawable/ic_notification.xml").write_text(
        """<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24">
    <path
        android:fillColor="#FFFFFF"
        android:fillType="evenOdd"
        android:pathData="M6,2H14V7H19V11.5H6ZM6,13H19V22H6ZM9,16V17.5H16V16ZM9,19V20.5H13.5V19Z" />
    <path
        android:fillColor="#FFFFFF"
        android:pathData="M15,2L19,6H15Z" />
</vector>
""",
        encoding="utf-8",
    )

    adaptive_xml = """<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />
</adaptive-icon>
"""
    (APP_RES / "mipmap-anydpi-v26/ic_launcher.xml").write_text(adaptive_xml, encoding="utf-8")
    (APP_RES / "mipmap-anydpi-v26/ic_launcher_round.xml").write_text(adaptive_xml, encoding="utf-8")


def export_mipmaps() -> None:
    densities = {
        "mipmap-mdpi": 48,
        "mipmap-hdpi": 72,
        "mipmap-xhdpi": 96,
        "mipmap-xxhdpi": 144,
        "mipmap-xxxhdpi": 192,
    }
    icon_svg = DESIGN / "icon/play_icon_512.svg"
    for folder, size in densities.items():
        img = render_svg(icon_svg, size, size)
        dest_dir = APP_RES / folder
        dest_dir.mkdir(parents=True, exist_ok=True)
        img.save(dest_dir / "ic_launcher.webp", format="WEBP", lossless=True)
        img.save(dest_dir / "ic_launcher_round.webp", format="WEBP", lossless=True)


def export_store_and_site_assets() -> None:
    play_icon = render_svg(DESIGN / "icon/play_icon_512.svg", 512, 512)
    feature = render_svg(DESIGN / "graphics/feature_graphic.svg", 1024, 500)
    og = render_svg(DESIGN / "graphics/og_social.svg", 1200, 630)

    exports = DESIGN / "exports"
    exports.mkdir(parents=True, exist_ok=True)
    play_icon.save(exports / "play_icon_512.png", format="PNG", optimize=True)
    save_rgb_no_alpha(feature, exports / "feature_graphic_1024x500.png")
    save_rgb_no_alpha(og, exports / "og_social_1200x630.png")

    for locale in ("en-US", "bn-BD"):
        gfx_dir = PLAY_LISTINGS / locale / "graphics"
        (gfx_dir / "icon").mkdir(parents=True, exist_ok=True)
        (gfx_dir / "feature-graphic").mkdir(parents=True, exist_ok=True)
        play_icon.save(gfx_dir / "icon/icon.png", format="PNG", optimize=True)
        save_rgb_no_alpha(feature, gfx_dir / "feature-graphic/feature-graphic.png")

    if SITE_PUBLIC.exists() or True:
        SITE_PUBLIC.mkdir(parents=True, exist_ok=True)
        save_rgb_no_alpha(og, SITE_PUBLIC / "og-image.png")
        play_icon.resize((180, 180), Image.Resampling.LANCZOS).save(SITE_PUBLIC / "apple-touch-icon.png")
        play_icon.resize((32, 32), Image.Resampling.LANCZOS).save(SITE_PUBLIC / "favicon-32x32.png")
        play_icon.resize((16, 16), Image.Resampling.LANCZOS).save(SITE_PUBLIC / "favicon-16x16.png")
        play_icon.resize((48, 48), Image.Resampling.LANCZOS).save(SITE_PUBLIC / "favicon.ico", format="ICO", sizes=[(16, 16), (32, 32), (48, 48)])
        shutil.copy2(DESIGN / "icon/play_icon_512.svg", SITE_PUBLIC / "icon.svg")
        badge = DESIGN / "badges/google-play-badge.png"
        if badge.exists():
            shutil.copy2(badge, SITE_PUBLIC / "google-play-badge.png")


def main() -> None:
    write_android_vectors()
    export_mipmaps()
    export_store_and_site_assets()
    print("Exported all RougePDF assets.")


if __name__ == "__main__":
    main()
