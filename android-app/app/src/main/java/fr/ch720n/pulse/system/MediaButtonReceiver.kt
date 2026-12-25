package fr.ch720n.pulse.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import android.view.KeyEvent
import fr.ch720n.pulse.data.HeadsetRepository

/**
 * Fallback receiver for ACTION_MEDIA_BUTTON when no other media app consumes AVRCP keys.
 * Delegates 2x/3x multi-tap handling to [MultiTapDetector].
 */
class MediaButtonReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MEDIA_BUTTON) return
        val event: KeyEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
        } ?: return

        if (event.action != KeyEvent.ACTION_DOWN) return
        HeadsetRepository.init(context)
        Log.d("CH720NPulse", "MediaButtonReceiver keyCode=${event.keyCode} (${KeyEvent.keyCodeToString(event.keyCode)})")

        val consumed = MultiTapDetector.onMediaKeyDown(
            context = context,
            keyCode = event.keyCode,
            eventTimeMs = event.eventTime,
            source = "MEDIA_BTN",
            onUnmappedForward = { key -> HeadsetMediaSessionManager.forwardToOtherPlayer(context, key) }
        )
        if (consumed && isOrderedBroadcast) abortBroadcast()
    }
}
