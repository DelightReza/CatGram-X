#!/usr/bin/env bash
set -euo pipefail

BUILD_MODE=full
MODE_SET=false
ABI=
VARIANT=latest
VARIANT_SET=false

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
    --variant)
      if (($# < 2)) || [[ "$VARIANT_SET" == true ]]; then
        echo "Specify exactly one variant after --variant." >&2
        exit 2
      fi
      VARIANT="$2"
      VARIANT_SET=true
      shift
      case "$VARIANT" in
        legacy|lollipop|marshmallow|nop|qrs|latest) ;;
        *)
          echo "Unsupported variant: $VARIANT" >&2
          echo "Supported variants: legacy, lollipop, marshmallow, nop, qrs, latest" >&2
          exit 2
          ;;
      esac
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
      echo "Usage: $0 [--full|--foss] [--variant legacy|lollipop|marshmallow|nop|qrs|latest] [--abi arm64|arm32|x64|x86]" >&2
      exit 2
      ;;
  esac
  shift
done

: "${ANDROID_HOME:?ANDROID_HOME must point to the Android SDK}"

# Determine edition parameter based on build mode
EDITION_PARAM=""
if [[ "$BUILD_MODE" == "foss" ]]; then
  EDITION_PARAM="-Ptgx.edition=foss"
fi

# Construct variant name with proper casing
VARIANT_NAME="$(tr '[:lower:]' '[:upper:]' <<< "${VARIANT:0:1}")${VARIANT:1}"
TASK="assemble${VARIANT_NAME}${BUILD_MODE^}Release"

if [[ -n "$ABI" ]]; then
  ./gradlew :app:${TASK} "-Pabi=$ABI" $EDITION_PARAM
else
  ./gradlew :app:${TASK} $EDITION_PARAM
fi

BUILD_TOOLS_VERSION=$(scripts/read-property.sh version.properties version.build_tools)
APKSIGNER="$ANDROID_HOME/build-tools/$BUILD_TOOLS_VERSION/apksigner"
if [[ ! -x "$APKSIGNER" ]]; then
  echo "Android APK signer not found: $APKSIGNER" >&2
  exit 1
fi

shopt -s nullglob
# Determine output directory based on build mode and variant
VARIANT_NAME="$(tr '[:lower:]' '[:upper:]' <<< "${VARIANT:0:1}")${VARIANT:1}"
if [[ "$BUILD_MODE" == "foss" ]]; then
  APKS=(app/build/outputs/apk/${VARIANT}Foss/release/*.apk)
else
  APKS=(app/build/outputs/apk/${VARIANT}/release/*.apk)
fi
if ((${#APKS[@]} == 0)); then
  echo "No release APKs were produced." >&2
  exit 1
fi

for apk in "${APKS[@]}"; do
  "$APKSIGNER" verify --verbose "$apk"
done
