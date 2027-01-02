#!/usr/bin/env python3
"""Makes content/pictures/*.png: pictures OpenMoji lacks (a table) and scenes for where-words (a ball on the table), words like long and few, and several of a thing for plurals.

Usage: python3 -I tools/make_pictures.py --openmoji DIR
"""
import argparse
import math
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "content" / "pictures"
S = 618  # the OpenMoji PNG size
LINE = 18
BROWN = (166, 121, 57, 255)
DARK = (129, 88, 38, 255)
BLACK = (0, 0, 0, 255)
ORANGE = (241, 179, 22, 255)
WOOD = (234, 198, 150, 255)
PINK = (234, 90, 71, 255)
GREY = (154, 154, 154, 255)
BLUE = (146, 211, 245, 255)
WHITE = (255, 255, 255, 255)
PEEL = (232, 128, 32, 255)
FLESH = (252, 196, 92, 255)

# Plurals OpenMoji draws as one: name -> (hexcode, how many)
PLURALS = {
    "coins": ("1FA99", 3), "boots": ("1F462", 2), "boats": ("1F6A4", 2), "coats": ("1F9E5", 2),
    "teeth": ("1F9B7", 3), "seals": ("1F9AD", 2), "goats": ("1F410", 3),
    "woods": ("1F332", 3), "shoes": ("1F45F", 2), "hooks": ("1FA9D", 2),
}


def table(img, left, top, right, bottom):
    """A table seen from the front: the top spans left..right, the legs reach the floor at bottom."""
    d = ImageDraw.Draw(img)
    w = right - left
    thick = max(40, w * 80 // 478)
    leg = max(46, w * 48 // 478)
    for x in (left + w * 60 // 478, right - w * 60 // 478 - leg):
        d.rectangle((x, top + thick - 10, x + leg, bottom), fill=DARK, outline=BLACK, width=LINE)
    d.rounded_rectangle((left, top, right, top + thick), radius=14, fill=BROWN, outline=BLACK, width=LINE)


def pencil(img, left, right, cy, h=130):
    """A pencil lying with its tip at the left: tip, painted body, metal band, eraser."""
    d = ImageDraw.Draw(img)
    top, bottom, tip = cy - h // 2, cy + h // 2, left + h * 11 // 10
    d.rounded_rectangle((right - h * 6 // 10, top, right, bottom), radius=22, fill=PINK, outline=BLACK, width=LINE)
    d.rectangle((right - h * 11 // 10, top, right - h * 6 // 10, bottom), fill=GREY, outline=BLACK, width=LINE)
    d.rectangle((tip, top, right - h * 11 // 10, bottom), fill=ORANGE, outline=BLACK, width=LINE)
    d.polygon(((tip, top), (left, cy), (tip, bottom)), fill=WOOD, outline=BLACK, width=LINE)
    lead = left + (tip - left) * 4 // 10
    d.polygon(((lead, cy - h * 2 // 10), (left, cy), (lead, cy + h * 2 // 10)), fill=BLACK)


def faded(part, alpha=0.25):
    """`part` made see-through, for the thing a picture compares with."""
    a = part.getchannel("A").point(lambda v: int(v * alpha))
    out = part.copy()
    out.putalpha(a)
    return out


def layer():
    return Image.new("RGBA", (S, S))


def orange_half(img, cx, cy, r, upper):
    """Half an orange cut across, the cut side facing the viewer."""
    d = ImageDraw.Draw(img)
    box = (cx - r, cy - r, cx + r, cy + r)
    start, end = (180, 360) if upper else (0, 180)
    d.pieslice(box, start, end, fill=PEEL, outline=BLACK, width=LINE)
    inner = r - 40
    d.pieslice((cx - inner, cy - inner, cx + inner, cy + inner), start, end, fill=FLESH)
    for k in range(1, 4):
        a = math.radians(start + 45 * k)
        d.line((cx, cy, cx + inner * math.cos(a), cy + inner * math.sin(a)), fill=(255, 236, 170, 255), width=12)
    d.pieslice(box, start, end, outline=BLACK, width=LINE)


def lamp():
    """A bedside lamp, lit; OpenMoji has only an oil lamp."""
    im = layer()
    d = ImageDraw.Draw(im)
    d.rectangle((S / 2 - 22, 330, S / 2 + 22, 530), fill=GREY, outline=BLACK, width=LINE)
    d.rounded_rectangle((180, 510, S - 180, 570), radius=20, fill=BROWN, outline=BLACK, width=LINE)
    d.polygon(((215, 70), (S - 215, 70), (S - 110, 340), (110, 340)), fill=ORANGE, outline=BLACK, width=LINE)
    return im


def farm(moji):
    """A red barn with a cow and a tractor in front."""
    im = layer()
    d = ImageDraw.Draw(im)
    red = (210, 47, 39, 255)
    d.polygon(((140, 410), (140, 200), (210, 90), (S / 2, 40), (S - 210, 90), (S - 140, 200), (S - 140, 410)), fill=red, outline=BLACK, width=LINE)
    d.rectangle((235, 230, S - 235, 410), fill=WHITE, outline=BLACK, width=LINE)
    d.line((235, 230, S - 235, 410), fill=BLACK, width=LINE)
    d.line((S - 235, 230, 235, 410), fill=BLACK, width=LINE)
    d.rectangle((20, 400, S - 20, 590), fill=(177, 204, 51, 255), outline=BLACK, width=LINE)
    put(im, moji.get("1F404", 250), 165, 560)
    put(im, moji.get("1F69C", 250), S - 165, 560)
    return im


def jam(moji):
    """A jar of red jam beside a strawberry."""
    im = layer()
    d = ImageDraw.Draw(im)
    d.rounded_rectangle((90, 150, 430, 560), radius=60, fill=(210, 47, 39, 255), outline=BLACK, width=LINE)
    d.rounded_rectangle((110, 60, 410, 160), radius=20, fill=ORANGE, outline=BLACK, width=LINE)
    d.rounded_rectangle((150, 270, 370, 440), radius=20, fill=WHITE, outline=BLACK, width=LINE)
    put(im, moji.get("1F353", 130), 260, 420)
    put(im, moji.get("1F353", 220), 490, 575)
    return im


def pot():
    """A cooking pot with its lid; OpenMoji's looks like a bowl."""
    im = layer()
    d = ImageDraw.Draw(im)
    for box in ((30, 290, 150, 370), (S - 150, 290, S - 30, 370)):
        d.rounded_rectangle(box, radius=30, outline=BLACK, width=LINE + 12)
    d.rounded_rectangle((100, 230, S - 100, 540), radius=60, fill=BLUE, outline=BLACK, width=LINE)
    d.ellipse((S / 2 - 40, 70, S / 2 + 40, 150), fill=PINK, outline=BLACK, width=LINE)
    d.pieslice((90, 130, S - 90, 350), 180, 360, fill=GREY, outline=BLACK, width=LINE)
    d.rounded_rectangle((75, 225, S - 75, 265), radius=14, fill=GREY, outline=BLACK, width=LINE)
    return im


def kick(moji):
    """A foot and the ball it has kicked."""
    im = layer()
    put(im, moji.get("1F9B5", 430).transpose(Image.FLIP_LEFT_RIGHT).rotate(20, expand=True, resample=Image.BICUBIC), 210, 560)
    put(im, moji.get("26BD", 180), 515, 420)
    return im


def sibling(moji, hexcode, other, little=False):
    """A child beside a faded brother or sister; `little` makes the main child the smaller one."""
    im = layer()
    if little:
        put(im, faded(moji.get(other, 370)), 185, 520)
        put(im, moji.get(hexcode, 240), S - 150, 520)
    else:
        put(im, faded(moji.get(other, 270)), S - 145, 500)
        put(im, moji.get(hexcode, 340), 185, 500)
    return im


def belt():
    """A brown belt with a gold buckle."""
    im = layer()
    d = ImageDraw.Draw(im)
    d.rounded_rectangle((40, 235, S - 40, 383), radius=45, fill=BROWN, outline=BLACK, width=LINE)
    for x in (410, 465, 520):
        d.ellipse((x - 13, 296, x + 13, 322), fill=BLACK)
    d.rounded_rectangle((175, 195, 345, 423), radius=34, fill=ORANGE, outline=BLACK, width=LINE)
    d.rounded_rectangle((220, 242, 300, 376), radius=14, fill=BROWN, outline=BLACK, width=LINE)
    d.rounded_rectangle((210, 298, 315, 320), radius=8, fill=ORANGE, outline=BLACK, width=12)
    return im


def nails():
    """Three silver carpenter nails."""
    im = layer()
    d = ImageDraw.Draw(im)
    silver = (208, 207, 206, 255)
    for cx, top, bottom in ((170, 120, 510), (309, 80, 540), (448, 150, 510)):
        d.polygon(((cx - 24, top + 45), (cx + 24, top + 45), (cx + 24, bottom - 75), (cx, bottom), (cx - 24, bottom - 75)),
                  fill=silver, outline=BLACK, width=LINE)
        d.rounded_rectangle((cx - 56, top, cx + 56, top + 52), radius=16, fill=GREY, outline=BLACK, width=LINE)
    return im


def leash():
    """A red dog leash with handle loop and metal clasp clipped to a collar."""
    im = layer()
    d = ImageDraw.Draw(im)
    red = (210, 47, 39, 255)
    # Collar ring at bottom-right
    d.ellipse((325, 375, 545, 535), fill=ORANGE, outline=BLACK, width=LINE)
    d.ellipse((375, 415, 495, 495), fill=(0, 0, 0, 0), outline=BLACK, width=LINE)
    # Handle loop at top-left (outer black, red band, inner black + transparent hole)
    d.ellipse((65, 65, 255, 255), fill=red, outline=BLACK, width=LINE)
    d.ellipse((115, 115, 205, 205), fill=(0, 0, 0, 0), outline=BLACK, width=LINE)
    # Strap from handle down to clasp
    d.line((215, 215, 375, 395), fill=BLACK, width=54)
    d.line((215, 215, 375, 395), fill=red, width=22)
    # Metal clasp
    d.rounded_rectangle((345, 360, 415, 425), radius=16, fill=GREY, outline=BLACK, width=14)
    return im


def seeds():
    """Three striped sunflower seeds."""
    im = layer()
    d = ImageDraw.Draw(im)
    for cx, cy in ((309, 175), (185, 425), (433, 425)):
        # Smooth teardrop outline (triangle top + semicircle bottom)
        d.ellipse((cx - 64, cy - 28, cx + 64, cy + 100), fill=DARK, outline=BLACK, width=LINE)
        d.polygon(((cx, cy - 108), (cx + 62, cy + 20), (cx - 62, cy + 20)), fill=DARK, outline=BLACK, width=LINE)
        d.ellipse((cx - 48, cy - 14, cx + 48, cy + 84), fill=DARK)
        # Clean inner white stripes staying well inside the outline
        d.line((cx, cy - 66, cx, cy + 72), fill=WHITE, width=14)
        d.line((cx - 24, cy - 14, cx - 18, cy + 62), fill=WHITE, width=10)
        d.line((cx + 24, cy - 14, cx + 18, cy + 62), fill=WHITE, width=10)
    return im


def pails():
    """Two beach pails with handles."""
    im = layer()
    d = ImageDraw.Draw(im)
    for cx, fill in ((185, (234, 90, 71, 255)), (433, (97, 178, 228, 255))):
        d.arc((cx - 95, 130, cx + 95, 330), 180, 360, fill=BLACK, width=LINE)
        d.polygon(((cx - 105, 255), (cx + 105, 255), (cx + 78, 520), (cx - 78, 520)), fill=fill, outline=BLACK, width=LINE)
        d.rounded_rectangle((cx - 120, 230, cx + 120, 275), radius=14, fill=ORANGE, outline=BLACK, width=LINE)
    return im


def roots(moji):
    """A plant above ground with branching roots below."""
    im = layer()
    d = ImageDraw.Draw(im)
    d.rectangle((30, 295, S - 30, 575), fill=WOOD, outline=BLACK, width=LINE)
    d.line((30, 295, S - 30, 295), fill=BLACK, width=LINE)
    put(im, moji.get("1F331", 260), S / 2, 305)
    for pts in (
        ((309, 295), (309, 535)),
        ((309, 340), (225, 420), (150, 480)),
        ((309, 340), (395, 420), (470, 480)),
        ((225, 420), (215, 525)),
        ((395, 420), (405, 525)),
        ((309, 430), (255, 540)),
        ((309, 430), (365, 540)),
    ):
        d.line(pts, fill=BLACK, width=26, joint="curve")
        d.line(pts, fill=BROWN, width=10, joint="curve")
    return im


def day_sky(moji):
    """A bright daytime blue sky with a sun and a white cloud."""
    im = layer()
    d = ImageDraw.Draw(im)
    d.rounded_rectangle((45, 55, S - 45, S - 55), radius=65, fill=BLUE, outline=BLACK, width=LINE)
    put(im, moji.get("2600", 240), 215, 340)
    put(im, moji.get("2601", 310), 400, 470)
    return im


def head_pic(moji):
    """A child with a red arrow pointing to the head."""
    im = layer()
    child = moji.get("1F9D2", 430)
    # Fade the shoulders (bottom quarter) so the head stands out
    cut = round(child.height * 0.72)
    top = child.crop((0, 0, child.width, cut))
    bot = faded(child.crop((0, cut, child.width, child.height)), 0.30)
    x0 = round(370 - child.width / 2)
    y0 = round(540 - child.height)
    im.alpha_composite(top, (x0, y0))
    im.alpha_composite(bot, (x0, y0 + cut))
    d = ImageDraw.Draw(im)
    red = (210, 47, 39, 255)
    d.polygon(((40, 215), (125, 215), (125, 170), (195, 245), (125, 320), (125, 275), (40, 275)),
              fill=red, outline=BLACK, width=14)
    return im


def character_sheet(moji):
    """A brush on a red 田 grid, as for writing characters."""
    im = layer()
    d = ImageDraw.Draw(im)
    red = (210, 47, 39, 255)
    d.rectangle((60, 60, S - 60, S - 60), fill=WHITE, outline=red, width=LINE)
    d.line((S / 2, 60, S / 2, S - 60), fill=red, width=8)
    d.line((60, S / 2, S - 60, S / 2), fill=red, width=8)
    put(im, moji.get("1F58C", 380), S / 2, S / 2 + 190)
    return im


def chinese_bubble():
    """A speech bubble saying 中."""
    im = layer()
    d = ImageDraw.Draw(im)
    d.polygon(((150, 430), (290, 430), (150, 570)), fill=WHITE, outline=BLACK, width=LINE)
    d.rounded_rectangle((40, 50, S - 40, 450), radius=70, fill=WHITE, outline=BLACK, width=LINE)
    d.rectangle((162, 420, 262, 440), fill=WHITE)
    red = (210, 47, 39, 255)
    d.rectangle((190, 160, S - 190, 300), outline=red, width=32)
    d.rectangle((S / 2 - 16, 95, S / 2 + 16, 405), fill=red)
    return im


class Moji:
    def __init__(self, folder):
        self.folder = Path(folder)

    def get(self, hexcode, size):
        """The emoji cropped to its drawing and scaled so its longer side is `size`."""
        im = Image.open(self.folder / f"{hexcode}.png").convert("RGBA")
        im = im.crop(im.getbbox())
        f = size / max(im.size)
        return im.resize((round(im.width * f), round(im.height * f)), Image.LANCZOS)


def put(img, part, cx, bottom):
    """Pastes `part` centered at x = cx with its bottom at y = bottom."""
    img.alpha_composite(part, (round(cx - part.width / 2), round(bottom - part.height)))


def several(moji, hexcode, n):
    """Two of a thing side by side (one above the other if it is wide), or three with one above two."""
    im = layer()
    part = moji.get(hexcode, 1000)
    if n == 3:
        f = min(285 / part.width, 285 / part.height)
        spots = ((S / 2, 300), (S / 4, 600), (S * 3 / 4, 600))
    elif part.width > part.height * 1.15:
        f = min(420 / part.width, 285 / part.height)
        spots = ((S / 2 - 80, 300), (S / 2 + 80, 600))
    else:
        f = min(285 / part.width, 520 / part.height)
        spots = ((S / 4, S / 2 + part.height * f / 2), (S * 3 / 4, S / 2 + part.height * f / 2))
    part = part.resize((round(part.width * f), round(part.height * f)), Image.LANCZOS)
    for cx, bottom in spots:
        put(im, part, cx, bottom)
    return im


def milk_glass():
    """A glass nearly full of milk; OpenMoji's looks empty."""
    im = layer()
    d = ImageDraw.Draw(im)
    side = lambda y: 150 + (y - 60) * 50 / 500  # the left side's x at height y
    glass = ((side(60), 60), (S - side(60), 60), (S - side(560), 560), (side(560), 560))
    d.polygon(glass, fill=BLUE)
    d.polygon(((side(170), 170), (S - side(170), 170), glass[2], glass[3]), fill=WHITE)
    d.line((side(170), 170, S - side(170), 170), fill=BLACK, width=LINE)
    d.polygon(glass, outline=BLACK, width=LINE)
    return im


def beijing_gate():
    """A red gate tower with two yellow roofs, after Tiananmen; OpenMoji's castle is Japanese."""
    im = layer()
    d = ImageDraw.Draw(im)
    red, roof = (210, 47, 39, 255), (241, 179, 22, 255)
    box = lambda *xy, fill: d.rectangle(xy, fill=fill, outline=BLACK, width=LINE)
    eaves = lambda top, bottom, inset, left: d.polygon(
        ((left + inset, top), (S - left - inset, top), (S - left, bottom), (left, bottom)), fill=roof, outline=BLACK, width=LINE)
    box(170, 130, S - 170, 210, fill=red)
    eaves(60, 145, 70, 110)
    box(120, 270, S - 120, 370, fill=red)
    for x in (200, 273, 345, 418):
        d.line((x, 275, x, 365), fill=BLACK, width=10)
    eaves(200, 285, 60, 60)
    box(30, 360, S - 30, 560, fill=red)
    for cx, w, top in ((S / 2, 50, 410), (170, 34, 445), (S - 170, 34, 445)):
        d.pieslice((cx - w, top, cx + w, top + 2 * w), 180, 360, fill=BLACK)
        d.rectangle((cx - w, top + w, cx + w, 555), fill=BLACK)
    return im


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--openmoji", required=True)
    args = ap.parse_args()
    moji = Moji(args.openmoji)
    ball = lambda size: moji.get("26BD", size)
    floor = 540
    pics = {}

    im = Image.new("RGBA", (S, S))
    table(im, 70, 230, 548, 520)
    pics["table"] = im

    im = Image.new("RGBA", (S, S))
    table(im, 70, 330, 548, floor)
    put(im, ball(190), S / 2, 336)
    pics["on"] = im

    im = Image.new("RGBA", (S, S))
    table(im, 60, 120, 558, floor)
    put(im, ball(170), S / 2, floor)
    pics["under"] = im

    im = Image.new("RGBA", (S, S))
    table(im, 30, 300, 360, floor)
    put(im, ball(170), 480, floor)
    pics["next to"] = im

    im = Image.new("RGBA", (S, S))
    table(im, 110, 170, 508, 400)
    put(im, ball(250), S / 2, S - 20)
    pics["in front"] = im

    im = Image.new("RGBA", (S, S))
    put(im, ball(220), S / 2, 400)
    table(im, 70, 300, 548, floor)
    pics["behind"] = im

    im = Image.new("RGBA", (S, S))
    chair = moji.get("1FA91", 220)
    put(im, chair, 120, floor)
    put(im, chair.transpose(Image.FLIP_LEFT_RIGHT), S - 120, floor)
    put(im, ball(150), S / 2, floor)
    pics["between"] = im

    im = Image.new("RGBA", (S, S))
    basket = moji.get("1F9FA", 400)
    put(im, ball(200), S / 2, floor - basket.height + 140)
    put(im, basket, S / 2, floor)
    pics["in"] = im

    im = Image.new("RGBA", (S, S))
    put(im, moji.get("1F3E0", 260), S / 2, floor)
    put(im, moji.get("2708", 220), S / 2, 250)
    pics["over"] = im

    # long and short: a long and a short pencil, the one the word isn't about faded
    for name, keep in (("long", "long"), ("short", "short")):
        im = Image.new("RGBA", (S, S))
        a, b = layer(), layer()
        pencil(a, 40, S - 40, 210)
        pencil(b, 40, 400, 420)
        im.alpha_composite(a if keep == "long" else faded(a))
        im.alpha_composite(b if keep == "short" else faded(b))
        pics[name] = im

    apple = lambda size: moji.get("1F34E", size)
    im = Image.new("RGBA", (S, S))
    for row, n in enumerate((1, 2, 3, 4)):
        for i in range(n):
            put(im, apple(130), S / 2 + (i - (n - 1) / 2) * 135, 175 + row * 120)
    pics["many"] = im

    im = Image.new("RGBA", (S, S))
    put(im, apple(200), 200, 420)
    put(im, apple(200), 420, 420)
    pics["few"] = im

    im = Image.new("RGBA", (S, S))
    put(im, moji.get("1F9FA", 360), 210, floor)
    put(im, ball(180), 500, floor)
    pics["out"] = im

    im = Image.new("RGBA", (S, S))
    other = layer()
    orange_half(other, S / 2, 290, 250, True)
    im.alpha_composite(faded(other))
    orange_half(im, S / 2, 340, 250, False)
    pics["half"] = im

    im = Image.new("RGBA", (S, S))
    put(im, apple(230), 125, 430)
    put(im, apple(230), S - 125, 430)
    d = ImageDraw.Draw(im)
    for y in (285, 335):
        d.rounded_rectangle((S / 2 - 48, y, S / 2 + 48, y + 22), radius=8, fill=BLACK)
    pics["same"] = im

    pics["milk"] = milk_glass()
    pics["beijing"] = beijing_gate()
    pics["lamp"] = lamp()
    pics["farm"] = farm(moji)
    pics["jam"] = jam(moji)
    pics["kick"] = kick(moji)
    pics["pot"] = pot()
    pics["brother"] = sibling(moji, "1F466", "1F467")
    pics["sister"] = sibling(moji, "1F467", "1F466")
    pics["little-brother"] = sibling(moji, "1F466", "1F467", little=True)
    pics["little-sister"] = sibling(moji, "1F467", "1F466", little=True)
    pics["belt"] = belt()
    pics["nails"] = nails()
    pics["leash"] = leash()
    pics["seeds"] = seeds()
    pics["pails"] = pails()
    pics["roots"] = roots(moji)
    pics["day"] = day_sky(moji)
    pics["head"] = head_pic(moji)
    pics["character"] = character_sheet(moji)
    pics["chinese"] = chinese_bubble()
    for name, (hexcode, n) in PLURALS.items():
        pics[name] = several(moji, hexcode, n)

    OUT.mkdir(parents=True, exist_ok=True)
    for name, im in pics.items():
        im.save(OUT / f"{name.replace(' ', '-')}.png")
    print(f"{len(pics)} pictures in {OUT}")


if __name__ == "__main__":
    main()
