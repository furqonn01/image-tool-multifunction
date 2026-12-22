package id.paslab.editor.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Compare
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.GridOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import id.paslab.editor.engine.PixelSize

@Composable
fun PhotoCanvasStage(
    previewBitmap: Bitmap?,
    originalCroppedBitmap: Bitmap?,
    targetSize: PixelSize,
    showTransparentChecker: Boolean,
    showPasFotoGuide: Boolean,
    isSegmenting: Boolean,
    isComparingOriginal: Boolean,
    onToggleGuide: () -> Unit,
    onCompareChanged: (Boolean) -> Unit,
    onTransformGesture: (zoomDelta: Float, panXFractionDelta: Float, panYFractionDelta: Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeBitmap = if (isComparingOriginal && originalCroppedBitmap != null) {
        originalCroppedBitmap
    } else {
        previewBitmap
    }

    val imageBitmap = remember(activeBitmap) {
        activeBitmap?.asImageBitmap()
    }

    val aspect = (targetSize.width.toFloat() / targetSize.height.coerceAtLeast(1).toFloat())
        .coerceIn(0.35f, 3.0f)

    val wellColor = MaterialTheme.colorScheme.surfaceContainerLowest
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    val guideColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.78f)
    val guideSubtle = Color.White.copy(alpha = 0.55f)
    val checkerLight = Color(0xFFCCCCCC)
    val checkerDark = Color(0xFF999999)

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(wellColor)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        // Framed output preview matching exact target aspect ratio
        Box(
            modifier = Modifier
                .aspectRatio(aspect, matchHeightConstraintsFirst = aspect < 1f)
                .clip(RoundedCornerShape(4.dp))
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val w = size.width.coerceAtLeast(1).toFloat()
                        val h = size.height.coerceAtLeast(1).toFloat()
                        onTransformGesture(zoom, pan.x / w, pan.y / h)
                    }
                }
        ) {
            if (showTransparentChecker) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cell = 10.dp.toPx()
                    val cols = (size.width / cell).toInt() + 1
                    val rows = (size.height / cell).toInt() + 1
                    for (r in 0 until rows) {
                        for (c in 0 until cols) {
                            drawRect(
                                color = if ((r + c) % 2 == 0) checkerLight else checkerDark,
                                topLeft = Offset(c * cell, r * cell),
                                size = Size(cell, cell)
                            )
                        }
                    }
                }
            }

            if (imageBitmap != null) {
                Image(
                    bitmap = imageBitmap,
                    contentDescription = if (isComparingOriginal) "Foto asli" else "Pratinjau hasil edit",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Optional optical pas foto head-and-shoulder alignment overlay
            if (showPasFotoGuide && !isComparingOriginal) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
                    val stroke = 1.dp.toPx()

                    // Crown line (~12% from top) & chin line (~56%) & eye line (~36%)
                    val crownY = size.height * 0.12f
                    val eyeY = size.height * 0.36f
                    val chinY = size.height * 0.56f
                    val centerX = size.width * 0.5f

                    // Subtle dark backing line for legibility on bright backgrounds
                    drawLine(Color.Black.copy(alpha = 0.25f), Offset(0f, eyeY), Offset(size.width, eyeY), stroke + 1f, pathEffect = dash)
                    drawLine(guideColor, Offset(0f, eyeY), Offset(size.width, eyeY), stroke, pathEffect = dash)

                    drawLine(guideSubtle, Offset(size.width * 0.2f, crownY), Offset(size.width * 0.8f, crownY), stroke, pathEffect = dash)
                    drawLine(guideSubtle, Offset(size.width * 0.25f, chinY), Offset(size.width * 0.75f, chinY), stroke, pathEffect = dash)

                    // Center vertical axis
                    drawLine(Color.Black.copy(alpha = 0.22f), Offset(centerX, 0f), Offset(centerX, size.height), stroke + 1f, pathEffect = dash)
                    drawLine(guideSubtle, Offset(centerX, 0f), Offset(centerX, size.height), stroke, pathEffect = dash)

                    // Head proportion oval
                    val ovalW = size.width * 0.44f
                    val ovalH = chinY - crownY
                    drawOval(
                        color = guideColor,
                        topLeft = Offset(centerX - ovalW / 2f, crownY),
                        size = Size(ovalW, ovalH),
                        style = Stroke(width = 1.1.dp.toPx(), pathEffect = dash)
                    )
                }
            }

            // Single-hairline frame outline around output bounds
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    color = borderColor,
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }

        // Top-start floating Guide toggle pill (min 48dp touch height)
        Surface(
            onClick = onToggleGuide,
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.92f),
            border = BorderStroke(
                1.dp,
                if (showPasFotoGuide) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .align(Alignment.TopStart)
                .heightIn(min = 48.dp)
                .semantics {
                    contentDescription = if (showPasFotoGuide) "Sembunyikan panduan pas foto" else "Tampilkan panduan pas foto"
                }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = if (showPasFotoGuide) Icons.Outlined.GridOn else Icons.Outlined.GridOff,
                    contentDescription = null,
                    tint = if (showPasFotoGuide) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Panduan",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Non-blocking ML Kit segmentation status badge (top-end)
        AnimatedVisibility(
            visible = isSegmenting,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Memisahkan subjek…",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        // Press-and-hold Before/After compare pill (bottom-end)
        if (originalCroppedBitmap != null && previewBitmap != null && originalCroppedBitmap !== previewBitmap) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isComparingOriginal) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.92f)
                },
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .heightIn(min = 48.dp)
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                onCompareChanged(true)
                                tryAwaitRelease()
                                onCompareChanged(false)
                            }
                        )
                    }
                    .semantics { contentDescription = "Tahan untuk membandingkan foto asli" }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Compare,
                        contentDescription = null,
                        tint = if (isComparingOriginal) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isComparingOriginal) "Asli" else "Bandingkan",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isComparingOriginal) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        }
                    )
                }
            }
        }
    }
}
