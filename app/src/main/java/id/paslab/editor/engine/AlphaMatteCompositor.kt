package id.paslab.editor.engine

import kotlin.math.floor
import kotlin.math.roundToInt

object AlphaMatteCompositor {

    fun upscaleMaskBilinear(
        mask: FloatArray,
        maskW: Int,
        maskH: Int,
        targetW: Int,
        targetH: Int
    ): FloatArray {
        require(maskW > 0 && maskH > 0) { "Mask dimensions must be positive" }
        require(targetW > 0 && targetH > 0) { "Target dimensions must be positive" }
        require(mask.size >= maskW * maskH) { "Mask buffer is smaller than maskW * maskH" }

        if (maskW == targetW && maskH == targetH) {
            return mask.copyOf()
        }

        val out = FloatArray(targetW * targetH)
        val scaleX = if (targetW > 1) (maskW - 1).toFloat() / (targetW - 1).toFloat() else 0f
        val scaleY = if (targetH > 1) (maskH - 1).toFloat() / (targetH - 1).toFloat() else 0f

        for (y in 0 until targetH) {
            val srcY = y * scaleY
            val y0 = floor(srcY).toInt().coerceIn(0, maskH - 1)
            val y1 = (y0 + 1).coerceAtMost(maskH - 1)
            val fy = srcY - y0
            val row0 = y0 * maskW
            val row1 = y1 * maskW
            val outRow = y * targetW

            for (x in 0 until targetW) {
                val srcX = x * scaleX
                val x0 = floor(srcX).toInt().coerceIn(0, maskW - 1)
                val x1 = (x0 + 1).coerceAtMost(maskW - 1)
                val fx = srcX - x0

                val v00 = mask[row0 + x0]
                val v10 = mask[row0 + x1]
                val v01 = mask[row1 + x0]
                val v11 = mask[row1 + x1]

                val top = v00 + (v10 - v00) * fx
                val bottom = v01 + (v11 - v01) * fx
                out[outRow + x] = (top + (bottom - top) * fy).coerceIn(0f, 1f)
            }
        }
        return out
    }

    fun remapConfidenceMask(
        mask: FloatArray,
        threshold: Float,
        transitionWidth: Float = 0.24f
    ): FloatArray {
        val half = transitionWidth.coerceAtLeast(0.02f) / 2f
        val low = (threshold - half).coerceIn(0f, 0.98f)
        val high = (threshold + half).coerceIn(low + 0.01f, 1f)
        val invSpan = 1f / (high - low)

        val out = FloatArray(mask.size)
        for (i in mask.indices) {
            val t = ((mask[i] - low) * invSpan).coerceIn(0f, 1f)
            out[i] = t * t * (3f - 2f * t)
        }
        return out
    }

    fun boxBlurMask(
        mask: FloatArray,
        width: Int,
        height: Int,
        radius: Int
    ): FloatArray {
        require(width > 0 && height > 0) { "Dimensions must be positive" }
        require(mask.size >= width * height) { "Mask buffer is smaller than width * height" }

        val r = radius.coerceIn(0, 16)
        if (r == 0) return mask.copyOf()

        val temp = FloatArray(width * height)
        val out = FloatArray(width * height)
        val windowSize = (r * 2 + 1).toFloat()

        // Horizontal sliding-window pass with edge clamping
        for (y in 0 until height) {
            val rowOffset = y * width
            var sum = mask[rowOffset] * (r + 1)
            for (k in 1..r) {
                sum += mask[rowOffset + k.coerceAtMost(width - 1)]
            }
            for (x in 0 until width) {
                temp[rowOffset + x] = (sum / windowSize).coerceIn(0f, 1f)
                val addIdx = (x + r + 1).coerceAtMost(width - 1)
                val remIdx = (x - r).coerceAtLeast(0)
                sum += mask[rowOffset + addIdx] - mask[rowOffset + remIdx]
            }
        }

        // Vertical sliding-window pass with edge clamping
        for (x in 0 until width) {
            var sum = temp[x] * (r + 1)
            for (k in 1..r) {
                sum += temp[k.coerceAtMost(height - 1) * width + x]
            }
            for (y in 0 until height) {
                out[y * width + x] = (sum / windowSize).coerceIn(0f, 1f)
                val addY = (y + r + 1).coerceAtMost(height - 1)
                val remY = (y - r).coerceAtLeast(0)
                sum += temp[addY * width + x] - temp[remY * width + x]
            }
        }
        return out
    }

    fun composite(
        foregroundArgb: IntArray,
        alphaMask: FloatArray,
        width: Int,
        height: Int,
        backgroundArgb: Int?,
        defringeStrength: Float
    ): IntArray {
        val count = width * height
        require(foregroundArgb.size >= count) { "Foreground buffer is smaller than width * height" }
        require(alphaMask.size >= count) { "Alpha mask is smaller than width * height" }

        val out = IntArray(count)
        val defringe = defringeStrength.coerceIn(0f, 1f)

        if (backgroundArgb == null) {
            for (i in 0 until count) {
                val a = alphaMask[i].coerceIn(0f, 1f)
                val alphaByte = (a * 255f).roundToInt().coerceIn(0, 255)
                val rgb = foregroundArgb[i] and 0x00FFFFFF
                out[i] = (alphaByte shl 24) or rgb
            }
            return out
        }

        val bgR = (backgroundArgb shr 16) and 0xFF
        val bgG = (backgroundArgb shr 8) and 0xFF
        val bgB = backgroundArgb and 0xFF

        for (i in 0 until count) {
            val fg = foregroundArgb[i]
            var fgR = ((fg shr 16) and 0xFF).toFloat()
            var fgG = ((fg shr 8) and 0xFF).toFloat()
            var fgB = (fg and 0xFF).toFloat()

            val a = alphaMask[i].coerceIn(0f, 1f)

            // Boundary defringing: neutralize color spill on semi-transparent hair/shoulder edges
            // so the original backdrop tint doesn't create a glowing halo on Merah/Biru backgrounds.
            if (defringe > 0f && a > 0.08f && a < 0.92f) {
                val edgeWeight = (1f - kotlin.math.abs(a - 0.5f) * 2f).coerceIn(0f, 1f)
                val spillFactor = edgeWeight * defringe * 0.65f
                val luma = fgR * 0.299f + fgG * 0.587f + fgB * 0.114f
                fgR += (luma - fgR) * spillFactor
                fgG += (luma - fgG) * spillFactor
                fgB += (luma - fgB) * spillFactor
            }

            val invA = 1f - a
            val outR = (fgR * a + bgR * invA).roundToInt().coerceIn(0, 255)
            val outG = (fgG * a + bgG * invA).roundToInt().coerceIn(0, 255)
            val outB = (fgB * a + bgB * invA).roundToInt().coerceIn(0, 255)

            out[i] = (0xFF shl 24) or (outR shl 16) or (outG shl 8) or outB
        }

        return out
    }
}
