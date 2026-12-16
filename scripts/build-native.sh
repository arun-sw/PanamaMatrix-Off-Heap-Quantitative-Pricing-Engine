#!/usr/bin/env sh
set -eu
cd "$(dirname "$0")/.."
mkdir -p target/native
case "$(uname -s)" in
  Darwin) set -- -dynamiclib -fPIC -o target/native/libpanama_math.dylib ;;
  Linux) set -- -shared -fPIC -o target/native/libpanama_math.so ;;
  *) echo "Use build-native.ps1 on Windows." >&2; exit 1 ;;
esac
"${CC:-cc}" -std=c11 -O2 -Wall -Wextra -Werror -ffp-contract=off "$@" native/panama_math.c
