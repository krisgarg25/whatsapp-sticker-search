/*
 * The store graphics themselves. Each one is a fixed-size stage (Google Play's exact pixels),
 * composed from a headline, the app's screens and loose stickers.
 */
(function () {
  const { library, chat, section, card, sw, chips, faceMark, logoMark, ic, maker, soundCard } = UI;

  // ---- composition helpers ----
  const fl = (id, x, y, size, rot = 0, z = 2, cls = '') =>
    `<div class="fl ${cls}" style="left:${x}px;top:${y}px;width:${size}px;height:${size}px;transform:rotate(${rot}deg);z-index:${z}">${Stickers.svg(id)}</div>`;
  const phone = (screen, { x = 131, y, s = 2.15, z = 3 }) =>
    `<div class="phone-wrap" style="left:${x}px;top:${y}px;width:${380 * s}px;height:${800 * s}px;z-index:${z}"><div class="phone" style="transform:scale(${s})">${screen}</div></div>`;
  // [square brackets] in a headline mark the word that becomes a sticker label.
  const copy = (lines, sub, style = '', subWidth = 0) =>
    `<div class="copy" style="${style}"><h1 class="hl">${lines.map((l) => `<span class="l">${l.replace(/\[(.+?)\]/g, '<b class="tag">$1</b>')}</span>`).join('')}</h1>${sub ? `<p class="sub"${subWidth ? ` style="max-width:${subWidth}px"` : ''}>${sub}</p>` : ''}</div>`;
  const note = (text, x, y, rot = -4, size = 64) =>
    `<div class="note" style="left:${x}px;top:${y}px;font-size:${size}px;transform:rotate(${rot}deg)">${text}</div>`;
  const arrow = (d, x, y, w, h) =>
    `<svg class="arrow" style="left:${x}px;top:${y}px" width="${w}" height="${h}" viewBox="0 0 ${w} ${h}"><path d="${d}"/></svg>`;
  // A piece of the app lifted out of the phone and enlarged.
  const mag = (html, { x, y, w, s, dark = false, rot = 0, z = 5, lift = true }) =>
    `<div class="mag ui ${dark ? 'dark' : 'light'}${lift ? ' lift' : ''}" style="left:${x}px;top:${y}px;width:${w}px;transform:rotate(${rot}deg) scale(${s});z-index:${z}">${html}</div>`;
  const stage = (theme, inner, style = '') => `<div class="stage phone-shot ${theme}" style="${style}">${inner}</div>`;

  // ---- one library, shown the same way in every graphic ----
  const STATUS = '1,248 stickers · 412 with text';
  const CHIPS = ['All', 'Saved', 'Arjun', 'Riya', 'People', 'Characters', 'Animals', 'Food', 'Emoji', 'Words', 'Things', 'Animated', 'WhatsApp packs'];
  const PEOPLE = [{ who: 'riya', name: 'Riya' }, { who: 'arjun', name: 'Arjun' }, { who: 'meera', name: '' }, { who: 'nani', name: '' }, { who: 'kabir', name: '' }];

  const ASSETS = [];
  // [scale] photographs the stage at more than one pixel per CSS pixel, for a graphic that is a
  // larger copy of another one.
  const add = (id, file, w, h, html, scale = 1) => ASSETS.push({ id, file, w, h, html, scale });

  // ---- the phone screenshots: one panorama, photographed as eight 1080 x 1920 slices ----
  //
  // Side by side in the Play Store they read as one picture: the colours flow into each other
  // along wavy, die-cut edges, a dashed sticker trail runs the whole way across, and a sticker sits
  // on every join, half in one screenshot and half in the next.
  const W = 1080;
  const H = 1920;
  const THEMES = ['t-teal', 't-cream', 't-ink', 't-sun', 't-mint', 't-teal', 't-cream', 't-ink'];
  const BG = { 't-teal': '#1F7A6D', 't-cream': '#F5EEE0', 't-ink': '#0D2420', 't-sun': '#FFCB3D', 't-mint': '#BFEDE3' };

  // Each join: straight through the headlines (so no colour cuts into text), then a lazy S below.
  const JOINS = [[0, 170, -150], [0, -160, 140], [0, 190, -120], [0, -170, 160], [0, 150, -170], [0, -140, 150], [0, 160, -130]];
  const joinPath = (k) => {
    const X = (k + 1) * W;
    const [a, b, c] = JOINS[k];
    return `M${X + a} 0 L${X + a} 560 C${X + a} 820 ${X + b} 900 ${X + b} 1160 S${X + c} 1680 ${X + c} ${H}`;
  };
  const background = () => {
    let svg = `<svg class="pano-bg" width="${W * 8}" height="${H}" viewBox="0 0 ${W * 8} ${H}"><rect width="${W * 8}" height="${H}" fill="${BG[THEMES[0]]}"/>`;
    for (let k = 0; k < 7; k++) {
      // A soft shadow under each edge, then the next colour, then a white die-cut line on top.
      svg += `<path d="${joinPath(k)} L${W * 8} ${H} L${W * 8} 0 Z" fill="rgba(0,0,0,.16)" transform="translate(-10 0)"/>`;
      svg += `<path d="${joinPath(k)} L${W * 8} ${H} L${W * 8} 0 Z" fill="${BG[THEMES[k + 1]]}"/>`;
      svg += `<path d="${joinPath(k)}" fill="none" stroke="#fff" stroke-width="9" stroke-opacity=".85"/>`;
    }
    // Soft light where each phone sits.
    THEMES.forEach((t, i) => {
      svg += `<radialGradient id="glow${i}" cx="50%" cy="50%" r="50%"><stop offset="0" stop-color="#fff" stop-opacity="${t === 't-ink' || t === 't-teal' ? '.12' : '.38'}"/><stop offset="1" stop-color="#fff" stop-opacity="0"/></radialGradient>` +
        `<ellipse cx="${i * W + 540}" cy="1300" rx="620" ry="700" fill="url(#glow${i})"/>`;
    });
    return svg + `</svg>`;
  };
  // A dashed cut line wandering across all eight, behind the phones.
  const trail = () => {
    let d = `M-40 1230`;
    for (let x = 0; x <= W * 8 + 80; x += 120) d += ` L${x} ${(1240 + 300 * Math.sin(x / 640) + 90 * Math.sin(x / 233)).toFixed(0)}`;
    return `<svg class="trail" width="${W * 8}" height="${H}" viewBox="0 0 ${W * 8} ${H}">` +
      `<path d="${d}" stroke="rgba(0,0,0,.14)" stroke-width="12" stroke-dasharray="34 26" transform="translate(0 5)"/>` +
      `<path d="${d}" stroke="#fff" stroke-width="10" stroke-dasharray="34 26" stroke-opacity=".8"/></svg>`;
  };
  // A sticker on join k, centred on it.
  const seam = (k, id, y, size, rot) =>
    `<div class="fl seam" style="left:${(k + 1) * W - size / 2}px;top:${y}px;width:${size}px;height:${size}px;transform:rotate(${rot}deg)">${Stickers.svg(id)}</div>`;
  const panel = (i, inner, style = '') => `<div class="panel ${THEMES[i]}" style="left:${i * W}px;${style}">${inner}</div>`;

  const PANELS = [
    // 1. The whole idea in one picture: your stickers, searchable, inside the chat.
    () => copy(['Stop scrolling.', 'Start [searching].'], 'Find the right WhatsApp sticker in seconds, without leaving the chat.') +
      phone(chat({
        name: 'Riya', who: 'riya',
        messages: [{ from: 'in', text: 'it’s my birthday today!!' }, { from: 'out', text: 'wait, I have the perfect sticker' }],
        sheetOpts: { query: 'birthday', chipList: CHIPS, tiles: ['cakeHbd', 'happyBirthday', 'riyaBday', 'balloonsHbd', 'catParty', 'faceParty', 'gift', 'dogParty', 'cake'] },
      }), { y: 620 }) +
      fl('happyBirthday', 780, 400, 286, 11, 4) +
      fl('catParty', -60, 1236, 270, -13, 4),

    // 2. Words on the sticker.
    () => copy(['Type the', '[words] on it'], 'It reads the text on every sticker, in English and in Hindi.') +
      phone(library({
        status: STATUS, query: 'good night', chipList: CHIPS,
        tiles: ['goodNight', 'catNight', 'arjunNight', 'faceNight', 'goodNightStars', 'shubhRatri', 'catSleep', 'moon', 'dogSleep', 'riya_yawn', 'faceSleep', 'star'],
      }), { y: 620 }) +
      fl('shubhRatri', 770, 250, 290, 9, 4),

    // 3. What the sticker shows.
    () => copy(['Or just', '[describe] it'], 'Search by what a sticker shows. No tagging needed.') +
      phone(library({
        dark: true, status: STATUS, query: 'crying cat', chipList: CHIPS,
        tiles: ['catCry', 'catSob', 'catCryGrey', 'catWhy', 'catSobBlack', 'catShock', 'dogSad', 'riyaNo', 'catSmug', 'kabir_cry', 'catSleep', 'nani_cry'],
      }), { y: 780 }) +
      mag(`<div class="a-search" style="margin:0">${ic('search', 22)}<div class="a-q"><span class="q">crying cat</span><i class="caret"></i></div><span class="a-clear">${ic('close')}</span></div>`,
        { x: 84, y: 632, w: 328, s: 2.86, dark: true, rot: -3 }) +
      fl('catCry', 806, 356, 250, 12, 4),

    // 4. New: make stickers that talk.
    () => copy(['Make stickers', 'that [talk]'], 'Add your voice, a bit of a song, or the sound from any video.', '', 820) +
      phone(maker({ who: 'riya', shape: 'Circle' }), { y: 640 }) +
      mag(soundCard({ len: '4.7 s of up to 10 s', range: '1.2 s to 5.9 s · your recording' }), { x: 40, y: 1540, w: 330, s: 2.45, rot: 1.5 }) +
      fl('aaah', 800, 300, 250, 11, 4),

    // 5. Who is in it.
    () => copy(['Or tap', 'a [face]'], 'See every sticker a friend is in. Name them once.') +
      phone(library({
        status: STATUS, people: PEOPLE, person: { who: 'riya', title: 'Riya · 14 stickers' }, chipList: CHIPS,
        tiles: [
          { id: 'riya_laugh', tag: 'Riya' }, { id: 'riyaParty', tag: 'Riya' }, { id: 'riyaOk', tag: 'Riya' },
          { id: 'riya_shock', tag: 'Riya' }, { id: 'riya_love', tag: 'Riya' }, { id: 'riya_cry', tag: 'Riya' },
          { id: 'riya_cool', tag: 'Riya' }, { id: 'riya_wink', tag: 'Riya' }, { id: 'riya_yawn', tag: 'Riya' },
        ],
      }), { y: 572 }) +
      fl('riyaOk', 760, 232, 300, 9, 4),

    // 6. Opening it from the chat, with your own keyboard still up.
    () => phone(chat({
      name: 'Riya', who: 'riya', kb: true, toolbar: true, bubble: true,
      messages: [
        { from: 'out', sticker: 'naniBless' },
        { from: 'in', text: 'it’s nani’s birthday tomorrow' },
        { from: 'out', text: 'omg yes' },
        { from: 'in', text: 'send her the cake one' },
      ],
      box: { selected: 'birthday' },
    }), { x: 30, y: -200, s: 1.9 }) +
      note('select a word,<br>then pick<br>Find sticker', 744, 352, -5, 58) +
      arrow('M318 34 C230 6 110 30 34 110 M34 110 l10 -46 M34 110 l46 -12', 474, 474, 330, 130) +
      note('or just tap the<br>round button', 726, 760, 3, 58) +
      arrow('M96 112 C90 70 62 38 18 22 M18 22 l42 2 M18 22 l24 36', 690, 640, 120, 130) +
      copy(['Keep your own', '[keyboard]'], 'Works with whichever one you already type on.', 'top:1416px'),

    // 7. Animated stickers that still move when they arrive; sound ones get their own group.
    () => copy(['Animated ones', 'arrive [moving]'], 'Fitted to WhatsApp’s rules first. Sound stickers get their own group.', '', 700) +
      phone(library({
        status: STATUS, chipList: ['All', 'Saved', 'Animated', 'Sound', 'Arjun', 'Riya', 'People'], chipOn: 'Animated',
        tiles: [
          { id: 'catParty', anim: true }, { id: 'faceLaugh', sound: true }, { id: 'dogHappy', anim: true },
          { id: 'kabirLol', anim: true }, { id: 'haha', sound: true }, { id: 'fire', anim: true },
          { id: 'heart', anim: true }, { id: 'riyaOk', anim: true }, { id: 'star', anim: true },
        ],
      }), { y: 620 }) +
      mag(card([{
        title: 'Fit stickers to WhatsApp’s rules',
        summary: 'WhatsApp only plays a sticker from another app if it is exactly 512 × 512 and under 500 KB. This fixes them before sending; your originals aren’t touched.',
        end: sw(true),
      }]), { x: 150, y: 1520, w: 340, s: 2.14, rot: -2 }) +
      fl('faceLaugh', 806, 396, 236, 10, 4),

    // 8. Privacy, in the app's own words.
    () => copy(['[Nothing] leaves', 'your phone'], 'No internet permission. No account. No uploads.') +
      mag(section('Privacy', [
        { title: 'Everything stays on this phone', summary: 'Your stickers, the words and faces found in them, your tags, your sounds and what you search for are all kept here.' },
        { title: 'No internet access', summary: 'The app doesn’t have Android’s internet permission, so it has no way to send anything anywhere.' },
        { title: 'Microphone only when you record', summary: 'It listens only while you record a sound for a sticker, and only if you allow it.' },
      ]), { x: 100, y: 660, w: 352, s: 2.5, dark: true, rot: 0, lift: true }) +
      fl('lock', 742, 472, 320, 10, 6) +
      `<div class="brandline" style="left:200px;top:1760px;font-size:58px">${logoMark(92)}<span>Sticker Search</span></div>`,
  ];

  const SLICES = [
    'phone-01-search-in-chat-1080x1920.png',
    'phone-02-words-on-it-1080x1920.png',
    'phone-03-describe-it-1080x1920.png',
    'phone-04-stickers-that-talk-1080x1920.png',
    'phone-05-tap-a-face-1080x1920.png',
    'phone-06-your-own-keyboard-1080x1920.png',
    'phone-07-animated-1080x1920.png',
    'phone-08-private-1080x1920.png',
  ];

  add('phones', 'phone-panorama-8640x1920.png', W * 8, H, () =>
    `<div class="stage pano">` + background() + `<div class="pano-dots"></div>` + trail() +
    PANELS.map((p, i) => panel(i, p())).join('') +
    seam(0, 'kyaBaat', 1130, 290, -9) +
    seam(1, 'bahutBadhiya', 1430, 290, 8) +
    seam(2, 'speaker', 990, 300, -8) +
    seam(3, 'micLoud', 1520, 290, 9) +
    seam(4, 'arjunBhai', 1060, 290, -10) +
    seam(5, 'catParty', 1040, 270, 9) +
    seam(6, 'okBye', 1520, 250, -8) +
    `</div>`);
  ASSETS[ASSETS.length - 1].slices = SLICES;

  // The feature graphic: the banner across the top of the listing.
  const banner = (cls = '') =>
    `<div class="stage feature ${cls} t-teal">` +
    `<div class="brandline">${faceMark(40)}<span>Sticker Search</span></div>` +
    copy(['Find the', 'right [sticker]', 'in seconds.']) +
    fl('lol', 548, 22, 150, -12, 3) +
    fl('chaiText', 866, 8, 160, 10, 3) +
    fl('catCry', 668, 70, 236, -5, 4) +
    fl('riyaOk', 858, 196, 178, 9, 3) +
    fl('kyaBaat', 520, 196, 156, -8, 3) +
    fl('speaker', 896, 372, 118, 10, 5) +
    mag(`<div class="a-search" style="margin:0;background:#fff">${ic('search', 22)}<div class="a-q"><span class="q">crying cat</span><i class="caret"></i></div></div>`,
      { x: 556, y: 338, w: 300, s: 1.28, rot: -4 }) +
    `</div>`;
  add('feature', 'feature-graphic-1024x500.png', 1024, 500, () => banner());

  // The same banner at GitHub's 2:1, for the repository's social preview (Settings > Social preview).
  add('social', 'github-social-preview-1280x640.png', 1024, 512, () => banner('social'), 1.25);

  window.ASSETS = ASSETS;
})();
