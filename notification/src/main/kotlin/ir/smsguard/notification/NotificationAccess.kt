package ir.smsguard.notification

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Notification listener permission and connection state. */
object NotificationAccess {
    private val _connected = MutableStateFlow(false)

    /** True while the system has the listener bound. */
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    internal fun setConnected(value: Boolean) {
        _connected.value = value
    }

    fun isGranted(context: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)

    fun component(context: Context) = ComponentName(context, SmsNotificationListener::class.java)

    /** Opens the listener settings page; on API 30+ directly the detail page of this app. */
    fun settingsIntent(context: Context): Intent {
        val intent = if (android.os.Build.VERSION.SDK_INT >= 30) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, component(context).flattenToString())
        } else {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        }
        return intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    fun fallbackSettingsIntent(): Intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** App info page, where "Allow restricted settings" lives for sideloaded apps on Android 13+. */
    fun appDetailsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", context.packageName, null))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Asks the system to rebind the listener after it was disconnected (API 24+). */
    fun requestRebind(context: Context) {
        if (isGranted(context)) {
            try {
                android.service.notification.NotificationListenerService.requestRebind(component(context))
            } catch (e: RuntimeException) {
                // Not allowed in the current state; the system will rebind on its own.
            }
        }
    }
}
