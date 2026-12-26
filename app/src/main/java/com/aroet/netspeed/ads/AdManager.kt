package com.aroet.netspeed.ads

import android.view.ViewGroup
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.staticCompositionLocalOf
import android.os.Handler
import android.os.Looper
import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.aroet.netspeed.R
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

/**
 * Central AdManager for NetSpeed.
 * Manages MobileAds initialization, Banner ads, and Interstitial ads with session frequency capping.
 * All Ad Unit IDs are fetched dynamically from `strings.xml`.
 */
object AdManager {
    private const val TAG = "AdManager"
    private const val MAX_INTERSTITIALS_PER_SESSION = 2
    private const val RETESTS_BETWEEN_ADS = 3
    private const val MIN_INTERSTITIAL_INTERVAL_MS = 15 * 60_000L

    /** True once the SDK is ready; the banner is only created after that. */
    var isReady by mutableStateOf(false)
        private set

    private var isInitializing = false
    private var isInitialized = false
    private var interstitialAd: InterstitialAd? = null
    private var isInterstitialLoading = false

    // Session tracking variables for frequency capping
    private var retestActionCount = 0
    private var sessionAdCount = 0
    private var lastInterstitialShownAt = 0L

    /**
     * Initializes the Google Mobile Ads SDK centrally.
     */
    fun initialize(context: Context, onInitialized: () -> Unit = {}) {
        if (isInitialized) {
            onInitialized()
            return
        }
        if (isInitializing) return
        isInitializing = true
        try {
            MobileAds.initialize(context.applicationContext) { status ->
                Handler(Looper.getMainLooper()).post {
                    Log.d(TAG, "AdMob SDK initialized: $status")
                    isInitialized = true
                    isReady = true
                    onInitialized()
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "MobileAds initialization failed", e)
            isInitializing = false
        }
    }

    /**
     * Resets session counters (e.g. if new app session is explicitly started).
     */
    fun resetSessionCounters() {
        retestActionCount = 0
        sessionAdCount = 0
        lastInterstitialShownAt = 0L
    }

    /**
     * Preloads an Interstitial Ad using the string resource ID.
     */
    fun loadInterstitialAd(
        context: Context,
        @StringRes adUnitResId: Int = R.string.admob_interstitial_id,
        onAdLoaded: () -> Unit = {},
        onAdFailed: (LoadAdError) -> Unit = {}
    ) {
        if (!isInitialized || interstitialAd != null || isInterstitialLoading || sessionAdCount >= MAX_INTERSTITIALS_PER_SESSION) {
            return
        }

        isInterstitialLoading = true
        val adUnitId = context.getString(adUnitResId)
        val adRequest = AdRequest.Builder().build()

        InterstitialAd.load(
            context.applicationContext,
            adUnitId,
            adRequest,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    Log.d(TAG, "Interstitial ad loaded successfully.")
                    interstitialAd = ad
                    isInterstitialLoading = false
                    onAdLoaded()
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.e(TAG, "Interstitial ad failed to load: ${error.message}")
                    interstitialAd = null
                    isInterstitialLoading = false
                    onAdFailed(error)
                }
            }
        )
    }

    /**
     * Returns true if an Interstitial Ad is ready to show.
     */
    fun isInterstitialAdReady(): Boolean = interstitialAd != null

    /** Shows an ad only at a natural retest break; every skip or failure continues the requested action. */
    fun showInterstitialAd(
        activity: Activity,
        @StringRes adUnitResId: Int = R.string.admob_interstitial_id,
        useFrequencyCap: Boolean = true,
        onAdDismissed: () -> Unit = {}
    ) {
        var callbackDelivered = false
        fun continueOnce() {
            if (!callbackDelivered) {
                callbackDelivered = true
                onAdDismissed()
            }
        }

        if (activity.isFinishing || activity.isDestroyed || sessionAdCount >= MAX_INTERSTITIALS_PER_SESSION) {
            continueOnce()
            return
        }

        if (useFrequencyCap) {
            retestActionCount++
            val now = System.currentTimeMillis()
            val cooldownElapsed = lastInterstitialShownAt == 0L ||
                now - lastInterstitialShownAt >= MIN_INTERSTITIAL_INTERVAL_MS
            val shouldAttemptShow = retestActionCount % RETESTS_BETWEEN_ADS == 0 && cooldownElapsed
            if (!shouldAttemptShow) {
                Log.d(TAG, "Retest frequency cap applied; continuing without an ad.")
                if (interstitialAd == null) safelyLoadInterstitialAd(activity, adUnitResId)
                continueOnce()
                return
            }
        }

        val ad = interstitialAd
        if (ad != null) {
            ad.fullScreenContentCallback = object : FullScreenContentCallback() {
                override fun onAdDismissedFullScreenContent() {
                    Log.d(TAG, "Interstitial ad dismissed.")
                    interstitialAd = null
                    if (sessionAdCount < MAX_INTERSTITIALS_PER_SESSION) {
                        safelyLoadInterstitialAd(activity, adUnitResId)
                    }
                    continueOnce()
                }

                override fun onAdFailedToShowFullScreenContent(error: com.google.android.gms.ads.AdError) {
                    Log.e(TAG, "Interstitial ad failed to show: ${error.message}")
                    interstitialAd = null
                    if (sessionAdCount < MAX_INTERSTITIALS_PER_SESSION) {
                        safelyLoadInterstitialAd(activity, adUnitResId)
                    }
                    continueOnce()
                }

                override fun onAdShowedFullScreenContent() {
                    Log.d(TAG, "Interstitial ad showed full screen.")
                    sessionAdCount++
                    lastInterstitialShownAt = System.currentTimeMillis()
                }
            }
            try {
                ad.show(activity)
            } catch (error: Exception) {
                Log.e(TAG, "Interstitial ad could not be shown; continuing action.", error)
                interstitialAd = null
                if (sessionAdCount < MAX_INTERSTITIALS_PER_SESSION) {
                    safelyLoadInterstitialAd(activity, adUnitResId)
                }
                continueOnce()
            }
        } else {
            Log.d(TAG, "Interstitial ad is not ready yet. Preloading and continuing execution...")
            if (sessionAdCount < MAX_INTERSTITIALS_PER_SESSION) {
                safelyLoadInterstitialAd(activity, adUnitResId)
            }
            continueOnce()
        }
    }

    private fun safelyLoadInterstitialAd(activity: Activity, @StringRes adUnitResId: Int) {
        try {
            loadInterstitialAd(activity, adUnitResId)
        } catch (error: Exception) {
            Log.e(TAG, "Interstitial preload failed; requested action will continue.", error)
            interstitialAd = null
            isInterstitialLoading = false
        }
    }
}

/** One AdView per screen slot, kept for the whole activity so scrolling never requests a new ad. */
class BannerHolder(context: Context) {
    var isLoaded by mutableStateOf(false)
        private set

    val view: AdView? = try {
        AdView(context).apply {
            setAdSize(AdSize.BANNER)
            adUnitId = context.getString(R.string.admob_banner_id)
            adListener = object : AdListener() {
                override fun onAdLoaded() {
                    isLoaded = true
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.d("BannerAdView", "Banner failed: ${error.message}")
                }
            }
            loadAd(AdRequest.Builder().build())
        }
    } catch (e: Exception) {
        Log.e("BannerAdView", "Banner initialization failed", e)
        null
    }
}

val LocalBanners = staticCompositionLocalOf { mutableMapOf<String, BannerHolder>() }

/** Collapses to nothing until an ad has actually loaded. */
@Composable
fun BannerAdView(slot: String, modifier: Modifier = Modifier) {
    if (!AdManager.isReady) return
    val context = LocalContext.current
    val banners = LocalBanners.current
    val holder = remember(slot) { banners.getOrPut(slot) { BannerHolder(context) } }
    val bannerView = holder.view ?: return
    Box(
        modifier = modifier.fillMaxWidth().then(if (holder.isLoaded) Modifier.padding(vertical = 6.dp) else Modifier.height(0.dp)),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            modifier = Modifier.wrapContentSize(),
            factory = {
                (bannerView.parent as? ViewGroup)?.removeView(bannerView)
                bannerView
            },
        )
    }
}
