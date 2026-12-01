# Store listing

The text and graphics for Sticker Search's Play Store listing, and the banner and screenshots used in the repository's [README](../README.md).

- [`listing-copy.md`](listing-copy.md): the app name, short description and full description, ready to paste into the Play Console.
- [`out/`](out): the finished graphics.
- [`src/`](src): the pages they are photographed from. Each graphic is a fixed-size HTML stage built from a headline, the app's screens and loose stickers, all drawn in code. No real chats or people appear in them.

## Graphics

| File in `out/` | Used for | Size |
| --- | --- | --- |
| `app-icon-512x512.png` | Play Store app icon | 512 × 512 |
| `feature-graphic-1024x500.png` | Play Store feature graphic, README banner | 1024 × 500 |
| `phone-01` … `phone-08` | Play Store phone screenshots, in upload order. They are slices of one panorama, so they join up side by side | 1080 × 1920 |
| `phone-panorama-8640x1920.png` | The panorama the eight are cut from (not uploaded) | 8640 × 1920 |
| `github-social-preview-1280x640.png` | GitHub social preview (repository Settings → Social preview) | 1280 × 640 |

## Rendering

Needs Node.js, and Chrome or Edge installed. Set `CHROME_PATH` if the browser isn't in a usual place.

```bash
npm install
node render.mjs            # every graphic
node render.mjs phone-03   # only the ones whose file name contains this
```

To change a graphic, edit `src/shots.js` and render again. Open `preview.html` to see them all on one page.
