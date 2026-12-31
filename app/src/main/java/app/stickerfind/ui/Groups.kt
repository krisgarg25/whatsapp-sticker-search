package app.stickerfind.ui

import android.content.Context
import app.stickerfind.R
import app.stickerfind.data.Chip
import app.stickerfind.data.Chips
import app.stickerfind.data.Made
import app.stickerfind.data.Repo
import app.stickerfind.data.Sticker
import app.stickerfind.pack.Pack
import app.stickerfind.pack.Packs

/** What the groups, and other things the data layer only has ids for, are called on screen. */
object Groups {
    private val NAMES = mapOf(
        Chips.ALL to R.string.group_all,
        Chips.SAVED to R.string.group_saved,
        Chips.ANIMATED to R.string.animated,
        Chips.SOUND to R.string.sound_group,
        Chips.PACKS to R.string.group_packs,
        Chips.ADDED to R.string.group_added,
        Chips.TAGGED to R.string.group_tagged,
        Chips.NO_TEXT to R.string.group_no_text,
        "${Chips.GROUP}People" to R.string.group_people,
        "${Chips.GROUP}Kids" to R.string.group_kids,
        "${Chips.GROUP}Characters" to R.string.group_characters,
        "${Chips.GROUP}Animals" to R.string.group_animals,
        "${Chips.GROUP}Food" to R.string.group_food,
        "${Chips.GROUP}Emoji" to R.string.group_emoji,
        "${Chips.GROUP}Words" to R.string.group_words,
        "${Chips.GROUP}Things" to R.string.group_things,
    )

    fun name(ctx: Context, id: String): String = NAMES[id]?.let(ctx::getString) ?: id

    /** The groups to show, in the language of [ctx]. */
    fun chips(ctx: Context, extras: Boolean, all: List<Sticker> = Repo.all): List<Chip> = Chips.build(all, Repo.people, extras) { name(ctx, it) }
}

/** What a ready-made pack is called here. The memes in each language carry a name in that language. */
fun Pack.title(ctx: Context): String = when (id) {
    Packs.NEW_YEAR -> ctx.getString(R.string.pack_new_year)
    Packs.EVERYDAY -> ctx.getString(R.string.pack_everyday)
    Packs.DESI -> ctx.getString(R.string.pack_desi)
    Packs.OFFICE -> ctx.getString(R.string.pack_office)
    Packs.YAARI -> ctx.getString(R.string.pack_yaari)
    else -> name
}

/** What a sound sticker made here is called, for the ones left without a name too. */
fun Made.title(ctx: Context): String = name.ifBlank { ctx.getString(R.string.sounds_untitled) }

/** What a screen reader says for a sticker in a grid. */
fun Sticker.spoken(ctx: Context): String {
    val what = text.ifBlank { tags.ifBlank { ctx.getString(R.string.say_sticker) } }
    return if (hasSound) ctx.getString(R.string.say_with_sound, what) else what
}
