// Renders every store graphic to out/ at the exact size Google Play asks for.
//   node render.mjs            all of them
//   node render.mjs phone-03   only the ones whose name contains this
//   node render.mjs --page stickers.html 1640 1500 sheet.png   any page in src/, for checking artwork
import http from 'node:http';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';
import puppeteer from 'puppeteer-core';
import { PNG } from 'pngjs';

const root = path.dirname(fileURLToPath(import.meta.url));
const out = path.join(root, 'out');
const CHROME = [
  process.env.CHROME_PATH,
  'C:/Program Files/Google/Chrome/Application/chrome.exe',
  'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe',
  '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome',
  '/usr/bin/google-chrome',
].find((p) => p && fs.existsSync(p));

const TYPES = { '.html': 'text/html', '.css': 'text/css', '.js': 'text/javascript', '.woff2': 'font/woff2', '.woff': 'font/woff', '.png': 'image/png', '.svg': 'image/svg+xml' };

// Pages are served rather than opened as files, so fonts and scripts load the same way everywhere.
const server = http.createServer((req, res) => {
  const file = path.join(root, decodeURIComponent(new URL(req.url, 'http://x').pathname));
  if (!file.startsWith(root) || !fs.existsSync(file) || fs.statSync(file).isDirectory()) {
    res.writeHead(404).end();
    return;
  }
  res.writeHead(200, { 'Content-Type': TYPES[path.extname(file)] || 'application/octet-stream' });
  fs.createReadStream(file).pipe(res);
});
await new Promise((r) => server.listen(0, '127.0.0.1', r));
const base = `http://127.0.0.1:${server.address().port}/src/`;

const browser = await puppeteer.launch({ executablePath: CHROME, headless: true, args: ['--force-color-profile=srgb', '--hide-scrollbars'] });
const page = await browser.newPage();
page.on('pageerror', (e) => console.error('  page error:', e.message));
page.on('requestfailed', (r) => console.error('  failed to load:', r.url()));

async function shoot(url, width, height, file, scale = 1) {
  await page.setViewport({ width, height, deviceScaleFactor: scale });
  await page.goto(url, { waitUntil: 'networkidle0' });
  // Sticker lettering is drawn as SVG text, which doesn't ask for its font until it is laid out.
  await page.evaluate(async () => {
    await document.fonts.ready;
    await Promise.all([...document.fonts].map((f) => f.load().catch(() => null)));
    await new Promise((r) => requestAnimationFrame(() => requestAnimationFrame(r)));
    // A graphic also fits its headline once the fonts are in; wait for that.
    if (window.ready) await window.ready;
  });
  const shot = await page.screenshot({ type: 'png', clip: { x: 0, y: 0, width, height } });
  // Play wants 24-bit PNGs: no alpha channel, even an unused one.
  const png = PNG.sync.read(Buffer.from(shot));
  fs.writeFileSync(file, PNG.sync.write(png, { colorType: 2, inputHasAlpha: true }));
  console.log(`${path.relative(root, file)}  ${png.width} x ${png.height}`);
}

const args = process.argv.slice(2);
fs.mkdirSync(out, { recursive: true });
if (args[0] === '--page') {
  await shoot(base + args[1], Number(args[2]), Number(args[3]), path.join(out, args[4]));
} else {
  await page.goto(base + 'shot.html?list', { waitUntil: 'networkidle0' });
  const assets = await page.evaluate(() => window.ASSETS.map(({ id, file, w, h, scale, slices }) => ({ id, file, w, h, scale, slices })));
  for (const a of assets) {
    if (args[0] && !a.file.includes(args[0]) && !(a.slices || []).some((f) => f.includes(args[0]))) continue;
    await shoot(`${base}shot.html?id=${a.id}`, a.w, a.h, path.join(out, a.file), a.scale);
    // A panorama is cut into its screenshots, side by side, each the width of one.
    if (a.slices) {
      const whole = PNG.sync.read(fs.readFileSync(path.join(out, a.file)));
      const w = whole.width / a.slices.length;
      a.slices.forEach((name, i) => {
        const part = new PNG({ width: w, height: whole.height });
        PNG.bitblt(whole, part, i * w, 0, w, whole.height, 0, 0);
        fs.writeFileSync(path.join(out, name), PNG.sync.write(part, { colorType: 2, inputHasAlpha: true }));
        console.log(`out/${name}  ${w} x ${whole.height}`);
      });
    }
  }
}

await browser.close();
server.close();
