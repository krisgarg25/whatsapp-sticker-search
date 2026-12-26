package app.stickerfind.ads

import android.annotation.SuppressLint
import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import app.stickerfind.R
import com.google.android.libraries.ads.mobile.sdk.nativead.MediaView
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdView

/**
 * One ad, drawn as a card that is plainly not a sticker: full width, labelled "Ad", with room
 * around it. The layout is item_ad.xml.
 */
@SuppressLint("InflateParams")
class AdCard(ctx: Context, parent: ViewGroup) {
    val view: View = LayoutInflater.from(ctx).inflate(R.layout.item_ad, parent, false)
    private val adView: NativeAdView = view.findViewById(R.id.adView)
    private val media: MediaView = view.findViewById(R.id.adMedia)
    private val icon: ImageView = view.findViewById(R.id.adIcon)
    private val headline: TextView = view.findViewById(R.id.adHeadline)
    private val advertiser: TextView = view.findViewById(R.id.adAdvertiser)
    private val body: TextView = view.findViewById(R.id.adBody)
    private val action: Button = view.findViewById(R.id.adAction)
    private var shown: NativeAd? = null

    fun show(ad: NativeAd) {
        // Registering the same ad again would only make it blink.
        if (ad === shown) return
        shown = ad
        fill(headline, ad.headline)
        fill(advertiser, ad.advertiser ?: ad.store)
        fill(body, ad.body)
        fill(action, ad.callToAction)
        val picture = ad.icon?.drawable
        icon.setImageDrawable(picture)
        icon.visibility = if (picture == null) View.GONE else View.VISIBLE

        adView.headlineView = headline
        adView.advertiserView = advertiser
        adView.bodyView = body
        adView.callToActionView = action
        adView.iconView = icon
        media.imageScaleType = ImageView.ScaleType.FIT_CENTER
        // Last: this is what fills the picture in and makes the ad count.
        adView.registerNativeAd(ad, media)
    }

    private fun fill(view: TextView, text: String?) {
        view.text = text
        view.visibility = if (text.isNullOrBlank()) View.GONE else View.VISIBLE
    }
}
