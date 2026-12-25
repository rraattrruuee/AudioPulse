package fr.ch720n.pulse.device

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.content.Context
import fr.ch720n.pulse.model.ConnectionStatus
import fr.ch720n.pulse.model.DeviceCapabilities

/**
 * Universal fallback driver for ANY Bluetooth headset / earbuds (non-Sony or without Tandem v2).
 * Provides:
 *   - Instant connection state tracking (no RFCOMM error)
 *   - Standard Bluetooth battery level read via safe reflection on BluetoothDevice.getBatteryLevel()
 *   - Full support for embedded 10-band Wavelet-style EQ, 2x/3x buttons, Like track, and automations
 */
class GenericBluetoothDriver : HeadsetDriver {
    override val protocol: HeadsetProtocol = HeadsetProtocol.GENERIC_BLUETOOTH

    private var activeDevice: BluetoothDevice? = null
    private var callbacksRef: HeadsetDriverCallbacks? = null

    @SuppressLint("MissingPermission")
    override fun connect(
        context: Context,
        device: BluetoothDevice,
        profile: HeadsetProfile,
        callbacks: HeadsetDriverCallbacks
    ) {
        activeDevice = device
        callbacksRef = callbacks
        val name = runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: profile.displayName
        val battery = readStandardBatteryLevel(device)

        callbacks.onStatePatch {
            it.copy(
                connectionStatus = ConnectionStatus.CONNECTED,
                deviceName = name,
                deviceAddress = device.address,
                batteryPercent = battery,
                codecLabel = "A2DP",
                upscalingLabel = "—",
                rttMs = null,
                isDemoMode = false,
                activeProfileId = profile.id,
                activeProtocol = profile.protocol,
                profileCapabilities = profile.capabilities,
                capabilities = DeviceCapabilities(
                    protocolVersion = "Bluetooth standard",
                    modelName = name,
                    firmwareVersion = "—",
                    supportsEq = false,
                    supportsAssignable = false
                ),
                lastActionFeedback = "Connecté en mode universel ($name) — EQ & boutons actifs"
            )
        }
        callbacks.onLog("SYS", "Profil Bluetooth universel actif pour $name", device.address)
        callbacks.onRefreshSurfaces()
    }

    override fun refreshStatus() {
        val dev = activeDevice ?: return
        val cb = callbacksRef ?: return
        val battery = readStandardBatteryLevel(dev) ?: return
        cb.onStatePatch { it.copy(batteryPercent = battery) }
    }

    override fun disconnect(callbacks: HeadsetDriverCallbacks) {
        activeDevice = null
        callbacksRef = null
        callbacks.onStatePatch {
            it.copy(
                connectionStatus = ConnectionStatus.DISCONNECTED,
                isDemoMode = false,
                rttMs = null
            )
        }
        callbacks.onLog("SYS", "Profil Bluetooth universel déconnecté", "")
        callbacks.onRefreshSurfaces()
    }

    private fun readStandardBatteryLevel(device: BluetoothDevice): Int? {
        return runCatching {
            val method = device.javaClass.getMethod("getBatteryLevel")
            val level = method.invoke(device) as? Int
            if (level != null && level in 0..100) level else null
        }.getOrNull()
    }
}
