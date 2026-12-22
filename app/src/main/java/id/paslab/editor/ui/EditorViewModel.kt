package id.paslab.editor.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import id.paslab.editor.data.AndroidImagePipeline
import id.paslab.editor.data.PhotoStorageRepository
import id.paslab.editor.data.RawSegmentationMask
import id.paslab.editor.data.SavedPhotoResult
import id.paslab.editor.data.SelfieSegmentationEngine
import id.paslab.editor.engine.BackgroundSelection
import id.paslab.editor.engine.CropTransform
import id.paslab.editor.engine.EditorTool
import id.paslab.editor.engine.FileSizeOptimizer
import id.paslab.editor.engine.MatteSettings
import id.paslab.editor.engine.OutputFormat
import id.paslab.editor.engine.PixelSize
import id.paslab.editor.engine.ResizeCropCalculator
import id.paslab.editor.engine.ResizePreset
import id.paslab.editor.engine.SizeControlState
import id.paslab.editor.engine.ThemePreference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

@Immutable
data class EditorUiState(
    val hasPhoto: Boolean = false,
    val isLoadingPhoto: Boolean = false,
    val photoName: String = "",
    val originalWidth: Int = 0,
    val originalHeight: Int = 0,
    val originalBytes: Long = 0L,
    val activeTool: EditorTool = EditorTool.RESIZE,
    val resizePreset: ResizePreset = ResizePreset.PAS_3X4,
    val customWidthText: String = "354",
    val customHeightText: String = "472",
    val lockAspectRatio: Boolean = true,
    val cropTransform: CropTransform = CropTransform(),
    val showPasFotoGuide: Boolean = true,
    val backgroundSelection: BackgroundSelection = BackgroundSelection.Original,
    val isCustomBackgroundActive: Boolean = false,
    val customBgColorArgb: Int = 0xFFDB1514.toInt(),
    val matteSettings: MatteSettings = MatteSettings(),
    val isSegmenting: Boolean = false,
    val segmentationError: String? = null,
    val sizeControl: SizeControlState = SizeControlState(),
    val targetKbText: String = "200",
    val estimatedBytes: Long? = null,
    val estimatedQuality: Int = 85,
    val estimatedWidth: Int = 0,
    val estimatedHeight: Int = 0,
    val estimatedScaleFactor: Float = 1f,
    val targetMet: Boolean = true,
    val isEstimating: Boolean = false,
    val previewBitmap: Bitmap? = null,
    val originalCroppedBitmap: Bitmap? = null,
    val isComparingOriginal: Boolean = false,
    val isSaving: Boolean = false,
    val lastSaved: SavedPhotoResult? = null,
    val errorMessage: String? = null,
    val errorRequiresSettings: Boolean = false,
    val themePreference: ThemePreference = ThemePreference.DARK
)

class EditorViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(EditorUiState())
    val uiState: StateFlow<EditorUiState> = _uiState.asStateFlow()

    private val segmentationEngine = SelfieSegmentationEngine()

    private var workingBitmap: Bitmap? = null
    private var cachedMask: RawSegmentationMask? = null
    private var previewJob: Job? = null
    private var estimateJob: Job? = null
    private var segmentJob: Job? = null
    var pendingCameraUri: Uri? = null

    fun cycleThemePreference() {
        _uiState.update { state ->
            val next = when (state.themePreference) {
                ThemePreference.DARK -> ThemePreference.LIGHT
                ThemePreference.LIGHT -> ThemePreference.SYSTEM
                ThemePreference.SYSTEM -> ThemePreference.DARK
            }
            state.copy(themePreference = next)
        }
    }

    fun selectTool(tool: EditorTool) {
        _uiState.update { it.copy(activeTool = tool) }
    }

    fun loadPhoto(context: Context, uri: Uri) {
        val appContext = context.applicationContext
        previewJob?.cancel()
        estimateJob?.cancel()
        segmentJob?.cancel()

        _uiState.update {
            it.copy(
                isLoadingPhoto = true,
                errorMessage = null,
                segmentationError = null,
                lastSaved = null
            )
        }

        viewModelScope.launch {
            try {
                val loaded = AndroidImagePipeline.loadFromUri(appContext, uri, maxDimension = 2048)
                PhotoStorageRepository.purgeCameraCaptures(appContext)
                // Let GC reclaim any previous workingBitmap safely so in-flight jobs never hit recycled memory.
                workingBitmap = loaded.workingBitmap
                cachedMask = null

                _uiState.update { state ->
                    state.copy(
                        hasPhoto = true,
                        isLoadingPhoto = false,
                        photoName = loaded.displayName,
                        originalWidth = loaded.originalWidth,
                        originalHeight = loaded.originalHeight,
                        originalBytes = loaded.originalBytes,
                        customWidthText = loaded.originalWidth.coerceAtMost(ResizeCropCalculator.MAX_DIMENSION_PX).toString(),
                        customHeightText = loaded.originalHeight.coerceAtMost(ResizeCropCalculator.MAX_DIMENSION_PX).toString(),
                        cropTransform = CropTransform(),
                        backgroundSelection = BackgroundSelection.Original,
                        isCustomBackgroundActive = false,
                        segmentationError = null,
                        errorMessage = null,
                        errorRequiresSettings = false,
                        isComparingOriginal = false
                    )
                }

                schedulePreviewAndEstimate(immediate = true)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        isLoadingPhoto = false,
                        errorMessage = t.message ?: "Gagal membuka foto dari perangkat.",
                        errorRequiresSettings = t is SecurityException
                    )
                }
            }
        }
    }

    fun closePhoto(context: Context? = null) {
        previewJob?.cancel()
        estimateJob?.cancel()
        segmentJob?.cancel()
        workingBitmap = null
        cachedMask = null
        context?.applicationContext?.let { PhotoStorageRepository.purgeCameraCaptures(it) }
        _uiState.update { state ->
            EditorUiState(themePreference = state.themePreference)
        }
    }

    fun reportError(message: String, requiresSettings: Boolean = false) {
        _uiState.update {
            it.copy(
                errorMessage = message,
                errorRequiresSettings = requiresSettings
            )
        }
    }

    fun markSafExportCompleted(saved: SavedPhotoResult) {
        _uiState.update {
            it.copy(
                lastSaved = saved.copy(requiresDocumentSave = false)
            )
        }
    }

    fun selectResizePreset(preset: ResizePreset) {
        _uiState.update { state ->
            val nextCustomW = if (preset == ResizePreset.CUSTOM) {
                val current = resolveTargetSize(state)
                current.width.toString()
            } else {
                state.customWidthText
            }
            val nextCustomH = if (preset == ResizePreset.CUSTOM) {
                val current = resolveTargetSize(state)
                current.height.toString()
            } else {
                state.customHeightText
            }
            state.copy(
                resizePreset = preset,
                customWidthText = nextCustomW,
                customHeightText = nextCustomH,
                cropTransform = CropTransform()
            )
        }
        schedulePreviewAndEstimate(immediate = true)
    }

    fun updateCustomWidth(text: String) {
        val digitsOnly = text.filter { it.isDigit() }.take(4)
        _uiState.update { state ->
            val parsedW = digitsOnly.toIntOrNull()
            val updatedH = if (state.lockAspectRatio && parsedW != null && parsedW > 0 && state.originalWidth > 0) {
                ResizeCropCalculator.computeLockedHeight(parsedW, state.originalWidth, state.originalHeight).toString()
            } else {
                state.customHeightText
            }
            state.copy(
                resizePreset = ResizePreset.CUSTOM,
                customWidthText = digitsOnly,
                customHeightText = updatedH
            )
        }
        schedulePreviewAndEstimate(immediate = false)
    }

    fun updateCustomHeight(text: String) {
        val digitsOnly = text.filter { it.isDigit() }.take(4)
        _uiState.update { state ->
            val parsedH = digitsOnly.toIntOrNull()
            val updatedW = if (state.lockAspectRatio && parsedH != null && parsedH > 0 && state.originalHeight > 0) {
                ResizeCropCalculator.computeLockedWidth(parsedH, state.originalWidth, state.originalHeight).toString()
            } else {
                state.customWidthText
            }
            state.copy(
                resizePreset = ResizePreset.CUSTOM,
                customWidthText = updatedW,
                customHeightText = digitsOnly
            )
        }
        schedulePreviewAndEstimate(immediate = false)
    }

    fun toggleAspectLock() {
        _uiState.update { it.copy(lockAspectRatio = !it.lockAspectRatio) }
    }

    fun togglePasFotoGuide() {
        _uiState.update { it.copy(showPasFotoGuide = !it.showPasFotoGuide) }
    }

    fun resetCropTransform() {
        _uiState.update { it.copy(cropTransform = CropTransform()) }
        schedulePreviewAndEstimate(immediate = true)
    }

    fun applyGestureTransform(zoomDelta: Float, panXFractionDelta: Float, panYFractionDelta: Float) {
        _uiState.update { state ->
            val current = state.cropTransform
            val nextScale = (current.scale * zoomDelta).coerceIn(1f, ResizeCropCalculator.MAX_ZOOM_SCALE)
            val nextX = (current.offsetXFraction + panXFractionDelta).coerceIn(-0.85f, 0.85f)
            val nextY = (current.offsetYFraction + panYFractionDelta).coerceIn(-0.85f, 0.85f)
            state.copy(
                cropTransform = CropTransform(
                    scale = nextScale,
                    offsetXFraction = nextX,
                    offsetYFraction = nextY
                )
            )
        }
        schedulePreviewAndEstimate(immediate = false)
    }

    fun selectBackgroundPreset(selection: BackgroundSelection) {
        _uiState.update { state ->
            state.copy(
                backgroundSelection = selection,
                isCustomBackgroundActive = false,
                segmentationError = null
            )
        }
        if (selection is BackgroundSelection.Original) {
            schedulePreviewAndEstimate(immediate = true)
        } else {
            ensureSegmentationThenRefresh()
        }
    }

    fun activateCustomBackground() {
        val currentArgb = _uiState.value.customBgColorArgb
        _uiState.update { state ->
            state.copy(
                isCustomBackgroundActive = true,
                backgroundSelection = BackgroundSelection.Solid("kustom", "Kustom", currentArgb),
                segmentationError = null
            )
        }
        ensureSegmentationThenRefresh()
    }

    fun updateCustomBackgroundColor(argb: Int) {
        val opaque = argb or (0xFF shl 24)
        _uiState.update { state ->
            state.copy(
                customBgColorArgb = opaque,
                isCustomBackgroundActive = true,
                backgroundSelection = BackgroundSelection.Solid("kustom", "Kustom", opaque),
                segmentationError = null
            )
        }
        ensureSegmentationThenRefresh()
    }

    fun updateMatteFeather(radius: Int) {
        _uiState.update { state ->
            state.copy(matteSettings = state.matteSettings.copy(featherRadius = radius.coerceIn(0, 6)))
        }
        schedulePreviewAndEstimate(immediate = false)
    }

    fun updateMatteThreshold(threshold: Float) {
        _uiState.update { state ->
            state.copy(matteSettings = state.matteSettings.copy(threshold = threshold.coerceIn(0.25f, 0.75f)))
        }
        schedulePreviewAndEstimate(immediate = false)
    }

    fun updateMatteDefringe(strength: Float) {
        _uiState.update { state ->
            state.copy(matteSettings = state.matteSettings.copy(defringeStrength = strength.coerceIn(0f, 1f)))
        }
        schedulePreviewAndEstimate(immediate = false)
    }

    fun retrySegmentation() {
        cachedMask = null
        _uiState.update { it.copy(segmentationError = null) }
        ensureSegmentationThenRefresh()
    }

    fun setComparingOriginal(comparing: Boolean) {
        _uiState.update { it.copy(isComparingOriginal = comparing) }
    }

    fun selectOutputFormat(format: OutputFormat) {
        _uiState.update { state ->
            state.copy(sizeControl = state.sizeControl.copy(format = format))
        }
        scheduleEstimateOnly(immediate = true)
    }

    fun setUseTargetKb(useTarget: Boolean) {
        _uiState.update { state ->
            state.copy(sizeControl = state.sizeControl.copy(useTargetKb = useTarget))
        }
        scheduleEstimateOnly(immediate = true)
    }

    fun selectQuickTargetKb(kb: Int) {
        _uiState.update { state ->
            state.copy(
                targetKbText = kb.toString(),
                sizeControl = state.sizeControl.copy(useTargetKb = true, targetKb = kb)
            )
        }
        scheduleEstimateOnly(immediate = true)
    }

    fun updateTargetKbText(text: String) {
        val digitsOnly = text.filter { it.isDigit() }.take(5)
        val parsed = digitsOnly.toIntOrNull()?.coerceIn(10, 20_000)
        _uiState.update { state ->
            state.copy(
                targetKbText = digitsOnly,
                sizeControl = if (parsed != null) {
                    state.sizeControl.copy(useTargetKb = true, targetKb = parsed)
                } else {
                    state.sizeControl
                }
            )
        }
        if (parsed != null) {
            scheduleEstimateOnly(immediate = false)
        }
    }

    fun updateManualQuality(quality: Int) {
        _uiState.update { state ->
            state.copy(sizeControl = state.sizeControl.copy(manualQuality = quality.coerceIn(10, 100)))
        }
        scheduleEstimateOnly(immediate = false)
    }

    fun setAllowDownscale(allow: Boolean) {
        _uiState.update { state ->
            state.copy(sizeControl = state.sizeControl.copy(allowDownscale = allow))
        }
        scheduleEstimateOnly(immediate = true)
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null, errorRequiresSettings = false) }
    }

    fun clearLastSaved() {
        _uiState.update { it.copy(lastSaved = null) }
    }

    fun exportPhoto(context: Context) {
        val source = workingBitmap ?: return
        val appContext = context.applicationContext
        val snapshot = _uiState.value
        if (snapshot.isSaving) return

        _uiState.update { it.copy(isSaving = true, errorMessage = null) }

        viewModelScope.launch {
            try {
                val targetSize = resolveTargetSize(snapshot)
                val mask = if (snapshot.backgroundSelection !is BackgroundSelection.Original) {
                    cachedMask ?: segmentationEngine.segment(source).also { cachedMask = it }
                } else {
                    null
                }

                val result = withContext(Dispatchers.Default) {
                    val mattedSource = if (mask != null) {
                        AndroidImagePipeline.applyBackgroundMatte(
                            source = source,
                            rawMask = mask,
                            background = snapshot.backgroundSelection,
                            matte = snapshot.matteSettings
                        )
                    } else {
                        source
                    }

                    val cropped = AndroidImagePipeline.cropAndResize(
                        source = mattedSource,
                        targetWidth = targetSize.width,
                        targetHeight = targetSize.height,
                        transform = snapshot.cropTransform
                    )

                    val opt = FileSizeOptimizer.optimize(snapshot.sizeControl) { scale, fmt, q ->
                        AndroidImagePipeline.encodeBitmap(cropped, scale, fmt, q)
                    }

                    if (cropped !== mattedSource && !cropped.isRecycled) cropped.recycle()
                    if (mattedSource !== source && !mattedSource.isRecycled) mattedSource.recycle()
                    opt
                }

                val saved = PhotoStorageRepository.saveExactBytes(
                    context = appContext,
                    bytes = result.frame.bytes,
                    format = result.frame.format,
                    presetId = snapshot.resizePreset.id,
                    bgId = snapshot.backgroundSelection.id
                )

                _uiState.update { state ->
                    state.copy(
                        isSaving = false,
                        lastSaved = saved,
                        estimatedBytes = result.frame.bytes.size.toLong(),
                        estimatedQuality = result.frame.qualityUsed,
                        estimatedWidth = result.frame.width,
                        estimatedHeight = result.frame.height,
                        estimatedScaleFactor = result.frame.scaleFactor,
                        targetMet = result.targetMet
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = t.message ?: "Gagal menyimpan foto ke galeri."
                    )
                }
            }
        }
    }

    private fun ensureSegmentationThenRefresh() {
        val source = workingBitmap ?: return
        if (cachedMask != null) {
            schedulePreviewAndEstimate(immediate = true)
            return
        }
        if (segmentJob?.isActive == true) return

        _uiState.update { it.copy(isSegmenting = true, segmentationError = null) }
        segmentJob = viewModelScope.launch {
            try {
                val mask = segmentationEngine.segment(source)
                cachedMask = mask
                _uiState.update { it.copy(isSegmenting = false, segmentationError = null) }
                schedulePreviewAndEstimate(immediate = true)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        isSegmenting = false,
                        segmentationError = "Subjek belum dapat dipisahkan secara otomatis. Coba foto dengan pencahayaan lebih jelas atau ketuk Coba Lagi."
                    )
                }
            }
        }
    }

    private fun schedulePreviewAndEstimate(immediate: Boolean) {
        val source = workingBitmap ?: return
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            try {
                if (!immediate) delay(100L)
                val state = _uiState.value
                val targetSize = resolveTargetSize(state)
                val previewSize = scaleDownForPreview(targetSize, maxEdge = 1080)
                val mask = cachedMask

                val (previewBmp, originalCropBmp) = withContext(Dispatchers.Default) {
                    val origCrop = AndroidImagePipeline.cropAndResize(
                        source = source,
                        targetWidth = previewSize.width,
                        targetHeight = previewSize.height,
                        transform = state.cropTransform
                    )
                    val finalPreview = if (state.backgroundSelection !is BackgroundSelection.Original && mask != null) {
                        val matted = AndroidImagePipeline.applyBackgroundMatte(
                            source = source,
                            rawMask = mask,
                            background = state.backgroundSelection,
                            matte = state.matteSettings
                        )
                        val cropped = AndroidImagePipeline.cropAndResize(
                            source = matted,
                            targetWidth = previewSize.width,
                            targetHeight = previewSize.height,
                            transform = state.cropTransform
                        )
                        if (matted !== source && !matted.isRecycled) matted.recycle()
                        cropped
                    } else {
                        origCrop
                    }
                    finalPreview to origCrop
                }

                _uiState.update {
                    it.copy(
                        previewBitmap = previewBmp,
                        originalCroppedBitmap = originalCropBmp
                    )
                }
                scheduleEstimateOnly(immediate = immediate)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        isEstimating = false,
                        errorMessage = t.message ?: "Gagal memperbarui pratinjau foto."
                    )
                }
            }
        }
    }

    private fun scheduleEstimateOnly(immediate: Boolean) {
        val source = workingBitmap ?: return
        estimateJob?.cancel()
        _uiState.update { it.copy(isEstimating = true) }
        estimateJob = viewModelScope.launch {
            try {
                if (!immediate) delay(220L)
                val state = _uiState.value
                val targetSize = resolveTargetSize(state)
                val mask = cachedMask

                val opt = withContext(Dispatchers.Default) {
                    val mattedSource = if (state.backgroundSelection !is BackgroundSelection.Original && mask != null) {
                        AndroidImagePipeline.applyBackgroundMatte(
                            source = source,
                            rawMask = mask,
                            background = state.backgroundSelection,
                            matte = state.matteSettings
                        )
                    } else {
                        source
                    }
                    val cropped = AndroidImagePipeline.cropAndResize(
                        source = mattedSource,
                        targetWidth = targetSize.width,
                        targetHeight = targetSize.height,
                        transform = state.cropTransform
                    )
                    val result = FileSizeOptimizer.optimize(state.sizeControl) { scale, fmt, q ->
                        AndroidImagePipeline.encodeBitmap(cropped, scale, fmt, q)
                    }
                    if (cropped !== mattedSource && !cropped.isRecycled) cropped.recycle()
                    if (mattedSource !== source && !mattedSource.isRecycled) mattedSource.recycle()
                    result
                }

                _uiState.update {
                    it.copy(
                        isEstimating = false,
                        estimatedBytes = opt.frame.bytes.size.toLong(),
                        estimatedQuality = opt.frame.qualityUsed,
                        estimatedWidth = opt.frame.width,
                        estimatedHeight = opt.frame.height,
                        estimatedScaleFactor = opt.frame.scaleFactor,
                        targetMet = opt.targetMet
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        isEstimating = false,
                        errorMessage = t.message ?: "Gagal menghitung perkiraan ukuran file."
                    )
                }
            }
        }
    }

    fun resolveTargetSize(state: EditorUiState = _uiState.value): PixelSize {
        return ResizeCropCalculator.resolveOutputSize(
            srcWidth = state.originalWidth.coerceAtLeast(1),
            srcHeight = state.originalHeight.coerceAtLeast(1),
            preset = state.resizePreset,
            customWidth = state.customWidthText.toIntOrNull(),
            customHeight = state.customHeightText.toIntOrNull(),
            lockAspectRatio = state.lockAspectRatio
        )
    }

    private fun scaleDownForPreview(size: PixelSize, maxEdge: Int): PixelSize {
        val longest = max(size.width, size.height)
        if (longest <= maxEdge) return size
        val ratio = maxEdge.toFloat() / longest.toFloat()
        return PixelSize(
            width = max(32, (size.width * ratio).roundToInt()),
            height = max(32, (size.height * ratio).roundToInt())
        )
    }

    override fun onCleared() {
        previewJob?.cancel()
        estimateJob?.cancel()
        segmentJob?.cancel()
        segmentationEngine.close()
        workingBitmap = null
        pendingCameraUri = null
        super.onCleared()
    }
}
