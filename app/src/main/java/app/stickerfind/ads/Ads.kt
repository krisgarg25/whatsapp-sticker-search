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
 * The app's few ads: now and then in the sticker list, and in the Sounds tab, both only in the app itself.
 * A video ad that opens a sticker pack is separate, and always asked about first: see [VideoAd].
 * Never in the keyboard, the sheet or anywhere over a chat; Google Play forbids ads over other
 * apps, and that is where people are busy.
 *
 * They are there unless the user switches them off in Settings ([Prefs.adsOn]); from then on nothing
 * here touches Google's ad library. Where the law asks for a yes first (Europe, some US states),
 * Google's own consent form comes before the first one.
 * No ad request says anything about stickers, searches or tags.
 *
 * Main thread only, except where noted.
 */
object Ads {
    /** [most] is how many different ads a place holds before the first one comes round again. */
    enum class Place(val unit: Int, val most: Int) {
        STICKERS(R.string.ad_unit_stickers, 10),
        SOUNDS(R.string.ad_unit_sounds, 3),
        STICKER(R.string.ad_unit_sticker, 3),
    }

    private class Held(val ad: NativeAd, val at: Long)

    private val ui = Handler(Looper.getMainLooper())
    private val held = EnumMap<Place, ArrayList<Held>>(Place::class.java)
    private val loading = EnumSet.noneOf(Place::class.java)
    private val wanted = EnumMap<Place, Int>(Place::class.java)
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

    /**
     * The ad for spot number [spot] at [place], if the user wants ads and it has arrived. Every spot
     * gets one of its own until [Place.most] are in; from then on they come round again.
     */
    fun at(ctx: Context, place: Place, spot: Int): NativeAd? {
        val all = held[place]
        if (all.isNullOrEmpty() || !on(ctx)) return null
        return (if (all.size >= place.most) all[spot % all.size] else all.getOrNull(spot))?.ad
    }

    /** How many spots at [place] can be filled now. */
    fun filled(ctx: Context, place: Place): Int {
        val n = held[place]?.size ?: 0
        return if (!on(ctx)) 0 else if (n >= place.most) Int.MAX_VALUE else n
    }

    /** Asks for ads for the first [spots] spots at [place], one after another. Cheap to call often. */
    fun want(activity: Activity, place: Place, spots: Int) {
        if (!on(activity) || spots <= 0) return
        wanted[place] = maxOf(wanted[place] ?: 0, minOf(spots, place.most))
        start(activity)
        load(activity.applicationContext, place)
    }

    /** The app is being used for the very first time, which is for finding one's way: no ads yet, anywhere. */
    var firstTime = false

    /** Whether ads may stand among the stickers now: the user hasn't switched them off or earned a day without. */
    private fun on(ctx: Context) = Prefs.adsOn(ctx) && !firstTime && !DayOff.now(ctx)

    /** Takes the ads that are on screen away, for a day without them. */
    fun rest() {
        wanted.clear()
        val old = held.values.flatten().map { it.ad }
        held.clear()
        tell()
        old.forEach { it.destroy() }
    }

    fun turn(ctx: Context, on: Boolean) {
        Prefs.setAdsOn(ctx, on)
        if (!on) {
            // Off the screen first, then thrown away.
            rest()
        } else {
            tell()
        }
    }

    /** Whether the law where the user is gives them a form to come back to, for changing what they agreed to. */
    fun hasPrivacyForm(ctx: Context) = asked &&
        consent(ctx).privacyOptionsRequirementStatus == ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun showPrivacyForm(activity: Activity) =
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { problem -> if (problem != null) Log.w(TAG, "privacy form: ${problem.message}") }

    private val readyWaiters = ArrayList<(Boolean) -> Unit>()

    /**
     * Calls [then] once ads can be asked for: at once if they can already, or when consent and the
     * library's start have been seen to. Hears false if the user has ads off or it can't be done now.
     */
    fun whenReady(activity: Activity, then: (Boolean) -> Unit) {
        if (!Prefs.adsOn(activity)) return then(false)
        if (ready) return then(consent(activity).canRequestAds())
        readyWaiters.add(then)
        start(activity)
        if (!asking && !starting) answerWaiters(false)
    }

    private fun answerWaiters(can: Boolean) {
        val all = readyWaiters.toList()
        readyWaiters.clear()
        all.forEach { it(can) }
    }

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
                        if (!starting) answerWaiters(false)
                    }
                }
            },
            { problem ->
                asking = false
                askAgainAt = SystemClock.elapsedRealtime() + AdSpot.RETRY_MS
                Log.w(TAG, "consent: ${problem.message}")
                // What was agreed to last time still stands.
                open(app)
                if (!starting) answerWaiters(false)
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
                    answerWaiters(true)
                    wanted.keys.toList().forEach { load(app, it) }
                }
            } catch (e: Exception) {
                Log.w(TAG, "ads won't start", e)
                ui.post {
                    starting = false
                    answerWaiters(false)
                }
            }
        }.start()
    }

    private fun load(app: Context, place: Place) {
        val now = SystemClock.elapsedRealtime()
        if (!ready || place in loading || !on(app) || !consent(app).canRequestAds()) return
        val all = held.getOrPut(place) { ArrayList() }
        // The next one still missing, or else one that has gone stale.
        val at = if (all.size < (wanted[place] ?: 0)) all.size else all.indexOfFirst { AdSpot.due(now, it.at, null) }
        if (at < 0 || !AdSpot.due(now, all.getOrNull(at)?.at, failedAt[place])) return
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
                        if (!on(app)) {
                            nativeAd.destroy()
                            return@post
                        }
                        failedAt.remove(place)
                        val list = held.getOrPut(place) { ArrayList() }
                        val fresh = Held(nativeAd, SystemClock.elapsedRealtime())
                        val old = if (at < list.size) list.set(at, fresh) else null.also { list.add(fresh) }
                        tell()
                        old?.ad?.destroy()
                        load(app, place)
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
