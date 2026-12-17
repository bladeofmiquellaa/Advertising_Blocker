package ir.smsguard.detection.reputation

import ir.smsguard.detection.model.SenderReputationStats
import kotlin.math.roundToInt

/**
 * Bounded, conservative sender reputation.
 *
 * Safeguards against self-reinforcing errors:
 * - Nothing is inferred before [MIN_SAMPLES] messages (user feedback counts immediately).
 * - The contribution is limited to ±[MAX_CONTRIBUTION] points, so reputation alone can never reach the
 *   promotional threshold; the engine additionally ignores a positive contribution when the content
 *   itself carries little promotional evidence.
 * - Senders that also sent protected (essential) messages, or that the user marked as legitimate, get a
 *   lower positive cap: banks and shops send both kinds of messages.
 * - Promotional counts are only incremented from content-based decisions (see domain layer).
 */
object ReputationCalculator {
    const val MIN_SAMPLES = 5
    const val MAX_CONTRIBUTION = 20
    const val MIXED_SENDER_CAP = 10
    const val CORRECTED_SENDER_CAP = 5
    const val FEEDBACK_WEIGHT = 3
    const val AUTO_PROMOTIONAL_RATIO = 0.8

    /** 0..100 where 50 is neutral and higher means more promotional history. */
    fun score(stats: SenderReputationStats?, learnFromFeedback: Boolean = true): Int {
        val ratio = ratio(stats, learnFromFeedback) ?: return 50
        return (ratio * 100).roundToInt().coerceIn(0, 100)
    }

    fun contribution(stats: SenderReputationStats?, learnFromFeedback: Boolean = true): Int {
        if (stats == null) return 0
        val ratio = ratio(stats, learnFromFeedback) ?: return 0
        var value = when {
            ratio >= 0.6 -> ((ratio - 0.5) / 0.5 * MAX_CONTRIBUTION).roundToInt()
            ratio <= 0.4 -> -((0.5 - ratio) / 0.5 * MAX_CONTRIBUTION).roundToInt()
            else -> 0
        }
        if (value > 0) {
            if (stats.protectedCount > 0) value = minOf(value, MIXED_SENDER_CAP)
            if (learnFromFeedback && stats.userConfirmedNormal > 0) value = minOf(value, CORRECTED_SENDER_CAP)
        }
        return value.coerceIn(-MAX_CONTRIBUTION, MAX_CONTRIBUTION)
    }

    fun isAutoPromotional(stats: SenderReputationStats?, learnFromFeedback: Boolean = true): Boolean {
        if (stats == null || stats.totalMessages < MIN_SAMPLES) return false
        if (learnFromFeedback && stats.userConfirmedNormal > 0) return false
        val ratio = ratio(stats, learnFromFeedback) ?: return false
        return ratio >= AUTO_PROMOTIONAL_RATIO
    }

    private fun ratio(stats: SenderReputationStats?, learn: Boolean): Double? {
        if (stats == null) return null
        val feedback = if (learn) stats.userConfirmedPromotional + stats.userConfirmedNormal else 0
        if (stats.totalMessages < MIN_SAMPLES && feedback == 0) return null
        val positive = stats.promotionalCount + if (learn) FEEDBACK_WEIGHT * stats.userConfirmedPromotional else 0
        val negative = stats.normalCount + stats.protectedCount + if (learn) FEEDBACK_WEIGHT * stats.userConfirmedNormal else 0
        val total = positive + negative
        if (total == 0) return null
        return positive.toDouble() / total
    }
}
