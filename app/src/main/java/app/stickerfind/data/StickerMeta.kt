package app.stickerfind.data

import java.io.ByteArrayOutputStream

/**
 * What WhatsApp writes into a sticker file about the sticker: a small JSON object in the WebP's
 * EXIF block, under the private TIFF tag 0x5741 ("WA").
 *
 * Read out of WhatsApp 2.26.46 (`StickerMetadata.createFromWebpMetadata`): besides the pack name
 * and the "made with WhatsApp's sticker maker" marks, a sticker that carries a sound has
 * `"sound-sha256"`, the fingerprint of its sound clip. The clip itself is not in the file; WhatsApp
 * keeps it in its own private storage and attaches it when it sends the sticker.
 */
class StickerMeta(
    /** Base-64 SHA-256 of the sticker's sound clip, or "" for a sticker without sound. */
    val soundSha: String,
    /** The description its maker typed for it ("accessibility-text"). */
    val about: String,
    val emojis: List<String>,
    val packName: String,
    val publisher: String,
    /** Made in WhatsApp's own sticker maker. */
    val fromMaker: Boolean,
) {
    val hasSound get() = soundSha.isNotEmpty()

    /** Words worth searching by: what the maker said about it and which pack it is from. */
    val searchText: String
        get() = listOf(about, packName.takeUnless { it.isGenericPack() }.orEmpty())
            .filter { it.isNotBlank() }
            .joinToString("\n")

    companion object {
        private const val WA_TAG = 0x5741
        private const val TYPE_UNDEFINED = 7

        /** WhatsApp's own placeholder pack names say nothing about the sticker. */
        private fun String.isGenericPack() = isBlank() || equals("WhatsApp Sticker Maker", true) || startsWith("My stickers", true)

        /** The metadata of a WebP sticker, or null if it has none (or isn't a WebP). */
        fun read(webp: ByteArray): StickerMeta? {
            val exif = exifChunk(webp) ?: return null
            val json = jsonIn(exif) ?: return null
            return fromJson(json)
        }

        fun fromJson(json: String): StickerMeta? {
            val fields = MiniJson.parseObject(json) ?: return null
            fun text(key: String) = (fields[key] as? String).orEmpty().trim()
            fun flag(key: String) = when (val v = fields[key]) {
                is Number -> v.toInt() != 0
                is Boolean -> v
                else -> false
            }
            @Suppress("UNCHECKED_CAST")
            val emojis = (fields["emojis"] as? List<Any?>).orEmpty().filterIsInstance<String>().filter { it.isNotBlank() }
            return StickerMeta(
                soundSha = text("sound-sha256"),
                about = text("accessibility-text"),
                emojis = emojis,
                packName = text("sticker-pack-name"),
                publisher = text("sticker-pack-publisher"),
                fromMaker = flag("is-from-sticker-maker"),
            )
        }

        /** The body of the first EXIF chunk of a WebP file. */
        fun exifChunk(b: ByteArray): ByteArray? {
            if (b.size < 12 || tag(b, 0) != "RIFF" || tag(b, 8) != "WEBP") return null
            var pos = 12
            while (pos + 8 <= b.size) {
                val length = u32le(b, pos + 4)
                // Compared this way round: a made-up length near two billion would overflow the sum.
                if (length < 0 || length > b.size - pos - 8) return null
                if (tag(b, pos) == "EXIF") return b.copyOfRange(pos + 8, pos + 8 + length)
                pos += 8 + length + (length and 1)
            }
            return null
        }

        /**
         * The JSON in an EXIF block. Read through the TIFF structure where it is the usual one;
         * other apps write it less carefully, so failing that, the first `{` to the last `}`.
         */
        fun jsonIn(exif: ByteArray): String? {
            tiffValue(exif)?.let { v -> braces(v)?.let { return it } }
            return braces(exif)
        }

        private fun braces(b: ByteArray): String? {
            val start = b.indexOf('{'.code.toByte())
            val end = b.lastIndexOf('}'.code.toByte())
            if (start < 0 || end <= start) return null
            return String(b, start, end - start + 1, Charsets.UTF_8)
        }

        /** The value stored under tag 0x5741 in a TIFF block, either byte order. */
        private fun tiffValue(t: ByteArray): ByteArray? {
            if (t.size < 8) return null
            val big = t[0] == 'M'.code.toByte() && t[1] == 'M'.code.toByte()
            val little = t[0] == 'I'.code.toByte() && t[1] == 'I'.code.toByte()
            if (!big && !little) return null
            fun u16(at: Int) = if (big) ((t[at].toInt() and 0xFF) shl 8) or (t[at + 1].toInt() and 0xFF) else (t[at].toInt() and 0xFF) or ((t[at + 1].toInt() and 0xFF) shl 8)
            fun u32(at: Int) = if (big) (u16(at) shl 16) or u16(at + 2) else u16(at) or (u16(at + 2) shl 16)
            val ifd = u32(4)
            if (ifd < 8 || ifd > t.size - 2) return null
            val count = u16(ifd)
            for (i in 0 until count) {
                val e = ifd + 2 + i * 12
                if (e + 12 > t.size) return null
                if (u16(e) != WA_TAG) continue
                val n = u32(e + 4)
                val at = if (n <= 4) e + 8 else u32(e + 8)
                if (n < 0 || at < 0 || n > t.size - at) return null
                return t.copyOfRange(at, at + n)
            }
            return null
        }

        /**
         * An EXIF block holding [json], laid out byte for byte the way WhatsApp writes its own:
         * big-endian TIFF, one entry under tag 0x5741, the JSON straight after the directory.
         */
        fun exifFor(json: String): ByteArray {
            val body = json.toByteArray(Charsets.UTF_8)
            val out = ByteArrayOutputStream(26 + body.size)
            fun be16(v: Int) { out.write((v shr 8) and 0xFF); out.write(v and 0xFF) }
            fun be32(v: Int) { be16((v shr 16) and 0xFFFF); be16(v and 0xFFFF) }
            out.write('M'.code); out.write('M'.code); be16(0x2A); be32(8)
            be16(1)
            be16(WA_TAG); be16(TYPE_UNDEFINED); be32(body.size); be32(26)
            be32(0)
            out.write(body)
            return out.toByteArray()
        }

        /** The JSON for a sticker made in this app: named, so WhatsApp and this app can both find it by its name. */
        fun jsonFor(name: String, packName: String, publisher: String): String = buildString {
            append('{')
            append("\"sticker-pack-id\":").append(MiniJson.quote("app.stickerfind.sounds"))
            append(",\"sticker-pack-name\":").append(MiniJson.quote(packName))
            append(",\"sticker-pack-publisher\":").append(MiniJson.quote(publisher))
            if (name.isNotBlank()) append(",\"accessibility-text\":").append(MiniJson.quote(name))
            append('}')
        }

        private fun tag(b: ByteArray, at: Int) = String(b, at, 4, Charsets.US_ASCII)

        private fun u32le(b: ByteArray, at: Int) =
            (b[at].toInt() and 0xFF) or ((b[at + 1].toInt() and 0xFF) shl 8) or ((b[at + 2].toInt() and 0xFF) shl 16) or ((b[at + 3].toInt() and 0xFF) shl 24)

        private fun ByteArray.lastIndexOf(v: Byte): Int {
            for (i in indices.reversed()) if (this[i] == v) return i
            return -1
        }
    }
}

/**
 * Just enough JSON for sticker metadata: one object of strings, numbers, booleans, nulls and
 * arrays of those. Written out here because Android's own JSON classes don't run in the JVM tests.
 */
internal object MiniJson {
    fun parseObject(s: String): Map<String, Any?>? = try {
        val p = Parser(s)
        p.space()
        val v = p.value()
        @Suppress("UNCHECKED_CAST")
        v as? Map<String, Any?>
    } catch (e: IllegalArgumentException) {
        null
    } catch (e: IndexOutOfBoundsException) {
        null
    }

    fun quote(s: String): String = buildString {
        append('"')
        for (c in s) {
            when {
                c == '"' -> append("\\\"")
                c == '\\' -> append("\\\\")
                c == '\n' -> append("\\n")
                c == '\r' -> append("\\r")
                c == '\t' -> append("\\t")
                c < ' ' -> append("\\u%04x".format(c.code))
                else -> append(c)
            }
        }
        append('"')
    }

    /** Nothing WhatsApp writes goes more than two deep; a file nested thousands deep is there to exhaust the stack. */
    private const val MAX_DEPTH = 16

    private class Parser(val s: String) {
        var i = 0
        private var depth = 0

        fun space() {
            while (i < s.length && s[i].isWhitespace()) i++
        }

        fun value(): Any? {
            space()
            require(i < s.length)
            return when (s[i]) {
                '{', '[' -> {
                    require(++depth <= MAX_DEPTH)
                    (if (s[i] == '{') obj() else array()).also { depth-- }
                }
                '"' -> string()
                't' -> word("true", true)
                'f' -> word("false", false)
                'n' -> word("null", null)
                else -> number()
            }
        }

        private fun word(w: String, v: Any?): Any? {
            require(s.startsWith(w, i))
            i += w.length
            return v
        }

        private fun obj(): Map<String, Any?> {
            val out = LinkedHashMap<String, Any?>()
            i++
            space()
            if (s[i] == '}') {
                i++
                return out
            }
            while (true) {
                space()
                val k = string()
                space()
                require(s[i] == ':')
                i++
                out[k] = value()
                space()
                when (s[i]) {
                    ',' -> i++
                    '}' -> {
                        i++
                        return out
                    }
                    else -> throw IllegalArgumentException("bad object")
                }
            }
        }

        private fun array(): List<Any?> {
            val out = ArrayList<Any?>()
            i++
            space()
            if (s[i] == ']') {
                i++
                return out
            }
            while (true) {
                out.add(value())
                space()
                when (s[i]) {
                    ',' -> i++
                    ']' -> {
                        i++
                        return out
                    }
                    else -> throw IllegalArgumentException("bad array")
                }
            }
        }

        private fun string(): String {
            require(s[i] == '"')
            i++
            val out = StringBuilder()
            while (true) {
                val c = s[i++]
                when (c) {
                    '"' -> return out.toString()
                    '\\' -> {
                        when (val e = s[i++]) {
                            'n' -> out.append('\n')
                            't' -> out.append('\t')
                            'r' -> out.append('\r')
                            'b' -> out.append('\b')
                            'f' -> out.append('\u000C')
                            'u' -> {
                                out.append(s.substring(i, i + 4).toInt(16).toChar())
                                i += 4
                            }
                            else -> out.append(e) // \" \\ \/
                        }
                    }
                    else -> out.append(c)
                }
            }
        }

        private fun number(): Number {
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] in "+-.eE")) i++
            val t = s.substring(start, i)
            require(t.isNotEmpty())
            return t.toLongOrNull() ?: t.toDouble()
        }
    }
}
