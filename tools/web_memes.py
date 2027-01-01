"""The photo stickers made for the website, with captions in each language's own words (not translations
word for word: what someone there would really send).

    python tools/web_memes.py            # needs what make_memes.py needs, and Node with store-listing's packages

Photos and cut-outs are those of make_memes.py (tools/memes.json, all public domain or CC0). Chrome
draws the words, because Arabic and Hindi letters have to be joined up, and Pillow can't do that here.
"""
import json
import subprocess
import sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

from PIL import Image

import make_memes as mm
from meme_words import SETS
from tag_stickers import NOTE, label

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "site/assets/stickers"
WORK = ROOT / "store-listing/memes/.words"

def every():
    """(file, language, photo, words) for each one."""
    for kind, langs in SETS.items():
        for lang, items in langs.items():
            for photo, words in items.items():
                yield f"{lang}-{kind}{photo}", lang, photo, words


def one(job):
    m, file = job
    f = OUT / f"{file}.webp"
    mm.make(m, f)
    f.write_bytes(label(f.read_bytes(), {**NOTE, "sticker-pack-name": "Free photo stickers", "emojis": ["😂"]}))
    with Image.open(f) as im:
        im.load()
        assert im.size == (512, 512) and im.mode == "RGBA" and f.stat().st_size < 100_000, file


def from_app():
    """The languages with a page of sounds but no set of their own here use the app's pictures (app_memes.py)."""
    for lang in ("tr", "ur", "fr", "de", "it"):
        for f in (ROOT / f"app/src/main/assets/packs/funny-{lang}").glob("*.webp"):
            (OUT / f"{lang}-{f.stem}.webp").write_bytes(label(f.read_bytes(), {**NOTE, "sticker-pack-name": "Free photo stickers", "emojis": ["😂"]}))


def main():
    from_app()
    photos = {m["file"]: m for m in json.loads((ROOT / "tools/memes.json").read_text(encoding="utf-8"))}
    WORK.mkdir(parents=True, exist_ok=True)
    todo = [t for t in every() if len(sys.argv) < 2 or any(t[0].startswith(a) or t[0].split("-", 1)[1].startswith(a) for a in sys.argv[1:])]
    (WORK / "list.json").write_text(json.dumps([{"file": f, "lang": l, "lines": w.split("/"), "colour": mm.COLOURS[photos[p].get("colour", "white")]} for f, l, p, w in todo], ensure_ascii=False), encoding="utf-8")
    subprocess.run(["node", "render-words.mjs"], cwd=ROOT / "store-listing", check=True)
    jobs = [({**photos[p], "say": w.split("/"), "words": str(WORK / f"{f}.png"), "cached": True}, f) for f, _, p, w in todo]
    for m in {m["file"]: m for m, _ in jobs}.values():
        mm.cutout(m)  # one at a time: the model that does this is big
    with ProcessPoolExecutor(5) as pool:
        list(pool.map(one, jobs, chunksize=4))
    print(len(todo), "stickers")


if __name__ == "__main__":
    main()
