#!/usr/bin/env python3
"""Makes content/pictures/*.png: pictures OpenMoji lacks (a table) and scenes for where-words (a ball on the table).

Usage: python3 -I tools/make_pictures.py --openmoji DIR
"""
import argparse
from pathlib import Path

from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "content" / "pictures"
S = 618  # the OpenMoji PNG size
LINE = 18
BROWN = (166, 121, 57, 255)
DARK = (129, 88, 38, 255)
BLACK = (0, 0, 0, 255)


def table(img, left, top, right, bottom):
    """A table seen from the front: the top spans left..right, the legs reach the floor at bottom."""
    d = ImageDraw.Draw(img)
    w = right - left
    thick = max(40, w * 80 // 478)
    leg = max(46, w * 48 // 478)
    for x in (left + w * 60 // 478, right - w * 60 // 478 - leg):
        d.rectangle((x, top + thick - 10, x + leg, bottom), fill=DARK, outline=BLACK, width=LINE)
    d.rounded_rectangle((left, top, right, top + thick), radius=14, fill=BROWN, outline=BLACK, width=LINE)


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

    OUT.mkdir(parents=True, exist_ok=True)
    for name, im in pics.items():
        im.save(OUT / f"{name.replace(' ', '-')}.png")
    print(f"{len(pics)} pictures in {OUT}")


if __name__ == "__main__":
    main()
