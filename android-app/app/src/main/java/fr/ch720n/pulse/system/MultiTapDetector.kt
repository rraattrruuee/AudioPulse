package fr.ch720n.pulse.system

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import fr.ch720n.pulse.data.HeadsetRepository
import fr.ch720n.pulse.model.AndroidActionType
import fr.ch720n.pulse.model.ButtonTrigger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Shared multi-tap detector supporting:
 *   - 1x Play/Pause (SINGLE_PLAY)
 *   - 2x Play/Pause (DOUBLE_PLAY / AVRCP NEXT)
 *   - 3x Play/Pause (TRIPLE_PLAY / AVRCP PREVIOUS)
 * Long press on Play/Pause is handled natively as the Voice Assistant trigger (VOICE_ASSISTANT).
 *
 * Cross-source dedup prevents double-counting when both AccessibilityService
 * and MediaSession observe the same key. Publishes [lastEventInfo] live to ButtonsScreen.
 */
object MultiTapDetector {

    private const val TAG = "CH720NPulse"
    private const val MULTI_TAP_WINDOW_MS = 550L
    private const val SAME_SOURCE_DEDUP_MS = 50L
    private const val CROSS_SOURCE_DEDUP_MS = 180L
    private const val LONG_PRESS_DEDUP_MS = 700L

    private val handler = Handler(Looper.getMainLooper())
    private val lock = Any()
    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.FRANCE)

    private val _lastEventInfo = MutableStateFlow("Aucune touche média reçue")
    val lastEventInfo: StateFlow<String> = _lastEventInfo.asStateFlow()

    private var accumulatedWeight = 0
    private var lastSource = ""
    private var lastKeyCode = -1
    private var lastRawKeyCode = -1
    private var lastKeyTimestampMs = 0L
    private var lastEventTimeMs = -1L
    private var lastLongPressMs = 0L
    private var pendingUnmappedCallback: ((Int) -> Unit)? = null

    private val dispatchRunnable = Runnable {
        val count: Int
        val source: String
        val rawKey: Int
        val unmappedCb: ((Int) -> Unit)?
        synchronized(lock) {
            count = accumulatedWeight
            source = lastSource
            rawKey = lastRawKeyCode
            unmappedCb = pendingUnmappedCallback
            accumulatedWeight = 0
            lastRawKeyCode = -1
            pendingUnmappedCallback = null
        }
        dispatch(count, source, rawKey, unmappedCb)
    }

    /**
     * Handles a long press on PLAY_PAUSE / PLAY / PAUSE / HEADSETHOOK by routing to
     * [ButtonTrigger.VOICE_ASSISTANT] (since on WH-CH720N & most headsets, long-press Play is the Assistant button).
     */
    fun onLongPress(context: Context, keyCode: Int, source: String): Boolean {
        HeadsetRepository.init(context)
        val now = SystemClock.uptimeMillis()
        synchronized(lock) {
            handler.removeCallbacks(dispatchRunnable)
            accumulatedWeight = 0
            lastRawKeyCode = -1
            pendingUnmappedCallback = null

            if (now - lastLongPressMs < LONG_PRESS_DEDUP_MS) {
                return isMapped(ButtonTrigger.VOICE_ASSISTANT)
            }
            lastLongPressMs = now
        }

        return if (isMapped(ButtonTrigger.VOICE_ASSISTANT)) {
            updateEventInfo("$source • APPUI LONG → ${ButtonTrigger.VOICE_ASSISTANT.title}")
            HeadsetRepository.triggerButtonAction(ButtonTrigger.VOICE_ASSISTANT, "$source • Appui long")
            true
        } else {
            updateEventInfo("$source • APPUI LONG (non assigné)")
            false
        }
    }

    /**
     * Handles a KeyEvent.ACTION_DOWN for PLAY_PAUSE, PLAY, PAUSE, HEADSETHOOK, NEXT or PREVIOUS.
     * Returns true if the event was consumed (mapped or held for a multi-tap sequence).
     */
    fun onMediaKeyDown(
        context: Context,
        keyCode: Int,
        eventTimeMs: Long,
        source: String,
        onUnmappedForward: ((Int) -> Unit)? = null
    ): Boolean {
        val weight = when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PLAY,
            KeyEvent.KEYCODE_MEDIA_PAUSE,
            KeyEvent.KEYCODE_HEADSETHOOK -> 1
            KeyEvent.KEYCODE_MEDIA_NEXT -> 2
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> 3
            else -> return false
        }

        HeadsetRepository.init(context)
        val maxMapped = maxConfiguredTap()
        val now = SystemClock.uptimeMillis()
        val keyShort = when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_NEXT -> "NEXT(+2)"
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> "PREV(+3)"
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> "PLAY_PAUSE(+1)"
            KeyEvent.KEYCODE_MEDIA_PLAY -> "PLAY(+1)"
            KeyEvent.KEYCODE_MEDIA_PAUSE -> "PAUSE(+1)"
            KeyEvent.KEYCODE_HEADSETHOOK -> "HOOK(+1)"
            else -> keyCode.toString()
        }

        if (maxMapped == 0) {
            updateEventInfo("$source • $keyShort (aucun raccourci assigné)")
            return false
        }

        synchronized(lock) {
            val deltaMs = now - lastKeyTimestampMs
            val isCrossSource = lastSource.isNotEmpty() && lastSource != source
            val dedupWindow = if (isCrossSource) CROSS_SOURCE_DEDUP_MS else SAME_SOURCE_DEDUP_MS
            val sameEvent = keyCode == lastKeyCode &&
                ((eventTimeMs > 0 && eventTimeMs == lastEventTimeMs) || (deltaMs in 0..dedupWindow))

            if (sameEvent) {
                Log.d(TAG, "MultiTap dedup ignored key=$keyShort from $source (prev=$lastSource, dt=${deltaMs}ms)")
                return isMapped(triggerForCount(weight))
            }

            lastKeyCode = keyCode
            lastEventTimeMs = eventTimeMs
            lastKeyTimestampMs = now

            // Fast path: 1x mapped and no higher taps configured -> fire immediately (0ms lag)
            if (accumulatedWeight == 0 && weight == 1 && maxMapped == 1) {
                return if (isMapped(ButtonTrigger.SINGLE_PLAY)) {
                    updateEventInfo("$source • $keyShort → 1×")
                    HeadsetRepository.triggerButtonAction(ButtonTrigger.SINGLE_PLAY, "$source (1×)")
                    true
                } else {
                    false
                }
            }

            // Fast path: single PLAY/PAUSE when 1x is NOT mapped and no burst is active
            if (accumulatedWeight == 0 && weight == 1 && !isMapped(ButtonTrigger.SINGLE_PLAY) && maxMapped < 2) {
                updateEventInfo("$source • $keyShort")
                return false
            }

            // Fast path: NEXT/PREV when no strictly higher tap is mapped -> fire immediately
            if (accumulatedWeight == 0 && weight >= 2 && maxMapped <= weight) {
                val trigger = triggerForCount(weight)
                return if (trigger != null && isMapped(trigger)) {
                    updateEventInfo("$source • $keyShort → ${weight}×")
                    HeadsetRepository.triggerButtonAction(trigger, "$source (${weight}×)")
                    true
                } else {
                    updateEventInfo("$source • $keyShort (non assigné)")
                    false
                }
            }

            accumulatedWeight += weight
            lastSource = source
            lastRawKeyCode = keyCode
            pendingUnmappedCallback = onUnmappedForward
            handler.removeCallbacks(dispatchRunnable)

            Log.d(TAG, "MultiTap accumulate $keyShort total=$accumulatedWeight/$maxMapped from $source")
            updateEventInfo("$source • $keyShort → cumul $accumulatedWeight/$maxMapped")

            if (accumulatedWeight >= maxMapped) {
                val finalCount = accumulatedWeight.coerceAtMost(3)
                val cb = pendingUnmappedCallback
                val rawKey = lastRawKeyCode
                accumulatedWeight = 0
                lastRawKeyCode = -1
                pendingUnmappedCallback = null
                dispatch(finalCount, source, rawKey, cb)
                return true
            }

            handler.postDelayed(dispatchRunnable, MULTI_TAP_WINDOW_MS)
            // Consume if the user mapped this tap count (so 1x won't leak Play/Pause while waiting)
            return (weight == 1 && isMapped(ButtonTrigger.SINGLE_PLAY)) || weight >= 2
        }
    }

    private fun dispatch(
        count: Int,
        source: String,
        rawKeyCode: Int,
        onUnmappedForward: ((Int) -> Unit)?
    ) {
        if (count < 1) return
        val clamped = count.coerceIn(1, 3)
        val trigger = triggerForCount(clamped)
        if (trigger != null && isMapped(trigger)) {
            updateEventInfo("$source • Déclenché ${clamped}× (${trigger.title})")
            HeadsetRepository.triggerButtonAction(trigger, "$source • ${clamped}×")
        } else if (rawKeyCode > 0) {
            updateEventInfo("$source • ${clamped}× non assigné → transféré")
            onUnmappedForward?.invoke(rawKeyCode)
        }
    }

    private fun updateEventInfo(msg: String) {
        val ts = timeFmt.format(Date())
        _lastEventInfo.value = "[$ts] $msg"
    }

    fun maxConfiguredTap(): Int {
        val mappings = HeadsetRepository.state.value.mappings
        return when {
            mappings[ButtonTrigger.TRIPLE_PLAY]?.isAssigned() == true -> 3
            mappings[ButtonTrigger.DOUBLE_PLAY]?.isAssigned() == true -> 2
            mappings[ButtonTrigger.SINGLE_PLAY]?.isAssigned() == true -> 1
            else -> 0
        }
    }

    fun isTriggerOrHigherMapped(minCount: Int): Boolean {
        return maxConfiguredTap() >= minCount
    }

    fun isMapped(trigger: ButtonTrigger?): Boolean {
        if (trigger == null) return false
        return HeadsetRepository.state.value.mappings[trigger]?.isAssigned() == true
    }

    private fun triggerForCount(count: Int): ButtonTrigger? = when (count) {
        1 -> ButtonTrigger.SINGLE_PLAY
        2 -> ButtonTrigger.DOUBLE_PLAY
        3 -> ButtonTrigger.TRIPLE_PLAY
        else -> null
    }

    private fun fr.ch720n.pulse.model.ButtonMapping.isAssigned(): Boolean =
        actionType != AndroidActionType.NONE
}
