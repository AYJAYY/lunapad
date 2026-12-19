"""
Renders Lunapad's desktop wallpapers: original, painterly scenes in the spirit of early-2000s desktop
photography (soft volumetric clouds, textured fields, haze, natural light). No photos are used; every
pixel comes from the noise and shading below, so the output is reproducible from the seeds.

    python tools/wallpapers/render.py            # writes app/src/main/res/drawable-nodpi/wp_*.webp
    python tools/wallpapers/render.py --preview  # also writes PNG previews next to this script
    python tools/wallpapers/render.py --wide     # landscape versions for the web app: web/img/wp_*_wide.webp
"""
import sys
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

WIDE = "--wide" in sys.argv
W, H = (1920, 1200) if WIDE else (1080, 2400)
ROOT = Path(__file__).resolve().parents[2]
OUT = ROOT / "web" / "img" if WIDE else ROOT / "app" / "src" / "main" / "res" / "drawable-nodpi"
SUFFIX = "_wide" if WIDE else ""

YY, XX = np.mgrid[0:H, 0:W].astype(np.float32)


# ---------------------------------------------------------------- helpers

def fbm(scale, octaves=6, seed=0, sx=1.0, sy=1.0, gain=0.5, w=W, h=H):
    """Fractal value noise in [0, 1]; scale is the size of the largest feature in pixels."""
    rng = np.random.default_rng(seed)
    acc = np.zeros((h, w), np.float32)
    amp, total = 1.0, 0.0
    for o in range(octaves):
        cell = scale / (2 ** o)
        gw = max(2, int(w / (cell * sx)) + 2)
        gh = max(2, int(h / (cell * sy)) + 2)
        grid = Image.fromarray(rng.random((gh, gw), dtype=np.float32), mode="F")
        acc += amp * np.asarray(grid.resize((w, h), Image.BICUBIC), np.float32)
        total += amp
        amp *= gain
    acc /= total
    lo, hi = np.percentile(acc, [1, 99])
    return np.clip((acc - lo) / (hi - lo), 0, 1)


def fbm1d(n, scale, octaves=5, seed=0, gain=0.5):
    rng = np.random.default_rng(seed)
    x = np.arange(n, dtype=np.float32)
    acc = np.zeros(n, np.float32)
    amp, total = 1.0, 0.0
    for o in range(octaves):
        cell = scale / (2 ** o)
        pts = rng.random(int(n / cell) + 3).astype(np.float32)
        xs = np.arange(len(pts)) * cell
        acc += amp * np.interp(x, xs, pts)
        total += amp
        amp *= gain
    return acc / total


def smooth(e0, e1, x):
    t = np.clip((x - e0) / (e1 - e0), 0, 1)
    return t * t * (3 - 2 * t)


def col(*c):
    return np.array(c, np.float32)


def mix(a, b, t):
    t = np.asarray(t, np.float32)
    if t.ndim == 2:
        t = t[..., None]
    return a * (1 - t) + b * t


def ramp(t, stops):
    """Colour ramp: stops = [(pos, (r, g, b)), ...] with pos ascending; t is an HxW array."""
    out = np.zeros(t.shape + (3,), np.float32)
    for c in range(3):
        out[..., c] = np.interp(t, [p for p, _ in stops], [s[c] for _, s in stops])
    return out


def glow(cx, cy, radius, strength=1.0):
    d = np.sqrt((XX - cx) ** 2 + (YY - cy) ** 2)
    return strength * np.exp(-d / radius)


def below(profile):
    """Mask of pixels under a per-column y profile, with a 1.5 px soft edge."""
    return np.clip((YY - profile[None, :]) / 1.5 + 0.5, 0, 1)


def clouds(img, seed, top, bottom, cover, lit, shade, scale=380, sx=2.4, sy=1.0, softness=0.22, alpha=0.96, light_dy=14):
    """Cumulus-like clouds: fBm thresholded, brighter where the density falls off toward the light."""
    n = fbm(scale, 5, seed, sx=sx, sy=sy, gain=0.47)
    band = smooth(top - 0.08 * H, top + 0.06 * H, YY) * (1 - smooth(bottom - 0.08 * H, bottom + 0.04 * H, YY))
    d = smooth(1 - cover, 1 - cover + softness, n * band)
    # Light from above: compare with the density a little higher up.
    blur = np.asarray(Image.fromarray((d * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(light_dy)), np.float32) / 255
    below_d = np.roll(blur, -light_dy * 2, axis=0)  # density further down: the cloud's underside
    light = np.clip(1.05 - below_d * 0.25 - blur * 0.45 + (np.roll(blur, light_dy, axis=0) < blur * 0.8) * 0.0, 0, 1)
    light = np.clip(light + (1 - d) * 0.25, 0, 1)
    c = mix(shade, lit, light)
    return mix(img, c, d * alpha)


def save(name, img, preview):
    im = Image.fromarray((np.clip(img, 0, 1) * 255 + 0.5).astype(np.uint8), "RGB")
    OUT.mkdir(parents=True, exist_ok=True)
    im.save(OUT / f"wp_{name}{SUFFIX}.webp", "WEBP", quality=84, method=6)
    if preview:
        im.save(Path(__file__).parent / f"preview_{name}{SUFFIX}.png")
    print(name, (OUT / f"wp_{name}{SUFFIX}.webp").stat().st_size // 1024, "KB")


def dither(img, seed):
    """A little noise so smooth gradients don't band on 8-bit screens."""
    return img + (np.random.default_rng(seed).random(img.shape[:2], dtype=np.float32)[..., None] - 0.5) / 255 * 1.5


# ---------------------------------------------------------------- scenes

def meadow():
    """Green Hill: a bright spring meadow sloping across the frame, a tree line on a far ridge, tall clouds."""
    hz = 0.585 * H
    t = np.clip(YY / hz, 0, 1)
    img = ramp(t, [(0, (0.07, 0.25, 0.70)), (0.45, (0.22, 0.49, 0.89)), (0.8, (0.52, 0.74, 0.97)), (1, (0.80, 0.90, 0.99))])
    img += glow(W * 0.95, H * 0.05, 520, 0.10)[..., None] * col(1, 0.95, 0.8)

    img = clouds(img, 11, 0.06 * H, 0.52 * H, 0.50, col(1, 1, 1), col(0.62, 0.70, 0.84), scale=420, sx=1.6, sy=1.0)
    img = clouds(img, 12, 0.40 * H, 0.57 * H, 0.42, col(0.98, 0.99, 1.0), col(0.70, 0.78, 0.90), scale=200, sx=3.2, alpha=0.8)

    x = np.arange(W, dtype=np.float32)
    # Far ridge with a tree line, hazy.
    ridge = hz + 10 - 30 * fbm1d(W, 500, 4, 3)
    trees = 30 * np.clip(fbm1d(W, 22, 3, 4) - 0.3, 0, 1) * smooth(0.40, 0.55, fbm1d(W, 300, 2, 5))
    m = below(ridge - trees)
    td = np.clip((YY - (ridge - trees)[None, :]) / 40, 0, 1)
    far = ramp(td, [(0, (0.36, 0.55, 0.40)), (1, (0.47, 0.66, 0.42))])
    far *= (0.92 + 0.12 * fbm(26, 3, 6))[..., None]
    img = mix(img, mix(far, col(0.70, 0.82, 0.92), 0.3), m)

    # Mid slope: high on the left, sweeping down to the right.
    s1 = H * (0.605 + 0.085 * (x / W) ** 1.4) - 22 * np.sin(np.pi * x / W) + 10 * (fbm1d(W, 300, 3, 7) - 0.5)
    m1 = below(s1)
    d1 = np.clip((YY - s1[None, :]) / (0.25 * H), 0, 1)
    g1 = ramp(d1, [(0, (0.66, 0.84, 0.25)), (0.25, (0.45, 0.72, 0.15)), (1, (0.20, 0.48, 0.10))])
    patches = fbm(260, 5, 8)
    shadows = smooth(0.55, 0.75, fbm(500, 4, 9, sx=2.0))  # cloud shadows drifting over the grass
    blades = fbm(7, 3, 10, sx=0.35, sy=3.0)
    g1 *= (0.86 + 0.24 * patches)[..., None] * (1 - 0.22 * shadows)[..., None] * (0.9 + 0.18 * blades)[..., None]
    haze = np.exp(-(YY - hz) / (0.06 * H))[..., None]
    g1 = mix(g1, col(0.70, 0.84, 0.90), np.clip(haze * 0.35, 0, 0.35)[..., 0])
    img = mix(img, g1, m1)
    # Sunlit crest along the top of the slope.
    crest = np.exp(-np.abs(YY - s1[None, :]) / 5) * m1
    img += crest[..., None] * col(0.18, 0.16, 0.02)

    # Near slope from the right, a touch darker and richer.
    s2 = H * (0.80 - 0.075 * (x / W)) + 30 * (fbm1d(W, 240, 3, 13) - 0.5)
    m2 = below(s2)
    d2 = np.clip((YY - s2[None, :]) / (0.2 * H), 0, 1)
    g2 = ramp(d2, [(0, (0.52, 0.76, 0.18)), (0.3, (0.32, 0.60, 0.12)), (1, (0.13, 0.36, 0.07))])
    blades2 = fbm(5, 3, 14, sx=0.3, sy=4.0)
    g2 *= (0.88 + 0.22 * fbm(200, 4, 15))[..., None] * (0.85 + 0.25 * blades2)[..., None]
    img = mix(img, g2, m2)
    img += (np.exp(-np.abs(YY - s2[None, :]) / 4) * m2)[..., None] * col(0.14, 0.13, 0.02)

    # Wildflowers in the foreground.
    im = Image.fromarray((np.clip(img, 0, 1) * 255).astype(np.uint8))
    dr = ImageDraw.Draw(im)
    rng = np.random.default_rng(16)
    palette = [(255, 236, 90), (255, 255, 240), (250, 214, 70), (200, 170, 255), (255, 255, 255)]
    for _ in range(2600):
        y = rng.uniform(0.80, 1.0) * H
        x0 = rng.uniform(0, W)
        if y < s2[int(x0) % W] + 6:
            continue
        depth = (y - 0.8 * H) / (0.2 * H)
        if rng.random() > depth ** 1.5 + 0.08:
            continue
        r = 0.8 + 2.6 * depth * rng.uniform(0.5, 1.0)
        c = palette[rng.integers(len(palette))]
        dr.ellipse([x0 - r, y - r * 0.8, x0 + r, y + r * 0.8], fill=c)
    img = np.asarray(im.filter(ImageFilter.GaussianBlur(0.6)), np.float32) / 255
    return dither(img, 17)


def harvest():
    """Harvest: low evening sun over olive hills and a striped wheat field with hay bales."""
    hz = 0.56 * H
    t = np.clip(YY / hz, 0, 1)
    img = ramp(t, [(0, (0.22, 0.27, 0.48)), (0.35, (0.55, 0.47, 0.58)), (0.65, (0.92, 0.64, 0.46)), (0.88, (1.0, 0.80, 0.52)), (1, (1.0, 0.90, 0.66))])
    sx, sy = W * 0.70, hz - 0.035 * H
    img += glow(sx, sy, 260, 0.55)[..., None] * col(1.0, 0.72, 0.38)
    img += glow(sx, sy, 60, 0.6)[..., None] * col(1.0, 0.95, 0.8)
    sun = np.sqrt((XX - sx) ** 2 + (YY - sy) ** 2) < 34
    img[sun] = col(1.0, 0.98, 0.9)

    # Long thin evening clouds, lit from below.
    n = fbm(300, 7, 21, sx=5.0, sy=1.0)
    band = smooth(0.08 * H, 0.2 * H, YY) * (1 - smooth(0.40 * H, 0.52 * H, YY))
    d = smooth(0.52, 0.72, n * band + 0.05)
    lit = np.clip(0.5 + (n - np.roll(n, -10, axis=0)) * 6, 0, 1)
    cc = mix(col(0.48, 0.38, 0.46), col(1.0, 0.70, 0.50), lit)
    img = mix(img, cc, d * 0.9)

    x = np.arange(W, dtype=np.float32)
    hazec = col(0.95, 0.76, 0.55)
    for i, (base, amp, scale, c, haze) in enumerate([
        (hz + 10, 110, 420, col(0.62, 0.58, 0.46), 0.5),
        (hz + 60, 120, 340, col(0.50, 0.53, 0.28), 0.22),
    ]):
        prof = base - amp * fbm1d(W, scale, 4, 30 + i)
        m = below(prof)
        top = np.clip((YY - prof[None, :]) / 90, 0, 1)
        shade = c * (1.18 - 0.3 * top)[..., None] * (0.92 + 0.12 * fbm(90, 4, 40 + i))[..., None]
        shade += glow(sx, sy, 380, 0.15)[..., None] * col(1, 0.7, 0.4)
        img = mix(img, mix(shade, hazec, haze), m)
        img += (np.exp(-np.abs(YY - prof[None, :]) / 3) * m)[..., None] * col(0.25, 0.16, 0.06)

    # Golden wheat field with perspective rows.
    f1 = hz + 0.09 * H + 25 * (fbm1d(W, 500, 3, 50) - 0.5)
    m = below(f1)
    depth = np.clip((YY - hz) / (H - hz), 0.01, 1)
    u = (XX - W * 0.35) / (depth * W)
    rows = 0.5 + 0.5 * np.sin(u * 55)
    wheat = ramp(np.clip((YY - f1[None, :]) / (0.18 * H), 0, 1), [(0, (0.95, 0.78, 0.40)), (0.5, (0.84, 0.62, 0.26)), (1, (0.66, 0.45, 0.16))])
    wheat *= (0.92 + 0.10 * rows)[..., None] * (0.9 + 0.18 * fbm(6, 3, 51, sx=0.4, sy=2.5))[..., None]
    wheat += glow(sx, sy, 500, 0.12)[..., None] * col(1, 0.8, 0.5)
    img = mix(img, wheat, m)

    # Hay bales on the wheat.
    im = Image.fromarray((np.clip(img, 0, 1) * 255).astype(np.uint8))
    dr = ImageDraw.Draw(im)
    for bx, by, r in [(0.16, 0.672, 15), (0.42, 0.668, 12), (0.27, 0.700, 22), (0.74, 0.712, 28)]:
        cx, cy = bx * W, by * H
        L = r * 1.5  # length of the bale, receding to the left
        dr.ellipse([cx - L - r * 0.6, cy + r * 0.6, cx + r * 1.6, cy + r * 1.15], fill=(120, 84, 34))  # shadow
        dr.rectangle([cx - L, cy - r, cx, cy + r], fill=(176, 128, 56))
        dr.ellipse([cx - L - r * 0.45, cy - r, cx - L + r * 0.45, cy + r], fill=(150, 104, 42))
        dr.rectangle([cx - L, cy - r, cx, cy - r * 0.55], fill=(214, 168, 88))  # sunlit top
        dr.ellipse([cx - r * 0.5, cy - r, cx + r * 0.5, cy + r], fill=(232, 192, 110))  # sunlit end
        for k in (0.7, 0.42, 0.16):
            dr.ellipse([cx - r * 0.5 * k, cy - r * k, cx + r * 0.5 * k, cy + r * k], outline=(196, 150, 72), width=max(1, int(r / 10)))
    img = np.asarray(im.filter(ImageFilter.GaussianBlur(0.5)), np.float32) / 255

    # Olive pasture in front, rows sweeping toward the viewer.
    f2 = H * (0.79 + 0.04 * np.sin(x / W * 2.4 + 0.6)) + 20 * (fbm1d(W, 260, 3, 60) - 0.5)
    m = below(f2)
    u2 = (XX - W * 0.6) / (depth * W)
    rows2 = 0.5 + 0.5 * np.sin(u2 * 22 + 2 * fbm(300, 3, 63))
    past = ramp(np.clip((YY - f2[None, :]) / (0.2 * H), 0, 1), [(0, (0.62, 0.64, 0.28)), (0.4, (0.44, 0.50, 0.18)), (1, (0.26, 0.32, 0.10))])
    past *= (0.93 + 0.09 * rows2)[..., None] * (0.86 + 0.24 * fbm(5, 3, 61, sx=0.3, sy=3.5))[..., None]
    img = mix(img, past, m)
    img += (np.exp(-np.abs(YY - f2[None, :]) / 4) * m)[..., None] * col(0.2, 0.15, 0.05)
    return dither(img, 62)


def azure():
    """Azure: looking down at still silver-blue water, rings spreading from a single drop."""
    # Perspective plane: depth grows toward the top of the frame.
    z = 1.0 / (0.12 + YY / H)
    X = (XX - W * 0.58) / W * z
    Z = z
    cz = 1.0 / (0.12 + 0.60)
    r = np.sqrt(X ** 2 + ((Z - cz) * 1.0) ** 2)
    h = np.sin(r * 30 - 1.2) * np.exp(-r * 2.6) * smooth(0.0, 0.05, r)
    h += 0.05 * (fbm(160, 4, 71, sx=4.0) - 0.5) + 0.03 * (fbm(24, 3, 72, sx=4.0) - 0.5)
    gy, gx = np.gradient(h)
    slope = gy * 26 + gx * 8

    t = YY / H
    sky_ref = ramp(t, [(0, (0.86, 0.90, 0.96)), (0.35, (0.64, 0.74, 0.88)), (0.7, (0.35, 0.50, 0.72)), (1, (0.16, 0.28, 0.48))])
    img = sky_ref * (1 + np.clip(slope, -0.6, 0.6))[..., None] * 0.95
    spec = np.clip(-slope * 2.0 - 0.2, 0, 1) ** 2
    img += spec[..., None] * col(1, 1, 1) * 0.45
    img += glow(W * 0.3, -0.1 * H, 700, 0.25)[..., None] * col(1, 1, 1)
    img = mix(img, col(0.90, 0.93, 0.98), (1 - smooth(0, 0.3 * H, YY)) * 0.35)
    return dither(np.clip(img, 0, 1), 73)


def moonrise():
    """Moonrise: a crescent moon over layered hills and misty valleys, a sky full of stars."""
    hz = 0.66 * H
    t = np.clip(YY / hz, 0, 1)
    img = ramp(t, [(0, (0.01, 0.015, 0.05)), (0.45, (0.03, 0.06, 0.18)), (0.85, (0.10, 0.16, 0.38)), (1, (0.20, 0.27, 0.52))])
    band = np.exp(-((XX * 0.55 + YY * 0.25 - 0.62 * W) / (0.22 * W)) ** 2)
    img += (band * fbm(160, 6, 81) ** 2 * 0.16 * (1 - t))[..., None] * col(0.6, 0.7, 1.0)

    rng = np.random.default_rng(82)
    stars = np.zeros((H, W), np.float32)
    n_stars = 1400
    xs = rng.integers(0, W, n_stars); ys = (rng.random(n_stars) ** 1.3 * hz).astype(int)
    b = rng.pareto(2.2, n_stars) * 0.25 + 0.15
    np.add.at(stars, (ys, xs), np.minimum(b, 2.5))
    s8 = Image.fromarray((np.clip(stars, 0, 2.5) * 100).astype(np.uint8), "L")
    halo = np.asarray(s8.filter(ImageFilter.GaussianBlur(1.6)), np.float32) / 100 * 4
    stars = np.clip(stars + halo, 0, 1.4) * (1 - smooth(hz * 0.85, hz, YY))
    img += stars[..., None] * col(0.95, 0.97, 1.0)

    mx, my, mr = W * 0.70, H * 0.21, 74
    img += glow(mx, my, 160, 0.45)[..., None] * col(0.75, 0.80, 1.0)
    img += glow(mx, my, 40, 0.5)[..., None] * col(1, 1, 0.95)
    d = np.sqrt((XX - mx) ** 2 + (YY - my) ** 2)
    d2 = np.sqrt((XX - mx - mr * 0.45) ** 2 + (YY - my + mr * 0.22) ** 2)
    moon = np.clip(mr - d + 0.5, 0, 1) * np.clip(d2 - mr * 0.86 + 0.5, 0, 1)
    surface = 0.88 + 0.12 * fbm(30, 4, 83)
    img = mix(img, col(1.0, 0.97, 0.86) * surface[..., None], moon)

    # Wisps of cloud catching moonlight.
    n = fbm(260, 7, 84, sx=4.0)
    wisp = smooth(0.6, 0.85, n) * smooth(0.10 * H, 0.18 * H, YY) * (1 - smooth(0.36 * H, 0.46 * H, YY))
    img = mix(img, col(0.45, 0.52, 0.72) + glow(mx, my, 300, 0.4)[..., None], wisp * 0.5)

    x = np.arange(W, dtype=np.float32)
    mist = col(0.22, 0.29, 0.52)
    layers = [
        (hz - 0.02 * H, 120, 520, col(0.10, 0.14, 0.30)),
        (hz + 0.05 * H, 140, 440, col(0.06, 0.09, 0.21)),
        (hz + 0.14 * H, 160, 380, col(0.035, 0.05, 0.13)),
        (hz + 0.25 * H, 120, 320, col(0.015, 0.02, 0.06)),
    ]
    for i, (base, amp, scale, c) in enumerate(layers):
        prof = base - amp * fbm1d(W, scale, 5, 90 + i)
        m = below(prof)
        depthc = c * (0.9 + 0.2 * fbm(160, 4, 95 + i))[..., None]
        img = mix(img, depthc, m)
        # Moonlit rim along the ridge, and mist pooling below it.
        rim = np.exp(-np.abs(YY - prof[None, :]) / 3) * m * (0.35 - 0.07 * i)
        img += rim[..., None] * col(0.5, 0.58, 0.85)
        if i < len(layers) - 1:
            pool = np.exp(-np.clip(YY - prof[None, :], 0, None) / (0.05 * H)) * m * (fbm(300, 4, 99 + i, sx=3) * 0.5 + 0.3)
            img = mix(img, mist, pool * 0.45)
    return dither(np.clip(img, 0, 1), 100)


if __name__ == "__main__":
    preview = "--preview" in sys.argv
    for name, fn in [("hill", meadow), ("autumn", harvest), ("azure", azure), ("night", moonrise)]:
        save(name, fn(), preview)
