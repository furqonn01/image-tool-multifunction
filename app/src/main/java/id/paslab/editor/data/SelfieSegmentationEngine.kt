package id.paslab.editor.data

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.Segmenter
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.Closeable

data class RawSegmentationMask(
    val values: FloatArray,
    val width: Int,
    val height: Int
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is RawSegmentationMask) return false
        return width == other.width &&
            height == other.height &&
            values.contentEquals(other.values)
    }

    override fun hashCode(): Int {
        var result = values.contentHashCode()
        result = 31 * result + width
        result = 31 * result + height
        return result
    }
}

class SelfieSegmentationEngine : Closeable {

    private val segmenter: Segmenter by lazy {
        val options = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .build()
        Segmentation.getClient(options)
    }

    suspend fun segment(bitmap: Bitmap): RawSegmentationMask = withContext(Dispatchers.Default) {
        val inputImage = InputImage.fromBitmap(bitmap, 0)
        val mask = segmenter.process(inputImage).await()
        val width = mask.width
        val height = mask.height
        val buffer = mask.buffer
        buffer.rewind()
        val values = FloatArray(width * height)
        for (i in values.indices) {
            values[i] = buffer.float.coerceIn(0f, 1f)
        }
        RawSegmentationMask(values = values, width = width, height = height)
    }

    override fun close() {
        segmenter.close()
    }
}
