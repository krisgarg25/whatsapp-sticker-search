// Draws the 3D decorations (src/props.html) into src/props/. Only needed after changing one.
//   node render-props.mjs [name]
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath, pathToFileURL } from 'node:url';
import puppeteer from 'puppeteer-core';

const root = path.dirname(fileURLToPath(import.meta.url));
const CHROME = [process.env.CHROME_PATH, 'C:/Program Files/Google/Chrome/Application/chrome.exe', 'C:/Program Files (x86)/Microsoft/Edge/Application/msedge.exe', '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome', '/usr/bin/google-chrome'].find((p) => p && fs.existsSync(p));
const browser = await puppeteer.launch({ executablePath: CHROME, headless: true, args: ['--ignore-gpu-blocklist', '--force-color-profile=srgb'] });
const page = await browser.newPage();
page.on('pageerror', (e) => console.error('page error:', e.message));
await page.goto(pathToFileURL(path.join(root, 'src/props.html')).href);
const names = await page.evaluate(() => window.NAMES);
for (const n of names) {
  if (process.argv[2] && process.argv[2] !== n) continue;
  const url = await page.evaluate((x) => window.draw(x), n);
  fs.writeFileSync(path.join(root, 'src/props', `${n}.png`), Buffer.from(url.split(',')[1], 'base64'));
  console.log(n);
}
await browser.close();
