#!/usr/bin/env python3
"""Check a finished macOS file of createMonolith without a Mac.

    python3 packaging/macos/verify_monolith.py <file> <macos-arm64|macos-x64>

Reads the file itself, not the directories it was built from. It can not start the file: only
acceptance_macos.sh on a real Mac proves that macOS accepts and runs it.
Exit status is non-zero on any failure. Requires Python 3.11+ and no packages.

Follows tests/verify_dist.py of https://github.com/Foadsf/floss-macos-gui-mwe (MIT License,
see licenses/FLOSS_MACOS_GUI_MWE_LICENSE.txt).
"""
from __future__ import annotations

import hashlib
import io
import re
import sys
import tarfile
import zipfile
import zlib
from pathlib import Path

import macho

SYSTEM_LIBRARIES = ("/usr/lib/", "/System/Library/")
failures: list[str] = []


def check(cond: bool, what: str) -> None:
    print(f"  [{'ok' if cond else 'FAIL'}] {what}")
    if not cond:
        failures.append(what)


def find_payload(data: bytes) -> bytes | None:
    """The tar.gz in the launcher. Its SHA-256 is next to it as text, see packaging/monolith/main.go."""
    hashes = set(re.findall(rb"(?<![0-9a-f])[0-9a-f]{64}(?=\n)", data))
    for start in re.finditer(rb"\x1f\x8b\x08\x00\x00\x00\x00\x00\x00\xff", data):
        unzip, pos = zlib.decompressobj(31), start.start()
        try:
            while not unzip.eof and pos < len(data):
                unzip.decompress(data[pos: pos + (1 << 20)])
                pos += 1 << 20
        except zlib.error:
            continue
        payload = data[start.start(): min(pos, len(data)) - len(unzip.unused_data)]
        if unzip.eof and hashlib.sha256(payload).hexdigest().encode() in hashes:
            return payload
    return None


def verify_launcher(name: str, data: bytes, arch: str) -> None:
    print(f"Launcher {name}")
    parts = macho.slices(data)
    check([s.arch for s in parts] == [arch], f"Mach-O for {arch} only: {[s.arch for s in parts]}")
    for s in parts:
        check(s.signature is not None and s.signature.valid, "signed, the digests of all pages match")
        check(s.signature is not None and s.signature.identifier == name, f"signed with the identifier {name}")
        foreign = [d for d in s.dylibs if not d.startswith(SYSTEM_LIBRARIES)]
        check(bool(s.dylibs) and not foreign, f"links libraries of macOS only: {', '.join(s.dylibs)}")


def verify_runtime(files: dict[str, tuple[int, bytes]], arch: str) -> None:
    print("Java runtime")
    native = {n: macho.slices(d) for n, (_, d) in files.items() if n.startswith("runtime/")}
    native = {n: s for n, s in native.items() if s}
    needed = {"runtime/bin/java", "runtime/lib/libjli.dylib", "runtime/lib/server/libjvm.dylib",
              "runtime/lib/libawt_lwawt.dylib", "runtime/lib/libosxapp.dylib"}
    check(needed <= native.keys(), f"{len(native)} native files, with java, the virtual machine and the window system")
    wrong = [n for n, s in native.items() if [p.arch for p in s] != [arch]]
    check(not wrong, f"all native files are for {arch} {wrong or ''}")
    foreign = [n for n, (_, d) in files.items() if n.startswith("runtime/") and d[:4] == b"\x7fELF"]
    check(not foreign, f"no native files of Linux {foreign or ''}")
    broken = [n for n, s in native.items() if not (s[0].signature and s[0].signature.valid and s[0].signature.certificate)]
    teams = {s[0].signature.team for s in native.values() if s[0].signature}
    check(not broken, f"all native files have the untouched signature of the JDK, team {', '.join(sorted(teams))} {broken or ''}")
    locked = [n for n in native if not files[n][0] & 0o111]
    check(not locked, f"all native files are executable {locked or ''}")
    check("runtime/lib/modules" in files, "module image")
    check(any(n.startswith("runtime/legal/java.base/") and d.strip() for n, (_, d) in files.items()), "license files")


def verify_app(files: dict[str, tuple[int, bytes]], arch: str) -> None:
    print("Application")
    check(any(re.fullmatch(r"lib/mylibrelab-application-.*\.jar", n) for n in files), "application JAR")
    check("elements/CircuitElements/Boolean/AND/bin/AND.class" in files, "compiled elements")
    check(any(n.startswith("elements/Drivers/") and n.endswith(".class") for n in files), "compiled drivers")
    check("MyLibreLab.icns" in files, "icon")
    libs: dict[str, list[macho.Slice]] = {}
    for name, (_, data) in files.items():
        if name.startswith("runtime/"):
            continue
        if data[:4] == b"PK\x03\x04":
            with zipfile.ZipFile(io.BytesIO(data)) as z:
                libs.update({f"{name}!{n}": macho.slices(z.read(n)) for n in z.namelist()})
        else:
            libs[name] = macho.slices(data)
    libs = {n: s for n, s in libs.items() if s}
    for name, parts in libs.items():
        text = ", ".join(f"{s.arch} {'signed' if s.signature else 'unsigned'}" for s in parts)
        print(f"    {name.split('/')[-1] if '!' not in name else name.split('!')[0] + ' ' + name.rsplit('/', 1)[-1]}: {text}")
    usable = [n for n, parts in libs.items() if arch in [s.arch for s in parts]]
    check(bool(usable), f"{len(usable)} native libraries of the JARs support {arch}")
    # macOS kills a process on Apple Silicon which loads unsigned code. Intel accepts it.
    refused = [n for n, parts in libs.items() for s in parts
               if s.arch == arch and (s.signature is None and arch == "arm64" or s.signature and not s.signature.valid)]
    check(not refused, f"macOS accepts the signatures of these libraries {refused or ''}")


def main() -> None:
    if len(sys.argv) != 3 or sys.argv[2] not in ("macos-arm64", "macos-x64"):
        sys.exit("usage: verify_monolith.py <file> <macos-arm64|macos-x64>")
    path, arch = Path(sys.argv[1]), {"macos-arm64": "arm64", "macos-x64": "x86_64"}[sys.argv[2]]
    data = path.read_bytes()
    verify_launcher(path.name, data, arch)
    payload = find_payload(data)
    check(payload is not None, "payload matches its SHA-256")
    if payload is not None:
        with tarfile.open(fileobj=io.BytesIO(payload)) as t:
            files = {m.name: (m.mode, t.extractfile(m).read()) for m in t if m.isfile()}
        verify_runtime(files, arch)
        verify_app(files, arch)
    if failures:
        sys.exit(f"{len(failures)} check(s) failed")
    print(f"all checks passed. NOT started: only a Mac can prove that {path.name} runs.")


if __name__ == "__main__":
    main()
