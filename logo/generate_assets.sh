#!/bin/bash
set -e

SVG="/root/CatGram-X/logo/catgram-x_icon.svg"
FOREGROUND_SVG="/root/CatGram-X/logo/ic_launcher_foreground.svg"
BG_XML="/root/CatGram-X/app/src/sinceOreo/res/drawable/catgram_x_adaptive_bg.xml"
FG_XML="/root/CatGram-X/app/src/sinceOreo/res/drawable/catgram_x_adaptive_fg.xml"

echo "Generating assets from user's branding..."

# Main mipmap densities (launcher icons)
# mdpi: 48x48, hdpi: 72x72, xhdpi: 96x96, xxhdpi: 144x144, xxxhdpi: 192x192

# Generate main launcher icons (full icon with background)
for dpi in mdpi hdpi xhdpi xxhdpi xxxhdpi; do
    case $dpi in
        mdpi) SIZE=48 ;;
        hdpi) SIZE=72 ;;
        xhdpi) SIZE=96 ;;
        xxhdpi) SIZE=144 ;;
        xxxhdpi) SIZE=192 ;;
    esac
    
    OUT_DIR="/root/CatGram-X/app/src/main/res/mipmap-$dpi"
    mkdir -p "$OUT_DIR"
    
    echo "Generating $dpi ($SIZE px)..."
    
    # app_launcher.png - full icon
    convert "$SVG" -resize ${SIZE}x${SIZE} "$OUT_DIR/app_launcher.png"
    
    # app_launcher_round.png - same for round
    convert "$SVG" -resize ${SIZE}x${SIZE} "$OUT_DIR/app_launcher_round.png"
    
    # app_notification.png - notification icon (monochrome, 24x24 at mdpi)
    NOTIF_SIZE=$((SIZE / 2))
    convert "$SVG" -resize ${NOTIF_SIZE}x${NOTIF_SIZE} -colorspace gray "$OUT_DIR/app_notification.png"
    
    # logo_middle.png - larger version for about screen
    LOGO_SIZE=$((SIZE * 2))
    convert "$SVG" -resize ${LOGO_SIZE}x${LOGO_SIZE} "$OUT_DIR/logo_middle.png"
done

# Generate sinceOreo adaptive icon WebP files from SVG
# Background is 108x108dp, foreground is 108x108dp with 66dp safe zone
# mdpi: 108px, hdpi: 162px, xhdpi: 216px, xxhdpi: 324px, xxxhdpi: 432px

for dpi in mdpi hdpi xhdpi xxhdpi xxxhdpi; do
    case $dpi in
        mdpi) SIZE=108 ;;
        hdpi) SIZE=162 ;;
        xhdpi) SIZE=216 ;;
        xxhdpi) SIZE=324 ;;
        xxxhdpi) SIZE=432 ;;
    esac
    
    OUT_DIR="/root/CatGram-X/app/src/sinceOreo/res/mipmap-${dpi}-v26"
    mkdir -p "$OUT_DIR"
    
    echo "Generating sinceOreo $dpi WebP ($SIZE px)..."
    
    # Background layer - extract just the background from SVG
    convert "$SVG" -resize ${SIZE}x${SIZE} "$OUT_DIR/app_adaptive_bg.webp"
    convert "$SVG" -resize ${SIZE}x${SIZE} "$OUT_DIR/app_adaptive_bg_round.webp"
    
    # Foreground layer - use the foreground SVG
    convert "$FOREGROUND_SVG" -resize ${SIZE}x${SIZE} "$OUT_DIR/app_adaptive_fg.webp"
    convert "$FOREGROUND_SVG" -resize ${SIZE}x${SIZE} "$OUT_DIR/app_adaptive_fg_round.webp"
done

# Generate images/ directory assets
IMAGES_DIR="/root/CatGram-X/images"
mkdir -p "$IMAGES_DIR"

echo "Generating images/ assets..."
convert "$SVG" -resize 512x512 "$IMAGES_DIR/catgram-x-logo.png"
convert "$SVG" -resize 512x512 "$IMAGES_DIR/logo.png"
convert "$SVG" -resize 512x512 "$IMAGES_DIR/logo_square.png"

echo "All assets generated successfully!"
