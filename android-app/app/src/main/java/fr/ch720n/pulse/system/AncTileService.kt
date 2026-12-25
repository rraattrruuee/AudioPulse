package fr.ch720n.pulse.system

import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import fr.ch720n.pulse.data.HeadsetRepository
import fr.ch720n.pulse.model.ConnectionStatus
import fr.ch720n.pulse.model.NoiseMode

class AncTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        HeadsetRepository.init(this)
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        HeadsetRepository.init(this)
        val st = HeadsetRepository.state.value
        if (st.connectionStatus != ConnectionStatus.CONNECTED && !st.isDemoMode) {
            HeadsetForegroundService.start(this, autoConnect = true)
        } else {
            HeadsetRepository.cycleNoiseMode()
        }
        updateTile()
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        val st = HeadsetRepository.state.value
        val shortName = st.deviceName.take(10).trim().ifBlank { "Pulse" }
        tile.label = if (st.profileCapabilities.supportsAnc) {
            "$shortName ${st.noiseMode.shortLabel}"
        } else {
            "AudioPulse"
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when (st.connectionStatus) {
                ConnectionStatus.CONNECTED -> {
                    val bat = st.batteryPercent?.let { " • $it%" } ?: ""
                    st.noiseMode.label + bat
                }
                else -> "Hors ligne • Appuyer"
            }
        }
        tile.state = when {
            st.connectionStatus != ConnectionStatus.CONNECTED -> Tile.STATE_INACTIVE
            st.noiseMode == NoiseMode.OFF -> Tile.STATE_INACTIVE
            else -> Tile.STATE_ACTIVE
        }
        tile.updateTile()
    }

    companion object {
        fun requestTileUpdate(context: Context) {
            runCatching {
                requestListeningState(context, ComponentName(context, AncTileService::class.java))
            }
        }
    }
}
