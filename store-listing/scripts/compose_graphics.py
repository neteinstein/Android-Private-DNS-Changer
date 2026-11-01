#!/usr/bin/env python3
"""Turns the raw captures in store-listing/source/ into the files the Play Console takes.

The captures come from StoreListingCaptures (app/src/test/.../store/), which renders the real app
screens and the real Glance widget with Robolectric. This script:

- frames each phone screen on the brand gradient with a two-line caption (CAPTIONS), as a
  1080 x 1920 RGB PNG (9:16, no alpha); the order of CAPTIONS is the order on the listing;
- draws a home screen around the widget renders (wallpaper, clock, the widget on and off);
- builds the 1024 x 500 feature graphic (no alpha) from the icon and a widget render;
- copies the 512 x 512 icon.

Output goes to store-listing/listings/<locale>/graphics/, the layout Gradle Play Publisher reads.
Needs Pillow (pip install pillow). Uses Inter if installed, else DejaVu Sans.
Run from anywhere: python3 store-listing/scripts/compose_graphics.py
"""

from pathlib import Path

from PIL import Image, ImageDraw, ImageFilter, ImageFont

STORE = Path(__file__).resolve().parent.parent
SOURCE = STORE / "source"
LOCALE = "en-US"
GRAPHICS = STORE / "listings" / LOCALE / "graphics"

WIDTH, HEIGHT = 1080, 1920
SCREEN_WIDTH = 760
CAPTION_TOP = 96
CORNER = 46

# Brand gradient around the launcher icon's background colour (#1B5E9E).
BRAND = [(0x13, 0x47, 0x7A), (0x1B, 0x5E, 0x9E), (0x2A, 0x78, 0xB8)]
INK = (255, 255, 255)
ACCENT = (0xC6, 0xE2, 0xFF)

# (output name, source capture or None for the home screen, caption line 1, caption line 2)
CAPTIONS = [
    ("1", "01_on", "Private DNS on or off,", "in one tap."),
    ("2", None, "Right on your", "home screen."),
    ("3", "03_off_dark", "Pick the provider", "it turns on."),
    ("4", "04_setup", "One-time setup", "with one adb command."),
]

FONT_CANDIDATES = {
    "bold": ["/usr/share/fonts/opentype/inter/Inter-Bold.otf", "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf"],
    "regular": ["/usr/share/fonts/opentype/inter/Inter-Regular.otf", "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"],
    "light": ["/usr/share/fonts/opentype/inter/Inter-Light.otf", "/usr/share/fonts/truetype/dejavu/DejaVuSans.ttf"],
}


def font(weight, size):
    for path in FONT_CANDIDATES[weight]:
        if Path(path).exists():
            return ImageFont.truetype(path, size)
    return ImageFont.load_default(size)


def lerp(a, b, t):
    return tuple(round(x + (y - x) * t) for x, y in zip(a, b))


def brand_background(size):
    """Diagonal brand gradient with two soft white glows."""
    w, h = size
    small = Image.new("RGB", (max(1, w // 8), max(1, h // 8)))
    px = small.load()
    sw, sh = small.size
    for y in range(sh):
        for x in range(sw):
            t = (x / sw + y / sh) / 2
            px[x, y] = lerp(BRAND[0], BRAND[1], t / 0.55) if t < 0.55 else lerp(BRAND[1], BRAND[2], (t - 0.55) / 0.45)
    image = small.resize(size, Image.BICUBIC)
    glow = Image.new("L", size, 0)
    draw = ImageDraw.Draw(glow)
    draw.ellipse((-0.35 * w, -0.12 * h, 0.75 * w, 0.45 * h), fill=40)
    draw.ellipse((0.45 * w, 0.62 * h, 1.4 * w, 1.25 * h), fill=30)
    glow = glow.filter(ImageFilter.GaussianBlur(w * 0.12))
    return Image.composite(Image.new("RGB", size, INK), image, glow)


def rounded_mask(size, radius, scale=4):
    big = Image.new("L", (size[0] * scale, size[1] * scale), 0)
    ImageDraw.Draw(big).rounded_rectangle((0, 0, big.width - 1, big.height - 1), radius * scale, fill=255)
    return big.resize(size, Image.LANCZOS)


def shadow(canvas, box, radius, blur=28, opacity=90):
    layer = Image.new("L", canvas.size, 0)
    x0, y0, x1, y1 = box
    ImageDraw.Draw(layer).rounded_rectangle((x0, y0 + 14, x1, y1 + 14), radius, fill=opacity)
    layer = layer.filter(ImageFilter.GaussianBlur(blur))
    canvas.paste(Image.new("RGB", canvas.size, (0, 20, 40)), (0, 0), layer)


def paste_rounded(canvas, image, xy, radius):
    image = image.convert("RGB")
    x, y = xy
    shadow(canvas, (x, y, x + image.width, y + image.height), radius)
    canvas.paste(image, xy, rounded_mask(image.size, radius))


def caption(canvas, line1, line2, top=CAPTION_TOP, size=78, width=WIDTH):
    draw = ImageDraw.Draw(canvas)
    for text, colour, offset in ((line1, INK, 0), (line2, ACCENT, int(size * 1.18))):
        f = font("bold", size)
        while draw.textlength(text, font=f) > width - 120 and size > 40:
            size -= 2
            f = font("bold", size)
        draw.text(((width - draw.textlength(text, font=f)) / 2, top + offset), text, font=f, fill=colour)
    return top + int(size * 2.4)


def framed_screen(name, line1, line2):
    canvas = brand_background((WIDTH, HEIGHT))
    below = caption(canvas, line1, line2) + 70
    screen = Image.open(SOURCE / f"{name}.png").convert("RGB")
    scale = SCREEN_WIDTH / screen.width
    screen = screen.resize((SCREEN_WIDTH, round(screen.height * scale)), Image.LANCZOS)
    # Show the top of the screen; the frame runs off the bottom edge like a phone held up.
    screen = screen.crop((0, 0, SCREEN_WIDTH, min(screen.height, HEIGHT - below + CORNER)))
    paste_rounded(canvas, screen, ((WIDTH - SCREEN_WIDTH) // 2, below), CORNER)
    return canvas


def widget(name, height):
    image = Image.open(SOURCE / f"{name}.png").convert("RGB")
    return image.resize((round(image.width * height / image.height), height), Image.LANCZOS)


def home_screen(line1, line2):
    """A phone home screen around the real widget renders: wallpaper, clock, the widget on and off."""
    canvas = brand_background((WIDTH, HEIGHT))
    below = caption(canvas, line1, line2) + 70
    phone_w = SCREEN_WIDTH
    phone_h = HEIGHT - below + CORNER
    x0 = (WIDTH - phone_w) // 2

    # Wallpaper: a dusk gradient, distinct from the brand background.
    wall = Image.new("RGB", (phone_w, phone_h))
    px = wall.load()
    top, bottom = (0x2B, 0x32, 0x5C), (0x7A, 0x5C, 0x8E)
    for y in range(phone_h):
        row = lerp(top, bottom, y / phone_h)
        for x in range(phone_w):
            px[x, y] = row
    draw = ImageDraw.Draw(wall)
    draw.text((phone_w / 2, 120), "9:41", font=font("light", 150), fill=INK, anchor="mm")
    draw.text((phone_w / 2, 225), "Saturday, 1 November", font=font("regular", 34), fill=INK, anchor="mm")

    margin = 48
    wide_on = widget("widget_on_wide", 150)
    wall.paste(wide_on, (margin, 330), rounded_mask(wide_on.size, 40))
    small_off = widget("widget_off_small", 150)
    wall.paste(small_off, (phone_w - margin - small_off.width, 330), rounded_mask(small_off.size, 40))

    draw.text((margin, 520), "Tap to switch.", font=font("bold", 36), fill=INK)
    draw.text((margin, 568), "The wide widget shows the provider;", font=font("regular", 30), fill=ACCENT)
    draw.text((margin, 606), "the small one is just the switch.", font=font("regular", 30), fill=ACCENT)

    wide_off = widget("widget_off_wide", 150)
    wall.paste(wide_off, (margin, 700), rounded_mask(wide_off.size, 40))
    small_on = widget("widget_on_small", 150)
    wall.paste(small_on, (phone_w - margin - small_on.width, 700), rounded_mask(small_on.size, 40))

    paste_rounded(canvas, wall, (x0, below), CORNER)
    return canvas


def feature_graphic():
    w, h = 1024, 500
    canvas = brand_background((w, h))
    icon = Image.open(SOURCE / "icon.png").convert("RGB").resize((150, 150), Image.LANCZOS)
    paste_rounded(canvas, icon, (64, 92), 34)
    draw = ImageDraw.Draw(canvas)
    draw.text((64, 280), "Private DNS Changer", font=font("bold", 54), fill=INK)
    draw.text((64, 352), "Private DNS on and off,", font=font("regular", 34), fill=ACCENT)
    draw.text((64, 396), "from a widget or Quick Settings.", font=font("regular", 34), fill=ACCENT)
    on = widget("widget_on_wide", 128)
    off = widget("widget_off_wide", 128)
    paste_rounded(canvas, on, (w - on.width - 56, 106), 34)
    paste_rounded(canvas, off, (w - off.width - 56, 266), 34)
    return canvas


def save(image, folder, name):
    out = GRAPHICS / folder
    out.mkdir(parents=True, exist_ok=True)
    image.save(out / f"{name}.png", optimize=True)


def main():
    missing = [p for p in ("01_on", "03_off_dark", "04_setup", "icon", "widget_on_wide") if not (SOURCE / f"{p}.png").exists()]
    if missing:
        raise SystemExit(f"Missing captures in {SOURCE}: {missing}. Run StoreListingCaptures first (see store/README.md).")
    shots = GRAPHICS / "phone-screenshots"
    for old in shots.glob("*.png"):
        old.unlink()
    for name, capture, line1, line2 in CAPTIONS:
        image = framed_screen(capture, line1, line2) if capture else home_screen(line1, line2)
        save(image, "phone-screenshots", name)
    save(feature_graphic(), "feature-graphic", "1")
    save(Image.open(SOURCE / "icon.png").convert("RGBA").resize((512, 512)), "icon", "1")
    print(f"Wrote {len(CAPTIONS)} screenshots, the feature graphic and the icon to {GRAPHICS}")


if __name__ == "__main__":
    main()
