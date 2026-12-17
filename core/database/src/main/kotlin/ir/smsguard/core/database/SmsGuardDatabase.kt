package ir.smsguard.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import ir.smsguard.core.database.dao.MessageDao
import ir.smsguard.core.database.dao.RuleDao
import ir.smsguard.core.database.dao.SenderDao
import ir.smsguard.core.database.dao.StatisticsDao
import ir.smsguard.core.database.entity.AllowedSenderEntity
import ir.smsguard.core.database.entity.BlockedSenderEntity
import ir.smsguard.core.database.entity.DailyStatisticsEntity
import ir.smsguard.core.database.entity.DetectionResultEntity
import ir.smsguard.core.database.entity.DetectionRuleEntity
import ir.smsguard.core.database.entity.MatchedRuleEntity
import ir.smsguard.core.database.entity.MessageRecordEntity
import ir.smsguard.core.database.entity.RuleGroupEntity
import ir.smsguard.core.database.entity.SenderReputationEntity
import ir.smsguard.core.database.entity.UserFeedbackEntity

@Database(
    entities = [
        MessageRecordEntity::class,
        DetectionResultEntity::class,
        MatchedRuleEntity::class,
        DetectionRuleEntity::class,
        RuleGroupEntity::class,
        SenderReputationEntity::class,
        AllowedSenderEntity::class,
        BlockedSenderEntity::class,
        UserFeedbackEntity::class,
        DailyStatisticsEntity::class,
    ],
    version = SmsGuardDatabase.VERSION,
    exportSchema = true,
)
abstract class SmsGuardDatabase : RoomDatabase() {
    abstract fun messageDao(): MessageDao
    abstract fun senderDao(): SenderDao
    abstract fun ruleDao(): RuleDao
    abstract fun statisticsDao(): StatisticsDao

    companion object {
        const val NAME = "sms_guard.db"
        const val VERSION = 1
    }
}

/**
 * Explicit schema migrations. The exported JSON schemas in `core/database/schemas` are the source of
 * truth; every future version bump must add a migration here (and a MigrationTestHelper test).
 * Destructive fallback is intentionally never enabled, so user data is not silently lost.
 */
object DatabaseMigrations {
    val ALL: Array<Migration> = emptyArray()
}
