#!/usr/bin/env sh
set -eu

OUT="REPO_BUNDLE.txt"
: > "$OUT"

find app .github gradle scripts -maxdepth 6 -type f \
  ! -path '*/build/*' \
  ! -path '*/.gradle/*' \
  ! -name 'gradle-wrapper.jar' | sort | while IFS= read -r file; do
  echo "============================================================" >> "$OUT"
  echo "FILE: $file" >> "$OUT"
  echo "============================================================" >> "$OUT"
  cat "$file" >> "$OUT"
  echo "" >> "$OUT"
  echo "" >> "$OUT"
done

echo "Exported bundle to $OUT ($(wc -l < "$OUT") lines)."
