#!/usr/bin/env bash
set -euo pipefail
IFS=$'\n\t'
umask 077

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
ENV_FILE="$ROOT_DIR/.env"
KEYSTORE_DIR="$ROOT_DIR/keystores"
DEFAULT_KEYSTORE="$KEYSTORE_DIR/happi-release.jks"
DEFAULT_ALIAS="happi-release"
DEFAULT_DNAME="CN=Happi, OU=Mobile, O=BanguDevClub, L=Rio de Janeiro, ST=RJ, C=BR"
TMP_DIR="$(mktemp -d)"
STAGING_PATH=""
ENV_TEMP=""
LOCAL_PROPS_TEMP=""
trap 'rm -rf "$TMP_DIR"; [[ -n "${STAGING_PATH:-}" ]] && rm -f "$STAGING_PATH"; [[ -n "${ENV_TEMP:-}" ]] && rm -f "$ENV_TEMP"; [[ -n "${LOCAL_PROPS_TEMP:-}" ]] && rm -f "$LOCAL_PROPS_TEMP"' EXIT
chmod 700 "$TMP_DIR"

MODE="interactive"

info() { printf '%s\n' "$*"; }
warn() { printf 'warning: %s\n' "$*" >&2; }
die() { printf 'error: %s\n' "$*" >&2; exit 1; }

usage() {
    cat <<'EOF'
Usage: scripts/configure.sh [--ci] [--help]

Interactive setup for the local Happi build configuration.

It writes the single local configuration file .env (mode 600), generates a
signing keystore when needed, and can rotate the signing key.

Options:
  --ci     Non-interactive mode for automation. Requires HAPPI_KEYSTORE_PATH,
           HAPPI_KEYSTORE_PASSWORD, HAPPI_KEY_ALIAS and HAPPI_KEY_PASSWORD in
           the environment. Never generates or rotates a key.
  --help   Show this help.

Environment used in --ci mode:
  JAVA_HOME, ANDROID_HOME, ADB, ANDROID_SERIAL (all optional)
  HAPPI_KEYSTORE_PATH, HAPPI_KEYSTORE_PASSWORD,
  HAPPI_KEY_ALIAS, HAPPI_KEY_PASSWORD (required)

Key rotation warning: replacing the signing key breaks direct APK updates for
apps already signed with the old key. On Google Play, use Play App Signing key
rotation in Play Console instead of replacing a published signing key blindly.
EOF
}

while [[ $# -gt 0 ]]; do
    case "$1" in
        --ci) MODE="ci" ;;
        --help|-h) usage; exit 0 ;;
        *) die "unknown option: $1 (use --help)" ;;
    esac
    shift
done

if [[ "$MODE" == "interactive" ]]; then
    # Load existing values without executing the file.
    # shellcheck source=env.sh
    . "$SCRIPT_DIR/env.sh"
fi

validate_value() {
    local name="$1" value="$2"
    [[ "$value" != *"'"* ]] || die "$name must not contain a single quote."
    [[ "$value" != *$'\n'* ]] || die "$name must not contain a newline."
}

quote_env() {
    printf "'%s'" "$1"
}

read_value() {
    local label="$1" default="${2:-}" value
    if [[ -n "$default" ]]; then
        printf '%s [%s]: ' "$label" "$default" >&2
    else
        printf '%s: ' "$label" >&2
    fi
    IFS= read -r value || true
    printf '%s' "${value:-$default}"
}

read_secret() {
    local label="$1" value
    printf '%s: ' "$label" >&2
    IFS= read -r -s value || true
    printf '\n' >&2
    printf '%s' "$value"
}

read_confirm() {
    local label="$1" default="$2" answer suffix
    if [[ "$default" == "y" ]]; then suffix="[Y/n]"; else suffix="[y/N]"; fi
    printf '%s %s ' "$label" "$suffix" >&2
    IFS= read -r answer || true
    answer="${answer:-$default}"
    [[ "$answer" == [Yy]* ]]
}

generate_password() {
    if command -v openssl >/dev/null 2>&1; then
        openssl rand -base64 48 | tr -d '\n'
    else
        head -c 64 /dev/urandom | base64 | tr -d '\n'
    fi
}

write_password_file() {
    local file="$1" value="$2"
    printf '%s\n' "$value" > "$file"
    chmod 600 "$file"
}

detect_java_home() {
    local candidate java_bin resolved
    if [[ -n "${JAVA_HOME:-}" && -x "${JAVA_HOME}/bin/java" ]]; then
        printf '%s' "$JAVA_HOME"
        return 0
    fi
    java_bin="$(command -v java 2>/dev/null || true)"
    if [[ -n "$java_bin" ]]; then
        resolved="$(readlink -f "$java_bin" 2>/dev/null || printf '%s' "$java_bin")"
        candidate="$(cd "$(dirname "$resolved")/.." && pwd)"
        if [[ -x "$candidate/bin/java" ]]; then
            printf '%s' "$candidate"
        fi
    fi
}

detect_android_home() {
    local sdk_from_props="" candidate
    local candidates=()

    if [[ -f "$ROOT_DIR/local.properties" ]]; then
        sdk_from_props="$(sed -n 's/^sdk\.dir=//p' "$ROOT_DIR/local.properties" | head -n1)"
    fi
    [[ -n "$sdk_from_props" ]] && candidates+=("$sdk_from_props")
    [[ -n "${ANDROID_HOME:-}" ]] && candidates+=("$ANDROID_HOME")
    [[ -n "${ANDROID_SDK_ROOT:-}" ]] && candidates+=("$ANDROID_SDK_ROOT")
    candidates+=("$HOME/Android/Sdk" "/opt/android-sdk")

    for candidate in "${candidates[@]}"; do
        if [[ -n "$candidate" && -d "$candidate" ]]; then
            printf '%s' "$candidate"
            return 0
        fi
    done
}

detect_adb() {
    local existing="${1:-}" android_home="${2:-}"
    if [[ -n "$existing" && -x "$existing" ]]; then
        printf '%s' "$existing"
    elif [[ -n "$android_home" && -x "$android_home/platform-tools/adb" ]]; then
        printf '%s' "$android_home/platform-tools/adb"
    elif command -v adb >/dev/null 2>&1; then
        command -v adb
    fi
}

detect_serial() {
    local adb_bin="$1"
    [[ -n "$adb_bin" && -x "$adb_bin" ]] || return 0
    "$adb_bin" devices 2>/dev/null | awk 'NR > 1 && $2 == "device" { print $1; exit }'
}

validate_java_home() {
    local java_home="$1"
    [[ -n "$java_home" ]] || die "JAVA_HOME is required."
    [[ -x "$java_home/bin/java" ]] || die "No executable found at JAVA_HOME/bin/java: $java_home"
    [[ -x "$java_home/bin/keytool" ]] || die "No keytool found in JAVA_HOME: $java_home"
    "$java_home/bin/java" -version >/dev/null 2>&1 || die "JAVA_HOME/bin/java is not runnable: $java_home"
    local version
    version="$("$java_home/bin/java" -version 2>&1 | head -n1)"
    case "$version" in
        *\"21.*|*\"2[2-9].*) ;;
        *) warn "Happi targets JDK 21; detected: $version" ;;
    esac
}

validate_android_home() {
    local android_home="$1"
    [[ -n "$android_home" ]] || die "ANDROID_HOME is required."
    [[ -d "$android_home" ]] || die "ANDROID_HOME is not a directory: $android_home"
    [[ -d "$android_home/platforms" ]] || warn "No platforms directory in ANDROID_HOME: $android_home"
    [[ -d "$android_home/platforms/android-37.2" ]] || warn "Android SDK Platform 37.2 was not found in $android_home/platforms."
    [[ -d "$android_home/build-tools/36.0.0" ]] || warn "Android Build-Tools 36.0.0 was not found in $android_home/build-tools."
}

validate_adb() {
    local adb_path="${1:-}"
    if [[ -n "$adb_path" ]]; then
        [[ -x "$adb_path" ]] || die "ADB is not executable: $adb_path"
    else
        warn "ADB was not found; scripts/reinstall.sh will not work until it is configured."
    fi
}

validate_keystore() {
    local keystore="$1" store_password="$2" alias="$3"
    local pass_file="$TMP_DIR/validate.pass"
    write_password_file "$pass_file" "$store_password"
    "$KEYTOOL" -list -keystore "$keystore" -storepass:file "$pass_file" -alias "$alias" >/dev/null 2>&1
}

keystore_fingerprint() {
    local keystore="$1" store_password="$2" alias="$3"
    local pass_file="$TMP_DIR/fingerprint.pass"
    write_password_file "$pass_file" "$store_password"
    "$KEYTOOL" -list -v -keystore "$keystore" -storepass:file "$pass_file" -alias "$alias" 2>/dev/null \
        | sed -n 's/.*SHA256: //p' \
        | head -n1
}

archive_signing_material() {
    local old_keystore="$1" old_env="$2"
    local archive_root="$KEYSTORE_DIR/archive"
    mkdir -p "$archive_root"
    chmod 700 "$KEYSTORE_DIR" "$archive_root"
    local archive_dir
    archive_dir="$(mktemp -d "$archive_root/$(date -u +%Y%m%d-%H%M%S).XXXXXX")"
    chmod 700 "$archive_dir"
    if [[ -n "$old_keystore" && -f "$old_keystore" ]]; then
        cp -p "$old_keystore" "$archive_dir/$(basename "$old_keystore")"
        chmod 600 "$archive_dir/$(basename "$old_keystore")"
    fi
    if [[ -f "$old_env" ]]; then
        cp -p "$old_env" "$archive_dir/.env"
        chmod 600 "$archive_dir/.env"
    fi
    info "Previous signing material archived at $archive_dir"
}

create_keystore() {
    local target="$1" alias="$2" dname="$3"
    local staging="${target}.new.$$"
    local store_file="$TMP_DIR/store.pass"
    local key_file="$TMP_DIR/key.pass"

    STAGING_PATH="$staging"

    [[ -n "$dname" ]] || die "Certificate distinguished name is required."
    mkdir -p "$(dirname "$target")"
    write_password_file "$store_file" "$CFG_STORE_PASSWORD"
    write_password_file "$key_file" "$CFG_KEY_PASSWORD"

    rm -f "$staging"
    info "Generating RSA-4096 signing key (SHA256withRSA, PKCS#12)..."
    "$KEYTOOL" -genkeypair \
        -keystore "$staging" \
        -storetype PKCS12 \
        -storepass:file "$store_file" \
        -keypass:file "$key_file" \
        -alias "$alias" \
        -keyalg RSA \
        -keysize 4096 \
        -sigalg SHA256withRSA \
        -validity 10000 \
        -dname "$dname" </dev/null >/dev/null

    chmod 600 "$staging"
    validate_keystore "$staging" "$CFG_STORE_PASSWORD" "$alias" \
        || die "Generated keystore could not be validated."
    mv -f "$staging" "$target"
    STAGING_PATH=""
    chmod 600 "$target"
    info "Keystore written: $target"
}

write_local_properties() {
    local android_home="$1"
    [[ -n "$android_home" ]] || return 0
    local tmp="$ROOT_DIR/local.properties.tmp.$$"
    LOCAL_PROPS_TEMP="$tmp"
    {
        printf '# Generated from .env by scripts/configure.sh. Do not edit.\n'
        printf 'sdk.dir=%s\n' "$android_home"
    } > "$tmp"
    chmod 600 "$tmp"
    mv -f "$tmp" "$ROOT_DIR/local.properties"
    LOCAL_PROPS_TEMP=""
    chmod 600 "$ROOT_DIR/local.properties"
}

write_env() {
    local tmp="$ENV_FILE.tmp.$$"
    ENV_TEMP="$tmp"
    {
        printf '# Generated by scripts/configure.sh. Do not commit; contains signing secrets.\n'
        printf '# Local source of truth for scripts/env.sh and Gradle release signing.\n'
        if [[ -n "$CFG_JAVA_HOME" ]]; then
            printf 'JAVA_HOME=%s\n' "$(quote_env "$CFG_JAVA_HOME")"
        fi
        if [[ -n "$CFG_ANDROID_HOME" ]]; then
            printf 'ANDROID_HOME=%s\n' "$(quote_env "$CFG_ANDROID_HOME")"
        fi
        if [[ -n "$CFG_ADB" ]]; then
            printf 'ADB=%s\n' "$(quote_env "$CFG_ADB")"
        fi
        if [[ -n "$CFG_ANDROID_SERIAL" ]]; then
            printf 'ANDROID_SERIAL=%s\n' "$(quote_env "$CFG_ANDROID_SERIAL")"
        fi
        printf 'HAPPI_KEYSTORE_PATH=%s\n' "$(quote_env "$CFG_KEYSTORE_PATH")"
        printf 'HAPPI_KEYSTORE_PASSWORD=%s\n' "$(quote_env "$CFG_STORE_PASSWORD")"
        printf 'HAPPI_KEY_ALIAS=%s\n' "$(quote_env "$CFG_KEY_ALIAS")"
        printf 'HAPPI_KEY_PASSWORD=%s\n' "$(quote_env "$CFG_KEY_PASSWORD")"
    } > "$tmp"
    chmod 600 "$tmp"
    mv -f "$tmp" "$ENV_FILE"
    ENV_TEMP=""
    chmod 600 "$ENV_FILE"
}

if [[ "$MODE" == "ci" ]]; then
    CFG_JAVA_HOME="${JAVA_HOME:-}"
    CFG_ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
    CFG_ADB="${ADB:-}"
    CFG_ANDROID_SERIAL="${ANDROID_SERIAL:-}"
    CFG_KEYSTORE_PATH="${HAPPI_KEYSTORE_PATH:-}"
    CFG_STORE_PASSWORD="${HAPPI_KEYSTORE_PASSWORD:-}"
    CFG_KEY_ALIAS="${HAPPI_KEY_ALIAS:-}"
    CFG_KEY_PASSWORD="${HAPPI_KEY_PASSWORD:-}"

    [[ -n "$CFG_KEYSTORE_PATH" ]] || die "HAPPI_KEYSTORE_PATH is required in --ci mode."
    [[ -n "$CFG_STORE_PASSWORD" ]] || die "HAPPI_KEYSTORE_PASSWORD is required in --ci mode."
    [[ -n "$CFG_KEY_ALIAS" ]] || die "HAPPI_KEY_ALIAS is required in --ci mode."
    [[ -n "$CFG_KEY_PASSWORD" ]] || die "HAPPI_KEY_PASSWORD is required in --ci mode."
    [[ -f "$CFG_KEYSTORE_PATH" ]] || die "Keystore not found: $CFG_KEYSTORE_PATH"
    validate_value "HAPPI_KEYSTORE_PATH" "$CFG_KEYSTORE_PATH"
    validate_value "HAPPI_KEYSTORE_PASSWORD" "$CFG_STORE_PASSWORD"
    validate_value "HAPPI_KEY_ALIAS" "$CFG_KEY_ALIAS"
    validate_value "HAPPI_KEY_PASSWORD" "$CFG_KEY_PASSWORD"
    [[ -n "$CFG_JAVA_HOME" ]] && validate_java_home "$CFG_JAVA_HOME"
    [[ -n "$CFG_ANDROID_HOME" ]] && validate_android_home "$CFG_ANDROID_HOME"
    validate_adb "$CFG_ADB"

    KEYTOOL="${CFG_JAVA_HOME:+$CFG_JAVA_HOME/bin/keytool}"
    if [[ -z "$KEYTOOL" || ! -x "$KEYTOOL" ]]; then
        KEYTOOL="$(command -v keytool || true)"
    fi
    [[ -n "$KEYTOOL" && -x "$KEYTOOL" ]] || die "keytool is required in --ci mode."
    validate_keystore "$CFG_KEYSTORE_PATH" "$CFG_STORE_PASSWORD" "$CFG_KEY_ALIAS" \
        || die "Could not open keystore with the supplied password and alias."

    write_env
    write_local_properties "$CFG_ANDROID_HOME"
    info "Configuration written to $ENV_FILE (mode 600)."
    exit 0
fi

info "Happi configuration"
info "Configuration file: $ENV_FILE"
info ""

CFG_JAVA_HOME="$(read_value "JAVA_HOME" "$(detect_java_home)")"
validate_value "JAVA_HOME" "$CFG_JAVA_HOME"
validate_java_home "$CFG_JAVA_HOME"

CFG_ANDROID_HOME="$(read_value "ANDROID_HOME" "$(detect_android_home)")"
validate_value "ANDROID_HOME" "$CFG_ANDROID_HOME"
validate_android_home "$CFG_ANDROID_HOME"

CFG_ADB="$(read_value "ADB" "$(detect_adb "${ADB:-}" "$CFG_ANDROID_HOME")")"
validate_value "ADB" "$CFG_ADB"
validate_adb "$CFG_ADB"

CFG_ANDROID_SERIAL="$(read_value "ANDROID_SERIAL (optional, blank for automatic)" "${ANDROID_SERIAL:-$(detect_serial "$CFG_ADB")}")"
validate_value "ANDROID_SERIAL" "$CFG_ANDROID_SERIAL"

KEYTOOL="$CFG_JAVA_HOME/bin/keytool"
OLD_KEYSTORE="${HAPPI_KEYSTORE_PATH:-}"
OLD_ALIAS="${HAPPI_KEY_ALIAS:-}"
OLD_STORE_PASSWORD="${HAPPI_KEYSTORE_PASSWORD:-}"
OLD_KEY_PASSWORD="${HAPPI_KEY_PASSWORD:-}"

CFG_KEYSTORE_PATH="$(read_value "Keystore path" "${OLD_KEYSTORE:-$DEFAULT_KEYSTORE}")"
validate_value "HAPPI_KEYSTORE_PATH" "$CFG_KEYSTORE_PATH"

CFG_GENERATE=false
CFG_STORE_PASSWORD="$OLD_STORE_PASSWORD"
CFG_KEY_PASSWORD="$OLD_KEY_PASSWORD"
CFG_KEY_ALIAS="$OLD_ALIAS"
HAS_EXISTING_CREDS=false

if [[ -f "$CFG_KEYSTORE_PATH" && -n "$OLD_STORE_PASSWORD" && -n "$OLD_ALIAS" ]]; then
    if validate_keystore "$CFG_KEYSTORE_PATH" "$OLD_STORE_PASSWORD" "$OLD_ALIAS"; then
        HAS_EXISTING_CREDS=true
    fi
fi

if [[ -f "$CFG_KEYSTORE_PATH" ]]; then
    if [[ "$HAS_EXISTING_CREDS" == true ]]; then
        if read_confirm "Rotate signing key now? This changes the APK signature." n; then
            info ""
            warn "Rotating the signing key breaks direct APK updates for apps signed with the old key."
            warn "Users must uninstall the old app. With Play App Signing, rotate the upload key in Play Console."
            printf 'Type ROTATE to confirm: ' >&2
            IFS= read -r confirmation || true
            [[ "$confirmation" == "ROTATE" ]] || die "Key rotation cancelled."
            archive_signing_material "$OLD_KEYSTORE" "$ENV_FILE"
            CFG_GENERATE=true
        fi
    else
        warn "An existing keystore was found, but its credentials are not available in .env."
        if read_confirm "Generate a new key and archive the existing keystore?" y; then
            archive_signing_material "$CFG_KEYSTORE_PATH" "$ENV_FILE"
            CFG_GENERATE=true
        else
            CFG_KEY_ALIAS="$(read_value "Existing key alias" "${OLD_ALIAS:-$DEFAULT_ALIAS}")"
            validate_value "HAPPI_KEY_ALIAS" "$CFG_KEY_ALIAS"
            CFG_STORE_PASSWORD="$(read_secret "Existing keystore password")"
            [[ -n "$CFG_STORE_PASSWORD" ]] || die "Keystore password cannot be empty."
            validate_value "HAPPI_KEYSTORE_PASSWORD" "$CFG_STORE_PASSWORD"
            CFG_KEY_PASSWORD="$(read_secret "Existing key password (blank = keystore password)")"
            CFG_KEY_PASSWORD="${CFG_KEY_PASSWORD:-$CFG_STORE_PASSWORD}"
            validate_value "HAPPI_KEY_PASSWORD" "$CFG_KEY_PASSWORD"
            validate_keystore "$CFG_KEYSTORE_PATH" "$CFG_STORE_PASSWORD" "$CFG_KEY_ALIAS" \
                || die "Could not open the existing keystore with those credentials."
        fi
    fi
else
    if [[ -n "$OLD_KEYSTORE" && "$OLD_KEYSTORE" != "$CFG_KEYSTORE_PATH" ]]; then
        warn "The configured keystore path changed; a new key will be generated."
        archive_signing_material "$OLD_KEYSTORE" "$ENV_FILE"
    fi
    CFG_GENERATE=true
fi

if [[ "$CFG_GENERATE" == true ]]; then
    CFG_KEY_ALIAS="$(read_value "Key alias" "${OLD_ALIAS:-$DEFAULT_ALIAS}")"
    validate_value "HAPPI_KEY_ALIAS" "$CFG_KEY_ALIAS"
    CERT_DNAME="$(read_value "Certificate distinguished name" "$DEFAULT_DNAME")"
    CFG_STORE_PASSWORD="$(generate_password)"
    CFG_KEY_PASSWORD="$CFG_STORE_PASSWORD"
    create_keystore "$CFG_KEYSTORE_PATH" "$CFG_KEY_ALIAS" "$CERT_DNAME"
else
    [[ -n "$CFG_KEY_ALIAS" ]] || CFG_KEY_ALIAS="$DEFAULT_ALIAS"
    validate_value "HAPPI_KEY_ALIAS" "$CFG_KEY_ALIAS"
    [[ -n "$CFG_STORE_PASSWORD" ]] || die "Missing HAPPI_KEYSTORE_PASSWORD."
    [[ -n "$CFG_KEY_PASSWORD" ]] || CFG_KEY_PASSWORD="$CFG_STORE_PASSWORD"
    validate_value "HAPPI_KEYSTORE_PASSWORD" "$CFG_STORE_PASSWORD"
    validate_value "HAPPI_KEY_PASSWORD" "$CFG_KEY_PASSWORD"
    validate_keystore "$CFG_KEYSTORE_PATH" "$CFG_STORE_PASSWORD" "$CFG_KEY_ALIAS" \
        || die "Could not open $CFG_KEYSTORE_PATH with the existing alias."
fi

write_env
write_local_properties "$CFG_ANDROID_HOME"

FINGERPRINT="$(keystore_fingerprint "$CFG_KEYSTORE_PATH" "$CFG_STORE_PASSWORD" "$CFG_KEY_ALIAS")"
info ""
info "Configuration written to $ENV_FILE (mode 600)."
info "Keystore: $CFG_KEYSTORE_PATH"
info "Alias: $CFG_KEY_ALIAS"
[[ -n "$FINGERPRINT" ]] && info "Certificate SHA-256: $FINGERPRINT"
info ""
info "Back up .env and the keystore in a secure location. They are ignored by git."
info "Next: ./scripts/validate.sh   (or ./build.sh debug|release)"
