package ir.smsguard.features.dashboard

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import ir.smsguard.core.common.TimeProvider
import ir.smsguard.core.designsystem.component.ChartDay
import ir.smsguard.core.localization.Formatters
import ir.smsguard.detection.model.Sensitivity
import ir.smsguard.domain.models.AppSettings
import ir.smsguard.domain.models.DetectionRecord
import ir.smsguard.domain.models.ProtectionMode
import ir.smsguard.domain.models.StatisticsSummary
import ir.smsguard.domain.models.StatsPeriod
import ir.smsguard.domain.repositories.MessageRepository
import ir.smsguard.domain.repositories.SenderRepository
import ir.smsguard.domain.repositories.SettingsRepository
import ir.smsguard.domain.repositories.StatisticsRepository
import ir.smsguard.notification.NotificationAccess
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import javax.inject.Inject

data class DashboardState(
    val loading: Boolean = true,
    val settings: AppSettings = AppSettings(),
    val accessGranted: Boolean = false,
    val serviceConnected: Boolean = false,
    val period: StatsPeriod = StatsPeriod.DAY,
    val summary: StatisticsSummary = StatisticsSummary.EMPTY,
    val promotionalSenders: Int = 0,
    val chart: List<ChartDay> = emptyList(),
    val recent: List<DetectionRecord> = emptyList(),
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settingsRepository: SettingsRepository,
    statisticsRepository: StatisticsRepository,
    messageRepository: MessageRepository,
    senderRepository: SenderRepository,
    private val time: TimeProvider,
) : ViewModel() {

    private val period = MutableStateFlow(StatsPeriod.DAY)
    private val accessGranted = MutableStateFlow(NotificationAccess.isGranted(context))

    private val today: LocalDate get() = time.today()

    private val summary = period.flatMapLatest { p ->
        statisticsRepository.daily(today.minusDays((p.days - 1).toLong()).toEpochDay(), today.toEpochDay())
            .map { StatisticsSummary.of(it) }
    }

    private val chart = statisticsRepository.daily(today.minusDays(6).toEpochDay(), today.toEpochDay()).map { days ->
        val byDay = days.associateBy { it.epochDay }
        (6 downTo 0).map { offset ->
            val d = today.minusDays(offset.toLong())
            val s = byDay[d.toEpochDay()]
            ChartDay(Formatters.shortDate(d), s?.promotional ?: 0, (s?.safe ?: 0) + (s?.protected ?: 0))
        }
    }

    private data class Partial(val settings: AppSettings, val granted: Boolean, val connected: Boolean, val period: StatsPeriod)

    val state: StateFlow<DashboardState> = combine(
        combine(settingsRepository.settings, accessGranted, NotificationAccess.connected, period) { s, g, c, p -> Partial(s, g, c, p) },
        summary,
        senderRepository.promotionalSenderCount(),
        chart,
        messageRepository.recent(5),
    ) { partial, sum, senders, chartDays, recent ->
        DashboardState(
            loading = false,
            settings = partial.settings,
            accessGranted = partial.granted,
            serviceConnected = partial.connected,
            period = partial.period,
            summary = sum,
            promotionalSenders = senders,
            chart = chartDays,
            recent = recent,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardState())

    fun refreshAccess() {
        accessGranted.value = NotificationAccess.isGranted(context)
        if (accessGranted.value && !NotificationAccess.connected.value) NotificationAccess.requestRebind(context)
    }

    fun setPeriod(p: StatsPeriod) {
        period.value = p
    }

    /** Active protection is only enabled once notification access exists. Returns false if refused. */
    fun setMode(mode: ProtectionMode): Boolean {
        if (mode == ProtectionMode.ACTIVE && !NotificationAccess.isGranted(context)) return false
        viewModelScope.launch { settingsRepository.setProtectionMode(mode) }
        return true
    }

    fun setSensitivity(s: Sensitivity) {
        viewModelScope.launch { settingsRepository.setSensitivity(s) }
    }
}
