package app.stickerfind.ui

import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.addCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import app.stickerfind.R
import app.stickerfind.ads.Ads

/**
 * Asks, once, whether ads are all right. Yes and no weigh the same on screen, and leaving without
 * an answer is a no: nothing goes to Google that wasn't agreed to.
 */
class AdsChoiceActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_ads_choice)
        Ui.readsLikeTheApp(window.decorView)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.adsRoot)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
        point(R.id.adsWhere, R.drawable.ic_sticker_outline, R.string.ads_where_title, R.string.ads_where_body)
        point(R.id.adsNever, R.drawable.ic_keyboard, R.string.ads_never_title, R.string.ads_never_body)
        point(R.id.adsData, R.drawable.ic_lock, R.string.ads_data_title, R.string.ads_data_body)
        findViewById<View>(R.id.adsYes).setOnClickListener { answer(true) }
        findViewById<View>(R.id.adsNo).setOnClickListener { answer(false) }
        findViewById<View>(R.id.adsPolicy).setOnClickListener { Links.privacy(this) }
        onBackPressedDispatcher.addCallback(this) { answer(false) }
    }

    private fun point(id: Int, icon: Int, title: Int, body: Int) {
        val row = findViewById<View>(id)
        row.findViewById<ImageView>(R.id.pointIcon).setImageResource(icon)
        row.findViewById<TextView>(R.id.pointTitle).setText(title)
        row.findViewById<TextView>(R.id.pointBody).setText(body)
    }

    private fun answer(yes: Boolean) {
        Ads.turn(this, yes)
        finish()
    }
}
