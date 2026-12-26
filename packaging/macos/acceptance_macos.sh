#!/bin/bash
# Starts a finished macOS file on a real Mac. It builds nothing and opens no window.
#
#   bash packaging/macos/acceptance_macos.sh <file> <arm64|x86_64>
#
# Follows tests/acceptance_macos.sh of https://github.com/Foadsf/floss-macos-gui-mwe (MIT License,
# see licenses/FLOSS_MACOS_GUI_MWE_LICENSE.txt).
set -uo pipefail
BIN="$(cd "$(dirname "$1")" && pwd)/$(basename "$1")"
ARCH="$2"

fail=0
ok()  { echo "  [ok]   $*"; }
bad() { echo "  [FAIL] $*"; fail=$((fail + 1)); }
# try <name> <command...>
try() { local what="$1" out; shift; if out=$("$@" 2>&1); then ok "$what"; else bad "$what"; fi; [ -z "$out" ] || echo "$out" | sed 's/^/     /'; }

echo "== This Mac"
sw_vers
[ "$(uname -m)" = "$ARCH" ] && ok "processor $ARCH" || bad "processor $(uname -m), expected $ARCH"

echo "== Launcher"
chmod +x "$BIN"
[ "$(lipo -archs "$BIN")" = "$ARCH" ] && ok "lipo: $ARCH" || bad "lipo: $(lipo -archs "$BIN")"
try "codesign accepts the signature" codesign --verify --strict --verbose=2 "$BIN"
try "--version" "$BIN" --version
try "--verify" "$BIN" --verify

echo "== Java runtime"
CACHE="$(mktemp -d)/cache"
try "--extract-only" env MYLIBRELAB_CACHE_DIR="$CACHE" "$BIN" --extract-only
JAVA="$CACHE/runtime/bin/java"
try "codesign accepts java" codesign --verify --strict "$JAVA"
try "codesign accepts the virtual machine" codesign --verify --strict "$CACHE/runtime/lib/server/libjvm.dylib"
try "java starts" "$JAVA" -version
try "java reads its modules" "$JAVA" --describe-module java.desktop

echo
if [ "$fail" -eq 0 ]; then echo "ACCEPTANCE PASSED"; else echo "ACCEPTANCE FAILED: $fail check(s)"; fi
exit "$fail"
