# CatGram X — a slick experimental Telegram client based on TDLib

![CatGram X](/images/feature.png)

This is a fork of [Telegram X](https://github.com/TGX-Android/Telegram-X), based on the [Telegram API](https://core.telegram.org/api) and the [MTProto](https://core.telegram.org/mtproto) secure protocol via [TDLib](https://github.com/TGX-Android/tdlib).

* **CatGram X** on GitHub: [DelightReza/CatGram-X](https://github.com/DelightReza/CatGram-X)
* [GitHub Releases](https://github.com/DelightReza/CatGram-X/releases)

## Features

### FOSS Build Variant
- **Native Push** (`tgx.extension=foss`): Pure FOSS push implementation without Google Play Services or HMS dependencies
- Uses native FCM/WebSocket/UnifiedPush for notifications
- Build via GitHub Actions with `tgx_extension: foss`

### CatGram X Settings Section
A dedicated "CatGram X" section in Settings with:
- **About**: App version, commit info, and GitHub link
- **GitHub**: Direct link to the repository
- **Features**: Placeholder for future CatGram-X specific features

### Custom Branding
- Package ID: `com.catgram.x`
- App Name: `CatGram X`
- Custom app icons with cat + paper plane design
- Purple-to-teal gradient theme (#6C5CE7 → #00CEC9)

## Build Instructions

### Prerequisites

* Repository must be fetched via `git`
* **JDK** or **[Android Studio](https://developer.android.com/studio/)** (with compatible bundled JDK)
* At least **8GB** of RAM
* At least **7,32GB** of free disk space when cloning with `--shallow-submodules --depth=1`
* At least **2-5x** times more disk space for files generated during build process.

#### macOS

* [Homebrew](https://brew.sh)
* git with LFS: `$ brew install git git-lfs && git lfs install`
* JDK: `$ brew install openjdk@25`
* [rustup](https://rustup.rs), then Rust of `version.rust` of `version.properties` with targets of Android: `$ scripts/setup-rust.sh`, which prints `rust.dir` for `local.properties`

#### Ubuntu

* git with LFS: `# apt install git git-lfs`
* Run `$ git lfs install` if you just installed `git-lfs`
* JDK: `# apt install openjdk-25-jdk`
* rustup, and gcc to link build scripts of Rust: `# apt install rustup gcc`, then Rust of `version.rust` of `version.properties` with targets of Android: `$ scripts/setup-rust.sh`, which prints `rust.dir` for `local.properties`. Run it again after a change of `version.rust`
* If multiple JDK versions are installed:<br/>`# update-java-alternatives --list`<br/>`# update-java-alternatives --set java-1.25.0-openjdk-amd64` (or other compatible version)

#### Windows

* [MSYS2](https://www.msys2.org/#installation) (**UCRT64** environment)
* Update packages: `pacman -Syu`
* Run `pacman -S --needed git mingw-w64-ucrt-x86_64-git-lfs perl make diffutils`
* Run `git lfs install`
* Run `git config --global core.longpaths true`
* [rustup](https://rustup.rs), then Rust of `version.rust` of `version.properties` with targets of Android: `scripts/setup-rust.sh`, which prints `rust.dir` for `local.properties`
* Clone the repository
* Set `msys2.dir` in `local.properties` after cloning
* Note: you have to use `\\` or `/` as path separator in properties files

### Building

1. `$ git clone --recursive https://github.com/DelightReza/CatGram-X catgram-x`
2. In case you forgot the `--recursive` flag, `cd` into `catgram-x` directory and run: `$ git submodule update --init --recursive`
3. Copy `local.properties.sample` to `local.properties` and configure:
   ```properties
   sdk.dir=YOUR_ANDROID_SDK_FOLDER
   rust.dir=YOUR_RUSTUP_HOME_FOLDER
   telegram.api_id=YOUR_TELEGRAM_API_ID
   telegram.api_hash=YOUR_TELEGRAM_API_HASH
   tgx.extension=foss  # or none, hms
   ```
4. Open project via **[Android Studio](https://developer.android.com/studio/)** or build manually from the command line:
   ```bash
   ./gradlew :app:assembleLatestRelease -Pabi=arm64
   ```

#### Extension Variants

| Extension | Description | Push Service |
|-----------|-------------|--------------|
| `none` | No push service | None |
| `hms` | Huawei Mobile Services | HMS Push Kit |
| `foss` | Native FOSS push | FCM/WebSocket/UnifiedPush (no GMS/HMS) |

### GitHub Actions CI/CD

Automated builds are configured via GitHub Actions. The workflow:
- Triggers on push to any branch and pull requests
- Supports manual dispatch with custom parameters
- Builds for multiple ABIs (arm64, arm32, x64, x86)
- Creates signed APKs and GitHub releases

**Required GitHub Secrets:**
- `TELEGRAM_API_ID`, `TELEGRAM_API_HASH` — from [my.telegram.org](https://my.telegram.org)
- `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` — for release signing

**Workflow Dispatch Inputs:**
- `app_id`: Android application ID (default: `com.catgram.x`)
- `app_name`: App display name (default: `CatGram X`)
- `tgx_extension`: Extension to build — `none`, `hms`, `foss` (default: `foss`)
- `create_release`: Create a GitHub release (default: `false`)

## Reproducing Public Builds

In order to verify that there is no additional source code injected inside official APKs, you must use one of the following versions of **Ubuntu**:

* **21.04**: for builds published before [26th May 2023](https://github.com/TGX-Android/Telegram-X/commit/e9a054a0f469a98a13f7e0d751539687fef8759b)
* **22.04.2 LTS**: for builds published before 27th September 2025
* **24.04 LTS**: for builds published before 1st October 2026
* **26.04 LTS**: for any newer releases

And update its configuration:

1. Create user called `vk` with the home directory located at `/home/vk`
2. Clone `catgram-x` repository to `/home/vk/catgram-x`
3. Check out the specific commit you want to verify
4. `cd` into `catgram-x` folder and install dependencies: `# apt install $(cat reproducible-builds/dependencies.txt)`, then Rust with its targets of Android by `scripts/setup-rust.sh`
5. Follow up the build instruction from the previous section
6. Run `$ apkanalyzer apk compare --different-only <remote-apk> <reproduced-apk>`
7. If only signature files and metadata differ, build reproduction is successful.

## Verifying Side-loaded APKs

If you downloaded **CatGram X** APK from somewhere and would like to simply verify whether it's an original APK without any injected malicious source code, you need to get checksum (`SHA-256`, `SHA-1` or `MD5`) of the downloaded APK file and find whether it corresponds to any known **CatGram X** version.

In order to obtain **SHA-256** of the APK:

* `$ sha256sum <path-to-apk>` on **Ubuntu**
* `$ shasum -a 256 <path-to-apk>` on **macOS**
* `$ certutil -hashfile <path-to-apk> SHA256` on **Windows**

## License

`CatGram X` is licensed under the terms of the GNU General Public License v3.0.

For more information, see [LICENSE](/LICENSE) file.

License of components and third-party dependencies it relies on might differ, check `LICENSE` file in the corresponding folder.

### Third-party dependencies

List of third-party components used in **CatGram X** can be found [here](/docs/THIRDPARTY.md). Additionally you can check the specific commit of the third-party component used, for example, [here](/app/jni/thirdparty) and [here](/thirdparty).

## Contributions

**CatGram X** welcomes contributions. Check out [pull request template](/docs/PULL_REQUEST_TEMPLATE.md), [code style](/docs/CODE_STYLE.md) and [guide for contributors](/docs/GUIDE.md) to learn more about internals before creating the first pull request.

If you are a regular user and experience a problem with CatGram X, please open an issue on GitHub or join the [Telegram X chat](https://t.me/tgandroidtests) — a community with over 4 thousand members.
