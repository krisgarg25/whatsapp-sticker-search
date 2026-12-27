/*
 * The store graphics themselves. Each one is a fixed-size stage (Google Play's exact pixels),
 * composed from a headline, the app's screens and loose stickers.
 */
(function () {
  const { library, chat, section, card, sw, chips, tile, faces, faceMark, logoMark, ic, maker, soundCard, selBar, speakCard } = UI;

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
  // Side by side in the Play Store they read as one picture. The recipe:
  //   the background flows from one into the next, never stopping at a join;
  //   the first says what the app is, the second shows its main job, the third the thing people
  //   will talk about, the rest what other sticker apps don't have;
  //   one sentence each and nothing more to read; every phone at an angle of its own, with parts of
  //   the app hovering over its screen; and glossy objects and stickers for fun.
  const W = 1080;
  const H = 1920;
  const THEMES = ['t-teal', 't-mint', 't-sun', 't-teal', 't-cream', 't-mint', 't-sun', 't-ink'];
  const N = THEMES.length;
  // Each colour from top to bottom, and the two tints its edge is layered with.
  const FILL = {
    't-teal': ['#1A8172', '#0C5349'], 't-mint': ['#E3F8F2', '#A9E4D6'], 't-sun': ['#FFD54F', '#FFB01A'],
    't-cream': ['#FFF8E8', '#F3E1BC'], 't-ink': ['#12352F', '#071512'],
  };

  // Each join: straight through the headlines (so no colour cuts into text), then a long sweep below
  // that carries one screenshot's colour deep into the next.
  const JOINS = [[-6, 330, -260], [4, -340, 230], [-4, 360, -300], [6, -300, 320], [-6, 340, -240], [4, -360, 260], [-4, 300, -330]];
  const background = () => {
    const full = W * N;
    let defs = '';
    let svg = '';
    Object.entries(FILL).forEach(([t, [a, b]]) => {
      defs += `<linearGradient id="g-${t}" x1="0" y1="0" x2="0" y2="1"><stop offset=".25" stop-color="${a}"/><stop offset="1" stop-color="${b}"/></linearGradient>`;
    });
    defs += `<linearGradient id="sheen" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#fff" stop-opacity="0"/><stop offset=".45" stop-color="#fff" stop-opacity=".85"/><stop offset="1" stop-color="#fff" stop-opacity=".25"/></linearGradient>` +
      `<filter id="soft" x="-20%" y="-20%" width="140%" height="140%"><feGaussianBlur stdDeviation="26"/></filter>`;
    svg += `<rect width="${full}" height="${H}" fill="url(#g-${THEMES[0]})"/>`;
    const close = ` L${full + 40} ${H + 20} L${full + 40} -20 Z`;
    for (let k = 0; k < N - 1; k++) {
      const t = THEMES[k + 1];
      // Two bands of the next colour running ahead of it, each with a shadow of its own, then the colour itself.
      [[-120, 34, .42], [-58, 16, .68], [0, 0, 1]].forEach(([dx, sway, o]) => {
        const d = bandPath(k, dx, sway);
        svg += `<path d="${d}${close}" fill="#04211C" opacity=".20" filter="url(#soft)" transform="translate(-16 14)"/>`;
        svg += `<path d="${d}${close}" fill="url(#g-${t})" opacity="${o}"/>`;
        svg += `<path d="${d}" fill="none" stroke="url(#sheen)" stroke-width="${o === 1 ? 5 : 3}" opacity=".8"/>`;
      });
    }
    // Soft light where each phone sits.
    THEMES.forEach((t, i) => {
      defs += `<radialGradient id="glow${i}"><stop offset="0" stop-color="#fff" stop-opacity="${t === 't-ink' || t === 't-teal' ? '.20' : '.55'}"/><stop offset="1" stop-color="#fff" stop-opacity="0"/></radialGradient>`;
      svg += `<ellipse cx="${i * W + 540}" cy="1180" rx="640" ry="620" fill="url(#glow${i})"/>`;
    });
    return `<svg class="pano-bg" width="${full}" height="${H}" viewBox="0 0 ${full} ${H}"><defs>${defs}</defs>${svg}</svg>`;
  };
  // A band leaves its colour's edge below the headline, so the top of each screenshot stays one colour.
  const bandPath = (k, dx, sway) => {
    const X = (k + 1) * W;
    const [a, b, c] = JOINS[k];
    const x1 = X + b + dx * 1.2 + sway;
    const x2 = X + c + dx * 1.6 - sway;
    return `M${X + a} -20 L${X + a} 520 C${X + a} 900 ${x1} 860 ${x1} 1230 S${x2} 1640 ${x2} ${H + 20}`;
  };

  /**
   * A phone in space. x, y: where its middle is; s: its size; rx, ry, rz: how it is turned.
   * pops: parts of the app hovering [z] above the screen, at x, y, w (h) in the phone's own pixels.
   */
  const phone3d = (screen, { x, y, s = 2.2, rx = 0, ry = 0, rz = 0, pops = [], z = 4, out = '' }) => {
    let rig = `<i class="cast" style="transform:translateZ(-70px)"></i>`;
    for (let i = 14; i >= 1; i--) rig += `<i class="edge" style="transform:translateZ(-${(i * 0.95).toFixed(2)}px)"></i>`;
    rig += `<div class="phone ${out}">${screen}</div><i class="gloss" style="transform:translateZ(.6px)"></i>`;
    for (const p of pops) {
      const h = p.h ? `height:${p.h}px;` : '';
      rig += `<i class="pshade" style="left:${p.x + 8}px;top:${p.y + 16}px;width:${p.w}px;height:${p.h || 50}px;transform:translateZ(3px) rotate(${p.rot || 0}deg)"></i>` +
        `<div class="pop ui ${p.dark ? 'dark' : 'light'} ${p.cls || ''}" style="left:${p.x}px;top:${p.y}px;width:${p.w}px;${h}transform:translateZ(${p.z || 60}px) rotate(${p.rot || 0}deg)">${p.html}</div>`;
    }
    return `<div class="scene" style="left:${x}px;top:${y}px;z-index:${z}"><div class="rig" style="zoom:${s};transform:rotateX(${rx}deg) rotateY(${ry}deg) rotateZ(${rz}deg)">${rig}</div></div>`;
  };
  const popSearch = (q, x, y, w, z, dark) => ({ x, y, w, h: 52, z, dark, cls: dark ? '' : 'white', html: `<div class="a-search">${ic('search', 22)}<div class="a-q"><span class="q">${q}</span><i class="caret"></i></div><span class="a-clear">${ic('close')}</span></div>` });
  const popTile = (id, x, y, w, z, rot = 0, dark = false) => ({ x, y, w, h: w, z, rot, dark, html: `<div class="tile">${Stickers.svg(id)}</div>` });
  const prop = (name, x, y, size, rot = 0, zi = 6, cls = '') =>
    `<img class="prop ${cls}" src="props/${name}.png" style="left:${x}px;top:${y}px;width:${size}px;height:${size}px;transform:rotate(${rot}deg);z-index:${zi}">`;
  const panel = (i, inner, style = '') => `<div class="panel ${THEMES[i]}" style="left:${i * W}px;${style}">${inner}</div>`;

  // What each one says, in each of the listing's languages. One sentence; [brackets] mark the word
  // that becomes a label. The app itself is in English, so its screens stay as they are; [say] is
  // what someone typed for the sticker to say.
  const TEXT = {
    en: { say: 'Happy birthday,<br>Rahul!', lines: [
      ['Find any', 'WhatsApp sticker', 'in [seconds]'], ['Type it, or just', '[describe] it'], ['Make stickers', 'that [talk]'], ['Send as many', 'as you [like]'],
      ['Every sticker', 'of a [friend]'], ['Turn them into', 'your own [pack]'], ['Animated ones', 'arrive [moving]'], ['Your stickers [never]', 'leave your phone'] ] },
    hi: { say: 'जन्मदिन मुबारक,<br>राहुल!', lines: [
      ['कोई भी WhatsApp', 'स्टिकर, कुछ ही', '[सेकंड] में'], ['लिखकर ढूँढिए,', 'या बस [बताइए]'], ['[बोलने] वाले', 'स्टिकर बनाइए'], ['जितने चाहें,', 'उतने [भेजिए]'],
      ['एक [दोस्त] के', 'सारे स्टिकर'], ['अपना ख़ुद का', '[पैक] बनाइए'], ['चलने वाले स्टिकर', '[चलते] पहुँचें'], ['आपके स्टिकर फ़ोन से', 'बाहर [कभी नहीं] जाते'] ] },
    es: { say: '¡Feliz cumple,<br>Leo!', lines: [
      ['Encuentra tu', 'sticker de WhatsApp', 'en [segundos]'], ['Escríbelo, o solo', '[descríbelo]'], ['Crea stickers', 'que [hablan]'], ['Envía todos los', 'que [quieras]'],
      ['Todos los stickers', 'de un [amigo]'], ['Crea tu propio', '[paquete]'], ['Los animados llegan', 'en [movimiento]'], ['Tus stickers [nunca]', 'salen de tu teléfono'] ] },
    pt: { say: 'Feliz aniversário,<br>Léo!', lines: [
      ['Ache sua figurinha', 'do WhatsApp em', '[segundos]'], ['Digite, ou apenas', '[descreva]'], ['Crie figurinhas', 'que [falam]'], ['Envie quantas', 'você [quiser]'],
      ['Todas as figurinhas', 'de um [amigo]'], ['Crie o seu', 'próprio [pacote]'], ['As animadas chegam', 'em [movimento]'], ['Suas figurinhas [nunca]', 'saem do seu celular'] ] },
    id: { say: 'Selamat ulang<br>tahun, Budi!', lines: [
      ['Temukan stiker', 'WhatsApp dalam', 'hitungan [detik]'], ['Ketik, atau', '[jelaskan] saja'], ['Buat stiker', 'yang [berbicara]'], ['Kirim sebanyak', 'yang kamu [mau]'],
      ['Semua stiker', '[temanmu]'], ['Jadikan [paket]', 'stikermu sendiri'], ['Yang bergerak', 'tetap [bergerak]'], ['Stikermu [tak pernah]', 'keluar dari ponselmu'] ] },
    tr: { say: 'İyi ki doğdun,<br>Can!', lines: [
      ['WhatsApp çıkartmanı', '[saniyeler]', 'içinde bul'], ['Yaz, ya da sadece', '[tarif et]'], ['[Konuşan]', 'çıkartmalar yap'], ['[İstediğin]', 'kadar gönder'],
      ['Bir [arkadaşının]', 'tüm çıkartmaları'], ['Kendi [paketini]', 'yap'], ['Hareketli olanlar', '[hareketli] ulaşır'], ['Çıkartmaların telefonundan', '[hiç] çıkmaz'] ] },
    fr: { say: "Joyeux anniv,<br>Léo !", lines: [["Trouvez vos stickers", "WhatsApp en", "quelques [secondes]"], ["Tapez, ou", "[décrivez]-le"], ["Créez des stickers", "qui [parlent]"], ["Envoyez-en autant", "que vous [voulez]"], ["Tous les stickers", "d’un [ami]"], ["Créez votre", "propre [pack]"], ["Les animés arrivent", "en [mouvement]"], ["Vos stickers ne quittent", "[jamais] votre téléphone"]] },
    de: { say: "Alles Gute,<br>Leo!", lines: [["Finde jeden", "WhatsApp-Sticker", "in [Sekunden]"], ["Tippen oder", "[beschreiben]"], ["Mach Sticker,", "die [sprechen]"], ["Schick so viele,", "wie du [willst]"], ["Alle Sticker", "von [Freunden]"], ["Mach dein", "eigenes [Paket]"], ["Animierte kommen", "[bewegt] an"], ["Deine Sticker bleiben", "[immer] auf dem Handy"]] },
    it: { say: "Buon compleanno,<br>Leo!", lines: [["Trova ogni sticker", "WhatsApp in pochi", "[secondi]"], ["Scrivilo, o solo", "[descrivilo]"], ["Crea sticker", "che [parlano]"], ["Inviane quanti", "ne [vuoi]"], ["Tutti gli sticker", "di un [amico]"], ["Crea il tuo", "[pacchetto]"], ["Quelli animati", "[si muovono]"], ["I tuoi sticker non", "lasciano [mai] il telefono"]] },
    ru: { say: "С днём рождения,<br>Лёва!", lines: [["Любой стикер", "WhatsApp за", "[секунды]"], ["Напишите или", "[опишите]"], ["Стикеры, которые", "[говорят]"], ["Отправляйте", "сколько [хотите]"], ["Все стикеры", "[друга]"], ["Соберите свой", "[набор]"], ["Анимированные", "[двигаются]"], ["Стикеры [никогда]", "не покидают телефон"]] },
    bn: { say: "শুভ জন্মদিন,<br>রাহুল!", lines: [["যেকোনো WhatsApp", "স্টিকার, কয়েক", "[সেকেন্ডে]"], ["লিখুন, অথবা শুধু", "[বর্ণনা] দিন"], ["[কথা বলা]", "স্টিকার বানান"], ["যত খুশি", "তত [পাঠান]"], ["এক [বন্ধুর]", "সব স্টিকার"], ["নিজের [প্যাক]", "বানান"], ["চলমান স্টিকার", "[চলতেই] থাকে"], ["স্টিকার [কখনো] ফোনের", "বাইরে যায় না"]] },
    mr: { say: "वाढदिवसाच्या शुभेच्छा,<br>राहुल!", lines: [["कोणताही WhatsApp", "स्टिकर, काही", "[सेकंदांत]"], ["लिहा, किंवा फक्त", "[वर्णन] करा"], ["[बोलणारे]", "स्टिकर बनवा"], ["हवे तितके", "[पाठवा]"], ["एका [मित्राचे]", "सगळे स्टिकर"], ["स्वतःचा [पॅक]", "बनवा"], ["हलणारे स्टिकर", "[हलतच] पोहोचतात"], ["स्टिकर [कधीही]", "फोनबाहेर जात नाहीत"]] },
    ta: { say: "பிறந்தநாள்<br>வாழ்த்துகள்!", lines: [["எந்த WhatsApp", "ஸ்டிக்கரும் சில", "[நொடிகளில்]"], ["எழுதுங்கள், அல்லது", "[விவரியுங்கள்]"], ["[பேசும்] ஸ்டிக்கர்", "உருவாக்குங்கள்"], ["விரும்பும் அளவு", "[அனுப்புங்கள்]"], ["ஒரு [நண்பரின்]", "எல்லா ஸ்டிக்கரும்"], ["உங்கள் சொந்த", "[பேக்]"], ["அசையும் ஸ்டிக்கர்", "[அசைந்தே] சேரும்"], ["ஸ்டிக்கர்கள் போனை விட்டு", "[வெளியேறாது]"]] },
    ur: { say: "سالگرہ مبارک،<br>علی!", lines: [["کوئی بھی WhatsApp", "اسٹیکر، چند", "[سیکنڈ] میں"], ["لکھیں، یا بس", "[بیان] کریں"], ["[بولنے] والے", "اسٹیکر بنائیں"], ["جتنے چاہیں", "[بھیجیں]"], ["ایک [دوست] کے", "سب اسٹیکر"], ["اپنا [پیک]", "بنائیں"], ["متحرک اسٹیکر", "[چلتے] پہنچیں"], ["اسٹیکر [کبھی] فون سے", "باہر نہیں جاتے"]] },
  };
  const LANG = TEXT[new URLSearchParams(location.search).get('lang')] ? new URLSearchParams(location.search).get('lang') : 'en';
  const HEADLINES = TEXT[LANG].lines;

  const PANELS = [
    // 1. The app in one sentence, and in one picture: your stickers, searchable, inside the chat.
    () => phone3d(chat({
      name: 'Riya', who: 'riya',
      messages: [{ from: 'in', text: 'it’s my birthday today!!' }, { from: 'out', text: 'wait, I have the perfect sticker' }],
      sheetOpts: { query: 'birthday', chipList: CHIPS, tiles: ['cakeHbd', { id: 'happyBirthday', out: true }, 'riyaBday', 'balloonsHbd', 'catParty', { id: 'faceParty', out: true }, 'gift', 'dogParty', 'cake'], footer: 'Tap to send. Your stickers stay open for more.' },
    }), {
      x: 560, y: 1400, s: 2.42, rx: 14, ry: -20, rz: 7, out: 'out-search',
      pops: [popSearch('birthday', 4, 318, 372, 70), popTile('happyBirthday', 126, 430, 130, 92, -5), popTile('faceParty', 250, 536, 116, 70, 5)],
    }) +
      prop('magnifier', 730, 470, 330, 6, 7) +
      fl('catParty', -70, 1180, 260, -14, 7) +
      fl('balloonsHbd', 40, 560, 170, -10, 2, 'soft'),

    // 2. The main job: search by words, or by what is in the picture.
    () => phone3d(library({
      dark: true, status: STATUS, query: 'crying cat', chipList: CHIPS,
      tiles: [{ id: 'catCry', out: true }, 'catSob', 'catCryGrey', 'catWhy', { id: 'catSobBlack', out: true }, 'catShock', 'dogSad', 'riyaNo', 'catSmug', 'kabir_cry', 'catSleep', 'nani_cry'],
    }), {
      x: 540, y: 1330, s: 2.36, rx: 12, ry: 22, rz: -8, out: 'out-search',
      pops: [popSearch('crying cat', -8, 134, 392, 76, true), popTile('catCry', 14, 256, 128, 112, 5, true), popTile('catSobBlack', 138, 386, 112, 70, -4, true)],
    }) +
      prop('star', 60, 470, 210, -14, 3) +
      fl('shubhRatri', 800, 1530, 260, 10, 7) +
      fl('chaiText', 840, 500, 190, 12, 2, 'soft'),

    // 3. The one people tell their friends about.
    () => phone3d(maker({ who: 'riya', shape: 'Circle' }), {
      x: 520, y: 1380, s: 2.4, rx: 13, ry: -22, rz: -7, out: 'out-sound',
      pops: [{ x: 4, y: 440, w: 372, h: 150, z: 84, html: soundCard({ len: '4.7 s of up to 10 s', range: '1.2 s to 5.9 s · your recording' }) }],
    }) +
      `<div class="say" style="left:470px;top:590px;transform:rotate(5deg);z-index:8">${TEXT[LANG].say}</div>` +
      prop('mic', -120, 560, 400, -4, 7) +
      prop('bubble', 792, 1600, 280, 6, 8) +
      fl('aaah', -40, 1660, 230, -10, 7),

    // 4. Your stickers stay open.
    () => phone3d(chat({
      name: 'Arjun', who: 'arjun',
      messages: [{ from: 'in', text: 'how was the match??' }, { from: 'out', sticker: 'arjunBhai' }, { from: 'out', sticker: 'fire' }],
      ime: { chipList: CHIPS, waiting: 'Send 3 stickers here', tiles: ['kyaBaat', 'arjunBhai', 'fire', 'faceCool', 'lol', 'riyaOk', 'haha', 'catHappy', 'thumb', 'areWah'], h: 316 },
    }), {
      x: 580, y: 1330, s: 2.3, rx: 12, ry: 20, rz: 6, out: 'out-wait',
      pops: [{ x: 6, y: 496, w: 368, h: 40, z: 84, html: `<div class="im-wait">Send 3 stickers here</div>` }],
    }) +
      prop('plane', 10, 440, 350, -10, 7) +
      fl('faceCool', 20, 1590, 250, -12, 7),

    // 5. Who is in it.
    () => phone3d(library({
      status: STATUS, people: PEOPLE, person: { who: 'riya', title: 'Riya · 14 stickers' }, chipList: CHIPS,
      tiles: ['riya_laugh', 'riyaParty', 'riya_love', 'riya_shock', 'riyaOk', 'riya_cry', 'riya_cool', 'riya_wink', 'riya_yawn'].map((id) => ({ id, tag: 'Riya', out: id === 'riyaOk' })),
    }), {
      x: 530, y: 1350, s: 2.4, rx: 13, ry: -21, rz: -6, out: 'out-faces',
      pops: [{ x: 0, y: 242, w: 380, h: 104, z: 80, html: faces(PEOPLE, 'riya', 'Name?') }, { x: 132, y: 536, w: 118, h: 118, z: 66, rot: 5, html: `<div class="tile">${Stickers.svg('riyaOk')}</div>` }],
    }) +
      prop('heart', 740, 470, 290, 8, 7) +
      fl('riyaOmg', 836, 1660, 250, 9, 7),

    // 6. A WhatsApp pack out of anything in the library.
    () => phone3d(library({
      status: STATUS, query: 'good night', chipList: CHIPS, selected: 5,
      tiles: [...['goodNight', 'catNight', 'arjunNight', 'faceNight', 'goodNightStars'].map((id) => ({ id, selected: true, out: id === 'catNight' || id === 'faceNight' })), 'shubhRatri', 'catSleep', 'moon', 'dogSleep', 'riya_yawn', 'faceSleep', 'star'],
    }), {
      x: 500, y: 1240, s: 2.14, rx: 32, ry: 14, rz: -15, out: 'out-sel',
      pops: [{ x: 0, y: 646, w: 380, h: 100, z: 70, html: selBar(5) }, popTile('catNight', 130, 258, 124, 96, -6), popTile('faceNight', 8, 388, 116, 66, 5)],
    }) +
      prop('bolt', 770, 480, 280, 8, 7) +
      fl('goodNightStars', 24, 500, 210, -12, 6) +
      fl('dogSleep', 20, 1610, 250, -8, 7),

    // 7. Moving ones that still move.
    () => phone3d(library({
      status: STATUS, chipList: ['All', 'Saved', 'Animated', 'Sound', 'Arjun', 'Riya', 'People'], chipOn: 'Animated',
      tiles: [
        { id: 'catParty', anim: true }, { id: 'faceLaugh', out: true }, { id: 'riya_laugh', anim: true },
        { id: 'kabirLol', anim: true }, { id: 'haha', sound: true }, { id: 'dogHappy', out: true },
        { id: 'fire', out: true }, { id: 'riyaOk', anim: true }, { id: 'star', anim: true },
        { id: 'dogParty', anim: true }, { id: 'faceParty', anim: true }, { id: 'balloons', anim: true },
      ],
    }), {
      x: 530, y: 1400, s: 2.42, rx: 13, ry: -20, rz: 8,
      pops: [popTile('faceLaugh', 128, 248, 126, 60, -4), popTile('dogHappy', 242, 366, 126, 92, 6), popTile('fire', 14, 486, 116, 74, -6)],
    }) +
      prop('play', 40, 470, 270, -6, 7) +
      fl('catParty', 800, 500, 240, 14, 7),

    // 8. Privacy, in the app's own words.
    () => phone3d(UI.screen(
      `<div class="mk-body">` +
      section('Privacy', [
        { title: 'Your stickers stay on this phone', summary: 'So do the words and faces found in them, your tags, sounds and searches.' },
        { title: 'Ads are optional', summary: 'The app asks once. Say no and there are none, and the app stays offline.' },
        { title: 'Microphone only when you record', summary: 'It listens only while you record a sound for a sticker, and only if you allow it.' },
      ], 'lock') + `</div>`, { dark: true, head: UI.backTop('Settings') }), {
      x: 540, y: 1330, s: 2.36, rx: 12, ry: 21, rz: -7, out: 'out-row',
      pops: [{ x: 0, y: 290, w: 380, h: 106, z: 90, dark: true, html: `<div style="background:var(--sc-highest);border-radius:24px">${card([{ title: 'Ads are optional', summary: 'The app asks once. Say no and there are none, and the app stays offline.' }])}</div>` }],
    }) +
      prop('lock', 640, 1230, 430, 6, 8) +
      `<div class="brandline" style="left:300px;top:1750px;font-size:64px;z-index:9;filter:drop-shadow(0 6px 18px #04120f)">${logoMark(96)}<span>Sticker Search</span></div>`,
  ];

  const SLICES = [
    'phone-01-find-in-seconds-1080x1920.png',
    'phone-02-type-or-describe-1080x1920.png',
    'phone-03-stickers-that-talk-1080x1920.png',
    'phone-04-send-many-1080x1920.png',
    'phone-05-stickers-of-a-friend-1080x1920.png',
    'phone-06-your-own-pack-1080x1920.png',
    'phone-07-arrive-moving-1080x1920.png',
    'phone-08-private-1080x1920.png',
  ];

  // On a join, half in one screenshot and half in the next.
  const seam = (k, id, y, size, rot) =>
    `<div class="fl seam" style="left:${(k + 1) * W - size / 2}px;top:${y}px;width:${size}px;height:${size}px;transform:rotate(${rot}deg)">${Stickers.svg(id)}</div>`;
  const seamProp = (k, name, y, size, rot) => prop(name, (k + 1) * W - size / 2, y, size, rot, 9);

  add('phones', 'phone-panorama-8640x1920.png', W * N, H, () =>
    `<div class="stage pano lang-${LANG}">` + background() +
    PANELS.map((p, i) => panel(i, copy(HEADLINES[i]) + p())).join('') +
    seam(0, 'heart', 930, 230, -9) +
    seam(1, 'bahutBadhiya', 1120, 270, 8) +
    seamProp(2, 'note', 960, 310, 4) +
    seam(3, 'haha', 1330, 250, -9) +
    seam(4, 'speaker', 640, 240, 9) +
    seam(5, 'cakeHbd', 1120, 260, 8) +
    seam(6, 'faceLaugh', 1180, 230, -9) +
    `</div>`);
  ASSETS[ASSETS.length - 1].slices = SLICES;

  // The feature graphic: the banner across the top of the listing. Its colours sweep like the panorama's.
  const banner = (cls = '') =>
    `<div class="stage feature ${cls} t-teal">` +
    `<svg class="feat-bg" width="1024" height="520" viewBox="0 0 1024 520"><defs>` +
    `<linearGradient id="f1" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#1A8172"/><stop offset="1" stop-color="#0C5349"/></linearGradient>` +
    `<linearGradient id="f2" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#FFD54F"/><stop offset="1" stop-color="#FFB01A"/></linearGradient>` +
    `<filter id="fs" x="-20%" y="-20%" width="140%" height="140%"><feGaussianBlur stdDeviation="12"/></filter></defs>` +
    `<rect width="1024" height="520" fill="url(#f1)"/>` +
    [[-46, .35], [-22, .6], [0, 1]].map(([dx, o]) => {
      const d = `M${650 + dx} -10 C${560 + dx} 120 ${700 + dx * 1.4} 200 ${612 + dx * 1.4} 330 S${540 + dx * 2} 460 ${560 + dx * 2} 540 L1040 540 L1040 -10 Z`;
      return `<path d="${d}" fill="#04211C" opacity=".22" filter="url(#fs)" transform="translate(-8 6)"/><path d="${d}" fill="url(#f2)" opacity="${o}"/>`;
    }).join('') + `</svg>` +
    `<div class="brandline">${faceMark(40)}<span>Sticker Search</span></div>` +
    copy(['Find any', 'sticker', 'in [seconds]']) +
    phone3d(library({
      status: STATUS, query: 'crying cat', chipList: CHIPS,
      tiles: [{ id: 'catCry', out: true }, 'catSob', 'catCryGrey', 'catWhy', { id: 'catSobBlack', out: true }, 'catShock', 'dogSad', 'riyaNo', 'catSmug'],
    }), {
      x: 796, y: 400, s: 0.86, rx: 14, ry: -20, rz: 7, out: 'out-search',
      pops: [popSearch('crying cat', -34, 126, 400, 84), popTile('catCry', 10, 236, 136, 110, -5), popTile('catSobBlack', 136, 362, 118, 66, 4)],
    }) +
    prop('magnifier', 556, 66, 150, 4, 7) +
    prop('mic', 540, 296, 176, 8, 7) +
    fl('lol', 906, 300, 122, 10, 7) +
    fl('kyaBaat', 916, 12, 108, 10, 3) +
    `</div>`;
  add('feature', 'feature-graphic-1024x500.png', 1024, 500, () => banner(), 2);
  ASSETS[ASSETS.length - 1].smaller = true;

  // The same banner at GitHub's 2:1, for the repository's social preview (Settings > Social preview).
  add('social', 'github-social-preview-1280x640.png', 1024, 512, () => banner('social'), 1.25);

  window.ASSETS = ASSETS;
})();
