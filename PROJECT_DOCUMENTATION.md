# CatGram X - Project Documentation

## Overview

**CatGram X** is an independent Android fork of **Telegram X** (TGX-Android), an experimental Telegram client based on **TDLib** (Telegram Database Library). It is maintained separately and is not an official Telegram or Telegram X release.

- **Repository**: https://github.com/DelightReza/CatGram-X
- **Upstream**: https://github.com/TGX-Android/Telegram-X
- **License**: GNU GPL v3.0
- **Language**: Kotlin/Java with native C/C++/Rust components

---

## Architecture

### Core Technologies

| Component | Technology | Purpose |
|-----------|------------|---------|
| **TDLib** | C++ | Core Telegram protocol handling (MTProto) |
| **tgcalls** | C++ | Voice/video calls implementation |
| **vkryl** | Kotlin/Java | Custom Android framework (animations, navigation, UI) |
| **Rust** | Rust | Native libraries (libvpx, FFmpeg, tlottie, Opus) |
| **Gradle** | Kotlin DSL | Build system with custom plugins |

### Project Structure

```
CatGram-X/
├── app/                    # Main Android application module
│   ├── src/main/
│   │   ├── java/org/thunderdog/challegram/  # Main source code
│   │   ├── jni/                          # Native JNI bindings
│   │   └── assets/                       # Emoji, fonts, etc.
│   ├── build.gradle.kts                  # App build configuration
│   └── proguard-*.pro                    # ProGuard rules
├── tdlib/                  # TDLib submodule (Git submodule)
├── tgcalls/                # Telegram Calls submodule
├── vkryl/                  # vkryl framework modules
│   ├── annotation/         # Annotation processor
│   ├── android/            # Android utilities
│   ├── core/               # Core framework
│   ├── leveldb/            # LevelDB Java bindings
│   └── td/                 # TDLib Java bindings
├── extension/              # Platform extensions (HMS, etc.)
├── stub/                   # Stub implementations
├── thirdparty/             # Third-party native libraries
├── reproducible-builds/    # Reproducible build configuration
├── scripts/                # Build and setup scripts
├── buildSrc/               # Custom Gradle plugins and build logic
├── .github/workflows/      # CI/CD pipelines
└── docs/                   # Documentation
```

### Key Modules (vkryl Framework)

| Module | Package | Description |
|--------|---------|-------------|
| **core** | `me.vkryl.core` | Core utilities, collections, math |
| **android** | `me.vkryl.android` | Android-specific utilities, animations, views |
| **td** | `me.vkryl.td` | TDLib Java bindings and wrappers |
| **leveldb** | `me.vkryl.leveldb` | LevelDB Java bindings |
| **annotation** | `me.vkryl.annotation` | Annotation processor for code generation |

---

## Build System

### Gradle Configuration

The project uses **Gradle with Kotlin DSL** and custom plugins in `buildSrc/`:

- **`tgx-config`**: Application configuration plugin
- **`tgx-module`**: Module configuration plugin
- **Custom tasks**: Native library builds, theme generation, localization fetching

### Build Flavors (SDK Variants)

| Flavor | Min SDK | Max SDK | Description |
|--------|---------|---------|-------------|
| `legacy` | 16 | 20 | Android 4.x (requires legacy NDK) |
| `lollipop` | 21 | 22 | Android 5.x |
| `marshmallow` | 23 | 23 | Android 6.0 |
| `nop` | 24 | 28 | Android 7-9 (Nougat/Oreo/Pie) |
| `qrs` | 29 | 32 | Android 10-12 (Q/R/S) |
| `latest` | 33 | - | Android 13+ |

### Build Types

- **FOSS Build**: Free and Open Source, no Google Play Services/Firebase
- **Google Build**: Includes Firebase messaging, Play Services

### Key Version Properties (`version.properties`)

```properties
version.app=1838                    # App version code
version.jni=240.0.0                 # Native bundle version
version.rust=1.99.1                 # Rust version
version.ndk_primary=30.0.16248370   # Primary NDK version
version.ndk_legacy=23.2.8568313     # Legacy NDK version
version.sdk_compile=37              # Compile SDK
version.sdk_target=37               # Target SDK
```

### Native Libraries Built

- **libvpx** - VP8/VP9 video codec
- **FFmpeg** - Media processing (avcodec, avformat, avfilter, avutil, swscale, swresample)
- **tlottie** - Lottie animation rendering (Rust)
- **Opus** - Audio codec with DNN weights
- **LevelDB** - Embedded database

---

## Prerequisites for Building

### System Requirements

- **RAM**: At least 8GB (16GB+ recommended)
- **Disk Space**: 7.32GB+ for shallow clone, 2-5x more for build artifacts
- **JDK**: OpenJDK 25 (or Android Studio bundled JDK)
- **Android SDK/NDK**: Configured via `local.properties`
- **Rust**: Version specified in `version.properties` with Android targets

### Platform-Specific Setup

#### Linux (Ubuntu 24.04 LTS recommended)
```bash
sudo apt install git git-lfs openjdk-25-jdk rustup gcc
git lfs install
rustup install 1.99.1
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android i686-linux-android
./scripts/setup-rust.sh
```

#### macOS
```bash
brew install git git-lfs openjdk@25
git lfs install
# Rust via rustup
./scripts/setup-rust.sh
```

#### Windows (MSYS2 UCRT64)
```bash
pacman -Syu
pacman -S git mingw-w64-ucrt-x86_64-git-lfs mingw-w64-ucrt-x86_64-gcc perl make diffutils
git lfs install
git config --global core.longpaths true
# Rust via rustup
./scripts/setup-rust.sh
```

---

## Building

### Clone Repository
```bash
git clone --recursive https://github.com/DelightReza/CatGram-X catgram-x
cd catgram-x
# If forgot --recursive:
git submodule update --init --recursive
```

### Configure `local.properties`
Create `local.properties` in project root:
```properties
# Android SDK location
sdk.dir=/path/to/android/sdk

# Rust installation (output of scripts/setup-rust.sh)
rust.dir=/path/to/rustup/home

# Telegram API credentials (from my.telegram.org)
telegram.api_id=YOUR_API_ID
telegram.api_hash=YOUR_API_HASH

# App configuration
app.id=com.catgram.x
app.name=CatGram X
app.download_url=https://github.com/DelightReza/CatGram-X/releases
app.sources_url=https://github.com/DelightReza/CatGram-X
tgx.extension=none  # or hms for Huawei
```

### Build Commands

```bash
# Validate git setup (submodules + LFS)
./gradlew :app:validateGitSetup

# Build debug APK (arm64 only for speed)
./gradlew :app:assembleLatestDebug -Pabi=arm64

# Install debug on connected device
./gradlew :app:installLatestDebug -Pabi=arm64

# Build release APK (all ABIs)
./gradlew :app:assembleLatestRelease -Pabi=arm64,arm32,x64,x86

# FOSS build (no Google services)
./gradlew :app:assembleLatestRelease -Pabi=arm64 -Pfoss=true

# Legacy build (Android 4.x)
./gradlew :app:assembleLegacyDebug -PuseLegacyNdk=true -Pabi=arm32

# Build native libraries individually
./gradlew :app:buildLibvpx
./gradlew :app:buildFfmpeg
./gradlew :app:buildTlottie
```

### Using Android Studio
1. Open project in Android Studio
2. Wait for Gradle sync
3. Select build variant (e.g., `latestDebug`, `latestRelease`)
4. Build → Make Project / Build APK(s)

---

## CI/CD Pipeline (GitHub Actions)

### Workflow: `.github/workflows/build.yml`

**Triggers**: Push to any branch, Pull Requests, Manual dispatch

**Jobs**:
1. **prepare-build-source**: Reads version info, gets source SHA
2. **build-latest-apk-release**: Matrix build for ABIs (arm64, arm32, x64, x86)
   - Sets up Java 25, Android SDK, NDK, CMake, Rust
   - Builds with `-Pfoss=true` by default
   - Verifies APK signatures
3. **publish-release**: Creates GitHub release with APKs (non-PR builds)

**Manual Dispatch Inputs**:
- `app_id`, `app_name`, `app_download_url`, `app_sources_url`
- `tgx_extension`: `none` | `hms`
- `build_mode`: `foss` | `google`
- `create_release`: boolean

**Secrets Required**:
- `TELEGRAM_API_ID`, `TELEGRAM_API_HASH`
- `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`

---

## Key Source Code Areas

### Main Application Package: `org.thunderdog.challegram`

| Package | Description |
|---------|-------------|
| `ui/` | ViewControllers, screens, navigation |
| `telegram/` | TDLib integration, API wrappers |
| `data/` | Database, cache, repositories |
| `theme/` | Theming engine, color management |
| `component/` | Reusable UI components |
| `navigation/` | Custom navigation framework |
| `mediaview/` | Media viewing (photos, videos, documents) |
| `player/` | Audio/video playback (ExoPlayer) |
| `voip/` | Voice/video call handling |
| `push/` | Push notifications (Firebase, HMS) |
| `emoji/` | Emoji rendering, keyboard |
| `tool/` | Utilities (EmojiCode, LevelDB, etc.) |
| `util/` | General utilities |
| `core/` | Core application logic |
| `config/` | Configuration, settings |
| `service/` | Android services |
| `receiver/` | Broadcast receivers |
| `loader/` | Data loading |
| `sync/` | Synchronization logic |
| `texture/` | Texture/rendering utilities |
| `video/` | Video processing |
| `charts/` | Charts/visualization |
| `helper/` | Helper classes |
| `filegen/` | File generation |
| `unsorted/` | Miscellaneous |
| `v/` | Version-specific code |

### Important Classes

| Class | Purpose |
|-------|---------|
| `MainActivity` | Main entry point, navigation stack, deep links |
| `BaseActivity` | Base activity with navigation controller |
| `NavigationController` | Manages ViewController stack |
| `ViewController<T>` | Base screen controller |
| `TDLib` | TDLib instance management |
| `Theme` | Theme/color management |
| `Lang` | Localization, pluralization, relative dates |
| `U.java` | Massive utility class (134KB) |
| `N.java` | Native method bindings |

---

## Theming System

- **Theme files**: `.tgx-theme` in `app/src/main/other/themes/`
- **Color definitions**: `colors-and-properties.xml`
- **Generation**: `generateThemes` task creates `ColorId.kt`, `PropertyId.kt`
- **Access**: `Theme.getColor(R.id.theme_color_*)`
- **Custom themes**: Installable via exported `.tgx-theme` files

---

## Navigation Framework

Custom navigation **NOT using Fragments/Activities**:

```
BaseActivity
  └── NavigationController
        └── ViewController<T> (stack-based)
```

### ViewController Lifecycle
1. `usePopupMode` - vertical navigation/gestures
2. `onPrepareToShow` - before visible (every time)
3. `onCreateView` - first time only
4. `onFocus` - fully visible
5. `onBlur` - lost focus
6. `onActivityPause/Resume` - activity lifecycle
7. `needAsynchronousAnimation` - delay transition for data loading
7. `executeScheduledAnimation` - trigger delayed transition
8. `destroy` - cleanup

### Common ViewController Types
- `ViewController<T>` - Basic screen
- `TelegramViewController<T>` - With chat/search
- `RecyclerViewController<T>` - With RecyclerView
- `EditBaseController<T>` - With done button
- `ViewPagerController<T>` - Tabbed screens
- `WebkitController<T>` - WebView
- `MapController<V,T>` - Maps (Google Maps impl)
- `SharedBaseController<T>` - Profile tabs

---

## Animation System (vkryl)

### Core Animators
| Animator | Use Case |
|----------|----------|
| `FactorAnimator` | Animate float values (0-1), any property |
| `BoolAnimator` | Animate between two boolean states |
| `ListAnimator<T>` | Animate list insertions/deletions/moves |
| `ReplaceAnimator<T>` | Animate single item replacement |

### Best Practices
- Use **single animator per transition**
- Reuse animator instances
- Avoid layouts during animations (use translation/alpha/scale)
- No object allocation in `onDraw()`
- Use `needAsynchronousAnimation` for data loading

---

## Localization

- **Source**: `translations.telegram.org` (android_x pack)
- **Embedded**: Only English (`values/strings.xml`)
- **Runtime**: Downloaded from cloud, no app restart needed
- **Builtin strings**: `builtin-strings.txt` (available before first sync)
- **Plurals**: `_one` / `_other` suffixes with `Lang.plural()`
- **Relative dates**: 8 or 10 suffixes (`_now`, `_seconds`, `_minutes`, `_hours`, `_today`, `_yesterday`, `_weekday`/`_date` OR `_days`/`_weeks`/`_months`/`_years`)

---

## Reproducible Builds

To verify official APKs match source:

1. Use specific Ubuntu version (26.04 LTS for current releases)
2. Create user `vk` with home `/home/vk`
3. Clone to `/home/vk/tgx`
4. Install deps: `apt install $(cat reproducible-builds/dependencies.txt)`
5. Run `scripts/setup-rust.sh`
6. Build and compare: `apkanalyzer apk compare --different-only <remote> <local>`

Only signature/metadata differences allowed.

---

## Key Documentation Files

| File | Purpose |
|------|---------|
| `README.md` | Project overview, build instructions |
| `CHANGELOG.md` | Telegram X release history |
| `docs/GUIDE.md` | Comprehensive contributor guide |
| `docs/CODE_STYLE.md` | Code style guidelines |
| `docs/PULL_REQUEST_TEMPLATE.md` | PR template |
| `docs/ISSUE_TEMPLATE.md` | Issue template |
| `docs/THIRDPARTY.md` | Third-party dependencies |
| `docs/SECURITY.md` | Security policy |

---

## Common Development Tasks

### Adding a New Screen
1. Add controller ID to `ids.xml` (`controller_` prefix)
2. Create `ViewController` subclass in `ui/`
3. Override lifecycle methods
4. Navigate via `NavigationController.navigateTo()`

### Adding Theme Colors
1. Edit `colors-and-properties.xml`
2. Add to theme files (`.tgx-theme`)
3. Run `./gradlew :app:generateThemes`
4. Use `Theme.getColor(R.id.theme_color_*)`

### Adding Strings
1. Add to `app/src/main/res/values/strings.xml`
2. For immediate availability: add key to `builtin-strings.txt`
3. Don't edit locale-specific `strings.xml` files
4. Use `Lang.getString()` / `Lang.plural()`

### Updating Translations
1. Run `./gradlew :app:fetchLocalizedStrings`
2. Pulls from `translations.telegram.org`
3. Generates locale-specific `strings.xml`

---

## Troubleshooting

### Build Failures

| Issue | Solution |
|-------|----------|
| Submodules not fetched | `git submodule update --init --recursive` |
| LFS files missing | `git lfs pull` |
| NDK version mismatch | Check `version.properties`, install correct NDK |
| Rust target missing | Run `./scripts/setup-rust.sh` |
| Out of memory | Increase `org.gradle.jvmargs=-Xmx8g` in `gradle.properties` |
| Configuration cache issues | `./gradlew --no-configuration-cache` |

### Common Commands
```bash
# Clean build
./gradlew clean

# Refresh dependencies
./gradlew --refresh-dependencies

# Validate API tokens (non-FOSS)
./gradlew :app:validateApiTokens

# Generate theme resources
./gradlew :app:generateThemes

# Check emoji keyboard support
./gradlew :app:checkEmojiKeyboard

# Update exception class names
./gradlew :app:updateExceptions
```

---

## Release Process

1. Update `version.properties` (`version.app`)
2. Commit and push to main
3. GitHub Action builds all ABIs
4. Manual dispatch with `create_release: true` creates GitHub Release
5. APKs signed with keystore from secrets

---

## License & Third-Party

- **CatGram X**: GPL v3.0
- **TDLib**: Boost Software License / GPL v3.0
- **tgcalls**: GPL v3.0
- **vkryl**: GPL v3.0
- **Full list**: `docs/THIRDPARTY.md`

---

## Useful Links

- **Telegram API**: https://core.telegram.org/api
- **TDLib**: https://core.telegram.org/tdlib
- **MTProto**: https://core.telegram.org/mtproto
- **Translations Platform**: https://translations.telegram.org/en/android_x/
- **Telegram X Chat**: https://t.me/tgandroidtests
- **Beta Channel**: https://t.me/tgx_log
- **APK Verification Bot**: https://t.me/tgx_bot

---

## Maintenance Notes

- **Upstream sync**: Periodically merge from TGX-Android/Telegram-X
- **Rust updates**: Update `version.rust` and re-run `setup-rust.sh`
- **NDK updates**: Update `version.ndk_primary` / `version.ndk_legacy`
- **SDK updates**: Update `version.sdk_compile`, `version.sdk_target`, `version.sdk_package`
- **Native libs**: Check `version.properties` for libvpx, FFmpeg, Opus versions

---

*Documentation generated from project analysis on 2026-12-13*