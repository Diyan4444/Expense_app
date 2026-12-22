"""
Builds every app icon file from docs/icon-source.png (a finished rounded-square icon:
leather wallet with three people, on a dark glowing background).

    pip install pillow numpy scipy
    python tools/make_icons.py          # run from the project folder

Adaptive icons need the artwork and the background as separate layers, so the wallet and people
are cut out by colour; the background becomes a soft dark radial gradient. Older phones, the
sign-in logo, the invite page and the README use the full original artwork.
"""
import os
import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy import ndimage

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC = os.path.join(ROOT, "docs", "icon-source.png")
PLACES = {"res/": "app/src/main/res/", "hosting/icon.png": "hosting/public/icon.png", "docs/": "docs/"}
CHECK = os.environ.get("ICON_CHECK_DIR")  # set while designing to also write preview images

img = Image.open(SRC).convert("RGB")
src = np.asarray(img).astype(np.float32)
H, W = src.shape[:2]
mx, mn = src.max(axis=2), src.min(axis=2)
sat = (mx - mn) / np.maximum(mx, 1)

# ---------- 1. The artwork: the big coloured shapes (wallet + bodies, three heads) ----------
art = (sat > 0.22) & (mx > 105)
art = ndimage.binary_fill_holes(ndimage.binary_closing(art, iterations=3))
lab, n = ndimage.label(art)
sizes = ndimage.sum(art, lab, range(1, n + 1))
big = [i + 1 for i in np.argsort(sizes)[::-1][:4] if sizes[i] > 10000]  # drops sparkles and glow
mask = np.isin(lab, big)
mask = ndimage.gaussian_filter(mask.astype(np.float32), 3.0) > 0.5  # smooth, round outlines
alpha = ndimage.gaussian_filter(mask.astype(np.float32), 1.1)
ys, xs = np.where(mask)
box = (xs.min() - 6, ys.min() - 6, xs.max() + 7, ys.max() + 7)
art_rgba = Image.fromarray(np.dstack([src, alpha * 255]).astype(np.uint8)).crop(box)

# Soft shadow under the artwork, so it sits on the background like in the original.
shadow_a = ndimage.gaussian_filter(np.roll(mask.astype(np.float32), 18, axis=0), 14) * 0.55
shadow = Image.fromarray(np.dstack([np.zeros_like(src), shadow_a * 255]).astype(np.uint8)).crop(box)
art_with_shadow = Image.alpha_composite(shadow, art_rgba)

# ---------- 2. One-colour version (themed icons): the same design drawn as a flat silhouette ----------
def mono_glyph(w: int, h: int) -> Image.Image:
    k = 4  # supersample for smooth edges
    W4, H4 = w * k, h * k
    m = Image.new("L", (W4, H4), 0)
    d = ImageDraw.Draw(m)
    g = 0.022 * W4  # gap between shapes

    def X(f): return f * W4
    def Y(f): return f * H4

    # bodies (tops of three people peeking out of the wallet)
    for cx, cy, r in [(0.30, 0.50, 0.17), (0.70, 0.50, 0.17), (0.50, 0.57, 0.13)]:
        d.ellipse((X(cx - r), Y(cy) - X(r), X(cx + r), Y(cy) + X(r)), fill=255)
    # wallet body, with a gap above it
    top = Y(0.47)
    d.rounded_rectangle((X(0.03) - g, top - g, X(0.90) + g, Y(1.0) + g), radius=X(0.15) + g, fill=0)
    d.rounded_rectangle((X(0.03), top, X(0.90), Y(1.0)), radius=X(0.15), fill=255)
    # clasp flap on the right, outlined, with the snap as a hole
    fl = (X(0.68), Y(0.62), X(1.0), Y(0.86))
    d.rounded_rectangle((fl[0] - g, fl[1] - g, fl[2], fl[3] + g), radius=X(0.09) + g, fill=0)
    d.rounded_rectangle(fl, radius=X(0.09), fill=255)
    sx, sy, sr = X(0.83), Y(0.74), X(0.045)
    d.ellipse((sx - sr, sy - sr, sx + sr, sy + sr), fill=0)
    # heads, each with a gap ring so they stand apart from the bodies
    for cx, cy, r in [(0.30, 0.17, 0.135), (0.70, 0.16, 0.135), (0.50, 0.30, 0.105)]:
        d.ellipse((X(cx - r) - g, Y(cy) - X(r) - g, X(cx + r) + g, Y(cy) + X(r) + g), fill=0)
        d.ellipse((X(cx - r), Y(cy) - X(r), X(cx + r), Y(cy) + X(r)), fill=255)
    m = m.resize((w, h), Image.LANCZOS)
    out = Image.new("RGBA", (w, h), (255, 255, 255, 0))
    out.putalpha(m)
    return out


mono_rgba = mono_glyph(art_rgba.width, art_rgba.height)

# ---------- 3. The original as a finished icon: square crop, rounded corners transparent ----------
sq_mx = mx > 6
rows, cols = np.where(sq_mx.any(axis=1))[0], np.where(sq_mx.any(axis=0))[0]
cx, cy = (cols.min() + cols.max()) // 2, (rows.min() + rows.max()) // 2
half = min(cols.max() - cols.min(), rows.max() - rows.min()) // 2 - 4
full = img.crop((cx - half, cy - half, cx + half, cy + half)).convert("RGBA")


def rounded(im: Image.Image, radius_frac: float, circle=False) -> Image.Image:
    n_ = im.width
    m = Image.new("L", (n_ * 4, n_ * 4), 0)
    d = ImageDraw.Draw(m)
    if circle:
        d.ellipse((0, 0, n_ * 4 - 1, n_ * 4 - 1), fill=255)
    else:
        d.rounded_rectangle((0, 0, n_ * 4 - 1, n_ * 4 - 1), radius=int(n_ * 4 * radius_frac), fill=255)
    m = m.resize((n_, n_), Image.LANCZOS)
    out = im.copy()
    out.putalpha(Image.fromarray(np.minimum(np.asarray(im.getchannel("A")), np.asarray(m))))
    return out


full_icon = rounded(full, 0.22)


# ---------- 4. Background layer: dark warm radial glow ----------
def background(size: int) -> Image.Image:
    yy, xx = np.mgrid[0:size, 0:size].astype(np.float32)
    r = np.hypot(xx - size / 2, yy - size * 0.47) / (size * 0.62)
    t = np.clip(r, 0, 1) ** 1.4
    inner, outer = np.array([46, 34, 30]), np.array([16, 12, 12])
    rgb = inner[None, None, :] * (1 - t[..., None]) + outer[None, None, :] * t[..., None]
    return Image.fromarray(np.dstack([rgb, np.full((size, size), 255)]).astype(np.uint8))


def place(im: Image.Image, canvas: int, width_frac: float, bg: Image.Image | None = None) -> Image.Image:
    w = round(canvas * width_frac)
    h = round(im.height * w / im.width)
    scaled = im.resize((w, h), Image.LANCZOS)
    base = bg.copy() if bg is not None else Image.new("RGBA", (canvas, canvas), (0, 0, 0, 0))
    base.alpha_composite(scaled, ((canvas - w) // 2, (canvas - h) // 2 + round(canvas * 0.01)))
    return base


def save(im: Image.Image, rel: str):
    if rel.startswith("check/"):
        if not CHECK:
            return
        path = os.path.join(CHECK, rel[len("check/"):])
    else:
        for k, v in PLACES.items():
            if rel.startswith(k):
                rel = v + rel[len(k):]
                break
        path = os.path.join(ROOT, rel)
    os.makedirs(os.path.dirname(path), exist_ok=True)
    if path.endswith(".webp"):
        im.save(path, "WEBP", lossless=True, method=6)
    else:
        im.save(path, "PNG", optimize=True)


ART_W = 0.60  # share of the 108dp adaptive canvas; keeps the wallet's corners inside a circle mask
for name, f in {"mdpi": 1, "hdpi": 1.5, "xhdpi": 2, "xxhdpi": 3, "xxxhdpi": 4}.items():
    fg = round(108 * f)
    save(place(art_with_shadow, fg, ART_W), f"res/mipmap-{name}/ic_launcher_foreground.webp")
    save(place(mono_rgba, fg, ART_W), f"res/mipmap-{name}/ic_launcher_monochrome.webp")
    save(background(fg), f"res/mipmap-{name}/ic_launcher_background.webp")
    legacy = round(48 * f)
    save(full_icon.resize((legacy, legacy), Image.LANCZOS), f"res/mipmap-{name}/ic_launcher.webp")
    save(rounded(full.resize((legacy, legacy), Image.LANCZOS), 0, circle=True), f"res/mipmap-{name}/ic_launcher_round.webp")

save(full.resize((512, 512), Image.LANCZOS).convert("RGB").convert("RGBA"), "res/drawable-nodpi/brand_logo.webp")
save(full_icon.resize((512, 512), Image.LANCZOS), "hosting/icon.png")
save(full_icon.resize((512, 512), Image.LANCZOS), "docs/app-icon.png")

if CHECK:
    c = 432
    adaptive = place(art_with_shadow, c, ART_W, background(c))
    save(rounded(adaptive, 0, circle=True), "check/circle.png")
    save(rounded(adaptive, 0.3), "check/squircle.png")
    save(place(mono_rgba, c, ART_W, Image.new("RGBA", (c, c), (40, 40, 46, 255))), "check/mono.png")
print("Icons written.")
