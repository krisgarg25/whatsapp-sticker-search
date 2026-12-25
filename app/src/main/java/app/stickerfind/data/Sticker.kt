package app.stickerfind.data

data class Sticker(
    val id: Long,
    val uri: String,
    val name: String,
    val modified: Long,
    val size: Long,
    /** Text read off the sticker by OCR. */
    val text: String,
    /** Romanised form of any Hindi text, so "kya" finds "क्या". */
    val alt: String,
    /** Which automatic group the picture fell into ("People", "Animals", ...), or "". */
    val group: String,
    /** Space-separated tags the user added. */
    val tags: String,
    val uses: Int,
    val lastUsed: Long,
    val animated: Boolean,
    val indexed: Boolean,
    /** Where the picture sits in the picture-search model's space; null until indexed. */
    val embed: FloatArray? = null,
    /** Names the user gave to the faces in this sticker, space-separated. */
    val people: String = "",
    /** Face groups found in this sticker, named or not. */
    val personIds: List<Long> = emptyList(),
    /** Where it comes from: [CHATS], [PACKS], or [KEPT] once its chat has gone. */
    val source: Int = CHATS,
    /** WhatsApp has this one in its own collection: a favourite, a recent one, or one the user made. */
    val saved: Boolean = false,
    /**
     * For a WhatsApp sound sticker, the fingerprint of its sound ("sound-sha256" in the file), else "".
     * The sound itself stays in WhatsApp's own storage; see [StickerMeta].
     */
    val sound: String = "",
    /** What the sticker's maker wrote about it, and its pack's name, out of the file's own metadata. */
    val about: String = "",
    /** What it looks like, as a fingerprint: the same for every copy of the picture; see [Copies]. */
    val look: String = "",
) {
    /** A WhatsApp sound sticker: it plays a sound in the chat when tapped. */
    val hasSound: Boolean get() = sound.isNotEmpty()

    companion object {
        /** Sent or received in a chat: WhatsApp's "WhatsApp Stickers" folder. */
        const val CHATS = 0

        /** From a pack out of WhatsApp's own sticker shop. */
        const val PACKS = 1

        /**
         * WhatsApp still has it saved, but the chat it came from was deleted and its file went with
         * the chat. What is shown is the copy this app took while the file was there.
         */
        const val KEPT = 2

        /** From another folder the user added. */
        const val ADDED = 3
    }

    /** Tags and people's names: the words the user chose, which outrank anything recognised. */
    val tagWords: List<String> by lazy { Search.words("$tags $people") }
    val textNorm: String by lazy { Search.normalize("$text $alt $about").let { it + Search.digitsAsLetters(it) } }
    val textWords: List<String> by lazy { textNorm.split(' ').filter { it.isNotEmpty() } }
    val labelWords: List<String> by lazy { Search.words(group) }
}

/** A group of faces judged to be the same person. [name] is "" until the user names them. */
class Person(
    val id: Long,
    val name: String,
    val stickers: Int,
    /** A sticker showing this face, and where in it (left, top, right, bottom as fractions). */
    val faceUri: String,
    val faceBox: FloatArray,
)
