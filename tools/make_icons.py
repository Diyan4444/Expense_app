"""
Builds every app icon file from docs/icon-source.png (the artwork on pure black).

    pip install pillow numpy scipy
    python tools/make_icons.py          # run from the project folder

Writes the launcher icons (adaptive foreground, themed monochrome, legacy square and round),
the sign-in logo, the invite page icon and the README icon.
"""
import os
import numpy as np
from PIL import Image, ImageDraw
from scipy import ndimage

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "docs", "icon-source.png")
BG = (5, 3, 3)  # @color/launcher_background (#050303)

src = np.asarray(Image.open(SRC).convert("RGB")).astype(np.float32)
maxc = src.max(axis=2)

# --- Cut the artwork out of the black: alpha from brightness, then un-mix the black from edges.
alpha = np.clip((maxc - 6.0) / 54.0, 0.0, 1.0)
rgb = np.where(alpha[..., None] > 0, np.clip(src / np.maximum(alpha[..., None], 1e-3), 0, 255), 0)
rgba = np.dstack([rgb, alpha * 255]).astype(np.uint8)
ys, xs = np.where(alpha > 0.02)
x0, x1, y0, y1 = xs.min(), xs.max() + 1, ys.min(), ys.max() + 1
art = Image.fromarray(rgba).crop((x0, y0, x1, y1))

# --- One-colour version for themed icons: white shape with a thin gap between people and wallet.
green = (src[..., 1] > src[..., 0] + 20) & (maxc > 60)
orange = (src[..., 0] > src[..., 1] + 20) & (maxc > 60)
gap = ndimage.binary_dilation(green, iterations=9) & orange
mean = src.mean(axis=2)
# Lines darker than what's around them (the rim's inside, the shadow round the clasp), never the outline.
local = ndimage.gaussian_filter(mean, 8)
inside = ndimage.binary_erosion(alpha > 0.5, iterations=10)
shadow = orange & inside & (mean < local - 22)
shadow = ndimage.binary_opening(shadow, iterations=1)
button = (src[..., 0] > 230) & (src[..., 1] > 190) & (src[..., 2] > 60)  # the yellow snap
button = ndimage.binary_opening(button, iterations=2)
mono_a = alpha.copy()
mono_a[gap | ndimage.binary_dilation(shadow, iterations=1) | button] = 0.0
mono_a = ndimage.gaussian_filter(mono_a, 0.8)
mono = np.dstack([np.full_like(mono_a, 255), np.full_like(mono_a, 255), np.full_like(mono_a, 255), mono_a * 255])
mono_art = Image.fromarray(mono.astype(np.uint8)).crop((x0, y0, x1, y1))


def place(img: Image.Image, canvas: int, width_frac: float, bg=None) -> Image.Image:
    """Centre [img] on a square canvas, its width = width_frac of the canvas."""
    w = round(canvas * width_frac)
    h = round(img.height * w / img.width)
    scaled = img.resize((w, h), Image.LANCZOS)
    base = Image.new("RGBA", (canvas, canvas), (*bg, 255) if bg else (0, 0, 0, 0))
    base.alpha_composite(scaled, ((canvas - w) // 2, (canvas - h) // 2))
    return base


def rounded(img: Image.Image, radius_frac: float, circle=False) -> Image.Image:
    n = img.width
    mask = Image.new("L", (n * 4, n * 4), 0)
    d = ImageDraw.Draw(mask)
    if circle:
        d.ellipse((0, 0, n * 4 - 1, n * 4 - 1), fill=255)
    else:
        d.rounded_rectangle((0, 0, n * 4 - 1, n * 4 - 1), radius=int(n * 4 * radius_frac), fill=255)
    mask = mask.resize((n, n), Image.LANCZOS)
    out = img.copy()
    out.putalpha(Image.fromarray(np.minimum(np.asarray(img.getchannel("A")), np.asarray(mask))))
    return out


PLACES = {"res/": "app/src/main/res/", "hosting/icon.png": "hosting/public/icon.png", "docs/": "docs/"}


def save(img: Image.Image, rel: str):
    if rel.startswith("check/"):
        return  # previews only used while designing
    for k, v in PLACES.items():
        if rel.startswith(k):
            rel = v + rel[len(k):]
            break
    path = os.path.join(ROOT, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    if rel.endswith(".webp"):
        img.save(path, "WEBP", lossless=True, method=6)
    else:
        img.save(path, "PNG")


# Adaptive icon: 108dp layers. Art width 52% keeps the rounded corners inside a circle mask.
densities = {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}
for name, f in densities.items():
    fg = round(108 * f)
    save(place(art, fg, 0.58), f"res/mipmap-{name}/ic_launcher_foreground.webp")
    save(place(mono_art, fg, 0.58), f"res/mipmap-{name}/ic_launcher_monochrome.webp")
    legacy = round(48 * f)
    full = place(art, legacy, 0.74, bg=BG)
    save(rounded(full, 0.22), f"res/mipmap-{name}/ic_launcher.webp")
    save(rounded(place(art, legacy, 0.68, bg=BG), 0, circle=True), f"res/mipmap-{name}/ic_launcher_round.webp")

# Sign-in screen logo (clipped to a rounded square in the app).
save(place(art, 512, 0.70, bg=BG), "res/drawable-nodpi/brand_logo.webp")
# Invite web page favicon/preview and the README badge: rounded square with transparent corners.
web = rounded(place(art, 512, 0.72, bg=BG), 0.22)
save(web, "hosting/icon.png")
save(web, "docs/app-icon.png")
# Big previews to check by eye.
save(place(art, 432, 0.58, bg=BG), "check/adaptive_square.png")
save(rounded(place(art, 432, 0.58, bg=BG), 0, circle=True), "check/adaptive_circle.png")
save(place(mono_art, 432, 0.58, bg=(40, 40, 46)), "check/mono.png")
print("Icons written.")
