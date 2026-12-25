package app.stickerfind.index

import java.io.File

/**
 * Remembers which sticker was being read, in case that is what brings the app down. A damaged file
 * can crash the picture decoder itself, which no catch block sees; without a note of it, the app
 * would open that same file again on every start and never get past it.
 *
 * The app may also just have been closed halfway, so a sticker is only given up on after the app
 * has gone down in the middle of it [MOST] times running.
 */
class Strikes(private val file: File) {
    private var strikes = 0

    /** Call before reading sticker [id]. False means it has brought the app down too often: skip it. */
    fun begin(id: Long): Boolean {
        val (last, count) = read()
        strikes = if (last == id) count + 1 else 1
        if (strikes > MOST) {
            done()
            return false
        }
        try {
            file.writeText("$id $strikes")
        } catch (e: Exception) {
            // No note can be left; reading goes on without this safety net.
        }
        return true
    }

    /** The sticker was read, or turned down in the ordinary way. */
    fun done() {
        file.delete()
    }

    private fun read(): Pair<Long, Int> = try {
        val (id, count) = file.readText().trim().split(' ')
        id.toLong() to count.toInt()
    } catch (e: Exception) {
        -1L to 0
    }

    companion object {
        const val MOST = 3
    }
}
