package ir.smsguard.domain.usecases

import ir.smsguard.core.common.TimeProvider
import ir.smsguard.domain.models.DailyStatistics
import ir.smsguard.domain.repositories.MessageRepository
import ir.smsguard.domain.repositories.StatisticsRepository
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import javax.inject.Inject

enum class ExportFormat(val mimeType: String, val extension: String) {
    CSV("text/csv", "csv"),
    JSON("application/json", "json"),
}

@Serializable
data class ReportDay(
    val date: String,
    val analyzed: Int,
    val promotional: Int,
    val dismissed: Int,
    val protected: Int,
    val suspicious: Int,
    val safe: Int,
    val unknown: Int,
    val falsePositives: Int,
    val sensitivityUsage: Map<String, Int>,
)

@Serializable
data class ReportCount(val key: String, val count: Int)

@Serializable
data class ReportMessage(
    val receivedAt: Long,
    val sender: String?,
    val classification: String,
    val finalScore: Int,
    val dismissal: String,
    /** Only present when the user explicitly chose to include message text. */
    val body: String? = null,
)

@Serializable
data class Report(
    val generatedAt: Long,
    val fromDate: String,
    val toDate: String,
    val days: List<ReportDay>,
    val topPromotionalSenders: List<ReportCount>,
    val topRules: List<ReportCount>,
    val messages: List<ReportMessage>,
)

/**
 * Builds local reports. Raw SMS text is excluded unless [includeMessageText] is explicitly true.
 * The result is written by the UI to a file the user picks through the system file picker.
 */
class ExportReportUseCase @Inject constructor(
    private val statisticsRepository: StatisticsRepository,
    private val messageRepository: MessageRepository,
    private val timeProvider: TimeProvider,
) {
    suspend fun build(days: Int, includeMessages: Boolean, includeMessageText: Boolean): Report {
        val today = timeProvider.today()
        val from = today.minusDays((days - 1).toLong())
        val fromMillis = from.atStartOfDay(timeProvider.zone()).toInstant().toEpochMilli()
        val stats = statisticsRepository.dailySnapshot(from.toEpochDay(), today.toEpochDay())
        return Report(
            generatedAt = timeProvider.nowMillis(),
            fromDate = from.toString(),
            toDate = today.toString(),
            days = stats.map { it.toReportDay() },
            topPromotionalSenders = statisticsRepository.topPromotionalSendersSnapshot(fromMillis, 20).map { ReportCount(it.sender, it.count) },
            topRules = statisticsRepository.topRulesSnapshot(fromMillis, 20).map { ReportCount(it.ruleId, it.count) },
            messages = if (!includeMessages) emptyList() else messageRepository.snapshot(fromMillis, MAX_MESSAGES).map {
                ReportMessage(
                    receivedAt = it.receivedAt,
                    sender = it.sender,
                    classification = it.classification.name,
                    finalScore = it.finalScore,
                    dismissal = it.dismissalStatus.name,
                    body = if (includeMessageText) it.body else null,
                )
            },
        )
    }

    fun render(report: Report, format: ExportFormat): String = when (format) {
        ExportFormat.JSON -> json.encodeToString(Report.serializer(), report)
        ExportFormat.CSV -> toCsv(report)
    }

    private fun toCsv(report: Report): String = buildString {
        append("section,date,analyzed,promotional,dismissed,protected,suspicious,safe,unknown,false_positives\n")
        report.days.forEach { d ->
            append(listOf("daily", d.date, d.analyzed, d.promotional, d.dismissed, d.protected, d.suspicious, d.safe, d.unknown, d.falsePositives).joinToString(","))
            append('\n')
        }
        append("\nsection,key,count\n")
        report.topPromotionalSenders.forEach { append("top_sender,${csv(it.key)},${it.count}\n") }
        report.topRules.forEach { append("top_rule,${csv(it.key)},${it.count}\n") }
        if (report.messages.isNotEmpty()) {
            append("\nsection,received_at,sender,classification,final_score,dismissal,body\n")
            report.messages.forEach { m ->
                append(listOf("message", m.receivedAt, csv(m.sender.orEmpty()), m.classification, m.finalScore, m.dismissal, csv(m.body.orEmpty())).joinToString(","))
                append('\n')
            }
        }
    }

    private fun DailyStatistics.toReportDay() = ReportDay(
        date = LocalDate.ofEpochDay(epochDay).toString(),
        analyzed = analyzed,
        promotional = promotional,
        dismissed = dismissed,
        protected = protected,
        suspicious = suspicious,
        safe = safe,
        unknown = unknown,
        falsePositives = falsePositives,
        sensitivityUsage = sensitivityUsage.mapKeys { it.key.name },
    )

    companion object {
        const val MAX_MESSAGES = 10_000
        private val json = Json { prettyPrint = true; encodeDefaults = true }

        /** RFC 4180 quoting; also neutralises spreadsheet formula injection. */
        fun csv(value: String): String {
            var v = value.replace("\r", " ").replace("\n", " ")
            if (v.isNotEmpty() && v[0] in "=+-@") v = "'$v"
            return if (v.any { it == ',' || it == '"' }) "\"" + v.replace("\"", "\"\"") + "\"" else v
        }
    }
}
