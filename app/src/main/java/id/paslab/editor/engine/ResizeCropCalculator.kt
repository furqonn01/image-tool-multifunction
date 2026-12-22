package id.paslab.editor.engine

import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

object ResizeCropCalculator {
    const val MIN_DIMENSION_PX = 32
    const val MAX_DIMENSION_PX = 4096
    const val MAX_ZOOM_SCALE = 4f
    private const val CM_PER_INCH = 2.54

    fun resolveOutputSize(
        srcWidth: Int,
        srcHeight: Int,
        preset: ResizePreset,
        customWidth: Int?,
        customHeight: Int?,
        lockAspectRatio: Boolean
    ): PixelSize {
        val safeSrcW = max(1, srcWidth)
        val safeSrcH = max(1, srcHeight)

        return when (preset) {
            ResizePreset.ORIGINAL -> PixelSize(
                width = safeSrcW.coerceIn(MIN_DIMENSION_PX, MAX_DIMENSION_PX),
                height = safeSrcH.coerceIn(MIN_DIMENSION_PX, MAX_DIMENSION_PX)
            )
            ResizePreset.CUSTOM -> {
                val aspect = safeSrcW.toFloat() / safeSrcH.toFloat()
                val rawW = customWidth?.takeIf { it > 0 }
                val rawH = customHeight?.takeIf { it > 0 }

                val (resolvedW, resolvedH) = when {
                    rawW != null && rawH != null -> {
                        if (lockAspectRatio) {
                            rawW to (rawW / aspect).roundToInt()
                        } else {
                            rawW to rawH
                        }
                    }
                    rawW != null -> {
                        if (lockAspectRatio) {
                            rawW to (rawW / aspect).roundToInt()
                        } else {
                            rawW to safeSrcH
                        }
                    }
                    rawH != null -> {
                        if (lockAspectRatio) {
                            (rawH * aspect).roundToInt() to rawH
                        } else {
                            safeSrcW to rawH
                        }
                    }
                    else -> safeSrcW to safeSrcH
                }

                PixelSize(
                    width = resolvedW.coerceIn(MIN_DIMENSION_PX, MAX_DIMENSION_PX),
                    height = resolvedH.coerceIn(MIN_DIMENSION_PX, MAX_DIMENSION_PX)
                )
            }
            else -> PixelSize(
                width = (preset.widthPx ?: safeSrcW).coerceIn(MIN_DIMENSION_PX, MAX_DIMENSION_PX),
                height = (preset.heightPx ?: safeSrcH).coerceIn(MIN_DIMENSION_PX, MAX_DIMENSION_PX)
            )
        }
    }

    fun computeCropRect(
        srcWidth: Int,
        srcHeight: Int,
        targetWidth: Int,
        targetHeight: Int,
        transform: CropTransform
    ): CropRect {
        val safeSrcW = max(1, srcWidth)
        val safeSrcH = max(1, srcHeight)
        val targetAspect = max(1, targetWidth).toFloat() / max(1, targetHeight).toFloat()
        val srcAspect = safeSrcW.toFloat() / safeSrcH.toFloat()

        // Largest centered rectangle inside source that matches target aspect ratio.
        val baseCropW: Float
        val baseCropH: Float
        if (srcAspect > targetAspect) {
            baseCropH = safeSrcH.toFloat()
            baseCropW = baseCropH * targetAspect
        } else {
            baseCropW = safeSrcW.toFloat()
            baseCropH = baseCropW / targetAspect
        }

        val scale = transform.scale.coerceIn(1f, MAX_ZOOM_SCALE)
        val cropW = (baseCropW / scale).roundToInt().coerceIn(1, safeSrcW)
        val cropH = (baseCropH / scale).roundToInt().coerceIn(1, safeSrcH)

        val maxLeft = (safeSrcW - cropW).coerceAtLeast(0)
        val maxTop = (safeSrcH - cropH).coerceAtLeast(0)

        // offsetXFraction/offsetYFraction represent pan direction relative to viewport:
        // dragging right (positive offset) moves the viewport window left.
        val centerLeft = maxLeft / 2f
        val centerTop = maxTop / 2f

        val shiftX = transform.offsetXFraction * cropW
        val shiftY = transform.offsetYFraction * cropH

        val left = (centerLeft - shiftX).roundToInt().coerceIn(0, maxLeft)
        val top = (centerTop - shiftY).roundToInt().coerceIn(0, maxTop)

        return CropRect(left = left, top = top, width = cropW, height = cropH)
    }

    fun formatCmAtDpi(widthPx: Int, heightPx: Int, dpi: Int = 300): String {
        val safeDpi = max(1, dpi).toDouble()
        val widthCm = widthPx / safeDpi * CM_PER_INCH
        val heightCm = heightPx / safeDpi * CM_PER_INCH
        val idLocale = Locale("id", "ID")
        return String.format(idLocale, "%.1f×%.1f cm @ %d DPI", widthCm, heightCm, dpi)
    }

    fun formatByteSize(bytes: Long): String {
        val safeBytes = bytes.coerceAtLeast(0L)
        val idLocale = Locale("id", "ID")
        return when {
            safeBytes < 1024L -> "$safeBytes B"
            safeBytes < 1024L * 1024L -> {
                val kb = safeBytes / 1024.0
                if (kb >= 100.0) {
                    "${kb.roundToInt()} KB"
                } else {
                    String.format(idLocale, "%.1f KB", kb)
                }
            }
            else -> {
                val mb = safeBytes / (1024.0 * 1024.0)
                String.format(idLocale, "%.2f MB", mb)
            }
        }
    }

    fun computeLockedHeight(widthPx: Int, srcWidth: Int, srcHeight: Int): Int {
        val aspect = max(1, srcWidth).toFloat() / max(1, srcHeight).toFloat()
        return (widthPx / aspect).roundToInt().coerceIn(MIN_DIMENSION_PX, MAX_DIMENSION_PX)
    }

    fun computeLockedWidth(heightPx: Int, srcWidth: Int, srcHeight: Int): Int {
        val aspect = max(1, srcWidth).toFloat() / max(1, srcHeight).toFloat()
        return (heightPx * aspect).roundToInt().coerceIn(MIN_DIMENSION_PX, MAX_DIMENSION_PX)
    }
}
