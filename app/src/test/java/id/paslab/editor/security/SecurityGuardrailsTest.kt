package id.paslab.editor.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class SecurityGuardrailsTest {

    @Test
    fun `isAllowedInputScheme accepts content only`() {
        assertTrue(SecurityGuardrails.isAllowedInputScheme("content"))
        assertTrue(SecurityGuardrails.isAllowedInputScheme("CONTENT"))

        assertFalse(SecurityGuardrails.isAllowedInputScheme("file"))
        assertFalse(SecurityGuardrails.isAllowedInputScheme("http"))
        assertFalse(SecurityGuardrails.isAllowedInputScheme("https"))
        assertFalse(SecurityGuardrails.isAllowedInputScheme("javascript"))
        assertFalse(SecurityGuardrails.isAllowedInputScheme(""))
        assertFalse(SecurityGuardrails.isAllowedInputScheme(null))
    }

    @Test
    fun `validateImageMetadata blocks decompression bombs and oversized files`() {
        assertEquals(
            SecurityGuardrails.ValidationResult.Valid,
            SecurityGuardrails.validateImageMetadata(4000, 3000, 4L * 1024 * 1024)
        )
        assertTrue(
            SecurityGuardrails.validateImageMetadata(0, 1000, 1024) is SecurityGuardrails.ValidationResult.Invalid
        )
        assertTrue(
            SecurityGuardrails.validateImageMetadata(25_000, 100, 1024) is SecurityGuardrails.ValidationResult.Invalid
        )
        assertTrue(
            SecurityGuardrails.validateImageMetadata(15_000, 15_000, 1024) is SecurityGuardrails.ValidationResult.Invalid
        )
        assertTrue(
            SecurityGuardrails.validateImageMetadata(1000, 1000, 60L * 1024 * 1024) is SecurityGuardrails.ValidationResult.Invalid
        )
    }

    @Test
    fun `sanitizeFileToken strips path traversal and unsafe characters`() {
        assertEquals("etcpasswd", SecurityGuardrails.sanitizeFileToken("../../etc/passwd", "safe"))
        assertEquals("merah_baku", SecurityGuardrails.sanitizeFileToken("Merah_Baku!", "safe"))
        assertEquals("safe", SecurityGuardrails.sanitizeFileToken("../\\/\u0000", "safe"))
        assertEquals(24, SecurityGuardrails.sanitizeFileToken("a".repeat(40), "safe").length)
    }

    @Test
    fun `isPathContainedInDir prevents directory escape`() {
        val base = "/data/user/0/id.paslab.editor/cache/exports"
        assertTrue(SecurityGuardrails.isPathContainedInDir(base, "$base${File.separator}paslab_out.jpg"))
        assertFalse(SecurityGuardrails.isPathContainedInDir(base, "/data/user/0/id.paslab.editor/cache/exports_evil/a.jpg"))
        assertFalse(SecurityGuardrails.isPathContainedInDir(base, "/data/user/0/id.paslab.editor/shared_prefs/a.xml"))
    }

    @Test
    fun `parseOpaqueHexColor parses valid RGB hex and rejects malformed input`() {
        assertEquals(0xFFDB1514.toInt(), SecurityGuardrails.parseOpaqueHexColor("#DB1514"))
        assertEquals(0xFF0B63CE.toInt(), SecurityGuardrails.parseOpaqueHexColor("0b63ce"))
        assertNotNull(SecurityGuardrails.parseOpaqueHexColor("#FFFFFF"))
        assertNull(SecurityGuardrails.parseOpaqueHexColor("#12345"))
        assertNull(SecurityGuardrails.parseOpaqueHexColor("#GGGGGG"))
        assertNull(SecurityGuardrails.parseOpaqueHexColor("javascript:alert(1)"))
    }
}
