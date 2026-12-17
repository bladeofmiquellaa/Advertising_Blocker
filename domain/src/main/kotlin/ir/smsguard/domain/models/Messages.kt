package ir.smsguard.domain.models

import ir.smsguard.detection.model.DecisionReason
import ir.smsguard.detection.model.MatchKind
import ir.smsguard.detection.model.MessageClassification
import ir.smsguard.detection.model.ProtectionCategory
import ir.smsguard.detection.model.RuleGroup
import ir.smsguard.detection.model.Sensitivity

/** A message extracted from an SMS app notification. */
data class IncomingMessage(
    val packageName: String,
    val sender: String?,
    val body: String?,
    val isRedacted: Boolean,
    /** Timestamp of the message itself when known (MessagingStyle), else the notification time. */
    val messageTimestamp: Long,
    val receivedAt: Long,
    val notificationKey: String?,
)

enum class DismissalStatus {
    /** The decision did not ask for dismissal. */
    NOT_REQUIRED,

    /** Promotional, but Monitor mode is active so the notification was left alone. */
    MONITOR_ONLY,

    /** Dismissal requested and not yet confirmed. */
    PENDING,
    DISMISSED,
    FAILED,

    /** Promotional, but the notification also contained other messages that are not promotional. */
    SKIPPED_MIXED_CONTENT,

    /** Promotional, but the notification changed while it was analysed; the newer version is analysed instead. */
    SKIPPED_NOTIFICATION_CHANGED,
}

enum class FeedbackType { NOT_PROMOTIONAL, IS_PROMOTIONAL }

data class StoredMatchedRule(
    val ruleId: String,
    val label: String,
    val group: RuleGroup?,
    val kind: MatchKind,
    val weight: Int,
    val appliedWeight: Int,
    val matchedText: String?,
    val suppressed: Boolean,
)

/** One analysed message with its detection result, as stored locally. */
data class DetectionRecord(
    val id: Long,
    val sender: String?,
    val senderKey: String?,
    val packageName: String,
    /** Null when content storage is disabled or the message is sensitive. */
    val body: String?,
    val bodyStored: Boolean,
    val receivedAt: Long,
    val classification: MessageClassification,
    val rawScore: Int,
    val finalScore: Int,
    val contentScore: Int,
    val threshold: Int,
    val sensitivity: Sensitivity,
    val protectionCategory: ProtectionCategory?,
    val reputationScore: Int,
    val reputationContribution: Int,
    val decisionReason: DecisionReason,
    val dismissalStatus: DismissalStatus,
    val protectionMode: ProtectionMode,
    val mainRuleId: String?,
    val mainRuleLabel: String?,
    val feedback: FeedbackType?,
    val matchedRules: List<StoredMatchedRule> = emptyList(),
)

enum class HistorySort { NEWEST, OLDEST, SCORE_HIGH, SCORE_LOW }

data class HistoryFilter(
    val query: String = "",
    val sender: String? = null,
    val classifications: Set<MessageClassification> = emptySet(),
    val onlyDismissed: Boolean = false,
    val minScore: Int = 0,
    val maxScore: Int = 100,
    val fromMillis: Long? = null,
    val toMillis: Long? = null,
    val sort: HistorySort = HistorySort.NEWEST,
)
