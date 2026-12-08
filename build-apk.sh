#!/usr/bin/env bash
# CatGram X (DelightReza/CatGram-X) local build, rootless, Linux x86_64.
# Everything installs in ~/.local (no sudo required).
#
# Usage:
#   bash build-apk.sh --setup    Install JDK, Android SDK, Rust, configure project
#   bash build-apk.sh --build    Build arm64 FOSS release APK (default)
#   bash build-apk.sh --debug    Build arm64 FOSS debug APK
#   bash build-apk.sh --verify   Verify setup
#   bash build-apk.sh --clean    Stop Gradle daemons
#
# Environment variables:
#   TGX_DIR        Path to CatGram X checkout (default: current directory)
#   TGX_TOOLS      Tools directory (default: ~/.local)
#   TGX_WORKERS    Max Gradle workers (default: 4)
#   TGX_BUILD_MODE Build mode: foss or google (default: foss)
#   TELEGRAM_API_ID  Telegram API ID (default: 33273244)
#   TELEGRAM_API_HASH Telegram API Hash (default: d4f8cfeef42399d9d6e0d914fc4b61e8)
#   ANDROID_KEYSTORE_FILE  Path to keystore .jks file (default: ~/raza/my-release-key.jks)
#   ANDROID_KEYSTORE_BASE64  Base64 encoded keystore (alternative to file)

set -uo pipefail

# Default configuration
TGX_DIR="${TGX_DIR:-$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)}"
TGX_TOOLS="${TGX_TOOLS:-$HOME/.local}"
JDK_DIR="$TGX_TOOLS/jdk-25"
SDK_DIR="$TGX_TOOLS/Android/Sdk"
JDK_URL="https://api.adoptium.net/v3/binary/latest/25/ga/linux/x64/jdk/hotspot/normal/eclipse"
RUST_VERSION="1.99.1"
RUST_TARGETS="aarch64-linux-android,armv7-linux-androideabi,i686-linux-android,x86_64-linux-android"
WORKERS="${TGX_WORKERS:-4}"
BUILD_MODE="${TGX_BUILD_MODE:-foss}"

# Files to backup and restore after build
BACKUP_FILES=(
    "gradle.properties"
    "keystore.properties"
    "release-keystore.jks"
    "app/google-services.json"
)

# Keystore configuration
KEYSTORE_FILE="${ANDROID_KEYSTORE_FILE:-}"
KEYSTORE_BASE64="${ANDROID_KEYSTORE_BASE64:-}"
KEYSTORE_PASSWORD="${ANDROID_KEYSTORE_PASSWORD:-}"
KEY_ALIAS="${ANDROID_KEY_ALIAS:-}"
KEY_PASSWORD="${ANDROID_KEY_PASSWORD:-}"

# Colors
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
CYAN='\033[0;36m'
NC='\033[0m'

log_info() { echo -e "${CYAN}[INFO]${NC} $*"; }
log_warn() { echo -e "${YELLOW}[WARN]${NC} $*"; }
log_error() { echo -e "${RED}[ERROR]${NC} $*"; }
log_success() { echo -e "${GREEN}[SUCCESS]${NC} $*"; }

die() { log_error "$*"; exit 1; }

# Backup files before build
backup_files() {
    local backup_dir="$TGX_DIR/.build-backup"
    mkdir -p "$backup_dir"
    for file in "${BACKUP_FILES[@]}"; do
        local src="$TGX_DIR/$file"
        if [[ -f "$src" ]]; then
            cp "$src" "$backup_dir/$file" 2>/dev/null && log_info "Backed up $file"
        else
            # Create empty marker to indicate file didn't exist
            touch "$backup_dir/$file.missing" 2>/dev/null
            log_info "Noted missing $file (will be removed after build)"
        fi
    done
}

# Restore files after build
restore_files() {
    local backup_dir="$TGX_DIR/.build-backup"
    if [[ ! -d "$backup_dir" ]]; then
        log_warn "No backup directory found at $backup_dir"
        return 0
    fi
    for file in "${BACKUP_FILES[@]}"; do
        local backup="$backup_dir/$file"
        local missing_marker="$backup_dir/$file.missing"
        local target="$TGX_DIR/$file"
        if [[ -f "$backup" ]]; then
            mv "$backup" "$target" && log_info "Restored $file"
        elif [[ -f "$missing_marker" ]]; then
            rm -f "$target" "$missing_marker" && log_info "Removed generated $file"
        fi
    done
    rmdir "$backup_dir" 2>/dev/null || true
}

# Check platform
check_platform() {
    [[ "$(uname -s)" = "Linux" ]] && [[ "$(uname -m)" = "x86_64" ]] || die "This script requires x86_64 Linux."
}

# Check system resources
check_resources() {
    local avail_kb free_kb
    avail_kb=$(awk '/MemAvailable/ {print $2}' /proc/meminfo)
    free_kb=$(df -Pk "$HOME" | awk 'NR==2 {print $4}')
    log_info "Available RAM: $((avail_kb/1024/1024)) GB, free disk: $((free_kb/1024/1024)) GB, CPUs: $(nproc)"
    [[ "$avail_kb" -lt $((8*1024*1024)) ]] && log_warn "Under 8 GB RAM available; build may be slow or killed."
    [[ "$free_kb" -lt $((15*1024*1024)) ]] && die "Less than 15 GB free disk space required."
}

# Check required tools
check_tools() {
    local missing=()
    for t in git wget make sed python3 unzip curl; do
        command -v "$t" >/dev/null 2>&1 || missing+=("$t")
    done
    command -v git-lfs >/dev/null 2>&1 || missing+=("git-lfs")
    if [[ ${#missing[@]} -gt 0 ]]; then
        log_warn "Missing tools: ${missing[*]}"
        log_warn "Install them (e.g., apt install ${missing[*]}) or provide binaries in \$PATH."
    fi
}

# Set up environment variables
use_env() {
    [[ -x "$JDK_DIR/bin/java" ]] || die "JDK not installed. Run --setup first."
    [[ -d "$SDK_DIR" ]] || die "Android SDK not found. Run --setup first."

    export JAVA_HOME="$JDK_DIR"
    export ANDROID_HOME="$SDK_DIR"
    export ANDROID_SDK_ROOT="$SDK_DIR"
    export GRADLE_USER_HOME="$TGX_TOOLS/gradle"
    export ANDROID_USER_HOME="$TGX_TOOLS/android-home"

    # Gradle opts matching project's gradle.properties
    export GRADLE_OPTS="${GRADLE_OPTS:--Xmx8g -Dkotlin.daemon.jvm.options=-Xmx8g -Dfile.encoding=UTF-8}"

    # Keep all caches inside tools folder
    mkdir -p "$GRADLE_USER_HOME" "$ANDROID_USER_HOME" "$TGX_TOOLS/bin"

    # Add SDK tools to PATH
    export PATH="$JAVA_HOME/bin:$SDK_DIR/cmdline-tools/latest/bin:$SDK_DIR/platform-tools:$TGX_TOOLS/bin:$PATH"

    # Rust environment
    export RUSTUP_HOME="${RUSTUP_HOME:-$HOME/.rustup}"
    export CARGO_HOME="${CARGO_HOME:-$HOME/.cargo}"
    export PATH="$CARGO_HOME/bin:$PATH"
}

# Install JDK 25 (Temurin)
install_jdk() {
    if [[ -x "$JDK_DIR/bin/java" ]]; then
        log_info "JDK 25 already at $JDK_DIR"
        "$JDK_DIR/bin/java" -version
        return 0
    fi
    log_info "Downloading JDK 25 (Temurin) into $JDK_DIR"
    mkdir -p "$TGX_TOOLS"
    local tmp; tmp="$(mktemp)"
    curl -fL "$JDK_URL" -o "$tmp" || die "JDK download failed"
    mkdir -p "$JDK_DIR"
    tar -xzf "$tmp" -C "$JDK_DIR" --strip-components=1 || die "JDK unpack failed"
    rm -f "$tmp"
    "$JDK_DIR/bin/java" -version
    log_success "JDK 25 installed"
}

# Install Rust with Android targets
install_rust() {
    if ! command -v rustup >/dev/null 2>&1; then
        log_info "Installing rustup"
        curl --proto '=https' --tlsv1.2 -sSf https://sh.rustup.rs | sh -s -- -y
        # shellcheck disable=SC1091
        source "$HOME/.cargo/env"
    fi

    # Ensure RUSTUP_HOME is set
    if [[ -z "${RUSTUP_HOME:-}" ]]; then
        export RUSTUP_HOME="${RUSTUP_HOME:-$HOME/.rustup}"
    fi
    if [[ -z "${CARGO_HOME:-}" ]]; then
        export CARGO_HOME="${CARGO_HOME:-$HOME/.cargo}"
    fi

    log_info "Installing Rust $RUST_VERSION with Android targets + rust-src"
    rustup toolchain install "$RUST_VERSION" --profile minimal --component rust-src --target "$RUST_TARGETS"

    # Verify
    local toolchain; toolchain=$(find "$RUSTUP_HOME/toolchains" -maxdepth 1 -name "$RUST_VERSION-*" | head -n 1)
    [[ -n "$toolchain" ]] || die "Rust $RUST_VERSION not found in $RUSTUP_HOME/toolchains"
    local installed; installed=$("$toolchain/bin/rustc" --version | cut -d ' ' -f 2)
    [[ "$installed" = "$RUST_VERSION" ]] || die "rustc $installed instead of $RUST_VERSION"
    for target in ${RUST_TARGETS//,/ }; do
        [[ -d "$toolchain/lib/rustlib/$target" ]] || die "Target $target not found in $toolchain"
    done
    [[ -d "$toolchain/lib/rustlib/src/rust/library" ]] || die "rust-src not found in $toolchain"
    log_success "Rust $RUST_VERSION installed with targets: $RUST_TARGETS"
}

# Write keystore properties (matches workflow: keystore.file in local.properties points to keystore.properties file)
write_keystore() {
    local keystore_file="$TGX_DIR/release-keystore.jks"
    local keystore_props="$TGX_DIR/keystore.properties"
    local src_keystore="$KEYSTORE_FILE"

    # If keystore already exists in project, keep it
    [[ -f "$keystore_file" && -f "$keystore_props" ]] && { log_info "Keystore already exists in project; keeping it."; return 0; }

    # If user provided a keystore file, copy it
    if [[ -f "$src_keystore" ]]; then
        log_info "Using keystore from $src_keystore"
        cp "$src_keystore" "$keystore_file" || die "Failed to copy keystore"
    elif [[ -n "$KEYSTORE_BASE64" ]]; then
        log_info "Decoding keystore from base64..."
        printf '%s' "$KEYSTORE_BASE64" | base64 -d > "$keystore_file" || die "Failed to decode keystore"
    else
        log_warn "No keystore found at $src_keystore and ANDROID_KEYSTORE_BASE64 not set; release builds will be unsigned."
        return 0
    fi

    umask 077
    cat > "$keystore_props" <<EOF
keystore.file=$keystore_file
keystore.password=$KEYSTORE_PASSWORD
key.alias=$KEY_ALIAS
key.password=$KEY_PASSWORD
EOF
    chmod 600 "$keystore_props"
    log_success "Wrote keystore to $keystore_file and $keystore_props"
}

# Write local.properties
write_local_properties() {
    local f="$TGX_DIR/local.properties"
    local id="${TELEGRAM_API_ID:-}" hash="${TELEGRAM_API_HASH:-}"
    [[ -n "$id" && -n "$hash" ]] || die "Telegram api_id and api_hash are required."

    local rust_dir="${RUSTUP_HOME:-$HOME/.rustup}"
    [[ -d "$rust_dir" ]] || die "Rust not found at $rust_dir. Run --setup first."

    write_keystore

    # Check if we need to update or create local.properties
    local needs_update=false
    if [[ ! -f "$f" ]]; then
        needs_update=true
    elif ! grep -q '^telegram.api_id=' "$f" || ! grep -q '^rust.dir=' "$f"; then
        needs_update=true
    elif ! grep -q "^keystore.file=$TGX_DIR/keystore.properties$" "$f"; then
        # keystore.file path is different, need to update
        needs_update=true
    fi

    if [[ "$needs_update" = "true" ]]; then
        umask 077
        cat > "$f" <<EOF
sdk.dir=$SDK_DIR
rust.dir=$rust_dir
telegram.api_id=$id
telegram.api_hash=$hash
app.id=com.catgram.x
app.name=CatGram X
app.download_url=https://github.com/DelightReza/CatGram-X/releases
tgx.extension=none
EOF
        # Include keystore.properties file path (not the .jks file)
        # The project expects keystore.file to point to keystore.properties file
        [[ -f "$TGX_DIR/keystore.properties" ]] && printf 'keystore.file=%s\n' "$TGX_DIR/keystore.properties" >> "$f"
        chmod 600 "$f"
        log_success "Wrote $f"
    else
        log_info "local.properties already has credentials + rust.dir + correct keystore.path; keeping it."
    fi
}

# Write gradle.properties
write_gradle_properties() {
    local f="$TGX_DIR/gradle.properties"
    local jvm_args="-Xmx8g -Dkotlin.daemon.jvm.options=-Xmx8g -Dfile.encoding=UTF-8"
    if [[ "$BUILD_MODE" = "foss" ]]; then
        cat > "$f" <<EOF
android.enableJetifier=false
android.nonFinalResIds=true
android.nonTransitiveRClass=true
android.useAndroidX=true
android.sync.suppressAgpWarnings=UNSUPPORTED_PROJECT_OPTION_USE,EXTERNAL_NATIVE_BUILD_CONFIGURATION,CANNOT_BUILD_SELECTED_TARGET_ABI
org.gradle.jvmargs=$jvm_args
org.gradle.parallel=true
org.gradle.tooling.parallel=true
org.gradle.configuration-cache=true
org.gradle.caching=true
org.gradle.isolated-projects=false
foss=true
EOF
    else
        cat > "$f" <<EOF
android.enableJetifier=false
android.nonFinalResIds=true
android.nonTransitiveRClass=true
android.useAndroidX=true
android.sync.suppressAgpWarnings=UNSUPPORTED_PROJECT_OPTION_USE,EXTERNAL_NATIVE_BUILD_CONFIGURATION,CANNOT_BUILD_SELECTED_TARGET_ABI
org.gradle.jvmargs=$jvm_args
org.gradle.parallel=true
org.gradle.tooling.parallel=true
org.gradle.configuration-cache=true
org.gradle.caching=true
org.gradle.isolated-projects=false
EOF
    fi
    log_success "Wrote gradle.properties (BUILD_MODE=$BUILD_MODE)"
}

# Setup command
do_setup() {
    check_platform
    check_resources
    check_tools
    install_jdk
    install_rust

    [[ -f "$TGX_DIR/scripts/setup.sh" ]] || die "No CatGram X checkout at $TGX_DIR (scripts/setup.sh not found)."

    # Ensure LFS is initialized and fetch LFS files
    git lfs install >/dev/null 2>&1 || true
    (cd "$TGX_DIR" && git lfs pull) || log_warn "git lfs pull failed; continuing."

    # Init submodules (shallow for speed)
    (cd "$TGX_DIR" && git submodule update --init --recursive --depth=1) || die "Submodule update failed."

    # Write local.properties FIRST so setup.sh doesn't prompt for credentials
    write_local_properties
    write_gradle_properties

    # Run scripts/setup.sh to install SDK/NDK/CMake and build native deps
    log_info "Running scripts/setup.sh (downloads SDK/NDK, builds native deps; can take 30-60 min)"
    cd "$TGX_DIR" || die "cd $TGX_DIR failed"
    # Create SDK directory first (set-env.sh checks if it exists)
    mkdir -p "$SDK_DIR"
    # Set ANDROID_SDK_ROOT so setup-sdk.sh uses our tools directory
    export ANDROID_SDK_ROOT="$SDK_DIR"
    # Ensure our JDK is in PATH for sdkmanager (needs JDK 17+)
    export JAVA_HOME="$JDK_DIR"
    export PATH="$JAVA_HOME/bin:$PATH"
    # Skip JDK version check in sdkmanager
    export SKIP_JDK_VERSION_CHECK=1
    # Use IGNORE_SDK=1 to skip the interactive/default logic in set-env.sh
    nice -n 10 env IGNORE_SDK=1 bash scripts/setup.sh || die "scripts/setup.sh failed. Fix what it reports and re-run --setup."

    log_success "Setup finished. Next: bash $0 --build"
}

# Build command
do_build() {
    local task="${1:-assembleLatestRelease}"
    use_env
    [[ -d "$TGX_DIR" ]] || die "$TGX_DIR not found. Run --setup first."
    check_resources
    cd "$TGX_DIR" || die "cd $TGX_DIR failed"

    # Write local.properties and keystore files FIRST so they exist before backup
    write_local_properties
    write_keystore
    write_gradle_properties

    # Backup files that will be modified during build
    backup_files

    local abi_flag=""
    if [[ "$task" = "assembleLatestRelease" || "$task" = "assembleLatestDebug" ]]; then
        abi_flag="-Pabi=arm64"
    fi

    local foss_flag=""
    [[ "$BUILD_MODE" = "foss" ]] && foss_flag="-Pfoss=true"

    log_info "Building $task with $WORKERS workers (TGX_WORKERS=N to change)"
    log_info "BUILD_MODE=$BUILD_MODE ABI=arm64"
    if nice -n 10 ./gradlew --no-daemon "$task" \
        --max-workers="$WORKERS" -Dorg.gradle.workers.max="$WORKERS" \
        $abi_flag $foss_flag; then
        log_success "APKs built:"
        find "$TGX_DIR" -name "*.apk" -newer "$TGX_DIR/local.properties" 2>/dev/null | head -20
        # Restore original files after successful build
        restore_files
    else
        # Restore files even on failure to avoid leaving modified state
        log_warn "Build failed, restoring original files..."
        restore_files
        die "Build failed. See the error above."
    fi
    ./gradlew --stop >/dev/null 2>&1 || true
}

# Verify command
do_verify() {
    use_env
    log_info "=== Verification ==="
    log_info "JDK: $("$JDK_DIR/bin/java" -version 2>&1 | head -1)"
    log_info "Android SDK: $ANDROID_HOME"
    [[ -d "$ANDROID_HOME/platforms/android-37" ]] && log_info "  ✓ platform android-37" || log_warn "  ✗ platform android-37 missing"
    [[ -d "$ANDROID_HOME/build-tools/37.0.0" ]] && log_info "  ✓ build-tools 37.0.0" || log_warn "  ✗ build-tools 37.0.0 missing"
    [[ -d "$ANDROID_HOME/ndk/30.0.16248370" ]] && log_info "  ✓ NDK 30.0.16248370 (primary)" || log_warn "  ✗ NDK 30.0.16248370 missing"
    [[ -d "$ANDROID_HOME/ndk/23.2.8568313" ]] && log_info "  ✓ NDK 23.2.8568313 (legacy)" || log_warn "  ✗ NDK 23.2.8568313 missing"
    [[ -d "$ANDROID_HOME/cmake/3.22.1" ]] && log_info "  ✓ CMake 3.22.1" || log_warn "  ✗ CMake 3.22.1 missing"
    log_info "Rust: $(rustc --version 2>/dev/null || echo 'not in PATH')"
    local toolchain; toolchain=$(find "$RUSTUP_HOME/toolchains" -maxdepth 1 -name "$RUST_VERSION-*" | head -n 1)
    [[ -n "$toolchain" ]] && log_info "  ✓ Rust $RUST_VERSION toolchain" || log_warn "  ✗ Rust $RUST_VERSION not found"
    [[ -f "$TGX_DIR/local.properties" ]] && log_info "  ✓ local.properties exists" || log_warn "  ✗ local.properties missing"
    [[ -f "$TGX_DIR/gradle.properties" ]] && log_info "  ✓ gradle.properties exists" || log_warn "  ✗ gradle.properties missing"
    [[ -f "$TGX_DIR/scripts/setup.sh" ]] && log_info "  ✓ Project checkout valid" || log_warn "  ✗ Not a CatGram X checkout"
}

# Clean command
do_clean() {
    use_env
    (cd "$TGX_DIR" 2>/dev/null && ./gradlew --stop) || true
    log_success "Gradle daemons stopped."
}

# Main
cmd="${1:-}"
[[ $# -gt 0 ]] && shift
case "$cmd" in
    --setup) do_setup ;;
    --build) do_build assembleLatestRelease ;;
    --debug) do_build assembleLatestDebug ;;
    --verify) do_verify ;;
    --clean) do_clean ;;
    -h|--help|"")
        sed -n '2,18p' "$0" | sed 's/^# \{0,1\}//'
        ;;
    *) die "Unknown option: $cmd" ;;
esac
