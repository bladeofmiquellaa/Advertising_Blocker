package ir.smsguard.notification

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import dagger.hilt.android.AndroidEntryPoint
import ir.smsguard.domain.models.ProtectionMode
import ir.smsguard.domain.repositories.SettingsRepository
import ir.smsguard.domain.usecases.ApplyRetentionPolicyUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Event driven listener: no polling, no foreground service. Notifications of non-configured packages are
 * dropped before any parsing. Processing happens off the main thread, serialised through a channel.
 *
 * Note: dismissing a notification cannot undo the initial sound or vibration that the SMS app already
 * produced when posting it.
 */
@AndroidEntryPoint
class SmsNotificationListener : NotificationListenerService() {

    @Inject lateinit var processor: NotificationProcessor
    @Inject lateinit var settingsRepository: SettingsRepository
    @Inject lateinit var retention: ApplyRetentionPolicyUseCase

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val queue = Channel<ExtractedNotification>(capacity = 64)

    @Volatile private var monitored: Set<String> = emptySet()

    @Volatile private var mode: ProtectionMode = ProtectionMode.MONITOR

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            settingsRepository.settings.collectLatest {
                monitored = it.monitoredPackages
                mode = it.protectionMode
            }
        }
        scope.launch {
            for (item in queue) {
                try {
                    processor.process(item, ::isStillCurrent, ::dismiss)
                } catch (e: Exception) {
                    // Never log message content.
                    Log.w(TAG, "Processing failed: ${e.javaClass.simpleName}")
                }
                // The service is long lived: apply retention here too. The use case runs at most once a day.
                runRetention()
            }
        }
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        NotificationAccess.setConnected(true)
        processor.tracker.baseline = System.currentTimeMillis() - BASELINE_GRACE_MS
        // Notifications already on screen were received before (re)connection: remember them, do not process.
        try {
            activeNotifications?.forEach { sbn ->
                if (sbn.packageName in monitored) {
                    processor.tracker.markSeen(sbn.key, SmsNotificationExtractor.extractMessages(sbn.notification))
                }
            }
        } catch (e: RuntimeException) {
            Log.w(TAG, "Could not read active notifications")
        }
        scope.launch { runRetention() }
    }

    private suspend fun runRetention() {
        try {
            retention()
        } catch (e: Exception) {
            Log.w(TAG, "Retention failed: ${e.javaClass.simpleName}")
        }
    }

    /** True when the notification posted under the key still shows exactly the analysed messages. */
    private fun isStillCurrent(analysed: ExtractedNotification): Boolean = try {
        val current = getActiveNotifications(arrayOf(analysed.key))?.firstOrNull { it.key == analysed.key }
        current != null && SmsNotificationExtractor.extractMessages(current.notification) == analysed.messages
    } catch (e: RuntimeException) {
        Log.w(TAG, "Could not re-read notification: ${e.javaClass.simpleName}")
        false
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        NotificationAccess.setConnected(false)
        NotificationAccess.requestRebind(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?, rankingMap: RankingMap?) {
        if (sbn == null) return
        if (mode == ProtectionMode.DISABLED) return
        if (sbn.packageName !in monitored) return
        val extracted = try {
            SmsNotificationExtractor.extract(sbn)
        } catch (e: RuntimeException) {
            Log.w(TAG, "Extraction failed: ${e.javaClass.simpleName}")
            return
        }
        if (queue.trySend(extracted).isFailure) Log.w(TAG, "Queue full, notification skipped")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) = onNotificationPosted(sbn, null)

    override fun onNotificationRemoved(sbn: StatusBarNotification?, rankingMap: RankingMap?, reason: Int) {
        if (sbn != null && sbn.packageName in monitored && reason != REASON_LISTENER_CANCEL) {
            // The conversation was read or cleared; a future notification starts fresh (DB still deduplicates).
            processor.tracker.forget(sbn.key)
        }
    }

    private fun dismiss(key: String): Boolean = try {
        cancelNotification(key)
        true
    } catch (e: SecurityException) {
        Log.w(TAG, "Dismiss not permitted")
        false
    } catch (e: RuntimeException) {
        Log.w(TAG, "Dismiss failed: ${e.javaClass.simpleName}")
        false
    }

    override fun onDestroy() {
        NotificationAccess.setConnected(false)
        queue.close()
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "SmsGuardListener"

        /** Messages slightly older than the connection time are still treated as new (delayed delivery). */
        const val BASELINE_GRACE_MS = 5 * 60 * 1000L
    }
}
