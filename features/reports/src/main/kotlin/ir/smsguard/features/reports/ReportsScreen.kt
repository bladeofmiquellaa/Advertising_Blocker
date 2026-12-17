package ir.smsguard.features.reports

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import ir.smsguard.core.common.IoDispatcher
import ir.smsguard.core.common.TimeProvider
import ir.smsguard.core.designsystem.component.ChartDay
import ir.smsguard.core.designsystem.component.EmptyState
import ir.smsguard.core.designsystem.component.InfoBanner
import ir.smsguard.core.designsystem.component.LabelValue
import ir.smsguard.core.designsystem.component.PromoBarChart
import ir.smsguard.core.designsystem.component.RankedBars
import ir.smsguard.core.designsystem.component.SectionCard
import ir.smsguard.core.designsystem.component.isolate
import ir.smsguard.core.designsystem.component.ruleLabel
import ir.smsguard.core.designsystem.theme.LocalStatusColors
import ir.smsguard.core.localization.Formatters
import ir.smsguard.core.localization.Labels
import ir.smsguard.core.localization.R
import ir.smsguard.detection.model.Sensitivity
import ir.smsguard.domain.models.DailyStatistics
import ir.smsguard.domain.models.RuleCount
import ir.smsguard.domain.models.SenderCount
import ir.smsguard.domain.models.StatisticsSummary
import ir.smsguard.domain.models.StatsPeriod
import ir.smsguard.domain.repositories.StatisticsRepository
import ir.smsguard.domain.usecases.ExportFormat
import ir.smsguard.domain.usecases.ExportReportUseCase
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import javax.inject.Inject

data class ReportsState(
    val period: StatsPeriod = StatsPeriod.WEEK,
    val days: List<DailyStatistics> = emptyList(),
    val summary: StatisticsSummary = StatisticsSummary.EMPTY,
    val chart: List<ChartDay> = emptyList(),
    val topSenders: List<SenderCount> = emptyList(),
    val topRules: List<RuleCount> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ReportsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val statistics: StatisticsRepository,
    private val export: ExportReportUseCase,
    private val time: TimeProvider,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ViewModel() {
    private val period = MutableStateFlow(StatsPeriod.WEEK)

    val state: StateFlow<ReportsState> = period.flatMapLatest { p ->
        val today = time.today()
        val from = today.minusDays((p.days - 1).toLong())
        val fromMillis = from.atStartOfDay(time.zone()).toInstant().toEpochMilli()
        combine(
            statistics.daily(from.toEpochDay(), today.toEpochDay()),
            statistics.topPromotionalSenders(fromMillis, 5),
            statistics.topRules(fromMillis, 5),
        ) { days, senders, rules ->
            ReportsState(p, days, StatisticsSummary.of(days), chart(days, from, today), senders, rules)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReportsState())

    private val _messages = Channel<Int>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private fun chart(days: List<DailyStatistics>, from: LocalDate, to: LocalDate): List<ChartDay> {
        val byDay = days.associateBy { it.epochDay }
        val count = (to.toEpochDay() - from.toEpochDay() + 1).toInt()
        // At most 10 bars stay readable on a phone; longer ranges are bucketed.
        val bucket = maxOf(1, (count + 9) / 10)
        return (0 until count step bucket).map { start ->
            val dates = (start until minOf(count, start + bucket)).map { from.plusDays(it.toLong()) }
            val stats = dates.mapNotNull { byDay[it.toEpochDay()] }
            ChartDay(Formatters.shortDate(dates.last()), stats.sumOf { it.promotional }, stats.sumOf { it.safe + it.protected })
        }
    }

    fun setPeriod(p: StatsPeriod) {
        period.value = p
    }

    fun export(uri: Uri, format: ExportFormat) = viewModelScope.launch {
        val ok = runCatching {
            val report = export.build(period.value.days, includeMessages = false, includeMessageText = false)
            val text = export.render(report, format)
            withContext(io) { context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) } != null }
        }.getOrDefault(false)
        _messages.send(if (ok) R.string.reports_export_success else R.string.reports_export_failed)
    }
}

@Composable
fun ReportsRoute(snackbarHostState: SnackbarHostState, contentPadding: PaddingValues, viewModel: ReportsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(viewModel) { viewModel.messages.collect { snackbarHostState.showSnackbar(context.getString(it)) } }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.CSV.mimeType)) { it?.let { u -> viewModel.export(u, ExportFormat.CSV) } }
    val json = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(ExportFormat.JSON.mimeType)) { it?.let { u -> viewModel.export(u, ExportFormat.JSON) } }
    val status = LocalStatusColors.current

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentPadding.calculateTopPadding() + 8.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(StatsPeriod.DAY to R.string.dash_period_day, StatsPeriod.WEEK to R.string.dash_period_week, StatsPeriod.MONTH to R.string.dash_period_month).forEach { (p, l) ->
                    FilterChip(selected = state.period == p, onClick = { viewModel.setPeriod(p) }, label = { Text(stringResource(l)) })
                }
            }
        }
        val s = state.summary
        if (s.analyzed == 0) {
            item { EmptyState(stringResource(R.string.reports_empty), Icons.Filled.BarChart) }
        } else {
            item {
                SectionCard(title = stringResource(R.string.reports_summary)) {
                    LabelValue(stringResource(R.string.dash_analyzed), Formatters.number(s.analyzed))
                    LabelValue(stringResource(R.string.dash_promotional), Formatters.number(s.promotional))
                    LabelValue(stringResource(R.string.dash_dismissed), Formatters.number(s.dismissed))
                    LabelValue(stringResource(R.string.dash_protected), Formatters.number(s.protected))
                    LabelValue(stringResource(R.string.dash_suspicious), Formatters.number(s.suspicious))
                    LabelValue(stringResource(R.string.dash_promo_percent), Formatters.percent(s.promotionalPercent))
                    LabelValue(stringResource(R.string.reports_false_positives), Formatters.number(s.falsePositives))
                }
            }
            item { SectionCard(title = stringResource(R.string.reports_trend)) { PromoBarChart(state.chart) } }
            item {
                SectionCard(title = stringResource(R.string.reports_top_senders)) {
                    if (state.topSenders.isEmpty()) Text(stringResource(R.string.chart_no_data), style = MaterialTheme.typography.bodySmall)
                    RankedBars(state.topSenders.map { isolate(it.sender) to it.count }, status.promotional)
                }
            }
            item {
                SectionCard(title = stringResource(R.string.reports_top_rules)) {
                    if (state.topRules.isEmpty()) Text(stringResource(R.string.chart_no_data), style = MaterialTheme.typography.bodySmall)
                    RankedBars(state.topRules.map { ruleLabel(it.ruleId, it.label) to it.count }, MaterialTheme.colorScheme.secondary)
                    Text(stringResource(R.string.reports_history_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            item {
                SectionCard(title = stringResource(R.string.reports_sensitivity_usage)) {
                    Sensitivity.entries.forEach { sens ->
                        val count = state.days.sumOf { it.sensitivityUsage[sens] ?: 0 }
                        LabelValue(stringResource(Labels.sensitivity(sens)), stringResource(R.string.reports_count_suffix, Formatters.number(count)))
                    }
                }
            }
        }
        item {
            SectionCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { csv.launch("sms-guard-report.csv") }) { Text(stringResource(R.string.reports_export_csv)) }
                    OutlinedButton(onClick = { json.launch("sms-guard-report.json") }) { Text(stringResource(R.string.reports_export_json)) }
                }
                InfoBanner(stringResource(R.string.reports_export_note))
            }
        }
    }
}
