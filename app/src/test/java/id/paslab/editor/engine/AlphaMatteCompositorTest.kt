package id.paslab.editor.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AlphaMatteCompositorTest {

    @Test
    fun `upscaleMaskBilinear smoothly interpolates across rectangular target`() {
        val mask = floatArrayOf(
            0f, 1f,
            0f, 1f
        )
        val upscaled = AlphaMatteCompositor.upscaleMaskBilinear(mask, maskW = 2, maskH = 2, targetW = 5, targetH = 3)
        assertEquals(15, upscaled.size)
        // Left column stays 0, center column is 0.5, right column stays 1
        assertEquals(0f, upscaled[0], 0.001f)
        assertEquals(0.5f, upscaled[2], 0.001f)
        assertEquals(1f, upscaled[4], 0.001f)
        assertEquals(0.5f, upscaled[1 * 5 + 2], 0.001f)
    }

    @Test
    fun `remapConfidenceMask applies smoothstep around threshold`() {
        val input = floatArrayOf(0.0f, 0.35f, 0.5f, 0.65f, 1.0f)
        val remapped = AlphaMatteCompositor.remapConfidenceMask(input, threshold = 0.5f, transitionWidth = 0.24f)
        assertEquals(0f, remapped[0], 0.001f)
        assertEquals(0f, remapped[1], 0.001f)
        assertEquals(0.5f, remapped[2], 0.001f)
        assertEquals(1f, remapped[3], 0.001f)
        assertEquals(1f, remapped[4], 0.001f)
    }

    @Test
    fun `boxBlurMask softens hard edges while preserving constant regions`() {
        val mask = FloatArray(5 * 5) { idx -> if (idx % 5 >= 3) 1f else 0f }
        val blurred = AlphaMatteCompositor.boxBlurMask(mask, width = 5, height = 5, radius = 1)
        // Far left remains 0, boundary transitions between 0 and 1, far right remains 1
        assertEquals(0f, blurred[2 * 5 + 0], 0.001f)
        assertTrue(blurred[2 * 5 + 2] > 0f && blurred[2 * 5 + 2] < 1f)
        assertTrue(blurred[2 * 5 + 3] > 0f && blurred[2 * 5 + 3] < 1f)
        assertEquals(1f, blurred[2 * 5 + 4], 0.001f)
    }

    @Test
    fun `composite replaces background with Merah and Biru Baku and supports transparent alpha`() {
        val fg = intArrayOf(
            0xFF203040.toInt(), // foreground pixel (alpha 1)
            0xFF203040.toInt()  // background pixel (alpha 0)
        )
        val alpha = floatArrayOf(1f, 0f)

        val onRed = AlphaMatteCompositor.composite(
            foregroundArgb = fg,
            alphaMask = alpha,
            width = 2,
            height = 1,
            backgroundArgb = StudioBackgrounds.MERAH_BAKU.argb,
            defringeStrength = 0.35f
        )
        assertEquals(0xFF203040.toInt(), onRed[0])
        assertEquals(StudioBackgrounds.MERAH_BAKU.argb, onRed[1])

        val onBlue = AlphaMatteCompositor.composite(
            foregroundArgb = fg,
            alphaMask = alpha,
            width = 2,
            height = 1,
            backgroundArgb = StudioBackgrounds.BIRU_BAKU.argb,
            defringeStrength = 0.35f
        )
        assertEquals(StudioBackgrounds.BIRU_BAKU.argb, onBlue[1])

        val transparent = AlphaMatteCompositor.composite(
            foregroundArgb = fg,
            alphaMask = alpha,
            width = 2,
            height = 1,
            backgroundArgb = null,
            defringeStrength = 0.35f
        )
        assertEquals(0xFF, (transparent[0] ushr 24) and 0xFF)
        assertEquals(0x00, (transparent[1] ushr 24) and 0xFF)
    }

    @Test
    fun `composite applies defringe on semi-transparent boundary pixels`() {
        // Bright saturated green halo pixel at a=0.5 over neutral white background
        val haloPixel = 0xFF00FF00.toInt()
        val fg = intArrayOf(haloPixel)
        val alpha = floatArrayOf(0.5f)

        val withoutDefringe = AlphaMatteCompositor.composite(fg, alpha, 1, 1, 0xFFFFFFFF.toInt(), defringeStrength = 0f)
        val withDefringe = AlphaMatteCompositor.composite(fg, alpha, 1, 1, 0xFFFFFFFF.toInt(), defringeStrength = 1f)

        val rWithout = (withoutDefringe[0] shr 16) and 0xFF
        val gWithout = (withoutDefringe[0] shr 8) and 0xFF
        val rWith = (withDefringe[0] shr 16) and 0xFF
        val gWith = (withDefringe[0] shr 8) and 0xFF

        // Chroma spill is damped: green excess relative to red shrinks
        assertTrue((gWith - rWith) < (gWithout - rWithout))
    }
}
