package app.stickerfind.update

import android.app.Activity
import android.os.Bundle
import com.google.android.play.core.appupdate.testing.FakeAppUpdateManager

/**
 * Plays the part of Google Play having a newer version, to see what the app makes of it; only in
 * debug builds. adb shell am start -n app.stickerfind.dev/app.stickerfind.update.PretendUpdate
 * --es step new, then (after tapping Update) loading, done; none for no newer version; notice for
 * the notification.
 */
class PretendUpdate : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        when (intent.getStringExtra("step")) {
            "new" -> {
                play = FakeAppUpdateManager(applicationContext).apply { setUpdateAvailable(99) }
                Updates.source = { play!! }
            }
            "none" -> {
                play = FakeAppUpdateManager(applicationContext).apply { setUpdateNotAvailable() }
                Updates.source = { play!! }
            }
            "loading" -> play?.run {
                userAcceptsUpdate()
                downloadStarts()
            }
            "done" -> play?.downloadCompletes()
            "notice" -> Notices.show(applicationContext)
        }
        finish()
    }

    private companion object {
        var play: FakeAppUpdateManager? = null
    }
}
