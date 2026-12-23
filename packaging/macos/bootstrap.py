#!/usr/bin/env python3
"""Fetch the pinned tools (toolchain.toml) which build the macOS files on Linux, verifying SHA-256.

    python3 packaging/macos/bootstrap.py macos-arm64 build/macos-tools

Writes tools.json with absolute paths into the output directory. Gradle reads it.
Runs on Linux x86_64. Requires Python 3.12+ and no packages.

Based on tools/bootstrap.py of https://github.com/Foadsf/floss-macos-gui-mwe (MIT License,
see licenses/FLOSS_MACOS_GUI_MWE_LICENSE.txt).
"""
from __future__ import annotations

import hashlib
import json
import platform
import shutil
import sys
import tarfile
import tomllib
import urllib.request
from pathlib import Path

TARGETS = ("macos-arm64", "macos-x64")


def host() -> str:
    # Not Windows: jlink creates no links for the license files there, so the runtime would be incomplete.
    if platform.system() != "Linux" or platform.machine() != "x86_64":
        sys.exit(f"The macOS files can be built on Linux x86_64 or on a Mac, not on {platform.system()} {platform.machine()}")
    return "linux-x86_64"


def sha256(path: Path) -> str:
    with open(path, "rb") as f:
        return hashlib.file_digest(f, "sha256").hexdigest()


def fetch(name: str, spec: dict, tools: Path) -> Path:
    # The checksum is part of the name, therefore a changed pin never uses old files.
    dest = tools / f"{name}-{spec['sha256'][:12]}"
    wanted = dest / spec["path"]
    if dest.exists():
        print(f"  {name}: {wanted} (present)")
        return wanted
    archive = tools / "downloads" / spec["url"].rsplit("/", 1)[-1]
    archive.parent.mkdir(parents=True, exist_ok=True)
    if not archive.exists() or sha256(archive) != spec["sha256"]:
        print(f"  downloading {spec['url']}", flush=True)
        req = urllib.request.Request(spec["url"], headers={"User-Agent": "mylibrelab-build"})
        with urllib.request.urlopen(req, timeout=300) as r, open(archive, "wb") as f:
            shutil.copyfileobj(r, f)
    got = sha256(archive)
    if got != spec["sha256"]:
        archive.unlink()
        sys.exit(f"{name}: SHA-256 mismatch\n  expected {spec['sha256']}\n  got      {got}")
    unpacked = tools / f"{dest.name}.tmp"
    shutil.rmtree(unpacked, ignore_errors=True)
    with tarfile.open(archive) as t:
        t.extractall(unpacked, filter="data")
    if not (unpacked / spec["path"]).exists():
        sys.exit(f"{name}: {spec['path']} is missing in {archive.name}")
    unpacked.rename(dest)
    archive.unlink()
    print(f"  {name}: {wanted}")
    return wanted


def main() -> None:
    if len(sys.argv) != 3 or sys.argv[1] not in TARGETS:
        sys.exit(f"usage: bootstrap.py <{'|'.join(TARGETS)}> <output directory>")
    target, tools = sys.argv[1], Path(sys.argv[2]).resolve()
    spec = tomllib.loads((Path(__file__).resolve().parent / "toolchain.toml").read_text(encoding="utf-8"))
    h = host()
    print(f"macOS tools for {target} on {h}")
    found = {
        "jdkVersion": spec["jdk"]["version"],
        "jlink": str(fetch(f"jdk-{h}", spec["jdk"][h], tools)),
        "jmods": str(fetch(f"jdk-{target}", spec["jdk"][target], tools)),
        "rcodesign": str(fetch("rcodesign", spec["rcodesign"][h], tools)),
    }
    (tools / "tools.json").write_text(json.dumps(found, indent=2), encoding="utf-8")


if __name__ == "__main__":
    main()
