package id.paslab.editor.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import id.paslab.editor.engine.PixelSize
import id.paslab.editor.engine.ResizeCropCalculator
import id.paslab.editor.engine.ResizePreset
import id.paslab.editor.ui.theme.PasLabMonoStyle

@Composable
fun ResizeToolPanel(
    selectedPreset: ResizePreset,
    customWidthText: String,
    customHeightText: String,
    lockAspectRatio: Boolean,
    targetSize: PixelSize,
    isTransformed: Boolean,
    onSelectPreset: (ResizePreset) -> Unit,
    onCustomWidthChange: (String) -> Unit,
    onCustomHeightChange: (String) -> Unit,
    onToggleAspectLock: () -> Unit,
    onResetCrop: () -> Unit,
    modifier: Modifier = Modifier
) {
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
                text = "Ukuran & Rasio",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${targetSize.width}×${targetSize.height} px",
                style = PasLabMonoStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(ResizePreset.entries, key = { it.id }) { preset ->
                val selected = preset == selectedPreset
                FilterChip(
                    selected = selected,
                    onClick = { onSelectPreset(preset) },
                    label = {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        AnimatedVisibility(visible = selectedPreset == ResizePreset.CUSTOM) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = customWidthText,
                    onValueChange = onCustomWidthChange,
                    label = { Text("Lebar (px)") },
                    textStyle = PasLabMonoStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )

                IconToggleButton(
                    checked = lockAspectRatio,
                    onCheckedChange = { onToggleAspectLock() },
                    modifier = Modifier
                        .size(48.dp)
                        .semantics {
                            contentDescription = if (lockAspectRatio) "Kunci rasio aktif" else "Kunci rasio nonaktif"
                        }
                ) {
                    Icon(
                        imageVector = if (lockAspectRatio) Icons.Outlined.Link else Icons.Outlined.LinkOff,
                        contentDescription = null,
                        tint = if (lockAspectRatio) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                OutlinedTextField(
                    value = customHeightText,
                    onValueChange = onCustomHeightChange,
                    label = { Text("Tinggi (px)") },
                    textStyle = PasLabMonoStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = ResizeCropCalculator.formatCmAtDpi(targetSize.width, targetSize.height, 300),
                style = PasLabMonoStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isTransformed) {
                TextButton(
                    onClick = onResetCrop,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CenterFocusStrong,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pusatkan Foto")
                }
            } else {
                Spacer(modifier = Modifier.height(48.dp))
            }
        }
    }
}
