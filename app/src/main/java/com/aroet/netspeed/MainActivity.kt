package com.aroet.netspeed

import com.aroet.netspeed.ads.Consent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.aroet.netspeed.service.ServiceController
import com.aroet.netspeed.ui.InetSpeedRoot

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { InetSpeedRoot(viewModel) }
        Consent.gather(this)
    }

    override fun onStart() {
        super.onStart()
        // Listen for network changes only while the app is visible.
        app.networkRepository.start()
        // Bring the meter back if the system stopped it while the app was away.
        if (viewModel.settings.value.monitoring) ServiceController.start(this)
        viewModel.onAppVisible()
    }

    override fun onStop() {
        app.networkRepository.stop()
        super.onStop()
    }
}
