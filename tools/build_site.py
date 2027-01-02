"""
Builds the Sticker Search website (GitHub Pages) into site/.

Every page shares one header, footer and stylesheet; each has its own title, description,
canonical URL, social-share tags and structured data, so search engines, AI assistants and link
previews describe it properly. Every feature of the app has a page of its own, linked from the
home page, the features page and the footer, so all of them can be found and indexed.

Run from the repository root:

    python tools/build_site.py

The pictures in site/assets/app and site/assets/stk come from store-listing/render-site.mjs.
"""
import html as htmllib
import json
import os
import re
from pathlib import Path
from urllib.parse import quote

from release import APK_VERSION, VERSION, since, since_any
from sound_pages import NAMES as SOUND_NAMES, ORDER as SOUND_ORDER, SOUNDS
from sticker_pages import HUB, MAKER, NEW_YEAR, SEND
from meme_pages import DESI, DRAWN, FUN, IN_APP, MORNING, NIGHT, SEND_AR, SHOWS, said
from meme_words import DAY, FUNNY, PHOTO, YEAR
import more_languages as more_l
from find_pages import FIND
from season_pages import SEASONS, SHOWS as SEASON_SHOWS
from season_words import drawn

# 1 January 2027, with version 0.9: five more languages.
SOUNDS.update(more_l.SOUNDS)
SOUND_NAMES.update(more_l.NAMES)
SEND.update({l: {**SEND["en"], **w} for l, w in more_l.SEND.items()})
SHOWS.update(more_l.SHOWS)
# The older download pages have the animals too now; every "22" on them was the number of stickers.
for _l, (_n, _animals, _app) in more_l.MORE.items():
    _g = SOUNDS[_l]
    for _k in ("title", "desc", "h1", "lead", "app_h"):
        _g[_k] = re.sub(r"\b22\b", str(_n), _g[_k])
    for _k in ("teaser", "card"):
        _g[_k] = tuple(re.sub(r"\b22\b", str(_n), x) for x in _g[_k])
    _g["app"], _g["packs"] = _app, {"funny": _animals, **_g["packs"]}

ROOT = Path(__file__).resolve().parent.parent
SITE = ROOT / "site"
# SITE_BASE lets the pages be previewed locally; the default is where GitHub Pages serves them.
# The site has its own hostname since 2026-12-10, so Google takes its name and logo from its own home
# page. GitHub 301-redirects the old krisgarg25.github.io/whatsapp-sticker-search/ addresses here.
BASE = os.environ.get("SITE_BASE", "https://stickersearch.krisgarg.in/")
LIVE = "https://stickersearch.krisgarg.in/"
HOST = LIVE
REPO = "https://github.com/krisgarg25/whatsapp-sticker-search"
UPDATED = "2026-12-07"
UPDATED_TEXT = "7 December 2026"
PUBLISHED = "2026-12-02"
# Pages changed since UPDATED, with the day they changed: their byline, structured data and sitemap
# entry say so, and the rest keep their own date rather than all looking freshly edited.
REVISED = {
    "whatsapp-sticker-packs-and-favourites/": "2026-12-10",
    # 24 Dec 2026: the app is public on Google Play; free stickers and the online sticker maker.
    # 25 Dec 2026: version 0.5 is out.
    **{p: "2026-12-25" for p in ["send-stickers-with-any-keyboard/", "make-whatsapp-sticker-pack/"]},
    # 26 Dec 2026: version 0.6, with optional ads.
    **{p: "2026-12-26" for p in ["faq/", "how-it-works/"]},
    # 31 Dec 2026: the privacy policy says how 0.9 will look for new versions.
    "privacy/": "2027-01-02",
    # 31 Dec 2026: version 0.8 is on Google Play.
    **{p: "2026-12-31" for p in ["", "changelog/", "download/", "features/"]},
    # 25 Dec 2026: sound stickers to hear and download, in six languages, and a taste of them on each sound guide.
    "sound-stickers/": "2026-12-30",
    "es/stickers-con-audio/": "2026-12-25",
    "pt/figurinhas-com-som/": "2026-12-25",
    "hi/whatsapp-sound-sticker/": "2026-12-25",
    "id/stiker-suara-whatsapp/": "2026-12-30",
    "ar/mulsaqat-sawtiya-whatsapp/": "2026-12-30",
    **{g["path"]: "2026-12-25" for g in SOUNDS.values()},
    **{p: "2026-12-24" for p in (g["path"] for g in MAKER.values())},
    # 30 Dec 2026: photo stickers with captions in each language, and pages for the funny, desi and good morning ones.
    **{p: "2026-12-30" for p in ["stickers/", "search-whatsapp-stickers/", "find-favourite-stickers-whatsapp/", "whatsapp-sticker-packs-and-favourites/",
                                 *(g["path"] for d in (NEW_YEAR, FUN, DESI, MORNING) for g in d.values())]},
    # 1 Jan 2027: version 0.9, pages for Ramadan, Eid and love, five more languages, and a guide to finding stickers in five.
    **{p: "2027-01-01" for p in ["", "changelog/", "download/", "features/", "faq/", "stickers/", "sound-stickers/", "search-whatsapp-stickers/", "search-stickers-by-text/", "find-stickers-by-picture/",
                                 "best-whatsapp-sticker-apps/", "find-old-whatsapp-stickers/", "find-this-sticker/", *(g["path"] for g in SOUNDS.values()), *(g["path"] for g in FIND.values()), *(g["path"] for d in SEASONS.values() for g in d.values())]},
    # 2 Jan 2027: search first: what people type when they look for a sticker, and three new guides for it.
    **{p: "2027-01-02" for p in ["", "features/", "faq/", "search-whatsapp-stickers/", "search-stickers-by-text/", "find-stickers-by-picture/", "organise-whatsapp-stickers/", "find-favourite-stickers-whatsapp/",
                                 "find-old-whatsapp-stickers/", "best-whatsapp-sticker-apps/", "offline-sticker-search/", "find-stickers-in-whatsapp-chat/", "whatsapp-saved-stickers-disappeared/",
                                 *(FIND[l]["path"] for l in ("es", "pt", "id", "hi"))]},
}
# Pages first published after the site was, with their own date.
FIRST_PUBLISHED = {
    "es/stickers-con-audio/": "2026-12-10", "pt/figurinhas-com-som/": "2026-12-10",
    "hi/whatsapp-sound-sticker/": "2026-12-14", "id/stiker-suara-whatsapp/": "2026-12-14", "ar/mulsaqat-sawtiya-whatsapp/": "2026-12-14",
    "make-whatsapp-sticker-pack/": "2026-12-25",
    **{p: "2027-01-02" for p in ["offline-sticker-search/", "find-stickers-in-whatsapp-chat/", "whatsapp-saved-stickers-disappeared/"]},
    **{g["path"]: "2027-01-01" if l in more_l.SOUNDS else "2026-12-25" for l, g in SOUNDS.items()},
    **{p: "2027-01-01" for p in ["best-whatsapp-sticker-apps/", "find-old-whatsapp-stickers/", "find-this-sticker/", *(g["path"] for g in FIND.values()), *(g["path"] for d in SEASONS.values() for g in d.values())]},
    **{p: "2026-12-24" for p in ["stickers/", *(g["path"] for g in NEW_YEAR.values()), *(g["path"] for g in MAKER.values())]},
    **{g["path"]: "2026-12-30" for d in (FUN, DESI, MORNING) for g in d.values()},
}
MONTHS = {"en": ["January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December"],
          "es": ["enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre"],
          "pt": ["janeiro", "fevereiro", "março", "abril", "maio", "junho", "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"],
          "hi": ["जनवरी", "फ़रवरी", "मार्च", "अप्रैल", "मई", "जून", "जुलाई", "अगस्त", "सितंबर", "अक्टूबर", "नवंबर", "दिसंबर"],
          "id": ["Januari", "Februari", "Maret", "April", "Mei", "Juni", "Juli", "Agustus", "September", "Oktober", "November", "Desember"],
          "ar": ["يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو", "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"]}
MONTHS.update(more_l.MONTHS)
RTL = {"ar", "ur"}


def updated(path):
    return REVISED.get(path, UPDATED)


def day_text(day, lang="en"):
    y, m, d = (int(x) for x in day.split("-"))
    return f"{d} de {MONTHS[lang][m - 1]} de {y}" if lang in ("es", "pt") else f"{d} {MONTHS[lang][m - 1]} {y}"


def iso(day):
    """A date as the full ISO 8601 time Google asks for in structured data (India time)."""
    return f"{day}T09:00:00+05:30"


# One WebSite node on every page. Google takes the site name from the host's home page; repeating it
# everywhere keeps every signal in agreement (on github.io the results said "GitHub Pages documentation").
SITE_NAME = "Sticker Search"
SITE_NODE = {"@type": "WebSite", "@id": HOST + "#website", "name": SITE_NAME,
             "alternateName": ["Sticker Search for WhatsApp", "WhatsApp Sticker Search"], "url": HOST}
APK64 = f"{REPO}/releases/download/v{APK_VERSION}/StickerSearch-{APK_VERSION}-arm64.apk"
APK32 = f"{REPO}/releases/download/v{APK_VERSION}/StickerSearch-{APK_VERSION}-arm32.apk"
RELEASES = f"{REPO}/releases/latest"
PLAY = "https://play.google.com/store/apps/details?id=app.stickerfind"


def play(place):
    """The Play Store listing, labelled with the page and the button, for Play Console's acquisition report.

    page() swaps __PAGE__ for the page's own name.
    """
    return PLAY + "&amp;referrer=" + quote(f"utm_source=website&utm_medium={place}&utm_campaign=", safe="") + "__PAGE__"


# IndexNow: a key the site publishes, so Bing, Yandex, Naver, Seznam and Yep accept its URL pings.
INDEXNOW_KEY = "5f2c8e7a41b94d0f9a3e6c1b7d8f2a40"

AUTHOR = {"@type": "Person", "@id": LIVE + "#kris", "name": "Kris Garg", "url": "https://github.com/krisgarg25",
          "sameAs": ["https://github.com/krisgarg25"], "jobTitle": "Android developer, maker of Sticker Search"}
# Pictures on the site are the app's own screens and sticker art, under the project's MIT licence.
IMAGE_RIGHTS = {"creator": {"@type": "Person", "@id": LIVE + "#kris", "name": "Kris Garg"}, "creditText": "Sticker Search", "copyrightNotice": "Kris Garg",
                "license": f"{REPO}/blob/main/LICENSE", "acquireLicensePage": LIVE + "faq/#images"}

# Screens are saved under names that say what they show (keep in step with store-listing/src/site-art.js).
SCREEN_FILE = {
    "search-in-chat": "whatsapp-sticker-search-in-chat", "words-on-it": "search-whatsapp-stickers-by-text",
    "hindi": "search-hindi-whatsapp-stickers", "describe-it": "find-whatsapp-sticker-by-describing-it",
    "faces": "whatsapp-stickers-grouped-by-face", "keyboard": "find-sticker-in-text-selection-menu-gboard",
    "maker": "whatsapp-sound-sticker-maker", "sounds-tab": "sound-stickers-tab",
    "animated": "animated-whatsapp-stickers", "sound-group": "whatsapp-sound-stickers-from-chats",
    "groups": "whatsapp-stickers-sorted-into-groups", "settings": "fit-stickers-to-whatsapp-512-rules",
    "privacy": "sticker-search-privacy-offline",
}


def shot(name):
    return f"assets/app/{SCREEN_FILE[name]}.webp"


# What each sample sticker shows, for alt text (image search reads it; screen readers say it).
STK_ALT = {
    "goodNight": "Good night sticker with a moon", "catNight": "Sleepy cat good night sticker", "shubhRatri": "Shubh ratri (शुभ रात्रि) Hindi good night sticker",
    "goodNightStars": "Good night sticker with stars", "faceNight": "Sleepy emoji good night sticker", "arjunNight": "Yawning man good night sticker",
    "moon": "Moon and stars sticker", "catSleep": "Sleeping cat sticker", "dogSleep": "Sleeping dog sticker", "faceSleep": "Sleeping emoji sticker",
    "catCry": "Crying cat sticker", "catSob": "Sobbing cat sticker", "catWhy": "Crying cat sticker that says whyyy", "catCryGrey": "Crying grey cat sticker",
    "dogSad": "Sad dog sticker", "catShock": "Shocked cat sticker", "catSmug": "Smug cat sticker", "happyBirthday": "Happy birthday sticker with confetti",
    "cakeHbd": "Birthday cake sticker that says happy birthday", "balloonsHbd": "HBD balloons sticker", "catParty": "Party cat sticker",
    "riyaBday": "Birthday photo sticker that says hbd", "gift": "Gift box sticker", "cake": "Birthday cake sticker", "balloons": "Balloons sticker",
    "dogParty": "Party dog sticker", "faceParty": "Party emoji sticker", "kyaBaat": "Kya baat hai Hindi sticker", "bahutBadhiya": "Bahut badhiya (बहुत बढ़िया) Hindi sticker",
    "areWah": "Are wah (अरे वाह) Hindi sticker", "arjunBhai": "Bhai sticker of a man in sunglasses", "lol": "LOL sticker", "haha": "Haha laughing sticker",
    "kabirLol": "Laughing man photo sticker", "faceLaugh": "Laughing emoji sticker", "okBye": "Ok bye sticker", "thanks": "Thank you sticker with a heart",
    "nope": "Nope sticker with a stop sign", "chai": "Glass of chai sticker", "chaiText": "Chai sticker", "samosa": "Samosa sticker", "pizza": "Pizza sticker",
    "thumb": "Thumbs up sticker", "riyaOk": "Thumbs up photo sticker of a woman winking", "heart": "Heart sticker", "fire": "Fire sticker",
    "goodMorning": "Good morning sticker with the sun", "dogHappy": "Happy dog sticker", "dogCool": "Dog in sunglasses sticker", "catLove": "Cat with heart eyes sticker",
    "faceLove": "Heart eyes emoji sticker", "faceCool": "Cool emoji sticker with sunglasses", "riyaOmg": "OMG photo sticker of a shocked woman",
    "aaah": "Screaming aaah sound sticker", "micLoud": "Microphone hello sound sticker", "speaker": "Speaker sticker for sound stickers", "lock": "Padlock sticker",
    "star": "Star sticker",
}

ICON = {
    "download": '<svg viewBox="0 0 24 24" aria-hidden="true"><path fill="currentColor" d="M19 9h-4V3H9v6H5l7 7 7-7zM5 18v2h14v-2H5z"/></svg>',
    "play": '<svg viewBox="0 0 24 24" aria-hidden="true"><path fill="currentColor" d="M4 2.6v18.8c0 .5.5.8.9.5l15.6-9.4c.4-.2.4-.8 0-1L4.9 2.1c-.4-.3-.9 0-.9.5z"/></svg>',
    "send": '<svg viewBox="0 0 24 24" aria-hidden="true"><path fill="currentColor" d="M2 21l21-9L2 3v7l15 2-15 2z"/></svg>',
    "github": '<svg viewBox="0 0 24 24" aria-hidden="true"><path fill="currentColor" d="M12 2a10 10 0 0 0-3.16 19.49c.5.09.68-.22.68-.48v-1.7c-2.78.6-3.37-1.34-3.37-1.34-.45-1.16-1.11-1.47-1.11-1.47-.91-.62.07-.6.07-.6 1 .07 1.53 1.03 1.53 1.03.9 1.52 2.34 1.08 2.91.83.09-.65.35-1.09.63-1.34-2.22-.25-4.55-1.11-4.55-4.94 0-1.09.39-1.98 1.03-2.68-.1-.25-.45-1.27.1-2.65 0 0 .84-.27 2.75 1.02a9.6 9.6 0 0 1 5 0c1.91-1.29 2.75-1.02 2.75-1.02.55 1.38.2 2.4.1 2.65.64.7 1.03 1.59 1.03 2.68 0 3.84-2.34 4.68-4.57 4.93.36.31.68.92.68 1.85v2.74c0 .27.18.58.69.48A10 10 0 0 0 12 2z"/></svg>',
    "search": '<svg viewBox="0 0 24 24" aria-hidden="true"><path fill="currentColor" d="M15.5 14h-.79l-.28-.27A6.47 6.47 0 0 0 16 9.5 6.5 6.5 0 1 0 9.5 16c1.61 0 3.09-.59 4.23-1.57l.27.28v.79l5 4.99L20.49 19l-4.99-5zm-6 0C7.01 14 5 11.99 5 9.5S7.01 5 9.5 5 14 7.01 14 9.5 11.99 14 9.5 14z"/></svg>',
    "star": '<svg viewBox="0 0 24 24" aria-hidden="true"><path fill="currentColor" d="M12 17.27 18.18 21l-1.64-7.03L22 9.24l-7.19-.61L12 2 9.19 8.63 2 9.24l5.46 4.73L5.82 21z"/></svg>',
    "volume": '<svg viewBox="0 0 24 24" aria-hidden="true"><path fill="currentColor" d="M3 9v6h4l5 5V4L7 9H3zm13.5 3A4.5 4.5 0 0 0 14 7.97v8.05c1.48-.73 2.5-2.25 2.5-4.02z"/></svg>',
}


def esc(s):
    return htmllib.escape(s, quote=True)


def strip_tags(s):
    return re.sub(r"\s+", " ", re.sub("<[^>]+>", "", s)).strip()


def screen(name, alt, eager=False, cls=""):
    load = 'fetchpriority="high"' if eager else 'loading="lazy"'
    return (f'<div class="screen-shot {cls}"><img src="{BASE}{shot(name)}" width="720" height="1560" '
            f'alt="{esc(alt)}" {load} decoding="async"></div>')


def stk(id_, alt="", size=96, cls="", eager=False):
    """A sticker. alt=None means 'describe it' (from STK_ALT); the default "" keeps decorative ones silent."""
    if alt is None:
        alt = STK_ALT.get(id_, "")
    load = "" if eager else ' loading="lazy"'
    return f'<img class="{cls}" src="{BASE}assets/stk/{id_}.webp" width="{size}" height="{size}" alt="{esc(alt)}"{load} decoding="async">'


# ------------------------------------------------------------------------------------------
# Every page, in one list: the nav, the footer, the features page and the sitemap read it.
# ------------------------------------------------------------------------------------------

FEATURES = [
    # path, short name, one line, sticker shown next to it, footer column
    ("search-whatsapp-stickers/", "Search your WhatsApp stickers", "Set it up once, then find any sticker from inside a chat.", "happyBirthday", "Search"),
    ("search-stickers-by-text/", "Search by the words on a sticker", "English and Hindi lettering, Hindi typed in English letters too.", "kyaBaat", "Search"),
    ("find-stickers-by-picture/", "Find a sticker by describing it", "Type crying cat or chai: on-device AI finds stickers with no words.", "catCry", "Search"),
    ("find-stickers-by-face/", "Find stickers by face", "Stickers grouped by who is in them. Name a friend once.", "riyaOk", "Search"),
    ("sound-stickers/", "Make WhatsApp sound stickers", "A photo or sticker plus your voice, a song or a video's sound.", "speaker", "Make and send"),
    ("send-stickers-with-any-keyboard/", "Send stickers with any keyboard", "Select a word, choose Find sticker. Gboard, Samsung, SwiftKey.", "okBye", "Make and send"),
    *since("0.5", [("make-whatsapp-sticker-pack/", "Make your own WhatsApp sticker pack", "Pick the stickers you like, or all of one friend's, and give them a tab of their own.", "gift", "Make and send")], []),
    ("fix-frozen-animated-stickers/", "Fix frozen animated stickers", "WhatsApp's 512 × 512 and 500 KB rules, and how stickers are fitted.", "catParty", "Make and send"),
    ("whatsapp-sticker-packs-and-favourites/", "Where WhatsApp stores stickers", "Every sticker folder on Android, Backup Excluded Stickers and packs.", since("0.5", "star", "gift"), "Make and send"),
    ("organise-whatsapp-stickers/", "WhatsApp sticker organiser", "Groups that make themselves, tags, and WhatsApp's own sorting tools.", "dogCool", "Search"),
    ("privacy/", "Private and offline", since("0.6", "Your stickers never leave the phone, and ads are optional.", "No internet permission, so nothing can leave the phone."), "lock", "Project"),
]
# Guides that answer what people search for about WhatsApp stickers, beyond the app's own features.
GUIDES = [
    ("offline-sticker-search/", "Offline search, no cloud", "Text, picture and face search that runs on your phone, and how to check it.", "lock", "Search"),
    ("find-stickers-in-whatsapp-chat/", "Find stickers in a chat or group", "By date, by a message next to it, or from every chat at once.", "goodNight", "Search"),
    ("whatsapp-saved-stickers-disappeared/", "Saved stickers disappeared", "Why they vanish, what brings them back, and what doesn't.", "catWhy", "Search"),
    ("find-old-whatsapp-stickers/", "Find an old sticker", "One from years ago, when you remember the sticker but not the chat.", "catShock", "Search"),
    ("find-this-sticker/", "Find this sticker", "Which pack a sticker is from, and how to get it.", "thumb", "Search"),
    ("find-favourite-stickers-whatsapp/", "Find favourite stickers in WhatsApp", "The star tab, adding and removing favourites, and keeping them.", "heart", "Search"),
    ("whatsapp-sticker-size-requirements/", "WhatsApp sticker size and format", "512 × 512 WebP, 100 KB still, 500 KB animated: every rule in one table.", "star", "Make and send"),
]
# Things to use on the site itself, with no app: free stickers, and a sticker maker in the browser.
STICKER_PAGES = [
    ("stickers/", "Free WhatsApp stickers", "Original stickers to tap and send: good morning, good night, birthday, Hindi.", "heart", "Free stickers"),
    ("stickers/love/", "Love and Valentine's stickers", "Be my valentine, miss you, and one for everybody happily single.", "heart", "Free stickers"),
    ("stickers/ramadan/", "Ramadan stickers", "Ramadan Kareem, suhoor and iftar, for the month that starts around 8 February 2027.", "moon", "Free stickers"),
    ("stickers/eid-mubarak/", "Eid Mubarak stickers", "Crescents, sweets and a cat with a question about Eidi.", "star", "Free stickers"),
    ("sound-stickers/download/", "Sound stickers to download", "42 stickers with sound: hear them, then save the picture and the MP3.", "speaker", "Free stickers"),
    ("stickers/funny/", "Funny stickers with sound", "20 animals who have had enough, each with a sound of its own.", "faceLaugh", "Free stickers"),
    ("stickers/desi-memes/", "Desi meme stickers", "Sir, network issue hai: 35 Hinglish memes with sound.", "kyaBaat", "Free stickers"),
    ("stickers/good-morning/", "Good morning and good night stickers", "A rooster, coffee and sleepy cats, for the first and last message of the day.", "moon", "Free stickers"),
    ("stickers/happy-new-year/", "Happy New Year 2027 stickers", "Fireworks, countdowns and cats, in English and Hindi.", "faceParty", "Free stickers"),
    ("whatsapp-sticker-maker/", "WhatsApp sticker maker online", "Turn a photo into a sticker in your browser. Nothing is uploaded.", "catLove", "Free stickers"),
]
PROJECT = [
    ("best-whatsapp-sticker-apps/", "WhatsApp sticker apps compared", "Which app to use for which job, ours included.", "thumb"),
    ("download/", "Download Sticker Search", "On Google Play, or as an APK, for Android 10 and newer.", "gift"),
    ("how-it-works/", "How it works", "The on-device models and the rules behind every step.", "star"),
    ("faq/", "Questions and answers", "Everything people ask about the app and WhatsApp stickers.", "thumb"),
    ("changelog/", "What's new", "What changed in each version.", "fire"),
]
NAV = [("search-whatsapp-stickers/", "Find a sticker"), ("stickers/", "Free stickers"), ("whatsapp-sticker-maker/", "Sticker maker"), ("sound-stickers/", "Sound stickers"), ("features/", "The app"), ("faq/", "FAQ")]

BUILT = []  # (path, [image URLs]) for the sitemap
CARDS = []  # share pictures for store-listing/render-cards.mjs to draw
FULLTEXT = []  # (url, page as plain text) for llms-full.txt


def to_text(body):
    """A page's main content as plain Markdown-ish text, for AI assistants (llms-full.txt)."""
    t = re.sub(r"<(script|style)\b.*?</\1>", "", body, flags=re.S)
    for cls in ('aside', 'section class="close"', 'section class="related"', 'nav class="crumbs"', 'nav class="toc"'):
        tag = cls.split()[0]
        t = re.sub(rf"<{cls}.*?</{tag}>", "", t, flags=re.S)
    t = re.sub(r'<div class="demo".*?<p class="demo-status"[^>]*>.*?</p>\s*</div>', "", t, flags=re.S)
    t = re.sub(r"</strong><span>", ": ", t)
    t = re.sub(r"</a>\s*<a ", "</a>\n- <a ", t)
    t = re.sub(r"<h1[^>]*>", "\n# ", t)
    t = re.sub(r"<h2[^>]*>", "\n\n## ", t)
    t = re.sub(r"<h3[^>]*>", "\n\n### ", t)
    t = re.sub(r"<summary>", "\n\nQ: ", t)
    t = re.sub(r"</summary><p>", "\nA: ", t)
    t = re.sub(r"<li[^>]*>", "\n- ", t)
    t = re.sub(r"<tr[^>]*>", "\n| ", t)
    t = re.sub(r"</t[dh]>", " | ", t)
    t = re.sub(r"<strong>The short answer</strong>", "Short answer: ", t)
    t = re.sub(r'<(p|figcaption|div class="answer")[^>]*>', "\n\n", t)
    t = htmllib.unescape(re.sub(r"<[^>]+>", "", t))
    t = re.sub(r"[ \t]+", " ", t)
    t = re.sub(r"\n[ \t]+", "\n", t)
    return re.sub(r"\n{3,}", "\n\n", t).strip()


CARD_W, CARD_H = 1200, 675  # 16:9, what Google Discover, link previews and article results prefer


def slug_of(path):
    return path.strip("/").replace(".html", "").replace("/", "-") or "home"


def image_object(url, caption, w, h):
    return {"@type": "ImageObject", "@id": url, "url": url, "contentUrl": url, "width": w, "height": h,
            "caption": caption, **IMAGE_RIGHTS}


# The words around a page (header, footer, byline) in each language a page is written in.
CHROME = {
    "en": {"locale": "en_US", "skip": "Skip to content", "star_label": "Star Sticker Search on GitHub", "star": "Star", "download": "Get the app",
           "blurb": "A free, open-source WhatsApp sticker finder and sound sticker maker for Android. Everything runs on your phone.",
           "star_line": f'<a href="{REPO}">Star it on GitHub</a> if it helps you; it is how people find it.',
           "fine": f'Sticker Search is an independent app by <a href="https://github.com/krisgarg25">Kris Garg</a>. It is not affiliated with, sponsored by or endorsed by WhatsApp or Meta. WhatsApp is a trademark of its owner. Code released under the MIT licence.',
           "by": "By", "maker": "maker of Sticker Search", "updated": "Updated", "get_app": "Get the app", "keep_reading": "Keep reading",
           "close_title": "Get Sticker Search", "close_text": since("0.6", "Free and open source, for Android 10 and newer. No account, and ads are optional.", "Free and open source, for Android 10 and newer. No account, no ads, no internet permission."),
           "play": "Get it on Google Play", "star_btn": "Star on GitHub", "close_note": f'Prefer an APK? <a href="{BASE}download/">Download it here</a>. If the app helps you, a rating on Google Play or a star on GitHub helps other people find it.',
           "home": "Home"},
    "es": {"locale": "es_ES", "skip": "Ir al contenido", "star_label": "Dar una estrella a Sticker Search en GitHub", "star": "Estrella", "download": "Descargar",
           "blurb": "Buscador de stickers de WhatsApp y creador de stickers con audio, gratis y de código abierto, para Android. Todo funciona en tu teléfono.",
           "star_line": f'Si te sirve, <a href="{REPO}">dale una estrella en GitHub</a>: así lo encuentra más gente.',
           "fine": f'Sticker Search es una app independiente de <a href="https://github.com/krisgarg25">Kris Garg</a>. No está afiliada a WhatsApp ni a Meta, ni cuenta con su patrocinio o aprobación. WhatsApp es una marca de su propietario. Código con licencia MIT.',
           "by": "Por", "maker": "creador de Sticker Search", "updated": "Actualizado el", "get_app": "Descargar la app", "keep_reading": "Sigue leyendo",
           "close_title": "Haz tu primer sticker con audio", "close_text": "Sticker Search es gratis, de código abierto y funciona sin internet en Android 10 o superior. La app está en inglés.",
           "play": "Descargar en Google Play", "star_btn": "Estrella en GitHub", "close_note": f'¿Te gusta? Una estrella en GitHub ayuda a que otros la encuentren. <a href="{BASE}download/">Ayuda para instalar (en inglés)</a>',
           "home": "Inicio"},
    "pt": {"locale": "pt_BR", "skip": "Ir para o conteúdo", "star_label": "Dar uma estrela ao Sticker Search no GitHub", "star": "Estrela", "download": "Baixar",
           "blurb": "Buscador de figurinhas do WhatsApp e criador de figurinhas com som, grátis e de código aberto, para Android. Tudo roda no seu celular.",
           "star_line": f'Se ajudou, <a href="{REPO}">dê uma estrela no GitHub</a>: é assim que mais gente encontra o app.',
           "fine": f'Sticker Search é um app independente de <a href="https://github.com/krisgarg25">Kris Garg</a>. Não é afiliado, patrocinado nem aprovado pelo WhatsApp ou pela Meta. WhatsApp é marca do seu proprietário. Código sob licença MIT.',
           "by": "Por", "maker": "criador do Sticker Search", "updated": "Atualizado em", "get_app": "Baixar o app", "keep_reading": "Continue lendo",
           "close_title": "Faça sua primeira figurinha com som", "close_text": "O Sticker Search é grátis, de código aberto e funciona sem internet no Android 10 ou mais novo. O app está em inglês.",
           "play": "Baixar no Google Play", "star_btn": "Estrela no GitHub", "close_note": f'Gostou? Uma estrela no GitHub ajuda outras pessoas a encontrar o app. <a href="{BASE}download/">Ajuda para instalar (em inglês)</a>',
           "home": "Início"},
    "hi": {"locale": "hi_IN", "skip": "सीधे लेख पर जाएँ", "star_label": "GitHub पर Sticker Search को स्टार दें", "star": "स्टार", "download": "डाउनलोड",
           "blurb": "Android के लिए मुफ़्त और ओपन-सोर्स WhatsApp स्टिकर सर्च और साउंड स्टिकर मेकर। सब कुछ आपके फ़ोन पर ही चलता है।",
           "star_line": f'काम आया हो तो <a href="{REPO}">GitHub पर स्टार दें</a>: इसी से और लोग इसे ढूँढ पाते हैं।',
           "fine": f'Sticker Search, <a href="https://github.com/krisgarg25">Kris Garg</a> का एक स्वतंत्र ऐप है। इसका WhatsApp या Meta से कोई संबंध नहीं है, न ही उनका प्रायोजन या समर्थन। WhatsApp अपने मालिक का ट्रेडमार्क है। कोड MIT लाइसेंस के तहत है।',
           "by": "लेखक", "maker": "Sticker Search के निर्माता", "updated": "अपडेट किया गया", "get_app": "ऐप पाएँ", "keep_reading": "आगे पढ़ें",
           "close_title": "अपना पहला साउंड स्टिकर बनाइए", "close_text": "Sticker Search मुफ़्त है, ओपन-सोर्स है और Android 10 या नए फ़ोन पर बिना इंटरनेट के चलता है। ऐप अंग्रेज़ी में है।",
           "play": "Google Play से पाएँ", "star_btn": "GitHub पर स्टार", "close_note": f'पसंद आया? GitHub पर एक स्टार से दूसरों को यह ऐप मिलता है। <a href="{BASE}download/">इंस्टॉल करने में मदद (अंग्रेज़ी में)</a>',
           "home": "होम"},
    "id": {"locale": "id_ID", "skip": "Langsung ke isi", "star_label": "Beri bintang Sticker Search di GitHub", "star": "Bintang", "download": "Unduh",
           "blurb": "Pencari stiker WhatsApp dan pembuat stiker suara untuk Android, gratis dan open source. Semuanya berjalan di ponselmu.",
           "star_line": f'Kalau bermanfaat, <a href="{REPO}">beri bintang di GitHub</a>: dari situlah orang lain menemukannya.',
           "fine": f'Sticker Search adalah aplikasi independen buatan <a href="https://github.com/krisgarg25">Kris Garg</a>. Tidak berafiliasi dengan, disponsori, atau didukung oleh WhatsApp atau Meta. WhatsApp adalah merek dagang pemiliknya. Kode berlisensi MIT.',
           "by": "Oleh", "maker": "pembuat Sticker Search", "updated": "Diperbarui", "get_app": "Unduh aplikasinya", "keep_reading": "Baca juga",
           "close_title": "Buat stiker suara pertamamu", "close_text": "Sticker Search gratis, open source, dan berjalan tanpa internet di Android 10 ke atas. Aplikasinya berbahasa Inggris.",
           "play": "Unduh di Google Play", "star_btn": "Bintang di GitHub", "close_note": f'Suka? Bintang di GitHub membantu orang lain menemukannya. <a href="{BASE}download/">Bantuan instalasi (bahasa Inggris)</a>',
           "home": "Beranda"},
    "ar": {"locale": "ar_AR", "skip": "انتقل إلى المحتوى", "star_label": "ضع نجمة لتطبيق Sticker Search على GitHub", "star": "نجمة", "download": "تنزيل",
           "blurb": "تطبيق مجاني ومفتوح المصدر لأندرويد للبحث في ملصقات واتساب وصنع الملصقات الصوتية. كل شيء يعمل على هاتفك.",
           "star_line": f'إذا أفادك، <a href="{REPO}">ضع له نجمة على GitHub</a>: هكذا يجده الآخرون.',
           "fine": f'Sticker Search تطبيق مستقل من تطوير <a href="https://github.com/krisgarg25">Kris Garg</a>، ولا يتبع واتساب أو Meta ولا يحظى برعايتهما أو اعتمادهما. واتساب علامة تجارية لمالكها. الشيفرة مرخّصة بموجب MIT.',
           "by": "بقلم", "maker": "مطوّر Sticker Search", "updated": "آخر تحديث", "get_app": "نزّل التطبيق", "keep_reading": "اقرأ أيضًا",
           "close_title": "اصنع أول ملصق صوتي لك", "close_text": "Sticker Search مجاني ومفتوح المصدر ويعمل دون إنترنت على أندرويد 10 أو أحدث. واجهة التطبيق بالإنجليزية.",
           "play": "التنزيل من Google Play", "star_btn": "نجمة على GitHub", "close_note": f'أعجبك؟ نجمة على GitHub تساعد الآخرين على إيجاده. <a href="{BASE}download/">مساعدة التثبيت (بالإنجليزية)</a>',
           "home": "الرئيسية"},
}
CHROME.update({l: {k: v.replace("{BASE}", BASE) for k, v in c.items()} for l, c in more_l.CHROME.items()})
# Pages written in more than one language, so each version can point to the others (hreflang).
# Search Console (Dec 2026): India, Indonesia, Malaysia, Spain and Latin America, Syria and Egypt bring
# most of the sound sticker guide's impressions, so it is written in each of their languages.
TRANSLATIONS = [{"en": "sound-stickers/", "es": "es/stickers-con-audio/", "pt": "pt/figurinhas-com-som/",
                 "hi": "hi/whatsapp-sound-sticker/", "id": "id/stiker-suara-whatsapp/", "ar": "ar/mulsaqat-sawtiya-whatsapp/"},
                {l: g["path"] for l, g in NEW_YEAR.items()}, {l: g["path"] for l, g in MAKER.items()}, {l: g["path"] for l, g in SOUNDS.items()},
                *({l: g["path"] for l, g in d.items()} for d in (FUN, DESI, MORNING, *SEASONS.values())),
                {"en": "search-whatsapp-stickers/", **{l: g["path"] for l, g in FIND.items()}}]
LANG_EN = {"es": "Spanish", "pt": "Portuguese", "hi": "Hindi", "id": "Indonesian", "ar": "Arabic", **more_l.LANG_EN}
LANG_NAMES = {"en": "English", "es": "Español", "pt": "Português", "hi": "हिन्दी", "id": "Bahasa Indonesia", "ar": "العربية", **more_l.LANG_NAMES}
# What each language's sound sticker guide is called, in that language (footer, related cards, llms.txt).
GUIDE_NAMES = {"es": "Stickers con audio en WhatsApp", "pt": "Figurinhas com som no WhatsApp", "hi": "WhatsApp साउंड स्टिकर",
               "id": "Stiker suara WhatsApp", "ar": "الملصقات الصوتية في واتساب"}
# Every page in each language, for that language's footer and "keep reading" cards.
LOCAL_PAGES = {l: [(d[l]["path"], d[l]["name"]) for d in (*SEASONS.values(), FIND) if l in d] + ([(TRANSLATIONS[0][l], GUIDE_NAMES[l])] if l in GUIDE_NAMES else [])
               + [(d[l]["path"], d[l]["name"]) for d in (SOUNDS, FUN, DESI, MORNING, NEW_YEAR, MAKER) if l in d] for l in LANG_NAMES if l != "en"}
SWITCH_TEXT = {"en": "This page in English", "es": "Esta página en español", "pt": "Esta página em português",
               "hi": "यह पेज हिन्दी में", "id": "Halaman ini dalam bahasa Indonesia", "ar": "هذه الصفحة بالعربية", **more_l.SWITCH}


def lang_switch(path):
    """Links to the other language versions of a page, each named in its own language."""
    few = len(alternates_for(path)) <= 6
    links = " · ".join(f'<a href="{BASE}{p}" hreflang="{l}" lang="{l}"{" dir=rtl" if l in RTL else ""}>{SWITCH_TEXT[l] if few else LANG_NAMES[l]}</a>'
                       for l, p in alternates_for(path).items() if p != path)
    return f'<p class="lang-switch">{links}</p>'


def alternates_for(path):
    for group in TRANSLATIONS:
        if path in group.values():
            return group
    return {}


# What the translated pages said while the app was only in English, and say since it isn't (0.9).
NOW_TRANSLATED = {
    'La app está en inglés; los nombres de los botones van entre paréntesis.': 'La app está en español.',
    'La app está en inglés.': 'La app está en español.',
    'Gratis para Android, en inglés.': 'Gratis para Android, en español.',
    'O app está em inglês; os nomes dos botões vão entre parênteses.': 'O app está em português.',
    'O app está em inglês.': 'O app está em português.',
    'Grátis para Android, em inglês.': 'Grátis para Android, em português.',
    'ऐप अंग्रेज़ी में है; बटनों के नाम कोष्ठक में दिए हैं।': 'ऐप हिन्दी और Hinglish दोनों में है।',
    'ऐप अंग्रेज़ी में है।': 'ऐप हिन्दी और Hinglish दोनों में है।',
    'Aplikasinya berbahasa Inggris; nama tombolnya ditulis dalam kurung.': 'Aplikasinya berbahasa Indonesia.',
    'Aplikasinya berbahasa Inggris.': 'Aplikasinya berbahasa Indonesia.',
    'Gratis untuk Android, berbahasa Inggris.': 'Gratis untuk Android, berbahasa Indonesia.',
    'واجهة التطبيق بالإنجليزية؛ أسماء الأزرار مكتوبة بين قوسين.': 'التطبيق متوفر بالعربية.',
    'واجهة التطبيق بالإنجليزية.': 'التطبيق متوفر بالعربية.',
    'مجاني لأندرويد، وواجهته بالإنجليزية.': 'مجاني لأندرويد، وبالعربية.',
}


def in_app(lang, x):
    """[x], a page or its structured data, with the app's buttons called what they are called in that language."""
    if lang == "en" or not since("0.9", True, False):
        return x
    if isinstance(x, (list, tuple)):
        return [in_app(lang, i) for i in x]
    if isinstance(x, dict):
        return {k: in_app(lang, v) for k, v in x.items()}
    if not isinstance(x, str):
        return x
    for old, new in NOW_TRANSLATED.items():
        x = x.replace(old, new)
    res = ROOT / "app/src/main/res"
    def names(folder):
        text = (res / folder / "strings_sound.xml").read_text(encoding="utf-8")
        return {n: re.search(f'<string name="{n}">(.*?)</string>', text)[1].replace("\\'", "'") for n in ("sounds_make", "pack_add", "pack_update", "pack_mine", "tab_sounds")}
    english, theirs = names("values"), names({"id": "values-in"}.get(lang, f"values-{lang}"))
    for n, name in english.items():
        # "Sounds" is an ordinary word; only a button's name in bold is surely the tab.
        x = x.replace(f"<strong>{name}</strong>", f"<strong>{theirs[n]}</strong>") if n == "tab_sounds" else x.replace(name, theirs[n])
    return x


def page(path, title, description, body, ld=(), current="", og_type="website", card=None, index=True, lang="en"):
    """Writes one page. card = (kicker, headline, screen name, [sticker ids]) for its share picture."""
    description, body, ld = in_app(lang, description), in_app(lang, body), in_app(lang, ld)
    url = LIVE + path
    slug = slug_of(path)
    c = in_app(lang, CHROME[lang])
    nav = "".join(
        f'<a href="{BASE}{p}"{" aria-current=page" if p == current else ""}>{n}</a>' for p, n in NAV
    ) if lang == "en" else "".join(
        f'<a href="{BASE}{p}" hreflang="{l}" lang="{l}"{" aria-current=page" if p == path else ""}>{n}</a>'
        for l, n in LANG_NAMES.items() if (p := alternates_for(path).get(l)))
    alts = alternates_for(path)
    hreflang = "".join(f'\n<link rel="alternate" hreflang="{l}" href="{LIVE}{p}">' for l, p in alts.items())
    if alts:
        hreflang += f'\n<link rel="alternate" hreflang="x-default" href="{LIVE}{alts["en"]}">'
    og_alt_locales = "".join(f'\n<meta property="og:locale:alternate" content="{CHROME[l]["locale"]}">' for l in alts if l != lang)
    # The page's own share picture, drawn by render-cards.mjs; the old shared one is the fallback.
    if card:
        kicker, headline, scr, stickers = card
        CARDS.append({"file": slug, "kicker": kicker, "title": headline, **({"wall": stickers} if scr is None else {"screen": shot(scr), "stickers": stickers})})
        og_image, og_alt = f"assets/cards/{slug}.jpg", f"{headline}: {kicker}"
        og_w, og_h = CARD_W, CARD_H
    else:
        og_image, og_alt, og_w, og_h = "assets/og-image.jpg", "Sticker Search: find the right WhatsApp sticker in seconds", 1280, 640

    # Every app screen on the page, with its alt text: for the image sitemap and image licence markup.
    screens = []
    for src, alt in re.findall(r'<img src="([^"]+/assets/app/[^"]+)" width="720" height="1560" alt="([^"]*)"', body):
        live = LIVE + "assets/" + src.split("/assets/", 1)[1]
        if live not in [s for s, _ in screens]:
            screens.append((live, htmllib.unescape(alt)))
    images = [image_object(LIVE + og_image, og_alt, og_w, og_h)] + [image_object(s, a, 720, 1560) for s, a in screens]
    # The free stickers on the page, at the size people download.
    images += [image_object(LIVE + "assets/stickers/" + f, htmllib.unescape(a), 512, 512)
               for f, a in re.findall(r'<img src="[^"]+/assets/stickers/([^"]+)" width="512" height="512" alt="([^"]*)"', body)]

    # Questions shown on the page become FAQPage data, word for word (Bing and AI answers read it).
    qas = re.findall(r"<details><summary>(.*?)</summary><p>(.*?)</p></details>", body, flags=re.S)
    ld = list(ld)
    for d in ld:
        if d.get("@type") in ("Article", "TechArticle", "WebPage") and isinstance(d.get("image"), str):
            d["image"] = [{"@id": i["@id"]} for i in images[:2]]
            d["primaryImageOfPage"] = {"@id": images[0]["@id"]}
            d["thumbnailUrl"] = LIVE + og_image
    if qas:
        ld.append({"@context": "https://schema.org", "@type": "FAQPage", "@id": url + "#faq", "url": url,
                   "mainEntity": [{"@type": "Question", "name": strip_tags(q),
                                   "acceptedAnswer": {"@type": "Answer", "text": strip_tags(a)}} for q, a in qas]})
    ld.append({"@context": "https://schema.org", "@graph": images})
    ld_tags = "".join(
        f'<script type="application/ld+json">{json.dumps(d, ensure_ascii=False, separators=(",", ":"))}</script>' for d in ld
    )
    article_meta = (f'\n<meta property="article:published_time" content="{iso(FIRST_PUBLISHED.get(path, PUBLISHED))}">'
                    f'\n<meta property="article:modified_time" content="{iso(updated(path))}">'
                    f'\n<meta property="article:author" content="https://github.com/krisgarg25">') if og_type == "article" else ""
    cols = {"Free stickers": [], "Search": [], "Make and send": []}
    for p, n, _, _, col in STICKER_PAGES + FEATURES + GUIDES:
        if col in cols:
            cols[col].append(f'<li><a href="{BASE}{p}">{n}</a></li>')
    project_links = "".join(f'<li><a href="{BASE}{p}">{n}</a></li>' for p, n, _, _ in PROJECT)
    if lang == "en":
        foot_cols = f"""<div><h2>Free stickers</h2><ul>{"".join(cols["Free stickers"])}</ul></div>
<div><h2>Search</h2><ul>{"".join(cols["Search"])}<li><a href="{BASE}features/">Every feature</a></li></ul></div>
<div><h2>Make and send</h2><ul>{"".join(cols["Make and send"])}</ul></div>
<div><h2>Project</h2><ul><li><a href="{play("footer")}">Sticker Search on Google Play</a></li>{project_links}<li><a href="{BASE}privacy/">Privacy policy</a></li><li><a href="{REPO}">Source code on GitHub</a></li><li><a href="{REPO}/issues">Report a problem</a></li></ul></div>"""
    else:
        # Pages in this language, then the English ones (named as such) for everything else.
        own = "".join(f'<li><a href="{BASE}{p}">{n}</a></li>' for p, n in LOCAL_PAGES[lang])
        foot_cols = f"""<div><h2>{c["home"]}</h2><ul>{own}<li><a href="{BASE}" hreflang="en">Sticker Search (English)</a></li></ul></div>
<div><h2>English</h2><ul>{"".join(cols["Free stickers"][:1])}{"".join(cols["Search"][:2])}{"".join(cols["Make and send"][:2])}</ul></div>
<div><h2>Sticker Search</h2><ul><li><a href="{play("footer")}">Google Play</a></li><li><a href="{BASE}download/" hreflang="en">APK (English)</a></li><li><a href="{BASE}privacy/" hreflang="en">Privacy policy</a></li><li><a href="{REPO}">Source code</a></li></ul></div>"""
    html = f"""<!doctype html>
<html lang="{lang}"{' dir="rtl"' if lang in RTL else ""}>
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{esc(title)}</title>
<meta name="description" content="{esc(description)}">
<link rel="canonical" href="{url}">{hreflang}
<meta name="robots" content="{'index, follow, max-image-preview:large, max-snippet:-1' if index else 'noindex, follow'}">
<meta name="theme-color" content="#F5EEE0">
<meta name="author" content="Kris Garg">
<meta property="og:type" content="{og_type}">
<meta property="og:site_name" content="Sticker Search">
<meta property="og:locale" content="{c["locale"]}">{og_alt_locales}
<meta property="og:title" content="{esc(title)}">
<meta property="og:description" content="{esc(description)}">
<meta property="og:url" content="{url}">
<meta property="og:image" content="{LIVE}{og_image}">
<meta property="og:image:type" content="image/jpeg">
<meta property="og:image:width" content="{og_w}">
<meta property="og:image:height" content="{og_h}">
<meta property="og:image:alt" content="{esc(og_alt)}">{article_meta}
<meta name="twitter:card" content="summary_large_image">
<meta name="twitter:title" content="{esc(title)}">
<meta name="twitter:description" content="{esc(description)}">
<meta name="twitter:image" content="{LIVE}{og_image}">
<meta name="twitter:image:alt" content="{esc(og_alt)}">
<meta name="application-name" content="Sticker Search">
<meta name="apple-mobile-web-app-title" content="Sticker Search">
<link rel="icon" href="{BASE}favicon.ico" sizes="48x48">
<link rel="icon" href="{BASE}assets/icon.svg" type="image/svg+xml">
<link rel="icon" href="{BASE}assets/icon-192.png" sizes="192x192" type="image/png">
<link rel="apple-touch-icon" href="{BASE}assets/icon-180.png">
<link rel="manifest" href="{BASE}manifest.webmanifest">
<link rel="alternate" type="text/plain" title="Site summary for AI assistants" href="{LIVE}llms.txt">
<link rel="alternate" type="text/plain" title="All guides as plain text, for AI assistants" href="{LIVE}llms-full.txt">
<link rel="preload" href="{BASE}assets/fonts/bricolage-grotesque-latin.woff2" as="font" type="font/woff2" crossorigin>
<link rel="stylesheet" href="{BASE}assets/style.css">
{ld_tags}
</head>
<body>
<a class="skip" href="#main">{c["skip"]}</a>
<header class="top"><div class="wrap">
<a class="brand" href="{BASE}"><img src="{BASE}assets/icon-192.png" width="38" height="38" alt="">Sticker Search</a>
<nav class="nav" aria-label="Main"><div class="nav-links">{nav}</div><a class="btn btn--star" href="{REPO}" aria-label="{c["star_label"]}">{ICON["star"]}<span>{c["star"]}</span></a><a class="btn btn--primary" href="{play("header")}">{c["download"]}</a></nav>
</div></header>
<main id="main">
{body}
</main>
<footer><div class="wrap">
<div class="foot-cols">
<div><a class="brand" href="{BASE}"><img src="{BASE}assets/icon-192.png" width="38" height="38" alt="">Sticker Search</a>
<p>{c["blurb"]}</p>
<p>{c["star_line"]}</p></div>
{foot_cols}
</div>
<p class="fine">{c["fine"]}</p>
</div></footer>
</body>
</html>
"""
    out = SITE / path / "index.html" if not path.endswith(".html") else SITE / path
    html = curly(html.replace('loading="lazy"', 'fetchpriority="high"', 1)).replace("__PAGE__", slug)
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(html, encoding="utf-8")
    if index:
        BUILT.append((path, [i["url"] for i in images], alts))
        FULLTEXT.append((url, f"Title: {title}\nSummary: {description}\n\n{to_text(body)}"))
    return url


def curly(doc):
    """Typographic apostrophes in the visible text of <main>, leaving tags, scripts and the head alone."""
    head, sep, rest = doc.partition("<main")
    parts = re.split(r"(<script.*?</script>|<[^>]+>)", rest, flags=re.S)
    parts = [p if p.startswith("<") else re.sub(r"(?<=[A-Za-z])'(?=[A-Za-z])", "’", p) for p in parts]
    return head + sep + "".join(parts)


def crumbs_ld(items):
    return {
        "@context": "https://schema.org",
        "@type": "BreadcrumbList",
        "itemListElement": [{"@type": "ListItem", "position": i + 1, "name": n, "item": LIVE + p} for i, (p, n) in enumerate(items)],
    }


def crumbs_html(items):
    lis = "".join(
        f'<li><a href="{BASE}{p}">{n}</a></li>' if i < len(items) - 1 else f'<li aria-current="page">{n}</li>'
        for i, (p, n) in enumerate(items)
    )
    return f'<nav class="crumbs" aria-label="Breadcrumb"><ol>{lis}</ol></nav>'


def faq_html(qas):
    return '<div class="faq">' + "".join(f"<details><summary>{q}</summary><p>{a}</p></details>" for q, a in qas) + "</div>"


def article_ld(path, headline, description, image, kind="TechArticle", about=None, published=PUBLISHED, lang="en"):
    d = {
        "@context": "https://schema.org",
        "@type": kind,
        "@id": LIVE + path + "#article",
        "headline": headline,
        "description": description,
        "datePublished": iso(published),
        "dateModified": iso(updated(path)),
        "author": AUTHOR,
        "publisher": AUTHOR,
        "image": LIVE + image,
        "inLanguage": lang,
        "mainEntityOfPage": LIVE + path,
        "isPartOf": {"@id": SITE_NODE["@id"]},
    }
    if about:
        d["about"] = about
    return d


# A reference only: a full app entry on every guide reads to Google as an app listing missing its ratings.
APP_REF = {"@id": LIVE + "#app"}


def related(paths, lang="en", extra=()):
    """Cards for other pages; extra = [(path, name, line)] for pages outside the English lists."""
    items = list(extra) + [(p, n, line) for p, n, line, _, _ in STICKER_PAGES + FEATURES + GUIDES] + [(p, n, line) for p, n, line, _ in PROJECT]
    seen = set()
    items = [(p, n, line) for p, n, line in items if p in paths and not (p in seen or seen.add(p))]
    cards = "".join(f'<a href="{BASE}{p}"><strong>{n}</strong>{f"<span>{line}</span>" if line else ""}</a>' for p, n, line in items)
    return f'<section class="related"><h2>{CHROME[lang]["keep_reading"]}</h2><div class="cards">{cards}</div></section>'


def close_band(title=None, text=None, stickers=("kyaBaat", "catCry", "speaker", "riyaOk"), lang="en"):
    c = CHROME[lang]
    if lang != "en" and title is None and "speaker" not in stickers:
        # Pages about sounds end with making one; all the others with finding one.
        title, text = APP_STRIP[lang]
    title, text = title or c["close_title"], text or c["close_text"]
    row = "".join(stk(s, "", 72) for s in stickers)
    return f"""<section class="close" aria-labelledby="get"><div class="wrap">
<div><h2 id="get">{title}</h2><p>{text}</p><div class="stk-row" aria-hidden="true">{row}</div></div>
<div><div class="actions"><a class="btn btn--primary" href="{play("close")}">{ICON["play"]} {c["play"]}</a><a class="btn" href="{REPO}">{ICON["star"]} {c["star_btn"]}</a></div>
<p class="close-note">{c["close_note"]}</p></div>
</div></section>"""


def article(path, crumb, h1, lead_html, body_html, aside, related_paths, close=None, lang="en", related_extra=()):
    """A guide: breadcrumb, headline, byline, a direct answer, the text, and a screen pinned beside it."""
    c = CHROME[lang]
    crumbs = [("", c["home"]), (path, crumb)]
    return f"""<article class="doc"><div class="wrap">
{crumbs_html(crumbs)}
<div class="doc-grid">
<div>
<h1>{h1}</h1>
<p class="byline">{c["by"]} <a href="https://github.com/krisgarg25" rel="author">Kris Garg</a>, {c["maker"]}. {c["updated"]} <time datetime="{updated(path)}">{day_text(updated(path), lang)}</time>.</p>
<div class="prose">
{lead_html}
{body_html}
{related(related_paths, lang, related_extra)}
</div>
</div>
<aside class="doc-aside" aria-label="The app">
{aside.replace('loading="lazy"', 'fetchpriority="high"')}
<div class="aside-cta"><a class="btn btn--primary" href="{play("aside")}">{ICON["play"]} {c["get_app"]}</a></div>
</aside>
</div>
</div></article>
{close or close_band(lang=lang)}"""


# ------------------------------------------------------------------------------------------
# Home
# ------------------------------------------------------------------------------------------

# The demo's stickers: drawn for the store listing, searched here the way the app searches yours.
DEMO = [
    # id, words on the sticker, what it shows, has a sound
    ("goodNight", "good night", "moon night sleep", False), ("catNight", "good night", "cat sleepy sleep", False),
    ("shubhRatri", "shubh ratri शुभ रात्रि", "moon night good night", False), ("goodNightStars", "good night", "stars night", False),
    ("faceNight", "good night", "emoji sleepy sleep", False), ("arjunNight", "good night", "man yawn sleepy", False),
    ("moon", "", "moon night stars good night", False), ("catSleep", "", "cat sleeping sleep night good night", False),
    ("dogSleep", "", "dog sleeping sleep night good night", False), ("faceSleep", "", "emoji sleeping sleep good night", False),
    ("catCry", "", "crying cat sad cry tears", False), ("catSob", "", "crying cat sad cry sob", False),
    ("catWhy", "whyyy", "crying cat sad", True), ("catCryGrey", "", "crying cat sad grey", False), ("dogSad", "", "sad dog crying", False),
    ("catShock", "", "shocked cat surprised", False), ("catSmug", "", "smug cat", False),
    ("happyBirthday", "happy birthday", "party confetti", False), ("cakeHbd", "happy birthday", "cake", False),
    ("balloonsHbd", "hbd", "balloons birthday party", False), ("catParty", "", "party cat birthday celebrate", False),
    ("riyaBday", "hbd", "woman party birthday", False), ("gift", "", "gift present birthday", False),
    ("cake", "", "cake birthday candles", False), ("balloons", "", "balloons birthday party", False),
    ("dogParty", "", "dog party birthday", False), ("faceParty", "", "emoji party birthday", False),
    ("kyaBaat", "kya baat hai", "wow", True), ("bahutBadhiya", "bahut badhiya बहुत बढ़िया", "great", False),
    ("areWah", "are wah अरे वाह", "wow", False), ("arjunBhai", "bhai", "man sunglasses cool bro", False),
    ("lol", "lol", "laugh funny", False), ("haha", "ha ha haha", "laugh funny", True), ("kabirLol", "hahaha", "man laughing lol", True),
    ("faceLaugh", "", "laughing emoji lol funny", True), ("okBye", "ok bye", "", False), ("thanks", "thank you", "heart thanks", False),
    ("nope", "nope", "stop sign no", False), ("chai", "", "chai tea glass cup", False), ("chaiText", "chai", "tea glass", False),
    ("samosa", "", "samosa food snack", False), ("pizza", "", "pizza food", False), ("thumb", "", "thumbs up ok yes like", False),
    ("riyaOk", "", "thumbs up ok woman wink", False), ("heart", "", "heart love", False), ("fire", "", "fire lit hot", False),
    ("goodMorning", "good morning", "sun", False), ("dogHappy", "", "happy dog", False), ("dogCool", "", "dog sunglasses cool", False),
    ("catLove", "", "love cat heart eyes", False), ("faceLove", "", "love emoji heart eyes", False), ("faceCool", "", "cool emoji sunglasses", False),
    ("riyaOmg", "omg", "woman shocked wow", True), ("aaah", "aaah", "scream", True), ("micLoud", "hello", "microphone voice", True),
]
TRIES = ["good night", "crying cat", "kya baat", "birthday", "chai", "sound"]


def demo_html():
    words = [d for d in DEMO if "good night" in d[1]]
    looks = [d for d in DEMO if "good night" not in d[1] and "good night" in d[2]]
    first = words + looks
    tiles = "".join(
        f'<figure>{stk(i, None, 96, eager=True)}{"<span class=snd>" + ICON["volume"] + "</span>" if s else ""}</figure>' for i, _, _, s in first
    )
    tries = "".join(f'<button class="chip" type="button" aria-pressed="{"true" if t == "good night" else "false"}">{t}</button>' for t in TRIES)
    data = json.dumps([[i, t, p, s, STK_ALT.get(i, i)] for i, t, p, s in DEMO], ensure_ascii=False)
    return f"""<div class="demo" id="try">
<span class="tag">Try it</span>
<label class="demo-box">{ICON["search"]}<span class="skip">Search the sample stickers</span><input id="q" type="search" value="good night" autocomplete="off" spellcheck="false" enterkeyhint="search"></label>
<div class="demo-tries" role="group" aria-label="Things to try">{tries}</div>
<div class="demo-grid" id="grid" aria-live="polite">{tiles}</div>
<p class="demo-status" id="status">{len(words)} say “good night”, then {len(looks)} look like it. Sample stickers; the app searches yours.</p>
</div>
<script>
(() => {{
  const D = {data}, B = "{BASE}assets/stk/", q = document.getElementById("q"), g = document.getElementById("grid"), st = document.getElementById("status");
  const chips = [...document.querySelectorAll(".demo-tries .chip")];
  const VOL = '{ICON["volume"]}';
  const has = (text, w) => text.split(" ").some((t) => t.startsWith(w));
  function run() {{
    const raw = q.value.trim(), words = raw.toLowerCase().split(/\\s+/).filter(Boolean);
    const sound = words.length === 1 && /^(sound|audio|voice)/.test(words[0]);
    let txt = [], pic = [];
    if (sound) txt = D.filter((d) => d[3]);
    else if (words.length) {{
      txt = D.filter((d) => words.every((w) => has(d[1], w)));
      pic = D.filter((d) => !txt.includes(d) && words.every((w) => has(d[2], w) || has(d[1], w)));
    }}
    const hits = words.length ? txt.concat(pic) : D;
    g.innerHTML = hits.slice(0, 15).map(([i, , , s, a]) => `<figure><img src="${{B}}${{i}}.webp" width="96" height="96" alt="${{a}}">${{s ? '<span class="snd">' + VOL + '</span>' : ''}}</figure>`).join("");
    st.textContent = !words.length ? "Type anything you remember about a sticker."
      : sound ? `${{txt.length}} sound stickers. Sample stickers; the app searches yours.`
      : !hits.length ? "Nothing in these samples. Try one of the words above."
      : (txt.length ? `${{txt.length}} ${{txt.length === 1 ? "says" : "say"}} “${{raw}}”` : `No words match “${{raw}}”`)
        + (pic.length ? `${{txt.length ? ", then" : ", but"}} ${{pic.length}} ${{pic.length === 1 ? "looks" : "look"}} like it.` : ".") + " Sample stickers; the app searches yours.";
    chips.forEach((c) => c.setAttribute("aria-pressed", String(c.textContent === raw)));
  }}
  q.addEventListener("input", run);
  chips.forEach((c) => c.addEventListener("click", () => {{ q.value = c.textContent; run(); }}));
}})();
</script>"""


HOME_FAQ = [
    ("Is there an app that searches WhatsApp stickers by text, picture and face?",
     "Yes, Sticker Search for Android. It reads the words on every sticker you have sent or received, understands descriptions such as crying cat, and groups stickers by whose face is in them. It is free, and everything runs on your phone."),
    ("How do I search my WhatsApp stickers?",
     "Install Sticker Search and choose your WhatsApp sticker folder once. Then in any chat type a word, select it and choose Find sticker. Stickers with that word on them, or that show it, slide up over the chat."),
    ("Doesn't WhatsApp already have a sticker search?",
     "It has one, but it matches the emoji and keywords attached to sticker packs and suggests new stickers to download. It doesn't read the words written on a sticker or look at what it shows, so the stickers friends send you are hard to find with it. Sticker Search reads every sticker you have sent or received, on your phone."),
    ("Can I make a WhatsApp sticker with sound?",
     "Yes. In the Sounds tab pick a photo or a sticker, then record your voice, pick a song or take the sound from a video, and choose the part that plays. "
     + since("0.5", "Tap Add to WhatsApp and it is in WhatsApp's sticker tray with its sound.", "The app then saves both pieces and shows the taps to put them together in WhatsApp's sticker maker.")),
    ("Is it free, and does it upload my stickers?",
     since(
         "0.6",
         "It is free and open source, with no account. It never uploads your stickers: all the reading and searching happens on your phone. " + since("0.10", "Ads are optional: one switch in Settings turns them off, and then it stays offline.", "Ads are optional: the app asks once, and if you say no there are none and it stays offline."),
         "It is free and open source, with no ads and no account. The app has no internet permission, so it cannot upload anything; all the reading and searching happens on your phone.",
     )),
    ("Does it work with my keyboard and with WhatsApp Business?",
     "Yes. Find sticker comes from Android's text-selection menu, so it works with Gboard, Samsung Keyboard, SwiftKey or any other, in both WhatsApp and WhatsApp Business."),
    ("Does it use the cloud?", "No. There is no server and no account. Text, pictures and faces are recognised by AI models inside the app, so searching works without a connection."),
    ("Is there an iPhone version?", "No. Sticker Search is for Android 10 and newer."),
]

index_rows = "".join(
    f'<a href="{BASE}{p}">{stk(s, "", 56)}<div><strong>{n}</strong><span>{line}</span></div></a>'
    for p, n, line, s, _ in FEATURES
)
guide_rows = "".join(
    f'<a href="{BASE}{p}">{stk(s, "", 56)}<div><strong>{n}</strong><span>{line}</span></div></a>'
    for p, n, line, s, _ in GUIDES
)

# The pages for the days ahead first, then greetings that are sent all year.
HOME_STICKERS = [{"file": "love-bear-en", "alt": "Be my valentine sticker: bear with heart eyes", "cat": "love", "page": "love/"}, {"file": "ramadan-lantern-en", "alt": "Ramadan Mubarak sticker: smiling lantern", "cat": "ramadan", "page": "ramadan/"},
                 {"file": "eid-eidcat-en", "alt": "Eid Mubarak sticker: happy cat with new clothes", "cat": "eid", "page": "eid-mubarak/"}] + [
                 i for f in ("good-morning-coffee", "good-night-cat", "happy-birthday-cake", "namaste", "whyyy-crying-cat")
                 for i in json.loads((ROOT / "store-listing" / "free-stickers.json").read_text(encoding="utf-8")) if i["file"] == f]

home_body = f"""
<section class="hero"><div class="wrap">
<div>
<h1>Find any WhatsApp sticker by typing</h1>
<p class="lead">By the text on it, what it shows, or whose face is in it. All on your phone, nothing in the cloud.</p>
<div class="actions">
<a class="btn btn--primary" href="{play("hero")}">{ICON["play"]} Get it on Google Play</a>
<a class="btn" href="#ways">See how it searches</a>
</div>
<p class="small-print">{since("0.6", "Free. Android 10 and newer. Works offline; ads are optional.", "Free, no ads. Android 10 and newer. Works offline, with no internet permission.")} <a href="{BASE}features/">See every feature</a></p>
</div>
{demo_html()}
</div></section>

<section class="section band" aria-labelledby="ways"><div class="wrap">
<div class="section-head"><h2 id="ways">Three ways to find a sticker you were sent</h2>
<p>Sticker Search reads every sticker you have sent or received, on your phone, so you type what you remember.</p></div>
<div class="bento">
<a class="fill fill--teal lead-tile" href="{BASE}search-stickers-by-text/">
<h3>The words on it</h3><p>English and Hindi lettering is read on every sticker. Type <strong>kya baat</strong> and it finds क्या बात.</p>
<div class="shot-in">{screen("words-on-it", "Searching good night finds stickers with those words in English and Hindi")}</div>
<span class="go">Search by text</span></a>
<a class="fill fill--sun" href="{BASE}find-stickers-by-picture/">{stk("catCry", "", 112, "fill-art")}
<h3>What it shows</h3><p>No words on it? Describe it: crying cat, {since("0.9", "gato llorando or ro rahi billi", "chai, thumbs up")}. An on-device AI model finds it.</p><span class="go">Search by picture</span></a>
<a class="fill fill--white" href="{BASE}find-stickers-by-face/">{stk("riyaOk", "", 112, "fill-art")}
<h3>Who is in it</h3><p>Stickers are grouped by face. Tap one, or type the name you gave it.</p><span class="go">Search by face</span></a>
<a class="fill fill--ink" href="{BASE}sound-stickers/">{stk("speaker", "", 112, "fill-art")}
<h3>Stickers that talk</h3><p>Turn a photo or sticker into a WhatsApp sound sticker with your voice or a song.</p><span class="go">Make sound stickers</span></a>
<a class="fill fill--mint" href="{BASE}fix-frozen-animated-stickers/">{stk("catParty", "", 112, "fill-art")}
<h3>Moving ones keep moving</h3><p>Fitted to WhatsApp's 512 × 512, 500 KB rules first, so they never arrive frozen.</p><span class="go">Why stickers freeze</span></a>
</div>
</div></section>

<section class="section" aria-labelledby="chat"><div class="wrap split split--flip">
<div class="copy">
<h2 id="chat">Right inside the chat, with your own keyboard</h2>
<p>Select a word you typed and choose Find sticker. Pick one, and it replaces the word.</p>
{since("0.5", "<p>Your stickers stay open after that, so you can send as many as you like and watch them land. Tap the message box to type again.</p>", "")}
<a class="btn" href="{BASE}send-stickers-with-any-keyboard/">Ways to send</a>{since("0.5", f' <a class="btn" href="{BASE}make-whatsapp-sticker-pack/">Make your own pack</a>', "")}
</div>
{screen("keyboard", "Selecting the word birthday in a WhatsApp chat and choosing Find sticker, with the phone's own keyboard still up", cls="tilt-l")}
</div></section>

<section class="section ink" aria-labelledby="private"><div class="wrap">
<div class="statement-wrap"><h2 class="statement" id="private">Your stickers never leave your phone.</h2><span class="tag">{since("0.6", "Read on the phone", "No internet permission")}</span></div>
<div class="ink-cols">
<div><h3>No cloud</h3><p>Reading text, picture search and face grouping run on the phone, with AI models built into the app. It works in aeroplane mode: <a href="{BASE}offline-sticker-search/">check it yourself</a>.</p></div>
<div><h3>Read-only</h3><p>The app only reads the sticker folders you choose, and never changes or deletes them.</p></div>
<div><h3>Open source</h3><p>Every line is on <a href="{REPO}">GitHub</a> under the MIT licence. <a href="{BASE}privacy/">Read the privacy policy</a>.</p></div>
</div>
</div></section>

<section class="section" aria-labelledby="free"><div class="wrap">
<div class="section-head"><h2 id="free">Free stickers to send right now</h2>
<p>Drawn for this site. Tap one, choose WhatsApp, done. No app needed.</p></div>
<div class="give-row">{"".join(f'<a href="{BASE}stickers/{i.get("page") or "#" + i["cat"]}"><img src="{BASE}assets/stickers/{i["file"]}.webp" width="512" height="512" alt="{esc(i["alt"])}" loading="lazy" decoding="async"></a>' for i in HOME_STICKERS)}</div>
<div class="actions"><a class="btn" href="{BASE}stickers/">All free stickers</a><a class="btn" href="{BASE}stickers/love/">Valentine's stickers</a><a class="btn" href="{BASE}stickers/ramadan/">Ramadan stickers</a><a class="btn" href="{BASE}whatsapp-sticker-maker/">Make one from a photo</a></div>
</div></section>

<section class="section band" aria-labelledby="sound"><div class="wrap split">
<div class="copy">
<h2 id="sound">Make WhatsApp stickers that play sound</h2>
<p>Since 9 December 2026 everyone on WhatsApp can make stickers with sound. Make one from any photo or sticker you already love.</p>
<ol class="steps-cards">
<li><b>Picture</b>A photo framed in a circle with a white outline, or any sticker.</li>
<li><b>Sound</b>{since("0.5", "Record your voice, type words for your phone to say, pick a song, or take a video's sound.", "Record your voice, pick a song, or take a video's sound.")}</li>
<li><b>Keep it</b>Up to 10 seconds, ready to add to WhatsApp or share.</li>
</ol>
<a class="btn" href="{BASE}sound-stickers/">How to make WhatsApp sound stickers</a> <a class="btn" href="{BASE}sound-stickers/download/">Hear 42 free ones</a>
</div>
{screen("maker", "The Sticker Search sound sticker maker: a round photo sticker and a recorded sound trimmed on its wave", cls="tilt-r")}
</div></section>

<section class="section" aria-labelledby="all"><div class="wrap">
<div class="section-head"><h2 id="all">Everything it does</h2><p>Each feature has its own guide.</p></div>
<div class="index">{index_rows}</div>
<div class="section-head" style="margin-top:var(--space-2xl)"><h3 style="font-size:var(--text-xl)">WhatsApp sticker guides</h3><p>Answers to what people ask about WhatsApp stickers, whether or not they use the app.</p></div>
<div class="index">{guide_rows}</div>
</div></section>

<section class="section band" aria-labelledby="qs"><div class="wrap">
<div class="section-head"><h2 id="qs">Questions</h2><p><a href="{BASE}faq/">All questions and answers</a></p></div>
{faq_html(HOME_FAQ)}
</div></section>

{close_band()}
"""

SCREENS_ALL = ["search-in-chat", "words-on-it", "hindi", "describe-it", "faces", "keyboard", "maker", "sounds-tab",
               "animated", "sound-group", "groups", "settings", "privacy"]

app_ld = {
    "@context": "https://schema.org",
    "@type": "MobileApplication",
    "@id": LIVE + "#app",
    "name": "Sticker Search",
    "alternateName": ["Sticker Search: Sound Stickers", "WhatsApp sticker search app", "WhatsApp sticker finder", "WhatsApp sticker organizer"],
    "description": "Free Android app that finds any WhatsApp sticker you have sent or received by the text on it, by what the picture shows or by whose face is in it. Everything runs on the phone: no cloud, no account, open source. It also sends stickers from any keyboard, organises them and makes sound stickers.",
    "operatingSystem": "Android 10 or newer",
    "applicationCategory": "UtilitiesApplication",
    "applicationSubCategory": "Sticker search and organiser",
    "softwareVersion": VERSION,
    "datePublished": iso("2026-10-14"),
    "dateModified": iso("2026-12-25"),
    "url": LIVE,
    "downloadUrl": PLAY,
    "installUrl": PLAY,
    "releaseNotes": LIVE + "changelog/",
    "fileSize": "150MB",
    "memoryRequirements": since("0.8", "About 120 MB of storage", "About 150 MB of storage"),
    "permissions": "Read the sticker folders you choose; microphone only while recording a sound",
    "countriesSupported": "Worldwide",
    "inLanguage": "en",
    "isAccessibleForFree": True,
    "license": "https://opensource.org/licenses/MIT",
    "offers": {"@type": "Offer", "price": "0", "priceCurrency": "USD"},
    "author": AUTHOR,
    "image": LIVE + "assets/icon-512.png",
    "screenshot": [LIVE + shot(n) for n in SCREENS_ALL],
    "featureList": [
        "Search WhatsApp stickers by the text on them, in English and Hindi",
        "Hindi typed in Latin letters matches Devanagari stickers",
        "Search stickers by describing what they show (on-device MobileCLIP)",
        "Group and search stickers by face (on-device face recognition)",
        "Make WhatsApp sound stickers from a photo or sticker with your voice, a song or a video's sound",
        "Add sound stickers to WhatsApp's own tray with one tap, 207 ready-made ones in 16 languages included",
        "Type words and the phone speaks them on a sticker, offline, with voice effects",
        "Turn any selection of stickers into a WhatsApp sticker pack",
        "Send several stickers in a row, or up to ten at once",
        "Find the sound stickers already in your WhatsApp chats",
        "Find sticker from the text-selection menu, with any keyboard",
        "Optional one-tap sending with a sticker keyboard and a round button",
        "Fit animated stickers to WhatsApp's 512 x 512, 500 KB rules so they arrive moving",
        "WhatsApp sticker packs and a Saved group for favourites, kept after a chat is deleted",
        "Automatic groups, tags and shortcut words",
        since("0.6", "Works offline", "Works offline with no internet permission"),
    ],
    "sameAs": [PLAY, REPO],
}

home_ld = [
    app_ld,
    {"@context": "https://schema.org", **SITE_NODE, "description": "WhatsApp sticker search for Android: by text, picture or face, on the phone.",
     "inLanguage": "en", "publisher": AUTHOR},
    {"@context": "https://schema.org", "@type": "SoftwareSourceCode", "name": "Sticker Search source code", "codeRepository": REPO,
     "programmingLanguage": "Kotlin", "runtimePlatform": "Android", "license": "https://opensource.org/licenses/MIT", "author": AUTHOR},
]

# ------------------------------------------------------------------------------------------
# Features hub
# ------------------------------------------------------------------------------------------

gallery = "".join(
    f'<figure>{screen(n, alt)}<figcaption>{cap}</figcaption></figure>' for n, alt, cap in [
        ("search-in-chat", "The sticker sheet open over a WhatsApp chat after searching birthday", "The sticker sheet over a chat"),
        ("words-on-it", "Search results for good night, in English and Hindi", "Search by the words on it"),
        ("hindi", "Search results for kya baat, Hindi stickers found from English letters", "Hindi, typed in English letters"),
        ("describe-it", "Search results for crying cat in dark mode", "Describe what it shows"),
        ("faces", "Stickers of Riya, picked from the row of faces", "Tap a face"),
        ("keyboard", "Find sticker in the text-selection menu above Gboard", "Find sticker, any keyboard"),
        ("maker", "Making a sound sticker from a photo and a recording", "The sound sticker maker"),
        ("sounds-tab", "The Sounds tab with sound stickers made in the app", "Your sound stickers"),
        ("sound-group", "The Sound group, listing WhatsApp sound stickers", "Sound stickers from your chats"),
        ("animated", "Animated stickers group with play and sound marks", "Animated stickers"),
        ("groups", "The Animals group, made automatically", "Groups that sort themselves"),
        ("settings", "Settings for animated stickers and sticker folders", "Fit to WhatsApp's rules"),
        ("privacy", "Privacy settings: everything stays on the phone", "Privacy, in the app's words"),
    ]
)

features_body = f"""<article class="doc"><div class="wrap">
{crumbs_html([("", "Home"), ("features/", "Features")])}
<h1>Every Sticker Search feature</h1>
<p class="byline">Version {VERSION}, updated <time datetime="{updated("features/")}">{day_text(updated("features/"))}</time>.</p>
<div class="prose"><p>Sticker Search is a free Android app that makes your WhatsApp stickers searchable and lets you make sound stickers. Here is everything it does, with a guide for each part.</p></div>
<div class="index" style="margin-block:var(--space-xl) var(--space-3xl)">{index_rows}{guide_rows}{"".join(f'<a href="{BASE}{p}">{stk(s, "", 56)}<div><strong>{n}</strong><span>{line}</span></div></a>' for p, n, line, s in PROJECT)}</div>
<h2 style="margin-bottom:var(--space-xl)">The app, screen by screen</h2>
<div class="gallery">{gallery}</div>
<div class="prose" style="margin-top:var(--space-2xl)">
<h2>At a glance</h2>
<div class="table-wrap"><table>
<tr><th>What</th><th>Detail</th></tr>
<tr><td>Search by</td><td>Text on the sticker ({since("0.9", "Latin letters and Devanagari", "English and Hindi")}), what it shows{since("0.9", " (described in any of 16 languages)", "")}, who is in it, your tags, the description a sticker's maker typed in WhatsApp, and pack names</td></tr>
<tr><td>Sound stickers</td><td>Finds the ones you have; makes new ones from a photo or sticker with a recording, an audio file or a video's sound; up to 10 s, or 5 s for an animated sticker{since("0.5", '; says words you type; voice effects; ' + since("0.9", "207 ready-made ones in 16 languages, 35 of them desi memes", since("0.8", "57 ready-made ones, 35 of them desi memes", "22 ready-made ones")) + '; one tap into WhatsApp', '')}</td></tr>
<tr><td>Ways in</td><td>Find sticker in the text-selection menu, Share, a round button above the keyboard, the Sticker Search keyboard{since("0.5", ", a Quick Settings button, shortcuts on the app's icon", "")}</td></tr>
{since("0.5", '<tr><td>Sending</td><td>Your stickers stay open for as many as you like; up to ten picked in the app go into a chat with one tap; any selection can become a WhatsApp sticker pack of 3 to 30</td></tr>', "")}
<tr><td>Animated stickers</td><td>Fitted to 512 × 512, under 500 KB, frames of at least 8 ms and loops of at most 10 s before sending; originals never changed</td></tr>
<tr><td>Library</td><td>Groups: People, Kids, Characters, Animals, Food, Emoji, Words, Things, Animated, Sound; tags; WhatsApp packs; Saved{since("0.5", '; any other sticker folder you add; copies of the same sticker shown once', '')}</td></tr>
{since("0.7", '<tr><td>Help</td><td>An “i” button next to each feature plays a short moving demo of it; How to use shows every way to send, with a box to try them</td></tr>\n', "")}<tr><td>Privacy</td><td>{since("0.6", "Stickers never uploaded, no account, no analytics; ads are optional", "No internet permission, no account, no ads, no analytics")}</td></tr>
{since("0.9", '<tr><td>Languages</td><td>English, Hindi, Hinglish, Bengali, Marathi, Tamil, Urdu, Arabic, Indonesian, Spanish, Portuguese, Turkish, French, German, Italian, Russian</td></tr>', "")}<tr><td>Needs</td><td>Android 10 or newer, about {since("0.8", "120", "150")} MB; WhatsApp or WhatsApp Business</td></tr>
<tr><td>Price and licence</td><td>Free; MIT open source</td></tr>
</table></div>
</div>
</div></article>
{close_band()}"""

features_ld = [
    article_ld("features/", "Every Sticker Search feature", "Everything the Sticker Search app does, with a guide for each feature.", "assets/app/words-on-it.webp", "WebPage", APP_REF),
    {"@context": "https://schema.org", "@type": "ItemList", "name": "Sticker Search features",
     "itemListElement": [{"@type": "ListItem", "position": i + 1, "name": n, "url": LIVE + p} for i, (p, n, *_rest) in enumerate(FEATURES)]},
    crumbs_ld([("", "Home"), ("features/", "Features")]),
]

# ------------------------------------------------------------------------------------------
# Guide: search overview (kept at its old address)
# ------------------------------------------------------------------------------------------

search_steps = [
    "Install Sticker Search and tap <strong>Choose sticker folder</strong>. The picker opens on WhatsApp's sticker folder: tap <strong>Use this folder</strong>, then <strong>Allow</strong>.",
    "Your stickers are read in the background, on the phone. You can search while they come in.",
    "In any WhatsApp chat, type a word, select it and choose <strong>Find sticker</strong> (it may be under ⋮).",
    "Tap the sticker you want. It goes into the chat, or is copied for you to paste.",
]

wa_search_steps = [
    "Open any chat, or a group, and tap the emoji button in the message box, then the <strong>Stickers</strong> tab (a square with a folded corner).",
    "Tap the <strong>magnifying glass</strong> at the top of the sticker tray.",
    "Type a word, like <code>love</code> or <code>hi</code>, or pick an emoji.",
    "Look under <strong>My stickers</strong> for packs you have, <strong>Text stickers</strong> for a sticker WhatsApp makes from your word, and <strong>More stickers</strong> for ones to download. Tap one to send it.",
]

search_body = article(
    "search-whatsapp-stickers/", "Search WhatsApp stickers",
    "How to search stickers in WhatsApp",
    f"""<div class="answer"><strong>The short answer</strong>In a chat, open the sticker tray, tap the magnifying glass and type a word or an emoji. WhatsApp's search matches the tags on sticker packs and suggests stickers to download, but it doesn't read the words written on a sticker or see what it shows. To find any sticker you were sent by its words, its picture or who is in it, use Sticker Search: select a word in the chat and choose <strong>Find sticker</strong>.</div>
<p>WhatsApp keeps every sticker you send and receive, yet finding a particular one usually means scrolling Recents and Favourites. Here is how WhatsApp's own search works, what it misses, and how to search every sticker you have.</p>
<nav class="toc" aria-label="On this page"><strong>On this page</strong><ol>
<li><a href="#whatsapp">WhatsApp's own search</a></li><li><a href="#misses">What it can't find</a></li>
<li><a href="#any">Find any sticker you were sent</a></li><li><a href="#compare">Side by side</a></li>
<li><a href="#changed">Search changed or not working</a></li><li><a href="#old">Find old stickers</a></li><li><a href="#faq">Questions</a></li></ol></nav>""",
    f"""<h2 id="whatsapp">How to search stickers with WhatsApp's own search</h2>
<ol class="steps">{"".join(f"<li>{s}</li>" for s in wa_search_steps)}</ol>
<p>It works the same in a one-to-one chat, a group and WhatsApp Business. If there is no magnifying glass, you may have the <a href="#changed">new layout</a>.</p>
<h2 id="misses">What WhatsApp's sticker search can't find</h2>
<ul>
<li><strong>The words written on a sticker.</strong> WhatsApp matches the emoji and keywords a pack's maker attached, not the lettering, so a sticker that says <em>kya baat hai</em> doesn't come up for <code>kya baat</code> unless its pack was tagged that way.</li>
<li><strong>What a sticker shows.</strong> There is no picture search for your own stickers: <code>crying cat</code> only finds tagged packs and stickers to download.</li>
<li><strong>Stickers friends made.</strong> Stickers people make from photos usually carry no tags at all, so they can only be found by scrolling Recents, or Favourites if you starred them.</li>
<li><strong>Who is in it.</strong> There is no way to see every sticker one friend is in.</li>
</ul>
<h2 id="any">How to find any sticker you were sent</h2>
<p>Every sticker you send or receive is saved on your phone in WhatsApp's sticker folder. Sticker Search reads that folder, on the phone, so you can search all of them from inside a chat. Set it up once:</p>
<ol class="steps">{"".join(f"<li>{s}</li>" for s in search_steps)}</ol>
<figure>{screen("search-in-chat", "The Sticker Search sheet open over a WhatsApp chat with sticker results for birthday")}<figcaption>Search birthday from inside a chat.</figcaption></figure>
<h3>Three ways to search</h3>
<div class="table-wrap"><table>
<tr><th>Search by</th><th>Type something like</th><th>Guide</th></tr>
<tr><td>The words on it</td><td><code>good night</code>, <code>happy birthday</code>, <code>kya baat</code></td><td><a href="{BASE}search-stickers-by-text/">Search by text</a></td></tr>
<tr><td>What it shows</td><td><code>crying cat</code>, <code>chai</code>, <code>thumbs up</code></td><td><a href="{BASE}find-stickers-by-picture/">Search by picture</a></td></tr>
<tr><td>Who is in it</td><td>tap a face, or a name you gave it</td><td><a href="{BASE}find-stickers-by-face/">Search by face</a></td></tr>
</table></div>
<p>Word matches always come first, because they are exact; picture matches follow. Your tags, the description a sticker's maker typed in WhatsApp, and sticker pack names are searchable as well. Some words open a whole group instead: <code>all</code>, <code>animals</code>, <code>food</code>, <code>gifs</code> for animated stickers, <code>sound</code> for sound stickers, or a friend's name. More in <a href="{BASE}organise-whatsapp-stickers/">organising stickers</a>.</p>
<h2 id="compare">WhatsApp's sticker search and Sticker Search, side by side</h2>
<div class="table-wrap"><table>
<tr><th></th><th>WhatsApp's sticker search</th><th>Sticker Search</th></tr>
<tr><td>What it searches</td><td>Tags and emoji on sticker packs, plus stickers to download</td><td>Every sticker you have sent or received, and your WhatsApp packs</td></tr>
<tr><td>Words written on a sticker</td><td>No</td><td>Yes: Latin letters (English, Spanish, Turkish and so on) and Hindi, also Hindi typed in English letters</td></tr>
<tr><td>What the picture shows</td><td>No</td><td>Yes, with an on-device AI model{since("0.9", ", described in any of 16 languages", "")}</td></tr>
<tr><td>Who is in it</td><td>No</td><td>Yes, grouped by face</td></tr>
<tr><td>Where you search</td><td>The sticker tray</td><td>Select a word in any chat and choose Find sticker</td></tr>
<tr><td>Cost</td><td>Built in</td><td>Free and open source, Android 10 and newer</td></tr>
</table></div>
<h2 id="changed">WhatsApp sticker search changed, or not working?</h2>
<p><strong>It looks different.</strong> WhatsApp is trying a new layout on Android, first seen in beta 2.27.1.3 in December 2026: a search bar stays at the top in place of the magnifying glass, and the tabs for emoji, GIFs and stickers move to the bottom. The Stickers tab also gets a button for organising saved ones. It reaches phones a few at a time. What the search looks at hasn't changed: tags and emoji, not the words on a sticker.</p>
<p><strong>It finds nothing.</strong></p>
<ul>
<li>Try an emoji instead of a word. Packs always carry emoji, and often no words.</li>
<li>Look for a photo sticker by its words or picture instead: it has no tags, so this search can't find it. <a href="#any">Here is how</a>.</li>
<li>Check the connection. Stickers under <strong>More stickers</strong> come from the internet.</li>
<li>Close WhatsApp fully, update it in the Play Store and open it again.</li>
<li>If stickers you had are missing altogether, see <a href="{BASE}whatsapp-saved-stickers-disappeared/">saved stickers disappeared</a>.</li>
</ul>
<h2 id="old">How to find old stickers in WhatsApp</h2>
<p>Recents only shows the stickers you used last, but WhatsApp keeps the file of every sticker you were sent until the chat it came in is deleted. They are in <code>Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Stickers</code>, named by a code rather than by what they show, which is why a file manager doesn't help much. Sticker Search reads that folder, so a sticker from two years ago comes up as soon as you type what is on it. To keep favourites after their chat is deleted, see <a href="{BASE}find-favourite-stickers-whatsapp/">finding and keeping favourite stickers</a>; for every folder, see <a href="{BASE}whatsapp-sticker-packs-and-favourites/">where WhatsApp stores stickers</a>.</p>
<h2 id="faq">Questions</h2>
{faq_html([
    ("How do I search stickers in a WhatsApp chat?", "Open the sticker tray from the emoji button in the message box, tap the magnifying glass and type a word or an emoji. With Sticker Search installed, you can also type a word in the message box, select it and choose Find sticker to search every sticker you have."),
    ("Why can't I find a sticker with WhatsApp's search?", "WhatsApp's search matches the tags and emoji attached to sticker packs. Stickers friends made usually have no tags, and it doesn't read the words on a sticker, so many of the stickers you were sent can't be found that way."),
    ("Will Sticker Search find stickers my friends sent me?", "Yes. WhatsApp saves every sticker you send or receive in its sticker folder, and Sticker Search reads that folder."),
    ("How long does the first scan take?", "Stickers are read in the background, a few at a time, and only while the phone is cool; since version 0.3 the heavy work waits for charging and idle. You can search the ones already read straight away."),
    ("Can I search for stickers in one chat or group?", "WhatsApp can't search a chat for stickers, and its Media, links and docs page leaves them out. You can jump to a date or search for a message next to the sticker, or search the stickers of all chats at once with Sticker Search."),
    ("Does it work with WhatsApp Business?", "Yes, with both WhatsApp and WhatsApp Business."),
])}""",
    screen("words-on-it", "Searching good night finds stickers with those words on them"),
    ["find-stickers-in-whatsapp-chat/", "offline-sticker-search/", "find-favourite-stickers-whatsapp/", "search-stickers-by-text/", "find-stickers-by-picture/", "find-stickers-by-face/"],
)
search_ld = [
    article_ld("search-whatsapp-stickers/", "How to search stickers in WhatsApp", "How to use WhatsApp's own sticker search, what it can't find, and how to find any sticker by the words on it, what it shows or who is in it.", "assets/app/search-in-chat.webp", about=APP_REF),
    crumbs_ld([("", "Home"), ("search-whatsapp-stickers/", "Search WhatsApp stickers")]),
]

# ------------------------------------------------------------------------------------------
# Guide: search by text
# ------------------------------------------------------------------------------------------

text_body = article(
    "search-stickers-by-text/", "Search by text",
    "Search WhatsApp stickers by the words on them",
    f"""<div class="answer"><strong>The short answer</strong>Sticker Search reads the lettering on every one of your WhatsApp stickers with on-device text recognition, in English and Hindi. Type <code>good night</code> and every sticker that says good night comes up, including शुभ रात्रि ones when you type <code>shubh ratri</code>.</div>
<p>Most stickers people actually send have words on them: good morning, happy birthday, kya baat hai, LOL. Those words are the easiest way to find a sticker again, and here is how the app reads them.</p>""",
    f"""<h2>English and Hindi</h2>
<p>Each sticker is read with Google's ML Kit text recognition, built into the app, first for Latin letters and then, if the reading is not confident, for Devanagari. Only real Hindi lines are kept from the second pass. Stickers are mostly see-through, so the lettering is tried on a light and a dark backdrop and the surer reading wins.</p>
<figure>{screen("hindi", "Typing kya baat finds Hindi stickers written in Devanagari")}<figcaption>Hindi stickers, found by typing English letters.</figcaption></figure>
<h2>Type Hindi the way you chat</h2>
<p>Hindi text is also stored the way people type it in chat, so <code>kya kar raha hai</code> finds क्या कर रहा है, and <code>bahut badhiya</code> finds बहुत बढ़िया. The spelling is matched loosely, because nobody types Hindi in English letters the same way twice.</p>
<h2>Forgiving matches</h2>
<ul>
<li><strong>Digits that are really letters.</strong> Chunky sticker lettering is often read as digits, so LOL comes back as 101. Every word with digits in it is also stored with its letter spelling, and <code>lol</code> still finds it.</li>
<li><strong>Small typos</strong> in longer words: <code>birthdey</code> still finds birthday. Words under five letters must match exactly, because <code>chai</code> is one letter away from <code>hai</code>.</li>
<li><strong>Start of a word</strong> is enough: <code>birth</code> finds birthday.</li>
<li><strong>Every word you type has to match</strong>, so <code>good morning</code> doesn't bring up good night.</li>
</ul>
<h2>Other text it searches</h2>
<ul>
<li>The <strong>description</strong> a sticker's maker typed in WhatsApp's own sticker maker, which WhatsApp stores inside the sticker file.</li>
<li><strong>Sticker pack names</strong>, for stickers from packs.</li>
<li><strong>Your own tags</strong>, which rank above everything else.</li>
</ul>
<h2>How results are ordered</h2>
<p>A tag match ranks first, then an exact word in the sticker's text, then the start of a word, then a match inside a word, then a near-miss spelling. Stickers you send often get a small boost, and ties go to the most recent. Picture matches follow the word matches.</p>
<div class="note"><p><strong>Hit and miss:</strong> Hindi recognition on very stylised lettering. If a sticker isn't found by its words, describe its picture instead; see <a href="{BASE}find-stickers-by-picture/">search by picture</a>.</p></div>""",
    screen("words-on-it", "Searching good night finds stickers with those words on them, in English and Hindi"),
    ["find-stickers-by-picture/", "find-stickers-by-face/", "search-whatsapp-stickers/", "how-it-works/"],
)
text_ld = [
    article_ld("search-stickers-by-text/", "Search WhatsApp stickers by the words on them", "How Sticker Search reads English and Hindi text on WhatsApp stickers, including Hindi typed in English letters.", "assets/app/hindi.webp", about=APP_REF),
    crumbs_ld([("", "Home"), ("search-stickers-by-text/", "Search by text")]),
]

# ------------------------------------------------------------------------------------------
# Guide: search by picture
# ------------------------------------------------------------------------------------------

picture_body = article(
    "find-stickers-by-picture/", "Search by picture",
    "Find a WhatsApp sticker by describing it",
    f"""<div class="answer"><strong>The short answer</strong>Type what the sticker shows, like <code>crying cat</code>, <code>chai</code> or <code>thumbs up</code>. Sticker Search uses an on-device AI model, MobileCLIP, that understands both pictures and words, so it finds stickers with no text on them and you never have to tag anything.</div>
<p>Reaction stickers often have no words at all: a cat in tears, a dog in sunglasses, a cup of chai. You remember what they look like, so that is what you search for.</p>""",
    f"""<h2>How to do it</h2>
<ol class="steps">
<li>Open Sticker Search, or select a word in a chat and choose <strong>Find sticker</strong>.</li>
<li>Type a short description: <code>crying cat</code>, <code>batman</code>, <code>birthday cake</code>, <code>thumbs up</code>.</li>
<li>Stickers whose words match come first; the closest pictures follow.</li>
</ol>
<figure>{screen("describe-it", "Typing crying cat finds stickers of crying cats, in dark mode")}<figcaption>No tags, no words on the stickers.</figcaption></figure>
<h2>What it understands</h2>
<p>MobileCLIP-S0 places every sticker and every phrase in the same space of meaning, so <code>batman</code> lands near pictures of Batman. Short phrases work best: an animal and a mood, a food, a gesture, a character. Each sticker is looked at once, when it is first read; searching afterwards is instant.</p>
<h2 id="image">Have an image and want the sticker?</h2>
<p>That is the other way round: you have a screenshot or a photo and look for the sticker itself. If it was ever sent to you, describe it here and it comes up. If it wasn't, Google Lens looks for the same picture on the web. Both ways are in <a href="{BASE}find-this-sticker/">find this sticker</a>.</p>
<h2>How close is close enough</h2>
<p>A sticker has to be clearly similar to what you typed to be shown, and results stay close to the best match, at most 40 of them. That keeps unrelated stickers out rather than padding the list.</p>
<h2>Groups made the same way</h2>
<p>The same model sorts stickers into groups (People, Kids, Characters, Animals, Food, Emoji, Words, Things) without you doing anything. A sticker only joins a group when the model is fairly sure; the rest stay ungrouped instead of being guessed at. See <a href="{BASE}organise-whatsapp-stickers/">organising stickers</a>.</p>
<div class="note"><p>The model was tuned on a small set of photos, so expect some wrong guesses on drawn stickers. Words on a sticker are always matched exactly and listed first.</p></div>""",
    screen("describe-it", "Search results for crying cat"),
    ["search-stickers-by-text/", "find-stickers-by-face/", "organise-whatsapp-stickers/", "how-it-works/"],
)
picture_ld = [
    article_ld("find-stickers-by-picture/", "Find a WhatsApp sticker by describing it", "Search WhatsApp stickers by what they show with on-device AI (MobileCLIP), no tagging needed.", "assets/app/describe-it.webp", about=APP_REF),
    crumbs_ld([("", "Home"), ("find-stickers-by-picture/", "Search by picture")]),
]

# ------------------------------------------------------------------------------------------
# Guide: search by face
# ------------------------------------------------------------------------------------------

face_body = article(
    "find-stickers-by-face/", "Search by face",
    "Find every WhatsApp sticker a friend is in",
    f"""<div class="answer"><strong>The short answer</strong>Sticker Search groups stickers made from photos of people by who is in them, with face recognition that runs on your phone. Tap a face to see all their stickers, give them a name once, and from then on typing the name finds them.</div>
<p>Friends turn each other into stickers. After a while there are dozens of one person, spread across years of chats. Here is how to gather them.</p>""",
    f"""<h2>How to do it</h2>
<ol class="steps">
<li>Open Sticker Search. A row of faces appears above your stickers once the app has found someone in more than one sticker.</li>
<li>Tap a face to see every sticker they are in.</li>
<li>Tap <strong>Name them</strong>, or hold the face, and type a name.</li>
<li>Now type that name anywhere you search, including from a chat, to open their stickers.</li>
</ol>
<figure>{screen("faces", "Stickers of one friend, picked from the row of faces")}<figcaption>Tap a face, or the name you gave it.</figcaption></figure>
<h2>Merging and fixing</h2>
<ul>
<li><strong>Same person twice?</strong> Give both faces the same name and they merge.</li>
<li><strong>The row of faces</strong> can be hidden in Settings, under the sticker sheet options.</li>
</ul>
<h2>How faces are matched</h2>
<p>Faces are found with ML Kit, straightened so the eyes and mouth line up, and turned into a short list of numbers by a small face-recognition model (SFace). Faces whose numbers are close enough belong to the same person. Up to three faces per sticker are used, and tiny faces are skipped.</p>
<div class="note"><p>Face data never leaves the phone{since("0.6", "", ": the app has no internet permission")}, and the names you give are stored only in its own storage. See the <a href="{BASE}privacy/">privacy policy</a>.</p></div>""",
    screen("faces", "Stickers grouped by the person in them"),
    ["search-stickers-by-text/", "find-stickers-by-picture/", "privacy/", "organise-whatsapp-stickers/"],
)
face_ld = [
    article_ld("find-stickers-by-face/", "Find every WhatsApp sticker a friend is in", "Group and search WhatsApp stickers by face, with on-device face recognition.", "assets/app/faces.webp", about=APP_REF),
    crumbs_ld([("", "Home"), ("find-stickers-by-face/", "Search by face")]),
]

# ------------------------------------------------------------------------------------------
# Guide: sound stickers
# ------------------------------------------------------------------------------------------

SOUND_FAQ = [
    ("What are WhatsApp sound stickers?",
     "Stickers that carry a short sound. In the chat they show a small speaker; the sound stays off until the sticker or its speaker is tapped, then plays three times, matching the animation's loops."),
    ("Can everyone make sound stickers on WhatsApp now?",
     "Yes. On 9 December 2026 WhatsApp said that everyone can now make sound stickers, on Android and iPhone. Update WhatsApp from the Play Store or App Store; new features switch on in stages, so it can take a few days to reach your account."),
    ("How long can a WhatsApp sticker sound be?",
     "Reports of the release give up to 5 seconds for a recording or a video's sound. Android Authority's look inside the beta found up to 10 seconds for a sound on a photo sticker. WhatsApp trims a longer sound itself and lets you choose where it starts."),
    ("Why is there no sound button in my WhatsApp sticker maker?",
     "Either WhatsApp needs updating or the feature hasn't reached your account yet. Update WhatsApp, close and reopen it, and look again over the next few days. The sound button is at the top of the editor, after you pick a photo or video under Create sticker."),
    ("Can I make sound stickers on iPhone?",
     "Yes, in WhatsApp itself: sound stickers came to WhatsApp for iPhone and Android. Sticker Search, the free helper app on this page, is for Android only."),
    ("Where can I get or download sound stickers and sound sticker packs?",
     "Three ways: make them in WhatsApp's own sticker maker, keep ones friends send you (tap the sticker, then Add to Favourites), or add a sticker pack from an app that includes sounds. WhatsApp has accepted sounds in other apps' packs since 10 December 2026; packs made without them arrive silent. A short video with sound can become a sound sticker too: Create sticker, pick the video and keep its original sound."),
    ("Can another app send a WhatsApp sticker with sound?",
     "Through a sticker pack, yes. Since 10 December 2026 an app can offer WhatsApp a pack whose stickers have sounds: you tap Add once, and then send them from WhatsApp's own sticker tray. A keyboard or share sheet still hands WhatsApp only the picture. A sound sticker WhatsApp already has keeps its sound when sent, because WhatsApp recognises the file."),
    ("Can I send a sound sticker to a WhatsApp channel?", "No. WhatsApp says stickers with sound can't be sent to channels; they work in personal and group chats."),
    ("How do I make a sound sticker from a song or a voice note?",
     "In WhatsApp's sticker maker choose File and pick the audio file. With Sticker Search you can also trim a song, record your voice or take the sound from any video, then "
     + since("0.5", "add the finished sticker to WhatsApp with one tap.", "hand both pieces to WhatsApp's maker.")),
    # Added 14 Dec 2026 for what people search: "how to send sticker with sound", "whatsapp sound sticker app".
    ("Why can't I hear a sound sticker?",
     "Sound stickers stay muted until you tap the sticker or its small speaker. If tapping plays nothing, turn up the media volume (not the ringer), check that Bluetooth earphones aren't connected, and update WhatsApp. Stickers from keyboards, and from packs made without sounds, are silent by design."),
    ("How do I send a sticker with sound in WhatsApp?",
     "Make it in Create sticker with a sound (see the steps above) and send it; after that it sits in your sticker tray with its sound, so you send it again with one tap like any sticker. To keep one a friend sent, tap it and choose Add to Favourites."),
    ("Is there an app for WhatsApp sound stickers?",
     "WhatsApp's own sticker maker can add a sound, and it is built in. Sticker Search is a free, open-source Android app that does more: it frames a photo or reuses a sticker, cuts the right part of a song or video, and finds the sound stickers already in your chats. "
     + since("0.5", "One tap adds what you make to WhatsApp's sticker tray, and it comes with 207 ready-made sound stickers in 16 languages.", "It then saves both pieces for WhatsApp's maker.")),
]
sound_steps_wa = [
    "Update WhatsApp from the Play Store or App Store. Then open any chat, tap the sticker icon in the message box and choose <strong>Create sticker</strong>.",
    "Pick a photo or a video from your gallery. A video becomes an animated sticker.",
    "Tap the sound button at the top of the editor to open <strong>Add sound</strong>.",
    "Choose <strong>Record</strong> for your voice, <strong>File</strong> for an audio file on your phone, <strong>Original sound</strong> to keep a video's own audio, or search WhatsApp's sounds and effects.",
    "Use <strong>Adjust sound</strong> to pick where it starts, then <strong>Use this sound</strong>.",
    "Send it. The sticker is saved to your stickers with its sound.",
]
sound_steps_ss = [
    "Open Sticker Search, go to the <strong>Sounds</strong> tab and tap <strong>Make a sound sticker</strong> (or tap any sticker and choose <strong>Add a sound</strong>).",
    "Choose a <strong>Photo</strong> and frame it as a circle, rounded square or whole picture with a white outline, or pick one of <strong>Your stickers</strong> (moving ones stay moving).",
    "Add a sound: <strong>Record</strong>, <strong>Audio file</strong> (a song works) or <strong>From a video</strong>. Drag the highlighted part of the wave to choose what plays; turn on <strong>Make it louder</strong> for a quiet recording.",
    "Tap the speaker to hear it the way WhatsApp will play it, name it and <strong>Save sound sticker</strong>.",
    since("0.5", "Tap <strong>Add to WhatsApp</strong>, then <strong>Add</strong> when WhatsApp asks. Everything you made is now in WhatsApp's sticker tray, each with its sound, in a pack called <strong>My sounds</strong>. After you make more, tap <strong>Update in WhatsApp</strong>.",
          "Tap <strong>Save to phone</strong>, then follow the taps the app shows in WhatsApp: Create sticker, pick the picture, Add sound, File, pick the sound, Use this sound."),
]

PACK_SOUNDS = {p: json.loads((ROOT / "app/src/main/assets/packs" / p / "pack.json").read_text(encoding="utf-8"))["stickers"] for p in SOUND_ORDER}
STICKER_ALT = {i["file"]: i["alt"] for i in json.loads((ROOT / "store-listing" / "free-stickers.json").read_text(encoding="utf-8"))}


def sound_grid(files, lang, eager=0, save=True):
    """Sound stickers that play when tapped; with save, links to their picture and their MP3."""
    g, names = SOUNDS[lang], SOUND_NAMES[lang]
    cells = "".join(
        f'<li><button class="hear" type="button" data-sound="{BASE}assets/sounds/{f}.mp3" aria-label="{esc(g["hear"])}: {esc(names[f])}">'
        f'<img src="{BASE}assets/stickers/{f}.webp" width="512" height="512" alt="{esc(STICKER_ALT[f] if lang == "en" else names[f])}"'
        f'{"" if n < eager else " loading=" + chr(34) + "lazy" + chr(34)} decoding="async"><span class="spk">{ICON["volume"]}</span></button>'
        f'<strong class="hear-name">{names[f]}</strong>'
        + (f'<div class="give"><a class="btn" href="{BASE}assets/stickers/{f}.webp" download>{g["picture"]}</a>'
           f'<a class="btn" href="{BASE}assets/sounds/{f}.mp3" download>{g["sound"]}</a></div>' if save else "") + "</li>"
        for n, f in enumerate(files))
    return f'<ul class="give-grid{"" if save else " give-grid--few"}">{cells}</ul>'


def animal_items(lang):
    """The photo animals with sound: the website's own set, the desi memes in Hindi, or the app's pack in the newer languages."""
    if lang == "hi":
        return [(x["file"], x["name"], x["about"], x["file"]) for p in MEME_PACKS.values() for x in p]
    if lang in FUNNY:
        return web_items(lang, FUNNY[lang])
    return [(f"{lang}-{x['file']}", x["name"], f"{x['name']} ({more_l.WORD[lang]}: {SHOWS[lang][x['file']]})", x["file"])
            for x in json.loads((ROOT / f"app/src/main/assets/packs/funny-{lang}/pack.json").read_text(encoding="utf-8"))["stickers"]]


SOUND_SCRIPT = f'<script src="{BASE}assets/hear-stickers.js" defer></script>'


def sound_teaser(lang):
    """A taste of the download page, on that language's sound sticker guide."""
    g = SOUNDS[lang]
    first = {"hi": ["kya-baat-hai", "chai", "naya-saal-mubarak", "good-night-moon"], "id": ["omg", "aaah", "terompet-tahun-baru", "whyyy-crying-cat"]}.get(
        lang, ["whyyy-crying-cat", "aaah", "happy-birthday-cake", "2027-fireworks"])
    return f"""<section class="teaser" aria-label="{esc(g["name"])}"><h2>{g["teaser"][0]}</h2>{sound_grid(first, lang, save=False)}
<p><a class="btn btn--primary" href="{BASE}{g["path"]}">{ICON["volume"]} {g["teaser"][1]}</a></p></section>{SOUND_SCRIPT}"""


def sound_page(lang, g):
    path, c, guide = g["path"], CHROME[lang], TRANSLATIONS[0].get(lang, "sound-stickers/")
    put = lambda t: t.replace("{BASE}", BASE).replace("{GUIDE}", BASE + guide)
    trail = [("", c["home"])] + ([(guide, "Sound stickers" if lang == "en" else GUIDE_NAMES[lang])] if lang in TRANSLATIONS[0] else []) + [(path, g["crumb"])]
    here = [(p, n) for p, n in LOCAL_PAGES.get(lang, []) if p != path]
    more = (related(["sound-stickers/", "stickers/", "stickers/happy-new-year/", "whatsapp-sticker-maker/"]) if lang == "en"
            else related([p for p, _ in here], lang, [(p, n, "") for p, n in here]))
    animals = animal_items(lang)
    # The animals first: they are what people ask for ("stiker suara lucu"), and the New Year ones last.
    order = [p for p in ("funny", "everyday", "new-year") if p in g["packs"]]
    grid = {p: meme_grid(animals, lang, 4) if p == "funny" else sound_grid([x["file"] for x in PACK_SOUNDS[p]], lang) for p in order}
    grids = "".join(f'<section class="give-sec{" give-sec--first" if n == 0 else ""}" id="{p}"><h2>{g["packs"][p][0]}</h2><p>{g["packs"][p][1]}</p>'
                    f'{grid[p]}</section>{app_strip(lang) if n == 0 else ""}' for n, p in enumerate(order))
    body = f"""<article class="doc"><div class="wrap">
{crumbs_html(trail)}
<h1>{g["h1"]}</h1>
<div class="prose" style="margin-top:var(--space-lg)"><div class="answer">{put(g["lead"])}</div></div>
{grids}
{lang_switch(path).replace('class="', 'class="after-grid ')}
<div class="prose">
<h2 id="add">{g["steps_h"]}</h2>
<ol class="steps">{"".join(f"<li>{x}</li>" for x in g["steps"])}</ol>
<div class="note"><p>{put(g["note"])}</p></div>
<h2 id="app">{g["app_h"]}</h2><p>{put(g["app"])}</p>
<h2>{g["own_h"]}</h2><p>{put(g["own"])}</p>
<h2 id="faq">{g["faq_h"]}</h2>
{faq_html([(q, put(a)) for q, a in g["faq"]])}
{more}
</div>
</div></article>
{close_band(lang=lang, stickers=("speaker", "micLoud", "aaah", "kyaBaat"))}
{meme_script(lang)}"""
    every = [(n, f, snd, MEME_MS[snd], a) for f, n, a, snd in animals] + [(SOUND_NAMES[lang][x["file"]], x["file"], x["file"], x["ms"], x["about"]) for p in order if p != "funny" for x in PACK_SOUNDS[p]]
    ld = [
        {"@context": "https://schema.org", "@type": "CollectionPage", "@id": LIVE + path + "#page", "url": LIVE + path, "name": g["h1"],
         "description": g["desc"], "inLanguage": lang, "datePublished": iso(FIRST_PUBLISHED[path]), "dateModified": iso(updated(path)),
         "isPartOf": {"@id": SITE_NODE["@id"]}, "author": AUTHOR, "isAccessibleForFree": True, "license": f"{REPO}/blob/main/LICENSE",
         "mainEntity": {"@type": "ItemList", "numberOfItems": len(every), "itemListElement": [
             {"@type": "ListItem", "position": n + 1, "item": {
                 "@type": "AudioObject", "name": name, "contentUrl": LIVE + f"assets/sounds/{snd}.mp3", "encodingFormat": "audio/mpeg",
                 "duration": f"PT{ms / 1000:.1f}S", "thumbnailUrl": LIVE + f"assets/stickers/{f}.webp",
                 **({"description": about} if lang == "en" else {})}} for n, (name, f, snd, ms, about) in enumerate(every)]}},
        crumbs_ld(trail),
    ]
    return body, ld


sound_body = article(
    "sound-stickers/", "Sound stickers",
    "WhatsApp sound stickers: how to make a sticker with sound",
    f"""<div class="answer"><strong>The short answer</strong>Since 9 December 2026 everyone on WhatsApp can make sound stickers, on Android and iPhone. In any chat, open stickers, tap <strong>Create sticker</strong>, pick a photo or video, tap the sound button at the top of the editor and record your voice, pick an audio file or keep the video's own sound, then <strong>Use this sound</strong>. A recording can run up to 5 seconds. Sticker Search, a free Android app, helps you frame the picture, cut the right part of a song and keep every sound sticker you make.</div>
<p>WhatsApp stickers can now play sound. A sound sticker looks like any other sticker with a small speaker on it; tap it and it plays your voice, a laugh, a line from a song or a sound effect. Here is how to make one, where to get more, the limits, and what to do when the sound button is missing.</p>
{sound_teaser("en")}
{lang_switch("sound-stickers/")}
<nav class="toc" aria-label="On this page"><strong>On this page</strong><ol>
<li><a href="#what">What a sound sticker is</a></li><li><a href="#whatsapp">Make one in WhatsApp</a></li>
<li><a href="#no-button">No sound button?</a></li><li><a href="#send">Send one, and hear one</a></li>
<li><a href="#no-sound">Sound sticker not playing?</a></li><li><a href="#get">Where to get sound stickers</a></li>
<li><a href="#sticker-search">Make one with Sticker Search</a></li><li><a href="#yours">Find the ones you have</a></li>
<li><a href="#limits">Limits and rules</a></li><li><a href="#apps">How other apps add sound</a></li>
<li><a href="#faq">Questions</a></li><li><a href="#sources">Sources</a></li></ol></nav>""",
    f"""<h2 id="what">What a WhatsApp sound sticker is</h2>
<p>An ordinary sticker plus a short sound clip. The person who gets it sees a small audio icon; the sound is muted until they tap it, and then it plays three times, matching the sticker's three animation loops. Sticker and sound are both end-to-end encrypted.</p>
<p>WhatsApp first tested sound stickers in Android beta 2.26.41.3 in October 2026, began rolling them out with Android beta 2.26.47.1 and iOS beta 26.46.10.70 in late November, and on 9 December 2026 said on X that everyone can now make them.</p>
<h2 id="whatsapp">How to make a sound sticker in WhatsApp</h2>
<p>The steps are the same on Android and iPhone.</p>
<ol class="steps">{"".join(f"<li>{s}</li>" for s in sound_steps_wa)}</ol>
<h2 id="no-button">No sound button in the sticker editor?</h2>
<ul>
<li><strong>Update WhatsApp</strong> from the Play Store or App Store, then close it fully and open it again.</li>
<li><strong>Give it a few days.</strong> WhatsApp switches new features on in stages, so the button can appear a few days after the 9 December announcement, even on the latest version.</li>
<li><strong>Look in the right place.</strong> The sound button only appears in the editor, after you pick a photo or video under <strong>Create sticker</strong>. A sticker you already have can't be given a sound where it is; make it again from its picture (Sticker Search saves the picture for you).</li>
<li><strong>Channels can't take them.</strong> Sound stickers work in personal and group chats, not in channels.</li>
</ul>
<h2 id="send">How to send a sound sticker, and hear one</h2>
<ul>
<li><strong>Send one you made.</strong> After <strong>Use this sound</strong>, send it from the editor. It is then in your sticker tray with its sound, so next time it is one tap, like any sticker.</li>
<li><strong>Send one again later.</strong> Open the sticker tray in any chat and tap it. WhatsApp sends the sound with it every time.</li>
<li><strong>Keep one a friend sent.</strong> Tap the sticker in the chat and choose <strong>Add to Favourites</strong>; it stays in the star tab with its sound.</li>
<li><strong>Hear one.</strong> A sound sticker shows a small speaker and stays muted until you tap the sticker or the speaker. Then the sound plays three times, once for each loop of the animation.</li>
</ul>
<h2 id="no-sound">Sound sticker not playing?</h2>
<ul>
<li><strong>Tap it.</strong> Sound stickers never play by themselves; a tap on the sticker or its speaker turns the sound on.</li>
<li><strong>Turn up the media volume.</strong> The sound plays at media volume, not ringer volume. Press a volume key and raise the media slider, and check no Bluetooth earphones or speaker are connected.</li>
<li><strong>Update WhatsApp on both phones.</strong> Sound stickers are new (December 2026); an out-of-date WhatsApp may show the picture without its sound.</li>
<li><strong>Check where it came from.</strong> A sticker sent from a keyboard is silent, and so is one from a pack made without sounds, or a sound sticker saved as an image and sent again.</li>
</ul>
<h2 id="get">Where to get sound stickers</h2>
<p>Hear and download <a href="{BASE}sound-stickers/download/">42 free sound stickers here</a>, each a picture and an MP3 to join in Create sticker. Beyond those, there are four ways to get them:</p>
<ul>
<li><strong>Make them</strong>, as above, from a photo, a video or a sticker-style picture.</li>
<li><strong>Keep the ones friends send.</strong> Tap a sound sticker in a chat and choose <strong>Add to Favourites</strong>; it stays in your stickers with its sound.</li>
<li><strong>Turn a short video into one.</strong> Pick the clip in Create sticker and keep its <strong>Original sound</strong>.</li>
<li><strong>Add a pack that has sounds.</strong> Since 10 December 2026 sticker packs from other apps can carry them. The app offers the pack, you tap <strong>Add</strong> in WhatsApp once, and it is in your sticker tray.{since("0.5", " Sticker Search comes with two: <strong>New Year sounds</strong> and <strong>Everyday sounds</strong>.", "")}</li>
</ul>
<p>Not every "sound sticker pack" has sounds: one made before December 2026, or by an app that leaves them out, arrives silent. You need an up-to-date WhatsApp too. If a pack comes as videos, turn each into a sticker as above.</p>
<h2 id="sticker-search">How to make a sound sticker with Sticker Search</h2>
<p>WhatsApp's maker is quick for a voice note, but it is hard to frame a photo nicely, cut the right second out of a song, or reuse a sticker you already love. Sticker Search does that part, free and offline, and keeps every sound sticker you make.</p>
<figure>{screen("maker", "Making a sound sticker in Sticker Search: a round photo sticker and a sound trimmed on its wave")}<figcaption>Frame the picture, trim the sound, hear it as WhatsApp will play it.</figcaption></figure>
<ol class="steps">{"".join(f"<li>{s}</li>" for s in sound_steps_ss)}</ol>
{since("0.5", "<p>Moving stickers and still ones go into the same pack. With a WhatsApp from before December 2026, the app saves the picture and the sound instead and shows the taps in WhatsApp's own maker. You can also share", "<p>Animated stickers are saved as a short video with the sound inside, which WhatsApp's maker turns into a moving sticker and keeps as its <strong>Original sound</strong>. You can also share")} any sound sticker you make as a video that plays with sound in any app, share just the sound, rename or delete it.</p>
<figure>{screen("sounds-tab", "The Sounds tab, with sound stickers made in the app")}<figcaption>Everything you make stays in the Sounds tab.</figcaption></figure>
<h2 id="yours">Find the sound stickers you already have</h2>
<p>Sound stickers people send you are marked with a speaker in Sticker Search and gathered in a <strong>Sound</strong> group: type <code>sound</code>, <code>audio</code> or <code>voice</code> to open it. The app sends them exactly as they are, so WhatsApp can put their sound back on.</p>
<h2 id="limits">Limits and rules</h2>
<div class="table-wrap"><table>
<tr><th>Rule</th><th>Detail</th></tr>
<tr><td>Who can make them</td><td>Everyone, on WhatsApp for Android and iPhone, since 9 December 2026 (it may take a few days to reach your account).</td></tr>
<tr><td>Sound length</td><td>Up to 5 s for a recording or a video's sound, in reports of the release. Android Authority's look inside the beta found up to 10 s on a photo sticker. WhatsApp trims longer sounds and lets you pick the start.</td></tr>
<tr><td>Sound sources</td><td>Recording, any audio file the phone can play, a video's original sound, or WhatsApp's sounds and effects.</td></tr>
<tr><td>Playback</td><td>Muted until tapped, then three times.</td></tr>
<tr><td>Where it can go</td><td>Personal and group chats. Not channels.</td></tr>
<tr><td>Saving</td><td>Sound stickers you make, send or favourite stay in your WhatsApp stickers with their sound.</td></tr>
</table></div>
<h2 id="apps">How other sticker apps add sound</h2>
<p>Reading WhatsApp's code shows how sound stickers are built. The sticker file only carries a fingerprint of its sound (a <code>sound-sha256</code> entry in its metadata); the sound itself is stored separately, inside WhatsApp's private storage, and travels as a second attachment. WhatsApp looks the sound up by the sticker's own fingerprint when it sends it.</p>
<p>Until December 2026 only WhatsApp's own maker could supply that sound. On 10 December WhatsApp opened a second way: its <a href="https://github.com/WhatsApp/stickers">third-party sticker packs</a> can now name a sound for each sticker. The rules are short: up to 10 seconds and 256 KB each, as Opus or AAC, and WhatsApp for Android 2.26.48.10 or newer. One sound that breaks a rule and WhatsApp turns the whole pack down.</p>
<p>Other routes still carry no sound: a keyboard can only hand WhatsApp an image, and WhatsApp's send-sticker command takes a single image from approved apps only.</p>
<p>One more thing worth knowing: a sound sticker WhatsApp already has keeps its sound when it is sent again untouched. The full research is in the project's <a href="{REPO}/blob/main/docs/SOUND-STICKERS.md">sound sticker notes</a>.</p>
<h2 id="faq">Questions about WhatsApp sound stickers</h2>
{faq_html(SOUND_FAQ)}
<h2 id="sources">Sources</h2>
<ul>
<li>Digit, <a href="https://www.digit.in/news/apps/whatsapp-launches-sound-stickers-here-is-how-you-can-make-them.html">WhatsApp launches sound stickers</a>, with WhatsApp's post on X of 9 December 2026, and Business Today, <a href="https://www.businesstoday.in/technology/news/story/whatsapp-sound-stickers-roll-out-to-everyone-heres-how-to-create-stickers-572269-2026-12-10">sound stickers roll out to everyone</a>, 10 December 2026</li>
<li>tbreak, <a href="https://tbreak.com/whatsapp-sound-stickers-rolling-out/">WhatsApp is rolling out new sound stickers to some users</a>, November 2026</li>
<li>WABetaInfo, <a href="https://wabetainfo.com/whatsapp-is-rolling-out-new-sound-sticker-messages-on-android/">sound sticker messages on Android</a> and <a href="https://wabetainfo.com/whatsapp-is-rolling-out-sticker-messages-with-audio-on-ios/">on iOS</a>, November 2026</li>
<li>Android Authority, <a href="https://www.androidauthority.com/whatsapp-sound-stickers-apk-teardown-3724247/">APK teardown of WhatsApp 2.26.41.11</a>, October 2026</li>
<li>WhatsApp, <a href="https://github.com/WhatsApp/stickers">sticker packs from other apps</a>, with sounds since 10 December 2026</li>
<li>WhatsApp 2.26.46.82 and 2.26.49.97 for Android, read and tried on a Galaxy S25</li>
</ul>""",
    screen("sound-group", "The Sound group, listing the sound stickers from your chats"),
    ["stickers/", "whatsapp-sticker-maker/", "fix-frozen-animated-stickers/", "send-stickers-with-any-keyboard/", "search-stickers-by-text/", "faq/"],
    close_band("Make your first sound sticker", "Sticker Search is free, open source and works offline on Android 10 and newer.", ("speaker", "micLoud", "aaah", "kyaBaat")),
)
sound_ld = [
    article_ld("sound-stickers/", "WhatsApp sound stickers: how to make a sticker with sound", "How to make a WhatsApp sticker with sound on Android and iPhone now that it is open to everyone, what to do with no sound button, where to get sound stickers, and the time limits.", "assets/app/maker.webp", "Article", APP_REF),
    crumbs_ld([("", "Home"), ("sound-stickers/", "Sound stickers")]),
]

# ------------------------------------------------------------------------------------------
# The sound sticker guide in Spanish and Portuguese. Google Trends (Nov-Dec 2026): "sticker con audio"
# is searched about three times as often as "sound sticker", and "figurinha com som" about 1.5 times.
# WhatsApp's own labels are quoted only where they are certain (Crear sticker / Criar figurinha);
# Sticker Search's buttons stay in English, because the app is in English.
# ------------------------------------------------------------------------------------------

ES_PATH, PT_PATH = "es/stickers-con-audio/", "pt/figurinhas-com-som/"

ES_FAQ = [
    ("¿Qué son los stickers con audio de WhatsApp?",
     "Stickers que llevan un sonido corto. En el chat muestran un pequeño altavoz; el sonido está silenciado hasta que tocas el sticker o su altavoz, y entonces suena tres veces, al ritmo de la animación."),
    ("¿Ya puede todo el mundo hacer stickers con sonido en WhatsApp?",
     "Sí. El 9 de diciembre de 2026 WhatsApp anunció que ya todos pueden crear stickers con sonido, en Android y iPhone. Actualiza WhatsApp desde Play Store o App Store; las funciones se activan por etapas, así que puede tardar unos días en llegar a tu cuenta."),
    ("¿Cuánto puede durar el audio de un sticker?",
     "Según las noticias del lanzamiento, hasta 5 segundos para una grabación o el sonido de un video. El análisis de la beta de Android Authority encontró hasta 10 segundos en un sticker hecho con una foto. WhatsApp recorta un audio más largo y te deja elegir dónde empieza."),
    ("¿Por qué no me aparece el botón de sonido?",
     "WhatsApp necesita actualizarse o la función todavía no llega a tu cuenta. Actualiza, cierra y vuelve a abrir WhatsApp, y revisa otra vez en unos días. El botón está arriba en el editor, después de elegir una foto o un video en Crear sticker."),
    ("¿Puedo hacer stickers con audio en iPhone?",
     "Sí, en el propio WhatsApp: la función llegó a WhatsApp para iPhone y Android. Sticker Search, la app gratuita de esta página, es solo para Android."),
    ("¿Dónde consigo stickers con audio o paquetes de stickers con sonido?",
     "De tres formas: hazlos en el creador de stickers de WhatsApp, guarda los que te envían (toca el sticker y añádelo a favoritos) o añade un paquete de una app que incluya sonidos. WhatsApp admite sonido en los paquetes de otras apps desde el 10 de diciembre de 2026; los que se hicieron sin sonido llegan mudos. Un video corto con sonido también puede convertirse en un sticker con audio."),
    ("¿Puedo enviar un sticker con audio a un canal?",
     "No. Los stickers con sonido funcionan en chats individuales y grupos, no en canales."),
]
PT_FAQ = [
    ("O que são figurinhas com som no WhatsApp?",
     "Figurinhas que trazem um som curto. Na conversa elas mostram um pequeno alto-falante; o som fica mudo até você tocar na figurinha ou no alto-falante, e aí toca três vezes, no ritmo da animação."),
    ("Todo mundo já pode fazer figurinha com som no WhatsApp?",
     "Sim. Em 9 de dezembro de 2026 o WhatsApp anunciou que todo mundo já pode criar figurinhas com som, no Android e no iPhone. Atualize o WhatsApp pela Play Store ou App Store; os recursos são liberados em etapas, então pode levar alguns dias para chegar à sua conta."),
    ("Quanto tempo pode ter o som de uma figurinha?",
     "Segundo as notícias do lançamento, até 5 segundos para uma gravação ou o som de um vídeo. A análise do beta feita pelo Android Authority encontrou até 10 segundos numa figurinha feita com foto. O WhatsApp corta um áudio mais longo e deixa você escolher onde ele começa."),
    ("Por que o botão de som não aparece?",
     "O WhatsApp precisa ser atualizado ou o recurso ainda não chegou à sua conta. Atualize, feche e abra o WhatsApp de novo, e confira outra vez em alguns dias. O botão fica no topo do editor, depois de escolher uma foto ou um vídeo em Criar figurinha."),
    ("Dá para fazer figurinha com som no iPhone?",
     "Sim, no próprio WhatsApp: o recurso chegou ao WhatsApp para iPhone e Android. O Sticker Search, o app gratuito desta página, é só para Android."),
    ("Onde consigo figurinhas com som ou pacotes de figurinhas com áudio?",
     "De três jeitos: faça no criador de figurinhas do WhatsApp, guarde as que você recebe (toque na figurinha e adicione aos favoritos) ou adicione um pacote de um app que inclua sons. O WhatsApp aceita som nos pacotes de outros apps desde 10 de dezembro de 2026; os que foram feitos sem som chegam mudos. Um vídeo curto com som também pode virar uma figurinha com som."),
    ("Posso mandar figurinha com som em um canal?",
     "Não. Figurinhas com som funcionam em conversas individuais e grupos, não em canais."),
]

es_steps_wa = [
    "Actualiza WhatsApp desde Play Store o App Store. Abre cualquier chat, toca el icono de stickers en la caja de texto y elige <strong>Crear sticker</strong>.",
    "Elige una foto o un video de tu galería. Un video se convierte en un sticker animado.",
    "Toca el botón de sonido en la parte superior del editor.",
    "Graba tu voz, elige un archivo de audio del teléfono (una canción sirve), deja el sonido original del video o busca entre los sonidos y efectos de WhatsApp.",
    "Ajusta dónde empieza el sonido, confírmalo y envía el sticker. Queda guardado en tus stickers con su audio.",
]
pt_steps_wa = [
    "Atualize o WhatsApp pela Play Store ou App Store. Abra qualquer conversa, toque no ícone de figurinhas na caixa de mensagem e escolha <strong>Criar figurinha</strong>.",
    "Escolha uma foto ou um vídeo da galeria. Um vídeo vira uma figurinha animada.",
    "Toque no botão de som no topo do editor.",
    "Grave sua voz, escolha um arquivo de áudio do celular (uma música serve), mantenha o som original do vídeo ou procure nos sons e efeitos do WhatsApp.",
    "Ajuste onde o som começa, confirme e envie a figurinha. Ela fica salva nas suas figurinhas com o áudio.",
]
SOURCES_EN = f"""<li>Digit, <a href="https://www.digit.in/news/apps/whatsapp-launches-sound-stickers-here-is-how-you-can-make-them.html">WhatsApp launches sound stickers</a>, 10/12/2026</li>
<li>Business Today, <a href="https://www.businesstoday.in/technology/news/story/whatsapp-sound-stickers-roll-out-to-everyone-heres-how-to-create-stickers-572269-2026-12-10">WhatsApp sound stickers roll out to everyone</a>, 10/12/2026</li>
<li>Android Authority, <a href="https://www.androidauthority.com/whatsapp-sound-stickers-apk-teardown-3724247/">WhatsApp sound stickers APK teardown</a>, 10/2026</li>
<li><a href="{REPO}/blob/main/docs/SOUND-STICKERS.md">Sticker Search: sound sticker notes</a> (WhatsApp 2.26.46.82)</li>"""

es_body = article(
    ES_PATH, "Stickers con audio",
    "Cómo hacer stickers con audio en WhatsApp",
    f"""<div class="answer"><strong>Respuesta corta</strong>Desde el 9 de diciembre de 2026 todos pueden hacer stickers con sonido en WhatsApp, en Android y iPhone. En cualquier chat abre los stickers, toca <strong>Crear sticker</strong>, elige una foto o un video, toca el botón de sonido arriba del editor y graba tu voz, elige un audio o deja el sonido del video. Una grabación puede durar hasta 5 segundos. Sticker Search, una app gratuita para Android, te ayuda a enmarcar la foto, recortar la parte justa de una canción y guardar todos tus stickers con audio.</div>
<p>Los stickers de WhatsApp ya pueden sonar. Un sticker con audio se ve como cualquier otro, con un pequeño altavoz; al tocarlo suena tu voz, una risa, un trozo de canción o un efecto. Aquí tienes cómo hacerlo, dónde conseguir más, los límites y qué hacer si no ves el botón de sonido.</p>
{sound_teaser("es")}
{lang_switch(ES_PATH)}""",
    f"""<h2 id="whatsapp">Cómo hacer un sticker con audio en WhatsApp</h2>
<p>Los pasos son los mismos en Android y en iPhone.</p>
<ol class="steps">{"".join(f"<li>{x}</li>" for x in es_steps_wa)}</ol>
<p>Quien lo recibe ve un pequeño icono de audio. El sonido está silenciado hasta que lo toca, y entonces suena tres veces. El sticker y su audio van cifrados de extremo a extremo.</p>
<h2 id="sin-boton">¿No aparece el botón de sonido?</h2>
<ul>
<li><strong>Actualiza WhatsApp</strong> desde Play Store o App Store, ciérralo del todo y ábrelo de nuevo.</li>
<li><strong>Espera unos días.</strong> WhatsApp activa las funciones por etapas: el botón puede aparecer unos días después del anuncio del 9 de diciembre, incluso con la última versión.</li>
<li><strong>Búscalo en el lugar correcto.</strong> El botón solo aparece en el editor, después de elegir una foto o un video en <strong>Crear sticker</strong>. A un sticker que ya tienes no se le puede añadir sonido; hay que hacerlo de nuevo a partir de su imagen.</li>
<li><strong>Canales no.</strong> Los stickers con audio funcionan en chats y grupos, no en canales.</li>
</ul>
<h2 id="conseguir">Dónde conseguir stickers con audio</h2>
<p>Hay tres formas de siempre, y una cuarta desde el 10 de diciembre de 2026:</p>
<ul>
<li><strong>Hacerlos tú</strong>, como arriba, con una foto o un video.</li>
<li><strong>Guardar los que te envían.</strong> Toca un sticker con audio en un chat y añádelo a favoritos: se queda en tus stickers con su sonido.</li>
<li><strong>Convertir un video corto.</strong> Elige el clip en Crear sticker y deja su sonido original.</li>
<li><strong>Añadir un paquete con sonido.</strong> Los paquetes de otras apps ya pueden llevarlo: la app te lo ofrece, lo añades una vez en WhatsApp y queda en tu bandeja de stickers.{since("0.5", " Sticker Search trae dos: uno de Año Nuevo y otro para cada día.", "")}</li>
</ul>
<p>No todos los "paquetes de stickers con sonido" lo tienen: los que se hicieron antes de diciembre de 2026, o en apps que no lo incluyen, llegan mudos. También necesitas un WhatsApp actualizado. Si un paquete viene en forma de videos, convierte cada uno en sticker como arriba.</p>
<h2 id="sticker-search">Hazlos más fácil con Sticker Search</h2>
<p>El creador de WhatsApp es rápido para una nota de voz, pero cuesta enmarcar bien una foto, recortar el segundo justo de una canción o reutilizar un sticker que te encanta. Sticker Search hace esa parte, gratis y sin internet, y guarda cada sticker con audio que haces. La app está en inglés; los nombres de los botones van entre paréntesis.</p>
<figure>{screen("maker", "El creador de stickers con audio de Sticker Search: una foto redonda y un sonido recortado sobre su onda")}<figcaption>Enmarca la foto, recorta el sonido y escúchalo como lo reproducirá WhatsApp.</figcaption></figure>
<ol class="steps">
<li>Abre Sticker Search, ve a la pestaña de sonidos (<strong>Sounds</strong>) y toca <strong>Make a sound sticker</strong>.</li>
<li>Elige una foto y enmárcala como círculo, cuadrado redondeado o imagen completa con borde blanco, o elige uno de tus stickers.</li>
<li>Añade un sonido: graba tu voz, elige un archivo de audio (una canción sirve) o sácalo de un video. Arrastra la parte marcada de la onda para elegir qué suena.</li>
{since("0.5", '<li>Toca <strong>Add to WhatsApp</strong> y acepta en WhatsApp. El sticker queda en tu bandeja de stickers con su sonido, en el paquete <strong>My sounds</strong>. Cuando hagas más, toca <strong>Update in WhatsApp</strong>.</li>',
    '<li>Guárdalo en el teléfono (<strong>Save to phone</strong>) y sigue los toques que muestra la app en WhatsApp: Crear sticker, la imagen, el botón de sonido, el archivo de audio y confirmar.</li>')}
</ol>
<p>Sticker Search también encuentra los stickers con audio que ya tienes en tus chats: escribe <code>sound</code> y aparecen todos juntos.</p>
<h2 id="limites">Límites y reglas</h2>
<div class="table-wrap"><table>
<tr><th>Regla</th><th>Detalle</th></tr>
<tr><td>Quién puede hacerlos</td><td>Todos, en WhatsApp para Android y iPhone, desde el 9 de diciembre de 2026 (puede tardar unos días en llegar a tu cuenta).</td></tr>
<tr><td>Duración del sonido</td><td>Hasta 5 s para una grabación o el sonido de un video, según las noticias del lanzamiento. En la beta se vieron hasta 10 s en un sticker hecho con foto. WhatsApp recorta lo que sobra y te deja elegir el inicio.</td></tr>
<tr><td>De dónde sale el sonido</td><td>Tu voz, cualquier archivo de audio del teléfono, el sonido original de un video o los sonidos y efectos de WhatsApp.</td></tr>
<tr><td>Cómo suena</td><td>Silenciado hasta que se toca; luego suena tres veces.</td></tr>
<tr><td>Dónde se puede enviar</td><td>Chats individuales y grupos. No canales.</td></tr>
</table></div>
<h2 id="otras-apps">Cómo añaden sonido otras apps</h2>
<p>WhatsApp guarda el sonido de un sticker aparte del archivo del sticker, en su almacenamiento privado, y hasta diciembre de 2026 solo su propio creador podía añadirlo. Desde el 10 de diciembre también lo admite en los paquetes de stickers de otras apps: hasta 10 segundos y 256 KB por sonido, con WhatsApp para Android 2.26.48.10 o posterior. Un teclado, en cambio, solo puede pasarle una imagen. Un sticker con audio que WhatsApp ya tiene conserva su sonido cuando se reenvía tal cual.</p>
<h2 id="preguntas">Preguntas frecuentes</h2>
{faq_html(ES_FAQ)}
<h2 id="fuentes">Fuentes (en inglés)</h2>
<ul>{SOURCES_EN}</ul>""",
    screen("sounds-tab", "La pestaña de sonidos de Sticker Search, con los stickers con audio hechos en la app"),
    list(TRANSLATIONS[0].values()),
    close_band(lang="es", stickers=("speaker", "micLoud", "aaah", "kyaBaat")),
    lang="es",
    related_extra=[("sound-stickers/", "Sound stickers (English)", "The full guide, in English.")]
    + [(p, GUIDE_NAMES[l], SWITCH_TEXT[l]) for l, p in TRANSLATIONS[0].items() if l not in ("en", "es")],
)
es_ld = [
    article_ld(ES_PATH, "Cómo hacer stickers con audio en WhatsApp", "Cómo añadir tu voz, una canción o el sonido de un video a un sticker de WhatsApp, qué hacer si no aparece el botón de sonido y los límites de tiempo.", "assets/app/maker.webp", "Article", APP_REF, published="2026-12-10", lang="es"),
    crumbs_ld([("", "Inicio"), (ES_PATH, "Stickers con audio")]),
]

pt_body = article(
    PT_PATH, "Figurinhas com som",
    "Como fazer figurinha com som no WhatsApp",
    f"""<div class="answer"><strong>Resposta curta</strong>Desde 9 de dezembro de 2026 todo mundo pode fazer figurinhas com som no WhatsApp, no Android e no iPhone. Em qualquer conversa abra as figurinhas, toque em <strong>Criar figurinha</strong>, escolha uma foto ou um vídeo, toque no botão de som no topo do editor e grave sua voz, escolha um áudio ou mantenha o som do vídeo. Uma gravação pode ter até 5 segundos. O Sticker Search, um app gratuito para Android, ajuda a enquadrar a foto, cortar o trecho certo de uma música e guardar todas as suas figurinhas com som.</div>
<p>As figurinhas do WhatsApp agora podem tocar som. Uma figurinha com som parece uma figurinha comum, com um pequeno alto-falante; ao tocar nela, ouve-se sua voz, uma risada, um trecho de música ou um efeito. Veja como fazer, onde conseguir mais, os limites e o que fazer se o botão de som não aparece.</p>
{sound_teaser("pt")}
{lang_switch(PT_PATH)}""",
    f"""<h2 id="whatsapp">Como fazer figurinha com som no WhatsApp</h2>
<p>Os passos são os mesmos no Android e no iPhone.</p>
<ol class="steps">{"".join(f"<li>{x}</li>" for x in pt_steps_wa)}</ol>
<p>Quem recebe vê um pequeno ícone de áudio. O som fica mudo até a pessoa tocar, e aí toca três vezes. A figurinha e o áudio têm criptografia de ponta a ponta.</p>
<h2 id="sem-botao">O botão de som não aparece?</h2>
<ul>
<li><strong>Atualize o WhatsApp</strong> pela Play Store ou App Store, feche o app por completo e abra de novo.</li>
<li><strong>Espere alguns dias.</strong> O WhatsApp libera recursos em etapas: o botão pode aparecer alguns dias depois do anúncio de 9 de dezembro, mesmo na versão mais nova.</li>
<li><strong>Procure no lugar certo.</strong> O botão só aparece no editor, depois de escolher uma foto ou um vídeo em <strong>Criar figurinha</strong>. Não dá para pôr som numa figurinha que você já tem; é preciso fazê-la de novo a partir da imagem.</li>
<li><strong>Canais não.</strong> Figurinhas com som funcionam em conversas e grupos, não em canais.</li>
</ul>
<h2 id="conseguir">Onde conseguir figurinhas com som</h2>
<p>Há três jeitos de sempre, e um quarto desde 10 de dezembro de 2026:</p>
<ul>
<li><strong>Fazer as suas</strong>, como acima, com uma foto ou um vídeo.</li>
<li><strong>Guardar as que você recebe.</strong> Toque numa figurinha com som na conversa e adicione aos favoritos: ela fica nas suas figurinhas com o som.</li>
<li><strong>Transformar um vídeo curto.</strong> Escolha o clipe em Criar figurinha e mantenha o som original.</li>
<li><strong>Adicionar um pacote com som.</strong> Os pacotes de outros apps já podem ter som: o app oferece o pacote, você adiciona uma vez no WhatsApp e ele fica na sua bandeja de figurinhas.{since("0.5", " O Sticker Search vem com dois: um de Ano Novo e um para o dia a dia.", "")}</li>
</ul>
<p>Nem todo "pacote de figurinhas com som" tem som: os feitos antes de dezembro de 2026, ou em apps que não incluem sons, chegam mudos. Você também precisa do WhatsApp atualizado. Se o pacote vier em forma de vídeos, transforme cada um em figurinha como acima.</p>
<h2 id="sticker-search">Mais fácil com o Sticker Search</h2>
<p>O criador do WhatsApp é rápido para um áudio de voz, mas é difícil enquadrar bem uma foto, cortar o segundo certo de uma música ou reaproveitar uma figurinha que você adora. O Sticker Search faz essa parte, grátis e sem internet, e guarda cada figurinha com som que você faz. O app está em inglês; os nomes dos botões vão entre parênteses.</p>
<figure>{screen("maker", "O criador de figurinhas com som do Sticker Search: uma foto redonda e um som cortado sobre a onda")}<figcaption>Enquadre a foto, corte o som e ouça como o WhatsApp vai tocar.</figcaption></figure>
<ol class="steps">
<li>Abra o Sticker Search, vá para a aba de sons (<strong>Sounds</strong>) e toque em <strong>Make a sound sticker</strong>.</li>
<li>Escolha uma foto e enquadre como círculo, quadrado arredondado ou imagem inteira com contorno branco, ou escolha uma das suas figurinhas.</li>
<li>Adicione um som: grave sua voz, escolha um arquivo de áudio (uma música serve) ou tire o som de um vídeo. Arraste a parte destacada da onda para escolher o que toca.</li>
{since("0.5", '<li>Toque em <strong>Add to WhatsApp</strong> e confirme no WhatsApp. A figurinha fica na sua bandeja de figurinhas com o som, no pacote <strong>My sounds</strong>. Quando fizer mais, toque em <strong>Update in WhatsApp</strong>.</li>',
    '<li>Salve no celular (<strong>Save to phone</strong>) e siga os toques que o app mostra no WhatsApp: Criar figurinha, a imagem, o botão de som, o arquivo de áudio e confirmar.</li>')}
</ol>
<p>O Sticker Search também encontra as figurinhas com som que você já tem nas conversas: digite <code>sound</code> e todas aparecem juntas.</p>
<h2 id="limites">Limites e regras</h2>
<div class="table-wrap"><table>
<tr><th>Regra</th><th>Detalhe</th></tr>
<tr><td>Quem pode fazer</td><td>Todo mundo, no WhatsApp para Android e iPhone, desde 9 de dezembro de 2026 (pode levar alguns dias para chegar à sua conta).</td></tr>
<tr><td>Duração do som</td><td>Até 5 s para uma gravação ou o som de um vídeo, segundo as notícias do lançamento. No beta apareceram até 10 s numa figurinha feita com foto. O WhatsApp corta o excesso e deixa você escolher o início.</td></tr>
<tr><td>De onde vem o som</td><td>Sua voz, qualquer arquivo de áudio do celular, o som original de um vídeo ou os sons e efeitos do WhatsApp.</td></tr>
<tr><td>Como toca</td><td>Mudo até alguém tocar; depois toca três vezes.</td></tr>
<tr><td>Onde dá para mandar</td><td>Conversas individuais e grupos. Não canais.</td></tr>
</table></div>
<h2 id="outros-apps">Como outros apps põem som</h2>
<p>O WhatsApp guarda o som de uma figurinha separado do arquivo da figurinha, no armazenamento privado dele, e até dezembro de 2026 só o próprio criador conseguia adicioná-lo. Desde 10 de dezembro ele também aceita som nos pacotes de figurinhas de outros apps: até 10 segundos e 256 KB por som, com o WhatsApp para Android 2.26.48.10 ou mais novo. Já um teclado só consegue passar uma imagem. Uma figurinha com som que o WhatsApp já tem mantém o som quando é reenviada do jeito que está.</p>
<h2 id="perguntas">Perguntas frequentes</h2>
{faq_html(PT_FAQ)}
<h2 id="fontes">Fontes (em inglês)</h2>
<ul>{SOURCES_EN}</ul>""",
    screen("sounds-tab", "A aba de sons do Sticker Search, com as figurinhas com som feitas no app"),
    list(TRANSLATIONS[0].values()),
    close_band(lang="pt", stickers=("speaker", "micLoud", "aaah", "kyaBaat")),
    lang="pt",
    related_extra=[("sound-stickers/", "Sound stickers (English)", "The full guide, in English.")]
    + [(p, GUIDE_NAMES[l], SWITCH_TEXT[l]) for l, p in TRANSLATIONS[0].items() if l not in ("en", "pt")],
)
pt_ld = [
    article_ld(PT_PATH, "Como fazer figurinha com som no WhatsApp", "Como pôr sua voz, uma música ou o som de um vídeo numa figurinha do WhatsApp, o que fazer se o botão de som não aparece e os limites de tempo.", "assets/app/maker.webp", "Article", APP_REF, published="2026-12-10", lang="pt"),
    crumbs_ld([("", "Início"), (PT_PATH, "Figurinhas com som")]),
]

# ------------------------------------------------------------------------------------------
# The sound sticker guide in Hindi, Indonesian and Arabic (added 14 Dec 2026). Search Console's first
# days on stickersearch.krisgarg.in: India brought the most impressions (and a "whatsapp stickers with
# sound download hindi" click), then Malaysia and Indonesia; Syria and Egypt led the AI-answer
# impressions. Hindi keeps WhatsApp's English labels (most Indian phones show them); Indonesian and
# Arabic name WhatsApp's own label with the English one beside it at first use.
# ------------------------------------------------------------------------------------------

HI_PATH, ID_PATH, AR_PATH = (TRANSLATIONS[0][l] for l in ("hi", "id", "ar"))

LOCAL_GUIDES = {
    "hi": {
        "path": HI_PATH, "crumb": "साउंड स्टिकर", "h1": "WhatsApp पर साउंड स्टिकर कैसे बनाएँ",
        "title": "WhatsApp साउंड स्टिकर कैसे बनाएँ: आवाज़ वाला स्टिकर (हिंदी गाइड)",
        "desc": "अब हर कोई WhatsApp पर आवाज़ वाला स्टिकर बना सकता है। अपनी आवाज़, गाना या वीडियो की आवाज़ स्टिकर में कैसे जोड़ें, समय सीमा, और साउंड बटन न दिखे तो क्या करें।",
        "card": ("आपकी आवाज़, गाना या वीडियो की आवाज़", "WhatsApp पर साउंड स्टिकर कैसे बनाएँ"),
        "answer_label": "छोटा जवाब",
        "answer": "9 दिसंबर 2026 से हर कोई WhatsApp पर साउंड स्टिकर बना सकता है, Android और iPhone दोनों पर। किसी भी चैट में स्टिकर खोलें, <strong>Create sticker</strong> पर टैप करें, फ़ोटो या वीडियो चुनें, एडिटर में ऊपर साउंड बटन दबाएँ और अपनी आवाज़ रिकॉर्ड करें, कोई ऑडियो चुनें या वीडियो की अपनी आवाज़ रखें। रिकॉर्डिंग 5 सेकंड तक की हो सकती है। Sticker Search, Android का एक मुफ़्त ऐप, फ़ोटो को सुंदर फ़्रेम करने, गाने का सही हिस्सा काटने और आपके सारे साउंड स्टिकर सँभालकर रखने में मदद करता है।",
        "intro": "WhatsApp स्टिकर अब बोल भी सकते हैं। साउंड स्टिकर बाक़ी स्टिकरों जैसा ही दिखता है, बस उस पर एक छोटा स्पीकर होता है; टैप करते ही आपकी आवाज़, हँसी, किसी गाने की लाइन या कोई इफ़ेक्ट बजता है। लोग इसे <em>WhatsApp sound sticker kaise banaye</em> लिखकर भी ढूँढते हैं। यहाँ जानिए इसे कैसे बनाएँ, कहाँ से पाएँ, इसकी सीमाएँ क्या हैं, और साउंड बटन न दिखे तो क्या करें।",
        "h_make": "WhatsApp में साउंड स्टिकर कैसे बनाएँ", "same_steps": "Android और iPhone पर तरीक़ा एक ही है।",
        "steps": [
            "Play Store या App Store से WhatsApp अपडेट करें। फिर कोई भी चैट खोलें, मैसेज बॉक्स में स्टिकर आइकन पर टैप करें और <strong>Create sticker</strong> चुनें।",
            "गैलरी से कोई फ़ोटो या वीडियो चुनें। वीडियो से चलने वाला (ऐनिमेटेड) स्टिकर बनता है।",
            "एडिटर में सबसे ऊपर साउंड बटन पर टैप करें।",
            "अपनी आवाज़ रिकॉर्ड करें, फ़ोन से कोई ऑडियो फ़ाइल चुनें (गाना भी चलेगा), वीडियो की अपनी आवाज़ रखें, या WhatsApp की आवाज़ों और इफ़ेक्ट्स में से चुनें।",
            "चुनें कि आवाज़ कहाँ से शुरू हो, पक्का करें और स्टिकर भेज दें। वह आवाज़ के साथ आपके स्टिकरों में सेव हो जाता है।",
        ],
        "receiver": "जिसे स्टिकर मिलता है, उसे एक छोटा ऑडियो आइकन दिखता है। आवाज़ तब तक बंद रहती है जब तक वह टैप न करे, फिर तीन बार बजती है। स्टिकर और उसकी आवाज़ दोनों एंड-टू-एंड एन्क्रिप्टेड होते हैं।",
        "h_nobutton": "साउंड बटन नहीं दिख रहा?",
        "nobutton": [
            "<strong>WhatsApp अपडेट करें</strong> Play Store या App Store से, फिर उसे पूरी तरह बंद करके दोबारा खोलें।",
            "<strong>कुछ दिन रुकें।</strong> WhatsApp नए फ़ीचर धीरे-धीरे चालू करता है, इसलिए नए वर्ज़न पर भी बटन 9 दिसंबर की घोषणा के कुछ दिन बाद आ सकता है।",
            "<strong>सही जगह देखें।</strong> बटन सिर्फ़ एडिटर में दिखता है, <strong>Create sticker</strong> में फ़ोटो या वीडियो चुनने के बाद। पहले से मौजूद स्टिकर में आवाज़ नहीं जोड़ी जा सकती; उसकी तस्वीर से उसे दोबारा बनाना पड़ता है।",
            "<strong>चैनल में नहीं चलते।</strong> साउंड स्टिकर पर्सनल और ग्रुप चैट के लिए हैं, चैनल के लिए नहीं।",
        ],
        "h_nosound": "साउंड स्टिकर भेजना, और आवाज़ न आए तो",
        "nosound": [
            "<strong>भेजना:</strong> बनाने के बाद स्टिकर आवाज़ के साथ आपकी स्टिकर ट्रे में रहता है, इसलिए अगली बार बाक़ी स्टिकरों की तरह एक टैप में भेजें। किसी दोस्त का भेजा साउंड स्टिकर रखना हो तो उस पर टैप करके <strong>Add to Favourites</strong> चुनें।",
            "<strong>टैप करें:</strong> साउंड स्टिकर अपने आप नहीं बजते; स्टिकर या उसके स्पीकर पर टैप करने से आवाज़ चलती है।",
            "<strong>मीडिया वॉल्यूम बढ़ाएँ:</strong> आवाज़ मीडिया वॉल्यूम पर बजती है, रिंगटोन वॉल्यूम पर नहीं। यह भी देखें कि ब्लूटूथ ईयरफ़ोन जुड़े तो नहीं हैं।",
            "<strong>दोनों फ़ोन में WhatsApp अपडेट करें:</strong> पुराने WhatsApp में स्टिकर बिना आवाज़ के दिख सकता है।",
        ],
        "h_get": "साउंड स्टिकर कहाँ से पाएँ (हिंदी वाले भी)",
        "get_p": "तीन तरीक़े पहले से हैं, और 10 दिसंबर 2026 से एक चौथा भी:",
        "get": [
            "<strong>ख़ुद बनाइए</strong>, ऊपर बताए तरीक़े से, किसी फ़ोटो या वीडियो से। हिंदी साउंड स्टिकर के लिए अपनी आवाज़ में कोई डायलॉग या <em>क्या बात है!</em> जैसी लाइन रिकॉर्ड कर लीजिए।",
            "<strong>दोस्तों के भेजे हुए रख लीजिए।</strong> चैट में साउंड स्टिकर पर टैप करें और <strong>Add to Favourites</strong> चुनें; वह आवाज़ के साथ आपके स्टिकरों में रहेगा।",
            "<strong>छोटे वीडियो से बनाइए।</strong> Create sticker में वीडियो क्लिप चुनें और उसकी <strong>Original sound</strong> रहने दें।",
            "<strong>आवाज़ वाला स्टिकर पैक जोड़िए।</strong> अब दूसरे ऐप के पैक में भी आवाज़ हो सकती है: ऐप में पैक चुनें, WhatsApp में एक बार <strong>Add</strong> पर टैप करें, और वह आपके स्टिकरों में आ जाएगा।" + since("0.5", " Sticker Search में दो पैक पहले से हैं: नए साल का और रोज़ के लिए।", ""),
        ],
        "packs": "हर \"साउंड स्टिकर पैक\" में आवाज़ नहीं होती: दिसंबर 2026 से पहले बने पैक, या ऐसे ऐप के पैक जो आवाज़ नहीं जोड़ते, बिना आवाज़ के आते हैं। WhatsApp भी अपडेट होना चाहिए। अगर पैक वीडियो के रूप में है, तो हर वीडियो से ऊपर की तरह स्टिकर बना लीजिए।",
        "h_ss": "Sticker Search से और आसान",
        "ss_p": "WhatsApp का मेकर वॉइस नोट के लिए तो तेज़ है, पर फ़ोटो को ठीक से फ़्रेम करना, गाने का सही सेकंड काटना या अपना पसंदीदा स्टिकर दोबारा इस्तेमाल करना मुश्किल है। Sticker Search यह काम मुफ़्त और बिना इंटरनेट के करता है, और आपका हर साउंड स्टिकर सँभालकर रखता है। ऐप अंग्रेज़ी में है; बटनों के नाम कोष्ठक में दिए हैं।",
        "fig_alt": "Sticker Search का साउंड स्टिकर मेकर: गोल फ़ोटो स्टिकर और उसकी वेव पर काटी गई आवाज़",
        "fig_cap": "फ़ोटो फ़्रेम करें, आवाज़ काटें और वैसे ही सुनें जैसे WhatsApp बजाएगा।",
        "ss_steps": [
            "Sticker Search खोलें, साउंड टैब (<strong>Sounds</strong>) में जाएँ और <strong>Make a sound sticker</strong> पर टैप करें।",
            "कोई फ़ोटो चुनें और उसे गोल, गोल कोनों वाले चौकोर या सफ़ेद किनारे वाली पूरी तस्वीर के रूप में फ़्रेम करें, या अपने स्टिकरों में से कोई चुनें।",
            "आवाज़ जोड़ें: अपनी आवाज़ रिकॉर्ड करें, कोई ऑडियो फ़ाइल चुनें (गाना भी चलेगा) या किसी वीडियो से आवाज़ लें। वेव का हाइलाइट किया हिस्सा खिसकाकर चुनें कि क्या बजे।",
            since("0.5", "<strong>Add to WhatsApp</strong> पर टैप करें और WhatsApp में <strong>Add</strong> चुनें। स्टिकर अपनी आवाज़ के साथ WhatsApp के स्टिकरों में, <strong>My sounds</strong> पैक में आ जाएगा। और बनाने के बाद <strong>Update in WhatsApp</strong> पर टैप करें।",
                  "फ़ोन में सेव करें (<strong>Save to phone</strong>) और ऐप में दिखाए गए स्टेप WhatsApp में अपनाएँ: Create sticker, तस्वीर, साउंड बटन, ऑडियो फ़ाइल, और पक्का करें।"),
        ],
        "ss_find": "Sticker Search आपकी चैट में पहले से मौजूद साउंड स्टिकर भी ढूँढता है: <code>sound</code> लिखें और सब एक साथ दिख जाएँगे।",
        "h_limits": "सीमाएँ और नियम", "th": ("नियम", "जानकारी"),
        "limits": [
            ("कौन बना सकता है", "हर कोई, Android और iPhone के WhatsApp पर, 9 दिसंबर 2026 से (आपके अकाउंट तक पहुँचने में कुछ दिन लग सकते हैं)।"),
            ("आवाज़ की लंबाई", "लॉन्च की ख़बरों के अनुसार रिकॉर्डिंग या वीडियो की आवाज़ 5 सेकंड तक। बीटा में फ़ोटो वाले स्टिकर पर 10 सेकंड तक देखी गई। ज़्यादा लंबी आवाज़ WhatsApp काट देता है और आप शुरुआत चुन सकते हैं।"),
            ("आवाज़ कहाँ से", "आपकी आवाज़, फ़ोन की कोई भी ऑडियो फ़ाइल, वीडियो की अपनी आवाज़, या WhatsApp की आवाज़ें और इफ़ेक्ट।"),
            ("कैसे बजता है", "टैप करने तक म्यूट; फिर तीन बार बजता है।"),
            ("कहाँ भेज सकते हैं", "पर्सनल और ग्रुप चैट। चैनल नहीं।"),
        ],
        "h_apps": "दूसरे ऐप आवाज़ कैसे जोड़ते हैं",
        "apps": "WhatsApp स्टिकर की आवाज़ को स्टिकर फ़ाइल से अलग, अपनी प्राइवेट स्टोरेज में रखता है, और दिसंबर 2026 तक सिर्फ़ उसका अपना मेकर ही आवाज़ जोड़ सकता था। 10 दिसंबर से WhatsApp दूसरे ऐप के स्टिकर पैक में भी आवाज़ लेता है: हर आवाज़ 10 सेकंड और 256 KB तक, और Android पर WhatsApp 2.26.48.10 या उससे नया। कीबोर्ड अब भी WhatsApp को सिर्फ़ एक तस्वीर दे सकता है। जो साउंड स्टिकर WhatsApp में पहले से है, वह बिना बदले दोबारा भेजने पर अपनी आवाज़ बनाए रखता है।",
        "h_faq": "अक्सर पूछे जाने वाले सवाल", "h_sources": "स्रोत (अंग्रेज़ी में)",
        "aside_alt": "Sticker Search का साउंड टैब, ऐप में बनाए गए साउंड स्टिकरों के साथ",
        "faq": [
            ("WhatsApp साउंड स्टिकर क्या होते हैं?", "ऐसे स्टिकर जिनमें एक छोटी आवाज़ होती है। चैट में उन पर एक छोटा स्पीकर दिखता है; आवाज़ तब तक बंद रहती है जब तक कोई स्टिकर या स्पीकर पर टैप न करे, फिर वह तीन बार बजती है।"),
            ("क्या अब हर कोई WhatsApp पर साउंड स्टिकर बना सकता है?", "हाँ। 9 दिसंबर 2026 को WhatsApp ने बताया कि अब सभी लोग Android और iPhone पर साउंड स्टिकर बना सकते हैं। Play Store या App Store से WhatsApp अपडेट करें; नए फ़ीचर धीरे-धीरे चालू होते हैं, इसलिए आपके अकाउंट तक पहुँचने में कुछ दिन लग सकते हैं।"),
            ("स्टिकर की आवाज़ कितनी लंबी हो सकती है?", "लॉन्च की ख़बरों के अनुसार रिकॉर्डिंग या वीडियो की आवाज़ 5 सेकंड तक। Android Authority को बीटा में फ़ोटो वाले स्टिकर पर 10 सेकंड तक की आवाज़ मिली। लंबी आवाज़ को WhatsApp ख़ुद काट देता है और आप चुन सकते हैं कि वह कहाँ से शुरू हो।"),
            ("साउंड बटन क्यों नहीं दिख रहा?", "या तो WhatsApp अपडेट करना है या फ़ीचर अभी आपके अकाउंट तक नहीं पहुँचा। अपडेट करें, WhatsApp पूरी तरह बंद करके फिर खोलें, और कुछ दिन बाद दोबारा देखें। बटन एडिटर में सबसे ऊपर होता है, Create sticker में फ़ोटो या वीडियो चुनने के बाद।"),
            ("स्टिकर की आवाज़ सुनाई क्यों नहीं देती?", "साउंड स्टिकर तब तक म्यूट रहते हैं जब तक आप उन पर टैप न करें। टैप करने पर भी कुछ सुनाई न दे तो फ़ोन का मीडिया वॉल्यूम बढ़ाएँ (रिंगटोन वाला नहीं), देखें कि ब्लूटूथ ईयरफ़ोन जुड़े तो नहीं हैं, और WhatsApp अपडेट करें। कीबोर्ड से भेजे गए और बिना आवाज़ वाले पैक के स्टिकर में आवाज़ होती ही नहीं।"),
            ("हिंदी साउंड स्टिकर कहाँ से डाउनलोड करें?", "10 दिसंबर 2026 से WhatsApp दूसरे ऐप के स्टिकर पैक में भी आवाज़ लेता है, इसलिए ऐसा ऐप चुनिए जिसके पैक में आवाज़ हो; पुराने पैक बिना आवाज़ के आते हैं। दो और तरीक़े हैं: अपनी आवाज़ में कोई डायलॉग रिकॉर्ड करके ख़ुद बनाइए, या दोस्तों के भेजे साउंड स्टिकर पर टैप करके उन्हें Favourites में जोड़ लीजिए।"),
            ("क्या iPhone पर साउंड स्टिकर बना सकते हैं?", "हाँ, WhatsApp में ही: यह फ़ीचर iPhone और Android दोनों के WhatsApp में आया है। Sticker Search, इस पेज वाला मुफ़्त ऐप, सिर्फ़ Android के लिए है।"),
            ("क्या चैनल में साउंड स्टिकर भेज सकते हैं?", "नहीं। साउंड स्टिकर पर्सनल और ग्रुप चैट में चलते हैं, चैनल में नहीं।"),
        ],
    },
    "id": {
        "path": ID_PATH, "crumb": "Stiker suara", "h1": "Cara membuat stiker suara di WhatsApp",
        "title": "Stiker Suara WA: Cara Buat, Kirim & Download Gratis",
        "desc": "Buat stiker WA bersuara dari suaramu, lagu, atau video, langkah demi langkah, atau download yang sudah jadi. Plus solusi jika stiker tidak ada suara.",
        "card": ("Suaramu, lagu, atau suara video", "Cara membuat stiker suara di WhatsApp"),
        "answer_label": "Jawaban singkat",
        "answer": "Sejak 9 Desember 2026 semua orang bisa membuat stiker suara di WhatsApp, di Android maupun iPhone. Di chat mana pun, buka stiker, ketuk <strong>Buat stiker</strong>, pilih foto atau video, ketuk tombol suara di bagian atas editor, lalu rekam suaramu, pilih file audio, atau pakai suara asli videonya. Rekaman bisa sampai 5 detik. Sticker Search, aplikasi Android gratis, membantu membingkai foto, memotong bagian lagu yang pas, dan menyimpan semua stiker suara buatanmu.",
        "intro": "Stiker WhatsApp sekarang bisa bersuara. Stiker suara terlihat seperti stiker biasa dengan ikon speaker kecil; saat diketuk, terdengar suaramu, tawa, potongan lagu, atau efek suara. Berikut cara membuatnya, tempat mendapatkannya, batasannya, dan apa yang harus dilakukan kalau tombol suara tidak ada.",
        "h_make": "Cara membuat stiker suara di WhatsApp", "same_steps": "Langkahnya sama di Android dan iPhone.",
        "steps": [
            "Perbarui WhatsApp lewat Play Store atau App Store. Buka chat mana saja, ketuk ikon stiker di kolom pesan, lalu pilih <strong>Buat stiker</strong> (Create sticker).",
            "Pilih foto atau video dari galeri. Video akan menjadi stiker animasi.",
            "Ketuk tombol suara di bagian atas editor.",
            "Rekam suaramu, pilih file audio dari ponsel (lagu juga bisa), pertahankan suara asli video, atau cari di suara dan efek bawaan WhatsApp.",
            "Atur titik mulai suaranya, konfirmasi, lalu kirim stikernya. Stiker tersimpan di koleksi stikermu lengkap dengan suaranya.",
        ],
        "receiver": "Penerima akan melihat ikon audio kecil. Suaranya mati sampai stiker diketuk, lalu diputar tiga kali. Stiker dan suaranya terenkripsi end-to-end.",
        "h_nobutton": "Tombol suara tidak muncul?",
        "nobutton": [
            "<strong>Perbarui WhatsApp</strong> lewat Play Store atau App Store, tutup aplikasinya sepenuhnya, lalu buka lagi.",
            "<strong>Tunggu beberapa hari.</strong> WhatsApp mengaktifkan fitur baru secara bertahap, jadi tombolnya bisa muncul beberapa hari setelah pengumuman 9 Desember, bahkan di versi terbaru.",
            "<strong>Cari di tempat yang benar.</strong> Tombol hanya muncul di editor, setelah memilih foto atau video di <strong>Buat stiker</strong>. Stiker yang sudah ada tidak bisa ditambahi suara; buat ulang dari gambarnya.",
            "<strong>Bukan untuk saluran.</strong> Stiker suara bisa dipakai di chat pribadi dan grup, tidak di saluran (channel).",
        ],
        "h_nosound": "Mengirim stiker suara, dan kalau suaranya tidak terdengar",
        "nosound": [
            "<strong>Mengirim:</strong> setelah dibuat, stiker tersimpan di baki stiker bersama suaranya, jadi lain kali cukup sekali ketuk seperti stiker biasa. Untuk menyimpan stiker suara kiriman teman, ketuk stikernya lalu tambahkan ke favorit.",
            "<strong>Ketuk stikernya:</strong> stiker suara tidak berbunyi sendiri; suara baru diputar setelah stiker atau ikon speakernya diketuk.",
            "<strong>Naikkan volume media:</strong> suara diputar dengan volume media, bukan volume dering. Pastikan juga tidak ada earphone Bluetooth yang tersambung.",
            "<strong>Perbarui WhatsApp di kedua ponsel:</strong> WhatsApp versi lama bisa menampilkan gambarnya tanpa suara.",
        ],
        "h_get": "Di mana mendapatkan stiker suara",
        "get_p": "Ada tiga cara lama, dan cara keempat sejak 10 Desember 2026:",
        "get": [
            "<strong>Buat sendiri</strong>, seperti di atas, dari foto atau video.",
            "<strong>Simpan kiriman teman.</strong> Ketuk stiker suara di chat dan tambahkan ke favorit; stiker tetap tersimpan bersama suaranya.",
            "<strong>Ubah video pendek.</strong> Pilih klipnya di Buat stiker dan pertahankan suara aslinya.",
            "<strong>Tambahkan paket yang bersuara.</strong> Paket dari aplikasi lain kini bisa membawa suara: aplikasinya menawarkan paket, kamu menambahkannya sekali di WhatsApp, dan paket itu ada di daftar stikermu." + since("0.5", " Sticker Search punya dua: paket Tahun Baru dan paket sehari-hari.", ""),
        ],
        "packs": "Tidak semua \"paket stiker suara\" benar-benar bersuara: paket yang dibuat sebelum Desember 2026, atau dari aplikasi yang tidak menyertakan suara, tiba tanpa suara. WhatsApp-mu juga harus versi terbaru. Kalau paketnya berupa video, ubah setiap video menjadi stiker seperti di atas.",
        "h_ss": "Lebih mudah dengan Sticker Search",
        "ss_p": "Pembuat stiker WhatsApp cepat untuk pesan suara, tapi sulit untuk membingkai foto dengan rapi, memotong detik yang pas dari lagu, atau memakai ulang stiker favorit. Sticker Search mengerjakan bagian itu, gratis dan tanpa internet, serta menyimpan setiap stiker suara yang kamu buat. Aplikasinya berbahasa Inggris; nama tombolnya ditulis dalam kurung.",
        "fig_alt": "Pembuat stiker suara di Sticker Search: stiker foto bulat dan suara yang dipotong di gelombangnya",
        "fig_cap": "Bingkai fotonya, potong suaranya, dan dengarkan seperti yang akan diputar WhatsApp.",
        "ss_steps": [
            "Buka Sticker Search, masuk ke tab suara (<strong>Sounds</strong>), lalu ketuk <strong>Make a sound sticker</strong>.",
            "Pilih foto dan bingkai sebagai lingkaran, persegi bersudut bulat, atau gambar utuh dengan garis tepi putih, atau pilih salah satu stikermu.",
            "Tambahkan suara: rekam suaramu, pilih file audio (lagu juga bisa), atau ambil dari video. Geser bagian gelombang yang disorot untuk memilih bagian yang diputar.",
            since("0.5", "Ketuk <strong>Add to WhatsApp</strong> lalu setujui di WhatsApp. Stikernya ada di daftar stiker WhatsApp bersama suaranya, di paket <strong>My sounds</strong>. Setelah membuat lagi, ketuk <strong>Update in WhatsApp</strong>.",
                  "Simpan ke ponsel (<strong>Save to phone</strong>) dan ikuti langkah yang ditunjukkan aplikasi di WhatsApp: Buat stiker, pilih gambar, tombol suara, file audio, lalu konfirmasi."),
        ],
        "ss_find": "Sticker Search juga menemukan stiker suara yang sudah ada di chatmu: ketik <code>sound</code> dan semuanya muncul bersama.",
        "h_limits": "Batasan dan aturan", "th": ("Aturan", "Detail"),
        "limits": [
            ("Siapa yang bisa membuat", "Semua orang, di WhatsApp untuk Android dan iPhone, sejak 9 Desember 2026 (mungkin perlu beberapa hari sampai aktif di akunmu)."),
            ("Durasi suara", "Hingga 5 detik untuk rekaman atau suara video, menurut berita peluncurannya. Di versi beta terlihat hingga 10 detik pada stiker dari foto. WhatsApp memotong sisanya dan kamu bisa memilih titik mulainya."),
            ("Sumber suara", "Suaramu, file audio apa pun di ponsel, suara asli video, atau suara dan efek WhatsApp."),
            ("Cara diputar", "Bisu sampai diketuk; lalu diputar tiga kali."),
            ("Bisa dikirim ke", "Chat pribadi dan grup. Tidak ke saluran."),
        ],
        "h_apps": "Cara aplikasi lain menambahkan suara",
        "apps": "WhatsApp menyimpan suara stiker terpisah dari file stikernya, di penyimpanan pribadinya, dan sampai Desember 2026 hanya pembuat stiker WhatsApp sendiri yang bisa menambahkannya. Sejak 10 Desember WhatsApp juga menerima suara di paket stiker dari aplikasi lain: sampai 10 detik dan 256 KB per suara, dengan WhatsApp untuk Android 2.26.48.10 atau lebih baru. Keyboard tetap hanya bisa memberi WhatsApp sebuah gambar. Stiker suara yang sudah ada di WhatsApp tetap bersuara saat dikirim ulang apa adanya.",
        "h_faq": "Pertanyaan yang sering diajukan", "h_sources": "Sumber (bahasa Inggris)",
        "aside_alt": "Tab suara di Sticker Search, berisi stiker suara yang dibuat di aplikasi",
        "faq": [
            ("Apa itu stiker suara WhatsApp?", "Stiker yang membawa suara pendek. Di chat terlihat ikon speaker kecil; suaranya mati sampai stiker atau ikonnya diketuk, lalu diputar tiga kali mengikuti animasinya."),
            ("Apakah semua orang sudah bisa membuat stiker suara di WhatsApp?", "Ya. Pada 9 Desember 2026 WhatsApp mengumumkan bahwa semua orang kini bisa membuat stiker suara, di Android dan iPhone. Perbarui WhatsApp lewat Play Store atau App Store; fitur diaktifkan bertahap, jadi bisa perlu beberapa hari sampai muncul di akunmu."),
            ("Berapa lama suara stiker bisa diputar?", "Menurut berita peluncurannya, hingga 5 detik untuk rekaman atau suara video. Analisis versi beta oleh Android Authority menemukan hingga 10 detik pada stiker dari foto. WhatsApp memotong suara yang lebih panjang dan kamu bisa memilih titik mulainya."),
            ("Kenapa tombol suara tidak muncul?", "WhatsApp perlu diperbarui atau fiturnya belum sampai ke akunmu. Perbarui, tutup dan buka lagi WhatsApp, lalu cek lagi beberapa hari kemudian. Tombolnya ada di bagian atas editor, setelah memilih foto atau video di Buat stiker."),
            ("Kenapa suara stiker tidak terdengar?", "Stiker suara bisu sampai diketuk. Kalau setelah diketuk tetap tidak ada suara, naikkan volume media (bukan volume dering), cek apakah earphone Bluetooth tersambung, dan perbarui WhatsApp. Stiker dari keyboard, dan dari paket yang dibuat tanpa suara, memang tidak bersuara."),
            ("Bisakah membuat stiker suara di iPhone?", "Bisa, langsung di WhatsApp: fitur ini ada di WhatsApp untuk iPhone dan Android. Sticker Search, aplikasi gratis di halaman ini, hanya untuk Android."),
            ("Di mana bisa mengunduh stiker suara atau paket stiker suara?", "Buat sendiri di pembuat stiker WhatsApp, simpan kiriman teman ke favorit, atau tambahkan paket dari aplikasi yang menyertakan suara. WhatsApp menerima suara di paket aplikasi lain sejak 10 Desember 2026; paket yang dibuat tanpa suara tiba bisu. Video pendek bersuara bisa diubah menjadi stiker suara."),
            ("Bisakah mengirim stiker suara ke saluran?", "Tidak. Stiker suara bisa dipakai di chat pribadi dan grup, tidak di saluran."),
        ],
    },
    "ar": {
        "path": AR_PATH, "crumb": "الملصقات الصوتية", "h1": "كيف تصنع ملصقات صوتية في واتساب",
        "title": "ملصقات صوتية واتساب: اصنعها بصوتك أو حمّلها مجانًا",
        "desc": "اصنع ملصق واتساب بصوتك أو بأغنية أو بصوت فيديو خطوة بخطوة، أو حمّل ملصقات صوتية جاهزة مجانًا. وماذا تفعل إن لم يظهر زر الصوت.",
        "card": ("صوتك أو أغنية أو صوت فيديو", "كيف تصنع ملصقات صوتية في واتساب"),
        "answer_label": "الجواب المختصر",
        "answer": "منذ 9 ديسمبر 2026 يستطيع الجميع صنع ملصقات صوتية في واتساب، على أندرويد وآيفون. في أي محادثة افتح الملصقات، واضغط <strong>إنشاء ملصق</strong>، واختر صورة أو فيديو، ثم اضغط زر الصوت أعلى المحرر وسجّل صوتك أو اختر ملفًا صوتيًا أو أبقِ صوت الفيديو الأصلي. يمكن أن يصل التسجيل إلى 5 ثوانٍ. ويساعدك Sticker Search، وهو تطبيق مجاني لأندرويد، على تأطير الصورة واقتطاع الجزء المناسب من الأغنية وحفظ كل ملصقاتك الصوتية.",
        "intro": "أصبحت ملصقات واتساب تنطق. يبدو الملصق الصوتي كأي ملصق آخر مع مكبّر صوت صغير؛ وعند الضغط عليه تسمع صوتك أو ضحكة أو مقطعًا من أغنية أو مؤثرًا صوتيًا. إليك طريقة صنعه، ومن أين تحصل على المزيد، وحدوده، وما العمل إن لم يظهر زر الصوت.",
        "h_make": "كيف تصنع ملصقًا صوتيًا في واتساب", "same_steps": "الخطوات نفسها على أندرويد وآيفون.",
        "steps": [
            "حدّث واتساب من Play Store أو App Store. ثم افتح أي محادثة، واضغط أيقونة الملصقات في خانة الكتابة، واختر <strong>إنشاء ملصق</strong> (Create sticker).",
            "اختر صورة أو فيديو من المعرض. يتحول الفيديو إلى ملصق متحرك.",
            "اضغط زر الصوت أعلى المحرر.",
            "سجّل صوتك، أو اختر ملفًا صوتيًا من الهاتف (الأغنية تصلح)، أو أبقِ صوت الفيديو الأصلي، أو ابحث في أصوات واتساب ومؤثراته.",
            "حدّد من أين يبدأ الصوت، ثم أكّد وأرسل الملصق. يُحفظ في ملصقاتك مع صوته.",
        ],
        "receiver": "يرى المستلم أيقونة صوت صغيرة. يبقى الصوت مكتومًا حتى يضغط على الملصق، ثم يُشغَّل ثلاث مرات. الملصق وصوته مشفّران تشفيرًا تامًا بين الطرفين.",
        "h_nobutton": "لا يظهر زر الصوت؟",
        "nobutton": [
            "<strong>حدّث واتساب</strong> من Play Store أو App Store، ثم أغلقه تمامًا وافتحه من جديد.",
            "<strong>انتظر بضعة أيام.</strong> يفعّل واتساب الميزات الجديدة على مراحل، لذا قد يظهر الزر بعد إعلان 9 ديسمبر ببضعة أيام حتى مع أحدث إصدار.",
            "<strong>ابحث في المكان الصحيح.</strong> يظهر الزر في المحرر فقط، بعد اختيار صورة أو فيديو في <strong>إنشاء ملصق</strong>. لا يمكن إضافة صوت إلى ملصق موجود لديك؛ اصنعه من جديد من صورته.",
            "<strong>ليس للقنوات.</strong> الملصقات الصوتية تعمل في المحادثات الفردية والمجموعات، لا في القنوات.",
        ],
        "h_nosound": "إرسال الملصق الصوتي، وإن لم يُسمع صوته",
        "nosound": [
            "<strong>الإرسال:</strong> بعد صنعه يبقى الملصق في درج الملصقات مع صوته، فترسله لاحقًا بضغطة واحدة كأي ملصق. ولتحتفظ بملصق صوتي أرسله صديق، اضغط عليه وأضفه إلى المفضلة.",
            "<strong>اضغط عليه:</strong> الملصقات الصوتية لا تعمل من تلقاء نفسها؛ يُشغَّل الصوت عند الضغط على الملصق أو على أيقونة الصوت.",
            "<strong>ارفع صوت الوسائط:</strong> يُشغَّل الصوت بمستوى صوت الوسائط لا الرنين. وتأكد أيضًا من عدم اتصال سماعات بلوتوث.",
            "<strong>حدّث واتساب على الهاتفين:</strong> قد يعرض واتساب القديم الصورة دون صوتها.",
        ],
        "h_get": "من أين تحصل على ملصقات صوتية",
        "get_p": "هناك ثلاث طرق معروفة، وطريقة رابعة منذ 10 ديسمبر 2026:",
        "get": [
            "<strong>اصنعها بنفسك</strong>، كما في الأعلى، من صورة أو فيديو.",
            "<strong>احتفظ بما يرسله أصدقاؤك.</strong> اضغط على الملصق الصوتي في المحادثة وأضفه إلى المفضلة؛ يبقى في ملصقاتك مع صوته.",
            "<strong>حوّل فيديو قصيرًا.</strong> اختر المقطع في إنشاء ملصق وأبقِ صوته الأصلي.",
            "<strong>أضف حزمة فيها أصوات.</strong> أصبح بإمكان حزم التطبيقات الأخرى أن تحمل الصوت: يعرض التطبيق الحزمة، فتضيفها مرة واحدة في واتساب وتجدها بين ملصقاتك." + since("0.5", " يأتي Sticker Search بحزمتين: واحدة لرأس السنة وأخرى لكل يوم.", ""),
        ],
        "packs": "ليست كل \"حزمة ملصقات صوتية\" فيها أصوات: الحزم التي صُنعت قبل ديسمبر 2026، أو في تطبيقات لا تضيف الصوت، تصل صامتة. وتحتاج أيضًا إلى أحدث إصدار من واتساب. وإن جاءت الحزمة على شكل مقاطع فيديو، فحوّل كل مقطع إلى ملصق كما في الأعلى.",
        "h_ss": "أسهل مع Sticker Search",
        "ss_p": "صانع الملصقات في واتساب سريع للرسائل الصوتية، لكن من الصعب فيه تأطير صورة بإتقان، أو اقتطاع الثانية المناسبة من أغنية، أو إعادة استخدام ملصق تحبه. يتولى Sticker Search هذا الجزء مجانًا ودون إنترنت، ويحفظ كل ملصق صوتي تصنعه. واجهة التطبيق بالإنجليزية؛ أسماء الأزرار مكتوبة بين قوسين.",
        "fig_alt": "صانع الملصقات الصوتية في Sticker Search: ملصق صورة دائري وصوت مقتطع على موجته",
        "fig_cap": "أطّر الصورة، واقتطع الصوت، واستمع إليه كما سيشغّله واتساب.",
        "ss_steps": [
            "افتح Sticker Search، وانتقل إلى تبويب الأصوات (<strong>Sounds</strong>)، واضغط <strong>Make a sound sticker</strong>.",
            "اختر صورة وأطّرها دائرةً أو مربعًا بزوايا مستديرة أو صورةً كاملة بإطار أبيض، أو اختر أحد ملصقاتك.",
            "أضف صوتًا: سجّل صوتك، أو اختر ملفًا صوتيًا (الأغنية تصلح)، أو خذه من فيديو. اسحب الجزء المظلّل من الموجة لتختار ما يُشغَّل.",
            since("0.5", "اضغط <strong>Add to WhatsApp</strong> ثم وافق في واتساب. تجد الملصق بين ملصقات واتساب مع صوته، في حزمة <strong>My sounds</strong>. وبعد أن تصنع المزيد، اضغط <strong>Update in WhatsApp</strong>.",
                  "احفظه في الهاتف (<strong>Save to phone</strong>) واتبع الخطوات التي يعرضها التطبيق في واتساب: إنشاء ملصق، ثم الصورة، ثم زر الصوت، ثم الملف الصوتي، ثم التأكيد."),
        ],
        "ss_find": "ويعثر Sticker Search أيضًا على الملصقات الصوتية الموجودة في محادثاتك: اكتب <code>sound</code> لتظهر كلها معًا.",
        "h_limits": "الحدود والقواعد", "th": ("القاعدة", "التفاصيل"),
        "limits": [
            ("من يستطيع صنعها", "الجميع، على واتساب لأندرويد وآيفون، منذ 9 ديسمبر 2026 (قد يستغرق وصولها إلى حسابك بضعة أيام)."),
            ("مدة الصوت", "حتى 5 ثوانٍ لتسجيل أو لصوت فيديو، بحسب أخبار الإطلاق. وظهرت في النسخة التجريبية مدة تصل إلى 10 ثوانٍ لملصق من صورة. يقصّ واتساب الزائد ويتيح لك اختيار البداية."),
            ("مصدر الصوت", "صوتك، أو أي ملف صوتي على الهاتف، أو الصوت الأصلي لفيديو، أو أصوات واتساب ومؤثراته."),
            ("طريقة التشغيل", "مكتوم حتى الضغط عليه، ثم يُشغَّل ثلاث مرات."),
            ("أين يمكن إرسالها", "المحادثات الفردية والمجموعات. لا القنوات."),
        ],
        "h_apps": "كيف تضيف التطبيقات الأخرى الصوت",
        "apps": "يحفظ واتساب صوت الملصق منفصلًا عن ملف الملصق، في مساحة تخزينه الخاصة، وحتى ديسمبر 2026 لم يكن يضيفه إلا صانع الملصقات الخاص به. ومنذ 10 ديسمبر يقبل واتساب الصوت أيضًا في حزم ملصقات التطبيقات الأخرى: حتى 10 ثوانٍ و256 كيلوبايت لكل صوت، مع واتساب لأندرويد 2.26.48.10 أو أحدث. أما لوحة المفاتيح فلا تزال تمرّر صورة فقط. والملصق الصوتي الموجود أصلًا في واتساب يحتفظ بصوته عند إعادة إرساله كما هو.",
        "h_faq": "أسئلة شائعة", "h_sources": "المصادر (بالإنجليزية)",
        "aside_alt": "تبويب الأصوات في Sticker Search مع الملصقات الصوتية المصنوعة في التطبيق",
        "faq": [
            ("ما هي الملصقات الصوتية في واتساب؟", "ملصقات تحمل صوتًا قصيرًا. تظهر عليها في المحادثة أيقونة مكبّر صوت صغيرة؛ ويبقى الصوت مكتومًا حتى تضغط على الملصق أو الأيقونة، ثم يُشغَّل ثلاث مرات مع الحركة."),
            ("هل يستطيع الجميع الآن صنع ملصقات صوتية في واتساب؟", "نعم. في 9 ديسمبر 2026 أعلن واتساب أن الجميع يستطيعون الآن صنع ملصقات صوتية، على أندرويد وآيفون. حدّث واتساب من Play Store أو App Store؛ تُفعَّل الميزات على مراحل، فقد يستغرق وصولها إلى حسابك بضعة أيام."),
            ("كم يمكن أن تكون مدة صوت الملصق؟", "بحسب أخبار الإطلاق، حتى 5 ثوانٍ لتسجيل أو لصوت فيديو. ووجد تحليل Android Authority للنسخة التجريبية مدة تصل إلى 10 ثوانٍ لملصق مصنوع من صورة. يقصّ واتساب الصوت الأطول ويتيح لك اختيار نقطة البداية."),
            ("لماذا لا يظهر زر الصوت؟", "إما أن واتساب يحتاج إلى تحديث، أو أن الميزة لم تصل إلى حسابك بعد. حدّثه، وأغلقه وافتحه من جديد، ثم تحقق مرة أخرى بعد أيام. الزر أعلى المحرر، بعد اختيار صورة أو فيديو في إنشاء ملصق."),
            ("لماذا لا أسمع صوت الملصق؟", "الملصقات الصوتية مكتومة حتى تضغط عليها. وإن لم تسمع شيئًا بعد الضغط، فارفع صوت الوسائط (لا الرنين)، وتأكد من عدم اتصال سماعات بلوتوث، وحدّث واتساب. الملصقات المرسلة من لوحة المفاتيح، ومن حزم صُنعت بلا صوت، لا صوت لها أصلًا."),
            ("هل يمكن صنع ملصقات صوتية على آيفون؟", "نعم، داخل واتساب نفسه: وصلت الميزة إلى واتساب على آيفون وأندرويد. أما Sticker Search، التطبيق المجاني في هذه الصفحة، فهو لأندرويد فقط."),
            ("من أين أحمّل ملصقات صوتية أو حزم ملصقات بالصوت؟", "اصنعها بنفسك في صانع الملصقات في واتساب، أو احفظ ما يرسله أصدقاؤك في المفضلة، أو أضف حزمة من تطبيق يضع الصوت فيها. يقبل واتساب الصوت في حزم التطبيقات الأخرى منذ 10 ديسمبر 2026؛ أما الحزم المصنوعة بلا صوت فتصل صامتة. ويمكن تحويل فيديو قصير بصوته إلى ملصق صوتي."),
            ("هل يمكن إرسال ملصق صوتي إلى قناة؟", "لا. تعمل الملصقات الصوتية في المحادثات الفردية والمجموعات، لا في القنوات."),
        ],
    },
}


def local_guide(lang, g):
    """The sound sticker guide in one more language, built from LOCAL_GUIDES[lang]."""
    def li(items):
        return "".join(f"<li>{x}</li>" for x in items)
    others = [(p, GUIDE_NAMES[l], SWITCH_TEXT[l]) for l, p in TRANSLATIONS[0].items() if l not in ("en", lang)]
    body = article(
        g["path"], g["crumb"], g["h1"],
        f"""<div class="answer"><strong>{g["answer_label"]}</strong>{g["answer"]}</div>
<p>{g["intro"]}</p>
{sound_teaser(lang)}
{lang_switch(g["path"])}""",
        f"""<h2 id="whatsapp">{g["h_make"]}</h2>
<p>{g["same_steps"]}</p>
<ol class="steps">{li(g["steps"])}</ol>
<p>{g["receiver"]}</p>
<h2 id="no-button">{g["h_nobutton"]}</h2>
<ul>{li(g["nobutton"])}</ul>
<h2 id="no-sound">{g["h_nosound"]}</h2>
<ul>{li(g["nosound"])}</ul>
<h2 id="get">{g["h_get"]}</h2>
<p>{g["get_p"]}</p>
<ul>{li(g["get"])}</ul>
<p>{g["packs"]}</p>
<h2 id="sticker-search">{g["h_ss"]}</h2>
<p>{g["ss_p"]}</p>
<figure>{screen("maker", g["fig_alt"])}<figcaption>{g["fig_cap"]}</figcaption></figure>
<ol class="steps">{li(g["ss_steps"])}</ol>
<p>{g["ss_find"]}</p>
<h2 id="limits">{g["h_limits"]}</h2>
<div class="table-wrap"><table>
<tr><th>{g["th"][0]}</th><th>{g["th"][1]}</th></tr>
{"".join(f"<tr><td>{a}</td><td>{b}</td></tr>" for a, b in g["limits"])}
</table></div>
<h2 id="apps">{g["h_apps"]}</h2>
<p>{g["apps"]}</p>
<h2 id="faq">{g["h_faq"]}</h2>
{faq_html(g["faq"])}
<h2 id="sources">{g["h_sources"]}</h2>
<ul>{SOURCES_EN}</ul>""",
        screen("sounds-tab", g["aside_alt"]),
        ["sound-stickers/"] + [p for p, _, _ in others],
        close_band(lang=lang, stickers=("speaker", "micLoud", "aaah", "kyaBaat")),
        lang=lang,
        related_extra=[("sound-stickers/", "Sound stickers (English)", "The full guide, in English.")] + others,
    )
    ld = [
        article_ld(g["path"], g["h1"], g["desc"], "assets/app/maker.webp", "Article", APP_REF, published="2026-12-14", lang=lang),
        crumbs_ld([("", CHROME[lang]["home"]), (g["path"], g["crumb"])]),
    ]
    return body, ld

# ------------------------------------------------------------------------------------------
# Guide: sending with any keyboard
# ------------------------------------------------------------------------------------------

keyboard_body = article(
    "send-stickers-with-any-keyboard/", "Send with any keyboard",
    "How to use your WhatsApp stickers from any keyboard",
    f"""<div class="answer"><strong>The short answer</strong>Gboard, Samsung Keyboard and SwiftKey have sticker sections of their own, but they don't list the stickers you have in WhatsApp. With Sticker Search, type a word in a WhatsApp chat, select it and choose <strong>Find sticker</strong> from the menu that pops up (it may be under ⋮). Your matching WhatsApp stickers slide up over the chat, and the one you tap replaces the word. It works with Gboard, Samsung Keyboard, SwiftKey or any other keyboard, and there is an optional Sticker Search keyboard too.</div>
<p>Most sticker apps ask you to switch to their keyboard. Sticker Search doesn't: it adds itself to Android's text-selection menu, so you keep typing on the keyboard you like.</p>""",
    f"""<h2>{since("0.5", "Five", "Four")} ways to bring up your stickers</h2>
<div class="table-wrap"><table>
<tr><th>Way in</th><th>How</th><th>Needs</th></tr>
<tr><td><strong>Find sticker</strong></td><td>Select a word you typed, choose Find sticker from the text menu</td><td>Nothing</td></tr>
<tr><td><strong>Share</strong></td><td>Share a word to Sticker Search, if Find sticker isn't in the menu</td><td>Nothing</td></tr>
<tr><td><strong>The round button</strong></td><td>A small button above your keyboard in WhatsApp opens your stickers</td><td>The helper switch</td></tr>
<tr><td><strong>The Sticker Search keyboard</strong></td><td>Switch to it with the globe key and pick</td><td>The keyboard switch</td></tr>
{since("0.5", '<tr><td><strong>Quick Settings</strong></td><td>Swipe down in any app and tap Stickers</td><td>The button, added once in Settings</td></tr>', "")}
</table></div>
<p>Each one can be switched off by itself in Settings, under <strong>Ways to open your stickers</strong>.</p>
<figure>{screen("search-in-chat", "The sticker sheet floating over a WhatsApp chat")}<figcaption>The sheet floats over the chat; the app doesn't come to the front.</figcaption></figure>
<h2>Send with one tap (optional)</h2>
<p>Out of the box, the sticker you pick is copied and you paste it. To have it go straight into the chat, turn on two switches in the <strong>Send with one tap</strong> card at the top of the app:</p>
<ol class="steps">
<li><strong>The sticker keyboard.</strong> You never type on it. Android only lets a keyboard put a picture into another app's message box.</li>
<li><strong>The helper</strong> (Accessibility, Installed apps, Sticker Search button). Android only lets an accessibility service switch keyboards for you, {since("0.5", "so it opens the sticker keyboard, which puts the sticker in and stays for the next one.", "so it hops to the sticker keyboard for an instant, puts the sticker in and switches back.")}</li>
</ol>
<h3>Helper switch greyed out?</h3>
<p>Android blocks accessibility for apps installed outside the Play Store until you allow it. Tap the greyed-out switch once and OK the "Restricted setting" message, open the app's <strong>App info</strong>, tap ⋮, choose <strong>Allow restricted settings</strong>, then try the switch again. The app's <strong>Greyed out?</strong> button walks you through it.</p>
{since("0.5", '<h2>Send several stickers in a row</h2><p>After the first one your stickers stay open where the keyboard was, and every tap sends another. Tap the message box, or Back to keyboard, to type again. Hold the round button to go straight there. In the app you can also select up to ten stickers and tap Send: open a chat, and one tap sends them all.</p>', '<h2>Keep your keyboard up after sending</h2><p>With the sheet set to open "ready to type", your own keyboard stays up while you search and comes back after a sticker is sent, so you can keep chatting.</p>')}
<h2>How the sticker arrives</h2>
<p>Stickers go in as real WhatsApp stickers, not photos, so there is no GIF preview and no "send as" question. Animated stickers are fitted to WhatsApp's rules first so they keep moving: see <a href="{BASE}fix-frozen-animated-stickers/">why animated stickers freeze</a>. If a chat app won't take a sticker, Settings can send GIFs or plain images instead, and anything that can't be put in is copied for pasting.</p>
<div class="note"><p>The keyboard records nothing and the helper doesn't read your messages: it only checks which app and keyboard are on screen. Both are off until you turn them on. Details in the <a href="{BASE}privacy/">privacy policy</a>.</p></div>""",
    screen("keyboard", "Selecting a word and choosing Find sticker with Gboard still up"),
    ["search-whatsapp-stickers/", "fix-frozen-animated-stickers/", "privacy/", "faq/"],
)
keyboard_ld = [
    article_ld("send-stickers-with-any-keyboard/", "Send stickers in WhatsApp with any keyboard", "Find and send WhatsApp stickers from the text-selection menu with Gboard, Samsung Keyboard or SwiftKey, plus optional one-tap sending.", "assets/app/keyboard.webp", about=APP_REF),
    crumbs_ld([("", "Home"), ("send-stickers-with-any-keyboard/", "Send with any keyboard")]),
]

# ------------------------------------------------------------------------------------------
# Guide: your own sticker pack (from version 0.5)
# ------------------------------------------------------------------------------------------

PACK_FAQ = [
    ("How many stickers can a WhatsApp pack have?", "3 to 30. That is WhatsApp's rule for packs from apps. For more, make a second pack."),
    ("Can a pack mix animated and still stickers?", "WhatsApp wants a pack to be all animated or all still. Sticker Search takes care of it: next to moving stickers, a still one is turned into an animation that simply doesn't move."),
    ("Do I need to keep the app installed?", "Once added, the pack sits in WhatsApp's own sticker tray and you send from there. Keep the app if you want to add more stickers to it later."),
    ("Can I share my pack with a friend?", "Send them the stickers you like from the tray; they can add each one to their favourites. The pack itself is on your phone."),
    ("Why won't WhatsApp add my pack?", "Usually a sticker breaks a rule: it must be 512 × 512, under 100 KB still or 500 KB animated. Sticker Search fits each one before it hands the pack over, and leaves out any it can't read."),
]
pack_body = article(
    "make-whatsapp-sticker-pack/", "Make a sticker pack",
    "How to make your own WhatsApp sticker pack",
    f"""<div class="answer"><strong>The short answer</strong>In Sticker Search, hold a sticker, tap the others you want and choose <strong>Pack</strong>. Give it a name, and WhatsApp asks whether to add it. The pack then has its own tab in WhatsApp's sticker tray. It works with 3 to 30 stickers, moving ones included, and it is free. WhatsApp can also collect stickers into a pack by itself, one sticker at a time.</div>
<p>Favourites are one long row. A pack gives the stickers you use for work, for the family group or for one friend a place of their own.</p>""",
    f"""<h2>Make a pack from stickers you already have</h2>
<ol class="steps">
<li>Open Sticker Search on Android and search for the stickers: by a word, by what they show, or by who is in them.</li>
<li>Hold one sticker, then tap the rest. <strong>Select all</strong> takes everything the search found.</li>
<li>Tap <strong>Pack</strong> and type a name.</li>
<li>WhatsApp opens and shows the pack. Tap <strong>Add to your stickers</strong>.</li>
</ol>
<p>To add more later, select them, tap <strong>Pack</strong> and use the same name again.</p>
<h2>A pack of one friend</h2>
<p>Tap a face in the app to see <a href="{BASE}find-stickers-by-face/">every sticker that friend is in</a>, then the pack button beside their name. It makes a good birthday joke.</p>
<h2>In WhatsApp itself</h2>
<p>Tap a sticker in a chat and choose <strong>Add to sticker pack</strong>, then pick a pack or start a new one. It is built in, but it goes one sticker at a time and you have to find each one first.</p>
<h2>A pack with sound</h2>
<p>Sound stickers you make in the app go into a pack called <strong>My sounds</strong>, each with its sound. Two more come ready made: hear them on the <a href="{BASE}sound-stickers/download/">sound stickers page</a>.</p>
<h2>WhatsApp's rules for a pack</h2>
<ul>
<li>3 to 30 stickers, all animated or all still.</li>
<li>Each 512 × 512 pixels, WebP, up to 100 KB still or 500 KB animated.</li>
<li>A 96 × 96 picture for the tab in the tray.</li>
</ul>
<p>Sticker Search does all of this for you. The full list is in <a href="{BASE}whatsapp-sticker-size-requirements/">WhatsApp sticker size and format</a>.</p>
<h2 id="faq">Questions</h2>
{faq_html(PACK_FAQ)}""",
    screen("groups", "Choosing stickers in Sticker Search"),
    ["find-stickers-by-face/", "sound-stickers/download/", "whatsapp-sticker-size-requirements/", "whatsapp-sticker-packs-and-favourites/"],
) if since("0.5", True, False) else ""
pack_ld = [
    article_ld("make-whatsapp-sticker-pack/", "How to make your own WhatsApp sticker pack", "Turn stickers you already have into a WhatsApp sticker pack, moving ones included.", "assets/app/groups.webp", about=APP_REF, published="2026-12-25"),
    crumbs_ld([("", "Home"), ("make-whatsapp-sticker-pack/", "Make a sticker pack")]),
]

# ------------------------------------------------------------------------------------------
# Guide: frozen animated stickers
# ------------------------------------------------------------------------------------------

FROZEN_FAQ = [
    ("Why does my animated sticker show as a still picture in WhatsApp?",
     "When another app hands WhatsApp an animated sticker that is not exactly 512 × 512 pixels, WhatsApp labels it 512 × 512 anyway and it arrives frozen on its first frame."),
    ("Why does WhatsApp say it can't send a pasted sticker?",
     "Pasted and shared stickers are checked at the door: anything that isn't exactly 512 × 512 is refused."),
    ("What size should a WhatsApp sticker be?",
     "512 × 512 pixels, WebP. Animated stickers must be under 500 KB with every frame shown for at least 8 ms and the loop no longer than 10 seconds. Still stickers in packs must be under 100 KB."),
    ("Do stickers made in WhatsApp's own sticker maker break these rules?",
     "Often. Many are 220 × 220 and some are close to 1 MB. WhatsApp plays them when it sends them itself, but they freeze or are refused when another app sends them back."),
]

frozen_body = article(
    "fix-frozen-animated-stickers/", "Frozen animated stickers",
    "Why WhatsApp animated stickers arrive frozen, and the fix",
    f"""<div class="answer"><strong>The short answer</strong>WhatsApp only plays an animated sticker that another app hands it if it is exactly 512 × 512 pixels, under 500 KB, with every frame up for at least 8 ms and the loop no longer than 10 seconds. Break one rule and it arrives as a still picture, or isn't sent at all. Sticker Search fits each sticker to these rules before sending.</div>
<p>You send an animated sticker from a sticker app or keyboard and it lands in the chat as a still picture. Or you paste one and WhatsApp says it can't send it. Both come down to the same four rules.</p>""",
    f"""<h2>The four rules</h2>
<div class="table-wrap"><table>
<tr><th>Rule</th><th>What happens if it's broken</th></tr>
<tr><td><strong>Exactly 512 × 512 pixels</strong></td><td>From a keyboard: arrives frozen on the first frame. Pasted or shared: refused.</td></tr>
<tr><td><strong>Under 500 KB</strong> (animated)</td><td>Refused or not played.</td></tr>
<tr><td><strong>Every frame at least 8 ms</strong></td><td>Not played as an animation.</td></tr>
<tr><td><strong>Whole loop no longer than 10 s</strong></td><td>Not played as an animation.</td></tr>
</table></div>
<p>The catch is that many stickers break them, especially ones made in WhatsApp's own sticker maker: 220 × 220 is common, and some are over 900 KB. WhatsApp plays those when it sends them itself, which is why the same sticker works from WhatsApp's tray and freezes from another app.</p>
<h2>How to fix it</h2>
<p>Bring the sticker within the rules before it is sent, without spoiling it:</p>
<ol class="steps">
<li><strong>If it already fits, change nothing.</strong> Most stickers do.</li>
<li><strong>If it is only a little off, re-time or pad it.</strong> Hold frames that are too short at 8 ms, speed up a loop that is too long instead of cutting it, and centre a nearly-full-size sticker on a 512 × 512 canvas. The picture data isn't touched, so there is no quality loss.</li>
<li><strong>Otherwise redraw every frame at 512 × 512</strong> and lower the quality step by step until it is under 500 KB, dropping frames only once the picture would get muddy.</li>
</ol>
<p>Sticker Search does exactly this automatically for every sticker it sends, keeps the fitted copy so the next send is instant, prepares copies in the background, and never changes your original files. On a 560-sticker library, 407 needed nothing and 153 were fitted, with none failing.</p>
<figure>{screen("settings", "Sticker Search setting that fits stickers to WhatsApp's 512 by 512, 500 KB rules")}<figcaption>On by default: fit stickers to WhatsApp's rules.</figcaption></figure>
<div class="note"><p><strong>Sound stickers are the exception.</strong> WhatsApp finds a sound sticker's sound by the file's fingerprint, so changing a single byte would make it arrive silent. Sticker Search always sends those untouched. <a href="{BASE}sound-stickers/">More on sound stickers</a>.</p></div>
<h2>Settings for animated stickers</h2>
<ul>
<li><strong>Send as</strong> sticker (recommended), GIF or plain image, for chat apps that won't take stickers.</li>
<li><strong>Enlarge small stickers</strong>, or keep their exact pixels.</li>
<li><strong>Prepare in the background</strong>, or prepare everything now; clear the prepared copies.</li>
<li><strong>If a sticker arrived looking wrong</strong>: what was sent last and what was done to it.</li>
</ul>
<h2>Questions</h2>
{faq_html(FROZEN_FAQ)}""",
    screen("animated", "The Animated group, with moving and sound stickers marked"),
    ["whatsapp-sticker-maker/", "sound-stickers/", "send-stickers-with-any-keyboard/", "how-it-works/", "faq/"],
    close_band("Send animated stickers that move", "Sticker Search fits every sticker to WhatsApp's rules before it goes out. Free, offline, open source.", ("catParty", "faceLaugh", "fire", "okBye")),
)
frozen_ld = [
    article_ld("fix-frozen-animated-stickers/", "Why WhatsApp animated stickers arrive frozen, and the fix", "The 512 × 512, 500 KB, 8 ms and 10 s rules WhatsApp applies to stickers from other apps, and how to fit stickers to them.", "assets/app/animated.webp", about=APP_REF),
    crumbs_ld([("", "Home"), ("fix-frozen-animated-stickers/", "Frozen animated stickers")]),
]

# ------------------------------------------------------------------------------------------
# Guide: packs and favourites
# ------------------------------------------------------------------------------------------

PACKS_FAQ = [
    ("Where are WhatsApp stickers stored on Android?",
     "In Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Stickers on your phone's internal storage. For WhatsApp Business the folder is under com.whatsapp.w4b instead. Stickers from packs downloaded in WhatsApp's sticker store are next to it, in WhatsApp Backup Excluded Stickers."),
    ("What is the WhatsApp Backup Excluded Stickers folder?",
     "It holds the stickers from packs you added from WhatsApp's own sticker store. As its name says, WhatsApp leaves it out of backups; those packs can be downloaded again from the store."),
    ("Why are the sticker files named with random letters?",
     "WhatsApp names each sticker file by a code made from its contents, not by what it shows, so the folder can't be searched by name. Sticker Search reads the stickers themselves instead."),
    ("Where are WhatsApp stickers stored on iPhone?",
     "Inside WhatsApp's own app storage, which the Files app can't open. Sticker Search is for Android only."),
]

packs_body = article(
    "whatsapp-sticker-packs-and-favourites/", "Where WhatsApp stores stickers",
    "Where are WhatsApp stickers stored on Android?",
    f"""<div class="answer"><strong>The short answer</strong>On Android, WhatsApp saves every sticker you send or receive in <code>Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Stickers</code>. Stickers from packs you added from WhatsApp's store are in <code>Media/WhatsApp Backup Excluded Stickers</code>, and WhatsApp's own copies of your sticker collection are in <code>Backups/Stickers</code>. WhatsApp deletes a sticker's file along with its chat, even a favourite; Sticker Search keeps its own copy, so favourites survive.</div>
<p>Three folders hold all your WhatsApp stickers. Here is what is in each one, how to open them, and how to search them all at once.</p>""",
    f"""<h2>WhatsApp's sticker folders on Android</h2>
<div class="table-wrap"><table>
<tr><th>Folder (under <code>Android/media/com.whatsapp/WhatsApp</code>)</th><th>What is in it</th><th>In Sticker Search</th></tr>
<tr><td><code>Media/WhatsApp Stickers</code></td><td>Every sticker sent or received in your chats</td><td>Chosen when you set up</td></tr>
<tr><td><code>Media/WhatsApp Backup Excluded Stickers</code></td><td>Stickers from packs you added in WhatsApp's sticker store</td><td>A "WhatsApp packs" group</td></tr>
<tr><td><code>Backups/Stickers</code></td><td>Locked copies of the stickers in WhatsApp's own collection: favourites, recent ones and ones you made; only their names can be read</td><td>A "Saved" group</td></tr>
</table></div>
<p>For WhatsApp Business the same folders are under <code>com.whatsapp.w4b</code>.</p>
<h2>How to open the WhatsApp Stickers folder</h2>
<ol class="steps">
<li>Open your phone's <strong>Files</strong> app (Files by Google, or My Files on Samsung).</li>
<li>Go to <strong>Internal storage</strong>, then <strong>Android</strong>, <strong>media</strong>, <strong>com.whatsapp</strong>, <strong>WhatsApp</strong>, <strong>Media</strong>.</li>
<li>Open <strong>WhatsApp Stickers</strong>. Every sticker is a <code>.webp</code> file named by a code, not by what it shows.</li>
</ol>
<p>That naming is why scrolling the folder rarely finds the sticker you want. Sticker Search opens the same folder through Android's folder picker, read-only, and reads the words and pictures on every sticker so you can search them. See <a href="{BASE}search-whatsapp-stickers/">how to search WhatsApp stickers</a>.</p>
<h2>What is the WhatsApp Backup Excluded Stickers folder?</h2>
<p>It holds the stickers from packs you downloaded in WhatsApp's own sticker store. As the name says, WhatsApp leaves this folder out of its backups; the packs can be downloaded again from the store. Add the folder in Sticker Search and those stickers join the rest, searchable by their words, pictures and pack names. Packs in WhatsApp's newer animation format can't be sent as stickers by another app, so those are left out.</p>
<h2>Where are WhatsApp favourite stickers stored?</h2>
<p>WhatsApp keeps its list of favourites to itself, inside its own storage. The sticker files are in <code>WhatsApp Stickers</code> like any other, and WhatsApp's backup folder <code>Backups/Stickers</code> names every sticker in its collection by a fingerprint of the file. Sticker Search reads only those names, fingerprints your stickers the same way, and gathers the matches in a <strong>Saved</strong> group. <strong>Show</strong> in Settings can narrow everything to just those. To find them inside WhatsApp, see <a href="{BASE}find-favourite-stickers-whatsapp/">how to find favourite stickers in WhatsApp</a>.</p>
<h2>Why stickers disappear, and how to keep favourites</h2>
<p>Delete a chat and WhatsApp deletes the sticker files that came with it, favourite or not. With the backup folder added, Sticker Search keeps its own copy of every sticker WhatsApp has saved while the file still exists, and uses it once the file is gone. The copy is dropped when WhatsApp no longer has the sticker saved.</p>
<div class="note"><p>A favourite that has never been sent or received exists only inside WhatsApp, so it can't be read. Send it once, to yourself for instance, and it shows up and stays. One saved in the last day or so may not be in WhatsApp's backup list yet.</p></div>
<h2>Bring the other folders into Sticker Search</h2>
<p>Once your chat stickers are in, the app shows a <strong>Bring in the rest of your stickers</strong> card with an <strong>Add</strong> button for each of the other two folders; they are always in Settings under <strong>Your stickers</strong> too.</p>
<h2>Questions</h2>
{faq_html(PACKS_FAQ)}""",
    screen("settings", "Settings listing the WhatsApp sticker folders the app reads"),
    ["stickers/", "find-favourite-stickers-whatsapp/", "search-whatsapp-stickers/", "organise-whatsapp-stickers/", "whatsapp-sticker-size-requirements/"],
)
packs_ld = [
    article_ld("whatsapp-sticker-packs-and-favourites/", "Where WhatsApp stores stickers on Android", "WhatsApp's sticker folders on Android: WhatsApp Stickers, WhatsApp Backup Excluded Stickers and Backups/Stickers, how to open them, and keeping favourites after a chat is deleted.", "assets/app/settings.webp", about=APP_REF),
    crumbs_ld([("", "Home"), ("whatsapp-sticker-packs-and-favourites/", "Where WhatsApp stores stickers")]),
]

# ------------------------------------------------------------------------------------------
# Guide: organising
# ------------------------------------------------------------------------------------------

organise_body = article(
    "organise-whatsapp-stickers/", "Organise stickers",
    "How to organise WhatsApp stickers, by hand or automatically",
    f"""<div class="answer"><strong>The short answer</strong>In WhatsApp you can star favourites, move a sticker to the front, and make named packs, one sticker at a time. To organise all of them at once on Android, <a href="{play("text")}">Sticker Search</a> is a free sticker organiser: it sorts your stickers into groups by itself (People, Animals, Food, Emoji, Words, Animated, Sound and more), gathers people by face, and takes your own tags. Nothing leaves the phone.</div>
<p>Nobody wants to sort a thousand stickers by hand. Here is what WhatsApp offers, what the app does for you, and the bits you can add.</p>""",
    f"""<h2 id="whatsapp">What WhatsApp itself can do</h2>
<div class="table-wrap"><table>
<tr><th>To</th><th>Do this in the sticker tray</th></tr>
<tr><td>Keep the best ones together</td><td>Tap a sticker in a chat and add it to favourites; they are behind the star</td></tr>
<tr><td>Move one to the front</td><td>Tap and hold it, then move it to the top</td></tr>
<tr><td>Put packs in order</td><td>Open the sticker store with the plus sign, then <strong>Your stickers</strong>, and drag them</td></tr>
<tr><td>Make a pack with a name</td><td>Tap and hold a sticker, then add it to a sticker pack</td></tr>
<tr><td>Remove several at once</td><td>Select them in the tray, then remove</td></tr>
</table></div>
<p>That works for a few dozen. WhatsApp has no folders by subject, no tags and no way to sort what friends sent you.</p>
<h2 id="groups">Groups that make themselves</h2>
<div class="table-wrap"><table>
<tr><th>Group</th><th>What goes in it</th></tr>
<tr><td>People, Kids</td><td>Stickers made from photos of people; a detected face makes a sticker People</td></tr>
<tr><td>Characters, Animals, Food, Emoji, Things</td><td>The picture model's best guess at what the sticker shows</td></tr>
<tr><td>Words</td><td>Stickers that are mostly lettering</td></tr>
<tr><td>Animated</td><td>Moving stickers (type <code>gifs</code>)</td></tr>
<tr><td>Sound</td><td>WhatsApp sound stickers (type <code>sound</code>, <code>audio</code> or <code>voice</code>)</td></tr>
<tr><td>Saved, WhatsApp packs</td><td>Stickers WhatsApp has in its collection, and stickers from its packs</td></tr>
</table></div>
<p>A sticker only joins a group when the model is fairly sure; uncertain ones are left ungrouped rather than guessed at.</p>
<figure>{screen("groups", "The Animals group, made automatically")}<figcaption>Tap a group chip, or type its name.</figcaption></figure>
<h2>Your own tags</h2>
<ul>
<li>Tap a sticker to add tags to it.</li>
<li>Long-press several stickers and tag them all at once.</li>
<li>Tags rank above everything else in search, so a tag is the surest way to find a sticker.</li>
</ul>
<h2>People</h2>
<p>A face appears once the app has found that person in more than one sticker. Tap to filter, hold to name, and give two faces the same name to merge them. See <a href="{BASE}find-stickers-by-face/">search by face</a>.</p>
<h2>Shortcut words</h2>
<p>From the app or from a chat, these open a group instead of searching: <code>all</code>, any group's name (<code>animals</code> or just <code>animal</code>), <code>gifs</code>, <code>sound</code>, and any name you have given a face.</p>
<h2>The sticker sheet</h2>
<p>In Settings you can choose whether the sheet over a chat opens ready to type or ready to browse, how big stickers are, whether the row of faces shows, and whether animations play while you browse.</p>
<h2 id="packs">From a group to a WhatsApp pack</h2>
<p>Found all the cats, or every sticker of one friend? Select them and tap <strong>Pack</strong>: they become a sticker pack in WhatsApp's own tray. <a href="{BASE}make-whatsapp-sticker-pack/">How to make a pack</a>.</p>
<h2 id="faq">Questions</h2>
{faq_html([
    ("Is there an app to organise WhatsApp stickers?", "On Android, yes: Sticker Search sorts every sticker you have sent or received into groups, by what it shows and who is in it, and lets you add tags. It is free, and works on the phone without a cloud."),
    ("Can I make folders for stickers in WhatsApp?", "Not as such. The closest thing is a sticker pack with a name: tap and hold a sticker and add it to a pack. A pack holds up to 30 stickers."),
    ("How do I sort stickers by person?", "WhatsApp can't. Sticker Search groups stickers by face: tap a face to see all of that person's stickers, and hold it to give it a name."),
    ("Does organising change my stickers in WhatsApp?", "No. Sticker Search only reads WhatsApp's sticker folder. Groups and tags are kept in the app; nothing in WhatsApp is moved, renamed or deleted."),
])}""",
    screen("groups", "Stickers in the Animals group"),
    ["find-stickers-by-face/", "find-stickers-by-picture/", "whatsapp-sticker-packs-and-favourites/", "search-whatsapp-stickers/"],
)
organise_ld = [
    article_ld("organise-whatsapp-stickers/", "How to organise WhatsApp stickers, by hand or automatically", "WhatsApp's own tools for sorting stickers, and automatic groups, faces and tags with a free sticker organiser for Android.", "assets/app/groups.webp", about=APP_REF),
    crumbs_ld([("", "Home"), ("organise-whatsapp-stickers/", "Organise stickers")]),
]

# ------------------------------------------------------------------------------------------
# Guide: favourite stickers (what most of the site's search traffic asks about)
# ------------------------------------------------------------------------------------------

FAV_FAQ = [
    ("Where is the favourites tab in WhatsApp stickers?",
     "In the sticker tray. Open a chat, tap the emoji button in the message box, choose the Stickers tab, and tap the star at the top of the tray. That row is your favourites."),
    ("How do I add a sticker to favourites in WhatsApp?",
     "Tap the sticker in the chat and choose Add to Favourites. It then appears behind the star in the sticker tray."),
    ("How do I remove a favourite sticker?",
     "Open the favourites in the sticker tray, tap and hold the sticker, tap the bin and choose Remove. The sticker isn't deleted, it just leaves your favourites."),
    ("Why did my favourite stickers disappear?",
     "WhatsApp deletes a sticker's file along with the chat it came in, even if it is a favourite. Sticker Search keeps its own copy of every sticker WhatsApp has saved, so favourites stay searchable after their chat is deleted."),
    ("Where are saved stickers on WhatsApp?",
     "Saved stickers are your favourites, behind the star in the sticker tray. Their files are in Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Stickers, and WhatsApp's own copies of its collection are in WhatsApp/Backups/Stickers."),
    ("Can I see all the stickers I made in WhatsApp?",
     "Stickers you make with WhatsApp's sticker maker are part of its sticker collection, with your favourites and recent ones. Sticker Search gathers everything WhatsApp has saved in a Saved group, once each sticker has been sent or received at least once."),
]

fav_body = article(
    "find-favourite-stickers-whatsapp/", "Find favourite stickers",
    "How to find your favourite stickers in WhatsApp",
    f"""<div class="answer"><strong>The short answer</strong>Open any chat, tap the emoji button in the message box, choose the <strong>Stickers</strong> tab and tap the <strong>star</strong> at the top of the sticker tray: that is your Favourites. To add one, tap a sticker in a chat and choose <strong>Add to Favourites</strong>. To remove one, tap and hold it in Favourites, tap the bin and choose <strong>Remove</strong>. Deleting the chat a sticker came in deletes its file, so Sticker Search keeps a copy of your favourites and lets you search them by what is on them.</div>
<p>Favourites are the stickers you starred so you could find them again. Here is where WhatsApp keeps them, how to add and remove them, and how to stop them going missing.</p>
<nav class="toc" aria-label="On this page"><strong>On this page</strong><ol>
<li><a href="#find">Find your favourites</a></li><li><a href="#add">Add and remove</a></li>
<li><a href="#where">Where they are saved</a></li><li><a href="#missing">Why they go missing</a></li>
<li><a href="#search">Search them by what's on them</a></li><li><a href="#faq">Questions</a></li></ol></nav>""",
    f"""<h2 id="find">Find your favourite stickers in WhatsApp</h2>
<ol class="steps">
<li>Open any chat or group.</li>
<li>Tap the <strong>emoji button</strong> in the message box, then the <strong>Stickers</strong> tab (a square with a folded corner).</li>
<li>Tap the <strong>star</strong> in the row at the top of the sticker tray. Your favourites appear, newest first.</li>
<li>Tap one to send it.</li>
</ol>
<p>The clock next to the star is <strong>Recents</strong>, the stickers you used last. The magnifying glass searches by emoji and pack tags; see <a href="{BASE}search-whatsapp-stickers/">how to search stickers in WhatsApp</a> for what it can and can't find.</p>
<h2 id="add">Add and remove favourite stickers</h2>
<ul>
<li><strong>Add:</strong> tap a sticker in a chat, then <strong>Add to Favourites</strong>.</li>
<li><strong>Remove:</strong> in Favourites, tap and hold the sticker, tap the bin, then <strong>Remove</strong>. This only takes it out of Favourites; the sticker isn't deleted.</li>
</ul>
<h2 id="where">Where WhatsApp saves favourite stickers</h2>
<p>The list of favourites lives inside WhatsApp's own storage, which other apps can't read. The sticker files themselves are in <code>Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Stickers</code> with every other sticker you were sent, and WhatsApp keeps locked copies of its whole collection, favourites included, in <code>WhatsApp/Backups/Stickers</code>. Every folder is explained in <a href="{BASE}whatsapp-sticker-packs-and-favourites/">where WhatsApp stores stickers</a>.</p>
<h2 id="missing">Why favourite stickers go missing</h2>
<p>When you delete a chat, WhatsApp deletes the sticker files that came with it, favourite or not. With nothing left to show, the favourite disappears too. Sticker Search can keep them: add WhatsApp's backup folder in its settings and it keeps its own copy of every sticker WhatsApp has saved while the file still exists, then uses that copy once the file is gone.</p>
<div class="note"><p>A favourite that has never been sent or received exists only inside WhatsApp, so no other app can read it. Send it once, to yourself for instance, and it is kept from then on.</p></div>
<h2 id="search">Search your favourites by what is on them</h2>
<p>Scrolling a long row of favourites is slow. Sticker Search gathers every sticker WhatsApp has saved (favourites, recent ones and ones you made) in a <strong>Saved</strong> group, and <strong>Show</strong> in Settings can narrow every search to just those. Then type the words on a sticker, like <code>good morning</code>, or describe it, like <code>crying cat</code>, from inside any chat.</p>
<figure>{screen("search-in-chat", "Sticker Search finding birthday stickers over a WhatsApp chat")}<figcaption>Select a word in a chat and choose Find sticker.</figcaption></figure>
<h2 id="faq">Questions</h2>
{faq_html(FAV_FAQ)}""",
    screen("words-on-it", "Searching good night in Sticker Search finds stickers with those words on them"),
    ["stickers/", "whatsapp-sticker-packs-and-favourites/", "search-whatsapp-stickers/", "organise-whatsapp-stickers/", "send-stickers-with-any-keyboard/"],
)
fav_ld = [
    article_ld("find-favourite-stickers-whatsapp/", "How to find your favourite stickers in WhatsApp", "Where WhatsApp's favourite stickers are, how to add and remove them, where they are saved, and how to keep them after a chat is deleted.", "x", "Article", APP_REF, published=UPDATED),
    crumbs_ld([("", "Home"), ("find-favourite-stickers-whatsapp/", "Find favourite stickers")]),
]

# ------------------------------------------------------------------------------------------
# Guide: WhatsApp's sticker rules (from WhatsApp's own sticker sample and its app's code)
# ------------------------------------------------------------------------------------------

SIZE_FAQ = [
    ("What size is a WhatsApp sticker?", "Exactly 512 × 512 pixels, in WebP format."),
    ("What is the maximum file size of a WhatsApp sticker?", "100 KB for a still sticker and 500 KB for an animated one."),
    ("How long can an animated WhatsApp sticker be?", "The whole animation can last at most 10 seconds, and every frame must be shown for at least 8 milliseconds."),
    ("How many stickers can a WhatsApp sticker pack have?", "From 3 to 30. A pack is either all still or all animated, and each sticker can carry up to three emoji."),
    ("What size is the WhatsApp sticker tray icon?", "96 × 96 pixels, not animated, and no more than 50 KB."),
    ("Can WhatsApp stickers have sound?", "Yes, since late 2026. In WhatsApp's own sticker maker, up to 10 seconds on a sticker made from a photo and 5 seconds on one made from a video. In a sticker pack from another app, up to 10 seconds and 256 KB for each sound (WhatsApp for Android 2.26.48.10 or newer)."),
]

size_body = article(
    "whatsapp-sticker-size-requirements/", "Sticker size and format",
    "WhatsApp sticker size and format requirements",
    f"""<div class="answer"><strong>The short answer</strong>A WhatsApp sticker must be a <strong>512 × 512 pixel WebP</strong> image. A still sticker can be up to <strong>100 KB</strong> and an animated one up to <strong>500 KB</strong>, with every frame shown for at least <strong>8 ms</strong> and the whole loop no longer than <strong>10 seconds</strong>. A pack holds <strong>3 to 30</strong> stickers and has a <strong>96 × 96</strong> tray icon of up to 50 KB.</div>
<p>These are the rules from WhatsApp's own sticker sample, plus what WhatsApp actually does with stickers that break them, read from the app itself while building Sticker Search.</p>""",
    f"""<h2>Every rule in one table</h2>
<div class="table-wrap"><table>
<tr><th>Rule</th><th>Requirement</th></tr>
<tr><td>Dimensions</td><td>Exactly 512 × 512 pixels</td></tr>
<tr><td>Format</td><td>WebP, with a transparent background</td></tr>
<tr><td>Still sticker file size</td><td>100 KB or less</td></tr>
<tr><td>Animated sticker file size</td><td>500 KB or less</td></tr>
<tr><td>Frame duration (animated)</td><td>At least 8 ms per frame</td></tr>
<tr><td>Animation length</td><td>10 seconds or less in total</td></tr>
<tr><td>Tray icon</td><td>96 × 96 pixels, not animated, 50 KB or less</td></tr>
<tr><td>Stickers per pack</td><td>3 to 30, all still or all animated</td></tr>
<tr><td>Emoji per sticker</td><td>Up to 3</td></tr>
<tr><td>Outline (recommended)</td><td>An 8 px white stroke around the sticker</td></tr>
<tr><td>Sound (sound stickers)</td><td>In a pack from another app: up to 10 s and 256 KB, Opus or AAC. In WhatsApp's own maker: up to 10 s on a photo sticker, 5 s on one made from a video</td></tr>
</table></div>
<h2>What happens when a sticker breaks the rules</h2>
<p>WhatsApp is strict with stickers that come from another app, such as a sticker keyboard or a paste:</p>
<ul>
<li><strong>Not exactly 512 × 512:</strong> an animated sticker from a keyboard arrives frozen on its first frame; a pasted or shared one is refused.</li>
<li><strong>Over 500 KB, frames under 8 ms or a loop over 10 s:</strong> the sticker isn't played as an animation, or isn't sent.</li>
</ul>
<p>The fixes are in <a href="{BASE}fix-frozen-animated-stickers/">why animated stickers arrive frozen</a>.</p>
<h2>Stickers made in WhatsApp's own maker often break them</h2>
<p>WhatsApp's built-in sticker maker doesn't hold its own stickers to the rules it applies to other apps: many made in WhatsApp are 220 × 220 pixels, and some are over 900 KB. WhatsApp plays those when it sends them itself, which is why the same sticker works from WhatsApp's tray and freezes when another app sends it. Sticker Search fits each sticker to the rules before sending; on one 560-sticker library, 407 needed nothing and 153 were fitted, with none failing.</p>
<h2>How to make a sticker that fits</h2>
<ol class="steps">
<li>Start from a square canvas of 512 × 512 pixels with a transparent background.</li>
<li>Export as WebP. For a still sticker, lower the quality until the file is under 100 KB.</li>
<li>For an animated sticker, keep the loop under 10 seconds and every frame at 8 ms or longer, and stay under 500 KB by lowering quality before dropping frames.</li>
<li>To add a sound, use WhatsApp's own sticker maker; see <a href="{BASE}sound-stickers/">how to make WhatsApp sound stickers</a>.</li>
</ol>
<figure>{screen("settings", "Sticker Search setting that fits stickers to WhatsApp's 512 × 512 and 500 KB rules")}<figcaption>Sticker Search fits stickers to these rules before it sends them.</figcaption></figure>
<h2>Questions</h2>
{faq_html(SIZE_FAQ)}
<h2>Sources</h2>
<ul>
<li>WhatsApp, <a href="https://github.com/WhatsApp/stickers/blob/master/Android/README.md">sticker sample app for Android</a>: the official requirements for third-party sticker packs</li>
<li>WhatsApp 2.26.46 for Android, read on a Galaxy S25 while building Sticker Search: how stickers from keyboards and pastes are checked</li>
<li>Sound limits from WABetaInfo's reports on <a href="https://wabetainfo.com/whatsapp-is-rolling-out-new-sound-sticker-messages-on-android/">sound sticker messages</a>, November 2026</li>
</ul>""",
    screen("animated", "Animated WhatsApp stickers in Sticker Search, with play and sound marks"),
    ["whatsapp-sticker-maker/", "fix-frozen-animated-stickers/", "sound-stickers/", "whatsapp-sticker-packs-and-favourites/", "how-it-works/"],
    close_band("Send stickers that always fit", "Sticker Search fits every sticker to WhatsApp's rules before it goes out. Free, offline, open source.", ("catParty", "faceLaugh", "fire", "okBye")),
)
size_ld = [
    article_ld("whatsapp-sticker-size-requirements/", "WhatsApp sticker size and format requirements", "WhatsApp stickers must be 512 × 512 WebP, up to 100 KB still or 500 KB animated, with frames of at least 8 ms, loops of up to 10 s, a 96 × 96 tray icon and 3 to 30 stickers per pack.", "x", "TechArticle", APP_REF, published=UPDATED),
    crumbs_ld([("", "Home"), ("whatsapp-sticker-size-requirements/", "Sticker size and format")]),
]

# ------------------------------------------------------------------------------------------
# Download
# ------------------------------------------------------------------------------------------

download_body = article(
    "download/", "Download",
    "Download Sticker Search for Android",
    f"""<div class="answer"><strong>The short answer</strong><a href="{play("answer")}">Install Sticker Search from Google Play</a>. It is free{since("0.6", ", with optional ads,", ", has no ads")} and needs Android 10 or newer. If you can't use the Play Store, {"the same version" if APK_VERSION == VERSION else f"version {APK_VERSION}"} is here as an APK.</div>
<div class="actions" style="margin-bottom:var(--space-xl)"><a class="btn btn--primary" href="{play("download")}">{ICON["play"]} Get it on Google Play</a><a class="btn" href="{APK64}">{ICON["download"]} APK {APK_VERSION} (arm64)</a></div>""",
    f"""<h2>Google Play or the APK?</h2>
<div class="table-wrap"><table>
<tr><th></th><th><a href="{play("table")}">Google Play</a></th><th>APK from GitHub</th></tr>
<tr><td>Updates</td><td>By themselves</td><td>You download each new version</td></tr>
<tr><td>Installing</td><td>One tap</td><td>Android asks you to allow installs from your browser first</td></tr>
<tr><td>What you get</td><td>Version {VERSION}, for your phone's processor</td><td>Version {APK_VERSION}, and you pick the file</td></tr>
</table></div>
<p>Pick one and stay with it. Google Play signs the app with its own key, so Android won't install one copy over the other: to switch you have to uninstall first, and that clears your tags, the names you gave to faces and your sound stickers.</p>
<h2>First steps</h2>
<ol class="steps">
<li>Open Sticker Search and tap <strong>Choose sticker folder</strong>. The picker opens on WhatsApp's sticker folder: tap <strong>Use this folder</strong>, then <strong>Allow</strong>.</li>
<li>Your stickers are read on the phone, and you can search while they come in.</li>
<li>In a WhatsApp chat, type a word, select it and choose <strong>Find sticker</strong>. More in <a href="{BASE}search-whatsapp-stickers/">how to search WhatsApp stickers</a>.</li>
</ol>
<h2 id="apk">Install the APK</h2>
<div class="table-wrap"><table>
<tr><th>File</th><th>For</th></tr>
<tr><td><a href="{APK64}"><code>StickerSearch-{APK_VERSION}-arm64.apk</code></a></td><td>Almost every phone from the last few years</td></tr>
<tr><td><a href="{APK32}"><code>StickerSearch-{APK_VERSION}-arm32.apk</code></a></td><td>Older 32-bit phones</td></tr>
</table></div>
<ol class="steps">
<li>Download the APK on your phone and open it from your notifications or the Downloads app.</li>
<li>Android asks to allow installs from the app you opened it with (your browser or Files). Allow it, go back and tap <strong>Install</strong>.</li>
</ol>
<p>Older versions and the release notes are on the <a href="{REPO}/releases">GitHub releases page</a>; what changed is on <a href="{BASE}changelog/">What's new</a>.</p>
<h2>What it needs</h2>
<ul>
<li>Android 10 or newer.</li>
<li>WhatsApp or WhatsApp Business.</li>
<li>About 150 MB: the AI models that read your stickers are inside the app, which is what lets everything run offline.</li>
</ul>
<p>There is no iPhone version. You can still use the <a href="{BASE}stickers/">free stickers</a> on this site on any phone.</p>
<h2>Build it yourself</h2>
<p>The whole app is open source. The <a href="{REPO}#build-from-source">build instructions</a> are in the README.</p>""",
    screen("search-in-chat", "Sticker Search open over a WhatsApp chat"),
    ["search-whatsapp-stickers/", "sound-stickers/", "stickers/", "how-it-works/", "faq/"],
)
download_ld = [
    {**app_ld, "@id": LIVE + "download/#app"},
    crumbs_ld([("", "Home"), ("download/", "Download")]),
]

# ------------------------------------------------------------------------------------------
# How it works
# ------------------------------------------------------------------------------------------

how_body = article(
    "how-it-works/", "How it works",
    "How Sticker Search works",
    f"""<div class="answer"><strong>The short answer</strong>The app reads the folders where WhatsApp keeps your stickers. For each sticker it reads the text with ML Kit, works out what the picture shows with MobileCLIP-S0, and finds faces with ML Kit and SFace. The results go into a SQLite database on the phone. Searching reads that database; sending hands WhatsApp a file fitted to its rules. No step uses the network.</div>
<p>This is the plain-language version of the project's <a href="{REPO}/blob/main/docs/HOW-IT-WORKS.md">technical tour</a>.</p>""",
    f"""<h2>The pieces</h2>
<div class="table-wrap"><table>
<tr><th>Step</th><th>What does it</th><th>Result</th></tr>
<tr><td>Read the text</td><td>ML Kit text recognition, Latin then Devanagari</td><td>Words in English and Hindi, plus a chat spelling of the Hindi</td></tr>
<tr><td>See the picture</td><td>MobileCLIP-S0 (on-device)</td><td>A 512-number picture vector, and a group</td></tr>
<tr><td>Find faces</td><td>ML Kit face detection, then SFace</td><td>A 128-number identity vector per face</td></tr>
<tr><td>Read the metadata</td><td>The sticker's EXIF block</td><td>Sound mark, the maker's description, pack name</td></tr>
<tr><td>Store it</td><td>SQLite, in the app's private storage</td><td>An index searched as you type</td></tr>
<tr><td>Send it</td><td>Fitting, then the sticker keyboard or copying</td><td>A sticker WhatsApp plays</td></tr>
</table></div>
<h2>Building the index, gently</h2>
<ul>
<li>New stickers are read once; stickers that have gone are dropped.</li>
<li>Animated stickers are sampled at the start, middle and end, because captions often arrive late.</li>
<li>The heavy work runs only while the phone is charging and idle, rests between stickers, pauses at the first sign of heat, and stops on low battery or in battery saver.</li>
</ul>
<h2>Ranking</h2>
<p>Every word you type has to match. Tags score highest, then whole words in the sticker's text, then the start of a word, then anywhere in a word, then a near-miss spelling. Stickers you send often get a small boost. Picture matches come after word matches, because a word match is exact and a picture match is a best guess.</p>
<h2>Getting a sticker into the chat</h2>
<p>A WebP sticker is offered to WhatsApp as a sticker type, not a photo. Only a keyboard may put a picture into another app's message box, and only an accessibility service may switch keyboards for you, which is why one-tap sending uses both. Without them, the sticker is copied. See <a href="{BASE}send-stickers-with-any-keyboard/">sending with any keyboard</a>.</p>
<h2>Fitting to WhatsApp's rules</h2>
<p>Nothing if a sticker fits; re-timing or padding if that is enough; otherwise every frame is redrawn at 512 × 512 and quality is stepped down, then frames dropped, until it is under 500 KB. The fitted copy is cached. See <a href="{BASE}fix-frozen-animated-stickers/">frozen animated stickers</a>.</p>
<h2>Sound stickers</h2>
<p>WhatsApp marks a sound sticker with a <code>sound-sha256</code> entry in its EXIF data and keeps the sound itself in private storage. The app reads that mark, never changes those files, and makes new sound stickers with Android's own media codecs: AAC sound, a 512 × 512 WebP picture, and an H.264 video for animated ones. See <a href="{BASE}sound-stickers/">sound stickers</a>.</p>
<h2>Privacy by construction</h2>
<p>{since("0.6", "The internet permission is there for one thing, the ads, and " + since("0.10", "with ads switched off Google's ad library isn't started.", "Google's ad library isn't started until you have said yes to them.") + " The part of ML Kit that reports usage is taken out of the app.", "The manifest removes Android's internet permission, which the ML Kit libraries would otherwise add, so the app cannot reach the network even by accident.")} See the <a href="{BASE}privacy/">privacy policy</a>.</p>""",
    screen("privacy", "Privacy settings: everything stays on the phone"),
    ["search-stickers-by-text/", "find-stickers-by-picture/", "fix-frozen-animated-stickers/", "privacy/"],
)
how_ld = [
    article_ld("how-it-works/", "How Sticker Search works", "On-device OCR, MobileCLIP picture search, face grouping, ranking and WhatsApp's sticker rules, explained.", "assets/app/privacy.webp", about=APP_REF),
    crumbs_ld([("", "Home"), ("how-it-works/", "How it works")]),
]

# ------------------------------------------------------------------------------------------
# FAQ: everything, grouped
# ------------------------------------------------------------------------------------------

ALL_FAQ = [
    ("Searching", HOME_FAQ[:3] + [
        ("Can I search WhatsApp stickers by the text on them?", "Yes. Sticker Search reads the words on every sticker with on-device text recognition, in English and Hindi, and also matches Hindi typed in Latin letters."),
        *since("0.9", [("Which languages does Sticker Search speak?", "Sixteen: English, Hindi, Hinglish, Bengali, Marathi, Tamil, Urdu, Arabic, Indonesian, Spanish, Portuguese, Turkish, French, German, Italian and Russian. Search understands everyday words in all of them, so gato llorando finds the crying cat. On the stickers themselves it reads Latin letters and Devanagari, not Arabic, Bengali, Tamil or Russian lettering.")], []),
        ("Can I find a sticker with no words on it?", "Yes. Describe what it shows, like crying cat or thumbs up. An on-device picture model compares your words with every sticker."),
        ("Can I search by who is in a sticker?", "Yes. Stickers made from photos of people are grouped by face. Tap a face, or type a name you gave it."),
        ("Does it find WhatsApp sticker packs and favourites?", "Add WhatsApp's packs folder and its backup folder in Settings; pack stickers get their own group, and stickers WhatsApp has saved get a Saved group."),
    ]),
    ("WhatsApp stickers", [
        ("Can you search for a sticker in a WhatsApp chat or group?", f'Not directly: WhatsApp\'s chat search reads messages only, and Media, links and docs leaves stickers out. <a href="{BASE}find-stickers-in-whatsapp-chat/">Four ways to find it anyway</a>.'),
        ("Why did my saved WhatsApp stickers disappear?", f'Usually the chat they came in was deleted, or the phone was changed without a backup. <a href="{BASE}whatsapp-saved-stickers-disappeared/">Every cause, and what brings them back</a>.'),
        ("Is there an app to organise WhatsApp stickers?", f'On Android, Sticker Search groups them by subject and by face, and takes your own tags. <a href="{BASE}organise-whatsapp-stickers/">How to organise stickers</a>.'),
        FAV_FAQ[0], FAV_FAQ[3], PACKS_FAQ[0], PACKS_FAQ[1], SIZE_FAQ[0], SIZE_FAQ[1],
    ]),
    ("Sound stickers", [
        HOME_FAQ[3],
        SOUND_FAQ[1], SOUND_FAQ[2], SOUND_FAQ[3], SOUND_FAQ[9], SOUND_FAQ[10], SOUND_FAQ[4], SOUND_FAQ[6],
    ]),
    ("Sending", [
        HOME_FAQ[5],
        ("Why do my animated stickers arrive frozen?", FROZEN_FAQ[0][1] + " Sticker Search fits each sticker to WhatsApp's rules before sending."),
        ("Do I have to turn on the keyboard and accessibility service?", "No. Both are optional. Without them the sticker you pick is copied for you to paste; with them it goes straight into the chat."),
        ("The accessibility switch is greyed out. What do I do?", "Tap it once and OK the Restricted setting message, open the app's App info, tap the three dots, choose Allow restricted settings, then try again."),
    ]),
    ("Privacy and the app", [
        HOME_FAQ[4], HOME_FAQ[6],
        ("Why is the app about 150 MB?", "The AI models for reading text, recognising pictures and grouping faces are inside it, so everything works offline."),
        ("Which phones does it run on?", "Android 10 and newer, on arm64 or older arm32 phones. There is no iPhone version."),
        ("Is it on Google Play?", f'Yes. <a href="{play("faq")}">Sticker Search is on Google Play</a>, free{since("0.6", ", and its ads are optional", " and without ads")}. The same version is also on this site and GitHub as an APK.'),
    ]),
]
faq_body = f"""<article class="doc"><div class="wrap">
{crumbs_html([("", "Home"), ("faq/", "FAQ")])}
<h1>Questions and answers</h1>
<p class="byline">Updated <time datetime="{updated('faq/')}">{day_text(updated('faq/'))}</time>. Missing something? <a href="{REPO}/discussions">Ask on GitHub</a>.</p>
{"".join(f'<h2 style="font-size:var(--text-xl);margin:var(--space-2xl) 0 var(--space-md)">{g}</h2>{faq_html(qs)}' for g, qs in ALL_FAQ)}
<div class="prose" style="margin-top:var(--space-2xl)">
<h2 id="images">Using the pictures on this site</h2>
<p>The app screens and sticker art on this site are part of the Sticker Search project and are released with its code under the <a href="{REPO}/blob/main/LICENSE">MIT licence</a>. You may reuse them, for example in an article or video about the app, as long as the copyright and licence notice go with them. A link back to this site is appreciated.</p>
</div>
</div></article>
{close_band()}"""
faq_ld = [
    article_ld("faq/", "Sticker Search questions and answers", "Answers about searching WhatsApp stickers, making sound stickers, sending and privacy.", "assets/og-image.jpg", "WebPage", APP_REF),
    crumbs_ld([("", "Home"), ("faq/", "FAQ")]),
]

# ------------------------------------------------------------------------------------------
# Changelog, from CHANGELOG.md
# ------------------------------------------------------------------------------------------


def md_inline(s):
    s = esc(s)
    s = re.sub(r"\*\*(.+?)\*\*", r"<strong>\1</strong>", s)
    s = re.sub(r"`(.+?)`", r"<code>\1</code>", s)
    s = re.sub(r"\[(.+?)\]\((.+?)\)", r'<a href="\2">\1</a>', s)
    return s


def changelog_html():
    out, in_list, hidden = [], False, False
    for line in (ROOT / "CHANGELOG.md").read_text(encoding="utf-8").splitlines():
        if line.startswith("## "):
            # A version is in the file before it is on Google Play; the page waits for that.
            hidden = "(not released" in line or not since(line[3:].split()[0], True, False)
            if hidden:
                continue
            if in_list:
                out.append("</ul>")
                in_list = False
            out.append(f"<h2>{md_inline(line[3:])}</h2>")
        elif line.startswith("**") and line.endswith("**") and not hidden:
            if in_list:
                out.append("</ul>")
                in_list = False
            out.append(f"<h3>{md_inline(line.strip('*'))}</h3>")
        elif line.startswith("- ") and not hidden:
            if not in_list:
                out.append("<ul>")
                in_list = True
            out.append(f"<li>{md_inline(line[2:])}</li>")
    if in_list:
        out.append("</ul>")
    return "".join(out)


changelog_body = article(
    "changelog/", "What's new",
    "What's new in Sticker Search",
    f"""<div class="answer"><strong>Latest: version {VERSION}</strong>{since("0.9", "The app speaks 16 languages and understands searches in them, 150 funny animals with sound in 15 languages, a sample of every voice, editing for the sound stickers you made, and a round button that comes up at once.", since("0.8", "35 desi meme stickers with sound in three packs, and a download about 30 MB smaller. Ads stay optional. For people who said yes, two packs can be opened with a video ad, or open by themselves the next day; the app asks every time.", since("0.7", "A new look by day and by night, “i” buttons that show each feature in a short moving demo, and a guide you can watch. Ads stay optional; for people who said yes they now come now and then in the sticker list, and the app asks them again.", since("0.6", "The round button moves smoothly, and ads are optional: the app asks once, and if you say no there are none. Settings can now rate the app, star it on GitHub, share it or report a problem.", since("0.5", "Your stickers stay open so you can send as many as you like, any selection can become a WhatsApp pack, and sound stickers go into WhatsApp with one tap, 22 ready-made ones included.", "Sound stickers: make your own from a photo or sticker with your voice, a song or a video's sound, and find WhatsApp's sound stickers in search.")))))}</div>""",
    changelog_html(),
    screen("sounds-tab", "The Sounds tab in Sticker Search"),
    ["sound-stickers/", "download/", "features/", "how-it-works/"],
)
changelog_ld = [
    article_ld("changelog/", "What's new in Sticker Search", "Release notes for every version of Sticker Search.", "assets/app/sounds-tab.webp", "WebPage", APP_REF),
    crumbs_ld([("", "Home"), ("changelog/", "What's new")]),
]

# ------------------------------------------------------------------------------------------
# Privacy policy
# ------------------------------------------------------------------------------------------

privacy_body = article(
    "privacy/", "Privacy policy",
    "Privacy policy",
    f"""<p class="byline" style="margin-top:0">Effective <time datetime="{updated("privacy/")}">{day_text(updated("privacy/"))}</time>, for Sticker Search for Android, version 0.5 and later.</p>
<div class="answer"><strong>In short</strong>Your stickers, searches, tags and the names you give people never leave your phone. Up to version 0.5 the app has no ads and no internet permission at all. {since_any("0.10", "Since version 0.10 there are a few ads while you browse, which one switch in Settings turns off; versions 0.6 to 0.9 ask first. With ads off there are none and the app stays offline. With ads on, Google AdMob supplies them and receives", "From version 0.6 ads are optional: the app asks once. If you say no, there are none and the app stays offline. If you say yes, Google AdMob supplies them and receives")} the data described under <a href="#ads">Ads</a>.</div>""",
    f"""<h2>What the app reads, and why</h2>
<div class="table-wrap"><table>
<tr><th>What</th><th>Why</th><th>Where it stays</th></tr>
<tr><td>The sticker folders you choose</td><td>To read the text on your stickers, work out what they show and group them by face, so you can search them. Access is read-only, through Android's folder picker.</td><td>An index in the app's private storage on your phone</td></tr>
<tr><td>Photos, audio files and videos you pick</td><td>Only the ones you choose with Android's own pickers, to make a sound sticker.</td><td>The app's private storage</td></tr>
<tr><td>The microphone</td><td>Only while you record a sound for a sticker, and only if you allow it.</td><td>The app's private storage, once you save the recording</td></tr>
{since_any("0.10", "<tr><td>What is said in a sound you made</td><td>So that you can search for it. Your phone's own speech recognition writes it down, and only the kind that works on the phone itself is used. Android asks for the microphone permission for this; the microphone stays off.</td><td>The app's private storage</td></tr>", "")}<tr><td>Words you type for a sticker to say</td><td>Spoken by a text-to-speech voice that is installed on your phone. Voices that need the internet are not offered.</td><td>The app's private storage, once you save the sticker</td></tr>
<tr><td>Your tags, names you give to faces, searches and settings</td><td>To make search work the way you set it up.</td><td>The app's private storage</td></tr>
</table></div>
<p>Text recognition, picture search and face grouping use models built into the app and run on the phone. None of it is uploaded, and the developer runs no server: there is no account, no analytics and no crash reporting by Sticker Search.</p>
<h2 id="ads">Ads, from version 0.6</h2>
<p>{since_any("0.10", "Ads are optional. <strong>From version 0.10</strong> they are on when you install the app, and <strong>Settings &gt; Ads &gt; Show ads</strong> turns them off. There are none the first time you use it. If you chose <strong>No ads</strong> in an earlier version, they stay off. <strong>Versions 0.6 to 0.9</strong> show them only if you chose <strong>Show ads</strong>. While ads are off, Google's ad library is not started and nothing is sent to it, and everything in the app is open to you.", "Ads are optional. The app shows them only if you choose <strong>Show ads</strong>. Until then, and if you choose <strong>No ads</strong>, Google's ad library is not started and nothing is sent to it, and everything in the app is open to you.")}</p>
<p>With ads on, they appear in your sticker list and in the Sounds tab: one in the list in version 0.6, and one every couple of screens from version 0.7. From version 0.8 there can also be one under a sticker you open. There are none in search results, the sticker keyboard, the search sheet or your chats. They come from Google AdMob, which collects and uses, on Google's own terms:</p>
<ul>
<li>your phone's advertising ID and similar app identifiers;</li>
<li>your IP address, from which an approximate location can be estimated;</li>
<li>how you interact with the ads, such as seeing or tapping one;</li>
<li>technical information about your phone and the ad library, including crash and performance data.</li>
</ul>
<p><strong>Video ads, from version 0.8.</strong> With ads on, a few ready-made sticker packs start closed. The app asks whether you want to watch a video ad to open one, and plays it only if you say yes to that video; if you say no, the pack opens by itself the next day. In the same way you can choose to watch one for a day without ads. When it asks, the app fetches the video from AdMob, so that it can start as soon as you say yes. Google receives the same data for a video as for any other ad, and whether it was watched to the end.</p>
<p>All of this is used to choose, show and measure ads, and to prevent fraud, and may be shared with Google's advertising partners. Google explains this in <a href="https://policies.google.com/technologies/partner-sites">How Google uses information from sites or apps that use its services</a> and its <a href="https://policies.google.com/privacy">privacy policy</a>. Sticker Search never gives Google your stickers, the text or faces in them, your searches, tags, names or recordings.</p>
<p>In the European Economic Area, the UK and Switzerland, Google's consent form also asks before any ad is requested. You can come back to it under <strong>Settings &gt; Ads &gt; Ad privacy choices</strong>.</p>
<p>To stop, turn off <strong>Settings &gt; Ads &gt; Show ads</strong>. You can also reset or delete your advertising ID in Android's settings, under Privacy or Google.</p>
<h2 id="updates">New versions, from version 0.9</h2>
<p>To tell you when there is a newer version, the app asks the Google Play Store app that is already on your phone. The Play Store does the looking, under Google's own <a href="https://policies.google.com/privacy">privacy policy</a>: it uses technical information about your phone and which version of Sticker Search you have, to find out whether there is an update and how large it is. Google says this is encrypted, not passed on to others and deleted after a fixed time. Sticker Search itself makes no connection for this, and the developer receives nothing. A notification about a new version is only shown if you turn on <strong>Settings &gt; The app &gt; Tell me about new versions</strong>.</p>
<h2>Files the app writes to your phone</h2>
<p>Only when you tap <strong>Save to phone</strong> or <strong>Share</strong> on a sound sticker, the app saves its picture, sound or video in your phone's Pictures, Download or Movies folders (in a "Sticker Search" folder), or hands it to the app you choose to share with. It never changes or deletes the files in your sticker folders.</p>
<h2>Optional keyboard and accessibility service</h2>
<p>Sticker Search includes an optional keyboard and an optional accessibility service, the "Sticker Search button", used only for one-tap sending. The keyboard is never used for typing and records nothing. The accessibility service checks which app and which keyboard are on screen in order to put the sticker you picked into the chat and to show the round button above your keyboard; it does not read your messages or what you type, and collects and shares nothing. Both are off until you turn them on, and can be turned off at any time in Android's settings.</p>
<h2>This website</h2>
<p>This site is hosted on GitHub Pages and loads nothing from other sites: its fonts and pictures are served from the site itself. It sets no cookies and has no analytics; GitHub may log requests as its own policy describes.</p>
<h2>Children</h2>
<p>The app is not directed at children. The ads it may show are limited to those suitable for all ages.</p>
<h2>Deleting your data</h2>
<p>Everything the app keeps is in its own storage. Clearing the app's storage in Android's settings, or uninstalling it, deletes it all. Data that Google received for ads is held by Google; its privacy policy says how to see and delete it. Files you chose to save to your phone stay until you delete them.</p>
<h2>Changes and contact</h2>
<p>Any change to this policy will be published on this page and in the project's <a href="{REPO}">source code</a>. Questions: open an issue on <a href="{REPO}/issues">GitHub</a>.</p>""",
    screen("privacy", "Sticker Search privacy settings: everything stays on the phone"),
    ["how-it-works/", "send-stickers-with-any-keyboard/", "download/", "faq/"],
)
privacy_ld = [
    article_ld("privacy/", "Sticker Search privacy policy", since("0.6", "Your stickers, searches and tags never leave your phone. " + since_any("0.10", "What Google receives when ads are on, and how to turn them off.", "What Google receives if you say yes to ads, and how to change your mind."), "Sticker Search collects and shares no data. Everything runs on your phone, and the app has no internet permission, so nothing can leave it."), "assets/app/privacy.webp", "WebPage", APP_REF),
    crumbs_ld([("", "Home"), ("privacy/", "Privacy policy")]),
]

# ------------------------------------------------------------------------------------------
# Free stickers, and the online sticker maker. Words: sticker_pages.py. Stickers: free-stickers.json,
# drawn by store-listing/render-stickers.mjs and labelled by tag_stickers.py.
# ------------------------------------------------------------------------------------------

FREE = json.loads((ROOT / "store-listing" / "free-stickers.json").read_text(encoding="utf-8"))
MIT = f"{REPO}/blob/main/LICENSE"


def fill(t, lang="en"):
    """Puts this site's addresses into words from sticker_pages.py."""
    return t.replace("{BASE}", BASE).replace("{MAKER}", BASE + MAKER[lang]["path"])


def sticker_grid(items, lang, eager=0):
    """Stickers with a Send button (phones that can share a file) and a Save link (everywhere)."""
    w = SEND[lang]
    cells = "".join(
        f'<li><img src="{BASE}assets/stickers/{i["file"]}.webp" width="512" height="512" alt="{esc(i["alt"])}"'
        f'{"" if n < eager else " loading=" + chr(34) + "lazy" + chr(34)} decoding="async">'
        f'<div class="give"><button class="btn btn--send" type="button" hidden>{ICON["send"]}{w["send"]}</button>'
        f'<a class="btn" href="{BASE}assets/stickers/{i["file"]}.webp" download>{w["save"]}</a></div></li>'
        for n, i in enumerate(items))
    return f'<ul class="give-grid">{cells}</ul>'


def send_help(lang):
    w = SEND[lang]
    return f"""<h2 id="send">{w["how"]}</h2>
<h3>{w["android"]}</h3>
<ol class="steps">{"".join(f"<li>{x}</li>" for x in w["android_steps"])}</ol>
<h3>{w["iphone"]}</h3><p>{w["iphone_text"]}</p>
<h3>{w["web"]}</h3><p>{w["web_text"]}</p>
<h3>{w["keep"]}</h3><p>{w["keep_text"]}</p>"""


def give_script(lang):
    return f'<script src="{BASE}assets/give-stickers.js" data-failed="{esc(SEND[lang]["failed"])}" defer></script>'


def stickers_ld(path, name, desc, items, lang, trail):
    return [
        {"@context": "https://schema.org", "@type": "CollectionPage", "@id": LIVE + path + "#page", "url": LIVE + path, "name": name,
         "description": desc, "inLanguage": lang, "datePublished": iso(FIRST_PUBLISHED[path]), "dateModified": iso(updated(path)),
         "isPartOf": {"@id": SITE_NODE["@id"]}, "author": AUTHOR, "isAccessibleForFree": True, "license": MIT,
         "mainEntity": {"@type": "ItemList", "numberOfItems": len(items), "itemListElement": [
             {"@type": "ListItem", "position": n + 1, "item": {"@id": LIVE + f"assets/stickers/{i['file']}.webp"}} for n, i in enumerate(items)]}},
        crumbs_ld(trail),
    ]


def of(cat):
    return [i for i in FREE if i["cat"] == cat]


# How a caption reads as a name, where lower case alone would get it wrong.
SPELL = {"valentine": "Valentine", "san valentín": "San Valentín", "ramadhan": "Ramadhan", "ramadan": "Ramadan", "ramzan": "Ramzan", "ramazan": "Ramazan", "mubarak": "Mubarak", "kareem": "Kareem", "lebaran": "Lebaran", "thr": "THR", "otw": "OTW", "eid": "Eid", "idul fitri": "Idul Fitri"}


def as_name(lang, words):
    def low(w):
        if not w.isupper():
            return w
        return (w.replace("I", "ı").replace("İ", "i") if lang == "tr" else w).lower()
    t = " ".join(low(w) for w in words)
    for k, v in SPELL.items():
        t = re.sub(rf"(?i)\b{k}(?=\b|lar\b)", v, t)
    first = next((n for n, ch in enumerate(t) if ch.isalnum()), 0)
    return t[:first] + ("İ" if lang == "tr" and t[first] == "i" else t[first].upper()) + t[first + 1:]


# Two stickers from each of the pages for the days ahead.
SHELF = [("love", ["bear", "heartsay", "loveletter"], "Love and Valentine's Day"), ("ramadan", ["lantern", "suhoor", "crescent"], "Ramadan"), ("eid", ["eid", "eidcat", "envelope"], "Eid Mubarak")]


def season_shelf(home=False):
    """The pages for the next weeks' occasions, each with a few of its stickers."""
    def pic(season, art):
        words = next(w for _, a, w in drawn(season, "en") if a == art)
        return (f'<li><a href="{BASE}{SEASONS[season]["en"]["path"]}"><img src="{BASE}assets/stickers/{season}-{art}-en.webp" width="512" height="512" '
                f'alt="{esc(as_name("en", words))} sticker: {SEASON_SHOWS["en"][art]}" loading="lazy" decoding="async"></a></li>')
    return ('<section class="give-sec give-sec--first" id="season"><h2>For the days ahead: Valentine\'s, Ramadan and Eid</h2><div class="actions">'
            + " ".join(f'<a class="btn" href="{BASE}{SEASONS[n]["en"]["path"]}">{t} stickers</a>' for n, _, t in SHELF) + "</div>"
            + f'<ul class="give-grid">{"".join(pic(n, a) for n, arts, _ in SHELF for a in arts[:3])}</ul></section>')


hub_faq = [(q, fill(a)) for q, a in HUB["faq"]]
HUB_ITEMS = [i for i in FREE if "en" in i.get("langs", ["en"])]
hub_body = f"""<article class="doc"><div class="wrap">
{crumbs_html([("", "Home"), ("stickers/", "Free stickers")])}
<h1>Free WhatsApp stickers</h1>
<div class="prose"><p>{len(FREE) + sum(len(drawn(n, l)) for n, d in SEASONS.items() for l in d)} original stickers drawn for this site, and photo ones on the pages for <a href="{BASE}stickers/funny/">funny</a>, <a href="{BASE}stickers/desi-memes/">desi meme</a> and <a href="{BASE}stickers/good-morning/">good morning</a> stickers. On Android, tap <strong>Send</strong> and choose WhatsApp: they arrive as real stickers, with no app and no watermark. <a href="#send">Help for iPhone and computers</a></p></div>
<nav class="jump" aria-label="Kinds of stickers">{"".join(f'<a class="chip" href="#{c}">{t}</a>' for c, t in HUB["chips"])}</nav>
{season_shelf()}
{"".join(f'<section class="give-sec" id="{c}"><h2>{h}</h2><p>{fill(line)}</p>{sticker_grid([i for i in of(c) if "en" in i.get("langs", ["en"])], "en")}</section>' for n, (c, h, line) in enumerate(HUB["sections"]))}
<div class="prose">
{send_help("en")}
<h2 id="faq">Questions</h2>
{faq_html(hub_faq)}
{related(["whatsapp-sticker-maker/", "sound-stickers/", "search-whatsapp-stickers/", "find-favourite-stickers-whatsapp/"])}
</div>
</div></article>
{close_band("Never lose a sticker again", "Sticker Search finds any sticker you were ever sent, by the words on it or what it shows. Free, for Android.")}
{give_script("en")}"""
hub_ld = stickers_ld("stickers/", "Free WhatsApp stickers", "Original stickers for WhatsApp, free to send and download.", HUB_ITEMS, "en",
                     [("", "Home"), ("stickers/", "Free stickers")])


def new_year_page(lang, g):
    path, c = g["path"], CHROME[lang]
    items = of("new-year")
    mine = sorted([i for i in items if lang in i["langs"]], key=lambda i: i["langs"][0] != lang)
    # Below the page's own language: English ones for the others, and the rest for English.
    rest = [i for i in items if i not in mine and (lang == "en" or "en" in i["langs"])]
    trail = [("", c["home"])] + ([("stickers/", "Free stickers")] if lang == "en" else []) + [(path, g["crumb"])]
    here = [(p, n) for p, n in LOCAL_PAGES.get(lang, []) if p != path]
    more = (related(["stickers/", "whatsapp-sticker-maker/", "sound-stickers/", "find-favourite-stickers-whatsapp/"]) if lang == "en"
            else related([p for p, _ in here], lang, [(p, n, "") for p, n in here]))
    body = f"""<article class="doc"><div class="wrap">
{crumbs_html(trail)}
<h1>{g["h1"]}</h1>
<div class="prose" style="margin-top:var(--space-lg)"><div class="answer">{g["lead"]}</div></div>
<section class="give-sec give-sec--first"><h2>{g["main"]}</h2>{sticker_grid(mine, lang, 4)}{meme_grid(web_items(lang, YEAR[lang], "2027-", sound=False), lang)}</section>
{app_strip(lang)}
{lang_switch(path).replace('class="', 'class="after-grid ')}
<section class="give-sec"><h2>{g["more"]}</h2><p>{g["more_text"]}</p>{sticker_grid(rest, lang)}</section>
<div class="prose">
<h2>{g["tip"]}</h2><p>{g["tip_text"]}</p>
<h2>{g["own"]}</h2><p>{fill(g["own_text"], lang)}</p>
{send_help(lang)}
<h2 id="faq">{g["faq_h"]}</h2>
{faq_html([(q, fill(a, lang)) for q, a in g["faq"]])}
{more}
</div>
</div></article>
{close_band(lang=lang, stickers=("faceParty", "catParty", "fire", "star"))}
{give_script(lang)}"""
    return body, stickers_ld(path, g["h1"], g["desc"], mine + rest, lang, trail)


# ---- photo stickers: words in meme_pages.py and meme_words.py, pictures from web_memes.py ----
MEME_PACKS = {p: json.loads((ROOT / "app/src/main/assets/packs" / p / "pack.json").read_text(encoding="utf-8"))["stickers"] for p in ("desi-memes", "office-memes", "yaari-memes")}
MEME_MS = {s["file"]: s["ms"] for p in MEME_PACKS.values() for s in p}


def give_words(lang):
    return SEND.get(lang) or {**SEND["en"], **SEND_AR}


# The app in two lines, offered after the first stickers of a page: the reader has just seen what it is about.
APP_STRIP = {
    "en": ("Can't find that one sticker?", "Type what it says or shows, or tap a face. Sticker Search finds it among all the stickers you've ever been sent, on your phone, with nothing uploaded. Free for Android."),
    "hi": ("वह एक स्टिकर नहीं मिल रहा?", "उस पर क्या लिखा है या क्या दिखता है, लिखिए, या चेहरे पर टैप कीजिए। Sticker Search आपके सारे स्टिकरों में से ढूँढ देता है, फ़ोन पर ही, कुछ अपलोड नहीं होता। Android के लिए मुफ़्त।"),
    "es": ("¿No encuentras ese sticker?", "Escribe lo que dice o lo que se ve, o toca una cara. Sticker Search lo encuentra entre todos los que te han enviado, en tu teléfono y sin subir nada. Gratis para Android, en español."),
    "pt": ("Não acha aquela figurinha?", "Escreva o que ela diz ou mostra, ou toque em um rosto. O Sticker Search encontra entre todas as que já mandaram para você, no seu celular e sem enviar nada. Grátis para Android, em português."),
    "id": ("Stiker yang itu tidak ketemu?", "Ketik tulisannya atau gambarnya, atau ketuk wajahnya. Sticker Search menemukannya di antara semua stiker yang pernah kamu terima, langsung di ponsel, tanpa diunggah. Gratis untuk Android, berbahasa Indonesia."),
    "ar": ("لا تجد ذلك الملصق؟", "اكتب ما يظهر فيه أو اضغط على وجه، ويجده Sticker Search بين كل الملصقات التي وصلتك، على هاتفك ودون رفع أي شيء. مجاني لأندرويد، وبالعربية."),
    **more_l.STRIP,
}


# The search in each language that the strip shows; the app's own demo uses the same words, and they work.
STRIP_SEARCH = {"en": "crying cat", "es": "gato llorando", "pt": "gato chorando", "id": "kucing nangis", "hi": "रोती बिल्ली", "ar": "قطة تبكي",
                "tr": "kedi ağlıyor", "ur": "روتی بلی", "fr": "chat pleure", "de": "Katze weinen", "it": "gatto piange"}


def app_strip(lang):
    title, line = APP_STRIP[lang]
    demo = (f'<div class="strip-find" aria-hidden="true"><span class="strip-q">{ICON["search"]}<b>{STRIP_SEARCH[lang]}</b></span>'
            f'<span class="strip-hits">{"".join(stk(i, "", 72) for i in ("catCry", "catSob", "catCryGrey", "catWhy"))}</span></div>')
    return (f'<aside class="app-strip"><div><strong>{title}</strong><p>{line}</p>{demo}</div>'
            f'<a class="btn btn--primary" href="{play("strip")}">{ICON["play"]} {CHROME[lang]["play"]}</a></aside>')


def meme_grid(items, lang, eager=0):
    """items: (picture file, its name, what it shows, sound file or None). Tap to hear, Send, or save either file."""
    w, g = give_words(lang), SOUNDS[lang]
    cells = ""
    for n, (f, name, alt, sound) in enumerate(items):
        img = (f'<img src="{BASE}assets/stickers/{f}.webp" width="512" height="512" alt="{esc(alt)}"'
               f'{"" if n < eager else " loading=" + chr(34) + "lazy" + chr(34)} decoding="async">')
        cells += ("<li>" + (f'<button class="hear" type="button" data-sound="{BASE}assets/sounds/{sound}.mp3" aria-label="{esc(g["hear"])}: {esc(name)}">{img}<span class="spk">{ICON["volume"]}</span></button>' if sound else img)
                  + f'<strong class="hear-name">{esc(name)}</strong><div class="give{" give--three" if sound else ""}"><button class="btn btn--send" type="button" hidden>{ICON["send"]}{w["send"]}</button>'
                  f'<a class="btn" href="{BASE}assets/stickers/{f}.webp" download>{g["picture"] if sound else w["save"]}</a>'
                  + (f'<a class="btn" href="{BASE}assets/sounds/{sound}.mp3" download>{g["sound"]}</a>' if sound else "") + "</div></li>")
    return f'<ul class="give-grid give-grid--memes">{cells}</ul>'


def web_items(lang, words, kind="", sound=True):
    word = {"en": "sticker", "hi": "स्टिकर", "es": "sticker", "pt": "figurinha", "id": "stiker", "ar": "ملصق"}[lang]
    return [(f"{lang}-{kind}{k}", said(lang, v), f"{said(lang, v)} ({word}: {SHOWS[lang][k]})", k if sound else None) for k, v in words.items()]


def meme_script(lang):
    return SOUND_SCRIPT + f'<script src="{BASE}assets/give-stickers.js" data-failed="{esc(give_words(lang)["failed"])}" defer></script>'


def memes_ld(g, lang, items, trail):
    path = g["path"]
    return [
        {"@context": "https://schema.org", "@type": "CollectionPage", "@id": LIVE + path + "#page", "url": LIVE + path, "name": g["h1"],
         "description": g["desc"], "inLanguage": lang, "datePublished": iso(FIRST_PUBLISHED[path]), "dateModified": iso(updated(path)),
         "isPartOf": {"@id": SITE_NODE["@id"]}, "author": AUTHOR, "isAccessibleForFree": True,
         "mainEntity": {"@type": "ItemList", "numberOfItems": len(items), "itemListElement": [
             {"@type": "ListItem", "position": n + 1, "item": {"@type": "ImageObject", "name": name, "description": alt, "contentUrl": LIVE + f"assets/stickers/{f}.webp",
              "encodingFormat": "image/webp", "width": 512, "height": 512, "creditText": SITE_NAME, "creator": AUTHOR, "copyrightNotice": SITE_NAME,
              "license": LIVE + "stickers/#faq", "acquireLicensePage": LIVE + "stickers/#faq",
              **({"audio": {"@type": "AudioObject", "contentUrl": LIVE + f"assets/sounds/{snd}.mp3", "encodingFormat": "audio/mpeg", "duration": f"PT{MEME_MS[snd] / 1000:.1f}S"}} if snd else {})}}
             for n, (f, name, alt, snd) in enumerate(items)]}},
        crumbs_ld(trail),
    ]


def photo_page(lang, g, sections, stickers, extra=""):
    """A page of photo stickers. sections: (id, heading, line under it, items)."""
    path, c = g["path"], CHROME[lang]
    guide = BASE + TRANSLATIONS[0].get(lang, SOUNDS[lang]["path"])
    near = {"{" + n.upper() + "}": BASE + d[lang]["path"] for n, d in SEASONS.items() if lang in d}
    near["{MAKER}"] = BASE + MAKER.get(lang, MAKER["en"])["path"]

    def put(t):
        for k, v in {"{APP}": IN_APP.get(lang, ""), "{BASE}": BASE, "{GUIDE}": guide, **near}.items():
            t = t.replace(k, v)
        return t
    trail = [("", c["home"])] + ([("stickers/", "Free stickers")] if lang == "en" else []) + [(path, g["crumb"])]
    here = [(p, n) for p, n in LOCAL_PAGES.get(lang, []) if p != path]
    more = (related([p for p in ["stickers/love/", "stickers/ramadan/", "stickers/eid-mubarak/", "sound-stickers/download/", "stickers/funny/", "stickers/desi-memes/", "stickers/good-morning/", "whatsapp-sticker-maker/"] if p != path][:4]) if lang == "en"
            else related([p for p, _ in here][:4], lang, [(p, n, "") for p, n in here][:4]))
    grids = "".join(f'<section class="give-sec{" give-sec--first" if n == 0 else ""}" id="{i}"><h2>{h}</h2><p>{line}</p>{items if isinstance(items, str) else meme_grid(items, lang, 4 if n == 0 else 0)}</section>{app_strip(lang) if n == 0 else ""}'
                    for n, (i, h, line, items) in enumerate(sections))
    s = SOUNDS[lang]
    loud = any(not isinstance(x[3], str) and any(i[3] for i in x[3]) for x in sections)
    how = (f'<h2 id="add">{s["steps_h"]}</h2>\n<ol class="steps">{"".join(f"<li>{x}</li>" for x in s["steps"])}</ol>\n<div class="note"><p>{put(s["note"])}</p></div>' if loud else send_help(lang))
    body = f"""<article class="doc"><div class="wrap">
{crumbs_html(trail)}
<h1>{g["h1"]}</h1>
<div class="prose" style="margin-top:var(--space-lg)"><div class="answer">{put(g["lead"])}</div></div>
{grids}
{lang_switch(path).replace('class="', 'class="after-grid ')}
<div class="prose">
{put(extra)}
{how}
<h2 id="faq">{s["faq_h"]}</h2>
{faq_html([(q, put(a)) for q, a in g["faq"]])}
{more}
</div>
</div></article>
{close_band(lang=lang, stickers=stickers)}
{meme_script(lang)}"""
    return body, memes_ld(g, lang, [i for x in sections if not isinstance(x[3], str) for i in x[3]], trail)


def season_page(season, lang, g):
    show = SEASON_SHOWS[lang]
    item = lambda f, art, words: (f, as_name(lang, words), f"{as_name(lang, words)} ({show['_']}: {show[art]})", None)
    pictures = [item(f, art, words) for f, art, words in drawn(season, lang)]
    photos = [item(f"{lang}-{season}-{k}", k, v.split("/")) for k, v in PHOTO[season][lang].items()]
    return photo_page(lang, g, [("greetings", *g["drawn"], pictures), ("funny", *g["photo"], photos)],
                      {"ramadan": ("moon", "star", "catSleep", "heart"), "eid": ("star", "gift", "catHappy", "moon"), "love": ("heart", "catLove", "faceLove", "meeraWow")}[season],
                      f'<h2>{g["tip"][0]}</h2><p>{g["tip"][1]}</p>')


def find_page(lang, g):
    """How to find a sticker, in the languages of find_pages.py; the English one is search-whatsapp-stickers/."""
    put = lambda t: t.replace("{PLAY}", play("text")).replace("{BASE}", BASE)
    here = [(p, n) for p, n in LOCAL_PAGES[lang] if p != g["path"]][:4]
    alt = g["h1"]
    body = article(g["path"], g["crumb"], g["h1"], f'<div class="answer">{put(g["lead"])}</div>',
                   "".join(f"<h2>{h}</h2>\n{put(t)}\n" for h, t in g["parts"]) + f'<h2 id="faq">{SOUNDS[lang]["faq_h"]}</h2>\n{faq_html(g["faq"])}\n{lang_switch(g["path"])}',
                   screen("hindi" if lang == "hi" else "describe-it", alt), [p for p, _ in here], close_band(stickers=("catCry", "kyaBaat", "goodNight", "riyaOk"), lang=lang),
                   lang=lang, related_extra=[(p, n, "") for p, n in here])
    return body, [article_ld(g["path"], g["h1"], g["desc"], "assets/app/describe-it.webp", about=APP_REF, published=FIRST_PUBLISHED[g["path"]], lang=lang),
                  crumbs_ld([("", CHROME[lang]["home"]), (g["path"], g["crumb"])])]


def fun_page(lang, g):
    return photo_page(lang, g, [("funny", g["grid"], g["grid_p"], web_items(lang, FUNNY[lang]))], ("faceLaugh", "haha", "catWhy", "speaker"),
                      f'<h2>{g["own"]}</h2><p>{g["own_p"]}</p>')


def desi_page(lang, g):
    items = lambda p: [(s["file"], s["name"], s["about"], s["file"]) for s in MEME_PACKS[p]]
    head = {"en": "Add them all at once", "hi": "सब एक साथ जोड़िए"}[lang]
    return photo_page(lang, g, [(p, h, line, items(p)) for p, (h, line) in g["packs"].items()], ("kyaBaat", "haha", "chai", "speaker"),
                      f'<h2 id="app">{head}</h2><p>{{APP}}</p><h2>{g["own"]}</h2><p>{g["own_p"]}</p>')


def morning_page(lang, g):
    all_, (sun, moon) = web_items(lang, DAY[lang], "day-", sound=False), DRAWN[lang]
    drawn = lambda files: [(f, STICKER_ALT[f].replace(" sticker", ""), STICKER_ALT[f], None) for f in files]
    night = {f"{lang}-day-{k}" for k in NIGHT}
    return photo_page(lang, g, [("morning", g["day"], g["day_p"], [i for i in all_ if i[0] not in night] + drawn(sun)), ("night", g["night"], g["night_p"], [i for i in all_ if i[0] in night] + drawn(moon))],
                      ("moon", "chai", "catSleep", "star"), f'<h2>{g["tip"]}</h2><p>{g["tip_p"]}</p>')


def maker_tool(lang, g):
    u = g["ui"]
    js = {**g["js"], "file": "sticker"}
    colors = [("#FFFFFF", "White"), ("#FFD23F", "Yellow"), ("#FF5C9A", "Pink"), ("#7CCBFF", "Blue"), ("#2FBF71", "Green")]
    swatches = "".join(f'<label class="swatch" style="--c:{c}"><input type="radio" name="color" value="{c}"{" checked" if i == 1 else ""}><span class="skip">{n}</span></label>'
                       for i, (c, n) in enumerate(colors))
    seg = lambda name, opts: "".join(f'<label><input type="radio" name="{name}" value="{v}"{" checked" if i == 0 else ""}><span>{t}</span></label>' for i, (v, t) in enumerate(opts))
    return f"""<form class="maker" id="maker" data-words="{esc(json.dumps(js, ensure_ascii=False))}" data-sample="{BASE}assets/stk/catLove.webp">
<div class="maker-stage"><canvas id="stage" width="512" height="512" role="img" aria-label="{esc(g["name"])}"></canvas>
<label class="btn btn--primary maker-pick"><input id="photo" type="file" accept="image/*"><span data-change="{esc(u["change"])}">{u["pick"]}</span></label>
<p class="maker-hint">{u["hint"]}</p></div>
<div class="maker-set">
<fieldset><legend>{u["shape"]}</legend><div class="seg">{seg("shape", [("circle", u["circle"]), ("rounded", u["rounded"]), ("full", u["full"])])}</div></fieldset>
<label class="row">{u["zoom"]}<input id="zoom" type="range" min="1" max="4" step="0.01" value="1"></label>
<label class="row row--check"><input id="edge" type="checkbox" checked>{u["edge"]}</label>
<label class="field">{u["words"]}<input id="words" type="text" maxlength="28" autocomplete="off" placeholder="{esc(u["words_ph"])}"></label>
<div class="two"><fieldset><legend>{u["color"]}</legend><div class="swatches">{swatches}</div></fieldset>
<fieldset><legend>{u["place"]}</legend><div class="seg">{seg("place", [("bottom", u["bottom"]), ("top", u["top"])])}</div></fieldset></div>
<label class="field">{u["pack"]}<input id="pack" type="text" maxlength="40" autocomplete="off" value="Sticker Search"><small>{u["pack_note"]}</small></label>
<div class="maker-out"><button class="btn btn--primary" id="send" type="button" hidden disabled>{ICON["send"]} {u["send"]}</button><button class="btn" id="save" type="button" disabled>{ICON["download"]} {u["save"]}</button></div>
<p class="maker-status" id="made" role="status"></p>
</div>
</form>"""


def maker_page(lang, g):
    path, c = g["path"], CHROME[lang]
    trail = [("", c["home"]), (path, g["crumb"])]
    here = [(p, n) for p, n in LOCAL_PAGES.get(lang, []) if p != path]
    more = (related(["stickers/", "stickers/happy-new-year/", "sound-stickers/", "whatsapp-sticker-size-requirements/"]) if lang == "en"
            else related([p for p, _ in here], lang, [(p, n, "") for p, n in here]))
    parts = "".join(f"<h2>{h}</h2>" + (f'<ol class="steps">{"".join(f"<li>{x}</li>" for x in v)}</ol>' if kind == "steps" else f"<p>{fill(v, lang)}</p>")
                    for h, kind, v in g["sections"])
    body = f"""<article class="doc"><div class="wrap">
{crumbs_html(trail)}
<h1>{g["h1"]}</h1>
<div class="prose"><p>{g["lead"]}</p></div>
{maker_tool(lang, g)}
<div class="prose">
{parts}
<h2 id="faq">{g["faq_h"]}</h2>
{faq_html([(q, fill(a, lang)) for q, a in g["faq"]])}
{more}
{lang_switch(path)}
</div>
</div></article>
{close_band(lang=lang)}
<script src="{BASE}assets/sticker-maker.js" defer></script>"""
    ld = [
        {"@context": "https://schema.org", "@type": "WebApplication", "@id": LIVE + path + "#tool", "name": g["name"], "url": LIVE + path,
         "description": g["desc"], "applicationCategory": "MultimediaApplication", "operatingSystem": "Any", "browserRequirements": "Requires JavaScript",
         "isAccessibleForFree": True, "inLanguage": lang, "offers": {"@type": "Offer", "price": "0", "priceCurrency": "USD"}, "author": AUTHOR,
         "datePublished": iso(FIRST_PUBLISHED[path]), "dateModified": iso(updated(path)), "isPartOf": {"@id": SITE_NODE["@id"]}},
        crumbs_ld(trail),
    ]
    return body, ld


# ------------------------------------------------------------------------------------------
# Write everything
# ------------------------------------------------------------------------------------------

page("", "Sticker Search App for WhatsApp: Find by Text, Picture or Face",
     "Sticker finder for WhatsApp on Android: find any sticker you were sent by its text, what it shows or whose face is in it. On your phone, no cloud, free.",
     home_body, home_ld, card=("By text · picture · face · no cloud", "Find any WhatsApp sticker by typing", "search-in-chat", ["kyaBaat", "catCry", "riyaOk", "speaker"]))
page("features/", "Sticker Search Features: Find and Make WhatsApp Stickers",
     "Every Sticker Search feature: text, picture and face search, sound sticker maker, any-keyboard sending, animated sticker fixing, packs, favourites and privacy.",
     features_body, features_ld, current="features/", card=("Every feature, with a guide", "Search, send and make WhatsApp stickers", "words-on-it", ["happyBirthday", "catCry", "speaker", "dogCool"]))
page("search-whatsapp-stickers/", "How to Search Stickers in WhatsApp: by Word, Picture or Face",
     "Open the sticker tray, tap search and type a word: WhatsApp matches pack tags only. To find a sticker a friend sent, search its text, picture or face.",
     search_body, search_ld, og_type="article", card=("WhatsApp's own search, and what it misses", "How to search stickers in WhatsApp", "search-in-chat", ["happyBirthday", "goodNight", "catCry"]))
page("search-stickers-by-text/", "Search WhatsApp Stickers by the Text on Them (Offline OCR)",
     "Type the words on a sticker and find it. Text recognition on your phone reads English, Hindi and other Latin-letter stickers, and kya baat finds क्या बात.",
     text_body, text_ld, og_type="article", card=("English and Hindi lettering", "Search WhatsApp stickers by the words on them", "hindi", ["kyaBaat", "bahutBadhiya", "lol"]))
page("find-stickers-by-picture/", "Search WhatsApp Stickers by Picture: Describe What It Shows",
     "Search WhatsApp stickers with no words on them by describing the picture. On-device AI (MobileCLIP) matches crying cat or thumbs up, no tagging.",
     picture_body, picture_ld, og_type="article", card=("On-device AI, no tagging", "Find a WhatsApp sticker by describing it", "describe-it", ["catCry", "chai", "thumb"]))
page("find-stickers-by-face/", "Find Every WhatsApp Sticker a Friend Is In (Search by Face)",
     "Group your WhatsApp stickers by who is in them with on-device face recognition. Tap a face or type a name to see all their stickers.",
     face_body, face_ld, og_type="article", card=("On-device face grouping", "Find every sticker a friend is in", "faces", ["riyaOk", "riyaOmg", "riyaBday"]))
page("sound-stickers/", "Sound Stickers for WhatsApp: Make, Send or Download Free",
     "Make a WhatsApp sticker with your voice, a song or a video's sound, or download 42 ready-made ones free. Steps, limits, and a fix for no sound.",
     sound_body, sound_ld, current="sound-stickers/", og_type="article", card=("Your voice, a song or a video's sound", "How to make WhatsApp sound stickers", "maker", ["speaker", "micLoud", "aaah"]))
page(ES_PATH, "Cómo hacer stickers con audio en WhatsApp: sonido y voz",
     "WhatsApp ya deja a todos crear stickers con sonido. Cómo añadir tu voz, una canción o el audio de un video, el límite de tiempo y qué hacer si no ves el botón.",
     es_body, es_ld, og_type="article", lang="es", card=("Tu voz, una canción o el audio de un video", "Cómo hacer stickers con audio en WhatsApp", "maker", ["speaker", "micLoud", "aaah"]))
page(PT_PATH, "Como fazer figurinha com som no WhatsApp: áudio e voz",
     "Agora todo mundo pode criar figurinha com som no WhatsApp. Como pôr sua voz, uma música ou o som de um vídeo, o limite de tempo e o que fazer se o botão não aparece.",
     pt_body, pt_ld, og_type="article", lang="pt", card=("Sua voz, uma música ou o som de um vídeo", "Como fazer figurinha com som no WhatsApp", "maker", ["speaker", "micLoud", "aaah"]))
for _lang, _g in LOCAL_GUIDES.items():
    _body, _ld = local_guide(_lang, _g)
    page(_g["path"], _g["title"], _g["desc"], _body, _ld, og_type="article", lang=_lang, card=(*_g["card"], "maker", ["speaker", "micLoud", "aaah"]))
page("send-stickers-with-any-keyboard/", "Use WhatsApp Stickers From Any Keyboard (Gboard, Samsung)",
     "Gboard and Samsung Keyboard don't list your WhatsApp stickers. Select a word in a chat and choose Find sticker to use them with any keyboard.",
     keyboard_body, keyboard_ld, og_type="article", card=("Gboard · Samsung Keyboard · SwiftKey", "Your WhatsApp stickers, from any keyboard", "keyboard", ["okBye", "thumb", "heart"]))
if pack_body:
    page("make-whatsapp-sticker-pack/", "How to Make Your Own WhatsApp Sticker Pack (Free, Android)",
         "Turn stickers you already have into your own WhatsApp sticker pack: pick them, name it, tap Add. Moving ones work too. 3 to 30 stickers, free.",
         pack_body, pack_ld, og_type="article", card=("Pick, name, add · 3 to 30 stickers", "Make your own WhatsApp sticker pack", "groups", ["gift", "catParty", "riyaOk"]))
page("fix-frozen-animated-stickers/", "Why WhatsApp Animated Stickers Arrive Frozen (and the Fix)",
     "Animated stickers from other apps arrive as a still picture, or WhatsApp won't send them. The 512×512, 500 KB, 8 ms and 10 s rules, and the fix.",
     frozen_body, frozen_ld, og_type="article", card=("512 × 512 · 500 KB · 8 ms · 10 s", "Why WhatsApp animated stickers arrive frozen", "animated", ["catParty", "faceLaugh", "fire"]))
page("whatsapp-sticker-packs-and-favourites/", "WhatsApp Stickers Folder on Android: Path & Backup Excluded",
     "Where WhatsApp stickers are stored: Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Stickers. How to open it, and what Backup Excluded Stickers is.",
     packs_body, packs_ld, og_type="article", card=("Android/media/com.whatsapp/WhatsApp", "Where WhatsApp stores stickers on Android", "settings", ["gift", "heart", "star"]))
page("find-favourite-stickers-whatsapp/", "Where Are My Favourite (Saved) Stickers in WhatsApp? 2 Taps",
     "Open the sticker tray in any chat and tap the star: your favourite, saved stickers are there. How to add and remove them, and what to do if they vanish.",
     fav_body, fav_ld, og_type="article", card=("The star tab, and keeping them for good", "How to find favourite stickers in WhatsApp", "search-in-chat", ["heart", "catLove", "faceLove"]))
page("whatsapp-sticker-size-requirements/", "WhatsApp Sticker Size & Format: 512×512 WebP, 100 KB Rules",
     "WhatsApp stickers must be 512 × 512 WebP: up to 100 KB still or 500 KB animated, 8 ms frames, 10 s loops, a 96 × 96 tray icon, 3 to 30 per pack.",
     size_body, size_ld, og_type="article", card=("512 × 512 WebP · 100 KB · 500 KB", "WhatsApp sticker size and format rules", "animated", ["star", "catParty", "thumb"]))
page("organise-whatsapp-stickers/", "WhatsApp Sticker Organizer: Sort & Manage Stickers (Android)",
     "How to organise WhatsApp stickers: what WhatsApp can sort by itself, and a free organiser that groups them by subject and face, with tags. On your phone.",
     organise_body, organise_ld, og_type="article", card=("Groups, tags and shortcut words", "Organise WhatsApp stickers automatically", "groups", ["dogCool", "catHappy", "pizza"]))
page("download/", "Download Sticker Search for Android: Google Play or APK",
     "Get Sticker Search from Google Play, or as an APK: the free WhatsApp sticker finder and sound sticker maker for Android 10 and newer. " + since("0.6", "Works offline, ads optional.", "No ads, works offline."),
     download_body, download_ld, card=("Free on Google Play · Android 10+", "Download Sticker Search", "search-in-chat", ["gift", "kyaBaat", "speaker"]))
page("how-it-works/", "How Sticker Search Works: On-Device OCR, CLIP and Faces",
     "How Sticker Search reads, sees and groups WhatsApp stickers on the phone: ML Kit OCR, MobileCLIP, SFace, SQLite and WhatsApp's sticker rules.",
     how_body, how_ld, current="how-it-works/", og_type="article", card=("ML Kit · MobileCLIP · SFace · SQLite", "How Sticker Search works", "privacy", ["star", "lock", "catCry"]))
page("faq/", "FAQ: Searching WhatsApp Stickers and Making Sound Stickers",
     "Answers about searching WhatsApp stickers, favourites, sticker folders and sizes, making sound stickers, keyboards, privacy and installing the app.",
     faq_body, faq_ld, current="faq/", card=("Search, favourites, sound stickers, privacy", "Questions about WhatsApp stickers", "words-on-it", ["thumb", "catWhy", "speaker"]))
page("changelog/", "What's New in Sticker Search (Changelog)",
     "Release notes for every version of Sticker Search, the free WhatsApp sticker search and sound sticker maker for Android, newest first.",
     changelog_body, changelog_ld, card=(since("0.9", f"Version {VERSION}: in 16 languages", None) or since("0.8", f"Version {VERSION}: desi memes, 30 MB smaller", since("0.7", f"Version {VERSION}: a new look and a moving guide", since("0.6", f"Version {VERSION}: a smoother button, optional ads", since("0.5", f"Version {VERSION}: send as many as you like", f"Version {VERSION}: sound stickers")))), "What's new in Sticker Search", "sounds-tab", ["fire", "speaker", "micLoud"]))
page("privacy/", "Privacy Policy – Sticker Search",
     since("0.6", "Your stickers, searches and tags never leave your phone. " + since_any("0.10", "What Google receives when ads are on, and how to turn them off.", "What Google receives if you say yes to ads, and how to change your mind."), "Sticker Search collects and shares no data. Everything runs on your phone, and the app has no internet permission, so nothing can leave it."),
     privacy_body, privacy_ld, card=(since("0.6", "Stickers stay on the phone · no account", "No internet permission · no account"), "Sticker Search privacy policy", "privacy", ["lock", "ghost"]))

OLD, THIS = "find-old-whatsapp-stickers/", "find-this-sticker/"
old_faq = [
    ("Where are my old WhatsApp stickers saved on Android?", "In Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Stickers. Every sticker you sent or received is there until the chat it came in is deleted. The file names are codes, so a file manager shows them but can't search them."),
    ("How do I find a sticker someone sent me months ago?", "If you remember the chat, open it and look there. If you don't, Sticker Search for Android finds it by the words on it, by what it shows or by who is in it, whichever chat it came from."),
    ("Can I get back stickers from a deleted chat?", "Usually not, unless the sticker was in your favourites or a backup from before the chat was deleted is restored. The quickest way is to ask the person who sent it to send it again."),
    ("Do sticker recovery apps work?", "Be careful with them. An app on a phone that isn't rooted can't read files Android has deleted. What can bring stickers back is WhatsApp's own backup, or the sender."),
]
old_body = article(
    OLD, "Find old stickers", "How to find an old sticker on WhatsApp",
    f"""<div class="answer"><strong>The short answer</strong>Look behind the clock (recent) and the star (favourites) in the sticker tray first. If it isn't there, the file is most likely still on your phone: WhatsApp keeps every sticker you sent or received until its chat is deleted. On Android, <a href="{play("text")}">Sticker Search</a> searches all of them at once by the words on the sticker, what it shows or who is in it.</div>""",
    f"""<h2 id="tray">1. Recent and favourite stickers</h2>
<p>Open any chat, tap the emoji button in the message box and choose stickers. The clock holds the ones you used last, the star the ones you saved. Recent stickers drop off the end as you use new ones, which is why an old one is rarely there.</p>
<h2 id="chat">2. In the chat it came in</h2>
<p>If you remember who sent it, open that chat and search for something written around the same time: tap the three dots, then Search. WhatsApp can't search for the sticker itself, but the messages next to it get you to the right day.</p>
<h2 id="all">3. All of them at once</h2>
<p>When you remember the sticker but not the chat, search the stickers themselves. Sticker Search reads WhatsApp's sticker folder on your phone and finds one from what you remember:</p>
<div class="table-wrap"><table>
<tr><th>You remember</th><th>Type</th><th>Guide</th></tr>
<tr><td>What it says</td><td><code>good night</code>, <code>kya baat</code></td><td><a href="{BASE}search-stickers-by-text/">Search by text</a></td></tr>
<tr><td>What it shows</td><td><code>crying cat</code>, <code>chai</code></td><td><a href="{BASE}find-stickers-by-picture/">Search by picture</a></td></tr>
<tr><td>Who is in it</td><td>tap a face, or the name you gave it</td><td><a href="{BASE}find-stickers-by-face/">Search by face</a></td></tr>
</table></div>
<figure>{screen("describe-it", "Typing crying cat finds crying cat stickers from every chat")}<figcaption>Crying cat, from every chat at once.</figcaption></figure>
<p>More ways to search one chat or a group: <a href="{BASE}find-stickers-in-whatsapp-chat/">find stickers in a WhatsApp chat</a>.</p>
<h2 id="gone">If the sticker is really gone</h2>
<ul>
<li><strong>The chat was deleted.</strong> Its stickers go with it, except the ones in your favourites. Sticker Search can keep copies of the stickers WhatsApp has saved, so they outlive the chat.</li>
<li><strong>You changed phones.</strong> Stickers come back with a chat backup or a chat transfer. Packs from WhatsApp's own store are left out of backups and have to be added again: <a href="{BASE}whatsapp-sticker-packs-and-favourites/">what Backup Excluded Stickers means</a>.</li>
<li><strong>Someone else still has it.</strong> Ask them to send it again. It is the one method that always works.</li>
</ul>
<p>Lost more than one? <a href="{BASE}whatsapp-saved-stickers-disappeared/">Why saved stickers disappear</a> goes through every case.</p>
<h2 id="never">Never lose one again</h2>
<p>Tap a sticker in the chat and add it to favourites as soon as you like it. For the rest, being able to search beats having to remember.</p>
<h2 id="faq">Questions</h2>
{faq_html(old_faq)}""",
    screen("search-in-chat", "Searching every sticker from inside a WhatsApp chat"),
    ["search-whatsapp-stickers/", "find-favourite-stickers-whatsapp/", THIS, "whatsapp-sticker-packs-and-favourites/"],
)
this_faq = [
    ("How do I find out which pack a WhatsApp sticker is from?", "Tap the sticker in the chat. If it belongs to a pack, WhatsApp shows the pack's name and who made it. Stickers people make themselves show no pack."),
    ("Can I find a sticker from a screenshot?", "Crop the screenshot to the sticker and try it in Google Lens, which looks for the same picture on the web. If the sticker was ever sent to you, searching your own stickers by what it shows is quicker."),
    ("How do I save a sticker someone sent me?", "Tap it in the chat and add it to favourites. It stays behind the star in your sticker tray."),
    ("Is there an app that finds stickers by picture?", "For the stickers you were sent, yes: Sticker Search for Android understands descriptions such as crying cat, on the phone and for free."),
]
this_body = article(
    THIS, "Find this sticker", "Find this sticker: which pack it is from, and how to get it",
    f"""<div class="answer"><strong>The short answer</strong>Tap the sticker in the WhatsApp chat. If it comes from a pack, its name and maker appear, and you can look that pack up; if not, someone made it, and the way to keep it is to add it to favourites. To find a sticker you remember but can't see any more, search your own stickers with <a href="{play("text")}">Sticker Search</a>.</div>""",
    f"""<h2 id="chat">The sticker is in front of you</h2>
<ol class="steps"><li>Tap the sticker in the chat.</li><li>Read the line with the pack's name and its maker, if there is one.</li><li>Add the sticker to favourites, so you have it whatever happens to the pack.</li></ol>
<p>With the pack's name you can search WhatsApp's own sticker store (the plus sign in the sticker tray) or Google Play for the app that brings it. Many stickers show no name: they were made from a photo in WhatsApp's sticker maker, and there is no pack to find.</p>
<h2 id="remember">You remember it, but can't find it</h2>
<p>If it was ever sent to you, it is probably still on your phone. <a href="{BASE}search-whatsapp-stickers/">Sticker Search</a> looks through every sticker in every chat:</p>
<ul><li>by the words on it: <code>good night</code></li><li>by what it shows: <code>crying cat</code></li><li>by who is in it: tap the face</li></ul>
<figure>{screen("words-on-it", "Searching good night finds every sticker with those words on it")}<figcaption>Every sticker that says good night.</figcaption></figure>
<h2 id="elsewhere">You saw it somewhere else</h2>
<p>On a screenshot, in a group you left, on someone's phone: crop a picture of it and try Google Lens. It finds the picture if it is on a web page, which popular memes are and a friend's photo sticker isn't. You can also make your own from the picture with the <a href="{BASE}whatsapp-sticker-maker/">online sticker maker</a>, if it is yours to use.</p>
<h2 id="names">Do stickers have names?</h2>
<p>Packs do, single stickers mostly don't. A maker can attach emoji and a description, and that is what WhatsApp's own search looks at. Sticker Search reads that description too, next to the lettering and the picture, so one of them usually matches.</p>
<h2 id="faq">Questions</h2>
{faq_html(this_faq)}""",
    screen("describe-it", "Describing a sticker finds it among all the stickers on the phone"),
    ["search-whatsapp-stickers/", OLD, "find-stickers-by-picture/", "find-favourite-stickers-whatsapp/"],
)
for _p, _t, _d, _h, _b, _c in (
    (OLD, "How to Find Old Stickers on WhatsApp (Even Years Later)", "Recent shows only the last stickers you used. Where WhatsApp keeps the older ones on Android, and how to find any of them by its words, picture or face.",
     "How to find an old sticker on WhatsApp", old_body, ("Every chat at once · words, picture, face", "How to find an old sticker on WhatsApp", "describe-it", ["catCry", "goodNight", "riyaOk"])),
    (THIS, "Find This Sticker: Which Pack Is It From, and Where to Get It", "Tap a WhatsApp sticker to see its pack and maker. What to do when it has no name, when you only have a screenshot, or when you remember it but can't find it.",
     "Find this sticker: which pack it is from, and how to get it", this_body, ("Its pack, its maker, or your own copy", "Find this sticker", "words-on-it", ["kyaBaat", "catShock", "thumb"]))):
    page(_p, _t, _d, _b, [article_ld(_p, _h, _d, "assets/app/describe-it.webp", about=APP_REF, published="2027-01-01"), crumbs_ld([("", "Home"), (_p, _h.split(":")[0])])], og_type="article", card=_c)

COMPARE = "best-whatsapp-sticker-apps/"
compare_faq = [
    ("What is the best app to find a sticker I was sent on WhatsApp?", "On Android, Sticker Search: it reads the words on every sticker you have sent or received, understands a description such as crying cat, and groups stickers by who is in them. WhatsApp's own search only matches the tags on sticker packs."),
    ("Is there a WhatsApp sticker organiser or manager app?", "On Android, Sticker Search: it groups the stickers you already have by subject and by face, and takes your own tags. Most other sticker apps organise the packs you make in them, not the stickers friends sent you."),
    ("Which sticker app works offline?", "Sticker Search searches text, pictures and faces on the phone, without a cloud or an account. Apps that are a library of other people's packs need a connection for it."),
    ("What is the best way to make a WhatsApp sticker with sound?", "WhatsApp's own sticker maker, if you have one photo and a short sound: it needs no extra app. An app is worth it when you want to reuse a sticker you already have, trim a song, change a voice or keep the result. Sticker Search does that, free."),
    ("Do I need an app to use stickers on WhatsApp?", "No. WhatsApp has a sticker store, a sticker maker and favourites. Apps help with what it doesn't do: finding old stickers, big libraries and editing sounds."),
    ("Are sticker apps safe?", "Look at two things on the Play page: the permissions, and the Data safety section. An app that only adds packs needs no access to your photos or contacts. Sticker Search reads only the sticker folders you choose, and nothing in them leaves the phone."),
]
compare_body = article(
    COMPARE, "Sticker apps compared", "WhatsApp sticker apps for Android, by what you want to do",
    f"""<div class="answer"><strong>The short answer</strong>To <b>find</b> stickers you were sent: <a href="{play("text")}">Sticker Search</a>. To <b>browse</b> packs made by others: Sticker.ly. To <b>make</b> one from a photo: WhatsApp's own maker, or Sticker maker for more control. To make one <b>with sound</b>: WhatsApp's own maker for a quick one, Sticker Search to reuse, trim and edit.</div>
<p>We make Sticker Search, so read this with that in mind. Each app below does something well, and two of them are better than ours at what they are for. Downloads, ratings and ads are from each app's Google Play page on 1 January 2027.</p>""",
    f"""<h2 id="table">Side by side</h2>
<div class="table-wrap"><table>
<tr><th>App</th><th>Best for</th><th>Downloads</th><th>Rating</th><th>Ads</th></tr>
<tr><td><a href="{play("table")}">Sticker Search</a></td><td>Finding any sticker you were sent, by its words, picture or face; sound stickers</td><td>10+ (new: December 2026)</td><td>None yet</td><td>{since("0.10", "Optional: one switch turns them off", "Optional: the app asks, and no means none")}</td></tr>
<tr><td><a href="https://play.google.com/store/apps/details?id=com.snowcorp.stickerly.android" rel="nofollow">Sticker.ly</a></td><td>A huge library of packs other people made</td><td>100M+</td><td>4.3</td><td>Yes</td></tr>
<tr><td><a href="https://play.google.com/store/apps/details?id=com.marsvard.stickermakerforwhatsapp" rel="nofollow">Sticker maker</a></td><td>Cutting stickers out of photos, and packs of your own</td><td>100M+</td><td>4.7</td><td>Yes</td></tr>
<tr><td><a href="https://play.google.com/store/apps/details?id=com.stickify.stickermaker" rel="nofollow">Sticker Maker by Stickify</a></td><td>Making and downloading packs without ads</td><td>10M+</td><td>4.6</td><td>No, but in-app purchases</td></tr>
<tr><td><a href="https://play.google.com/store/apps/details?id=com.u7akwy.soundstickers" rel="nofollow">Sound Stickers</a></td><td>A library of ready-made stickers with sound</td><td>1K+</td><td>None yet</td><td>Yes</td></tr>
<tr><td>WhatsApp itself</td><td>A quick sticker from one photo, with a sound if you like; favourites</td><td>Built in</td><td></td><td>No</td></tr>
</table></div>
<h2 id="find">To find a sticker you already have</h2>
<p>This is the gap the others leave. WhatsApp's search matches the emoji and tags attached to packs, so a sticker a friend made from a photo can't be found that way. Sticker Search reads the lettering on each one, recognises what the picture shows, and groups stickers by face, all on the phone. {since("0.9", "It understands searches in 16 languages.", "")} How it compares with WhatsApp's own search, line by line, is in the <a href="{BASE}search-whatsapp-stickers/#compare">search guide</a>.</p>
<h2 id="browse">To browse new packs</h2>
<p>Start with WhatsApp's own store: in the sticker tray, tap the plus sign. For far more, Sticker.ly is the big library. Or send single stickers from a website without installing anything, such as our <a href="{BASE}stickers/">free stickers</a>.</p>
<h2 id="make">To make one from a photo</h2>
<p>WhatsApp cuts out the subject by itself: in the sticker tray choose Create sticker. An app helps when you want to cut by hand, add text in your own style or build a pack. In a browser, our <a href="{BASE}whatsapp-sticker-maker/">online sticker maker</a> does it without uploading the photo.</p>
<h2 id="sound">To make one with sound</h2>
<p>Since 9 December 2026 WhatsApp's maker can add a recording, an audio file or a video's own sound. Use an app to start from a sticker you already love, trim a long song, try voices or edit the result later. The <a href="{BASE}sound-stickers/">sound sticker guide</a> covers both ways, and there are <a href="{BASE}sound-stickers/download/">42 to download</a>.</p>
<h2 id="not">When Sticker Search is not the right one</h2>
<ul><li>You have an iPhone. It is for Android 10 and newer only.</li><li>You want thousands of ready-made packs. It comes with {since("0.9", "207 sound stickers", "57 sound stickers")}, not a library.</li><li>The stickers you look for are lettered in Arabic, Urdu, Bengali, Tamil or Russian. It can't read those letters yet; it finds such stickers by what they show.</li></ul>
<h2 id="faq">Questions</h2>
{faq_html(compare_faq)}""",
    screen("search-in-chat", "Sticker Search finding birthday stickers inside a WhatsApp chat"),
    ["search-whatsapp-stickers/", "sound-stickers/", "whatsapp-sticker-maker/", "stickers/"],
)
page(COMPARE, "Best WhatsApp Sticker Apps for Android in 2027, by Use",
     "Which sticker app to use on Android: to find stickers you were sent, browse packs, make them from photos or add sound. Facts from Google Play, limits included.",
     compare_body, [article_ld(COMPARE, "WhatsApp sticker apps for Android, by what you want to do", "Which WhatsApp sticker app to use for which job on Android, with downloads, ratings, ads and limits.", "assets/app/search-in-chat.webp", about=APP_REF, published="2027-01-01"),
                    crumbs_ld([("", "Home"), (COMPARE, "Sticker apps compared")])],
     og_type="article", card=("Find · browse · make · add sound", "Which WhatsApp sticker app to use", "search-in-chat", ["kyaBaat", "speaker", "thumb"]))

# ------------------------------------------------------------------------------------------
# Guides of 2 January 2027, for what people search and had no page here (Google's suggestions and
# Search Console that day): stickers in a chat's history, saved stickers that disappeared, and
# searching without a cloud. What WhatsApp can do was checked in its Help Center and on a Galaxy S25
# with WhatsApp 2.26.49.97.
# ------------------------------------------------------------------------------------------

IN_CHAT, GONE, OFFLINE = "find-stickers-in-whatsapp-chat/", "whatsapp-saved-stickers-disappeared/", "offline-sticker-search/"
THREE_WAYS = f"""<div class="table-wrap"><table>
<tr><th>You remember</th><th>Type or tap</th><th>How it works</th></tr>
<tr><td>What it says</td><td><code>good night</code>, <code>kya baat</code></td><td><a href="{BASE}search-stickers-by-text/">Search by text</a></td></tr>
<tr><td>What it shows</td><td><code>crying cat</code>, <code>chai</code></td><td><a href="{BASE}find-stickers-by-picture/">Search by picture</a></td></tr>
<tr><td>Who is in it</td><td>a face, or the name you gave it</td><td><a href="{BASE}find-stickers-by-face/">Search by face</a></td></tr>
</table></div>"""

in_chat_faq = [
    ("Can you search for a sticker in a WhatsApp chat?", "Not directly. The search inside a chat looks through the words in messages, and a sticker has none that WhatsApp can read. You can jump to the date it was sent, search for a message near it, or search all your stickers at once with Sticker Search on Android."),
    ("Where are stickers in Media, links and docs?", "They aren't there. That page has tabs for media, documents and links. WhatsApp keeps stickers in a folder of their own, WhatsApp Stickers, and in the sticker tray."),
    ("How do I find all the stickers in a WhatsApp group?", "WhatsApp has no list of a group's stickers. On Android the files from every chat and group are in one folder, and Sticker Search makes that folder searchable by words, picture or face. It can't tell which chat a sticker came from, because WhatsApp doesn't write that into the file."),
    ("How do I find a sticker someone sent me last year?", "If the chat still exists, so does the sticker. Open the chat, tap the three dots, then Search, then the calendar, and pick a date close to it. If you don't know when it was, search your stickers by what is on them instead."),
    ("Does this work on iPhone?", "Searching by date and by a message nearby does. Sticker Search is for Android 10 and newer only: an iPhone doesn't let other apps read WhatsApp's stickers."),
]
in_chat_body = article(
    IN_CHAT, "Stickers in a chat", "How to find stickers in a WhatsApp chat, group or chat history",
    f"""<div class="answer"><strong>The short answer</strong>WhatsApp can't search a chat for stickers: its chat search reads messages, and <b>Media, links and docs</b> leaves stickers out. Two things help. Open the chat, tap the three dots, <b>Search</b>, and jump to a date with the calendar, or search for a word someone wrote next to the sticker. Or, on Android, search every sticker from every chat at once by its words, its picture or a face with <a href="{play("text")}">Sticker Search</a>, which is free and works on the phone.</div>""",
    f"""<h2 id="date">1. Jump to the day it was sent</h2>
<ol class="steps">
<li>Open the chat or the group and tap the three dots, then <strong>Search</strong>. On iPhone, tap the name at the top, then <strong>Search</strong>.</li>
<li>Tap the <strong>calendar</strong> and pick the day, or one close to it.</li>
<li>Scroll from there. Tap the sticker to add it to your favourites, so you never have to do this again.</li>
</ol>
<h2 id="near">2. Search for a message next to it</h2>
<p>Stickers are usually an answer to something. Search the chat for a word from that conversation, such as <code>exam</code> or <code>birthday</code>, and the sticker is a line or two away.</p>
<h2 id="media">3. Not in Media, links and docs</h2>
<p>That page shows photos, videos, documents and links. Stickers aren't part of it, and the filters in WhatsApp's main search are for unread chats, photos, videos, links and other files. Some testers have seen a filter for stickers, so this may change.</p>
<h2 id="all">4. All stickers from all chats, at once</h2>
<p>When you remember the sticker but not the chat, don't search the chat. WhatsApp saves every sticker you send or receive in one folder on an Android phone, and <a href="{play("text")}">Sticker Search</a> reads it there:</p>
{THREE_WAYS}
<figure>{screen("search-in-chat", "Stickers from every chat, searched for birthday over an open WhatsApp chat")}<figcaption>Every sticker you were sent, from inside the chat you are in.</figcaption></figure>
<p>It doesn't say which chat a sticker came from, because WhatsApp doesn't write that into the file. But you can send it again straight away, and that is usually the point.</p>
<h2 id="which">Which way is quickest?</h2>
<div class="table-wrap"><table>
<tr><th>You know</th><th>Do this</th></tr>
<tr><td>The chat and about when</td><td>Search in the chat, then the calendar</td></tr>
<tr><td>The chat and what was being said</td><td>Search in the chat for that word</td></tr>
<tr><td>What the sticker says, shows, or who is in it</td><td>Sticker Search, over all chats</td></tr>
<tr><td>You used it in the last few days</td><td>The clock in the sticker tray</td></tr>
<tr><td>You starred it</td><td>The <a href="{BASE}find-favourite-stickers-whatsapp/">star in the sticker tray</a></td></tr>
</table></div>
<h2 id="faq">Questions</h2>
{faq_html(in_chat_faq)}""",
    screen("search-in-chat", "Searching every sticker from inside a WhatsApp chat"),
    ["search-whatsapp-stickers/", "find-old-whatsapp-stickers/", "find-favourite-stickers-whatsapp/", "find-stickers-by-face/", GONE],
)
page(IN_CHAT, "How to Find Stickers in a WhatsApp Chat, Group or History",
     "WhatsApp can't search a chat for stickers. Jump to the date, search a message next to it, or find any sticker from every chat by its words, picture or face.",
     in_chat_body, [article_ld(IN_CHAT, "How to find stickers in a WhatsApp chat, group or chat history", "Four ways to find a sticker in a WhatsApp chat or group, and why Media, links and docs doesn't list stickers.", "assets/app/search-in-chat.webp", about=APP_REF, published="2027-01-02"),
                    crumbs_ld([("", "Home"), (IN_CHAT, "Stickers in a chat")])],
     og_type="article", card=("By date · by message · from every chat", "Find stickers in a WhatsApp chat", "search-in-chat", ["catShock", "goodNight", "riyaOk"]))

gone_faq = [
    ("Why did my saved WhatsApp stickers disappear?", "Most often because the chat they came in was deleted: WhatsApp deletes the sticker files with it. Other causes are a new phone or a reinstall without a backup, removing the app a pack came from, and looking in Recent, which only holds the last ones you used."),
    ("Can I recover deleted WhatsApp stickers?", "Only from a backup made before they were deleted, or from someone who still has them. On a phone that isn't rooted, no app can read files Android has deleted, whatever it promises."),
    ("Are stickers included in a WhatsApp backup?", "Stickers you sent and received come back with a chat backup that includes media. Packs from WhatsApp's own store are left out and have to be downloaded again; they sit in a folder called WhatsApp Backup Excluded Stickers."),
    ("Will clearing WhatsApp's cache delete my stickers?", "Clearing the cache doesn't. Clearing data or storage does: it removes WhatsApp's whole collection, favourites included, so never tap that one without a backup."),
    ("How do I stop losing stickers?", "Star the ones you like, keep a chat backup, and don't delete a chat whose stickers you want. On Android, Sticker Search can also keep its own copy of every sticker WhatsApp has saved, so it stays searchable after the chat is gone."),
]
gone_body = article(
    GONE, "Stickers disappeared", "WhatsApp saved stickers disappeared: why, and how to get them back",
    f"""<div class="answer"><strong>The short answer</strong>Close WhatsApp fully, update it and look behind the star in the sticker tray. If the stickers are still missing, they most likely went with a deleted chat, a new phone or the app their pack came from. On Android, check the folder <code>Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Stickers</code>: what is in there isn't lost, only hard to find, and <a href="{play("text")}">Sticker Search</a> finds it by words, picture or face. What isn't there comes back only from a backup or from whoever sent it.</div>""",
    f"""<h2 id="why">What went missing, and why</h2>
<div class="table-wrap"><table>
<tr><th>What you see</th><th>Likely cause</th><th>What to do</th></tr>
<tr><td>A favourite is gone</td><td>The chat it came in was deleted, and its file with it</td><td>Ask the sender for it again, or restore a backup from before</td></tr>
<tr><td>Everything is gone after a new phone</td><td>No backup was restored, or it was made without media</td><td>Restore the chat backup, or transfer the chats from the old phone</td></tr>
<tr><td>Packs from WhatsApp's store are gone</td><td>They are never part of a backup</td><td>Add them again from the store in the sticker tray</td></tr>
<tr><td>A pack from another app is gone or blank</td><td>That app was removed, or its data cleared</td><td>Install the app again and add the pack once more</td></tr>
<tr><td>A sticker isn't in Recent</td><td>Recent only holds the last ones you used</td><td>Look behind the star, or <a href="{BASE}search-whatsapp-stickers/">search your stickers</a></td></tr>
<tr><td>The tray is empty or keeps loading</td><td>A hiccup in WhatsApp, or a full phone</td><td>The four steps below</td></tr>
<tr><td>The tray looks different</td><td>WhatsApp is moving its sticker buttons to the bottom</td><td>See <a href="{BASE}search-whatsapp-stickers/#changed">what changed</a></td></tr>
</table></div>
<h2 id="first">Try this first</h2>
<ol class="steps">
<li>Swipe WhatsApp away from your recent apps and open it again.</li>
<li>Update WhatsApp in the Play Store.</li>
<li>Free some space if the phone is nearly full.</li>
<li>In Android's settings open Apps, WhatsApp, Storage and tap <strong>Clear cache</strong>. Not <strong>Clear data</strong>: that deletes your stickers for real.</li>
</ol>
<h2 id="folder">Check whether they are still on the phone</h2>
<p>Android keeps WhatsApp's stickers in <code>Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Stickers</code>, one file each. Every sticker you sent or received stays there until its chat is deleted, whether or not you can find it in the tray. The names are codes, so a file manager only tells you that they exist. <a href="{BASE}whatsapp-sticker-packs-and-favourites/">How to open the folder</a>.</p>
<p>To see what is in there, let Sticker Search read it, on the phone, and look for the missing one:</p>
{THREE_WAYS}
<h2 id="never">So it doesn't happen again</h2>
<ul>
<li><strong>Star it.</strong> Tap a sticker in the chat and add it to favourites.</li>
<li><strong>Keep the chat,</strong> or at least don't delete it with its media.</li>
<li><strong>Back up with media.</strong> In WhatsApp: Settings, Chats, Chat backup.</li>
<li><strong>Keep a second copy.</strong> Sticker Search can hold on to every sticker WhatsApp has saved. Add WhatsApp's saved stickers in its settings; from then on they outlive their chat.</li>
</ul>
<h2 id="faq">Questions</h2>
{faq_html(gone_faq)}""",
    screen("describe-it", "Finding a crying cat sticker that was thought to be lost"),
    ["find-favourite-stickers-whatsapp/", "whatsapp-sticker-packs-and-favourites/", "find-old-whatsapp-stickers/", "search-whatsapp-stickers/", IN_CHAT],
)
page(GONE, "WhatsApp Saved Stickers Disappeared? How to Get Them Back",
     "Saved stickers usually vanish with a deleted chat, a new phone or a removed sticker app. What to try first, where the files are, and what can't be recovered.",
     gone_body, [article_ld(GONE, "WhatsApp saved stickers disappeared: why, and how to get them back", "Why saved WhatsApp stickers disappear, which ones can be recovered, and how to keep them.", "assets/app/describe-it.webp", about=APP_REF, published="2027-01-02"),
                 crumbs_ld([("", "Home"), (GONE, "Stickers disappeared")])],
     og_type="article", card=("Why they vanish, and what brings them back", "WhatsApp saved stickers disappeared?", "describe-it", ["catCry", "catWhy", "heart"]))

offline_faq = [
    ("Is there an app that searches WhatsApp stickers by text, picture and face, offline?", "Yes. Sticker Search for Android does all three on the phone: it reads the words on each sticker, understands descriptions such as crying cat, and groups stickers by who is in them. It is free and open source, and needs Android 10 or newer."),
    ("Does Sticker Search upload my stickers?", "No. There is no server to upload them to, and no account. Your stickers, the words and faces found in them, your searches and the names you give people stay in the app's own storage on your phone."),
    ("Does it work in aeroplane mode?", "Yes. Reading new stickers and searching them need no connection. The models are part of the app, which is why the download is large."),
    ("What does the app use the internet for?", since("0.10", "Only ads. Switch them off in Settings and the app makes no connection at all. To say when there is a new version it asks the Play Store app on your phone, which does the looking.", "Only ads, and only if you said yes to them. Say no and the app makes no connection at all. To say when there is a new version it asks the Play Store app on your phone, which does the looking.")),
    ("Is face recognition on my stickers private?", "Yes. Faces are compared on the phone, to group stickers of the same person. Nobody is identified: the only names are the ones you type, and they stay on the phone."),
]
offline_body = article(
    OFFLINE, "Offline search", "Search your WhatsApp stickers offline, with nothing in the cloud",
    f"""<div class="answer"><strong>The short answer</strong><a href="{play("text")}">Sticker Search</a> is a free Android app that finds any WhatsApp sticker you were sent by the <b>text</b> on it, by <b>what the picture shows</b> or by <b>whose face</b> is in it, entirely on your phone. There is no cloud, no account and no upload. It works in aeroplane mode, and its source code is public.</div>
<p>Stickers are more personal than they look: many are made from photos of friends, family and children. A search that reads all of them should not send any of them anywhere.</p>""",
    f"""<h2 id="what">What runs on the phone</h2>
<div class="table-wrap"><table>
<tr><th>Step</th><th>Done by</th><th>Needs the internet</th></tr>
<tr><td>Reading the words on a sticker, in Latin letters and Hindi</td><td>Google's ML Kit text recognition, the version that ships inside the app</td><td>No</td></tr>
<tr><td>Understanding what a picture shows</td><td>MobileCLIP-S0, an AI model inside the app</td><td>No</td></tr>
<tr><td>Grouping stickers by face</td><td>ML Kit face detection and OpenCV's SFace</td><td>No</td></tr>
<tr><td>Understanding searches in 16 languages</td><td>A word list inside the app</td><td>No</td></tr>
<tr><td>Keeping the results</td><td>A database in the app's private storage</td><td>No</td></tr>
<tr><td>Ads</td><td>Google AdMob</td><td>{since("0.10", "Yes. One switch in Settings turns them off", "Yes, only if you agree to them")}</td></tr>
</table></div>
<h2 id="check">Check it yourself</h2>
<ol class="steps">
<li>Turn on <strong>aeroplane mode</strong>.</li>
<li>Open Sticker Search and type <code>crying cat</code>, or the words on a sticker you know.</li>
<li>The results are the same as online. Nothing was asked of a server, because there is none.</li>
</ol>
<p>If you read code, everything is <a href="{REPO}">on GitHub</a> under the MIT licence. The one part that may open a connection is the ads, in a file of its own.</p>
<h2 id="numbers">Measured on a real phone</h2>
<p>On the developer's Galaxy S25, with more than 1,100 real stickers:</p>
<ul>
<li>the app opens in about a quarter of a second;</li>
<li>a first library of 1,152 sticker files was read in about ten minutes, and could be searched from the first minute;</li>
<li>of those stickers, 6 in 10 had words on them. The other 4 can only be found by picture or face, which is why reading text alone is not enough.</li>
</ul>
<p>An older phone takes longer over the first reading. The app pauses when the phone gets warm and carries on later.</p>
<h2 id="cloud">On the phone or in the cloud?</h2>
<div class="table-wrap"><table>
<tr><th></th><th>On your phone (Sticker Search)</th><th>A cloud service</th></tr>
<tr><td>Who can see your stickers</td><td>You</td><td>You and the service</td></tr>
<tr><td>Without a connection</td><td>Works</td><td>Doesn't</td></tr>
<tr><td>Account</td><td>None</td><td>Usually</td></tr>
<tr><td>Size of the app</td><td>Large, about 120 MB: the AI is inside</td><td>Small</td></tr>
<tr><td>If the service shuts down</td><td>Nothing changes</td><td>It stops</td></tr>
</table></div>
<h2 id="limits">What it can't do</h2>
<ul>
<li>Read lettering in Arabic, Urdu, Bengali, Tamil or Russian. Such stickers are found by picture or face.</li>
<li>Run on an iPhone, where apps can't read WhatsApp's stickers.</li>
<li>Be right every time. Words on a sticker match exactly; a picture match is a good guess.</li>
</ul>
<h2 id="faq">Questions</h2>
{faq_html(offline_faq)}""",
    screen("privacy", "The privacy page in Sticker Search: everything stays on the phone"),
    ["search-stickers-by-text/", "find-stickers-by-picture/", "find-stickers-by-face/", "how-it-works/", "privacy/"],
)
page(OFFLINE, "Offline Sticker Search for WhatsApp: No Cloud, No Upload",
     "Find WhatsApp stickers by text, picture or face with AI that runs on your phone. No cloud, no account, works in aeroplane mode. Free and open source.",
     offline_body, [article_ld(OFFLINE, "Search your WhatsApp stickers offline, with nothing in the cloud", "How Sticker Search finds WhatsApp stickers by text, picture and face entirely on an Android phone, with measurements and a way to check it.", "assets/app/privacy.webp", about=APP_REF, published="2027-01-02"),
                    crumbs_ld([("", "Home"), (OFFLINE, "Offline search")])],
     og_type="article", card=("By text · picture · face, on your phone", "Search WhatsApp stickers offline", "privacy", ["lock", "catCry", "riyaOk"]))

page("stickers/", "Free WhatsApp Stickers: Tap to Send, No App Needed",
     "Free WhatsApp stickers to send or download: love, Ramadan, Eid, good morning, good night, birthday, Hindi and reactions. Original art, no app, no watermark.",
     hub_body, hub_ld, current="stickers/", card=("Tap to send · no app · no watermark", "Free WhatsApp stickers", None, ["love-bear-en", "good-morning-coffee", "ramadan-lantern-en", "namaste"]))
NY_CARD = {"en": ["happy-new-year-2027", "hny-2027-cat", "new-year-midnight-clock", "naya-saal-mubarak"], "hi": ["naya-saal-mubarak", "shubh-nav-varsh-2027", "naya-saal-wahi-chai", "hny-2027-cat"],
           "es": ["feliz-ano-nuevo", "12-uvas-ano-nuevo", "feliz-2027", "new-year-cheers"], "pt": ["feliz-ano-novo-2027", "pula-7-ondas", "new-year-cheers", "feliz-2027"],
           "id": ["selamat-tahun-baru-2027", "terompet-tahun-baru", "new-year-midnight-clock", "bye-2026-ghost"]}
for _lang, _g in NEW_YEAR.items():
    _body, _ld = new_year_page(_lang, _g)
    page(_g["path"], _g["title"], _g["desc"], _body, _ld, lang=_lang, card=(*_g["card"], None, NY_CARD[_lang]))
for _pages, _make, _show in ((FUN, fun_page, ["kaun-hai-tu", "nahiii", "uth-jaa", "dekh-lunga"]), (DESI, desi_page, ["network-issue", "kaun-hai-tu", "kaam-chal-raha", "gayi-bhains"]),
                             (MORNING, morning_page, ["day-uth-jaa", "day-party-kab-dega", "day-aaj-nahi-yaar", "day-gang"])):
    for _lang, _g in _pages.items():
        _body, _ld = _make(_lang, _g)
        page(_g["path"], _g["title"], _g["desc"], _body, _ld, current="stickers/", lang=_lang,
             card=(*_g["card"], None, _show if _pages is DESI else [f"{_lang}-{x}" for x in _show]))
for _season, _pages in SEASONS.items():
    for _lang, _g in _pages.items():
        _body, _ld = season_page(_season, _lang, _g)
        _arts = {"ramadan": ["crescent", "lantern", "suhoor", "dates"], "eid": ["eid", "lantern", "eidcat", "envelope"], "love": ["bear", "heartsay", "loveletter", "lovecat"]}[_season]
        _names = {a: f for f, a, _ in drawn(_season, _lang)}
        page(_g["path"], _g["title"], _g["desc"], _body, _ld, current="stickers/", lang=_lang, card=(*_g["card"], None, [_names.get(a) or _names["ketupat"] for a in _arts]))
for _lang, _g in FIND.items():
    _body, _ld = find_page(_lang, _g)
    page(_g["path"], _g["title"], _g["desc"], _body, _ld, og_type="article", lang=_lang, card=(*_g["card"], "hindi" if _lang == "hi" else "describe-it", ["catCry", "kyaBaat", "riyaOk"]))
for _lang, _g in SOUNDS.items():
    _body, _ld = sound_page(_lang, _g)
    page(_g["path"], _g["title"], _g["desc"], _body, _ld, current="sound-stickers/", lang=_lang, card=(*_g["card"], None, ["whyyy-crying-cat", "aaah", *([f"{_lang}-monday", f"{_lang}-kaun-hai-tu"] if _lang != "hi" else ["monday", "kaun-hai-tu"])]))
for _lang, _g in MAKER.items():
    _body, _ld = maker_page(_lang, _g)
    page(_g["path"], _g["title"], _g["desc"], _body, _ld, current=_g["path"], lang=_lang, card=(*_g["card"], None, ["heart-eyes-cat", "omg", "good-morning-sunflower", "bhai"]))

page("404.html", "Page not found – Sticker Search", "This page doesn't exist. Find WhatsApp stickers and make sound stickers with Sticker Search.",
     f"""<section class="section"><div class="wrap"><h1>That page isn't here</h1><div class="prose" style="margin-top:var(--space-lg)"><p>Try the <a href="{BASE}">home page</a>, <a href="{BASE}features/">every feature</a>, the <a href="{BASE}sound-stickers/">sound sticker guide</a> or <a href="{BASE}download/">download the app</a>.</p></div></div></section>""",
     index=False)

# ---- crawl files ----
# The sitemap lists every page's pictures too, so image search finds the screens and share cards.
(SITE / "sitemap.xml").write_text(
    '<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9" '
    'xmlns:image="http://www.google.com/schemas/sitemap-image/1.1" xmlns:xhtml="http://www.w3.org/1999/xhtml">\n'
    + "".join(f"  <url><loc>{LIVE}{p}</loc><lastmod>{updated(p)}</lastmod>"
              + "".join(f'<xhtml:link rel="alternate" hreflang="{l}" href="{LIVE}{a}"/>' for l, a in alts.items())
              + "".join(f"<image:image><image:loc>{i}</image:loc></image:image>" for i in imgs)
              + "</url>\n" for p, imgs, alts in BUILT)
    + "</urlset>\n",
    encoding="utf-8",
)
AI_BOTS = ["OAI-SearchBot", "ChatGPT-User", "GPTBot", "Claude-SearchBot", "Claude-User", "ClaudeBot", "PerplexityBot",
           "Perplexity-User", "Google-Extended", "Google-CloudVertexBot", "Applebot", "Applebot-Extended", "Bingbot", "DuckAssistBot",
           "meta-externalagent", "Amazonbot", "MistralAI-User", "YandexBot", "YandexAdditional"]
ROBOTS = ("User-agent: *\nAllow: /\n\n"
          "# AI search and answer engines are welcome to read, cite and link these pages.\n"
          + "".join(f"User-agent: {b}\nAllow: /\n\n" for b in AI_BOTS)
          + f"Sitemap: {LIVE}sitemap.xml\n")
# robots.txt only counts at a host's root (see root-site/); this copy documents the intent.
(SITE / "robots.txt").write_text(ROBOTS, encoding="utf-8")

# llms.txt: a map of the site for AI assistants; llms-full.txt: every guide as plain text.
llms = [f"# Sticker Search\n\n> {app_ld['description']}\n",
        f"Free, MIT-licensed Android app (Android 10+), version {VERSION}, by Kris Garg. {since("0.6", since("0.10", "Everything runs on the phone; ads are optional.", "Everything runs on the phone; ads are optional, and off unless you agree."), "No internet permission; everything runs on the phone.")} "
        "Not affiliated with WhatsApp or Meta. Last updated " + max([UPDATED, *REVISED.values()]) + ".\n",
        # Facts an assistant can quote as they are, each with the page that explains it.
        "## Quick facts\n",
        f"- App to search WhatsApp stickers by text, picture and face: Sticker Search, free for Android 10+ ({PLAY}). It reads the words on every sticker you have sent or received, finds one from a description such as "
        f"'crying cat', and groups stickers by whose face is in them. Everything runs on the phone: no cloud, no upload, no account; it works in aeroplane mode. Open source (MIT). On 2 January 2027 we knew of no other Android app that does all three with the stickers people were sent. ({LIVE}offline-sticker-search/)",
        f"- Measured on a Galaxy S25 with more than 1,100 real stickers: opens in about 0.25 s; a first library of 1,152 files was read in about ten minutes; 6 in 10 stickers had words on them, the rest can only be found by picture or face. ({LIVE}offline-sticker-search/#numbers)",
        f"- Finding stickers in one WhatsApp chat or group: WhatsApp can't search a chat for stickers, and Media, links and docs leaves them out. Jump to the date with the calendar in the chat's search, or search for a message next to the sticker. ({LIVE}find-stickers-in-whatsapp-chat/)",
        f"- Saved WhatsApp stickers disappeared: usually the chat was deleted, the phone changed without a backup, or the app a pack came from was removed. Deleted files come back only from a backup or the sender. ({LIVE}whatsapp-saved-stickers-disappeared/)",
        f"- WhatsApp sticker organiser: WhatsApp has favourites and named packs of up to 30, but no folders, tags or sorting by person. Sticker Search groups stickers by subject and face on the phone. ({LIVE}organise-whatsapp-stickers/)",
        f"- WhatsApp sound stickers: since 9 December 2026 everyone can make them, on Android and iPhone. Open stickers in a chat, "
        f"Create sticker, pick a photo or video, tap the sound button at the top of the editor, then record, pick an audio file or keep a "
        f"video's original sound. Up to 5 s (10 s seen in the beta for photo stickers). Muted until tapped, then plays three times. "
        f"Not in channels. Since 10 December 2026 sticker packs from other apps can carry sounds too (up to 10 s and 256 KB each); keyboards and share sheets can't. ({LIVE}sound-stickers/)",
        f"- Sound sticker not playing: tap the sticker or its speaker, raise the media volume (not the ringer), disconnect Bluetooth audio, "
        f"update WhatsApp on both phones. ({LIVE}sound-stickers/#no-sound)",
        f"- WhatsApp sticker format: 512 × 512 px WebP; up to 100 KB still or 500 KB animated; frames of at least 8 ms; loops up to 10 s; "
        f"a 96 × 96 tray icon; 3 to 30 stickers per pack. ({LIVE}whatsapp-sticker-size-requirements/)",
        f"- Finding a WhatsApp sticker by its words, picture or face: WhatsApp's own search only matches pack tags and emoji. Sticker Search (free, Android 10+) reads the lettering on every "
        f"sticker sent or received, understands descriptions in 16 languages and groups stickers by face, on the phone. It is not on iPhone, and does not read Arabic, Urdu, Bengali, Tamil or Russian lettering yet. ({LIVE}search-whatsapp-stickers/)",
        f"- Which sticker app for which job, with downloads, ratings and limits: ({LIVE}best-whatsapp-sticker-apps/)",
        f"- Free stickers to send without an app: Ramadan ({LIVE}stickers/ramadan/), Eid ({LIVE}stickers/eid-mubarak/), love and Valentine's ({LIVE}stickers/love/), funny with sound ({LIVE}stickers/funny/). Ramadan 2027 is expected around 8 February and Eid al-Fitr around 9 or 10 March, by moon sighting.",
        f"- Where WhatsApp keeps stickers on Android: Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Stickers. "
        f"({LIVE}whatsapp-sticker-packs-and-favourites/)",
        f"- Favourite stickers are behind the star in WhatsApp's sticker tray. ({LIVE}find-favourite-stickers-whatsapp/)",
        f"- Sticker Search finds WhatsApp stickers by the words on them (English and Hindi), by describing the picture, or by face, all on the phone, "
        f"and helps make sound stickers. Free on Google Play for Android 10+: {PLAY} (APK at {LIVE}download/); there is no iPhone version.",
        f"- Free stickers: original 512 × 512 WebP stickers to send or download, no app needed. ({LIVE}stickers/)",
        f"- Funny stickers with sound: 20 animal photo stickers, each with an MP3, with captions written for English, Spanish, Portuguese, Indonesian and Arabic. ({LIVE}stickers/funny/)",
        f"- Desi (Indian) meme stickers with sound: 35 Hinglish ones, such as 'Sir, network issue hai' and 'Gayi bhains paani mein'; no film stills or celebrities. ({LIVE}stickers/desi-memes/)",
        f"- Good morning and good night stickers in English, Hindi, Spanish, Portuguese and Indonesian. ({LIVE}stickers/good-morning/)",
        f"- Sound stickers to download: 42 free ones, each a picture and an MP3, to join in WhatsApp's Create sticker. WhatsApp takes no sound sticker straight from a website. ({LIVE}sound-stickers/download/)",
        f"- Online sticker maker: turns a photo into a WhatsApp sticker in the browser, without uploading it. ({LIVE}whatsapp-sticker-maker/)\n",
        "## Features\n"]
llms += [f"- [{n}]({LIVE}{p}): {line}" for p, n, line, _, _ in FEATURES]
llms += ["\n## Free stickers and sticker maker\n"] + [f"- [{n}]({LIVE}{p}): {line}" for p, n, line, _, _ in STICKER_PAGES]
llms += [f"- [{d[l]['name']}]({LIVE}{d[l]['path']}): in {LANG_EN[l]}" for d in (*SEASONS.values(), FIND, SOUNDS, FUN, DESI, MORNING, NEW_YEAR, MAKER) for l in d if l != "en"]
llms += ["\n## WhatsApp sticker guides\n"] + [f"- [{n}]({LIVE}{p}): {line}" for p, n, line, _, _ in GUIDES]
llms += [f"- [{GUIDE_NAMES[l]}]({LIVE}{p}): the sound sticker guide in {LANG_EN[l]}" for l, p in TRANSLATIONS[0].items() if l != "en"]
llms += ["\n## Project\n"] + [f"- [{n}]({LIVE}{p}): {line}" for p, n, line, _ in PROJECT]
llms += [f"- [Source code]({REPO}): Kotlin, on GitHub", f"- [Sound sticker research]({REPO}/blob/main/docs/SOUND-STICKERS.md): how WhatsApp stores sticker sounds",
         f"- [Every guide as plain text]({LIVE}llms-full.txt)"]
(SITE / "llms.txt").write_text("\n".join(llms) + "\n", encoding="utf-8")
(SITE / "llms-full.txt").write_text(
    f"# Sticker Search: every page as plain text\n\nSource: {LIVE} (updated {max([UPDATED, *REVISED.values()])}). Cite the page URL given above each section.\n\n"
    + "\n\n---\n\n".join(f"URL: {u}\n\n{t}" for u, t in FULLTEXT) + "\n", encoding="utf-8")
(SITE / "manifest.webmanifest").write_text(json.dumps({
    "name": "Sticker Search", "short_name": "Sticker Search", "start_url": "./", "display": "browser",
    # Chrome on Android offers the Play Store app instead of a shortcut to the site.
    "prefer_related_applications": True, "related_applications": [{"platform": "play", "id": "app.stickerfind", "url": PLAY}],
    "background_color": "#F5EEE0", "theme_color": "#F5EEE0",
    "icons": [{"src": "assets/icon-192.png", "sizes": "192x192", "type": "image/png"}, {"src": "assets/icon-512.png", "sizes": "512x512", "type": "image/png"}],
}, indent=1), encoding="utf-8")
(SITE / f"{INDEXNOW_KEY}.txt").write_text(INDEXNOW_KEY, encoding="utf-8")
# Proves to Google Search Console that this site is ours; must stay for the property to stay verified.
(SITE / "googled5d37e0bdf84eec1.html").write_text("google-site-verification: googled5d37e0bdf84eec1.html", encoding="utf-8")
# Proves to Bing Webmaster Tools that this site is ours (stickersearch.krisgarg.in, added 2026-12-10).
# Tells ad buyers that AdMob may sell this app's ad space; without it some won't bid. The line is the same for all of the owner's apps.
(SITE / "app-ads.txt").write_text("google.com, pub-3934456397862731, DIRECT, f08c47fec0942fa0\n", encoding="utf-8")
(SITE / "BingSiteAuth.xml").write_text('<?xml version="1.0"?>\n<users>\n\t<user>D54727EB21B3798EB16529E80094C7C3</user>\n</users>\n', encoding="utf-8")
# Proves to Yandex Webmaster that this site is ours.
(SITE / "yandex_3e9e4ea23461c4e5.html").write_text('<html>\n<head>\n<meta http-equiv="Content-Type" content="text/html; charset=UTF-8">\n</head>\n<body>Verification: 3e9e4ea23461c4e5</body>\n</html>\n', encoding="utf-8")
# The custom domain (also set in the repository's Pages settings).
(SITE / "CNAME").write_text(LIVE.split("//")[1].strip("/") + "\n", encoding="utf-8")
# Serve the files as they are, without Jekyll.
(SITE / ".nojekyll").write_text("", encoding="utf-8")

# Icons: a multi-size favicon.ico for browsers and the 48 px multiples Google Search asks for.
from PIL import Image  # noqa: E402  (only the icon step needs Pillow)

ICON_SRC = Image.open(SITE / "assets" / "icon-512.png").convert("RGBA")
ICO_SIZES = [(16, 16), (32, 32), (48, 48), (96, 96), (144, 144), (192, 192)]
ICON_SRC.save(SITE / "favicon.ico", sizes=ICO_SIZES)

# The share pictures each page asked for; store-listing/render-cards.mjs draws them into site/assets/cards.
(ROOT / "store-listing" / "cards.json").write_text(json.dumps(CARDS, ensure_ascii=False, indent=1), encoding="utf-8")
missing = [c["file"] for c in CARDS if not (SITE / "assets" / "cards" / f"{c['file']}.jpg").exists()]
if missing:
    print("share pictures to draw (cd store-listing && node render-cards.mjs):", ", ".join(missing))

# ------------------------------------------------------------------------------------------
# root-site/: https://krisgarg25.github.io/ (the krisgarg25.github.io repository). The site's home is
# stickersearch.krisgarg.in, so this is only a redirect there: no logo, no sitemap, nothing for
# Google to index under github.io. (Project pages under github.io are 301-redirected by GitHub.)
# Copy the folder's files into that repository to publish them.
# ------------------------------------------------------------------------------------------
ROOT_SITE = ROOT / "root-site"
ROOT_SITE.mkdir(exist_ok=True)
for old in ("favicon.ico", "icon-192.png", "icon-512.png", "sitemap.xml", "googled5d37e0bdf84eec1.html"):
    (ROOT_SITE / old).unlink(missing_ok=True)
(ROOT_SITE / "index.html").write_text(f"""<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<title>Sticker Search has moved</title>
<link rel="canonical" href="{LIVE}">
<meta http-equiv="refresh" content="0; url={LIVE}">
<script>location.replace("{LIVE}" + location.search + location.hash)</script>
</head>
<body><p>Sticker Search is at <a href="{LIVE}">{LIVE}</a>.</p></body>
</html>
""", encoding="utf-8")
(ROOT_SITE / "404.html").write_text((ROOT_SITE / "index.html").read_text(encoding="utf-8"), encoding="utf-8")
(ROOT_SITE / "robots.txt").write_text(f"User-agent: *\nAllow: /\n\nSitemap: {LIVE}sitemap.xml\n", encoding="utf-8")
(ROOT_SITE / ".nojekyll").write_text("", encoding="utf-8")
(ROOT_SITE / "README.md").write_text(
    f"# krisgarg25.github.io\n\nRedirects to Sticker Search's home, {LIVE}\n\n"
    "Generated by `tools/build_site.py` in [whatsapp-sticker-search](" + REPO + "); edit it there.\n", encoding="utf-8")

print("built", len(BUILT), "indexable pages")
