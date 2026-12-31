package app.stickerfind.ui

import android.content.Context
import android.os.Handler
import android.os.Looper
import app.stickerfind.ml.Clip
import java.util.concurrent.Executors

/**
 * Works out what a typed phrase looks like to the picture model, whatever language it is in, without holding up typing:
 * [get] answers at once if it knows, and otherwise calls [onReady] a moment after typing stops.
 */
class PictureLookup(ctx: Context, private val onReady: () -> Unit) {
    private val app = ctx.applicationContext
    private val ui = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private var known: String? = null
    private var vector: FloatArray? = null
    private var wanted: String? = null

    private val ask = Runnable {
        val q = wanted ?: return@Runnable
        worker.execute {
            val v = try {
                Clip.queryEmbedding(app, Finder.english(app, q))
            } catch (e: Throwable) {
                null
            }
            ui.post {
                if (wanted == q) {
                    // Without a vector the pictures can't help this time; the word matches stand.
                    known = q
                    vector = v
                    onReady()
                }
            }
        }
    }

    /** The first letter of a search: the model starts opening now, so it is ready by the time the word is. */
    private fun warm() {
        if (warmed) return
        warmed = true
        worker.execute {
            try {
                Finder.load(app)
                Clip.warmText(app)
            } catch (e: Throwable) {
                // The search itself finds out, and carries on with the word matches.
            }
        }
    }

    private var warmed = false

    fun get(query: String): FloatArray? {
        if (query.isEmpty()) warmed = false else warm()
        if (!longEnough(query)) return null
        if (known == query) return vector
        if (wanted != query) {
            wanted = query
            ui.removeCallbacks(ask)
            ui.postDelayed(ask, 160)
        }
        return null
    }

    /** Shorter than this and the picture model matches half the collection, unless it is a whole word: "आग", "حب". */
    private fun longEnough(query: String) = query.length >= 3 || Finder.meaning(app, query) != null

    /** Whether pictures matching [query] may still turn up, so it's too early to say nothing matches. */
    fun looking(query: String) = longEnough(query) && wanted == query && known != query

    fun close() {
        ui.removeCallbacks(ask)
        worker.shutdown()
    }
}
