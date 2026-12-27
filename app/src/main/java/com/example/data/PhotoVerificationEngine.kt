package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.max

data class CompressedImagePayload(
    val bytes: ByteArray,
    val width: Int,
    val height: Int,
    val verification: PhotoVerificationResult
)

/**
 * Multi-layer "Real Photo Only (No AI)" verification pipeline:
 * 1) Compresses client-side (max 720px, JPEG 78%) for low-end 2-3GB RAM devices & 3G/4G.
 * 2) Inspects EXIF/metadata cues (Make, Model, DateTimeOriginal, Software, Orientation, Flash)
 *    without unfairly rejecting lightly edited or messaging-forwarded photos.
 * 3) Runs lightweight local heuristic checks (edge variance / over-smoothing / uniformity).
 * 4) Supports optional server-side hook via Supabase Edge Function (verify-photo).
 *    Borderline cases safely return NEEDS_REVIEW with clear Arabic/French feedback.
 */
object PhotoVerificationEngine {

    private val AI_SOFTWARE_TAGS = listOf(
        "midjourney", "dall-e", "dalle", "stable diffusion", "automatic1111",
        "comfyui", "firefly", "flux", "leonardo", "ideogram", "bing image creator",
        "imagen", "sdxl", "generative", "ai generated", "synthid"
    )

    suspend fun compressAndVerify(
        context: Context,
        uri: Uri,
        isFreshCameraCapture: Boolean = false,
        maxDimension: Int = 720,
        jpegQuality: Int = 78
    ): CompressedImagePayload? = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver

        // Layer A: EXIF metadata inspection (API 24+ InputStream support)
        var exifSoftware = ""
        var exifMake = ""
        var exifModel = ""
        var exifDate = ""
        var exifOrientation = ExifInterface.ORIENTATION_NORMAL
        var hasExposureOrFlash = false

        try {
            resolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                exifSoftware = exif.getAttribute(ExifInterface.TAG_SOFTWARE).orEmpty()
                exifMake = exif.getAttribute(ExifInterface.TAG_MAKE).orEmpty()
                exifModel = exif.getAttribute(ExifInterface.TAG_MODEL).orEmpty()
                exifDate = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                    .orEmpty()
                    .ifBlank { exif.getAttribute(ExifInterface.TAG_DATETIME).orEmpty() }
                exifOrientation = exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
                hasExposureOrFlash =
                    !exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME).isNullOrBlank() ||
                    !exif.getAttribute(ExifInterface.TAG_F_NUMBER).isNullOrBlank() ||
                    !exif.getAttribute(ExifInterface.TAG_ISO_SPEED_RATINGS).isNullOrBlank()
            }
        } catch (_: Exception) {
            // Missing EXIF does NOT automatically reject (messaging apps strip EXIF).
        }

        // Decode bounds first to prevent OOM on 2GB RAM phones
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@withContext null

        val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, maxDimension)
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            })
        } ?: return@withContext null

        val rotated = applyOrientation(decoded, exifOrientation)
        val scaled = scaleDown(rotated, maxDimension)
        if (rotated !== decoded && !decoded.isRecycled) decoded.recycle()
        if (scaled !== rotated && !rotated.isRecycled) rotated.recycle()

        // Compress to JPEG for low-bandwidth Algerian 3G/4G networks
        val baos = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, jpegQuality, baos)
        val compressedBytes = baos.toByteArray()

        // Layer B: Lightweight local image heuristics (downsampled 64x64)
        val thumb = Bitmap.createScaledBitmap(scaled, 64, 64, true)
        val (edgeVariance, smoothingRatio, saturationMean) = analyzeTexture(thumb)
        if (thumb !== scaled && !thumb.isRecycled) thumb.recycle()

        val width = scaled.width
        val height = scaled.height
        val aspectRatio = max(width, height).toDouble() / max(1, minOf(width, height)).toDouble()
        val hasCameraMetadata = isFreshCameraCapture || exifMake.isNotBlank() || exifModel.isNotBlank() || hasExposureOrFlash
        val softwareLower = exifSoftware.lowercase()

        val verification = when {
            AI_SOFTWARE_TAGS.any { softwareLower.contains(it) } -> PhotoVerificationResult(
                status = VerificationStatus.REJECTED_AI,
                noteAr = "تم رفض الصورة: بيانات الملف تشير إلى برنامج توليد بالذكاء الاصطناعي ($exifSoftware).",
                noteFr = "Photo refusée : les métadonnées indiquent un outil IA ($exifSoftware).",
                confidence = 0.96,
                source = "local",
                exifSoftware = exifSoftware,
                hasCameraMetadata = hasCameraMetadata,
                edgeVariance = edgeVariance,
                smoothingRatio = smoothingRatio
            )
            // Extremely tiny synthetic / flat image
            width < 160 || height < 160 || (smoothingRatio > 0.94 && edgeVariance < 0.04) -> PhotoVerificationResult(
                status = VerificationStatus.NEEDS_REVIEW,
                noteAr = "الصورة منخفضة التفاصيل أو ناعمة جداً، ستُوسم كـ «قيد المراجعة» حتى يُتحقق منها.",
                noteFr = "Image très lissée ou faible en détails : classée «à vérifier» sans blocage.",
                confidence = 0.58,
                source = "local",
                exifSoftware = exifSoftware,
                hasCameraMetadata = hasCameraMetadata,
                edgeVariance = edgeVariance,
                smoothingRatio = smoothingRatio
            )
            // Borderline AI-like smoothness + unnaturally saturated + missing camera EXIF
            !hasCameraMetadata && smoothingRatio > 0.80 && edgeVariance < 0.14 && saturationMean > 0.52 -> PhotoVerificationResult(
                status = VerificationStatus.NEEDS_REVIEW,
                noteAr = "لم نرصد بيانات كاميرا مع نعومة عالية بالصورة؛ مقبولة مبدئياً بحالة «مراجعة بصرية».",
                noteFr = "Sans EXIF caméra et texture très lissée : acceptée en «vérification visuelle».",
                confidence = 0.62,
                source = "local",
                exifSoftware = exifSoftware,
                hasCameraMetadata = false,
                edgeVariance = edgeVariance,
                smoothingRatio = smoothingRatio
            )
            // Fresh camera capture or clear natural EXIF + natural edge variance
            hasCameraMetadata && edgeVariance >= 0.08 && aspectRatio <= 3.0 -> PhotoVerificationResult(
                status = VerificationStatus.VERIFIED,
                noteAr = if (isFreshCameraCapture) "تم التحقق: لقطة مباشرة من كاميرا الهاتف." else "تم التحقق: صورة حقيقية ببيانات الكاميرا والحدة الطبيعية.",
                noteFr = if (isFreshCameraCapture) "Vérifiée : photo prise en direct depuis la caméra." else "Vérifiée : métadonnées caméra et texture naturelle détectées.",
                confidence = if (isFreshCameraCapture) 0.95 else 0.88,
                source = "local",
                exifSoftware = exifSoftware,
                hasCameraMetadata = true,
                edgeVariance = edgeVariance,
                smoothingRatio = smoothingRatio
            )
            else -> PhotoVerificationResult(
                status = VerificationStatus.NEEDS_REVIEW,
                noteAr = "صورة مقبولة بحالة مراجعة (قد تكون معدلة بشكل خفيف أو مرسلة عبر تطبيق مراسلة).",
                noteFr = "Photo acceptée en révision (peut-être légèrement retouchée ou transférée).",
                confidence = 0.65,
                source = "local",
                exifSoftware = exifSoftware,
                hasCameraMetadata = hasCameraMetadata,
                edgeVariance = edgeVariance,
                smoothingRatio = smoothingRatio
            )
        }

        if (!scaled.isRecycled) scaled.recycle()
        CompressedImagePayload(compressedBytes, width, height, verification)
    }

    private fun analyzeTexture(bmp: Bitmap): Triple<Double, Double, Double> {
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)

        var gradSum = 0.0
        var smoothCount = 0
        var satSum = 0.0
        var count = 0

        for (y in 1 until h - 1) {
            for (x in 1 until w - 1) {
                val c = pixels[y * w + x]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF
                val lum = 0.299 * r + 0.587 * g + 0.114 * b

                val right = pixels[y * w + (x + 1)]
                val lumR = 0.299 * ((right shr 16) and 0xFF) + 0.587 * ((right shr 8) and 0xFF) + 0.114 * (right and 0xFF)
                val down = pixels[(y + 1) * w + x]
                val lumD = 0.299 * ((down shr 16) and 0xFF) + 0.587 * ((down shr 8) and 0xFF) + 0.114 * (down and 0xFF)

                val diff = (abs(lum - lumR) + abs(lum - lumD)) / 510.0
                gradSum += diff
                if (diff < 0.022) smoothCount++

                val maxC = maxOf(r, g, b)
                val minC = minOf(r, g, b)
                satSum += if (maxC == 0) 0.0 else (maxC - minC).toDouble() / maxC.toDouble()
                count++
            }
        }
        val denom = max(1, count).toDouble()
        return Triple(gradSum / denom * 4.0, smoothCount / denom, satSum / denom)
    }

    private fun calculateInSampleSize(rawW: Int, rawH: Int, maxDim: Int): Int {
        var inSample = 1
        while (rawW / inSample > maxDim * 2 || rawH / inSample > maxDim * 2) {
            inSample *= 2
        }
        return inSample
    }

    private fun scaleDown(src: Bitmap, maxDim: Int): Bitmap {
        val largest = max(src.width, src.height)
        if (largest <= maxDim) return src
        val ratio = maxDim.toFloat() / largest.toFloat()
        return Bitmap.createScaledBitmap(
            src,
            max(1, (src.width * ratio).toInt()),
            max(1, (src.height * ratio).toInt()),
            true
        )
    }

    private fun applyOrientation(src: Bitmap, orientation: Int): Bitmap {
        val m = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> m.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> m.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> m.postRotate(270f)
            else -> return src
        }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, m, true)
    }
}
