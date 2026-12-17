package ir.smsguard.data.repositories

import ir.smsguard.core.database.SmsGuardDatabase
import ir.smsguard.data.mappers.toDomain
import ir.smsguard.domain.models.DailyStatistics
import ir.smsguard.domain.models.RuleCount
import ir.smsguard.domain.models.SenderCount
import ir.smsguard.domain.repositories.StatisticsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StatisticsRepositoryImpl @Inject constructor(
    db: SmsGuardDatabase,
) : StatisticsRepository {
    private val stats = db.statisticsDao()
    private val messages = db.messageDao()

    override fun daily(fromEpochDay: Long, toEpochDay: Long): Flow<List<DailyStatistics>> =
        stats.range(fromEpochDay, toEpochDay).map { l -> l.map { it.toDomain() } }

    override suspend fun dailySnapshot(fromEpochDay: Long, toEpochDay: Long): List<DailyStatistics> =
        stats.rangeSnapshot(fromEpochDay, toEpochDay).map { it.toDomain() }

    override fun topPromotionalSenders(fromMillis: Long, limit: Int): Flow<List<SenderCount>> =
        messages.topPromotionalSenders(fromMillis, limit).map { l -> l.map { SenderCount(it.sender, it.count) } }

    override fun topRules(fromMillis: Long, limit: Int): Flow<List<RuleCount>> =
        messages.topRules(fromMillis, limit).map { l -> l.map { RuleCount(it.ruleId, it.label, it.count) } }

    override suspend fun topPromotionalSendersSnapshot(fromMillis: Long, limit: Int): List<SenderCount> =
        messages.topPromotionalSendersSnapshot(fromMillis, limit).map { SenderCount(it.sender, it.count) }

    override suspend fun topRulesSnapshot(fromMillis: Long, limit: Int): List<RuleCount> =
        messages.topRulesSnapshot(fromMillis, limit).map { RuleCount(it.ruleId, it.label, it.count) }

    override suspend fun clear() = stats.clear()
}
