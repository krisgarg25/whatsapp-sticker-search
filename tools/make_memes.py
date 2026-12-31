"""Makes the desi meme stickers out of free photos: cuts the animal out, adds a caption and a white edge.

Every photo is public domain or CC0, so it may be used in an app with ads and changed at will. The
list with where each came from is tools/memes.json; no film stills, no famous faces.

    pip install pillow numpy scipy "rembg[cpu]"
    python tools/make_memes.py [name ...]      # writes store-listing/memes/<name>.webp
"""
import io
import json
import math
import sys
import time
import urllib.request
from pathlib import Path

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont, ImageOps

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "store-listing/memes"
CACHE = ROOT / "store-listing/memes/.src"
FONTS = ROOT / "store-listing/node_modules/@fontsource"
FONT = FONTS / "lilita-one/files/lilita-one-latin-400-normal.woff"
S = 512
SS = 2  # drawn at twice the size, then made smaller, for clean edges
COLOURS = {"white": "#FFFFFF", "sun": "#FFD83D", "mint": "#9FF0DC", "coral": "#FF8A73"}
_session = None


def photo(m):
    CACHE.mkdir(parents=True, exist_ok=True)
    f = CACHE / f"{m['file']}.jpg"
    if not f.exists():
        req = urllib.request.Request(m["url"], headers={"User-Agent": "sticker-photo-finder/1.0 (python urllib)"})
        for n in range(6):
            try:
                raw = urllib.request.urlopen(req, timeout=40).read()
                break
            except Exception:
                if n == 2:
                    raise
                time.sleep(5 * (n + 1))
        im = ImageOps.exif_transpose(Image.open(io.BytesIO(raw))).convert("RGB")
        im.thumbnail((1800, 1800), Image.LANCZOS)
        im.save(f, quality=93)
    im = Image.open(f).convert("RGB")
    if "crop" in m:  # left, top, right, bottom as shares of the picture
        w, h = im.size
        l, t, r, b = m["crop"]
        im = im.crop((int(l * w), int(t * h), int(r * w), int(b * h)))
    if m.get("mirror"):
        im = ImageOps.mirror(im)
    return im


def cut(im, m):
    if m.get("keep") == "round":  # the picture as it is, with round corners
        mask = Image.new("L", im.size, 0)
        ImageDraw.Draw(mask).rounded_rectangle((0, 0, im.width - 1, im.height - 1), int(min(im.size) * .16), fill=255)
    else:
        global _session
        import rembg
        _session = _session or rembg.new_session(m.get("model", "silueta"))
        im.thumbnail((1100, 1100), Image.LANCZOS)
        mask = rembg.remove(im, session=_session, only_mask=True, post_process_mask=True)
        from scipy import ndimage
        a = np.asarray(mask) > 100
        lab, n = ndimage.label(a)
        if n > 1:  # crumbs of background left lying about
            sizes = ndimage.sum(a, lab, range(1, n + 1))
            keep = np.isin(lab, 1 + np.flatnonzero(sizes > sizes.max() * .12))
            mask = Image.fromarray((np.asarray(mask) * keep).astype(np.uint8))
        mask = Image.fromarray(np.where(ndimage.binary_fill_holes(np.asarray(mask) > 100), 255, np.asarray(mask)).astype(np.uint8)) if m.get("fill", True) else mask
        # Blur and cut again: whisker-thin spikes go, dents fill in, and the edge runs smooth.
        r = max(im.size) * m.get("smooth", .008)
        soft = np.asarray(mask.filter(ImageFilter.GaussianBlur(r)), dtype=np.float32)
        mask = Image.fromarray((np.clip((soft - 112) / 32, 0, 1) * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(1))
    out = im.convert("RGBA")
    out.putalpha(mask)
    return out.crop(mask.point(lambda v: 255 if v > 40 else 0).getbbox())


def caption(lines, colour, width, turn):
    """The words, as big as the width allows, black-edged, on a clear picture."""
    probe = 200
    widest = max(ImageFont.truetype(str(FONT), probe).getlength(l) for l in lines)
    size = min(int(probe * width / widest), 104 * SS if len(lines) == 1 else 76 * SS)
    font = ImageFont.truetype(str(FONT), size)
    edge = max(6, size // 9)
    step = int(size * .93)
    box = Image.new("RGBA", (int(width * 1.3), step * len(lines) + size), (0, 0, 0, 0))
    d = ImageDraw.Draw(box)
    for i, l in enumerate(lines):
        y = size * .5 + i * step
        d.text((box.width / 2 + size * .03, y + size * .07), l, font=font, anchor="ma", fill="#10201C", stroke_width=edge, stroke_fill="#10201C")
    for i, l in enumerate(lines):
        d.text((box.width / 2, size * .5 + i * step), l, font=font, anchor="ma", fill=COLOURS[colour], stroke_width=max(2, edge // 5), stroke_fill="#10201C")
    box = box.rotate(turn, Image.BICUBIC, expand=True)
    return box.crop(box.getbbox())


def grow(alpha, r):
    """The shape of [alpha], r pixels wider all round."""
    from scipy import ndimage
    dist = ndimage.distance_transform_edt(np.asarray(alpha) < 128)
    return Image.fromarray((np.clip(r + .5 - dist, 0, 1) * 255).astype(np.uint8))


def drawn(png, lines, width, turn):
    """Words that Chrome has drawn (200 px letters), brought to the size caption() would give them."""
    box = Image.open(png).convert("RGBA")
    box = box.crop(box.getbbox())
    k = min(width / box.width, (104 if lines == 1 else 76) * SS / 200)
    box = box.resize((int(box.width * k), int(box.height * k)), Image.LANCZOS).rotate(turn, Image.BICUBIC, expand=True)
    return box.crop(box.getbbox())


def cutout(m):
    """The animal alone; kept once made, since one photo serves many captions."""
    f = CACHE.parent / ".cut" / f"{m['file']}.png"
    if not f.exists():
        f.parent.mkdir(parents=True, exist_ok=True)
        cut(photo(m), m).save(f)
    return Image.open(f).convert("RGBA")


def make(m, out=None, most=60_000):
    n = S * SS
    pad, edge = 14 * SS, 9 * SS
    room = n - 2 * (pad + edge)
    if m.get("words"):
        words = drawn(m["words"], len(m["say"]), room * m.get("wide", .97), m.get("turn", 0))
    else:
        words = caption(m["say"], m.get("colour", "white"), room * m.get("wide", .97), m.get("turn", 0)) if m.get("say") else None
    subject = cutout(m) if m.get("cached") else cut(photo(m), m)
    top = m.get("at") == "top"
    over = m.get("over", .38)  # how much of the caption's height lies over the picture
    tall = room - (int(words.height * (1 - over)) if words else 0)
    k = min(room / subject.width, tall / subject.height)
    subject = subject.resize((max(1, int(subject.width * k)), max(1, int(subject.height * k))), Image.LANCZOS)
    art = Image.new("RGBA", (n, n), (0, 0, 0, 0))
    total = subject.height + (int(words.height * (1 - over)) if words else 0)
    y0 = (n - total) // 2
    sy = y0 + (total - subject.height if top else 0)
    art.alpha_composite(subject, ((n - subject.width) // 2, sy))
    if words:
        wy = y0 if top else y0 + total - words.height
        art.alpha_composite(words, ((n - words.width) // 2, max(0, wy)))
    white = Image.new("RGBA", (n, n), "#FFFFFF")
    white.putalpha(grow(art.getchannel("A"), edge))
    white.alpha_composite(art)
    done = white.resize((S, S), Image.LANCZOS)
    OUT.mkdir(parents=True, exist_ok=True)
    f = out or OUT / f"{m['file']}.webp"
    for q in range(90, 40, -6):
        done.save(f, "WEBP", quality=q, method=6)
        if f.stat().st_size < most:  # WhatsApp allows 100 KB; the app has to carry them all
            break
    return f.stat().st_size


if __name__ == "__main__":
    want = set(sys.argv[1:])
    for m in json.loads((ROOT / "tools/memes.json").read_text(encoding="utf-8")):
        if not want or m["file"] in want:
            t = time.time()
            try:
                print(m["file"], make(m) // 1024, "KB", round(time.time() - t, 1), "s", flush=True)
            except OSError as e:
                print(m["file"], "FAILED", e, flush=True)
