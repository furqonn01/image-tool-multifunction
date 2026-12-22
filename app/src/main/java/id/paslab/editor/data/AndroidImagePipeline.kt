package id.paslab.editor.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.annotation.RequiresApi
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
import java.io.File
import java.io.FileOutputStream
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
    private const val INBOX_DIR = "inbox"
    private const val COPY_BUFFER_BYTES = 16 * 1024

    suspend fun loadFromUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = 2048
    ): LoadedPhoto = withContext(Dispatchers.IO) {
        if (!SecurityGuardrails.isAllowedInputScheme(uri.scheme)) {
            throw SecurityException("Sumber gambar tidak didukung demi keamanan.")
        }

        val resolver = context.contentResolver
        val displayName = runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) cursor.getString(nameIdx) else null
                } else {
                    null
                }
            }
        }.getOrNull().orEmpty().ifBlank { "foto" }

        val tempFile = createSafeTempInboxFile(context)
        try {
            val copiedBytes = copyUriStreamToFile(resolver, uri, tempFile)
            if (copiedBytes <= 0L) {
                throw IllegalArgumentException("Berkas foto kosong. Silakan ambil foto atau pilih gambar lain.")
            }

            val orientation = runCatching {
                ExifInterface(tempFile.absolutePath).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tempFile.absolutePath, boundsOptions)

            val rawW = boundsOptions.outWidth
            val rawH = boundsOptions.outHeight

            var usedImageDecoder = false
            var outOriginalW = rawW
            var outOriginalH = rawH

            val decoded: Bitmap = if (rawW > 0 && rawH > 0) {
                when (val check = SecurityGuardrails.validateImageMetadata(rawW, rawH, copiedBytes)) {
                    SecurityGuardrails.ValidationResult.Valid -> Unit
                    is SecurityGuardrails.ValidationResult.Invalid -> throw IllegalArgumentException(check.reason)
                }

                val sampleSize = calculateInSampleSize(rawW, rawH, maxDimension)
                val decodeOptions = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = Bitmap.Config.ARGB_8888
                }
                val fromFactory = BitmapFactory.decodeFile(tempFile.absolutePath, decodeOptions)
                if (fromFactory != null) {
                    fromFactory
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    usedImageDecoder = true
                    val result = decodeWithImageDecoder(tempFile, copiedBytes, maxDimension)
                    outOriginalW = result.second.first
                    outOriginalH = result.second.second
                    result.first
                } else {
                    error("Format gambar tidak didukung atau berkas rusak.")
                }
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                usedImageDecoder = true
                val result = decodeWithImageDecoder(tempFile, copiedBytes, maxDimension)
                outOriginalW = result.second.first
                outOriginalH = result.second.second
                result.first
            } else {
                throw IllegalArgumentException("Format gambar tidak didukung atau berkas rusak.")
            }

            when (val postCheck = SecurityGuardrails.validateImageMetadata(decoded.width, decoded.height, copiedBytes)) {
                SecurityGuardrails.ValidationResult.Valid -> Unit
                is SecurityGuardrails.ValidationResult.Invalid -> {
                    if (!decoded.isRecycled) decoded.recycle()
                    throw IllegalArgumentException(postCheck.reason)
                }
            }

            val oriented = if (usedImageDecoder) {
                // ImageDecoder already applies EXIF orientation automatically.
                decoded
            } else {
                applyExifOrientation(decoded, orientation)
            }
            val scaled = downscaleLongestEdge(oriented, maxDimension)
            val working = ensureSoftwareArgb8888(scaled)

            if (oriented !== decoded && oriented !== working && oriented !== scaled && !oriented.isRecycled) {
                oriented.recycle()
            }
            if (scaled !== decoded && scaled !== oriented && scaled !== working && !scaled.isRecycled) {
                scaled.recycle()
            }
            if (decoded !== working && decoded !== oriented && decoded !== scaled && !decoded.isRecycled) {
                decoded.recycle()
            }

            val isRotated90 = !usedImageDecoder && (
                orientation == ExifInterface.ORIENTATION_ROTATE_90 ||
                    orientation == ExifInterface.ORIENTATION_ROTATE_270 ||
                    orientation == ExifInterface.ORIENTATION_TRANSPOSE ||
                    orientation == ExifInterface.ORIENTATION_TRANSVERSE
                )

            LoadedPhoto(
                workingBitmap = working,
                originalWidth = if (isRotated90) outOriginalH else outOriginalW,
                originalHeight = if (isRotated90) outOriginalW else outOriginalH,
                originalBytes = copiedBytes,
                displayName = displayName
            )
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    private fun copyUriStreamToFile(
        resolver: android.content.ContentResolver,
        uri: Uri,
        destination: File
    ): Long {
        val stream = runCatching { resolver.openInputStream(uri) }.getOrNull()
            ?: runCatching {
                resolver.openTypedAssetFileDescriptor(uri, "image/*", null)?.createInputStream()
            }.getOrNull()
            ?: error("Tidak dapat membaca berkas foto yang dipilih. Periksa izin foto atau pilih berkas lain.")

        var totalBytes = 0L
        val buffer = ByteArray(COPY_BUFFER_BYTES)
        stream.use { input ->
            FileOutputStream(destination).use { output ->
                while (true) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    totalBytes += read
                    if (totalBytes > SecurityGuardrails.MAX_INPUT_FILE_BYTES) {
                        throw IllegalArgumentException("Ukuran berkas gambar melebihi batas aman 50 MB.")
                    }
                    output.write(buffer, 0, read)
                }
                output.flush()
            }
        }
        return totalBytes
    }

    private fun createSafeTempInboxFile(context: Context): File {
        val base = context.cacheDir.canonicalFile
        val inboxDir = File(base, INBOX_DIR).apply { mkdirs() }.canonicalFile
        check(SecurityGuardrails.isPathContainedInDir(base.path, inboxDir.path)) {
            "Direktori sementara tidak valid."
        }
        val candidate = File(inboxDir, "decode_${System.nanoTime()}.tmp").canonicalFile
        check(SecurityGuardrails.isPathContainedInDir(inboxDir.path, candidate.path)) {
            "Nama berkas sementara melanggar batas direktori aman."
        }
        return candidate
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun decodeWithImageDecoder(
        file: File,
        fileBytes: Long,
        maxDimension: Int
    ): Pair<Bitmap, Pair<Int, Int>> {
        var headerWidth = 0
        var headerHeight = 0
        val source = ImageDecoder.createSource(file)
        val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            decoder.isMutableRequired = true
            headerWidth = info.size.width
            headerHeight = info.size.height

            when (val check = SecurityGuardrails.validateImageMetadata(headerWidth, headerHeight, fileBytes)) {
                SecurityGuardrails.ValidationResult.Valid -> Unit
                is SecurityGuardrails.ValidationResult.Invalid -> throw IllegalArgumentException(check.reason)
            }

            val longest = max(headerWidth, headerHeight)
            if (longest > maxDimension) {
                val ratio = maxDimension.toFloat() / longest.toFloat()
                decoder.setTargetSize(
                    max(1, (headerWidth * ratio).roundToInt()),
                    max(1, (headerHeight * ratio).roundToInt())
                )
            }
        }
        val finalW = if (headerWidth > 0) headerWidth else bitmap.width
        val finalH = if (headerHeight > 0) headerHeight else bitmap.height
        return bitmap to (finalW to finalH)
    }

    private fun ensureSoftwareArgb8888(bitmap: Bitmap): Bitmap {
        val needsCopy = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            bitmap.config != Bitmap.Config.ARGB_8888 || bitmap.config == Bitmap.Config.HARDWARE
        } else {
            bitmap.config != Bitmap.Config.ARGB_8888
        }
        if (!needsCopy) return bitmap
        return bitmap.copy(Bitmap.Config.ARGB_8888, false)
            ?: error("Gagal menyiapkan gambar untuk diedit.")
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
