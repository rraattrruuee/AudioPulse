package fr.ch720n.pulse.system

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import fr.ch720n.pulse.data.HeadsetRepository
import fr.ch720n.pulse.model.EqPreset
import fr.ch720n.pulse.model.NoiseMode
import fr.ch720n.pulse.model.PhoneEventKind

/**
 * Listens for Android ringer/DND changes, power/screen events,
 * and external automation broadcasts (Tasker / MacroDroid / ADB):
 *   adb shell am broadcast -a fr.ch720n.pulse.AUTOMATION --es mode anc
 */
class AutomationSystemReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        AutomationEngine.init(context)
        HeadsetRepository.init(context)

        when (intent.action) {
            AudioManager.RINGER_MODE_CHANGED_ACTION,
            NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED -> {
                AutomationEngine.onRingerOrDndChanged()
            }
            Intent.ACTION_POWER_CONNECTED -> AutomationEngine.onPhoneEvent(PhoneEventKind.POWER_CONNECTED)
            Intent.ACTION_POWER_DISCONNECTED -> AutomationEngine.onPhoneEvent(PhoneEventKind.POWER_DISCONNECTED)
            Intent.ACTION_SCREEN_OFF -> AutomationEngine.onPhoneEvent(PhoneEventKind.SCREEN_OFF)
            Intent.ACTION_SCREEN_ON -> AutomationEngine.onPhoneEvent(PhoneEventKind.SCREEN_ON)
            ACTION_EXTERNAL_AUTOMATION -> {
                intent.getStringExtra("mode")?.lowercase()?.let { mode ->
                    when (mode) {
                        "anc" -> HeadsetRepository.setNoiseMode(NoiseMode.ANC, fromUserUi = true)
                        "ambient", "asm" -> HeadsetRepository.setNoiseMode(NoiseMode.AMBIENT, fromUserUi = true)
                        "off" -> HeadsetRepository.setNoiseMode(NoiseMode.OFF, fromUserUi = true)
                    }
                }
                if (intent.hasExtra("ambient_level")) {
                    HeadsetRepository.setAmbientLevel(intent.getIntExtra("ambient_level", 15))
                }
                intent.getStringExtra("eq")?.lowercase()?.let { eq ->
                    when (eq) {
                        "off" -> HeadsetRepository.setEqPreset(EqPreset.OFF)
                        "bass", "bass_boost" -> HeadsetRepository.setEqPreset(EqPreset.BASS_BOOST)
                        "vocal" -> HeadsetRepository.setEqPreset(EqPreset.VOCAL)
                        "custom" -> HeadsetRepository.setEqPreset(EqPreset.CUSTOM)
                    }
                }
            }
        }
    }

    companion object {
        const val ACTION_EXTERNAL_AUTOMATION = "fr.ch720n.pulse.AUTOMATION"
    }
}
