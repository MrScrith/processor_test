#!/usr/bin/env bash
# Build the emulator and run each ROM test under tests/.
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
TEST_ROOT="$SCRIPT_DIR/tests"
JAR="$SCRIPT_DIR/processor_test.jar"
OUTPUT="$(mktemp)"
trap 'rm -f "$OUTPUT"' EXIT

"$SCRIPT_DIR/build.sh"

shopt -s nullglob
test_dirs=("$TEST_ROOT"/*/)

if [ "${#test_dirs[@]}" -eq 0 ]; then
  echo "No test cases found under $TEST_ROOT." >&2
  exit 1
fi

for test_dir in "${test_dirs[@]}"; do
  test_name="$(basename "$test_dir")"
  for required_file in osrom.dat usrrom.dat expected.txt; do
    if [ ! -f "$test_dir/$required_file" ]; then
      echo "Test '$test_name' is missing $required_file." >&2
      exit 1
    fi
  done

  expected="$(cat "$test_dir/expected.txt")"
  if [ -z "$expected" ] || [[ "$expected" == *$'\n'* ]]; then
    echo "Test '$test_name' must have a single-line expected.txt." >&2
    exit 1
  fi

  java -jar "$JAR" \
    -osrom "$test_dir/osrom.dat" \
    -usrrom "$test_dir/usrrom.dat" >"$OUTPUT" 2>&1 &
  process_id=$!
  elapsed=0
  while kill -0 "$process_id" 2>/dev/null; do
    if [ "$elapsed" -ge 10 ]; then
      kill "$process_id" 2>/dev/null || :
      wait "$process_id" 2>/dev/null || :
      echo "Test '$test_name' timed out after 10 seconds." >&2
      cat "$OUTPUT" >&2
      exit 1
    fi
    sleep 1
    elapsed=$((elapsed + 1))
  done

  if ! wait "$process_id"; then
    echo "Test '$test_name' failed with a non-zero exit status." >&2
    cat "$OUTPUT" >&2
    exit 1
  fi

  actual="$(grep '^pycpu{' "$OUTPUT" | tail -n 1 || :)"
  if [ "$actual" != "$expected" ] || ! grep -Fxq "CPU is halted." "$OUTPUT"; then
    echo "Test '$test_name' did not match its expected result." >&2
    echo "Expected: $expected" >&2
    echo "Actual:   ${actual:-<no CPU state found>}" >&2
    cat "$OUTPUT" >&2
    exit 1
  fi

  echo "PASS $test_name"
done
