# Sticker Search user guide

Everything the app does, screen by screen. For a shorter introduction, see the [README](../README.md).

- [Set up (once)](#set-up-once)
- [Sending a sticker](#sending-a-sticker)
- [Sound stickers](#sound-stickers)
- [Settings](#settings)
- [Organising](#organising)
- [Known limits](#known-limits)

## Set up (once)

Needs Android 10 or newer. Install it from [Google Play](https://play.google.com/store/apps/details?id=app.stickerfind), which picks the right version for your phone and keeps it updated. If you use the APKs from GitHub instead, take `arm64` on current phones and `arm32` on older 32-bit ones; each is about 150 MB because the models are inside it.

1. Open **Sticker Search** and tap **Choose sticker folder** on the welcome screen. The folder picker opens on `Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Stickers`; tap **Use this folder**, then **Allow**.
2. **Turn on the sticker keyboard.** You won't type on it; it is what Android requires to put a picture into another app's message box.
3. **Turn on the helper** (Accessibility → Installed apps → Sticker Search button). If its switch is greyed out, tap **Greyed out?** for the steps: tap the greyed-out switch once and OK Android's "Restricted setting" message (the next option only appears after this), open the app's App info, tap ⋮, choose **Allow restricted settings**, and try again.

Steps 2 and 3 are the **Send with one tap** card at the top of the main screen, which shows one step at a time and goes away once both are on. They are optional: **Not now** closes the card, and Settings shows the same two switches whenever you want them.

With 2 and 3 on, a sticker you pick goes straight into the chat. Without them it is copied and you paste it. Both are needed: Android lets only a keyboard put a picture into another app's message box, and lets only an accessibility service switch keyboards for you. You never type on the sticker keyboard, and the helper's round button can be hidden while it carries on sending.

The **?** at the top of the main screen opens **How to send a sticker**: each way in, and a practice box that takes stickers the way WhatsApp's message box does.

### More stickers than the chat folder

Once your chat stickers are in, the main screen shows a **Bring in the rest of your stickers** card with an **Add** button for each of the two folders below. **Not now** closes it; the same two are always in Settings, under **Your stickers**:

- **WhatsApp's own packs**: stickers from packs you added in WhatsApp's sticker shop live in `Media/WhatsApp Backup Excluded Stickers`. Add that folder and they join the rest, with a "WhatsApp packs" group. (Packs in WhatsApp's newer animation format can't be sent as stickers by another app and are left out.)
- **Know which ones WhatsApp has saved**: WhatsApp keeps its list of favourites to itself, but its backup folder (`Backups/Stickers`) names every sticker in its own collection: favourites, recent ones and ones you made. The files there are locked; only their names are read. Stickers of yours that match get a "Saved" group, and **Show** can narrow everything to just those.

With that folder added, the app also keeps its own copy of every sticker WhatsApp has saved. WhatsApp deletes a sticker's file along with the chat it was in, favourite or not; the copy is what keeps a favourite here after its chat is deleted. The copy is dropped once WhatsApp no longer has the sticker saved.

A saved sticker that has never been sent or received in a chat exists only inside WhatsApp and in that locked backup, so it can't be read. Send it once (to yourself, for instance) and it shows up here and stays. One that was saved only in the last day or so may not be in WhatsApp's backup list yet, and is not kept until it is.

- **Any other folder**: Settings › Your stickers › **Add another folder** takes in stickers from other apps, downloads or ones you made (WebP, PNG, JPEG or GIF; the newest 3,000 of a folder). With both WhatsApps on the phone, the other one's folder is offered there too. Tap a folder to stop showing it.

WhatsApp often saves the same sticker more than once, and saves the resized copy of one you send. **Show copies once**, on by default, shows them as one, with tags and use counts put together.

## Sending a sticker

- **Select a word**: type a word in the chat, select it, choose **Find sticker** (it may be under ⋮). The sticker sheet opens on matching stickers, and the word is removed when you pick one. If "Find sticker" isn't in the menu, use **Share** → Sticker Search.
- **The round button** above your keyboard in WhatsApp opens the same sheet. Search it with your own keyboard, tap a face to see one person's stickers, or tap a group chip; then tap a sticker. The button can be hidden in Settings, and the helper carries on sending what you pick.
- **Several in a row**: after the first one your stickers stay open in the keyboard's place, and every tap sends another. Tap the message box or **Back to keyboard** to type again; tap the search bar to look for something else. **Hold** the round button to go straight there. Settings › **Keep stickers open after sending** turns this off.
- **From the app itself**: tap a sticker and then **Send**, or hold one, select up to ten and tap **Send**. WhatsApp opens; go to a chat and tap its message box, and your stickers come up with **Send 3 stickers here**. Nothing goes out until you tap that; ✕ drops them.
- **From Quick Settings**: swipe down in any app and tap **Stickers**. Add the button once in Settings › **Button in Quick Settings**.
- Words that open a group instead of searching: `all`, a group name such as `animals`, `people` or `gifs`, or a name you've given someone.
- You can also switch to the Sticker Search keyboard yourself and use it directly.

Animated stickers go in as WhatsApp stickers by default, so WhatsApp doesn't show a GIF preview or ask how to send them. Settings has GIF and plain-image alternatives if your chat app won't take the sticker form.

Without the helper, a sticker you pick waits in the Sticker Search keyboard: switch to it (the globe key) and tap **Send**. It is also copied, so a paste works too.

### Why some stickers are changed before sending

WhatsApp only plays a sticker another app hands it if the file is exactly 512 × 512 and under 500 KB, with every frame up for at least 8 ms and the whole loop no longer than 10 s. Stickers made in WhatsApp's own sticker maker often break this (220 × 220 is common, and some are over 900 KB): sent from a keyboard they arrive frozen on the first frame, and pasted they get "Can't send sticker".

So before a sticker goes out, the app brings it within those rules by the gentlest means that works: nothing if it already fits; re-timing or padding without touching the picture if that is enough; otherwise drawing every frame again at 512 × 512, lowering quality and then dropping frames until it is under the limit. The fitted copy is kept, so only the first send of a sticker takes a moment, and the app prepares them in the background ahead of time. Your original files are never changed.

On the library this was built against (560 stickers), 407 needed nothing and 153 were fitted, none failing; all but eight kept every frame at the top quality setting.

### A WhatsApp pack of your own

Select stickers and tap **Pack**, or open a person and tap the pack button. Give it a name, and WhatsApp asks whether to add it. The pack then sits in WhatsApp's own sticker tray and works without this app. A pack holds 3 to 30 stickers; use the same name again to add to it. Still ones next to moving ones are fine. Your packs are listed in Settings, where their copies can be deleted.

## Sound stickers

WhatsApp's sound stickers play a short sound when tapped in the chat.

### The ones you already have

They have a speaker in the corner of their tile, and a **Sound** group (type `sound`, `audio` or `voice` to open it). The sound itself stays inside WhatsApp, not in the sticker file, so the app sends a sound sticker exactly as it is and WhatsApp adds the sound back on. WhatsApp keeps the sound for stickers in its own collection (favourites, recent ones and ones you made); the sticker's details say whether it has this one saved, once the Saved stickers folder is added.

### Making one

Open the **Sounds** tab and tap **Make a sound sticker**, or tap any sticker in the library and choose **Add a sound**.

1. **Picture**: **Photo** opens the phone's photo picker (the app sees only the photo you pick). Drag to move it, pinch to zoom, double-tap to start over, and choose **Rounded**, **Circle** or **Whole**, with or without the **White outline**. Or choose one of **Your stickers**; moving ones stay moving.
2. **Sound**: **Record** (the first time, the app explains and Android asks for the microphone), **Audio file**, **From a video**, **Type words** (your phone says them with its own voice, offline; tap a voice to hear it, then **Use this voice**; **Change voice or words** goes back to it and keeps everything else), or one of the **Ready sounds**. Chips under the wave change the voice: squeaky, deep, fast, echo, robot, backwards. Drag the highlighted part of the wave to choose what plays, or drag its edges. A still sticker can have up to 10 s and a moving one 5 s, as in WhatsApp. **Make it louder** helps quiet recordings. The speaker on the picture plays it the way WhatsApp will: three times over.
3. **Name** it, and **Save sound sticker**.

It is kept in the Sounds tab under **Made here**. Tap the speaker on a tile to hear it, or the tile for:

- **Add to WhatsApp**: WhatsApp opens and asks whether to add the **My sounds** pack. Tap **Add**, and everything you made here is in WhatsApp's sticker tray, sound and all. WhatsApp doesn't notice by itself when you make another, so the button then says **Update in WhatsApp**; tap it, then **Update**. WhatsApp wants at least three stickers in a pack, so until you have made three, ready-made ones keep yours company. Needs WhatsApp from December 2026 (2.26.48.10) or newer.
- **Use WhatsApp's own sticker maker**, if your WhatsApp is older: the picture is saved to Pictures › Sticker Search and the sound to Downloads › Sticker Search (a moving sticker is saved as a video, with the sound inside, to Movies › Sticker Search), and the app shows the taps: in a chat, open stickers and tap **Create sticker**, pick the picture, tap **Add sound** › **File** and pick the sound, then **Use this sound** and send.
- **Words to find it by**: what it says or what it is for, in any language. **Listen for words** has your phone write down what is said in it (Android 13 or newer, with offline speech recognition for that language); nothing is sent anywhere.
- **Edit**: opens it again as you made it. Change the picture, the voice, the words, the effect or the name, then **Save changes**. If it is already in WhatsApp, tap **Update in WhatsApp** afterwards.
- **Share as a video**: plays with its sound in any app.
- **Share the sound**, **Rename**, **Delete**. Deleting removes it from the app, and from **My sounds** the next time you update that in WhatsApp. Anything saved to the phone or already sent stays.

### If WhatsApp turns a pack down

Sounds from other apps are new in WhatsApp. It needs WhatsApp 2.26.48.10 or WhatsApp Business 2.26.49.71, and some phones still turn every pack with sounds down. Update WhatsApp and choose **Try again**, or **Add without sound** and try the sounds another day: the button offers them again. **Copy details** has what to put in a bug report.

### Finding a sound

The search at the top of the Sounds tab goes through the ready-made ones and your own, by what they say or are for, in any of the app's languages: `monday`, `सोमवार` or `lunes` all find the Monday cat.

### Ready-made ones

The Sounds tab also has packs that are ready to use: **Desi memes**, **Office memes**, **Yaari memes**, **Everyday sounds**, **Funny animals** in the languages you use, and **New Year sounds** from 10 December to 15 January. Tap a sticker to hear it, and **Add to WhatsApp** to put the whole pack in WhatsApp's tray. To remove a pack, open the stickers in WhatsApp, tap the three dots beside its name and choose **Remove**.

With ads on, **Office memes** and **Yaari memes** start closed, though you can hear every sticker in them. **Open this pack** asks whether you want to watch a video ad to open it now. If you choose **No thanks**, it opens by itself the next day. With ads off, every pack is open.

Tired of the ads among your stickers? Settings › Ads › **A day without ads** takes them away for 24 hours for one video, and the switch above it turns them off for good.

## Settings

The card at the top says which of the two is true right now, "Stickers go straight into the chat" or "Stickers are copied for you to paste", and carries the button for whichever switch is still off.

- **The app**: its language; which version this is and whether there is a newer one; and whether a notification tells you about new versions (one per version, off until you turn it on).
- **Sending**: whether the keyboard and helper are on; what to do if the helper's switch is greyed out; whether your stickers stay open after a send.
- **Ways to open your stickers**: each can be switched off by itself: the round button (with its size, position and what a tap opens), "Find sticker" in the text-selection menu, and the Share menu entry. Also the way back to **How to send a sticker**.
- **Sticker sheet**: whether it opens ready to type (your keyboard stays up) or ready to browse (taller); sticker size; whether the row of faces shows; whether animations play while browsing.
- **Animated stickers**: send as sticker, GIF or plain image; fit to WhatsApp's rules (on by default); enlarge small stickers or keep their exact pixels; prepare in the background; prepare everything now; clear the prepared copies.
- **Your stickers**: the folders to read, whether copies show once, and whether to show everything or only what WhatsApp has saved.
- **WhatsApp packs you made**: add one to WhatsApp again, or delete it here.
- **If a sticker arrived looking wrong**: what was sent last and what was done to it. Tap to copy.
- **Privacy**: what stays on the phone, and what the optional ads change.

## Organising

- **People**: the app shows one face per person it found in more than one sticker. Tap a face to see their stickers, then **Name them** (or hold the face). Giving two faces the same name merges them.
- **Groups**: People, Kids, Characters, Animals, Food, Emoji, Words, Things, Animated. These are the picture model's best guess; uncertain stickers are left ungrouped.
- **Tags**: tap a sticker to add tags, or long-press several and tag them together.

On the main screen the search box and the group chips stay put; the setup card and the row of faces scroll away with the stickers, and fold away while you are searching.

## Known limits

- WhatsApp's rules above were read out of WhatsApp 2.26.39 and confirmed by sending on one phone (Galaxy S25, Android 16 and 17). A later WhatsApp may change them.
- WhatsApp's packs, the "Saved" group and the sheet opening with the keyboard up have not been run on a phone yet.
- "Saved" means WhatsApp has the sticker in its own collection. That is favourites plus recent ones and ones you made; WhatsApp doesn't reveal which is which.
- Pasting a fitted sticker, and GIF sending, have not been tried against WhatsApp. Each send falls back to copying the sticker if it can't complete.
- Stickers shared to WhatsApp from another app's share menu arrive as pictures; WhatsApp takes real ones only from a keyboard or a pack. That is why **Send** goes through the sticker keyboard.
- A sticker over 500 KB loses some quality, and a very long one some frames, when it is fitted.
- A GIF has no see-through background once WhatsApp plays it, and WhatsApp may show its GIF preview before sending.
- Hindi recognition on stylised lettering is hit and miss. Arabic, Urdu, Bengali, Tamil and Russian lettering isn't read; find those stickers by what they show, or tag them.
- Searching for what a sticker shows works in all 16 languages for everyday words; for anything rarer, use English.
- Sound stickers were tried on one phone (Galaxy S25, WhatsApp 2.26.49): adding both kinds of pack, sending, playing and updating all worked. WhatsApp Business, and recording with a phone's own microphone, have yet to be tried. The 5 s limit for moving stickers comes from reports of WhatsApp's own maker.
- Picture search and grouping were tuned on a small set of photos; expect some wrong guesses on drawn stickers.
