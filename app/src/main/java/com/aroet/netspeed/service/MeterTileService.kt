package com.aroet.netspeed.service

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.aroet.netspeed.app

/** Quick Settings tile that switches the speed meter on and off. */
class MeterTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val enable = !app.settings.state.value.monitoring
        app.settings.update { it.copy(monitoring = enable) }
        if (enable) ServiceController.start(this) else ServiceController.stop(this)
        refreshTile()
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        tile.state = if (app.settings.state.value.monitoring) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.updateTile()
    }
}
