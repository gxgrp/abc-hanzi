# ABC 汉字

An English and Chinese learning app for young children (about age 4), made for Android TV and driven by the remote. It runs on Android 5.0 and later, on 32-bit and 64-bit boxes: it has no native code. It also works on phones and tablets by touch.

## What's in it

- **Words 词语**: 61 picture words in 6 topics (animals, food, colors, numbers, family, things that go). Each card shows the picture and the word, in Chinese with pinyin or in English, and says it.
- **English 英语**: the letters A–Z with a picture word each; 132 short words to sound out, in three topics each of CVC (cat) and CVCC (fish) words and two of CVVCC (beach) words, named by their letters rather than their sounds (the sh of fish is one sound, the ea of beach one vowel), whose game shows the written words, so the child reads to answer; 110 picture words in 11 topics (body, clothes, toys, at home, weather, feelings, actions, sea animals, bugs, opposites, and where words like "on" and "behind"), whose game shows pictures; and 81 sight words in 2 topics (little words like "yes" and "please", and 67 picture nouns from the Dolch list), whose game shows the written words.
- **Chinese characters 汉字**: 353 first characters in 22 groups, including all 300 of the 识字写字教学基本字表. Each card writes the character stroke by stroke in a 田 grid (OK writes it again); beside it are its pinyin and a whole example word in big type with its pinyin (太阳 tài yáng, the card's character in yellow), plus the English meaning in English mode. The voice and the game speak only Chinese here, in either mode: it reads the character and the example word. The voice reads a character on its own from its pinyin, so characters with more than one reading (长 cháng, 地 dì, 谁 shéi) get the one on the card; those with no tone of their own (的 了 么 们 着) or read only inside their compound here (什) are read only inside the example word.
- **Play 玩游戏** in every topic: hear a word and pick it from four tiles. Ten rounds, a star for each first-try answer; the best score shows on the topic's tile. A tile counts only once the word has been said, so a held OK can't answer round after round. A game that is interrupted, or whose screen Android restarts, goes on where it was and asks the question again. The best scores of the games of the words to sound out, made with pictures before they showed written words, are cleared once on updating.

The menus and buttons are in English or Chinese, never both: the 🌐 button in the settings switches between them. The first time, the app follows the device language. The words follow the choice too: in Chinese they show and say 猫 māo, in English "cat". The English topics stay English and the characters Chinese, game prompts included.

Remote: arrows move, OK opens or answers. On a card, ◀ ▶ go to the previous or next card and OK says it again. Chinese cards (the characters, and the words in Chinese) go on to the next card by themselves; ▲ ▼ or play/pause stops and restarts that on the screen (on a touch screen, a long press in the middle). After the last card of a group (by itself, or with ▶) the screen offers Again and the next group of the section; during autoplay the next group starts after a countdown unless a key is pressed. Autoplay stops after the last group of a section; Next there goes back to the section's first group. Back goes back.

Menu on the remote, on any screen, or the ⚙ button on the home screen opens the settings in a panel on the left; Menu again or a tap beside it closes it. All are kept on the device:

- **Auto-read**: whether a card says itself as it appears. Off, cards are silent and OK says them; cards that go on by themselves still do, staying 1.5 seconds longer.
- **Voice speed**: normal, fast (a quarter faster) or slow (a quarter slower), for both languages at the same pitch. Android 6 and later; not shown on Android 5.
- **Say both languages**: a Words card says its word in the menu language, then in the other (off at first). The card still shows one language, and the game speaks one.
- **Gap between languages**: about 0.5, 1 or 2 seconds of silence between the two; shown when both are said.
- **Auto-advance**: whether Chinese cards go on by themselves when a group opens (on at first).
- **Pause between cards**: 2, 4 or 8 seconds after a card's voice and strokes.
- **Next group in**: the end screen's countdown, 5, 10 or 20 seconds, or manual (it waits for a choice).
- **🌐**: the language.
- **Reset best scores**: press it twice within 4 seconds.

## Build

JDK 21 and the Android SDK (on the pod: `~/tools/jdk-21`, `~/tools/android-sdk`):

```
JAVA_HOME=~/tools/jdk-21 ANDROID_HOME=~/tools/android-sdk ./gradlew assembleDebug lintDebug testDebugUnitTest
```

The APK is `app/build/outputs/apk/debug/app-debug.apk`. The content checks need only Python 3, no downloads:

```
python3 -I tools/test_content.py     # tests of the content tools
python3 -I tools/check_content.py    # the committed assets: in step with content/*.tsv, every file there, the games fair
```

CI (`.github/workflows/ci.yml`) runs both and the Gradle line above on each push and pull request; it doesn't sign or publish anything. A release build is signed when `KIDS_KEYSTORE`, `KIDS_KEYSTORE_PASSWORD` and `KIDS_KEY_ALIAS` are set; the version comes from `KIDS_VERSION_CODE` and `KIDS_VERSION_NAME`.

Install on the TV: download `abc-hanzi-<version>.apk` from the [releases](https://github.com/gxgrp/abc-hanzi/releases), copy it to a USB stick and open it with a file manager on the TV (allow installs from that app once), or `adb install` over the network with the TV's developer options on.

## Content

The word lists are in `content/*.tsv` (`words.tsv` joins multi-syllable pinyin, while `hanzi.tsv` spaces syllables for early character reading). `tools/build_content.py` turns them into `app/src/main/assets` (`content.json`, pictures and voice clips), which are committed so the app builds offline. It checks each line and names the file and line of a mistake; the new assets are made in `build/assets-new` and replace the old ones only when all of them are made. A swap cut off part way (a full disk, a killed run) is undone, by that run or the next, from the old assets kept in `build/assets-new/old`; two runs at once are refused. After changing a list:

```
pip3 install --user edge-tts            # voices; Pillow is needed too
python3 -I tools/build_content.py --openmoji DIR --openmoji-json FILE --strokes GRAPHICS
```

`DIR` is the unpacked `openmoji-618x618-color.zip` and `FILE` the `data/openmoji.json` of the same OpenMoji release (17.0). `GRAPHICS` is `graphics.txt` from [Make Me a Hanzi](https://github.com/skishore/makemeahanzi), the stroke order of each character. Voices are Microsoft's neural voices through `edge-tts` (en-US Jenny 30% slower for young children, zh-CN Xiaoyi 15% slower; slowing Chinese more flattens its tones). A single character is sent as its pinyin, which the voice reads exactly, tone included, cached in `~/.cache/kids-tv/tts`. `tools/make_icons.py` makes the launcher icon and the TV banner, and `tools/make_pictures.py --openmoji DIR` the pictures OpenMoji lacks in `content/pictures` (the table, a ball on, under or behind it for the where words, and pictures that compare, such as a long and a short pencil for 长 and 短, a full glass of milk, a Beijing gate, a farm, a lamp, a jar of jam, a brother and a sister, and two or three of a thing for plurals such as "boats").

## Status

- [~] 1.10.0: another review of every word: little brother and little sister added, little words moved beside the sight nouns with a game that shows written words, easier words to sound out (132), and example words, meanings, pictures and topic names fixed. Debug build, lint (no errors), Kotlin unit tests and content tests and check pass. The signed release updates 1.9.0 in place on the redroid Android 14 phone and TV devices and opens on both; on the TV two changed topics, a card and a game's first round show properly. The new voice clips haven't been listened to; speakers, a real TV, a 32-bit box and Android 5 remain unchecked.
- [~] 1.9.0: a review of every word: easier words to sound out (136, with CVVCC in two groups), 夏 and 友 added, example words, meanings and pictures that fit each other, and games that no longer offer 什 with 么 or 我 with 们. Debug build, lint (no errors), Kotlin unit tests and content tests and check pass. The signed release updates 1.8.0 in place on the redroid Android 14 phone and TV devices and opens on both; on the TV a changed topic, a character card and a game's first round show properly. The new voice clips haven't been listened to; speakers, a real TV, a 32-bit box and Android 5 remain unchecked.
- [~] 1.8.0: settings for the voice speed, and for saying a word in both languages with a chosen gap between them. Debug build, lint (no errors), Kotlin unit tests and content tests and check pass. The signed release updates 1.7.0 in place on the redroid Android 14 phone and TV devices; on the TV the settings work and the clips' timing follows the speed and the gap. The sound itself hasn't been listened to; speakers, a real TV, a 32-bit box and Android 5 remain unchecked.
- [~] 1.7.0: every card checked and odd words and pictures replaced; the words to sound out are checked against their letter pattern; focus stays on the last tile after a language change; strokes and autoplay pause with the app; layouts for an upright screen. Debug build, lint (no errors), Kotlin unit tests and content tests and check pass. The signed release updates 1.6.0 in place on the redroid Android 14 phone and TV devices; on the TV a topic, cards, a game's first round, the settings panel, focus after a language change and a character card work. The upright layouts, the new voice clips, speakers, a real TV and a 32-bit box remain unchecked.
- [~] 1.6.0: settings in a panel on the left, opened by Menu or the ⚙ button: auto sound, cards moving on, the pause between cards, the next-group countdown, the language and resetting the best scores; the 🌐 button left the home screen. Debug build, lint (no errors), Kotlin unit tests and content tests and check pass. The signed release updates 1.5.0 in place on the redroid Android 14 phone; on the TV device it installed and Menu opens the panel. Speakers, a real TV and a 32-bit box remain unchecked.
- [~] 1.5.0: the games of the words to sound out show written words; a game survives an interruption or a restart and takes answers only once the word is said; the old picture best scores of those games are cleared once; autoplay stops at a section's end; content checks, CI, and spoken labels for the 🔊 button and picture tiles. Debug build, lint (no errors, 6 warnings), Kotlin unit tests and content tests and check pass, run here offline. On the redroid Android 14 TV device: a sound-out game shows written words, and a round and its wrong answers survive a screen restart. Autoplay at a section boundary, a game across a process kill, speakers, TalkBack, a real TV, a 32-bit box and the oldest supported Android version remain unchecked.
- [~] 1.0.0: built, lint clean, unit tests pass; reviewed by Antigravity and its findings fixed; tried with remote key presses on the arm64 Android 14 test devices, as a phone and in TV mode at 1920x1080 (home, topic, card, game, result). Not yet tried on a real Android TV or a 32-bit box, and the sound on a TV box is unchecked. The voice clips haven't been listened to one by one.

## Credits

Pictures: [OpenMoji](https://openmoji.org), the open-source emoji and icon project, licensed CC BY-SA 4.0. The resized pictures in `app/src/main/assets/img` and the icons are under the same license. The pictures in `content/pictures` (a table, and scenes made from OpenMoji pictures) were made for this app in the OpenMoji style and are under the same license.

Stroke order: [Make Me a Hanzi](https://github.com/skishore/makemeahanzi) `graphics.txt`, derived from Arphic PL KaitiM GB and Arphic PL UKai and licensed under the Arphic Public License (`app/src/main/assets/ARPHICPL.TXT`, shipped in the app). The data in `app/src/main/assets/strokes` is under the same license.
