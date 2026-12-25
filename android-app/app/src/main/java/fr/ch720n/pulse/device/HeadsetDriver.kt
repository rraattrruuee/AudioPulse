package fr.ch720n.pulse.device

import android.bluetooth.BluetoothDevice
import android.content.Context
import fr.ch720n.pulse.model.AudioPriority
import fr.ch720n.pulse.model.ButtonTrigger
import fr.ch720n.pulse.model.EqPreset
import fr.ch720n.pulse.model.HeadsetState
import fr.ch720n.pulse.model.NcAmbToggleMode
import fr.ch720n.pulse.model.NoiseMode

interface HeadsetDriverCallbacks {
    fun onStatePatch(patch: (HeadsetState) -> HeadsetState)
    fun onLog(direction: String, summary: String, hex: String)
    fun onHardwareButton(trigger: ButtonTrigger, source: String)
    fun onRefreshSurfaces()
}

/**
 * Abstraction for any headset communication backend.
 * Implementations:
 *   - Sony Tandem v2 (RFCOMM)
 *   - Generic Bluetooth (A2DP/AVRCP + standard HFP battery + embedded EQ)
 * Future backends (e.g. Bose, Sennheiser, Samsung) only need to implement this interface
 * and register themselves with [HeadsetProfileRegistry.registerDriver].
 */
interface HeadsetDriver {
    val protocol: HeadsetProtocol
    fun connect(
        context: Context,
        device: BluetoothDevice,
        profile: HeadsetProfile,
        callbacks: HeadsetDriverCallbacks
    )
    fun disconnect(callbacks: HeadsetDriverCallbacks)
    fun refreshStatus() {}
    fun setNoiseMode(mode: NoiseMode, ambientLevel: Int, focusOnVoice: Boolean) {}
    fun setNcAmbToggleMode(mode: NcAmbToggleMode) {}
    fun setEqPreset(preset: EqPreset, bands: List<Int>, bass: Int) {}
    fun setAudioPriority(priority: AudioPriority) {}
}
