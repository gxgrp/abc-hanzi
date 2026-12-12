#!/usr/bin/env python3
"""Makes the launcher icons and the Android TV banner from the OpenMoji panda.

Usage: python3 -I tools/make_icons.py --openmoji DIR
"""
import argparse
from pathlib import Path

from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app" / "src" / "main" / "res"
BG = (35, 57, 91, 255)
FONT = "/usr/share/fonts/truetype/wqy/wqy-microhei.ttc"
ICON_SIZES = {"mdpi": 48, "hdpi": 72, "xhdpi": 96, "xxhdpi": 144, "xxxhdpi": 192}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--openmoji", required=True)
    args = ap.parse_args()
    panda = Image.open(Path(args.openmoji) / "1F43C.png").convert("RGBA")

    for density, size in ICON_SIZES.items():
        big = size * 4
        img = Image.new("RGBA", (big, big), (0, 0, 0, 0))
        ImageDraw.Draw(img).ellipse((0, 0, big - 1, big - 1), fill=(255, 200, 61, 255))
        p = panda.resize((int(big * 0.9), int(big * 0.9)), Image.LANCZOS)
        img.alpha_composite(p, ((big - p.width) // 2, (big - p.height) // 2))
        out = RES / f"mipmap-{density}"
        out.mkdir(parents=True, exist_ok=True)
        img.resize((size, size), Image.LANCZOS).save(out / "ic_launcher.png")

    w, h = 320 * 2, 180 * 2
    banner = Image.new("RGBA", (w, h), BG)
    p = panda.resize((300, 300), Image.LANCZOS)
    banner.alpha_composite(p, (20, (h - 300) // 2))
    d = ImageDraw.Draw(banner)
    d.text((330, 95), "ABC", font=ImageFont.truetype(FONT, 92), fill=(255, 200, 61, 255))
    d.text((330, 195), "汉字", font=ImageFont.truetype(FONT, 92), fill=(255, 255, 255, 255))
    out = RES / "drawable-xhdpi"
    out.mkdir(parents=True, exist_ok=True)
    banner.resize((320, 180), Image.LANCZOS).save(out / "banner.png")


if __name__ == "__main__":
    main()
