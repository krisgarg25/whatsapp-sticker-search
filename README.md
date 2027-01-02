<div align="center">

<img src="store-listing/out/feature-graphic-1024x500.png" alt="Sticker Search: a WhatsApp sticker search and sound sticker maker for Android" width="860">

# Sticker Search: WhatsApp sticker finder and sound sticker maker

**Find any WhatsApp sticker by the words on it, by what it shows, or by who is in it, and send it without leaving the chat.<br>Make sound stickers of your own. On-device and open source.**

[![GitHub stars](https://img.shields.io/github/stars/krisgarg25/whatsapp-sticker-search?style=social)](https://github.com/krisgarg25/whatsapp-sticker-search/stargazers)
[![Build](https://github.com/krisgarg25/whatsapp-sticker-search/actions/workflows/build.yml/badge.svg)](https://github.com/krisgarg25/whatsapp-sticker-search/actions/workflows/build.yml)
[![Latest release](https://img.shields.io/github/v/release/krisgarg25/whatsapp-sticker-search?color=1F7A6D&label=release)](https://github.com/krisgarg25/whatsapp-sticker-search/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/krisgarg25/whatsapp-sticker-search/total?color=1F7A6D)](https://github.com/krisgarg25/whatsapp-sticker-search/releases)
[![Google Play](https://img.shields.io/badge/Google%20Play-install-1F7A6D?logo=googleplay&logoColor=white)](https://play.google.com/store/apps/details?id=app.stickerfind)
![Android 10+](https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)
![Your stickers: never uploaded](https://img.shields.io/badge/your%20stickers-never%20uploaded-1F7A6D)
[![Licence: MIT](https://img.shields.io/badge/licence-MIT-blue)](LICENSE)
[![Website](https://img.shields.io/badge/website-stickersearch.krisgarg.in-1F7A6D)](https://stickersearch.krisgarg.in/)

**[▶ Get it on Google Play](https://play.google.com/store/apps/details?id=app.stickerfind)** · [APK](https://github.com/krisgarg25/whatsapp-sticker-search/releases/latest) · [Website](https://stickersearch.krisgarg.in/) · [Free stickers](https://stickersearch.krisgarg.in/stickers/) · [Screenshots](#screenshots) · [Features](#features) · [Sound stickers](#sound-stickers) · [How it works](#how-it-works) · [Build](#build-from-source) · [FAQ](#faq)

**⭐ If Sticker Search helps you, please [star this repo](https://github.com/krisgarg25/whatsapp-sticker-search) so more people can find it!**

</div>

## Why

After a few hundred stickers, finding the one you want means scrolling. Sticker Search reads every sticker you have sent or received, so you type what you remember about it instead: the words on it ("good night", "kya baat"), what the picture shows ("crying cat"), or whose face it is.

It all happens on your phone, with no account. Your stickers are never uploaded.

## Highlights

- 🔤 **Search by the text on a sticker**, in English, Hindi and other languages written in Latin letters (Hindi typed the way people chat: `kya baat` finds क्या बात).
- 🖼️ **Search by what it shows**: describe it, and an on-device CLIP model finds it. No tagging.
- 🌍 **In 16 languages**: the app and the search. `gato llorando`, `кот плачет` and `ro rahi billi` all find the crying cat.
- 🙂 **Search by face**: stickers are grouped by who is in them. Name a friend once.
- 🔊 **Make sound stickers**: a photo or sticker plus your voice, a song or a video's sound.
- 💬 **Works inside WhatsApp, with your own keyboard**: select a word, choose *Find sticker*.
- 🎞️ **Animated stickers arrive moving**: each one is fitted to WhatsApp's rules first.
- 🔒 **Private by design**: everything is read and searched on the phone. There are a few ads while you browse; one switch in Settings turns them off, and then the app stays offline.

## Screenshots

<p align="center">
  <img src="store-listing/out/readme-screens-1.png" width="100%" alt="WhatsApp sticker search: searching birthday inside a chat, describing a crying cat, making a sound sticker, and sending three stickers in one tap">
</p>
<p align="center">
  <img src="store-listing/out/readme-screens-2.png" width="100%" alt="Every sticker of a friend, turning a selection into a WhatsApp pack, animated stickers that arrive moving, and privacy settings: your stickers stay on the phone and ads are optional">
</p>

## Features

### Three ways to search

| Search by | Type something like | What happens |
| --- | --- | --- |
| **Text** | `good night`, `happy birthday`, `kya baat` | Every sticker's lettering has been read, in English and Hindi. Hindi also matches the Latin spelling people type in chat. Digits that are really letters (`101` for `LOL`) are handled too. |
| **Picture** | `crying cat`, `gato llorando`, `ro rahi billi` | MobileCLIP has worked out what each sticker shows, so drawings and reaction pictures with no text are found too. It knows English; a word list inside the app covers everyday words in the other languages. |
| **Face** | tap a face, or a name you gave it | Stickers of people are grouped by who is in them, with on-device face recognition. |

Word matches always come first; picture matches follow. Your tags, the description a sticker's maker typed in WhatsApp, and sticker pack names are searchable as well.

### Search from inside the chat

- **Select a word** you typed in WhatsApp and choose **Find sticker** from the text menu. Matching stickers slide up over the chat, and the word is replaced by the sticker you pick.
- **Keep your own keyboard.** Works with Gboard, Samsung Keyboard, SwiftKey or whatever you use.
- **One tap sends, as many as you like.** With two optional switches on, the sticker goes straight into the chat and your stickers stay open for the next one. A small round button above your keyboard opens them. Without the switches the sticker is copied for you to paste.
- **From the app too.** Select up to ten stickers, tap **Send**, open a chat and send them there with one tap.
- **Your own WhatsApp packs.** Turn a selection or a person into a pack in WhatsApp's own tray.
- **Quick Settings button** and icon shortcuts, no permission needed.

### Sound stickers

WhatsApp now has sound stickers: stickers that play a short sound when tapped. Sticker Search works with them both ways.

- **Finds the ones you have.** WhatsApp marks a sound sticker inside its file; those get a 🔊 on their tile and their own **Sound** group (type `sound` or `audio`). They are sent untouched, so WhatsApp can add their sound back.
- **Makes new ones** in the **Sounds** tab:
  1. **Picture**: a photo, framed by dragging and pinching into a circle, rounded square or whole picture with a white outline; or any sticker you already have, animated ones too.
  2. **Sound**: record your voice, pick a song or audio file, take the sound from a video, type words for your phone to say (offline; tap each voice to hear it first), or use a ready sound. Add an effect: squeaky, deep, fast, echo, robot, backwards. Drag the highlighted part of the wave to choose what plays: up to 10 s, or 5 s for an animated sticker, matching WhatsApp. Long songs get a zoomed view with an overview strip.
  3. **Keep it**: your sound stickers stay in the app, ready to play (three times over, as WhatsApp does), share as a video that plays with sound anywhere, or put into WhatsApp.
- **Into WhatsApp with their sound** . **Add to WhatsApp** puts everything you made into WhatsApp's own sticker tray as a pack called **My sounds**, each with its sound. After you make more, **Update in WhatsApp** takes them along. Needs WhatsApp from December 2026 or newer; for an older one the app saves the picture and the sound and lists the taps in WhatsApp's own maker.
- **Comes with some.** **Desi memes**, **Office memes**, **Yaari memes**, **Everyday sounds**, **New Year sounds**, and **Funny animals** in 15 languages: 207 ready-made sound stickers to hear and add with one tap. The app shows the ones in the languages you use.
- **Edit one later**: another voice, other words, another picture or sound, without starting again.

How WhatsApp stores and sends sound stickers, and how an app hands one over, is written up in **[docs/SOUND-STICKERS.md](docs/SOUND-STICKERS.md)**, from WhatsApp's own code and the public reports. For a step-by-step version, see the guide **[How to make WhatsApp sound stickers](https://stickersearch.krisgarg.in/sound-stickers/)**.

### Free stickers and an online sticker maker

The website has [free WhatsApp stickers](https://stickersearch.krisgarg.in/stickers/) to send without any app: [Ramadan](https://stickersearch.krisgarg.in/stickers/ramadan/), [Eid Mubarak](https://stickersearch.krisgarg.in/stickers/eid-mubarak/), [love and Valentine's](https://stickersearch.krisgarg.in/stickers/love/), [funny ones with sound](https://stickersearch.krisgarg.in/stickers/funny/), good morning, birthday and Hindi. There are guides to [finding any sticker you were sent](https://stickersearch.krisgarg.in/search-whatsapp-stickers/) in 11 languages, and a [sticker maker](https://stickersearch.krisgarg.in/whatsapp-sticker-maker/) that turns a photo into a sticker in the browser without uploading it. The art is drawn in [store-listing/src/stickers.js](store-listing/src/stickers.js).

### Animated stickers that still move

WhatsApp only plays a sticker another app hands it if the file is exactly 512 × 512 and under 500 KB, with every frame up for at least 8 ms and the whole loop no longer than 10 s. Many stickers break those rules, especially ones made in WhatsApp's own sticker maker, and then arrive frozen on the first frame or are refused.

Sticker Search fits each sticker before it goes out, by the gentlest means that works, and never changes your original files. On the library it was built against (560 stickers), 407 needed nothing and 153 were fitted, none failing. More in [Why WhatsApp animated stickers arrive frozen](https://stickersearch.krisgarg.in/fix-frozen-animated-stickers/).

### A sticker library that sorts itself

- Automatic groups: People, Kids, Characters, Animals, Food, Emoji, Words, Things, Animated and Sound.
- Your own tags, on one sticker or on many at once.
- WhatsApp's own sticker packs next to the stickers from your chats, plus any other folder you add.
- Copies of the same sticker shown once.
- A **Saved** group for the stickers WhatsApp keeps in its own collection, favourites included, kept even after the chat they came from is deleted.

### Private and offline

- **Your stickers never leave the phone.** Nor do your searches, tags, recordings or the names you give people.
- **Ads are optional.** There is one now and then in the sticker list, about two screens apart, under a sticker you open and in the Sounds tab. Settings › Ads turns them off. They come from Google AdMob, which gets your advertising ID and IP address. With them off, Google's ad library is never started, so the app makes no connection at all. A video ad only plays after you say yes to that one. There are never ads in the keyboard, the search sheet or a chat. (Up to 0.9 the app asked first; whoever said no then still has none.)
- Your stickers, the text and faces found in them, your tags, sounds and searches stay on the phone.
- No account, no sign-in, no analytics.
- To say when there is a new version, the app asks the Play Store app on your phone, which does the looking. A notification about it is off until you turn it on.
- The app only reads the sticker folders you choose, and never changes or deletes what is in them.
- The microphone is used only while you record a sound, and asked for only then.

## Install

Needs Android 10 or newer. Works with WhatsApp and WhatsApp Business.

**[Install Sticker Search from Google Play](https://play.google.com/store/apps/details?id=app.stickerfind)**. It updates by itself.

Without the Play Store, download the [latest release](https://github.com/krisgarg25/whatsapp-sticker-search/releases/latest) and pick the APK for your phone:

| File | For |
| --- | --- |
| `StickerSearch-0.10-arm64.apk` | almost every phone from the last few years |
| `StickerSearch-0.10-arm32.apk` | older 32-bit phones |

Open the APK on the phone to install it; Android asks you to allow installs from the app you opened it with. Each APK is about 120 MB because the AI models are inside it, which is what lets everything run offline.

Google Play signs the app with its own key, so the two can't be installed over each other: pick one and stay with it. Or [build it from source](#build-from-source).

## Quick start

1. Open **Sticker Search** and tap **Choose sticker folder**. The picker opens on WhatsApp's sticker folder; tap **Use this folder**, then **Allow**.
2. Your stickers are read in the background. You can search as they come in.
3. In a WhatsApp chat, type a word, select it and choose **Find sticker** (it may be under ⋮).
4. Open the **Sounds** tab to make your first sound sticker.

To send with one tap, turn on the two switches in the **Send with one tap** card. Both are optional. The [user guide](docs/USER-GUIDE.md) covers every screen, and [How to search WhatsApp stickers](https://stickersearch.krisgarg.in/search-whatsapp-stickers/) walks through search. What changed in each version is in the [changelog](CHANGELOG.md).

## How it works

```mermaid
flowchart LR
    folder["WhatsApp sticker folders"] --> indexer["Indexer"]
    indexer --> meta["Sticker metadata<br/>sound mark, description"]
    indexer --> ocr["Text<br/>ML Kit OCR, English and Hindi"]
    indexer --> clip["Picture<br/>MobileCLIP-S0 embedding"]
    indexer --> faces["Faces<br/>ML Kit detection + SFace"]
    meta --> db[("Index on the phone<br/>SQLite")]
    ocr --> db
    clip --> db
    faces --> db
    query["What you type"] --> search["Word match, then picture similarity"]
    db --> search
    search --> sheet["Sticker sheet over the chat"]
    sheet --> fit["Fit to WhatsApp's rules<br/>512 × 512, under 500 KB"]
    fit --> chat["WhatsApp chat"]
```

| Part | What does it |
| --- | --- |
| Text on stickers | ML Kit text recognition, Latin and Devanagari; extra passes only when the first isn't confident |
| What a sticker shows | MobileCLIP-S0 (`assets/models/clip_*.onnx`) via ONNX Runtime |
| Who is in it | ML Kit face detection, then OpenCV's SFace (`assets/models/sface.onnx`) |
| Sound stickers | `StickerMeta` reads WhatsApp's `sound-sha256` mark; `sound/` decodes, trims, records and encodes sounds with Android's own codecs, draws stickers from photos, and writes MP4s |
| Animated stickers | `WebpFrames` reads frames for late captions and GIF conversion (`GifEncoder`) |
| Fitting to WhatsApp's rules | `StickerFit` decides what a sticker needs; `WebpWriter` checks the rules, pads and re-times in place, and assembles re-encoded frames |
| Stickers into WhatsApp | handed over as `image/webp.wasticker`; see `Outbox` |
| Direct sending | `BubbleService` switches to the sticker keyboard; the keyboard sends what is waiting in `Handoff`, and stays for more until you type again |
| Going easy on the phone | indexing runs at background priority, rests between stickers, and pauses when the phone is warm or the battery is low |

[How it works](docs/HOW-IT-WORKS.md) goes through each part: reading text, ranking results, grouping faces, sound stickers, and what WhatsApp demands of a sticker.

## Tech stack

- **Kotlin 2.0**, Android Views and Material 3 components, coroutines. `minSdk` 29, `targetSdk` 36.
- **ML Kit** for text recognition (Latin and Devanagari) and face detection, bundled in the APK.
- **ONNX Runtime** running MobileCLIP-S0 for picture search and SFace for face identity.
- **MediaCodec / MediaExtractor / MediaMuxer** for decoding any audio or video, AAC encoding and H.264 MP4s.
- **SQLite** for the index, kept in the app's own storage.
- Its own animated WebP reader and writer, GIF encoder and WebP metadata (EXIF) reader, in plain Kotlin.
- 68 JVM unit tests covering search ranking, face grouping, the tokenizer, sending formats, the WebP and GIF code, sticker metadata and sound trimming.

## Build from source

You need JDK 17 and the Android SDK.

```bash
git clone https://github.com/krisgarg25/whatsapp-sticker-search.git
cd whatsapp-sticker-search
./gradlew assembleDebug testDebugUnitTest
```

On Windows, use `gradlew.bat` in place of `./gradlew`.

APKs land in `app/build/outputs/apk/debug/`, one per CPU type: `arm64-v8a` for current phones, `armeabi-v7a` for older 32-bit ones, and `x86_64` for the emulator. With USB debugging on and the phone plugged in:

```bash
adb install -r app/build/outputs/apk/debug/app-arm64-v8a-debug.apk
```

The clone is about 100 MB, because the models are in the repository. To sign a release build, copy `keystore.properties.example` to `keystore.properties` and fill it in.

### Project layout

```
app/src/main/java/app/stickerfind/
  index/     reads the sticker folders and builds the index
  ml/        CLIP, faces, tokenizer, WebP and GIF code
  data/      SQLite index, word search, picture search, groups, sticker metadata
  sound/     sound stickers: decoding, trimming, recording, AAC and MP4, drawing
  ui/        main screen, Sounds tab, sound sticker maker, sticker sheet, settings, guide
  ime/       the sticker keyboard used for sending
  bubble/    the optional helper (round button, one-tap sending)
app/src/main/assets/models/   the bundled models
docs/                         user guide, how it works, sound sticker research
site/                         the website (built by tools/build_site.py, published by GitHub Pages)
store-listing/                Play Store text and the graphics on this page
```

## FAQ

**How do I search my WhatsApp stickers?**
Install Sticker Search, choose your WhatsApp sticker folder once, then in any chat type a word, select it and choose **Find sticker**.

**How do I make a WhatsApp sticker with sound?**
Open the **Sounds** tab, pick a photo or one of your stickers, record or pick a sound, and save it. Then tap **Add to WhatsApp**, and it is in WhatsApp's sticker tray with its sound, in a pack called **My sounds**.

**Can it send a sound sticker straight into the chat with its sound?**
A sound sticker WhatsApp already has, yes: it is sent untouched and WhatsApp adds its sound. A new one goes into WhatsApp's sticker tray first, with one tap on **Add to WhatsApp**; you send it from there.

**Does it upload my stickers anywhere?**
No. Text recognition, picture search, face grouping and sound editing all run on the phone.

**Why is the app about 150 MB?**
The models that read text, understand pictures and recognise faces are inside it. That is what lets sticker search work offline.

**Why does it offer a keyboard and an accessibility service?**
Both are optional and only used for one-tap sending. Android lets only a keyboard put a picture into another app's message box, and lets only an accessibility service switch keyboards for you. You never type on the sticker keyboard, and the helper looks at which app and keyboard are on screen and nothing else. Without them, the sticker is copied for you to paste.

**Why does it ask for the microphone?**
Only to record a sound for a sound sticker, and only when you tap Record. Everything else works without it, and an audio file or a video's sound can be used instead.

**Which languages does it speak?**
English, Hindi, Hinglish, Bengali, Marathi, Tamil, Urdu, Arabic, Indonesian, Spanish, Portuguese, Turkish, French, German, Italian and Russian. It follows the phone; Settings › The app › Language changes it.

**Which languages can it read on a sticker?**
Those written in Latin letters (English, Spanish, Turkish, Indonesian and so on) and in Devanagari (Hindi, Marathi). It can't read Arabic, Urdu, Bengali, Tamil or Russian lettering yet; those stickers are found by what they show. Very stylised lettering can be missed.

**How accurate is picture search?**
It is a best guess, and more often wrong on drawn stickers than on photos. Word matches are always listed first.

**Is it on Google Play?**
Yes: [Sticker Search on Google Play](https://play.google.com/store/apps/details?id=app.stickerfind), free. The APKs on the [releases page](https://github.com/krisgarg25/whatsapp-sticker-search/releases/latest) are the same version.

**Is there an iPhone version?**
No. Sticker Search is Android only.

## Known limits

- WhatsApp's rules for stickers were read out of WhatsApp 2.26.39 and confirmed by sending on one phone (Galaxy S25, Android 16). A later WhatsApp may change them.
- Sound stickers were worked out from WhatsApp 2.26.46 and tested on the emulator; sending one with its sound and the hand-off to WhatsApp's maker have yet to be tried on a phone.
- A sticker over 500 KB loses some quality, and a very long one some frames, when it is fitted.
- Hindi recognition on stylised lettering is hit and miss, and Arabic, Urdu, Bengali, Tamil and Russian lettering isn't read at all.
- Picture search in languages other than English goes through a list of about 220 everyday meanings. For anything rarer, describe it in English.
- Picture search and grouping were tuned on a small set of photos; expect some wrong guesses on drawn stickers.

The [user guide](docs/USER-GUIDE.md#known-limits) has the full list.

## Support the project

Sticker Search is free and made by one person, so stars are how it gets found.

**If you like it, please [⭐ star this repo](https://github.com/krisgarg25/whatsapp-sticker-search) on GitHub.** It takes one tap and really helps. Telling a friend who has too many WhatsApp stickers helps too.

[![Star history](https://api.star-history.com/svg?repos=krisgarg25/whatsapp-sticker-search&type=Date)](https://star-history.com/#krisgarg25/whatsapp-sticker-search&Date)

## Contributing

Bug reports, ideas and pull requests are welcome. [CONTRIBUTING.md](CONTRIBUTING.md) has the build steps and the few rules this project keeps to, the main one being that nothing leaves the phone.

## Licence and credits

The code in this repository is released under the [MIT licence](LICENSE).

The bundled models keep their own licences: MobileCLIP-S0 is from Apple and SFace is from the OpenCV Model Zoo. [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) lists every bundled component, where it came from and its licence. Read it before you redistribute the app.

Sticker Search is an independent app. It is not affiliated with, sponsored by or endorsed by WhatsApp or Meta. WhatsApp is a trademark of its owner.
