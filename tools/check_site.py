"""
Checks the built website: links, pictures, structured data, titles, language tags and the sitemap.

    python tools/build_site.py && python tools/check_site.py

Prints one line per problem and exits with an error if there is any.
"""
import html
import json
import re
import sys
from pathlib import Path

SITE = Path(__file__).resolve().parent.parent / "site"
HOST = "https://stickersearch.krisgarg.in/"
bad = []


def exists(url):
    path = url[len(HOST):].split("#")[0].split("?")[0]
    f = SITE / path
    return (f / "index.html").is_file() if path == "" or path.endswith("/") else f.is_file()


def urls(node):
    if isinstance(node, dict):
        for v in node.values():
            yield from urls(v)
    elif isinstance(node, list):
        for v in node:
            yield from urls(v)
    elif isinstance(node, str) and node.startswith(HOST):
        yield node


pages, titles, descs = {}, {}, {}
for f in sorted(SITE.rglob("index.html")):
    pages[HOST + f.relative_to(SITE).as_posix()[:-len("index.html")]] = f.read_text(encoding="utf-8")
for url, s in pages.items():
    say = lambda m: bad.append(f"/{url[len(HOST):]}: {m}")
    title, desc = (html.unescape(re.search(p, s).group(1)) for p in (r"<title>(.*?)</title>", r'<meta name="description" content="(.*?)"'))
    if len(title) > 65: say(f"title is {len(title)} characters")
    if not 70 <= len(desc) <= 165: say(f"description is {len(desc)} characters")
    for seen, text, what in ((titles, title, "title"), (descs, desc, "description")):
        if text in seen: say(f"same {what} as {seen[text]}")
        seen[text] = url
    if s.count("<h1") != 1: say(f"{s.count('<h1')} h1 headings")
    if f'<link rel="canonical" href="{url}">' not in s: say("wrong canonical")
    if "localhost" in s: say("built for local preview (localhost)")
    for word in ("__PAGE__", "{BASE}", "{MAKER}", "closed testing"):
        if word in s: say(f"contains {word}")
    ids = set(re.findall(r'id="([^"]+)"', s))
    for u in set(re.findall(r'(?:href|src)="([^"]+)"', s)):
        u = html.unescape(u)
        if u.startswith("#") and u[1:] not in ids: say(f"no such place on the page: {u}")
        if not u.startswith(HOST): continue
        if not exists(u): say(f"broken: {u}")
        elif "#" in u and f'id="{u.split("#")[1]}"' not in pages.get(u.split("#")[0], f'id="{u.split("#")[1]}"'): say(f"no such place: {u}")
    for img in re.findall(r"<img [^>]+>", s):
        if "alt=" not in img: say(f"no alt text: {img[:80]}")
    for block in re.findall(r'<script type="application/ld\+json">(.*?)</script>', s, re.S):
        for u in urls(json.loads(block)):
            if not exists(u): say(f"structured data names a missing file: {u}")
    alts = dict(re.findall(r'<link rel="alternate" hreflang="([^"]+)" href="([^"]+)"', s))
    for lang, other in alts.items():
        if f'href="{url}"' not in "".join(re.findall(r'<link rel="alternate" hreflang=[^>]+>', pages.get(other, ""))): say(f"{lang} version does not point back")
linked = {u.split("#")[0] for s in pages.values() for u in re.findall(r'href="([^"]+)"', s)}
for url in pages:
    if url not in linked: bad.append(f"nothing links to {url}")
sitemap = set(re.findall(r"<loc>(.*?)</loc>", (SITE / "sitemap.xml").read_text(encoding="utf-8")))
for url in set(pages) ^ sitemap: bad.append(f"in only one of site and sitemap: {url}")
for u in re.findall(r"<image:loc>(.*?)</image:loc>", (SITE / "sitemap.xml").read_text(encoding="utf-8")):
    if not exists(u): bad.append(f"sitemap picture missing: {u}")
# Moving something thousands of pixels left blanks right-to-left pages on phones (see .skip in style.css).
if re.search(r"(?:left|margin-left|text-indent):\s*-\d{3,}(?:px|em|rem)", (SITE / "assets" / "style.css").read_text(encoding="utf-8")):
    bad.append("style.css hides something by moving it off to the left, which breaks the Arabic pages")
print("\n".join(bad) or "no problems", f"\n{len(pages)} pages checked")
sys.exit(bool(bad))
