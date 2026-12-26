// Renders the website's pictures (app screens and single stickers) into ../site/assets as WebP.
//   node render-site.mjs          everything
//   node render-site.mjs app/     only files whose name has app/ in it: the screens
import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import puppeteer from 'puppeteer-core';

const root = path.dirname(fileURLToPath(import.meta.url));
const out = path.join(root, '..', 'site', 'assets');
const CHROME = [process.env.CHROME_PATH, 'C:/Program Files/Google/Chrome/Application/chrome.exe',
  'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe'].find((p) => p && fs.existsSync(p));
const TYPES = { '.html': 'text/html', '.css': 'text/css', '.js': 'text/javascript', '.woff2': 'font/woff2', '.woff': 'font/woff', '.svg': 'image/svg+xml' };
const server = http.createServer((req, res) => {
  const file = path.join(root, decodeURIComponent(new URL(req.url, 'http://x').pathname));
  if (!file.startsWith(root) || !fs.existsSync(file) || fs.statSync(file).isDirectory()) { res.writeHead(404).end(); return; }
  res.writeHead(200, { 'Content-Type': TYPES[path.extname(file)] || 'application/octet-stream' });
  fs.createReadStream(file).pipe(res);
});
await new Promise((r) => server.listen(0, '127.0.0.1', r));
const base = `http://127.0.0.1:${server.address().port}/src/site-art.html`;
const browser = await puppeteer.launch({ executablePath: CHROME, headless: true, args: ['--force-color-profile=srgb', '--hide-scrollbars'] });
const page = await browser.newPage();
page.on('pageerror', (e) => console.error('  page error:', e.message));
await page.goto(base, { waitUntil: 'networkidle0' });
const items = await page.evaluate(() => SITE_ART.map(({ file, w, h, kind }) => ({ file, w, h, kind })));
for (const it of items.filter((x) => x.file.includes(process.argv[2] || ''))) {
  // Screens at 2 px per dp (720 x 1560), stickers at 1.2 (240 x 240): sharp on phones, light to load.
  const scale = it.kind === 'screen' ? 2 : 1.2;
  await page.setViewport({ width: it.w, height: it.h, deviceScaleFactor: scale });
  await page.goto(`${base}?f=${encodeURIComponent(it.file)}`, { waitUntil: 'networkidle0' });
  await page.evaluate(async () => { await window.ready; });
  const file = path.join(out, it.file + '.webp');
  fs.mkdirSync(path.dirname(file), { recursive: true });
  await page.screenshot({ path: file, type: 'webp', quality: it.kind === 'screen' ? 86 : 90, omitBackground: true, clip: { x: 0, y: 0, width: it.w, height: it.h } });
  console.log(it.file, fs.statSync(file).size);
}
await browser.close();
server.close();
