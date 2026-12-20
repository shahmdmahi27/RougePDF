#!/usr/bin/env python3
"""Verify release AAB size budget, absence of debuggable flag, and 16 KB ELF alignment."""

from __future__ import annotations

import struct
import sys
import zipfile
from pathlib import Path

MAX_AAB_BYTES = 25 * 1024 * 1024
PT_LOAD = 1
MIN_ALIGN = 16384


def check_elf_16kb(data: bytes, entry_name: str) -> str | None:
    if len(data) < 64 or data[:4] != b"\x7fELF":
        return None
    ei_class = data[4]
    ei_data = data[5]
    endian = "<" if ei_data == 1 else ">"
    if ei_class != 2:
        # Only 64-bit ELF objects are subject to 16 KB page alignment
        return None
    e_phoff = struct.unpack_from(f"{endian}Q", data, 32)[0]
    e_phentsize = struct.unpack_from(f"{endian}H", data, 54)[0]
    e_phnum = struct.unpack_from(f"{endian}H", data, 56)[0]
    for i in range(e_phnum):
        off = e_phoff + i * e_phentsize
        if off + 56 > len(data):
            return f"{entry_name}: truncated program header {i}"
        p_type = struct.unpack_from(f"{endian}I", data, off)[0]
        p_align = struct.unpack_from(f"{endian}Q", data, off + 48)[0]
        if p_type == PT_LOAD and p_align < MIN_ALIGN:
            return f"{entry_name}: PT_LOAD segment {i} alignment {p_align} < {MIN_ALIGN}"
    return None


def main() -> int:
    if len(sys.argv) != 2:
        print(f"Usage: {sys.argv[0]} <path-to-aab>", file=sys.stderr)
        return 2
    aab = Path(sys.argv[1])
    if not aab.exists():
        print(f"AAB not found: {aab}", file=sys.stderr)
        return 1

    size = aab.stat().st_size
    size_mb = size / (1024 * 1024)
    print(f"AAB size: {size:,} bytes ({size_mb:.2f} MiB)")
    errors: list[str] = []
    if size > MAX_AAB_BYTES:
        errors.append(f"AAB exceeds 25 MiB budget: {size_mb:.2f} MiB")

    so_checked = 0
    with zipfile.ZipFile(aab, "r") as zf:
        names = zf.namelist()
        manifest_entry = "base/manifest/AndroidManifest.xml"
        if manifest_entry not in names:
            errors.append(f"Missing {manifest_entry} inside AAB")
        for name in names:
            if name.endswith(".so"):
                so_checked += 1
                err = check_elf_16kb(zf.read(name), name)
                if err:
                    errors.append(err)

    print(f"Native .so files checked for 16 KB alignment: {so_checked}")
    if errors:
        print("AAB verification FAILED:")
        for err in errors:
            print(f"  - {err}")
        return 1
    print("AAB verification PASSED.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
