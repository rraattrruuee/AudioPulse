package fr.ch720n.pulse.system

import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import fr.ch720n.pulse.data.AppPreferences
import fr.ch720n.pulse.data.HeadsetRepository
import fr.ch720n.pulse.device.HeadsetProfileRegistry

class BluetoothEventReceiver : BroadcastReceiver() {
    @SuppressLint("MissingPermission")
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = AppPreferences(context)
        if (!prefs.autoConnectEnabled) return
        HeadsetRepository.init(context)

        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED -> {
                if (prefs.notificationEnabled) {
                    HeadsetForegroundService.start(context, autoConnect = true)
                }
            }
            BluetoothDevice.ACTION_ACL_CONNECTED -> {
                val device = getDevice(intent) ?: return
                if (shouldHandleDevice(device, prefs)) {
                    HeadsetForegroundService.start(context, autoConnect = true)
                }
            }
            BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED -> {
                val state = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, BluetoothProfile.STATE_DISCONNECTED)
                val device = getDevice(intent) ?: return
                if (shouldHandleDevice(device, prefs)) {
                    if (state == BluetoothProfile.STATE_CONNECTED) {
                        HeadsetForegroundService.start(context, autoConnect = true)
                    } else if (state == BluetoothProfile.STATE_DISCONNECTED) {
                        val activeAddr = HeadsetRepository.state.value.deviceAddress
                        if (activeAddr.isBlank() || activeAddr.equals(device.address, ignoreCase = true)) {
                            HeadsetRepository.disconnect()
                        }
                    }
                }
            }
            BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                val device = getDevice(intent) ?: return
                val activeAddr = HeadsetRepository.state.value.deviceAddress
                if (activeAddr.isBlank() || activeAddr.equals(device.address, ignoreCase = true)) {
                    if (shouldHandleDevice(device, prefs)) {
                        HeadsetRepository.disconnect()
                    }
                }
            }
        }
    }

    private fun shouldHandleDevice(device: BluetoothDevice, prefs: AppPreferences): Boolean {
        val preferred = prefs.preferredHeadsetAddress
        if (preferred.isNotBlank() && device.address.equals(preferred, ignoreCase = true)) return true
        return HeadsetProfileRegistry.isAudioHeadset(device)
    }

    private fun getDevice(intent: Intent): BluetoothDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
    }
}
