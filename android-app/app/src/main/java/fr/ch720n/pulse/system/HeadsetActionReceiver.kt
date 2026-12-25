package fr.ch720n.pulse.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import fr.ch720n.pulse.data.HeadsetRepository
import fr.ch720n.pulse.model.EqPreset
import fr.ch720n.pulse.model.NoiseMode

class HeadsetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        HeadsetRepository.init(context)
        when (intent.action) {
            HeadsetNotificationHelper.ACTION_SET_ANC -> HeadsetRepository.setNoiseMode(NoiseMode.ANC)
            HeadsetNotificationHelper.ACTION_SET_AMBIENT -> HeadsetRepository.setNoiseMode(NoiseMode.AMBIENT)
            HeadsetNotificationHelper.ACTION_SET_OFF -> HeadsetRepository.setNoiseMode(NoiseMode.OFF)
            HeadsetNotificationHelper.ACTION_CYCLE_EQ -> {
                if (HeadsetRepository.state.value.useWaveletEq) {
                    fr.ch720n.pulse.audio.EmbeddedEqEngine.init(context)
                    val cycle = listOf(
                        fr.ch720n.pulse.audio.EmbeddedEqPreset.FLAT,
                        fr.ch720n.pulse.audio.EmbeddedEqPreset.BASS,
                        fr.ch720n.pulse.audio.EmbeddedEqPreset.WARM,
                        fr.ch720n.pulse.audio.EmbeddedEqPreset.VOCAL,
                        fr.ch720n.pulse.audio.EmbeddedEqPreset.CINEMA
                    )
                    val cur = fr.ch720n.pulse.audio.EmbeddedEqEngine.state.value.activePreset
                    val next = cycle[(cycle.indexOf(cur) + 1) % cycle.size]
                    fr.ch720n.pulse.audio.EmbeddedEqEngine.selectPreset(next)
                    HeadsetNotificationHelper.updateIfActive(context, HeadsetRepository.state.value)
                } else {
                    val quickPresets = listOf(EqPreset.OFF, EqPreset.BASS_BOOST, EqPreset.VOCAL, EqPreset.CUSTOM)
                    val current = HeadsetRepository.state.value.eqPreset
                    val nextIdx = (quickPresets.indexOf(current) + 1) % quickPresets.size
                    HeadsetRepository.setEqPreset(quickPresets[nextIdx])
                }
            }
            HeadsetNotificationHelper.ACTION_RECONNECT -> HeadsetRepository.connect()
        }
    }
}
