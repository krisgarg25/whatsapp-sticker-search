# How Sticker Search works

A tour of the code for anyone who wants to change it, or wants to know what the app does with their stickers. Paths are relative to `app/src/main/java/app/stickerfind/`.

- [The short version](#the-short-version)
- [Building the index](#building-the-index)
- [Reading the text on a sticker](#reading-the-text-on-a-sticker)
- [Picture search](#picture-search)
- [Grouping by face](#grouping-by-face)
- [Ranking search results](#ranking-search-results)
- [Getting a sticker into the chat](#getting-a-sticker-into-the-chat)
- [Fitting stickers to WhatsApp's rules](#fitting-stickers-to-whatsapps-rules)
- [Which stickers WhatsApp has saved](#which-stickers-whatsapp-has-saved)
- [Sound stickers](#sound-stickers)
- [Where things live](#where-things-live)
- [Theme and logo](#theme-and-logo)

## The short version

```mermaid
flowchart TD
    subgraph phone["On the phone"]
        folders["Sticker folders you chose"] --> indexer["Indexer"]
        indexer --> ocr["ML Kit text recognition<br/>Latin, then Devanagari if needed"]
        indexer --> clip["MobileCLIP-S0<br/>512-number picture vector, and a group"]
        indexer --> faces["ML Kit face detection + SFace<br/>128-number identity vector"]
        ocr --> db[("SQLite index")]
        clip --> db
        faces --> db
        db --> search["Search: words first, then look-alikes"]
        search --> sheet["Sticker sheet"]
        sheet --> fit["StickerFit"]
        fit --> outbox["Outbox"]
    end
    outbox --> whatsapp["WhatsApp message box"]
```

The app reads the folders where WhatsApp keeps the stickers you have sent and received. For each sticker it reads the text, works out what the picture shows and finds the faces. The results go into a SQLite database in the app's own storage. Searching reads that database; sending hands a file to WhatsApp. No step involves a network, and the manifest takes out the sender that ML Kit's telemetry library would otherwise report through.

The one thing that does use the network is the ads (`ads/Ads.kt`), unless the user has switched them off in Settings, when Google's ad library isn't started at all. `AdSpot` says where the ad in the sticker list goes: after six full rows, and never put in while that spot is on screen, so stickers don't move under a finger. Debug builds use Google's sample ads.

## Building the index

`index/Indexer.kt`

- The folders are listed through the system folder picker's grant (`DocumentsContract`), up to three levels deep. Files are `webp`, `png`, `jpg`, `jpeg` or `gif`; anything over 4 MB is treated as a still image.
- Folders the user added are read the same way, the newest 3,000 pictures of each.
- Rows for files that have gone are dropped. Anything new is read once.
- Copies are recognised by a fingerprint of the picture chunks inside the file (`data/Copies.kt`), which stays the same whatever metadata WhatsApp writes around them. A copy takes over what was read off the first one. The library shows one sticker for all of them. Resized copies this app sends are remembered in `sent_as`, since WhatsApp saves those as new files too.
- File lengths and nesting inside a sticker are never trusted. If the app does go down while reading one, `index/Strikes.kt` remembers which, and gives up on it after three times.
- For an animated sticker, frames from the start, middle and end are sampled, because the caption often arrives late. A 12 × 12 thumbnail of each frame tells "same picture" from "different", so a caption that sits still is only read once.
- The middle frame, flattened onto white, stands for the whole sticker when judging what and who is in it.
- If the picture or face model can't run on a phone, the sticker's text is indexed regardless.

Indexing is built to stay out of the way:

- It runs at background thread priority, which keeps it on the phone's efficiency cores.
- After each sticker it rests an eighth as long as the sticker took on the charger, half as long on battery.
- It waits while the phone reports itself warm, and stops for now if it stays warm.
- Leaving the app hands the reading to a background job (`CarryOnWorker`), since Android freezes an app within seconds of leaving the screen. If heat, a low battery or the system stops it, it asks to be started again.
- The picture model runs on one thread that sleeps when idle, which costs a quarter less than two.
- Below 20% battery and not charging, it leaves the rest for next time.
- The picture model's roughly 45 MB is released once indexing finishes.

## Reading the text on a sticker

`index/Indexer.kt`, `readText`

Stickers are mostly transparent, and which backdrop makes the lettering legible depends on the sticker: white text needs dark, black text needs light, outlined text varies.

1. Read it on white with the Latin recogniser.
2. If that reading isn't confident, read it on dark too and keep whichever the recogniser is surer about. A reading's score counts confidently read characters, so longer and surer both win.
3. If the English reading is confident and clean, stop. Otherwise the Devanagari recogniser gets one look, on mid-grey, where light and dark lettering both stand out. Only real Hindi lines are kept from it.

Lines read with less than 0.35 confidence are thrown away. On test stickers, right readings scored 0.72 to 0.84 and wrong ones 0.33 to 0.63, so 0.7 counts as sure.

Two things make the text easier to find later:

- **Hindi is stored the way people type it.** `क्या कर रहा है` is also indexed as `kya kar raha hai`. ICU's transliteration is scholarly; the app bends it toward chat spelling. It's approximate.
- **Digits that are really letters.** OCR often reads chunky lettering as digits, so `LOL` comes back as `101`. Every word with digits in it is also indexed with its letter spelling (`data/Search.kt`, `digitsAsLetters`).

## Picture search

`ml/Clip.kt`, `ml/ClipTokenizer.kt`, `data/Semantic.kt`

MobileCLIP-S0 puts pictures and short phrases in the same 512-number space, so `batman` lands near pictures of Batman. That is what finds stickers with no words on them.

- **Pictures**: the sticker is scaled so its shorter side is 256, the middle 256 × 256 is taken, and the vision model turns it into a unit-length vector. That happens once, at indexing time.
- **Queries**: what you type is embedded as the average of `a photo of …` and `a sticker of …`. The last 64 queries are cached.
- **Matching**: similarity is a dot product. With this model on test photos, right answers scored 0.20 to 0.30 and unrelated pictures topped out around 0.16 to 0.19, so a sticker has to reach 0.195 to be shown. Results are also kept within 0.06 of the best match, and capped at 40.

**Other languages**: the text model only knows English. `assets/words/lexicon.txt` lists 219 everyday meanings in 16 languages, and `data/Lexicon.kt` turns what was typed into the English for the model (`gato llorando` is `crying cat`). It also gives the same meaning in the user's other languages, which are looked for among the words on the stickers: `billi` finds one that says बिल्ली. `ui/Finder.kt` decides which languages count: the app's, the phone's, and those of the keyboards that are switched on. A word it doesn't know goes to the model as typed.

Groups use the same model. Each group is described by a few phrases (Animals is `a photo of an animal`, `a cat`, `a dog`, `a bird`). A sticker joins the group whose phrases it is closest to, but only if that group gets at least 60% of the vote; otherwise it is left ungrouped rather than guessed at. A detected face overrides a vague group and makes it People.

The tokenizer is a small Kotlin implementation of CLIP's byte-pair encoding. Its tests compare it against the reference tokenizer.

## Grouping by face

`ml/Faces.kt`, `data/Semantic.kt` (`FaceCluster`)

1. ML Kit finds faces and their eye and mouth landmarks. Up to three faces per sticker are used, and faces under 40 pixels wide are skipped.
2. Each face is rotated, scaled and shifted so its eyes and mouth corners land where SFace expects them in its 112 × 112 input.
3. SFace turns the aligned face into a 128-number identity vector.
4. The vector is compared with the centre of every person found so far. On test portraits the same person scored 0.62 to 0.79 and different people at most 0.37, so 0.45 or more joins that person and moves their centre; anything less starts a new person.

The app shows a face once it has found that person in more than one sticker. Giving two faces the same name merges them.

## Ranking search results

`data/Search.kt`

Every word you type has to match the sticker somewhere. Each word is scored by the first of these it matches, from the top down, and the scores are added up:

| Where the word matched | Score |
| --- | --- |
| A tag, exactly | 120 |
| The start of a tag | 100 |
| Inside a tag | 80 |
| A word in the sticker's text, exactly | 70 |
| The start of a word in the text | 60 |
| Anywhere in the text | 40 |
| The start of a picture label | 20 |
| A near-miss spelling of a tag or text word | 25 |

Near-miss spellings are only tried for words of five letters or more: one typo is allowed, or two from eight letters up. Shorter words are one typo away from too many other words (`chai` and `hai`) to guess at.

Stickers you send often get a small boost, and ties go to the most recently used.

Picture matches are added after the word matches, without repeats, because a word match is exact and a picture match is a best guess (`Semantic.merge`).

Some words open a group instead of searching: `all`, a group's name (`animals`, or just `animal`), `gifs` for Animated, or a name you have given someone (`Chips.forWord`).

## Getting a sticker into the chat

There are five ways in, and Settings can switch each one off by itself:

| Way in | How | Needs |
| --- | --- | --- |
| **Find sticker** in the text-selection menu | `ACTION_PROCESS_TEXT`, handled by `ui/FindActivity.kt` | nothing |
| **Stickers** in Quick Settings | `StickerTile.kt` | the button added once |
| **Share** → Sticker Search | `ACTION_SEND` with `text/plain` | nothing |
| The round button above the keyboard | an overlay drawn by `bubble/BubbleService.kt` | the helper (an accessibility service) |
| The Sticker Search keyboard | `ime/StickerIme.kt` | the keyboard turned on |

The sticker sheet (`FindActivity`) has no task affinity, so it floats over the chat instead of bringing the whole app forward.

Sending is `Outbox.kt`:

- A WebP is offered under the type `image/webp.wasticker`. WhatsApp only treats a WebP handed to its message box as a sticker, not a photo, under that type.
- Animated stickers go the same way by default, so WhatsApp shows no GIF preview and doesn't ask how to send them. GIF (`ml/GifEncoder.kt`) and the plain image are fallbacks.
- If the chat app takes none of the forms, the sticker is copied for pasting.

Direct sending needs two Android features, and that is why there are two switches. Only a keyboard may put a picture into another app's message box, and only an accessibility service may switch keyboards on the user's behalf. So when you pick a sticker, `BubbleService` switches to the Sticker Search keyboard; the keyboard finds the sticker waiting in `Handoff.kt` and commits it. It then stays, showing the same stickers at the height of the user's own keyboard, until the user goes back to typing. The helper looks at which app and keyboard are on screen, and taps the message box if no keyboard comes up.

Learned the hard way:

- The sticker keyboard's window is as tall as the screen, see-through above the keys, like Gboard's. With a window only as tall as its keyboard, Android at times left it at the top of the screen after a switch.
- Keyboards aren't switched while the sheet is opening. For a moment Android reports a keyboard as tall as the screen, the chat shrinks to nothing and its message box loses the cursor.
- Anything asked of another app runs off the main thread, as the answer can take seconds.
- The stickers don't move while several are being sent. The most recent would jump to the front, and the next tap would land on another one.

Stickers chosen in the app's own screens (`ui/SendTo.kt`) wait in `Handoff` until a chat's message box opens. Sharing them to WhatsApp would be simpler, but it takes whatever another app shares as a photo: only a keyboard or a pack gives it a sticker.

## Fitting stickers to WhatsApp's rules

`StickerFit.kt`, `ml/WebpWriter.kt`, `ml/WebpFrames.kt`

WhatsApp plays a sticker handed to it by another app only if:

- the canvas is exactly 512 × 512,
- an animated file is at most 500 KB (a still one 100 KB),
- every frame is up for at least 8 ms,
- the whole loop is no longer than 10 s.

Anything else it refuses or shows as a still picture. Stickers from WhatsApp's own sticker maker often break this: 220 × 220 is common, and some are over 900 KB.

`WebpWriter.check` says what stands between a file and the rules. `StickerFit` then does the least it can:

1. **Nothing**, if the file already fits.
2. **Re-time or pad**, without touching the picture data. Frames under 8 ms are held at 8, a loop over 10 s is played faster rather than cut short, and a canvas close to full size is centred on a 512 × 512 one. This is instant and costs no quality.
3. **Draw every frame again** at 512 × 512, then walk down a ladder until the file is under the limit. Quality goes first, because a slightly softer sticker reads better than a jerky one; once it would get muddy, frames are dropped instead and the quality comes back up.

A sticker's EXIF block is carried over, since that is where its pack name and maker live. The fitted copy is cached, and the app prepares copies in the background, so only the first send of a sticker can take a moment. Originals are never changed. If fitting fails, the sticker is still sent as it was.

## Which stickers WhatsApp has saved

WhatsApp names a sticker in its own collection by the SHA-256 of the file. Its sticker backup folder holds locked files whose names are those fingerprints. The app reads only the names, fingerprints your stickers the same way, and marks the ones that match as **Saved**.

WhatsApp deletes a sticker's file along with the chat it was in, favourite or not. So every saved sticker gets a copy in the app's own storage while its file is still there. The copy takes over once the file has gone, and is dropped when WhatsApp no longer has the sticker saved.

## Sound stickers

`data/StickerMeta.kt`, `sound/`, `ui/SoundMakerActivity.kt`, `ui/SoundTab.kt`, `ui/SoundUseSheet.kt`

WhatsApp writes a small JSON object into every sticker's EXIF block. A sound sticker's has `"sound-sha256"`, the fingerprint of its sound clip; the clip itself stays in WhatsApp's private storage, and WhatsApp attaches it when it sends a sticker whose file it recognises. So:

- **Indexing** reads each file's EXIF once (`StickerDb.missingMeta`, quick, before the text and picture work). It stores the sound fingerprint, and the description WhatsApp's maker lets people type, which search treats like text on the sticker.
- **Sending** never fits a sound sticker (`Outbox.fitted`): any change to the file would change its fingerprint and lose the sound.
- **Making** one: `sound/AudioCodec` decodes any audio or video with `MediaExtractor` and `MediaCodec` into mono 16-bit samples (`Pcm`), `Trim` is the window that plays, `Recorder` reads the microphone into memory, and `Playback` plays clips three times, as WhatsApp does. The finished clip is AAC in an `.m4a`. `StickerArt` draws a framed photo into the 512 × 512 square and writes it as a WebP of at most 100 KB; `VideoMaker` writes an H.264 + AAC MP4 of the sticker with its sound, filling YUV frames through `Image` so it works with any encoder's layout. `SoundExport` saves into Pictures, Download and Movies through `MediaStore`, which needs no permission.
- **Finding** one: `data/SoundWords.kt` matches a search against a sound's name, the words typed for it, the user's own words and what the phone heard in it. `sound/Listener.kt` has Android's on-device speech recognition (Android 13+) listen to the file, in up to three of the user's languages; the sound stays on the phone. The ready-made ones are described once, in English, in `assets/packs/words.txt`; the word list the sticker search uses puts other languages into English.
- **Storing**: a `made` table and `files/made/<id>/sticker.webp` and `sound.m4a`, managed by `MadeRepo`.

- **Into WhatsApp**: `pack/Packs.kt` puts everything made here into one sticker pack, "My sounds", within WhatsApp's rules (`PackRules.kt`): each sound encoded again as Opus and written by `sound/OggOpus.kt`, still stickers as two identical frames so that they can share a pack with moving ones. WhatsApp reads packs through `PackProvider`, which only WhatsApp may open. `ui/AddToWhatsApp.kt` hands a pack over and remembers which version WhatsApp took, since WhatsApp never looks for a newer one itself. Before handing one over, `PackCheck` reads every file back through the provider and holds it against the rules; `PackLog` notes what WhatsApp asks for, and if it turns the pack down the user can copy both, or add the pack without its sounds. The ready-made packs are in `assets/packs/`, with sounds made by `tools/make_sounds.py`.

A pack is the only way in: WhatsApp's message box takes images only, and its send-sticker command is allow-listed. [Sound stickers](SOUND-STICKERS.md) has the details and the sources.

## Where things live

| Path | What it holds |
| --- | --- |
| `index/Indexer.kt` | Folder listing, OCR, calling the models, throttling |
| `ml/Clip.kt`, `ml/ClipTokenizer.kt` | Picture and query embeddings, groups |
| `ml/Faces.kt` | Face detection, alignment and identity vectors |
| `ml/WebpFrames.kt`, `ml/WebpWriter.kt`, `ml/GifEncoder.kt` | Reading and writing animated WebP, GIF conversion |
| `data/StickerDb.kt`, `data/Repo.kt` | The SQLite index: `stickers`, `saved`, `people`, `faces`, `made` |
| `data/Search.kt`, `data/Semantic.kt` | Word ranking, picture ranking, face clustering, group chips |
| `StickerFit.kt`, `Outbox.kt`, `Handoff.kt` | Fitting, staging and handing over a sticker |
| `data/StickerMeta.kt`, `data/Made.kt` | What WhatsApp writes into a sticker file; sound stickers made here |
| `sound/` | Decoding, trimming, recording, playing and encoding sounds; drawing stickers; MP4s; saving to the phone |
| `ui/` | Main screen, sticker sheet, settings and the guide |
| `ime/StickerIme.kt` | The sticker keyboard |
| `bubble/BubbleService.kt` | The helper: round button and one-tap sending |
| `app/src/main/assets/models/` | `clip_vision.onnx`, `clip_text.onnx`, `sface.onnx`, and the tokenizer's vocabulary |

Unit tests are in `app/src/test/`. They run on the JVM, with no phone or emulator:

```bash
./gradlew testDebugUnitTest
```

## Theme and logo

- Every colour is in `app/src/main/res/values/colors.xml`, with the dark versions in `values-night/colors.xml`. The theme, the sticker sheet and the keyboard all read from those two files.
- The logo appears in three places: `drawable/logo_mark.xml` (inside the app), `drawable/ic_launcher_foreground.xml` with `icon_background` (the launcher icon) and `drawable/ic_sticker.xml` (the round button). The SVG masters are in `logo-concepts/final/`.
