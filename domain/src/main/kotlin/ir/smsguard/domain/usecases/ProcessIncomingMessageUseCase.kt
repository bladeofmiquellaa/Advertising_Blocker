package ir.smsguard.domain.usecases

import ir.smsguard.core.common.TimeProvider
import ir.smsguard.detection.classification.SpamDetectionEngine
import ir.smsguard.detection.model.DetectionAction
import ir.smsguard.detection.model.DetectionInput
import ir.smsguard.detection.model.DetectionResult
import ir.smsguard.detection.model.MessageClassification
import ir.smsguard.detection.model.SenderListStatus
import ir.smsguard.detection.reputation.SenderIdentity
import ir.smsguard.domain.models.AppSettings
import ir.smsguard.domain.models.DismissalStatus
import ir.smsguard.domain.models.IncomingMessage
import ir.smsguard.domain.models.ProtectionMode
import ir.smsguard.domain.repositories.MessageRepository
import ir.smsguard.domain.repositories.NewDetection
import ir.smsguard.domain.repositories.RuleRepository
import ir.smsguard.domain.repositories.SenderRepository
import ir.smsguard.domain.repositories.SettingsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

sealed interface ProcessingOutcome {
    /** Protection is disabled or the package is not monitored. */
    data object Skipped : ProcessingOutcome

    /** This exact message was already processed (notification update, re-post, reconnection). */
    data class Duplicate(val fingerprint: String) : ProcessingOutcome

    data class Processed(
        val recordId: Long,
        val fingerprint: String,
        val result: DetectionResult,
        /** True when the caller should dismiss the notification (Active mode + promotional). */
        val dismiss: Boolean,
    ) : ProcessingOutcome
}

/**
 * Processes one incoming message end to end: duplicate check, detection, storage, reputation update.
 * Dismissal itself is performed by the notification layer, which then reports the outcome through
 * [MessageRepository.updateDismissalStatus].
 */
@Singleton
class ProcessIncomingMessageUseCase @Inject constructor(
    private val engine: SpamDetectionEngine,
    private val settingsRepository: SettingsRepository,
    private val messageRepository: MessageRepository,
    private val senderRepository: SenderRepository,
    private val ruleRepository: RuleRepository,
    private val timeProvider: TimeProvider,
) {
    private val mutex = Mutex()

    suspend operator fun invoke(message: IncomingMessage): ProcessingOutcome = mutex.withLock {
        val settings = settingsRepository.current()
        if (settings.protectionMode == ProtectionMode.DISABLED) return ProcessingOutcome.Skipped
        if (message.packageName !in settings.monitoredPackages) return ProcessingOutcome.Skipped

        val senderKey = SenderIdentity.normalize(message.sender)
        val fingerprint = fingerprint(message, senderKey)
        if (messageRepository.exists(fingerprint)) return ProcessingOutcome.Duplicate(fingerprint)

        val listStatus = senderKey?.let { senderRepository.listStatus(it) } ?: SenderListStatus.NONE
        val stats = senderKey?.let { senderRepository.stats(it) }
        val rules = ruleRepository.configuration.first()
        val config = DetectionConfigFactory.create(settings, rules, listStatus, stats)
        val result = engine.analyze(DetectionInput(message.sender, message.body, message.isRedacted), config)

        val dismissRequested = result.recommendedAction == DetectionAction.DISMISS
        val dismiss = dismissRequested && settings.protectionMode == ProtectionMode.ACTIVE
        val status = when {
            !dismissRequested -> DismissalStatus.NOT_REQUIRED
            dismiss -> DismissalStatus.PENDING
            else -> DismissalStatus.MONITOR_ONLY
        }
        val storeBody = shouldStoreBody(settings, result)
        val id = messageRepository.insert(
            NewDetection(
                fingerprint = fingerprint,
                packageName = message.packageName,
                notificationKey = message.notificationKey,
                sender = message.sender?.trim()?.takeIf { it.isNotEmpty() },
                senderKey = senderKey,
                body = if (storeBody) message.body else null,
                bodyStored = storeBody,
                receivedAt = message.receivedAt,
                result = result,
                dismissalStatus = status,
                protectionMode = settings.protectionMode,
            ),
        ) ?: return ProcessingOutcome.Duplicate(fingerprint)

        if (senderKey != null && result.classification != MessageClassification.UNKNOWN) {
            senderRepository.recordMessage(
                senderKey = senderKey,
                displayName = message.sender!!.trim(),
                result = result,
                contentPromotional = result.contentAlonePromotional,
                at = timeProvider.nowMillis(),
                learnFromFeedback = settings.learnFromFeedback,
            )
        }
        ProcessingOutcome.Processed(id, fingerprint, result, dismiss)
    }

    private fun shouldStoreBody(settings: AppSettings, result: DetectionResult): Boolean {
        if (!settings.storeMessageContent) return false
        val sensitive = result.protection?.category?.highConfidence == true
        return !sensitive || settings.storeSensitiveContent
    }

    companion object {
        /**
         * Stable identity of a message. Uses the message timestamp from the notification (which survives
         * notification updates and re-posts) so the same SMS is never counted twice.
         */
        fun fingerprint(message: IncomingMessage, senderKey: String?): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val content = listOf(
                message.packageName,
                senderKey.orEmpty(),
                message.body?.trim().orEmpty(),
                message.messageTimestamp.toString(),
            ).joinToString("\u0000")
            return digest.digest(content.toByteArray()).joinToString("") { "%02x".format(it) }
        }
    }
}
