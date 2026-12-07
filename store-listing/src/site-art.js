/*
 * Pictures for the website (site/assets/app and site/assets/stk), made from the same screens and
 * sticker art as the store graphics so the site and the listing look like one thing.
 * Screens are the app's screen alone, without a drawn phone around it.
 */
(function () {
  const { library, chat, section, card, sw, maker, soundsTab } = UI;
  const STATUS = '1,248 stickers · 412 with text';
  const CHIPS = ['All', 'Saved', 'Arjun', 'Riya', 'People', 'Characters', 'Animals', 'Food', 'Emoji', 'Words', 'Things', 'Animated', 'WhatsApp packs'];
  const PEOPLE = [{ who: 'riya', name: 'Riya' }, { who: 'arjun', name: 'Arjun' }, { who: 'meera', name: '' }, { who: 'nani', name: '' }, { who: 'kabir', name: '' }];

  const SCREENS = {
    'search-in-chat': () => chat({
      name: 'Riya', who: 'riya',
      messages: [{ from: 'in', text: 'it’s my birthday today!!' }, { from: 'out', text: 'wait, I have the perfect sticker' }],
      sheetOpts: { query: 'birthday', chipList: CHIPS, tiles: ['cakeHbd', 'happyBirthday', 'riyaBday', 'balloonsHbd', 'catParty', 'faceParty', 'gift', 'dogParty', 'cake'] },
    }),
    'words-on-it': () => library({
      status: STATUS, query: 'good night', chipList: CHIPS,
      tiles: ['goodNight', 'catNight', 'arjunNight', 'faceNight', 'goodNightStars', 'shubhRatri', 'catSleep', 'moon', 'dogSleep', 'riya_yawn', 'faceSleep', 'star'],
    }),
    'hindi': () => library({
      status: STATUS, query: 'kya baat', chipList: CHIPS,
      tiles: ['kyaBaat', 'bahutBadhiya', 'areWah', 'arjunBhai', 'shubhRatri', 'haha', 'kabirLol', 'thanks', 'lol', 'faceLaugh', 'riyaOk', 'fire'],
    }),
    'describe-it': () => library({
      dark: true, status: STATUS, query: 'crying cat', chipList: CHIPS,
      tiles: ['catCry', 'catSob', 'catCryGrey', 'catWhy', 'catSobBlack', 'catShock', 'dogSad', 'riyaNo', 'catSmug', 'kabir_cry', 'catSleep', 'nani_cry'],
    }),
    'faces': () => library({
      status: STATUS, people: PEOPLE, person: { who: 'riya', title: 'Riya · 14 stickers' }, chipList: CHIPS,
      tiles: [
        { id: 'riya_laugh', tag: 'Riya' }, { id: 'riyaParty', tag: 'Riya' }, { id: 'riyaOk', tag: 'Riya' },
        { id: 'riya_shock', tag: 'Riya' }, { id: 'riya_love', tag: 'Riya' }, { id: 'riya_cry', tag: 'Riya' },
        { id: 'riya_cool', tag: 'Riya' }, { id: 'riya_wink', tag: 'Riya' }, { id: 'riya_yawn', tag: 'Riya' },
      ],
    }),
    'keyboard': () => chat({
      name: 'Riya', who: 'riya', kb: true, toolbar: true, bubble: true,
      messages: [
        { from: 'out', sticker: 'naniBless' },
        { from: 'in', text: 'it’s nani’s birthday tomorrow' },
        { from: 'out', text: 'omg yes' },
        { from: 'in', text: 'send her the cake one' },
      ],
      box: { selected: 'birthday' },
    }),
    'maker': () => maker({ who: 'riya', shape: 'Circle' }),
    'sounds-tab': () => soundsTab({
      made: [
        { who: 'riya', name: 'Riya laughing', len: '4.7 s' },
        { id: 'catWhy', name: 'Whyyy', len: '2.1 s' },
        { id: 'kyaBaat', name: 'Kya baat', len: '3.4 s' },
        { who: 'arjun', name: 'Arjun: bhai', len: '1.8 s' },
      ],
    }),
    'animated': () => library({
      status: STATUS, chipList: ['All', 'Saved', 'Animated', 'Sound', 'Arjun', 'Riya', 'People'], chipOn: 'Animated',
      tiles: [
        { id: 'catParty', anim: true }, { id: 'faceLaugh', sound: true }, { id: 'dogHappy', anim: true },
        { id: 'kabirLol', anim: true }, { id: 'haha', sound: true }, { id: 'fire', anim: true },
        { id: 'heart', anim: true }, { id: 'riyaOk', anim: true }, { id: 'star', anim: true },
        { id: 'faceParty', anim: true }, { id: 'okBye', anim: true }, { id: 'dogCool', anim: true },
      ],
    }),
    'sound-group': () => library({
      status: STATUS, query: 'sound', chipList: ['All', 'Saved', 'Sound', 'Animated', 'Arjun', 'Riya', 'People'], chipOn: 'Sound',
      tiles: [
        { id: 'faceLaugh', sound: true }, { id: 'haha', sound: true }, { id: 'aaah', sound: true },
        { id: 'micLoud', sound: true }, { id: 'kabirLol', sound: true }, { id: 'riyaOmg', sound: true },
      ],
    }),
    'groups': () => library({
      status: STATUS, chipList: ['Animals', 'All', 'Saved', 'People', 'Characters', 'Food', 'Emoji', 'Words'], chipOn: 'Animals',
      tiles: ['catHappy', 'dogHappy', 'catLove', 'dogCool', 'catSmug', 'dogParty', 'catShock', 'dogSleep', 'catCry', 'catParty', 'dogSad', 'catNight'],
    }),
    'settings': () => `<div class="screen ui light settings-shot" style="padding:46px 16px 0;gap:0">` +
      section('Animated stickers', [
        { title: 'Send as', summary: 'Sticker (recommended)' },
        { title: 'Fit stickers to WhatsApp’s rules', summary: 'WhatsApp only plays a sticker from another app if it is exactly 512 × 512 and under 500 KB. This fixes them before sending; your originals aren’t touched.', end: sw(true) },
        { title: 'Prepare in the background', summary: 'Ready before you need them, so sending is instant', end: sw(true) },
      ]) +
      section('Your stickers', [
        { title: 'WhatsApp Stickers', summary: 'Stickers from your chats · 1,036' },
        { title: 'WhatsApp’s own packs', summary: 'Backup Excluded Stickers · 212' },
        { title: 'Show', summary: 'Everything' },
      ]) + `</div>`,
    'privacy': () => `<div class="screen ui dark settings-shot" style="padding:46px 16px 0;gap:0">` +
      section('Privacy', [
        { title: 'Everything stays on this phone', summary: 'Your stickers, the words and faces found in them, your tags, your sounds and what you search for are all kept here.' },
        { title: 'No internet access', summary: 'The app doesn’t have Android’s internet permission, so it has no way to send anything anywhere.' },
        { title: 'Microphone only when you record', summary: 'It listens only while you record a sound for a sticker, and only if you allow it.' },
      ]) +
      section('Sending', [
        { title: 'Sticker keyboard', summary: 'On · never used for typing', end: sw(true) },
        { title: 'Sticker Search button', summary: 'On · puts the sticker you pick into the chat', end: sw(true) },
      ]) + `</div>`,
  };

  // Stickers on their own, for the search demo on the home page and loose on pages.
  const STICKERS = ['goodNight', 'catNight', 'shubhRatri', 'goodNightStars', 'faceNight', 'moon',
    'catCry', 'catSob', 'catWhy', 'catCryGrey', 'dogSad',
    'happyBirthday', 'cakeHbd', 'balloonsHbd', 'catParty', 'riyaBday', 'gift',
    'kyaBaat', 'bahutBadhiya', 'areWah', 'arjunBhai',
    'lol', 'haha', 'kabirLol', 'faceLaugh', 'okBye', 'thanks', 'nope',
    'chai', 'chaiText', 'samosa', 'pizza', 'thumb', 'riyaOk', 'heart', 'fire', 'star',
    'goodMorning', 'dogHappy', 'dogCool', 'catHappy', 'catLove', 'riyaOmg', 'meeraWow', 'naniBless',
    'speaker', 'micLoud', 'aaah', 'lock', 'ghost',
    'catSleep', 'dogSleep', 'faceSleep', 'arjunNight', 'faceLove', 'faceCool', 'faceWow', 'dogParty', 'cake', 'balloons', 'catShock', 'catSmug', 'faceAngry', 'faceParty'];

  // Screens are saved under names that say what they show, which image search reads.
  // Keep in step with SCREEN_FILE in tools/build_site.py.
  const SCREEN_FILE = {
    'search-in-chat': 'whatsapp-sticker-search-in-chat', 'words-on-it': 'search-whatsapp-stickers-by-text',
    'hindi': 'search-hindi-whatsapp-stickers', 'describe-it': 'find-whatsapp-sticker-by-describing-it',
    'faces': 'whatsapp-stickers-grouped-by-face', 'keyboard': 'find-sticker-in-text-selection-menu-gboard',
    'maker': 'whatsapp-sound-sticker-maker', 'sounds-tab': 'sound-stickers-tab',
    'animated': 'animated-whatsapp-stickers', 'sound-group': 'whatsapp-sound-stickers-from-chats',
    'groups': 'whatsapp-stickers-sorted-into-groups', 'settings': 'fit-stickers-to-whatsapp-512-rules',
    'privacy': 'sticker-search-privacy-offline',
  };
  window.SITE_ART = [
    ...Object.entries(SCREENS).map(([name, html]) => ({ file: `app/${SCREEN_FILE[name] || name}`, w: 360, h: 780, html, kind: 'screen' })),
    ...STICKERS.map((id) => ({ file: `stk/${id}`, w: 200, h: 200, html: () => `<div class="lone">${Stickers.svg(id)}</div>`, kind: 'sticker' })),
  ];
})();
