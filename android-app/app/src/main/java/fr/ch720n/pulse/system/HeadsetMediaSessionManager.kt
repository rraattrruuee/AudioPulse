package fr.ch720n.pulse.system

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.session.MediaController
import android.media.session.MediaSession
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent

/**
 * Active MediaSession that stays on top of Android's MediaSessionStack whenever
 * any multi-tap mapping (2x/3x) is configured, so Bluetooth AVRCP keys (NEXT, PREV,
 * PLAY, PAUSE, PLAY_PAUSE, HEADSETHOOK) actually reach [MultiTapDetector] even while
 * another player like SimpMusic is actively playing and updating its position every 3s.
 *
 * Unmapped presses and single Play/Pause taps are forwarded instantaneously to the active player.
 * Google Assistant stays untouched as the system default voice_interaction_service.
 */
class HeadsetMediaSessionManager(private val context: Context) {

    private var mediaSession: MediaSession? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var msm: MediaSessionManager? = null
    private var activeSessionsListener: MediaSessionManager.OnActiveSessionsChangedListener? = null
    private val observedControllers = mutableMapOf<String, Pair<MediaController, MediaController.Callback>>()
    private var lastReassertMs = 0L
    private var fakePos = 0L

    private val reassertRunnable = Runnable {
        reassertTopSession(withAudioPulse = false)
    }

    fun start() {
        activeInstance = this
        if (mediaSession != null) return
        val session = MediaSession(context, "CH720NPulseSession").apply {
            setFlags(
                MediaSession.FLAG_HANDLES_MEDIA_BUTTONS or
                    MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS
            )
            setCallback(object : MediaSession.Callback() {
                override fun onMediaButtonEvent(mediaButtonIntent: Intent): Boolean {
                    val event: KeyEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
                    } else {
                        @Suppress("DEPRECATION")
                        mediaButtonIntent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
                    } ?: return false

                    Log.d(TAG, "MediaSession onMediaButtonEvent action=${event.action} keyCode=${event.keyCode} (${KeyEvent.keyCodeToString(event.keyCode)})")
                    if (event.action != KeyEvent.ACTION_DOWN) return false

                    return when (event.keyCode) {
                        KeyEvent.KEYCODE_MEDIA_PREVIOUS,
                        KeyEvent.KEYCODE_MEDIA_NEXT,
                        KeyEvent.KEYCODE_HEADSETHOOK -> {
                            val consumed = MultiTapDetector.onMediaKeyDown(
                                context = context,
                                keyCode = event.keyCode,
                                eventTimeMs = event.eventTime,
                                source = "MediaSession",
                                onUnmappedForward = { key -> forwardToOtherPlayer(context, key) }
                            )
                            if (!consumed) forwardToOtherPlayer(context, event.keyCode)
                            true
                        }
                        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                        KeyEvent.KEYCODE_MEDIA_PLAY,
                        KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                            if (event.isLongPress || event.repeatCount > 0) {
                                MultiTapDetector.onLongPress(context, event.keyCode, "MediaSession")
                                return true
                            }
                            val consumed = MultiTapDetector.onMediaKeyDown(
                                context = context,
                                keyCode = event.keyCode,
                                eventTimeMs = event.eventTime,
                                source = "MediaSession",
                                onUnmappedForward = { key -> forwardToOtherPlayer(context, key) }
                            )
                            if (!consumed) forwardToOtherPlayer(context, event.keyCode)
                            true
                        }
                        else -> super.onMediaButtonEvent(mediaButtonIntent)
                    }
                }

                override fun onSkipToPrevious() {
                    Log.d(TAG, "MediaSession onSkipToPrevious")
                    val consumed = MultiTapDetector.onMediaKeyDown(
                        context = context,
                        keyCode = KeyEvent.KEYCODE_MEDIA_PREVIOUS,
                        eventTimeMs = -1L,
                        source = "onSkipToPrevious",
                        onUnmappedForward = { key -> forwardToOtherPlayer(context, key) }
                    )
                    if (!consumed) forwardToOtherPlayer(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
                }

                override fun onSkipToNext() {
                    Log.d(TAG, "MediaSession onSkipToNext")
                    val consumed = MultiTapDetector.onMediaKeyDown(
                        context = context,
                        keyCode = KeyEvent.KEYCODE_MEDIA_NEXT,
                        eventTimeMs = -1L,
                        source = "onSkipToNext",
                        onUnmappedForward = { key -> forwardToOtherPlayer(context, key) }
                    )
                    if (!consumed) forwardToOtherPlayer(context, KeyEvent.KEYCODE_MEDIA_NEXT)
                }

                override fun onPlay() {
                    MultiTapDetector.onMediaKeyDown(
                        context = context,
                        keyCode = KeyEvent.KEYCODE_MEDIA_PLAY,
                        eventTimeMs = -1L,
                        source = "onPlay"
                    )
                    forwardToOtherPlayer(context, KeyEvent.KEYCODE_MEDIA_PLAY)
                }

                override fun onPause() {
                    MultiTapDetector.onMediaKeyDown(
                        context = context,
                        keyCode = KeyEvent.KEYCODE_MEDIA_PAUSE,
                        eventTimeMs = -1L,
                        source = "onPause"
                    )
                    forwardToOtherPlayer(context, KeyEvent.KEYCODE_MEDIA_PAUSE)
                }
            })

            setMediaButtonReceiver(
                PendingIntent.getBroadcast(
                    context,
                    7202,
                    Intent(context, MediaButtonReceiver::class.java).setAction(Intent.ACTION_MEDIA_BUTTON),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            setPlaybackState(buildActivePlaybackState())
            isActive = true
        }
        mediaSession = session
        primeMediaButtonFocus()
        startKeepingTopSession()
        Log.d(TAG, "HeadsetMediaSessionManager started (isActive=true, keepTop=true)")
    }

    private fun buildActivePlaybackState(): PlaybackState {
        fakePos += 100L
        return PlaybackState.Builder()
            .setActions(
                PlaybackState.ACTION_PLAY or
                    PlaybackState.ACTION_PAUSE or
                    PlaybackState.ACTION_PLAY_PAUSE or
                    PlaybackState.ACTION_SKIP_TO_NEXT or
                    PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                    PlaybackState.ACTION_FAST_FORWARD or
                    PlaybackState.ACTION_REWIND
            )
            .setState(PlaybackState.STATE_PLAYING, fakePos, 1.0f, SystemClock.elapsedRealtime())
            .build()
    }

    /**
     * Watches other players' MediaSession state updates (e.g. SimpMusic pushes itself to
     * top every 3 seconds on position updates) and immediately re-asserts CH720NPulseSession
     * on top of MediaSessionStack using lightweight setPlaybackState (zero audio interruption).
     */
    private fun startKeepingTopSession() {
        runCatching {
            val manager = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
            msm = manager
            val listenerComponent = ComponentName(context, PulseNotificationListenerService::class.java)
            val listener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
                syncObservedControllers(controllers.orEmpty())
                scheduleReassertIfNeeded("activeSessionsChanged")
            }
            activeSessionsListener = listener
            manager.addOnActiveSessionsChangedListener(listener, listenerComponent, mainHandler)
            syncObservedControllers(manager.getActiveSessions(listenerComponent))
        }.onFailure {
            Log.w(TAG, "Unable to watch active MediaSessions: ${it.message}")
        }
    }

    private fun syncObservedControllers(controllers: List<MediaController>) {
        val others = controllers.filter { it.packageName != context.packageName }
        val activePkgs = others.map { it.packageName }.toSet()

        // Remove stale observers
        val iter = observedControllers.entries.iterator()
        while (iter.hasNext()) {
            val (pkg, pair) = iter.next()
            if (pkg !in activePkgs) {
                runCatching { pair.first.unregisterCallback(pair.second) }
                iter.remove()
            }
        }

        // Observe active players so we reclaim top whenever they push themselves to top
        others.forEach { controller ->
            val pkg = controller.packageName
            if (observedControllers.containsKey(pkg)) return@forEach
            val cb = object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) {
                    if (state?.state == PlaybackState.STATE_PLAYING) {
                        scheduleReassertIfNeeded("playerState:$pkg")
                    }
                }
            }
            runCatching {
                controller.registerCallback(cb, mainHandler)
                observedControllers[pkg] = controller to cb
            }
        }
    }

    private fun scheduleReassertIfNeeded(reason: String) {
        if (MultiTapDetector.maxConfiguredTap() < 2) return
        val now = SystemClock.uptimeMillis()
        if (now - lastReassertMs < 400L) return
        mainHandler.removeCallbacks(reassertRunnable)
        mainHandler.postDelayed({
            Log.d(TAG, "Reasserting CH720NPulseSession top ($reason)")
            reassertTopSession(withAudioPulse = false)
        }, 80L)
    }

    private fun reassertTopSession(withAudioPulse: Boolean) {
        val session = mediaSession ?: return
        lastReassertMs = SystemClock.uptimeMillis()
        runCatching {
            session.isActive = true
            session.setPlaybackState(buildActivePlaybackState())
        }
        if (withAudioPulse) {
            primeMediaButtonFocus()
        }
    }

    /**
     * Plays an 80ms all-zero silent pulse on USAGE_MEDIA so Android 16 promotes
     * CH720NPulseSession to be the active Media Button Session and routes AVRCP keys here.
     */
    private fun primeMediaButtonFocus() {
        runCatching {
            val sr = 44100
            val samples = (sr * 0.08f).toInt()
            val silence = ShortArray(samples)
            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sr)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(samples * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            track.write(silence, 0, silence.size)
            track.play()
            Thread {
                runCatching { Thread.sleep(150); track.stop(); track.release() }
            }.start()
        }.onFailure {
            Log.w(TAG, "primeMediaButtonFocus error: ${it.message}")
        }
    }

    fun release() {
        mainHandler.removeCallbacksAndMessages(null)
        observedControllers.values.forEach { (controller, cb) ->
            runCatching { controller.unregisterCallback(cb) }
        }
        observedControllers.clear()
        activeSessionsListener?.let { l ->
            runCatching { msm?.removeOnActiveSessionsChangedListener(l) }
        }
        activeSessionsListener = null
        msm = null
        if (activeInstance === this) activeInstance = null
        runCatching {
            mediaSession?.isActive = false
            mediaSession?.release()
        }
        mediaSession = null
    }

    companion object {
        private const val TAG = "CH720NPulse"
        @Volatile
        private var activeInstance: HeadsetMediaSessionManager? = null

        fun reclaimMediaButtonFocus() {
            val inst = activeInstance ?: return
            inst.reassertTopSession(withAudioPulse = true)
            Log.d(TAG, "Reclaimed MediaSession focus on user request")
        }

        fun getActiveOtherPlayerName(context: Context): String? {
            return runCatching {
                val msm = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
                val listener = ComponentName(context, PulseNotificationListenerService::class.java)
                val others = msm.getActiveSessions(listener)
                    .filter { it.packageName != context.packageName }
                val target = others.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
                    ?: return null
                runCatching {
                    val ai = context.packageManager.getApplicationInfo(target.packageName, 0)
                    context.packageManager.getApplicationLabel(ai).toString()
                }.getOrDefault(target.packageName)
            }.getOrNull()
        }

        fun forwardToOtherPlayer(context: Context, keyCode: Int) {
            runCatching {
                val msm = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
                val listener = ComponentName(context, PulseNotificationListenerService::class.java)
                val others = msm.getActiveSessions(listener)
                    .filter { it.packageName != context.packageName }
                val target = others.firstOrNull {
                    it.playbackState?.state == PlaybackState.STATE_PLAYING
                } ?: others.firstOrNull()
                if (target != null) {
                    Log.d(TAG, "Forwarding $keyCode to ${target.packageName}")
                    target.dispatchMediaButtonEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
                    target.dispatchMediaButtonEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
                } else {
                    Log.d(TAG, "No other session found for $keyCode")
                }
            }.onFailure {
                Log.w(TAG, "Forward error: ${it.message}")
            }
        }
    }
}
