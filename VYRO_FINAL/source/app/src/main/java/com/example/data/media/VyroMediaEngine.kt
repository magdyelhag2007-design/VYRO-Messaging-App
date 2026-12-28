package com.example.data.media

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.core.MediaValidationError
import com.example.core.MediaValidationResult
import com.example.core.VyroMediaConfig
import com.example.domain.model.MediaStorageProviderType
import com.example.domain.model.MessageType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

class StorageNotConfiguredException(
    val providerType: MediaStorageProviderType = MediaStorageProviderType.UNCONFIGURED
) : IllegalStateException(
    "Cloud binary storage is not configured yet. Choose an approved free-tier storage backend before cross-device media upload."
)

data class PreparedMediaDraft(
    val localId: String = "med_${UUID.randomUUID().toString().replace("-", "").take(16)}",
    val type: MessageType,
    val localFile: File,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val originalSizeBytes: Long,
    val sha256Hash: String,
    val width: Int = 0,
    val height: Int = 0,
    val durationSec: Long = 0L,
    val thumbnailDataUrl: String? = null
)

sealed class MediaPrepareOutcome {
    data class Success(val draft: PreparedMediaDraft) : MediaPrepareOutcome()
    data class Rejected(val error: MediaValidationError, val maxBytes: Long? = null, val maxDurationSec: Long? = null) : MediaPrepareOutcome()
    data class Failed(val reason: String) : MediaPrepareOutcome()
}

/**
 * Abstraction separating binary media upload/download from Firestore metadata.
 * Implement with FirebaseStorageProvider (after Blaze approval), SupabaseStorageProvider,
 * or CloudflareR2Provider (with signed Worker URLs). Never store large Base64 blobs in Firestore.
 */
interface CloudMediaStorageProvider {
    val providerType: MediaStorageProviderType
    val isConfigured: Boolean

    suspend fun uploadMedia(
        conversationId: String,
        draft: PreparedMediaDraft,
        onProgress: (Float) -> Unit
    ): Result<String>

    suspend fun downloadMedia(
        storagePath: String,
        destinationFile: File,
        onProgress: (Float) -> Unit
    ): Result<File>

    suspend fun deleteMedia(storagePath: String): Result<Unit>
}

/**
 * Honest default provider: refuses fake uploads and refuses stuffing large binary files into Firestore.
 */
class UnconfiguredCloudStorageProvider : CloudMediaStorageProvider {
    override val providerType: MediaStorageProviderType = MediaStorageProviderType.UNCONFIGURED
    override val isConfigured: Boolean = false

    override suspend fun uploadMedia(
        conversationId: String,
        draft: PreparedMediaDraft,
        onProgress: (Float) -> Unit
    ): Result<String> = Result.failure(StorageNotConfiguredException(providerType))

    override suspend fun downloadMedia(
        storagePath: String,
        destinationFile: File,
        onProgress: (Float) -> Unit
    ): Result<File> = Result.failure(StorageNotConfiguredException(providerType))

    override suspend fun deleteMedia(storagePath: String): Result<Unit> =
        Result.failure(StorageNotConfiguredException(providerType))
}

object VyroMediaEngine {
    const val MEDIA_CACHE_DIR = "vyro_media_cache"
    const val VOICE_CACHE_DIR = "vyro_voice_cache"

    fun mediaCacheDir(context: Context): File =
        File(context.cacheDir, MEDIA_CACHE_DIR).apply { mkdirs() }

    fun voiceCacheDir(context: Context): File =
        File(context.cacheDir, VOICE_CACHE_DIR).apply { mkdirs() }

    fun availableDiskBytes(context: Context): Long {
        return try {
            val stat = StatFs(context.cacheDir.absolutePath)
            stat.availableBytes
        } catch (_: Exception) {
            Long.MAX_VALUE
        }
    }

    fun cleanupStaleTempFiles(context: Context, maxAgeMs: Long = VyroMediaConfig.CACHE_MAX_AGE_MS) {
        val cutoff = System.currentTimeMillis() - maxAgeMs
        listOf(mediaCacheDir(context), voiceCacheDir(context)).forEach { dir ->
            dir.listFiles()?.forEach { file ->
                if (file.isFile && file.lastModified() < cutoff) {
                    runCatching { file.delete() }
                }
            }
        }
    }

    fun deleteTempFile(file: File?) {
        if (file != null && file.exists()) {
            runCatching { file.delete() }
        }
    }

    fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(8192)
            var read = input.read(buf)
            while (read > 0) {
                digest.update(buf, 0, read)
                read = input.read(buf)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun queryNameAndSize(context: Context, uri: Uri, fallbackName: String): Pair<String, Long> {
        var name = fallbackName
        var size = 0L
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val nIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sIdx = c.getColumnIndex(OpenableColumns.SIZE)
                if (nIdx >= 0 && !c.isNull(nIdx)) name = c.getString(nIdx)
                if (sIdx >= 0 && !c.isNull(sIdx)) size = c.getLong(sIdx)
            }
        }
        return VyroMediaConfig.safeFileName(name, fallbackName) to size
    }

    private fun encodeThumbnailDataUrl(bitmap: Bitmap): String? {
        val maxPx = VyroMediaConfig.THUMBNAIL_MAX_PX
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return null
        val ratio = minOf(maxPx.toFloat() / w, maxPx.toFloat() / h, 1f)
        val tw = (w * ratio).toInt().coerceAtLeast(1)
        val th = (h * ratio).toInt().coerceAtLeast(1)
        val thumb = if (tw != w || th != h) Bitmap.createScaledBitmap(bitmap, tw, th, true) else bitmap

        var quality = 60
        var encoded: String? = null
        while (quality >= 25) {
            val out = ByteArrayOutputStream()
            thumb.compress(Bitmap.CompressFormat.JPEG, quality, out)
            val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            val candidate = "data:image/jpeg;base64,$b64"
            if (candidate.length <= VyroMediaConfig.THUMBNAIL_MAX_DATA_URL_LENGTH) {
                encoded = candidate
                break
            }
            quality -= 10
        }
        if (thumb != bitmap) thumb.recycle()
        return encoded
    }

    private fun readExifRotation(context: Context, uri: Uri): Float {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        } catch (_: Exception) {
            0f
        }
    }

    suspend fun prepareImage(context: Context, uri: Uri): MediaPrepareOutcome = withContext(Dispatchers.IO) {
        try {
            val (fileName, origSize) = queryNameAndSize(context, uri, "vyro_photo_${System.currentTimeMillis()}.jpg")
            if (VyroMediaConfig.isBlockedExtension(fileName)) {
                return@withContext MediaPrepareOutcome.Rejected(MediaValidationError.BLOCKED_EXECUTABLE)
            }
            if (availableDiskBytes(context) < VyroMediaConfig.MIN_FREE_DISK_BYTES) {
                return@withContext MediaPrepareOutcome.Rejected(MediaValidationError.LOW_DISK_SPACE)
            }

            // Bounds decode to prevent OOM on large gallery photos
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                return@withContext MediaPrepareOutcome.Failed("Could not read image dimensions")
            }

            var sample = 1
            val maxDim = VyroMediaConfig.MAX_IMAGE_DIMENSION_PX
            while (bounds.outWidth / sample > maxDim * 2 || bounds.outHeight / sample > maxDim * 2) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return@withContext MediaPrepareOutcome.Failed("Failed to decode image")

            val rotation = readExifRotation(context, uri)
            val rotated = if (rotation != 0f) {
                val matrix = Matrix().apply { postRotate(rotation) }
                Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                    if (it != decoded) decoded.recycle()
                }
            } else decoded

            val ratio = minOf(maxDim.toFloat() / rotated.width, maxDim.toFloat() / rotated.height, 1f)
            val finalW = (rotated.width * ratio).toInt().coerceAtLeast(1)
            val finalH = (rotated.height * ratio).toInt().coerceAtLeast(1)
            val scaled = if (finalW != rotated.width || finalH != rotated.height) {
                Bitmap.createScaledBitmap(rotated, finalW, finalH, true).also {
                    if (it != rotated) rotated.recycle()
                }
            } else rotated

            val outFile = File(mediaCacheDir(context), "img_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg")
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, VyroMediaConfig.IMAGE_JPEG_QUALITY, fos)
            }
            val thumbDataUrl = encodeThumbnailDataUrl(scaled)
            val finalSize = outFile.length()
            scaled.recycle()

            val validation = VyroMediaConfig.validateMediaFile(
                type = MessageType.IMAGE,
                fileName = outFile.name,
                mimeType = "image/jpeg",
                sizeBytes = finalSize,
                availableDiskBytes = availableDiskBytes(context)
            )
            if (validation is MediaValidationResult.Invalid) {
                deleteTempFile(outFile)
                return@withContext MediaPrepareOutcome.Rejected(validation.error, validation.maxBytes, validation.maxDurationSec)
            }

            MediaPrepareOutcome.Success(
                PreparedMediaDraft(
                    type = MessageType.IMAGE,
                    localFile = outFile,
                    fileName = if (fileName.endsWith(".jpg", true) || fileName.endsWith(".jpeg", true)) fileName else "${fileName.substringBeforeLast('.')}.jpg",
                    mimeType = "image/jpeg",
                    sizeBytes = finalSize,
                    originalSizeBytes = if (origSize > 0L) origSize else finalSize,
                    sha256Hash = computeSha256(outFile),
                    width = finalW,
                    height = finalH,
                    thumbnailDataUrl = thumbDataUrl
                )
            )
        } catch (e: Exception) {
            MediaPrepareOutcome.Failed(e.localizedMessage ?: "Image processing failed")
        }
    }

    suspend fun prepareVideo(context: Context, uri: Uri): MediaPrepareOutcome = withContext(Dispatchers.IO) {
        val retriever = MediaMetadataRetriever()
        var outFile: File? = null
        try {
            val (fileName, reportedSize) = queryNameAndSize(context, uri, "vyro_video_${System.currentTimeMillis()}.mp4")
            val rawMime = context.contentResolver.getType(uri)?.lowercase() ?: "video/mp4"
            val diskFree = availableDiskBytes(context)

            if (reportedSize > 0L) {
                val preCheck = VyroMediaConfig.validateMediaFile(MessageType.VIDEO, fileName, rawMime, reportedSize, null, diskFree)
                if (preCheck is MediaValidationResult.Invalid) {
                    return@withContext MediaPrepareOutcome.Rejected(preCheck.error, preCheck.maxBytes, preCheck.maxDurationSec)
                }
            }

            retriever.setDataSource(context, uri)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val durationSec = (durationMs / 1000L).coerceAtLeast(1L)
            val width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0

            if (durationSec > VyroMediaConfig.MAX_VIDEO_DURATION_SEC) {
                return@withContext MediaPrepareOutcome.Rejected(
                    MediaValidationError.VIDEO_TOO_LONG,
                    maxDurationSec = VyroMediaConfig.MAX_VIDEO_DURATION_SEC
                )
            }

            val ext = VyroMediaConfig.extensionOf(fileName).ifBlank { "mp4" }
            outFile = File(mediaCacheDir(context), "vid_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.$ext")
            var copied = 0L
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    var read = input.read(buf)
                    while (read > 0) {
                        copied += read
                        if (copied > VyroMediaConfig.MAX_VIDEO_BYTES) {
                            deleteTempFile(outFile)
                            return@withContext MediaPrepareOutcome.Rejected(
                                MediaValidationError.TOO_LARGE,
                                maxBytes = VyroMediaConfig.MAX_VIDEO_BYTES
                            )
                        }
                        output.write(buf, 0, read)
                        read = input.read(buf)
                    }
                }
            } ?: return@withContext MediaPrepareOutcome.Failed("Could not open selected video")

            val validation = VyroMediaConfig.validateMediaFile(
                type = MessageType.VIDEO,
                fileName = fileName,
                mimeType = rawMime,
                sizeBytes = copied,
                durationSec = durationSec,
                availableDiskBytes = diskFree
            )
            if (validation is MediaValidationResult.Invalid) {
                deleteTempFile(outFile)
                return@withContext MediaPrepareOutcome.Rejected(validation.error, validation.maxBytes, validation.maxDurationSec)
            }

            val frame = runCatching { retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) }.getOrNull()
            val thumbDataUrl = frame?.let { f ->
                encodeThumbnailDataUrl(f).also { f.recycle() }
            }

            MediaPrepareOutcome.Success(
                PreparedMediaDraft(
                    type = MessageType.VIDEO,
                    localFile = outFile,
                    fileName = fileName,
                    mimeType = rawMime,
                    sizeBytes = copied,
                    originalSizeBytes = if (reportedSize > 0L) reportedSize else copied,
                    sha256Hash = computeSha256(outFile),
                    width = width,
                    height = height,
                    durationSec = durationSec,
                    thumbnailDataUrl = thumbDataUrl
                )
            )
        } catch (e: Exception) {
            deleteTempFile(outFile)
            MediaPrepareOutcome.Failed(e.localizedMessage ?: "Video preparation failed")
        } finally {
            runCatching { retriever.release() }
        }
    }

    suspend fun prepareDocument(context: Context, uri: Uri): MediaPrepareOutcome = withContext(Dispatchers.IO) {
        var outFile: File? = null
        try {
            val (fileName, reportedSize) = queryNameAndSize(context, uri, "document_${System.currentTimeMillis()}.bin")
            val rawMime = context.contentResolver.getType(uri)
            val mimeType = VyroMediaConfig.resolveDocumentMime(fileName, rawMime)
            val diskFree = availableDiskBytes(context)

            if (VyroMediaConfig.isBlockedExtension(fileName)) {
                return@withContext MediaPrepareOutcome.Rejected(MediaValidationError.BLOCKED_EXECUTABLE)
            }
            if (reportedSize > 0L) {
                val preCheck = VyroMediaConfig.validateMediaFile(MessageType.FILE, fileName, mimeType, reportedSize, null, diskFree)
                if (preCheck is MediaValidationResult.Invalid) {
                    return@withContext MediaPrepareOutcome.Rejected(preCheck.error, preCheck.maxBytes, preCheck.maxDurationSec)
                }
            } else if (!VyroMediaConfig.isAllowedMime(MessageType.FILE, mimeType)) {
                return@withContext MediaPrepareOutcome.Rejected(MediaValidationError.UNSUPPORTED_TYPE)
            }

            outFile = File(mediaCacheDir(context), "doc_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}_${fileName.take(40)}")
            var copied = 0L
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    var read = input.read(buf)
                    while (read > 0) {
                        copied += read
                        if (copied > VyroMediaConfig.MAX_FILE_BYTES) {
                            deleteTempFile(outFile)
                            return@withContext MediaPrepareOutcome.Rejected(
                                MediaValidationError.TOO_LARGE,
                                maxBytes = VyroMediaConfig.MAX_FILE_BYTES
                            )
                        }
                        output.write(buf, 0, read)
                        read = input.read(buf)
                    }
                }
            } ?: return@withContext MediaPrepareOutcome.Failed("Could not open selected document")

            val validation = VyroMediaConfig.validateMediaFile(MessageType.FILE, fileName, mimeType, copied, null, diskFree)
            if (validation is MediaValidationResult.Invalid) {
                deleteTempFile(outFile)
                return@withContext MediaPrepareOutcome.Rejected(validation.error, validation.maxBytes, validation.maxDurationSec)
            }

            MediaPrepareOutcome.Success(
                PreparedMediaDraft(
                    type = MessageType.FILE,
                    localFile = outFile,
                    fileName = fileName,
                    mimeType = mimeType,
                    sizeBytes = copied,
                    originalSizeBytes = if (reportedSize > 0L) reportedSize else copied,
                    sha256Hash = computeSha256(outFile)
                )
            )
        } catch (e: Exception) {
            deleteTempFile(outFile)
            MediaPrepareOutcome.Failed(e.localizedMessage ?: "Document preparation failed")
        }
    }

    suspend fun prepareVoiceFile(context: Context, voiceFile: File, durationSec: Long): MediaPrepareOutcome = withContext(Dispatchers.IO) {
        try {
            if (!voiceFile.exists() || voiceFile.length() <= 0L) {
                return@withContext MediaPrepareOutcome.Rejected(MediaValidationError.EMPTY_FILE)
            }
            val size = voiceFile.length()
            val safeDuration = durationSec.coerceAtLeast(1L)
            val validation = VyroMediaConfig.validateMediaFile(
                type = MessageType.VOICE,
                fileName = voiceFile.name,
                mimeType = "audio/mp4",
                sizeBytes = size,
                durationSec = safeDuration,
                availableDiskBytes = availableDiskBytes(context)
            )
            if (validation is MediaValidationResult.Invalid) {
                return@withContext MediaPrepareOutcome.Rejected(validation.error, validation.maxBytes, validation.maxDurationSec)
            }
            MediaPrepareOutcome.Success(
                PreparedMediaDraft(
                    type = MessageType.VOICE,
                    localFile = voiceFile,
                    fileName = voiceFile.name,
                    mimeType = "audio/mp4",
                    sizeBytes = size,
                    originalSizeBytes = size,
                    sha256Hash = computeSha256(voiceFile),
                    durationSec = safeDuration
                )
            )
        } catch (e: Exception) {
            MediaPrepareOutcome.Failed(e.localizedMessage ?: "Voice preparation failed")
        }
    }

    /**
     * Safely opens a cached document using Android FileProvider + ACTION_VIEW.
     * Never auto-executes files and grants temporary read-only URI permission only.
     */
    fun openFileSafely(context: Context, file: File, mimeType: String): Boolean {
        return try {
            val authority = "${context.packageName}.fileprovider"
            val contentUri = FileProvider.getUriForFile(context, authority, file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, mimeType)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(Intent.createChooser(intent, file.name))
            true
        } catch (_: Exception) {
            false
        }
    }
}
