"""Makes the ready-made sound sticker packs that ship inside the app.

Every sound is generated here, from arithmetic: no recordings, no samples, nobody else's work. The
two melodies used (the birthday song and Brahms's lullaby) are in the public domain. The pictures
are the project's own free stickers from site/assets/stickers.

Output: app/src/main/assets/packs/<pack>/  with a .webp and an .opus per sticker, and pack.json.

    pip install numpy scipy soundfile
    python tools/make_sounds.py            # writes the packs and checks them
    python tools/make_sounds.py --wav DIR  # also writes .wav files, for listening on a computer
"""
import argparse
import json
import shutil
import struct
from pathlib import Path

import numpy as np
import soundfile as sf
from scipy.signal import butter, lfilter, sosfilt

ROOT = Path(__file__).resolve().parent.parent
ART = ROOT / "site/assets/stickers"
OUT = ROOT / "app/src/main/assets/packs"
SR = 48_000
rng = np.random.default_rng(2027)


# ---- building blocks -------------------------------------------------------------------------

def t(sec):
    return np.arange(int(sec * SR)) / SR


def hz(note):
    """'A4' -> 440.0"""
    names = {"C": 0, "C#": 1, "D": 2, "D#": 3, "E": 4, "F": 5, "F#": 6, "G": 7, "G#": 8, "A": 9, "A#": 10, "B": 11}
    return 440.0 * 2 ** ((names[note[:-1]] + 12 * (int(note[-1]) + 1) - 69) / 12)


def mix(length, *parts):
    """parts: (start second, samples, gain)"""
    out = np.zeros(int(length * SR))
    for at, s, g in parts:
        a = max(0, int(at * SR))
        n = min(len(s), len(out) - a)
        if n > 0:
            out[a:a + n] += s[:n] * g
    return out


def env(n, attack, release):
    """Quick rise, then an even level, then a fall."""
    e = np.ones(n)
    a, r = int(attack * SR), int(release * SR)
    a, r = min(a, n // 2), min(r, n // 2)
    if a:
        e[:a] = np.linspace(0, 1, a)
    if r:
        e[-r:] *= np.linspace(1, 0, r) ** 1.5
    return e


def decay(n, half):
    return 0.5 ** (np.arange(n) / SR / half)


def noise(sec):
    return rng.standard_normal(int(sec * SR))


def band(x, lo, hi, order=4):
    return sosfilt(butter(order, [lo, hi], "bandpass", fs=SR, output="sos"), x)


def low(x, f, order=4):
    return sosfilt(butter(order, f, "lowpass", fs=SR, output="sos"), x)


def high(x, f, order=4):
    return sosfilt(butter(order, f, "highpass", fs=SR, output="sos"), x)


def glide(freqs):
    """The phase of a tone whose pitch follows freqs."""
    return 2 * np.pi * np.cumsum(freqs) / SR


def bell(f, sec, half=0.35, bright=1.0):
    x = t(sec)
    out = np.zeros_like(x)
    for ratio, g, h in ((1, 1, 1), (2.0, .55, .7), (2.76, .4 * bright, .45), (5.4, .25 * bright, .22), (8.9, .12 * bright, .12)):
        if f * ratio < SR / 2.2:
            out += g * np.sin(2 * np.pi * f * ratio * x) * decay(len(x), half * h)
    return out * env(len(x), .002, .03)


def brass(f, sec, vib=5.5, depth=.006, bend=None):
    """A brassy note: many harmonics that open up as it starts."""
    x = t(sec)
    pitch = np.full(len(x), float(f)) if bend is None else np.interp(x, np.linspace(0, sec, len(bend)), np.array(bend) * f)
    pitch = pitch * (1 + depth * np.sin(2 * np.pi * vib * x) * np.clip(x / .25, 0, 1))
    ph = glide(pitch)
    out = np.zeros_like(x)
    opening = np.clip(x / .06, 0, 1)
    for k in range(1, 16):
        if f * k < SR / 2.3:
            out += np.sin(k * ph) / k ** 1.05 * opening ** (k * .35)
    return out * env(len(x), .018, .07)


def pluck(f, sec, damp=.996):
    """A plucked string (Karplus-Strong)."""
    n = int(SR / f)
    exc = np.zeros(int(sec * SR))
    exc[:n] = rng.uniform(-1, 1, n)
    a = np.zeros(n + 2)
    a[0], a[n], a[n + 1] = 1, -damp / 2, -damp / 2
    return lfilter([1], a, exc) * env(len(exc), .001, .05)


def drum(f0, f1, sec, half, click=.2):
    x = t(sec)
    f = f1 + (f0 - f1) * np.exp(-x / .03)
    return np.sin(glide(f)) * decay(len(x), half) + click * high(noise(sec), 1500) * decay(len(x), .006)


def snare(sec=.22):
    return .7 * band(noise(sec), 900, 9000) * decay(int(sec * SR), .045) + .6 * np.sin(2 * np.pi * 190 * t(sec)) * decay(int(sec * SR), .03)


def cymbal(sec=1.4, half=.28):
    return high(noise(sec), 4500) * decay(int(sec * SR), half)


def clap():
    s = np.zeros(int(.09 * SR))
    for d in (0, .008, .017):
        a = int((d + rng.uniform(0, .003)) * SR)
        n = noise(.06)
        s[a:a + len(n)] += (n * decay(len(n), .009))[:len(s) - a]
    return band(s, 700 * rng.uniform(.8, 1.3), 5200)


def applause(sec, per_second=70):
    parts = [(rng.uniform(0, sec - .1), clap(), rng.uniform(.25, 1)) for _ in range(int(sec * per_second))]
    return mix(sec, *parts) * env(int(sec * SR), .15, .7)


def cheer(sec):
    """A far-off crowd: vowel-shaped noise that swells."""
    n = noise(sec)
    x = t(sec)
    v = 1.2 * band(n, 500, 900, 2) + band(n, 1000, 1500, 2) + .5 * band(n, 2300, 3100, 2)
    return v * (1 + .25 * np.sin(2 * np.pi * 6.3 * x) + .2 * np.sin(2 * np.pi * 3.1 * x + 1)) * env(len(x), .25, .8)


def boom(sec=1.0):
    return low(noise(sec), 260) * decay(int(sec * SR), .14) * 3 + drum(140, 42, sec, .13, .5)


def crackle(sec, count):
    parts = []
    for _ in range(count):
        s = high(noise(.02), 2500) * decay(int(.02 * SR), .0025)
        parts.append((abs(rng.normal(0, .35)) * sec, s, rng.uniform(.3, 1)))
    return mix(sec, *parts)


def rocket(sec, f0=700, f1=2600):
    x = t(sec)
    f = f0 + (f1 - f0) * (x / sec) ** 1.4 + 40 * np.sin(2 * np.pi * 17 * x)
    return (np.sin(glide(f)) + .35 * high(noise(sec), 3000)) * np.linspace(.25, 1, len(x)) * env(len(x), .05, .04)


def squeaker(sec, f=520):
    """A party blower: a reedy buzz that jumps up as the paper unrolls."""
    x = t(sec)
    f0 = np.interp(x, [0, .07, .16, sec * .8, sec], [f * .55, f * .8, f, f * 1.04, f * .7])
    ph = glide(f0 * (1 + .012 * np.sin(2 * np.pi * 27 * x)))
    s = sum(np.sin(k * ph) / k ** .8 for k in range(1, 14))
    return (band(s, 400, 5200, 2) + .12 * high(noise(sec), 3000)) * env(len(x), .02, .06)


def tune(notes, beat, voice):
    """notes: (name or None, beats)"""
    at, parts = 0.0, []
    for name, beats in notes:
        if name:
            parts.append((at, voice(hz(name), beats * beat), 1))
        at += beats * beat
    return mix(at + .8, *parts)


# ---- the sounds ------------------------------------------------------------------------------

def fanfare():
    b = lambda n, d: brass(hz(n), d) + .7 * brass(hz(n) * 1.26, d) + .6 * brass(hz(n) * 1.498, d)
    return mix(3.0, (0, b("G4", .13), .5), (.15, b("G4", .13), .5), (.3, b("G4", .13), .5), (.46, b("C5", 1.1), .62),
               (.46, cymbal(1.8, .4), .5), (.5, applause(2.4), .55), (.5, cheer(2.4), .5))


def fireworks():
    return mix(3.4, (0, rocket(.75), .35), (.78, boom(), 1), (.86, crackle(1.4, 90), .7), (1.15, rocket(.5, 900, 3000), .22),
               (1.68, boom(), .85), (1.76, crackle(1.5, 120), .75))


def midnight():
    tick = lambda f: band(noise(.05), f, f * 1.8) * decay(int(.05 * SR), .006)
    dong = bell(hz("E4"), 1.6, .6) + .8 * bell(hz("E3"), 1.6, .7, .6)
    return mix(4.4, (0, tick(2600), 1.2), (.4, tick(1900), 1.2), (.8, tick(2600), 1.2), (1.2, tick(1900), 1.2),
               (1.6, dong, .55), (2.5, dong, .55), (2.55, cheer(1.8), .3))


def cheers():
    pop = band(noise(.12), 300, 2200) * decay(int(.12 * SR), .014) + drum(420, 160, .12, .018, 0)
    fizz = high(noise(1.5), 5000) * decay(int(1.5 * SR), .4)
    clink = bell(2350, .9, .17) + .8 * bell(2790, .9, .15)
    return mix(2.4, (0, pop, 1.6), (.06, fizz, .16), (.95, clink, .5), (1.17, bell(2620, .9, .16), .4))


def blower():
    return mix(1.9, (0, squeaker(.6), .4), (.75, squeaker(.95, 600), .42))


def ghost():
    x = t(2.1)
    f = np.interp(x, [0, .5, 1.0, 2.1], [520, 780, 640, 210]) * (1 + .035 * np.sin(2 * np.pi * 6 * x))
    s = np.sin(glide(f)) + .25 * np.sin(2 * glide(f)) + .1 * band(noise(2.1), 400, 1400)
    return s * env(len(x), .12, .6)


def loading():
    def blip(f, d=.07):
        x = t(d)
        return np.sign(np.sin(2 * np.pi * f * x)) * env(len(x), .002, .02)
    parts = [(i * .13, blip(hz(n)), .3) for i, n in enumerate(["C5", "C5", "D5", "D5", "E5", "E5", "G5", "G5", "A5", "B5"])]
    return mix(2.4, *parts, (1.42, blip(hz("G5"), .1), .32), (1.53, blip(hz("C6"), .42), .32))


def dhol(rounds=2):
    lo = drum(150, 72, .45, .1, .25)
    hi = band(noise(.09), 1200, 6500) * decay(int(.09 * SR), .012) + drum(520, 380, .09, .02, .2)
    parts, at, b = [], 0.0, .15
    for _ in range(rounds):
        for step, which in enumerate("L.HHL.H.LLHHL.H."):
            if which == "L":
                parts.append((at + step * b * .75, lo, .9))
            elif which == "H":
                parts.append((at + step * b * .75, hi, .7))
        at += 16 * b * .75
    return mix(at + .5, *parts)


def strings():
    run = ["D4", "F#4", "A4", "D5", "F#5", "A5"]
    parts = [(i * .11, pluck(hz(n), 1.8, .9975), .5) for i, n in enumerate(run)]
    return mix(3.0, (0, pluck(hz("D3"), 2.8, .999), .5), *parts, (.95, bell(hz("D6"), 1.9, .5), .28))


def trumpet_toot():
    return mix(1.9, (0, brass(hz("A4"), .2, depth=0), .6), (.27, brass(hz("A4"), 1.25, vib=8, depth=.02), .65),
               (.27, squeaker(1.25, 880), .12))


def birthday():
    box = lambda f, d: bell(f, d + .6, .28, .8)
    return tune([("G5", .75), ("G5", .25), ("A5", 1), ("G5", 1), ("C6", 1), ("B5", 1.6)], .42, box)


def rimshot():
    return mix(2.0, (0, snare(), .9), (.17, drum(180, 95, .3, .07), .9), (.36, snare(), 1), (.36, cymbal(1.5, .3), .55),
               (.36, drum(110, 55, .4, .09), .8))


def sad_trombone():
    n = [("D4", .36), ("C#4", .36), ("C4", .36)]
    parts, at = [], 0.0
    for name, d in n:
        parts.append((at, brass(hz(name) / 1.0, d, depth=.004), .6))
        at += d + .03
    parts.append((at, brass(hz("B3"), 1.35, vib=6, depth=.035, bend=[1, 1, .99, .95, .9]), .62))
    return low(mix(at + 1.4, *parts), 3800)


def buzzer():
    x = t(.85)
    s = np.sign(np.sin(2 * np.pi * 146 * x)) + .8 * np.sign(np.sin(2 * np.pi * 155.5 * x))
    b = low(s, 2600) * env(len(x), .004, .05)
    return mix(1.35, (0, b[:int(.22 * SR)] * env(int(.22 * SR), .004, .02), .4), (.3, b, .4))


def ding():
    return mix(1.6, (0, bell(hz("G5"), 1.2, .22), .45), (.13, bell(hz("C6"), 1.4, .35), .55))


def dramatic():
    def hit(n, d):
        f = hz(n)
        return low(sum(brass(f * r, d, depth=.003) for r in (.5, 1, 1.189, 1.414)), 4200) + 1.6 * drum(90, 48, d, .18, .2)
    return mix(3.3, (0, hit("C4", .4), .3), (.5, hit("C4", .4), .3), (1.0, hit("G#3", 2.1), .38))


def airhorn():
    def blast(d):
        x = t(d)
        f = np.interp(x, [0, .03, d], [380, 466, 462])
        s = sum(np.sign(np.sin(glide(f * r))) for r in (1, 1.006, 1.26, 1.5))
        return band(s, 300, 4800, 2) * env(len(x), .008, .06)
    return mix(1.9, (0, blast(.13), .3), (.19, blast(.13), .3), (.38, blast(.13), .3), (.58, blast(1.1), .32))


def sparkle():
    scale = ["C5", "E5", "G5", "B5", "D6", "E6", "G6", "B6", "D7"]
    parts = [(i * .055, pluck(hz(n) / 2, 1.4, .995) * .5 + bell(hz(n), 1.4, .3) * .45, .5) for i, n in enumerate(scale)]
    return mix(2.2, *parts, (.55, bell(hz("G6"), 1.5, .5), .3))


def ovation():
    whistle = lambda: np.sin(glide(np.interp(t(.55), [0, .15, .3, .55], [1500, 2300, 2000, 2700]))) * env(int(.55 * SR), .03, .1)
    return mix(3.0, (0, applause(3.0, 110), .9), (.1, cheer(2.8), .5), (.7, whistle(), .22))


def morning():
    def chirp(f):
        x = t(.11)
        return np.sin(glide(f + 900 * np.sin(np.pi * x / .11) + 250 * np.sin(2 * np.pi * 30 * x))) * env(len(x), .01, .04)
    birds = [(at, chirp(f), .2) for at, f in ((.05, 3000), (.2, 3300), (.35, 3000), (1.0, 3600), (1.14, 3900), (1.7, 3100), (1.84, 3400), (1.98, 3700))]
    tuneful = [(.35 + i * .22, pluck(hz(n), 1.5, .997), .5) for i, n in enumerate(["G4", "C5", "E5", "G5"])]
    return mix(3.0, *birds, *tuneful, (1.25, bell(hz("C6"), 1.6, .5), .2))


def lullaby():
    box = lambda f, d: bell(f, d + .8, .4, .5)
    return tune([("E5", .5), ("E5", .5), ("G5", 1.5), ("E5", .5), ("E5", .5), ("G5", 1.5), ("E5", .5), ("G5", .5), ("C6", 1), ("B5", 1.6)], .42, box)


def spoon():
    parts = [(i * .17 + rng.uniform(-.012, .012), bell(2900 * rng.uniform(.97, 1.03), .5, .08), .4) for i in range(6)]
    x = t(.7)
    sip = band(noise(.7), 700, 3000, 2) * np.interp(x, [0, .5, .62, .7], [.1, 1, .8, 0]) * (1 + .6 * np.sin(2 * np.pi * 34 * x))
    aah = sum(np.sin(k * glide(np.interp(t(.6), [0, .6], [205, 150]))) * g for k, g in ((1, .5), (2, .5), (3, .7), (4, .6), (5, .25), (6, .2)))
    return mix(2.9, *parts, (1.15, sip, .42), (2.0, aah * env(len(aah), .06, .3), .22))


NEW_YEAR = [
    ("happy-new-year-2027", "Happy New Year", "🎉,🥳", "Happy New Year 2027 with confetti and a fanfare.", fanfare),
    ("2027-fireworks", "Fireworks", "🎆,🎇", "2027 under fireworks that whistle and bang.", fireworks),
    ("new-year-midnight-clock", "Midnight", "🕛,🎉", "A smiling clock strikes twelve.", midnight),
    ("new-year-cheers", "Cheers", "🥂,🍾", "Two glasses clink, with text that reads \"Cheers!\".", cheers),
    ("hny-2027-cat", "Party cat", "🥳,🐱", "A cat in a party hat blows a party horn.", blower),
    ("naya-saal-mubarak", "Naya saal mubarak", "🎉,🥁", "Naya saal mubarak in Hindi, with a drum beat.", dhol),
    ("shubh-nav-varsh-2027", "Shubh nav varsh", "🎆,🙏", "Shubh nav varsh 2027 in Hindi, with plucked strings and a bell.", strings),
    ("terompet-tahun-baru", "Treeet", "🎺,🎉", "A party horn goes treeet.", trumpet_toot),
    ("bye-2026-ghost", "Bye 2026", "👻,👋", "A ghost waves goodbye to 2026.", ghost),
    ("2027-loading", "2027 loading", "😎,⏳", "A cool emoji in a party hat, with text that reads \"2027: loading\".", loading),
]

EVERYDAY = [
    ("lol", "Ba dum tss", "😂,🥁", "LOL, with a drum roll for a joke.", rimshot),
    ("whyyy-crying-cat", "Sad trombone", "😭,😿", "A crying cat asks why, to a sad trombone.", sad_trombone),
    ("nope", "Nope", "🙅,🚫", "A stop sign that reads \"Nope\", with a buzzer.", buzzer),
    ("omg", "Dun dun duuun", "😱,😮", "A shocked woman, with text that reads \"OMG\" and a dramatic chord.", dramatic),
    ("aaah", "Air horn", "😱,📢", "Text that reads \"Aaah!\", with an air horn.", airhorn),
    ("kya-baat-hai", "Kya baat hai", "👏,🙌", "Kya baat hai, with applause.", ovation),
    ("thumbs-up", "Ding", "👍,✅", "A thumbs up, with a cheerful ding.", ding),
    ("heart-eyes-cat", "Sparkle", "😍,😻", "A cat with heart eyes and a sparkling sound.", sparkle),
    ("happy-birthday-cake", "Happy birthday", "🎂,🎉", "A birthday cake with candles, playing the birthday song.", birthday),
    ("chai", "Chai", "☕,😋", "A steaming glass of chai, stirred and sipped.", spoon),
    ("good-morning-sun", "Good morning", "🌞,🌅", "A smiling sun says good morning, with birdsong.", morning),
    ("good-night-moon", "Good night", "🌙,😴", "A crescent moon says good night, with a lullaby.", lullaby),
]

PACKS = [("new-year", "New Year sounds", NEW_YEAR), ("everyday", "Everyday sounds", EVERYDAY)]


# ---- finishing and checking ------------------------------------------------------------------

def finish(x):
    """Same loudness for all, no clipping, no silence at the ends, no click at the start or finish."""
    x = high(x, 45, 2)
    loud = np.flatnonzero(np.abs(x) > np.max(np.abs(x)) * .004)
    x = x[max(0, loud[0] - 240): loud[-1] + 2400]
    frame = 2400
    level = np.sqrt(np.mean(x[:len(x) // frame * frame].reshape(-1, frame) ** 2, axis=1))
    active = level[level > level.max() * .1]
    x = x * (.14 / np.sqrt(np.mean(active ** 2)))
    peak = np.max(np.abs(x))
    if peak > .85:
        x = np.tanh(x / peak * 1.6 * min(1, peak)) if peak > 1.2 else x
        x = x * (.85 / np.max(np.abs(x)))
    n = int(.012 * SR)
    x[:n] *= np.linspace(0, 1, n)
    x[-n * 3:] *= np.linspace(1, 0, n * 3)
    return x


def ogg_pages(b):
    at = 0
    while at < len(b):
        assert b[at:at + 4] == b"OggS", "broken Ogg page"
        segs = b[at + 26]
        table = b[at + 27: at + 27 + segs]
        yield b[at + 5], struct.unpack("<q", b[at + 6: at + 14])[0], table, b[at + 27 + segs: at + 27 + segs + sum(table)]
        at += 27 + segs + sum(table)


def check_opus(b):
    """WhatsApp's rules for a sticker's sound; returns its length in ms."""
    assert len(b) <= 256 * 1024 and b[:4] == b"OggS" and b[28:36] == b"OpusHead", "not Ogg Opus"
    assert b[37] == 1, "not mono"
    skip = struct.unpack("<H", b[38:40])[0]
    last = [p for p in ogg_pages(b)][-1][1]
    ms = (last - skip) * 1000 / SR
    assert 0 < ms <= 10_000, f"{ms} ms"
    return ms


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--wav", type=Path)
    args = ap.parse_args()
    for pack, title, items in PACKS:
        folder = OUT / pack
        shutil.rmtree(folder, ignore_errors=True)
        folder.mkdir(parents=True)
        listing = []
        for file, name, emoji, about, make in items:
            x = finish(make())
            opus = folder / f"{file}.opus"
            sf.write(opus, x.astype(np.float32), SR, format="OGG", subtype="OPUS", compression_level=.88)
            ms = check_opus(opus.read_bytes())
            assert abs(ms - len(x) / SR * 1000) < 25, f"{file}: {ms} ms encoded, {len(x) / SR * 1000} made"
            shutil.copy(ART / f"{file}.webp", folder / f"{file}.webp")
            if args.wav:
                args.wav.mkdir(parents=True, exist_ok=True)
                sf.write(args.wav / f"{pack}-{file}.wav", x, SR, subtype="PCM_16")
            listing.append({"file": file, "name": name, "emoji": emoji.split(","), "about": about, "ms": round(ms)})
            rms = 20 * np.log10(np.sqrt(np.mean(x ** 2)))
            print(f"{pack:9} {file:26} {ms / 1000:4.1f} s {opus.stat().st_size / 1024:5.1f} KB  peak {np.max(np.abs(x)):.2f}  rms {rms:5.1f} dB")
        (folder / "pack.json").write_text(json.dumps({"id": pack, "name": title, "stickers": listing}, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
