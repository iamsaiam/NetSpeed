package com.aroet.netspeed.ads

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

    @Volatile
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
        MobileAds.initialize(context.applicationContext) { initializationStatus ->
            Log.d(TAG, "AdMob SDK initialized: $initializationStatus")
            isInitialized = true
            onInitialized()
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
        if (interstitialAd != null || isInterstitialLoading || sessionAdCount >= MAX_INTERSTITIALS_PER_SESSION) {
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

/**
 * Reusable Jetpack Compose Banner Ad View.
 * Displays a Banner Ad loaded from `strings.xml`.
 * Automatically collapses to 0.dp size if ad fails to load (due to no internet, AdGuard, DNS blocker, etc.)
 * so that no blank space or empty container is shown.
 */
@Composable
fun BannerAdView(
    modifier: Modifier = Modifier,
    @StringRes adUnitResId: Int = R.string.admob_banner_id,
    adSize: AdSize = AdSize.BANNER
) {
    var isAdLoaded by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val adView = remember(context, adUnitResId, adSize) {
        AdView(context).apply {
            setAdSize(adSize)
            adUnitId = context.getString(adUnitResId)
            adListener = object : AdListener() {
                override fun onAdLoaded() {
                    Log.d("BannerAdView", "Banner ad loaded successfully.")
                    isAdLoaded = true
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    Log.e("BannerAdView", "Banner ad failed to load: ${error.message}")
                    isAdLoaded = false
                }
            }
            loadAd(AdRequest.Builder().build())
        }
    }

    DisposableEffect(adView, lifecycleOwner) {
        val lifecycle = lifecycleOwner.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> adView.resume()
                Lifecycle.Event.ON_PAUSE -> adView.pause()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            adView.pause()
            adView.destroy()
        }
    }

    Box(
        modifier = if (isAdLoaded) {
            modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp)
        } else {
            Modifier.size(0.dp)
        },
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            modifier = Modifier.wrapContentSize(),
            factory = { adView },
        )
    }
}
