package id.paslab.editor.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionPolicyTest {

    @Test
    fun `requiredMediaPermissionsForSdk returns version-scoped least-privilege permissions`() {
        assertEquals(
            listOf(PermissionPolicy.READ_EXTERNAL_STORAGE),
            PermissionPolicy.requiredMediaPermissionsForSdk(26)
        )
        assertEquals(
            listOf(PermissionPolicy.READ_EXTERNAL_STORAGE),
            PermissionPolicy.requiredMediaPermissionsForSdk(32)
        )
        assertEquals(
            listOf(PermissionPolicy.READ_MEDIA_IMAGES),
            PermissionPolicy.requiredMediaPermissionsForSdk(33)
        )
        assertEquals(
            listOf(
                PermissionPolicy.READ_MEDIA_IMAGES,
                PermissionPolicy.READ_MEDIA_VISUAL_USER_SELECTED
            ),
            PermissionPolicy.requiredMediaPermissionsForSdk(34)
        )
        assertEquals(
            listOf(
                PermissionPolicy.READ_MEDIA_IMAGES,
                PermissionPolicy.READ_MEDIA_VISUAL_USER_SELECTED
            ),
            PermissionPolicy.requiredMediaPermissionsForSdk(35)
        )
    }

    @Test
    fun `isMediaAccessGranted honors full and Android 14 partial selection grants`() {
        assertFalse(PermissionPolicy.isMediaAccessGranted(32) { false })
        assertTrue(PermissionPolicy.isMediaAccessGranted(32) { it == PermissionPolicy.READ_EXTERNAL_STORAGE })

        assertFalse(PermissionPolicy.isMediaAccessGranted(33) { it == PermissionPolicy.READ_EXTERNAL_STORAGE })
        assertTrue(PermissionPolicy.isMediaAccessGranted(33) { it == PermissionPolicy.READ_MEDIA_IMAGES })

        assertFalse(PermissionPolicy.isMediaAccessGranted(34) { false })
        assertTrue(PermissionPolicy.isMediaAccessGranted(34) { it == PermissionPolicy.READ_MEDIA_IMAGES })
        assertTrue(PermissionPolicy.isMediaAccessGranted(34) { it == PermissionPolicy.READ_MEDIA_VISUAL_USER_SELECTED })
    }
}
