# Trying 0.10 on a phone

What to check on a real phone before 0.10 goes out, most important first.

**Done on a Galaxy S25 (Android 17, WhatsApp 2.26.49.97) on 2 January 2027:** all of section 1 but 1.7, where 1.2 went as far as WhatsApp's own question and the refusal (1.8 to 1.10) was brought about by damaging a sound on purpose; 2.1 to 2.4; 3.1 to 3.4; 4.1 and the first half of 4.2; section 5; the upgrade of 0.9's data; Tamil; and with the test app as the helper, the round button and one-tap sending of a still and a moving sticker.

Three bugs were found that way and are fixed: one-frame animations left out of packs (the reported one, see [Sound stickers](SOUND-STICKERS.md)), the round button invisible in Power saving mode, and the phone's speech recognition coming back empty.

**Still open:** 1.7 (the video route into WhatsApp's maker), 2.5 and 2.6 with a real microphone recording, 3.5, 4.3, and WhatsApp Business.

The `tryout` build installs beside the app from Google Play as "Sticker Search" with its own storage (`app.stickerfind.dev`), so nothing in the real one changes.

```powershell
adb install -r -t app\build\intermediates\apk\tryout\app-arm64-v8a-tryout.apk
```

## 1. Sounds into WhatsApp (the reported bug)

Write down first: the WhatsApp version (Settings › Help › App info), and whether it is WhatsApp or WhatsApp Business.

| | Do | Should happen |
| --- | --- | --- |
| 1.1 | Sounds tab › Everyday sounds › **Add to WhatsApp** | WhatsApp asks to add 12 stickers, each with a speaker. Add, send one to yourself, tap it: it plays |
| 1.2 | The same with a pack in your language and with Desi memes | The same |
| 1.3 | Make a sound sticker (photo + recording) › **Add to WhatsApp** | "My sounds" is added; the sticker plays in the chat |
| 1.4 | Make another with a moving sticker and a song, then **Update in WhatsApp** | WhatsApp shows **Update**; both play |
| 1.5 | A spoken one (typed words) and an edited one | The same |
| 1.6 | A sticker › **Use WhatsApp's own sticker maker**, then follow the steps | WhatsApp takes the `.m4a` under Add sound › File |
| 1.7 | The same sticker with a moving picture | WhatsApp takes the video and keeps "Original sound" |

**If WhatsApp refuses a pack** there is now a dialog instead of a short message. Tap **Copy details** and keep the text: it has WhatsApp's own reason, the result of our own check, and every file WhatsApp asked for, in order. Then:

| | Do | Should happen |
| --- | --- | --- |
| 1.8 | **Try again** | Sometimes enough |
| 1.9 | Again › **Add without sound** | WhatsApp takes the pack, silent. Afterwards the button offers it again, this time with sounds |
| 1.10 | Settings › the "looked wrong" section | "The last pack WhatsApp turned down", tap to copy |

How to read the details:

- `own check: fine`, every file `took`, then `handleStickerPackPreviewResult/failed`: our files are right and WhatsApp itself refuses sounds (not switched on for this phone, or its own bug). Compare with WhatsApp's [sample app](https://github.com/WhatsApp/stickers/tree/main/Android): if that is refused too, it is not us.
- `sticker sound rejected`: one of the sounds breaks a rule. Ready-made packs all pass WhatsApp's published checks, so look at "My sounds" and delete stickers one by one.
- The stickers question does not name `sticker_sound_file_name`: this WhatsApp doesn't read sounds yet.
- `own check` names a file: our bug.

## 2. Finding sounds

| | Do | Should happen |
| --- | --- | --- |
| 2.1 | Sounds tab › search "monday", "सोमवार", "good night", "cat", "gussa" | Only matching stickers stay, in each pack and under Made here. No ads while searching |
| 2.2 | Search nonsense, then clear it | "No sound found", then everything is back where it was |
| 2.3 | A recorded sticker › **Words to find it by** › **Listen for words** | The words appear after a few seconds. If "No words heard", note the language |
| 2.4 | Type your own words, save, search for one | Found |
| 2.5 | Make a new recording, save, wait ten seconds, search for a word you said | Found without doing anything |
| 2.6 | While 2.3 and 2.5 run | No beep, and the sticker's own sound isn't cut off |

## 3. Ads

| | Do | Should happen |
| --- | --- | --- |
| 3.1 | Fresh install | The welcome screen says there are a few ads. None in the first session, and no question |
| 3.2 | Close, open again, scroll down | Test ads after about a screenful and in the Sounds tab. None in search, keyboard, sheet, WhatsApp |
| 3.3 | Settings › Ads › **Show ads** off | Gone at once, all packs open. Still off after a restart |
| 3.4 | Ads on › Office memes › **Open this pack** | Asks before the video, every time. **No thanks** works |
| 3.5 | Update over a copy where "No ads" was chosen | Still no ads |

## 4. Asking for a rating or a star

| | Do | Should happen |
| --- | --- | --- |
| 4.1 | Send ten stickers, close the app, open it | The yellow card slides up once, unless setup, news or an update is waiting on the main screen |
| 4.2 | Close it, open the app again | Not there. It returns after 14, 45 and 120 days |
| 4.3 | Tap **Rate on Google Play** or **Star on GitHub** | Opens the page; the card never comes back |

To see 4.2 without waiting, set the phone's date 15 days ahead and open the app.

## 5. Picture search with the smaller word model

Search on your real stickers, in the app and in the sheet, side by side with the Play version: "crying cat", "happy birthday", "pikachu", "angry man", "रोती बिल्ली", and five you use yourself. The same stickers should come up. Note how long the first search after opening takes in both.

## 6. Nothing else broke

Round button, one-tap send, moving stickers, tags and people all still work, in dark mode and in one long language (Tamil or German). After updating over an older version, sound stickers made before are still there.
