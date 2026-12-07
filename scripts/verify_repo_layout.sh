#!/usr/bin/env sh
set -eu

required_paths="
settings.gradle.kts
build.gradle.kts
app/build.gradle.kts
app/proguard-rules.pro
app/src/main/AndroidManifest.xml
app/src/main/res/values/strings.xml
app/src/main/assets/tokens/dark.json
app/src/main/assets/tokens/amoled.json
app/src/main/assets/atoms/home_atoms.json
app/src/main/java/com/jarvis/os/MainActivity.kt
app/src/main/java/com/jarvis/os/ui/screens/Phase0ShellScreen.kt
app/src/main/java/com/jarvis/os/ui/screens/Phase1AiConsoleSection.kt
app/src/main/java/com/jarvis/os/ui/screens/Phase2DailyWorkspaceSection.kt
app/src/main/java/com/jarvis/os/ui/screens/Phase3To6ModulesSection.kt
app/src/main/java/com/jarvis/os/services/storage/PersistentStorageEngine.kt
.github/workflows/android-ci.yml
"

missing=0
for p in $required_paths; do
  if [ ! -e "$p" ]; then
    echo "MISSING: $p"
    missing=$((missing + 1))
  fi
done

if [ "$missing" -ne 0 ]; then
  echo "Repository layout check failed with $missing missing item(s)." >&2
  exit 1
fi

echo "Repository layout check passed: all core files and assets present."
