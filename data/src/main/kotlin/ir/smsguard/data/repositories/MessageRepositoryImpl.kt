package ir.smsguard.data.repositories

import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingData
import androidx.paging.map
import androidx.room.withTransaction
import ir.smsguard.core.common.TimeProvider
import ir.smsguard.core.database.SmsGuardDatabase
import ir.smsguard.core.database.entity.DetectionResultEntity
import ir.smsguard.core.database.entity.MatchedRuleEntity
import ir.smsguard.core.database.entity.MessageRecordEntity
import ir.smsguard.core.database.entity.UserFeedbackEntity
import ir.smsguard.data.mappers.toDomain
import ir.smsguard.data.mappers.toEnumOr
import ir.smsguard.data.mappers.toEnumOrNull
import ir.smsguard.detection.model.MatchKind
import ir.smsguard.detection.model.MessageClassification
import ir.smsguard.detection.model.Sensitivity
import ir.smsguard.domain.models.DetectionRecord
import ir.smsguard.domain.models.DismissalStatus
import ir.smsguard.domain.models.FeedbackType
import ir.smsguard.domain.models.HistoryFilter
import ir.smsguard.domain.repositories.MessageRepository
import ir.smsguard.domain.repositories.NewDetection
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class MessageRepositoryImpl @Inject constructor(
    private val db: SmsGuardDatabase,
    private val time: TimeProvider,
) : MessageRepository {
    private val dao = db.messageDao()
    private val statsDao = db.statisticsDao()

    override suspend fun exists(fingerprint: String) = dao.exists(fingerprint)

    override suspend fun insert(detection: NewDetection): Long? = db.withTransaction {
        val r = detection.result
        val now = time.nowMillis()
        val main = r.matchedRules
            .filter { (it.kind == MatchKind.RULE || it.kind == MatchKind.CUSTOM_RULE || it.kind == MatchKind.SENDER_LIST) && it.appliedWeight > 0 }
            .maxByOrNull { it.appliedWeight }
        val id = dao.insertDetection(
            message = MessageRecordEntity(
                fingerprint = detection.fingerprint,
                packageName = detection.packageName,
                notificationKey = detection.notificationKey,
                sender = detection.sender,
                senderKey = detection.senderKey,
                body = detection.body,
                bodyStored = detection.bodyStored,
                receivedAt = detection.receivedAt,
                createdAt = now,
            ),
            result = { messageId ->
                DetectionResultEntity(
                    messageId = messageId,
                    classification = r.classification.name,
                    rawScore = r.rawScore,
                    finalScore = r.finalScore,
                    contentScore = r.contentScore,
                    threshold = r.threshold,
                    sensitivity = r.sensitivity.name,
                    protectionCategory = r.protection?.category?.id,
                    reputationScore = r.senderReputationScore,
                    reputationContribution = r.senderReputationContribution,
                    decisionReason = r.decisionReason.name,
                    dismissalStatus = detection.dismissalStatus.name,
                    protectionMode = detection.protectionMode.name,
                    mainRuleId = main?.ruleId,
                    mainRuleLabel = main?.label,
                    feedback = null,
                )
            },
            rules = { resultId ->
                r.matchedRules.map {
                    MatchedRuleEntity(
                        resultId = resultId,
                        ruleId = it.ruleId,
                        label = it.label,
                        ruleGroup = it.group?.name,
                        kind = it.kind.name,
                        weight = it.weight,
                        appliedWeight = it.appliedWeight,
                        // Matched fragments are message content: drop them when the text itself is not stored.
                        matchedText = if (detection.bodyStored) it.matchedText?.take(120) else null,
                        suppressed = it.suppressed,
                    )
                }
            },
        ) ?: return@withTransaction null

        val day = time.epochDay(detection.receivedAt)
        statsDao.ensureDay(day)
        fun is_(c: MessageClassification) = if (r.classification == c) 1 else 0
        fun s(v: Sensitivity) = if (r.sensitivity == v) 1 else 0
        statsDao.addAnalysis(
            epochDay = day,
            promotional = is_(MessageClassification.PROMOTIONAL),
            protectedCount = is_(MessageClassification.PROTECTED),
            suspicious = is_(MessageClassification.SUSPICIOUS),
            safe = is_(MessageClassification.SAFE),
            unknown = is_(MessageClassification.UNKNOWN),
            conservative = s(Sensitivity.CONSERVATIVE),
            balanced = s(Sensitivity.BALANCED),
            strict = s(Sensitivity.STRICT),
            aggressive = s(Sensitivity.AGGRESSIVE),
        )
        id
    }

    override suspend fun updateDismissalStatus(id: Long, status: DismissalStatus) = db.withTransaction {
        val row = dao.get(id) ?: return@withTransaction
        if (row.dismissalStatus == status.name) return@withTransaction
        dao.updateDismissalStatus(id, status.name)
        if (status == DismissalStatus.DISMISSED) {
            val day = time.epochDay(row.receivedAt)
            statsDao.ensureDay(day)
            statsDao.addDismissed(day)
        }
    }

    override suspend fun get(id: Long): DetectionRecord? {
        val row = dao.get(id) ?: return null
        return row.toDomain(dao.matchedRules(row.resultId).map { it.toDomain() })
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    override fun observe(id: Long): Flow<DetectionRecord?> = dao.observe(id).flatMapLatest { row ->
        if (row == null) flowOf(null) else dao.observeMatchedRules(row.resultId).map { rules -> row.toDomain(rules.map { it.toDomain() }) }
    }

    override fun history(filter: HistoryFilter): Flow<PagingData<DetectionRecord>> = page(filter)

    override fun blocked(filter: HistoryFilter): Flow<PagingData<DetectionRecord>> = page(filter.copy(onlyDismissed = true))

    private fun page(filter: HistoryFilter): Flow<PagingData<DetectionRecord>> = Pager(
        config = PagingConfig(pageSize = 30, prefetchDistance = 15, enablePlaceholders = false),
    ) {
        dao.history(
            query = filter.query.trim(),
            senderKey = filter.sender,
            onlyDismissed = filter.onlyDismissed,
            allClassifications = filter.classifications.isEmpty(),
            classifications = filter.classifications.map { it.name }.ifEmpty { listOf("_") },
            minScore = filter.minScore,
            maxScore = filter.maxScore,
            fromMillis = filter.fromMillis,
            toMillis = filter.toMillis,
            sort = filter.sort.ordinal,
        )
    }.flow.map { data -> data.map { it.toDomain() } }

    override fun recent(limit: Int): Flow<List<DetectionRecord>> = dao.recent(limit).map { rows -> rows.map { it.toDomain() } }

    override suspend fun recordFeedback(id: Long, type: FeedbackType) = db.withTransaction {
        val row = dao.get(id) ?: return@withTransaction
        val previous = row.feedback.toEnumOrNull<FeedbackType>()
        if (previous == type) return@withTransaction
        dao.updateFeedback(id, type.name)
        dao.insertFeedback(UserFeedbackEntity(messageId = id, senderKey = row.senderKey, feedbackType = type.name, previousClassification = row.classification, createdAt = time.nowMillis()))
        // A false positive is a message the engine called promotional that the user says is not.
        val wasPromotional = row.classification == MessageClassification.PROMOTIONAL.name
        val delta = when {
            wasPromotional && type == FeedbackType.NOT_PROMOTIONAL -> 1
            wasPromotional && previous == FeedbackType.NOT_PROMOTIONAL -> -1
            else -> 0
        }
        if (delta != 0) {
            val day = time.epochDay(row.receivedAt)
            statsDao.ensureDay(day)
            statsDao.addFalsePositive(day, delta)
        }
    }

    override suspend fun delete(id: Long) = dao.delete(id)
    override suspend fun deleteAll() = dao.deleteAll()
    override suspend fun deleteOlderThan(millis: Long): Int = dao.deleteOlderThan(millis)

    override suspend fun classificationOf(fingerprints: Collection<String>): Map<String, MessageClassification> =
        if (fingerprints.isEmpty()) emptyMap() else dao.classificationOf(fingerprints.toList())
            .associate { it.fingerprint to it.classification.toEnumOr(MessageClassification.UNKNOWN) }

    override suspend fun snapshot(fromMillis: Long, limit: Int): List<DetectionRecord> =
        dao.snapshot(fromMillis, limit).map { it.toDomain() }

}
