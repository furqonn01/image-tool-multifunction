package id.paslab.editor.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import id.paslab.editor.engine.OutputFormat
import id.paslab.editor.security.SecurityGuardrails
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SavedPhotoResult(
    val mediaStoreUri: Uri?,
    val shareUri: Uri,
    val fileName: String,
    val sizeBytes: Long,
    val mimeType: String,
    val requiresDocumentSave: Boolean = false
)

object PhotoStorageRepository {
    private const val CAMERA_DIR = "camera"
    private const val EXPORT_DIR = "exports"
    private const val INBOX_DIR = "inbox"
    private const val STALE_MAX_AGE_MS = 30L * 60L * 1000L // 30 minutes

    fun createCameraCaptureUri(context: Context): Uri {
        val dir = safeSubDir(context, CAMERA_DIR)
        cleanupDir(dir, maxAgeMs = STALE_MAX_AGE_MS)
        val file = resolveSafeChild(dir, "capture_${System.currentTimeMillis()}.jpg")
        // Pre-create file so strict OEM camera apps can reliably open it for writing.
        if (!file.exists()) {
            file.createNewFile()
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    /**
     * Recover the newest non-empty temporary camera capture if process death cleared saved state.
     */
    fun findLatestNonEmptyCameraCaptureUri(context: Context): Uri? {
        val dir = safeSubDir(context, CAMERA_DIR)
        val parentCanonical = dir.canonicalPath
        val latest = dir.listFiles()
            ?.filter {
                it.isFile &&
                    it.length() > 0L &&
                    SecurityGuardrails.isPathContainedInDir(parentCanonical, it.canonicalPath)
            }
            ?.maxByOrNull { it.lastModified() }
            ?: return null
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", latest)
    }

    /**
     * Remove stale temporary camera captures, decode inbox files, and cached share copies.
     */
    fun cleanupTemporaryFiles(context: Context) {
        val now = System.currentTimeMillis()
        cleanupDir(safeSubDir(context, CAMERA_DIR), maxAgeMs = STALE_MAX_AGE_MS, now = now)
        cleanupDir(safeSubDir(context, EXPORT_DIR), maxAgeMs = STALE_MAX_AGE_MS, now = now)
        cleanupDir(safeSubDir(context, INBOX_DIR), maxAgeMs = STALE_MAX_AGE_MS, now = now)
    }

    /**
     * Wipe temporary camera capture files once a photo is loaded or closed.
     */
    fun purgeCameraCaptures(context: Context) {
        val dir = safeSubDir(context, CAMERA_DIR)
        val parentCanonical = dir.canonicalPath
        dir.listFiles()?.forEach { file ->
            if (file.isFile && SecurityGuardrails.isPathContainedInDir(parentCanonical, file.canonicalPath)) {
                file.delete()
            }
        }
    }

    /**
     * Save exact bytes without re-encoding.
     * - Android 10+ (API 29+): writes directly to Pictures/PasLab via zero-permission MediaStore.
     * - Android 8-9 (API 26-28): stages exact bytes in cache/exports and signals MainActivity to
     *   open zero-permission SAF CreateDocument picker (no WRITE_EXTERNAL_STORAGE required).
     */
    suspend fun saveExactBytes(
        context: Context,
        bytes: ByteArray,
        format: OutputFormat,
        presetId: String,
        bgId: String
    ): SavedPhotoResult = withContext(Dispatchers.IO) {
        val kb = (bytes.size / 1024).coerceAtLeast(1)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val safePreset = SecurityGuardrails.sanitizeFileToken(presetId, fallback = "kustom")
        val safeBg = SecurityGuardrails.sanitizeFileToken(bgId, fallback = "asli")
        val safeExt = SecurityGuardrails.sanitizeFileToken(format.extension, fallback = "jpg")
        val fileName = "paslab_${safePreset}_${safeBg}_${kb}kb_${stamp}.${safeExt}"

        val exportDir = safeSubDir(context, EXPORT_DIR)
        exportDir.listFiles()
            ?.filter { it.isFile }
            ?.sortedByDescending { it.lastModified() }
            ?.drop(4)
            ?.forEach { it.delete() }

        val shareFile = resolveSafeChild(exportDir, fileName)
        shareFile.writeBytes(bytes)
        val shareUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            shareFile
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val mediaUri = saveViaMediaStoreQ(context, fileName, bytes, format)
            SavedPhotoResult(
                mediaStoreUri = mediaUri,
                shareUri = shareUri,
                fileName = fileName,
                sizeBytes = bytes.size.toLong(),
                mimeType = format.mimeType,
                requiresDocumentSave = false
            )
        } else {
            SavedPhotoResult(
                mediaStoreUri = null,
                shareUri = shareUri,
                fileName = fileName,
                sizeBytes = bytes.size.toLong(),
                mimeType = format.mimeType,
                requiresDocumentSave = true
            )
        }
    }

    /**
     * Copy exact staged bytes from our private FileProvider URI into a user-selected SAF URI
     * on Android 8-9 (API 26-28), keeping zero dangerous storage permissions.
     */
    suspend fun copyStagedExportToUri(
        context: Context,
        stagedShareUri: Uri,
        targetUri: Uri
    ) = withContext(Dispatchers.IO) {
        if (!SecurityGuardrails.isAllowedInputScheme(targetUri.scheme)) {
            throw SecurityException("Tujuan penyimpanan tidak didukung demi keamanan.")
        }
        val resolver = context.contentResolver
        resolver.openInputStream(stagedShareUri)?.use { input ->
            resolver.openOutputStream(targetUri)?.use { output ->
                input.copyTo(output)
                output.flush()
            } ?: error("Gagal membuka tujuan penyimpanan.")
        } ?: error("Berkas sementara hasil edit tidak ditemukan.")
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

    private fun safeSubDir(context: Context, childName: String): File {
        val base = context.cacheDir.canonicalFile
        val dir = File(base, childName).apply { mkdirs() }.canonicalFile
        check(SecurityGuardrails.isPathContainedInDir(base.path, dir.path)) {
            "Direktori cache tidak valid."
        }
        return dir
    }

    private fun resolveSafeChild(parentDir: File, fileName: String): File {
        val candidate = File(parentDir, fileName).canonicalFile
        check(SecurityGuardrails.isPathContainedInDir(parentDir.canonicalPath, candidate.path)) {
            "Nama berkas melanggar batas direktori aman."
        }
        return candidate
    }

    private fun cleanupDir(dir: File, maxAgeMs: Long, now: Long = System.currentTimeMillis()) {
        val parentCanonical = dir.canonicalPath
        dir.listFiles()?.forEach { file ->
            if (file.isFile && SecurityGuardrails.isPathContainedInDir(parentCanonical, file.canonicalPath)) {
                if (now - file.lastModified() > maxAgeMs) {
                    file.delete()
                }
            }
        }
    }
}
