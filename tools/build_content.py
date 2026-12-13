#!/usr/bin/env python3
"""Builds app/src/main/assets (content.json, img/, audio/) from content/*.tsv.

Pictures come from an unpacked OpenMoji 618x618 color release; voices from the edge-tts CLI;
stroke order from Make Me a Hanzi's graphics.txt.
Usage: python3 -I tools/build_content.py --openmoji DIR --openmoji-json FILE --strokes FILE [--cache DIR]
"""
import argparse
import hashlib
import json
import os
import shutil
import subprocess
import sys
import unicodedata
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

from PIL import Image

ROOT = Path(__file__).resolve().parent.parent
CONTENT = ROOT / "content"
ASSETS = ROOT / "app" / "src" / "main" / "assets"
EN_VOICE = "en-US-JennyNeural"
# Xiaoyi is livelier than Xiaoxiao; Chinese is slowed less, as slowing flattens the tones.
ZH_VOICE = "zh-CN-XiaoyiNeural"
RATE = {"en": "-30%", "zh": "-15%"}
IMG_SIZE = 320
QUIZ_ROUNDS = 10
# English words that sound the same; the game never offers two of a group at once.
HOMOPHONES = [{"to", "two", "too"}, {"for", "four"}, {"no", "know"}, {"one", "won"}, {"I", "eye"}, {"be", "bee"},
              {"see", "sea"}, {"there", "their"}, {"by", "buy", "bye"}, {"red", "read"}, {"ate", "eight"}]

SFX = {
    "find": [("en", "Find it!"), ("zh", "找一找！")],
    "great": [("en", "Great job!"), ("zh", "真棒！")],
    "again": [("en", "Try again."), ("zh", "再试一次。")],
    "done": [("en", "All done!"), ("zh", "完成了！")],
}


def en_sound(word):
    return next((min(g) for g in HOMOPHONES if word in g), word)


def say_one(zh, py):
    """What the voice reads for a word: one character as its pinyin, since alone it may get the wrong reading or tone."""
    if len(zh) != 1:
        return zh
    if not any(unicodedata.normalize("NFD", py).count(m) for m in "\u0304\u0301\u030c\u0300"):
        sys.exit(f"{zh} {py}: a character said alone needs a tone mark")
    return py


def rows(name):
    out = []
    for line in (CONTENT / name).read_text(encoding="utf-8").splitlines():
        if not line.strip() or line.startswith("#"):
            continue
        out.append(line.split("\t"))
    return out


def strip_vs(s):
    return s.replace("️", "")


class Pictures:
    def __init__(self, openmoji_dir, openmoji_json):
        self.dir = Path(openmoji_dir)
        self.by_emoji = {}
        for e in json.loads(Path(openmoji_json).read_text(encoding="utf-8")):
            self.by_emoji.setdefault(strip_vs(e["emoji"]), e["hexcode"])
        self.used = {}

    def is_emoji(self, s):
        return bool(s) and strip_vs(s) in self.by_emoji

    def get(self, emoji):
        """Returns the asset path for an emoji or a pic:NAME of content/pictures, or None for an empty field."""
        if not emoji:
            return None
        if emoji.startswith("pic:"):
            name = f"img/{emoji[4:]}.webp"
            self.used[name] = CONTENT / "pictures" / f"{emoji[4:]}.png"
            return name
        hexcode = self.by_emoji.get(strip_vs(emoji))
        if hexcode is None:
            sys.exit(f"no OpenMoji picture for {emoji!r} ({' '.join(f'{ord(c):X}' for c in emoji)})")
        name = f"img/{hexcode.lower()}.webp"
        self.used[name] = self.dir / f"{hexcode}.png"
        return name

    def write(self, out_dir):
        for name, src in sorted(self.used.items()):
            if not src.is_file():
                sys.exit(f"missing picture file {src}")
            img = Image.open(src).convert("RGBA").resize((IMG_SIZE, IMG_SIZE), Image.LANCZOS)
            img.save(out_dir / name, "WEBP", quality=85, method=6)


def write_strokes(graphics, chars, out_dir):
    """Writes strokes/<codepoint>.json (outlines and medians, Make Me a Hanzi coordinates) per character."""
    want = set(chars)
    found = {}
    for line in Path(graphics).read_text(encoding="utf-8").splitlines():
        o = json.loads(line)
        if o["character"] in want:
            found[o["character"]] = {"strokes": o["strokes"], "medians": o["medians"]}
    missing = want - found.keys()
    if missing:
        sys.exit(f"no strokes for {' '.join(sorted(missing))}")
    for ch, data in found.items():
        (out_dir / f"{ord(ch):x}.json").write_text(json.dumps(data, separators=(",", ":")), encoding="utf-8")


class Voices:
    def __init__(self, cache):
        self.cache = Path(cache)
        self.cache.mkdir(parents=True, exist_ok=True)
        self.clips = {}

    def get(self, lang, text):
        voice, rate = (EN_VOICE if lang == "en" else ZH_VOICE), RATE[lang]
        key = hashlib.sha1(f"{voice}|{rate}|{text}".encode()).hexdigest()[:16]
        name = f"audio/{key}.mp3"
        self.clips[name] = (voice, rate, text, self.cache / f"{key}.mp3")
        return name

    def _make(self, job):
        voice, rate, text, path = job
        if path.is_file() and path.stat().st_size > 0:
            return
        tmp = path.with_suffix(".part")
        for attempt in range(3):
            r = subprocess.run(["edge-tts", "--voice", voice, f"--rate={rate}", "--text", text, "--write-media", str(tmp)],
                               capture_output=True, text=True)
            if r.returncode == 0 and tmp.is_file() and tmp.stat().st_size > 0:
                tmp.rename(path)
                return
        sys.exit(f"edge-tts failed for {text!r}: {r.stderr.strip()[-300:]}")

    def write(self, out_dir):
        jobs = list(self.clips.values())
        with ThreadPoolExecutor(max_workers=6) as pool:
            list(pool.map(self._make, jobs))
        for name, (*_, path) in self.clips.items():
            shutil.copyfile(path, out_dir / name)


def build(pics, voices):
    topics = []
    by_id = {}
    for tid, section, kind, title_en, title_zh, icon in rows("topics.tsv"):
        t = {"id": tid, "section": section, "kind": kind, "title": title_en, "titleZh": title_zh, "items": []}
        if pics.is_emoji(icon):
            t["icon"] = pics.get(icon)
        else:
            t["iconText"] = icon
        topics.append(t)
        by_id[tid] = t

    def add(tid, item):
        if tid not in by_id:
            sys.exit(f"unknown topic {tid}")
        t = by_id[tid]
        item["id"] = f"{tid}-{len(t['items'])}"
        t["items"].append(item)

    # An item's fields are for Chinese menus; "en" replaces some of them for English menus.
    for tid, emoji, en, zh, py in rows("words.tsv"):
        say_zh, say_en = [voices.get("zh", say_one(zh, py))], [voices.get("en", en)]
        add(tid, {"img": pics.get(emoji), "text": zh, "sub": py, "note": "", "face": "img", "sound": py, "say": say_zh, "ask": say_zh,
                  "en": {"text": en, "sub": "", "sound": en_sound(en), "say": say_en, "ask": say_en}})

    for letter, emoji, word, line in rows("letters.tsv"):
        add("letters", {"img": pics.get(emoji), "text": f"{letter} {letter.lower()}", "sub": word, "note": "", "face": "text", "sound": letter,
                        "say": [voices.get("en", line)], "ask": [voices.get("en", f"The letter {letter}.")]})

    for tid, emoji, word in rows("english.tsv"):
        say = [voices.get("en", word)]
        add(tid, {"img": pics.get(emoji), "text": word, "sub": "", "note": "", "face": "img", "sound": en_sound(word), "say": say, "ask": say})

    for tid, word, emoji in rows("sight.tsv"):
        say = [voices.get("en", word)]
        add(tid, {"img": pics.get(emoji), "text": word, "sub": "", "note": "", "face": "text", "sound": en_sound(word), "say": say, "ask": say})

    for tid, ch, py, ex, ex_py, en, emoji, mode in rows("hanzi.tsv"):
        zh = voices.get("zh", ex if mode == "ex" else f"{say_one(ch, py)}，{ex}")
        # What the game says, as pinyin: 他/她 and 什/么 sound the same and are never offered together.
        sound = ex_py if mode == "ex" else f"{py}|{ex_py}"
        add(tid, {"img": pics.get(emoji), "text": ch, "sub": py, "note": f"{ex}  {ex_py}", "face": "text",
                  "sound": sound, "say": [zh], "ask": [zh], "en": {"note": f"{ex}  {ex_py}  ·  {en}"}})

    for t, lang in [(t, lang) for t in topics for lang in ("zh", "en")]:
        items = [{**i, **i.get(lang, {})} for i in t["items"]]
        if len(items) < 4:
            sys.exit(f"topic {t['id']} has {len(items)} items; a quiz needs 4")
        faces = [i["img"] if i["face"] == "img" else i["text"] for i in items]
        if len(set(faces)) != len(faces):
            sys.exit(f"topic {t['id']} ({lang}) has two items that look the same in the quiz")
        sound_of = {}
        for i in items:
            clip = tuple(i["ask"])
            if sound_of.setdefault(clip, i["sound"]) != i["sound"]:
                sys.exit(f"topic {t['id']} ({lang}): {i['text']} uses the same voice clip as another item but a different sound key")
        if len({i["sound"] for i in items}) < 4:
            sys.exit(f"topic {t['id']} ({lang}) needs 4 items that sound different")
    for t in topics:
        for i in t["items"]:
            if i["img"] is None:
                del i["img"]
    sfx = {k: {lang: [voices.get(lang, text)] for lang, text in v} for k, v in SFX.items()}
    return {"version": 1, "quizRounds": QUIZ_ROUNDS, "topics": topics, "sfx": sfx}


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--openmoji", required=True, help="unpacked openmoji-618x618-color.zip")
    ap.add_argument("--openmoji-json", required=True, help="openmoji.json from the same release")
    ap.add_argument("--strokes", required=True, help="graphics.txt from Make Me a Hanzi")
    ap.add_argument("--cache", default=str(Path.home() / ".cache" / "kids-tv" / "tts"))
    args = ap.parse_args()

    pics = Pictures(args.openmoji, args.openmoji_json)
    voices = Voices(args.cache)
    content = build(pics, voices)

    for sub in ("img", "audio", "strokes"):
        shutil.rmtree(ASSETS / sub, ignore_errors=True)
        (ASSETS / sub).mkdir(parents=True)
    pics.write(ASSETS)
    voices.write(ASSETS)
    hanzi = [i["text"] for t in content["topics"] if t["kind"] == "hanzi" for i in t["items"]]
    write_strokes(args.strokes, hanzi, ASSETS / "strokes")
    (ASSETS / "content.json").write_text(json.dumps(content, ensure_ascii=False, indent=1), encoding="utf-8")
    n = sum(len(t["items"]) for t in content["topics"])
    print(f"{len(content['topics'])} topics, {n} cards, {len(pics.used)} pictures, {len(voices.clips)} voice clips")


if __name__ == "__main__":
    main()
