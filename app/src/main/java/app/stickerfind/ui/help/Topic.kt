package app.stickerfind.ui.help

import app.stickerfind.R

/** Everything the app can explain: the same words and demo behind an "i" button and in the guide. */
enum class Topic(val scene: Scene, val title: Int, val line: Int, val steps: Int, val tip: Int = 0) {
    BUTTON(Scenes.button, R.string.help_button_title, R.string.help_button_line, R.array.help_button_steps, R.string.help_button_tip),
    HOLD(Scenes.hold, R.string.help_hold_title, R.string.help_hold_line, R.array.help_hold_steps, R.string.help_hold_tip),
    SELECT(Scenes.select, R.string.help_select_title, R.string.help_select_line, R.array.help_select_steps, R.string.help_select_tip),
    TILE(Scenes.tile, R.string.help_tile_title, R.string.help_tile_line, R.array.help_tile_steps),
    SEARCH(Scenes.search, R.string.help_search_title, R.string.help_search_line, R.array.help_search_steps, R.string.help_search_tip),
    PEOPLE(Scenes.people, R.string.help_people_title, R.string.help_people_line, R.array.help_people_steps, R.string.help_people_tip),
    GROUPS(Scenes.groups, R.string.help_groups_title, R.string.help_groups_line, R.array.help_groups_steps, R.string.help_groups_tip),
    TAG(Scenes.tag, R.string.help_tag_title, R.string.help_tag_line, R.array.help_tag_steps),
    MANY(Scenes.many, R.string.help_many_title, R.string.help_many_line, R.array.help_many_steps),
    PACK(Scenes.pack, R.string.help_pack_title, R.string.help_pack_line, R.array.help_pack_steps, R.string.help_pack_tip),
    SOUND(Scenes.sound, R.string.help_sound_title, R.string.help_sound_line, R.array.help_sound_steps, R.string.help_sound_tip),
    FIT(Scenes.fit, R.string.help_fit_title, R.string.help_fit_line, R.array.help_fit_steps),
}
