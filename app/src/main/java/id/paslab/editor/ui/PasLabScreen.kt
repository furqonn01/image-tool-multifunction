package id.paslab.editor.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.SettingsBrightness
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import id.paslab.editor.data.SavedPhotoResult
import id.paslab.editor.engine.BackgroundSelection
import id.paslab.editor.engine.EditorTool
import id.paslab.editor.engine.OutputFormat
import id.paslab.editor.engine.PixelSize
import id.paslab.editor.engine.ResizeCropCalculator
import id.paslab.editor.engine.ResizePreset
import id.paslab.editor.engine.ThemePreference
import id.paslab.editor.ui.components.BackgroundToolPanel
import id.paslab.editor.ui.components.EmptyStudioView
import id.paslab.editor.ui.components.FileSizeToolPanel
import id.paslab.editor.ui.components.PhotoCanvasStage
import id.paslab.editor.ui.components.ResizeToolPanel
import id.paslab.editor.ui.theme.PasLabMonoCompactStyle

private fun EditorTool.icon(): ImageVector = when (this) {
    EditorTool.RESIZE -> Icons.Outlined.AspectRatio
    EditorTool.BACKGROUND -> Icons.Outlined.Palette
    EditorTool.FILE_SIZE -> Icons.Outlined.Storage
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PasLabScreen(
    uiState: EditorUiState,
    widthSizeClass: WindowWidthSizeClass,
    targetSize: PixelSize,
    onPickGallery: () -> Unit,
    onTakePhoto: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onSavePhoto: () -> Unit,
    onShareSaved: (SavedPhotoResult) -> Unit,
    onClosePhoto: () -> Unit,
    onCycleTheme: () -> Unit,
    onSelectTool: (EditorTool) -> Unit,
    onSelectResizePreset: (ResizePreset) -> Unit,
    onCustomWidthChange: (String) -> Unit,
    onCustomHeightChange: (String) -> Unit,
    onToggleAspectLock: () -> Unit,
    onResetCrop: () -> Unit,
    onToggleGuide: () -> Unit,
    onCompareChanged: (Boolean) -> Unit,
    onTransformGesture: (Float, Float, Float) -> Unit,
    onSelectBackgroundPreset: (BackgroundSelection) -> Unit,
    onActivateCustomBackground: () -> Unit,
    onCustomColorChange: (Int) -> Unit,
    onFeatherChange: (Int) -> Unit,
    onThresholdChange: (Float) -> Unit,
    onDefringeChange: (Float) -> Unit,
    onRetrySegmentation: () -> Unit,
    onSelectOutputFormat: (OutputFormat) -> Unit,
    onSetUseTargetKb: (Boolean) -> Unit,
    onSelectQuickKb: (Int) -> Unit,
    onTargetKbTextChange: (String) -> Unit,
    onManualQualityChange: (Int) -> Unit,
    onAllowDownscaleChange: (Boolean) -> Unit,
    onClearError: () -> Unit,
    onClearLastSaved: () -> Unit,
    modifier: Modifier = Modifier
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val isExpanded = widthSizeClass != WindowWidthSizeClass.Compact

    // Honor predictive Back: close active photo to empty studio; exit app when empty.
    BackHandler(enabled = uiState.hasPhoto) {
        onClosePhoto()
    }

    LaunchedEffect(uiState.errorMessage, uiState.errorRequiresSettings) {
        val message = uiState.errorMessage ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = message,
            actionLabel = if (uiState.errorRequiresSettings) "Pengaturan" else null,
            duration = SnackbarDuration.Long
        )
        if (result == SnackbarResult.ActionPerformed && uiState.errorRequiresSettings) {
            onOpenAppSettings()
        }
        onClearError()
    }

    LaunchedEffect(uiState.lastSaved) {
        val saved = uiState.lastSaved ?: return@LaunchedEffect
        if (saved.requiresDocumentSave) return@LaunchedEffect
        val sizeText = ResizeCropCalculator.formatByteSize(saved.sizeBytes)
        val result = snackbarHostState.showSnackbar(
            message = "Tersimpan di Pictures/PasLab ($sizeText)",
            actionLabel = "Bagikan",
            duration = SnackbarDuration.Long
        )
        if (result == SnackbarResult.ActionPerformed) {
            onShareSaved(saved)
        }
        onClearLastSaved()
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                navigationIcon = {
                    if (uiState.hasPhoto) {
                        IconButton(
                            onClick = onClosePhoto,
                            modifier = Modifier.semantics { contentDescription = "Tutup foto" }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = null
                            )
                        }
                    }
                },
                title = {
                    Column {
                        Text(
                            text = if (uiState.hasPhoto) "PasLab" else "PasLab",
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (uiState.hasPhoto) {
                            val telemetry = buildString {
                                append("${targetSize.width}×${targetSize.height}")
                                uiState.estimatedBytes?.let { bytes ->
                                    append(" · ")
                                    append(ResizeCropCalculator.formatByteSize(bytes))
                                }
                            }
                            Text(
                                text = telemetry,
                                style = PasLabMonoCompactStyle,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    if (uiState.hasPhoto) {
                        IconButton(
                            onClick = onPickGallery,
                            modifier = Modifier.semantics { contentDescription = "Ganti foto" }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoLibrary,
                                contentDescription = null
                            )
                        }
                    }

                    IconButton(
                        onClick = onCycleTheme,
                        modifier = Modifier.semantics {
                            contentDescription = "Tema saat ini: ${uiState.themePreference.label}. Ketuk untuk mengganti."
                        }
                    ) {
                        Icon(
                            imageVector = when (uiState.themePreference) {
                                ThemePreference.DARK -> Icons.Outlined.DarkMode
                                ThemePreference.LIGHT -> Icons.Outlined.LightMode
                                ThemePreference.SYSTEM -> Icons.Outlined.SettingsBrightness
                            },
                            contentDescription = null
                        )
                    }

                    if (uiState.hasPhoto) {
                        Spacer(modifier = Modifier.width(4.dp))
                        Button(
                            onClick = onSavePhoto,
                            enabled = !uiState.isSaving && !uiState.isSegmenting,
                            shape = MaterialTheme.shapes.small,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .heightIn(min = 40.dp)
                        ) {
                            if (uiState.isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Save,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Simpan", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (uiState.hasPhoto && !isExpanded) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        EditorTool.entries.forEach { tool ->
                            NavigationBarItem(
                                selected = uiState.activeTool == tool,
                                onClick = { onSelectTool(tool) },
                                icon = {
                                    Icon(
                                        imageVector = tool.icon(),
                                        contentDescription = null
                                    )
                                },
                                label = {
                                    Text(
                                        text = tool.label,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        val contentModifier = Modifier
            .fillMaxSize()
            .padding(innerPadding)
            .consumeWindowInsets(innerPadding)

        when {
            uiState.isLoadingPhoto -> {
                Box(
                    modifier = contentModifier,
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LinearProgressIndicator(
                            modifier = Modifier.width(180.dp),
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = "Memuat foto…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            !uiState.hasPhoto -> {
                EmptyStudioView(
                    onPickGallery = onPickGallery,
                    onTakePhoto = onTakePhoto,
                    modifier = contentModifier
                )
            }

            isExpanded -> {
                // Medium/Expanded (tablet / landscape): side-by-side canvas + inspector + trailing NavigationRail
                Row(modifier = contentModifier.imePadding()) {
                    PhotoCanvasStage(
                        previewBitmap = uiState.previewBitmap,
                        originalCroppedBitmap = uiState.originalCroppedBitmap,
                        targetSize = targetSize,
                        showTransparentChecker = uiState.backgroundSelection is BackgroundSelection.Transparent,
                        showPasFotoGuide = uiState.showPasFotoGuide,
                        isSegmenting = uiState.isSegmenting,
                        isComparingOriginal = uiState.isComparingOriginal,
                        onToggleGuide = onToggleGuide,
                        onCompareChanged = onCompareChanged,
                        onTransformGesture = onTransformGesture,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )

                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .width(340.dp)
                            .fillMaxHeight()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                        ) {
                            ActiveToolPanelContent(
                                uiState = uiState,
                                targetSize = targetSize,
                                onSelectResizePreset = onSelectResizePreset,
                                onCustomWidthChange = onCustomWidthChange,
                                onCustomHeightChange = onCustomHeightChange,
                                onToggleAspectLock = onToggleAspectLock,
                                onResetCrop = onResetCrop,
                                onSelectBackgroundPreset = onSelectBackgroundPreset,
                                onActivateCustomBackground = onActivateCustomBackground,
                                onCustomColorChange = onCustomColorChange,
                                onFeatherChange = onFeatherChange,
                                onThresholdChange = onThresholdChange,
                                onDefringeChange = onDefringeChange,
                                onRetrySegmentation = onRetrySegmentation,
                                onSelectOutputFormat = onSelectOutputFormat,
                                onSetUseTargetKb = onSetUseTargetKb,
                                onSelectQuickKb = onSelectQuickKb,
                                onTargetKbTextChange = onTargetKbTextChange,
                                onManualQualityChange = onManualQualityChange,
                                onAllowDownscaleChange = onAllowDownscaleChange
                            )
                        }
                    }

                    VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        EditorTool.entries.forEach { tool ->
                            NavigationRailItem(
                                selected = uiState.activeTool == tool,
                                onClick = { onSelectTool(tool) },
                                icon = {
                                    Icon(
                                        imageVector = tool.icon(),
                                        contentDescription = null
                                    )
                                },
                                label = {
                                    Text(
                                        text = tool.label,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            )
                        }
                    }
                }
            }

            else -> {
                // Compact (phone portrait): canvas on top, scrollable docked inspector panel above NavigationBar
                Column(modifier = contentModifier.imePadding()) {
                    PhotoCanvasStage(
                        previewBitmap = uiState.previewBitmap,
                        originalCroppedBitmap = uiState.originalCroppedBitmap,
                        targetSize = targetSize,
                        showTransparentChecker = uiState.backgroundSelection is BackgroundSelection.Transparent,
                        showPasFotoGuide = uiState.showPasFotoGuide,
                        isSegmenting = uiState.isSegmenting,
                        isComparingOriginal = uiState.isComparingOriginal,
                        onToggleGuide = onToggleGuide,
                        onCompareChanged = onCompareChanged,
                        onTransformGesture = onTransformGesture,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(0.dp, MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 310.dp)
                                    .verticalScroll(rememberScrollState())
                            ) {
                                ActiveToolPanelContent(
                                    uiState = uiState,
                                    targetSize = targetSize,
                                    onSelectResizePreset = onSelectResizePreset,
                                    onCustomWidthChange = onCustomWidthChange,
                                    onCustomHeightChange = onCustomHeightChange,
                                    onToggleAspectLock = onToggleAspectLock,
                                    onResetCrop = onResetCrop,
                                    onSelectBackgroundPreset = onSelectBackgroundPreset,
                                    onActivateCustomBackground = onActivateCustomBackground,
                                    onCustomColorChange = onCustomColorChange,
                                    onFeatherChange = onFeatherChange,
                                    onThresholdChange = onThresholdChange,
                                    onDefringeChange = onDefringeChange,
                                    onRetrySegmentation = onRetrySegmentation,
                                    onSelectOutputFormat = onSelectOutputFormat,
                                    onSetUseTargetKb = onSetUseTargetKb,
                                    onSelectQuickKb = onSelectQuickKb,
                                    onTargetKbTextChange = onTargetKbTextChange,
                                    onManualQualityChange = onManualQualityChange,
                                    onAllowDownscaleChange = onAllowDownscaleChange
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveToolPanelContent(
    uiState: EditorUiState,
    targetSize: PixelSize,
    onSelectResizePreset: (ResizePreset) -> Unit,
    onCustomWidthChange: (String) -> Unit,
    onCustomHeightChange: (String) -> Unit,
    onToggleAspectLock: () -> Unit,
    onResetCrop: () -> Unit,
    onSelectBackgroundPreset: (BackgroundSelection) -> Unit,
    onActivateCustomBackground: () -> Unit,
    onCustomColorChange: (Int) -> Unit,
    onFeatherChange: (Int) -> Unit,
    onThresholdChange: (Float) -> Unit,
    onDefringeChange: (Float) -> Unit,
    onRetrySegmentation: () -> Unit,
    onSelectOutputFormat: (OutputFormat) -> Unit,
    onSetUseTargetKb: (Boolean) -> Unit,
    onSelectQuickKb: (Int) -> Unit,
    onTargetKbTextChange: (String) -> Unit,
    onManualQualityChange: (Int) -> Unit,
    onAllowDownscaleChange: (Boolean) -> Unit
) {
    val isTransformed = uiState.cropTransform.scale > 1.01f ||
        kotlin.math.abs(uiState.cropTransform.offsetXFraction) > 0.01f ||
        kotlin.math.abs(uiState.cropTransform.offsetYFraction) > 0.01f

    Crossfade(
        targetState = uiState.activeTool,
        animationSpec = tween(durationMillis = 180),
        label = "toolPanelTransition"
    ) { tool ->
        when (tool) {
            EditorTool.RESIZE -> {
                ResizeToolPanel(
                    selectedPreset = uiState.resizePreset,
                    customWidthText = uiState.customWidthText,
                    customHeightText = uiState.customHeightText,
                    lockAspectRatio = uiState.lockAspectRatio,
                    targetSize = targetSize,
                    isTransformed = isTransformed,
                    onSelectPreset = onSelectResizePreset,
                    onCustomWidthChange = onCustomWidthChange,
                    onCustomHeightChange = onCustomHeightChange,
                    onToggleAspectLock = onToggleAspectLock,
                    onResetCrop = onResetCrop
                )
            }

            EditorTool.BACKGROUND -> {
                BackgroundToolPanel(
                    selectedBackground = uiState.backgroundSelection,
                    isCustomBackgroundActive = uiState.isCustomBackgroundActive,
                    customBgColorArgb = uiState.customBgColorArgb,
                    matteSettings = uiState.matteSettings,
                    outputFormat = uiState.sizeControl.format,
                    segmentationError = uiState.segmentationError,
                    onSelectPreset = onSelectBackgroundPreset,
                    onActivateCustom = onActivateCustomBackground,
                    onCustomColorChange = onCustomColorChange,
                    onFeatherChange = onFeatherChange,
                    onThresholdChange = onThresholdChange,
                    onDefringeChange = onDefringeChange,
                    onRetrySegmentation = onRetrySegmentation,
                    onSwitchToPng = { onSelectOutputFormat(OutputFormat.PNG) }
                )
            }

            EditorTool.FILE_SIZE -> {
                FileSizeToolPanel(
                    sizeControl = uiState.sizeControl,
                    targetKbText = uiState.targetKbText,
                    originalBytes = uiState.originalBytes,
                    estimatedBytes = uiState.estimatedBytes,
                    estimatedQuality = uiState.estimatedQuality,
                    estimatedWidth = uiState.estimatedWidth,
                    estimatedHeight = uiState.estimatedHeight,
                    estimatedScaleFactor = uiState.estimatedScaleFactor,
                    targetMet = uiState.targetMet,
                    isEstimating = uiState.isEstimating,
                    onSelectFormat = onSelectOutputFormat,
                    onSetUseTargetKb = onSetUseTargetKb,
                    onSelectQuickKb = onSelectQuickKb,
                    onTargetKbTextChange = onTargetKbTextChange,
                    onManualQualityChange = onManualQualityChange,
                    onAllowDownscaleChange = onAllowDownscaleChange
                )
            }
        }
    }
}
