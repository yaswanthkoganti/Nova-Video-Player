#!/usr/bin/env python3
"""
Generate Nova Player app icon PNGs for all mipmap densities
"""

from PIL import Image, ImageDraw, ImageFilter
import os

def create_nova_icon(size):
    """Create a modern video player icon at given size"""
    # Create transparent background
    img = Image.new('RGBA', (size, size), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)

    # Center and radius
    cx, cy = size // 2, size // 2
    radius = int(size * 0.44)  # Circle radius

    # Dark background circle (Material Dark surface color)
    bg_color = (28, 27, 31, 255)  # #1C1B1F
    draw.ellipse([cx - radius, cy - radius, cx + radius, cy + radius], fill=bg_color)

    # Draw play triangle (white)
    # Triangle points: left-middle, top-right, bottom-right
    tri_size = int(radius * 0.55)
    play_triangle = [
        (cx - int(tri_size * 0.4), cy - int(tri_size * 0.6)),
        (cx - int(tri_size * 0.4), cy + int(tri_size * 0.6)),
        (cx + int(tri_size * 0.7), cy)
    ]
    draw.polygon(play_triangle, fill=(255, 255, 255, 255))

    # Center dot (white)
    dot_radius = max(2, int(size * 0.025))
    draw.ellipse([cx - dot_radius, cy - dot_radius, cx + dot_radius, cy + dot_radius],
                 fill=(255, 255, 255, 255))

    # Add subtle glow/shadow to play triangle for depth
    # Outer shadow
    shadow_offset = max(1, int(size * 0.01))
    shadow_triangle = [(x + shadow_offset, y + shadow_offset) for x, y in play_triangle]
    draw.polygon(shadow_triangle, fill=(0, 0, 0, 80))

    return img

def main():
    densities = {
        'mipmap-mdpi': 48,
        'mipmap-hdpi': 72,
        'mipmap-xhdpi': 96,
        'mipmap-xxhdpi': 144,
        'mipmap-xxxhdpi': 192,
    }

    output_base = 'app/src/main/res'

    for folder, size in densities.items():
        os.makedirs(os.path.join(output_base, folder), exist_ok=True)

        # Generate regular icon
        icon = create_nova_icon(size)
        icon.save(os.path.join(output_base, folder, 'ic_launcher.png'))
        icon.save(os.path.join(output_base, folder, 'ic_launcher_round.png'))

        print(f"Generated {folder}/ic_launcher.png ({size}x{size})")

    # Generate round icon (same design for round)
    print("Icon generation complete!")

if __name__ == '__main__':
    main()
