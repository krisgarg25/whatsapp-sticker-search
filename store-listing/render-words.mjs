// Draws the captions of the website's photo stickers, each on a clear background. Run by tools/web_memes.py.
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';
import puppeteer from 'puppeteer-core';

const here = path.dirname(fileURLToPath(import.meta.url));
const work = path.join(here, 'memes', '.words');
const CHROME = [process.env.CHROME_PATH, 'C:/Program Files/Google/Chrome/Application/chrome.exe', '/usr/bin/google-chrome'].find((p) => p && fs.existsSync(p));
const font = (name, dir, file) => `@font-face{font-family:'${name}';src:url(data:font/woff2;base64,${fs.readFileSync(path.join(here, 'node_modules/@fontsource', dir, 'files', file)).toString('base64')})}`;
const css = font('Lil', 'lilita-one', 'lilita-one-latin-400-normal.woff2') + font('LilX', 'lilita-one', 'lilita-one-latin-ext-400-normal.woff2') + font('Dev', 'baloo-2', 'baloo-2-devanagari-800-normal.woff2') + font('Ara', 'lalezar', 'lalezar-arabic-400-normal.woff2') +
  `html,body{margin:0;background:transparent}#w{position:relative;display:inline-block;padding:60px 70px;font:200px/.93 Lil,LilX,Dev,Ara,Impact,'Segoe UI Black','Nirmala UI';text-align:center;white-space:nowrap}
   #w.ar{line-height:1.12}#w.ur{line-height:1.3}#w.hi,#w.mr{line-height:1.1}#w.bn,#w.ta{line-height:1.15;font-weight:700}#w>div{grid-area:1/1}#w{display:inline-grid}
   .b{color:#10201C;-webkit-text-stroke:50px #10201C;paint-order:stroke;stroke-linejoin:round;transform:translate(6px,14px)}
   .f{-webkit-text-stroke:10px #10201C;paint-order:stroke;position:relative;z-index:1}`;
const list = JSON.parse(fs.readFileSync(path.join(work, 'list.json'), 'utf8'));
const browser = await puppeteer.launch({ executablePath: CHROME, headless: true, args: ['--force-color-profile=srgb'] });
const page = await browser.newPage();
await page.setViewport({ width: 3400, height: 900 });
await page.setContent(`<style>${css}</style><div id="w"></div>`);
await page.evaluate(() => Promise.all(['Lil', 'LilX', 'Dev', 'Ara'].map((f) => document.fonts.load(`200px ${f}`, 'Ağकع'))));
for (const s of list) {
  await page.evaluate((s) => {
    const w = document.getElementById('w');
    w.className = s.lang;
    w.dir = ['ar', 'ur'].includes(s.lang) ? 'rtl' : 'ltr';
    const words = s.lines.map((l) => l.replace(/&/g, '&amp;')).join('<br>');
    w.innerHTML = `<div class="b">${words}</div><div class="f" style="color:${s.colour}">${words}</div>`;
  }, s);
  const box = await (await page.$('#w')).boundingBox();
  await page.screenshot({ path: path.join(work, `${s.file}.png`), omitBackground: true, clip: box });
}
await browser.close();
console.log(list.length, 'captions drawn');
