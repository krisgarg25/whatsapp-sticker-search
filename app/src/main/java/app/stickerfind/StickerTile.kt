package app.stickerfind

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import app.stickerfind.ui.FindActivity
import app.stickerfind.ui.Languages

/**
 * A button in Android's Quick Settings: swipe down in any app, tap it, and the sticker sheet opens
 * over that app. Needs no permission, and works whether or not a keyboard is up.
 */
class StickerTile : TileService() {

    override fun onStartListening() {
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            label = Languages.speaking(this@StickerTile).getString(R.string.tile_label)
            updateTile()
        }
    }

    // The way in for Android 14 and up is used there; the older one is only for the versions before.
    @SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    override fun onClick() {
        val sheet = Intent(this, FindActivity::class.java)
            .setAction(FindActivity.ACTION_ANYWHERE)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS)
        val open = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startActivityAndCollapse(PendingIntent.getActivity(this, 0, sheet, PendingIntent.FLAG_IMMUTABLE))
            } else {
                startActivityAndCollapse(sheet)
            }
        }
        // Stickers are private: from the lock screen, the phone has to be unlocked first.
        if (isLocked) unlockAndRun { open() } else open()
    }
}
