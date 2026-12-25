package com.aroet.netspeed

import android.app.Application
import android.content.Context
import com.aroet.netspeed.ads.AdManager
import com.aroet.netspeed.data.NetworkRepository
import com.aroet.netspeed.data.SettingsStore
import com.aroet.netspeed.data.UsageDb
import com.aroet.netspeed.data.UsageTracker

/** Holds the app-wide singletons shared by the UI, the foreground service, the widget and the tile. */
class InetSpeedApp : Application() {
    lateinit var settings: SettingsStore
        private set
    lateinit var usageDb: UsageDb
        private set
    lateinit var usageTracker: UsageTracker
        private set
    lateinit var networkRepository: NetworkRepository
        private set

    override fun onCreate() {
        super.onCreate()
        settings = SettingsStore(this)
        usageDb = UsageDb(this)
        usageTracker = UsageTracker(usageDb)
        networkRepository = NetworkRepository(this)

        // Initialize central AdManager and preload Interstitial Ad
        AdManager.initialize(this) {
            AdManager.loadInterstitialAd(this)
        }
    }
}

val Context.app: InetSpeedApp
    get() = applicationContext as InetSpeedApp
