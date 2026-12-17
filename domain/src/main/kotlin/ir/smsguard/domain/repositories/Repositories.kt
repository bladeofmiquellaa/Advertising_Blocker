package ir.smsguard.domain.repositories

import androidx.paging.PagingData
import ir.smsguard.detection.model.DetectionResult
import ir.smsguard.detection.model.MessageClassification
import ir.smsguard.detection.model.SenderListStatus
import ir.smsguard.detection.model.SenderReputationStats
import ir.smsguard.detection.model.Sensitivity
import ir.smsguard.detection.rules.CustomRule
import ir.smsguard.detection.model.RuleGroup
import ir.smsguard.domain.models.AppSettings
import ir.smsguard.domain.models.DailyStatistics
import ir.smsguard.domain.models.DetectionRecord
import ir.smsguard.domain.models.DismissalStatus
import ir.smsguard.domain.models.FeedbackType
import ir.smsguard.domain.models.HistoryFilter
import ir.smsguard.domain.models.ProtectionMode
import ir.smsguard.domain.models.RetentionPeriod
import ir.smsguard.domain.models.RuleConfiguration
import ir.smsguard.domain.models.RuleCount
import ir.smsguard.domain.models.SenderCount
import ir.smsguard.domain.models.SenderListEntry
import ir.smsguard.domain.models.SenderListType
import ir.smsguard.domain.models.SenderReputation
import ir.smsguard.domain.models.TextScale
import ir.smsguard.domain.models.ThemeMode
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun current(): AppSettings
    suspend fun setOnboardingCompleted(completed: Boolean)
    suspend fun setProtectionMode(mode: ProtectionMode)
    suspend fun setSensitivity(sensitivity: Sensitivity)
    suspend fun setEssentialProtection(enabled: Boolean)
    suspend fun setMonitoredPackages(packages: Set<String>)
    suspend fun setOptOutDetection(enabled: Boolean)
    suspend fun setDiscountDetection(enabled: Boolean)
    suspend fun setLinkDetection(enabled: Boolean)
    suspend fun setSenderReputation(enabled: Boolean)
    suspend fun setLearnFromFeedback(enabled: Boolean)
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setTextScale(scale: TextScale)
    suspend fun setRetention(retention: RetentionPeriod)
    suspend fun setStoreMessageContent(enabled: Boolean)
    suspend fun setStoreSensitiveContent(enabled: Boolean)
    suspend fun setLastRetentionRun(epochDay: Long)
    /** Restores defaults but keeps onboarding state. */
    suspend fun reset()
}

/** Data needed to persist one analysed message. */
data class NewDetection(
    val fingerprint: String,
    val packageName: String,
    val notificationKey: String?,
    val sender: String?,
    val senderKey: String?,
    val body: String?,
    val bodyStored: Boolean,
    val receivedAt: Long,
    val result: DetectionResult,
    val dismissalStatus: DismissalStatus,
    val protectionMode: ProtectionMode,
)

interface MessageRepository {
    /** True if a message with this fingerprint was already processed. */
    suspend fun exists(fingerprint: String): Boolean

    /** Stores the detection and updates daily statistics atomically. Returns null for duplicates. */
    suspend fun insert(detection: NewDetection): Long?

    suspend fun updateDismissalStatus(id: Long, status: DismissalStatus)
    suspend fun get(id: Long): DetectionRecord?
    fun observe(id: Long): Flow<DetectionRecord?>
    fun history(filter: HistoryFilter): Flow<PagingData<DetectionRecord>>
    fun blocked(filter: HistoryFilter): Flow<PagingData<DetectionRecord>>
    fun recent(limit: Int): Flow<List<DetectionRecord>>
    suspend fun recordFeedback(id: Long, type: FeedbackType)
    suspend fun delete(id: Long)
    suspend fun deleteAll()
    suspend fun deleteOlderThan(millis: Long): Int
    suspend fun classificationOf(fingerprints: Collection<String>): Map<String, MessageClassification>
    suspend fun snapshot(fromMillis: Long, limit: Int): List<DetectionRecord>
}

interface SenderRepository {
    suspend fun listStatus(senderKey: String): SenderListStatus
    suspend fun stats(senderKey: String): SenderReputationStats?
    suspend fun recordMessage(senderKey: String, displayName: String, result: DetectionResult, contentPromotional: Boolean, at: Long, learnFromFeedback: Boolean)
    /** Records user feedback for one message. [previous] is that message's earlier feedback, whose vote is replaced. */
    suspend fun recordFeedback(senderKey: String, displayName: String, type: FeedbackType, previous: FeedbackType?, at: Long, learnFromFeedback: Boolean)
    fun reputations(query: String): Flow<List<SenderReputation>>
    fun autoPromotional(query: String): Flow<List<SenderReputation>>
    fun list(type: SenderListType, query: String): Flow<List<SenderListEntry>>
    fun observeReputation(senderKey: String): Flow<SenderReputation?>
    suspend fun addToList(type: SenderListType, senderKey: String, displayName: String, note: String?)
    suspend fun removeFromList(type: SenderListType, senderKey: String)
    suspend fun clearAutoPromotional(senderKey: String)
    fun promotionalSenderCount(): Flow<Int>
    suspend fun clearReputation()
}

interface RuleRepository {
    val configuration: Flow<RuleConfiguration>
    suspend fun ensureSeeded()
    suspend fun setBuiltInEnabled(id: String, enabled: Boolean)
    suspend fun setBuiltInWeight(id: String, weight: Int)
    suspend fun setGroupMax(group: RuleGroup, max: Int)
    suspend fun upsertCustom(rule: CustomRule)
    suspend fun deleteCustom(id: String)
    suspend fun restoreDefaults()
    suspend fun replaceFromImport(overrides: Map<String, Pair<Boolean, Int>>, custom: List<CustomRule>)
}

interface StatisticsRepository {
    fun daily(fromEpochDay: Long, toEpochDay: Long): Flow<List<DailyStatistics>>
    suspend fun dailySnapshot(fromEpochDay: Long, toEpochDay: Long): List<DailyStatistics>
    suspend fun topPromotionalSendersSnapshot(fromMillis: Long, limit: Int): List<SenderCount>
    suspend fun topRulesSnapshot(fromMillis: Long, limit: Int): List<RuleCount>
    fun topPromotionalSenders(fromMillis: Long, limit: Int): Flow<List<SenderCount>>
    fun topRules(fromMillis: Long, limit: Int): Flow<List<RuleCount>>
    suspend fun clear()
}
