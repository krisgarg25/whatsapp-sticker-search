/*
 * The sticker art used in the store graphics. Every sticker is drawn here, on a 100 x 100 grid;
 * none is taken from a real pack or a real person's photo.
 */
(function () {
  const INK = '#231C2E';
  const REG = {};
  const def = (id, svg) => { REG[id] = svg; };

  // ---- small parts ----
  const eye = (x, y, r = 5, c = INK) =>
    `<circle cx="${x}" cy="${y}" r="${r}" fill="${c}"/><circle cx="${x - r * 0.32}" cy="${y - r * 0.36}" r="${r * 0.36}" fill="#fff"/><circle cx="${x + r * 0.36}" cy="${y + r * 0.32}" r="${r * 0.17}" fill="#fff"/>`;
  // A closed eye: an arch when happy, a dip when asleep or sad.
  const lid = (x, y, w, up = true, sw = 2.6, c = INK) =>
    `<path d="M${x - w} ${y + (up ? w * 0.45 : -w * 0.3)} Q${x} ${y + (up ? -w * 0.95 : w * 0.95)} ${x + w} ${y + (up ? w * 0.45 : -w * 0.3)}" fill="none" stroke="${c}" stroke-width="${sw}" stroke-linecap="round"/>`;
  const blush = (x, y, rx = 5) => `<ellipse cx="${x}" cy="${y}" rx="${rx}" ry="${rx * 0.6}" fill="#FF7E9D" opacity=".5"/>`;
  const heart = (x, y, s, c = '#F4543B') =>
    `<path transform="translate(${x} ${y}) scale(${s})" d="M0 9 C-11 1 -13 -6 -9 -10 C-5 -14 -1 -11 0 -7 C1 -11 5 -14 9 -10 C13 -6 11 1 0 9Z" fill="${c}"/>`;
  const line = (d, sw = 2.4, c = INK) =>
    `<path d="${d}" fill="none" stroke="${c}" stroke-width="${sw}" stroke-linecap="round" stroke-linejoin="round"/>`;
  const burst = (cx, cy, R, r, n, fill, rot = 0) => {
    const pts = [];
    for (let i = 0; i < n * 2; i++) {
      const a = (Math.PI * i) / n + rot;
      const rad = i % 2 ? r : R;
      pts.push((cx + Math.cos(a) * rad).toFixed(1) + ',' + (cy + Math.sin(a) * rad).toFixed(1));
    }
    return `<polygon points="${pts.join(' ')}" fill="${fill}" stroke="${fill}" stroke-width="3" stroke-linejoin="round"/>`;
  };
  // Chunky sticker lettering: an outline, and a hard shadow down and to the right.
  const T = (s, x, y, size, o = {}) => {
    const { font = 'Lilita One', fill = '#fff', edge = INK, sw = 5, shadow = INK, rot = 0, ls = 0, weight = 400, dx = 1.6, dy = 2 } = o;
    return `<g transform="rotate(${rot} ${x} ${y})" font-family="'${font}'" font-size="${size}" font-weight="${weight}" text-anchor="middle" letter-spacing="${ls}" stroke-linejoin="round" stroke-linecap="round">` +
      (shadow ? `<text x="${x + dx}" y="${y + dy}" fill="${shadow}" stroke="${shadow}" stroke-width="${sw}">${s}</text>` : '') +
      `<text x="${x}" y="${y}" fill="${fill}"${sw ? ` stroke="${edge}" stroke-width="${sw}" paint-order="stroke"` : ''}>${s}</text></g>`;
  };
  const zzz = (x, y, c = '#6C7BFF') =>
    T('z', x, y, 9, { font: 'Bowlby One', fill: c, sw: 0, shadow: null }) +
    T('z', x + 7, y - 8, 12, { font: 'Bowlby One', fill: c, sw: 0, shadow: null }) +
    T('Z', x + 16, y - 18, 15, { font: 'Bowlby One', fill: c, sw: 0, shadow: null });
  const tearStream = (x, flip) => {
    const k = flip ? -1 : 1;
    return `<path d="M${x} 62 C${x - 3 * k} 72 ${x - 2 * k} 82 ${x + 3 * k} 88 Q${x + 9 * k} 89 ${x + 10 * k} 82 C${x + 11 * k} 74 ${x + 10 * k} 68 ${x + 11 * k} 62Z" fill="#7CCBFF"/><path d="M${x + 3 * k} 66 v12" stroke="#fff" stroke-width="1.6" stroke-linecap="round" opacity=".7"/>`;
  };
  const partyHat = (x, y, rot = 0, s = 1) =>
    `<g transform="translate(${x} ${y}) rotate(${rot}) scale(${s})"><path d="M-14 0 L0 -30 L14 0 Z" fill="#7B5CFF" stroke="#7B5CFF" stroke-width="2" stroke-linejoin="round"/><path d="M-9.5 -9 L9 -11 M-5 -19 L4.5 -20.5" stroke="#FFD23F" stroke-width="3.4" stroke-linecap="round"/><circle cx="0" cy="-31" r="4.6" fill="#FF5C9A"/><path d="M-14 0 h28" stroke="#FF5C9A" stroke-width="4" stroke-linecap="round"/></g>`;
  const confetti = (pts) => pts.map(([x, y, c, r = 0]) =>
    `<rect x="${x}" y="${y}" width="5" height="2.6" rx="1.3" fill="${c}" transform="rotate(${r} ${x} ${y})"/>`).join('');
  const shades = (y, x1 = 27, x2 = 54, w = 19) =>
    `<rect x="${x1}" y="${y}" width="${w}" height="11" rx="5" fill="${INK}"/><rect x="${x2}" y="${y}" width="${w}" height="11" rx="5" fill="${INK}"/><path d="M${x1 + w - 1} ${y + 3} h${x2 - x1 - w + 2}" stroke="${INK}" stroke-width="2.6"/><path d="M${x1 + 4} ${y + 3.4} h6 M${x2 + 4} ${y + 3.4} h6" stroke="#fff" stroke-width="1.6" stroke-linecap="round" opacity=".75"/>`;

  // ---- cats ----
  function cat({ fur = '#F5A742', dark = '#D98324', light = '#FFF1DA', expr = 'cry', extra = '' } = {}) {
    const ears =
      `<path d="M17 50 L19 15 Q20 10 25 13 L47 31 Z" fill="${fur}" stroke="${fur}" stroke-width="2" stroke-linejoin="round"/>` +
      `<path d="M83 50 L81 15 Q80 10 75 13 L53 31 Z" fill="${fur}" stroke="${fur}" stroke-width="2" stroke-linejoin="round"/>` +
      `<path d="M23 37 L24 22 L36 31 Z" fill="#FFB3C1"/><path d="M77 37 L76 22 L64 31 Z" fill="#FFB3C1"/>`;
    const head =
      `<path d="M14 58 C14 38 29 29 50 29 C71 29 86 38 86 58 C86 77 71 87 50 87 C29 87 14 77 14 58Z" fill="${fur}"/>` +
      `<path d="M43 31 v8 M50 30 v10 M57 31 v8" stroke="${dark}" stroke-width="3.4" stroke-linecap="round"/>` +
      `<ellipse cx="50" cy="71" rx="15" ry="11" fill="${light}"/>`;
    const nose = `<path d="M46.5 64.5 h7 l-3.5 4z" fill="#F0668A" stroke="#F0668A" stroke-width="1.5" stroke-linejoin="round"/>`;
    const whisk = line('M24 66 l-11 -3 M24 71 l-11 2 M76 66 l11 -3 M76 71 l11 2', 1.5);
    let f = '';
    if (expr === 'cry') {
      f = tearStream(26, false) + tearStream(74, true) + eye(35, 55, 8.5) + eye(65, 55, 8.5) +
        `<path d="M27.5 60 a8.5 8.5 0 0 0 15 0" fill="none" stroke="#9AD8FF" stroke-width="2"/><path d="M57.5 60 a8.5 8.5 0 0 0 15 0" fill="none" stroke="#9AD8FF" stroke-width="2"/>` +
        line('M25 45 Q33 39 42 41 M75 45 Q67 39 58 41', 2.4) + nose + line('M45 77 Q50 73 55 77', 2.2);
    } else if (expr === 'sob') {
      f = `<path d="M30 58 C20 62 14 72 12 84 Q18 90 23 84 C24 74 30 66 38 62Z" fill="#7CCBFF"/><path d="M70 58 C80 62 86 72 88 84 Q82 90 77 84 C76 74 70 66 62 62Z" fill="#7CCBFF"/>` +
        line('M28 52 L40 57 L28 61 M72 52 L60 57 L72 61', 2.8) + nose +
        `<path d="M42 73 Q50 68 58 73 Q58 86 50 86 Q42 86 42 73Z" fill="#8B2635"/><ellipse cx="50" cy="82" rx="4.5" ry="3" fill="#FF8FA3"/>`;
    } else if (expr === 'happy') {
      f = lid(35, 55, 6) + lid(65, 55, 6) + blush(25, 64) + blush(75, 64) + nose +
        `<path d="M43 71 Q50 84 57 71Z" fill="#8B2635"/><ellipse cx="50" cy="77" rx="3.6" ry="2.6" fill="#FF8FA3"/>`;
    } else if (expr === 'sleep') {
      f = lid(35, 56, 6, false) + lid(65, 56, 6, false) + blush(25, 65) + blush(75, 65) + nose + line('M46 74 Q50 77 54 74', 2.2);
    } else if (expr === 'love') {
      f = heart(35, 55, 0.72) + heart(65, 55, 0.72) + blush(25, 66) + blush(75, 66) + nose +
        `<path d="M43 71 Q50 82 57 71Z" fill="#8B2635"/>`;
    } else if (expr === 'shock') {
      f = `<circle cx="35" cy="54" r="8.5" fill="#fff"/><circle cx="65" cy="54" r="8.5" fill="#fff"/><circle cx="35" cy="54" r="3" fill="${INK}"/><circle cx="65" cy="54" r="3" fill="${INK}"/>` +
        nose + `<ellipse cx="50" cy="77" rx="4" ry="5.5" fill="#8B2635"/>`;
    } else if (expr === 'smug') {
      f = `<path d="M27 54 h15 a7.5 7.5 0 0 1 -15 0Z" fill="${INK}"/><path d="M58 54 h15 a7.5 7.5 0 0 1 -15 0Z" fill="${INK}"/>` +
        line('M26 53.5 h17 M57 53.5 h17', 2.6) + nose + line('M44 74 Q52 80 59 72', 2.2);
    }
    return ears + head + whisk + f + extra;
  }

  // ---- dogs ----
  function dog({ fur = '#F6DDB6', dark = '#A8683A', expr = 'happy', extra = '' } = {}) {
    const base =
      `<path d="M27 31 C10 29 5 52 11 71 C20 76 27 63 31 44Z" fill="${dark}"/><path d="M73 31 C90 29 95 52 89 71 C80 76 73 63 69 44Z" fill="${dark}"/>` +
      `<ellipse cx="50" cy="54" rx="29" ry="30" fill="${fur}"/>` +
      `<path d="M54 25 C68 26 77 36 79 51 C71 56 61 51 56 41Z" fill="${dark}"/>` +
      `<ellipse cx="50" cy="69" rx="15.5" ry="12.5" fill="#FFF8EC"/><ellipse cx="50" cy="62" rx="5.6" ry="4.2" fill="${INK}"/>`;
    const mouth = line('M50 66 v4 M50 70 q-5 5 -10 1 M50 70 q5 5 10 1', 2);
    const tongue = `<path d="M45.5 72 h9 v6 a4.5 4.5 0 0 1 -9 0Z" fill="#FF6F91"/><path d="M50 73 v5" stroke="#D94A70" stroke-width="1.4" stroke-linecap="round"/>`;
    let f = '';
    if (expr === 'happy') f = eye(38, 50, 4.8) + eye(63, 49, 4.8) + mouth + tongue + blush(27, 62, 4.5) + blush(73, 62, 4.5);
    else if (expr === 'cool') f = shades(44) + mouth + tongue;
    else if (expr === 'sleep') f = lid(38, 51, 5, false) + lid(63, 50, 5, false) + mouth;
    else if (expr === 'sad') f = eye(38, 51, 6) + eye(63, 50, 6) + line('M30 42 Q36 38 43 41 M70 41 Q64 37 57 40', 2.2) + line('M44 73 Q50 69 56 73', 2);
    return base + f + extra;
  }

  // ---- people ----
  const PEOPLE = {
    riya: { skin: '#E9B58B', skin2: '#D39C70', hair: '#2A1B1B', style: 'long', shirt: '#F4603E' },
    arjun: { skin: '#C98D62', skin2: '#B0774E', hair: '#1D1513', style: 'short', shirt: '#3D8BFF', beard: true },
    meera: { skin: '#F1C7A4', skin2: '#DDAE88', hair: '#5A3320', style: 'bun', shirt: '#7B5CFF', glasses: true },
    kabir: { skin: '#A9714B', skin2: '#925E3B', hair: '#15110F', style: 'curly', shirt: '#2FBF71' },
    nani: { skin: '#DDAA80', skin2: '#C59067', hair: '#C9CCD1', style: 'bun', shirt: '#E0558A', glasses: true },
    dev: { skin: '#F2CDAA', skin2: '#DCB28C', hair: '#8A4B21', style: 'short', shirt: '#FFC93C' },
  };

  function person(who, expr = 'smile', extra = '') {
    const p = PEOPLE[who];
    const back = p.style === 'long'
      ? `<path d="M27 46 C22 20 38 11 50 11 C62 11 78 20 73 46 L77 80 Q64 83 60 74 L60 44 L40 44 L40 74 Q36 83 23 80Z" fill="${p.hair}"/>` : '';
    const body = `<path d="M13 95 C13 79 30 72 50 72 C70 72 87 79 87 95Z" fill="${p.shirt}"/>` +
      `<path d="M43 58 h14 v14 q-7 7 -14 0Z" fill="${p.skin2}"/>`;
    const head = `<circle cx="29.5" cy="46" r="4.6" fill="${p.skin}"/><circle cx="70.5" cy="46" r="4.6" fill="${p.skin}"/>` +
      `<path d="M30 42 C30 26 39 19 50 19 C61 19 70 26 70 42 C70 58 61 67 50 67 C39 67 30 58 30 42Z" fill="${p.skin}"/>`;
    let hair = '';
    if (p.style === 'short') hair = `<path d="M29 43 C25 24 38 13 51 13 C64 13 75 24 71 43 C69 34 64 27 54 27 C44 27 35 30 29 43Z" fill="${p.hair}"/>`;
    else if (p.style === 'long') hair = `<path d="M29 45 C26 24 38 14 50 14 C62 14 74 24 71 45 C66 34 60 26 47 26 C38 27 32 34 29 45Z" fill="${p.hair}"/>`;
    else if (p.style === 'bun') hair = `<circle cx="50" cy="11" r="8.5" fill="${p.hair}"/><path d="M29 43 C25 24 38 15 50 15 C62 15 75 24 71 43 C68 33 62 27 50 27 C38 27 32 33 29 43Z" fill="${p.hair}"/>`;
    else if (p.style === 'curly') hair = [[32, 27, 8], [41, 19, 9], [52, 16, 9.5], [63, 20, 8.5], [69, 29, 7.5], [29, 37, 6], [71, 38, 5.5]].map(([x, y, r]) => `<circle cx="${x}" cy="${y}" r="${r}" fill="${p.hair}"/>`).join('');
    const beard = p.beard ? `<path d="M30.5 46 C31 62 40 69 50 69 C60 69 69 62 69.5 46 C66 56 60 61 50 61 C40 61 34 56 30.5 46Z" fill="${p.hair}"/><path d="M41.5 52.5 Q50 48 58.5 52.5 Q50 54 41.5 52.5Z" fill="${p.hair}"/>` : '';
    const nose = `<path d="M48.6 48 q1.4 2 2.8 0" fill="none" stroke="${p.skin2}" stroke-width="1.8" stroke-linecap="round"/>`;
    const brow = (l, r) => line(l + ' ' + r, 2, p.hair === '#C9CCD1' ? '#8D9199' : p.hair);
    let f = '';
    if (expr === 'smile') f = `<circle cx="41.5" cy="43" r="2.6" fill="${INK}"/><circle cx="58.5" cy="43" r="2.6" fill="${INK}"/>` + brow('M37 37 q4.5 -2.5 9 0', 'M54 37 q4.5 -2.5 9 0') + blush(36, 51, 3.6) + blush(64, 51, 3.6) + line('M43.5 55 Q50 60.5 56.5 55', 2.2);
    else if (expr === 'laugh') f = lid(41.5, 43, 3.6, true, 2.4) + lid(58.5, 43, 3.6, true, 2.4) + blush(36, 51, 3.6) + blush(64, 51, 3.6) + `<path d="M42 53.5 h16 a8 7.5 0 0 1 -16 0Z" fill="#7A1F2B"/><path d="M43.6 53.5 h12.8 v2.5 h-12.8Z" fill="#fff"/>`;
    else if (expr === 'wink') f = lid(41.5, 43, 3.6, true, 2.4) + `<circle cx="58.5" cy="43" r="2.6" fill="${INK}"/>` + brow('M37 37 q4.5 -2.5 9 0', 'M54 36 q4.5 -3 9 0') + line('M43.5 54.5 Q51 61 57 53.5', 2.2);
    else if (expr === 'shock') f = `<circle cx="41.5" cy="43" r="4.6" fill="#fff"/><circle cx="58.5" cy="43" r="4.6" fill="#fff"/><circle cx="41.5" cy="43" r="1.9" fill="${INK}"/><circle cx="58.5" cy="43" r="1.9" fill="${INK}"/>` + brow('M36.5 34.5 q5 -3 10 0', 'M53.5 34.5 q5 -3 10 0') + `<ellipse cx="50" cy="57" rx="3.6" ry="4.8" fill="#7A1F2B"/>`;
    else if (expr === 'cry') f = lid(41.5, 43, 3.6, false, 2.4) + lid(58.5, 43, 3.6, false, 2.4) + `<path d="M39 46 q-2.5 7 0 12 q4 1 4 -3 q0 -5 -1 -9Z" fill="#7CCBFF"/><path d="M61 46 q2.5 7 0 12 q-4 1 -4 -3 q0 -5 1 -9Z" fill="#7CCBFF"/>` + brow('M36.5 38 q5 -3.5 9.5 -1.5', 'M63.5 38 q-5 -3.5 -9.5 -1.5') + `<path d="M44 58.5 Q50 53 56 58.5 Q50 61 44 58.5Z" fill="#7A1F2B"/>`;
    else if (expr === 'cool') f = shades(38.5, 32.5, 51.5, 16) + line('M44 55 Q51 60 57 54', 2.2);
    else if (expr === 'yawn') f = lid(41.5, 43.5, 3.6, false, 2.4) + lid(58.5, 43.5, 3.6, false, 2.4) + `<ellipse cx="50" cy="56.5" rx="5" ry="6" fill="#7A1F2B"/><ellipse cx="50" cy="60" rx="3" ry="2" fill="#FF8FA3"/>`;
    else if (expr === 'love') f = heart(41.5, 43, 0.42) + heart(58.5, 43, 0.42) + blush(36, 51, 3.6) + blush(64, 51, 3.6) + `<path d="M43 54 h14 a7 6.5 0 0 1 -14 0Z" fill="#7A1F2B"/>`;
    const glasses = p.glasses && expr !== 'cool'
      ? `<circle cx="41.5" cy="43" r="7" fill="#fff" fill-opacity=".18" stroke="${INK}" stroke-width="2"/><circle cx="58.5" cy="43" r="7" fill="#fff" fill-opacity=".18" stroke="${INK}" stroke-width="2"/><path d="M48.5 43 h3" stroke="${INK}" stroke-width="2"/>` : '';
    return back + body + head + hair + beard + nose + f + glasses + extra;
  }

  const thumbHand = (x = 0, y = 0, s = 1, cuff = '#3D8BFF') =>
    `<g transform="translate(${x} ${y}) scale(${s})"><rect x="11" y="50" width="18" height="36" rx="4.5" fill="${cuff}"/>` +
    `<path d="M30 52 C36 46 40 38 41 28 C41 20 46 15 51 17 C57 19 57 27 55 36 L53 44 L74 44 C80 44 83 49 81 54 C84 57 83 62 79 64 C81 68 79 72 75 73 C76 78 73 82 68 82 L44 82 C37 82 33 80 30 78 Z" fill="#FFC93C" stroke="#D9920F" stroke-width="2.2" stroke-linejoin="round"/>` +
    `<path d="M63 54 h17 M63 64 h16 M63 73 h12" stroke="#D9920F" stroke-width="2.2" stroke-linecap="round"/></g>`;

  // ---- round faces ----
  function face(expr, { c1 = '#FFD84D', c2 = '#F5A623', extra = '' } = {}) {
    const base = `<circle cx="50" cy="52" r="36" fill="${c1}"/><path d="M15 58 A36 36 0 0 0 85 58 A40 40 0 0 1 15 58Z" fill="${c2}" opacity=".55"/>`;
    let f = '';
    if (expr === 'laugh') f = line('M28 44 L40 48 L28 53 M72 44 L60 48 L72 53', 3) +
      `<path d="M30 58 h40 a20 19 0 0 1 -40 0Z" fill="#7A1F2B"/><path d="M33 58 h34 v5 h-34Z" fill="#fff"/><path d="M40 73 q10 -7 20 0 q-10 6 -20 0Z" fill="#FF6F91"/>` +
      `<path d="M17 50 C9 54 7 62 11 67 Q19 68 21 60Z" fill="#7CCBFF"/><path d="M83 50 C91 54 93 62 89 67 Q81 68 79 60Z" fill="#7CCBFF"/>`;
    else if (expr === 'love') f = heart(35, 46, 0.95) + heart(65, 46, 0.95) + `<path d="M34 62 h32 a16 14 0 0 1 -32 0Z" fill="#7A1F2B"/><path d="M41 72 q9 -6 18 0 q-9 5 -18 0Z" fill="#FF6F91"/>`;
    else if (expr === 'cool') f = shades(40, 24, 53, 23) + line('M38 66 Q52 76 64 63', 3);
    else if (expr === 'angry') f = line('M26 38 L42 45 M74 38 L58 45', 3.4) + `<circle cx="35" cy="50" r="4" fill="${INK}"/><circle cx="65" cy="50" r="4" fill="${INK}"/>` + line('M37 70 Q50 60 63 70', 3.2);
    else if (expr === 'sleep') f = lid(35, 49, 7, false, 3) + lid(65, 49, 7, false, 3) + `<ellipse cx="50" cy="67" rx="5" ry="6" fill="#7A1F2B"/>`;
    else if (expr === 'wow') f = eye(35, 46, 7) + eye(65, 46, 7) + line('M26 33 q9 -5 17 -1 M74 33 q-9 -5 -17 -1', 2.8) + `<ellipse cx="50" cy="69" rx="7" ry="9" fill="#7A1F2B"/>`;
    else if (expr === 'smile') f = lid(35, 47, 6.5, true, 3) + lid(65, 47, 6.5, true, 3) + blush(26, 58, 6) + blush(74, 58, 6) + line('M35 62 Q50 76 65 62', 3.2);
    return base + f + extra;
  }

  // ---- things ----
  const cake = (extra = '') =>
    `<ellipse cx="50" cy="85" rx="38" ry="6.5" fill="#D6DEEA"/>` +
    `<rect x="20" y="52" width="60" height="32" rx="7" fill="#F9D29D"/><path d="M20 70 h60" stroke="#F4543B" stroke-width="4"/>` +
    `<path d="M20 60 v-5 a7 7 0 0 1 7 -7 h46 a7 7 0 0 1 7 7 v6 q-4.5 7 -9 0 q-4 8 -8.5 0 q-5 9 -10 0 q-4 7 -8.5 0 q-5 8 -10 0 q-4.5 6 -7 -1Z" fill="#FF7BA5"/>` +
    [[35, '#3D8BFF'], [50, '#2FBF71'], [65, '#7B5CFF']].map(([x, c]) =>
      `<rect x="${x - 2.2}" y="31" width="4.4" height="18" rx="2" fill="${c}"/><path d="M${x} 19 C${x + 5} 25 ${x + 4} 31 ${x} 31 C${x - 4} 31 ${x - 5} 25 ${x} 19Z" fill="#FFB21F"/><path d="M${x} 24 C${x + 2.4} 27 ${x + 2} 30 ${x} 30 C${x - 2} 30 ${x - 2.4} 27 ${x} 24Z" fill="#FFF3A6"/>`).join('') +
    `<circle cx="29" cy="78" r="1.8" fill="#fff"/><circle cx="43" cy="77" r="1.8" fill="#fff"/><circle cx="58" cy="78" r="1.8" fill="#fff"/><circle cx="71" cy="77" r="1.8" fill="#fff"/>` + extra;

  const balloon = (x, y, c, c2) =>
    `<path d="M${x} ${y + 17} l-2.6 4.5 h5.2z" fill="${c}"/><ellipse cx="${x}" cy="${y}" rx="14" ry="17" fill="${c}"/><path d="M${x - 7} ${y - 8} q3 -5 8 -6" fill="none" stroke="${c2}" stroke-width="3" stroke-linecap="round"/>`;

  const chaiGlass = () =>
    line('M40 22 q-5 -6 0 -12 M52 22 q5 -7 0 -14 M62 22 q-4 -5 1 -10', 3, '#AEBBCB') +
    `<path d="M29 30 L71 30 L64 84 Q50 89 36 84Z" fill="#EAF3F8" stroke="#B8C9D6" stroke-width="2.4" stroke-linejoin="round"/>` +
    `<path d="M31.5 43 L68.5 43 L63 82 Q50 86 37 82Z" fill="#C4803F"/><ellipse cx="50" cy="43" rx="18.5" ry="4" fill="#E3AE74"/>` +
    `<path d="M37 50 l3 28" stroke="#fff" stroke-width="3" stroke-linecap="round" opacity=".5"/>`;

  // Shrinks artwork that would otherwise spill past the edge of its square.
  const fit = (inner, s = 0.9, dy = 0) => `<g transform="translate(50 ${50 + dy}) scale(${s}) translate(-50 -50)">${inner}</g>`;

  // ---- the stickers themselves ----
  def('catCry', cat({ expr: 'cry' }));
  def('catCryGrey', cat({ fur: '#AEB7C4', dark: '#7F8997', light: '#F2F5F8', expr: 'cry' }));
  def('catSob', cat({ fur: '#F3DDBB', dark: '#D7B88A', light: '#FFF9EF', expr: 'sob' }));
  def('catSobBlack', cat({ fur: '#4C465B', dark: '#322D3F', light: '#6D667E', expr: 'sob' }));
  def('catWhy', fit(cat({ fur: '#F5A742', expr: 'cry', extra: T('WHYYY', 50, 22, 17, { font: 'Bangers', fill: '#7CCBFF', sw: 4, rot: -5, ls: 1 }) }), 0.92, 3));
  def('catHappy', cat({ fur: '#F5A742', expr: 'happy' }));
  def('catLove', cat({ fur: '#AEB7C4', dark: '#7F8997', light: '#F2F5F8', expr: 'love' }));
  def('catShock', cat({ fur: '#F3DDBB', dark: '#D7B88A', light: '#FFF9EF', expr: 'shock' }));
  def('catSmug', cat({ fur: '#4C465B', dark: '#322D3F', light: '#6D667E', expr: 'smug' }));
  def('catSleep', fit(cat({ fur: '#AEB7C4', dark: '#7F8997', light: '#F2F5F8', expr: 'sleep', extra: zzz(70, 28) }), 0.92, 3));
  def('catNight', fit(cat({ fur: '#F5A742', expr: 'sleep', extra: T('good night', 50, 24, 15, { font: 'Lilita One', fill: '#FFE27A', sw: 4.5, rot: -4 }) }), 0.92, 3));
  def('catParty', cat({ fur: '#F5A742', expr: 'happy', extra: partyHat(54, 33, 10, 0.95) + confetti([[10, 22, '#3D8BFF', 30], [86, 18, '#FF5C9A', -30], [8, 40, '#2FBF71', -40], [90, 38, '#FFD23F', 50]]) }));

  def('dogHappy', dog({}));
  def('dogCool', dog({ fur: '#FFE7B8', dark: '#C98A3E', expr: 'cool' }));
  def('dogSleep', fit(dog({ fur: '#E9E3DC', dark: '#6F5B4E', expr: 'sleep', extra: zzz(70, 26) }), 0.92, 3));
  def('dogSad', dog({ fur: '#F6DDB6', dark: '#7A4B2A', expr: 'sad' }));
  def('dogParty', dog({ extra: partyHat(46, 27, -12, 0.95) }));

  for (const who of Object.keys(PEOPLE)) {
    for (const e of ['smile', 'laugh', 'wink', 'shock', 'cry', 'cool', 'yawn', 'love']) def(who + '_' + e, person(who, e));
  }
  def('riyaBday', person('riya', 'laugh', partyHat(53, 17, 12, 0.85) + T('HBD!', 50, 93, 16, { fill: '#FFD23F', sw: 4.5 })));
  def('riyaParty', person('riya', 'laugh', partyHat(53, 17, 12, 0.85)));
  def('riyaOk', person('riya', 'wink', thumbHand(52, 48, 0.48, '#F4603E')));
  def('riyaOmg', person('riya', 'shock', T('OMG', 50, 93, 18, { font: 'Bangers', fill: '#fff', sw: 4.5, ls: 1 })));
  def('riyaNo', person('riya', 'cry', T('nahiii', 50, 93, 15, { font: 'Lilita One', fill: '#7CCBFF', sw: 4.5 })));
  def('arjunNight', person('arjun', 'yawn', T('GOOD NIGHT', 50, 92, 11.5, { fill: '#FFE27A', sw: 4.5 }) + zzz(72, 30)));
  def('arjunBhai', person('arjun', 'cool', T('BHAI', 50, 93, 18, { font: 'Bangers', fill: '#FFD23F', sw: 4.5, ls: 1 })));
  def('meeraWow', person('meera', 'love', T('aww', 50, 93, 17, { fill: '#FF9DBE', sw: 4.5 })));
  def('kabirLol', person('kabir', 'laugh', T('HAHAHA', 50, 93, 14, { font: 'Bangers', fill: '#fff', sw: 4.5, ls: 1 })));
  def('naniBless', person('nani', 'smile', heart(79, 22, 0.9) + heart(21, 30, 0.6, '#FF7BA5')));

  def('faceLaugh', face('laugh'));
  def('faceLove', face('love'));
  def('faceCool', face('cool'));
  def('faceAngry', face('angry', { c1: '#FF7A59', c2: '#D9412B' }));
  def('faceWow', face('wow'));
  def('faceSleep', fit(face('sleep', { c1: '#B9C4FF', c2: '#7C8BEF', extra: zzz(72, 26, '#5562D6') }), 0.92, 3));
  def('faceParty', face('smile', { extra: partyHat(50, 22, 14, 1) + confetti([[9, 30, '#3D8BFF', 20], [88, 26, '#FF5C9A', -30], [6, 60, '#2FBF71', -40], [91, 60, '#7B5CFF', 50], [18, 14, '#F4543B', 70]]) }));
  def('faceNight', fit(face('sleep', { c1: '#FFD84D', extra: T('Good Night', 50, 98, 14, { fill: '#C9D0FF', sw: 4.5 }) + zzz(66, 26) }), 0.86, -4));

  def('cake', cake());
  def('cakeHbd', cake(`<rect x="12" y="60" width="76" height="15" rx="4" fill="#fff" stroke="${INK}" stroke-width="2"/>` + T('HAPPY BIRTHDAY', 50, 70.6, 6.6, { font: 'Bowlby One', fill: '#F4543B', sw: 0, shadow: null })));
  def('balloons', line('M34 54 Q44 72 50 92 M66 46 Q56 70 50 92 M51 62 Q49 78 50 92', 1.6) + balloon(33, 34, '#F4543B', '#FF9C8A') + balloon(67, 26, '#3D8BFF', '#9CC4FF') + balloon(51, 43, '#FFC93C', '#FFE9A3'));
  def('balloonsHbd', line('M30 50 Q42 70 50 92 M70 42 Q58 68 50 92', 1.6) + balloon(29, 30, '#7B5CFF', '#BBA9FF') + balloon(71, 23, '#FF5C9A', '#FFB0CE') + T('HBD', 50, 78, 24, { font: 'Bowlby One', fill: '#FFD23F', sw: 5, shadow: '#F4543B', rot: -5 }));
  def('gift', `<rect x="20" y="42" width="60" height="44" rx="5" fill="#2FBF71"/><rect x="15" y="32" width="70" height="16" rx="5" fill="#27A862"/><rect x="44" y="32" width="12" height="54" fill="#FFD23F"/><path d="M50 32 C38 14 22 20 30 30 C36 34 44 33 50 32 C56 33 64 34 70 30 C78 20 62 14 50 32Z" fill="#FFD23F" stroke="#E5B312" stroke-width="2" stroke-linejoin="round"/>`);
  def('chai', chaiGlass());
  def('chaiText', `<g transform="translate(-3 -6) scale(.86)">${chaiGlass()}</g>` + T('CHAI?', 58, 91, 21, { font: 'Bangers', fill: '#FFD23F', sw: 5, rot: -4, ls: 1 }));
  def('samosa', `<path d="M50 17 Q55 17 58 23 L86 72 Q90 82 79 82 L21 82 Q10 82 14 72 L42 23 Q45 17 50 17Z" fill="#EDAA45" stroke="#C9801F" stroke-width="2.4" stroke-linejoin="round"/>` + line('M27 76 l4 -5 M38 77 l4 -5 M49 77 l4 -5 M60 77 l4 -5 M71 76 l4 -5', 2, '#C9801F') + eye(41, 55, 4.2) + eye(59, 55, 4.2) + blush(33, 63, 4) + blush(67, 63, 4) + line('M45 63 Q50 68 55 63', 2.2));
  def('pizza', `<path d="M14 24 Q50 8 86 24 L54 88 Q50 93 46 88Z" fill="#FFD166" stroke="#E3A93C" stroke-width="2.4" stroke-linejoin="round"/><path d="M12 25 Q50 6 88 25 Q90 31 84 32 Q50 18 16 32 Q10 31 12 25Z" fill="#D98E3F"/>` + [[36, 38, 6.5], [61, 40, 6], [49, 58, 6]].map(([x, y, r]) => `<circle cx="${x}" cy="${y}" r="${r}" fill="#E0452F"/>`).join('') + `<circle cx="45" cy="46" r="2" fill="#2F7D4F"/><circle cx="57" cy="53" r="2" fill="#2F7D4F"/><circle cx="50" cy="72" r="2" fill="#2F7D4F"/>`);
  def('heart', `<path d="M50 87 C17 63 8 43 18 28 C27 15 44 18 50 31 C56 18 73 15 82 28 C92 43 83 63 50 87Z" fill="#F4543B"/><path d="M24 36 q3 -9 12 -10" fill="none" stroke="#FFB3A6" stroke-width="4.5" stroke-linecap="round"/>`);
  def('thumb', thumbHand(3, -1, 1));
  def('fire', `<path d="M50 8 C58 24 76 32 76 56 C76 74 64 88 50 88 C36 88 24 74 24 56 C24 44 30 38 34 30 C38 38 42 38 44 34 C46 26 46 18 50 8Z" fill="#FF7A2F"/><path d="M50 40 C56 50 64 54 64 66 C64 76 58 84 50 84 C42 84 36 76 36 66 C36 58 42 54 44 48 C46 52 49 50 50 40Z" fill="#FFD23F"/>` + eye(44, 66, 3.4) + eye(56, 66, 3.4) + line('M46 74 Q50 78 54 74', 2));
  def('star', burst(50, 52, 40, 19, 5, '#FFD23F', -Math.PI / 2) + lid(41, 50, 4.5, true, 2.6) + lid(59, 50, 4.5, true, 2.6) + blush(34, 58, 4) + blush(66, 58, 4) + line('M44 59 Q50 65 56 59', 2.4));
  def('ghost', `<path d="M22 50 C22 28 34 16 50 16 C66 16 78 28 78 50 L78 86 Q71 78 64 86 Q57 78 50 86 Q43 78 36 86 Q29 78 22 86Z" fill="#E9E4FF" stroke="#C7BEF5" stroke-width="2.4" stroke-linejoin="round"/>` + eye(41, 46, 5) + eye(59, 46, 5) + blush(33, 56, 4) + blush(67, 56, 4) + `<ellipse cx="50" cy="60" rx="4" ry="5" fill="${INK}"/>`);
  def('moon', `<circle cx="50" cy="52" r="38" fill="#2B2F77"/><path d="M62 28 A26 26 0 1 0 74 66 A22 22 0 0 1 62 28Z" fill="#FFE27A"/>` + [[28, 34, 2.4], [34, 68, 1.8], [72, 30, 2], [22, 52, 1.6]].map(([x, y, r]) => `<circle cx="${x}" cy="${y}" r="${r}" fill="#fff"/>`).join(''));

  def('lock', `<path d="M34 48 V33 a16 16 0 0 1 32 0 V48" fill="none" stroke="#9FB0C2" stroke-width="9" stroke-linecap="round"/><rect x="21" y="44" width="58" height="44" rx="11" fill="#FFC93C"/><path d="M21 70 h58 v7 a11 11 0 0 1 -11 11 h-36 a11 11 0 0 1 -11 -11Z" fill="#F5A623" opacity=".55"/><circle cx="50" cy="62" r="6.5" fill="${INK}"/><path d="M47 64 h6 l1.6 12 h-9.2Z" fill="${INK}"/>`);

  // ---- words ----
  def('lol', T('LOL', 50, 64, 36, { font: 'Bowlby One', fill: '#FFD23F', sw: 6, shadow: '#F4543B', rot: -8, dx: 2.6, dy: 3 }));
  def('okBye', fit(T('OK', 42, 46, 40, { font: 'Bangers', fill: '#FF5C9A', sw: 6, rot: -6, ls: 1 }) + T('BYE!', 54, 84, 40, { font: 'Bangers', fill: '#fff', sw: 6, rot: -6, ls: 1 }), 0.86, -3));
  def('nope', `<polygon points="33,14 67,14 88,35 88,69 67,90 33,90 12,69 12,35" fill="#E0352B" stroke="#E0352B" stroke-width="3" stroke-linejoin="round"/><polygon points="35,20 65,20 82,37 82,67 65,84 35,84 18,67 18,37" fill="none" stroke="#fff" stroke-width="2.4" stroke-linejoin="round"/>` + T('NOPE', 50, 61, 23, { font: 'Bowlby One', fill: '#fff', sw: 0, shadow: null }));
  def('kyaBaat', fit(burst(50, 52, 44, 33, 12, '#F4543B') + T('KYA BAAT', 50, 48, 21, { font: 'Bangers', fill: '#FFD23F', sw: 4.5, rot: -5, ls: 0.6 }) + T('HAI!', 52, 72, 26, { font: 'Bangers', fill: '#fff', sw: 4.5, rot: -5, ls: 1 }), 0.9, -2));
  def('haha', fit(T('HA', 30, 40, 30, { font: 'Bangers', fill: '#3D8BFF', sw: 5, rot: -12 }) + T('HA', 62, 58, 36, { font: 'Bangers', fill: '#2FBF71', sw: 5, rot: 6 }) + T('HA', 36, 86, 30, { font: 'Bangers', fill: '#FFD23F', sw: 5, rot: -6 }), 0.86, -6));
  def('thanks', `<g transform="translate(0 2)">${REG.heart}</g>` + T('THANK', 50, 48, 17, { fill: '#fff', sw: 0, shadow: '#B5301C', dx: 1, dy: 1.4 }) + T('YOU', 50, 65, 17, { fill: '#fff', sw: 0, shadow: '#B5301C', dx: 1, dy: 1.4 }));
  def('goodMorning', fit(burst(50, 34, 26, 18, 12, '#FFB21F') + `<circle cx="50" cy="34" r="16" fill="#FFD84D"/>` + lid(44, 32, 3, true, 2) + lid(56, 32, 3, true, 2) + line('M45 38 Q50 42 55 38', 2) + T('GOOD', 50, 72, 19, { fill: '#FF7A2F', sw: 4.5 }) + T('MORNING', 50, 91, 19, { fill: '#FFD23F', sw: 4.5 }), 0.84, -3));
  def('goodNight', fit(`<g transform="translate(0 -8) scale(.92) translate(4 2)">${REG.moon}</g>` + T('GOOD', 50, 76, 18, { fill: '#fff', sw: 4.5 }) + T('NIGHT', 50, 94, 18, { fill: '#FFE27A', sw: 4.5 }), 0.86, -1));
  def('goodNightStars', fit(burst(22, 24, 11, 5, 5, '#FFE27A', -Math.PI / 2) + burst(80, 30, 8, 3.6, 5, '#FFE27A', -Math.PI / 2) + burst(74, 86, 7, 3.2, 5, '#FFE27A', -Math.PI / 2) + T('Good', 46, 52, 28, { font: 'Bangers', fill: '#B9A6FF', sw: 5, rot: -6, ls: 1 }) + T('Night', 54, 80, 28, { font: 'Bangers', fill: '#7CCBFF', sw: 5, rot: -6, ls: 1 }), 0.86, -2));
  def('happyBirthday', fit(confetti([[12, 20, '#3D8BFF', 30], [84, 16, '#FF5C9A', -30], [10, 84, '#2FBF71', -40], [86, 86, '#7B5CFF', 50], [48, 12, '#FFD23F', 10]]) + T('HAPPY', 50, 44, 25, { fill: '#FF5C9A', sw: 5, rot: -4 }) + T('BIRTHDAY', 50, 70, 19, { fill: '#FFD23F', sw: 5, rot: -4 }) + T('!!', 80, 90, 20, { fill: '#3D8BFF', sw: 4.5, rot: 8 }), 0.84, -3));
  def('shubhRatri', `<rect x="8" y="16" width="84" height="70" rx="22" fill="#232866"/><path d="M76 26 A12 12 0 1 0 84 44 A10 10 0 0 1 76 26Z" fill="#FFE27A"/><circle cx="22" cy="30" r="1.8" fill="#fff"/><circle cx="34" cy="24" r="1.3" fill="#fff"/><circle cx="56" cy="27" r="1.5" fill="#fff"/>` + T('शुभ', 40, 55, 23, { font: 'Baloo 2', weight: 800, fill: '#FFE27A', sw: 0, shadow: null }) + T('रात्रि', 54, 78, 23, { font: 'Baloo 2', weight: 800, fill: '#fff', sw: 0, shadow: null }));
  def('bahutBadhiya', fit(burst(50, 52, 45, 34, 14, '#FFD23F') + T('बहुत', 46, 48, 24, { font: 'Rozha One', fill: '#E0352B', sw: 0, shadow: null, rot: -5 }) + T('बढ़िया!', 53, 74, 24, { font: 'Rozha One', fill: '#231C2E', sw: 0, shadow: null, rot: -5 }), 0.9, -2));
  def('areWah', fit(`<path d="M18 18 h64 a12 12 0 0 1 12 12 v30 a12 12 0 0 1 -12 12 h-34 l-16 16 l2 -16 h-16 a12 12 0 0 1 -12 -12 v-30 a12 12 0 0 1 12 -12Z" fill="#7B5CFF"/>` + T('अरे', 50, 42, 21, { font: 'Baloo 2', weight: 800, fill: '#FFD23F', sw: 0, shadow: null }) + T('वाह!', 50, 64, 21, { font: 'Baloo 2', weight: 800, fill: '#fff', sw: 0, shadow: null }), 0.9, -3));

  // ---- sound ----
  // A speaker with sound coming out of it: the mark for stickers that talk.
  def('speaker', burst(50, 50, 46, 38, 16, '#FFD23F', 0.1) +
    `<path d="M22 40 h12 l18 -15 v50 l-18 -15 h-12 a4 4 0 0 1 -4 -4 v-12 a4 4 0 0 1 4 -4Z" fill="#1F7A6D" stroke="${INK}" stroke-width="2.6" stroke-linejoin="round"/>` +
    line('M60 38 Q67 50 60 62', 4, INK) + line('M67 30 Q79 50 67 70', 4, INK) + line('M74 23 Q90 50 74 77', 4, '#F4543B'));
  def('micLoud', fit(`<rect x="38" y="12" width="24" height="42" rx="12" fill="#7B5CFF" stroke="${INK}" stroke-width="2.6"/>` +
    line('M30 44 Q30 64 50 64 Q70 64 70 44', 3.2) + line('M50 64 V76 M40 78 H60', 3.2) +
    T('HELLO!', 50, 96, 19, { font: 'Bangers', fill: '#FFD23F', sw: 4.5, rot: -4, ls: 1 }), 0.86, -1));
  def('aaah', fit(burst(50, 50, 46, 34, 13, '#3D8BFF') + T('AAAH!', 50, 60, 30, { font: 'Bangers', fill: '#fff', sw: 5, rot: -7, ls: 1 }), 0.9, -2));

  const wrap = (inner, cls, box = '0 0 100 100') =>
    `<svg class="stk ${cls || ''}" viewBox="${box}" aria-hidden="true"><g filter="url(#diecut)">${inner}</g></svg>`;

  window.Stickers = {
    ids: () => Object.keys(REG),
    /** A die-cut sticker, white edge and all. */
    svg: (id, cls) => {
      if (!REG[id]) throw new Error('No sticker called ' + id);
      return wrap(REG[id], cls);
    },
    /** Just the face of one of the people, for the row of faces. */
    faceOf: (who) => `<svg class="facecrop" viewBox="27 19 46 46" aria-hidden="true">${person(who, 'smile')}</svg>`,
    /** Filters every sticker on the page points at; add once per page. */
    defs: () =>
      `<svg width="0" height="0" style="position:absolute" aria-hidden="true"><defs>` +
      `<filter id="diecut" x="-15%" y="-15%" width="130%" height="130%" color-interpolation-filters="sRGB">` +
      `<feMorphology in="SourceAlpha" operator="dilate" radius="3.4" result="fat"/>` +
      `<feGaussianBlur in="fat" stdDeviation="1.3" result="soft"/>` +
      `<feComponentTransfer in="soft" result="edge"><feFuncA type="linear" slope="24" intercept="-10"/></feComponentTransfer>` +
      `<feFlood flood-color="#fff"/><feComposite in2="edge" operator="in" result="rim"/>` +
      `<feMerge><feMergeNode in="rim"/><feMergeNode in="SourceGraphic"/></feMerge></filter>` +
      `</defs></svg>`,
  };
})();
