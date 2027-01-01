/*
 * Stickers for the days everyone sends stickers on: Ramadan, Eid, Valentine's. Each drawing takes its words from
 * ../season-stickers.json, so one picture serves every language.
 */
(function () {
  const { T, fit, cat, face, heart, burst, line, eye, lid, blush, INK } = Stickers.kit;
  const canvas = document.createElement('canvas').getContext('2d');
  // Lilita One has no Turkish letters; Baloo does, and then sets both lines.
  let turkish = false;
  const fontOf = (s) => /[\u0600-\u06ff]/.test(s) ? ['Lalezar', 400] : /[\u0900-\u097f]/.test(s) || turkish ? ['Baloo 2', 800] : ['Lilita One', 400];
  // A line of lettering, as large as fits in w.
  const say = (s, x, y, w, max, fill, o = {}) => {
    const [font, weight] = fontOf(s);
    canvas.font = `${weight} 100px "${font}"`;
    const size = Math.min(max * (font === 'Lalezar' ? 1.12 : 1), (w * 100) / canvas.measureText(s).width);
    const text = T(s, x, y, size.toFixed(1), { font, weight, fill, sw: 4.6, ...o });
    // Or a "!" would stand in front of the words instead of after them.
    return font === 'Lalezar' ? text.replace(/<text /g, '<text direction="rtl" ') : text;
  };
  const under = (lines, y, c1 = '#fff', c2 = '#FFD23F', w = 96) => lines.length > 1
    ? say(lines[0], 50, y - (/[\u0600-\u06ff]/.test(lines[0]) ? 19 : 17), w, 18.5, c1) + say(lines[1], 50, y + (/[\u0600-\u06ff]/.test(lines[0]) ? 3.5 : 2), w, 20, c2)
    : say(lines[0], 50, y, w, 24, c2);
  const star = (x, y, r, c = '#FFE27A') => burst(x, y, r, r * 0.45, 5, c, -Math.PI / 2);
  const crescent = (x, y, r, c = '#FFD84D') =>
    `<path transform="translate(${x} ${y}) rotate(-24) scale(${r / 20})" d="M7 -19 A20 20 0 1 0 7 19 A15.5 15.5 0 1 1 7 -19Z" fill="${c}"/>`;
  const lantern = (x, y, s, c = '#F4543B', c2 = '#B5301C', happy = true) => `<g transform="translate(${x} ${y}) scale(${s})">` +
    line('M0 -40 V-31', 2.6, '#C98A1E') + `<circle cx="0" cy="-42" r="4" fill="none" stroke="#C98A1E" stroke-width="2.6"/>` +
    `<path d="M-13 -18 Q0 -40 13 -18Z" fill="#E5A312"/><rect x="-16" y="-19" width="32" height="6" rx="3" fill="#FFC93C"/>` +
    `<path d="M-14 -13 H14 L20 6 L13 24 H-13 L-20 6Z" fill="${c}"/><path d="M-5 -13 H5 L7 6 L5 24 H-5 L-7 6Z" fill="#FFE9A8"/>` +
    `<path d="M-14 -13 H14 L20 6 L13 24 H-13 L-20 6Z" fill="none" stroke="${c2}" stroke-width="2.2"/><path d="M-5 -13 L-7 6 L-5 24 M5 -13 L7 6 L5 24" stroke="${c2}" stroke-width="2" fill="none"/>` +
    (happy ? lid(-11.5, 3, 2.8, true, 2) + lid(11.5, 3, 2.8, true, 2) + line('M-3 10 Q0 13.5 3 10', 2) : '') +
    `<rect x="-15" y="23" width="30" height="6" rx="3" fill="#FFC93C"/><path d="M-10 29 H10 L7 35 H-7Z" fill="#E5A312"/></g>`;
  const sky = (inner, c = '#232866', c2 = '#3A4196') => `<circle cx="50" cy="50" r="43" fill="${c}"/><circle cx="50" cy="50" r="43" fill="none" stroke="${c2}" stroke-width="2.5"/>` + inner;
  const mosque = (x, y, s, c) => `<g transform="translate(${x} ${y}) scale(${s})" fill="${c}"><path d="M-20 0 V-14 Q-20 -30 0 -38 Q20 -30 20 -14 V0Z"/><path d="M-1.2 -46 h2.4 v9 h-2.4Z"/>` +
    `<path d="M-34 0 V-34 L-30.5 -43 L-27 -34 V0Z M27 0 V-34 L30.5 -43 L34 -34 V0Z"/><rect x="-36" y="-28" width="11" height="3"/><rect x="25" y="-28" width="11" height="3"/><rect x="-38" y="-9" width="76" height="9"/></g>`;
  const date = (x, y, r, c = '#8A4B21') => `<g transform="translate(${x} ${y}) rotate(${r})"><ellipse rx="9.5" ry="6" fill="${c}"/><path d="M-5 -2.5 Q0 -5 5 -2.5" stroke="#C98A5E" stroke-width="1.6" fill="none" stroke-linecap="round"/></g>`;
  const sweet = (x, y, c, c2) => `<path d="M${x - 9} ${y} L${x} ${y - 5.5} L${x + 9} ${y} L${x} ${y + 5.5}Z" fill="${c}"/><path d="M${x - 9} ${y} V${y + 5} L${x} ${y + 10.5} L${x + 9} ${y + 5} V${y} L${x} ${y + 5.5}Z" fill="${c2}"/><circle cx="${x}" cy="${y}" r="1.8" fill="#7BC46A"/>`;
  const letter = (x, y, s, seal) => `<g transform="translate(${x} ${y}) scale(${s})"><rect x="-30" y="-20" width="60" height="42" rx="5" fill="#FFF6E4" stroke="#E4CFA8" stroke-width="2.2"/><path d="M-28 -18 L0 6 L28 -18" fill="none" stroke="#E4CFA8" stroke-width="2.6" stroke-linejoin="round"/>${seal}</g>`;
  const bear = (expr) => `<circle cx="27" cy="25" r="11" fill="#B9794A"/><circle cx="73" cy="25" r="11" fill="#B9794A"/><circle cx="27" cy="25" r="6" fill="#F1C7A4"/><circle cx="73" cy="25" r="6" fill="#F1C7A4"/>` +
    `<circle cx="50" cy="45" r="31" fill="#C98A5E"/><ellipse cx="50" cy="55" rx="14" ry="11" fill="#FBE3CB"/><ellipse cx="50" cy="50" rx="4.6" ry="3.4" fill="${INK}"/>` + line('M44 57 Q47 61 50 57 Q53 61 56 57', 2.2) +
    (expr === 'love' ? heart(37, 40, 0.55) + heart(63, 40, 0.55) : lid(37, 41, 4, true, 2.6) + lid(63, 41, 4, true, 2.6)) + blush(29, 52, 4.5) + blush(71, 52, 4.5);

  const ART = {
    // Ramadan
    crescent: (w) => fit(sky(crescent(41, 34, 19) + lantern(70, 38, 0.5) + star(24, 52, 3.4) + star(58, 17, 3) + star(81, 60, 2.8) +
      say(w[0], 50, 69, 72, 19, '#fff', { sw: 0, shadow: null }) + (w[1] ? say(w[1], 50, 84, 52, 14, '#FFE27A', { sw: 0, shadow: null }) : '')), 1, 0),
    lantern: (w) => fit(lantern(50, 40, 0.98) + star(18, 26, 6) + star(84, 20, 5, '#FF9DBE') + star(84, 52, 4) + under(w, 96), 0.86, 1),
    mosque: (w) => fit(`<rect x="9" y="6" width="82" height="62" rx="16" fill="#3B2A6B"/><path d="M9 50 H91 V52 a16 16 0 0 1 -16 16 H25 a16 16 0 0 1 -16 -16Z" fill="#F08A5D"/>` + crescent(75, 21, 8) + star(24, 19, 3.2) + star(40, 13, 2.2) + star(19, 34, 2) +
      mosque(50, 64, 0.98, '#FFD84D') + under(w, 93), 0.88, 1),
    dates: (w) => fit(date(36, 27, -20) + date(55, 22, 12, '#7A3E1A') + date(68, 32, 30) + date(45, 35, 8, '#7A3E1A') + date(28, 38, -8, '#7A3E1A') + date(60, 38, -14) +
      `<path d="M14 42 H84 Q82 66 62 68 H36 Q16 66 14 42Z" fill="#1F9C8A"/><path d="M14 42 H84 L83 48 H15Z" fill="#7FE0CE"/>` + lid(41, 55, 3.6, true, 2.4, '#fff') + lid(57, 55, 3.6, true, 2.4, '#fff') + line('M45 60 Q49 64 53 60', 2.4, '#fff') + under(w, 95), 0.86, 1),
    suhoor: (w) => fit(cat({ fur: '#AEB7C4', dark: '#7F8997', light: '#F2F5F8', expr: 'sleep', extra: say(w[0], 50, 25, 78, 19, '#FFE27A', { rot: -4 }) + (w[1] ? say(w[1], 50, 99, 92, 17, '#fff') : '') }), 0.86, 1),
    wait: (w) => fit(`<path d="M22 20 L34 11 M78 20 L66 11" stroke="#E5A312" stroke-width="9" stroke-linecap="round"/><path d="M32 72 L26 80 M68 72 L74 80" stroke="${INK}" stroke-width="5" stroke-linecap="round"/><circle cx="50" cy="44" r="32" fill="#7B5CFF"/><circle cx="50" cy="44" r="25" fill="#FFFDF8"/>` +
      line('M50 44 V28 M50 44 H61', 3) + eye(41, 47, 3.6) + eye(59, 47, 3.6) + `<path d="M45 60 Q50 55 55 60" fill="none" stroke="${INK}" stroke-width="2.4" stroke-linecap="round"/><path d="M60 53 q4 6 0 8 q-4 -2 0 -8Z" fill="#7CCBFF"/>` + under(w, 96), 0.84, 1),
    // Eid
    eid: (w) => fit(burst(50, 48, 46, 38, 18, '#1F9C8A') + crescent(33, 27, 11, '#FFE27A') + star(70, 22, 6) + star(80, 36, 3.4, '#fff') + star(18, 46, 3, '#fff') +
      say(w[0], 50, 58, 74, 26, '#fff', { shadow: '#0E5B50', edge: '#0E5B50' }) + (w[1] ? say(w[1], 50, 78, 62, 20, '#FFE27A', { shadow: '#0E5B50', edge: '#0E5B50' }) : ''), 0.94, 1),
    sweets: (w) => fit(sweet(38, 27, '#F0B45A', '#C07A2A') + sweet(62, 27, '#F0B45A', '#C07A2A') + sweet(50, 20, '#F7C873', '#C98A3E') + sweet(26, 37, '#F7C873', '#C98A3E') + sweet(50, 36, '#F0B45A', '#C07A2A') + sweet(74, 37, '#F7C873', '#C98A3E') +
      `<ellipse cx="50" cy="55" rx="42" ry="9" fill="#FF9DBE"/><ellipse cx="50" cy="52.5" rx="42" ry="8" fill="none" stroke="#fff" stroke-width="2.4"/><path d="M40 62 H60 L64 70 H36Z" fill="#E36A93"/>` + under(w, 95), 0.86, 1),
    ketupat: (w) => { let weave = ''; for (let i = 0; i < 4; i++) for (let j = 0; j < 4; j++) weave += `<rect x="${i * 12}" y="${j * 12}" width="11" height="11" rx="2" fill="${(i + j) % 2 ? '#7BC46A' : '#3E9B4F'}"/>`;
      return fit(line('M50 -2 V8', 3, '#C98A1E') + `<g transform="translate(50 6) rotate(45)">${weave}</g>` + `<path d="M46 70 Q38 76 34 72 M54 70 Q62 76 66 72" stroke="#3E9B4F" stroke-width="4" fill="none" stroke-linecap="round"/>` +
        eye(41, 38, 4) + eye(59, 38, 4) + `<path d="M43 47 h14 a7 7 0 0 1 -14 0Z" fill="#8B2635"/>` + blush(33, 46, 4) + blush(67, 46, 4) + under(w, 96), 0.84, 1); },
    eidcat: (w) => fit(cat({ fur: '#F5A742', expr: 'happy', extra: say(w[0], 50, 25, 80, 18, '#fff', { rot: -4 }) + (w[1] ? say(w[1], 50, 99, 92, 19, '#FFD23F') : '') }), 0.86, 1),
    envelope: (w) => fit(`<g transform="rotate(-8 50 36)">` + letter(50, 38, 1.1, crescent(0, 4, 8, '#1F9C8A')) + `</g>` + star(14, 20, 5) + star(88, 62, 4, '#FF9DBE') + under(w, 96), 0.86, 1),
    // Valentine's and the rest of the year
    heartsay: (w) => fit(`<path d="M50 92 C12 66 4 44 14 27 C24 12 43 16 50 31 C57 16 76 12 86 27 C96 44 88 66 50 92Z" fill="#F4543B"/><path d="M22 30 Q28 21 37 24" stroke="#FFB3A6" stroke-width="5" fill="none" stroke-linecap="round"/>` +
      (w[1] ? say(w[0], 50, 46, 56, 18, '#fff', { edge: '#B5301C', shadow: '#B5301C' }) + say(w[1], 50, 64, 64, 19, '#FFE27A', { edge: '#B5301C', shadow: '#B5301C' }) : say(w[0], 50, 58, 66, 24, '#fff', { edge: '#B5301C', shadow: '#B5301C' })), 0.95, 1),
    bear: (w) => fit(bear('love') + heart(88, 16, 0.8, '#FF5C9A') + heart(12, 58, 0.6) + under(w, 97, '#fff', '#FF9DBE'), 0.86, 1),
    lovecat: (w) => fit(cat({ fur: '#F3DDBB', dark: '#D7B88A', light: '#FFF9EF', expr: 'love', extra: say(w[0], 50, 25, 80, 18, '#FF9DBE', { rot: -4 }) + (w[1] ? say(w[1], 50, 99, 92, 19, '#fff') : '') }), 0.86, 1),
    loveletter: (w) => fit(`<g transform="rotate(-8 50 36)">` + letter(50, 38, 1.1, heart(0, 5, 1.05)) + `</g>` + heart(13, 18, 0.7, '#FF5C9A') + heart(88, 62, 0.6, '#FF9DBE') + under(w, 96, '#fff', '#FF9DBE'), 0.86, 1),
    rose: (w) => fit(line('M50 40 Q47 58 52 74', 5, '#2FA05A') + `<path d="M50 58 q14 -10 20 0 q-10 9 -20 0Z M49 64 q-14 -8 -20 2 q11 8 20 -2Z" fill="#2FA05A"/>` +
      `<path d="M30 22 Q28 46 50 46 Q72 46 70 22 Q62 30 50 20 Q38 30 30 22Z" fill="#E0352B"/><path d="M36 14 Q50 2 64 14 Q66 30 50 32 Q34 30 36 14Z" fill="#F4543B"/><path d="M43 16 Q50 8 57 15 Q56 24 50 23 Q46 22 48 17" fill="none" stroke="#B5301C" stroke-width="2.6" stroke-linecap="round"/>` + under(w, 97, '#fff', '#FF9DBE'), 0.84, 1),
    moonlove: (w) => fit(sky(heart(50, 34, 1.9, '#FF5C9A') + star(24, 36, 3.4) + star(77, 30, 3.4) + star(68, 15, 2.4) + star(31, 18, 2.4) +
      say(w[0], 50, 69, 74, 19, '#fff', { sw: 0, shadow: null }) + (w[1] ? say(w[1], 50, 84, 52, 14, '#FFE27A', { sw: 0, shadow: null }) : ''), '#3B1F52', '#6A3D8C'), 1, 0),
  };
  Stickers.season = (art, words) => {
    turkish = /[İŞĞşğ]/.test(words.join(''));
    return ART[art](words);
  };
})();
