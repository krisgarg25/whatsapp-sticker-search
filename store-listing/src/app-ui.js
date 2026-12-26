/*
 * The app's screens, rebuilt in HTML from its own layouts, colours and wording
 * (res/layout, res/values/colors.xml, strings.xml). Inside a phone, one CSS pixel is one dp.
 */
(function () {
  const ICON = {
    keyboard: 'M20,5H4C2.9,5 2.01,5.9 2.01,7L2,17c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V7C22,5.9 21.1,5 20,5zM11,8h2v2h-2V8zM11,11h2v2h-2V11zM8,8h2v2H8V8zM8,11h2v2H8V11zM7,13H5v-2h2V13zM7,10H5V8h2V10zM16,17H8v-2h8V17zM16,13h-2v-2h2V13zM16,10h-2V8h2V10zM19,13h-2v-2h2V13zM19,10h-2V8h2V10z',
    info: 'M11,7h2v2h-2zM11,11h2v6h-2zM12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM12,20c-4.41,0 -8,-3.59 -8,-8s3.59,-8 8,-8 8,3.59 8,8 -3.59,8 -8,8z',
    up: 'M12,8l-6,6 1.41,1.41L12,10.83l4.59,4.58L18,14z',
    packAdd: 'M4,6H2v14c0,1.1 0.9,2 2,2h14v-2H4V6zM20,2H8c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V4c0,-1.1 -0.9,-2 -2,-2zM19,11h-4v4h-2v-4H9V9h4V5h2v4h4v2z',
    selAll: 'M3,5h2V3c-1.1,0 -2,0.9 -2,2zM3,13h2v-2H3v2zM7,21h2v-2H7v2zM3,9h2V7H3v2zM13,3h-2v2h2V3zM19,3v2h2c0,-1.1 -0.9,-2 -2,-2zM5,21v-2H3c0,1.1 0.9,2 2,2zM3,17h2v-2H3v2zM9,3H7v2h2V3zM11,21h2v-2h-2v2zM19,13h2v-2h-2v2zM19,21c1.1,0 2,-0.9 2,-2h-2v2zM19,9h2V7h-2v2zM19,17h2v-2h-2v2zM15,21h2v-2h-2v2zM15,5h2V3h-2v2zM7,17h10V7H7v10zM9,9h6v6H9V9z',
    tagIc: 'M17.63,5.84C17.27,5.33 16.67,5 16,5L5,5.01C3.9,5.01 3,5.9 3,7v10c0,1.1 0.9,1.99 2,1.99L16,19c0.67,0 1.27,-0.33 1.63,-0.84L22,12l-4.37,-6.16z',
    sendIc: 'M2.01,21L23,12 2.01,3 2,10l15,2 -15,2z',
    text: 'M2.5,4v3h5v12h3V7h5V4h-13zM21.5,9h-9v3h3v7h3v-7h3V9z',
    search: 'M15.5,14h-0.79l-0.28,-0.27C15.41,12.59 16,11.11 16,9.5 16,5.91 13.09,3 9.5,3S3,5.91 3,9.5 5.91,16 9.5,16c1.61,0 3.09,-0.59 4.23,-1.57l0.27,0.28v0.79l5,4.99L20.49,19l-4.99,-5zM9.5,14C7.01,14 5,11.99 5,9.5S7.01,5 9.5,5 14,7.01 14,9.5 11.99,14 9.5,14z',
    lock: 'M18,8h-1V6c0,-2.76 -2.24,-5 -5,-5S7,3.24 7,6v2H6c-1.1,0 -2,0.9 -2,2v10c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V10c0,-1.1 -0.9,-2 -2,-2zM12,17c-1.1,0 -2,-0.9 -2,-2s0.9,-2 2,-2 2,0.9 2,2 -0.9,2 -2,2zM15.1,8H8.9V6c0,-1.71 1.39,-3.1 3.1,-3.1 1.71,0 3.1,1.39 3.1,3.1v2z',
    help: 'M11,18h2v-2h-2v2zM12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM12,20c-4.41,0 -8,-3.59 -8,-8s3.59,-8 8,-8 8,3.59 8,8 -3.59,8 -8,8zM12,6c-2.21,0 -4,1.79 -4,4h2c0,-1.1 0.9,-2 2,-2s2,0.9 2,2c0,2 -3,1.75 -3,5h2c0,-2.25 3,-2.5 3,-5 0,-2.21 -1.79,-4 -4,-4z',
    settings: 'M19.14,12.94c0.04,-0.3 0.06,-0.61 0.06,-0.94c0,-0.32 -0.02,-0.64 -0.07,-0.94l2.03,-1.58c0.18,-0.14 0.23,-0.41 0.12,-0.61l-1.92,-3.32c-0.12,-0.22 -0.37,-0.29 -0.59,-0.22l-2.39,0.96c-0.5,-0.38 -1.03,-0.7 -1.62,-0.94L14.4,2.81c-0.04,-0.24 -0.24,-0.41 -0.48,-0.41h-3.84c-0.24,0 -0.43,0.17 -0.47,0.41L9.25,5.35C8.66,5.59 8.12,5.92 7.63,6.29L5.24,5.33c-0.22,-0.08 -0.47,0 -0.59,0.22L2.74,8.87C2.62,9.08 2.66,9.34 2.86,9.48l2.03,1.58C4.84,11.36 4.8,11.69 4.8,12s0.02,0.64 0.07,0.94l-2.03,1.58c-0.18,0.14 -0.23,0.41 -0.12,0.61l1.92,3.32c0.12,0.22 0.37,0.29 0.59,0.22l2.39,-0.96c0.5,0.38 1.03,0.7 1.62,0.94l0.36,2.54c0.05,0.24 0.24,0.41 0.48,0.41h3.84c0.24,0 0.44,-0.17 0.47,-0.41l0.36,-2.54c0.59,-0.24 1.13,-0.56 1.62,-0.94l2.39,0.96c0.22,0.08 0.47,0 0.59,-0.22l1.92,-3.32c0.12,-0.22 0.07,-0.47 -0.12,-0.61L19.14,12.94zM12,15.6c-1.98,0 -3.6,-1.62 -3.6,-3.6s1.62,-3.6 3.6,-3.6s3.6,1.62 3.6,3.6S13.98,15.6 12,15.6z',
    play: 'M8,5v14l11,-7z',
    folder: 'M10,4H4c-1.1,0 -1.99,0.9 -1.99,2L2,18c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V8c0,-1.1 -0.9,-2 -2,-2h-8l-2,-2z',
    close: 'M19,6.41L17.59,5 12,10.59 6.41,5 5,6.41 10.59,12 5,17.59 6.41,19 12,13.41 17.59,19 19,17.59 13.41,12z',
    back: 'M20,11H7.83l5.59,-5.59L12,4l-8,8 8,8 1.41,-1.41L7.83,13H20v-2z',
    more: 'M12,8c1.1,0 2,-0.9 2,-2s-0.9,-2 -2,-2 -2,0.9 -2,2 0.9,2 2,2zM12,10c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2zM12,16c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2z',
    send: 'M2.01,21L23,12 2.01,3 2,10l15,2 -15,2z',
    backspace: 'M22,3H7c-0.69,0 -1.23,0.35 -1.59,0.88L0,12l5.41,8.11c0.36,0.53 0.9,0.89 1.59,0.89h15c1.1,0 2,-0.9 2,-2V5c0,-1.1 -0.9,-2 -2,-2zM19,15.59L17.59,17 14,13.41 10.41,17 9,15.59 12.59,12 9,8.41 10.41,7 14,10.59 17.59,7 19,8.41 15.41,12 19,15.59z',
    shift: 'M12,4 L3,13 h5 v7 h8 v-7 h5z',
    enter: 'M19,7v4H5.83l3.58,-3.59L8,6l-6,6 6,6 1.41,-1.41L5.83,13H21V7z',
    volume: 'M3,9v6h4l5,5V4L7,9H3zM16.5,12c0,-1.77 -1.02,-3.29 -2.5,-4.03v8.05c1.48,-0.73 2.5,-2.25 2.5,-4.02zM14,3.23v2.06c2.89,0.86 5,3.54 5,6.71s-2.11,5.85 -5,6.71v2.06c4.01,-0.91 7,-4.49 7,-8.77s-2.99,-7.86 -7,-8.77z',
    mic: 'M12,14c1.66,0 2.99,-1.34 2.99,-3L15,5c0,-1.66 -1.34,-3 -3,-3S9,3.34 9,5v6c0,1.66 1.34,3 3,3zM17.3,11c0,3 -2.54,5.1 -5.3,5.1S6.7,14 6.7,11H5c0,3.41 2.72,6.23 6,6.72V21h2v-3.28c3.28,-0.48 6,-3.3 6,-6.72h-1.7z',
    note: 'M12,3v10.55c-0.59,-0.34 -1.27,-0.55 -2,-0.55 -2.21,0 -4,1.79 -4,4s1.79,4 4,4 4,-1.79 4,-4V7h4V3h-6z',
    movie: 'M18,4l2,4h-3l-2,-4h-2l2,4h-3l-2,-4H8l2,4H7L5,4H4c-1.1,0 -1.99,0.9 -1.99,2L2,18c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V4h-4z',
    stop: 'M6,6h12v12H6z',
    check: 'M9,16.17L4.83,12l-1.42,1.41L9,19 21,7l-1.41,-1.41z',
    eq: 'M7,18h2V6H7v12zM11,22h2V2h-2v20zM3,14h2v-4H3v4zM15,18h2V6h-2v12zM19,10v4h2v-4h-2z',
    add: 'M19,13h-6v6h-2v-6H5v-2h6V5h2v6h6v2z',
  };
  // The logo, as one path on a 256 grid: the eyes and smile are holes.
  const FACE = 'M28 128 A100 100 0 1 0 228 128 A100 100 0 1 0 28 128 Z M70 110 A14 14 0 1 0 98 110 A14 14 0 1 0 70 110 Z M177.55 134.28 A35 35 0 1 1 190.28 121.55 L212.33 143.6 A9 9 0 0 1 199.6 156.33 Z M140 104 A20 20 0 1 0 180 104 A20 20 0 1 0 140 104 Z M146.97 167.97 A66 66 0 0 1 77.03 167.97 A8 8 0 0 1 85.5 154.4 A50 50 0 0 0 138.5 154.4 A8 8 0 0 1 146.97 167.97 Z';

  const ic = (name, size = 24, cls = '') =>
    `<svg class="ic ${cls}" viewBox="0 0 24 24" width="${size}" height="${size}" aria-hidden="true"><path fill="currentColor" d="${ICON[name]}"/></svg>`;
  const faceMark = (size, color = '#fff') =>
    `<svg viewBox="28 28 200 200" width="${size}" height="${size}" aria-hidden="true"><path fill="${color}" fill-rule="evenodd" d="${FACE}"/></svg>`;
  /** The mark as it sits in the app's top bar and on the launcher: the face on a rounded teal square. */
  const logoMark = (size) =>
    `<svg viewBox="0 0 40 40" width="${size}" height="${size}" aria-hidden="true"><rect width="40" height="40" rx="12" fill="#1F7A6D"/><g transform="translate(1.44 1.44) scale(.145)"><path fill="#fff" fill-rule="evenodd" d="${FACE}"/></g></svg>`;

  const esc = (s) => String(s).replace(/&/g, '&amp;').replace(/</g, '&lt;');
  const chips = (list, on) => list.map((c) => `<span class="chip${c === on ? ' on' : ''}">${esc(c)}</span>`).join('');
  // In the app each group shows its first sticker, in small, beside its name.
  const GROUP_PIC = { Saved: 'heart', Arjun: 'arjunBhai', Riya: 'riyaOk', People: 'meeraWow', Characters: 'ghost', Animals: 'catHappy', Food: 'chai', Emoji: 'faceLaugh', Words: 'lol', Things: 'gift', Animated: 'catParty', Sound: 'speaker', 'WhatsApp packs': 'star' };
  const groups = (list, on) => list.map((c) => `<span class="chip pic${c === on ? ' on' : ''}">${GROUP_PIC[c] ? `<i class="gp">${Stickers.svg(GROUP_PIC[c])}</i>` : ''}${esc(c)}</span>`).join('');
  const typed = (q, hint) => (q ? `<span class="q">${esc(q)}</span><i class="caret"></i>` : `<span class="hint">${esc(hint)}</span>`);

  const statusBar = () =>
    `<div class="a-status"><span>9:41</span><i class="cam"></i><span class="sys">` +
    `<svg viewBox="0 0 16 12" width="16" height="12"><path fill="currentColor" d="M8 2.2c2.2 0 4.2.9 5.7 2.3l1.2-1.3C13.100 1.500 10.700.5 8 .5S2.900 1.500 1.100 3.200l1.200 1.300C3.800 3.100 5.800 2.200 8 2.200zm0 3.300c1.300 0 2.500.5 3.400 1.400l1.200-1.300C11.400 4.500 9.800 3.800 8 3.800s-3.400.7-4.600 1.800l1.200 1.300C5.500 6 6.700 5.500 8 5.500zM8 11.500l2.300-2.500C9.700 8.400 8.900 8.100 8 8.100s-1.700.3-2.300.9L8 11.500z"/></svg>` +
    `<svg viewBox="0 0 14 12" width="14" height="12"><path fill="currentColor" d="M0 12h14V0z"/></svg>` +
    `<svg viewBox="0 0 22 12" width="22" height="12"><rect x=".6" y=".6" width="18.800" height="10.800" rx="3" fill="none" stroke="currentColor" stroke-width="1.200" opacity=".5"/><rect x="2.200" y="2.200" width="13" height="7.600" rx="1.600" fill="currentColor"/><rect x="20.300" y="4" width="1.500" height="4" rx=".7" fill="currentColor" opacity=".5"/></svg>` +
    `</span></div>`;

  const tile = (t) => {
    const s = typeof t === 'string' ? { id: t } : t;
    if (s.out) return `<div class="cell"><div class="tile gap${s.selected ? ' sel' : ''}"></div></div>`;
    return `<div class="cell"><div class="tile${s.selected ? ' sel' : ''}">${Stickers.svg(s.id)}</div>` +
      (s.tag ? `<span class="tagl">${esc(s.tag)}</span>` : '') +
      (s.sound ? `<span class="moving snd">${ic('volume', 12)}</span>` : s.anim ? `<span class="moving">${ic('play', 12)}</span>` : '') + `</div>`;
  };

  /** people: [{ who, name }]; an empty name is someone still to be named. */
  const faces = (people, on, prompt) => {
    if (!people || !people.length) return '';
    return `<div class="a-faces${on ? ' picked' : ''}">` + people.map((p) =>
      `<div class="a-face${p.who === on ? ' on' : ''}${!p.name && prompt ? ' todo' : ''}"><div class="ring">${Stickers.faceOf(p.who)}</div><div class="lbl">${esc(p.name || prompt || p.count)}</div></div>`).join('') + `</div>`;
  };

  /** [head] goes on the teal band at the top, which runs up behind the clock. */
  const screen = (inner, { dark = false, cls = '', head = '' } = {}) =>
    `<div class="screen ui ${dark ? 'dark' : 'light'} ${cls}">${head ? `<div class="a-head">${statusBar()}${head}</div>` : statusBar()}${inner}<i class="a-nav"></i></div>`;
  const brandTop = (status) =>
    `<div class="a-top">${logoMark(36)}<div class="a-id"><div class="a-title">Sticker Search</div><div class="a-sub">${esc(status)}</div></div>` +
    `<span class="a-ib">${ic('help')}</span><span class="a-ib">${ic('settings')}</span></div>`;
  /** The top of any other screen: a way back and its name. */
  const backTop = (title, end = '') => `<div class="a-top mk-top">${ic('back')}<div class="a-id"><div class="a-title">${esc(title)}</div></div>${end}</div>`;

  /** The main screen: search on top, then what narrows it, then the stickers. */
  function library({ dark, status, query, people, person, chipList, chipOn = 'All', tiles, selected }) {
    return screen(
      (people ? `<div class="a-people-h"><span class="sec">People</span><span class="a-i">${ic('info', 22)}</span><span class="hint">Tap to filter · hold to name</span></div>` + faces(people, person && person.who, 'Name?') : '') +
      `<div class="a-chips">${groups(chipList, chipOn)}</div>` +
      (person ? `<div class="a-personbar"><span class="pt">${esc(person.title)}</span><span class="btn tonal">Rename</span><span class="btn text">Show all</span></div>` : '') +
      `<div class="a-grid">${tiles.map(tile).join('')}</div>` + (selected ? selBar(selected) : ''),
      { dark, head: brandTop(status) + `<div class="a-search">${ic('search', 22)}<div class="a-q">${typed(query, 'Search your stickers')}</div><span class="a-clear">${ic(query ? 'close' : 'info')}</span></div>` });
  }

  /** The sheet that slides up over a chat. */
  function sheet({ query, people, person, chipList, chipOn = 'All', tiles, gridH = 340, footer = 'Tap a sticker to send it', keyboard }) {
    return `<div class="sheet${keyboard ? ' over-kb' : ''}"><div class="sh-handle"><i></i></div>` +
      `<div class="sh-search">${ic('search')}<div class="a-q">${typed(query, 'Search your stickers')}</div>${query ? ic('close', 24, 'dim') : ''}</div>` +
      faces(people, person) +
      `<div class="sh-chips">${chips(chipList, chipOn)}</div>` +
      `<div class="sh-grid" style="height:${gridH}px">${tiles.map(tile).join('')}</div>` +
      `<div class="sh-foot">${esc(footer)}</div></div>`;
  }

  function keyboard() {
    const row = (keys) => `<div class="kr">${keys.split('').map((k) => `<span class="k">${k}</span>`).join('')}</div>`;
    return `<div class="kb"><div class="ks"><span>birthday</span><span>birthdays</span><span>birth</span></div>` +
      row('qwertyuiop') + `<div class="kr in">${'asdfghjkl'.split('').map((k) => `<span class="k">${k}</span>`).join('')}</div>` +
      `<div class="kr"><span class="k sp w">${ic('shift', 20)}</span>${'zxcvbnm'.split('').map((k) => `<span class="k">${k}</span>`).join('')}<span class="k sp w">${ic('backspace', 20)}</span></div>` +
      `<div class="kr"><span class="k sp w2">?123</span><span class="k">,</span><span class="k space"></span><span class="k">.</span><span class="k go w2">${ic('enter', 20)}</span></div></div>`;
  }

  /**
   * A chat in some messaging app, with whatever of ours is on top of it. It is deliberately plain:
   * the chat belongs to another app and is only there to show where the stickers open.
   * messages: [{ from: 'in' | 'out', text } | { from, sticker }]
   */
  function chat({ dark, name, who, messages, box, toolbar, bubble, sheetOpts, kb, ime }) {
    const msgs = messages.map((m) => m.sticker
      ? `<div class="msg-stk ${m.from}">${Stickers.svg(m.sticker)}</div>`
      : `<div class="msg ${m.from}">${esc(m.text)}</div>`).join('');
    const boxText = box && box.selected
      ? `${esc(box.before || '')}<span class="selw">${esc(box.selected)}<i class="h l"></i><i class="h r"></i></span>`
      : box && box.text ? esc(box.text) : `<span class="hint">Message</span>`;
    return screen(
      `<div class="c-top">${ic('back')}<span class="c-av">${Stickers.faceOf(who)}</span><div class="c-id"><div class="c-name">${esc(name)}</div><div class="c-st">online</div></div>${ic('more')}</div>` +
      `<div class="c-body">${msgs}</div>` +
      `<div class="c-input"><div class="c-box">${boxText}</div><span class="c-send">${ic('send', 22)}</span>` +
      (toolbar ? `<div class="seltb"><span>Cut</span><span>Copy</span><span>Paste</span><span class="mine">Find sticker</span>${ic('more', 20)}</div>` : '') +
      (bubble ? `<span class="bubble">${faceMark(30)}</span>` : '') + `</div>` +
      (kb ? keyboard() : '') + (ime ? panel(ime) : '') +
      (sheetOpts ? `<i class="scrim"></i>` + sheet({ ...sheetOpts, keyboard: kb }) : ''),
      { dark, cls: 'chat' + (kb || ime ? ' has-kb' : '') + (sheetOpts ? ' has-sheet' : '') + (toolbar ? ' has-toolbar' : '') });
  }

  /** A sound's wave: bars, with the chosen part [a, b) (fractions) picked out. */
  function wave(n, a, b, seed = 7) {
    let x = seed;
    const rnd = () => ((x = (x * 9301 + 49297) % 233280) / 233280);
    const bars = [];
    for (let i = 0; i < n; i++) {
      const t = i / n;
      // Bursts of sound with quiet between them, like a voice.
      const env = Math.max(0, Math.sin(t * Math.PI * 5.3 + 0.4)) ** 0.6 * (0.55 + 0.45 * Math.sin(t * 9.1)) + 0.06;
      const h = Math.max(0.06, Math.min(1, env * (0.55 + rnd() * 0.6)));
      bars.push(`<i style="height:${(h * 100).toFixed(0)}%" class="${t >= a && t < b ? 'in' : ''}"></i>`);
    }
    return `<div class="wv"><div class="wv-bars">${bars.join('')}</div><div class="wv-win" style="left:calc(10px + (100% - 20px) * ${a});width:calc((100% - 20px) * ${b - a})"><i class="g l"></i><i class="g r"></i></div><i class="wv-head" style="left:calc(10px + (100% - 20px) * ${a + (b - a) * 0.42})"></i></div>`;
  }

  /** The sound part of the maker: the wave, what is chosen, and a play button. */
  const soundCard = ({ len = '4.7 s of up to 10 s', range = '1.2 s to 5.9 s · your recording', a = 0.16, b = 0.6 } = {}) =>
    `<div class="mk-card">${wave(64, a, b)}<div class="mk-row"><span class="mk-play">${ic('stop', 20)}</span><div class="mk-tx"><div class="mk-len">${esc(len)}</div><div class="mk-rng">${esc(range)}</div></div><span class="btn text">Remove</span></div></div>`;

  /** A photo made into a round sticker, the way the maker draws one: white outline, sky behind. */
  const photoSticker = (who, size = 180) =>
    `<div class="photo-stk" style="width:${size}px;height:${size}px"><div class="ps-in">${Stickers.faceOf(who)}</div></div>`;

  /** The sound sticker maker. */
  function maker({ dark, who = 'riya', shape = 'Circle', sound = {} }) {
    const seg = ['Rounded', 'Circle', 'Whole'].map((t) => `<span class="${t === shape ? 'on' : ''}">${t === shape ? ic('check', 16) : ''}${t}</span>`).join('');
    return screen(
      `<div class="mk-body">` +
      `<div class="mk-sec">1 · Picture</div>` +
      `<div class="mk-card"><div class="mk-stage">${photoSticker(who, 196)}<span class="mk-fab">${ic('volume', 22)}</span></div><div class="mk-seg">${seg}</div></div>` +
      `<div class="mk-sec">2 · Sound</div>` + soundCard(sound) +
      `<div class="mk-src"><span>${ic('mic', 20)}Record again</span><span>${ic('note', 20)}Audio file</span><span>${ic('movie', 20)}From a video</span></div>` +
      `</div>` +
      `<div class="mk-bottom"><div class="mk-ready">Ready · 4.7 s of sound</div><div class="mk-save">${ic('check', 20)}Save sound sticker</div></div>`,
      { dark, cls: 'mk', head: backTop('New sound sticker', `<span class="a-ib">${ic('info')}</span>`) });
  }

  /** The Sounds tab: the way into the maker, and the ones made so far. */
  function soundsTab({ dark, made }) {
    return screen(
      `<div class="st-body"><div class="st-hero"><i class="st-art">${Stickers.svg('haha')}</i>${ic('eq', 30)}<div class="st-h">Stickers that talk</div><div class="st-p">Pick a photo or one of your stickers, record your voice or take a sound from a song or a video.</div><div class="mk-save">${ic('add', 20)}Make a sound sticker</div></div>` +
      `<div class="st-chat">${ic('volume', 22)}<div><b>6 sound stickers in your chats</b><span>Search shows them under Sound</span></div></div>` +
      `<div class="a-people-h"><span class="sec">Made here</span><span class="a-i">${ic('info', 22)}</span><span class="hint">Tap to use · speaker to hear</span></div>` +
      `<div class="st-grid">${made.map((m) => `<div class="st-tile"><div class="tile">${m.who ? photoSticker(m.who, 112) : Stickers.svg(m.id)}<span class="st-spk">${ic('volume', 18)}</span></div><div class="st-n">${esc(m.name)}</div><div class="st-l">${esc(m.len)} of sound</div></div>`).join('')}</div></div>` +
      `<div class="st-tabs"><span>${ic('search')}Stickers</span><span class="on">${ic('eq')}Sounds</span></div>`,
      { dark, cls: 'sounds', head: brandTop('1,248 stickers · 412 with text') });
  }

  /** The sticker keyboard, in the place of the user's own: search, groups (or what waits to be sent), stickers, the way back. */
  function panel({ query, count = '986', chipList, chipOn = 'All', tiles, waiting, h = 300 }) {
    return `<div class="ime" style="height:${h}px"><div class="im-bar">${ic('search', 20)}<div class="im-q">${typed(query, 'Search your stickers')}</div><span class="im-n">${esc(count)}</span>${ic('up', 24)}</div>` +
      (waiting ? `<div class="im-wait">${esc(waiting)}</div>` : `<div class="im-chips">${chips(chipList, chipOn)}</div>`) +
      `<div class="im-grid">${tiles.map(tile).join('')}</div>` +
      `<div class="im-keys"><span class="s">${ic('keyboard', 22)}</span><span class="w">Back to keyboard</span><span class="s">${ic('close', 22)}</span></div></div>`;
  }

  /** What shows once stickers are selected on the main screen. */
  const selBar = (n) => `<div class="selbar"><div class="sb-top">${ic('close', 24)}<span>${n} selected</span>${ic('selAll', 24)}</div>` +
    `<div class="sb-btns"><span>${ic('sendIc', 20)}Send</span><span>${ic('packAdd', 20)}Pack</span><span>${ic('tagIc', 20)}Tag</span></div></div>`;

  /** "Type words": the phone says what is typed. */
  const speakCard = (words, lang = 'English (India)') => `<div class="speak"><div class="sp-h">Type what the sticker says</div><div class="sp-box"><i>Words to say</i>${esc(words)}<b class="caret"></b></div>` +
    `<div class="sp-row"><span>${esc(lang)}</span><span>Voice 1</span></div><div class="mk-save">${ic('volume', 20)}Say it</div></div>`;

  const sw = (on = true) => `<span class="sw${on ? ' on' : ''}"><i></i></span>`;
  const row = ({ title, summary, end = '' }) =>
    `<div class="s-row"><div class="s-tx"><div class="s-t">${esc(title)}</div>${summary ? `<div class="s-s">${esc(summary)}</div>` : ''}</div>${end}</div>`;
  const card = (rows) => `<div class="s-card">${rows.map(row).join('')}</div>`;
  const section = (title, rows, icon = 'settings') => `<div class="s-sec"><i>${ic(icon, 20)}</i>${esc(title)}</div>${card(rows)}`;

  window.UI = { ic, faceMark, logoMark, library, chat, sheet, section, card, row, sw, chips, tile, faces, esc, maker, panel, selBar, speakCard, typed, screen, soundsTab, soundCard, wave, photoSticker, backTop };
})();
