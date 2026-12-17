package ir.smsguard.features.rules

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.smsguard.core.designsystem.component.ConfirmDialog
import ir.smsguard.core.designsystem.component.EmptyState
import ir.smsguard.core.designsystem.component.InfoBanner
import ir.smsguard.core.designsystem.component.SectionCard
import ir.smsguard.core.designsystem.component.isolate
import ir.smsguard.core.designsystem.component.ruleLabel
import ir.smsguard.core.localization.Formatters
import ir.smsguard.core.localization.Labels
import ir.smsguard.core.localization.R
import ir.smsguard.detection.model.RuleGroup
import ir.smsguard.detection.rules.CustomRule
import ir.smsguard.detection.rules.CustomRuleType
import ir.smsguard.domain.models.AppSettings
import ir.smsguard.domain.models.BuiltInRuleState

@Composable
fun RulesRoute(snackbarHostState: SnackbarHostState, contentPadding: PaddingValues, viewModel: RulesViewModel = hiltViewModel()) {
    val config by viewModel.configuration.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var editing by remember { mutableStateOf<CustomRule?>(null) }
    var weightFor by remember { mutableStateOf<BuiltInRuleState?>(null) }
    var confirmRestore by remember { mutableStateOf(false) }
    var deleteId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { m ->
            val args = m.args.map { it.toIntOrNull()?.let(Formatters::number) ?: it }.toTypedArray()
            snackbarHostState.showSnackbar(context.getString(m.res, *args))
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> uri?.let(viewModel::export) }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(viewModel::import) }

    val c = config
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = contentPadding.calculateTopPadding() + 8.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { InfoBanner(stringResource(R.string.rules_intro)) }
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { editing = CustomRule("", "", CustomRuleType.KEYWORD, "", 30) }) { Text(stringResource(R.string.rules_add_custom)) }
                OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }) { Text(stringResource(R.string.rules_import)) }
                OutlinedButton(onClick = { exportLauncher.launch("sms-guard-rules.json") }) { Text(stringResource(R.string.rules_export)) }
                OutlinedButton(onClick = { confirmRestore = true }) { Text(stringResource(R.string.rules_restore)) }
            }
        }
        if (c != null) {
            item {
                SectionCard(title = stringResource(R.string.rules_custom)) {
                    if (c.custom.isEmpty()) {
                        Text(stringResource(R.string.rules_custom_empty), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    c.custom.forEach { rule ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(rule.name, style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    typeLabel(rule.type) + " • " + isolate(rule.pattern) + " • " + stringResource(R.string.rules_weight, ir.smsguard.core.designsystem.component.signed(rule.weight)),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                )
                            }
                            Switch(checked = rule.enabled, onCheckedChange = { viewModel.save(rule.copy(enabled = it)) })
                            IconButton(onClick = { editing = rule }) { Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.action_edit)) }
                            IconButton(onClick = { deleteId = rule.id }) { Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.action_delete)) }
                        }
                    }
                }
            }
            val byGroup = c.builtIn.groupBy { it.group }
            RuleGroup.entries.filter { byGroup.containsKey(it) }.forEach { group ->
                item(key = group.name) {
                    val cap = c.groups.firstOrNull { it.group == group }?.maxContribution ?: group.defaultMaxContribution
                    SectionCard(title = stringResource(Labels.group(group))) {
                        Text(stringResource(R.string.rules_group_max, Formatters.number(cap)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (!groupEnabled(group, settings)) InfoBanner(stringResource(R.string.rules_disabled_group_note))
                        byGroup.getValue(group).forEach { r ->
                            Row(Modifier.fillMaxWidth().clickable { weightFor = r }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(ruleLabel(r.id, r.id), style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        stringResource(R.string.rules_weight, Formatters.number(r.weight)) + if (r.modified) " • " + stringResource(R.string.rules_modified) else "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(checked = r.enabled, onCheckedChange = { viewModel.setEnabled(r.id, it) })
                            }
                        }
                    }
                }
            }
        } else {
            item { EmptyState(stringResource(R.string.loading), Icons.Filled.Edit) }
        }
    }

    editing?.let { rule ->
        CustomRuleDialog(
            initial = rule,
            validate = viewModel::validate,
            test = viewModel::test,
            onSave = { viewModel.save(it) },
            onDismiss = { editing = null },
        )
    }
    weightFor?.let { r ->
        var w by remember(r.id) { mutableIntStateOf(r.weight) }
        AlertDialog(
            onDismissRequest = { weightFor = null },
            title = { Text(ruleLabel(r.id, r.id)) },
            text = {
                Column {
                    Text(stringResource(R.string.rules_weight, Formatters.number(w)))
                    Slider(value = w.toFloat(), onValueChange = { w = it.toInt() }, valueRange = 0f..100f, steps = 19)
                    Text(stringResource(R.string.rules_default_weight, Formatters.number(r.defaultWeight)), style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { viewModel.setWeight(r.id, w); weightFor = null }) { Text(stringResource(R.string.action_save)) } },
            dismissButton = { TextButton(onClick = { weightFor = null }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }
    if (confirmRestore) {
        ConfirmDialog(stringResource(R.string.rules_restore), stringResource(R.string.rules_restore_confirm), stringResource(R.string.action_ok), viewModel::restoreDefaults, { confirmRestore = false })
    }
    deleteId?.let { id ->
        ConfirmDialog(stringResource(R.string.action_delete), stringResource(R.string.rules_delete_confirm), stringResource(R.string.action_delete), { viewModel.deleteCustom(id) }, { deleteId = null }, destructive = true)
    }
}

private fun groupEnabled(group: RuleGroup, s: AppSettings) = when (group) {
    RuleGroup.OPT_OUT -> s.optOutDetection
    RuleGroup.DISCOUNT -> s.discountDetection
    RuleGroup.URL -> s.linkDetection
    else -> true
}

@Composable
private fun typeLabel(t: CustomRuleType) = stringResource(
    when (t) {
        CustomRuleType.KEYWORD -> R.string.rules_type_keyword
        CustomRuleType.PHRASE -> R.string.rules_type_phrase
        CustomRuleType.REGEX -> R.string.rules_type_regex
    },
)

@Composable
private fun CustomRuleDialog(
    initial: CustomRule,
    validate: (CustomRule) -> Int?,
    test: (CustomRule, String) -> Boolean?,
    onSave: (CustomRule) -> Unit,
    onDismiss: () -> Unit,
) {
    var rule by remember { mutableStateOf(initial) }
    var error by remember { mutableStateOf<Int?>(null) }
    var testText by remember { mutableStateOf("") }
    var testResult by remember { mutableStateOf<Boolean?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial.id.isBlank()) R.string.rules_add_custom else R.string.rules_edit_custom)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = rule.name, onValueChange = { rule = rule.copy(name = it.take(CustomRule.MAX_NAME_LENGTH)); error = null }, label = { Text(stringResource(R.string.rules_name)) }, singleLine = true)
                Text(stringResource(R.string.rules_type), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CustomRuleType.entries.forEach { t ->
                        FilterChip(selected = rule.type == t, onClick = { rule = rule.copy(type = t); error = null }, label = { Text(typeLabel(t)) })
                    }
                }
                OutlinedTextField(
                    value = rule.pattern,
                    onValueChange = { rule = rule.copy(pattern = it); error = null; testResult = null },
                    label = { Text(stringResource(R.string.rules_pattern)) },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
                    isError = error != null,
                    supportingText = error?.let { e -> { Text(stringResource(e)) } },
                )
                Text(stringResource(R.string.rules_weight, ir.smsguard.core.designsystem.component.signed(rule.weight)), style = MaterialTheme.typography.titleSmall)
                Slider(value = rule.weight.toFloat(), onValueChange = { rule = rule.copy(weight = it.toInt()) }, valueRange = CustomRule.MIN_WEIGHT.toFloat()..CustomRule.MAX_WEIGHT.toFloat(), steps = 39)
                Text(stringResource(R.string.rules_weight_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(stringResource(R.string.rules_category), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    RuleGroup.entries.filter { it != RuleGroup.SENDER_REPUTATION }.forEach { g ->
                        FilterChip(selected = rule.group == g, onClick = { rule = rule.copy(group = g) }, label = { Text(stringResource(Labels.group(g))) })
                    }
                }
                OutlinedTextField(
                    value = testText,
                    onValueChange = { testText = it; testResult = null },
                    label = { Text(stringResource(R.string.rules_test_text)) },
                    textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = {
                        error = validate(rule)
                        testResult = if (error == null) test(rule, testText) else null
                    }) { Text(stringResource(R.string.rules_test)) }
                }
                testResult?.let {
                    Text(stringResource(if (it) R.string.rules_test_match else R.string.rules_test_no_match), style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                error = validate(rule)
                if (error == null) { onSave(rule); onDismiss() }
            }) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
