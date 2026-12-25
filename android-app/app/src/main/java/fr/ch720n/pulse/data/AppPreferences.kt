package fr.ch720n.pulse.data

import android.content.Context
import fr.ch720n.pulse.model.AndroidActionType
import fr.ch720n.pulse.model.ButtonMapping
import fr.ch720n.pulse.model.ButtonTrigger
import fr.ch720n.pulse.model.NoiseMode

class AppPreferences(context: Context) {
    private val prefs = context.getSharedPreferences("ch720n_pulse_prefs", Context.MODE_PRIVATE)

    var notificationEnabled: Boolean
        get() = prefs.getBoolean("notif_enabled", true)
        set(value) = prefs.edit().putBoolean("notif_enabled", value).apply()

    var autoConnectEnabled: Boolean
        get() = prefs.getBoolean("auto_connect", true)
        set(value) = prefs.edit().putBoolean("auto_connect", value).apply()

    var triggerActionOnButtonPress: Boolean
        get() = prefs.getBoolean("trigger_on_btn", true)
        set(value) = prefs.edit().putBoolean("trigger_on_btn", value).apply()

    var useWaveletEq: Boolean
        get() = prefs.getBoolean("use_wavelet_eq", true)
        set(value) = prefs.edit().putBoolean("use_wavelet_eq", value).apply()

    var lastAmbientLevel: Int
        get() = prefs.getInt("ambient_level", 15).coerceIn(0, 20)
        set(value) = prefs.edit().putInt("ambient_level", value.coerceIn(0, 20)).apply()

    var lastFocusOnVoice: Boolean
        get() = prefs.getBoolean("focus_voice", false)
        set(value) = prefs.edit().putBoolean("focus_voice", value).apply()

    var lastNoiseMode: NoiseMode
        get() = runCatching {
            NoiseMode.valueOf(prefs.getString("last_mode", NoiseMode.ANC.name) ?: NoiseMode.ANC.name)
        }.getOrDefault(NoiseMode.ANC)
        set(value) = prefs.edit().putString("last_mode", value.name).apply()

    var lastDeviceAddress: String
        get() = prefs.getString("last_mac", "") ?: ""
        set(value) = prefs.edit().putString("last_mac", value).apply()

    var preferredHeadsetAddress: String
        get() = prefs.getString("preferred_headset_mac", null) ?: lastDeviceAddress
        set(value) = prefs.edit().putString("preferred_headset_mac", value).apply()

    fun loadMappings(): Map<ButtonTrigger, ButtonMapping> {
        return ButtonTrigger.entries.associateWith { trigger ->
            val prefix = "map_${trigger.id}_"
            val actionId = prefs.getString("${prefix}action", AndroidActionType.NONE.id)
            val actionType = AndroidActionType.entries.firstOrNull { it.id == actionId }
                ?: AndroidActionType.NONE
            ButtonMapping(
                trigger = trigger,
                actionType = actionType,
                targetPackage = prefs.getString("${prefix}pkg", "") ?: "",
                targetLabel = prefs.getString("${prefix}label", "") ?: "",
                customUri = prefs.getString("${prefix}uri", "") ?: ""
            )
        }
    }

    fun saveMapping(mapping: ButtonMapping) {
        val prefix = "map_${mapping.trigger.id}_"
        prefs.edit()
            .putString("${prefix}action", mapping.actionType.id)
            .putString("${prefix}pkg", mapping.targetPackage)
            .putString("${prefix}label", mapping.targetLabel)
            .putString("${prefix}uri", mapping.customUri)
            .apply()
    }
}
