# Contributing to Sticker Search

Bug reports, ideas and pull requests are welcome.

## Reporting a bug

Open an issue with the bug report form. The most useful things to include are:

- your phone, Android version and WhatsApp version;
- whether the sticker is still or animated;
- for a sticker that arrived looking wrong, the text from **Settings → If a sticker arrived looking wrong** (tap it to copy).

Please don't attach stickers that show other people without their say-so.

## Building

You need JDK 17 and the Android SDK.

```bash
./gradlew assembleDebug testDebugUnitTest
```

On Windows, use `gradlew.bat`. APKs land in `app/build/outputs/apk/debug/`, one per CPU type. The `x86_64` one is for the emulator; run the emulator with host GPU graphics (`-gpu host`), since software rendering has crashed it.

The unit tests run on the JVM and take a few seconds. Add one when you change search ranking, the tokenizer, or the WebP and GIF code.

## What this project keeps to

These are the reasons the app is the way it is. A pull request that goes against one of them is unlikely to be merged.

1. **Nothing of the user's leaves the phone.** The internet permission is there for the ads alone, and `ads/Ads.kt` is the only place that may cause a connection, and not once the user has switched ads off. (`update/Updates.kt` asks the Play Store app about new versions; that app makes the connection, not this one.) No analytics, no crash reporting, no model downloads at runtime. No ads in the keyboard, the sheet or over another app, and none that cover the screen.
2. **Everything can be set up from the phone.** No adb commands, root, Shizuku or other computer-side steps. The app is meant for the Play Store.
3. **Ask for as little as possible.** Ways in that need no special permission, such as the text-selection menu, come first. The keyboard and the accessibility helper are optional extras and stay optional.
4. **The user keeps their own keyboard.** Nothing should require typing on the Sticker Search keyboard.
5. **Original stickers are never changed.** The app reads the folders it is given and writes only to its own storage.

## Texts and translations

Every text the user sees is in `app/src/main/res/values/strings*.xml`, in English, and in 15 translations next to it. `python tools/l10n.py list --missing hi` prints what a language still lacks, `put` writes a translation, and `python tools/l10n.py check` has to pass: nothing missing, every `%1$s` in place. Words for search are in `app/src/main/assets/words/lexicon.txt`. Corrections from people who speak a language are very welcome.

## Code style

- Kotlin's official style (`kotlin.code.style=official`).
- Match the code around your change: its naming, its comment density, its way of doing things.
- Comments say why, in plain words. Measured thresholds carry the measurement that justifies them; see `data/Semantic.kt` for the pattern.
- Text the user reads lives in `res/values/strings.xml` and is written the way you would say it to someone, not the way the code names it.

[How it works](docs/HOW-IT-WORKS.md) explains each part of the code and where it lives.

## Pull requests

- Keep each pull request to one change.
- Say what you tested, and on which phone or emulator. Sending behaviour differs between phones and WhatsApp versions, so "tested on a Pixel 8, Android 15, WhatsApp 2.26.39" is worth a lot.
- By contributing, you agree that your contribution is released under the same licence as the rest of the project.
