package fr.ch720n.pulse.system

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import fr.ch720n.pulse.data.HeadsetRepository

/**
 * Minimal key-event-only AccessibilityService (NO screen reading).
 * Intercepts WH-CH720N Bluetooth AVRCP button presses across all apps
 * and delegates 2x/3x multi-tap handling to [MultiTapDetector].
 */
class PulseMediaKeyService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        HeadsetRepository.init(this)
        Log.d(TAG, "PulseMediaKeyService connected")
        HeadsetRepository.reportAutomationEvent("Interception touches média (2×/3×) active")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Intentionally unused: we do NOT read any screen content.
    }

    override fun onInterrupt() {
        // No-op
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        val code = event.keyCode
        val action = event.action
        if (code != KeyEvent.KEYCODE_MEDIA_NEXT &&
            code != KeyEvent.KEYCODE_MEDIA_PREVIOUS &&
            code != KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE &&
            code != KeyEvent.KEYCODE_MEDIA_PLAY &&
            code != KeyEvent.KEYCODE_MEDIA_PAUSE &&
            code != KeyEvent.KEYCODE_HEADSETHOOK
        ) {
            return false
        }

        HeadsetRepository.init(this)
        Log.d(TAG, "KeyEvent action=$action keyCode=$code (${KeyEvent.keyCodeToString(code)})")

        val isPlayFamily = code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE ||
            code == KeyEvent.KEYCODE_MEDIA_PLAY ||
            code == KeyEvent.KEYCODE_MEDIA_PAUSE ||
            code == KeyEvent.KEYCODE_HEADSETHOOK

        if (action == KeyEvent.ACTION_DOWN) {
            if (isPlayFamily && (event.isLongPress || event.repeatCount > 0)) {
                return MultiTapDetector.onLongPress(this, code, "A11y")
            }
            return MultiTapDetector.onMediaKeyDown(
                context = this,
                keyCode = code,
                eventTimeMs = event.eventTime,
                source = "A11y",
                onUnmappedForward = { key -> HeadsetMediaSessionManager.forwardToOtherPlayer(this, key) }
            )
        } else if (action == KeyEvent.ACTION_UP) {
            if (isPlayFamily && (event.eventTime - event.downTime) >= 650L &&
                MultiTapDetector.isMapped(fr.ch720n.pulse.model.ButtonTrigger.VOICE_ASSISTANT)
            ) {
                return MultiTapDetector.onLongPress(this, code, "A11y")
            }
            if (isPlayFamily && MultiTapDetector.isMapped(fr.ch720n.pulse.model.ButtonTrigger.SINGLE_PLAY)) return true
            if (code == KeyEvent.KEYCODE_MEDIA_NEXT && MultiTapDetector.isTriggerOrHigherMapped(2)) return true
            if (code == KeyEvent.KEYCODE_MEDIA_PREVIOUS && MultiTapDetector.isTriggerOrHigherMapped(3)) return true
        }
        return false
    }

    companion object {
        private const val TAG = "CH720NPulse"

        fun isEnabled(context: Context): Boolean {
            val expected = "${context.packageName}/${PulseMediaKeyService::class.java.canonicalName}"
            val enabled = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            val splitter = TextUtils.SimpleStringSplitter(':')
            splitter.setString(enabled)
            while (splitter.hasNext()) {
                if (splitter.next().equals(expected, ignoreCase = true)) return true
            }
            return false
        }
    }
}
