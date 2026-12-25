package app.stickerfind.index

import android.net.Uri
import android.provider.DocumentsContract

/** The folders stickers are read from, as Android's folder picker names them. */
object Folders {
    /** Most pictures read from one added folder: enough for any sticker collection, and a stop when it is really the camera roll. */
    const val MOST = 3_000

    /** "primary:Android/media/com.whatsapp/…", which names the place whichever app handed the folder over. */
    fun place(tree: Uri): String = try {
        DocumentsContract.getTreeDocumentId(tree)
    } catch (e: Exception) {
        tree.toString()
    }

    /** Whether one of two places lies inside the other, so that adding both would show stickers twice. */
    fun overlap(a: String, b: String): Boolean {
        fun String.path() = trimEnd('/').lowercase() + if (endsWith(":")) "" else "/"
        val x = a.path()
        val y = b.path()
        return x.startsWith(y) || y.startsWith(x)
    }

    /** What to call a folder on screen: its own name, or the storage's if that is what was picked. */
    fun name(tree: Uri): String {
        val path = place(tree).substringAfter(':', "").trimEnd('/')
        return path.substringAfterLast('/').ifEmpty { "Storage" }
    }
}
