package ir.smsguard.features.detectionlab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import ir.smsguard.core.designsystem.component.ClassificationBadge
import ir.smsguard.core.designsystem.component.ExplanationList
import ir.smsguard.core.designsystem.component.InfoBanner
import ir.smsguard.core.designsystem.component.LabelValue
import ir.smsguard.core.designsystem.component.ScoreBar
import ir.smsguard.core.designsystem.component.SectionCard
import ir.smsguard.core.designsystem.component.TechnicalBreakdown
import ir.smsguard.core.designsystem.component.classificationColor
import ir.smsguard.core.designsystem.component.toExplanation
import ir.smsguard.core.localization.Formatters
import ir.smsguard.core.localization.Labels
import ir.smsguard.core.localization.R
import ir.smsguard.detection.model.DetectionAction
import ir.smsguard.detection.model.DetectionResult
import ir.smsguard.detection.model.Sensitivity
import ir.smsguard.domain.repositories.SettingsRepository
import ir.smsguard.domain.usecases.AnalyzeLabMessageUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LabState(
    val sender: String = "",
    val body: String = "",
    val sensitivity: Sensitivity = Sensitivity.DEFAULT,
    val result: DetectionResult? = null,
    val bodyError: Boolean = false,
    val running: Boolean = false,
)

/** Analyses text without touching history, statistics, reputation or settings. */
@HiltViewModel
class DetectionLabViewModel @Inject constructor(
    private val analyze: AnalyzeLabMessageUseCase,
    settingsRepository: SettingsRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(LabState())
    val state: StateFlow<LabState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val s = settingsRepository.current().sensitivity
            _state.update { it.copy(sensitivity = s) }
        }
    }

    fun setSender(v: String) = _state.update { it.copy(sender = v) }
    fun setBody(v: String) = _state.update { it.copy(body = v, bodyError = false) }
    fun setSensitivity(s: Sensitivity) {
        _state.update { it.copy(sensitivity = s) }
        if (_state.value.result != null) check()
    }

    fun clear() = _state.update { LabState(sensitivity = it.sensitivity) }

    fun check() {
        val s = _state.value
        if (s.body.isBlank()) {
            _state.update { it.copy(bodyError = true, result = null) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(running = true) }
            val r = analyze(s.sender.ifBlank { null }, s.body, s.sensitivity)
            _state.update { it.copy(result = r, running = false) }
        }
    }
}

@Composable
fun DetectionLabRoute(contentPadding: PaddingValues, viewModel: DetectionLabViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    DetectionLabScreen(state, viewModel::setSender, viewModel::setBody, viewModel::setSensitivity, viewModel::check, viewModel::clear, contentPadding)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetectionLabScreen(
    state: LabState,
    onSender: (String) -> Unit,
    onBody: (String) -> Unit,
    onSensitivity: (Sensitivity) -> Unit,
    onCheck: () -> Unit,
    onClear: () -> Unit,
    contentPadding: PaddingValues,
) {
    var technical by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, top = contentPadding.calculateTopPadding() + 8.dp, bottom = contentPadding.calculateBottomPadding() + 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        InfoBanner(stringResource(R.string.lab_intro))
        OutlinedTextField(
            value = state.sender,
            onValueChange = onSender,
            label = { Text(stringResource(R.string.lab_sender)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("lab_sender"),
            textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
        )
        OutlinedTextField(
            value = state.body,
            onValueChange = onBody,
            label = { Text(stringResource(R.string.lab_body)) },
            isError = state.bodyError,
            supportingText = if (state.bodyError) ({ Text(stringResource(R.string.lab_body_required)) }) else null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp).testTag("lab_body"),
            textStyle = MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Content),
        )
        Text(stringResource(R.string.lab_sensitivity), style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Sensitivity.entries.forEach { s ->
                FilterChip(selected = state.sensitivity == s, onClick = { onSensitivity(s) }, label = { Text(stringResource(Labels.sensitivity(s))) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onCheck, enabled = !state.running, modifier = Modifier.weight(1f).testTag("lab_check")) { Text(stringResource(R.string.lab_check)) }
            TextButton(onClick = onClear) { Text(stringResource(R.string.lab_clear)) }
        }
        state.result?.let { r ->
            val items = r.matchedRules.map { it.toExplanation() }
            SectionCard(title = stringResource(R.string.lab_result), modifier = Modifier.testTag("lab_result")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.score_of_100, Formatters.number(r.finalScore)), style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                    ClassificationBadge(r.classification)
                }
                ScoreBar(r.finalScore, r.threshold, classificationColor(r.classification))
                LabelValue(stringResource(R.string.details_threshold), Formatters.number(r.threshold))
                LabelValue(
                    stringResource(R.string.lab_recommended_action),
                    stringResource(if (r.recommendedAction == DetectionAction.DISMISS) R.string.lab_action_dismiss else R.string.lab_action_keep),
                )
                Text(stringResource(R.string.details_protection), style = MaterialTheme.typography.titleSmall)
                Text(
                    r.protection?.let { "✓ " + stringResource(Labels.protection(it.category)) } ?: stringResource(R.string.lab_protection_none),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(stringResource(R.string.details_decision), style = MaterialTheme.typography.titleSmall)
                Text(stringResource(Labels.decision(r.decisionReason)), style = MaterialTheme.typography.bodyMedium)
            }
            SectionCard(
                title = stringResource(R.string.details_reasons),
                action = { TextButton(onClick = { technical = !technical }) { Text(stringResource(R.string.details_technical)) } },
            ) {
                ExplanationList(items, showTechnical = technical)
                if (technical) {
                    TechnicalBreakdown(items, r.groupContributions, r.senderReputationContribution, r.senderReputationScore, r.rawScore)
                }
                Text(stringResource(R.string.details_score_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
