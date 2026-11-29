#!/usr/bin/env bash
set -euo pipefail

BUILD_MODE=full
MODE_SET=false
ABI=

while (($#)); do
  case "$1" in
    --full|--foss)
      if [[ "$MODE_SET" == true ]]; then
        echo "Specify only one build mode: --full or --foss." >&2
        exit 2
      fi
      BUILD_MODE="${1#--}"
      MODE_SET=true
      ;;
    --abi)
      if (($# < 2)) || [[ -n "$ABI" ]]; then
        echo "Specify exactly one ABI after --abi." >&2
        exit 2
      fi
      ABI="$2"
      shift
      case "$ABI" in
        arm64|arm32|x64|x86) ;;
        *)
          echo "Unsupported ABI: $ABI" >&2
          echo "Supported ABIs: arm64, arm32, x64, x86" >&2
          exit 2
          ;;
      esac
      ;;
    *)
      echo "Unknown argument: $1" >&2
      echo "Usage: $0 [--full|--foss] [--abi arm64|arm32|x64|x86]" >&2
      exit 2
      ;;
  esac
  shift
done

if [[ "$BUILD_MODE" == "foss" ]]; then
  # TODO(FOSS): identify and filter proprietary dependencies and source sets in Gradle, pass the
  # FOSS-specific build options here, and wire mode-specific artifacts and releases in Actions.
  echo "FOSS build mode is not implemented yet." >&2
  exit 2
fi

: "${ANDROID_HOME:?ANDROID_HOME must point to the Android SDK}"

if [[ -n "$ABI" ]]; then
  ./gradlew :app:assembleLatestRelease "-Pabi=$ABI"
else
  ./gradlew :app:assembleLatestRelease
fi

BUILD_TOOLS_VERSION=$(scripts/read-property.sh version.properties version.build_tools)
APKSIGNER="$ANDROID_HOME/build-tools/$BUILD_TOOLS_VERSION/apksigner"
if [[ ! -x "$APKSIGNER" ]]; then
  echo "Android APK signer not found: $APKSIGNER" >&2
  exit 1
fi

shopt -s nullglob
APKS=(app/build/outputs/apk/latest/release/*.apk)
if ((${#APKS[@]} == 0)); then
  echo "No release APKs were produced." >&2
  exit 1
fi

for apk in "${APKS[@]}"; do
  "$APKSIGNER" verify --verbose "$apk"
done
