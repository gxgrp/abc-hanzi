#!/usr/bin/env python3
"""Checks the committed app/src/main/assets offline: no edge-tts, OpenMoji or Pillow needed.

It checks content.json against content/*.tsv (all but the picture names of emoji, which need OpenMoji's list),
that every file it names exists (pictures, voice clips, English overrides, game prompts, strokes),
that no asset file is left over, and that every topic's game can be played fairly.
Usage: python3 -I tools/check_content.py [--assets DIR]
"""
import argparse
import json
import re
import sys
import unicodedata
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_content as bc  # noqa: E402

SFX = set(bc.SFX)
LANGS = ("en", "zh")
ITEM_KEYS = {"id", "img", "text", "sub", "note", "word", "wordSub", "face", "sound", "say", "ask", "en"}
EN_KEYS = {"text", "sub", "note", "sound", "say", "ask"}
EMOJI_IMG = re.compile(r"img/[0-9a-f]+(-[0-9a-f]+)*\.webp")


class Emoji(str):
    """A picture the offline build can't name: any img/<hexcode>.webp matches, the same one for the same emoji."""


class OfflinePictures:
    def is_emoji(self, s):
        if not s:
            return False
        if s.startswith("pic:"):
            return True
        return any(unicodedata.category(c) == "So" or ord(c) in (0x20E3, 0xFE0F) or ord(c) >= 0x1F000 for c in s)

    def get(self, emoji):
        if not emoji:
            return None
        if emoji.startswith("pic:"):
            return f"img/{emoji[4:]}.webp"
        return Emoji(bc.strip_vs(emoji))


def check_assets(assets):
    """Returns the problems with the content.json in `assets` and the files it names."""
    errors = []
    try:
        content = json.loads((assets / "content.json").read_text(encoding="utf-8"))
    except (OSError, ValueError) as e:
        return [f"content.json: {e}"]
    used = set()

    def ref(where, path):
        if not isinstance(path, str) or not path:
            errors.append(f"{where}: names no file")
            return
        used.add(path)
        f = assets / path
        if not f.is_file() or f.stat().st_size == 0:
            errors.append(f"{where}: {path} is missing or empty")

    def clips(where, v):
        if not isinstance(v, list) or not v:
            errors.append(f"{where}: no voice clips")
            return
        for c in v:
            if not (isinstance(c, str) and c.startswith("audio/") and c.endswith(".mp3")):
                errors.append(f"{where}: {c!r} is not an audio/*.mp3 clip")
            ref(where, c)

    if content.get("version") != 1:
        errors.append(f"content.json: version {content.get('version')!r}, expected 1")
    if not isinstance(content.get("quizRounds"), int) or content["quizRounds"] < 1:
        errors.append(f"content.json: quizRounds {content.get('quizRounds')!r}")
    ids = set()
    for t in content.get("topics", []):
        tid = t.get("id")
        w = f"topic {tid}"
        if tid in ids:
            errors.append(f"{w}: listed twice")
        ids.add(tid)
        if t.get("section") not in bc.SECTIONS:
            errors.append(f"{w}: section {t.get('section')!r}")
        if t.get("kind") not in bc.KINDS:
            errors.append(f"{w}: kind {t.get('kind')!r}")
        for k in ("title", "titleZh"):
            if not t.get(k):
                errors.append(f"{w}: no {k}")
        if "icon" in t:
            ref(f"{w} icon", t["icon"])
        elif not t.get("iconText"):
            errors.append(f"{w}: neither icon nor iconText")
        for n, i in enumerate(t.get("items", [])):
            w = f"topic {tid} item {n} ({i.get('text')})"
            if i.get("id") != f"{tid}-{n}":
                errors.append(f"{w}: id {i.get('id')!r}, expected {tid}-{n}")
            if set(i) - ITEM_KEYS:
                errors.append(f"{w}: unknown fields {sorted(set(i) - ITEM_KEYS)}")
            if not i.get("text") or not i.get("sound"):
                errors.append(f"{w}: no text or sound")
            if i.get("face") not in ("img", "text"):
                errors.append(f"{w}: face {i.get('face')!r}")
            if bc.is_phonics(tid) and i.get("face") != "text":
                errors.append(f"{w}: a topic for sounding out must show the written word in its game")
            if "img" in i:
                ref(f"{w} picture", i["img"])
            elif t.get("kind") != "hanzi":
                errors.append(f"{w}: no picture")
            clips(f"{w} say", i.get("say"))
            clips(f"{w} ask", i.get("ask"))
            en = i.get("en", {})
            if set(en) - EN_KEYS:
                errors.append(f"{w}: unknown English fields {sorted(set(en) - EN_KEYS)}")
            for k in ("say", "ask"):
                if k in en:
                    clips(f"{w} en.{k}", en[k])
            if t.get("kind") == "hanzi":
                if len(i.get("text", "")) != 1:
                    errors.append(f"{w}: a character card needs one character")
                else:
                    ref(f"{w} strokes", f"strokes/{ord(i['text']):x}.json")
    sfx = content.get("sfx", {})
    if set(sfx) != SFX:
        errors.append(f"sfx: {sorted(sfx)}, expected {sorted(SFX)}")
    for name, by_lang in sfx.items():
        for lang in LANGS:
            clips(f"sfx {name} ({lang})", by_lang.get(lang))
    errors += bc.quiz_errors(content.get("topics", []))
    for sub in bc.ASSET_DIRS:
        d = assets / sub
        if not d.is_dir():
            errors.append(f"{sub}/ is missing")
            continue
        for f in sorted(d.iterdir()):
            if f"{sub}/{f.name}" not in used:
                errors.append(f"{sub}/{f.name} is not used by content.json")
    return errors


def check_sources(assets):
    """Returns where content.json differs from what tools/build_content.py makes of content/*.tsv."""
    expected = bc.build(OfflinePictures(), bc.Voices("unused"))
    actual = json.loads((assets / "content.json").read_text(encoding="utf-8"))
    errors, emoji_img = [], {}

    def same(path, e, a):
        if isinstance(e, Emoji):
            if not (isinstance(a, str) and EMOJI_IMG.fullmatch(a)):
                errors.append(f"{path}: {a!r}, expected the picture of {str(e)!r}")
            elif emoji_img.setdefault(str(e), a) != a:
                errors.append(f"{path}: {a!r}, but {str(e)!r} is {emoji_img[str(e)]!r} elsewhere")
        elif isinstance(e, dict) and isinstance(a, dict):
            for k in sorted(e.keys() | a.keys()):
                if k not in a or k not in e:
                    errors.append(f"{path}.{k}: {'missing' if k not in a else 'not made from the lists'}")
                else:
                    same(f"{path}.{k}", e[k], a[k])
        elif isinstance(e, list) and isinstance(a, list) and len(e) == len(a):
            for n, (x, y) in enumerate(zip(e, a)):
                same(f"{path}[{n}]", x, y)
        elif e != a:
            errors.append(f"{path}: {a!r}, expected {e!r}")

    same("content.json", expected, actual)
    return errors


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--assets", default=str(bc.ASSETS))
    assets = Path(ap.parse_args().assets)
    errors = check_assets(assets) + check_sources(assets)
    for e in errors[:50]:
        print(e, file=sys.stderr)
    if errors:
        sys.exit(f"{len(errors)} problems; run tools/build_content.py after changing content/*.tsv")
    content = json.loads((assets / "content.json").read_text(encoding="utf-8"))
    n = sum(len(t["items"]) for t in content["topics"])
    print(f"content OK: {len(content['topics'])} topics, {n} cards")


if __name__ == "__main__":
    main()
