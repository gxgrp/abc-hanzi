#!/usr/bin/env python3
"""Offline tests of the content tools. Usage: python3 -I tools/test_content.py"""
import json
import os
import shutil
import sys
import tempfile
import unittest
from unittest import mock
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
import build_content as bc  # noqa: E402
import check_content as cc  # noqa: E402


def exit_message(fn):
    try:
        fn()
    except SystemExit as e:
        return str(e.code)
    raise AssertionError("expected an error")


class Lists(unittest.TestCase):
    """The checks of content/*.tsv, on a copy of the lists."""

    def setUp(self):
        self.dir = Path(tempfile.mkdtemp())
        shutil.copytree(bc.CONTENT, self.dir / "content", ignore=shutil.ignore_patterns("pictures"))
        self.saved = bc.CONTENT
        bc.CONTENT = self.dir / "content"

    def tearDown(self):
        bc.CONTENT = self.saved
        shutil.rmtree(self.dir)

    def build(self):
        return bc.build(cc.OfflinePictures(), bc.Voices("unused"))

    def append(self, name, line):
        with open(bc.CONTENT / name, "a", encoding="utf-8") as f:
            f.write(line + "\n")
        return (bc.CONTENT / name).read_text(encoding="utf-8").count("\n")

    def test_lists_build(self):
        content = self.build()
        self.assertEqual(763, sum(len(t["items"]) for t in content["topics"]))

    def test_phonics_games_show_written_words_and_others_pictures(self):
        topics = {t["id"]: t for t in self.build()["topics"]}
        for tid in ("cvc", "cvc2", "cvc3", "cvcc", "cvcc2", "cvcc3", "cvvcc", "cvvcc2", "little", "nouns"):
            self.assertTrue(all(i["face"] == "text" and i["img"] for i in topics[tid]["items"]), tid)
        for tid in ("body", "clothes", "where", "animals"):
            self.assertTrue(all(i["face"] == "img" for i in topics[tid]["items"]), tid)
        hat = next(i for i in topics["cvc2"]["items"] if i["text"] == "hat")
        self.assertEqual("cvc2-0", hat["id"])

    def test_a_character_read_only_in_its_example_is_not_offered_with_the_others_in_it(self):
        sounds = {i["text"]: i["sound"] for t in self.build()["topics"] if t["kind"] == "hanzi" for i in t["items"]}
        self.assertEqual(sounds["什"], sounds["么"])
        self.assertEqual(sounds["我"], sounds["们"])
        self.assertEqual("wǒ de", sounds["的"])

    def test_wrong_field_count_names_file_and_line(self):
        n = self.append("english.tsv", "cvc\t🐱")
        self.assertEqual(f"content/english.tsv:{n}: 2 fields, expected 3", exit_message(self.build))

    def test_empty_field_names_file_and_line(self):
        n = self.append("words.tsv", "animals\t\tcow\t牛\tniú")
        self.assertEqual(f"content/words.tsv:{n}: field 2 is empty", exit_message(self.build))

    def test_spaces_around_a_field(self):
        n = self.append("sight.tsv", "nouns\tcow \t🐮")
        self.assertEqual(f"content/sight.tsv:{n}: field 2 has spaces around it", exit_message(self.build))

    def test_optional_hanzi_fields_may_be_empty(self):
        self.append("hanzi.tsv", "hz-numbers\t零\tlíng\t零下\tlíng xià\tzero\t\t")
        topic = next(t for t in self.build()["topics"] if t["id"] == "hz-numbers")
        self.assertNotIn("img", topic["items"][-1])

    def test_unknown_section_kind_and_mode(self):
        n = self.append("topics.tsv", "toys2\tgames\tpicture\tToys\t玩具\t🧸")
        self.assertIn(f"content/topics.tsv:{n}: section 'games'", exit_message(self.build))
        (bc.CONTENT / "topics.tsv").write_text((self.saved / "topics.tsv").read_text(encoding="utf-8"), encoding="utf-8")
        n = self.append("topics.tsv", "toys2\tenglish\tphoto\tToys\t玩具\t🧸")
        self.assertIn(f"content/topics.tsv:{n}: kind 'photo'", exit_message(self.build))
        (bc.CONTENT / "topics.tsv").write_text((self.saved / "topics.tsv").read_text(encoding="utf-8"), encoding="utf-8")
        n = self.append("hanzi.tsv", "hz-numbers\t零\tlíng\t零下\tlíng xià\tzero\t\tword")
        self.assertIn(f"content/hanzi.tsv:{n}: say 'word'", exit_message(self.build))

    def test_duplicate_and_unknown_topics(self):
        n = self.append("topics.tsv", "toys\tenglish\tpicture\tToys\t玩具\t🧸")
        self.assertEqual(f"content/topics.tsv:{n}: topic toys is listed twice", exit_message(self.build))
        (bc.CONTENT / "topics.tsv").write_text((self.saved / "topics.tsv").read_text(encoding="utf-8"), encoding="utf-8")
        n = self.append("english.tsv", "nope\t🐱\tcat")
        self.assertEqual(f"content/english.tsv:{n}: unknown topic nope", exit_message(self.build))

    def test_list_must_match_its_topic_kind(self):
        n = self.append("sight.tsv", "cvc\tcow\t🐮")
        self.assertIn(f"content/sight.tsv:{n}: topic cvc is english/picture", exit_message(self.build))

    def test_existing_quiz_checks_still_apply(self):
        self.append("english.tsv", "cvc\t🐈\tcat")
        self.assertIn("topic cvc (zh) has two items that look the same", exit_message(self.build))

    def test_phonics_word_must_match_topic_letter_pattern(self):
        n = self.append("english.tsv", "cvvcc\t🥣\tbowls")
        self.assertEqual(f"content/english.tsv:{n}: 'bowls' does not match CVVCC", exit_message(self.build))
        (bc.CONTENT / "english.tsv").write_text((self.saved / "english.tsv").read_text(encoding="utf-8"), encoding="utf-8")
        n = self.append("english.tsv", "cvvcc\t🧚\tfairy")
        self.assertEqual(f"content/english.tsv:{n}: 'fairy' does not match CVVCC", exit_message(self.build))

    def test_offline_is_emoji_ignores_punctuation_and_spaces_in_icon_text(self):
        pics = cc.OfflinePictures()
        for text in ("cat", "一二三", "1+2", "a b", "CVC words"):
            self.assertFalse(pics.is_emoji(text), text)
        for emoji in ("🐼", "📍", "↕️", "🖼️", "1️⃣", "pic:milk"):
            self.assertTrue(pics.is_emoji(emoji), emoji)


class Assets(unittest.TestCase):
    """The checks of the committed assets, on a copy made of links to them."""

    def setUp(self):
        self.dir = Path(tempfile.mkdtemp()) / "assets"
        shutil.copytree(bc.ASSETS, self.dir, copy_function=os.symlink)
        os.remove(self.dir / "content.json")
        shutil.copyfile(bc.ASSETS / "content.json", self.dir / "content.json")
        self.content = json.loads((self.dir / "content.json").read_text(encoding="utf-8"))

    def tearDown(self):
        shutil.rmtree(self.dir.parent)

    def save(self):
        (self.dir / "content.json").write_text(json.dumps(self.content, ensure_ascii=False), encoding="utf-8")

    def item(self, tid, n=0):
        return next(t for t in self.content["topics"] if t["id"] == tid)["items"][n]

    def test_committed_assets_pass(self):
        self.assertEqual([], cc.check_assets(bc.ASSETS))
        self.assertEqual([], cc.check_sources(bc.ASSETS))

    def test_every_card_but_characters_has_a_picture(self):
        for t in self.content["topics"]:
            self.assertTrue(all("img" in i for i in t["items"]), t["id"])

    def test_missing_english_override_clip(self):
        self.item("animals")["en"]["ask"] = ["audio/0000000000000000.mp3"]
        self.save()
        self.assertIn("topic animals item 0 (猫) en.ask: audio/0000000000000000.mp3 is missing or empty", cc.check_assets(self.dir))

    def test_missing_prompt_clip(self):
        self.content["sfx"]["great"]["zh"] = ["audio/0000000000000000.mp3"]
        self.save()
        self.assertIn("sfx great (zh): audio/0000000000000000.mp3 is missing or empty", cc.check_assets(self.dir))

    def test_missing_strokes_and_picture(self):
        os.remove(self.dir / "strokes" / f"{ord(self.item('hz-numbers')['text']):x}.json")
        os.remove(self.dir / self.item("cvc")["img"])
        errors = cc.check_assets(self.dir)
        self.assertTrue(any("hz-numbers item 0" in e and "strokes/" in e and "missing" in e for e in errors), errors)
        self.assertTrue(any("cvc item 0" in e and "picture" in e and "missing" in e for e in errors), errors)

    def test_left_over_file(self):
        (self.dir / "audio" / "stray.mp3").write_bytes(b"x")
        self.assertIn("audio/stray.mp3 is not used by content.json", cc.check_assets(self.dir))

    def test_phonics_picture_game_and_changed_id(self):
        self.item("cvcc")["face"] = "img"
        self.item("cvc", 1)["id"] = "cvc-9"
        self.save()
        errors = cc.check_assets(self.dir)
        self.assertIn("topic cvcc item 0 (hand): a topic for sounding out must show the written word in its game", errors)
        self.assertIn("topic cvc item 1 (bat): id 'cvc-9', expected cvc-1", errors)
        self.assertTrue(any(e.startswith("content.json.topics[") and e.endswith(".face: 'img', expected 'text'") for e in cc.check_sources(self.dir)))

    def test_lists_changed_without_rebuilding(self):
        self.item("cvc")["text"] = "kat"
        self.save()
        self.assertIn("content.json.topics[7].items[0].text: 'kat', expected 'cat'", cc.check_sources(self.dir))


class Replace(unittest.TestCase):
    def setUp(self):
        self.dir = Path(tempfile.mkdtemp())
        self.assets = self.dir / "assets"
        for sub in bc.ASSET_DIRS:
            (self.assets / sub).mkdir(parents=True)
            (self.assets / sub / "old").write_text("old")
        (self.assets / "content.json").write_text("old")
        (self.assets / "ARPHICPL.TXT").write_text("license")

    def tearDown(self):
        shutil.rmtree(self.dir)

    def test_failed_build_keeps_the_old_assets(self):
        def write(out):
            (out / "img" / "new").write_text("new")
            sys.exit("edge-tts failed")

        self.assertEqual("edge-tts failed", exit_message(lambda: bc.stage_and_replace(self.assets, self.dir / "stage", write)))
        for sub in bc.ASSET_DIRS:
            self.assertEqual(["old"], [f.name for f in (self.assets / sub).iterdir()])
        self.assertEqual("old", (self.assets / "content.json").read_text())

    def test_successful_build_replaces_them(self):
        def write(out):
            for sub in bc.ASSET_DIRS:
                (out / sub / "new").write_text("new")
            (out / "content.json").write_text("new")

        bc.stage_and_replace(self.assets, self.dir / "stage", write)
        for sub in bc.ASSET_DIRS:
            self.assertEqual(["new"], [f.name for f in (self.assets / sub).iterdir()])
        self.assertEqual("new", (self.assets / "content.json").read_text())
        self.assertEqual("license", (self.assets / "ARPHICPL.TXT").read_text())
        self.assertFalse((self.dir / "stage").exists())

    # Fault injection: the swap fails at one of its moves.

    def write_new(self, out):
        for sub in bc.ASSET_DIRS:
            (out / sub / "new").write_text("new")
        (out / "content.json").write_text("new")

    def fail_write(self, out):
        sys.exit("edge-tts failed")

    def publish(self, write=None):
        bc.stage_and_replace(self.assets, self.dir / "stage", write or self.write_new)

    def assert_old(self):
        for sub in bc.ASSET_DIRS:
            self.assertEqual(["old"], [f.name for f in (self.assets / sub).iterdir()], sub)
        self.assertEqual("old", (self.assets / "content.json").read_text())
        self.assertEqual("license", (self.assets / "ARPHICPL.TXT").read_text())

    def assert_new(self):
        for sub in bc.ASSET_DIRS:
            self.assertEqual(["new"], [f.name for f in (self.assets / sub).iterdir()], sub)
        self.assertEqual("new", (self.assets / "content.json").read_text())
        self.assertEqual("license", (self.assets / "ARPHICPL.TXT").read_text())

    def failing_move(self, when, then_all=False):
        """A move that raises on the call `when` returns True for (and on every later one if then_all)."""
        real, failed = bc._move, []

        def move(src, dst):
            if failed and then_all or when(Path(src), Path(dst)):
                failed.append((src, dst))
                raise OSError("disk full")
            real(src, dst)
        return move

    def test_failure_after_a_directory_moved_is_undone(self):
        # img and audio are swapped; moving the new strokes in fails.
        move = self.failing_move(lambda src, dst: src.parent.name == "stage" and src.name == "strokes")
        with mock.patch.object(bc, "_move", move):
            self.assertRaises(OSError, self.publish)
        self.assert_old()
        self.assertFalse((self.dir / "stage").exists())

    def test_failure_moving_the_old_manifest_aside_is_undone(self):
        move = self.failing_move(lambda src, dst: src.name == "content.json" and dst.parent.name == "old")
        with mock.patch.object(bc, "_move", move):
            self.assertRaises(OSError, self.publish)
        self.assert_old()

    def test_failure_after_the_manifest_is_replaced_is_undone(self):
        real = bc._write_journal

        def journal(stage, state, existed):
            if state == "done":
                self.assertEqual("new", (self.assets / "content.json").read_text())
                raise OSError("disk full")
            real(stage, state, existed)
        with mock.patch.object(bc, "_write_journal", journal):
            self.assertRaises(OSError, self.publish)
        self.assert_old()

    def test_a_swap_that_cant_be_undone_is_undone_by_the_next_run(self):
        # The new audio is in place and then every move fails, so the old assets can't go back now.
        move = self.failing_move(lambda src, dst: src.parent.name == "stage" and src.name == "strokes", then_all=True)
        with mock.patch.object(bc, "_move", move):
            self.assertRaises(OSError, self.publish)
        stage = self.dir / "stage"
        self.assertEqual("old", (stage / "old" / "img" / "old").read_text())
        self.assertEqual("new", (self.assets / "audio" / "new").read_text())
        # A retry whose build fails still puts the old assets back first and doesn't delete them.
        self.assertEqual("edge-tts failed", exit_message(lambda: self.publish(self.fail_write)))
        self.assert_old()
        # And a retry that builds replaces them.
        self.publish()
        self.assert_new()
        self.assertFalse(stage.exists())

    def test_a_run_killed_mid_swap_is_undone_by_the_next_run(self):
        class Killed(BaseException):
            pass

        def kill(*_):
            raise Killed()
        real = bc._write_journal

        def journal(stage, state, existed):
            if state == "done":
                kill()
            real(stage, state, existed)
        # Killed between the manifest swap and the commit, with no chance to undo it.
        with mock.patch.object(bc, "_roll_back", kill), mock.patch.object(bc, "_write_journal", journal):
            self.assertRaises(Killed, self.publish)
        self.assertEqual("new", (self.assets / "content.json").read_text())
        self.assertEqual("edge-tts failed", exit_message(lambda: self.publish(self.fail_write)))
        self.assert_old()
        self.publish()
        self.assert_new()

    def test_a_finished_swap_left_uncleaned_is_kept(self):
        self.publish()
        stage = self.dir / "stage"
        (stage / "old" / "img").mkdir(parents=True)
        bc._write_journal(stage, "done", ["img"])
        self.assertEqual("edge-tts failed", exit_message(lambda: self.publish(self.fail_write)))
        self.assert_new()

    def test_an_unexplained_backup_is_not_deleted(self):
        backup = self.dir / "stage" / "old" / "img"
        backup.mkdir(parents=True)
        (backup / "old").write_text("old")
        self.assertIn("check it by hand", exit_message(self.publish))
        self.assertEqual("old", (backup / "old").read_text())
        (self.dir / "stage" / bc.JOURNAL).write_text("{")
        self.assertIn("put them back by hand", exit_message(self.publish))
        self.assertEqual("old", (backup / "old").read_text())

    def test_a_second_run_at_the_same_time_is_refused(self):
        import fcntl

        (self.dir / "stage").mkdir()
        (self.dir / "stage" / "img").mkdir()
        with open(self.dir / "stage.lock", "w") as lock:
            fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
            self.assertIn("another build_content.py", exit_message(self.publish))
        self.assertTrue((self.dir / "stage" / "img").is_dir())  # the other run's build is left alone
        self.assert_old()
        self.publish()
        self.assert_new()

    def test_a_first_build_with_no_old_assets_is_undone_too(self):
        for sub in bc.ASSET_DIRS:
            shutil.rmtree(self.assets / sub)
        (self.assets / "content.json").unlink()
        move = self.failing_move(lambda src, dst: src.name == "content.json")
        with mock.patch.object(bc, "_move", move):
            self.assertRaises(OSError, self.publish)
        self.assertEqual(["ARPHICPL.TXT"], [f.name for f in self.assets.iterdir()])


if __name__ == "__main__":
    unittest.main()
