package id.paslab.editor

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.paslab.editor.data.PhotoStorageRepository
import id.paslab.editor.data.SavedPhotoResult
import id.paslab.editor.engine.ThemePreference
import id.paslab.editor.security.PermissionPolicy
import id.paslab.editor.ui.EditorViewModel
import id.paslab.editor.ui.PasLabScreen
import id.paslab.editor.ui.theme.PasLabTheme
import kotlinx.coroutines.launch

/**
 * Custom IMAGE_CAPTURE contract that attaches ClipData and explicitly grants temporary
 * read/write URI permission to resolved camera activities so strict OEM camera apps
 * (MIUI/HyperOS/ColorOS/OneUI) can write to our private FileProvider URI.
 */
private class TakePictureWithUriGrantContract : ActivityResultContract<Uri, Boolean>() {
    override fun createIntent(context: Context, input: Uri): Intent {
        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, input)
            clipData = ClipData.newRawUri("capture", input)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        val matches = context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
        for (info in matches) {
            val packageName = info.activityInfo?.packageName ?: continue
            context.grantUriPermission(
                packageName,
                input,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        return intent
    }

    override fun parseResult(resultCode: Int, intent: Intent?): Boolean {
        return resultCode == android.app.Activity.RESULT_OK
    }
}

class MainActivity : ComponentActivity() {

    private val viewModel: EditorViewModel by viewModels()

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Anti-tapjacking: reject obscured touch events injected by malicious overlay apps.
        window.decorView.filterTouchesWhenObscured = true

        // Clean up any stale temporary camera captures, inbox files, or cached share files.
        PhotoStorageRepository.cleanupTemporaryFiles(applicationContext)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val windowSizeClass = calculateWindowSizeClass(this)
            val systemDark = isSystemInDarkTheme()
            val coroutineScope = rememberCoroutineScope()
            val useDarkTheme = when (uiState.themePreference) {
                ThemePreference.DARK -> true
                ThemePreference.LIGHT -> false
                ThemePreference.SYSTEM -> systemDark
            }

            DisposableEffect(useDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (useDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (useDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
                onDispose {}
            }

            var pendingCameraUriString by rememberSaveable { mutableStateOf<String?>(null) }
            var hasPromptedMediaThisSession by rememberSaveable { mutableStateOf(false) }
            var pendingSafExport by remember { mutableStateOf<SavedPhotoResult?>(null) }

            val openDocumentLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri: Uri? ->
                if (uri != null) {
                    viewModel.loadPhoto(this@MainActivity, uri)
                }
            }

            val galleryLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.PickVisualMedia()
            ) { uri: Uri? ->
                if (uri != null) {
                    viewModel.loadPhoto(this@MainActivity, uri)
                }
            }

            fun launchGalleryPicker() {
                try {
                    galleryLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                } catch (_: ActivityNotFoundException) {
                    try {
                        openDocumentLauncher.launch(arrayOf("image/*"))
                    } catch (_: ActivityNotFoundException) {
                        viewModel.reportError("Tidak ada aplikasi pemilih gambar di perangkat ini.")
                    }
                } catch (_: SecurityException) {
                    try {
                        openDocumentLauncher.launch(arrayOf("image/*"))
                    } catch (_: Throwable) {
                        viewModel.reportError(
                            message = "Izin akses gambar belum diberikan. Aktifkan di Pengaturan aplikasi.",
                            requiresSettings = true
                        )
                    }
                }
            }

            val cameraLauncher = rememberLauncherForActivityResult(
                contract = TakePictureWithUriGrantContract()
            ) { success: Boolean ->
                val savedUri = pendingCameraUriString?.let { Uri.parse(it) }
                    ?: viewModel.pendingCameraUri
                    ?: PhotoStorageRepository.findLatestNonEmptyCameraCaptureUri(applicationContext)
                pendingCameraUriString = null
                viewModel.pendingCameraUri = null
                if (success && savedUri != null) {
                    viewModel.loadPhoto(this@MainActivity, savedUri)
                } else {
                    PhotoStorageRepository.purgeCameraCaptures(applicationContext)
                }
            }

            fun launchCameraCapture() {
                try {
                    val captureUri = PhotoStorageRepository.createCameraCaptureUri(this@MainActivity)
                    pendingCameraUriString = captureUri.toString()
                    viewModel.pendingCameraUri = captureUri
                    cameraLauncher.launch(captureUri)
                } catch (_: ActivityNotFoundException) {
                    pendingCameraUriString = null
                    viewModel.pendingCameraUri = null
                    PhotoStorageRepository.purgeCameraCaptures(applicationContext)
                    viewModel.reportError("Tidak ada aplikasi kamera yang tersedia di perangkat ini.")
                } catch (_: SecurityException) {
                    pendingCameraUriString = null
                    viewModel.pendingCameraUri = null
                    PhotoStorageRepository.purgeCameraCaptures(applicationContext)
                    viewModel.reportError(
                        message = "Izin kamera diperlukan untuk mengambil foto.",
                        requiresSettings = true
                    )
                }
            }

            val mediaPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) { results ->
                val granted = PermissionPolicy.isMediaAccessGranted(Build.VERSION.SDK_INT) { perm ->
                    results[perm] == true ||
                        ContextCompat.checkSelfPermission(this@MainActivity, perm) == PackageManager.PERMISSION_GRANTED
                }
                if (granted) {
                    launchGalleryPicker()
                } else {
                    viewModel.reportError(
                        message = "Izin foto belum aktif. Aktifkan di Pengaturan atau ketuk Galeri lagi untuk pemilih sistem.",
                        requiresSettings = true
                    )
                }
            }

            val cameraPermissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { granted: Boolean ->
                if (granted) {
                    launchCameraCapture()
                } else {
                    viewModel.reportError(
                        message = "Izin kamera diperlukan untuk mengambil foto.",
                        requiresSettings = true
                    )
                }
            }

            fun requestGalleryWithPermission() {
                val granted = PermissionPolicy.isMediaAccessGranted(Build.VERSION.SDK_INT) { perm ->
                    ContextCompat.checkSelfPermission(this@MainActivity, perm) == PackageManager.PERMISSION_GRANTED
                }
                if (granted || (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && hasPromptedMediaThisSession)) {
                    launchGalleryPicker()
                } else {
                    hasPromptedMediaThisSession = true
                    val required = PermissionPolicy.requiredMediaPermissionsForSdk(Build.VERSION.SDK_INT)
                    mediaPermissionLauncher.launch(required.toTypedArray())
                }
            }

            fun requestCameraWithPermission() {
                val granted = ContextCompat.checkSelfPermission(
                    this@MainActivity,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) {
                    launchCameraCapture()
                } else {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            }

            // Zero-permission SAF document saver for Android 8-9 (API 26-28).
            val legacyDocumentSaver = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument("*/*")
            ) { destUri: Uri? ->
                val staged = pendingSafExport
                pendingSafExport = null
                if (destUri != null && staged != null) {
                    coroutineScope.launch {
                        try {
                            PhotoStorageRepository.copyStagedExportToUri(
                                context = applicationContext,
                                stagedShareUri = staged.shareUri,
                                targetUri = destUri
                            )
                            viewModel.markSafExportCompleted(staged)
                        } catch (t: Throwable) {
                            viewModel.clearLastSaved()
                            viewModel.reportError(t.message ?: "Gagal menyimpan berkas.")
                        }
                    }
                } else {
                    viewModel.clearLastSaved()
                }
            }

            LaunchedEffect(uiState.lastSaved) {
                val saved = uiState.lastSaved ?: return@LaunchedEffect
                if (saved.requiresDocumentSave) {
                    pendingSafExport = saved
                    legacyDocumentSaver.launch(saved.fileName)
                }
            }

            val targetSize = remember(
                uiState.originalWidth,
                uiState.originalHeight,
                uiState.resizePreset,
                uiState.customWidthText,
                uiState.customHeightText,
                uiState.lockAspectRatio
            ) {
                viewModel.resolveTargetSize(uiState)
            }

            PasLabTheme(darkTheme = useDarkTheme) {
                PasLabScreen(
                    uiState = uiState,
                    widthSizeClass = windowSizeClass.widthSizeClass,
                    targetSize = targetSize,
                    onPickGallery = ::requestGalleryWithPermission,
                    onTakePhoto = ::requestCameraWithPermission,
                    onOpenAppSettings = ::openAppSettings,
                    onSavePhoto = { viewModel.exportPhoto(this@MainActivity) },
                    onShareSaved = { saved -> sharePhoto(saved) },
                    onClosePhoto = { viewModel.closePhoto(applicationContext) },
                    onCycleTheme = viewModel::cycleThemePreference,
                    onSelectTool = viewModel::selectTool,
                    onSelectResizePreset = viewModel::selectResizePreset,
                    onCustomWidthChange = viewModel::updateCustomWidth,
                    onCustomHeightChange = viewModel::updateCustomHeight,
                    onToggleAspectLock = viewModel::toggleAspectLock,
                    onResetCrop = viewModel::resetCropTransform,
                    onToggleGuide = viewModel::togglePasFotoGuide,
                    onCompareChanged = viewModel::setComparingOriginal,
                    onTransformGesture = viewModel::applyGestureTransform,
                    onSelectBackgroundPreset = viewModel::selectBackgroundPreset,
                    onActivateCustomBackground = viewModel::activateCustomBackground,
                    onCustomColorChange = viewModel::updateCustomBackgroundColor,
                    onFeatherChange = viewModel::updateMatteFeather,
                    onThresholdChange = viewModel::updateMatteThreshold,
                    onDefringeChange = viewModel::updateMatteDefringe,
                    onRetrySegmentation = viewModel::retrySegmentation,
                    onSelectOutputFormat = viewModel::selectOutputFormat,
                    onSetUseTargetKb = viewModel::setUseTargetKb,
                    onSelectQuickKb = viewModel::selectQuickTargetKb,
                    onTargetKbTextChange = viewModel::updateTargetKbText,
                    onManualQualityChange = viewModel::updateManualQuality,
                    onAllowDownscaleChange = viewModel::setAllowDownscale,
                    onClearError = viewModel::clearError,
                    onClearLastSaved = viewModel::clearLastSaved
                )
            }
        }
    }

    private fun openAppSettings() {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null)
        )
        try {
            startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            viewModel.reportError("Tidak dapat membuka pengaturan aplikasi.")
        }
    }

    private fun sharePhoto(saved: SavedPhotoResult) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = saved.mimeType
            putExtra(Intent.EXTRA_STREAM, saved.shareUri)
            // Attach ClipData so Android enforces read-only temporary URI permission grant cleanly.
            clipData = ClipData.newRawUri("PasLab", saved.shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(Intent.createChooser(shareIntent, "Bagikan hasil PasLab"))
        } catch (_: ActivityNotFoundException) {
            viewModel.reportError("Tidak ada aplikasi untuk membagikan gambar.")
        }
    }
}
