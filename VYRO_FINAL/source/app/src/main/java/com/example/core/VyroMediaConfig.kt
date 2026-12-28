package com.example.core

import com.example.domain.model.MessageType
import java.util.Locale

enum class MediaValidationError {
    EMPTY_FILE,
    TOO_LARGE,
    UNSUPPORTED_TYPE,
    BLOCKED_EXECUTABLE,
    VIDEO_TOO_LONG,
    VOICE_TOO_LONG,
    LOW_DISK_SPACE
}

sealed class MediaValidationResult {
    data object Valid : MediaValidationResult()
    data class Invalid(val error: MediaValidationError, val maxBytes: Long? = null, val maxDurationSec: Long? = null) : MediaValidationResult()
}

object VyroMediaConfig {
    // Free-tier-conscious hard caps (mirrored identically in firestore.rules and storage.rules)
    const val MAX_IMAGE_BYTES: Long = 5L * 1024L * 1024L      // 5 MB
    const val MAX_VIDEO_BYTES: Long = 15L * 1024L * 1024L     // 15 MB
    const val MAX_FILE_BYTES: Long = 10L * 1024L * 1024L      // 10 MB
    const val MAX_VOICE_BYTES: Long = 3L * 1024L * 1024L      // 3 MB

    const val MAX_VIDEO_DURATION_SEC: Long = 90L              // 1m 30s
    const val MAX_VOICE_DURATION_SEC: Long = 180L             // 3m 00s

    const val MAX_IMAGE_DIMENSION_PX: Int = 1280
    const val IMAGE_JPEG_QUALITY: Int = 80
    const val THUMBNAIL_MAX_PX: Int = 240
    const val THUMBNAIL_MAX_DATA_URL_LENGTH: Int = 28_000     // Strictly below 30,000 rule limit

    const val MIN_FREE_DISK_BYTES: Long = 25L * 1024L * 1024L // Require 25 MB free before writing temp media
    const val CACHE_MAX_AGE_MS: Long = 24L * 60L * 60L * 1000L

    val ALLOWED_IMAGE_MIMES = setOf(
        "image/jpeg", "image/jpg", "image/png", "image/webp", "image/gif"
    )

    val ALLOWED_VIDEO_MIMES = setOf(
        "video/mp4", "video/3gpp", "video/webm", "video/quicktime"
    )

    val ALLOWED_VOICE_MIMES = setOf(
        "audio/mp4", "audio/m4a", "audio/aac", "audio/mpeg", "audio/ogg",
        "audio/webm", "audio/3gpp", "audio/x-m4a"
    )

    val ALLOWED_DOCUMENT_MIMES = setOf(
        "application/pdf",
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.ms-excel",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "application/vnd.ms-powerpoint",
        "application/vnd.openxmlformats-officedocument.presentationml.presentation",
        "text/plain",
        "text/csv",
        "application/rtf",
        "application/zip",
        "application/x-zip-compressed",
        "application/vnd.oasis.opendocument.text"
    )

    val ALLOWED_DOCUMENT_EXTENSIONS = setOf(
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "rtf", "zip", "odt"
    )

    val BLOCKED_EXTENSIONS = setOf(
        "apk", "aab", "exe", "msi", "bat", "cmd", "sh", "dex", "jar", "so", "js", "vbs", "ps1", "scr", "com"
    )

    fun maxBytesFor(type: MessageType): Long = when (type) {
        MessageType.IMAGE -> MAX_IMAGE_BYTES
        MessageType.VIDEO -> MAX_VIDEO_BYTES
        MessageType.FILE -> MAX_FILE_BYTES
        MessageType.VOICE -> MAX_VOICE_BYTES
        MessageType.TEXT -> 0L
    }

    fun extensionOf(fileName: String): String {
        val dot = fileName.lastIndexOf('.')
        if (dot < 0 || dot == fileName.lastIndex) return ""
        return fileName.substring(dot + 1).lowercase(Locale.ROOT)
    }

    fun isBlockedExtension(fileName: String): Boolean {
        val ext = extensionOf(fileName)
        return ext.isNotEmpty() && ext in BLOCKED_EXTENSIONS
    }

    fun resolveDocumentMime(fileName: String, rawMime: String?): String {
        val cleanMime = rawMime?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (cleanMime in ALLOWED_DOCUMENT_MIMES) return cleanMime
        return when (extensionOf(fileName)) {
            "pdf" -> "application/pdf"
            "doc" -> "application/msword"
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "xls" -> "application/vnd.ms-excel"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "ppt" -> "application/vnd.ms-powerpoint"
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "txt" -> "text/plain"
            "csv" -> "text/csv"
            "rtf" -> "application/rtf"
            "zip" -> "application/zip"
            "odt" -> "application/vnd.oasis.opendocument.text"
            else -> cleanMime.ifBlank { "application/octet-stream" }
        }
    }

    fun isAllowedMime(type: MessageType, mimeType: String): Boolean {
        val m = mimeType.trim().lowercase(Locale.ROOT)
        return when (type) {
            MessageType.IMAGE -> m in ALLOWED_IMAGE_MIMES
            MessageType.VIDEO -> m in ALLOWED_VIDEO_MIMES
            MessageType.VOICE -> m in ALLOWED_VOICE_MIMES
            MessageType.FILE -> m in ALLOWED_DOCUMENT_MIMES
            MessageType.TEXT -> false
        }
    }

    fun validateMediaFile(
        type: MessageType,
        fileName: String,
        mimeType: String,
        sizeBytes: Long,
        durationSec: Long? = null,
        availableDiskBytes: Long = Long.MAX_VALUE
    ): MediaValidationResult {
        if (sizeBytes <= 0L) return MediaValidationResult.Invalid(MediaValidationError.EMPTY_FILE)
        if (isBlockedExtension(fileName)) return MediaValidationResult.Invalid(MediaValidationError.BLOCKED_EXECUTABLE)
        if (!isAllowedMime(type, mimeType)) return MediaValidationResult.Invalid(MediaValidationError.UNSUPPORTED_TYPE)
        val cap = maxBytesFor(type)
        if (sizeBytes > cap) return MediaValidationResult.Invalid(MediaValidationError.TOO_LARGE, maxBytes = cap)
        if (type == MessageType.VIDEO && durationSec != null && durationSec > MAX_VIDEO_DURATION_SEC) {
            return MediaValidationResult.Invalid(MediaValidationError.VIDEO_TOO_LONG, maxDurationSec = MAX_VIDEO_DURATION_SEC)
        }
        if (type == MessageType.VOICE && durationSec != null && durationSec > MAX_VOICE_DURATION_SEC) {
            return MediaValidationResult.Invalid(MediaValidationError.VOICE_TOO_LONG, maxDurationSec = MAX_VOICE_DURATION_SEC)
        }
        if (availableDiskBytes < MIN_FREE_DISK_BYTES + sizeBytes) {
            return MediaValidationResult.Invalid(MediaValidationError.LOW_DISK_SPACE)
        }
        return MediaValidationResult.Valid
    }

    fun safeFileName(raw: String, fallback: String): String {
        val cleaned = raw
            .replace(Regex("[/\\\\:*?\"<>|\\r\\n]"), "_")
            .trim()
            .take(120)
        return cleaned.ifBlank { fallback }
    }

    fun isValidSha256(hex: String): Boolean {
        return hex.length == 64 && hex.all { it in '0'..'9' || it in 'a'..'f' }
    }

    fun formatDurationSec(seconds: Long): String = VyroValidation.formatCallDuration(seconds)
}
