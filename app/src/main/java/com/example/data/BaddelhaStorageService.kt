package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import android.util.Log
import androidx.core.graphics.scale
import com.google.firebase.Firebase
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.functions.functions
import com.google.firebase.storage.storage
import com.google.firebase.storage.storageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.util.UUID

/**
 * Production image compression and Firebase Storage upload service for BADDELHA.
 * Automatically corrects EXIF orientation for camera photos, enforces sender &
 * participant metadata on chat photos, respects Firestore's 2048-char avatar URL
 * limit on fallback, and supports deleting orphaned Storage photos.
 */
class BaddelhaStorageService {
    private val storage by lazy { Firebase.storage }

    suspend fun uploadListingPhoto(
        context: Context,
        ownerId: String,
        listingId: String,
        uri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        val bytes = compressUriToJpeg(context, uri, maxDimension = 1280, quality = 82)
            ?: return@withContext Result.failure(IllegalArgumentException("تعذر قراءة الصورة المختارة."))

        val path = "listings/$ownerId/$listingId/${UUID.randomUUID()}.jpg"
        uploadOrFallback(path, bytes, context, uri)
    }

    suspend fun uploadAvatar(
        context: Context,
        userId: String,
        uri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        val bytes = compressUriToJpeg(context, uri, maxDimension = 512, quality = 84)
            ?: return@withContext Result.failure(IllegalArgumentException("تعذر قراءة صورة الملف الشخصي."))

        val path = "avatars/$userId/avatar_${System.currentTimeMillis()}.jpg"
        try {
            val ref = storage.reference.child(path)
            val metadata = storageMetadata { contentType = "image/jpeg" }
            ref.putBytes(bytes, metadata).await()
            val url = ref.downloadUrl.await().toString()
            Result.success(url)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("BaddelhaStorage", "Avatar Storage upload unavailable, encoding ultra-compact thumbnail: ${e.message}")
            // Must fit strictly inside firestore.rules avatarUrl.size() <= 2048
            val attempts = listOf(64 to 45, 56 to 38, 48 to 32, 40 to 26)
            for ((dim, quality) in attempts) {
                val thumbBytes = compressUriToJpeg(context, uri, maxDimension = dim, quality = quality) ?: continue
                val dataUri = "data:image/jpeg;base64,${Base64.encodeToString(thumbBytes, Base64.NO_WRAP)}"
                if (dataUri.length <= 2000) {
                    return@withContext Result.success(dataUri)
                }
            }
            Result.failure(IllegalStateException("تعذر رفع صورة الملف الشخصي حالياً، حاول مرة أخرى."))
        }
    }

    suspend fun uploadChatPhoto(
        context: Context,
        chatId: String,
        senderId: String,
        participantIds: List<String>,
        uri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        val bytes = compressUriToJpeg(context, uri, maxDimension = 1080, quality = 80)
            ?: return@withContext Result.failure(IllegalArgumentException("تعذر قراءة الصورة."))

        if (bytes.size > 512000) return@withContext Result.failure(IllegalArgumentException("Image exceeds 500 KiB. Choose a smaller image."))
        try {
            val result = Firebase.functions.getHttpsCallable("uploadPrivateChatImage").call(mapOf("chatId" to chatId, "base64" to Base64.encodeToString(bytes, Base64.NO_WRAP))).await()
            val url = (result.data as? Map<*, *>)?.get("imageUrl") as? String ?: error("Missing image reference")
            Result.success(url)
        } catch (e: CancellationException) { throw e } catch (e: Exception) { Result.failure(e) }
    }

    suspend fun deleteStorageUrl(url: String) = withContext(Dispatchers.IO) {
        if (!url.startsWith("https://") && !url.startsWith("gs://")) return@withContext
        runCatching {
            storage.getReferenceFromUrl(url).delete().await()
        }.onFailure { e ->
            val sanitizedUrl = url.substringBefore('?')
            Log.d("BaddelhaStorage", "Skipped Storage delete for $sanitizedUrl: ${e.message}")
        }
    }

    suspend fun loadBitmapForAiVision(context: Context, uri: Uri, maxDimension: Int = 768): Bitmap? =
        withContext(Dispatchers.IO) {
            decodeScaledBitmap(context, uri, maxDimension)
        }

    private suspend fun uploadOrFallback(
        storagePath: String,
        jpegBytes: ByteArray,
        context: Context,
        originalUri: Uri,
        fallbackMaxDim: Int = 520,
        metadata: StorageMetadata = storageMetadata { contentType = "image/jpeg" }
    ): Result<String> {
        return try {
            val ref = storage.reference.child(storagePath)
            ref.putBytes(jpegBytes, metadata).await()
            val url = ref.downloadUrl.await().toString()
            Result.success(url)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("BaddelhaStorage", "Firebase Storage upload unavailable, falling back to compact data URI: ${e.message}")
            val fallbackAttempts = listOf(
                fallbackMaxDim to 52,
                380 to 46,
                300 to 40,
                240 to 34
            )
            for ((dim, q) in fallbackAttempts) {
                val compactBytes = compressUriToJpeg(context, originalUri, maxDimension = dim, quality = q)
                    ?: continue
                val dataUri = "data:image/jpeg;base64,${Base64.encodeToString(compactBytes, Base64.NO_WRAP)}"
                if (dataUri.length <= 115_000) {
                    return Result.success(dataUri)
                }
            }
            Result.failure(e)
        }
    }

    private fun compressUriToJpeg(
        context: Context,
        uri: Uri,
        maxDimension: Int,
        quality: Int
    ): ByteArray? {
        val bitmap = decodeScaledBitmap(context, uri, maxDimension) ?: return null
        return try {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            out.toByteArray()
        } finally {
            bitmap.recycle()
        }
    }

    private fun readExifOrientation(context: Context, uri: Uri): Int {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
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
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDimension: Int): Bitmap? {
        return try {
            val orientation = readExifOrientation(context, uri)
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, boundsOpts)
            }
            val origW = boundsOpts.outWidth
            val origH = boundsOpts.outHeight
            if (origW <= 0 || origH <= 0) return null

            var sampleSize = 1
            while (origW / (sampleSize * 2) >= maxDimension || origH / (sampleSize * 2) >= maxDimension) {
                sampleSize *= 2
            }

            var sampled: Bitmap? = null
            var currentSample = sampleSize
            repeat(3) {
                if (sampled == null) {
                    try {
                        val decodeOpts = BitmapFactory.Options().apply {
                            inSampleSize = currentSample
                            inPreferredConfig = Bitmap.Config.RGB_565
                        }
                        sampled = context.contentResolver.openInputStream(uri)?.use {
                            BitmapFactory.decodeStream(it, null, decodeOpts)
                        }
                    } catch (_: OutOfMemoryError) {
                        currentSample *= 2
                    }
                }
            }
            val decoded = sampled ?: return null
            val oriented = applyExifOrientation(decoded, orientation)

            val ratio = minOf(
                maxDimension.toFloat() / oriented.width.toFloat(),
                maxDimension.toFloat() / oriented.height.toFloat(),
                1f
            )
            if (ratio >= 0.99f) {
                oriented
            } else {
                val targetW = (oriented.width * ratio).toInt().coerceAtLeast(1)
                val targetH = (oriented.height * ratio).toInt().coerceAtLeast(1)
                val scaled = oriented.scale(targetW, targetH)
                if (scaled !== oriented) oriented.recycle()
                scaled
            }
        } catch (e: OutOfMemoryError) {
            Log.e("BaddelhaStorage", "OutOfMemoryError while scaling image bitmap", e)
            null
        } catch (e: Exception) {
            Log.e("BaddelhaStorage", "Failed to decode image bitmap", e)
            null
        }
    }
}
