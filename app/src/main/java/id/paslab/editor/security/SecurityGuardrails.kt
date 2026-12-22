package id.paslab.editor.security

import java.io.File

/**
 * Pure-Kotlin security checks guarding image decoding, URI schemes, filename generation,
 * cache path containment, and hex color parsing.
 */
object SecurityGuardrails {
    const val MAX_IMAGE_EDGE_PX = 20_000
    const val MAX_IMAGE_PIXELS = 150_000_000L // 150 MP decompression-bomb cap
    const val MAX_INPUT_FILE_BYTES = 50L * 1024L * 1024L // 50 MB max input file
    private const val MAX_FILE_TOKEN_LENGTH = 24

    sealed interface ValidationResult {
        data object Valid : ValidationResult
        data class Invalid(val reason: String) : ValidationResult
    }

    /**
     * Accept only Android content:// URIs provided by Photo Picker, SAF, or our own FileProvider.
     * Rejects file://, http(s)://, javascript:, data:, and null schemes.
     */
    fun isAllowedInputScheme(scheme: String?): Boolean {
        return scheme != null && scheme.equals("content", ignoreCase = true)
    }

    /**
     * Reject malformed images, extreme dimensions, decompression bombs, and oversized files
     * before allocating any pixel buffer.
     */
    fun validateImageMetadata(
        width: Int,
        height: Int,
        fileBytes: Long
    ): ValidationResult {
        if (width <= 0 || height <= 0) {
            return ValidationResult.Invalid("Dimensi gambar tidak valid atau berkas rusak.")
        }
        if (width > MAX_IMAGE_EDGE_PX || height > MAX_IMAGE_EDGE_PX) {
            return ValidationResult.Invalid("Resolusi gambar melebihi batas aman (${MAX_IMAGE_EDGE_PX} px).")
        }
        val pixels = width.toLong() * height.toLong()
        if (pixels > MAX_IMAGE_PIXELS) {
            return ValidationResult.Invalid("Ukuran piksel gambar terlalu besar (batas aman 150 MP).")
        }
        if (fileBytes > MAX_INPUT_FILE_BYTES) {
            return ValidationResult.Invalid("Ukuran berkas gambar melebihi batas aman 50 MB.")
        }
        return ValidationResult.Valid
    }

    /**
     * Strictly sanitize filename segments to lowercase ASCII [a-z0-9_], blocking traversal
     * sequences ("../", "/", "\\", null bytes, control chars).
     */
    fun sanitizeFileToken(raw: String, fallback: String): String {
        val cleaned = buildString(raw.length.coerceAtMost(MAX_FILE_TOKEN_LENGTH)) {
            for (ch in raw.lowercase()) {
                if (ch in 'a'..'z' || ch in '0'..'9' || ch == '_') {
                    append(ch)
                    if (length >= MAX_FILE_TOKEN_LENGTH) break
                }
            }
        }
        return cleaned.ifEmpty { fallback }
    }

    /**
     * Confirm a resolved canonical child path stays strictly inside its intended parent directory.
     */
    fun isPathContainedInDir(parentCanonicalPath: String, childCanonicalPath: String): Boolean {
        val normalizedParent = parentCanonicalPath.trimEnd('/', '\\')
        val prefix = normalizedParent + File.separator
        return childCanonicalPath.startsWith(prefix)
    }

    /**
     * Strictly parse 6-digit RGB hex color ("#RRGGBB" or "RRGGBB") into opaque ARGB.
     */
    fun parseOpaqueHexColor(raw: String): Int? {
        val trimmed = raw.trim()
        val hex = if (trimmed.startsWith("#")) trimmed.substring(1) else trimmed
        if (hex.length != 6) return null
        if (!hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
        val rgb = hex.toIntOrNull(16) ?: return null
        return (0xFF shl 24) or rgb
    }
}
