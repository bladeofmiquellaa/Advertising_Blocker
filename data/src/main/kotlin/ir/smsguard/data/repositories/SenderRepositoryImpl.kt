package ir.smsguard.data.repositories

import androidx.room.withTransaction
import ir.smsguard.core.database.SmsGuardDatabase
import ir.smsguard.core.database.entity.AllowedSenderEntity
import ir.smsguard.core.database.entity.BlockedSenderEntity
import ir.smsguard.core.database.entity.SenderReputationEntity
import ir.smsguard.core.common.TimeProvider
import ir.smsguard.data.mappers.toDomain
import ir.smsguard.data.mappers.toStats
import ir.smsguard.detection.model.DetectionResult
import ir.smsguard.detection.model.MessageClassification
import ir.smsguard.detection.model.SenderListStatus
import ir.smsguard.detection.model.SenderReputationStats
import ir.smsguard.detection.reputation.ReputationCalculator
import ir.smsguard.domain.models.FeedbackType
import ir.smsguard.domain.models.SenderListEntry
import ir.smsguard.domain.models.SenderListType
import ir.smsguard.domain.models.SenderReputation
import ir.smsguard.domain.repositories.SenderRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SenderRepositoryImpl @Inject constructor(
    private val db: SmsGuardDatabase,
    private val time: TimeProvider,
) : SenderRepository {
    private val dao = db.senderDao()

    override suspend fun listStatus(senderKey: String): SenderListStatus = when {
        dao.isAllowed(senderKey) -> SenderListStatus.ALLOWED
        dao.isBlocked(senderKey) -> SenderListStatus.BLOCKED
        else -> SenderListStatus.NONE
    }

    override suspend fun stats(senderKey: String): SenderReputationStats? = dao.reputation(senderKey)?.toStats()

    override suspend fun recordMessage(
        senderKey: String,
        displayName: String,
        result: DetectionResult,
        contentPromotional: Boolean,
        at: Long,
        learnFromFeedback: Boolean,
    ) = db.withTransaction {
        val current = dao.reputation(senderKey) ?: empty(senderKey, displayName, at)
        // Promotional counts come from content evidence only, never from reputation or sender lists,
        // which prevents a sender's history from reinforcing itself.
        val updated = current.copy(
            displayName = displayName,
            totalMessages = current.totalMessages + 1,
            promotionalCount = current.promotionalCount + if (contentPromotional) 1 else 0,
            normalCount = current.normalCount + if (result.classification == MessageClassification.SAFE) 1 else 0,
            protectedCount = current.protectedCount + if (result.classification == MessageClassification.PROTECTED) 1 else 0,
            lastSeen = at,
        )
        dao.upsertReputation(recompute(updated, learnFromFeedback))
    }

    override suspend fun recordFeedback(
        senderKey: String,
        displayName: String,
        type: FeedbackType,
        previous: FeedbackType?,
        at: Long,
        learnFromFeedback: Boolean,
    ) =
        db.withTransaction {
            val stored = dao.reputation(senderKey) ?: empty(senderKey, displayName, at)
            // A changed answer for the same message replaces its earlier vote instead of adding another.
            val current = when (previous) {
                FeedbackType.NOT_PROMOTIONAL -> stored.copy(userConfirmedNormal = maxOf(0, stored.userConfirmedNormal - 1))
                FeedbackType.IS_PROMOTIONAL -> stored.copy(userConfirmedPromotional = maxOf(0, stored.userConfirmedPromotional - 1))
                null -> stored
            }
            val updated = when (type) {
                FeedbackType.NOT_PROMOTIONAL -> current.copy(userConfirmedNormal = current.userConfirmedNormal + 1)
                FeedbackType.IS_PROMOTIONAL -> current.copy(userConfirmedPromotional = current.userConfirmedPromotional + 1)
            }
            dao.upsertReputation(recompute(updated.copy(lastSeen = maxOf(updated.lastSeen, at)), learnFromFeedback))
        }

    private fun empty(key: String, name: String, at: Long) = SenderReputationEntity(
        senderKey = key, displayName = name, totalMessages = 0, promotionalCount = 0, normalCount = 0, protectedCount = 0,
        userConfirmedPromotional = 0, userConfirmedNormal = 0, reputationScore = 50, firstSeen = at, lastSeen = at, autoPromotional = false,
    )

    private fun recompute(e: SenderReputationEntity, learn: Boolean): SenderReputationEntity {
        val stats = e.toStats()
        return e.copy(
            reputationScore = ReputationCalculator.score(stats, learn),
            autoPromotional = !e.autoPromotionalDismissed && ReputationCalculator.isAutoPromotional(stats, learn),
        )
    }

    private fun Flow<List<SenderReputationEntity>>.withLists(): Flow<List<SenderReputation>> =
        combine(this, dao.allowedKeys(), dao.blockedKeys()) { list, allowed, blocked ->
            val a = allowed.toHashSet()
            val b = blocked.toHashSet()
            list.map { it.toDomain(it.senderKey in a, it.senderKey in b) }
        }

    override fun reputations(query: String) = dao.reputations(query.trim()).withLists()
    override fun autoPromotional(query: String) = dao.autoPromotional(query.trim()).withLists()

    override fun observeReputation(senderKey: String): Flow<SenderReputation?> =
        combine(dao.observeReputation(senderKey), dao.allowedKeys(), dao.blockedKeys()) { e, a, b ->
            e?.toDomain(senderKey in a, senderKey in b)
        }

    override fun list(type: SenderListType, query: String): Flow<List<SenderListEntry>> = when (type) {
        SenderListType.ALLOWED -> dao.allowed(query.trim()).map { l -> l.map { SenderListEntry(it.senderKey, it.displayName, it.note, it.addedAt) } }
        SenderListType.BLOCKED -> dao.blocked(query.trim()).map { l -> l.map { SenderListEntry(it.senderKey, it.displayName, it.note, it.addedAt) } }
    }

    override suspend fun addToList(type: SenderListType, senderKey: String, displayName: String, note: String?) {
        val now = time.nowMillis()
        when (type) {
            SenderListType.ALLOWED -> dao.addAllowed(AllowedSenderEntity(senderKey, displayName, note, now))
            SenderListType.BLOCKED -> dao.addBlocked(BlockedSenderEntity(senderKey, displayName, note, now))
        }
    }

    override suspend fun removeFromList(type: SenderListType, senderKey: String) = when (type) {
        SenderListType.ALLOWED -> dao.removeAllowed(senderKey)
        SenderListType.BLOCKED -> dao.removeBlocked(senderKey)
    }

    override suspend fun clearAutoPromotional(senderKey: String) = dao.clearAutoPromotional(senderKey)
    override fun promotionalSenderCount(): Flow<Int> = dao.promotionalSenderCount()
    override suspend fun clearReputation() = dao.clearReputations()
}
