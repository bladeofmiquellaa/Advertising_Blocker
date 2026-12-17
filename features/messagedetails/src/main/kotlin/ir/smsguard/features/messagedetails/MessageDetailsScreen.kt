package ir.smsguard.features.messagedetails

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.smsguard.core.designsystem.component.ClassificationBadge
import ir.smsguard.core.designsystem.component.ConfirmDialog
import ir.smsguard.core.designsystem.component.ContentText
import ir.smsguard.core.designsystem.component.EmptyState
import ir.smsguard.core.designsystem.component.ExplanationList
import ir.smsguard.core.designsystem.component.InfoBanner
import ir.smsguard.core.designsystem.component.LabelValue
import ir.smsguard.core.designsystem.component.ScoreBar
import ir.smsguard.core.designsystem.component.SectionCard
import ir.smsguard.core.designsystem.component.TechnicalBreakdown
import ir.smsguard.core.designsystem.component.classificationColor
import ir.smsguard.core.designsystem.component.isolate
import ir.smsguard.core.designsystem.component.toExplanation
import ir.smsguard.core.localization.Formatters
import ir.smsguard.core.localization.Labels
import ir.smsguard.core.localization.R
import ir.smsguard.detection.model.GroupContribution
import ir.smsguard.detection.model.MessageClassification
import ir.smsguard.detection.model.RuleGroup
import ir.smsguard.domain.models.DetectionRecord
import ir.smsguard.domain.models.FeedbackType
import ir.smsguard.domain.models.KnownMessagingApps
import ir.smsguard.domain.repositories.MessageRepository
import ir.smsguard.domain.usecases.RecordOperations
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

const val DETAILS_ID_ARG = "id"

sealed interface DetailsState {
    data object Loading : DetailsState
    data object NotFound : DetailsState
    data class Loaded(val record: DetectionRecord) : DetailsState
}

@HiltViewModel
class MessageDetailsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    repository: MessageRepository,
    private val operations: RecordOperations,
) : ViewModel() {
    private val id: Long = savedStateHandle.get<Long>(DETAILS_ID_ARG) ?: -1L

    val state: StateFlow<DetailsState> = repository.observe(id)
        .map { if (it == null) DetailsState.NotFound else DetailsState.Loaded(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailsState.Loading)

    private val _messages = Channel<Int>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun feedback(type: FeedbackType) = run(R.string.feedback_saved) { operations.feedback(id, type) }
    fun allow(record: DetectionRecord) = run(R.string.sender_allowed_done) { operations.allowSender(record.sender ?: record.senderKey ?: return@run) }
    fun block(record: DetectionRecord) = run(R.string.sender_blocked_done) { operations.blockSender(record.sender ?: record.senderKey ?: return@run) }
    fun delete(onDone: () -> Unit) = viewModelScope.launch { operations.delete(id); onDone() }

    private fun run(message: Int, block: suspend () -> Unit) {
        viewModelScope.launch {
            block()
            _messages.send(message)
        }
    }
}

@Composable
fun MessageDetailsRoute(
    onDeleted: () -> Unit,
    snackbarHostState: SnackbarHostState,
    contentPadding: PaddingValues,
    viewModel: MessageDetailsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    LaunchedEffect(viewModel) { viewModel.messages.collect { snackbarHostState.showSnackbar(context.getString(it)) } }
    when (val s = state) {
        DetailsState.Loading -> Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) { CircularProgressIndicator() }
        DetailsState.NotFound -> EmptyState(stringResource(R.string.details_not_found), Icons.Filled.SearchOff, Modifier.padding(contentPadding))
        is DetailsState.Loaded -> MessageDetailsScreen(
            record = s.record,
            onFeedback = viewModel::feedback,
            onAllow = { viewModel.allow(s.record) },
            onBlock = { viewModel.block(s.record) },
            onDelete = { viewModel.delete(onDeleted) },
            contentPadding = contentPadding,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MessageDetailsScreen(
    record: DetectionRecord,
    onFeedback: (FeedbackType) -> Unit,
    onAllow: () -> Unit,
    onBlock: () -> Unit,
    onDelete: () -> Unit,
    contentPadding: PaddingValues,
) {
    val res = LocalContext.current.resources
    var technical by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmBlock by remember { mutableStateOf(false) }
    val explanation = record.matchedRules.map { it.toExplanation() }
    val color = classificationColor(record.classification)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = contentPadding.calculateTopPadding() + 8.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SectionCard(title = stringResource(R.string.details_original)) {
            if (record.body != null) {
                SelectionContainer { ContentText(record.body!!) }
            } else {
                Text(stringResource(R.string.content_not_stored), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LabelValue(stringResource(R.string.details_sender), isolate(record.sender ?: stringResource(R.string.unknown_sender)))
            LabelValue(stringResource(R.string.details_received), Formatters.dateTime(res, record.receivedAt))
            LabelValue(stringResource(R.string.details_app), appName(record.packageName))
        }
        SectionCard(title = stringResource(R.string.details_result)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.details_final_score) + ": " + stringResource(R.string.score_of_100, Formatters.number(record.finalScore)), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                ClassificationBadge(record.classification)
            }
            ScoreBar(record.finalScore, record.threshold, color)
            LabelValue(stringResource(R.string.details_threshold), Formatters.number(record.threshold) + " (" + stringResource(Labels.sensitivity(record.sensitivity)) + ")")
            LabelValue(stringResource(R.string.details_status), stringResource(Labels.dismissal(record.dismissalStatus)))
            Text(stringResource(R.string.details_mode_used, stringResource(Labels.mode(record.protectionMode))), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            record.feedback?.let {
                val fb = stringResource(if (it == FeedbackType.NOT_PROMOTIONAL) R.string.item_action_not_promotional else R.string.item_action_is_promotional)
                InfoBanner(stringResource(R.string.details_feedback_given, fb))
            }
        }
        record.protectionCategory?.let { cat ->
            SectionCard(title = stringResource(R.string.details_protection)) {
                Text("✓ " + stringResource(Labels.protection(cat)), style = MaterialTheme.typography.bodyLarge)
            }
        }
        SectionCard(
            title = stringResource(if (record.classification == MessageClassification.PROMOTIONAL) R.string.details_reasons_promo else R.string.details_reasons),
            action = { TextButton(onClick = { technical = !technical }) { Text(stringResource(R.string.details_technical)) } },
        ) {
            ExplanationList(explanation, showTechnical = technical)
            if (technical) {
                TechnicalBreakdown(
                    items = explanation,
                    groups = groupContributions(record),
                    reputationContribution = record.reputationContribution,
                    reputationScore = record.reputationScore,
                    rawScore = record.rawScore,
                )
            }
            Text(stringResource(R.string.details_score_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        SectionCard(title = stringResource(R.string.details_decision)) {
            Text(stringResource(Labels.decision(record.decisionReason)), style = MaterialTheme.typography.bodyMedium)
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (record.classification == MessageClassification.PROMOTIONAL || record.classification == MessageClassification.SUSPICIOUS) {
                OutlinedButton(onClick = { onFeedback(FeedbackType.NOT_PROMOTIONAL) }) { Text(stringResource(R.string.item_action_not_promotional)) }
            }
            if (record.classification == MessageClassification.SAFE || record.classification == MessageClassification.SUSPICIOUS) {
                OutlinedButton(onClick = { onFeedback(FeedbackType.IS_PROMOTIONAL) }) { Text(stringResource(R.string.item_action_is_promotional)) }
            }
            if (record.senderKey != null) {
                OutlinedButton(onClick = onAllow) { Text(stringResource(R.string.item_action_allow_sender)) }
                OutlinedButton(onClick = { confirmBlock = true }) { Text(stringResource(R.string.item_action_block_sender)) }
            }
            OutlinedButton(onClick = { confirmDelete = true }) { Text(stringResource(R.string.item_action_delete)) }
        }
    }
    if (confirmDelete) {
        ConfirmDialog(stringResource(R.string.delete_confirm_title), stringResource(R.string.delete_confirm_text), stringResource(R.string.action_delete), onDelete, { confirmDelete = false }, destructive = true)
    }
    if (confirmBlock) {
        ConfirmDialog(
            stringResource(R.string.senders_block_confirm_title),
            stringResource(R.string.senders_block_confirm_text, isolate(record.sender ?: record.senderKey.orEmpty())),
            stringResource(R.string.action_confirm_block),
            onBlock,
            { confirmBlock = false },
            destructive = true,
        )
    }
}

/** Rebuilds group totals from stored rules for the technical explanation. */
private fun groupContributions(record: DetectionRecord): List<GroupContribution> =
    record.matchedRules.filter { it.group != null && it.kind.name != "COMBINATION" }
        .groupBy { it.group!! }
        .map { (group, rules) ->
            val raw = rules.filter { !it.suppressed }.sumOf { it.weight }
            val applied = rules.sumOf { it.appliedWeight }
            GroupContribution(group, raw, if (group == RuleGroup.SENDER_REPUTATION) 20 else group.defaultMaxContribution, applied)
        }

@Composable
private fun appName(pkg: String): String = when (pkg) {
    KnownMessagingApps.SAMSUNG_MESSAGES -> stringResource(R.string.app_samsung_messages)
    KnownMessagingApps.GOOGLE_MESSAGES -> stringResource(R.string.app_google_messages)
    else -> isolate(pkg)
}
