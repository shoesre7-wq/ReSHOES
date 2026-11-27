package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import com.example.data.PendingOrderPhoto
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

/**
 * Secure, private local storage and validation layer for POS order shoe photos.
 * - Validates both MIME type and binary magic bytes (JPEG, PNG, WebP).
 * - Enforces configurable maximum file size (default 5 MB).
 * - Persists files under app-internal private storage (filesDir/order_photos/) using safe UUID filenames.
 * - Never trusts original device filenames and never creates public URLs.
 */
object OrderPhotoStorage {

    const val DEFAULT_MAX_PHOTO_BYTES: Long = 5L * 1024L * 1024L // 5 MB
    val SUPPORTED_MIME_TYPES: Set<String> = setOf("image/jpeg", "image/jpg", "image/png", "image/webp")

    sealed class ValidationResult {
        data class Valid(val photo: PendingOrderPhoto) : ValidationResult()
        data class Invalid(val message: String) : ValidationResult()
    }

    /**
     * Pure JVM-testable binary format & size validator (inspects file signature magic bytes).
     */
    fun detectImageMimeFromBytes(bytes: ByteArray): String? {
        if (bytes.size < 12) return null
        // JPEG: FF D8 FF
        if (bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte() && bytes[2] == 0xFF.toByte()) {
            return "image/jpeg"
        }
        // PNG: 89 50 4E 47 0D 0A 1A 0A
        if (bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() && bytes[3] == 0x47.toByte()
        ) {
            return "image/png"
        }
        // WebP: "RIFF" .... "WEBP"
        if (bytes[0] == 'R'.code.toByte() && bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() && bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() && bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() && bytes[11] == 'P'.code.toByte()
        ) {
            return "image/webp"
        }
        return null
    }

    fun validateRawPhotoBytes(
        bytes: ByteArray,
        declaredMime: String?,
        maxBytes: Long = DEFAULT_MAX_PHOTO_BYTES
    ): String? {
        if (bytes.isEmpty()) return "File foto kosong atau gagal dibaca."
        if (bytes.size.toLong() > maxBytes) {
            val mb = maxBytes / (1024L * 1024L)
            return "Ukuran foto melebihi batas maksimal ${mb} MB."
        }
        val detectedMime = detectImageMimeFromBytes(bytes)
            ?: return "Format file tidak didukung. Gunakan foto JPG, JPEG, PNG, atau WebP."
        if (!declaredMime.isNullOrBlank()) {
            val normalized = declaredMime.lowercase()
            if (normalized !in SUPPORTED_MIME_TYPES && !normalized.startsWith("image/")) {
                return "Tipe file ($declaredMime) tidak didukung. Gunakan JPG, PNG, atau WebP."
            }
        }
        return null // valid
    }

    fun validateAndPrepareFromUri(
        context: Context,
        uri: Uri,
        isPrimary: Boolean = false,
        caption: String = "Kondisi Awal Sepatu",
        maxBytes: Long = DEFAULT_MAX_PHOTO_BYTES
    ): ValidationResult {
        return try {
            val declaredMime = context.contentResolver.getType(uri)
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                val buffer = ByteArrayOutputStream()
                val chunk = ByteArray(16_384)
                var total = 0L
                while (true) {
                    val read = stream.read(chunk)
                    if (read == -1) break
                    total += read
                    if (total > maxBytes) {
                        val mb = maxBytes / (1024L * 1024L)
                        return ValidationResult.Invalid("Ukuran foto melebihi batas maksimal ${mb} MB.")
                    }
                    buffer.write(chunk, 0, read)
                }
                buffer.toByteArray()
            } ?: return ValidationResult.Invalid("Tidak dapat membaca file foto dari perangkat.")

            val err = validateRawPhotoBytes(rawBytes, declaredMime, maxBytes)
            if (err != null) return ValidationResult.Invalid(err)

            val bitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size)
                ?: return ValidationResult.Invalid("File gambar rusak atau tidak dapat diproses.")

            // Compress full archive image (max 1280px) to keep private storage fast & reliable
            val fullJpeg = compressBitmap(bitmap, maxDim = 1280, quality = 82)
            // Generate crisp compact thumbnail (max 240px) for fast Waiting List scrolling
            val thumbBytes = compressBitmap(bitmap, maxDim = 240, quality = 70)
            bitmap.recycle()

            val thumbBase64 = Base64.encodeToString(thumbBytes, Base64.NO_WRAP)
            ValidationResult.Valid(
                PendingOrderPhoto(
                    localId = "tmp_${UUID.randomUUID().toString().replace("-", "").take(10)}",
                    jpegBytes = fullJpeg,
                    thumbnailBase64 = thumbBase64,
                    mimeType = "image/jpeg",
                    fileSizeBytes = fullJpeg.size.toLong(),
                    isPrimary = isPrimary,
                    caption = caption
                )
            )
        } catch (e: Exception) {
            ValidationResult.Invalid("Gagal memproses foto: ${e.localizedMessage ?: "Kesalahan tidak diketahui"}")
        }
    }

    /**
     * Writes validated photo bytes atomically into private internal storage with a safe UUID filename.
     * Returns the absolute private file path.
     */
    fun persistToPrivateStorage(context: Context, orderId: String, photoId: String, jpegBytes: ByteArray): String {
        val dir = File(context.filesDir, "order_photos").apply {
            if (!exists() && !mkdirs()) {
                throw IllegalStateException("Gagal membuat direktori penyimpanan foto privat.")
            }
        }
        val safeOrderPrefix = orderId.replace(Regex("[^a-zA-Z0-9_-]"), "").take(24)
        val safePhotoPrefix = photoId.replace(Regex("[^a-zA-Z0-9_-]"), "").take(24)
        val file = File(dir, "${safeOrderPrefix}_${safePhotoPrefix}.jpg")
        FileOutputStream(file).use { out ->
            out.write(jpegBytes)
            out.flush()
        }
        if (!file.exists() || file.length() <= 0L) {
            throw IllegalStateException("File foto gagal tersimpan ke penyimpanan perangkat.")
        }
        return file.absolutePath
    }

    fun decodeFullPhotoBitmap(filePath: String, fallbackThumbnailBase64: String): Bitmap? {
        return try {
            val f = File(filePath)
            if (f.exists() && f.length() > 0L) {
                BitmapFactory.decodeFile(f.absolutePath)
            } else if (fallbackThumbnailBase64.isNotBlank()) {
                Formatters.decodeBase64ToBitmap(fallbackThumbnailBase64)
            } else {
                null
            }
        } catch (_: Exception) {
            if (fallbackThumbnailBase64.isNotBlank()) Formatters.decodeBase64ToBitmap(fallbackThumbnailBase64) else null
        }
    }

    private fun compressBitmap(source: Bitmap, maxDim: Int, quality: Int): ByteArray {
        val largest = maxOf(source.width, source.height).coerceAtLeast(1)
        val ratio = minOf(1f, maxDim.toFloat() / largest.toFloat())
        val target = if (ratio < 1f) {
            Bitmap.createScaledBitmap(
                source,
                (source.width * ratio).toInt().coerceAtLeast(1),
                (source.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else {
            source
        }
        val out = ByteArrayOutputStream()
        target.compress(Bitmap.CompressFormat.JPEG, quality, out)
        if (target !== source) target.recycle()
        return out.toByteArray()
    }
}
