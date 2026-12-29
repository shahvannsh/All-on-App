"""Frames raw phone screenshots for Play Store (1080x1920, caption on top).
Put raw screenshots in store_assets/raw/ named like 01_today.png, 02_plan.png ... (the word picks the caption)."""
import glob, os
from PIL import Image, ImageDraw, ImageFont, ImageFilter

HERE = os.path.dirname(os.path.abspath(__file__))
RES = os.path.join(HERE, "..", "app", "src", "main", "res", "font")
CAPTIONS = {   # matched against the file name, e.g. 01_today.png
    "today": "Your whole day on one screen",
    "plan": "A plan built around you",
    "session": "Guided workouts with demos",
    "workout": "Guided workouts with demos",
    "habits": "Habits and streaks that stick",
    "progress": "Track real progress",
    "voice": "Just say it",
    "todo": "Tasks that remind you",
    "alarm": "Smart alarms",
}
def caption_for(path):
    name = os.path.basename(path).lower()
    for key, text in CAPTIONS.items():
        if key in name: return text
    return ""

W, H = 1080, 1920

def font(w, s): return ImageFont.truetype(os.path.join(RES, f"poppins_{w}.ttf"), s)

def background():
    img = Image.new("RGB", (W, H)); d = ImageDraw.Draw(img)
    c1, c2 = (20, 18, 44), (76, 63, 200)
    for y in range(H):
        t = y / H
        d.line([(0, y), (W, y)], fill=tuple(int(c1[i] + (c2[i] - c1[i]) * t) for i in range(3)))
    return img

def wrap(d, text, f, maxw):
    words, lines, cur = text.split(), [], ""
    for w in words:
        t = (cur + " " + w).strip()
        if d.textlength(t, font=f) <= maxw: cur = t
        else: lines.append(cur); cur = w
    lines.append(cur); return lines

os.makedirs(os.path.join(HERE, "screenshots"), exist_ok=True)
files = sorted(glob.glob(os.path.join(HERE, "raw", "*.*")))
for i, path in enumerate(files):
    bg = background(); d = ImageDraw.Draw(bg)
    cap = caption_for(path)
    f = font("bold", 76)
    y = 110
    for line in wrap(d, cap, f, W - 160):
        w = d.textlength(line, font=f); d.text(((W - w) / 2, y), line, font=f, fill="white"); y += 96
    shot = Image.open(path).convert("RGB")
    maxh = H - (y + 40) - 70
    tw = 800; th = int(shot.height * tw / shot.width)
    if th > maxh: th = maxh; tw = int(shot.width * th / shot.height)
    shot = shot.resize((tw, th), Image.LANCZOS)
    r = 56
    mask = Image.new("L", (tw, th), 0); ImageDraw.Draw(mask).rounded_rectangle((0, 0, tw - 1, th - 1), r, fill=255)
    x, top = (W - tw) // 2, y + 40
    shadow = Image.new("RGBA", (W, H), (0, 0, 0, 0))
    ImageDraw.Draw(shadow).rounded_rectangle((x, top + 18, x + tw, top + th + 18), r, fill=(0, 0, 0, 120))
    shadow = shadow.filter(ImageFilter.GaussianBlur(24))
    bg = Image.alpha_composite(bg.convert("RGBA"), shadow).convert("RGB")
    ImageDraw.Draw(bg).rounded_rectangle((x - 8, top - 8, x + tw + 8, top + th + 8), r + 8, fill=(255, 255, 255))
    bg.paste(shot, (x, top), mask)
    bg.save(os.path.join(HERE, "screenshots", f"screenshot_{i + 1:02d}.png"))
print("made", len(files))
