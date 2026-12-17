package ir.smsguard.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** One SMS extracted from a notification. [body] is null when content storage is disabled. */
@Entity(
    tableName = "message_records",
    indices = [
        Index(value = ["fingerprint"], unique = true),
        Index(value = ["senderKey"]),
        Index(value = ["receivedAt"]),
    ],
)
data class MessageRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fingerprint: String,
    val packageName: String,
    val notificationKey: String?,
    val sender: String?,
    val senderKey: String?,
    val body: String?,
    val bodyStored: Boolean,
    val receivedAt: Long,
    val createdAt: Long,
)

@Entity(
    tableName = "detection_results",
    foreignKeys = [
        ForeignKey(
            entity = MessageRecordEntity::class,
            parentColumns = ["id"],
            childColumns = ["messageId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["messageId"], unique = true),
        Index(value = ["classification"]),
        Index(value = ["dismissalStatus"]),
        Index(value = ["finalScore"]),
    ],
)
data class DetectionResultEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val messageId: Long,
    val classification: String,
    val rawScore: Int,
    val finalScore: Int,
    val contentScore: Int,
    val threshold: Int,
    val sensitivity: String,
    val protectionCategory: String?,
    val reputationScore: Int,
    val reputationContribution: Int,
    val decisionReason: String,
    val dismissalStatus: String,
    val protectionMode: String,
    val mainRuleId: String?,
    val mainRuleLabel: String?,
    val feedback: String?,
)

@Entity(
    tableName = "matched_rules",
    foreignKeys = [
        ForeignKey(
            entity = DetectionResultEntity::class,
            parentColumns = ["id"],
            childColumns = ["resultId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["resultId"]), Index(value = ["ruleId"])],
)
data class MatchedRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val resultId: Long,
    val ruleId: String,
    val label: String,
    val ruleGroup: String?,
    val kind: String,
    val weight: Int,
    val appliedWeight: Int,
    val matchedText: String?,
    val suppressed: Boolean,
)

/** Built-in rule configuration and user defined rules. */
@Entity(tableName = "detection_rules", indices = [Index(value = ["builtIn"])])
data class DetectionRuleEntity(
    @PrimaryKey val id: String,
    val builtIn: Boolean,
    val name: String,
    val type: String?,
    val pattern: String?,
    val weight: Int,
    val ruleGroup: String,
    val enabled: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
)

@Entity(tableName = "rule_groups")
data class RuleGroupEntity(
    @PrimaryKey val name: String,
    val maxContribution: Int,
)

@Entity(
    tableName = "sender_reputations",
    indices = [Index(value = ["autoPromotional"]), Index(value = ["lastSeen"])],
)
data class SenderReputationEntity(
    @PrimaryKey val senderKey: String,
    val displayName: String,
    val totalMessages: Int,
    val promotionalCount: Int,
    val normalCount: Int,
    val protectedCount: Int,
    val userConfirmedPromotional: Int,
    val userConfirmedNormal: Int,
    val reputationScore: Int,
    val firstSeen: Long,
    val lastSeen: Long,
    val autoPromotional: Boolean,
    /** The user corrected an automatic promotional classification; it will not be re-applied automatically. */
    @ColumnInfo(defaultValue = "0") val autoPromotionalDismissed: Boolean = false,
)

@Entity(tableName = "allowed_senders")
data class AllowedSenderEntity(
    @PrimaryKey val senderKey: String,
    val displayName: String,
    val note: String?,
    val addedAt: Long,
)

@Entity(tableName = "blocked_senders")
data class BlockedSenderEntity(
    @PrimaryKey val senderKey: String,
    val displayName: String,
    val note: String?,
    val addedAt: Long,
)

@Entity(
    tableName = "user_feedback",
    foreignKeys = [
        ForeignKey(
            entity = MessageRecordEntity::class,
            parentColumns = ["id"],
            childColumns = ["messageId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index(value = ["messageId"]), Index(value = ["senderKey"])],
)
data class UserFeedbackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val messageId: Long?,
    val senderKey: String?,
    val feedbackType: String,
    val previousClassification: String?,
    val createdAt: Long,
)

/** Aggregated counters per local calendar day; independent from history so deleting history keeps statistics. */
@Entity(tableName = "daily_statistics")
data class DailyStatisticsEntity(
    @PrimaryKey val epochDay: Long,
    @ColumnInfo(defaultValue = "0") val analyzed: Int = 0,
    @ColumnInfo(defaultValue = "0") val promotional: Int = 0,
    @ColumnInfo(defaultValue = "0") val dismissed: Int = 0,
    @ColumnInfo(defaultValue = "0") val protectedCount: Int = 0,
    @ColumnInfo(defaultValue = "0") val suspicious: Int = 0,
    @ColumnInfo(defaultValue = "0") val safe: Int = 0,
    @ColumnInfo(defaultValue = "0") val unknown: Int = 0,
    @ColumnInfo(defaultValue = "0") val falsePositives: Int = 0,
    @ColumnInfo(defaultValue = "0") val conservativeCount: Int = 0,
    @ColumnInfo(defaultValue = "0") val balancedCount: Int = 0,
    @ColumnInfo(defaultValue = "0") val strictCount: Int = 0,
    @ColumnInfo(defaultValue = "0") val aggressiveCount: Int = 0,
)
