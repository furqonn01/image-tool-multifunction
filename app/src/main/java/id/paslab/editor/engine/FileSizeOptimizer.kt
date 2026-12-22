package id.paslab.editor.engine

import kotlin.math.max
import kotlin.math.sqrt

object FileSizeOptimizer {

    fun interface FrameEncoder {
        fun encode(scaleFactor: Float, format: OutputFormat, quality: Int): EncodedFrame
    }

    private const val MIN_QUALITY_FULL_SCALE = 18
    private const val MAX_QUALITY = 95
    private const val MIN_QUALITY_DOWNSCALED = 45
    private const val MAX_QUALITY_DOWNSCALED = 90
    private const val MIN_SCALE_FACTOR = 0.20f

    fun optimize(state: SizeControlState, encoder: FrameEncoder): OptimizationResult {
        if (!state.useTargetKb) {
            val quality = state.manualQuality.coerceIn(10, 100)
            val frame = encoder.encode(1f, state.format, quality)
            return OptimizationResult(
                frame = frame,
                targetBytes = null,
                targetMet = true
            )
        }

        val targetBytes = state.targetKb.coerceIn(10, 20_000) * 1024

        if (state.format == OutputFormat.PNG) {
            return optimizePng(targetBytes, state.allowDownscale, encoder)
        }

        return optimizeLossy(state.format, targetBytes, state.allowDownscale, encoder)
    }

    private fun optimizePng(
        targetBytes: Int,
        allowDownscale: Boolean,
        encoder: FrameEncoder
    ): OptimizationResult {
        var scale = 1f
        var best = encoder.encode(scale, OutputFormat.PNG, 100)
        if (best.bytes.size <= targetBytes) {
            return OptimizationResult(frame = best, targetBytes = targetBytes, targetMet = true)
        }

        if (!allowDownscale) {
            return OptimizationResult(frame = best, targetBytes = targetBytes, targetMet = false)
        }

        repeat(6) {
            val ratio = targetBytes.toDouble() / best.bytes.size.coerceAtLeast(1).toDouble()
            val step = max(0.55f, (sqrt(ratio) * 0.94).toFloat())
            val nextScale = (scale * step).coerceAtLeast(MIN_SCALE_FACTOR)
            if (nextScale >= scale - 0.01f) {
                return OptimizationResult(
                    frame = best,
                    targetBytes = targetBytes,
                    targetMet = best.bytes.size <= targetBytes
                )
            }
            scale = nextScale
            best = encoder.encode(scale, OutputFormat.PNG, 100)
            if (best.bytes.size <= targetBytes) {
                return OptimizationResult(frame = best, targetBytes = targetBytes, targetMet = true)
            }
        }

        return OptimizationResult(
            frame = best,
            targetBytes = targetBytes,
            targetMet = best.bytes.size <= targetBytes
        )
    }

    private fun optimizeLossy(
        format: OutputFormat,
        targetBytes: Int,
        allowDownscale: Boolean,
        encoder: FrameEncoder
    ): OptimizationResult {
        // 1. Check highest quality at full resolution first.
        val maxFrame = encoder.encode(1f, format, MAX_QUALITY)
        if (maxFrame.bytes.size <= targetBytes) {
            return OptimizationResult(frame = maxFrame, targetBytes = targetBytes, targetMet = true)
        }

        // 2. Binary search quality in 18..95 at full resolution.
        var bestAtFull = binarySearchQuality(
            scaleFactor = 1f,
            format = format,
            targetBytes = targetBytes,
            lowInit = MIN_QUALITY_FULL_SCALE,
            highInit = MAX_QUALITY - 1,
            maxSteps = 7,
            encoder = encoder
        )

        if (bestAtFull.bytes.size <= targetBytes) {
            return OptimizationResult(frame = bestAtFull, targetBytes = targetBytes, targetMet = true)
        }

        if (!allowDownscale) {
            return OptimizationResult(frame = bestAtFull, targetBytes = targetBytes, targetMet = false)
        }

        // 3. Smart downscale fallback to preserve visual sharpness instead of blocky low quality.
        var scale = 1f
        var best = bestAtFull

        repeat(5) {
            val ratio = targetBytes.toDouble() / best.bytes.size.coerceAtLeast(1).toDouble()
            val step = max(0.65f, (sqrt(ratio) * 0.92).toFloat())
            val nextScale = (scale * step).coerceAtLeast(MIN_SCALE_FACTOR)
            if (nextScale >= scale - 0.01f) {
                return OptimizationResult(
                    frame = best,
                    targetBytes = targetBytes,
                    targetMet = best.bytes.size <= targetBytes
                )
            }
            scale = nextScale

            val candidate = binarySearchQuality(
                scaleFactor = scale,
                format = format,
                targetBytes = targetBytes,
                lowInit = MIN_QUALITY_DOWNSCALED,
                highInit = MAX_QUALITY_DOWNSCALED,
                maxSteps = 6,
                encoder = encoder
            )
            best = candidate
            if (candidate.bytes.size <= targetBytes) {
                return OptimizationResult(
                    frame = candidate,
                    targetBytes = targetBytes,
                    targetMet = true
                )
            }
        }

        return OptimizationResult(
            frame = best,
            targetBytes = targetBytes,
            targetMet = best.bytes.size <= targetBytes
        )
    }

    private fun binarySearchQuality(
        scaleFactor: Float,
        format: OutputFormat,
        targetBytes: Int,
        lowInit: Int,
        highInit: Int,
        maxSteps: Int,
        encoder: FrameEncoder
    ): EncodedFrame {
        var low = lowInit
        var high = highInit
        var bestFitting: EncodedFrame? = null
        var smallestAttempt: EncodedFrame? = null

        var steps = 0
        while (low <= high && steps < maxSteps) {
            val mid = (low + high) / 2
            val candidate = encoder.encode(scaleFactor, format, mid)
            steps++

            if (smallestAttempt == null || candidate.bytes.size < smallestAttempt.bytes.size) {
                smallestAttempt = candidate
            }

            if (candidate.bytes.size <= targetBytes) {
                if (bestFitting == null || candidate.qualityUsed > bestFitting.qualityUsed) {
                    bestFitting = candidate
                }
                low = mid + 1
            } else {
                high = mid - 1
            }
        }

        if (bestFitting != null) {
            return bestFitting
        }

        // Guarantee we evaluated the lowest bound if binary search exited early.
        if (smallestAttempt == null || smallestAttempt.qualityUsed > lowInit) {
            val lowest = encoder.encode(scaleFactor, format, lowInit)
            if (smallestAttempt == null || lowest.bytes.size < smallestAttempt.bytes.size) {
                smallestAttempt = lowest
            }
        }
        return smallestAttempt
    }
}
