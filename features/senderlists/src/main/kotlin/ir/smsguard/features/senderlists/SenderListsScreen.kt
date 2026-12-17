package ir.smsguard.features.senderlists

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ir.smsguard.core.designsystem.component.ConfirmDialog
import ir.smsguard.core.designsystem.component.EmptyState
import ir.smsguard.core.designsystem.component.InfoBanner
import ir.smsguard.core.designsystem.component.isolate
import ir.smsguard.core.localization.Formatters
import ir.smsguard.core.localization.R
import ir.smsguard.domain.models.SenderListType

@Composable
fun SenderListsRoute(
    onOpenSenderHistory: (String) -> Unit,
    snackbarHostState: SnackbarHostState,
    contentPadding: PaddingValues,
    viewModel: SenderListsViewModel = hiltViewModel(),
) {
    val query by viewModel.query.collectAsStateWithLifecycle()
    val allowed by viewModel.allowed.collectAsStateWithLifecycle()
    val blocked by viewModel.blocked.collectAsStateWithLifecycle()
    val auto by viewModel.auto.collectAsStateWithLifecycle()
    val selected by viewModel.selected.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(SenderTab.ALLOWED) }
    var addDialog by remember { mutableStateOf(false) }
    var detailKey by remember { mutableStateOf<String?>(null) }
    var detailName by remember { mutableStateOf("") }
    val context = LocalContext.current

    LaunchedEffect(viewModel) { viewModel.events.collect { snackbarHostState.showSnackbar(context.getString(it)) } }

    fun openDetail(key: String, name: String) {
        detailKey = key
        detailName = name
        viewModel.select(key)
    }

    Box(Modifier.fillMaxSize().padding(top = contentPadding.calculateTopPadding())) {
        Column(Modifier.fillMaxSize()) {
            PrimaryScrollableTabRow(selectedTabIndex = tab.ordinal, edgePadding = 8.dp) {
                listOf(R.string.senders_tab_allowed, R.string.senders_tab_blocked, R.string.senders_tab_auto).forEachIndexed { i, label ->
                    Tab(selected = tab.ordinal == i, onClick = { tab = SenderTab.entries[i] }, text = { Text(stringResource(label)) })
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = viewModel::setQuery,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                placeholder = { Text(stringResource(R.string.action_search)) },
            )
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = contentPadding.calculateBottomPadding() + 88.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { InfoBanner(stringResource(if (tab == SenderTab.AUTO) R.string.senders_auto_note else R.string.senders_mixed_note)) }
                when (tab) {
                    SenderTab.ALLOWED, SenderTab.BLOCKED -> {
                        val list = if (tab == SenderTab.ALLOWED) allowed else blocked
                        if (list.isEmpty()) {
                            item { EmptyState(stringResource(if (tab == SenderTab.ALLOWED) R.string.senders_empty_allowed else R.string.senders_empty_blocked), Icons.Filled.People) }
                        }
                        items(list, key = { it.sender }) { e ->
                            SenderRow(
                                title = e.displayName,
                                subtitle = listOfNotNull(stringResource(R.string.senders_added_on, Formatters.date(context.resources, e.addedAt)), e.note).joinToString(" • "),
                                onClick = { openDetail(e.sender, e.displayName) },
                            )
                        }
                    }
                    SenderTab.AUTO -> {
                        if (auto.isEmpty()) item { EmptyState(stringResource(R.string.senders_empty_auto), Icons.Filled.People) }
                        items(auto, key = { it.sender }) { r ->
                            SenderRow(
                                title = r.displayName,
                                subtitle = stringResource(R.string.senders_promo_count, Formatters.number(r.promotionalCount), Formatters.number(r.totalMessages)),
                                onClick = { openDetail(r.sender, r.displayName) },
                            )
                        }
                    }
                }
            }
        }
        ExtendedFloatingActionButton(
            onClick = { addDialog = true },
            icon = { Icon(Icons.Filled.Add, contentDescription = null) },
            text = { Text(stringResource(R.string.senders_add_title)) },
            modifier = Modifier.align(Alignment.BottomStart).padding(start = 16.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
        )
    }

    if (addDialog) {
        AddSenderDialog(
            initialType = if (tab == SenderTab.BLOCKED) SenderListType.BLOCKED else SenderListType.ALLOWED,
            isValid = viewModel::isValid,
            onAdd = { type, raw, note -> viewModel.add(type, raw, note) },
            onDismiss = { addDialog = false },
        )
    }

    detailKey?.let { key ->
        SenderDetailDialog(
            name = detailName,
            stats = selected,
            inAllowed = allowed.any { it.sender == key },
            inBlocked = blocked.any { it.sender == key },
            isAuto = auto.any { it.sender == key },
            onHistory = { detailKey = null; viewModel.select(null); onOpenSenderHistory(key) },
            onMove = { type -> viewModel.add(type, detailName.ifBlank { key }, null) },
            onRemove = { type -> viewModel.remove(type, key) },
            onNotPromotional = { viewModel.markNotPromotional(key) },
            onDismiss = { detailKey = null; viewModel.select(null) },
        )
    }
}

@Composable
private fun SenderRow(title: String, subtitle: String, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Column(Modifier.padding(12.dp)) {
            Text(isolate(title), style = MaterialTheme.typography.titleSmall)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AddSenderDialog(initialType: SenderListType, isValid: (String) -> Boolean, onAdd: (SenderListType, String, String?) -> Unit, onDismiss: () -> Unit) {
    var sender by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(initialType) }
    var error by remember { mutableStateOf(false) }
    var confirmBlock by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.senders_add_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = sender,
                    onValueChange = { sender = it; error = false },
                    singleLine = true,
                    isError = error,
                    label = { Text(stringResource(R.string.senders_add_hint)) },
                    supportingText = if (error) ({ Text(stringResource(R.string.senders_invalid)) }) else null,
                )
                OutlinedTextField(value = note, onValueChange = { note = it }, singleLine = true, label = { Text(stringResource(R.string.senders_note_hint)) })
                Text(stringResource(R.string.senders_list_type), style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = type == SenderListType.ALLOWED, onClick = { type = SenderListType.ALLOWED }, label = { Text(stringResource(R.string.senders_tab_allowed)) })
                    FilterChip(selected = type == SenderListType.BLOCKED, onClick = { type = SenderListType.BLOCKED }, label = { Text(stringResource(R.string.senders_tab_blocked)) })
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                when {
                    !isValid(sender) -> error = true
                    type == SenderListType.BLOCKED -> confirmBlock = true
                    else -> { onAdd(type, sender, note); onDismiss() }
                }
            }) { Text(stringResource(R.string.action_add)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
    if (confirmBlock) {
        ConfirmDialog(
            title = stringResource(R.string.senders_block_confirm_title),
            text = stringResource(R.string.senders_block_confirm_text, isolate(sender.trim())),
            confirmLabel = stringResource(R.string.action_confirm_block),
            onConfirm = { onAdd(SenderListType.BLOCKED, sender, note); onDismiss() },
            onDismiss = { confirmBlock = false },
            destructive = true,
        )
    }
}

@Composable
private fun SenderDetailDialog(
    name: String,
    stats: ir.smsguard.domain.models.SenderReputation?,
    inAllowed: Boolean,
    inBlocked: Boolean,
    isAuto: Boolean,
    onHistory: () -> Unit,
    onMove: (SenderListType) -> Unit,
    onRemove: (SenderListType) -> Unit,
    onNotPromotional: () -> Unit,
    onDismiss: () -> Unit,
) {
    val res = LocalContext.current.resources
    var confirmBlock by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(isolate(name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.senders_stats_title), style = MaterialTheme.typography.titleSmall)
                if (stats == null || stats.totalMessages == 0) {
                    Text(stringResource(R.string.senders_stats_none), style = MaterialTheme.typography.bodySmall)
                } else {
                    Text(stringResource(R.string.senders_stats_total, Formatters.number(stats.totalMessages)))
                    Text(stringResource(R.string.senders_stats_promo, Formatters.number(stats.promotionalCount)))
                    Text(stringResource(R.string.senders_stats_normal, Formatters.number(stats.normalCount)))
                    Text(stringResource(R.string.senders_stats_protected, Formatters.number(stats.protectedCount)))
                    Text(stringResource(R.string.senders_stats_confirmed, Formatters.number(stats.userConfirmedPromotional), Formatters.number(stats.userConfirmedNormal)))
                    Text(stringResource(R.string.senders_stats_score, Formatters.number(stats.reputationScore)))
                    Text(stringResource(R.string.senders_stats_first_seen, Formatters.date(res, stats.firstSeen)), style = MaterialTheme.typography.bodySmall)
                    Text(stringResource(R.string.senders_stats_last_seen, Formatters.date(res, stats.lastSeen)), style = MaterialTheme.typography.bodySmall)
                }
                Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton(onClick = onHistory, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.senders_action_history)) }
                    if (!inAllowed) OutlinedButton(onClick = { onMove(SenderListType.ALLOWED); onDismiss() }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.senders_action_move_allowed)) }
                    if (!inBlocked) OutlinedButton(onClick = { confirmBlock = true }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.senders_action_move_blocked)) }
                    if (inAllowed) OutlinedButton(onClick = { onRemove(SenderListType.ALLOWED); onDismiss() }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.senders_action_remove)) }
                    if (inBlocked) OutlinedButton(onClick = { onRemove(SenderListType.BLOCKED); onDismiss() }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.senders_action_remove)) }
                    if (isAuto) OutlinedButton(onClick = { onNotPromotional(); onDismiss() }, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.senders_action_not_promo)) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_close)) } },
    )
    if (confirmBlock) {
        ConfirmDialog(
            title = stringResource(R.string.senders_block_confirm_title),
            text = stringResource(R.string.senders_block_confirm_text, isolate(name)),
            confirmLabel = stringResource(R.string.action_confirm_block),
            onConfirm = { onMove(SenderListType.BLOCKED); onDismiss() },
            onDismiss = { confirmBlock = false },
            destructive = true,
        )
    }
}

