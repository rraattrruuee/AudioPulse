package fr.ch720n.pulse

import android.app.Application
import fr.ch720n.pulse.audio.EmbeddedEqEngine
import fr.ch720n.pulse.data.HeadsetRepository
import fr.ch720n.pulse.system.AutomationEngine

class PulseApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        HeadsetRepository.init(this)
        AutomationEngine.init(this)
        EmbeddedEqEngine.init(this)
    }
}
