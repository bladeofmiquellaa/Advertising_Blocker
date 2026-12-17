package ir.smsguard.features.dashboard

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.smsguard.core.designsystem.component.ChoiceDialog
import ir.smsguard.core.designsystem.component.ClassificationBadge
import ir.smsguard.core.designsystem.component.ClickRow
import ir.smsguard.core.designsystem.component.ContentText
import ir.smsguard.core.designsystem.component.EmptyState
import ir.smsguard.core.designsystem.component.InfoBanner
import ir.smsguard.core.designsystem.component.PromoBarChart
import ir.smsguard.core.designsystem.component.SectionCard
import ir.smsguard.core.designsystem.component.StatTile
import ir.smsguard.core.designsystem.component.isolate
import ir.smsguard.core.designsystem.theme.LocalStatusColors
import ir.smsguard.core.localization.Formatters
import ir.smsguard.core.localization.Labels
import ir.smsguard.core.localization.R
import ir.smsguard.detection.model.Sensitivity
import ir.smsguard.domain.models.ProtectionMode
import ir.smsguard.domain.models.StatsPeriod
import ir.smsguard.notification.NotificationAccess

@Composable
fun DashboardRoute(
    onOpenDetails: (Long) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSenders: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenAbout: () -> Unit,
    contentPadding: PaddingValues,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshAccess() }
    DashboardScreen(
        state = state,
        onModeChange = viewModel::setMode,
        onSensitivityChange = viewModel::setSensitivity,
        onPeriodChange = viewModel::setPeriod,
        onOpenDetails = onOpenDetails,
        onOpenHistory = onOpenHistory,
        onOpenSenders = onOpenSenders,
        onOpenRules = onOpenRules,
        onOpenAbout = onOpenAbout,
        contentPadding = contentPadding,
    )
}

@Composable
fun DashboardScreen(
    state: DashboardState,
    onModeChange: (ProtectionMode) -> Boolean,
    onSensitivityChange: (Sensitivity) -> Unit,
    onPeriodChange: (StatsPeriod) -> Unit,
    onOpenDetails: (Long) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSenders: () -> Unit,
    onOpenRules: () -> Unit,
    onOpenAbout: () -> Unit,
    contentPadding: PaddingValues,
) {
    val context = LocalContext.current
    val status = LocalStatusColors.current
    var sensitivityDialog by remember { mutableStateOf(false) }
    val needAccessMsg = stringResource(R.string.mode_active_requires_access)
    val openFailed = stringResource(R.string.settings_open_failed)
    fun openAccess() {
        try {
            context.startActivity(NotificationAccess.settingsIntent(context))
        } catch (e: ActivityNotFoundException) {
            try {
                context.startActivity(NotificationAccess.fallbackSettingsIntent())
            } catch (e2: ActivityNotFoundException) {
                Toast.makeText(context, openFailed, Toast.LENGTH_SHORT).show()
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentPadding.calculateTopPadding() + 8.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Protection status
        item {
            val mode = state.settings.protectionMode
            val active = mode == ProtectionMode.ACTIVE && state.accessGranted
            SectionCard(title = stringResource(R.string.dash_protection_status)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (active) Icons.Filled.GppGood else if (mode == ProtectionMode.DISABLED) Icons.Filled.GppBad else Icons.Filled.Shield,
                        contentDescription = null,
                        tint = when {
                            active -> status.safe
                            mode == ProtectionMode.DISABLED -> status.promotional
                            else -> status.suspicious
                        },
                        modifier = Modifier.size(40.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(Labels.mode(mode)), style = MaterialTheme.typography.headlineSmall)
                        Text(stringResource(Labels.modeDescription(mode)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    val modes = ProtectionMode.entries
                    modes.forEachIndexed { i, m ->
                        SegmentedButton(
                            selected = mode == m,
                            onClick = { if (!onModeChange(m)) Toast.makeText(context, needAccessMsg, Toast.LENGTH_LONG).show() },
                            shape = SegmentedButtonDefaults.itemShape(i, modes.size),
                            label = { Text(stringResource(Labels.mode(m)), maxLines = 1, style = MaterialTheme.typography.labelMedium) },
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (state.accessGranted) Icons.Filled.VerifiedUser else Icons.Filled.Warning, null, tint = if (state.accessGranted) status.safe else status.suspicious, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            stringResource(R.string.dash_access_status) + ": " + stringResource(if (state.accessGranted) R.string.dash_access_granted else R.string.dash_access_denied),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (state.accessGranted) {
                            Text(
                                stringResource(if (state.serviceConnected) R.string.dash_service_connected else R.string.dash_service_disconnected),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (!state.accessGranted) {
                    Button(onClick = ::openAccess, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.dash_grant_access)) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.dash_current_sensitivity) + ": " + stringResource(Labels.sensitivity(state.settings.sensitivity)), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    TextButton(onClick = { sensitivityDialog = true }) { Text(stringResource(R.string.action_edit)) }
                }
            }
        }
        // Statistics
        item {
            SectionCard {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(StatsPeriod.DAY to R.string.dash_period_day, StatsPeriod.WEEK to R.string.dash_period_week, StatsPeriod.MONTH to R.string.dash_period_month).forEach { (p, label) ->
                        FilterChip(selected = state.period == p, onClick = { onPeriodChange(p) }, label = { Text(stringResource(label)) })
                    }
                }
                val s = state.summary
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile(stringResource(R.string.dash_analyzed), Formatters.number(s.analyzed), Modifier.weight(1f), MaterialTheme.colorScheme.primary, Icons.Filled.MarkEmailRead)
                    StatTile(stringResource(R.string.dash_promotional), Formatters.number(s.promotional), Modifier.weight(1f), status.promotional, Icons.Filled.Campaign)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile(stringResource(R.string.dash_dismissed), Formatters.number(s.dismissed), Modifier.weight(1f), status.promotional, Icons.Filled.Block)
                    StatTile(stringResource(R.string.dash_protected), Formatters.number(s.protected), Modifier.weight(1f), status.protected, Icons.Filled.Shield)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatTile(stringResource(R.string.dash_suspicious), Formatters.number(s.suspicious), Modifier.weight(1f), status.suspicious, Icons.Filled.Warning)
                    StatTile(stringResource(R.string.dash_promo_senders), Formatters.number(state.promotionalSenders), Modifier.weight(1f), status.promotional, Icons.Filled.People)
                }
                StatTile(stringResource(R.string.dash_promo_percent), Formatters.percent(s.promotionalPercent), Modifier.fillMaxWidth(), MaterialTheme.colorScheme.secondary)
                InfoBanner(stringResource(R.string.dash_detected_vs_dismissed))
            }
        }
        item {
            SectionCard(title = stringResource(R.string.dash_chart_title)) {
                PromoBarChart(state.chart)
            }
        }
        item {
            SectionCard(title = stringResource(R.string.dash_recent), action = {
                TextButton(onClick = onOpenHistory) { Text(stringResource(R.string.nav_history)) }
            }) {
                if (state.recent.isEmpty()) {
                    EmptyState(stringResource(R.string.dash_recent_empty), Icons.Filled.MarkEmailRead)
                } else {
                    val res = context.resources
                    state.recent.forEach { r ->
                        Row(
                            Modifier.fillMaxWidth().clickable { onOpenDetails(r.id) }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(isolate(r.sender ?: stringResource(R.string.unknown_sender)), style = MaterialTheme.typography.titleSmall)
                                if (r.body != null) ContentText(r.body!!, maxLines = 1)
                                Text(Formatters.dateTime(res, r.receivedAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            ClassificationBadge(r.classification)
                        }
                    }
                }
            }
        }
        item {
            SectionCard(title = stringResource(R.string.dash_more)) {
                ClickRow(stringResource(R.string.nav_history), onOpenHistory, icon = Icons.AutoMirrored.Filled.List)
                ClickRow(stringResource(R.string.nav_senders), onOpenSenders, icon = Icons.Filled.People)
                ClickRow(stringResource(R.string.nav_rules), onOpenRules, icon = Icons.Filled.Gavel)
                ClickRow(stringResource(R.string.nav_about), onOpenAbout, icon = Icons.Filled.Info)
            }
        }
    }

    if (sensitivityDialog) {
        ChoiceDialog(
            title = stringResource(R.string.settings_sensitivity),
            options = Sensitivity.entries,
            selected = state.settings.sensitivity,
            label = { stringResource(Labels.sensitivity(it)) },
            description = { stringResource(Labels.sensitivityDescription(it)) },
            onSelect = onSensitivityChange,
            onDismiss = { sensitivityDialog = false },
            footer = stringResource(R.string.sens_warning),
        )
    }
}
