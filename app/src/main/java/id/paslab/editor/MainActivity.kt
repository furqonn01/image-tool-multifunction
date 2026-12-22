package id.paslab.editor

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import id.paslab.editor.data.PhotoStorageRepository
import id.paslab.editor.data.SavedPhotoResult
import id.paslab.editor.engine.ThemePreference
import id.paslab.editor.ui.EditorViewModel
import id.paslab.editor.ui.PasLabScreen
import id.paslab.editor.ui.theme.PasLabTheme

class MainActivity : ComponentActivity() {

    private val viewModel: EditorViewModel by viewModels()

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val windowSizeClass = calculateWindowSizeClass(this)
            val systemDark = isSystemInDarkTheme()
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

            var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

            val galleryLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.PickVisualMedia()
            ) { uri: Uri? ->
                if (uri != null) {
                    viewModel.loadPhoto(this@MainActivity, uri)
                }
            }

            val cameraLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.TakePicture()
            ) { success: Boolean ->
                val uri = pendingCameraUri
                pendingCameraUri = null
                if (success && uri != null) {
                    viewModel.loadPhoto(this@MainActivity, uri)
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
                    onPickGallery = {
                        galleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onTakePhoto = {
                        val captureUri = PhotoStorageRepository.createCameraCaptureUri(this@MainActivity)
                        pendingCameraUri = captureUri
                        cameraLauncher.launch(captureUri)
                    },
                    onSavePhoto = { viewModel.exportPhoto(this@MainActivity) },
                    onShareSaved = { saved -> sharePhoto(saved) },
                    onClosePhoto = viewModel::closePhoto,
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

    private fun sharePhoto(saved: SavedPhotoResult) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = saved.mimeType
            putExtra(Intent.EXTRA_STREAM, saved.shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(shareIntent, "Bagikan hasil PasLab"))
    }
}
