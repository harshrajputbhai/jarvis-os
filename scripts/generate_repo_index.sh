#!/usr/bin/env sh
set -eu

OUT_FILE="REPO_INDEX.md"
{
  echo "# JARVIS OS — Repository File Index"
  echo ""
  echo "Generated on: $(date -u '+%Y-%m-%d %H:%M:%S UTC')"
  echo ""
  echo "## Tracked / Project Files"
  find app .github gradle scripts -maxdepth 6 -type f \
    ! -path '*/build/*' \
    ! -path '*/.gradle/*' | sort | sed 's/^/- `/' | sed 's/$/`/'
} > "$OUT_FILE"

echo "Wrote $OUT_FILE with $(grep -c '^- `' "$OUT_FILE") files."
