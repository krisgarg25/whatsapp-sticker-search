"""
Builds the Sticker Search website (GitHub Pages) into site/.

Every page shares one header, footer and stylesheet; each has its own title, description,
canonical URL, social-share tags and structured data, so search engines and link previews
describe it properly. Run from the repository root:

    python tools/build_site.py
"""
import json
import os
from pathlib import Path

SITE = Path(__file__).resolve().parent.parent / "site"
# SITE_BASE lets the pages be previewed locally; the default is where GitHub Pages serves them.
BASE = os.environ.get("SITE_BASE", "https://krisgarg25.github.io/whatsapp-sticker-search/")
REPO = "https://github.com/krisgarg25/whatsapp-sticker-search"
VERSION = "0.4"
UPDATED = "2026-12-02"
APK64 = f"{REPO}/releases/download/v{VERSION}/StickerSearch-{VERSION}-arm64.apk"
APK32 = f"{REPO}/releases/download/v{VERSION}/StickerSearch-{VERSION}-arm32.apk"
RELEASES = f"{REPO}/releases/latest"
DOWNLOAD_ICON = '<svg viewBox="0 0 24 24" aria-hidden="true"><path fill="currentColor" d="M19 9h-4V3H9v6H5l7 7 7-7zM5 18v2h14v-2H5z"/></svg>'
GITHUB_ICON = '<svg viewBox="0 0 24 24" aria-hidden="true"><path fill="currentColor" d="M12 2a10 10 0 0 0-3.16 19.49c.5.09.68-.22.68-.48v-1.7c-2.78.6-3.37-1.34-3.37-1.34-.45-1.16-1.11-1.47-1.11-1.47-.91-.62.07-.6.07-.6 1 .07 1.53 1.03 1.53 1.03.9 1.52 2.34 1.08 2.91.83.09-.65.35-1.09.63-1.34-2.22-.25-4.55-1.11-4.55-4.94 0-1.09.39-1.98 1.03-2.68-.1-.25-.45-1.27.1-2.65 0 0 .84-.27 2.75 1.02a9.6 9.6 0 0 1 5 0c1.91-1.29 2.75-1.02 2.75-1.02.55 1.38.2 2.4.1 2.65.64.7 1.03 1.59 1.03 2.68 0 3.84-2.34 4.68-4.57 4.93.36.31.68.92.68 1.85v2.74c0 .27.18.58.69.48A10 10 0 0 0 12 2z"/></svg>'

NAV = [
    ("", "Home"),
    ("search-whatsapp-stickers/", "Search stickers"),
    ("sound-stickers/", "Sound stickers"),
    ("fix-frozen-animated-stickers/", "Frozen stickers"),
]

ORG = {"@type": "Person", "name": "Kris Garg", "url": "https://github.com/krisgarg25"}


def shot(name, alt, eager=False):
    load = 'fetchpriority="high"' if eager else 'loading="lazy"'
    return (f'<picture><source srcset="{BASE}assets/shots/{name}.webp" type="image/webp">'
            f'<img src="{BASE}assets/shots/{name}.jpg" width="540" height="960" alt="{alt}" {load} decoding="async"></picture>')


def page(path, title, description, body, ld, current="", og_type="website"):
    url = BASE + path
    nav = "".join(
        f'<a href="{BASE}{p}"{" aria-current=page" if p == current else ""}>{n}</a>' for p, n in NAV
    )
    ld_tags = "".join(
        f'<script type="application/ld+json">{json.dumps(d, ensure_ascii=False, separators=(",", ":"))}</script>' for d in ld
    )
    html = f"""<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>{title}</title>
<meta name="description" content="{description}">
<link rel="canonical" href="{url}">
<meta name="robots" content="index, follow, max-image-preview:large">
<meta name="theme-color" content="#1F7A6D">
<meta name="author" content="Kris Garg">
<meta property="og:type" content="{og_type}">
<meta property="og:site_name" content="Sticker Search">
<meta property="og:title" content="{title}">
<meta property="og:description" content="{description}">
<meta property="og:url" content="{url}">
<meta property="og:image" content="{BASE}assets/og-image.jpg">
<meta property="og:image:width" content="1280">
<meta property="og:image:height" content="640">
<meta property="og:image:alt" content="Sticker Search: find the right WhatsApp sticker in seconds">
<meta name="twitter:card" content="summary_large_image">
<meta name="twitter:title" content="{title}">
<meta name="twitter:description" content="{description}">
<meta name="twitter:image" content="{BASE}assets/og-image.jpg">
<link rel="icon" href="{BASE}assets/icon.svg" type="image/svg+xml">
<link rel="icon" href="{BASE}assets/icon-32.png" sizes="32x32" type="image/png">
<link rel="apple-touch-icon" href="{BASE}assets/icon-180.png">
<link rel="stylesheet" href="{BASE}assets/style.css">
{ld_tags}
</head>
<body>
<a class="skip" href="#main">Skip to content</a>
<header class="top"><div class="wrap">
<a class="brand" href="{BASE}"><img src="{BASE}assets/icon-192.png" width="34" height="34" alt="">Sticker Search</a>
<nav aria-label="Main">{nav}<a class="cta" href="{RELEASES}">{DOWNLOAD_ICON} Download</a></nav>
</div></header>
<main id="main">
{body}
</main>
<footer><div class="wrap">
<div class="cols">
<div><a class="brand" href="{BASE}"><img src="{BASE}assets/icon-192.png" width="34" height="34" alt="">Sticker Search</a>
<p>A free, open-source WhatsApp sticker finder and sound sticker maker for Android. Everything runs on your phone.</p></div>
<div><h4>Guides</h4><ul>
<li><a href="{BASE}search-whatsapp-stickers/">Search WhatsApp stickers</a></li>
<li><a href="{BASE}sound-stickers/">Make WhatsApp sound stickers</a></li>
<li><a href="{BASE}fix-frozen-animated-stickers/">Fix frozen animated stickers</a></li>
</ul></div>
<div><h4>Project</h4><ul>
<li><a href="{RELEASES}">Download the APK</a></li>
<li><a href="{REPO}">Source code on GitHub</a></li>
<li><a href="{REPO}/issues">Report a problem</a></li>
<li><a href="{BASE}privacy/">Privacy policy</a></li>
</ul></div>
</div>
<p class="fine">Sticker Search is an independent app. It is not affiliated with, sponsored by or endorsed by WhatsApp or Meta. WhatsApp is a trademark of its owner. Code released under the MIT licence.</p>
</div></footer>
</body>
</html>
"""
    out = SITE / path / "index.html" if not path.endswith(".html") else SITE / path
    out.parent.mkdir(parents=True, exist_ok=True)
    out.write_text(html, encoding="utf-8")
    return url


def crumbs(items):
    return {
        "@context": "https://schema.org",
        "@type": "BreadcrumbList",
        "itemListElement": [{"@type": "ListItem", "position": i + 1, "name": n, "item": BASE + p} for i, (p, n) in enumerate(items)],
    }


def faq_ld(qas):
    return {
        "@context": "https://schema.org",
        "@type": "FAQPage",
        "mainEntity": [{"@type": "Question", "name": q, "acceptedAnswer": {"@type": "Answer", "text": a}} for q, a in qas],
    }


def faq_html(qas):
    return '<div class="faq">' + "".join(f"<details><summary>{q}</summary><p>{a}</p></details>" for q, a in qas) + "</div>"


def download_band(title="Get Sticker Search", text="Free and open source, for Android 10 and newer. No account, no ads, no internet permission."):
    return f"""<section><div class="wrap"><div class="band">
<div><h2>{title}</h2><p>{text}</p></div>
<div class="actions"><a class="btn primary" href="{APK64}">{DOWNLOAD_ICON} Download APK ({VERSION})</a></div>
</div></div></section>"""


# ------------------------------------------------------------------------------------------
# Home
# ------------------------------------------------------------------------------------------

HOME_FAQ = [
    ("How do I search my WhatsApp stickers?",
     "Install Sticker Search and choose your WhatsApp sticker folder once. Then, in any chat, type a word, select it and choose Find sticker from the menu. Stickers with that word on them, or that show it, slide up over the chat."),
    ("Can I search WhatsApp stickers by the text on them?",
     "Yes. Sticker Search reads the words on every sticker with on-device text recognition, in English and Hindi, and also matches Hindi typed in Latin letters, the way people chat."),
    ("How do I make a WhatsApp sticker with sound?",
     "Open the Sounds tab, pick a photo or one of your stickers, then record your voice, pick a song or take the sound from a video, and choose the part that plays. Save to phone, then add it in WhatsApp's own sticker maker in a few taps. WhatsApp only lets its own maker attach a sound."),
    ("Why do my animated stickers arrive frozen in WhatsApp?",
     "WhatsApp only plays an animated sticker handed over by another app if it is exactly 512 × 512 pixels and under 500 KB. Sticker Search fits each sticker to those rules before sending, so it arrives moving."),
    ("Is Sticker Search free and private?",
     "Yes. It is free and open source under the MIT licence, with no ads and no account. The app has no internet permission, so your stickers never leave your phone."),
    ("Does it work with my keyboard?",
     "Yes. The Find sticker option comes from Android's text-selection menu, so it works with Gboard, Samsung Keyboard, SwiftKey or any other keyboard."),
    ("Does it work with WhatsApp Business?", "Yes, with both WhatsApp and WhatsApp Business."),
    ("Which phones does it run on?", "Android 10 and newer. It is not available for iPhone."),
]

home_body = f"""
<section class="hero"><div class="wrap">
<div>
<h1>Find the right WhatsApp sticker <span class="tag">in seconds</span></h1>
<p class="lead">Search your WhatsApp stickers by the words on them, by what they show, or by who is in them, and send one without leaving the chat. Make stickers that play sound, too.</p>
<div class="actions">
<a class="btn primary" href="{APK64}">{DOWNLOAD_ICON} Download for Android</a>
<a class="btn ghost" href="{REPO}">{GITHUB_ICON} View on GitHub</a>
</div>
<ul class="facts"><li>Free &amp; open source</li><li>Works offline</li><li>No internet permission</li><li>English &amp; Hindi</li></ul>
</div>
<div class="phones" aria-hidden="true">
{shot("phone-01-search-in-chat", "", True)}{shot("phone-04-stickers-that-talk", "", True)}{shot("phone-03-describe-it", "", True)}
</div>
</div></section>

<section><div class="wrap">
<span class="kicker">What it does</span>
<h2>A WhatsApp sticker finder that reads your stickers for you</h2>
<p class="intro">After a few hundred stickers, finding the one you want means scrolling. Sticker Search reads every sticker you have sent or received in WhatsApp, on your phone, so you can type what you remember about it instead.</p>
<div class="grid">
<div class="card"><div class="ico">🔤</div><h3>Search by the words on it</h3><p>Type <code>good night</code>, <code>happy birthday</code> or <code>kya baat</code>. Text on every sticker is read in English and Hindi, and Hindi also matches the way people type it in Latin letters.</p></div>
<div class="card"><div class="ico">🖼️</div><h3>Search by what it shows</h3><p>Describe it: <code>crying cat</code>, <code>chai</code>, <code>thumbs up</code>. An on-device AI model works out what every sticker shows, so you never tag anything.</p></div>
<div class="card"><div class="ico">🙂</div><h3>Search by face</h3><p>Stickers of people are grouped by who is in them, with on-device face recognition. Name a friend once and find every sticker they are in.</p></div>
<div class="card"><div class="ico">🔊</div><h3>Make sound stickers</h3><p>Turn a photo or any sticker into a sticker that plays your voice, a song or a video's sound when it is tapped. <a href="{BASE}sound-stickers/">How sound stickers work</a>.</p></div>
<div class="card"><div class="ico">💬</div><h3>Right inside the chat</h3><p>Select a word you typed and choose <strong>Find sticker</strong>. Works with the keyboard you already use, and one tap sends.</p></div>
<div class="card"><div class="ico">🎞️</div><h3>Animated stickers that move</h3><p>Stickers are fitted to WhatsApp's 512 × 512, 500 KB rules first, so they never arrive frozen. <a href="{BASE}fix-frozen-animated-stickers/">Why they freeze</a>.</p></div>
<div class="card"><div class="ico">🗂️</div><h3>A library that sorts itself</h3><p>Automatic groups (People, Animals, Food, Emoji, Words, Animated, Sound and more), your own tags, WhatsApp's packs and your saved favourites in one place.</p></div>
<div class="card"><div class="ico">🔒</div><h3>Private by design</h3><p>No internet permission, no account, no ads. Text reading, picture search, face grouping and sound editing all run on your phone.</p></div>
</div>
</div></section>

<section class="alt"><div class="wrap">
<span class="kicker">See it</span>
<h2>Eight screens, one story</h2>
<p class="intro">From searching inside a chat to making a sticker that talks. Scroll sideways.</p>
<div class="strip"><img src="{BASE}assets/panorama.webp" width="2160" height="480" loading="lazy" alt="Sticker Search screens: searching birthday in a chat, finding stickers by text in English and Hindi, describing a crying cat, the sound sticker maker, stickers grouped by face, using your own keyboard, animated stickers that arrive moving, and privacy settings"></div>
<p class="strip-note">The same eight screens are on the app's store listing.</p>
</div></section>

<section><div class="wrap split">
<div>
<span class="kicker">Sound stickers</span>
<h2>Make WhatsApp stickers that talk</h2>
<p>WhatsApp stickers can now play a short sound when they are tapped. Sticker Search finds the sound stickers you already have and helps you make your own.</p>
<ul>
<li><strong>Pick a picture:</strong> a photo, framed into a circle or rounded square with a white outline, or any sticker you already have, animated ones too.</li>
<li><strong>Add a sound:</strong> record your voice, pick a song or audio file, or take the sound from a video.</li>
<li><strong>Choose what plays:</strong> drag across the wave. Up to 10 seconds, or 5 for an animated sticker, the same limits as WhatsApp.</li>
<li><strong>Keep and use it:</strong> play it, share it as a video, or put it into WhatsApp with its sound in a few taps.</li>
</ul>
<p><a class="btn ghost" href="{BASE}sound-stickers/">Read the sound sticker guide</a></p>
</div>
<div class="shot">{shot("phone-04-stickers-that-talk", "The Sticker Search sound sticker maker: a photo framed as a round sticker and a recorded sound trimmed on its wave")}</div>
</div></section>

<section class="alt"><div class="wrap split flip">
<div>
<span class="kicker">In the chat</span>
<h2>Keep your own keyboard</h2>
<p>Type a word in WhatsApp, select it and choose <strong>Find sticker</strong> (it may be under ⋮). Matching stickers slide up over the chat, and the sticker you pick replaces the word.</p>
<ul>
<li><strong>Works with any keyboard:</strong> Gboard, Samsung Keyboard, SwiftKey and the rest.</li>
<li><strong>One-tap sending</strong> with two optional switches; without them the sticker is copied to paste.</li>
<li><strong>Shortcut words:</strong> <code>all</code>, <code>animals</code>, <code>gifs</code>, <code>sound</code> or a friend's name open a whole group.</li>
</ul>
<p><a class="btn ghost" href="{BASE}search-whatsapp-stickers/">How sticker search works</a></p>
</div>
<div class="shot">{shot("phone-06-your-own-keyboard", "Selecting a word in a WhatsApp chat and choosing Find sticker, with your own keyboard still up")}</div>
</div></section>

<section><div class="wrap split">
<div>
<span class="kicker">Privacy</span>
<h2>Nothing leaves your phone</h2>
<p>Sticker Search was built so it could not leak your stickers even if it wanted to: Android's internet permission is removed from the app entirely.</p>
<ul>
<li><strong>On-device AI:</strong> text recognition, picture search and face grouping run on the phone.</li>
<li><strong>Read-only:</strong> the app only reads the sticker folders you choose, and never changes or deletes them.</li>
<li><strong>Microphone only when you record</strong> a sound, and only if you allow it.</li>
<li><strong>Open source:</strong> every line is on <a href="{REPO}">GitHub</a>.</li>
</ul>
<p><a href="{BASE}privacy/">Read the privacy policy</a></p>
</div>
<div class="shot">{shot("phone-08-private", "Sticker Search privacy settings: everything stays on the phone and the app has no internet access")}</div>
</div></section>

<section class="alt"><div class="wrap">
<span class="kicker">Questions</span>
<h2>Frequently asked questions</h2>
{faq_html(HOME_FAQ)}
</div></section>

{download_band()}
"""

home_ld = [
    {
        "@context": "https://schema.org",
        "@type": "SoftwareApplication",
        "name": "Sticker Search",
        "alternateName": ["Sticker Search: Sound Stickers", "WhatsApp sticker search"],
        "description": "Search WhatsApp stickers by the text on them, what they show or who is in them, and make sound stickers. Offline, on-device, open source.",
        "operatingSystem": "Android 10+",
        "applicationCategory": "UtilitiesApplication",
        "applicationSubCategory": "Sticker search and sticker maker",
        "softwareVersion": VERSION,
        "dateModified": UPDATED,
        "url": BASE,
        "downloadUrl": RELEASES,
        "installUrl": APK64,
        "codeRepository": REPO,
        "license": "https://opensource.org/licenses/MIT",
        "isAccessibleForFree": True,
        "offers": {"@type": "Offer", "price": "0", "priceCurrency": "USD"},
        "author": ORG,
        "image": BASE + "assets/icon-512.png",
        "screenshot": [BASE + f"assets/shots/{n}.jpg" for n in [
            "phone-01-search-in-chat", "phone-02-words-on-it", "phone-03-describe-it", "phone-04-stickers-that-talk",
            "phone-05-tap-a-face", "phone-06-your-own-keyboard", "phone-07-animated", "phone-08-private"]],
        "featureList": [
            "Search WhatsApp stickers by the text on them (English and Hindi)",
            "Search stickers by what they show (on-device CLIP)",
            "Group and search stickers by face",
            "Make sound stickers from a photo or sticker with your voice, a song or a video's sound",
            "Find WhatsApp sound stickers in your chats",
            "Find sticker from the text-selection menu, with any keyboard",
            "Fit animated stickers to WhatsApp's 512 x 512, 500 KB rules",
            "Automatic sticker groups, tags, WhatsApp packs and saved favourites",
            "Works offline with no internet permission",
        ],
        "inLanguage": "en",
    },
    {"@context": "https://schema.org", "@type": "WebSite", "name": "Sticker Search", "url": BASE},
    faq_ld(HOME_FAQ),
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
     "WhatsApp is switching the feature on for a few people at a time, starting with beta versions in late 2026. Update WhatsApp from Google Play or the App Store; if the sound button is still missing in the sticker editor, it has not reached your account yet."),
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
    "Open Sticker Search, go to the <strong>Sounds</strong> tab and tap <strong>Make a sound sticker</strong>.",
    "Choose a <strong>Photo</strong> and frame it as a circle, rounded square or whole picture with a white outline, or pick one of <strong>Your stickers</strong> (animated ones too).",
    "Add a sound: <strong>Record</strong>, <strong>Audio file</strong> (a song works) or <strong>From a video</strong>. Drag the highlighted part of the wave to choose what plays; turn on <strong>Make it louder</strong> for a quiet recording.",
    "Tap the speaker to hear it the way WhatsApp will play it, name it and <strong>Save sound sticker</strong>.",
    "Tap <strong>Save to phone</strong>, then follow the taps the app shows in WhatsApp: Create sticker, pick the picture, Add sound, File, pick the sound, Use this sound.",
]


def howto_ld(name, desc, steps):
    import re
    return {
        "@context": "https://schema.org",
        "@type": "HowTo",
        "name": name,
        "description": desc,
        "totalTime": "PT2M",
        "step": [{"@type": "HowToStep", "position": i + 1, "text": re.sub("<[^>]+>", "", s)} for i, s in enumerate(steps)],
    }


sound_body = f"""
<article class="article"><div class="wrap">
<p class="breadcrumbs"><a href="{BASE}">Sticker Search</a> › Sound stickers</p>
<h1>How to make WhatsApp sound stickers (stickers with audio)</h1>
<p class="meta">Updated {UPDATED} · Written from WhatsApp 2.26.46 for Android and the public reports</p>
<p>WhatsApp stickers can now play sound. A sound sticker looks like any other sticker with a small speaker on it; tap it and it plays your voice, a laugh, a line from a song or a sound effect. Here is how to make one, the limits, and why some ways of making them don't work.</p>
<nav class="toc" aria-label="On this page"><strong>On this page</strong><ol>
<li><a href="#what">What a sound sticker is</a></li>
<li><a href="#whatsapp">Make one in WhatsApp</a></li>
<li><a href="#sticker-search">Make one with Sticker Search</a></li>
<li><a href="#limits">Limits and rules</a></li>
<li><a href="#apps">Why other apps can't add sound</a></li>
<li><a href="#faq">Questions</a></li>
</ol></nav>

<h2 id="what">What a WhatsApp sound sticker is</h2>
<p>An ordinary sticker plus a short sound clip. The person who gets it sees a small audio icon; the sound is muted until they tap it, and then it plays three times, matching the sticker's three animation loops. Sticker and sound are both end-to-end encrypted.</p>
<p>WhatsApp first tested sound stickers in Android beta 2.26.41.3 in October 2026 and began rolling them out with Android beta 2.26.47.1 and iOS beta 26.46.10.70 in late November 2026, a few accounts at a time.</p>

<h2 id="whatsapp">How to make a sound sticker in WhatsApp</h2>
<ol class="steps">{"".join(f"<li>{s}</li>" for s in sound_steps_wa)}</ol>
<div class="callout"><p><strong>No sound button?</strong> The feature is still reaching people gradually. Update WhatsApp; if the editor still has no sound button, it hasn't been switched on for your account yet.</p></div>

<h2 id="sticker-search">How to make a sound sticker with Sticker Search</h2>
<p>WhatsApp's maker is quick for a voice note, but it is hard to frame a photo nicely, cut the right second out of a song, or reuse a sticker you already love. <a href="{BASE}">Sticker Search</a> does that part, free and offline, and keeps every sound sticker you make.</p>
<figure>{shot("phone-04-stickers-that-talk", "Making a sound sticker in Sticker Search: a round photo sticker and a sound trimmed on its wave")}<figcaption>Frame the picture, trim the sound, hear it as WhatsApp will play it.</figcaption></figure>
<ol class="steps">{"".join(f"<li>{s}</li>" for s in sound_steps_ss)}</ol>
<p>Animated stickers are saved as a short video with the sound inside, which WhatsApp's maker turns into a moving sticker and keeps as its <strong>Original sound</strong>. You can also share any sound sticker you make as a video that plays with sound in any app.</p>
<p><a class="btn primary" href="{APK64}">{DOWNLOAD_ICON} Download Sticker Search</a></p>

<h2 id="limits">Limits and rules</h2>
<table>
<tr><th>Rule</th><th>Detail</th></tr>
<tr><td>Sound length</td><td>Up to 10 s on a photo sticker, 5 s on one made from a video (from reports of WhatsApp's beta). WhatsApp trims longer sounds and lets you pick the start.</td></tr>
<tr><td>Sound sources</td><td>Recording, any audio file the phone can play, a video's original sound, or WhatsApp's sounds and effects.</td></tr>
<tr><td>Playback</td><td>Muted until tapped, then three times.</td></tr>
<tr><td>Where it can go</td><td>Personal and group chats. Not channels.</td></tr>
<tr><td>Saving</td><td>Sound stickers you make, send or favourite stay in your WhatsApp stickers with their sound.</td></tr>
</table>

<h2 id="apps">Why other sticker apps can't add sound</h2>
<p>Reading WhatsApp 2.26.46's code shows how sound stickers are built. The sticker file only carries a fingerprint of its sound (a <code>sound-sha256</code> entry in its metadata); the sound itself is stored separately, inside WhatsApp's private storage, and travels as a second attachment. WhatsApp looks the sound up by the sticker's own fingerprint when it sends it.</p>
<p>No outside route can supply that sound: a keyboard can only hand WhatsApp an image, third-party sticker packs have no place for audio, and WhatsApp's send-sticker command takes a single image from approved apps only. That is why every real sound sticker passes through WhatsApp's own sticker maker, and why Sticker Search prepares the picture and the sound for it rather than pretending to send one directly.</p>
<p>There is one useful exception: a sound sticker WhatsApp already has keeps its sound when it is sent again untouched. Sticker Search marks those stickers with a speaker, groups them under <strong>Sound</strong>, and always sends them exactly as they are. The full research is in the project's <a href="{REPO}/blob/main/docs/SOUND-STICKERS.md">sound sticker notes</a>.</p>

<h2 id="faq">Questions about WhatsApp sound stickers</h2>
{faq_html(SOUND_FAQ)}

<h2>Sources</h2>
<ul>
<li>WABetaInfo, <a href="https://wabetainfo.com/whatsapp-is-rolling-out-new-sound-sticker-messages-on-android/">sound sticker messages on Android</a> and <a href="https://wabetainfo.com/whatsapp-is-rolling-out-sticker-messages-with-audio-on-ios/">on iOS</a>, November 2026</li>
<li>Android Authority, <a href="https://www.androidauthority.com/whatsapp-sound-stickers-apk-teardown-3724247/">APK teardown of WhatsApp 2.26.41.11</a>, October 2026</li>
<li>WhatsApp 2.26.46.82 for Android, read on a Galaxy S25</li>
</ul>
</div></article>
{download_band("Make your first sound sticker", "Sticker Search is free, open source and works offline on Android 10 and newer.")}
"""

sound_ld = [
    {
        "@context": "https://schema.org",
        "@type": "Article",
        "headline": "How to make WhatsApp sound stickers (stickers with audio)",
        "description": "How to make a WhatsApp sticker with sound, the 10 s and 5 s limits, and why other apps can't add sound.",
        "datePublished": UPDATED,
        "dateModified": UPDATED,
        "author": ORG,
        "publisher": ORG,
        "image": BASE + "assets/shots/phone-04-stickers-that-talk.jpg",
        "mainEntityOfPage": BASE + "sound-stickers/",
    },
    howto_ld("How to make a sound sticker in WhatsApp", "Make a WhatsApp sticker that plays a sound when tapped, in WhatsApp's own sticker maker.", sound_steps_wa),
    howto_ld("How to make a WhatsApp sound sticker with Sticker Search", "Frame a photo, trim a voice recording, song or video sound, and add it to WhatsApp.", sound_steps_ss),
    faq_ld(SOUND_FAQ),
    crumbs([("", "Sticker Search"), ("sound-stickers/", "Sound stickers")]),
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

frozen_body = f"""
<article class="article"><div class="wrap">
<p class="breadcrumbs"><a href="{BASE}">Sticker Search</a> › Frozen animated stickers</p>
<h1>Why WhatsApp animated stickers arrive frozen (and how to fix it)</h1>
<p class="meta">Updated {UPDATED} · Rules read out of WhatsApp's own code and confirmed by sending on a phone</p>
<p>You send an animated sticker from a sticker app or keyboard and it lands in the chat as a still picture. Or you paste one and WhatsApp says it can't send it. Both come down to four rules WhatsApp applies to any sticker another app hands it.</p>

<h2>The four rules</h2>
<table>
<tr><th>Rule</th><th>What happens if it's broken</th></tr>
<tr><td><strong>Exactly 512 × 512 pixels</strong></td><td>From a keyboard: arrives frozen on the first frame. Pasted or shared: refused.</td></tr>
<tr><td><strong>Under 500 KB</strong> (animated)</td><td>Refused or not played.</td></tr>
<tr><td><strong>Every frame at least 8 ms</strong></td><td>Not played as an animation.</td></tr>
<tr><td><strong>Whole loop no longer than 10 s</strong></td><td>Not played as an animation.</td></tr>
</table>
<p>The catch is that many stickers break them, especially ones made in WhatsApp's own sticker maker: 220 × 220 is common, and some are over 900 KB. WhatsApp plays those when it sends them itself, which is why the same sticker works from WhatsApp's tray and freezes from another app.</p>

<h2>How to fix it</h2>
<p>Bring the sticker within the rules before it is sent, without spoiling it:</p>
<ol class="steps">
<li><strong>If it already fits, change nothing.</strong> Most stickers do.</li>
<li><strong>If it is only a little off, re-time or pad it.</strong> Hold frames that are too short at 8 ms, speed up a loop that is too long instead of cutting it, and centre a nearly-full-size sticker on a 512 × 512 canvas. The picture data isn't touched, so there is no quality loss.</li>
<li><strong>Otherwise redraw every frame at 512 × 512</strong> and lower the quality step by step until it is under 500 KB, dropping frames only once the picture would get muddy.</li>
</ol>
<p><a href="{BASE}">Sticker Search</a> does exactly this automatically for every sticker it sends, keeps the fitted copy so the next send is instant, and never changes your original files. On a 560-sticker library, 407 needed nothing and 153 were fitted, with none failing.</p>
<figure>{shot("phone-07-animated", "Sticker Search setting that fits stickers to WhatsApp's 512 by 512, 500 KB rules so animated stickers arrive moving")}<figcaption>On by default: fit stickers to WhatsApp's rules.</figcaption></figure>
<div class="callout"><p><strong>Sound stickers are the exception.</strong> WhatsApp finds a sound sticker's sound by the file's fingerprint, so changing a single byte would make it arrive silent. Sticker Search always sends those untouched. <a href="{BASE}sound-stickers/">More on sound stickers</a>.</p></div>

<h2>Questions</h2>
{faq_html(FROZEN_FAQ)}
</div></article>
{download_band("Send animated stickers that move", "Sticker Search fits every sticker to WhatsApp's rules before it goes out. Free, offline, open source.")}
"""

frozen_ld = [
    {
        "@context": "https://schema.org",
        "@type": "Article",
        "headline": "Why WhatsApp animated stickers arrive frozen (and how to fix it)",
        "description": "The 512 × 512, 500 KB, 8 ms and 10 s rules WhatsApp applies to stickers from other apps, and how to fit stickers to them.",
        "datePublished": UPDATED,
        "dateModified": UPDATED,
        "author": ORG,
        "publisher": ORG,
        "image": BASE + "assets/shots/phone-07-animated.jpg",
        "mainEntityOfPage": BASE + "fix-frozen-animated-stickers/",
    },
    faq_ld(FROZEN_FAQ),
    crumbs([("", "Sticker Search"), ("fix-frozen-animated-stickers/", "Frozen animated stickers")]),
]

# ------------------------------------------------------------------------------------------
# Guide: searching stickers
# ------------------------------------------------------------------------------------------

SEARCH_FAQ = [
    ("Does WhatsApp have a way to search stickers by the text on them?",
     "Sticker Search adds one. It reads the lettering on every sticker in your WhatsApp sticker folder, on your phone, so typing a word finds every sticker with that word on it."),
    ("Can I search Hindi stickers by typing in English letters?",
     "Yes. Hindi text is also stored the way people type it in chat, so kya baat finds क्या बात."),
    ("Can I find a sticker with no words on it?",
     "Yes. Describe what it shows, like crying cat or thumbs up. An on-device picture model compares your words with every sticker."),
    ("Will it find stickers my friends sent me?",
     "Yes. WhatsApp saves every sticker you send or receive in its sticker folder, and Sticker Search reads that folder. It can also add WhatsApp's own packs and your saved favourites."),
]

search_steps = [
    "Install Sticker Search and tap <strong>Choose sticker folder</strong>. The picker opens on WhatsApp's sticker folder: tap <strong>Use this folder</strong>, then <strong>Allow</strong>.",
    "Your stickers are read in the background, on the phone. You can search as they come in.",
    "In any WhatsApp chat, type a word, select it and choose <strong>Find sticker</strong> (it may be under ⋮).",
    "Tap the sticker you want. It goes into the chat, or is copied for you to paste.",
]

search_body = f"""
<article class="article"><div class="wrap">
<p class="breadcrumbs"><a href="{BASE}">Sticker Search</a> › Search WhatsApp stickers</p>
<h1>How to search your WhatsApp stickers by text, picture or face</h1>
<p class="meta">Updated {UPDATED}</p>
<p>WhatsApp keeps every sticker you send and receive, but finding one means scrolling through recents and favourites. Sticker Search reads them all on your phone so you can search the way you remember a sticker: what it says, what it shows, or who is in it.</p>

<h2>Set it up once</h2>
<ol class="steps">{"".join(f"<li>{s}</li>" for s in search_steps)}</ol>

<h2>Search by the words on a sticker</h2>
<figure>{shot("phone-02-words-on-it", "Searching WhatsApp stickers for good night finds stickers with those words on them, in English and Hindi")}<figcaption>Text on every sticker, in English and Hindi.</figcaption></figure>
<p>On-device text recognition reads every sticker's lettering in English and Hindi. A few things make it forgiving:</p>
<ul>
<li><strong>Hindi in Latin letters:</strong> <code>kya kar raha hai</code> finds क्या कर रहा है.</li>
<li><strong>Digits that are really letters:</strong> chunky lettering read as <code>101</code> still matches <code>lol</code>.</li>
<li><strong>Small typos</strong> in longer words: <code>birthdey</code> still finds birthday.</li>
<li>The description a sticker's maker typed in WhatsApp, and sticker pack names, are searchable too.</li>
</ul>

<h2>Search by what a sticker shows</h2>
<figure>{shot("phone-03-describe-it", "Typing crying cat finds stickers of crying cats, with no tags")}<figcaption>Describe it; no tagging needed.</figcaption></figure>
<p>For stickers with no words, describe the picture: <code>crying cat</code>, <code>chai</code>, <code>thumbs up</code>, <code>batman</code>. An on-device AI model (MobileCLIP) has placed every sticker and your words in the same space, so the closest pictures come up. Word matches are always listed first, because they are exact.</p>

<h2>Search by face</h2>
<figure>{shot("phone-05-tap-a-face", "Stickers grouped by the person in them; tap a face to see all of their stickers")}<figcaption>Tap a face, or a name you've given it.</figcaption></figure>
<p>Stickers made from photos of people are grouped by who is in them, using on-device face recognition. Tap a face to see their stickers, then give them a name: from then on, typing the name finds them.</p>

<h2>Shortcut words</h2>
<p>Some words open a whole group instead of searching: <code>all</code>, a group like <code>animals</code>, <code>food</code> or <code>people</code>, <code>gifs</code> for animated stickers, <code>sound</code> or <code>audio</code> for sound stickers, or a friend's name.</p>

<h2>Other ways in</h2>
<ul>
<li><strong>Share</strong> a word to Sticker Search if Find sticker isn't in the menu.</li>
<li>A small <strong>round button</strong> above your keyboard in WhatsApp (optional).</li>
<li>The <strong>Sticker Search keyboard</strong> (optional), which also lets one tap send.</li>
</ul>

<h2>Questions</h2>
{faq_html(SEARCH_FAQ)}
</div></article>
{download_band()}
"""

search_ld = [
    {
        "@context": "https://schema.org",
        "@type": "Article",
        "headline": "How to search your WhatsApp stickers by text, picture or face",
        "description": "Find any WhatsApp sticker by the words on it, what it shows or who is in it, with Sticker Search.",
        "datePublished": UPDATED,
        "dateModified": UPDATED,
        "author": ORG,
        "publisher": ORG,
        "image": BASE + "assets/shots/phone-02-words-on-it.jpg",
        "mainEntityOfPage": BASE + "search-whatsapp-stickers/",
    },
    howto_ld("How to search WhatsApp stickers by text", "Set up Sticker Search and find a sticker from inside a WhatsApp chat.", search_steps),
    faq_ld(SEARCH_FAQ),
    crumbs([("", "Sticker Search"), ("search-whatsapp-stickers/", "Search WhatsApp stickers")]),
]

# ------------------------------------------------------------------------------------------
# Privacy policy
# ------------------------------------------------------------------------------------------

privacy_body = f"""
<article class="article"><div class="wrap">
<p class="breadcrumbs"><a href="{BASE}">Sticker Search</a> › Privacy policy</p>
<h1>Privacy policy</h1>
<p class="meta">Effective {UPDATED} · Applies to Sticker Search for Android, version {VERSION} and later</p>
<p><strong>In short: Sticker Search does not collect, transmit or share any data.</strong> Everything it does happens on your phone, and the app has no internet permission, so it has no way to send anything anywhere.</p>

<h2>What the app reads, and why</h2>
<table>
<tr><th>What</th><th>Why</th><th>Where it stays</th></tr>
<tr><td>The sticker folders you choose</td><td>To read the text on your stickers, work out what they show and group them by face, so you can search them. Access is read-only, through Android's folder picker.</td><td>An index in the app's private storage on your phone</td></tr>
<tr><td>Photos, audio files and videos you pick</td><td>Only the ones you choose with Android's own pickers, to make a sound sticker.</td><td>The app's private storage</td></tr>
<tr><td>The microphone</td><td>Only while you record a sound for a sticker, and only if you allow it.</td><td>The app's private storage, once you save the recording</td></tr>
<tr><td>Your tags, names you give to faces, searches and settings</td><td>To make search work the way you set it up.</td><td>The app's private storage</td></tr>
</table>
<p>Text recognition, picture search and face grouping use models built into the app and run on the phone. Nothing is uploaded, and there is no account, analytics, advertising or crash reporting.</p>

<h2>Files the app writes to your phone</h2>
<p>Only when you tap <strong>Save to phone</strong> or <strong>Share</strong> on a sound sticker, the app saves its picture, sound or video in your phone's Pictures, Download or Movies folders (in a "Sticker Search" folder), or hands it to the app you choose to share with. It never changes or deletes the files in your sticker folders.</p>

<h2>Optional keyboard and accessibility service</h2>
<p>Sticker Search includes an optional keyboard and an optional accessibility service, the "Sticker Search button", used only for one-tap sending. The keyboard is never used for typing and records nothing. The accessibility service checks which app and which keyboard are on screen in order to put the sticker you picked into the chat and to show the round button above your keyboard; it does not read your messages or what you type, and collects and shares nothing. Both are off until you turn them on, and can be turned off at any time in Android's settings.</p>

<h2>Children</h2>
<p>The app is not directed at children and collects no personal information from anyone.</p>

<h2>Deleting your data</h2>
<p>Everything the app keeps is in its own storage. Clearing the app's storage in Android's settings, or uninstalling it, deletes it all. Files you chose to save to your phone stay until you delete them.</p>

<h2>Changes and contact</h2>
<p>Any change to this policy will be published on this page and in the project's <a href="{REPO}">source code</a>. Questions: open an issue on <a href="{REPO}/issues">GitHub</a>.</p>
</div></article>
"""

# ------------------------------------------------------------------------------------------
# Write everything
# ------------------------------------------------------------------------------------------

pages = [
    ("", page("", "Sticker Search: WhatsApp Sticker Search & Sound Sticker Maker for Android",
              "Find any WhatsApp sticker by the words on it, what it shows or who's in it, and make sound stickers with your voice or a song. Free, offline, open source.",
              home_body, home_ld)),
    ("sound-stickers/", page("sound-stickers/", "How to Make WhatsApp Sound Stickers (Stickers With Audio) – 2026 Guide",
                             "WhatsApp stickers can now play sound. How to make a sticker with audio in WhatsApp, the 10 s and 5 s limits, why other apps can't add sound, and a free maker.",
                             sound_body, sound_ld, current="sound-stickers/", og_type="article")),
    ("fix-frozen-animated-stickers/", page("fix-frozen-animated-stickers/", "Why WhatsApp Animated Stickers Arrive Frozen (and How to Fix It)",
                                           "Animated stickers from other apps arrive as a still picture, or WhatsApp won't send them. The 512×512, 500 KB, 8 ms and 10 s rules, and the fix.",
                                           frozen_body, frozen_ld, current="fix-frozen-animated-stickers/", og_type="article")),
    ("search-whatsapp-stickers/", page("search-whatsapp-stickers/", "How to Search WhatsApp Stickers by Text, Picture or Face",
                                       "Find any WhatsApp sticker by the words on it (English and Hindi), by describing what it shows, or by who is in it, right from the chat.",
                                       search_body, search_ld, current="search-whatsapp-stickers/", og_type="article")),
    ("privacy/", page("privacy/", "Privacy Policy – Sticker Search",
                      "Sticker Search collects and shares no data. Everything runs on your phone, and the app has no internet permission.",
                      privacy_body, [crumbs([("", "Sticker Search"), ("privacy/", "Privacy policy")])], current="privacy/")),
]

# A page for wrong links, pointing people back in.
page("404.html", "Page not found – Sticker Search", "This page doesn't exist. Find WhatsApp stickers and make sound stickers with Sticker Search.",
     f"""<section><div class="wrap"><h1>That page isn't here</h1><p class="intro">Try the <a href="{BASE}">home page</a>, the <a href="{BASE}sound-stickers/">sound sticker guide</a> or <a href="{RELEASES}">download the app</a>.</p></div></section>""",
     [])

(SITE / "sitemap.xml").write_text(
    '<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n'
    + "".join(f"  <url><loc>{BASE}{p}</loc><lastmod>{UPDATED}</lastmod></url>\n" for p, _ in pages)
    + "</urlset>\n",
    encoding="utf-8",
)
(SITE / "robots.txt").write_text(f"User-agent: *\nAllow: /\n\nSitemap: {BASE}sitemap.xml\n", encoding="utf-8")
# Proves to Google Search Console that this site is ours; must stay for the property to stay verified.
(SITE / "googled5d37e0bdf84eec1.html").write_text("google-site-verification: googled5d37e0bdf84eec1.html", encoding="utf-8")
# Serve the files as they are, without Jekyll.
(SITE / ".nojekyll").write_text("", encoding="utf-8")
print("built", len(pages) + 1, "pages")
