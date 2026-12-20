#!/usr/bin/env python3
"""Verify internal links and referenced local assets in a built static site directory."""

from __future__ import annotations

import sys
from html.parser import HTMLParser
from pathlib import Path
from urllib.parse import urlparse


class LinkParser(HTMLParser):
    def __init__(self) -> None:
        super().__init__()
        self.refs: list[str] = []

    def handle_starttag(self, tag: str, attrs: list[tuple[str, str | None]]) -> None:
        attr_map = dict(attrs)
        for key in ("href", "src"):
            val = attr_map.get(key)
            if val:
                self.refs.append(val)


def main() -> int:
    if len(sys.argv) != 2:
        print(f"Usage: {sys.argv[0]} <dist-dir>", file=sys.stderr)
        return 2
    dist = Path(sys.argv[1]).resolve()
    if not dist.exists():
        print(f"Dist dir not found: {dist}", file=sys.stderr)
        return 1

    errors: list[str] = []
    html_files = sorted(dist.rglob("*.html"))
    for html_file in html_files:
        parser = LinkParser()
        parser.feed(html_file.read_text(encoding="utf-8"))
        for ref in parser.refs:
            if ref.startswith(("#", "mailto:", "tel:", "data:", "http://", "https://")):
                continue
            parsed = urlparse(ref)
            clean_path = parsed.path
            if not clean_path:
                continue
            if clean_path.startswith("/"):
                # Support optional project subpath like /RougePDF/...
                rel = clean_path.lstrip("/")
                candidates = [dist / rel, dist / rel / "index.html"]
                if "/" in rel:
                    after_base = rel.split("/", 1)[1]
                    candidates.extend([dist / after_base, dist / after_base / "index.html"])
            else:
                candidates = [html_file.parent / clean_path, html_file.parent / clean_path / "index.html"]
            if not any(c.exists() for c in candidates):
                errors.append(f"{html_file.relative_to(dist)} -> broken local ref: {ref}")

    if errors:
        print("Link check FAILED:")
        for e in errors[:50]:
            print(f"  - {e}")
        return 1
    print(f"Link check PASSED across {len(html_files)} HTML pages.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
