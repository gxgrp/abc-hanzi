#!/usr/bin/env python3
"""Builds app/src/main/assets (content.json, img/, audio/) from content/*.tsv.

Pictures come from an unpacked OpenMoji 618x618 color release; voices from the edge-tts CLI;
stroke order from Make Me a Hanzi's graphics.txt.
Usage: python3 -I tools/build_content.py --openmoji DIR --openmoji-json FILE --strokes FILE [--cache DIR]
The new assets are built in build/assets-new and replace the old ones only once all of them are made;
a swap cut off part way is undone by the next run, and two runs at once are refused.
"""
import argparse
import hashlib
import json
import os
import re
import shutil
import subprocess
import sys
import unicodedata
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
CONTENT = ROOT / "content"
ASSETS = ROOT / "app" / "src" / "main" / "assets"
STAGE = ROOT / "build" / "assets-new"
ASSET_DIRS = ("img", "audio", "strokes")
SECTIONS = {"words", "english", "hanzi"}
KINDS = {"picture", "letter", "sight", "hanzi"}
HANZI_MODES = {"", "ex"}
# Words to sound out (named by their letters: fish is CVCC, beach CVVCC); their game shows the written words.
PHONICS = re.compile(r"cv{1,2}cc?\d*")
VOWELS = set("aeiou")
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


def rows(name, fields, optional=()):
    """Returns (where, cells) per data line; `optional` lists the 0-based fields that may be empty."""
    out = []
    for n, line in enumerate((CONTENT / name).read_text(encoding="utf-8").splitlines(), 1):
        if not line.strip() or line.startswith("#"):
            continue
        where = f"content/{name}:{n}"
        cells = line.split("\t")
        if len(cells) != fields:
            sys.exit(f"{where}: {len(cells)} fields, expected {fields}")
        for i, c in enumerate(cells):
            if c != c.strip():
                sys.exit(f"{where}: field {i + 1} has spaces around it")
            if not c and i not in optional:
                sys.exit(f"{where}: field {i + 1} is empty")
        out.append((where, cells))
    return out


def is_phonics(topic_id):
    return bool(PHONICS.fullmatch(topic_id))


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
        return bool(s) and (s.startswith("pic:") or strip_vs(s) in self.by_emoji)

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
        from PIL import Image  # only needed to make the pictures, not to check them

        jobs = sorted(self.used.items())
        for _, src in jobs:
            if not src.is_file():
                sys.exit(f"missing picture file {src}")

        def encode(job):
            name, src = job
            img = Image.open(src).convert("RGBA").resize((IMG_SIZE, IMG_SIZE), Image.LANCZOS)
            img.save(out_dir / name, "WEBP", quality=85, method=6)

        with ThreadPoolExecutor(max_workers=os.cpu_count() or 4) as pool:
            list(pool.map(encode, jobs))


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
        self.cache.mkdir(parents=True, exist_ok=True)
        jobs = list(self.clips.values())
        with ThreadPoolExecutor(max_workers=6) as pool:
            list(pool.map(self._make, jobs))
        for name, (*_, path) in self.clips.items():
            shutil.copyfile(path, out_dir / name)


def quiz_errors(topics):
    """What would make a topic's game unfair or impossible, in either menu language."""
    errors = []
    for t, lang in [(t, lang) for t in topics for lang in ("zh", "en")]:
        items = [{**i, **i.get(lang, {})} for i in t["items"]]
        if len(items) < 4:
            errors.append(f"topic {t['id']} has {len(items)} items; a quiz needs 4")
            continue
        faces = [i.get("img") if i["face"] == "img" else i["text"] for i in items]
        if None in faces:
            errors.append(f"topic {t['id']} ({lang}) shows a picture in the quiz for an item without one")
        elif len(set(faces)) != len(faces):
            errors.append(f"topic {t['id']} ({lang}) has two items that look the same in the quiz")
        sound_of = {}
        for i in items:
            clip = tuple(i["ask"])
            if sound_of.setdefault(clip, i["sound"]) != i["sound"]:
                errors.append(f"topic {t['id']} ({lang}): {i['text']} uses the same voice clip as another item but a different sound key")
        if len({i["sound"] for i in items}) < 4:
            errors.append(f"topic {t['id']} ({lang}) needs 4 items that sound different")
    return errors


def share_example_sounds(topics):
    """么 is asked as just 什么, so it gets the sound of 什 and the game never offers the two together."""
    for t in topics:
        for i in t["items"]:
            if "word" not in i or i["sound"] != i["wordSub"]:
                continue
            others = [o for o in t["items"] if o is not i and o["text"] in i["word"]]
            if len(others) > 1:
                sys.exit(f"topic {t['id']}: {i['text']} is read only in {i['word']}, which has two more of the topic's characters")
            if others:
                i["sound"] = others[0]["sound"]


def build(pics, voices):
    topics = []
    by_id = {}
    for where, (tid, section, kind, title_en, title_zh, icon) in rows("topics.tsv", 6):
        if tid in by_id:
            sys.exit(f"{where}: topic {tid} is listed twice")
        if section not in SECTIONS:
            sys.exit(f"{where}: section {section!r} is not one of {', '.join(sorted(SECTIONS))}")
        if kind not in KINDS:
            sys.exit(f"{where}: kind {kind!r} is not one of {', '.join(sorted(KINDS))}")
        t = {"id": tid, "section": section, "kind": kind, "title": title_en, "titleZh": title_zh, "items": []}
        if pics.is_emoji(icon):
            t["icon"] = pics.get(icon)
        else:
            t["iconText"] = icon
        topics.append(t)
        by_id[tid] = t

    def add(where, tid, kinds, item):
        if tid not in by_id:
            sys.exit(f"{where}: unknown topic {tid}")
        t = by_id[tid]
        if (t["section"], t["kind"]) not in kinds:
            sys.exit(f"{where}: topic {tid} is {t['section']}/{t['kind']}, not {' or '.join('/'.join(k) for k in kinds)}")
        item["id"] = f"{tid}-{len(t['items'])}"
        t["items"].append(item)

    # An item's fields are for Chinese menus; "en" replaces some of them for English menus.
    for where, (tid, emoji, en, zh, py) in rows("words.tsv", 5):
        say_zh, say_en = [voices.get("zh", say_one(zh, py))], [voices.get("en", en)]
        add(where, tid, {("words", "picture")}, {"img": pics.get(emoji), "text": zh, "sub": py, "note": "", "face": "img", "sound": py, "say": say_zh, "ask": say_zh,
                  "en": {"text": en, "sub": "", "sound": en_sound(en), "say": say_en, "ask": say_en}})

    for where, (letter, emoji, word, line) in rows("letters.tsv", 4):
        if not ("A" <= letter <= "Z" and len(letter) == 1):
            sys.exit(f"{where}: {letter!r} is not a capital letter")
        add(where, "letters", {("english", "letter")}, {"img": pics.get(emoji), "text": f"{letter} {letter.lower()}", "sub": word, "note": "", "face": "text", "sound": letter,
                        "say": [voices.get("en", line)], "ask": [voices.get("en", f"The letter {letter}.")]})

    # The game shows the picture, or the written word in the topics for sounding out.
    for where, (tid, emoji, word) in rows("english.tsv", 3):
        if is_phonics(tid):
            want = tid.rstrip("0123456789")
            pat = "".join("v" if c in VOWELS or (i > 0 and c == "y") else "c" for i, c in enumerate(word))
            if not word.isalpha() or not word.islower() or pat != want:
                sys.exit(f"{where}: {word!r} does not match {want.upper()}")
        say = [voices.get("en", word)]
        face = "text" if is_phonics(tid) else "img"
        add(where, tid, {("english", "picture")},
            {"img": pics.get(emoji), "text": word, "sub": "", "note": "", "face": face, "sound": en_sound(word), "say": say, "ask": say})

    for where, (tid, word, emoji) in rows("sight.tsv", 3):
        say = [voices.get("en", word)]
        add(where, tid, {("english", "sight")}, {"img": pics.get(emoji), "text": word, "sub": "", "note": "", "face": "text", "sound": en_sound(word), "say": say, "ask": say})

    for where, (tid, ch, py, ex, ex_py, en, emoji, mode) in rows("hanzi.tsv", 8, optional={6, 7}):
        if mode not in HANZI_MODES:
            sys.exit(f"{where}: say {mode!r} is not empty or \"ex\"")
        if len(ch) != 1:
            sys.exit(f"{where}: {ch!r} is not one character")
        zh = voices.get("zh", ex if mode == "ex" else f"{say_one(ch, py)}，{ex}")
        # What the game says, as pinyin: 他/她 sound the same and are never offered together.
        sound = ex_py if mode == "ex" else f"{py}|{ex_py}"
        add(where, tid, {("hanzi", "hanzi")}, {"img": pics.get(emoji), "text": ch, "sub": py, "word": ex, "wordSub": ex_py, "note": "", "face": "text",
                  "sound": sound, "say": [zh], "ask": [zh], "en": {"note": en}})

    share_example_sounds(topics)
    errors = quiz_errors(topics)
    if errors:
        sys.exit(errors[0])
    for t in topics:
        for i in t["items"]:
            if i["img"] is None:
                del i["img"]
    sfx = {k: {lang: [voices.get(lang, text)] for lang, text in v} for k, v in SFX.items()}
    return {"version": 1, "quizRounds": QUIZ_ROUNDS, "topics": topics, "sfx": sfx}


JOURNAL = "publishing.json"
MANIFEST = "content.json"


def _move(src, dst):
    os.rename(src, dst)


def _remove(path):
    if path.is_dir():
        shutil.rmtree(path)
    elif path.exists():
        path.unlink()


def _write_journal(stage, state, existed):
    tmp = stage / (JOURNAL + ".tmp")
    tmp.write_text(json.dumps({"state": state, "existed": existed}), encoding="utf-8")
    os.replace(tmp, stage / JOURNAL)


def _roll_back(assets, stage, existed):
    """Puts the old assets back from stage/old; safe to run again if it is cut off."""
    old = stage / "old"
    for name in (*ASSET_DIRS, MANIFEST):
        if name in existed:
            if (old / name).exists():
                _remove(assets / name)  # the new one, if it got there
                _move(old / name, assets / name)
        else:
            _remove(assets / name)


def recover(assets, stage):
    """Finishes or undoes a publication cut off in an earlier run; clears an unfinished build otherwise."""
    if not stage.exists():
        return
    journal = stage / JOURNAL
    if journal.exists():
        try:
            j = json.loads(journal.read_text(encoding="utf-8"))
            state, existed = j["state"], j["existed"]
        except (ValueError, KeyError, TypeError):
            sys.exit(f"can't read {journal}; the old assets may be in {stage / 'old'}: put them back by hand, then delete {stage}")
        if state == "publishing":
            _roll_back(assets, stage, existed)
            print("put back the old assets from an unfinished publication", file=sys.stderr)
        elif state != "done":
            sys.exit(f"{journal}: unknown state {state!r}; check {stage} by hand")
    elif (stage / "old").exists():
        sys.exit(f"{stage / 'old'} has no {JOURNAL}; check it by hand and delete {stage}")
    shutil.rmtree(stage)


def stage_and_replace(assets, stage, write):
    """Makes the new assets in `stage`; the old ones in `assets` are replaced only if that succeeds.

    One run at a time (a lock beside `stage`); stage/publishing.json records a swap in progress so a
    failed or killed swap is undone, here or by the next run, before anything in `stage` is deleted.
    """
    import fcntl  # POSIX; the generator runs on Linux or macOS

    stage.parent.mkdir(parents=True, exist_ok=True)
    with open(stage.with_name(stage.name + ".lock"), "w") as lock:
        try:
            fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except BlockingIOError:
            sys.exit(f"another build_content.py is making {stage}; try again when it is done")
        recover(assets, stage)
        for sub in ASSET_DIRS:
            (stage / sub).mkdir(parents=True)
        write(stage)
        existed = [name for name in (*ASSET_DIRS, MANIFEST) if (assets / name).exists()]
        _write_journal(stage, "publishing", existed)
        old = stage / "old"
        old.mkdir()
        try:
            for name in (*ASSET_DIRS, MANIFEST):
                if name in existed:
                    _move(assets / name, old / name)
                _move(stage / name, assets / name)
            _write_journal(stage, "done", existed)
        except BaseException:
            try:
                _roll_back(assets, stage, existed)
            except BaseException as e:
                print(f"couldn't put the old assets back ({e}); the next run will retry from {old}", file=sys.stderr)
                raise
            shutil.rmtree(stage)
            raise
        shutil.rmtree(stage)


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

    def write(out):
        pics.write(out)
        voices.write(out)
        hanzi = [i["text"] for t in content["topics"] if t["kind"] == "hanzi" for i in t["items"]]
        write_strokes(args.strokes, hanzi, out / "strokes")
        (out / "content.json").write_text(json.dumps(content, ensure_ascii=False, indent=1), encoding="utf-8")

    stage_and_replace(ASSETS, STAGE, write)
    n = sum(len(t["items"]) for t in content["topics"])
    print(f"{len(content['topics'])} topics, {n} cards, {len(pics.used)} pictures, {len(voices.clips)} voice clips")


if __name__ == "__main__":
    main()
