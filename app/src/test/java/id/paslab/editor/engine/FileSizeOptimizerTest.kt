package id.paslab.editor.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.roundToInt

class FileSizeOptimizerTest {

    private fun fakeFrame(scale: Float, format: OutputFormat, quality: Int, baseBytes: Int): EncodedFrame {
        val factor: Double = when (format) {
            OutputFormat.PNG -> (scale * scale).toDouble()
            OutputFormat.JPEG, OutputFormat.WEBP -> (scale * scale).toDouble() * (0.15 + 0.85 * (quality / 100.0))
        }
        val size = (baseBytes * factor).roundToInt().coerceAtLeast(1024)
        return EncodedFrame(
            bytes = ByteArray(size),
            width = (1000 * scale).roundToInt(),
            height = (1000 * scale).roundToInt(),
            qualityUsed = if (format == OutputFormat.PNG) 100 else quality,
            format = format,
            scaleFactor = scale
        )
    }

    @Test
    fun `manual quality mode encodes once at requested quality`() {
        var calls = 0
        val result = FileSizeOptimizer.optimize(
            state = SizeControlState(format = OutputFormat.JPEG, useTargetKb = false, manualQuality = 72),
            encoder = { scale, fmt, q ->
                calls++
                fakeFrame(scale, fmt, q, baseBytes = 500_000)
            }
        )
        assertEquals(1, calls)
        assertEquals(72, result.frame.qualityUsed)
        assertEquals(1f, result.frame.scaleFactor, 0.001f)
        assertNull(result.targetBytes)
        assertTrue(result.targetMet)
    }

    @Test
    fun `target kb mode finds highest fitting quality via binary search`() {
        val targetKb = 200
        val baseBytes = 500_000
        val result = FileSizeOptimizer.optimize(
            state = SizeControlState(format = OutputFormat.JPEG, useTargetKb = true, targetKb = targetKb, allowDownscale = false),
            encoder = { scale, fmt, q -> fakeFrame(scale, fmt, q, baseBytes) }
        )
        assertTrue(result.targetMet)
        assertTrue(result.frame.bytes.size <= targetKb * 1024)
        assertEquals(1f, result.frame.scaleFactor, 0.001f)

        // One quality step higher should exceed targetKb
        val higher = fakeFrame(1f, OutputFormat.JPEG, result.frame.qualityUsed + 1, baseBytes)
        assertTrue(higher.bytes.size > targetKb * 1024)
    }

    @Test
    fun `unreachable target without downscale honestly reports targetMet false`() {
        val result = FileSizeOptimizer.optimize(
            state = SizeControlState(format = OutputFormat.JPEG, useTargetKb = true, targetKb = 50, allowDownscale = false),
            encoder = { scale, fmt, q -> fakeFrame(scale, fmt, q, baseBytes = 1_000_000) }
        )
        assertFalse(result.targetMet)
        assertEquals(1f, result.frame.scaleFactor, 0.001f)
        assertEquals(18, result.frame.qualityUsed)
    }

    @Test
    fun `downscale fallback meets target kb with preserved sharpness`() {
        val targetKb = 150
        val result = FileSizeOptimizer.optimize(
            state = SizeControlState(format = OutputFormat.WEBP, useTargetKb = true, targetKb = targetKb, allowDownscale = true),
            encoder = { scale, fmt, q -> fakeFrame(scale, fmt, q, baseBytes = 1_000_000) }
        )
        assertTrue(result.targetMet)
        assertTrue(result.frame.bytes.size <= targetKb * 1024)
        assertTrue(result.frame.scaleFactor < 1f)
        assertTrue(result.frame.qualityUsed >= 45)
    }

    @Test
    fun `png mode downscales iteratively when target kb requires it`() {
        val targetKb = 250
        val result = FileSizeOptimizer.optimize(
            state = SizeControlState(format = OutputFormat.PNG, useTargetKb = true, targetKb = targetKb, allowDownscale = true),
            encoder = { scale, fmt, q -> fakeFrame(scale, fmt, q, baseBytes = 1_200_000) }
        )
        assertTrue(result.targetMet)
        assertTrue(result.frame.bytes.size <= targetKb * 1024)
        assertTrue(result.frame.scaleFactor < 1f)
    }
}
