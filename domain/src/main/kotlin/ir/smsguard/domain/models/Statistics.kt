package ir.smsguard.domain.models

import ir.smsguard.detection.model.Sensitivity

data class DailyStatistics(
    val epochDay: Long,
    val analyzed: Int,
    val promotional: Int,
    val dismissed: Int,
    val protected: Int,
    val suspicious: Int,
    val safe: Int,
    val unknown: Int,
    val falsePositives: Int,
    val sensitivityUsage: Map<Sensitivity, Int>,
)

data class StatisticsSummary(
    val analyzed: Int,
    val promotional: Int,
    val dismissed: Int,
    val protected: Int,
    val suspicious: Int,
    val safe: Int,
    val unknown: Int,
    val falsePositives: Int,
) {
    val promotionalPercent: Double get() = if (analyzed == 0) 0.0 else promotional * 100.0 / analyzed
    val legitimate: Int get() = safe + protected

    companion object {
        val EMPTY = StatisticsSummary(0, 0, 0, 0, 0, 0, 0, 0)

        fun of(days: List<DailyStatistics>) = StatisticsSummary(
            analyzed = days.sumOf { it.analyzed },
            promotional = days.sumOf { it.promotional },
            dismissed = days.sumOf { it.dismissed },
            protected = days.sumOf { it.protected },
            suspicious = days.sumOf { it.suspicious },
            safe = days.sumOf { it.safe },
            unknown = days.sumOf { it.unknown },
            falsePositives = days.sumOf { it.falsePositives },
        )
    }
}

data class SenderCount(val sender: String, val count: Int)
data class RuleCount(val ruleId: String, val label: String, val count: Int)

enum class StatsPeriod(val days: Int) { DAY(1), WEEK(7), MONTH(30) }
