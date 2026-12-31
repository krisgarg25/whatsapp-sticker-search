"""The app's texts in its other languages.

    python tools/l10n.py list                 # the English texts, numbered, for a translator
    python tools/l10n.py list --missing hi    # just the ones Hindi doesn't have yet
    python tools/l10n.py put hi FILE          # takes "number|translation" lines and writes res/values-hi
    python tools/l10n.py check                # every language: nothing missing, every %1$s where it belongs

English lives in app/src/main/res/values/strings*.xml and is where a text is added or changed. In a
translator's file a plural reads "12|one=…|other=…" and the steps of a demo "13|first¦second¦third".
"""
import re
import sys
import xml.etree.ElementTree as ET
from pathlib import Path

RES = Path(__file__).resolve().parent.parent / "app/src/main/res"
FILES = ["strings.xml", "strings_settings.xml", "strings_sound.xml", "strings_help.xml"]
# language: its folder, and the plural forms it uses for whole numbers
LANGS = {
    "hi": ("values-hi", "one other"), "hi-Latn": ("values-b+hi+Latn", "one other"), "bn": ("values-bn", "one other"),
    "mr": ("values-mr", "one other"), "ta": ("values-ta", "one other"), "ur": ("values-ur", "one other"),
    "ar": ("values-ar", "zero one two few many other"), "id": ("values-in", "other"), "es": ("values-es", "one many other"),
    "pt": ("values-pt", "one many other"), "tr": ("values-tr", "one other"), "fr": ("values-fr", "one many other"),
    "de": ("values-de", "one other"), "it": ("values-it", "one many other"), "ru": ("values-ru", "one few many other"),
}
SAME = {"language_tag"}


def read(folder):
    """[(file, name, kind, value)] in order; value is a text, a {form: text} or a list."""
    out = []
    for f in FILES:
        path = RES / folder / f
        if not path.exists():
            continue
        for e in ET.parse(path).getroot():
            if e.get("translatable") == "false" or e.get("name") in SAME:
                continue
            text = lambda x: "".join(x.itertext())
            if e.tag == "string":
                out.append((f, e.get("name"), "string", text(e)))
            elif e.tag == "plurals":
                out.append((f, e.get("name"), "plurals", {i.get("quantity"): text(i) for i in e}))
            elif e.tag == "string-array":
                out.append((f, e.get("name"), "array", [text(i) for i in e]))
    return out


def shown(kind, v):
    return v if kind == "string" else "|".join(f"{q}={t}" for q, t in v.items()) if kind == "plurals" else "¦".join(v)


def escape(s):
    s = re.sub(r"(?<!\\)'", r"\\'", s.strip()).replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    return "\\" + s if s[:1] in "@?" else s


def holes(s):
    """%1$s, %d and so on; how many of each. A plain %s counts as %1$s."""
    found = re.findall(r"%(?:(\d+)\$)?([sd])", s)
    return sorted((n or "1", c) for n, c in found)


def problems(lang, name, kind, english, v):
    forms = LANGS[lang][1].split()
    if kind == "string":
        pairs = [(english, v)]
    elif kind == "array":
        if len(v) != len(english):
            return [f"{len(v)} steps, not {len(english)}"]
        pairs = list(zip(english, v))
    else:
        if set(v) != set(forms):
            return [f"has {sorted(v)}, needs {forms}"]
        pairs = [(english["other"], t) for t in v.values()]
    bad = []
    for e, t in pairs:
        if not t.strip():
            bad.append("empty")
        missing = set(holes(e)) - set(holes(t))
        extra = set(holes(t)) - set(holes(e))
        # "one sticker" may be said without the number.
        if extra or missing and kind != "plurals" or missing and any(c == "s" and kind == "plurals" and int(n) > 1 for n, c in missing):
            bad.append(f"{holes(e)} became {holes(t)}")
        if e.count("\\n") != t.count("\\n"):
            bad.append("line breaks differ")
        if "%" in re.sub(r"%(?:\d+\$)?[sd]", "", t):
            bad.append("a stray %")
    return bad


def put(lang, path):
    english = read("values")
    have = {n: v for _, n, _, v in read(LANGS[lang][0])}
    new = {}
    for line in Path(path).read_text(encoding="utf-8").splitlines():
        if not line.strip() or line.startswith("#"):
            continue
        n, _, rest = line.partition("|")
        new[int(n)] = rest
    # A text that is in English twice needs translating only once.
    first = {}
    for i, (_, _, kind, e) in enumerate(english, 1):
        if i in new:
            first.setdefault((kind, shown(kind, e)), new[i])
    for i, (_, _, kind, e) in enumerate(english, 1):
        if i not in new and (kind, shown(kind, e)) in first:
            new[i] = first[(kind, shown(kind, e))]
    texts = {}
    for i, (f, name, kind, e) in enumerate(english, 1):
        if i in new:
            r = new[i]
            texts[name] = r if kind == "string" else dict(p.split("=", 1) for p in r.split("|")) if kind == "plurals" else r.split("¦")
            if kind == "plurals" and "many" in LANGS[lang][1] and "many" not in texts[name] and lang not in ("ru", "ar"):
                texts[name]["many"] = texts[name]["other"]  # "un millón de": the same words here
            if kind == "plurals" and lang == "ar" and "zero" not in texts[name]:
                texts[name] = {"zero": texts[name]["other"], **texts[name]}
        elif name in have:
            texts[name] = have[name]
    folder = RES / LANGS[lang][0]
    folder.mkdir(exist_ok=True)
    for f in FILES:
        out = ['<?xml version="1.0" encoding="utf-8"?>', "<!-- Written by tools/l10n.py from a translation of values/" + f + ". -->", "<resources>"]
        if f == "strings.xml":
            out.append(f'    <string name="language_tag">{lang}</string>')
        for ff, name, kind, _ in english:
            if ff != f or name not in texts:
                continue
            v = texts[name]
            if kind == "string":
                out.append(f'    <string name="{name}">{escape(v)}</string>')
            elif kind == "plurals":
                out.append(f'    <plurals name="{name}">')
                out += [f'        <item quantity="{q}">{escape(v[q])}</item>' for q in LANGS[lang][1].split() if q in v]
                out.append("    </plurals>")
            else:
                out.append(f'    <string-array name="{name}">')
                out += [f"        <item>{escape(t)}</item>" for t in v]
                out.append("    </string-array>")
        out.append("</resources>")
        (folder / f).write_text("\n".join(out) + "\n", encoding="utf-8", newline="\n")
    return check([lang])


def check(langs):
    english = read("values")
    bad = 0
    for lang in langs:
        have = {n: v for _, n, _, v in read(LANGS[lang][0])}
        for i, (_, name, kind, e) in enumerate(english, 1):
            for p in (problems(lang, name, kind, e, have[name]) if name in have else ["missing"]):
                bad += 1
                print(f"{lang} {i} {name}: {p}")
        for name in set(have) - {n for _, n, _, _ in english}:
            bad += 1
            print(f"{lang} {name}: not in English any more")
        print(f"{lang}: {len(have)} of {len(english)}")
    return bad


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf-8")
    what = sys.argv[1:] or ["check"]
    if what[0] == "list":
        have = {n for _, n, _, _ in read(LANGS[what[2]][0])} if "--missing" in what else set()
        for i, (_, name, kind, v) in enumerate(read("values"), 1):
            if name not in have:
                print(f"{i}|{shown(kind, v)}")
    elif what[0] == "put":
        sys.exit(1 if put(what[1], what[2]) else 0)
    else:
        sys.exit(1 if check(what[1:] or list(LANGS)) else 0)
