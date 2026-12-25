package com.aroet.netspeed.service

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

object ServiceController {
    fun start(context: Context) {
        try {
            ContextCompat.startForegroundService(context, Intent(context, SpeedService::class.java))
        } catch (_: Exception) {
            // Starting a foreground service from the background can be refused by the OS.
            // The meter is restarted the next time the app is opened.
        }
    }

    fun stop(context: Context) {
        context.stopService(Intent(context, SpeedService::class.java))
    }
}
