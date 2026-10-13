<div align="center">

<img src="store-listing/out/feature-graphic-1024x500.png" alt="Sticker Search: find the right WhatsApp sticker in seconds" width="860">

# Sticker Search

**Search your WhatsApp stickers by the words on them, by what they show, or by who is in them, and send the right one without leaving the chat.**

An offline sticker finder for Android. Everything runs on the phone, and the app has no internet permission.

[![Build](https://github.com/krisgarg25/whatsapp-sticker-search/actions/workflows/build.yml/badge.svg)](https://github.com/krisgarg25/whatsapp-sticker-search/actions/workflows/build.yml)
[![Release](https://img.shields.io/github/v/release/krisgarg25/whatsapp-sticker-search?color=1F7A6D)](https://github.com/krisgarg25/whatsapp-sticker-search/releases/latest)
![Android 10+](https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white)
![Kotlin 2.0](https://img.shields.io/badge/Kotlin-2.0-7F52FF?logo=kotlin&logoColor=white)
![Internet permission: none](https://img.shields.io/badge/internet%20permission-none-1F7A6D)
[![Licence: MIT](https://img.shields.io/badge/licence-MIT-blue)](LICENSE)

[Screenshots](#screenshots) · [Features](#features) · [Install](#install) · [How it works](#how-it-works) · [Build](#build-from-source) · [FAQ](#faq)

</div>

## Why

After a few hundred stickers, finding the one you want means scrolling. Sticker Search reads every sticker you have sent or received in WhatsApp, so you can type what you remember about it instead: the words on it, what the picture shows, or whose face it is.

## Screenshots

<p align="center">
  <img src="store-listing/out/phone-01-search-in-chat-1080x1920.png" width="24%" alt="Searching WhatsApp stickers for the word birthday from inside a chat">
  <img src="store-listing/out/phone-02-words-on-it-1080x1920.png" width="24%" alt="Sticker search by the text written on a sticker, in English and Hindi">
  <img src="store-listing/out/phone-03-describe-it-1080x1920.png" width="24%" alt="Semantic sticker search: typing crying cat finds stickers that show one">
  <img src="store-listing/out/phone-04-tap-a-face-1080x1920.png" width="24%" alt="Stickers grouped by the person in them, using on-device face recognition">
</p>
<p align="center">
  <img src="store-listing/out/phone-05-your-own-keyboard-1080x1920.png" width="24%" alt="Opening the sticker sheet from the text-selection menu while keeping your own keyboard">
  <img src="store-listing/out/phone-06-animated-1080x1920.png" width="24%" alt="Animated WhatsApp stickers fitted to 512 by 512 and 500 KB so they arrive moving">
  <img src="store-listing/out/phone-07-sorted-1080x1920.png" width="24%" alt="Stickers sorted automatically into groups such as Animals, Food and Emoji">
  <img src="store-listing/out/phone-08-private-1080x1920.png" width="24%" alt="Privacy settings: everything stays on the phone and the app has no internet access">
</p>

## Features

### Three ways to search

| Search by | Type something like | What happens |
| --- | --- | --- |
| **Text** | `good night`, `happy birthday`, `kya baat` | The app has read the words on every sticker, in English and Hindi. Hindi is matched the way people type it in chat, in Latin letters. |
| **Picture** | `crying cat`, `chai`, `thumbs up` | A CLIP model has worked out what each sticker shows, so nothing needs tagging. |
| **Face** | tap a face, or a name you gave it | Stickers of people are grouped by who is in them. Name a friend once and find every sticker they are in. |

### Search from inside the chat

- **Select a word** you typed in WhatsApp and choose **Find sticker** from the text menu. Matching stickers open in a sheet over the chat, and the word is removed when you pick one.
- **Keep your own keyboard.** The sheet works with whichever keyboard you already type on.
- **One tap sends.** With two optional switches on, the sticker you pick goes straight into the chat, and a small round button above your keyboard opens your stickers. Without them the sticker is copied for you to paste.

### A sticker library that sorts itself

- Automatic groups: People, Kids, Characters, Animals, Food, Emoji, Words, Things and Animated.
- Your own tags, on one sticker or on many at once.
- WhatsApp's own sticker packs next to the stickers from your chats.
- A **Saved** group for the stickers WhatsApp has in its own collection, favourites included. Those are kept even after the chat they came from is deleted.

### Animated stickers that still move

WhatsApp only plays a sticker another app hands it if the file is exactly 512 × 512 and under 500 KB, with every frame up for at least 8 ms and the whole loop no longer than 10 s. Many stickers break those rules, and then arrive frozen on the first frame or are refused.

Sticker Search fits each sticker before it goes out, by the gentlest means that works, and never changes your original files. On the library it was built against (560 stickers), 407 needed nothing and 153 were fitted, none failing.

### Private and offline

- **No internet permission.** The manifest removes it, so the app has no way to send anything anywhere.
- Your stickers, the text and faces found in them, your tags and your searches stay on the phone.
- No account, no sign-in, no ads.
- The app only reads the sticker folders you choose. It never changes or deletes what is in them.

## Install

Needs Android 10 or newer. Built for WhatsApp and WhatsApp Business.

**[Download the latest release](https://github.com/krisgarg25/whatsapp-sticker-search/releases/latest)** and pick the APK for your phone:

| File | For |
| --- | --- |
| `StickerSearch-0.2-arm64.apk` | current phones |
| `StickerSearch-0.2-arm32.apk` | older 32-bit phones |

Open the APK on the phone to install it; Android will ask you to allow installs from the app you opened it with. Each APK is about 150 MB because the models are inside it.

Or [build it from source](#build-from-source).

## Quick start

1. Open **Sticker Search** and tap **Choose sticker folder**. The folder picker opens on WhatsApp's sticker folder; tap **Use this folder**, then **Allow**.
2. The app reads your stickers in the background. You can search as they come in.
3. In a WhatsApp chat, type a word, select it and choose **Find sticker** (it may be under ⋮).

To send with one tap, turn on the two switches in the **Send with one tap** card on the main screen. Both are optional.

The [user guide](docs/USER-GUIDE.md) covers every screen: setting up, sending, WhatsApp's own packs, the Saved group, settings and organising.

## How it works

```mermaid
flowchart LR
    folder["WhatsApp sticker folders"] --> indexer["Indexer"]
    indexer --> ocr["Text<br/>ML Kit OCR, English and Hindi"]
    indexer --> clip["Picture<br/>MobileCLIP-S0 embedding"]
    indexer --> faces["Faces<br/>ML Kit detection + SFace"]
    ocr --> db[("Index on the phone<br/>SQLite")]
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
| Animated stickers | `WebpFrames` reads frames for late captions and for GIF conversion (`GifEncoder`) |
| Stickers into WhatsApp | handed over under the type `image/webp.wasticker`; see `Outbox` |
| Fitting to WhatsApp's rules | `StickerFit` decides what a sticker needs; `WebpWriter` checks the rules, pads and re-times in place, and assembles re-encoded frames into an animation |
| Direct sending | `BubbleService` switches to the sticker keyboard for an instant; the keyboard sends what is waiting in `Handoff`, and switches back |
| Going easy on the phone | indexing runs at background priority, rests between stickers, and pauses when the phone is warm or the battery is low |

[How it works](docs/HOW-IT-WORKS.md) goes through each part: how text is read, how search results are ranked, how faces are grouped, and what WhatsApp demands of a sticker.

## Tech stack

- **Kotlin 2.0**, Android Views and Material Components, coroutines. `minSdk` 29, `targetSdk` 36.
- **ML Kit** for text recognition (Latin and Devanagari) and face detection, bundled in the APK.
- **ONNX Runtime** running MobileCLIP-S0 for picture search and SFace for face identity.
- **SQLite** for the index, kept in the app's own storage on the phone.
- Its own animated WebP reader and writer and GIF encoder, in plain Kotlin.
- 43 JVM unit tests covering search ranking, face grouping, the tokenizer, sending formats, and the WebP and GIF code.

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
  data/      SQLite index, word search, picture search, groups
  ui/        main screen, sticker sheet, settings, guide
  ime/       the sticker keyboard used for sending
  bubble/    the optional helper (round button, one-tap sending)
app/src/main/assets/models/   the bundled models
docs/                         user guide and how it works
store-listing/                Play Store text and the graphics on this page
```

## FAQ

**How do I search my stickers in WhatsApp?**
Install Sticker Search, choose your WhatsApp sticker folder once, then in any chat type a word, select it and choose **Find sticker**.

**Does it upload my stickers anywhere?**
No. The app has no internet permission, so it has no way to. Text recognition, picture search and face grouping all run on the phone.

**Why is the app about 150 MB?**
The models that read text, understand pictures and recognise faces are inside it. That is what lets sticker search work offline.

**Why does it offer a keyboard and an accessibility service?**
Both are optional and only used for one-tap sending. Android lets only a keyboard put a picture into another app's message box, and lets only an accessibility service switch keyboards for you. You never type on the sticker keyboard, and the helper looks at which app and keyboard are on screen and nothing else. Without them, the sticker is copied for you to paste.

**Which languages can it read?**
English and Hindi. Very stylised lettering can be missed.

**How accurate is picture search?**
It is a best guess, and it is more often wrong on drawn stickers than on photos. Word matches are always listed first.

**Is it on Google Play?**
Not yet.

**Is there an iPhone version?**
No. Sticker Search is Android only.

## Known limits

- WhatsApp's rules for stickers were read out of WhatsApp 2.26.39 and confirmed by sending on one phone (Galaxy S25, Android 16). A later WhatsApp may change them.
- A sticker over 500 KB loses some quality, and a very long one some frames, when it is fitted.
- Hindi recognition on stylised lettering is hit and miss.
- Picture search and grouping were tuned on a small set of photos; expect some wrong guesses on drawn stickers.

The [user guide](docs/USER-GUIDE.md#known-limits) has the full list.

## Contributing

Bug reports and pull requests are welcome. [CONTRIBUTING.md](CONTRIBUTING.md) has the build steps and the few rules this project keeps to, the main one being that nothing leaves the phone.

## Licence and credits

The code in this repository is released under the [MIT licence](LICENSE).

The bundled models keep their own licences: MobileCLIP-S0 is from Apple and SFace is from the OpenCV Model Zoo. [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md) lists every bundled component, where it came from and its licence. Read it before you redistribute the app.

Sticker Search is an independent app. It is not affiliated with, sponsored by or endorsed by WhatsApp or Meta. WhatsApp is a trademark of its owner.
