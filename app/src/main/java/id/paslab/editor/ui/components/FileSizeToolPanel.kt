package id.paslab.editor.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import id.paslab.editor.engine.OutputFormat
import id.paslab.editor.engine.ResizeCropCalculator
import id.paslab.editor.engine.SizeControlState
import id.paslab.editor.ui.theme.PasLabMonoStyle

private val QuickTargetKbPresets = listOf(100, 200, 300, 500, 1024)

@Composable
fun FileSizeToolPanel(
    sizeControl: SizeControlState,
    targetKbText: String,
    originalBytes: Long,
    estimatedBytes: Long?,
    estimatedQuality: Int,
    estimatedWidth: Int,
    estimatedHeight: Int,
    estimatedScaleFactor: Float,
    targetMet: Boolean,
    isEstimating: Boolean,
    onSelectFormat: (OutputFormat) -> Unit,
    onSetUseTargetKb: (Boolean) -> Unit,
    onSelectQuickKb: (Int) -> Unit,
    onTargetKbTextChange: (String) -> Unit,
    onManualQualityChange: (Int) -> Unit,
    onAllowDownscaleChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Live telemetry strip
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainer,
            border = BorderStroke(
                1.dp,
                when {
                    isEstimating -> MaterialTheme.colorScheme.outlineVariant
                    sizeControl.useTargetKb && !targetMet -> MaterialTheme.colorScheme.error
                    sizeControl.useTargetKb && targetMet -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.6f)
                    else -> MaterialTheme.colorScheme.outlineVariant
                }
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.weight(1f)) {
                    val originalLabel = if (originalBytes > 0L) {
                        ResizeCropCalculator.formatByteSize(originalBytes)
                    } else {
                        "-"
                    }
                    val resultLabel = estimatedBytes?.let { ResizeCropCalculator.formatByteSize(it) } ?: "Menghitung…"
                    Text(
                        text = "$originalLabel  ->  $resultLabel",
                        style = PasLabMonoStyle,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val dimInfo = if (estimatedWidth > 0 && estimatedHeight > 0) {
                        val scaleNote = if (estimatedScaleFactor < 0.99f) " (skala ${(estimatedScaleFactor * 100).toInt()}%)" else ""
                        "${estimatedWidth}×${estimatedHeight} px$scaleNote · ${sizeControl.format.label} · Q$estimatedQuality"
                    } else {
                        sizeControl.format.label
                    }
                    Text(
                        text = dimInfo,
                        style = PasLabMonoStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                when {
                    isEstimating -> {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    sizeControl.useTargetKb && targetMet -> {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = "Target ukuran tercapai",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    sizeControl.useTargetKb && !targetMet -> {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = "Target ukuran belum tercapai",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Format + Mode row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutputFormat.entries.forEach { format ->
                FilterChip(
                    selected = sizeControl.format == format,
                    onClick = { onSelectFormat(format) },
                    label = { Text(format.label, style = MaterialTheme.typography.labelLarge) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = sizeControl.useTargetKb,
                onClick = { onSetUseTargetKb(true) },
                label = { Text("Target KB") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                ),
                modifier = Modifier.heightIn(min = 48.dp)
            )
            FilterChip(
                selected = !sizeControl.useTargetKb,
                onClick = { onSetUseTargetKb(false) },
                label = { Text("Kualitas Manual") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                ),
                modifier = Modifier.heightIn(min = 48.dp)
            )
        }

        AnimatedVisibility(visible = sizeControl.useTargetKb) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(QuickTargetKbPresets, key = { it }) { kb ->
                        val label = if (kb >= 1024) "1 MB" else "$kb KB"
                        FilterChip(
                            selected = sizeControl.targetKb == kb,
                            onClick = { onSelectQuickKb(kb) },
                            label = { Text(label, style = PasLabMonoStyle) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = targetKbText,
                        onValueChange = onTargetKbTextChange,
                        label = { Text("Target Maks. (KB)") },
                        textStyle = PasLabMonoStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Izinkan perkecil resolusi jika perlu",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = sizeControl.allowDownscale,
                        onCheckedChange = onAllowDownscaleChange
                    )
                }

                AnimatedVisibility(visible = !isEstimating && !targetMet) {
                    Text(
                        text = "Target ${sizeControl.targetKb} KB belum tercapai pada resolusi saat ini. Aktifkan perkecil resolusi atau ganti format ke WEBP/JPG.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }

        AnimatedVisibility(visible = !sizeControl.useTargetKb) {
            PrecisionRulerSlider(
                label = if (sizeControl.format == OutputFormat.PNG) "Kompresi PNG (lossless)" else "Kualitas Kompresi",
                valueText = if (sizeControl.format == OutputFormat.PNG) "Lossless" else "${sizeControl.manualQuality}%",
                value = sizeControl.manualQuality.toFloat(),
                onValueChange = { onManualQualityChange(it.toInt()) },
                valueRange = 10f..100f,
                tickCount = 10,
                enabled = sizeControl.format != OutputFormat.PNG
            )
        }
    }
}
