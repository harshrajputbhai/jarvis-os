#!/usr/bin/env sh
set -eu

for f in app/src/main/assets/tokens/dark.json \
         app/src/main/assets/tokens/amoled.json \
         app/src/main/assets/atoms/home_atoms.json; do
  if [ ! -f "$f" ]; then
    echo "ERROR: missing asset $f" >&2
    exit 1
  fi
  if [ ! -s "$f" ]; then
    echo "ERROR: empty asset $f" >&2
    exit 1
  fi
done

grep -q '"id"' app/src/main/assets/tokens/dark.json
grep -q '"id"' app/src/main/assets/tokens/amoled.json
grep -q '"atoms"' app/src/main/assets/atoms/home_atoms.json

echo "Asset validation passed for tokens and home_atoms.json."
