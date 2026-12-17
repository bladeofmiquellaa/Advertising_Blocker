package ir.smsguard.notification

import ir.smsguard.core.common.TimeProvider
import ir.smsguard.detection.model.MessageClassification
import ir.smsguard.domain.models.DismissalStatus
import ir.smsguard.domain.models.IncomingMessage
import ir.smsguard.domain.repositories.MessageRepository
import ir.smsguard.domain.repositories.SettingsRepository
import ir.smsguard.domain.usecases.ProcessIncomingMessageUseCase
import ir.smsguard.domain.usecases.ProcessingOutcome
import javax.inject.Inject
import javax.inject.Singleton

/** Decides what to do with one extracted notification. Independent from the Android service for testability. */
@Singleton
class NotificationProcessor @Inject constructor(
    private val processMessage: ProcessIncomingMessageUseCase,
    private val messageRepository: MessageRepository,
    private val settingsRepository: SettingsRepository,
    private val timeProvider: TimeProvider,
) {
    val tracker = NewMessageTracker()

    /**
     * Processes the notification and, when every message it shows is promotional and Active mode is on,
     * calls [dismiss]. Returns true when dismissal was performed.
     *
     * [isStillCurrent] must report whether the notification currently posted under the key still shows
     * exactly the analysed messages. Analysis suspends on database work, so the conversation may have
     * been updated meanwhile (for example with a one-time password); dismissing the key then would hide
     * a message that was never analysed. In that case nothing is dismissed and the queued update is
     * analysed on its own.
     */
    suspend fun process(
        notification: ExtractedNotification,
        isStillCurrent: (ExtractedNotification) -> Boolean,
        dismiss: (String) -> Boolean,
    ): Boolean {
        if (notification.isGroupSummary) return false
        val settings = settingsRepository.current()
        if (notification.packageName !in settings.monitoredPackages) return false

        val fresh = tracker.newMessages(notification.key, notification.messages)
        if (fresh.isEmpty()) return false

        val now = timeProvider.nowMillis()
        val pendingIds = ArrayList<Long>()
        var anyDismissRequested = false
        for (m in fresh) {
            val outcome = processMessage(
                IncomingMessage(
                    packageName = notification.packageName,
                    sender = m.sender,
                    body = m.body,
                    isRedacted = notification.redacted || SmsNotificationExtractor.isPlaceholder(m.body),
                    messageTimestamp = if (m.timestamp > 0) m.timestamp else notification.postTime,
                    receivedAt = if (m.timestamp > 0) minOf(m.timestamp, now) else notification.postTime,
                    notificationKey = notification.key,
                ),
            )
            if (outcome is ProcessingOutcome.Processed && outcome.dismiss) {
                anyDismissRequested = true
                pendingIds += outcome.recordId
            }
        }
        if (!anyDismissRequested) return false

        // Only dismiss when every message visible in the notification is promotional; otherwise an
        // important message sharing the notification would be hidden too.
        val fingerprints = notification.messages.map { m ->
            ProcessIncomingMessageUseCase.fingerprint(
                IncomingMessage(notification.packageName, m.sender, m.body, false, if (m.timestamp > 0) m.timestamp else notification.postTime, 0, null),
                ir.smsguard.detection.reputation.SenderIdentity.normalize(m.sender),
            )
        }
        val classes = messageRepository.classificationOf(fingerprints)
        val allPromotional = fingerprints.all { classes[it] == MessageClassification.PROMOTIONAL }
        if (!allPromotional) {
            pendingIds.forEach { messageRepository.updateDismissalStatus(it, DismissalStatus.SKIPPED_MIXED_CONTENT) }
            return false
        }
        if (!isStillCurrent(notification)) {
            pendingIds.forEach { messageRepository.updateDismissalStatus(it, DismissalStatus.SKIPPED_NOTIFICATION_CHANGED) }
            return false
        }
        val ok = dismiss(notification.key)
        val status = if (ok) DismissalStatus.DISMISSED else DismissalStatus.FAILED
        pendingIds.forEach { messageRepository.updateDismissalStatus(it, status) }
        return ok
    }
}
