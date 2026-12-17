package ir.smsguard.features.blockedmessages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Badge
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Slider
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import ir.smsguard.core.designsystem.component.DetectionRecordItem
import ir.smsguard.core.designsystem.component.EmptyState
import ir.smsguard.core.designsystem.component.RecordActions
import ir.smsguard.core.designsystem.component.isolate
import ir.smsguard.core.localization.Formatters
import ir.smsguard.core.localization.Labels
import ir.smsguard.core.localization.R
import ir.smsguard.detection.model.MessageClassification
import ir.smsguard.domain.models.DetectionRecord
import ir.smsguard.domain.models.FeedbackType
import ir.smsguard.domain.models.HistorySort

/**
 * Paged, searchable and filterable list of analysed messages. Used by «پیامک‌های مسدودشده» and
 * «تاریخچه تشخیص» (the latter also shows the classification filter).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordListScreen(
    viewModel: RecordListViewModel,
    onOpenDetails: (Long) -> Unit,
    emptyText: String,
    showClassificationFilter: Boolean,
    snackbarHostState: SnackbarHostState,
    contentPadding: PaddingValues,
) {
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val items = viewModel.items.collectAsLazyPagingItems()
    var showFilter by remember { mutableStateOf(false) }
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.events.collect { e ->
            val msg = when (e) {
                ListEvent.FEEDBACK_SAVED -> R.string.feedback_saved
                ListEvent.SENDER_ALLOWED -> R.string.sender_allowed_done
                ListEvent.SENDER_BLOCKED -> R.string.sender_blocked_done
                ListEvent.DELETED -> R.string.deleted
            }
            snackbarHostState.showSnackbar(context.getString(msg))
        }
    }

    val actions = remember(viewModel) {
        object : RecordActions {
            override fun open(id: Long) = onOpenDetails(id)
            override fun feedback(id: Long, type: FeedbackType) = viewModel.feedback(id, type)
            override fun allowSender(record: DetectionRecord) = viewModel.allowSender(record)
            override fun blockSender(record: DetectionRecord) = viewModel.blockSender(record)
            override fun delete(id: Long) = viewModel.delete(id)
        }
    }

    Column(Modifier.fillMaxSize().padding(top = contentPadding.calculateTopPadding())) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = filter.query,
                onValueChange = { q -> viewModel.updateFilter { it.copy(query = q) } },
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text(stringResource(R.string.search_hint)) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (filter.query.isNotEmpty()) {
                        IconButton(onClick = { viewModel.updateFilter { it.copy(query = "") } }) {
                            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_clear))
                        }
                    }
                },
            )
            IconButton(onClick = { showFilter = true }) {
                BadgedBox(badge = { if (filter.active) Badge() }) {
                    Icon(Icons.Filled.FilterList, contentDescription = stringResource(R.string.action_filter))
                }
            }
        }
        if (filter.senderKey != null) {
            AssistChip(
                onClick = { viewModel.updateFilter { it.copy(senderKey = null, senderLabel = null) } },
                label = { Text(stringResource(R.string.filtered_by_sender, isolate(filter.senderLabel ?: filter.senderKey!!))) },
                trailingIcon = { Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_clear)) },
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        Box(Modifier.fillMaxSize()) {
            when {
                items.loadState.refresh is LoadState.Loading && items.itemCount == 0 ->
                    CircularProgressIndicator(Modifier.align(Alignment.Center))
                items.itemCount == 0 -> EmptyState(emptyText, Icons.Filled.Inbox, Modifier.align(Alignment.TopCenter))
                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(count = items.itemCount, key = items.itemKey { it.id }) { index ->
                        val record = items[index]
                        if (record != null) DetectionRecordItem(record, actions)
                    }
                }
            }
        }
    }

    if (showFilter) {
        FilterDialog(
            initial = filter,
            showClassification = showClassificationFilter,
            onApply = { f -> viewModel.updateFilter { f.copy(query = it.query) } },
            onDismiss = { showFilter = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterDialog(initial: ListFilter, showClassification: Boolean, onApply: (ListFilter) -> Unit, onDismiss: () -> Unit) {
    var f by remember { mutableStateOf(initial) }
    var senderText by remember { mutableStateOf(initial.senderLabel.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.filter_title)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.filter_date), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(DateRange.ALL to R.string.filter_date_all, DateRange.TODAY to R.string.filter_date_today, DateRange.WEEK to R.string.filter_date_week, DateRange.MONTH to R.string.filter_date_month).forEach { (r, label) ->
                        FilterChip(selected = f.dateRange == r, onClick = { f = f.copy(dateRange = r) }, label = { Text(stringResource(label)) })
                    }
                }
                Text(stringResource(R.string.filter_sender), style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(
                    value = senderText,
                    onValueChange = { senderText = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.filter_sender_hint)) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(stringResource(R.string.filter_min_score, Formatters.number(f.minScore)), style = MaterialTheme.typography.titleSmall)
                Slider(value = f.minScore.toFloat(), onValueChange = { f = f.copy(minScore = it.toInt()) }, valueRange = 0f..100f, steps = 9)
                if (showClassification) {
                    Text(stringResource(R.string.filter_classification), style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MessageClassification.entries.forEach { c ->
                            FilterChip(
                                selected = c in f.classifications,
                                onClick = { f = f.copy(classifications = if (c in f.classifications) f.classifications - c else f.classifications + c) },
                                label = { Text(stringResource(Labels.classification(c))) },
                            )
                        }
                    }
                }
                Text(stringResource(R.string.sort_title), style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    HistorySort.entries.forEach { s ->
                        FilterChip(selected = f.sort == s, onClick = { f = f.copy(sort = s) }, label = { Text(stringResource(Labels.sort(s))) })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val key = ir.smsguard.detection.reputation.SenderIdentity.normalize(senderText)
                onApply(f.copy(senderKey = key, senderLabel = senderText.trim().ifEmpty { null }))
                onDismiss()
            }) { Text(stringResource(R.string.filter_apply)) }
        },
        dismissButton = {
            TextButton(onClick = { onApply(ListFilter()); onDismiss() }) { Text(stringResource(R.string.filter_reset)) }
        },
    )
}
