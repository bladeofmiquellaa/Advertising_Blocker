package ir.smsguard.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import ir.smsguard.core.database.entity.DailyStatisticsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StatisticsDao {
    @Query("INSERT OR IGNORE INTO daily_statistics (epochDay) VALUES (:epochDay)")
    suspend fun ensureDay(epochDay: Long)

    @Query(
        """
        UPDATE daily_statistics SET
            analyzed = analyzed + 1,
            promotional = promotional + :promotional,
            protectedCount = protectedCount + :protectedCount,
            suspicious = suspicious + :suspicious,
            safe = safe + :safe,
            unknown = unknown + :unknown,
            conservativeCount = conservativeCount + :conservative,
            balancedCount = balancedCount + :balanced,
            strictCount = strictCount + :strict,
            aggressiveCount = aggressiveCount + :aggressive
        WHERE epochDay = :epochDay
        """,
    )
    suspend fun addAnalysis(
        epochDay: Long,
        promotional: Int,
        protectedCount: Int,
        suspicious: Int,
        safe: Int,
        unknown: Int,
        conservative: Int,
        balanced: Int,
        strict: Int,
        aggressive: Int,
    )

    @Query("UPDATE daily_statistics SET dismissed = dismissed + 1 WHERE epochDay = :epochDay")
    suspend fun addDismissed(epochDay: Long)

    @Query("UPDATE daily_statistics SET falsePositives = falsePositives + :delta WHERE epochDay = :epochDay")
    suspend fun addFalsePositive(epochDay: Long, delta: Int)

    @Query("SELECT * FROM daily_statistics WHERE epochDay BETWEEN :from AND :to ORDER BY epochDay ASC")
    fun range(from: Long, to: Long): Flow<List<DailyStatisticsEntity>>

    @Query("SELECT * FROM daily_statistics WHERE epochDay BETWEEN :from AND :to ORDER BY epochDay ASC")
    suspend fun rangeSnapshot(from: Long, to: Long): List<DailyStatisticsEntity>

    @Query("DELETE FROM daily_statistics")
    suspend fun clear()
}
