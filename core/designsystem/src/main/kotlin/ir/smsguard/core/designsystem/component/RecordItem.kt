package ir.smsguard.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import ir.smsguard.core.localization.Formatters
import ir.smsguard.core.localization.R
import ir.smsguard.detection.model.MessageClassification
import ir.smsguard.domain.models.DetectionRecord
import ir.smsguard.domain.models.FeedbackType

/** Actions available on a history item. */
interface RecordActions {
    fun open(id: Long)
    fun feedback(id: Long, type: FeedbackType)
    fun allowSender(record: DetectionRecord)
    fun blockSender(record: DetectionRecord)
    fun delete(id: Long)
}

@Composable
fun DetectionRecordItem(record: DetectionRecord, actions: RecordActions, modifier: Modifier = Modifier) {
    val resources = LocalContext.current.resources
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var confirmBlock by remember { mutableStateOf(false) }
    Card(
        modifier = modifier.fillMaxWidth().clickable { actions.open(record.id) },
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Row(Modifier.padding(start = 12.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.Top) {
            ScoreChip(record.finalScore, record.classification)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        isolate(record.sender ?: stringResource(R.string.unknown_sender)),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                    )
                    ClassificationBadge(record.classification)
                }
                if (record.body != null) {
                    ContentText(record.body!!, maxLines = 2)
                } else {
                    Text(stringResource(R.string.content_not_stored), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                val reason = record.mainRuleId?.let { ruleLabel(it, record.mainRuleLabel.orEmpty()) }
                if (reason != null) {
                    Text(stringResource(R.string.main_reason, reason), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                Text(Formatters.dateTime(resources, record.receivedAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.action_more)) }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text(stringResource(R.string.item_action_details)) }, onClick = { menu = false; actions.open(record.id) })
                    if (record.classification == MessageClassification.PROMOTIONAL || record.classification == MessageClassification.SUSPICIOUS) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.item_action_not_promotional)) }, onClick = { menu = false; actions.feedback(record.id, FeedbackType.NOT_PROMOTIONAL) })
                    }
                    if (record.classification == MessageClassification.SAFE || record.classification == MessageClassification.SUSPICIOUS) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.item_action_is_promotional)) }, onClick = { menu = false; actions.feedback(record.id, FeedbackType.IS_PROMOTIONAL) })
                    }
                    if (record.senderKey != null) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.item_action_allow_sender)) }, onClick = { menu = false; actions.allowSender(record) })
                        DropdownMenuItem(text = { Text(stringResource(R.string.item_action_block_sender)) }, onClick = { menu = false; confirmBlock = true })
                    }
                    DropdownMenuItem(text = { Text(stringResource(R.string.item_action_delete)) }, onClick = { menu = false; confirmDelete = true })
                }
            }
        }
    }
    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.delete_confirm_title),
            text = stringResource(R.string.delete_confirm_text),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = { actions.delete(record.id) },
            onDismiss = { confirmDelete = false },
            destructive = true,
        )
    }
    if (confirmBlock) {
        ConfirmDialog(
            title = stringResource(R.string.senders_block_confirm_title),
            text = stringResource(R.string.senders_block_confirm_text, isolate(record.sender ?: record.senderKey.orEmpty())),
            confirmLabel = stringResource(R.string.action_confirm_block),
            onConfirm = { actions.blockSender(record) },
            onDismiss = { confirmBlock = false },
            destructive = true,
        )
    }
}
