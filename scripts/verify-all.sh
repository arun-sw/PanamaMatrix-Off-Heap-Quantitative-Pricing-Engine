#!/usr/bin/env sh
# Clean build, native integration tests, and optional short benchmark smoke run.
set -eu
cd "$(dirname "$0")/.."
case "$(uname -s)" in
  Darwin) library="$PWD/target/native/libpanama_math.dylib" ;;
  Linux) library="$PWD/target/native/libpanama_math.so" ;;
  *) echo "Use verify-all.ps1 on Windows." >&2; exit 1 ;;
esac
case "${1:-}" in
  ""|--smoke) ;;
  *) echo "Usage: $0 [--smoke]" >&2; exit 2 ;;
esac
java_cmd=java
if [ -n "${JAVA_HOME:-}" ]; then java_cmd="$JAVA_HOME/bin/java"; fi
"$java_cmd" -version
mvn -version
if [ -d target ]; then mvn clean; fi
./scripts/build-native.sh
mvn "-Dpanama.native.path=$library" verify
if [ "${1:-}" = "--smoke" ]; then
  "$java_cmd" --add-modules=jdk.incubator.vector -jar target/PanamaMatrix-1.0.0.jar DotBenchmark -wi 1 -i 1 -w 100ms -r 100ms -f 1 -foe true
  "$java_cmd" --add-modules=jdk.incubator.vector -jar target/PanamaMatrix-1.0.0.jar NativeTransferBenchmark "-p" "libraryPath=$library" -wi 1 -i 1 -w 100ms -r 100ms -f 1 -foe true
fi
