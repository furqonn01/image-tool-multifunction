package id.paslab.editor.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Colorize
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.paslab.editor.engine.BackgroundSelection
import id.paslab.editor.engine.MatteSettings
import id.paslab.editor.engine.OutputFormat
import id.paslab.editor.engine.StudioBackgrounds
import id.paslab.editor.ui.theme.PasLabMonoStyle
import kotlin.math.roundToInt

@Composable
fun BackgroundToolPanel(
    selectedBackground: BackgroundSelection,
    isCustomBackgroundActive: Boolean,
    customBgColorArgb: Int,
    matteSettings: MatteSettings,
    outputFormat: OutputFormat,
    segmentationError: String?,
    onSelectPreset: (BackgroundSelection) -> Unit,
    onActivateCustom: () -> Unit,
    onCustomColorChange: (Int) -> Unit,
    onFeatherChange: (Int) -> Unit,
    onThresholdChange: (Float) -> Unit,
    onDefringeChange: (Float) -> Unit,
    onRetrySegmentation: () -> Unit,
    onSwitchToPng: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeBgLabel = when {
        isCustomBackgroundActive -> "Kustom #${String.format("%06X", customBgColorArgb and 0xFFFFFF)}"
        selectedBackground is BackgroundSelection.Solid ->
            "${selectedBackground.label} #${String.format("%06X", selectedBackground.argb and 0xFFFFFF)}"
        else -> selectedBackground.label
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Latar Belakang",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = activeBgLabel,
                style = PasLabMonoStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            items(StudioBackgrounds.presets, key = { it.id }) { item ->
                val isSelected = !isCustomBackgroundActive && item.id == selectedBackground.id
                BackgroundSwatchTile(
                    selection = item,
                    selected = isSelected,
                    onClick = { onSelectPreset(item) }
                )
            }
            item(key = "kustom") {
                CustomColorTile(
                    argb = customBgColorArgb,
                    selected = isCustomBackgroundActive,
                    onClick = onActivateCustom
                )
            }
        }

        // Inline segmentation error with recovery button
        AnimatedVisibility(visible = segmentationError != null) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = segmentationError.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onRetrySegmentation,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Coba Lagi")
                    }
                }
            }
        }

        // Hint when Transparent is chosen while format is JPG
        AnimatedVisibility(
            visible = selectedBackground is BackgroundSelection.Transparent && !outputFormat.supportsAlpha
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Format JPG tidak mendukung transparansi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onSwitchToPng,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Ubah ke PNG")
                    }
                }
            }
        }

        // Inline custom color controls
        AnimatedVisibility(visible = isCustomBackgroundActive) {
            CustomColorEditor(
                currentArgb = customBgColorArgb,
                onColorChange = onCustomColorChange
            )
        }

        // Inline matte edge refinement when background replacement is active
        AnimatedVisibility(visible = selectedBackground !is BackgroundSelection.Original) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(2.dp))

                PrecisionRulerSlider(
                    label = "Haluskan Tepi",
                    valueText = "${matteSettings.featherRadius} px",
                    value = matteSettings.featherRadius.toFloat(),
                    onValueChange = { onFeatherChange(it.roundToInt()) },
                    valueRange = 0f..6f,
                    tickCount = 7,
                    steps = 5
                )

                PrecisionRulerSlider(
                    label = "Ketajaman Masker",
                    valueText = "${(matteSettings.threshold * 100).roundToInt()}%",
                    value = matteSettings.threshold,
                    onValueChange = onThresholdChange,
                    valueRange = 0.25f..0.75f,
                    tickCount = 11
                )

                PrecisionRulerSlider(
                    label = "Redam Bias Warna",
                    valueText = "${(matteSettings.defringeStrength * 100).roundToInt()}%",
                    value = matteSettings.defringeStrength,
                    onValueChange = onDefringeChange,
                    valueRange = 0f..1f,
                    tickCount = 11
                )
            }
        }
    }
}

@Composable
private fun BackgroundSwatchTile(
    selection: BackgroundSelection,
    selected: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(56.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .semantics { contentDescription = "Latar ${selection.label}" }
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .border(
                    BorderStroke(if (selected) 2.5.dp else 1.dp, borderColor),
                    RoundedCornerShape(8.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            when (selection) {
                is BackgroundSelection.Original -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Block,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                is BackgroundSelection.Transparent -> {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val cell = 8.dp.toPx()
                        val cols = (size.width / cell).toInt() + 1
                        val rows = (size.height / cell).toInt() + 1
                        for (r in 0 until rows) {
                            for (c in 0 until cols) {
                                drawRect(
                                    color = if ((r + c) % 2 == 0) Color(0xFFD6D6D6) else Color(0xFF9E9E9E),
                                    topLeft = Offset(c * cell, r * cell),
                                    size = Size(cell, cell)
                                )
                            }
                        }
                    }
                }
                is BackgroundSelection.Solid -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(selection.argb))
                    )
                }
            }

            if (selected && selection is BackgroundSelection.Solid) {
                val isLightSwatch = Color(selection.argb).let {
                    (it.red * 0.299f + it.green * 0.587f + it.blue * 0.114f) > 0.65f
                }
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = if (isLightSwatch) Color(0xFF16181B) else Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = selection.label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CustomColorTile(
    argb: Int,
    selected: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(56.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp)
            .semantics { contentDescription = "Latar warna kustom" }
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(if (selected) Color(argb) else MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(BorderStroke(if (selected) 2.5.dp else 1.dp, borderColor), RoundedCornerShape(8.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Colorize,
                contentDescription = null,
                tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Kustom",
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}

@Composable
private fun CustomColorEditor(
    currentArgb: Int,
    onColorChange: (Int) -> Unit
) {
    val initialHsv = remember(currentArgb) {
        FloatArray(3).also { AndroidColor.colorToHSV(currentArgb, it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember { mutableFloatStateOf(initialHsv[1]) }
    var value by remember { mutableFloatStateOf(initialHsv[2]) }
    var hexText by remember {
        mutableStateOf(String.format("#%06X", currentArgb and 0xFFFFFF))
    }

    LaunchedEffect(currentArgb) {
        val normalized = String.format("#%06X", currentArgb and 0xFFFFFF)
        if (!hexText.equals(normalized, ignoreCase = true) && hexText.length == 7) {
            hexText = normalized
            val hsv = FloatArray(3)
            AndroidColor.colorToHSV(currentArgb, hsv)
            hue = hsv[0]
            sat = hsv[1]
            value = hsv[2]
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(2.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(currentArgb))
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
            )

            OutlinedTextField(
                value = hexText,
                onValueChange = { raw ->
                    val filtered = raw.uppercase().filter { it == '#' || it in '0'..'9' || it in 'A'..'F' }.take(7)
                    hexText = if (filtered.startsWith("#")) filtered else "#${filtered.take(6)}"
                    val clean = hexText.removePrefix("#")
                    if (clean.length == 6) {
                        val parsed = clean.toIntOrNull(16)
                        if (parsed != null) {
                            val argb = (0xFF shl 24) or parsed
                            val hsv = FloatArray(3)
                            AndroidColor.colorToHSV(argb, hsv)
                            hue = hsv[0]
                            sat = hsv[1]
                            value = hsv[2]
                            onColorChange(argb)
                        }
                    }
                },
                label = { Text("Kode Hex") },
                textStyle = PasLabMonoStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        PrecisionRulerSlider(
            label = "Warna (Hue)",
            valueText = "${hue.roundToInt()}°",
            value = hue,
            onValueChange = { next ->
                hue = next
                val argb = AndroidColor.HSVToColor(floatArrayOf(hue, sat.coerceAtLeast(0.15f), value.coerceAtLeast(0.2f)))
                hexText = String.format("#%06X", argb and 0xFFFFFF)
                onColorChange(argb)
            },
            valueRange = 0f..360f,
            tickCount = 13
        )

        PrecisionRulerSlider(
            label = "Kecerahan",
            valueText = "${(value * 100).roundToInt()}%",
            value = value,
            onValueChange = { next ->
                value = next
                val argb = AndroidColor.HSVToColor(floatArrayOf(hue, sat, value))
                hexText = String.format("#%06X", argb and 0xFFFFFF)
                onColorChange(argb)
            },
            valueRange = 0.05f..1f,
            tickCount = 11
        )
    }
}
