#!/usr/bin/env python3
"""
Writes the words the emoji picker searches by, in English and in French, from an Emojibase data folder
(the npm package emojibase-data, MIT licence, built on the Unicode CLDR annotations):

    ./build-emoji-words.py ../buccanet-web/node_modules/emojibase-data

Each line holds one emoji of a single code point: its code point in hexadecimal, its name, then its keywords
separated by |. Android picks res/raw-fr for a phone in French and res/raw for every other language.
"""
import json
import pathlib
import sys

APP = pathlib.Path(__file__).resolve().parent / "app/src/main/res"
LANGUAGES = {"en": "raw", "fr": "raw-fr"}
HEADER = "# Emoji names and keywords from Emojibase {version} (MIT, Miles Johnson), built on Unicode CLDR.\n"


def lines(entries):
    for entry in entries:
        points = [p for p in entry["hexcode"].split("-") if p != "FE0F"]
        if len(points) != 1:
            continue
        words = "|".join(t.replace("|", " ") for t in entry.get("tags", []))
        yield f"{points[0]}\t{entry['label']}\t{words}\n"


def main(source: pathlib.Path):
    version = json.loads((source / "package.json").read_text())["version"]
    for language, folder in LANGUAGES.items():
        entries = json.loads((source / language / "compact.json").read_text())
        target = APP / folder / "emoji_words.tsv"
        target.parent.mkdir(exist_ok=True)
        target.write_text(HEADER.format(version=version) + "".join(sorted(lines(entries))))
        print(f"{target}: {sum(1 for _ in lines(entries))} emoji")


if __name__ == "__main__":
    main(pathlib.Path(sys.argv[1]))
