package fr.ch720n.pulse.system

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.Rating
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import fr.ch720n.pulse.model.AndroidActionType
import fr.ch720n.pulse.model.ButtonMapping
import fr.ch720n.pulse.model.InstalledAppInfo

object ButtonActionDispatcher {

    @Volatile
    private var torchOn = false

    fun listLaunchableApps(context: Context): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        return resolveInfos
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                val label = info.loadLabel(pm).toString()
                InstalledAppInfo(pkg, label)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun execute(context: Context, mapping: ButtonMapping, onCycleNoise: (() -> Unit)? = null): String {
        return when (mapping.actionType) {
            AndroidActionType.NONE -> "Aucune action Android assignée"
            AndroidActionType.OPEN_APP -> openApp(context, mapping.targetPackage, mapping.targetLabel)
            AndroidActionType.FLASHLIGHT -> toggleFlashlight(context)
            AndroidActionType.TOGGLE_DND -> toggleDnd(context)
            AndroidActionType.MEDIA_PLAY_PAUSE -> dispatchPlayPause(context)
            AndroidActionType.LIKE_TRACK -> likeCurrentTrack(context)
            AndroidActionType.CYCLE_NOISE_MODE -> {
                onCycleNoise?.invoke()
                "Cycle ANC / Ambiant / Off exécuté"
            }
            AndroidActionType.TOGGLE_SILENT -> toggleRingerSilent(context)
            AndroidActionType.CUSTOM_URI -> launchUri(context, mapping.customUri)
        }
    }

    private fun openApp(context: Context, packageName: String, label: String): String {
        if (packageName.isBlank()) return "Aucune app sélectionnée"
        val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)
            ?: return "App introuvable ($packageName)"
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(launchIntent)
            "App ouverte : ${label.ifBlank { packageName }}"
        }.getOrElse { "Impossible d'ouvrir : ${it.message}" }
    }

    private fun toggleFlashlight(context: Context): String {
        return runCatching {
            val cm = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cm.cameraIdList.firstOrNull { id ->
                cm.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return "Aucun flash détecté"
            torchOn = !torchOn
            cm.setTorchMode(cameraId, torchOn)
            if (torchOn) "Lampe torche activée" else "Lampe torche éteinte"
        }.getOrElse { "Erreur lampe : ${it.message}" }
    }

    private fun toggleDnd(context: Context): String {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return "Autorisez l'accès Ne pas déranger"
        }
        val next = if (nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL) {
            NotificationManager.INTERRUPTION_FILTER_NONE
        } else {
            NotificationManager.INTERRUPTION_FILTER_ALL
        }
        nm.setInterruptionFilter(next)
        return if (next == NotificationManager.INTERRUPTION_FILTER_NONE) {
            "Ne pas déranger activé"
        } else {
            "Ne pas déranger désactivé"
        }
    }

    private fun dispatchPlayPause(context: Context): String {
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
        am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE))
        return "Lecture / Pause envoyé"
    }

    private fun toggleRingerSilent(context: Context): String {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (!nm.isNotificationPolicyAccessGranted) {
            val intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            return "Autorisez l'accès Ne pas déranger"
        }
        val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val next = if (am.ringerMode == AudioManager.RINGER_MODE_NORMAL) {
            AudioManager.RINGER_MODE_VIBRATE
        } else {
            AudioManager.RINGER_MODE_NORMAL
        }
        am.ringerMode = next
        return if (next == AudioManager.RINGER_MODE_VIBRATE) "Mode vibreur" else "Sonnerie normale"
    }

    private fun launchUri(context: Context, uriStr: String): String {
        if (uriStr.isBlank()) return "URI vide"
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(uriStr))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            "Intent lancé : $uriStr"
        }.getOrElse { "Intent invalide : ${it.message}" }
    }

    /**
     * Checks whether a lowercase custom action name/id or notification action title
     * represents a positive "Like / Favorite / Heart" toggle (excluding dislike).
     */
    fun isLikeKeyword(raw: String): Boolean {
        val text = raw.lowercase()
        if (text.contains("dislike") ||
            text.contains("thumb_down") ||
            text.contains("thumbs_down") ||
            text.contains("je n'aime pas")
        ) return false
        return text.contains("like") ||
            text.contains("j'aime") ||
            text.contains("favorite") ||
            text.contains("favourite") ||
            text.contains("favori") ||
            text.contains("heart") ||
            text.contains("cœur") ||
            text.contains("coeur") ||
            text.contains("thumb_up") ||
            text.contains("thumbs_up") ||
            text.contains("love") ||
            text.contains("save_track")
    }

    private fun appLabel(context: Context, packageName: String): String = runCatching {
        val ai = context.packageManager.getApplicationInfo(packageName, 0)
        context.packageManager.getApplicationLabel(ai).toString()
    }.getOrDefault(packageName)

    private fun findBestMediaController(context: Context): MediaController? {
        val msm = context.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
        val listener = ComponentName(context, PulseNotificationListenerService::class.java)
        val others = msm.getActiveSessions(listener)
            .filter { it.packageName != context.packageName }
        if (others.isEmpty()) return null
        return others.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: others.firstOrNull {
                val s = it.playbackState?.state
                s == PlaybackState.STATE_BUFFERING || s == PlaybackState.STATE_CONNECTING
            }
            ?: others.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PAUSED }
            ?: others.firstOrNull {
                it.ratingType != Rating.RATING_NONE ||
                    it.playbackState?.customActions?.any { a ->
                        isLikeKeyword(a.action) || isLikeKeyword(a.name?.toString().orEmpty())
                    } == true
            }
            ?: others.firstOrNull()
    }

    /**
     * Returns a short human-readable status describing how the currently active
     * Android media session supports liking a track (if any).
     */
    fun getLikeSupportSummary(context: Context): String {
        val controller = runCatching { findBestMediaController(context) }
            .getOrNull() ?: return "Aucun lecteur actif détecté"
        val app = appLabel(context, controller.packageName)
        val custom = controller.playbackState?.customActions?.firstOrNull { a ->
            isLikeKeyword(a.action) || isLikeKeyword(a.name?.toString().orEmpty())
        }
        if (custom != null) {
            return "Supporté sur $app (action « ${custom.name} »)"
        }
        if (controller.ratingType != Rating.RATING_NONE) {
            return "Supporté sur $app (API Rating Android)"
        }
        val notifTitle = PulseNotificationListenerService.findLikeActionTitle(controller.packageName)
        if (notifTitle != null) {
            return "Supporté sur $app (bouton notif « $notifTitle »)"
        }
        return "$app ne publie pas d'action Like Android"
    }

    /**
     * Likes (or toggles like on) the currently playing track via Android MediaSession:
     *   1. PlaybackState.CustomAction (SimpMusic, Spotify, Deezer, Media3...)
     *   2. MediaController Rating API (YouTube, YouTube Music...)
     *   3. Media notification action button fallback
     */
    private fun likeCurrentTrack(context: Context): String {
        val controller = try {
            findBestMediaController(context)
        } catch (_: SecurityException) {
            return "Autorisez l'accès aux notifications pour liker la musique"
        } catch (e: Exception) {
            return "Erreur MediaSession : ${e.message}"
        } ?: return "Aucune musique en cours de lecture"

        val app = appLabel(context, controller.packageName)
        val customActions = controller.playbackState?.customActions.orEmpty()
        Log.d(
            "CH720NPulse",
            "Like target=$app (${controller.packageName}) ratingType=${controller.ratingType} " +
                "customActions=${customActions.map { "${it.action}:${it.name}" }}"
        )

        // 1) PlaybackState.CustomAction (works on SimpMusic, Spotify, Media3, etc.)
        val likeCustom = customActions.firstOrNull { a ->
            isLikeKeyword(a.action) || isLikeKeyword(a.name?.toString().orEmpty())
        }
        if (likeCustom != null) {
            return runCatching {
                controller.transportControls.sendCustomAction(likeCustom, likeCustom.extras)
                "Like envoyé à $app (${likeCustom.name})"
            }.getOrElse { "Échec du Like sur $app : ${it.message}" }
        }

        // 2) Android Rating API (works on YouTube, YouTube Music, etc.)
        val ratingType = controller.ratingType
        if (ratingType != Rating.RATING_NONE) {
            val current = controller.metadata?.getRating(MediaMetadata.METADATA_KEY_USER_RATING)
            val (nextRating, feedback) = when (ratingType) {
                Rating.RATING_THUMB_UP_DOWN -> {
                    val alreadyUp = current?.isRated == true && current.isThumbUp
                    val target = !alreadyUp
                    Rating.newThumbRating(target) to if (target) "Musique likée sur $app" else "Like retiré sur $app"
                }
                Rating.RATING_HEART -> {
                    val alreadyHeart = current?.isRated == true && current.hasHeart()
                    val target = !alreadyHeart
                    Rating.newHeartRating(target) to if (target) "Cœur ajouté sur $app" else "Cœur retiré sur $app"
                }
                Rating.RATING_5_STARS -> Rating.newStarRating(ratingType, 5f) to "Notée 5★ sur $app"
                Rating.RATING_4_STARS -> Rating.newStarRating(ratingType, 4f) to "Notée 4★ sur $app"
                Rating.RATING_3_STARS -> Rating.newStarRating(ratingType, 3f) to "Notée 3★ sur $app"
                Rating.RATING_PERCENTAGE -> Rating.newPercentageRating(100f) to "Musique likée sur $app"
                else -> return "$app utilise un type de note non pris en charge ($ratingType)"
            }
            return runCatching {
                controller.transportControls.setRating(nextRating)
                feedback
            }.getOrElse { "Échec Rating sur $app : ${it.message}" }
        }

        // 3) Notification action button fallback
        val notifAction = PulseNotificationListenerService.triggerLikeAction(controller.packageName)
        if (notifAction != null) {
            return "Like envoyé via notification à $app ($notifAction)"
        }

        return "$app ne supporte pas le Like via Android"
    }
}
