#!/usr/bin/env python3
"""Makes content/pictures/*.png: pictures OpenMoji lacks (a table) and scenes for where-words (a ball on the table) and words like long and few.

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
PEEL = (232, 128, 32, 255)
FLESH = (252, 196, 92, 255)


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

    OUT.mkdir(parents=True, exist_ok=True)
    for name, im in pics.items():
        im.save(OUT / f"{name.replace(' ', '-')}.png")
    print(f"{len(pics)} pictures in {OUT}")


if __name__ == "__main__":
    main()
