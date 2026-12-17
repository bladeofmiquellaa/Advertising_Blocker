package ir.smsguard.domain

import androidx.paging.PagingData
import ir.smsguard.core.common.TimeProvider
import ir.smsguard.detection.model.DetectionResult
import ir.smsguard.detection.model.MessageClassification
import ir.smsguard.detection.model.RuleGroup
import ir.smsguard.detection.model.SenderListStatus
import ir.smsguard.detection.model.SenderReputationStats
import ir.smsguard.detection.model.Sensitivity
import ir.smsguard.detection.rules.CustomRule
import ir.smsguard.domain.models.AppSettings
import ir.smsguard.domain.models.DetectionRecord
import ir.smsguard.domain.models.DismissalStatus
import ir.smsguard.domain.models.FeedbackType
import ir.smsguard.domain.models.HistoryFilter
import ir.smsguard.domain.models.ProtectionMode
import ir.smsguard.domain.models.RetentionPeriod
import ir.smsguard.domain.models.RuleConfiguration
import ir.smsguard.domain.models.SenderListEntry
import ir.smsguard.domain.models.SenderListType
import ir.smsguard.domain.models.SenderReputation
import ir.smsguard.domain.models.TextScale
import ir.smsguard.domain.models.ThemeMode
import ir.smsguard.domain.repositories.MessageRepository
import ir.smsguard.domain.repositories.NewDetection
import ir.smsguard.domain.repositories.RuleRepository
import ir.smsguard.domain.repositories.SenderRepository
import ir.smsguard.domain.repositories.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import java.time.ZoneId

class FakeTime(var now: Long = 1_700_000_000_000L) : TimeProvider {
    override fun nowMillis() = now
    override fun zone(): ZoneId = ZoneId.of("Asia/Tehran")
}

class FakeSettings(initial: AppSettings = AppSettings()) : SettingsRepository {
    val state = MutableStateFlow(initial)
    override val settings: Flow<AppSettings> = state
    override suspend fun current() = state.value
    private fun up(f: (AppSettings) -> AppSettings) { state.value = f(state.value) }
    override suspend fun setOnboardingCompleted(completed: Boolean) = up { it.copy(onboardingCompleted = completed) }
    override suspend fun setProtectionMode(mode: ProtectionMode) = up { it.copy(protectionMode = mode) }
    override suspend fun setSensitivity(sensitivity: Sensitivity) = up { it.copy(sensitivity = sensitivity) }
    override suspend fun setEssentialProtection(enabled: Boolean) = up { it.copy(essentialProtection = enabled) }
    override suspend fun setMonitoredPackages(packages: Set<String>) = up { it.copy(monitoredPackages = packages) }
    override suspend fun setOptOutDetection(enabled: Boolean) = up { it.copy(optOutDetection = enabled) }
    override suspend fun setDiscountDetection(enabled: Boolean) = up { it.copy(discountDetection = enabled) }
    override suspend fun setLinkDetection(enabled: Boolean) = up { it.copy(linkDetection = enabled) }
    override suspend fun setSenderReputation(enabled: Boolean) = up { it.copy(senderReputation = enabled) }
    override suspend fun setLearnFromFeedback(enabled: Boolean) = up { it.copy(learnFromFeedback = enabled) }
    override suspend fun setThemeMode(mode: ThemeMode) = up { it.copy(themeMode = mode) }
    override suspend fun setTextScale(scale: TextScale) = up { it.copy(textScale = scale) }
    override suspend fun setRetention(retention: RetentionPeriod) = up { it.copy(retention = retention) }
    override suspend fun setStoreMessageContent(enabled: Boolean) = up { it.copy(storeMessageContent = enabled) }
    override suspend fun setStoreSensitiveContent(enabled: Boolean) = up { it.copy(storeSensitiveContent = enabled) }
    override suspend fun setLastRetentionRun(epochDay: Long) = up { it.copy(lastRetentionRunEpochDay = epochDay) }
    override suspend fun reset() = up { AppSettings(onboardingCompleted = it.onboardingCompleted) }
}

class FakeMessages : MessageRepository {
    val stored = LinkedHashMap<String, Pair<Long, NewDetection>>()
    val statuses = HashMap<Long, DismissalStatus>()
    val feedback = HashMap<Long, FeedbackType>()
    private var nextId = 1L
    override suspend fun exists(fingerprint: String) = stored.containsKey(fingerprint)
    override suspend fun insert(detection: NewDetection): Long? {
        if (stored.containsKey(detection.fingerprint)) return null
        val id = nextId++
        stored[detection.fingerprint] = id to detection
        statuses[id] = detection.dismissalStatus
        return id
    }
    override suspend fun updateDismissalStatus(id: Long, status: DismissalStatus) { statuses[id] = status }
    override suspend fun get(id: Long): DetectionRecord? = stored.values.firstOrNull { it.first == id }?.let { (rid, d) ->
        DetectionRecord(
            rid, d.sender, d.senderKey, d.packageName, d.body, d.bodyStored, d.receivedAt, d.result.classification,
            d.result.rawScore, d.result.finalScore, d.result.contentScore, d.result.threshold, d.result.sensitivity,
            d.result.protection?.category, d.result.senderReputationScore, d.result.senderReputationContribution,
            d.result.decisionReason, statuses.getValue(rid), d.protectionMode, null, null, feedback[rid],
        )
    }
    override fun observe(id: Long): Flow<DetectionRecord?> = emptyFlow()
    override fun history(filter: HistoryFilter): Flow<PagingData<DetectionRecord>> = flowOf(PagingData.empty())
    override fun blocked(filter: HistoryFilter): Flow<PagingData<DetectionRecord>> = flowOf(PagingData.empty())
    override fun recent(limit: Int): Flow<List<DetectionRecord>> = flowOf(emptyList())
    override suspend fun recordFeedback(id: Long, type: FeedbackType) { feedback[id] = type }
    override suspend fun delete(id: Long) { stored.entries.removeIf { it.value.first == id } }
    override suspend fun deleteAll() = stored.clear()
    override suspend fun deleteOlderThan(millis: Long): Int {
        val before = stored.size
        stored.entries.removeIf { it.value.second.receivedAt < millis }
        return before - stored.size
    }
    override suspend fun classificationOf(fingerprints: Collection<String>): Map<String, MessageClassification> =
        fingerprints.mapNotNull { f -> stored[f]?.let { f to it.second.result.classification } }.toMap()
    override suspend fun snapshot(fromMillis: Long, limit: Int): List<DetectionRecord> = emptyList()
}

class FakeSenders : SenderRepository {
    val stats = HashMap<String, SenderReputationStats>()
    val allowed = HashSet<String>()
    val blocked = HashSet<String>()
    var recordCalls = 0
    override suspend fun listStatus(senderKey: String) = when (senderKey) {
        in allowed -> SenderListStatus.ALLOWED
        in blocked -> SenderListStatus.BLOCKED
        else -> SenderListStatus.NONE
    }
    override suspend fun stats(senderKey: String) = stats[senderKey]
    override suspend fun recordMessage(senderKey: String, displayName: String, result: DetectionResult, contentPromotional: Boolean, at: Long, learnFromFeedback: Boolean) {
        recordCalls++
        val s = stats[senderKey] ?: SenderReputationStats()
        stats[senderKey] = s.copy(
            totalMessages = s.totalMessages + 1,
            promotionalCount = s.promotionalCount + if (contentPromotional) 1 else 0,
        )
    }
    override suspend fun recordFeedback(senderKey: String, displayName: String, type: FeedbackType, previous: FeedbackType?, at: Long, learnFromFeedback: Boolean) {
        var s = stats[senderKey] ?: SenderReputationStats()
        if (previous == FeedbackType.NOT_PROMOTIONAL) s = s.copy(userConfirmedNormal = maxOf(0, s.userConfirmedNormal - 1))
        if (previous == FeedbackType.IS_PROMOTIONAL) s = s.copy(userConfirmedPromotional = maxOf(0, s.userConfirmedPromotional - 1))
        stats[senderKey] = if (type == FeedbackType.NOT_PROMOTIONAL) s.copy(userConfirmedNormal = s.userConfirmedNormal + 1) else s.copy(userConfirmedPromotional = s.userConfirmedPromotional + 1)
    }
    override fun reputations(query: String): Flow<List<SenderReputation>> = flowOf(emptyList())
    override fun autoPromotional(query: String): Flow<List<SenderReputation>> = flowOf(emptyList())
    override fun list(type: SenderListType, query: String): Flow<List<SenderListEntry>> = flowOf(emptyList())
    override fun observeReputation(senderKey: String): Flow<SenderReputation?> = flowOf(null)
    override suspend fun addToList(type: SenderListType, senderKey: String, displayName: String, note: String?) {
        if (type == SenderListType.ALLOWED) allowed += senderKey else blocked += senderKey
    }
    override suspend fun removeFromList(type: SenderListType, senderKey: String) {
        if (type == SenderListType.ALLOWED) allowed -= senderKey else blocked -= senderKey
    }
    override suspend fun clearAutoPromotional(senderKey: String) = Unit
    override fun promotionalSenderCount(): Flow<Int> = flowOf(0)
    override suspend fun clearReputation() = stats.clear()
}

class FakeRules : RuleRepository {
    val state = MutableStateFlow(RuleConfiguration(emptyList(), emptyList(), emptyList()))
    override val configuration: Flow<RuleConfiguration> = state
    override suspend fun ensureSeeded() = Unit
    override suspend fun setBuiltInEnabled(id: String, enabled: Boolean) = Unit
    override suspend fun setBuiltInWeight(id: String, weight: Int) = Unit
    override suspend fun setGroupMax(group: RuleGroup, max: Int) = Unit
    override suspend fun upsertCustom(rule: CustomRule) { state.value = state.value.copy(custom = state.value.custom.filter { it.id != rule.id } + rule) }
    override suspend fun deleteCustom(id: String) = Unit
    override suspend fun restoreDefaults() = Unit
    override suspend fun replaceFromImport(overrides: Map<String, Pair<Boolean, Int>>, custom: List<CustomRule>) = Unit
}
