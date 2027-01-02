package app.stickerfind.pack

import app.stickerfind.data.MiniJson

/** One sticker of a pack: its picture, and its sound if it has one, as file names within the pack. */
data class PackSticker(
    val picture: String,
    val sound: String?,
    val name: String,
    val about: String,
    val emojis: List<String>,
    val ms: Int = 0,
)

/**
 * A sticker pack WhatsApp can add to its own sticker tray. WhatsApp looks at [version] to see
 * whether anything has changed since it last read the pack. A pack is all moving or all still
 * stickers, never both.
 */
data class Pack(
    val id: String,
    val name: String,
    val version: String,
    val animated: Boolean,
    val stickers: List<PackSticker>,
) {
    /** The only files another app may ask for. */
    fun holds(file: String) = file == TRAY || stickers.any { it.picture == file || it.sound == file }

    fun toJson(): String = buildString {
        append("{\"id\":").append(MiniJson.quote(id))
        append(",\"name\":").append(MiniJson.quote(name))
        append(",\"version\":").append(MiniJson.quote(version))
        append(",\"animated\":").append(animated)
        append(",\"stickers\":[")
        stickers.forEachIndexed { i, s ->
            if (i > 0) append(',')
            append("{\"picture\":").append(MiniJson.quote(s.picture))
            if (s.sound != null) append(",\"sound\":").append(MiniJson.quote(s.sound))
            append(",\"name\":").append(MiniJson.quote(s.name))
            append(",\"about\":").append(MiniJson.quote(s.about))
            append(",\"emoji\":[").append(s.emojis.joinToString(",") { MiniJson.quote(it) }).append(']')
            append(",\"ms\":").append(s.ms).append('}')
        }
        append("]}")
    }

    companion object {
        const val TRAY = "tray.png"

        /** Added to the version of a pack handed over without its sounds, so that WhatsApp sees the difference later. */
        const val QUIET = "-quiet"

        fun fromJson(json: String): Pack? {
            val o = MiniJson.parseObject(json) ?: return null
            val stickers = (o["stickers"] as? List<*>).orEmpty().mapNotNull { item ->
                val s = item as? Map<*, *> ?: return@mapNotNull null
                // The packs that ship with the app name each sticker's two files once, without an ending.
                val file = s["file"] as? String
                PackSticker(
                    picture = s["picture"] as? String ?: file?.let { "$it.webp" } ?: return@mapNotNull null,
                    sound = s["sound"] as? String ?: file?.let { "$it.opus" },
                    name = (s["name"] as? String).orEmpty(),
                    about = (s["about"] as? String).orEmpty(),
                    emojis = (s["emoji"] as? List<*>).orEmpty().filterIsInstance<String>(),
                    ms = (s["ms"] as? Number)?.toInt() ?: 0,
                )
            }
            return Pack(
                id = o["id"] as? String ?: return null,
                name = o["name"] as? String ?: return null,
                version = o["version"] as? String ?: "1",
                animated = o["animated"] == true,
                stickers = stickers,
            )
        }
    }
}
