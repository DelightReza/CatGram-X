#!/usr/bin/env python3
"""
Generate CatGram X app icons with cat + paper plane design.
Colors: Deep purple (#6C5CE7) to electric blue (#00CEC9) gradient.
"""

from PIL import Image, ImageDraw
import os

# CatGram X brand colors
PURPLE = (0x6C, 0x5C, 0xE7)  # #6C5CE7
TEAL = (0x00, 0xCE, 0xC9)    # #00CEC9
WHITE = (0xFF, 0xFF, 0xFF, 0x00)  # Transparent white

# Icon sizes for each density (legacy)
LEGACY_SIZES = {
    'mdpi': 48,
    'hdpi': 72,
    'xhdpi': 96,
    'xxhdpi': 144,
    'xxxhdpi': 192,
}

# Adaptive icon sizes (108x108dp with 72x72 visible area)
ADAPTIVE_SIZE = 108
ADAPTIVE_VISIBLE = 72

# Notification icon (24dp)
NOTIFICATION_SIZE = 24

# Logo middle (typically 64x64 or similar)
LOGO_SIZE = 64

def create_gradient_background(size, color1=PURPLE, color2=TEAL):
    """Create a gradient background."""
    img = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)

    for y in range(size):
        ratio = y / size
        r = int(color1[0] * (1 - ratio) + color2[0] * ratio)
        g = int(color1[1] * (1 - ratio) + color2[1] * ratio)
        b = int(color1[2] * (1 - ratio) + color2[2] * ratio)
        draw.line([(0, y), (size, y)], fill=(r, g, b, 255))

    return img

def draw_cat_plane(draw, cx, cy, radius, color=WHITE):
    """Draw a minimal cat silhouette merged with paper plane."""
    # This is a simplified version - in reality you'd use a proper SVG/vector
    # Paper plane body (triangle pointing right)
    plane_points = [
        (cx - radius * 0.6, cy),
        (cx + radius * 0.6, cy - radius * 0.4),
        (cx + radius * 0.6, cy + radius * 0.4),
    ]
    draw.polygon(plane_points, fill=color)

    # Cat ear on top of plane (triangle)
    ear_points = [
        (cx - radius * 0.2, cy - radius * 0.5),
        (cx - radius * 0.5, cy - radius * 0.9),
        (cx + radius * 0.1, cy - radius * 0.5),
    ]
    draw.polygon(ear_points, fill=color)

    # Second cat ear
    ear_points2 = [
        (cx + radius * 0.1, cy - radius * 0.5),
        (cx - radius * 0.1, cy - radius * 0.9),
        (cx + radius * 0.4, cy - radius * 0.5),
    ]
    draw.polygon(ear_points2, fill=color)

    # Cat tail (curved line from back of plane)
    # Simple representation: small triangle at back
    tail_points = [
        (cx - radius * 0.6, cy - radius * 0.15),
        (cx - radius * 0.8, cy - radius * 0.3),
        (cx - radius * 0.6, cy + radius * 0.15),
    ]
    draw.polygon(tail_points, fill=color)

def create_legacy_icon(size, is_round=False):
    """Create legacy launcher icon."""
    img = create_gradient_background(size)
    draw = ImageDraw.Draw(img)

    # Draw cat+plane in center
    margin = size * 0.15
    draw_cat_plane(draw, size // 2, size // 2, size // 2 - margin)

    if is_round:
        # Create circular mask
        mask = Image.new('L', (size, size), 0)
        mask_draw = ImageDraw.Draw(mask)
        mask_draw.ellipse([0, 0, size, size], fill=255)
        img.putalpha(mask)

    return img

def create_adaptive_foreground(size):
    """Create adaptive icon foreground (108x108, 72x72 visible)."""
    img = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)

    # Draw cat+plane centered in the visible area (72x72)
    visible_radius = ADAPTIVE_VISIBLE // 2
    cx, cy = size // 2, size // 2
    draw_cat_plane(draw, cx, cy, visible_radius * 0.8)

    return img

def create_adaptive_background(size):
    """Create adaptive icon background (solid gradient)."""
    return create_gradient_background(size)

def create_notification_icon(size):
    """Create notification icon (24dp, white only)."""
    img = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)

    # Simple white cat+plane
    draw_cat_plane(draw, size // 2, size // 2, size // 2 - 2, WHITE)

    return img

def create_logo_middle(size):
    """Create logo_middle icon."""
    img = create_gradient_background(size)
    draw = ImageDraw.Draw(img)

    # Larger cat+plane for logo
    draw_cat_plane(draw, size // 2, size // 2, size // 2 - size * 0.1)

    return img

def create_monochrome_vector():
    """Create monochrome adaptive icon vector (XML)."""
    # This will be an XML file, not generated here
    pass

def main():
    base_dir = '/root/CatGram-X/app/src'

    # Legacy icons (main/res/mipmap-*)
    for density, size in LEGACY_SIZES.items():
        out_dir = f'{base_dir}/main/res/mipmap-{density}'
        os.makedirs(out_dir, exist_ok=True)

        # app_launcher.png
        img = create_legacy_icon(size, is_round=False)
        img.save(f'{out_dir}/app_launcher.png')
        print(f'Created {out_dir}/app_launcher.png ({size}x{size})')

        # app_launcher_round.png
        img = create_legacy_icon(size, is_round=True)
        img.save(f'{out_dir}/app_launcher_round.png')
        print(f'Created {out_dir}/app_launcher_round.png ({size}x{size})')

        # app_notification.png
        img = create_notification_icon(NOTIFICATION_SIZE)
        # notification is same for all densities in main
        if density == 'mdpi':
            notification_dir = f'{base_dir}/main/res/mipmap-{density}'
            img.save(f'{notification_dir}/app_notification.png')
            print(f'Created {notification_dir}/app_notification.png ({NOTIFICATION_SIZE}x{NOTIFICATION_SIZE})')

        # logo_middle.png
        img = create_logo_middle(LOGO_SIZE)
        img.save(f'{out_dir}/logo_middle.png')
        print(f'Created {out_dir}/logo_middle.png ({LOGO_SIZE}x{LOGO_SIZE})')

    # Adaptive icons (sinceOreo/res/mipmap-*-v26)
    adaptive_densities = ['ldpi', 'mdpi', 'hdpi', 'xhdpi', 'xxhdpi', 'xxxhdpi']
    for density in adaptive_densities:
        out_dir = f'{base_dir}/sinceOreo/res/mipmap-{density}-v26'
        os.makedirs(out_dir, exist_ok=True)

        # app_adaptive_fg.webp
        img = create_adaptive_foreground(ADAPTIVE_SIZE)
        img.save(f'{out_dir}/app_adaptive_fg.webp', 'WEBP', quality=90)
        print(f'Created {out_dir}/app_adaptive_fg.webp ({ADAPTIVE_SIZE}x{ADAPTIVE_SIZE})')

        # app_adaptive_fg_round.webp (same as fg for now)
        img.save(f'{out_dir}/app_adaptive_fg_round.webp', 'WEBP', quality=90)
        print(f'Created {out_dir}/app_adaptive_fg_round.webp ({ADAPTIVE_SIZE}x{ADAPTIVE_SIZE})')

        # app_adaptive_bg.webp
        img = create_adaptive_background(ADAPTIVE_SIZE)
        img.save(f'{out_dir}/app_adaptive_bg.webp', 'WEBP', quality=90)
        print(f'Created {out_dir}/app_adaptive_bg.webp ({ADAPTIVE_SIZE}x{ADAPTIVE_SIZE})')

        # app_adaptive_bg_round.webp (same as bg)
        img.save(f'{out_dir}/app_adaptive_bg_round.webp', 'WEBP', quality=90)
        print(f'Created {out_dir}/app_adaptive_bg_round.webp ({ADAPTIVE_SIZE}x{ADAPTIVE_SIZE})')

    # anydpi-v26 XML files (already exist, just need to ensure they reference correct drawables)
    anydpi_dir = f'{base_dir}/sinceOreo/res/mipmap-anydpi-v26'
    os.makedirs(anydpi_dir, exist_ok=True)

    # app_launcher.xml
    launcher_xml = '''<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
  <background android:drawable="@mipmap/app_adaptive_bg" />
  <foreground android:drawable="@mipmap/app_adaptive_fg" />
  <!--suppress AndroidElementNotAllowed --> <monochrome android:drawable="@drawable/app_adaptive_fg_monochrome" />
</adaptive-icon>'''
    with open(f'{anydpi_dir}/app_launcher.xml', 'w') as f:
        f.write(launcher_xml)
    print(f'Created {anydpi_dir}/app_launcher.xml')

    # app_launcher_round.xml
    launcher_round_xml = '''<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
  <background android:drawable="@mipmap/app_adaptive_bg_round" />
  <foreground android:drawable="@mipmap/app_adaptive_fg_round" />
  <!--suppress AndroidElementNotAllowed --> <monochrome android:drawable="@drawable/app_adaptive_fg_monochrome" />
</adaptive-icon>'''
    with open(f'{anydpi_dir}/app_launcher_round.xml', 'w') as f:
        f.write(launcher_round_xml)
    print(f'Created {anydpi_dir}/app_launcher_round.xml')

    # Monochrome vector drawable
    drawable_dir = f'{base_dir}/main/res/drawable'
    os.makedirs(drawable_dir, exist_ok=True)

    monochrome_xml = '''<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
  <!-- CatGram X monochrome adaptive icon - single color #6C5CE7 -->
  <!-- Paper plane body -->
  <path
      android:fillColor="#6C5CE7"
      android:pathData="M30,54 L78,36 L78,72 Z" />
  <!-- Cat ear 1 -->
  <path
      android:fillColor="#6C5CE7"
      android:pathData="M42,36 L30,18 L54,36 Z" />
  <!-- Cat ear 2 -->
  <path
      android:fillColor="#6C5CE7"
      android:pathData="M54,36 L42,18 L66,36 Z" />
  <!-- Cat tail -->
  <path
      android:fillColor="#6C5CE7"
      android:pathData="M30,48 M24,42 M30,58" />
</vector>'''
    with open(f'{drawable_dir}/app_adaptive_fg_monochrome.xml', 'w') as f:
        f.write(monochrome_xml)
    print(f'Created {drawable_dir}/app_adaptive_fg_monochrome.xml')

    print('\nIcon generation complete!')
    print('Note: These are placeholder icons. Replace with your AI-generated assets.')

if __name__ == '__main__':
    main()