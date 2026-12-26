package app.stickerfind.ads

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import app.stickerfind.Prefs
import app.stickerfind.R
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.common.RequestConfiguration
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAd
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoader
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdLoaderCallback
import com.google.android.libraries.ads.mobile.sdk.nativead.NativeAdRequest
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform
import java.util.EnumMap
import java.util.EnumSet

/**
 * The app's few ads: one in the sticker list, one under the sounds, both only in the app itself.
 * Never in the keyboard, the sheet or anywhere over a chat; Google Play forbids ads over other
 * apps, and that is where people are busy.
 *
 * Nothing here touches Google's ad library until the user has said yes ([Prefs.adsOn]). Where the
 * law asks for more than that (Europe, some US states), Google's own consent form comes after it.
 * No ad request says anything about stickers, searches or tags.
 *
 * Main thread only, except where noted.
 */
object Ads {
    enum class Place(val unit: Int) {
        STICKERS(R.string.ad_unit_stickers),
        SOUNDS(R.string.ad_unit_sounds),
    }

    private class Held(val ad: NativeAd, val at: Long)

    private val ui = Handler(Looper.getMainLooper())
    private val held = EnumMap<Place, Held>(Place::class.java)
    private val loading = EnumSet.noneOf(Place::class.java)
    private val wanted = EnumSet.noneOf(Place::class.java)
    private val failedAt = EnumMap<Place, Long>(Place::class.java)
    private val listeners = LinkedHashSet<() -> Unit>()

    private var asking = false
    private var asked = false
    private var askAgainAt = 0L
    private var starting = false
    private var ready = false

    fun addListener(l: () -> Unit) {
        listeners.add(l)
    }

    fun removeListener(l: () -> Unit) {
        listeners.remove(l)
    }

    /** The ad to show at [place] now, if the user wants ads and one has arrived. */
    fun at(ctx: Context, place: Place): NativeAd? = if (Prefs.adsOn(ctx)) held[place]?.ad else null

    /** Asks for an ad for [place], unless a recent one is already there. Cheap to call often. */
    fun want(activity: Activity, place: Place) {
        if (!Prefs.adsOn(activity)) return
        wanted.add(place)
        start(activity)
        load(activity.applicationContext, place)
    }

    fun turn(ctx: Context, on: Boolean) {
        Prefs.setAdsOn(ctx, on)
        if (!on) {
            wanted.clear()
            val old = held.values.map { it.ad }
            held.clear()
            // Off the screen first, then thrown away.
            tell()
            old.forEach { it.destroy() }
        } else {
            tell()
        }
    }

    /** Whether the law where the user is gives them a form to come back to, for changing what they agreed to. */
    fun hasPrivacyForm(ctx: Context) = asked &&
        consent(ctx).privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun showPrivacyForm(activity: Activity) =
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { problem -> if (problem != null) Log.w(TAG, "privacy form: ${problem.message}") }

    private fun consent(ctx: Context) = UserMessagingPlatform.getConsentInformation(ctx.applicationContext)

    /** Consent first, then the library. Once per run of the app; again only if the phone was offline. */
    private fun start(activity: Activity) {
        if (asking || asked || SystemClock.elapsedRealtime() < askAgainAt) return
        asking = true
        val app = activity.applicationContext
        consent(app).requestConsentInfoUpdate(
            activity,
            ConsentRequestParameters.Builder().build(),
            {
                asked = true
                if (activity.isFinishing || activity.isDestroyed) {
                    // The form needs a screen to stand on: leave it for the next one.
                    asking = false
                    asked = false
                } else {
                    UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { problem ->
                        asking = false
                        if (problem != null) Log.w(TAG, "consent form: ${problem.message}")
                        open(app)
                        tell()
                    }
                }
            },
            { problem ->
                asking = false
                askAgainAt = SystemClock.elapsedRealtime() + AdSpot.RETRY_MS
                Log.w(TAG, "consent: ${problem.message}")
                // What was agreed to last time still stands.
                open(app)
            },
        )
        // Already settled on an earlier day: no need to wait for the answer.
        open(app)
    }

    private fun open(app: Context) {
        if (starting || !Prefs.adsOn(app) || !consent(app).canRequestAds()) return
        starting = true
        // Google asks for this off the main thread; it reads files and can take a while.
        Thread {
            try {
                MobileAds.initialize(
                    app,
                    InitializationConfig.Builder(app.getString(R.string.admob_app_id))
                        .setRequestConfiguration(
                            RequestConfiguration.Builder()
                                // Stickers are for everyone, so the ads beside them have to be too.
                                .setMaxAdContentRating(RequestConfiguration.MaxAdContentRating.MAX_AD_CONTENT_RATING_G)
                                .build(),
                        )
                        .build(),
                )
                ui.post {
                    ready = true
                    wanted.toList().forEach { load(app, it) }
                }
            } catch (e: Exception) {
                Log.w(TAG, "ads won't start", e)
                ui.post { starting = false }
            }
        }.start()
    }

    private fun load(app: Context, place: Place) {
        val now = SystemClock.elapsedRealtime()
        if (!ready || place in loading || !Prefs.adsOn(app) || !consent(app).canRequestAds()) return
        if (!AdSpot.due(now, held[place]?.at, failedAt[place])) return
        loading.add(place)
        val request = NativeAdRequest.Builder(app.getString(place.unit), listOf(NativeAd.NativeAdType.NATIVE)).build()
        NativeAdLoader.load(
            request,
            object : NativeAdLoaderCallback {
                // Both answers come on a thread of the library's own.
                override fun onNativeAdLoaded(nativeAd: NativeAd) {
                    ui.post {
                        loading.remove(place)
                        // Turned off while it was on its way.
                        if (!Prefs.adsOn(app)) {
                            nativeAd.destroy()
                            return@post
                        }
                        failedAt.remove(place)
                        val old = held.put(place, Held(nativeAd, SystemClock.elapsedRealtime()))
                        tell()
                        old?.ad?.destroy()
                    }
                }

                override fun onAdFailedToLoad(adError: LoadAdError) {
                    ui.post {
                        loading.remove(place)
                        failedAt[place] = SystemClock.elapsedRealtime()
                        Log.i(TAG, "no ad for $place: $adError")
                    }
                }
            },
        )
    }

    private fun tell() = listeners.toList().forEach { it() }

    private const val TAG = "Ads"
}
