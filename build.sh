#!/usr/bin/env bash
# Compile the processor emulator. Works on macOS and Linux.
# Requires a JDK on PATH (javac). Java 8 or newer.
set -euo pipefail

cd "$(dirname "$0")"

if ! command -v javac >/dev/null 2>&1; then
  echo "javac was not found. Install a JDK and make sure it is on PATH." >&2
  exit 1
fi

mkdir -p out
find java/src -name '*.java' | sort > out/sources.txt

if [ ! -s out/sources.txt ]; then
  echo "No Java sources found under java/src." >&2
  exit 1
fi

javac -encoding UTF-8 -d out @out/sources.txt
rm -f out/sources.txt

echo "Compiled to out/"
echo "Run with: java -cp out com.realityshards.Main"
