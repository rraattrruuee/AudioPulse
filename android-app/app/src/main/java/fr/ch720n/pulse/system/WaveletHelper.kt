package fr.ch720n.pulse.system

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.audiofx.AudioEffect
import android.net.Uri
import android.os.Build

object WaveletHelper {

    const val WAVELET_PACKAGE = "com.pittvandewitt.wavelet"

    fun isInstalled(context: Context): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    WAVELET_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(WAVELET_PACKAGE, 0)
            }
            true
        }.getOrDefault(false)
    }

    fun getLaunchIntent(context: Context): Intent? {
        return context.packageManager.getLaunchIntentForPackage(WAVELET_PACKAGE)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun openWaveletOrStore(context: Context): String {
        val launch = getLaunchIntent(context)
        if (launch != null) {
            return runCatching {
                context.startActivity(launch)
                "Wavelet ouvert"
            }.getOrElse { "Impossible d'ouvrir Wavelet" }
        }
        // Fallback: Play Store listing
        val storeIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("market://details?id=$WAVELET_PACKAGE")
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(storeIntent)
            "Ouverture de Wavelet sur le Play Store"
        }.getOrElse {
            val webIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://play.google.com/store/apps/details?id=$WAVELET_PACKAGE")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching {
                context.startActivity(webIntent)
                "Ouverture de Wavelet dans le navigateur"
            }.getOrElse { "Wavelet non installé" }
        }
    }

    fun openSystemEqualizer(context: Context) {
        val intent = Intent(AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL).apply {
            putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
            putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
            .onFailure { openWaveletOrStore(context) }
    }
}
