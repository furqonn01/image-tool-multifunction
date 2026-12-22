package id.paslab.editor.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import id.paslab.editor.engine.OutputFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SavedPhotoResult(
    val mediaStoreUri: Uri,
    val shareUri: Uri,
    val fileName: String,
    val sizeBytes: Long,
    val mimeType: String
)

object PhotoStorageRepository {

    fun createCameraCaptureUri(context: Context): Uri {
        val dir = File(context.cacheDir, "camera").apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    suspend fun saveExactBytes(
        context: Context,
        bytes: ByteArray,
        format: OutputFormat,
        presetId: String,
        bgId: String
    ): SavedPhotoResult = withContext(Dispatchers.IO) {
        val kb = (bytes.size / 1024).coerceAtLeast(1)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safePreset = presetId.lowercase(Locale.US).replace(Regex("[^a-z0-9_]+"), "")
        val safeBg = bgId.lowercase(Locale.US).replace(Regex("[^a-z0-9_]+"), "")
        val fileName = "paslab_${safePreset}_${safeBg}_${kb}kb_${stamp}.${format.extension}"

        // Write exact bytes to cache/exports for instant FileProvider sharing.
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        exportDir.listFiles()?.filter { it.isFile }?.sortedByDescending { it.lastModified() }
            ?.drop(8)?.forEach { it.delete() }
        val shareFile = File(exportDir, fileName)
        shareFile.writeBytes(bytes)
        val shareUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            shareFile
        )

        val mediaUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveViaMediaStoreQ(context, fileName, bytes, format)
        } else {
            saveViaLegacyExternal(context, fileName, bytes, format)
        }

        SavedPhotoResult(
            mediaStoreUri = mediaUri,
            shareUri = shareUri,
            fileName = fileName,
            sizeBytes = bytes.size.toLong(),
            mimeType = format.mimeType
        )
    }

    private fun saveViaMediaStoreQ(
        context: Context,
        fileName: String,
        bytes: ByteArray,
        format: OutputFormat
    ): Uri {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/PasLab")
            put(MediaStore.Images.Media.IS_PENDING, 1)
        }

        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("Gagal membuat berkas di galeri.")

        try {
            resolver.openOutputStream(uri)?.use { stream ->
                stream.write(bytes)
                stream.flush()
            } ?: error("Gagal menulis data gambar ke galeri.")

            val finalize = ContentValues().apply {
                put(MediaStore.Images.Media.IS_PENDING, 0)
            }
            resolver.update(uri, finalize, null, null)
            return uri
        } catch (t: Throwable) {
            resolver.delete(uri, null, null)
            throw t
        }
    }

    @Suppress("DEPRECATION")
    private fun saveViaLegacyExternal(
        context: Context,
        fileName: String,
        bytes: ByteArray,
        format: OutputFormat
    ): Uri {
        val picturesDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        val pasLabDir = File(picturesDir, "PasLab").apply { mkdirs() }
        val target = File(pasLabDir, fileName)
        target.writeBytes(bytes)
        MediaScannerConnection.scanFile(
            context,
            arrayOf(target.absolutePath),
            arrayOf(format.mimeType),
            null
        )
        return Uri.fromFile(target)
    }
}
