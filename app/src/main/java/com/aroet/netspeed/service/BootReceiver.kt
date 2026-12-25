package com.aroet.netspeed.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.aroet.netspeed.app

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val settings = context.app.settings.state.value
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON" ->
                if (settings.monitoring && settings.startOnBoot) ServiceController.start(context)

            Intent.ACTION_MY_PACKAGE_REPLACED ->
                if (settings.monitoring) ServiceController.start(context)
        }
    }
}
