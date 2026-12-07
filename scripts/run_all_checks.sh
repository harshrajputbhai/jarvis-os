#!/usr/bin/env sh
set -eu

echo "[1/5] Verifying repository layout..."
sh scripts/verify_repo_layout.sh

echo "[2/5] Validating JSON assets..."
sh scripts/validate_assets.sh

echo "[3/5] Checking Kotlin structural syntax..."
sh scripts/check_kotlin_syntax.sh

echo "[4/5] Generating REPO_INDEX.md..."
sh scripts/generate_repo_index.sh

echo "[5/5] Exporting REPO_BUNDLE.txt..."
sh scripts/export_repo_bundle.sh

echo "All pre-push checks and bundle export completed successfully."
