import math
from PIL import Image, ImageDraw, ImageFilter

S = 2048  # supersampled working size

def lerp(a, b, t): return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))
C1, C2 = (255, 107, 87), (255, 190, 80)       # coral -> amber
BG1, BG2 = (74, 58, 210), (16, 14, 42)         # violet -> deep navy

def background(size):
    img = Image.new("RGB", (size, size))
    px = img.load()
    for y in range(size):
        for x in range(size):
            t = (x + y) / (2 * size)
            px[x, y] = lerp(BG1, BG2, min(1, t * 1.15))
    glow = Image.new("L", (size, size), 0)
    ImageDraw.Draw(glow).ellipse((-size*0.2, -size*0.3, size*0.75, size*0.55), fill=70)
    glow = glow.filter(ImageFilter.GaussianBlur(size * 0.12))
    img.paste((255, 255, 255), mask=glow)
    return img

def stamp(layer, pts, width, colors):
    d = ImageDraw.Draw(layer)
    r = width / 2
    for (x, y), c in zip(pts, colors):
        d.ellipse((x - r, y - r, x + r, y + r), fill=c)

def mark(size, scale=1.0, fg=(255, 255, 255, 255), track=(255, 255, 255, 38)):
    """Transparent RGBA layer with ring + chevron-A, mark diameter = size*0.675*scale."""
    L = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    cx = cy = size / 2
    R = size * 0.30 * scale
    w = size * 0.082 * scale
    # track (remaining quarter)
    pts, cols = [], []
    for i in range(0, 1001):
        a = math.radians(-90 + 270 + 90 * i / 1000)
        pts.append((cx + R * math.cos(a), cy + R * math.sin(a))); cols.append(track)
    track = Image.new("RGBA", (size, size), (0, 0, 0, 0)); stamp(track, pts, w, cols)
    L.alpha_composite(track)
    # progress arc 270deg with gradient
    pts, cols = [], []
    n = 1800
    for i in range(n + 1):
        t = i / n
        a = math.radians(-90 + 270 * t)
        pts.append((cx + R * math.cos(a), cy + R * math.sin(a))); cols.append(lerp(C1, C2, t) + (255,))
    arc = Image.new("RGBA", (size, size), (0, 0, 0, 0)); stamp(arc, pts, w, cols)
    L.alpha_composite(arc)
    # end spark
    ex, ey = pts[-1]
    d = ImageDraw.Draw(L); rr = w * 0.30
    d.ellipse((ex - rr, ey - rr, ex + rr, ey + rr), fill=fg)
    # chevron A
    d = ImageDraw.Draw(L)
    sw = size * 0.074 * scale
    apex = (cx, cy - size * 0.165 * scale)
    left = (cx - size * 0.108 * scale, cy + size * 0.135 * scale)
    right = (cx + size * 0.108 * scale, cy + size * 0.135 * scale)
    d.line([left, apex, right], fill=fg, width=int(sw), joint="curve")
    for p in (left, apex, right):
        d.ellipse((p[0] - sw/2, p[1] - sw/2, p[0] + sw/2, p[1] + sw/2), fill=fg)
    # crossbar in accent gradient
    by = cy + size * 0.07 * scale
    bw = size * 0.052 * scale
    bar = Image.new("RGBA", (size, size), (0, 0, 0, 0))
    bpts = [(cx - bw + 2 * bw * i / 200, by) for i in range(201)]
    stamp(bar, bpts, sw * 0.62, [lerp(C1, C2, i / 200) + (255,) for i in range(201)])
    L.alpha_composite(bar)
    return L

def rounded(img, radius_frac):
    m = Image.new("L", img.size, 0)
    ImageDraw.Draw(m).rounded_rectangle((0, 0, img.size[0]-1, img.size[1]-1), img.size[0]*radius_frac, fill=255)
    out = img.convert("RGBA"); out.putalpha(m); return out

def circle(img):
    m = Image.new("L", img.size, 0); ImageDraw.Draw(m).ellipse((0, 0, img.size[0]-1, img.size[1]-1), fill=255)
    out = img.convert("RGBA"); out.putalpha(m); return out

if __name__ == "__main__":
    bg = background(S)
    full = bg.convert("RGBA"); full.alpha_composite(mark(S))        # full-bleed square
    full.convert("RGB").resize((512, 512), Image.LANCZOS).save("icon_512.png")
    rounded(full, 0.22).resize((1024, 1024), Image.LANCZOS).save("logo_1024.png")

    # adaptive foreground: 432px layer, mark inside safe zone
    fg = mark(S, scale=0.86).resize((432, 432), Image.LANCZOS)
    fg.save("ic_launcher_foreground.png")

    # legacy mipmaps
    import os
    dens = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}
    leg = bg.convert("RGBA"); leg.alpha_composite(mark(S, 0.9))
    for k, px in dens.items():
        os.makedirs(f"mipmap-{k}", exist_ok=True)
        rounded(leg, 0.22).resize((px, px), Image.LANCZOS).save(f"mipmap-{k}/ic_launcher.png")
        circle(leg).resize((px, px), Image.LANCZOS).save(f"mipmap-{k}/ic_launcher_round.png")
    print("done")
