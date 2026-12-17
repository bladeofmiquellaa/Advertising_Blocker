package ir.smsguard.detection.model

/** Raw message given to the engine. The original text is never modified. */
data class DetectionInput(
    val sender: String?,
    val body: String?,
    /** True when the system redacted the notification content (e.g. sensitive content hidden). */
    val isRedacted: Boolean = false,
)

enum class SenderListStatus { NONE, ALLOWED, BLOCKED }

/** Locally stored statistics used for reputation. */
data class SenderReputationStats(
    val totalMessages: Int = 0,
    val promotionalCount: Int = 0,
    val normalCount: Int = 0,
    val protectedCount: Int = 0,
    val userConfirmedPromotional: Int = 0,
    val userConfirmedNormal: Int = 0,
)

/** Override of a built-in rule configured by the user. */
data class RuleOverride(
    val ruleId: String,
    val enabled: Boolean,
    val weight: Int,
)

/** Runtime configuration for one analysis. */
data class DetectionConfig(
    val sensitivity: Sensitivity = Sensitivity.DEFAULT,
    val essentialProtectionEnabled: Boolean = true,
    val optOutDetectionEnabled: Boolean = true,
    val discountDetectionEnabled: Boolean = true,
    val linkDetectionEnabled: Boolean = true,
    val senderReputationEnabled: Boolean = true,
    val learnFromFeedback: Boolean = true,
    val ruleOverrides: Map<String, RuleOverride> = emptyMap(),
    val groupMaxOverrides: Map<RuleGroup, Int> = emptyMap(),
    val customRules: List<ir.smsguard.detection.rules.CustomRule> = emptyList(),
    val senderListStatus: SenderListStatus = SenderListStatus.NONE,
    val senderReputation: SenderReputationStats? = null,
)
