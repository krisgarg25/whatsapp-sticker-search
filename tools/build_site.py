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

ROOT = Path(__file__).resolve().parent.parent
SITE = ROOT / "site"
# SITE_BASE lets the pages be previewed locally; the default is where GitHub Pages serves them.
BASE = os.environ.get("SITE_BASE", "https://krisgarg25.github.io/whatsapp-sticker-search/")
LIVE = "https://krisgarg25.github.io/whatsapp-sticker-search/"
REPO = "https://github.com/krisgarg25/whatsapp-sticker-search"
VERSION = "0.4"
UPDATED = "2026-12-02"
UPDATED_TEXT = "2 December 2026"
APK64 = f"{REPO}/releases/download/v{VERSION}/StickerSearch-{VERSION}-arm64.apk"
APK32 = f"{REPO}/releases/download/v{VERSION}/StickerSearch-{VERSION}-arm32.apk"
RELEASES = f"{REPO}/releases/latest"
# IndexNow: a key the site publishes, so Bing, Yandex, Naver, Seznam and Yep accept its URL pings.
INDEXNOW_KEY = "5f2c8e7a41b94d0f9a3e6c1b7d8f2a40"

AUTHOR = {"@type": "Person", "name": "Kris Garg", "url": "https://github.com/krisgarg25"}

ICON = {
    "download": '<svg viewBox="0 0 24 24" aria-hidden="true"><path fill="currentColor" d="M19 9h-4V3H9v6H5l7 7 7-7zM5 18v2h14v-2H5z"/></svg>',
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
    return (f'<div class="screen-shot {cls}"><img src="{BASE}assets/app/{name}.webp" width="720" height="1560" '
            f'alt="{esc(alt)}" {load} decoding="async"></div>')


def stk(id_, alt="", size=96, cls="", eager=False):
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
    ("fix-frozen-animated-stickers/", "Fix frozen animated stickers", "WhatsApp's 512 × 512 and 500 KB rules, and how stickers are fitted.", "catParty", "Make and send"),
    ("whatsapp-sticker-packs-and-favourites/", "WhatsApp packs and favourites", "Where WhatsApp keeps stickers, and keeping favourites after a chat is deleted.", "heart", "Make and send"),
    ("organise-whatsapp-stickers/", "Organise stickers automatically", "Groups, tags and shortcut words, with no sorting by hand.", "dogCool", "Make and send"),
    ("privacy/", "Private and offline", "No internet permission, so nothing can leave the phone.", "lock", "Project"),
]
PROJECT = [
    ("download/", "Download Sticker Search", "The APK for Android 10 and newer, and how to install it.", "gift"),
    ("how-it-works/", "How it works", "The on-device models and the rules behind every step.", "star"),
    ("faq/", "Questions and answers", "Everything people ask about the app and WhatsApp stickers.", "thumb"),
    ("changelog/", "What's new", "What changed in each version.", "fire"),
]
NAV = [("features/", "Features"), ("sound-stickers/", "Sound stickers"), ("how-it-works/", "How it works"), ("faq/", "FAQ")]

BUILT = []  # (path, lastmod) for the sitemap


def page(path, title, description, body, ld=(), current="", og_type="website", og_image="assets/og-image.jpg",
         og_alt="Sticker Search: find the right WhatsApp sticker in seconds", index=True):
    url = LIVE + path
    nav = "".join(
        f'<a href="{BASE}{p}"{" aria-current=page" if p == current else ""}>{n}</a>' for p, n in NAV
    )
    ld_tags = "".join(
        f'<script type="application/ld+json">{json.dumps(d, ensure_ascii=False, separators=(",", ":"))}</script>' for d in ld
    )
    cols = {"Search": [], "Make and send": []}
    for p, n, _, _, col in FEATURES:
        if col in cols:
            cols[col].append(f'<li><a href="{BASE}{p}">{n}</a></li>')
    project_links = "".join(f'<li><a href="{BASE}{p}">{n}</a></li>' for p, n, _, _ in PROJECT)
    html = f"""<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{esc(title)}</title>
<meta name="description" content="{esc(description)}">
<link rel="canonical" href="{url}">
<meta name="robots" content="{'index, follow, max-image-preview:large, max-snippet:-1' if index else 'noindex, follow'}">
<meta name="theme-color" content="#F5EEE0">
<meta name="author" content="Kris Garg">
<meta property="og:type" content="{og_type}">
<meta property="og:site_name" content="Sticker Search">
<meta property="og:locale" content="en_US">
<meta property="og:title" content="{esc(title)}">
<meta property="og:description" content="{esc(description)}">
<meta property="og:url" content="{url}">
<meta property="og:image" content="{LIVE}{og_image}">
<meta property="og:image:width" content="1280">
<meta property="og:image:height" content="640">
<meta property="og:image:alt" content="{esc(og_alt)}">
<meta name="twitter:card" content="summary_large_image">
<meta name="twitter:title" content="{esc(title)}">
<meta name="twitter:description" content="{esc(description)}">
<meta name="twitter:image" content="{LIVE}{og_image}">
<link rel="icon" href="{BASE}assets/icon.svg" type="image/svg+xml">
<link rel="icon" href="{BASE}assets/icon-32.png" sizes="32x32" type="image/png">
<link rel="apple-touch-icon" href="{BASE}assets/icon-180.png">
<link rel="manifest" href="{BASE}manifest.webmanifest">
<link rel="alternate" type="text/plain" title="Site summary for AI assistants" href="{LIVE}llms.txt">
<link rel="preconnect" href="https://fonts.googleapis.com">
<link rel="preconnect" href="https://fonts.gstatic.com" crossorigin>
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Bricolage+Grotesque:opsz,wght@12..96,800&family=Instrument+Sans:wght@400;600;700&display=swap">
<link rel="stylesheet" href="{BASE}assets/style.css">
{ld_tags}
</head>
<body>
<a class="skip" href="#main">Skip to content</a>
<header class="top"><div class="wrap">
<a class="brand" href="{BASE}"><img src="{BASE}assets/icon-192.png" width="38" height="38" alt="">Sticker Search</a>
<nav class="nav" aria-label="Main"><div class="nav-links">{nav}</div><a class="btn btn--star" href="{REPO}" aria-label="Star Sticker Search on GitHub">{ICON["star"]}<span>Star</span></a><a class="btn btn--primary" href="{BASE}download/">Download</a></nav>
</div></header>
<main id="main">
{body}
</main>
<footer><div class="wrap">
<div class="foot-cols">
<div><a class="brand" href="{BASE}"><img src="{BASE}assets/icon-192.png" width="38" height="38" alt="">Sticker Search</a>
<p>A free, open-source WhatsApp sticker finder and sound sticker maker for Android. Everything runs on your phone.</p>
<p><a href="{REPO}">Star it on GitHub</a> if it helps you; it is how people find it.</p></div>
<div><h2>Search</h2><ul>{"".join(cols["Search"])}<li><a href="{BASE}features/">Every feature</a></li></ul></div>
<div><h2>Make and send</h2><ul>{"".join(cols["Make and send"])}</ul></div>
<div><h2>Project</h2><ul>{project_links}<li><a href="{BASE}privacy/">Privacy policy</a></li><li><a href="{REPO}">Source code on GitHub</a></li><li><a href="{REPO}/issues">Report a problem</a></li></ul></div>
</div>
<p class="fine">Sticker Search is an independent app by <a href="https://github.com/krisgarg25">Kris Garg</a>. It is not affiliated with, sponsored by or endorsed by WhatsApp or Meta. WhatsApp is a trademark of its owner. Code released under the MIT licence.</p>
</div></footer>
</body>
</html>
"""
    out = SITE / path / "index.html" if not path.endswith(".html") else SITE / path
    html = curly(html.replace('loading="lazy"', 'fetchpriority="high"', 1))
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(html, encoding="utf-8")
    if index:
        BUILT.append(path)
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


def article_ld(path, headline, description, image, kind="TechArticle", about=None):
    d = {
        "@context": "https://schema.org",
        "@type": kind,
        "headline": headline,
        "description": description,
        "datePublished": "2026-12-02",
        "dateModified": UPDATED,
        "author": AUTHOR,
        "publisher": AUTHOR,
        "image": LIVE + image,
        "inLanguage": "en",
        "mainEntityOfPage": LIVE + path,
        "isPartOf": {"@type": "WebSite", "name": "Sticker Search", "url": LIVE},
    }
    if about:
        d["about"] = about
    return d


APP_REF = {"@type": "MobileApplication", "name": "Sticker Search", "url": LIVE}


def related(paths):
    items = [(p, n, line) for p, n, line, _, _ in FEATURES] + [(p, n, line) for p, n, line, _ in PROJECT]
    cards = "".join(f'<a href="{BASE}{p}"><strong>{n}</strong><span>{line}</span></a>' for p, n, line in items if p in paths)
    return f'<section class="related"><h2>Keep reading</h2><div class="cards">{cards}</div></section>'


def close_band(title="Get Sticker Search", text="Free and open source, for Android 10 and newer. No account, no ads, no internet permission.",
               stickers=("kyaBaat", "catCry", "speaker", "riyaOk")):
    row = "".join(stk(s, "", 72) for s in stickers)
    return f"""<section class="close" aria-labelledby="get"><div class="wrap">
<div><h2 id="get">{title}</h2><p>{text}</p><div class="stk-row" aria-hidden="true">{row}</div></div>
<div><div class="actions"><a class="btn btn--primary" href="{APK64}">{ICON["download"]} Download the APK</a><a class="btn" href="{REPO}">{ICON["star"]} Star on GitHub</a></div>
<p class="close-note">Like it? A star on GitHub helps other people find it. <a href="{BASE}download/">Install help</a></p></div>
</div></section>"""


def article(path, crumb, h1, lead_html, body_html, aside, related_paths, close=None):
    """A guide: breadcrumb, headline, byline, a direct answer, the text, and a screen pinned beside it."""
    crumbs = [("", "Home"), (path, crumb)]
    return f"""<article class="doc"><div class="wrap">
{crumbs_html(crumbs)}
<div class="doc-grid">
<div>
<h1>{h1}</h1>
<p class="byline">By <a href="https://github.com/krisgarg25" rel="author">Kris Garg</a>, maker of Sticker Search. Updated <time datetime="{UPDATED}">{UPDATED_TEXT}</time>.</p>
<div class="prose">
{lead_html}
{body_html}
{related(related_paths)}
</div>
</div>
<aside class="doc-aside" aria-label="The app">
{aside.replace('loading="lazy"', 'fetchpriority="high"')}
<div class="aside-cta"><a class="btn btn--primary" href="{BASE}download/">{ICON["download"]} Get the app</a></div>
</aside>
</div>
</div></article>
{close or close_band()}"""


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
        f'<figure>{stk(i, i, 96, eager=True)}{"<span class=snd>" + ICON["volume"] + "</span>" if s else ""}</figure>' for i, _, _, s in first
    )
    tries = "".join(f'<button class="chip" type="button" aria-pressed="{"true" if t == "good night" else "false"}">{t}</button>' for t in TRIES)
    data = json.dumps([[i, t, p, s] for i, t, p, s in DEMO], ensure_ascii=False)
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
    g.innerHTML = hits.slice(0, 15).map(([i, , , s]) => `<figure><img src="${{B}}${{i}}.webp" width="96" height="96" alt="${{i}}">${{s ? '<span class="snd">' + VOL + '</span>' : ''}}</figure>`).join("");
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
    ("How do I search my WhatsApp stickers?",
     "Install Sticker Search and choose your WhatsApp sticker folder once. Then in any chat type a word, select it and choose Find sticker. Stickers with that word on them, or that show it, slide up over the chat."),
    ("Can I make a WhatsApp sticker with sound?",
     "Yes. In the Sounds tab pick a photo or a sticker, then record your voice, pick a song or take the sound from a video, and choose the part that plays. WhatsApp only lets its own sticker maker attach a sound, so the app saves both pieces and shows the taps to add it."),
    ("Is it free, and does it upload my stickers?",
     "It is free and open source, with no ads and no account. The app has no internet permission, so it cannot upload anything; all the reading and searching happens on your phone."),
    ("Does it work with my keyboard and with WhatsApp Business?",
     "Yes. Find sticker comes from Android's text-selection menu, so it works with Gboard, Samsung Keyboard, SwiftKey or any other, in both WhatsApp and WhatsApp Business."),
    ("Is there an iPhone version?", "No. Sticker Search is for Android 10 and newer."),
]

index_rows = "".join(
    f'<a href="{BASE}{p}">{stk(s, "", 56)}<div><strong>{n}</strong><span>{line}</span></div></a>'
    for p, n, line, s, _ in FEATURES
)

home_body = f"""
<section class="hero"><div class="wrap">
<div>
<h1>Find any WhatsApp sticker by typing</h1>
<p class="lead">Search by its words, its picture, or who is in it.</p>
<div class="actions">
<a class="btn btn--primary" href="{APK64}">{ICON["download"]} Download for Android</a>
<a class="btn" href="{BASE}features/">See every feature</a>
</div>
<p class="small-print">Free and open source. Android 10 and newer. Works offline, with no internet permission.</p>
</div>
{demo_html()}
</div></section>

<section class="section band" aria-labelledby="ways"><div class="wrap">
<div class="section-head"><h2 id="ways">Three ways to find it, and stickers that talk</h2>
<p>Sticker Search reads every sticker you have sent or received, on your phone, so you type what you remember.</p></div>
<div class="bento">
<a class="fill fill--teal lead-tile" href="{BASE}search-stickers-by-text/">
<h3>The words on it</h3><p>English and Hindi lettering is read on every sticker. Type <strong>kya baat</strong> and it finds क्या बात.</p>
<div class="shot-in">{screen("words-on-it", "Searching good night finds stickers with those words in English and Hindi")}</div>
<span class="go">Search by text</span></a>
<a class="fill fill--sun" href="{BASE}find-stickers-by-picture/">{stk("catCry", "", 112, "fill-art")}
<h3>What it shows</h3><p>No words on it? Describe it: crying cat, chai, thumbs up. An on-device AI model finds it.</p><span class="go">Search by picture</span></a>
<a class="fill fill--white" href="{BASE}find-stickers-by-face/">{stk("riyaOk", "", 112, "fill-art")}
<h3>Who is in it</h3><p>Stickers are grouped by face. Tap one, or type the name you gave it.</p><span class="go">Search by face</span></a>
<a class="fill fill--ink" href="{BASE}sound-stickers/">{stk("speaker", "", 112, "fill-art")}
<h3>Stickers that talk</h3><p>Turn a photo or sticker into a WhatsApp sound sticker with your voice or a song.</p><span class="go">Make sound stickers</span></a>
<a class="fill fill--mint" href="{BASE}fix-frozen-animated-stickers/">{stk("catParty", "", 112, "fill-art")}
<h3>Moving ones keep moving</h3><p>Fitted to WhatsApp's 512 × 512, 500 KB rules first, so they never arrive frozen.</p><span class="go">Why stickers freeze</span></a>
</div>
</div></section>

<section class="section" aria-labelledby="sound"><div class="wrap split">
<div class="copy">
<h2 id="sound">Make WhatsApp stickers that play sound</h2>
<p>WhatsApp stickers can now carry a short sound. Make one from any photo or sticker you already love.</p>
<ol class="steps-cards">
<li><b>Picture</b>A photo framed in a circle with a white outline, or any sticker.</li>
<li><b>Sound</b>Record your voice, pick a song, or take a video's sound.</li>
<li><b>Keep it</b>Up to 10 seconds, ready to add to WhatsApp or share.</li>
</ol>
<a class="btn" href="{BASE}sound-stickers/">How sound stickers work</a>
</div>
{screen("maker", "The Sticker Search sound sticker maker: a round photo sticker and a recorded sound trimmed on its wave", cls="tilt-r")}
</div></section>

<section class="section band" aria-labelledby="chat"><div class="wrap split split--flip">
<div class="copy">
<h2 id="chat">Right inside the chat, with your own keyboard</h2>
<p>Select a word you typed and choose Find sticker. Pick one, and it replaces the word.</p>
<a class="btn" href="{BASE}send-stickers-with-any-keyboard/">Ways to send</a>
</div>
{screen("keyboard", "Selecting the word birthday in a WhatsApp chat and choosing Find sticker, with the phone's own keyboard still up", cls="tilt-l")}
</div></section>

<section class="section ink" aria-labelledby="private"><div class="wrap">
<div class="statement-wrap"><h2 class="statement" id="private">Your stickers never leave your phone.</h2><span class="tag">No internet permission</span></div>
<div class="ink-cols">
<div><h3>On-device AI</h3><p>Reading text, picture search and face grouping run on the phone, with models built into the app.</p></div>
<div><h3>Read-only</h3><p>The app only reads the sticker folders you choose, and never changes or deletes them.</p></div>
<div><h3>Open source</h3><p>Every line is on <a href="{REPO}">GitHub</a> under the MIT licence. <a href="{BASE}privacy/">Read the privacy policy</a>.</p></div>
</div>
</div></section>

<section class="section" aria-labelledby="all"><div class="wrap">
<div class="section-head"><h2 id="all">Everything it does</h2><p>Each feature has its own guide.</p></div>
<div class="index">{index_rows}</div>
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
    "alternateName": ["Sticker Search: Sound Stickers", "WhatsApp sticker search", "WhatsApp sound sticker maker"],
    "description": "Search WhatsApp stickers by the text on them, what they show or who is in them, send them with any keyboard, and make sound stickers. Offline, on-device, open source.",
    "operatingSystem": "Android 10 or newer",
    "applicationCategory": "UtilitiesApplication",
    "applicationSubCategory": "Sticker search and sound sticker maker",
    "softwareVersion": VERSION,
    "datePublished": "2026-10-14",
    "dateModified": UPDATED,
    "url": LIVE,
    "downloadUrl": APK64,
    "installUrl": LIVE + "download/",
    "releaseNotes": LIVE + "changelog/",
    "fileSize": "150MB",
    "memoryRequirements": "About 150 MB of storage",
    "permissions": "Read the sticker folders you choose; microphone only while recording a sound",
    "countriesSupported": "Worldwide",
    "inLanguage": "en",
    "isAccessibleForFree": True,
    "license": "https://opensource.org/licenses/MIT",
    "offers": {"@type": "Offer", "price": "0", "priceCurrency": "USD"},
    "author": AUTHOR,
    "image": LIVE + "assets/icon-512.png",
    "screenshot": [LIVE + f"assets/app/{n}.webp" for n in SCREENS_ALL],
    "featureList": [
        "Search WhatsApp stickers by the text on them, in English and Hindi",
        "Hindi typed in Latin letters matches Devanagari stickers",
        "Search stickers by describing what they show (on-device MobileCLIP)",
        "Group and search stickers by face (on-device face recognition)",
        "Make WhatsApp sound stickers from a photo or sticker with your voice, a song or a video's sound",
        "Find the sound stickers already in your WhatsApp chats",
        "Find sticker from the text-selection menu, with any keyboard",
        "Optional one-tap sending with a sticker keyboard and a round button",
        "Fit animated stickers to WhatsApp's 512 x 512, 500 KB rules so they arrive moving",
        "WhatsApp sticker packs and a Saved group for favourites, kept after a chat is deleted",
        "Automatic groups, tags and shortcut words",
        "Works offline with no internet permission",
    ],
    "sameAs": [REPO],
}

home_ld = [
    app_ld,
    {"@context": "https://schema.org", "@type": "WebSite", "@id": LIVE + "#site", "name": "Sticker Search", "url": LIVE,
     "description": "WhatsApp sticker search and sound sticker maker for Android.", "inLanguage": "en", "publisher": AUTHOR},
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
<p class="byline">Version {VERSION}, updated <time datetime="{UPDATED}">{UPDATED_TEXT}</time>.</p>
<div class="prose"><p>Sticker Search is a free Android app that makes your WhatsApp stickers searchable and lets you make sound stickers. Here is everything it does, with a guide for each part.</p></div>
<div class="index" style="margin-block:var(--space-xl) var(--space-3xl)">{index_rows}{"".join(f'<a href="{BASE}{p}">{stk(s, "", 56)}<div><strong>{n}</strong><span>{line}</span></div></a>' for p, n, line, s in PROJECT)}</div>
<h2 style="margin-bottom:var(--space-xl)">The app, screen by screen</h2>
<div class="gallery">{gallery}</div>
<div class="prose" style="margin-top:var(--space-2xl)">
<h2>At a glance</h2>
<div class="table-wrap"><table>
<tr><th>What</th><th>Detail</th></tr>
<tr><td>Search by</td><td>Text on the sticker (English and Hindi), what it shows, who is in it, your tags, the description a sticker's maker typed in WhatsApp, and pack names</td></tr>
<tr><td>Sound stickers</td><td>Finds the ones you have; makes new ones from a photo or sticker with a recording, an audio file or a video's sound; up to 10 s, or 5 s for an animated sticker</td></tr>
<tr><td>Ways in</td><td>Find sticker in the text-selection menu, Share, a round button above the keyboard, the Sticker Search keyboard</td></tr>
<tr><td>Animated stickers</td><td>Fitted to 512 × 512, under 500 KB, frames of at least 8 ms and loops of at most 10 s before sending; originals never changed</td></tr>
<tr><td>Library</td><td>Groups: People, Kids, Characters, Animals, Food, Emoji, Words, Things, Animated, Sound; tags; WhatsApp packs; Saved</td></tr>
<tr><td>Privacy</td><td>No internet permission, no account, no ads, no analytics</td></tr>
<tr><td>Needs</td><td>Android 10 or newer, about 150 MB; WhatsApp or WhatsApp Business</td></tr>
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

search_body = article(
    "search-whatsapp-stickers/", "Search WhatsApp stickers",
    "How to search your WhatsApp stickers",
    f"""<div class="answer"><strong>The short answer</strong>WhatsApp has no search for the stickers you have. Sticker Search adds one: it reads every sticker in WhatsApp's sticker folder on your phone, so you can type the words on a sticker, describe its picture or pick a face, and send it from the chat.</div>
<p>WhatsApp keeps every sticker you send and receive, but finding one means scrolling through recents and favourites. Here is how to make them searchable, and the ways you can search.</p>""",
    f"""<h2>Set it up once</h2>
<ol class="steps">{"".join(f"<li>{s}</li>" for s in search_steps)}</ol>
<figure>{screen("search-in-chat", "The sticker sheet open over a WhatsApp chat with results for birthday")}<figcaption>Search birthday from inside a chat.</figcaption></figure>
<h2>Three ways to search</h2>
<div class="table-wrap"><table>
<tr><th>Search by</th><th>Type something like</th><th>Guide</th></tr>
<tr><td>The words on it</td><td><code>good night</code>, <code>happy birthday</code>, <code>kya baat</code></td><td><a href="{BASE}search-stickers-by-text/">Search by text</a></td></tr>
<tr><td>What it shows</td><td><code>crying cat</code>, <code>chai</code>, <code>thumbs up</code></td><td><a href="{BASE}find-stickers-by-picture/">Search by picture</a></td></tr>
<tr><td>Who is in it</td><td>tap a face, or a name you gave it</td><td><a href="{BASE}find-stickers-by-face/">Search by face</a></td></tr>
</table></div>
<p>Word matches always come first, because they are exact; picture matches follow. Your tags, the description a sticker's maker typed in WhatsApp, and sticker pack names are searchable as well.</p>
<h2>Which stickers it finds</h2>
<p>Every sticker you have sent or received is saved by WhatsApp in its sticker folder, and that is the folder Sticker Search reads, read-only. It can also add WhatsApp's own sticker packs and mark the stickers in your WhatsApp favourites. See <a href="{BASE}whatsapp-sticker-packs-and-favourites/">packs and favourites</a>.</p>
<h2>Shortcut words</h2>
<p>Some words open a whole group instead of searching: <code>all</code>, a group like <code>animals</code>, <code>food</code> or <code>people</code>, <code>gifs</code> for animated stickers, <code>sound</code> or <code>audio</code> for sound stickers, or a friend's name. More in <a href="{BASE}organise-whatsapp-stickers/">organising stickers</a>.</p>
<h2>Questions</h2>
{faq_html([
    ("Will it find stickers my friends sent me?", "Yes. WhatsApp saves every sticker you send or receive in its sticker folder, and Sticker Search reads that folder."),
    ("How long does the first scan take?", "Stickers are read in the background, a few at a time, and only while the phone is cool; since version 0.3 the heavy work waits for charging and idle. You can search the ones already read straight away."),
    ("Does it work with WhatsApp Business?", "Yes, with both WhatsApp and WhatsApp Business."),
])}""",
    screen("words-on-it", "Searching good night finds stickers with those words on them"),
    ["search-stickers-by-text/", "find-stickers-by-picture/", "find-stickers-by-face/", "send-stickers-with-any-keyboard/"],
)
search_ld = [
    article_ld("search-whatsapp-stickers/", "How to search your WhatsApp stickers", "Find any WhatsApp sticker by the words on it, what it shows or who is in it, with Sticker Search.", "assets/app/search-in-chat.webp", about=APP_REF),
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
<div class="note"><p>Face data never leaves the phone: the app has no internet permission, and the names you give are stored only in its own storage. See the <a href="{BASE}privacy/">privacy policy</a>.</p></div>""",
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
     "Stickers that carry a short sound. In the chat they show a small speaker; the sound stays off until the sticker is tapped, then plays three times, matching the animation's loops."),
    ("How long can a WhatsApp sticker sound be?",
     "Reports of WhatsApp's beta put it at up to 10 seconds for a sticker made from a photo and 5 seconds for one made from a video. WhatsApp trims a longer sound itself and lets you choose where it starts."),
    ("Why don't I have sound stickers in WhatsApp yet?",
     "WhatsApp is switching the feature on for a few people at a time, starting with beta versions in late 2026. Update WhatsApp; if the sound button is still missing in the sticker editor, it has not reached your account yet."),
    ("Can another app send a WhatsApp sticker with sound?",
     "No. WhatsApp keeps a sticker's sound separately from the sticker file and only lets its own sticker maker attach one. A keyboard or share sheet can only hand WhatsApp the picture. A sound sticker WhatsApp already has keeps its sound when sent, because WhatsApp recognises the file."),
    ("Can I send a sound sticker to a WhatsApp channel?", "No. WhatsApp says stickers with sound can't be sent to channels; they work in personal and group chats."),
    ("How do I make a sound sticker from a song or a voice note?",
     "In WhatsApp's sticker maker choose File and pick the audio file. With Sticker Search you can also trim a song, record your voice or take the sound from any video, then hand both pieces to WhatsApp's maker."),
]
sound_steps_wa = [
    "Open any chat, tap the sticker icon and choose <strong>Create sticker</strong>.",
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
    "Tap <strong>Save to phone</strong>, then follow the taps the app shows in WhatsApp: Create sticker, pick the picture, Add sound, File, pick the sound, Use this sound.",
]

sound_body = article(
    "sound-stickers/", "Sound stickers",
    "How to make WhatsApp sound stickers",
    f"""<div class="answer"><strong>The short answer</strong>In a WhatsApp chat, open stickers, tap <strong>Create sticker</strong>, pick a photo or video, tap the sound button and record, pick a file or keep the video's sound, then <strong>Use this sound</strong>. Sounds can be up to 10 seconds on a photo sticker and 5 on an animated one. Sticker Search helps you frame the picture, cut the right part of a song and keep every sound sticker you make.</div>
<p>WhatsApp stickers can now play sound. A sound sticker looks like any other sticker with a small speaker on it; tap it and it plays your voice, a laugh, a line from a song or a sound effect. Here is how to make one, the limits, and why some ways of making them don't work.</p>
<nav class="toc" aria-label="On this page"><strong>On this page</strong><ol>
<li><a href="#what">What a sound sticker is</a></li><li><a href="#whatsapp">Make one in WhatsApp</a></li>
<li><a href="#sticker-search">Make one with Sticker Search</a></li><li><a href="#yours">Find the ones you have</a></li>
<li><a href="#limits">Limits and rules</a></li><li><a href="#apps">Why other apps can't add sound</a></li>
<li><a href="#faq">Questions</a></li><li><a href="#sources">Sources</a></li></ol></nav>""",
    f"""<h2 id="what">What a WhatsApp sound sticker is</h2>
<p>An ordinary sticker plus a short sound clip. The person who gets it sees a small audio icon; the sound is muted until they tap it, and then it plays three times, matching the sticker's three animation loops. Sticker and sound are both end-to-end encrypted.</p>
<p>WhatsApp first tested sound stickers in Android beta 2.26.41.3 in October 2026 and began rolling them out with Android beta 2.26.47.1 and iOS beta 26.46.10.70 in late November 2026, a few accounts at a time.</p>
<h2 id="whatsapp">How to make a sound sticker in WhatsApp</h2>
<ol class="steps">{"".join(f"<li>{s}</li>" for s in sound_steps_wa)}</ol>
<div class="note"><p><strong>No sound button?</strong> The feature is still reaching people gradually. Update WhatsApp; if the editor still has no sound button, it hasn't been switched on for your account yet.</p></div>
<h2 id="sticker-search">How to make a sound sticker with Sticker Search</h2>
<p>WhatsApp's maker is quick for a voice note, but it is hard to frame a photo nicely, cut the right second out of a song, or reuse a sticker you already love. Sticker Search does that part, free and offline, and keeps every sound sticker you make.</p>
<figure>{screen("maker", "Making a sound sticker in Sticker Search: a round photo sticker and a sound trimmed on its wave")}<figcaption>Frame the picture, trim the sound, hear it as WhatsApp will play it.</figcaption></figure>
<ol class="steps">{"".join(f"<li>{s}</li>" for s in sound_steps_ss)}</ol>
<p>Animated stickers are saved as a short video with the sound inside, which WhatsApp's maker turns into a moving sticker and keeps as its <strong>Original sound</strong>. You can also share any sound sticker you make as a video that plays with sound in any app, share just the sound, rename or delete it.</p>
<figure>{screen("sounds-tab", "The Sounds tab, with sound stickers made in the app")}<figcaption>Everything you make stays in the Sounds tab.</figcaption></figure>
<h2 id="yours">Find the sound stickers you already have</h2>
<p>Sound stickers people send you are marked with a speaker in Sticker Search and gathered in a <strong>Sound</strong> group: type <code>sound</code>, <code>audio</code> or <code>voice</code> to open it. The app sends them exactly as they are, so WhatsApp can put their sound back on.</p>
<h2 id="limits">Limits and rules</h2>
<div class="table-wrap"><table>
<tr><th>Rule</th><th>Detail</th></tr>
<tr><td>Sound length</td><td>Up to 10 s on a photo sticker, 5 s on one made from a video (from reports of WhatsApp's beta). WhatsApp trims longer sounds and lets you pick the start.</td></tr>
<tr><td>Sound sources</td><td>Recording, any audio file the phone can play, a video's original sound, or WhatsApp's sounds and effects.</td></tr>
<tr><td>Playback</td><td>Muted until tapped, then three times.</td></tr>
<tr><td>Where it can go</td><td>Personal and group chats. Not channels.</td></tr>
<tr><td>Saving</td><td>Sound stickers you make, send or favourite stay in your WhatsApp stickers with their sound.</td></tr>
</table></div>
<h2 id="apps">Why other sticker apps can't add sound</h2>
<p>Reading WhatsApp 2.26.46's code shows how sound stickers are built. The sticker file only carries a fingerprint of its sound (a <code>sound-sha256</code> entry in its metadata); the sound itself is stored separately, inside WhatsApp's private storage, and travels as a second attachment. WhatsApp looks the sound up by the sticker's own fingerprint when it sends it.</p>
<p>No outside route can supply that sound: a keyboard can only hand WhatsApp an image, third-party sticker packs have no place for audio, and WhatsApp's send-sticker command takes a single image from approved apps only. That is why every real sound sticker passes through WhatsApp's own sticker maker, and why Sticker Search prepares the picture and the sound for it rather than pretending to send one directly.</p>
<p>There is one useful exception: a sound sticker WhatsApp already has keeps its sound when it is sent again untouched. The full research is in the project's <a href="{REPO}/blob/main/docs/SOUND-STICKERS.md">sound sticker notes</a>.</p>
<h2 id="faq">Questions about WhatsApp sound stickers</h2>
{faq_html(SOUND_FAQ)}
<h2 id="sources">Sources</h2>
<ul>
<li>WABetaInfo, <a href="https://wabetainfo.com/whatsapp-is-rolling-out-new-sound-sticker-messages-on-android/">sound sticker messages on Android</a> and <a href="https://wabetainfo.com/whatsapp-is-rolling-out-sticker-messages-with-audio-on-ios/">on iOS</a>, November 2026</li>
<li>Android Authority, <a href="https://www.androidauthority.com/whatsapp-sound-stickers-apk-teardown-3724247/">APK teardown of WhatsApp 2.26.41.11</a>, October 2026</li>
<li>WhatsApp 2.26.46.82 for Android, read on a Galaxy S25</li>
</ul>""",
    screen("sound-group", "The Sound group, listing the sound stickers from your chats"),
    ["fix-frozen-animated-stickers/", "send-stickers-with-any-keyboard/", "search-stickers-by-text/", "faq/"],
    close_band("Make your first sound sticker", "Sticker Search is free, open source and works offline on Android 10 and newer.", ("speaker", "micLoud", "aaah", "kyaBaat")),
)
sound_ld = [
    article_ld("sound-stickers/", "How to make WhatsApp sound stickers", "How to make a WhatsApp sticker with sound, the 10 s and 5 s limits, and why other apps can't add sound.", "assets/app/maker.webp", "Article", APP_REF),
    crumbs_ld([("", "Home"), ("sound-stickers/", "Sound stickers")]),
]

# ------------------------------------------------------------------------------------------
# Guide: sending with any keyboard
# ------------------------------------------------------------------------------------------

keyboard_body = article(
    "send-stickers-with-any-keyboard/", "Send with any keyboard",
    "Send stickers in WhatsApp with any keyboard",
    f"""<div class="answer"><strong>The short answer</strong>Type a word in a WhatsApp chat, select it and choose <strong>Find sticker</strong> from the menu that pops up (it may be under ⋮). Matching stickers slide up over the chat, and the one you tap replaces the word. It works with Gboard, Samsung Keyboard, SwiftKey or any other keyboard.</div>
<p>Most sticker apps ask you to switch to their keyboard. Sticker Search doesn't: it adds itself to Android's text-selection menu, so you keep typing on the keyboard you like.</p>""",
    f"""<h2>Four ways in</h2>
<div class="table-wrap"><table>
<tr><th>Way in</th><th>How</th><th>Needs</th></tr>
<tr><td><strong>Find sticker</strong></td><td>Select a word you typed, choose Find sticker from the text menu</td><td>Nothing</td></tr>
<tr><td><strong>Share</strong></td><td>Share a word to Sticker Search, if Find sticker isn't in the menu</td><td>Nothing</td></tr>
<tr><td><strong>The round button</strong></td><td>A small button above your keyboard in WhatsApp opens your stickers</td><td>The helper switch</td></tr>
<tr><td><strong>The Sticker Search keyboard</strong></td><td>Switch to it with the globe key and pick</td><td>The keyboard switch</td></tr>
</table></div>
<p>Each one can be switched off by itself in Settings, under <strong>Ways to open your stickers</strong>.</p>
<figure>{screen("search-in-chat", "The sticker sheet floating over a WhatsApp chat")}<figcaption>The sheet floats over the chat; the app doesn't come to the front.</figcaption></figure>
<h2>Send with one tap (optional)</h2>
<p>Out of the box, the sticker you pick is copied and you paste it. To have it go straight into the chat, turn on two switches in the <strong>Send with one tap</strong> card at the top of the app:</p>
<ol class="steps">
<li><strong>The sticker keyboard.</strong> You never type on it. Android only lets a keyboard put a picture into another app's message box.</li>
<li><strong>The helper</strong> (Accessibility, Installed apps, Sticker Search button). Android only lets an accessibility service switch keyboards for you, so it hops to the sticker keyboard for an instant, puts the sticker in and switches back.</li>
</ol>
<h3>Helper switch greyed out?</h3>
<p>Android blocks accessibility for apps installed outside the Play Store until you allow it. Tap the greyed-out switch once and OK the "Restricted setting" message, open the app's <strong>App info</strong>, tap ⋮, choose <strong>Allow restricted settings</strong>, then try the switch again. The app's <strong>Greyed out?</strong> button walks you through it.</p>
<h2>Keep your keyboard up after sending</h2>
<p>With the sheet set to open "ready to type", your own keyboard stays up while you search and comes back after a sticker is sent, so you can keep chatting.</p>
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
    ["sound-stickers/", "send-stickers-with-any-keyboard/", "how-it-works/", "faq/"],
    close_band("Send animated stickers that move", "Sticker Search fits every sticker to WhatsApp's rules before it goes out. Free, offline, open source.", ("catParty", "faceLaugh", "fire", "okBye")),
)
frozen_ld = [
    article_ld("fix-frozen-animated-stickers/", "Why WhatsApp animated stickers arrive frozen, and the fix", "The 512 × 512, 500 KB, 8 ms and 10 s rules WhatsApp applies to stickers from other apps, and how to fit stickers to them.", "assets/app/animated.webp", about=APP_REF),
    crumbs_ld([("", "Home"), ("fix-frozen-animated-stickers/", "Frozen animated stickers")]),
]

# ------------------------------------------------------------------------------------------
# Guide: packs and favourites
# ------------------------------------------------------------------------------------------

packs_body = article(
    "whatsapp-sticker-packs-and-favourites/", "Packs and favourites",
    "Where WhatsApp keeps your stickers, and keeping favourites",
    f"""<div class="answer"><strong>The short answer</strong>On Android, WhatsApp saves every sticker you send or receive in <code>Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Stickers</code>. Stickers from packs you added are in <code>Media/WhatsApp Backup Excluded Stickers</code>. WhatsApp deletes a sticker's file along with its chat, even a favourite; Sticker Search keeps its own copy of every sticker WhatsApp has saved, so favourites survive.</div>
<p>Sticker Search starts with the chat sticker folder. Two more folders bring in the rest of your stickers.</p>""",
    f"""<h2>WhatsApp's sticker folders on Android</h2>
<div class="table-wrap"><table>
<tr><th>Folder</th><th>What is in it</th><th>In Sticker Search</th></tr>
<tr><td><code>Media/WhatsApp Stickers</code></td><td>Every sticker sent or received in your chats</td><td>Chosen when you set up</td></tr>
<tr><td><code>Media/WhatsApp Backup Excluded Stickers</code></td><td>Stickers from packs you added in WhatsApp's sticker shop</td><td>A "WhatsApp packs" group</td></tr>
<tr><td><code>Backups/Stickers</code></td><td>Locked copies of the stickers in WhatsApp's own collection; only their names can be read</td><td>A "Saved" group</td></tr>
</table></div>
<p>For WhatsApp Business the same folders are under <code>com.whatsapp.w4b</code>. Once your chat stickers are in, the app shows a <strong>Bring in the rest of your stickers</strong> card with an <strong>Add</strong> button for each of the other two; they are always in Settings under <strong>Your stickers</strong> too.</p>
<h2>WhatsApp's own sticker packs</h2>
<p>Add the packs folder and the stickers from packs you downloaded in WhatsApp join the rest, searchable by their words, pictures and pack names. Packs in WhatsApp's newer animation format can't be sent as stickers by another app, so those are left out.</p>
<h2>Which stickers WhatsApp has saved</h2>
<p>WhatsApp keeps its list of favourites to itself, but its backup folder names every sticker in its collection by a fingerprint of the file: favourites, recent ones and ones you made. Sticker Search reads only those names, fingerprints your stickers the same way, and gathers the matches in a <strong>Saved</strong> group. <strong>Show</strong> in Settings can narrow everything to just those.</p>
<h2>Keep favourites after a chat is deleted</h2>
<p>Delete a chat and WhatsApp deletes the sticker files that came with it, favourite or not. With the backup folder added, Sticker Search keeps its own copy of every sticker WhatsApp has saved while the file still exists, and uses it once the file is gone. The copy is dropped when WhatsApp no longer has the sticker saved.</p>
<div class="note"><p>A favourite that has never been sent or received exists only inside WhatsApp, so it can't be read. Send it once, to yourself for instance, and it shows up and stays. One saved in the last day or so may not be in WhatsApp's backup list yet.</p></div>""",
    screen("settings", "Settings listing the WhatsApp sticker folders the app reads"),
    ["organise-whatsapp-stickers/", "search-whatsapp-stickers/", "privacy/", "faq/"],
)
packs_ld = [
    article_ld("whatsapp-sticker-packs-and-favourites/", "Where WhatsApp keeps your stickers, and keeping favourites", "WhatsApp's sticker folders on Android, searching WhatsApp sticker packs, and keeping favourite stickers after a chat is deleted.", "assets/app/settings.webp", about=APP_REF),
    crumbs_ld([("", "Home"), ("whatsapp-sticker-packs-and-favourites/", "Packs and favourites")]),
]

# ------------------------------------------------------------------------------------------
# Guide: organising
# ------------------------------------------------------------------------------------------

organise_body = article(
    "organise-whatsapp-stickers/", "Organise stickers",
    "Organise WhatsApp stickers without sorting them",
    f"""<div class="answer"><strong>The short answer</strong>Sticker Search sorts your WhatsApp stickers into groups by itself (People, Kids, Characters, Animals, Food, Emoji, Words, Things, Animated, Sound), gathers people by face, and lets you add your own tags to one sticker or many at once. Type a group's name to open it.</div>
<p>Nobody wants to sort a thousand stickers by hand. Here is what the app does for you, and the bits you can add.</p>""",
    f"""<h2>Groups that make themselves</h2>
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
<p>In Settings you can choose whether the sheet over a chat opens ready to type or ready to browse, how big stickers are, whether the row of faces shows, and whether animations play while you browse.</p>""",
    screen("groups", "Stickers in the Animals group"),
    ["find-stickers-by-face/", "find-stickers-by-picture/", "whatsapp-sticker-packs-and-favourites/", "search-whatsapp-stickers/"],
)
organise_ld = [
    article_ld("organise-whatsapp-stickers/", "Organise WhatsApp stickers without sorting them", "Automatic sticker groups, tags and shortcut words for your WhatsApp stickers.", "assets/app/groups.webp", about=APP_REF),
    crumbs_ld([("", "Home"), ("organise-whatsapp-stickers/", "Organise stickers")]),
]

# ------------------------------------------------------------------------------------------
# Download
# ------------------------------------------------------------------------------------------

download_body = article(
    "download/", "Download",
    "Download Sticker Search for Android",
    f"""<div class="answer"><strong>The short answer</strong>Download <a href="{APK64}">StickerSearch-{VERSION}-arm64.apk</a> (almost every phone from the last few years) or <a href="{APK32}">StickerSearch-{VERSION}-arm32.apk</a> (older 32-bit phones), open it on the phone and allow the install. It needs Android 10 or newer and is free.</div>
<div class="actions" style="margin-bottom:var(--space-xl)"><a class="btn btn--primary" href="{APK64}">{ICON["download"]} Download {VERSION} (arm64)</a><a class="btn" href="{APK32}">Older phones (arm32)</a></div>""",
    f"""<h2>Which file</h2>
<div class="table-wrap"><table>
<tr><th>File</th><th>For</th></tr>
<tr><td><a href="{APK64}"><code>StickerSearch-{VERSION}-arm64.apk</code></a></td><td>Almost every phone from the last few years</td></tr>
<tr><td><a href="{APK32}"><code>StickerSearch-{VERSION}-arm32.apk</code></a></td><td>Older 32-bit phones</td></tr>
</table></div>
<p>Each file is about 150 MB because the AI models are inside it. That is what lets everything run offline. Older versions and the release notes are on the <a href="{REPO}/releases">GitHub releases page</a>; what changed is on <a href="{BASE}changelog/">What's new</a>.</p>
<h2>Install it</h2>
<ol class="steps">
<li>Download the APK on your phone.</li>
<li>Open it from your notifications or the Downloads app.</li>
<li>Android asks to allow installs from the app you opened it with (your browser or Files). Allow it, go back and tap <strong>Install</strong>.</li>
<li>Open Sticker Search and tap <strong>Choose sticker folder</strong>, then <strong>Use this folder</strong> and <strong>Allow</strong>.</li>
</ol>
<h2>What it needs</h2>
<ul>
<li>Android 10 or newer, and about 150 MB of space.</li>
<li>WhatsApp or WhatsApp Business.</li>
<li>No account and no internet connection. The app has no internet permission at all.</li>
</ul>
<h2>Google Play</h2>
<p>Sticker Search is in closed testing on Google Play. Until it opens to everyone, the APK above is the way to install it.</p>
<h2>Build it yourself</h2>
<p>The whole app is open source. The <a href="{REPO}#build-from-source">build instructions</a> are in the README.</p>""",
    screen("search-in-chat", "Sticker Search finding birthday stickers inside a chat"),
    ["search-whatsapp-stickers/", "sound-stickers/", "changelog/", "privacy/"],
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
<p>The manifest removes Android's internet permission, which the ML Kit libraries would otherwise add, so the app cannot reach the network even by accident. See the <a href="{BASE}privacy/">privacy policy</a>.</p>""",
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
    ("Searching", HOME_FAQ[:1] + [
        ("Can I search WhatsApp stickers by the text on them?", "Yes. Sticker Search reads the words on every sticker with on-device text recognition, in English and Hindi, and also matches Hindi typed in Latin letters."),
        ("Can I find a sticker with no words on it?", "Yes. Describe what it shows, like crying cat or thumbs up. An on-device picture model compares your words with every sticker."),
        ("Can I search by who is in a sticker?", "Yes. Stickers made from photos of people are grouped by face. Tap a face, or type a name you gave it."),
        ("Does it find WhatsApp sticker packs and favourites?", "Add WhatsApp's packs folder and its backup folder in Settings; pack stickers get their own group, and stickers WhatsApp has saved get a Saved group."),
    ]),
    ("Sound stickers", [
        HOME_FAQ[1],
        SOUND_FAQ[1], SOUND_FAQ[3], SOUND_FAQ[2],
    ]),
    ("Sending", [
        HOME_FAQ[3],
        ("Why do my animated stickers arrive frozen?", FROZEN_FAQ[0][1] + " Sticker Search fits each sticker to WhatsApp's rules before sending."),
        ("Do I have to turn on the keyboard and accessibility service?", "No. Both are optional. Without them the sticker you pick is copied for you to paste; with them it goes straight into the chat."),
        ("The accessibility switch is greyed out. What do I do?", "Tap it once and OK the Restricted setting message, open the app's App info, tap the three dots, choose Allow restricted settings, then try again."),
    ]),
    ("Privacy and the app", [
        HOME_FAQ[2],
        ("Why is the app about 150 MB?", "The AI models for reading text, recognising pictures and grouping faces are inside it, so everything works offline."),
        ("Which phones does it run on?", "Android 10 and newer, on arm64 or older arm32 phones. There is no iPhone version."),
        ("Is it on Google Play?", "It is in closed testing on Google Play. Until it opens to everyone, download the APK from this site or GitHub."),
    ]),
]
faq_body = f"""<article class="doc"><div class="wrap">
{crumbs_html([("", "Home"), ("faq/", "FAQ")])}
<h1>Questions and answers</h1>
<p class="byline">Updated <time datetime="{UPDATED}">{UPDATED_TEXT}</time>. Missing something? <a href="{REPO}/discussions">Ask on GitHub</a>.</p>
{"".join(f'<h2 style="font-size:var(--text-xl);margin:var(--space-2xl) 0 var(--space-md)">{g}</h2>{faq_html(qs)}' for g, qs in ALL_FAQ)}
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
    out, in_list = [], False
    for line in (ROOT / "CHANGELOG.md").read_text(encoding="utf-8").splitlines():
        if line.startswith("## "):
            if in_list:
                out.append("</ul>")
                in_list = False
            out.append(f"<h2>{md_inline(line[3:])}</h2>")
        elif line.startswith("- "):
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
    f"""<div class="answer"><strong>Latest: version {VERSION}</strong>Sound stickers: make your own from a photo or sticker with your voice, a song or a video's sound, and find WhatsApp's sound stickers in search.</div>""",
    changelog_html(),
    screen("sounds-tab", "The Sounds tab, new in version 0.4"),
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
    f"""<p class="byline" style="margin-top:0">Effective <time datetime="{UPDATED}">{UPDATED_TEXT}</time>, for Sticker Search for Android, version {VERSION} and later.</p>
<div class="answer"><strong>In short</strong>Sticker Search does not collect, transmit or share any data. Everything it does happens on your phone, and the app has no internet permission, so it has no way to send anything anywhere.</div>""",
    f"""<h2>What the app reads, and why</h2>
<div class="table-wrap"><table>
<tr><th>What</th><th>Why</th><th>Where it stays</th></tr>
<tr><td>The sticker folders you choose</td><td>To read the text on your stickers, work out what they show and group them by face, so you can search them. Access is read-only, through Android's folder picker.</td><td>An index in the app's private storage on your phone</td></tr>
<tr><td>Photos, audio files and videos you pick</td><td>Only the ones you choose with Android's own pickers, to make a sound sticker.</td><td>The app's private storage</td></tr>
<tr><td>The microphone</td><td>Only while you record a sound for a sticker, and only if you allow it.</td><td>The app's private storage, once you save the recording</td></tr>
<tr><td>Your tags, names you give to faces, searches and settings</td><td>To make search work the way you set it up.</td><td>The app's private storage</td></tr>
</table></div>
<p>Text recognition, picture search and face grouping use models built into the app and run on the phone. Nothing is uploaded, and there is no account, analytics, advertising or crash reporting.</p>
<h2>Files the app writes to your phone</h2>
<p>Only when you tap <strong>Save to phone</strong> or <strong>Share</strong> on a sound sticker, the app saves its picture, sound or video in your phone's Pictures, Download or Movies folders (in a "Sticker Search" folder), or hands it to the app you choose to share with. It never changes or deletes the files in your sticker folders.</p>
<h2>Optional keyboard and accessibility service</h2>
<p>Sticker Search includes an optional keyboard and an optional accessibility service, the "Sticker Search button", used only for one-tap sending. The keyboard is never used for typing and records nothing. The accessibility service checks which app and which keyboard are on screen in order to put the sticker you picked into the chat and to show the round button above your keyboard; it does not read your messages or what you type, and collects and shares nothing. Both are off until you turn them on, and can be turned off at any time in Android's settings.</p>
<h2>This website</h2>
<p>This site is hosted on GitHub Pages and loads its fonts from Google Fonts. It sets no cookies and has no analytics; GitHub and Google may log requests as their own policies describe.</p>
<h2>Children</h2>
<p>The app is not directed at children and collects no personal information from anyone.</p>
<h2>Deleting your data</h2>
<p>Everything the app keeps is in its own storage. Clearing the app's storage in Android's settings, or uninstalling it, deletes it all. Files you chose to save to your phone stay until you delete them.</p>
<h2>Changes and contact</h2>
<p>Any change to this policy will be published on this page and in the project's <a href="{REPO}">source code</a>. Questions: open an issue on <a href="{REPO}/issues">GitHub</a>.</p>""",
    screen("privacy", "Sticker Search privacy settings: everything stays on the phone and the app has no internet access"),
    ["how-it-works/", "send-stickers-with-any-keyboard/", "download/", "faq/"],
)
privacy_ld = [
    article_ld("privacy/", "Sticker Search privacy policy", "Sticker Search collects and shares no data. Everything runs on your phone, and the app has no internet permission, so nothing can leave it.", "assets/app/privacy.webp", "WebPage", APP_REF),
    crumbs_ld([("", "Home"), ("privacy/", "Privacy policy")]),
]

# ------------------------------------------------------------------------------------------
# Write everything
# ------------------------------------------------------------------------------------------

page("", "Sticker Search: Find WhatsApp Stickers & Make Sound Stickers",
     "Find any WhatsApp sticker by the words on it, what it shows or who's in it, and make sound stickers with your voice or a song. Free, offline, open source.",
     home_body, home_ld)
page("features/", "Sticker Search Features: Find and Make WhatsApp Stickers",
     "Every Sticker Search feature: text, picture and face search, sound sticker maker, any-keyboard sending, animated sticker fixing, packs, favourites and privacy.",
     features_body, features_ld, current="features/")
page("search-whatsapp-stickers/", "How to Search Your WhatsApp Stickers (Text, Picture or Face)",
     "WhatsApp can't search the stickers you have. Here's how to find any of them by the words on it, what it shows or who is in it, right from the chat.",
     search_body, search_ld, og_type="article")
page("search-stickers-by-text/", "Search WhatsApp Stickers by Text, in English and Hindi",
     "Find WhatsApp stickers by the words on them. On-device text recognition reads English and Hindi lettering, and kya baat finds क्या बात.",
     text_body, text_ld, og_type="article")
page("find-stickers-by-picture/", "Find a WhatsApp Sticker by Describing It (crying cat, chai)",
     "Search WhatsApp stickers with no words on them by describing the picture. On-device AI (MobileCLIP) matches crying cat or thumbs up, no tagging.",
     picture_body, picture_ld, og_type="article")
page("find-stickers-by-face/", "Find Every WhatsApp Sticker a Friend Is In (Search by Face)",
     "Group your WhatsApp stickers by who is in them with on-device face recognition. Tap a face or type a name to see all their stickers.",
     face_body, face_ld, og_type="article")
page("sound-stickers/", "How to Make WhatsApp Sound Stickers (Stickers With Audio)",
     "WhatsApp stickers can now play sound. How to make a sticker with audio, the 10 s and 5 s limits, why other apps can't add sound, and a free maker.",
     sound_body, sound_ld, current="sound-stickers/", og_type="article")
page("send-stickers-with-any-keyboard/", "Send WhatsApp Stickers With Any Keyboard (Gboard, SwiftKey)",
     "Select a word in WhatsApp and choose Find sticker: send stickers with the keyboard you already use, plus optional one-tap sending.",
     keyboard_body, keyboard_ld, og_type="article")
page("fix-frozen-animated-stickers/", "Why WhatsApp Animated Stickers Arrive Frozen (and the Fix)",
     "Animated stickers from other apps arrive as a still picture, or WhatsApp won't send them. The 512×512, 500 KB, 8 ms and 10 s rules, and the fix.",
     frozen_body, frozen_ld, og_type="article")
page("whatsapp-sticker-packs-and-favourites/", "Where WhatsApp Stores Stickers on Android (and Favourites)",
     "WhatsApp's sticker folders on Android, searching WhatsApp sticker packs, and keeping favourite stickers after the chat they came from is deleted.",
     packs_body, packs_ld, og_type="article")
page("organise-whatsapp-stickers/", "Organise WhatsApp Stickers Automatically: Groups and Tags",
     "Sticker Search sorts WhatsApp stickers into groups by itself (Animals, Food, People, Animated, Sound), with your own tags and shortcut words.",
     organise_body, organise_ld, og_type="article")
page("download/", "Download Sticker Search for Android (Free APK)",
     f"Download Sticker Search {VERSION} for Android 10+: the free WhatsApp sticker search and sound sticker maker. arm64 and arm32 APKs, and how to install.",
     download_body, download_ld)
page("how-it-works/", "How Sticker Search Works: On-Device OCR, CLIP and Faces",
     "How Sticker Search reads, sees and groups WhatsApp stickers on the phone: ML Kit OCR, MobileCLIP, SFace, SQLite and WhatsApp's sticker rules.",
     how_body, how_ld, current="how-it-works/", og_type="article")
page("faq/", "FAQ: Searching WhatsApp Stickers and Making Sound Stickers",
     "Answers about searching WhatsApp stickers, making sound stickers, fixing frozen animated stickers, keyboards, privacy and installing the app.",
     faq_body, faq_ld, current="faq/")
page("changelog/", "What's New in Sticker Search (Changelog)",
     "Release notes for every version of Sticker Search, the free WhatsApp sticker search and sound sticker maker for Android, newest first.",
     changelog_body, changelog_ld)
page("privacy/", "Privacy Policy – Sticker Search",
     "Sticker Search collects and shares no data. Everything runs on your phone, and the app has no internet permission, so nothing can leave it.",
     privacy_body, privacy_ld)

page("404.html", "Page not found – Sticker Search", "This page doesn't exist. Find WhatsApp stickers and make sound stickers with Sticker Search.",
     f"""<section class="section"><div class="wrap"><h1>That page isn't here</h1><div class="prose" style="margin-top:var(--space-lg)"><p>Try the <a href="{BASE}">home page</a>, <a href="{BASE}features/">every feature</a>, the <a href="{BASE}sound-stickers/">sound sticker guide</a> or <a href="{BASE}download/">download the app</a>.</p></div></div></section>""",
     index=False)

# ---- crawl files ----
(SITE / "sitemap.xml").write_text(
    '<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n'
    + "".join(f"  <url><loc>{LIVE}{p}</loc><lastmod>{UPDATED}</lastmod></url>\n" for p in BUILT)
    + "</urlset>\n",
    encoding="utf-8",
)
# robots.txt only counts at a host's root; this copy documents the intent and lists the sitemap.
(SITE / "robots.txt").write_text(
    "User-agent: *\nAllow: /\n\n"
    "# AI search crawlers are welcome to read and cite these pages.\n"
    "User-agent: OAI-SearchBot\nAllow: /\n\nUser-agent: Claude-SearchBot\nAllow: /\n\nUser-agent: PerplexityBot\nAllow: /\n\n"
    f"Sitemap: {LIVE}sitemap.xml\n",
    encoding="utf-8",
)
# A plain summary for AI assistants (llms.txt); search engines ignore it.
llms = [f"# Sticker Search\n\n> {app_ld['description']}\n",
        f"Free, MIT-licensed Android app (Android 10+), version {VERSION}. No internet permission; everything runs on the phone. Not affiliated with WhatsApp or Meta.\n",
        "## Guides\n"]
llms += [f"- [{n}]({LIVE}{p}): {line}" for p, n, line, _, _ in FEATURES]
llms += ["\n## Project\n"] + [f"- [{n}]({LIVE}{p}): {line}" for p, n, line, _ in PROJECT]
llms += [f"- [Source code]({REPO}): Kotlin, on GitHub", f"- [Sound sticker research]({REPO}/blob/main/docs/SOUND-STICKERS.md): how WhatsApp stores sticker sounds"]
(SITE / "llms.txt").write_text("\n".join(llms) + "\n", encoding="utf-8")
(SITE / "manifest.webmanifest").write_text(json.dumps({
    "name": "Sticker Search", "short_name": "Sticker Search", "start_url": "./", "display": "browser",
    "background_color": "#F5EEE0", "theme_color": "#F5EEE0",
    "icons": [{"src": "assets/icon-192.png", "sizes": "192x192", "type": "image/png"}, {"src": "assets/icon-512.png", "sizes": "512x512", "type": "image/png"}],
}, indent=1), encoding="utf-8")
(SITE / f"{INDEXNOW_KEY}.txt").write_text(INDEXNOW_KEY, encoding="utf-8")
# Proves to Google Search Console that this site is ours; must stay for the property to stay verified.
(SITE / "googled5d37e0bdf84eec1.html").write_text("google-site-verification: googled5d37e0bdf84eec1.html", encoding="utf-8")
# Serve the files as they are, without Jekyll.
(SITE / ".nojekyll").write_text("", encoding="utf-8")
# The old screenshots and panorama are replaced by the screens in assets/app.
print("built", len(BUILT), "indexable pages")
