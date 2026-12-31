package app.stickerfind.ui.help

import android.graphics.Paint
import app.stickerfind.R
import app.stickerfind.ui.help.Stage.Companion.H
import app.stickerfind.ui.help.Stage.Companion.KEYS
import app.stickerfind.ui.help.Stage.Companion.L
import app.stickerfind.ui.help.Stage.Companion.RIGHT
import app.stickerfind.ui.help.Stage.Companion.W
import kotlin.math.abs
import kotlin.math.min

/**
 * A feature at work: [seconds] long, with [poster] the moment that says most when it can't move, and
 * [zoom] how much closer to look when it is shown small.
 */
class Scene(val seconds: Float, val poster: Float, val zoom: Float = 1.32f, private val picture: Stage.(t: Float) -> Unit) {
    fun Stage.draw(t: Float) = picture(t)
}

object Scenes {
    private val birthday = listOf(R.drawable.art_cake, R.drawable.art_party_cat, R.drawable.art_balloons, R.drawable.art_gift)
    private val mixed = listOf(
        R.drawable.art_coffee, R.drawable.art_smug_cat, R.drawable.art_lol, R.drawable.art_omg,
        R.drawable.art_party_dog, R.drawable.art_night_moon, R.drawable.art_thumbs_up, R.drawable.art_cake,
        R.drawable.art_hahaha, R.drawable.art_heart_cat, R.drawable.art_chai, R.drawable.art_bhai,
    )

    /** Tap the round button, type, tap a sticker. */
    val button = Scene(7.2f, 3.6f) { t ->
        phone {
            chat(says = word(R.string.demo_birthday))
            messageBox("")
            keyboard()
            val up = ease(t, 1.5f, 1.95f) - ease(t, 4.75f, 5.15f)
            val throb = if (t < 1.1f) 0.07f * abs(wave(t, 1.1f)) else 0f
            roundButton(258f, 112f, 1 + throb, 1 - ease(t, 1.45f, 1.65f) + ease(t, 5.2f, 5.5f))
            sheet(mix(KEYS, 78f, up), typed(word(R.string.demo_birthday_word), t, 2.1f, 3.1f), if (t < 2.7f) mixed.take(4) else birthday, gone = if (t > 4.3f) 1 else -1)
            val go = ease(t, 4.3f, 4.85f)
            if (go > 0f) sent(R.drawable.art_party_cat, mix(tileX(1), 212f, go), mix(134f, 98f, go), mix(35f, 54f, go), go)
        }
        finger(t, floatArrayOf(0.4f, 316f, 190f, 1.2f, 258f, 114f, 3.95f, 156f, 136f, 4.7f, 156f, 136f), floatArrayOf(1.3f, 4.15f))
    }

    /** Hold the button: stickers in the keyboard's place, one tap each. */
    val hold = Scene(7.4f, 5.2f) { t ->
        val three = listOf(R.drawable.art_laughing, R.drawable.art_thumbs_up, R.drawable.art_heart_cat)
        val taps = floatArrayOf(3.0f, 3.9f, 4.8f)
        phone {
            chat(says = word(R.string.demo_seen))
            val turn = ease(t, 1.95f, 2.35f)
            messageBox("")
            keyboard()
            if (turn > 0f) {
                val top = mix(H + 4, KEYS, turn)
                fill(L, top, RIGHT, H + 40, 0f, keys)
                val row = listOf(three[0], three[1], three[2], R.drawable.art_nope, R.drawable.art_lol, R.drawable.art_chai, R.drawable.art_aaah, R.drawable.art_smug_cat)
                for ((i, a) in row.withIndex()) {
                    val x = tileX(i % 4)
                    val y = top + 26 + (i / 4) * 44
                    val hit = if (i < 3) 1 - 0.14f * min(ease(t, taps[i] - 0.05f, taps[i] + 0.05f), 1 - ease(t, taps[i] + 0.12f, taps[i] + 0.3f)) else 1f
                    fill(x - 20 * hit, y - 20 * hit, x + 20 * hit, y + 20 * hit, 9f, tile)
                    art(a, x, y, 34f * hit)
                }
            }
            roundButton(258f, 112f, 1 - 0.1f * ease(t, 0.9f, 1.1f), 1 - ease(t, 1.9f, 2.1f))
            if (t in 0.95f..1.95f) ring(258f, 112f, 19f, sun, 3f, sweep = ease(t, 1.0f, 1.85f))
            for (i in 0..2) {
                val go = ease(t, taps[i] + 0.05f, taps[i] + 0.5f)
                if (go > 0f) sent(three[i], mix(tileX(i), 140f + i * 52, go), mix(KEYS + 26, 101f, go), mix(34f, 46f, go), go)
            }
        }
        finger(
            t,
            floatArrayOf(0.2f, 316f, 190f, 0.9f, 258f, 114f, 2.0f, 258f, 114f, 2.9f, 108f, 188f, 3.8f, 156f, 188f, 4.7f, 204f, 188f, 5.2f, 204f, 188f),
            floatArrayOf(3.0f, 3.9f, 4.8f),
            hold = 0.12f,
        )
    }

    /** Select a word, choose Find sticker, and it becomes the sticker. */
    val select = Scene(7.6f, 2.5f) { t ->
        phone {
            chat(says = word(R.string.demo_last_day))
            val left = t < 5.0f
            val night = word(R.string.demo_night)
            val word = if (left) typed(night, t, 0.3f, 1.1f) else ""
            keyboard()
            messageBox(word, caret = t < 1.2f)
            val lit = ease(t, 1.45f, 1.7f)
            if (lit > 0f && left) {
                fill(L + 15, KEYS - 24, L + 19 + width(night, 9.5f), KEYS - 8, 2f, sun, 0.55f * lit)
                text(night, L + 17, KEYS - 12.5f, 9.5f, ink)
            }
            val menu = pop(t, 1.75f) * (1 - ease(t, 2.95f, 3.1f))
            if (menu > 0f) {
                scaled(150f, 128f, menu) {
                    fill(92f, 100f, 236f, 124f, 9f, body)
                    text(word(R.string.demo_copy), 99f, 115.5f, 9.5f, white, room = 33f)
                    fill(134f, 103f, 230f, 121f, 7f, sun)
                    text(word(R.string.find_sticker), 182f, 116f, 10f, dark, strong = true, align = Paint.Align.CENTER, room = 88f)
                }
            }
            val up = ease(t, 3.0f, 3.4f) - ease(t, 5.0f, 5.35f)
            sheet(
                mix(KEYS, 78f, up), night,
                listOf(R.drawable.art_night_moon, R.drawable.art_night_cat, R.drawable.art_night_emoji, R.drawable.art_yawn),
                gone = if (t > 4.6f) 1 else -1,
            )
            val go = ease(t, 4.6f, 5.1f)
            if (go > 0f) sent(R.drawable.art_night_cat, mix(tileX(1), 246f, go), mix(134f, 96f, go), mix(35f, 56f, go), go)
        }
        finger(t, floatArrayOf(1.0f, 316f, 190f, 1.45f, 124f, 146f, 2.65f, 184f, 114f, 4.25f, 156f, 136f, 5.0f, 156f, 136f), floatArrayOf(1.5f, 2.8f, 4.45f))
    }

    /** The button in Quick Settings. */
    val tile = Scene(6.2f, 1.9f) { t ->
        phone {
            for (i in 0 until 12) {
                val x = L + 28 + (i % 4) * 48f
                val y = 56f + (i / 4) * 46
                fill(x - 14, y - 14, x + 14, y + 14, 9f, listOf(panelDeep, sun, tile, keys)[(i * 5 + i / 4) % 4], 0.75f)
            }
            val down = ease(t, 0.7f, 1.15f) - ease(t, 2.5f, 2.8f)
            if (down > 0f) {
                val bottom = mix(18f, 150f, down)
                within(L, 18f, RIGHT, bottom, 0f) {
                    fill(L, 0f, RIGHT, bottom, 18f, body)
                    for (i in 0 until 6) {
                        val x = L + 10 + (i % 2) * 93f
                        val y = bottom - 122 + (i / 2) * 37f
                        val ours = i == 3
                        val lit = if (ours) ease(t, 2.05f, 2.25f) else 0f
                        fill(x, y, x + 87, y + 31, 12f, if (ours) teal else 0xFF2B4640.toInt())
                        if (lit > 0f) fill(x, y, x + 87, y + 31, 12f, sun, lit)
                        val on = if (lit > 0.5f) dark else white
                        if (ours) {
                            icon(R.drawable.ic_sticker, x + 17, y + 15.5f, 17f, on)
                            text(word(R.string.tile_label), x + 31, y + 19f, 10f, on, strong = true, room = 52f)
                        } else {
                            oval(x + 17, y + 15.5f, 6f, white, 0.35f)
                            fill(x + 31, y + 12, x + 68, y + 19, 3f, white, 0.3f)
                        }
                    }
                }
            }
            val up = ease(t, 2.7f, 3.15f)
            if (up > 0f) {
                val top = mix(H + 4, 84f, up)
                fill(L, top, RIGHT, H + 60, 16f, card)
                searchPill(top + 11, "", if (card == white) 0xFFEDE4D2.toInt() else screen)
                for (i in 0 until 8) {
                    val s = pop(t, 3.1f + i * 0.05f)
                    val x = tileX(i % 4)
                    val y = top + 58 + (i / 4) * 47
                    fill(x - 21 * s, y - 21 * s, x + 21 * s, y + 21 * s, 9f, tile)
                    art(mixed[i], x, y, 35 * s)
                }
            }
        }
        finger(t, floatArrayOf(0.3f, 180f, 24f, 1.1f, 180f, 120f, 1.9f, 262f, 92f, 2.4f, 262f, 92f), floatArrayOf(2.05f))
    }

    /** Typing what a sticker says, then what it shows. */
    val search = Scene(8.0f, 2.6f) { t ->
        phone {
            val second = t > 3.9f
            val query = if (second) typed(word(R.string.demo_morning), t, 4.2f, 5.2f) else typed(word(R.string.demo_cat), t, 0.6f, 1.6f)
            app(query)
            val found = if (second) ease(t, 5.0f, 5.4f) else ease(t, 1.5f, 1.9f) - ease(t, 3.6f, 3.9f)
            val at = if (second) 5.0f else 1.5f
            for (i in 0 until 12) gridTile(i, 78f, mixed[i], alpha = 1 - found)
            if (found > 0f) {
                val hits = if (second) listOf(R.drawable.art_morning_sun, R.drawable.art_coffee) else listOf(R.drawable.art_crying_cat, R.drawable.art_smug_cat)
                for ((i, a) in hits.withIndex()) {
                    val s = pop(t, at + 0.1f + i * 0.14f) * (if (second) 1f else found)
                    val x = 130f + i * 100
                    fill(x - 44 * s, 122 - 38 * s, x + 44 * s, 122 + 38 * s, 14f, tile)
                    art(a, x, 122f + wave(t, 1.6f, i * 0.3f) * 1.5f, 68 * s, turn = wave(t, 1.6f, i * 0.5f) * 3)
                }
                val why = word(if (second) R.string.demo_by_words else R.string.demo_by_look)
                val w = min(width(why, 11f, strong = true), 160f) + 26
                fill(180 - w / 2, 176f, 180 + w / 2, 198f, 11f, sun, found)
                text(why, 180f, 191f, 11f, dark, strong = true, align = Paint.Align.CENTER, alpha = found, room = 160f)
            }
        }
    }

    /** Tap a face, see only their stickers; hold it, give it a name. */
    val people = Scene(7.4f, 5.6f) { t ->
        val faces = listOf(R.drawable.art_party_girl, R.drawable.art_bhai, R.drawable.art_namaste, R.drawable.art_omg)
        phone {
            app()
            val chosen = ease(t, 1.35f, 1.6f)
            val named = ease(t, 4.6f, 4.8f)
            for ((i, f) in faces.withIndex()) {
                val x = 108f + i * 48
                val on = if (i == 1) chosen else 0f
                oval(x, 92f, 18f + 2.5f * on, if (on > 0f) sun else tile, 1f)
                within(x - 16.5f, 75.5f, x + 16.5f, 108.5f, 16.5f) {
                    fill(x - 18, 74f, x + 18, 110f, 0f, panelDeep)
                    art(f, x, 97f, 40f, alpha = if (i == 1) 1f else 1 - 0.55f * chosen)
                }
                val label = if (i == 1 && named > 0.5f) "Arjun" else word(R.string.person_ask)
                text(label, x, 121f, 9f, if (i == 1 && named > 0.5f) ink else dim, strong = i == 1 && named > 0.5f, align = Paint.Align.CENTER, room = 45f)
            }
            for (i in 0 until 8) gridTile(i, 128f, mixed[i], alpha = 1 - chosen)
            if (chosen > 0f) {
                for ((i, a) in listOf(R.drawable.art_bhai, R.drawable.art_yawn).withIndex()) {
                    val s = pop(t, 1.55f + i * 0.14f)
                    val x = 130f + i * 100
                    fill(x - 42 * s, 174 - 38 * s, x + 42 * s, 174 + 38 * s, 14f, tile)
                    art(a, x, 174f, 68 * s)
                }
            }
            val ask = pop(t, 3.4f) * (1 - ease(t, 4.7f, 4.9f))
            if (ask > 0f) {
                fill(L, 18f, RIGHT, H + 40, 0f, dark, 0.45f * min(1f, ask))
                scaled(180f, 120f, ask) {
                    fill(100f, 86f, 260f, 158f, 16f, card)
                    text(word(R.string.person_who), 114f, 106f, 12.5f, ink, strong = true, room = 132f)
                    line(114f, 114f, 246f, 132f, 6f, teal, 1.6f)
                    text(typed("Arjun", t, 3.8f, 4.3f), 121f, 126.5f, 10f, ink)
                    text(word(R.string.save), 246f, 149f, 10.5f, if (panel == 0xFF17403A.toInt()) sun else teal, strong = true, align = Paint.Align.RIGHT)
                }
            }
        }
        finger(t, floatArrayOf(0.5f, 316f, 170f, 1.15f, 156f, 94f, 3.3f, 156f, 94f, 4.45f, 238f, 146f, 4.8f, 238f, 146f), floatArrayOf(1.3f, 2.85f, 4.6f), hold = 0.3f)
    }

    /** The groups that sort themselves. */
    val groups = Scene(7.6f, 2.0f) { t ->
        val names = listOf(R.string.group_all, R.string.group_animals, R.string.group_food, R.string.group_words).map(::word)
        val sets = listOf(
            mixed.take(8),
            listOf(R.drawable.art_party_cat, R.drawable.art_smug_cat, R.drawable.art_party_dog, R.drawable.art_heart_cat, R.drawable.art_crying_cat, R.drawable.art_night_cat),
            listOf(R.drawable.art_chai, R.drawable.art_cake, R.drawable.art_coffee),
            listOf(R.drawable.art_lol, R.drawable.art_hahaha, R.drawable.art_nope, R.drawable.art_aaah),
        )
        val turns = floatArrayOf(0f, 1.2f, 3.2f, 5.2f)
        val now = turns.indexOfLast { t >= it }
        // The names are longer in some languages: then the row is written smaller, to stay on the phone.
        val size = 9f * min(1f, 104f / names.sumOf { width(it, 9f).toDouble() }.toFloat())
        val middles = FloatArray(names.size)
        phone {
            app()
            var x = L + 8
            for ((i, n) in names.withIndex()) {
                val from = x
                x = chip(n, x, 76f, if (i == now) ease(t, turns[i] - 0.01f, turns[i] + 0.15f) else 0f, size)
                middles[i] = (from + x - 5) / 2
            }
            for ((i, a) in sets[now].withIndex()) gridTile(i, 101f, a, by = if (now == 0) 1f else pop(t, turns[now] + 0.05f + i * 0.05f))
        }
        val cx = floatArrayOf(middles[1] + 4, middles[2] + 4, middles[3] + 4)
        finger(t, floatArrayOf(0.3f, 316f, 180f, 1.05f, cx[0], 98f, 3.05f, cx[1], 98f, 5.05f, cx[2], 98f, 5.7f, cx[2], 98f), floatArrayOf(1.2f, 3.2f, 5.2f))
    }

    /** A word of your own on a sticker, and finding it by that word. */
    val tag = Scene(7.0f, 2.7f) { t ->
        phone {
            if (t < 3.7f) {
                app()
                for (i in 0 until 8) gridTile(i, 78f, mixed[i], alpha = 0.35f)
                val up = ease(t, 0.3f, 0.7f)
                val top = mix(H + 4, 70f, up)
                fill(L, top, RIGHT, H + 60, 18f, card)
                fill(142f, top + 10, 218f, top + 86, 14f, tile)
                art(R.drawable.art_coffee, 180f, top + 48, 64f)
                text(word(R.string.tags_hint), 96f, top + 103, 10f, dim)
                line(94f, top + 108, 266f, top + 130, 8f, teal, 1.6f, up)
                val word = typed(word(R.string.demo_monday), t, 1.3f, 2.1f)
                if (word.isNotEmpty()) {
                    fill(100f, top + 111.5f, 113 + width(word, 10f), top + 126.5f, 7f, sun)
                    text(word, 106f, top + 122.5f, 10f, dark)
                }
            } else {
                app(typed(word(R.string.demo_monday), t, 4.0f, 4.6f))
                val s = pop(t, 4.7f)
                for (i in 0 until 8) gridTile(i, 78f, mixed[i], alpha = 1 - ease(t, 4.5f, 4.7f))
                fill(180 - 52 * s, 138 - 52 * s, 180 + 52 * s, 138 + 52 * s, 16f, tile)
                art(R.drawable.art_coffee, 180f, 132f, 84 * s)
                if (s > 0.9f) {
                    fill(152f, 175f, 208f, 189f, 7f, dark)
                    text(word(R.string.demo_monday), 180f, 185f, 9.5f, white, align = Paint.Align.CENTER, room = 50f)
                }
            }
        }
    }

    /** Several at once from the app. */
    val many = Scene(7.6f, 2.9f) { t ->
        val picked = listOf(1, 4, 6)
        val at = floatArrayOf(0.9f, 1.6f, 2.3f)
        phone {
            if (t < 3.9f) {
                app()
                for (i in 0 until 12) {
                    val k = picked.indexOf(i)
                    gridTile(i, 76f, mixed[i], chosen = if (k < 0) 0f else ease(t, at[k], at[k] + 0.15f))
                }
                bar(t, at.count { t >= it }, word(R.string.send), ease(t, 0.9f, 1.2f))
            } else {
                chat(says = word(R.string.demo_funny))
                messageBox("", bottom = H - 2)
                for ((i, k) in picked.withIndex()) {
                    val s = pop(t, 4.4f + i * 0.28f)
                    art(mixed[k], 136f + i * 54, 128f, 54 * s, turn = (i - 1) * 4f)
                }
            }
        }
        finger(
            t,
            floatArrayOf(0.2f, 316f, 190f, 0.75f, gx(1), 98f, 1.5f, gx(4), 145f, 2.2f, gx(6), 145f, 3.2f, 232f, 206f, 3.8f, 232f, 206f),
            floatArrayOf(0.9f, 1.6f, 2.3f, 3.4f), hold = 0.14f,
        )
    }

    /** The chosen ones become a pack in WhatsApp's own tray. */
    val pack = Scene(7.8f, 6.0f) { t ->
        val picked = listOf(0, 1, 5, 6)
        val all = listOf(
            R.drawable.art_party_cat, R.drawable.art_smug_cat, R.drawable.art_lol, R.drawable.art_chai,
            R.drawable.art_bhai, R.drawable.art_heart_cat, R.drawable.art_night_cat, R.drawable.art_cake,
            R.drawable.art_nope, R.drawable.art_thumbs_up, R.drawable.art_omg, R.drawable.art_gift,
        )
        val at = floatArrayOf(0.7f, 1.2f, 1.8f, 2.3f)
        phone {
            app()
            val away = ease(t, 3.7f, 4.0f)
            for (i in 0 until 12) {
                val k = picked.indexOf(i)
                gridTile(i, 76f, all[i], alpha = 1 - away, chosen = if (k < 0) 0f else ease(t, at[k], at[k] + 0.15f) * (1 - away))
            }
            bar(t, at.count { t >= it }, word(R.string.make_pack), ease(t, 0.7f, 1f) * (1 - away))
            if (away > 0f) {
                val s = pop(t, 3.85f)
                scaled(180f, 150f, s) {
                    fill(94f, 84f, 266f, 206f, 18f, card)
                    text(word(R.string.demo_my_cats), 108f, 106f, 14f, ink, strong = true, room = 82f)
                    text(stickers(4), 252f, 105f, 9.5f, dim, align = Paint.Align.RIGHT, room = 56f)
                }
                for ((n, i) in picked.withIndex()) {
                    val go = ease(t, 4.0f + n * 0.14f, 4.45f + n * 0.14f)
                    val x = mix(gridX(i), 119f + n * 41, go)
                    val y = mix(gridY(i, 76f), 136f, go)
                    fill(x - 18, y - 18, x + 18, y + 18, 8f, tile)
                    art(all[i], x, y, 31f)
                }
                val done = pop(t, 5.1f)
                if (done > 0f) {
                    scaled(180f, 183f, done) {
                        fill(108f, 170f, 252f, 194f, 12f, teal)
                        icon(R.drawable.ic_check, 124f, 182f, 13f, white)
                        text(word(R.string.demo_tray), 190f, 185.8f, 10.5f, white, strong = true, align = Paint.Align.CENTER, room = 112f)
                    }
                }
            }
        }
        finger(
            t,
            floatArrayOf(0.1f, 316f, 190f, 0.6f, gx(0), 98f, 1.1f, gx(1), 98f, 1.7f, gx(5), 145f, 2.2f, gx(6), 145f, 3.1f, 232f, 206f, 3.7f, 232f, 206f),
            floatArrayOf(0.7f, 1.2f, 1.8f, 2.3f, 3.3f), hold = 0.12f,
        )
    }

    /** A picture and a voice make a sticker that talks. */
    val sound = Scene(7.0f, 5.0f, zoom = 1f) { t ->
        val join = ease(t, 3.2f, 3.8f)
        val x = mix(96f, 148f, join)
        val s = pop(t, 0.2f)
        val talk = if (t > 3.9f) abs(wave(t, 0.36f)) else 0f
        // The sound, first being recorded, then coming out of the sticker.
        if (join < 1f) {
            val gone = 1 - join
            val w = pop(t, 0.8f)
            scaled(250f, 112f, w * (0.6f + 0.4f * gone)) {
                fill(180f, 72f, 332f, 152f, 20f, card, gone)
                oval(204f, 112f, 14f, if (t in 1.1f..3.0f) 0xFFE5533D.toInt() else teal, gone)
                icon(R.drawable.ic_mic, 204f, 112f, 16f, white, gone)
                for (i in 0 until 14) {
                    val on = ease(t, 1.1f + i * 0.13f, 1.25f + i * 0.13f)
                    val h = 3 + 19 * on * (0.35f + 0.65f * abs(wave(i * 1f, 5.3f, 0.2f)) * (0.7f + 0.3f * abs(wave(t, 0.7f, i * 0.17f))))
                    fill(227f + i * 7, 112 - h, 231f + i * 7, 112 + h, 2f, if (on > 0f) teal else dim, gone * if (on > 0f) 1f else 0.4f)
                }
            }
            text("+", mix(165f, 172f, join), 124f, 34f, ink, strong = true, align = Paint.Align.CENTER, alpha = pop(t, 0.7f) * gone)
        }
        val size = mix(90f, 140f, join) * s
        fill(x - size * 0.6f, 114 - size * 0.6f, x + size * 0.6f, 114 + size * 0.6f, 26f, tile)
        art(R.drawable.art_party_cat, x, 114f, size * (1 + 0.05f * talk), turn = 4 * wave(t, 0.72f) * join)
        if (join >= 1f) {
            for (i in 0..2) {
                val p = ((t * 1.1f + i / 3f) % 1f)
                sound(x + 58, 114f, 26 + p * 46, ink, 4.5f, (1 - p) * 0.85f)
            }
            val b = pop(t, 4.0f)
            scaled(292f, 60f, b) {
                fill(226f, 34f, 346f, 72f, 16f, sun)
                text(word(R.string.demo_happy), 286f, 57.5f, 13f, dark, strong = true, align = Paint.Align.CENTER, room = 108f)
            }
            oval(x + 60, 176f, 13f, dark)
            icon(R.drawable.ic_volume, x + 60, 176f, 16f, white)
        }
    }

    /** The same sticker as it would arrive, and as it does. */
    val fit = Scene(4.8f, 1.0f, zoom = 1f) { t ->
        val stuck = 96f
        val fine = 264f
        for ((x, label) in listOf(stuck to word(R.string.demo_before), fine to word(R.string.demo_after))) {
            fill(x - 76, 26f, x + 76, 204f, 20f, card)
            text(label, x, 190f, 12f, ink, strong = true, align = Paint.Align.CENTER, room = 140f)
        }
        art(R.drawable.art_party_dog, stuck, 104f, 104f, alpha = 0.45f)
        fill(stuck - 34, 91f, stuck + 34, 117f, 13f, dark)
        icon(R.drawable.ic_pause, stuck - 19, 104f, 14f, white)
        text(word(R.string.demo_frozen), stuck + 7, 108f, 11.5f, white, strong = true, align = Paint.Align.CENTER, room = 42f)
        art(R.drawable.art_party_dog, fine, 102f - 9 * abs(wave(t, 1.2f)), 108f, turn = 9 * wave(t, 1.2f))
        for (i in 0..5) {
            val a = i * 1.05f + t * 0.9f
            val r = 62 + 4 * wave(t, 1.2f, i * 0.2f)
            oval(fine + r * kotlin.math.cos(a), 102 + r * 0.95f * kotlin.math.sin(a), 3.4f, if (i % 2 == 0) sun else teal)
        }
        tick(fine + 58, 44f, 11f * pop(t, 0.4f))
        icon(R.drawable.ic_chevron_right, W / 2, 114f, 26f, ink)
    }

    private fun gx(i: Int) = L + 27.5f + (i % 4) * 48.3f

    /** The dark bar that comes up while stickers are selected. */
    private fun Stage.bar(t: Float, count: Int, action: String, up: Float) {
        if (up <= 0f) return
        val top = mix(H + 4, 186f, up)
        fill(L + 6, top, RIGHT - 6, top + 38, 13f, dark)
        text(chosen(count), L + 18, top + 23, 10.5f, white, strong = true, room = 100f)
        val press = if (t in 3.3f..3.55f) 0.94f else 1f
        scaled(232f, top + 19, press) {
            fill(198f, top + 7, 266f, top + 31, 12f, sun)
            text(action, 232f, top + 23, 11.5f, dark, strong = true, align = Paint.Align.CENTER, room = 60f)
        }
    }
}
