package id.paslab.editor.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import id.paslab.editor.ui.theme.PasLabMonoCompactStyle

@Composable
fun EmptyStudioView(
    onPickGallery: () -> Unit,
    onTakePhoto: () -> Unit,
    modifier: Modifier = Modifier
) {
    val frameColor = MaterialTheme.colorScheme.outline
    val guideColor = MaterialTheme.colorScheme.outlineVariant
    val accentColor = MaterialTheme.colorScheme.secondary
    val subjectColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.widthIn(max = 420.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Architectural darkroom 3:4 viewfinder aperture mark
            Canvas(
                modifier = Modifier
                    .width(148.dp)
                    .height(196.dp)
            ) {
                val strokeMain = 2.dp.toPx()
                val strokeHair = 1.dp.toPx()
                val bracket = 22.dp.toPx()
                val pad = 6.dp.toPx()

                val left = pad
                val top = pad
                val right = size.width - pad
                val bottom = size.height - pad
                val innerW = right - left
                val innerH = bottom - top

                // Hairline inner frame
                drawRoundRect(
                    color = guideColor,
                    topLeft = Offset(left + 6.dp.toPx(), top + 6.dp.toPx()),
                    size = Size(innerW - 12.dp.toPx(), innerH - 12.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                    style = Stroke(width = strokeHair)
                )

                // Dashed optical head/eye alignment crosshairs
                val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                val eyeY = top + innerH * 0.40f
                drawLine(
                    color = guideColor,
                    start = Offset(left + 12.dp.toPx(), eyeY),
                    end = Offset(right - 12.dp.toPx(), eyeY),
                    strokeWidth = strokeHair,
                    pathEffect = dash
                )
                drawLine(
                    color = guideColor,
                    start = Offset(size.width / 2f, top + 12.dp.toPx()),
                    end = Offset(size.width / 2f, bottom - 12.dp.toPx()),
                    strokeWidth = strokeHair,
                    pathEffect = dash
                )

                // Subtle head oval guide
                drawOval(
                    color = subjectColor,
                    topLeft = Offset(size.width / 2f - innerW * 0.19f, top + innerH * 0.21f),
                    size = Size(innerW * 0.38f, innerH * 0.36f),
                    style = Stroke(width = 1.25.dp.toPx())
                )

                // Subtle shoulder arc
                val shoulderPath = Path().apply {
                    moveTo(left + innerW * 0.16f, bottom - 14.dp.toPx())
                    quadraticTo(
                        size.width / 2f,
                        top + innerH * 0.54f,
                        right - innerW * 0.16f,
                        bottom - 14.dp.toPx()
                    )
                }
                drawPath(
                    path = shoulderPath,
                    color = subjectColor,
                    style = Stroke(width = 1.25.dp.toPx())
                )

                // Four corner registration brackets (top-right in darkroom amber)
                // Top-left
                drawLine(frameColor, Offset(left, top + bracket), Offset(left, top), strokeMain, StrokeCap.Square)
                drawLine(frameColor, Offset(left, top), Offset(left + bracket, top), strokeMain, StrokeCap.Square)
                // Top-right (amber calibration tick)
                drawLine(accentColor, Offset(right - bracket, top), Offset(right, top), strokeMain, StrokeCap.Square)
                drawLine(accentColor, Offset(right, top), Offset(right, top + bracket), strokeMain, StrokeCap.Square)
                // Bottom-left
                drawLine(frameColor, Offset(left, bottom - bracket), Offset(left, bottom), strokeMain, StrokeCap.Square)
                drawLine(frameColor, Offset(left, bottom), Offset(left + bracket, bottom), strokeMain, StrokeCap.Square)
                // Bottom-right
                drawLine(frameColor, Offset(right - bracket, bottom), Offset(right, bottom), strokeMain, StrokeCap.Square)
                drawLine(frameColor, Offset(right, bottom - bracket), Offset(right, bottom), strokeMain, StrokeCap.Square)
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "PasLab",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = "Ubah ukuran pas foto, ganti latar merah atau biru, dan atur batas ukuran file langsung di perangkat.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(28.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)
            ) {
                Button(
                    onClick = onPickGallery,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoLibrary,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Galeri",
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                OutlinedButton(
                    onClick = onTakePhoto,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PhotoCamera,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Kamera",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "2×3 · 3×4 · 4×6 cm   |   Merah & Biru   |   Target KB",
                style = PasLabMonoCompactStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}
