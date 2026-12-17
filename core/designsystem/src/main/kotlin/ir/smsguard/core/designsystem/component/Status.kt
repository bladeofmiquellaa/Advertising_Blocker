package ir.smsguard.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.smsguard.core.designsystem.theme.LocalStatusColors
import ir.smsguard.core.localization.Formatters
import ir.smsguard.core.localization.Labels
import ir.smsguard.core.localization.R
import ir.smsguard.detection.model.MessageClassification

@Composable
fun classificationColor(c: MessageClassification): Color {
    val s = LocalStatusColors.current
    return when (c) {
        MessageClassification.SAFE -> s.safe
        MessageClassification.SUSPICIOUS -> s.suspicious
        MessageClassification.PROMOTIONAL -> s.promotional
        MessageClassification.PROTECTED -> s.protected
        MessageClassification.UNKNOWN -> s.unknown
    }
}

@Composable
fun ClassificationBadge(classification: MessageClassification, modifier: Modifier = Modifier) {
    val color = classificationColor(classification)
    Surface(modifier = modifier, shape = RoundedCornerShape(50), color = color.copy(alpha = 0.15f)) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = color, shape = CircleShape, modifier = Modifier.size(8.dp)) {}
            Spacer(Modifier.width(6.dp))
            Text(stringResource(Labels.classification(classification)), style = MaterialTheme.typography.labelMedium, color = color, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** Horizontal score bar 0..100 with a marker for the applied threshold. */
@Composable
fun ScoreBar(score: Int, threshold: Int?, color: Color, modifier: Modifier = Modifier) {
    val desc = stringResource(R.string.score_of_100, Formatters.number(score))
    Column(modifier.semantics { contentDescription = desc }) {
        Box(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp))) {
            Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.matchParentSize()) {}
            Surface(color = color, modifier = Modifier.fillMaxWidth(score.coerceIn(0, 100) / 100f).height(10.dp)) {}
        }
        if (threshold != null) {
            Spacer(Modifier.height(2.dp))
            Box(Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth(threshold / 100f)) {
                    Surface(color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.align(Alignment.CenterEnd).size(width = 2.dp, height = 8.dp)) {}
                }
            }
        }
    }
}

@Composable
fun ScoreChip(score: Int, classification: MessageClassification, modifier: Modifier = Modifier) {
    val color = classificationColor(classification)
    Surface(modifier = modifier, shape = CircleShape, color = color.copy(alpha = 0.12f)) {
        Column(Modifier.size(48.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(Formatters.number(score), style = MaterialTheme.typography.titleMedium, color = color)
        }
    }
}
