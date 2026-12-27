package com.example.jsync.core.helpers

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import java.io.ByteArrayOutputStream
import androidx.core.graphics.scale

object BitmapHelper {
    const val MAX_IMAGE_SIZE_BYTES = 4 * 1024 * 1024 // 4 MB
    const val TARGET_SIZE_PX = 360

    /**
     * Validates that [imageBytes] is non-empty and <= 4 MB, then center-crops
     * and scales the image to [targetSize] x [targetSize] pixels (default 360x360).
     */
    fun validateAndScaleImage(
        imageBytes: ByteArray,
        contentType: String = "image/jpeg",
        targetSize: Int = TARGET_SIZE_PX,
    ): Result<ByteArray> {
        if (imageBytes.isEmpty()) {
            return Result.failure(IllegalArgumentException("Image file is empty."))
        }
        if (imageBytes.size > MAX_IMAGE_SIZE_BYTES) {
            return Result.failure(IllegalArgumentException("Image size must be 4 MB or less."))
        }

        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size, boundsOptions)
        if (boundsOptions.outWidth <= 0 || boundsOptions.outHeight <= 0) {
            return Result.failure(IllegalArgumentException("Invalid or corrupted image file."))
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(boundsOptions.outWidth, boundsOptions.outHeight, targetSize, targetSize)
        }

        var decoded: Bitmap? = null
        var square: Bitmap? = null
        var scaled: Bitmap? = null

        return try {
            decoded = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size, decodeOptions)
                ?: return Result.failure(IllegalArgumentException("Failed to decode image."))

            val side = minOf(decoded.width, decoded.height)
            val xOffset = (decoded.width - side) / 2
            val yOffset = (decoded.height - side) / 2

            square = if (decoded.width != decoded.height) {
                Bitmap.createBitmap(decoded, xOffset, yOffset, side, side)
            } else {
                decoded
            }

            scaled = if (square.width != targetSize || square.height != targetSize) {
                square.scale(targetSize, targetSize)
            } else {
                square
            }

            val (format, quality) = resolveCompressFormat(contentType)
            val outputStream = ByteArrayOutputStream()
            val compressed = scaled.compress(format, quality, outputStream)
            if (!compressed) {
                return Result.failure(IllegalStateException("Failed to compress scaled image."))
            }

            Result.success(outputStream.toByteArray())
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            if (scaled != null && scaled !== square && scaled !== decoded) {
                scaled.recycle()
            }
            if (square != null && square !== decoded) {
                square.recycle()
            }
            decoded?.recycle()
        }
    }

    private fun calculateInSampleSize(
        width: Int,
        height: Int,
        reqWidth: Int,
        reqHeight: Int,
    ): Int {
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while ((halfHeight / inSampleSize) >= reqHeight && (halfWidth / inSampleSize) >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private fun resolveCompressFormat(contentType: String): Pair<Bitmap.CompressFormat, Int> {
        return when {
            contentType.contains("png", ignoreCase = true) -> Bitmap.CompressFormat.PNG to 100
            contentType.contains("webp", ignoreCase = true) -> {
                val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
                format to 85
            }
            else -> Bitmap.CompressFormat.JPEG to 85
        }
    }
}
