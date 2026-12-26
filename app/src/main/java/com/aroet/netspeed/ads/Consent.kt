package com.aroet.netspeed.ads

import android.app.Activity
import android.util.Log
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.UserMessagingPlatform

/** Google UMP consent (required for EEA, UK and Switzerland) before any ad is requested. */
object Consent {
    fun gather(activity: Activity) {
        try {
            val info = UserMessagingPlatform.getConsentInformation(activity)
            fun startAdsIfAllowed() {
                try {
                    if (info.canRequestAds()) {
                        val app = activity.applicationContext
                        AdManager.initialize(app) { AdManager.loadInterstitialAd(app) }
                    }
                } catch (e: Exception) {
                    Log.w("Consent", "AdMob initialization error", e)
                }
            }
            info.requestConsentInfoUpdate(
                activity,
                ConsentRequestParameters.Builder().build(),
                {
                    try {
                        UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                            if (error != null) Log.w("Consent", error.message)
                            startAdsIfAllowed()
                        }
                    } catch (e: Exception) {
                        Log.w("Consent", "Consent form error", e)
                        startAdsIfAllowed()
                    }
                },
                { error ->
                    Log.w("Consent", error.message)
                    startAdsIfAllowed()
                },
            )
            // Consent from an earlier session is usable right away.
            startAdsIfAllowed()
        } catch (e: Exception) {
            Log.w("Consent", "UMP consent gathering failed", e)
        }
    }

    fun privacyOptionsRequired(activity: Activity): Boolean =
        UserMessagingPlatform.getConsentInformation(activity).privacyOptionsRequirementStatus ==
            ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED

    fun showPrivacyOptions(activity: Activity) {
        UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
            if (error != null) Log.w("Consent", error.message)
        }
    }
}
