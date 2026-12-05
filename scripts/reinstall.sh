#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT_DIR"

. "$ROOT_DIR/scripts/env.sh"

ADB="${ADB:-adb}"
PACKAGE="com.cassiofernando.happi.debug"
ACTIVITY="com.cassiofernando.happi.debug/com.cassiofernando.happi.MainActivity"

if ! command -v "$ADB" >/dev/null 2>&1 && [[ ! -x "$ADB" ]]; then
    echo "adb was not found. Install platform-tools or set ADB in .env." >&2
    exit 1
fi

if ! "$ADB" get-state >/dev/null 2>&1; then
    echo "No Android device or emulator is connected." >&2
    exit 1
fi

"$ADB" uninstall "$PACKAGE" >/dev/null 2>&1 || true
./gradlew :app:installDebug
"$ADB" shell am force-stop "$PACKAGE"
"$ADB" shell am start -n "$ACTIVITY" >/dev/null
echo "Happi reinstalled and launched."
