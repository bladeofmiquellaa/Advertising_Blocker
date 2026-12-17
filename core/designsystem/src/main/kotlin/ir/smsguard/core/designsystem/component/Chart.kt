package ir.smsguard.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.smsguard.core.designsystem.theme.LocalStatusColors
import ir.smsguard.core.localization.Formatters
import ir.smsguard.core.localization.R

data class ChartDay(val label: String, val promotional: Int, val legitimate: Int)

/**
 * Lightweight grouped bar chart (no chart library): promotional vs legitimate messages per day.
 * Days are laid out right-to-left, so the newest day is on the left, following RTL reading order.
 */
@Composable
fun PromoBarChart(days: List<ChartDay>, modifier: Modifier = Modifier) {
    val promoColor = LocalStatusColors.current.promotional
    val legitColor = LocalStatusColors.current.safe
    val max = days.maxOfOrNull { maxOf(it.promotional, it.legitimate) } ?: 0
    if (max == 0) {
        Text(stringResource(R.string.chart_no_data), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    val summary = days.joinToString("، ") { "${it.label}: ${Formatters.number(it.promotional)}/${Formatters.number(it.legitimate)}" }
    Column(modifier.fillMaxWidth().semantics { contentDescription = summary }) {
        Row(Modifier.fillMaxWidth().height(140.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
            days.forEach { d ->
                Canvas(Modifier.width(28.dp).height(140.dp)) {
                    val barW = size.width / 2f - 2f
                    fun bar(value: Int, x: Float, color: Color) {
                        val h = if (max == 0) 0f else size.height * value / max
                        drawRoundRect(color, Offset(x, size.height - h), Size(barW, h), CornerRadius(4f, 4f))
                    }
                    bar(d.promotional, 0f, promoColor)
                    bar(d.legitimate, barW + 4f, legitColor)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            days.forEach { d ->
                Text(d.label, modifier = Modifier.width(40.dp), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Legend(promoColor, stringResource(R.string.legend_promotional))
            Legend(legitColor, stringResource(R.string.legend_legitimate))
        }
    }
}

@Composable
private fun Legend(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(10.dp)) { Surface(color = color, shape = CircleShape, modifier = Modifier.size(10.dp)) {} }
        Spacer(Modifier.width(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

/** Simple horizontal bars for ranked lists (top senders / rules). */
@Composable
fun RankedBars(items: List<Pair<String, Int>>, color: Color, modifier: Modifier = Modifier) {
    val max = items.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { (label, count) ->
            Column {
                Row(Modifier.fillMaxWidth()) {
                    Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f), maxLines = 1)
                    Text(Formatters.number(count), style = MaterialTheme.typography.labelMedium)
                }
                Box(Modifier.fillMaxWidth().height(6.dp)) {
                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = CircleShape, modifier = Modifier.matchParentSize()) {}
                    Surface(color = color, shape = CircleShape, modifier = Modifier.fillMaxWidth(count.toFloat() / max).height(6.dp)) {}
                }
            }
        }
    }
}
