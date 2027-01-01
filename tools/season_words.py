"""What the Ramadan, Eid and love stickers say, in each language's own words.

    python tools/season_words.py                       # writes store-listing/season-stickers.json
    (cd store-listing && node render-stickers.mjs season)   # draws them (drawings: store-listing/src/season.js)
    python tools/web_memes.py ramadan eid love         # the ones on photos
    python tools/tag_stickers.py

Why these three (Google Trends, all of 2026): sticker searches peak for Valentine's (100), Ramadan (83) and
Eid (60), one after the other from February to March, each well above New Year, whose pages brought this site
most of its visitors in December. No dogs in the Ramadan and Eid sets, and no scripture on any sticker.
"""
import json
from pathlib import Path

# drawing: its line or two lines
DRAWN = {
    "ramadan": {
        "en": {"crescent": ["Ramadan", "Kareem"], "lantern": ["RAMADAN", "MUBARAK"], "mosque": ["RAMZAN", "MUBARAK"], "dates": ["IFTAR", "TIME!"], "suhoor": ["suhoor?", "5 MORE MINUTES"], "wait": ["HOW LONG", "TILL IFTAR?"]},
        "ar": {"crescent": ["رمضان", "كريم"], "lantern": ["رمضان", "مبارك"], "mosque": ["أهلًا", "رمضان"], "dates": ["إفطار", "شهي"], "suhoor": ["السحور؟", "خمس دقايق"], "wait": ["كم باقي", "على المغرب؟"]},
        "id": {"crescent": ["Marhaban", "ya Ramadhan"], "lantern": ["SELAMAT", "PUASA"], "mosque": ["RAMADHAN", "KAREEM"], "dates": ["SELAMAT", "BERBUKA"], "suhoor": ["sahur?", "5 MENIT LAGI"], "wait": ["KAPAN", "MAGHRIB?"]},
        "tr": {"crescent": ["Hoş geldin", "Ramazan"], "lantern": ["HAYIRLI", "RAMAZANLAR"], "mosque": ["RAMAZAN", "MÜBAREK OLSUN"], "dates": ["HAYIRLI", "İFTARLAR"], "suhoor": ["sahur mu?", "5 DAKİKA DAHA"], "wait": ["İFTARA", "NE KADAR VAR?"]},
        "ur": {"crescent": ["رمضان", "مبارک"], "lantern": ["رمضان", "کریم"], "mosque": ["ماہ رمضان", "مبارک"], "dates": ["افطار", "کا وقت!"], "suhoor": ["سحری؟", "پانچ منٹ اور"], "wait": ["افطار میں", "کتنی دیر؟"]},
    },
    "eid": {
        "en": {"eid": ["Eid", "Mubarak"], "lantern": ["EID", "MUBARAK"], "mosque": ["HAPPY", "EID!"], "sweets": ["SWEETS", "FIRST!"], "eidcat": ["eid mubarak", "NEW CLOTHES!"], "envelope": ["WHERE IS", "MY EIDI?"]},
        "ar": {"eid": ["عيد", "مبارك"], "lantern": ["عيد", "سعيد"], "mosque": ["كل عام", "وأنتم بخير"], "sweets": ["كعك", "العيد"], "eidcat": ["عيدكم مبارك", "لبس جديد!"], "envelope": ["وين", "العيدية؟"]},
        "id": {"eid": ["Selamat", "Idul Fitri"], "ketupat": ["MOHON MAAF", "LAHIR BATIN"], "mosque": ["SELAMAT", "LEBARAN"], "eidcat": ["minal aidin", "WAL FAIZIN"], "envelope": ["THR-NYA", "MANA?"], "sweets": ["NASTAR", "DULU!"]},
        "tr": {"eid": ["İyi", "Bayramlar"], "lantern": ["BAYRAMINIZ", "MÜBAREK OLSUN"], "mosque": ["BAYRAMINIZ", "KUTLU OLSUN"], "sweets": ["BAKLAVA", "NEREDE?"], "eidcat": ["iyi bayramlar", "BAYRAMLIK TAMAM"], "envelope": ["BAYRAM", "HARÇLIĞI?"]},
        "ur": {"eid": ["عید", "مبارک"], "lantern": ["خوشیوں بھری", "عید"], "mosque": ["آپ سب کو", "عید مبارک"], "sweets": ["مٹھائی", "کہاں ہے؟"], "eidcat": ["عید مبارک", "نئے کپڑے!"], "envelope": ["میری عیدی", "کہاں ہے؟"]},
    },
    "love": {
        "en": {"heartsay": ["HAPPY", "VALENTINE'S"], "bear": ["BE MY", "VALENTINE"], "lovecat": ["love you", "THIS MUCH"], "loveletter": ["MISS", "YOU"], "rose": ["THIS IS", "FOR YOU"], "moonlove": ["Good night", "my love"]},
        "es": {"heartsay": ["FELIZ", "SAN VALENTÍN"], "bear": ["TE QUIERO", "UN MONTÓN"], "lovecat": ["te amo", "ASÍ DE MUCHO"], "loveletter": ["TE", "EXTRAÑO"], "rose": ["ESTO ES", "PARA TI"], "moonlove": ["Buenas noches", "mi amor"]},
        "pt": {"heartsay": ["EU TE", "AMO"], "bear": ["GOSTO MUITO", "DE VOCÊ"], "lovecat": ["te amo", "MUITO MESMO"], "loveletter": ["QUE", "SAUDADE"], "rose": ["PRA", "VOCÊ"], "moonlove": ["Boa noite", "meu amor"]},
        "hi": {"heartsay": ["आई लव", "यू"], "bear": ["तुम मेरी", "जान हो"], "lovecat": ["miss you", "BAHUT SAARA"], "loveletter": ["याद आ", "रही है"], "rose": ["ये फूल", "तुम्हारे लिए"], "moonlove": ["शुभ रात्रि", "जान"]},
        "id": {"heartsay": ["AKU SAYANG", "KAMU"], "bear": ["KANGEN", "NIH"], "lovecat": ["sayang kamu", "SEBANYAK INI"], "loveletter": ["RINDU", "KAMU"], "rose": ["BUAT", "KAMU"], "moonlove": ["Selamat tidur", "sayang"]},
    },
}
# photo (tools/memes.json): what is on it, a line break is "/"
PHOTO = {
    "ramadan": {
        "en": {"uth-jaa": "SUHOOR!", "gang": "TO IFTAR!", "soch-le": "IFTAR YET?", "aaj-nahi-yaar": "AFTER/SUHOOR", "raat-bhar-jaaga": "AWAKE/TILL SUHOOR"},
        "ar": {"uth-jaa": "سحووور!", "gang": "يلا على/الفطور!", "soch-le": "أذّن ولا/لسا؟", "aaj-nahi-yaar": "بعد السحور", "raat-bhar-jaaga": "سهران/للسحور"},
        "id": {"uth-jaa": "SAHUUUR!", "gang": "AYO/BUKBER!", "soch-le": "UDAH/MAGHRIB?", "aaj-nahi-yaar": "HABIS/SAHUR", "raat-bhar-jaaga": "BEGADANG/SAMPAI SAHUR"},
        "tr": {"uth-jaa": "SAHUUUR!", "gang": "HAYDİ/İFTARA!", "soch-le": "EZAN/OKUNDU MU?", "aaj-nahi-yaar": "SAHURDAN/SONRA", "raat-bhar-jaaga": "SAHURA KADAR/UYUMAK YOK"},
        "ur": {"uth-jaa": "سحری!", "gang": "چلو/افطاری پر!", "soch-le": "اذان/ہوئی کیا؟", "aaj-nahi-yaar": "سحری کے/بعد", "raat-bhar-jaaga": "سحری تک/جاگنا ہے"},
    },
    "eid": {
        "en": {"gang": "EID WITH/THE GANG", "main-chala": "OFF TO/GRANDMA'S", "nahiii": "NO MORE/FOOD!", "soch-le": "EIDI?"},
        "ar": {"gang": "العيد/مع الشلّة", "main-chala": "رايح عند/تيتا", "nahiii": "شبعت/خلاص!", "soch-le": "والعيدية؟"},
        "id": {"gang": "MUDIK,/YUK!", "main-chala": "OTW/KAMPUNG", "nahiii": "KENYANG/BANGET!", "soch-le": "THR?"},
        "tr": {"gang": "BAYRAMA/GELDİK!", "main-chala": "BABAANNEME/GİDİYORUM", "nahiii": "BAKLAVA/DAHA MI?!", "soch-le": "HARÇLIK?"},
        "ur": {"gang": "چلو،/عید ملنے!", "main-chala": "نانی کے/گھر چلا", "nahiii": "بس، اور/نہیں!", "soch-le": "عیدی؟"},
    },
    "love": {
        "en": {"jaan-hai-tu": "MY FAVOURITE/PERSON", "soch-le": "THINKING/OF YOU", "dekh-lunga": "TEXT ME/BACK", "aaj-nahi-yaar": "DREAMING/OF YOU", "gang": "SINGLE/AND FINE"},
        "es": {"jaan-hai-tu": "MI PERSONA/FAVORITA", "soch-le": "PENSANDO/EN TI", "dekh-lunga": "CONTÉSTAME", "aaj-nahi-yaar": "SOÑANDO/CONTIGO", "gang": "SOLTEROS/Y FELICES"},
        "pt": {"jaan-hai-tu": "MINHA PESSOA/FAVORITA", "soch-le": "PENSANDO/EM VOCÊ", "dekh-lunga": "ME RESPONDE", "aaj-nahi-yaar": "SONHANDO/COM VOCÊ", "gang": "SOLTEIROS/E FELIZES"},
        "hi": {"jaan-hai-tu": "MERI JAAN", "soch-le": "TERI YAAD/AA RAHI HAI", "dekh-lunga": "REPLY TO/KAR DE", "aaj-nahi-yaar": "SAPNE MEIN/TUM", "gang": "SINGLE/AUR KHUSH"},
        "id": {"jaan-hai-tu": "ORANG/FAVORITKU", "soch-le": "KEPIKIRAN/KAMU", "dekh-lunga": "BALES/DONG", "aaj-nahi-yaar": "MIMPIIN/KAMU", "gang": "JOMBLO/BAHAGIA"},
    },
}
EMOJI = {"ramadan": ["🌙", "🕌"], "eid": ["🌙", "🎉"], "love": ["❤️", "🥰"]}


def drawn(season, lang):
    """[(file, drawing, lines)]"""
    return [(f"{season}-{art}-{lang}", art, lines) for art, lines in DRAWN[season][lang].items()]


if __name__ == "__main__":
    out = Path(__file__).resolve().parent.parent / "store-listing/season-stickers.json"
    all_ = [{"file": f, "art": a, "words": w, "cat": s} for s in DRAWN for l in DRAWN[s] for f, a, w in drawn(s, l)]
    out.write_text(json.dumps(all_, ensure_ascii=False, indent=1) + "\n", encoding="utf-8", newline="\n")
    print(len(all_), "drawn,", sum(len(p) for s in PHOTO.values() for p in s.values()), "on photos")
