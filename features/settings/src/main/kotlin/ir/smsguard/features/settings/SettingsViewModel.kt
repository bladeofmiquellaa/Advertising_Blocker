package ir.smsguard.features.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import ir.smsguard.core.common.IoDispatcher
import ir.smsguard.core.localization.R
import ir.smsguard.detection.model.Sensitivity
import ir.smsguard.domain.models.AppSettings
import ir.smsguard.domain.models.ProtectionMode
import ir.smsguard.domain.models.RetentionPeriod
import ir.smsguard.domain.models.TextScale
import ir.smsguard.domain.models.ThemeMode
import ir.smsguard.domain.repositories.MessageRepository
import ir.smsguard.domain.repositories.SenderRepository
import ir.smsguard.domain.repositories.SettingsRepository
import ir.smsguard.domain.repositories.StatisticsRepository
import ir.smsguard.domain.usecases.ApplyRetentionPolicyUseCase
import ir.smsguard.domain.usecases.ExportFormat
import ir.smsguard.domain.usecases.ExportReportUseCase
import ir.smsguard.notification.NotificationAccess
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: SettingsRepository,
    private val messages: MessageRepository,
    private val statistics: StatisticsRepository,
    private val senders: SenderRepository,
    private val exportReport: ExportReportUseCase,
    private val retention: ApplyRetentionPolicyUseCase,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ViewModel() {
    val state: StateFlow<AppSettings> = settings.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val _access = MutableStateFlow(NotificationAccess.isGranted(context))
    val accessGranted: StateFlow<Boolean> = _access.asStateFlow()
    val connected: StateFlow<Boolean> = NotificationAccess.connected

    private val _events = Channel<Int>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    fun refreshAccess() {
        _access.value = NotificationAccess.isGranted(context)
        if (_access.value && !NotificationAccess.connected.value) NotificationAccess.requestRebind(context)
    }

    fun setMode(mode: ProtectionMode): Boolean {
        if (mode == ProtectionMode.ACTIVE && !NotificationAccess.isGranted(context)) return false
        launch { settings.setProtectionMode(mode) }
        return true
    }

    fun setSensitivity(s: Sensitivity) = launch { settings.setSensitivity(s) }
    fun setEssential(v: Boolean) = launch { settings.setEssentialProtection(v) }
    fun setOptOut(v: Boolean) = launch { settings.setOptOutDetection(v) }
    fun setDiscount(v: Boolean) = launch { settings.setDiscountDetection(v) }
    fun setLinks(v: Boolean) = launch { settings.setLinkDetection(v) }
    fun setReputation(v: Boolean) = launch { settings.setSenderReputation(v) }
    fun setLearning(v: Boolean) = launch { settings.setLearnFromFeedback(v) }
    fun setTheme(t: ThemeMode) = launch { settings.setThemeMode(t) }
    fun setTextScale(t: TextScale) = launch { settings.setTextScale(t) }
    fun setStoreContent(v: Boolean) = launch { settings.setStoreMessageContent(v) }
    fun setStoreSensitive(v: Boolean) = launch { settings.setStoreSensitiveContent(v) }

    fun setRetention(r: RetentionPeriod) = launch {
        settings.setRetention(r)
        retention(force = true)
    }

    fun addPackage(pkg: String): Boolean {
        val p = pkg.trim()
        if (!PACKAGE_REGEX.matches(p) || p == context.packageName) return false
        launch { settings.setMonitoredPackages(state.value.monitoredPackages + p) }
        return true
    }

    fun removePackage(pkg: String) = launch { settings.setMonitoredPackages(state.value.monitoredPackages - pkg) }

    fun clearHistory() = launch(R.string.done) { messages.deleteAll() }
    fun clearStatistics() = launch(R.string.done) {
        statistics.clear()
        senders.clearReputation()
    }
    fun resetSettings() = launch(R.string.done) { settings.reset() }

    fun exportData(uri: Uri, includeText: Boolean) = viewModelScope.launch {
        val ok = runCatching {
            val report = exportReport.build(days = 3650, includeMessages = true, includeMessageText = includeText)
            val text = exportReport.render(report, ExportFormat.JSON)
            withContext(io) { context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(text.toByteArray()) } != null }
        }.getOrDefault(false)
        _events.send(if (ok) R.string.reports_export_success else R.string.reports_export_failed)
    }

    private fun launch(message: Int? = null, block: suspend () -> Unit) {
        viewModelScope.launch {
            block()
            if (message != null) _events.send(message)
        }
    }

    companion object {
        val PACKAGE_REGEX = Regex("^[a-zA-Z][a-zA-Z0-9_]*(\\.[a-zA-Z][a-zA-Z0-9_]*)+$")
        val SUGGESTED_PACKAGES = listOf("com.android.mms", "com.android.messaging", "com.textra")
    }
}
