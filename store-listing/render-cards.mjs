// Draws each website page's share picture (1200 x 675 JPEG) into ../site/assets/cards.
// The list comes from cards.json, which tools/build_site.py writes. Run after the site is built:
//   python tools/build_site.py && (cd store-listing && node render-cards.mjs) && python tools/build_site.py
import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import puppeteer from 'puppeteer-core';

const here = path.dirname(fileURLToPath(import.meta.url));
const repo = path.join(here, '..');
const out = path.join(repo, 'site', 'assets', 'cards');
const CHROME = [process.env.CHROME_PATH, 'C:/Program Files/Google/Chrome/Application/chrome.exe',
  'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe'].find((p) => p && fs.existsSync(p));
const TYPES = { '.html': 'text/html', '.json': 'application/json', '.css': 'text/css', '.js': 'text/javascript',
  '.woff2': 'font/woff2', '.webp': 'image/webp', '.png': 'image/png', '.svg': 'image/svg+xml' };
// Serves the repository, so the card page can use the site's own fonts, icon, screens and stickers.
const server = http.createServer((req, res) => {
  const file = path.join(repo, decodeURIComponent(new URL(req.url, 'http://x').pathname));
  if (!file.startsWith(repo) || !fs.existsSync(file) || fs.statSync(file).isDirectory()) { res.writeHead(404).end(); return; }
  res.writeHead(200, { 'Content-Type': TYPES[path.extname(file)] || 'application/octet-stream' });
  fs.createReadStream(file).pipe(res);
});
await new Promise((r) => server.listen(0, '127.0.0.1', r));
const base = `http://127.0.0.1:${server.address().port}/store-listing/src/card.html`;
const cards = JSON.parse(fs.readFileSync(path.join(here, 'cards.json'), 'utf8'));
fs.mkdirSync(out, { recursive: true });

const browser = await puppeteer.launch({ executablePath: CHROME, headless: true, args: ['--force-color-profile=srgb', '--hide-scrollbars'] });
const page = await browser.newPage();
page.on('pageerror', (e) => console.error('  page error:', e.message));
await page.setViewport({ width: 1200, height: 675, deviceScaleFactor: 1 });
for (const [i, card] of cards.entries()) {
  // node render-cards.mjs screens: only the ones that show a screen of the app
  if (process.argv[2] === 'screens' && card.wall) continue;
  await page.goto(`${base}?i=${i}`, { waitUntil: 'networkidle0' });
  await page.evaluate(async () => { await window.ready; });
  const file = path.join(out, `${card.file}.jpg`);
  await page.screenshot({ path: file, type: 'jpeg', quality: 84, clip: { x: 0, y: 0, width: 1200, height: 675 } });
  console.log(card.file, fs.statSync(file).size);
}
await browser.close();
server.close();
