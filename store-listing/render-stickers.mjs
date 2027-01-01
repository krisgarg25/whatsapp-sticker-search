// Draws the free stickers people can download from the website, as WhatsApp wants them:
// 512 x 512 WebP on a clear background, under 100 KB, into ../site/assets/stickers.
//   node render-stickers.mjs && python ../tools/tag_stickers.py
//   node render-stickers.mjs season   # only the Ramadan, Eid and love ones (season-stickers.json, src/season.js)
// The list is free-stickers.json; tools/build_site.py reads the same one.
import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import puppeteer from 'puppeteer-core';

const root = path.dirname(fileURLToPath(import.meta.url));
const out = path.join(root, '..', 'site', 'assets', 'stickers');
const CHROME = [process.env.CHROME_PATH, 'C:/Program Files/Google/Chrome/Application/chrome.exe',
  'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe'].find((p) => p && fs.existsSync(p));
const TYPES = { '.html': 'text/html', '.css': 'text/css', '.js': 'text/javascript', '.woff2': 'font/woff2', '.woff': 'font/woff' };
const server = http.createServer((req, res) => {
  const file = path.join(root, decodeURIComponent(new URL(req.url, 'http://x').pathname));
  if (!file.startsWith(root) || !fs.existsSync(file) || fs.statSync(file).isDirectory()) { res.writeHead(404).end(); return; }
  res.writeHead(200, { 'Content-Type': TYPES[path.extname(file)] || 'application/octet-stream' });
  fs.createReadStream(file).pipe(res);
});
await new Promise((r) => server.listen(0, '127.0.0.1', r));
const read = (f) => JSON.parse(fs.readFileSync(path.join(root, f), 'utf8'));
const list = [...(process.argv[2] === 'season' ? [] : read('free-stickers.json')), ...read('season-stickers.json')];
fs.mkdirSync(out, { recursive: true });
const browser = await puppeteer.launch({ executablePath: CHROME, headless: true, args: ['--force-color-profile=srgb', '--hide-scrollbars'] });
const page = await browser.newPage();
page.on('pageerror', (e) => console.error('  page error:', e.message));
await page.setViewport({ width: 512, height: 512, deviceScaleFactor: 1 });
await page.goto(`http://127.0.0.1:${server.address().port}/src/site-art.html`, { waitUntil: 'networkidle0' });
await page.evaluate(async () => { await window.ready; });
for (const s of list) {
  // 18 px of clear space on every side: WhatsApp asks for a margin, and the white edge needs room.
  // A sticker with "pad" is drawn smaller, for hats and steam that reach past the edge.
  await page.evaluate(async (s, pad) => {
    document.body.innerHTML = Stickers.defs() + `<style>.lone .stk{overflow:visible}</style><div class="lone" style="width:512px;height:512px;padding:${pad}px">${s.art ? Stickers.cut(Stickers.season(s.art, s.words)) : Stickers.svg(s.id)}</div>`;
    await document.fonts.ready;
    await new Promise((r) => requestAnimationFrame(() => requestAnimationFrame(r)));
  }, s, s.pad || 18);
  const file = path.join(out, s.file + '.webp');
  await page.screenshot({ path: file, type: 'webp', quality: 92, omitBackground: true, clip: { x: 0, y: 0, width: 512, height: 512 } });
}
await browser.close();
server.close();
console.log(list.length, 'stickers drawn');
