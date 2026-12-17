package ir.smsguard.core.database.dao

/** Flat projection of a message joined with its detection result. */
data class HistoryRow(
    val id: Long,
    val sender: String?,
    val senderKey: String?,
    val packageName: String,
    val body: String?,
    val bodyStored: Boolean,
    val receivedAt: Long,
    val resultId: Long,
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

data class SenderCountRow(val sender: String, val count: Int)
data class RuleCountRow(val ruleId: String, val label: String, val count: Int)
data class FingerprintClassificationRow(val fingerprint: String, val classification: String)
