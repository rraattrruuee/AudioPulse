package fr.ch720n.pulse.system

import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.audiofx.AudioEffect
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import fr.ch720n.pulse.audio.EmbeddedEqEngine
import fr.ch720n.pulse.data.HeadsetRepository

class HeadsetForegroundService : Service() {

    private var dynamicReceiver: AutomationSystemReceiver? = null
    private var audioSessionReceiver: BroadcastReceiver? = null
    private var audioDeviceCallback: AudioDeviceCallback? = null
    private var mediaSessionManager: HeadsetMediaSessionManager? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        HeadsetRepository.init(this)
        AutomationEngine.init(this)
        EmbeddedEqEngine.init(this)
        mediaSessionManager = HeadsetMediaSessionManager(this).also { it.start() }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        dynamicReceiver = AutomationSystemReceiver()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(dynamicReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(dynamicReceiver, filter)
        }

        // Listen for per-app audio sessions (EXACTLY how Wavelet attaches DynamicsProcessing!)
        val audioFilter = IntentFilter().apply {
            addAction(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
            addAction(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
        }
        audioSessionReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                val sid = intent.getIntExtra(AudioEffect.EXTRA_AUDIO_SESSION, -1)
                val pkg = intent.getStringExtra(AudioEffect.EXTRA_PACKAGE_NAME).orEmpty()
                if (intent.action == AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION) {
                    EmbeddedEqEngine.onAudioSessionOpened(sid, pkg)
                } else if (intent.action == AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION) {
                    EmbeddedEqEngine.onAudioSessionClosed(sid)
                }
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(audioSessionReceiver, audioFilter, Context.RECEIVER_EXPORTED)
        } else {
            registerReceiver(audioSessionReceiver, audioFilter)
        }

        // Gate EmbeddedEqEngine automatically to WH-CH720N audio output only
        val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        audioDeviceCallback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                EmbeddedEqEngine.onHeadsetOutputChanged()
            }
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                EmbeddedEqEngine.onHeadsetOutputChanged()
            }
        }
        audioDeviceCallback?.let {
            am?.registerAudioDeviceCallback(it, Handler(Looper.getMainLooper()))
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = HeadsetNotificationHelper.buildNotification(this, HeadsetRepository.state.value)
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    HeadsetNotificationHelper.NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
                )
            } else {
                startForeground(HeadsetNotificationHelper.NOTIFICATION_ID, notification)
            }
        }
        AutomationEngine.refreshLocationTracking()
        EmbeddedEqEngine.ensureAttachedAndApply()
        mediaSessionManager?.start()
        if (intent?.getBooleanExtra(EXTRA_AUTO_CONNECT, true) == true) {
            HeadsetRepository.connect()
        }
        return START_STICKY
    }

    override fun onDestroy() {
        mediaSessionManager?.release()
        mediaSessionManager = null
        EmbeddedEqEngine.release()
        dynamicReceiver?.let { runCatching { unregisterReceiver(it) } }
        dynamicReceiver = null
        audioSessionReceiver?.let { runCatching { unregisterReceiver(it) } }
        audioSessionReceiver = null
        audioDeviceCallback?.let { cb ->
            val am = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            runCatching { am?.unregisterAudioDeviceCallback(cb) }
        }
        audioDeviceCallback = null
        super.onDestroy()
    }

    companion object {
        private const val EXTRA_AUTO_CONNECT = "auto_connect"

        fun start(context: Context, autoConnect: Boolean = true) {
            val intent = Intent(context, HeadsetForegroundService::class.java)
                .putExtra(EXTRA_AUTO_CONNECT, autoConnect)
            runCatching {
                context.startForegroundService(intent)
            }
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, HeadsetForegroundService::class.java))
        }
    }
}
