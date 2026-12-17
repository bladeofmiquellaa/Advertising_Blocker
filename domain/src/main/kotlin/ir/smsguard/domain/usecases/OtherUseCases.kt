package ir.smsguard.domain.usecases

import ir.smsguard.core.common.TimeProvider
import ir.smsguard.detection.classification.SpamDetectionEngine
import ir.smsguard.detection.model.DetectionInput
import ir.smsguard.detection.model.DetectionResult
import ir.smsguard.detection.model.SenderListStatus
import ir.smsguard.detection.model.Sensitivity
import ir.smsguard.detection.reputation.SenderIdentity
import ir.smsguard.domain.models.FeedbackType
import ir.smsguard.domain.models.SenderListType
import ir.smsguard.domain.repositories.MessageRepository
import ir.smsguard.domain.repositories.RuleRepository
import ir.smsguard.domain.repositories.SenderRepository
import ir.smsguard.domain.repositories.SettingsRepository
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Detection laboratory: analyses arbitrary text with the user's rules but never writes anything
 * (no history, statistics or reputation changes). Sender lists are consulted read-only and reputation
 * is intentionally ignored so results are reproducible.
 */
class AnalyzeLabMessageUseCase @Inject constructor(
    private val engine: SpamDetectionEngine,
    private val settingsRepository: SettingsRepository,
    private val ruleRepository: RuleRepository,
    private val senderRepository: SenderRepository,
) {
    suspend operator fun invoke(sender: String?, body: String, sensitivity: Sensitivity): DetectionResult {
        val settings = settingsRepository.current()
        val rules = ruleRepository.configuration.first()
        val key = SenderIdentity.normalize(sender)
        val listStatus = key?.let { senderRepository.listStatus(it) } ?: SenderListStatus.NONE
        val config = DetectionConfigFactory.create(settings, rules, listStatus, reputation = null, sensitivity = sensitivity)
        return engine.analyze(DetectionInput(sender, body), config)
    }
}

/** "This message is (not) promotional" feedback. Updates the record, statistics and sender reputation. */
class SubmitFeedbackUseCase @Inject constructor(
    private val messageRepository: MessageRepository,
    private val senderRepository: SenderRepository,
    private val settingsRepository: SettingsRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(recordId: Long, type: FeedbackType) {
        val record = messageRepository.get(recordId) ?: return
        if (record.feedback == type) return
        messageRepository.recordFeedback(recordId, type)
        val key = record.senderKey ?: return
        val settings = settingsRepository.current()
        senderRepository.recordFeedback(key, record.sender ?: key, type, record.feedback, timeProvider.nowMillis(), settings.learnFromFeedback)
    }
}

class ManageSenderListsUseCase @Inject constructor(
    private val senderRepository: SenderRepository,
) {
    /** Adds a sender to one list, removing it from the other so the lists never conflict. */
    suspend fun add(type: SenderListType, rawSender: String, note: String? = null): Boolean {
        val key = SenderIdentity.normalize(rawSender) ?: return false
        val other = if (type == SenderListType.ALLOWED) SenderListType.BLOCKED else SenderListType.ALLOWED
        senderRepository.removeFromList(other, key)
        senderRepository.addToList(type, key, rawSender.trim(), note?.trim()?.takeIf { it.isNotEmpty() })
        if (type == SenderListType.ALLOWED) senderRepository.clearAutoPromotional(key)
        return true
    }

    suspend fun remove(type: SenderListType, senderKey: String) = senderRepository.removeFromList(type, senderKey)

    /** Corrects an automatic promotional classification of a sender. */
    suspend fun markNotPromotional(senderKey: String) = senderRepository.clearAutoPromotional(senderKey)
}

/** Deletes history older than the configured retention period, at most once a day. */
class ApplyRetentionPolicyUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val messageRepository: MessageRepository,
    private val timeProvider: TimeProvider,
) {
    suspend operator fun invoke(force: Boolean = false): Int {
        val settings = settingsRepository.current()
        val today = timeProvider.today().toEpochDay()
        if (!force && settings.lastRetentionRunEpochDay == today) return 0
        settingsRepository.setLastRetentionRun(today)
        val days = settings.retention.days
        if (days <= 0) return 0
        val cutoff = timeProvider.nowMillis() - days * 86_400_000L
        return messageRepository.deleteOlderThan(cutoff)
    }
}

/** Actions shared by every screen that lists analysed messages. */
class RecordOperations @Inject constructor(
    private val submitFeedback: SubmitFeedbackUseCase,
    private val senderLists: ManageSenderListsUseCase,
    private val messageRepository: MessageRepository,
) {
    suspend fun feedback(id: Long, type: FeedbackType) = submitFeedback(id, type)
    suspend fun allowSender(raw: String) = senderLists.add(SenderListType.ALLOWED, raw)
    suspend fun blockSender(raw: String) = senderLists.add(SenderListType.BLOCKED, raw)

    /** Removes the item from application history only; the original SMS is never touched. */
    suspend fun delete(id: Long) = messageRepository.delete(id)
}
