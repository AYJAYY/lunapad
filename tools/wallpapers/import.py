"""Turn your own wallpaper pictures into the files the app and the web version use.

    python tools/wallpapers/import.py hill  path/to/picture.png [path/to/wide-picture.png]

The slot is one of: hill (Blue), autumn (Olive Green), azure (Silver), night (Royale Noir).
One picture is enough: it's centre-cropped to a portrait shape (up to 1080x2400) for phones and a 16:10 one (up to 1920x1200) for wide screens.
Give a second, landscape picture to use for wide screens instead. Writes:
    app/src/main/res/drawable-nodpi/wp_<slot>.webp   (phone app)
    web/img/wp_<slot>.webp and web/img/wp_<slot>_wide.webp   (web)
Use pictures you made or have the rights to. Needs Pillow.
"""
import sys
from pathlib import Path
from PIL import Image, ImageOps

ROOT = Path(__file__).resolve().parents[2]
SLOTS = {"hill", "autumn", "azure", "night"}


def fit(img, size):
    """Centre-crop to the target shape; shrink to the target size if bigger, but never enlarge."""
    img = img.convert("RGB")
    aspect = size[0] / size[1]
    w, h = img.size
    crop = (round(h * aspect), h) if w / h > aspect else (w, round(w / aspect))
    out = crop if crop[0] <= size[0] else size
    return ImageOps.fit(img, out, Image.LANCZOS, centering=(0.5, 0.5))


def main(slot, tall, wide=None):
    if slot not in SLOTS:
        sys.exit(f"slot must be one of {', '.join(sorted(SLOTS))}")
    src = Image.open(tall)
    portrait = fit(src, (1080, 2400))
    landscape = fit(Image.open(wide) if wide else src, (1920, 1200))
    out = [
        (portrait, ROOT / f"app/src/main/res/drawable-nodpi/wp_{slot}.webp"),
        (portrait, ROOT / f"web/img/wp_{slot}.webp"),
        (landscape, ROOT / f"web/img/wp_{slot}_wide.webp"),
    ]
    for img, path in out:
        img.save(path, "WEBP", quality=86, method=6)
        print(f"wrote {path.relative_to(ROOT)} ({path.stat().st_size // 1024} KB)")


if __name__ == "__main__":
    if len(sys.argv) not in (3, 4):
        sys.exit(__doc__)
    main(*sys.argv[1:])
