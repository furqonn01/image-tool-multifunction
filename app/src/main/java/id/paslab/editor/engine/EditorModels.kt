package id.paslab.editor.engine

enum class EditorTool(val label: String) {
    RESIZE("Ukuran"),
    BACKGROUND("Latar"),
    FILE_SIZE("File")
}

enum class ThemePreference(val label: String) {
    SYSTEM("Sistem"),
    DARK("Gelap"),
    LIGHT("Terang")
}

enum class ResizePreset(
    val id: String,
    val label: String,
    val widthPx: Int?,
    val heightPx: Int?,
    val cmLabel: String?
) {
    ORIGINAL("original", "Asli", null, null, null),
    PAS_2X3("2x3", "2×3", 236, 354, "2×3 cm"),
    PAS_3X4("3x4", "3×4", 354, 472, "3×4 cm"),
    PAS_4X6("4x6", "4×6", 472, 709, "4×6 cm"),
    SQUARE_1_1("1_1", "1:1", 1080, 1080, null),
    PORTRAIT_4_5("4_5", "4:5", 1080, 1350, null),
    CUSTOM("custom", "Kustom", null, null, null)
}

sealed interface BackgroundSelection {
    val id: String
    val label: String

    data object Original : BackgroundSelection {
        override val id: String = "asli"
        override val label: String = "Asli"
    }

    data object Transparent : BackgroundSelection {
        override val id: String = "transparan"
        override val label: String = "Transparan"
    }

    data class Solid(
        override val id: String,
        override val label: String,
        val argb: Int
    ) : BackgroundSelection
}

object StudioBackgrounds {
    val MERAH_BAKU = BackgroundSelection.Solid("merah_baku", "Merah", 0xFFDB1514.toInt())
    val MERAH_GELAP = BackgroundSelection.Solid("merah_gelap", "Merah Gelap", 0xFFB71C1C.toInt())
    val BIRU_BAKU = BackgroundSelection.Solid("biru_baku", "Biru", 0xFF0B63CE.toInt())
    val BIRU_CERAH = BackgroundSelection.Solid("biru_cerah", "Biru Cerah", 0xFF1982E6.toInt())
    val PUTIH = BackgroundSelection.Solid("putih", "Putih", 0xFFFFFFFF.toInt())
    val ABU = BackgroundSelection.Solid("abu", "Abu", 0xFFE5E7EB.toInt())

    val presets: List<BackgroundSelection> = listOf(
        BackgroundSelection.Original,
        MERAH_BAKU,
        MERAH_GELAP,
        BIRU_BAKU,
        BIRU_CERAH,
        PUTIH,
        ABU,
        BackgroundSelection.Transparent
    )
}

enum class OutputFormat(
    val label: String,
    val extension: String,
    val mimeType: String,
    val supportsAlpha: Boolean
) {
    JPEG("JPG", "jpg", "image/jpeg", false),
    WEBP("WEBP", "webp", "image/webp", true),
    PNG("PNG", "png", "image/png", true)
}

data class CropTransform(
    val scale: Float = 1f,
    val offsetXFraction: Float = 0f,
    val offsetYFraction: Float = 0f
)

data class MatteSettings(
    val threshold: Float = 0.50f,
    val featherRadius: Int = 2,
    val defringeStrength: Float = 0.35f
)

data class SizeControlState(
    val format: OutputFormat = OutputFormat.JPEG,
    val useTargetKb: Boolean = true,
    val targetKb: Int = 200,
    val manualQuality: Int = 85,
    val allowDownscale: Boolean = true
)

data class EncodedFrame(
    val bytes: ByteArray,
    val width: Int,
    val height: Int,
    val qualityUsed: Int,
    val format: OutputFormat,
    val scaleFactor: Float
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is EncodedFrame) return false
        return bytes.contentEquals(other.bytes) &&
            width == other.width &&
            height == other.height &&
            qualityUsed == other.qualityUsed &&
            format == other.format &&
            scaleFactor == other.scaleFactor
    }

    override fun hashCode(): Int {
        var result = bytes.contentHashCode()
        result = 31 * result + width
        result = 31 * result + height
        result = 31 * result + qualityUsed
        result = 31 * result + format.hashCode()
        result = 31 * result + scaleFactor.hashCode()
        return result
    }
}

data class OptimizationResult(
    val frame: EncodedFrame,
    val targetBytes: Int?,
    val targetMet: Boolean
)

data class PixelSize(
    val width: Int,
    val height: Int
)

data class CropRect(
    val left: Int,
    val top: Int,
    val width: Int,
    val height: Int
)
