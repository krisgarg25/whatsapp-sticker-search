// Renders every store graphic to out/ at the exact size Google Play asks for.
//   node render.mjs            all of them
//   node render.mjs phone-03   only the ones whose name contains this
//   node render.mjs phone-panorama --lang hi   the phone screenshots in Hindi (also es, pt, id, tr), into out/hi/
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

const browser = await puppeteer.launch({ executablePath: CHROME, headless: true, args: ['--force-color-profile=srgb', '--hide-scrollbars', '--force-gpu-mem-available-mb=4096'] });
const page = await browser.newPage();
page.on('pageerror', (e) => console.error('  page error:', e.message));
page.on('requestfailed', (r) => console.error('  failed to load:', r.url()));

/** Every 2 x 2 dots become one. */
function halve(png) {
  const half = new PNG({ width: png.width / 2, height: png.height / 2 });
  for (let y = 0; y < half.height; y++) {
    for (let x = 0; x < half.width; x++) {
      const to = (y * half.width + x) * 4;
      const a = (y * 2 * png.width + x * 2) * 4;
      const b = a + png.width * 4;
      for (let c = 0; c < 4; c++) half.data[to + c] = (png.data[a + c] + png.data[a + 4 + c] + png.data[b + c] + png.data[b + 4 + c] + 2) >> 2;
    }
  }
  return half;
}

/** How many dots are clearly another colour in [b] than in [a]. */
function differs(a, b) {
  let n = 0;
  for (let i = 0; i < a.data.length; i += 4) {
    if (Math.abs(a.data[i] - b.data[i]) + Math.abs(a.data[i + 1] - b.data[i + 1]) + Math.abs(a.data[i + 2] - b.data[i + 2]) > 60) n++;
  }
  return n;
}

async function shoot(url, width, height, file, scale = 1, smaller = false) {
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
  // On a busy computer Chrome can hand over a picture with parts not painted yet, so one counts
  // only when the next one is the same, give or take a few specks.
  const take = async () => PNG.sync.read(Buffer.from(await page.screenshot({ type: 'png', clip: { x: 0, y: 0, width, height } })));
  let shot = await take();
  for (let tries = 0; ; tries++) {
    await new Promise((r) => setTimeout(r, 400));
    const next = await take();
    if (differs(next, shot) < 200) break;
    if (tries === 8) throw new Error(`${file} never settled`);
    shot = next;
  }
  // Play wants 24-bit PNGs: no alpha channel, even an unused one.
  const png = smaller ? halve(shot) : shot;
  fs.writeFileSync(file, PNG.sync.write(png, { colorType: 2, inputHasAlpha: true }));
  console.log(`${path.relative(root, file)}  ${png.width} x ${png.height}`);
}

const args = process.argv.slice(2);
// --lang hi renders the phone screenshots in that language, into out/hi/.
const at = args.indexOf('--lang');
const lang = at >= 0 ? args.splice(at, 2)[1] : '';
fs.mkdirSync(out, { recursive: true });
if (args[0] === '--page') {
  await shoot(base + args[1], Number(args[2]), Number(args[3]), path.join(out, args[4]));
} else {
  await page.goto(base + 'shot.html?list', { waitUntil: 'networkidle0' });
  const assets = await page.evaluate(() => window.ASSETS.map(({ id, file, w, h, scale, slices, smaller }) => ({ id, file, w, h, scale, slices, smaller })));
  for (const a of assets) {
    if (args[0] && !a.file.includes(args[0]) && !(a.slices || []).some((f) => f.includes(args[0]))) continue;
    if (!a.slices) {
      await shoot(`${base}shot.html?id=${a.id}`, a.w, a.h, path.join(out, a.file), a.scale, a.smaller);
      continue;
    }
    // A panorama is photographed one screenshot at a time, at twice the size and then scaled down,
    // which keeps the edges of the tilted phones smooth. The whole is put together from the parts.
    const w = a.w / a.slices.length;
    const whole = new PNG({ width: a.w, height: a.h });
    const dir = path.join(out, lang);
    fs.mkdirSync(dir, { recursive: true });
    for (const [i, name] of a.slices.entries()) {
      const file = path.join(dir, lang ? name.replace('phone-', `${lang}-phone-`) : name);
      if (!args[0] || name.includes(args[0]) || a.file.includes(args[0]) || !fs.existsSync(file)) {
        await shoot(`${base}shot.html?id=${a.id}&slice=${i}&lang=${lang}`, w, a.h, file, 2, true);
      }
      PNG.bitblt(PNG.sync.read(fs.readFileSync(file)), whole, 0, 0, w, a.h, i * w, 0);
    }
    if (!lang) fs.writeFileSync(path.join(out, a.file), PNG.sync.write(whole, { colorType: 2, inputHasAlpha: true }));
    console.log(`out/${a.file}  ${a.w} x ${a.h}`);
  }
}

await browser.close();
server.close();
