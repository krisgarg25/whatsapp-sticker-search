# WhatsApp sound stickers

What WhatsApp's sound stickers are, what another app can and can't do with them, and what Sticker Search does about it. Written 1 December 2026, from the public reports listed at the end and from the code of WhatsApp 2.26.46.82 as installed on a Galaxy S25 (Android 16).

- [What they are](#what-they-are)
- [How WhatsApp stores and sends them](#how-whatsapp-stores-and-sends-them)
- [What another app can't do](#what-another-app-cant-do)
- [What Sticker Search does](#what-sticker-search-does)
- [Not yet confirmed on a phone](#not-yet-confirmed-on-a-phone)
- [Sources](#sources)

## What they are

A sound sticker is an ordinary sticker that also has a short sound. In the chat it shows a small speaker; the sound is off until it is tapped, and then it plays three times, matching the animation's three loops.

| | |
| --- | --- |
| First seen | Android beta 2.26.41.3 (October 2026); rolling out from beta 2.26.47.1 and iOS beta 26.46.10.70 (late November 2026), a few users at a time |
| Made in | WhatsApp's own sticker maker: "Create sticker", then "Add sound" |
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

## What another app can't do

There is no route for an app to give WhatsApp a sound for a sticker:

- **Keyboards** (`onCommitContent`): WhatsApp's message box accepts `image/gif`, `image/jpeg`, `image/jpg`, `image/png` and `image/webp.wasticker`. One file, no audio type.
- **Third-party sticker packs** (the "Add to WhatsApp" content provider): no column for a sound.
- **`com.whatsapp.intent.action.SEND_STICKER`**: one `image/webp`, and only from allow-listed apps.
- **Writing `sound-sha256` into a file**: only names a sound; WhatsApp looks for it in its own storage, so a made-up one does nothing.

What does work is WhatsApp's own maker, which takes a picture or video from the phone's gallery and a sound from any audio file ("File") or from the video itself ("Original sound").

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

- **Save to phone**: the picture goes to `Pictures/Sticker Search` as a PNG and the sound to `Download/Sticker Search` as an `.m4a`. A moving sticker goes to `Movies/Sticker Search` as an MP4 with the sound inside instead, since WhatsApp's maker takes moving pictures only as video. The sheet then lists the taps in WhatsApp using its own button names: "Create sticker", the picture, "Add sound", "File", "Use this sound" (or "Original sound" for the video). After that the sticker is in WhatsApp's collection, with its sound, and Sticker Search finds it under Sound like any other.
- **Share as a video**: an MP4 (H.264 and AAC, 512 × 512) that plays with its sound in any app.
- **Share the sound**, **Rename**, **Delete**.

Nothing is uploaded. The app still has no internet permission.

## Not yet confirmed on a phone

Everything above was run on the Android emulator, and the file formats were checked by reading the files back. These need a real phone and WhatsApp with sound stickers switched on:

- [ ] A sound sticker sent from Sticker Search arrives with its sound (expected when WhatsApp has it saved).
- [ ] WhatsApp's "Add sound" > "File" takes the `.m4a` from `Download/Sticker Search`.
- [ ] "Create sticker" with the saved MP4 keeps its "Original sound".
- [ ] Recording and playing back through a real microphone and speaker (the emulator has neither).
- [ ] The 10 s and 5 s limits, which come from a teardown rather than WhatsApp's code.

## Sources

- WABetaInfo, [WhatsApp is rolling out new sound sticker messages on Android](https://wabetainfo.com/whatsapp-is-rolling-out-new-sound-sticker-messages-on-android/), 25 November 2026
- WABetaInfo, [WhatsApp is rolling out sticker messages with audio on iOS](https://wabetainfo.com/whatsapp-is-rolling-out-sticker-messages-with-audio-on-ios/), 25 November 2026
- WABetaInfo, [WhatsApp launches sound sticker messages on Android and iOS](https://wabetainfo.com/whatsapp-launches-sound-sticker-messages-on-android-and-ios/), 29 November 2026
- Android Authority, [WhatsApp could make stickers more fun with an audio upgrade](https://www.androidauthority.com/whatsapp-sound-stickers-apk-teardown-3724247/), 16 October 2026 (teardown of 2.26.41.11)
- Android Headlines, [WhatsApp is testing stickers with sound](https://www.androidheadlines.com/2026/11/whatsapp-testing-sound-stickers-android-beta.html); 9to5Mac, [WhatsApp testing stickers with audio](https://9to5mac.com/2026/11/25/whatsapp-testing-stickers-with-audio-including-make-your-own-option/); Digital Trends, [WhatsApp stickers are learning a noisy new trick](https://www.digitaltrends.com/social-media/whatsapp-stickers-are-apparently-learning-a-noisy-new-trick-on-android/)
- whatsmeow, [`proto/waE2E/WAWebProtobufsE2E.proto`](https://github.com/tulir/whatsmeow/blob/main/proto/waE2E/WAWebProtobufsE2E.proto) (WhatsApp's message definitions)
- WhatsApp, [stickers](https://github.com/WhatsApp/stickers) (the third-party pack format, which has no sound)
- WhatsApp 2.26.46.82 for Android, read on the phone it was installed on
