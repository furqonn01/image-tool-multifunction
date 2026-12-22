package id.paslab.editor.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.exifinterface.media.ExifInterface
import id.paslab.editor.engine.AlphaMatteCompositor
import id.paslab.editor.engine.BackgroundSelection
import id.paslab.editor.engine.CropTransform
import id.paslab.editor.engine.EncodedFrame
import id.paslab.editor.engine.MatteSettings
import id.paslab.editor.engine.OutputFormat
import id.paslab.editor.engine.ResizeCropCalculator
import id.paslab.editor.security.SecurityGuardrails
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

data class LoadedPhoto(
    val workingBitmap: Bitmap,
    val originalWidth: Int,
    val originalHeight: Int,
    val originalBytes: Long,
    val displayName: String
)

object AndroidImagePipeline {

    suspend fun loadFromUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = 2048
    ): LoadedPhoto = withContext(Dispatchers.IO) {
        if (!SecurityGuardrails.isAllowedInputScheme(uri.scheme)) {
            throw SecurityException("Sumber gambar tidak didukung demi keamanan.")
        }

        val resolver = context.contentResolver
        var displayName = "foto"
        var originalBytes = 0L

        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        displayName = cursor.getString(nameIdx)
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        originalBytes = cursor.getLong(sizeIdx)
                    }
                }
            }

        if (originalBytes <= 0L) {
            resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                if (afd.length > 0L) originalBytes = afd.length
            }
        }

        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        } ?: error("Tidak dapat membaca berkas foto yang dipilih.")

        val rawW = boundsOptions.outWidth
        val rawH = boundsOptions.outHeight

        when (val check = SecurityGuardrails.validateImageMetadata(rawW, rawH, originalBytes)) {
            SecurityGuardrails.ValidationResult.Valid -> Unit
            is SecurityGuardrails.ValidationResult.Invalid -> throw IllegalArgumentException(check.reason)
        }

        val orientation = resolver.openInputStream(uri)?.use { stream ->
            ExifInterface(stream).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        } ?: ExifInterface.ORIENTATION_NORMAL

        val sampleSize = calculateInSampleSize(rawW, rawH, maxDimension)
        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }

        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: error("Gagal mendekode gambar.")

        when (val postCheck = SecurityGuardrails.validateImageMetadata(decoded.width, decoded.height, originalBytes)) {
            SecurityGuardrails.ValidationResult.Valid -> Unit
            is SecurityGuardrails.ValidationResult.Invalid -> {
                if (!decoded.isRecycled) decoded.recycle()
                throw IllegalArgumentException(postCheck.reason)
            }
        }

        val oriented = applyExifOrientation(decoded, orientation)
        val working = downscaleLongestEdge(oriented, maxDimension)

        if (oriented !== decoded && oriented !== working) {
            oriented.recycle()
        }
        if (decoded !== working && !decoded.isRecycled) {
            decoded.recycle()
        }

        val isRotated90 = orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
            orientation == ExifInterface.ORIENTATION_ROTATE_270 ||
            orientation == ExifInterface.ORIENTATION_TRANSPOSE ||
            orientation == ExifInterface.ORIENTATION_TRANSVERSE

        LoadedPhoto(
            workingBitmap = working,
            originalWidth = if (isRotated90) rawH else rawW,
            originalHeight = if (isRotated90) rawW else rawH,
            originalBytes = originalBytes,
            displayName = displayName
        )
    }

    fun cropAndResize(
        source: Bitmap,
        targetWidth: Int,
        targetHeight: Int,
        transform: CropTransform
    ): Bitmap {
        val safeW = targetWidth.coerceIn(
            ResizeCropCalculator.MIN_DIMENSION_PX,
            ResizeCropCalculator.MAX_DIMENSION_PX
        )
        val safeH = targetHeight.coerceIn(
            ResizeCropCalculator.MIN_DIMENSION_PX,
            ResizeCropCalculator.MAX_DIMENSION_PX
        )

        val crop = ResizeCropCalculator.computeCropRect(
            srcWidth = source.width,
            srcHeight = source.height,
            targetWidth = safeW,
            targetHeight = safeH,
            transform = transform
        )

        val output = Bitmap.createBitmap(safeW, safeH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val srcRect = Rect(crop.left, crop.top, crop.left + crop.width, crop.top + crop.height)
        val dstRect = Rect(0, 0, safeW, safeH)
        canvas.drawBitmap(source, srcRect, dstRect, paint)
        return output
    }

    fun applyBackgroundMatte(
        source: Bitmap,
        rawMask: RawSegmentationMask,
        background: BackgroundSelection,
        matte: MatteSettings
    ): Bitmap {
        if (background is BackgroundSelection.Original) {
            return source
        }

        val width = source.width
        val height = source.height
        val upscaled = AlphaMatteCompositor.upscaleMaskBilinear(
            mask = rawMask.values,
            maskW = rawMask.width,
            maskH = rawMask.height,
            targetW = width,
            targetH = height
        )
        val remapped = AlphaMatteCompositor.remapConfidenceMask(
            mask = upscaled,
            threshold = matte.threshold
        )
        val feathered = AlphaMatteCompositor.boxBlurMask(
            mask = remapped,
            width = width,
            height = height,
            radius = matte.featherRadius
        )

        val fgPixels = IntArray(width * height)
        source.getPixels(fgPixels, 0, width, 0, 0, width, height)

        val bgArgb = when (background) {
            is BackgroundSelection.Solid -> background.argb
            BackgroundSelection.Transparent -> null
            BackgroundSelection.Original -> return source
        }

        val composited = AlphaMatteCompositor.composite(
            foregroundArgb = fgPixels,
            alphaMask = feathered,
            width = width,
            height = height,
            backgroundArgb = bgArgb,
            defringeStrength = matte.defringeStrength
        )

        return Bitmap.createBitmap(composited, width, height, Bitmap.Config.ARGB_8888)
    }

    fun encodeBitmap(
        bitmap: Bitmap,
        scaleFactor: Float,
        format: OutputFormat,
        quality: Int
    ): EncodedFrame {
        val clampedScale = scaleFactor.coerceIn(0.15f, 1f)
        val targetW = max(16, (bitmap.width * clampedScale).roundToInt())
        val targetH = max(16, (bitmap.height * clampedScale).roundToInt())

        val scaledBitmap = if (clampedScale < 0.999f && (targetW != bitmap.width || targetH != bitmap.height)) {
            Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        } else {
            bitmap
        }

        val encodeSource = if (format == OutputFormat.JPEG && scaledBitmap.hasAlpha()) {
            val flattened = Bitmap.createBitmap(scaledBitmap.width, scaledBitmap.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(flattened)
            canvas.drawColor(Color.WHITE)
            canvas.drawBitmap(scaledBitmap, 0f, 0f, null)
            flattened
        } else {
            scaledBitmap
        }

        val clampedQuality = quality.coerceIn(1, 100)
        val outputStream = ByteArrayOutputStream()
        val compressFormat = when (format) {
            OutputFormat.JPEG -> Bitmap.CompressFormat.JPEG
            OutputFormat.PNG -> Bitmap.CompressFormat.PNG
            OutputFormat.WEBP -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
            }
        }

        // Re-encoding fresh pixel buffers naturally strips EXIF/GPS/camera metadata.
        encodeSource.compress(compressFormat, clampedQuality, outputStream)
        val bytes = outputStream.toByteArray()

        if (encodeSource !== scaledBitmap && !encodeSource.isRecycled) {
            encodeSource.recycle()
        }
        if (scaledBitmap !== bitmap && !scaledBitmap.isRecycled) {
            scaledBitmap.recycle()
        }

        return EncodedFrame(
            bytes = bytes,
            width = targetW,
            height = targetH,
            qualityUsed = if (format == OutputFormat.PNG) 100 else clampedQuality,
            format = format,
            scaleFactor = clampedScale
        )
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
        var sample = 1
        val longest = max(width, height)
        while (longest / (sample * 2) >= maxDimension) {
            sample *= 2
        }
        return sample
    }

    private fun downscaleLongestEdge(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val longest = max(bitmap.width, bitmap.height)
        if (longest <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / longest.toFloat()
        val newW = max(1, (bitmap.width * ratio).roundToInt())
        val newH = max(1, (bitmap.height * ratio).roundToInt())
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
