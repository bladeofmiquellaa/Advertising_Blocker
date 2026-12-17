package ir.smsguard.features.settings

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import ir.smsguard.core.designsystem.component.ClickRow
import ir.smsguard.core.designsystem.component.ConfirmDialog
import ir.smsguard.core.designsystem.component.InfoBanner
import ir.smsguard.core.designsystem.component.SectionCard
import ir.smsguard.core.designsystem.component.SwitchRow
import ir.smsguard.core.designsystem.component.isolate
import ir.smsguard.core.localization.Formatters
import ir.smsguard.core.localization.Labels
import ir.smsguard.core.localization.R
import ir.smsguard.detection.model.Sensitivity
import ir.smsguard.domain.models.KnownMessagingApps
import ir.smsguard.domain.models.ProtectionMode
import ir.smsguard.domain.models.RetentionPeriod
import ir.smsguard.domain.models.TextScale
import ir.smsguard.domain.models.ThemeMode
import ir.smsguard.notification.NotificationAccess

private enum class Dialog { NONE, MODE, SENSITIVITY, THEME, TEXT, RETENTION, APPS, ESSENTIAL_OFF, CLEAR_HISTORY, CLEAR_STATS, RESET, EXPORT, STORED_INFO }

@Composable
fun SettingsRoute(
    onOpenRules: () -> Unit,
    onOpenSenders: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenAbout: () -> Unit,
    snackbarHostState: SnackbarHostState,
    contentPadding: PaddingValues,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val granted by viewModel.accessGranted.collectAsStateWithLifecycle()
    val connected by viewModel.connected.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var dialog by remember { mutableStateOf(Dialog.NONE) }
    var includeText by remember { mutableStateOf(false) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.refreshAccess() }
    LaunchedEffect(viewModel) { viewModel.events.collect { snackbarHostState.showSnackbar(context.getString(it)) } }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { viewModel.exportData(it, includeText) }
    }
    val needAccess = stringResource(R.string.mode_active_requires_access)
    val openFailed = stringResource(R.string.settings_open_failed)

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentPadding.calculateTopPadding() + 8.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            SectionCard(title = stringResource(R.string.settings_protection)) {
                SwitchRow(
                    title = stringResource(R.string.settings_protection_status),
                    subtitle = stringResource(Labels.mode(s.protectionMode)),
                    checked = s.protectionMode != ProtectionMode.DISABLED,
                    onCheckedChange = { on -> viewModel.setMode(if (on) ProtectionMode.MONITOR else ProtectionMode.DISABLED) },
                )
                ClickRow(stringResource(R.string.settings_mode), { dialog = Dialog.MODE }, subtitle = stringResource(Labels.mode(s.protectionMode)))
                ClickRow(stringResource(R.string.settings_sensitivity), { dialog = Dialog.SENSITIVITY }, subtitle = stringResource(Labels.sensitivity(s.sensitivity)))
                SwitchRow(
                    title = stringResource(R.string.settings_essential),
                    subtitle = stringResource(R.string.settings_essential_desc),
                    checked = s.essentialProtection,
                    onCheckedChange = { on -> if (on) viewModel.setEssential(true) else dialog = Dialog.ESSENTIAL_OFF },
                )
                ClickRow(stringResource(R.string.settings_apps), { dialog = Dialog.APPS }, subtitle = stringResource(R.string.settings_apps_desc, Formatters.number(s.monitoredPackages.size)), icon = Icons.Filled.Apps)
                ClickRow(
                    stringResource(R.string.settings_access),
                    {
                        try {
                            context.startActivity(NotificationAccess.settingsIntent(context))
                        } catch (e: ActivityNotFoundException) {
                            try { context.startActivity(NotificationAccess.fallbackSettingsIntent()) } catch (e2: ActivityNotFoundException) {
                                Toast.makeText(context, openFailed, Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    subtitle = stringResource(if (granted) R.string.dash_access_granted else R.string.dash_access_denied) +
                        if (granted) " • " + stringResource(if (connected) R.string.dash_service_connected else R.string.dash_service_disconnected) else "",
                    icon = Icons.Filled.NotificationsActive,
                )
            }
        }
        item {
            SectionCard(title = stringResource(R.string.settings_detection)) {
                SwitchRow(stringResource(R.string.settings_detect_optout), s.optOutDetection, viewModel::setOptOut)
                SwitchRow(stringResource(R.string.settings_detect_discount), s.discountDetection, viewModel::setDiscount)
                SwitchRow(stringResource(R.string.settings_detect_links), s.linkDetection, viewModel::setLinks)
                SwitchRow(stringResource(R.string.settings_reputation), s.senderReputation, viewModel::setReputation, subtitle = stringResource(R.string.settings_reputation_desc))
                SwitchRow(stringResource(R.string.settings_learning), s.learnFromFeedback, viewModel::setLearning, subtitle = stringResource(R.string.settings_learning_desc))
                ClickRow(stringResource(R.string.settings_custom_rules), onOpenRules, icon = Icons.Filled.Gavel)
                ClickRow(stringResource(R.string.settings_senders), onOpenSenders, icon = Icons.Filled.People)
            }
        }
        item {
            SectionCard(title = stringResource(R.string.settings_appearance)) {
                ClickRow(stringResource(R.string.settings_appearance), { dialog = Dialog.THEME }, subtitle = stringResource(Labels.theme(s.themeMode)))
                ClickRow(stringResource(R.string.settings_text_size), { dialog = Dialog.TEXT }, subtitle = stringResource(Labels.textScale(s.textScale)))
            }
        }
        item {
            SectionCard(title = stringResource(R.string.settings_privacy)) {
                ClickRow(stringResource(R.string.settings_retention), { dialog = Dialog.RETENTION }, subtitle = stringResource(Labels.retention(s.retention)))
                SwitchRow(stringResource(R.string.settings_store_content), s.storeMessageContent, viewModel::setStoreContent, subtitle = stringResource(R.string.settings_store_content_desc))
                SwitchRow(
                    stringResource(R.string.settings_store_sensitive),
                    s.storeSensitiveContent,
                    viewModel::setStoreSensitive,
                    subtitle = stringResource(R.string.settings_store_sensitive_desc),
                    enabled = s.storeMessageContent,
                )
                ClickRow(stringResource(R.string.settings_history), onOpenHistory, icon = Icons.Filled.History)
                ClickRow(stringResource(R.string.settings_clear_history), { dialog = Dialog.CLEAR_HISTORY })
                ClickRow(stringResource(R.string.settings_clear_stats), { dialog = Dialog.CLEAR_STATS })
                ClickRow(stringResource(R.string.settings_export), { dialog = Dialog.EXPORT }, subtitle = stringResource(R.string.settings_export_desc))
                ClickRow(stringResource(R.string.settings_reset), { dialog = Dialog.RESET })
                ClickRow(stringResource(R.string.settings_stored_info), { dialog = Dialog.STORED_INFO })
            }
        }
        item {
            SectionCard(title = stringResource(R.string.settings_about)) {
                ClickRow(stringResource(R.string.nav_about), onOpenAbout, icon = Icons.Filled.Info)
            }
        }
    }

    when (dialog) {
        Dialog.NONE -> Unit
        Dialog.MODE -> ChoiceDialog(
            title = stringResource(R.string.settings_mode),
            options = ProtectionMode.entries,
            selected = s.protectionMode,
            label = { stringResource(Labels.mode(it)) },
            description = { stringResource(Labels.modeDescription(it)) },
            onSelect = { if (!viewModel.setMode(it)) Toast.makeText(context, needAccess, Toast.LENGTH_LONG).show() },
            onDismiss = { dialog = Dialog.NONE },
        )
        Dialog.SENSITIVITY -> ChoiceDialog(
            title = stringResource(R.string.settings_sensitivity),
            options = Sensitivity.entries,
            selected = s.sensitivity,
            label = { stringResource(Labels.sensitivity(it)) },
            description = { stringResource(Labels.sensitivityDescription(it)) },
            onSelect = viewModel::setSensitivity,
            onDismiss = { dialog = Dialog.NONE },
            footer = stringResource(R.string.sens_warning),
        )
        Dialog.THEME -> ChoiceDialog(stringResource(R.string.settings_appearance), ThemeMode.entries, s.themeMode, { stringResource(Labels.theme(it)) }, viewModel::setTheme, { dialog = Dialog.NONE })
        Dialog.TEXT -> ChoiceDialog(stringResource(R.string.settings_text_size), TextScale.entries, s.textScale, { stringResource(Labels.textScale(it)) }, viewModel::setTextScale, { dialog = Dialog.NONE })
        Dialog.RETENTION -> ChoiceDialog(stringResource(R.string.settings_retention), RetentionPeriod.entries, s.retention, { stringResource(Labels.retention(it)) }, viewModel::setRetention, { dialog = Dialog.NONE })
        Dialog.APPS -> AppsDialog(s.monitoredPackages, viewModel::addPackage, viewModel::removePackage) { dialog = Dialog.NONE }
        Dialog.ESSENTIAL_OFF -> ConfirmDialog(stringResource(R.string.settings_essential), stringResource(R.string.settings_essential_off_confirm), stringResource(R.string.action_ok), { viewModel.setEssential(false) }, { dialog = Dialog.NONE }, destructive = true)
        Dialog.CLEAR_HISTORY -> ConfirmDialog(stringResource(R.string.settings_clear_history), stringResource(R.string.settings_clear_history_confirm), stringResource(R.string.action_clear), viewModel::clearHistory, { dialog = Dialog.NONE }, destructive = true)
        Dialog.CLEAR_STATS -> ConfirmDialog(stringResource(R.string.settings_clear_stats), stringResource(R.string.settings_clear_stats_confirm), stringResource(R.string.action_clear), viewModel::clearStatistics, { dialog = Dialog.NONE }, destructive = true)
        Dialog.RESET -> ConfirmDialog(stringResource(R.string.settings_reset), stringResource(R.string.settings_reset_confirm), stringResource(R.string.action_ok), viewModel::resetSettings, { dialog = Dialog.NONE }, destructive = true)
        Dialog.STORED_INFO -> AlertDialog(
            onDismissRequest = { dialog = Dialog.NONE },
            title = { Text(stringResource(R.string.settings_stored_info)) },
            text = { Text(stringResource(R.string.settings_stored_info_text)) },
            confirmButton = { TextButton(onClick = { dialog = Dialog.NONE }) { Text(stringResource(R.string.action_close)) } },
        )
        Dialog.EXPORT -> AlertDialog(
            onDismissRequest = { dialog = Dialog.NONE },
            title = { Text(stringResource(R.string.settings_export)) },
            text = {
                Column {
                    Text(stringResource(R.string.settings_export_desc))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = includeText, onCheckedChange = { includeText = it })
                        Text(stringResource(R.string.settings_export_include_text))
                    }
                }
            },
            confirmButton = { TextButton(onClick = { dialog = Dialog.NONE; exportLauncher.launch("sms-guard-data.json") }) { Text(stringResource(R.string.action_ok)) } },
            dismissButton = { TextButton(onClick = { dialog = Dialog.NONE }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
}

@Composable
private fun AppsDialog(packages: Set<String>, onAdd: (String) -> Boolean, onRemove: (String) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_apps)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoBanner(stringResource(R.string.settings_apps_note))
                packages.sorted().forEach { p ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            val name = when (p) {
                                KnownMessagingApps.SAMSUNG_MESSAGES -> stringResource(R.string.app_samsung_messages)
                                KnownMessagingApps.GOOGLE_MESSAGES -> stringResource(R.string.app_google_messages)
                                else -> null
                            }
                            if (name != null) Text(name, style = MaterialTheme.typography.bodyMedium)
                            Text(isolate(p), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        IconButton(onClick = { onRemove(p) }) { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_delete)) }
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it; error = false },
                    singleLine = true,
                    isError = error,
                    label = { Text(stringResource(R.string.settings_apps_add_hint)) },
                    supportingText = if (error) ({ Text(stringResource(R.string.settings_apps_invalid)) }) else null,
                    trailingIcon = {
                        TextButton(onClick = { if (onAdd(text)) text = "" else error = true }) { Text(stringResource(R.string.action_add)) }
                    },
                )
                Text(stringResource(R.string.settings_apps_suggestions), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (SettingsViewModel.SUGGESTED_PACKAGES + KnownMessagingApps.defaults).filter { it !in packages }.forEach { p ->
                        AssistChip(onClick = { onAdd(p) }, label = { Text(isolate(p)) })
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
}
