package fr.ch720n.pulse.system

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import fr.ch720n.pulse.MainActivity
import fr.ch720n.pulse.R
import fr.ch720n.pulse.model.ConnectionStatus
import fr.ch720n.pulse.model.HeadsetState
import fr.ch720n.pulse.model.NoiseMode

object HeadsetNotificationHelper {

    const val CHANNEL_ID = "ch720n_instant_controls"
    const val NOTIFICATION_ID = 7201

    const val ACTION_SET_ANC = "fr.ch720n.pulse.ACTION_SET_ANC"
    const val ACTION_SET_AMBIENT = "fr.ch720n.pulse.ACTION_SET_AMBIENT"
    const val ACTION_SET_OFF = "fr.ch720n.pulse.ACTION_SET_OFF"
    const val ACTION_CYCLE_EQ = "fr.ch720n.pulse.ACTION_CYCLE_EQ"
    const val ACTION_RECONNECT = "fr.ch720n.pulse.ACTION_RECONNECT"

    fun ensureChannel(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = context.getString(R.string.notif_channel_desc)
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(channel)
    }

    fun buildNotification(context: Context, state: HeadsetState): Notification {
        ensureChannel(context)
        val openAppIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val protoLabel = if (state.activeProtocol == fr.ch720n.pulse.device.HeadsetProtocol.SONY_TANDEM_V2) {
            "Tandem v2"
        } else {
            "Bluetooth"
        }
        val titleText = "${state.deviceName} • ${
            if (state.connectionStatus == ConnectionStatus.CONNECTED) "$protoLabel • Connecté"
            else "Déconnecté"
        }"
        val statusText = when (state.connectionStatus) {
            ConnectionStatus.CONNECTED -> {
                val bat = state.batteryPercent?.let { "Batterie $it %" } ?: "Batterie —"
                val modePart = if (state.profileCapabilities.supportsAnc) " • Actif : ${state.noiseMode.label}" else ""
                "$bat • ${state.codecLabel}$modePart"
            }
            else -> state.connectionStatus.label
        }
        val rttBadge = state.rttMs?.let { "RFCOMM $it ms" }
            ?: state.batteryPercent?.let { "$it %" }
            ?: "—"

        val remoteViews = RemoteViews(context.packageName, R.layout.notification_ch720n).apply {
            setTextViewText(R.id.notif_title, titleText)
            setTextViewText(R.id.notif_subtitle, statusText)
            setTextViewText(R.id.notif_badge, rttBadge)

            setOnClickPendingIntent(R.id.btn_anc, actionPi(context, ACTION_SET_ANC, 1))
            setOnClickPendingIntent(R.id.btn_ambient, actionPi(context, ACTION_SET_AMBIENT, 2))
            setOnClickPendingIntent(R.id.btn_off, actionPi(context, ACTION_SET_OFF, 3))
            setOnClickPendingIntent(R.id.btn_eq, actionPi(context, ACTION_CYCLE_EQ, 4))
            val eqState = fr.ch720n.pulse.audio.EmbeddedEqEngine.state.value
            setTextViewText(
                R.id.btn_eq,
                if (state.useWaveletEq) {
                    if (eqState.enabled) "EQ ${eqState.activePreset.label.take(8)}" else "EQ Off"
                } else {
                    "EQ ${state.eqPreset.label}"
                }
            )

            setInt(
                R.id.btn_anc,
                "setBackgroundResource",
                if (state.noiseMode == NoiseMode.ANC) R.drawable.bg_notif_chip_active else R.drawable.bg_notif_chip
            )
            setTextColor(
                R.id.btn_anc,
                if (state.noiseMode == NoiseMode.ANC) 0xFF002E69.toInt() else 0xFFE1E2EB.toInt()
            )
            setInt(
                R.id.btn_ambient,
                "setBackgroundResource",
                if (state.noiseMode == NoiseMode.AMBIENT) R.drawable.bg_notif_chip_active else R.drawable.bg_notif_chip
            )
            setTextColor(
                R.id.btn_ambient,
                if (state.noiseMode == NoiseMode.AMBIENT) 0xFF002E69.toInt() else 0xFFE1E2EB.toInt()
            )
            setInt(
                R.id.btn_off,
                "setBackgroundResource",
                if (state.noiseMode == NoiseMode.OFF) R.drawable.bg_notif_chip_active else R.drawable.bg_notif_chip
            )
            setTextColor(
                R.id.btn_off,
                if (state.noiseMode == NoiseMode.OFF) 0xFF002E69.toInt() else 0xFFE1E2EB.toInt()
            )
        }

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_tile_anc)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(openAppIntent)
            .setCustomContentView(remoteViews)
            .setCustomBigContentView(remoteViews)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .build()
    }

    fun updateIfActive(context: Context, state: HeadsetState) {
        if (!state.notificationEnabled) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        runCatching {
            nm.notify(NOTIFICATION_ID, buildNotification(context, state))
        }
    }

    private fun actionPi(context: Context, action: String, reqCode: Int): PendingIntent {
        val intent = Intent(context, HeadsetActionReceiver::class.java).apply {
            this.action = action
        }
        return PendingIntent.getBroadcast(
            context,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
