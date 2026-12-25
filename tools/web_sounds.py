"""Turns the app's ready-made sticker sounds (Opus) into MP3s for the website, which every phone and browser plays.

    pip install soundfile
    python tools/web_sounds.py      # writes site/assets/sounds/*.mp3; only needed after make_sounds.py
"""
from pathlib import Path

import soundfile as sf

ROOT = Path(__file__).resolve().parent.parent
OUT = ROOT / "site/assets/sounds"
OUT.mkdir(parents=True, exist_ok=True)
for opus in sorted((ROOT / "app/src/main/assets/packs").glob("*/*.opus")):
    x, rate = sf.read(opus, dtype="float32")
    # Opus may overshoot a little; MP3 would clip it.
    peak = max(1.0, float(abs(x).max()))
    mp3 = OUT / f"{opus.stem}.mp3"
    sf.write(mp3, x / peak, rate, format="MP3", subtype="MPEG_LAYER_III", compression_level=.35)
    back, r2 = sf.read(mp3)
    assert abs(len(back) / r2 - len(x) / rate) < .12, f"{opus.stem}: {len(x) / rate:.2f} s became {len(back) / r2:.2f} s"
    print(f"{mp3.name:32} {len(x) / rate:4.1f} s {mp3.stat().st_size / 1024:5.1f} KB")
