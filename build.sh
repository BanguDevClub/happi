#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT_DIR"

. "$ROOT_DIR/scripts/env.sh"

VARIANT="debug"
CLEAN=false

usage() {
    cat <<'EOF'
Usage: ./build.sh [debug|release|bundle] [--clean]

  debug    Build the debug APK (default).
  release  Build the minified release APK signed with the key configured in .env.
  bundle   Build the release Android App Bundle (.aab).
  --clean  Remove previous build outputs before building.

Configure the local environment once with ./scripts/configure.sh.
EOF
}

for arg in "$@"; do
    case "$arg" in
        debug|release|bundle) VARIANT="$arg" ;;
        --clean) CLEAN=true ;;
        -h|--help) usage; exit 0 ;;
        *) usage >&2; exit 2 ;;
    esac
done

if [[ "$CLEAN" == true ]]; then
    ./gradlew clean
fi

case "$VARIANT" in
    debug)
        ./gradlew :app:assembleDebug
        echo
        echo "APK: app/build/outputs/apk/debug/app-debug.apk"
        ;;
    release)
        ./gradlew :app:assembleRelease
        echo
        echo "Release output:"
        find app/build/outputs/apk/release -maxdepth 1 -type f -name '*.apk' -print 2>/dev/null || true
        if [[ -z "${HAPPI_KEYSTORE_PATH:-}" || ! -f "${HAPPI_KEYSTORE_PATH}" ]]; then
            echo
            echo "WARNING: .env has no usable signing configuration; this release APK is unsigned and cannot be installed." >&2
            echo "Run './scripts/configure.sh' once, then rebuild." >&2
        fi
        ;;
    bundle)
        ./gradlew :app:bundleRelease
        echo
        echo "AAB: app/build/outputs/bundle/release/app-release.aab"
        ;;
esac
