package ir.smsguard.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddCircle
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.RemoveCircle
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import ir.smsguard.core.designsystem.theme.LocalStatusColors
import ir.smsguard.core.localization.Formatters
import ir.smsguard.core.localization.Labels
import ir.smsguard.core.localization.R
import ir.smsguard.detection.model.GroupContribution
import ir.smsguard.detection.model.MatchKind
import ir.smsguard.detection.model.MatchedRule
import ir.smsguard.detection.model.RuleGroup
import ir.smsguard.domain.models.StoredMatchedRule

/** UI model shared by the message details screen and the detection laboratory. */
data class ExplanationItem(
    val ruleId: String,
    val label: String,
    val kind: MatchKind,
    val group: RuleGroup?,
    val weight: Int,
    val appliedWeight: Int,
    val matchedText: String?,
    val suppressed: Boolean,
)

fun MatchedRule.toExplanation() = ExplanationItem(ruleId, label, kind, group, weight, appliedWeight, matchedText, suppressed)
fun StoredMatchedRule.toExplanation() = ExplanationItem(ruleId, label, kind, group, weight, appliedWeight, matchedText, suppressed)

@Composable
fun ruleLabel(ruleId: String, fallback: String): String {
    val res = Labels.rule(ruleId)
    return when {
        res != null -> stringResource(res)
        ruleId.startsWith(Labels.CUSTOM_RULE_PREFIX) -> stringResource(R.string.rule_custom_prefix, fallback)
        else -> fallback
    }
}

/**
 * Plain language list of the evidence. Ordinary users see check marks with Persian descriptions;
 * [showTechnical] adds weights, overlap suppression, group limits and matched fragments.
 */
@Composable
fun ExplanationList(items: List<ExplanationItem>, showTechnical: Boolean, modifier: Modifier = Modifier) {
    val visible = items.filter { it.kind != MatchKind.COMBINATION && it.kind != MatchKind.SENDER_REPUTATION && (showTechnical || (!it.suppressed && it.appliedWeight != 0) || it.kind == MatchKind.SENDER_LIST) }
    if (visible.isEmpty()) {
        Text(stringResource(R.string.details_no_reasons), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val status = LocalStatusColors.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        visible.forEach { item ->
            Row(verticalAlignment = Alignment.Top) {
                val (icon, tint) = when {
                    item.suppressed -> Icons.Filled.RemoveCircle to MaterialTheme.colorScheme.outline
                    item.appliedWeight < 0 -> Icons.Filled.Shield to status.safe
                    else -> Icons.Filled.CheckCircle to status.promotional
                }
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp).padding(top = 2.dp))
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(ruleLabel(item.ruleId, item.label), style = MaterialTheme.typography.bodyMedium)
                    if (showTechnical) {
                        Text(
                            stringResource(R.string.details_rule_weight, Formatters.number(item.weight), Formatters.number(item.appliedWeight)),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (item.suppressed) {
                            Text(stringResource(R.string.details_rule_suppressed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (!item.matchedText.isNullOrBlank()) {
                            Text(stringResource(R.string.details_matched_text, isolate(item.matchedText)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

/** Combination bonuses, sender reputation and group limits (technical section). */
@Composable
fun TechnicalBreakdown(
    items: List<ExplanationItem>,
    groups: List<GroupContribution>,
    reputationContribution: Int,
    reputationScore: Int,
    rawScore: Int,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        val combos = items.filter { it.kind == MatchKind.COMBINATION }
        if (combos.isNotEmpty()) {
            Text(stringResource(R.string.details_combinations), style = MaterialTheme.typography.titleSmall)
            combos.forEach { c ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AddCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(ruleLabel(c.ruleId, c.label) + " (+" + Formatters.number(c.appliedWeight) + ")", style = MaterialTheme.typography.bodySmall)
                }
            }
            HorizontalDivider()
        }
        if (groups.isNotEmpty()) {
            Text(stringResource(R.string.details_group_limits), style = MaterialTheme.typography.titleSmall)
            groups.filter { it.rawTotal != 0 }.forEach { g ->
                Text(
                    stringResource(R.string.details_group_limit_line, stringResource(Labels.group(g.group)), Formatters.number(g.applied), Formatters.number(g.maxContribution)),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
            HorizontalDivider()
        }
        Text(stringResource(R.string.details_reputation_score, Formatters.number(reputationScore)), style = MaterialTheme.typography.bodySmall)
        Text(stringResource(R.string.details_reputation, signed(reputationContribution)), style = MaterialTheme.typography.bodySmall)
        Text(stringResource(R.string.details_raw_score, Formatters.number(rawScore)), style = MaterialTheme.typography.bodySmall)
    }
}

fun signed(value: Int): String = when {
    value > 0 -> "+" + Formatters.number(value)
    value < 0 -> "−" + Formatters.number(-value)
    else -> Formatters.number(0)
}
