package id.paslab.editor.security

/**
 * Pure-Kotlin version-scoped media permission policy supporting Android 8-15+.
 */
object PermissionPolicy {
    const val READ_EXTERNAL_STORAGE = "android.permission.READ_EXTERNAL_STORAGE"
    const val READ_MEDIA_IMAGES = "android.permission.READ_MEDIA_IMAGES"
    const val READ_MEDIA_VISUAL_USER_SELECTED = "android.permission.READ_MEDIA_VISUAL_USER_SELECTED"
    const val CAMERA = "android.permission.CAMERA"

    private const val API_33_TIRAMISU = 33
    private const val API_34_UPSIDE_DOWN_CAKE = 34

    fun requiredMediaPermissionsForSdk(sdkInt: Int): List<String> = when {
        sdkInt >= API_34_UPSIDE_DOWN_CAKE -> listOf(
            READ_MEDIA_IMAGES,
            READ_MEDIA_VISUAL_USER_SELECTED
        )
        sdkInt == API_33_TIRAMISU -> listOf(READ_MEDIA_IMAGES)
        else -> listOf(READ_EXTERNAL_STORAGE)
    }

    fun isMediaAccessGranted(
        sdkInt: Int,
        isGranted: (String) -> Boolean
    ): Boolean = when {
        sdkInt >= API_34_UPSIDE_DOWN_CAKE ->
            isGranted(READ_MEDIA_IMAGES) || isGranted(READ_MEDIA_VISUAL_USER_SELECTED)
        sdkInt == API_33_TIRAMISU -> isGranted(READ_MEDIA_IMAGES)
        else -> isGranted(READ_EXTERNAL_STORAGE)
    }
}
