#!/usr/bin/env python3
"""Scan repository source, UI strings, store listings, and website for anti-slop violations."""

from __future__ import annotations

import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent

BANNED_WORDS = [
    "seamless",
    "unleash",
    "elevate",
    "cutting-edge",
    "revolutionize",
    "game-changer",
    "supercharge",
    "next-level",
    "empower",
    "lorem ipsum",
]

CODE_MARKERS = [
    r"\bTODO\b",
    r"\bFIXME\b",
]

# Unicode emoji ranges (covers emoticons, symbols, pictographs, dingbats, flags)
EMOJI_RE = re.compile(
    "["
    "\U0001F300-\U0001F5FF"
    "\U0001F600-\U0001F64F"
    "\U0001F680-\U0001F6FF"
    "\U0001F700-\U0001F77F"
    "\U0001F780-\U0001F7FF"
    "\U0001F800-\U0001F8FF"
    "\U0001F900-\U0001F9FF"
    "\U0001FA00-\U0001FAFF"
    "\u2600-\u26FF"
    "\u2700-\u27BF"
    "]+"
)

CODE_DIRS = ["app/src", "pdf-engine/src", "core-ads/src", "core-billing/src", "site/src"]
COPY_DIRS = [
    "app/src/main/res/values",
    "app/src/main/res/values-bn",
    "app/src/main/play/listings",
    "site/src",
]
EXTENSIONS = {".kt", ".xml", ".astro", ".ts", ".js", ".mjs", ".css", ".html", ".md", ".txt"}


def iter_files(rel_dirs: list[str]):
    for rel in rel_dirs:
        base = ROOT / rel
        if not base.exists():
            continue
        for p in sorted(base.rglob("*")):
            if not p.is_file():
                continue
            if p.suffix.lower() not in EXTENSIONS:
                continue
            yield p


def main() -> int:
    errors: list[str] = []

    for p in iter_files(CODE_DIRS):
        text = p.read_text(encoding="utf-8", errors="ignore")
        rel = p.relative_to(ROOT)
        for lineno, line in enumerate(text.splitlines(), 1):
            for pat in CODE_MARKERS:
                if re.search(pat, line):
                    errors.append(f"{rel}:{lineno}: forbidden marker matching {pat}")

    for p in iter_files(COPY_DIRS):
        text = p.read_text(encoding="utf-8", errors="ignore")
        rel = p.relative_to(ROOT)
        for lineno, line in enumerate(text.splitlines(), 1):
            lower = line.lower()
            for word in BANNED_WORDS:
                if re.search(rf"\b{re.escape(word)}\b", lower):
                    errors.append(f"{rel}:{lineno}: banned word '{word}'")
            if EMOJI_RE.search(line):
                errors.append(f"{rel}:{lineno}: emoji found in UI/copy/site file")

    if errors:
        print("Anti-slop check FAILED:")
        for e in errors:
            print(f"  - {e}")
        return 1

    print("Anti-slop check PASSED.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
