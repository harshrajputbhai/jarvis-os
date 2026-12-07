#!/usr/bin/env sh
set -eu

kotlin_files=$(find app/src -type f -name '*.kt' | sort)
count=0
issues=0

for f in $kotlin_files; do
  count=$((count + 1))
  if ! grep -q '^package com\.jarvis\.os' "$f"; then
    echo "WARN: missing expected package header in $f"
    issues=$((issues + 1))
  fi
  open_braces=$(sed "s/\"[^\"]*\"//g" "$f" | tr -cd "{" | wc -c)
  close_braces=$(sed "s/\"[^\"]*\"//g" "$f" | tr -cd "}" | wc -c)
  if [ "$open_braces" -ne "$close_braces" ]; then
    echo "ERROR: unbalanced braces ({=$open_braces, }=$close_braces) in $f"
    issues=$((issues + 1))
  fi
done

echo "Scanned $count Kotlin files; found $issues issue(s)."
if [ "$issues" -gt 0 ]; then
  exit 1
fi
