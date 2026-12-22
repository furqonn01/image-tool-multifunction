package id.paslab.editor.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResizeCropCalculatorTest {

    @Test
    fun `pas foto presets resolve exact 300 dpi pixel dimensions`() {
        assertEquals(
            PixelSize(236, 354),
            ResizeCropCalculator.resolveOutputSize(1200, 1600, ResizePreset.PAS_2X3, null, null, true)
        )
        assertEquals(
            PixelSize(354, 472),
            ResizeCropCalculator.resolveOutputSize(1200, 1600, ResizePreset.PAS_3X4, null, null, true)
        )
        assertEquals(
            PixelSize(472, 709),
            ResizeCropCalculator.resolveOutputSize(1200, 1600, ResizePreset.PAS_4X6, null, null, true)
        )
    }

    @Test
    fun `custom size respects aspect lock and clamps bounds`() {
        val locked = ResizeCropCalculator.resolveOutputSize(
            srcWidth = 2000,
            srcHeight = 1000,
            preset = ResizePreset.CUSTOM,
            customWidth = 800,
            customHeight = 999,
            lockAspectRatio = true
        )
        assertEquals(PixelSize(800, 400), locked)

        val unlocked = ResizeCropCalculator.resolveOutputSize(
            srcWidth = 2000,
            srcHeight = 1000,
            preset = ResizePreset.CUSTOM,
            customWidth = 600,
            customHeight = 900,
            lockAspectRatio = false
        )
        assertEquals(PixelSize(600, 900), unlocked)

        val clamped = ResizeCropCalculator.resolveOutputSize(
            srcWidth = 2000,
            srcHeight = 1000,
            preset = ResizePreset.CUSTOM,
            customWidth = 10,
            customHeight = 9999,
            lockAspectRatio = false
        )
        assertEquals(PixelSize(32, 4096), clamped)
    }

    @Test
    fun `crop rect stays strictly inside image bounds under extreme pan and zoom`() {
        val srcW = 1200
        val srcH = 800
        val rect = ResizeCropCalculator.computeCropRect(
            srcWidth = srcW,
            srcHeight = srcH,
            targetWidth = 354,
            targetHeight = 472,
            transform = CropTransform(scale = 2.5f, offsetXFraction = 5.0f, offsetYFraction = -5.0f)
        )

        assertTrue(rect.left >= 0)
        assertTrue(rect.top >= 0)
        assertTrue(rect.width > 0)
        assertTrue(rect.height > 0)
        assertTrue(rect.left + rect.width <= srcW)
        assertTrue(rect.top + rect.height <= srcH)
    }

    @Test
    fun `formatCmAtDpi and formatByteSize format in Indonesian locale`() {
        assertEquals("3,0×4,0 cm @ 300 DPI", ResizeCropCalculator.formatCmAtDpi(354, 472, 300))
        assertEquals("184 KB", ResizeCropCalculator.formatByteSize(184L * 1024L))
        assertEquals("2,00 MB", ResizeCropCalculator.formatByteSize(2L * 1024L * 1024L))
    }
}
