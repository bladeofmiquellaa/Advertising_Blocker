package ir.smsguard.detection.model

/** Final classification of a message. Persian labels live in Android string resources. */
enum class MessageClassification {
    SAFE,
    SUSPICIOUS,
    PROMOTIONAL,
    PROTECTED,
    UNKNOWN,
}

/** What the notification layer should do with the notification of the analysed message. */
enum class DetectionAction {
    /** Leave the notification alone. */
    KEEP,

    /** Dismiss the notification (only honoured in Active Protection mode). */
    DISMISS,
}

/** Detection sensitivity. The threshold is the minimum final score for a PROMOTIONAL classification. */
enum class Sensitivity(val threshold: Int) {
    CONSERVATIVE(90),
    BALANCED(70),
    STRICT(50),
    AGGRESSIVE(35),
    ;

    /** Scores at or above this value (but below [threshold]) are reported as SUSPICIOUS. */
    val suspiciousThreshold: Int get() = maxOf(30, threshold - 30)

    companion object {
        val DEFAULT = BALANCED
    }
}

/** Logical groups. Each group's total positive contribution is limited by [defaultMaxContribution]. */
enum class RuleGroup(val defaultMaxContribution: Int, val countsAsContentEvidence: Boolean = true) {
    OPT_OUT(80),
    DISCOUNT(50),
    COMMERCIAL_OFFER(50),
    PURCHASE_INVITATION(35),
    FINANCIAL_INCENTIVE(45),
    PROMOTIONAL_DEADLINE(30),
    URL(25),
    PROMOTIONAL_FORMATTING(10, countsAsContentEvidence = false),
    PERSONALIZED_RECOMMENDATION(40),
    SENDER_REPUTATION(20, countsAsContentEvidence = false),
    CUSTOM(100),
}

/** The kind of evidence a [MatchedRule] represents. */
enum class MatchKind {
    RULE,
    CUSTOM_RULE,
    COMBINATION,
    SENDER_REPUTATION,
    SENDER_LIST,
}

/**
 * One piece of evidence that contributed (or was considered) for the score.
 *
 * @property weight the configured weight of the rule.
 * @property appliedWeight what the rule actually added after overlap suppression and group limits.
 * @property suppressed true when the evidence was fully covered by a stronger overlapping rule.
 */
data class MatchedRule(
    val ruleId: String,
    val label: String,
    val group: RuleGroup?,
    val kind: MatchKind,
    val weight: Int,
    val appliedWeight: Int,
    val matchedText: String?,
    val suppressed: Boolean = false,
)

/** Contribution of a whole group, used for transparent explanations. */
data class GroupContribution(
    val group: RuleGroup,
    val rawTotal: Int,
    val maxContribution: Int,
    val applied: Int,
) {
    val limited: Boolean get() = rawTotal > applied && applied >= 0
}

/** Category of an essential message protected from dismissal. */
enum class ProtectionCategory(val id: String, val highConfidence: Boolean) {
    ONE_TIME_PASSWORD("otp", true),
    BANKING_TRANSACTION("banking", true),
    PAYMENT_CONFIRMATION("payment", true),
    SECURITY_ALERT("security", true),
    EMERGENCY("emergency", true),
    DELIVERY_TRACKING("delivery", false),
    ORDER_STATUS("order", false),
    MEDICAL_APPOINTMENT("medical", false),
    GOVERNMENT_SERVICE("government", false),
    BILL_PAYMENT("bill", false),
    PERSONAL_MESSAGE("personal", false),
    ;

    companion object {
        fun fromId(id: String?): ProtectionCategory? = entries.firstOrNull { it.id == id }
    }
}

data class ProtectionMatch(
    val category: ProtectionCategory,
    val matchedText: String?,
)

/** Why the engine reached its decision. Rendered in plain Persian by the UI. */
enum class DecisionReason {
    CONTENT_UNAVAILABLE,
    PROTECTED_ESSENTIAL,
    ALLOWLISTED_SENDER,
    BLOCKLISTED_SENDER,
    SCORE_ABOVE_THRESHOLD,
    INSUFFICIENT_EVIDENCE,
    SCORE_SUSPICIOUS,
    SCORE_BELOW_THRESHOLD,
}

/**
 * Result of the detection engine.
 *
 * The score is a deterministic heuristic score clamped to 0..100. It is **not** a probability.
 */
data class DetectionResult(
    val classification: MessageClassification,
    val rawScore: Int,
    val finalScore: Int,
    val matchedRules: List<MatchedRule>,
    val protectedReason: String?,
    val senderReputationScore: Int,
    val recommendedAction: DetectionAction,
    // Additional explainability data
    val contentScore: Int = 0,
    val senderReputationContribution: Int = 0,
    val threshold: Int = Sensitivity.DEFAULT.threshold,
    val sensitivity: Sensitivity = Sensitivity.DEFAULT,
    val protection: ProtectionMatch? = null,
    val groupContributions: List<GroupContribution> = emptyList(),
    val decisionReason: DecisionReason = DecisionReason.SCORE_BELOW_THRESHOLD,
    /** True when the content evidence alone (without reputation) reached the PROMOTIONAL threshold. */
    val contentAlonePromotional: Boolean = false,
)
