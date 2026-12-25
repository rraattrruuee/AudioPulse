package fr.ch720n.pulse.system

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import fr.ch720n.pulse.data.HeadsetRepository
import fr.ch720n.pulse.model.ButtonTrigger

/**
 * If invoked via VOICE_COMMAND, runs the user's mapped action AND shares gracefully
 * with Google Assistant so both remain usable together.
 */
class VoiceAssistProxyActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        HeadsetRepository.init(this)
        HeadsetRepository.triggerButtonAction(ButtonTrigger.VOICE_ASSISTANT, "Assistant partagé")
        // Also hand off to Google Assistant if installed
        val gsa = Intent(Intent.ACTION_ASSIST).apply {
            setPackage("com.google.android.googlequicksearchbox")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { startActivity(gsa) }
        finish()
    }
}
