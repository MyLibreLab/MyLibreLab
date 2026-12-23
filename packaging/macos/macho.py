"""Mach-O inspection: processors, linked libraries and code signatures.

Based on tools/macpack/macho.py of https://github.com/Foadsf/floss-macos-gui-mwe (MIT License,
see licenses/FLOSS_MACOS_GUI_MWE_LICENSE.txt). The check of the signatures is new.
"""
from __future__ import annotations

import hashlib
import struct
from dataclasses import dataclass, field

MH_MAGIC_64 = 0xFEEDFACF
FAT_MAGIC = 0xCAFEBABE
CPU_NAMES = {0x01000007: "x86_64", 0x0100000C: "arm64", 7: "i386", 18: "ppc", 0x01000012: "ppc64"}
THIN_MAGICS = (b"\xcf\xfa\xed\xfe", b"\xce\xfa\xed\xfe", b"\xfe\xed\xfa\xce", b"\xfe\xed\xfa\xcf")

LC_LOAD_DYLIB = 0x0C
LC_LOAD_WEAK_DYLIB = 0x80000018
LC_REEXPORT_DYLIB = 0x8000001F
LC_LAZY_LOAD_DYLIB = 0x20
LC_LOAD_UPWARD_DYLIB = 0x80000023
LC_CODE_SIGNATURE = 0x1D
DYLIB_COMMANDS = {LC_LOAD_DYLIB, LC_LOAD_WEAK_DYLIB, LC_REEXPORT_DYLIB, LC_LAZY_LOAD_DYLIB, LC_LOAD_UPWARD_DYLIB}

CSMAGIC_CODEDIRECTORY = 0xFADE0C02
CSMAGIC_BLOBWRAPPER = 0xFADE0B01
DIGESTS = {1: hashlib.sha1, 2: hashlib.sha256, 3: hashlib.sha256, 4: hashlib.sha384}


@dataclass
class Signature:
    identifier: str
    team: str  # empty for an ad-hoc signature
    certificate: bool
    valid: bool  # the digests of all pages match the content


@dataclass
class Slice:
    arch: str
    dylibs: list[str] = field(default_factory=list)
    signature: Signature | None = None


def _text(data: bytes, off: int) -> str:
    return data[off: data.index(b"\0", off)].decode()


def _signature(data: bytes, off: int) -> Signature | None:
    """Reads the signature and compares the digest of each page, as the kernel of macOS does."""
    _magic, _length, count = struct.unpack_from(">3I", data, off)
    result, certificate = None, False
    for i in range(count):
        blob = off + struct.unpack_from(">2I", data, off + 12 + 8 * i)[1]
        magic, length = struct.unpack_from(">2I", data, blob)
        if magic == CSMAGIC_BLOBWRAPPER:
            certificate = length > 8
        if magic != CSMAGIC_CODEDIRECTORY:
            continue
        version, _flags, hashes, ident, _special, pages, limit = struct.unpack_from(">7I", data, blob + 8)
        size, kind, _platform, shift = struct.unpack_from("4B", data, blob + 36)
        page, first = 1 << shift, blob + hashes
        valid = pages == (limit + page - 1) // page and limit <= off and all(
            DIGESTS[kind](data[p * page: min((p + 1) * page, limit)]).digest()[:size]
            == data[first + p * size: first + (p + 1) * size]
            for p in range(pages))
        team = struct.unpack_from(">I", data, blob + 48)[0] if version >= 0x20200 else 0
        result = Signature(_text(data, blob + ident), _text(data, blob + team) if team else "", False,
                           valid and (result is None or result.valid))
    if result:
        result.certificate = certificate
    return result


def parse_thin(data: bytes) -> Slice:
    magic, cputype, _subtype, _filetype, ncmds = struct.unpack_from("<5I", data, 0)
    if magic != MH_MAGIC_64:  # 32 bit or PowerPC: no supported macOS loads it
        order = ">" if data[:2] == b"\xfe\xed" else "<"
        cputype = struct.unpack_from(f"{order}I", data, 4)[0]
        return Slice(CPU_NAMES.get(cputype, f"cpu{cputype:#x}"))
    s = Slice(CPU_NAMES.get(cputype, f"cpu{cputype:#x}"))
    off = 32
    for _ in range(ncmds):
        cmd, cmdsize = struct.unpack_from("<2I", data, off)
        if cmd in DYLIB_COMMANDS:
            s.dylibs.append(_text(data, off + struct.unpack_from("<I", data, off + 8)[0]))
        elif cmd == LC_CODE_SIGNATURE:
            s.signature = _signature(data, struct.unpack_from("<I", data, off + 8)[0])
        off += cmdsize
    return s


def slices(data: bytes) -> list[Slice]:
    """All processors of a Mach-O file, or an empty list for another kind of file."""
    if data[:4] in THIN_MAGICS:
        return [parse_thin(data)]
    if len(data) >= 8 and struct.unpack_from(">I", data, 0)[0] == FAT_MAGIC:
        n = struct.unpack_from(">I", data, 4)[0]
        if n <= 20:  # Java classes have the same magic number, followed by their version (45 or more)
            parts = [struct.unpack_from(">5I", data, 8 + 20 * i) for i in range(n)]
            return [parse_thin(data[offset: offset + size]) for _cpu, _sub, offset, size, _align in parts]
    return []
