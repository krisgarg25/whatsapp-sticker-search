/*
 * The store graphics themselves. Each one is a fixed-size stage (Google Play's exact pixels),
 * composed from a headline, the app's screens and loose stickers.
 */
(function () {
  const { library, chat, section, card, sw, chips, faceMark, logoMark, ic } = UI;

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

  // 1. The whole idea in one picture: your stickers, searchable, inside the chat.
  add('chat', 'phone-01-search-in-chat-1080x1920.png', 1080, 1920, () => stage('t-teal',
    copy(['Stop scrolling.', 'Start [searching].'], 'Find the right WhatsApp sticker in seconds, without leaving the chat.') +
    phone(chat({
      name: 'Riya', who: 'riya',
      messages: [{ from: 'in', text: 'it’s my birthday today!!' }, { from: 'out', text: 'wait, I have the perfect sticker' }],
      sheetOpts: {
        query: 'birthday',
        chipList: CHIPS,
        tiles: ['cakeHbd', 'happyBirthday', 'riyaBday', 'balloonsHbd', 'catParty', 'faceParty', 'gift', 'dogParty', 'cake'],
      },
    }), { y: 596 }) +
    fl('happyBirthday', 792, 404, 286, 11, 4) +
    fl('catParty', -74, 1196, 280, -13, 4) +
    fl('balloons', 880, 1420, 270, 9, 4)));

  // 2. Words on the sticker.
  add('words', 'phone-02-words-on-it-1080x1920.png', 1080, 1920, () => stage('t-cream',
    copy(['Type the', '[words] on it'], 'It reads the text on every sticker, in English and in Hindi.') +
    phone(library({
      status: STATUS, query: 'good night', chipList: CHIPS,
      tiles: ['goodNight', 'catNight', 'arjunNight', 'faceNight', 'goodNightStars', 'shubhRatri', 'catSleep', 'moon', 'dogSleep', 'riya_yawn', 'faceSleep', 'star'],
    }), { y: 596 }) +
    fl('shubhRatri', 770, 250, 300, 9, 4) +
    fl('bahutBadhiya', -70, 1330, 290, -11, 4) +
    fl('kyaBaat', 868, 1500, 270, 10, 4), '--dots-x:0%;--dots-y:42%'));

  // 3. What the sticker shows.
  add('describe', 'phone-03-describe-it-1080x1920.png', 1080, 1920, () => stage('t-ink',
    copy(['Or just', '[describe] it'], 'Search by what a sticker shows. No tagging needed.') +
    phone(library({
      dark: true, status: STATUS, query: 'crying cat', chipList: CHIPS,
      tiles: ['catCry', 'catSob', 'catCryGrey', 'catWhy', 'catSobBlack', 'catShock', 'dogSad', 'riyaNo', 'catSmug', 'kabir_cry', 'catSleep', 'nani_cry'],
    }), { y: 766 }) +
    mag(`<div class="a-search" style="margin:0">${ic('search', 22)}<div class="a-q"><span class="q">crying cat</span><i class="caret"></i></div><span class="a-clear">${ic('close')}</span></div>`,
      { x: 84, y: 618, w: 328, s: 2.86, dark: true, rot: -3 }) +
    fl('catCry', 806, 356, 262, 12, 4) +
    fl('catSob', -76, 1470, 280, -12, 4), '--dots-x:100%;--dots-y:60%'));

  // 4. Who is in it.
  add('faces', 'phone-04-tap-a-face-1080x1920.png', 1080, 1920, () => stage('t-sun',
    copy(['Or tap', 'a [face]'], 'See every sticker a friend is in. Name them once.') +
    phone(library({
      status: STATUS, people: PEOPLE, person: { who: 'riya', title: 'Riya · 14 stickers' }, chipList: CHIPS,
      tiles: [
        { id: 'riya_laugh', tag: 'Riya' }, { id: 'riyaParty', tag: 'Riya' }, { id: 'riyaOk', tag: 'Riya' },
        { id: 'riya_shock', tag: 'Riya' }, { id: 'riya_love', tag: 'Riya' }, { id: 'riya_cry', tag: 'Riya' },
        { id: 'riya_cool', tag: 'Riya' }, { id: 'riya_wink', tag: 'Riya' }, { id: 'riya_yawn', tag: 'Riya' },
      ],
    }), { y: 548 }) +
    fl('riyaOk', 760, 232, 320, 9, 4) +
    fl('arjunBhai', -84, 1420, 290, -10, 4) +
    fl('naniBless', 872, 1486, 280, 10, 4)));

  // 5. Opening it from the chat, with your own keyboard still up.
  add('keyboard', 'phone-05-your-own-keyboard-1080x1920.png', 1080, 1920, () => stage('t-teal',
    phone(chat({
      name: 'Riya', who: 'riya', kb: true, toolbar: true, bubble: true,
      messages: [
        { from: 'out', sticker: 'naniBless' },
        { from: 'in', text: 'it’s nani’s birthday tomorrow' },
        { from: 'out', text: 'omg yes' },
        { from: 'in', text: 'send her the cake one' },
      ],
      box: { selected: 'birthday' },
    }), { x: -40, y: -200, s: 1.9 }) +
    note('select a word,<br>then pick<br>Find sticker', 724, 352, -5, 60) +
    arrow('M318 34 C230 6 110 30 34 110 M34 110 l10 -46 M34 110 l46 -12', 404, 474, 330, 130) +
    note('or just tap the<br>round button', 716, 760, 3, 60) +
    arrow('M96 112 C90 70 62 38 18 22 M18 22 l42 2 M18 22 l24 36', 650, 640, 120, 130) +
    copy(['Keep your own', '[keyboard]'], 'Works with whichever one you already type on.', 'top:1416px') +
    fl('okBye', 826, 56, 250, 10, 2), '--glow-x:30%;--glow-y:36%;--dots-x:100%;--dots-y:100%'));

  // 6. Animated stickers that still move when they arrive.
  add('animated', 'phone-06-animated-1080x1920.png', 1080, 1920, () => stage('t-cream',
    copy(['Animated ones', 'arrive [moving]'], 'Fitted to WhatsApp’s rules first, so they don’t turn up frozen.', '', 660) +
    phone(library({
      status: STATUS, chipList: ['All', 'Saved', 'Animated', 'Arjun', 'Riya', 'People', 'Animals'], chipOn: 'Animated',
      tiles: ['catParty', 'faceLaugh', 'dogHappy', 'kabirLol', 'heart', 'fire', 'haha', 'riyaOk', 'star'].map((id) => ({ id, anim: true })),
    }), { y: 596 }) +
    mag(card([{
      title: 'Fit stickers to WhatsApp’s rules',
      summary: 'WhatsApp only plays a sticker from another app if it is exactly 512 × 512 and under 500 KB. Many of yours aren’t, and arrive frozen or get refused. This fixes them before sending; your originals aren’t touched.',
      end: sw(true),
    }]), { x: 172, y: 1500, w: 340, s: 2.14, rot: -2 }) +
    arrow('M92 14 Q40 70 62 150 M52 34 Q16 80 28 132', 716, 404, 120, 170) +
    fl('faceLaugh', 806, 388, 244, 10, 4), '--dots-x:0%;--dots-y:48%'));

  // 7. Groups, and the ones WhatsApp has saved.
  add('sorted', 'phone-07-sorted-1080x1920.png', 1080, 1920, () => stage('t-mint',
    copy(['Already', '[sorted] for you'], 'Grouped by what they show, plus the ones you’ve saved.', '', 700) +
    phone(library({
      status: STATUS, people: PEOPLE, chipList: ['All', 'Saved', 'Animals', 'Food', 'Emoji', 'Words'], chipOn: 'Animals',
      tiles: ['dogHappy', 'catHappy', 'dogCool', 'catLove', 'catSmug', 'dogParty', 'catShock', 'dogSleep', 'catParty'],
    }), { y: 596 }) +
    mag(`<div style="padding:10px 18px;border-radius:30px;background:var(--surface)">` +
      `<div class="a-chips" style="padding:0;overflow:visible">${chips(['People', 'Characters', 'Animals', 'Food', 'Emoji', 'Words'], 'Animals')}</div>` +
      `<div class="a-chips" style="padding:0 0 0 38px;overflow:visible">${chips(['Saved', 'Things', 'Animated', 'WhatsApp packs', 'Arjun', 'Riya'], '')}</div></div>`,
      { x: -44, y: 1548, w: 520, s: 2.36, rot: -3 }) +
    fl('samosa', 806, 300, 250, 12, 4) +
    fl('dogCool', -78, 1190, 262, -12, 4)));

  // 8. Privacy, in the app's own words.
  add('private', 'phone-08-private-1080x1920.png', 1080, 1920, () => stage('t-ink',
    copy(['[Nothing] leaves', 'your phone'], 'No internet permission. No account. No uploads.') +
    mag(section('Privacy', [
      { title: 'Everything stays on this phone', summary: 'Your stickers, the words and faces found in them, your tags and what you search for are all kept here and nowhere else.' },
      { title: 'No internet access', summary: 'The app doesn’t have Android’s internet permission, so it has no way to send anything anywhere.' },
      { title: 'Your folders are only read', summary: 'The app can look at the sticker folders you chose and nothing else on the phone. It never changes or deletes what is in them.' },
    ]), { x: 100, y: 660, w: 352, s: 2.5, dark: true, rot: 0, lift: true }) +
    fl('lock', 742, 472, 330, 10, 6) +
    `<div class="brandline" style="left:76px;top:1746px;font-size:58px">${logoMark(92)}<span>Sticker Search</span></div>`,
    '--glow-x:50%;--glow-y:60%;--dots-x:0%;--dots-y:100%'));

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
    fl('faceLaugh', 924, 356, 150, 10, 3) +
    mag(`<div class="a-search" style="margin:0;background:#fff">${ic('search', 22)}<div class="a-q"><span class="q">crying cat</span><i class="caret"></i></div></div>`,
      { x: 556, y: 338, w: 300, s: 1.28, rot: -4 }) +
    `</div>`;
  add('feature', 'feature-graphic-1024x500.png', 1024, 500, () => banner());

  // The same banner at GitHub's 2:1, for the repository's social preview (Settings > Social preview).
  add('social', 'github-social-preview-1280x640.png', 1024, 512, () => banner('social'), 1.25);

  window.ASSETS = ASSETS;
})();
