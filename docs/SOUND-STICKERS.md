# WhatsApp sound stickers

What WhatsApp's sound stickers are, how another app can hand them over, and what Sticker Search does about it. Written 1 December 2026 from public reports and the code of WhatsApp 2.26.46.82; rewritten 24 December 2026, after WhatsApp opened sounds to other apps' sticker packs, from WhatsApp's own documentation and from trying it on a Galaxy S25 (Android 17, WhatsApp 2.26.49.97).

- [What they are](#what-they-are)
- [How WhatsApp stores and sends them](#how-whatsapp-stores-and-sends-them)
- [How another app hands one over](#how-another-app-hands-one-over)
- [What Sticker Search does](#what-sticker-search-does)
- [What was tried on a phone](#what-was-tried-on-a-phone)
- [Sources](#sources)

## What they are

A sound sticker is an ordinary sticker that also has a short sound. In the chat it shows a small speaker; the sound is off until it is tapped, and then it plays three times, matching the animation's three loops.

| | |
| --- | --- |
| First seen | Android beta 2.26.41.3 (October 2026); rolling out from beta 2.26.47.1 and iOS beta 26.46.10.70 (late November 2026), a few users at a time |
| Made in | WhatsApp's own sticker maker ("Create sticker", then "Add sound"), or another app's sticker pack since 10 December 2026 |
| Sound from | "Record", "File" (any audio file the phone can play), "Original sound" (a video's own sound), or "Search sounds and effects" (WhatsApp's library) |
| Length | up to 10 s on a still sticker, 5 s on one made from a video, according to Android Authority's teardown of 2.26.41.11. Not found in the code; WhatsApp clips the sound itself ("This sound is too long") |
| Where it can go | one-to-one and group chats. Not channels ("Stickers with sound can't be sent to channels") |

## How WhatsApp stores and sends them

Read out of the WhatsApp 2.26.46.82 APK (`dexdump`, `aapt2`) and from the sticker folder on the phone.

**The sticker file says it has a sound.** The WebP in `Media/WhatsApp Stickers` is a normal 512 × 512 sticker. Its EXIF block, the same big-endian TIFF block under tag `0x5741` that carries the pack name, holds one more key:

```json
{"sound-sha256":"AD9T6KQz\/p4vC6qNAHsMlSV8AStuE1L3\/4e4vlzqv74="}
```

That is the SHA-256 of the sound clip, in base 64. WhatsApp reads it in `StickerMetadata.createFromWebpMetadata` and writes it back out in `StickerMetadata.convertToBytes`.

**The sound is not in the file.** It is a separate clip, Opus in Ogg (`audio/ogg; codecs=opus`), resampled to 48 kHz by WhatsApp's `StickerSoundClipper`. It lives in WhatsApp's private storage, which no other app can read:

| Where | What |
| --- | --- |
| `files/StickerAudio` | sounds of stickers received in chats |
| `files/SavedStickerAudio` | sounds of stickers in WhatsApp's own collection (favourites, recent, made by you); `StickerAudioRetention` keeps them |
| table `sticker_audio` | `plaintext_hash` (the sticker file's own fingerprint), `file_sha256`, `file_path`, `mimetype`, `duration_seconds`, `file_length`, `waveform` |
| table `sticker_audio_media` | the sound attached to each sticker message |

On the wire, the sticker message carries the sound as a second piece of media: `StickerMessage` has `oneof audio { AudioMessage audioMessage = 26 }` in WhatsApp's own message definitions (as kept by the open-source whatsmeow project, updated 16 November 2026). Both are end-to-end encrypted.

**Sending looks the sound up by the sticker's fingerprint.** Every way a sticker leaves WhatsApp (its own tray, a share, or a keyboard committing one) goes through the same send code (`UserActionsStickerMessaging`). Its "sound plan" takes the sticker file's fingerprint, looks for a row in `sticker_audio`, and if the file says `sound-sha256` and a sound is there, uploads it with the sticker. If not, the sticker goes without sound. WhatsApp's own failure text is "Couldn't send this sticker with its sound".

So the same file, byte for byte, handed to WhatsApp by another app can go out with its sound, as long as WhatsApp still has that sound stored. Changing a single byte (re-encoding, padding, re-timing) changes the fingerprint and loses it.

## How another app hands one over

**Through a sticker pack.** On 10 December 2026 WhatsApp added sounds to its [third-party sticker packs](https://github.com/WhatsApp/stickers), the "Add to WhatsApp" kind. An app describes a pack in a content provider, the person taps **Add** in WhatsApp once, and the stickers sit in WhatsApp's own tray with their sounds.

| | |
| --- | --- |
| Needs | WhatsApp for Android 2.26.48.10 or newer (iPhone 2.26.48.23); WhatsApp Business 2.26.49.71 |
| Where the sound goes | one more column in the stickers cursor, `sticker_sound_file_name`; the file is served from `stickers_asset/<pack>/<file>` like the pictures |
| Format | Opus in Ogg (`.opus`, recommended) with no gaps in its timestamps, or AAC in `.m4a` without an edit list. Mono is recommended |
| Limits | 10 s and 256 KB for each sound |
| Pack rules | 3 to 30 stickers, all still or all animated, 512 × 512, 100 KB still or 500 KB animated, a 96 × 96 tray icon |

One sound that breaks a rule and WhatsApp refuses the whole pack.

**Learned by trying, and not in the documentation:**

- *The last page of the Ogg file must not step backwards.* An encoder flushes some silence at the end. If those packets are kept while the last page's position is set to the real end of the sound, the position runs back, and WhatsApp says "sticker sound rejected". The surplus packets have to go. `sound/OggOpus.kt` does this; the file WhatsApp refused is kept as a test.
- *WhatsApp doesn't look for changes by itself.* Raising `image_data_version` did nothing on 2.26.49.97, not after reopening the chat and not after restarting WhatsApp. Handing the same pack over again (the same `ENABLE_STICKER_PACK` intent) shows an **Update** button, which replaces it.
- *Every sticker sent from a pack names the app it came from.* WhatsApp writes the pack's Play Store link into the sticker (`android-app-store-link`).

- *An animation of one frame is neither still nor moving.* WhatsApp wants every sticker of a moving pack to have at least two frames, and none of a still pack to be an animation. WhatsApp's own maker, among others, saves stills as an animation of one frame: 422 of 1,152 stickers on the test phone. `WebpFrames.moves` tells them apart and `StickerArt.settled` makes them plain stills first. Up to 0.9 they were left out of "My sounds", and the unchanged pack then counted as up to date.
- *It can say no to packs that keep every rule.* WhatsApp Business up to 2.26.49.70 answers `handleStickerPackPreviewResult/failed` to any pack with a sound, WhatsApp's own samples included ([#1185](https://github.com/WhatsApp/stickers/issues/1185), fixed in 2.26.49.71). The same answer has been reported from ordinary WhatsApp 2.26.49.97 ([#1189](https://github.com/WhatsApp/stickers/issues/1189), unanswered on 2 January 2027). Without the sound column the same pack goes in. Since 0.10 the app offers that, and keeps what WhatsApp asked for and answered.
- *An `.m4a` with an edit list is refused in packs*, and Android's `MediaMuxer` may write one. Packs here use Opus; since 0.10 the `.m4a` saved for WhatsApp's own maker has it taken out as well (`sound/Mp4.kt`).

**What still can't carry a sound:**

- **Keyboards** (`onCommitContent`): WhatsApp's message box accepts `image/gif`, `image/jpeg`, `image/jpg`, `image/png` and `image/webp.wasticker`. One file, no audio type.
- **`com.whatsapp.intent.action.SEND_STICKER`**: one `image/webp`, and only from allow-listed apps.
- **Writing `sound-sha256` into a file**: only names a sound; WhatsApp looks for it in its own storage, so a made-up one does nothing.
- **Reading the sound of a sticker you were sent**: it stays in WhatsApp's private storage.

## What Sticker Search does

### Finds the ones you have

- Every sticker's EXIF block is read once (`data/StickerMeta.kt`, called from `index/Indexer.kt` before the slow text and picture work). A sticker with `sound-sha256` is a sound sticker.
- Sound stickers get a speaker in the corner of their tile in the app, the sheet and the keyboard, and a **Sound** group. Typing `sound`, `audio` or `voice` opens it.
- The description WhatsApp's maker lets people type ("accessibility-text") and real pack names are searchable too.

### Sends them so the sound can come along

- A sound sticker always goes as the original file (`Outbox.fitted`), never fitted, re-timed or turned into a GIF, so its fingerprint stays the one WhatsApp knows. WhatsApp made these files itself, so they already keep to its rules.
- The sticker's details say whether WhatsApp has it saved (from the Saved stickers folder), which is when its sound is kept.

### Makes new ones

The **Sounds** tab and the maker (`ui/SoundMakerActivity.kt`, `sound/`):

1. **Picture**: a photo from the system photo picker (no permission), framed by dragging and pinching into a rounded square, a circle or the whole photo, with a white outline; or any sticker from the library, moving ones included.
2. **Sound**: recorded (the microphone permission is asked for only then), an audio file, or the sound of a video. It is decoded with Android's own codecs, shown as a wave, and trimmed by dragging a window: up to 10 s for a still sticker and 5 s for a moving one, matching WhatsApp. It starts where the sound becomes audible, can be turned up, and fades in and out over 12 ms so it never clicks.
3. **Saved** in the app's own storage: the sticker as a 512 × 512 WebP within WhatsApp's rules (at most 100 KB still), labelled with its name; the sound as AAC in an `.m4a`.

Then, from the sticker's sheet:

- **Add to WhatsApp**: hands over the **My sounds** pack, which holds everything made here (`pack/`). WhatsApp asks once and the pack is in its tray. After making more, the same button says **Update in WhatsApp**. Since a pack must be all still or all animated, still stickers go in as two identical frames, so both kinds fit in one pack. Until there are three stickers, ready-made ones fill the pack up. A sticker whose files can't be used is left out rather than spoiling the pack.
- **Use WhatsApp's own sticker maker**, for an older WhatsApp: the picture goes to `Pictures/Sticker Search` as a PNG and the sound to `Download/Sticker Search` as an `.m4a` (a moving sticker goes to `Movies/Sticker Search` as an MP4 with the sound inside), and the app lists the taps with WhatsApp's own button names.
- **Share as a video**: an MP4 (H.264 and AAC, 512 × 512) that plays with its sound in any app.
- **Share the sound**, **Rename**, **Delete**.

### Comes with some

Two packs are ready to add: **New Year sounds** (10 stickers, shown from 10 December to 15 January) and **Everyday sounds** (12). The art is the project's own, and every sound is computed by `tools/make_sounds.py`, so nothing is borrowed from anyone.

Nothing is uploaded.

## What was tried on a phone

On a Galaxy S25 with Android 17 and WhatsApp 2.26.49.97, 24 December 2026:

- [x] "New Year sounds" added; a sticker from it sent, delivered with its sound, and played from the chat.
- [x] A sticker made in the app from a picture and a sound file, added in "My sounds", and sent with its sound.
- [x] A sound longer than 10 s, cut to 10.0 s in the maker and accepted.
- [x] A moving sticker in "My sounds" beside still ones.
- [x] "My sounds" updated in WhatsApp after making more, with **Update**.
- [x] A sticker with a broken sound file is left out and the rest go in.

Still to try:

- [ ] WhatsApp Business, and a phone with both WhatsApps.
- [ ] What someone with an older WhatsApp sees when they are sent one.
- [ ] A sound sticker from the chat sent again through Sticker Search arrives with its sound (expected when WhatsApp has it saved).
- [ ] The older route: WhatsApp's "Add sound" > "File" with the saved `.m4a`, and "Original sound" with the saved MP4.
- [ ] Recording with a phone's own microphone.

## Sources

- WABetaInfo, [WhatsApp is rolling out new sound sticker messages on Android](https://wabetainfo.com/whatsapp-is-rolling-out-new-sound-sticker-messages-on-android/), 25 November 2026
- WABetaInfo, [WhatsApp is rolling out sticker messages with audio on iOS](https://wabetainfo.com/whatsapp-is-rolling-out-sticker-messages-with-audio-on-ios/), 25 November 2026
- WABetaInfo, [WhatsApp launches sound sticker messages on Android and iOS](https://wabetainfo.com/whatsapp-launches-sound-sticker-messages-on-android-and-ios/), 29 November 2026
- Android Authority, [WhatsApp could make stickers more fun with an audio upgrade](https://www.androidauthority.com/whatsapp-sound-stickers-apk-teardown-3724247/), 16 October 2026 (teardown of 2.26.41.11)
- Android Headlines, [WhatsApp is testing stickers with sound](https://www.androidheadlines.com/2026/11/whatsapp-testing-sound-stickers-android-beta.html); 9to5Mac, [WhatsApp testing stickers with audio](https://9to5mac.com/2026/11/25/whatsapp-testing-stickers-with-audio-including-make-your-own-option/); Digital Trends, [WhatsApp stickers are learning a noisy new trick](https://www.digitaltrends.com/social-media/whatsapp-stickers-are-apparently-learning-a-noisy-new-trick-on-android/)
- whatsmeow, [`proto/waE2E/WAWebProtobufsE2E.proto`](https://github.com/tulir/whatsmeow/blob/main/proto/waE2E/WAWebProtobufsE2E.proto) (WhatsApp's message definitions)
- WhatsApp, [stickers](https://github.com/WhatsApp/stickers) (the third-party pack format, with sounds since 10 December 2026)
- WhatsApp/stickers issues [1185](https://github.com/WhatsApp/stickers/issues/1185), [1187](https://github.com/WhatsApp/stickers/issues/1187) (the sound of a received sticker can't be read by other apps) and [1189](https://github.com/WhatsApp/stickers/issues/1189)
- WhatsApp 2.26.46.82 and 2.26.49.97 for Android, read and tried on the phone they were installed on
