package id.paslab.editor.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import id.paslab.editor.ui.theme.PasLabMonoStyle
import kotlin.math.roundToInt

/**
 * Tactile darkroom ruler slider with subtle tick marks, haptic detent ticks,
 * and tabular monospace readout. Uses Material 3 Slider for native accessibility
 * and gesture semantics while adding optical ruler ticks underneath.
 */
@Composable
fun PrecisionRulerSlider(
    label: String,
    valueText: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    tickCount: Int = 11,
    steps: Int = 0,
    enabled: Boolean = true,
    accentColor: Color = MaterialTheme.colorScheme.secondary
) {
    val haptic = LocalHapticFeedback.current
    val majorTickColor = MaterialTheme.colorScheme.outline
    val minorTickColor = MaterialTheme.colorScheme.outlineVariant
    var lastBucket by remember { mutableIntStateOf(-1) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = valueText,
                style = PasLabMonoStyle,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 10.dp, vertical = 2.dp)
            ) {
                val safeTicks = tickCount.coerceAtLeast(3)
                for (i in 0 until safeTicks) {
                    val fraction = i.toFloat() / (safeTicks - 1).toFloat()
                    val x = fraction * size.width
                    val isMajor = i == 0 || i == safeTicks - 1 || i == safeTicks / 2 || i % 2 == 0
                    val tickHeight = if (isMajor) size.height else size.height * 0.55f
                    drawLine(
                        color = if (isMajor) majorTickColor else minorTickColor,
                        start = Offset(x, size.height - tickHeight),
                        end = Offset(x, size.height),
                        strokeWidth = if (isMajor) 1.5.dp.toPx() else 1.dp.toPx()
                    )
                }
            }

            Slider(
                value = value.coerceIn(valueRange.start, valueRange.endInclusive),
                onValueChange = { next ->
                    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
                    val bucket = (((next - valueRange.start) / span) * (tickCount - 1)).roundToInt()
                    if (bucket != lastBucket) {
                        lastBucket = bucket
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onValueChange(next)
                },
                valueRange = valueRange,
                steps = steps,
                enabled = enabled,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.primary,
                    activeTrackColor = accentColor,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    activeTickColor = Color.Transparent,
                    inactiveTickColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .semantics { contentDescription = "$label, $valueText" }
            )
        }
    }
}
