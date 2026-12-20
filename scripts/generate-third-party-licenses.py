#!/usr/bin/env python3
"""Generate THIRD_PARTY_LICENSES.md from AboutLibraries JSON and bundled OFL font license files."""

from __future__ import annotations

import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent


def main() -> int:
    json_path = ROOT / "app/src/main/res/raw/aboutlibraries.json"
    if not json_path.exists():
        print(f"Missing {json_path}; run ./gradlew :app:verifyLicenseCompliance first.", file=sys.stderr)
        return 1

    data = json.loads(json_path.read_text(encoding="utf-8"))
    libs = sorted(data.get("libraries", []), key=lambda x: (x.get("name") or "").lower())
    licenses_map = data.get("licenses", {})

    lines = [
        "# Third-Party Open-Source Notices",
        "",
        "Generated from `app/src/main/res/raw/aboutlibraries.json` and bundled font license files.",
        "",
        "## Bundled OFL Fonts",
        "- Plus Jakarta Sans (`design/fonts/PlusJakartaSans-OFL.txt`) — SIL Open Font License 1.1",
        "- Noto Sans Bengali (`design/fonts/NotoSansBengali-OFL.txt`) — SIL Open Font License 1.1",
        "",
        "## Android & JVM Dependencies",
        "",
        "| Library | Version | License(s) |",
        "| --- | --- | --- |",
    ]
    for lib in libs:
        name = lib.get("name") or lib.get("uniqueId", "unknown")
        ver = lib.get("artifactVersion") or ""
        lic_ids = lib.get("licenses") or []
        lic_names = []
        for lid in lic_ids:
            entry = licenses_map.get(lid) if isinstance(licenses_map, dict) else None
            lic_names.append(entry.get("name", lid) if isinstance(entry, dict) else lid)
        lic_str = ", ".join(lic_names) if lic_names else "See artifact notice"
        lines.append(f"| {name} | {ver} | {lic_str} |")

    lines.extend([
        "",
        "## Apache-2.0 NOTICE Note",
        "Dependencies licensed under Apache License 2.0 (including PdfBox-Android `com.tom-roush:pdfbox-android` and AndroidX libraries) retain their upstream copyright and NOTICE declarations.",
        "BouncyCastle (`bcprov-jdk15to18`, `bcpkix-jdk15to18`, `bcutil-jdk15to18`) is pulled transitively by PdfBox-Android under the MIT-equivalent Bouncy Castle License.",
        "",
    ])

    out = ROOT / "THIRD_PARTY_LICENSES.md"
    out.write_text("\n".join(lines), encoding="utf-8")
    print(f"Wrote {out.relative_to(ROOT)} ({len(libs)} libraries).")
    return 0


if __name__ == "__main__":
    sys.exit(main())
