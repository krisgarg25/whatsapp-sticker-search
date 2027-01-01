"""
Checks the website's free stickers against WhatsApp's rules and labels each one with where it came from.

    python tools/tag_stickers.py

WhatsApp shows a sticker's pack name and maker when someone taps it. It reads them from a small JSON
note in the WebP's EXIF block (tag 0x5741), which this writes without touching the picture itself.
"""
import json
import struct
from pathlib import Path

from PIL import Image

from season_words import EMOJI as SEASON_EMOJI

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "site" / "assets" / "stickers"
NOTE = {
    "sticker-pack-id": "app.stickerfind.web",
    "sticker-pack-name": "Free stickers",
    "sticker-pack-publisher": "stickersearch.krisgarg.in",
    "android-app-store-link": "https://play.google.com/store/apps/details?id=app.stickerfind",
}
EMOJI = {"new-year": ["🎉", "🎆"], "good-morning": ["🌞"], "good-night": ["🌙", "😴"], "birthday": ["🎂", "🥳"],
         "hindi": ["🙏", "😄"], "reactions": ["😂", "😮"], **SEASON_EMOJI}


def chunks(data):
    at = 12
    while at + 8 <= len(data):
        size = struct.unpack("<I", data[at + 4:at + 8])[0]
        yield data[at:at + 4], data[at + 8:at + 8 + size]
        at += 8 + size + (size & 1)


def exif(note):
    body = json.dumps(note, ensure_ascii=False).encode("utf-8")
    # Little-endian TIFF header, one entry: tag 0x5741, type 7 (undefined), length, offset 22.
    return b"II*\x00\x08\x00\x00\x00\x01\x00\x41\x57\x07\x00" + struct.pack("<I", len(body)) + b"\x16\x00\x00\x00" + body


def label(data, note, w=512, h=512):
    parts = [(t, b) for t, b in chunks(data) if t not in (b"EXIF", b"VP8X", b"ICCP")]
    alpha = any(t == b"ALPH" for t, _ in parts) or any(t == b"VP8L" for t, _ in parts)
    vp8x = bytes([(0x10 if alpha else 0) | 0x08, 0, 0, 0]) + (w - 1).to_bytes(3, "little") + (h - 1).to_bytes(3, "little")
    parts = [(b"VP8X", vp8x)] + parts + [(b"EXIF", exif(note))]
    body = b"".join(t + struct.pack("<I", len(b)) + b + (b"\x00" if len(b) & 1 else b"") for t, b in parts)
    return b"RIFF" + struct.pack("<I", len(body) + 4) + b"WEBP" + body


def main():
    listed = [s for f in ("free-stickers.json", "season-stickers.json") for s in json.loads((ROOT / "store-listing" / f).read_text(encoding="utf-8"))]
    for s in listed:
        f = OUT / f"{s['file']}.webp"
        f.write_bytes(label(f.read_bytes(), {**NOTE, "emojis": EMOJI[s["cat"]]}))
        with Image.open(f) as im:
            im.load()
            assert im.size == (512, 512) and im.mode == "RGBA", (f.name, im.size, im.mode)
        assert f.stat().st_size <= 100_000, (f.name, f.stat().st_size)
    names = {s["file"] for s in listed}
    for f in OUT.glob("*.webp"):
        if f.stem not in names:
            print("not in the list:", f.name)
    sizes = [(OUT / f"{n}.webp").stat().st_size for n in names]
    print(len(names), "stickers, 512 x 512, largest", max(sizes) // 1024, "KB")


if __name__ == "__main__":
    main()
