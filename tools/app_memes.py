"""The talking photo memes that ship inside the app, one pack for each language it speaks.

    python tools/app_memes.py            # all of them
    python tools/app_memes.py tr ru      # just these languages

What each says is what someone there would really send, not a translation word for word. Photos and
cut-outs are those of make_memes.py (tools/memes.json, all public domain or CC0), and so are the
sounds: they are already in the app with the desi memes, and are used again rather than copied.
Chrome draws the words (store-listing/render-words.mjs): letters of many scripts have to be joined up.
Hinglish has the desi memes themselves.
"""
import json
import re
import shutil
import subprocess
import sys
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

import make_memes as mm

ROOT = Path(__file__).resolve().parent.parent
PACKS = ROOT / "app/src/main/assets/packs"
WORK = ROOT / "store-listing/memes/.words"
MOST = 34_000

PHOTOS = ["aayein", "nahiii", "main-chala", "kaun-hai-tu", "phir-se-bol", "mujhe-kya", "monday", "neend", "jaan-hai-tu", "uth-jaa"]
EMOJI = ["😳,🤨", "🙀,😫", "🐧,🚶", "🐐,🤔", "🦉,😑", "🐪,🤷", "😾,📆", "😴,⏰", "❤️,🦭", "🐓,⏰"]

# The pack's name, then what each photo of PHOTOS says. "/" is a line break.
WORDS = {
    "en": ("Funny animals", ["WAIT, WHAT?!", "NOOOOO!", "OKAY, BYE.", "WHO ARE YOU?", "SAY THAT AGAIN", "AND?/SO WHAT?", "MONDAY?!", "5 MORE/MINUTES", "LOVE YOU", "WAKE UP!"]),
    "hi": ("मज़ेदार जानवर", ["क्या?!", "नहींईईई!", "मैं चला", "तू कौन है?", "फिर से बोल", "तो मैं/क्या करूँ?", "सोमवार?!", "5 मिनट और", "जान है तू", "उठ जा भाई!"]),
    "bn": ("মজার প্রাণী", ["কী?!", "নাআআআ!", "আমি চললাম", "তুই কে?", "আবার বল", "তো আমি/কী করব?", "সোমবার?!", "আর/৫ মিনিট", "ভালোবাসি", "উঠে পড়!"]),
    "mr": ("मजेशीर प्राणी", ["काय?!", "नाहीईईई!", "मी निघालो", "तू कोण?", "परत बोल", "मग मी/काय करू?", "सोमवार?!", "अजून/५ मिनिटं", "जीव आहेस तू", "उठ रे!"]),
    "ta": ("காமெடி விலங்குகள்", ["என்ன?!", "வேணாம்!!", "நான்/கிளம்புறேன்", "யாரு நீ?", "திரும்ப/சொல்லு", "அதுக்கு நான்/என்ன செய்ய?", "திங்கட்/கிழமையா?!", "இன்னும்/5 நிமிஷம்", "என் உயிர் நீ", "எழுந்திரு!"]),
    "ur": ("مزے دار جانور", ["کیا؟!", "نہیییں!", "میں چلا", "تم کون ہو؟", "پھر سے بولو", "تو میں/کیا کروں؟", "پیر کا دن؟!", "پانچ منٹ اور", "جان ہو تم", "اٹھ جاؤ!"]),
    "ar": ("حيوانات مضحكة", ["نعم؟!", "لاااااا!", "أنا ماشي", "مين أنت؟", "عيد كلامك", "وأنا مالي؟", "دوام؟!", "خمس دقايق بس", "بحبك", "اصحى!"]),
    "id": ("Hewan kocak", ["HAH?!", "TIDAAAK!", "AKU PERGI/DULU", "KAMU SIAPA?", "COBA ULANGI", "TERUS AKU/HARUS GIMANA?", "SENIN?!", "5 MENIT/LAGI...", "SAYANG KAMU", "BANGUN!"]),
    "es": ("Animales graciosos", ["¿¿QUÉEE??", "¡NOOOOO!", "BUENO,/YO ME VOY", "¿Y TÚ/QUIÉN ERES?", "REPITE ESO", "¿Y A MÍ QUÉ?", "¿¿LUNES??", "5 MINUTITOS/MÁS", "TE QUIERO", "¡DESPIERTA!"]),
    "pt": ("Animais engraçados", ["OI?!", "NÃÃÃÃO!", "FUI!", "QUEM É VOCÊ?", "REPETE AÍ", "E EU/COM ISSO?", "SEGUNDA?!", "SÓ MAIS/5 MINUTINHOS", "TE AMO", "ACORDA!"]),
    "tr": ("Komik hayvanlar", ["NE?!", "HAYIIIR!", "BEN KAÇTIM", "SEN KİMSİN?", "BİR DAHA/SÖYLE", "BANA NE?", "PAZARTESİ Mİ?!", "5 DAKİKA/DAHA", "CANIMSIN", "UYAN!"]),
    "fr": ("Animaux rigolos", ["QUOI ?!", "NOOOON !", "BON,/J’Y VAIS", "T’ES QUI ?", "RÉPÈTE/UN PEU", "ET ALORS ?", "LUNDI ?!", "ENCORE/5 MINUTES", "JE T’AIME", "DEBOUT !"]),
    "de": ("Lustige Tiere", ["WAS?!", "NEEEIN!", "ICH BIN DANN/MAL WEG", "WER BIST DU?", "SAG DAS/NOCH MAL", "NA UND?", "MONTAG?!", "NOCH/5 MINUTEN", "HAB DICH LIEB", "AUFSTEHEN!"]),
    "it": ("Animali buffi", ["COSA?!", "NOOOOO!", "VABBÈ,/IO VADO", "E TU/CHI SEI?", "RIPETI/UN PO’", "E ALLORA?", "LUNEDÌ?!", "ALTRI/5 MINUTI", "TI VOGLIO BENE", "SVEGLIA!"]),
    "ru": ("Смешные звери", ["ЧТО?!", "НЕЕЕЕТ!", "НУ, Я ПОШЁЛ", "ТЫ КТО?", "ПОВТОРИ-КА", "НУ И ЧТО?", "ПОНЕДЕЛЬНИК?!", "ЕЩЁ/5 МИНУТ", "ЛЮБЛЮ ТЕБЯ", "ПОДЪЁМ!"]),
}


def one(job):
    m, out = job
    return mm.make(m, Path(out), MOST)


def lengths():
    """How long each sound is, from the packs it comes with."""
    out = {}
    for f in PACKS.glob("*-memes/pack.json"):
        for s in json.loads(f.read_text(encoding="utf-8"))["stickers"]:
            out[s["file"]] = s["ms"]
    return out


def name_of(says, lang):
    """The caption as a name: capitals only where a sentence starts. German keeps its nouns' as well, and Turkish has a dotless i."""
    if lang in ("bn", "ur", "ar", "ta", "mr", "hi"):
        return says
    low = (says.replace("I", "ı").replace("İ", "i") if lang == "tr" else says).lower()
    up = lambda c: "İ" if lang == "tr" and c == "i" else c.upper()
    named = re.sub(r"^([^\w]*)(\w)|([?!.] )(\w)", lambda m: (m[1] or m[3] or "") + up(m[2] or m[4]), low)
    return named.replace("minuten", "Minuten") if lang == "de" else named


def main():
    langs = sys.argv[1:] or list(WORDS)
    photos = {m["file"]: m for m in json.loads((ROOT / "tools/memes.json").read_text(encoding="utf-8"))}
    ms = lengths()
    WORK.mkdir(parents=True, exist_ok=True)
    todo = [(f"app-{lang}-{p}", lang, p, w) for lang in langs for p, w in zip(PHOTOS, WORDS[lang][1], strict=True)]
    (WORK / "list.json").write_text(json.dumps([{"file": f, "lang": l, "lines": w.split("/"), "colour": mm.COLOURS[photos[p].get("colour", "white")]} for f, l, p, w in todo], ensure_ascii=False), encoding="utf-8")
    subprocess.run(["node", "render-words.mjs"], cwd=ROOT / "store-listing", check=True)
    jobs = []
    for lang in langs:
        folder = PACKS / f"funny-{lang}"
        shutil.rmtree(folder, ignore_errors=True)
        folder.mkdir(parents=True)
        name, words = WORDS[lang]
        listing = []
        for p, w, e in zip(PHOTOS, words, EMOJI, strict=True):
            says = w.replace("/", " ")
            says = name_of(says, lang)
            listing.append({"file": p, "name": says, "emoji": e.split(","), "about": says, "ms": ms[p]})
        (folder / "pack.json").write_text(json.dumps({"id": f"funny-{lang}", "name": name, "stickers": listing}, ensure_ascii=False, indent=1) + "\n", encoding="utf-8")
        jobs += [({**photos[p], "say": w.split("/"), "words": str(WORK / f"app-{lang}-{p}.png"), "cached": True}, str(folder / f"{p}.webp")) for p, w in zip(PHOTOS, words)]
    with ProcessPoolExecutor(6) as pool:
        sizes = list(pool.map(one, jobs, chunksize=2))
    print(len(sizes), "stickers,", sum(sizes) // 1024, "KB, the biggest", max(sizes) // 1024)


if __name__ == "__main__":
    main()
