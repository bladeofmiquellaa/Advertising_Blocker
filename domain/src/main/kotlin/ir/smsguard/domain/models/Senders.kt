package ir.smsguard.domain.models

data class SenderReputation(
    val sender: String,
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
    val allowlisted: Boolean,
    val blocklisted: Boolean,
    val autoPromotional: Boolean,
)

data class SenderListEntry(
    val sender: String,
    val displayName: String,
    val note: String?,
    val addedAt: Long,
)

enum class SenderListType { ALLOWED, BLOCKED }
