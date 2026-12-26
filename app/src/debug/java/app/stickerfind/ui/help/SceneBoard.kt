package app.stickerfind.ui.help

import android.app.Activity
import android.graphics.Canvas
import android.os.Bundle
import android.view.View

/**
 * For looking over the demos while working on them; only in debug builds. Draws four topics at six
 * moments each: adb shell am start -n app.stickerfind.dev/app.stickerfind.ui.help.SceneBoard --ei from 0
 */
class SceneBoard : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val topics = Topic.entries.drop(intent.getIntExtra("from", 0)).take(4)
        val stage = Stage(this)
        setContentView(
            object : View(this) {
                override fun onDraw(canvas: Canvas) {
                    val w = width / 3f
                    val h = w * Stage.H / Stage.W
                    topics.forEachIndexed { row, topic ->
                        for (i in 0 until 6) {
                            canvas.save()
                            canvas.translate((i % 3) * w, 90 + (row * 2 + i / 3) * (h + 6) + row * 14)
                            canvas.clipRect(0f, 0f, w - 6, h)
                            canvas.scale(w / Stage.W, w / Stage.W)
                            stage.begin(canvas)
                            topic.scene.run { stage.draw(seconds * (i + 0.6f) / 6.4f) }
                            canvas.restore()
                        }
                    }
                }
            },
        )
    }
}
