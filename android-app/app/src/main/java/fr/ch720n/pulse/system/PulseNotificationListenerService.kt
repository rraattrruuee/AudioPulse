package fr.ch720n.pulse.system

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import java.lang.ref.WeakReference

class PulseNotificationListenerService : NotificationListenerService() {

    override fun onCreate() {
        super.onCreate()
        instanceRef = WeakReference(this)
        AutomationEngine.init(this)
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        instanceRef = WeakReference(this)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        if (instanceRef?.get() === this) instanceRef = null
    }

    override fun onDestroy() {
        if (instanceRef?.get() === this) instanceRef = null
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val n = sbn?.notification ?: return
        val pkg = sbn.packageName ?: return
        val extras = n.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        AutomationEngine.init(this)
        AutomationEngine.onNotificationPosted(pkg, title, text)
    }

    companion object {
        private const val TAG = "CH720NPulse"
        @Volatile
        private var instanceRef: WeakReference<PulseNotificationListenerService>? = null

        fun findLikeActionTitle(packageName: String): String? {
            val svc = instanceRef?.get() ?: return null
            val action = findLikeAction(svc, packageName) ?: return null
            return action.title?.toString()
        }

        fun triggerLikeAction(packageName: String): String? {
            val svc = instanceRef?.get() ?: return null
            val action = findLikeAction(svc, packageName) ?: return null
            val pi = action.actionIntent ?: return null
            return runCatching {
                pi.send()
                action.title?.toString().orEmpty().ifBlank { "Like" }
            }.onFailure {
                Log.w(TAG, "Notification like action send failed for $packageName: ${it.message}")
            }.getOrNull()
        }

        private fun findLikeAction(
            svc: NotificationListenerService,
            packageName: String
        ): Notification.Action? {
            val notifications = runCatching { svc.activeNotifications }.getOrNull() ?: return null
            val target = notifications.firstOrNull { sbn ->
                sbn.packageName == packageName &&
                    sbn.notification.extras?.containsKey(Notification.EXTRA_MEDIA_SESSION) == true
            } ?: notifications.firstOrNull { it.packageName == packageName } ?: return null

            return target.notification.actions?.firstOrNull { act ->
                val title = act.title?.toString()?.lowercase().orEmpty()
                ButtonActionDispatcher.isLikeKeyword(title)
            }
        }
    }
}
