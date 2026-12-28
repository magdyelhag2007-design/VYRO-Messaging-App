package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.Color
import com.google.firebase.Timestamp
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

object VyroValidation {
    private val USERNAME_REGEX = Regex("^[a-z0-9_]{3,24}$")
    private val HEX_COLOR_REGEX = Regex("^#[0-9A-Fa-f]{6}$")
    const val MAX_PHOTO_DATA_URL_LENGTH = 58_000
    const val RESERVED_OWNER_EMAIL = "magdyelhajj@gmail.com"

    fun normalizeUsername(raw: String): String {
        return raw.trim().removePrefix("@").lowercase(Locale.ROOT)
    }

    fun isValidUsername(raw: String): Boolean {
        return USERNAME_REGEX.matches(normalizeUsername(raw))
    }

    fun formatHandle(username: String): String {
        val clean = normalizeUsername(username)
        return if (clean.isEmpty()) "" else "@$clean"
    }

    fun conversationId(uidA: String, uidB: String): String {
        require(uidA.isNotBlank() && uidB.isNotBlank() && uidA != uidB) {
            "Invalid participants for conversation ID"
        }
        return listOf(uidA, uidB).sorted().joinToString("_")
    }

    fun friendRequestId(fromUid: String, toUid: String): String {
        require(fromUid.isNotBlank() && toUid.isNotBlank() && fromUid != toUid) {
            "Invalid participants for friend request ID"
        }
        return "${fromUid}_${toUid}"
    }

    fun safeHexColor(hex: String, fallback: Color = Color(0xFF009E66)): Color {
        if (!HEX_COLOR_REGEX.matches(hex)) return fallback
        return try {
            Color(android.graphics.Color.parseColor(hex))
        } catch (_: Exception) {
            fallback
        }
    }

    fun formatMessageTime(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return ""
        val cal = Calendar.getInstance()
        val msgCal = Calendar.getInstance().apply { time = date }
        return if (cal.get(Calendar.YEAR) == msgCal.get(Calendar.YEAR) &&
            cal.get(Calendar.DAY_OF_YEAR) == msgCal.get(Calendar.DAY_OF_YEAR)
        ) {
            SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
        } else {
            SimpleDateFormat("dd/MM", Locale.getDefault()).format(date)
        }
    }

    fun formatAccountDate(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "—"
        return SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(date)
    }

    fun formatDetailedDateTime(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "—"
        return SimpleDateFormat("dd MMM yyyy · HH:mm", Locale.getDefault()).format(date)
    }

    fun formatDateSeparator(timestamp: Timestamp?, isArabic: Boolean, nowMs: Long = System.currentTimeMillis()): String {
        val date = timestamp?.toDate() ?: return if (isArabic) "الآن" else "Now"
        val calNow = Calendar.getInstance().apply { timeInMillis = nowMs }
        val calMsg = Calendar.getInstance().apply { time = date }
        val sameYear = calNow.get(Calendar.YEAR) == calMsg.get(Calendar.YEAR)
        val dayDiff = if (sameYear) calNow.get(Calendar.DAY_OF_YEAR) - calMsg.get(Calendar.DAY_OF_YEAR) else 999
        return when (dayDiff) {
            0 -> if (isArabic) "اليوم" else "Today"
            1 -> if (isArabic) "أمس" else "Yesterday"
            else -> SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(date)
        }
    }

    fun dayBucketKey(timestamp: Timestamp?): String {
        val date = timestamp?.toDate() ?: return "pending"
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)
    }

    const val TYPING_FRESHNESS_MS = 6_000L
    const val ONLINE_FRESHNESS_MS = 120_000L

    fun isPeerTyping(typingAt: Timestamp?, nowMs: Long = System.currentTimeMillis()): Boolean {
        val tsMs = typingAt?.toDate()?.time ?: return false
        return (nowMs - tsMs) in -10_000L..TYPING_FRESHNESS_MS
    }

    fun isPresenceOnlineFresh(online: Boolean, lastSeenAt: Timestamp?, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!online) return false
        val seenMs = lastSeenAt?.toDate()?.time ?: return false
        return (nowMs - seenMs) in -10_000L..ONLINE_FRESHNESS_MS
    }

    fun formatLastSeen(online: Boolean, lastSeenAt: Timestamp?, isArabic: Boolean, nowMs: Long = System.currentTimeMillis()): String {
        if (isPresenceOnlineFresh(online, lastSeenAt, nowMs)) {
            return if (isArabic) "متصل الآن" else "Online"
        }
        val date = lastSeenAt?.toDate() ?: return ""
        val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(date)
        val sep = formatDateSeparator(lastSeenAt, isArabic, nowMs)
        return if (isArabic) "آخر ظهور $sep $time" else "Last seen $sep $time"
    }

    fun generateClientMessageId(): String {
        val suffix = java.util.UUID.randomUUID().toString().replace("-", "").take(16)
        return "m_${System.currentTimeMillis()}_$suffix"
    }

    fun formatCallDuration(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        val mins = safe / 60
        val secs = safe % 60
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    fun initials(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            parts.isEmpty() -> "V"
            parts.size == 1 -> parts[0].take(2).uppercase(Locale.getDefault())
            else -> "${parts[0].first()}${parts[1].first()}".uppercase(Locale.getDefault())
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "—"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
            else -> "$bytes B"
        }
    }

    fun encodeCompressedAvatar(context: Context, uri: Uri): String? {
        return try {
            val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return null
            val bitmap = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size) ?: return null
            val targetSize = 160
            val side = minOf(bitmap.width, bitmap.height)
            val cropX = (bitmap.width - side) / 2
            val cropY = (bitmap.height - side) / 2
            val cropped = Bitmap.createBitmap(bitmap, cropX, cropY, side, side)
            val scaled = Bitmap.createScaledBitmap(cropped, targetSize, targetSize, true)

            var quality = 78
            var encoded = ""
            while (quality >= 35) {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                val candidate = "data:image/jpeg;base64,$b64"
                if (candidate.length <= MAX_PHOTO_DATA_URL_LENGTH) {
                    encoded = candidate
                    break
                }
                quality -= 12
            }
            if (cropped != bitmap) cropped.recycle()
            if (scaled != cropped) scaled.recycle()
            bitmap.recycle()
            encoded.ifEmpty { null }
        } catch (_: Exception) {
            null
        }
    }

    fun decodeAvatarBytes(photoDataUrl: String?): ByteArray? {
        if (photoDataUrl.isNullOrBlank()) return null
        return try {
            val b64 = photoDataUrl.substringAfter("base64,", photoDataUrl)
            Base64.decode(b64, Base64.DEFAULT)
        } catch (_: Exception) {
            null
        }
    }

    // --- Phase 6: Groups & Status Validation Helpers ---

    private val INVITE_CODE_REGEX = Regex("^[A-Z0-9]{6,24}$")
    private val MENTION_REGEX = Regex("@([a-zA-Z0-9_]{3,24})")
    private val INVITE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    const val STATUS_TTL_MS = 24L * 60L * 60L * 1000L
    const val MAX_GROUP_NAME_LENGTH = 60
    const val MAX_GROUP_DESCRIPTION_LENGTH = 300
    const val MAX_GROUP_MEMBERS = 100

    fun isValidGroupName(raw: String): Boolean {
        val clean = raw.trim()
        return clean.isNotEmpty() && clean.length <= MAX_GROUP_NAME_LENGTH
    }

    fun normalizeInviteCode(raw: String): String {
        return raw.trim().uppercase(Locale.ROOT).filter { it.isLetterOrDigit() }.take(24)
    }

    fun isValidInviteCode(raw: String): Boolean {
        return INVITE_CODE_REGEX.matches(normalizeInviteCode(raw))
    }

    fun generateInviteCode(length: Int = 8): String {
        val safeLen = length.coerceIn(6, 16)
        val rng = java.security.SecureRandom()
        return buildString(safeLen) {
            repeat(safeLen) {
                append(INVITE_ALPHABET[rng.nextInt(INVITE_ALPHABET.length)])
            }
        }
    }

    fun extractMentions(text: String): List<String> {
        return MENTION_REGEX.findAll(text)
            .map { it.groupValues[1].lowercase(Locale.ROOT) }
            .distinct()
            .take(30)
            .toList()
    }

    fun resolveMentionedUids(
        text: String,
        memberUsernames: Map<String, String>,
        senderUid: String
    ): List<String> {
        val mentionedHandles = extractMentions(text).toSet()
        if (mentionedHandles.isEmpty()) return emptyList()
        return memberUsernames.entries
            .filter { (uid, handle) ->
                uid != senderUid && normalizeUsername(handle) in mentionedHandles
            }
            .map { it.key }
            .distinct()
            .take(30)
    }

    fun isStatusExpired(
        createdAt: Timestamp?,
        expiresAt: Timestamp? = null,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        val expiryMs = expiresAt?.toDate()?.time
            ?: createdAt?.toDate()?.time?.plus(STATUS_TTL_MS)
            ?: return false
        return nowMs >= expiryMs
    }

    fun formatStatusRemaining(
        createdAt: Timestamp?,
        expiresAt: Timestamp? = null,
        isArabic: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): String {
        val expiryMs = expiresAt?.toDate()?.time
            ?: createdAt?.toDate()?.time?.plus(STATUS_TTL_MS)
            ?: return if (isArabic) "٢٤ ساعة متبقية" else "24h left"
        val remainingMs = (expiryMs - nowMs).coerceAtLeast(0L)
        val totalMinutes = remainingMs / 60_000L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return when {
            remainingMs <= 0L -> if (isArabic) "منتهية" else "Expired"
            hours >= 1L -> if (isArabic) "تنتهي خلال ${hours}س" else "Expires in ${hours}h"
            else -> if (isArabic) "تنتهي خلال ${minutes.coerceAtLeast(1L)}د" else "Expires in ${minutes.coerceAtLeast(1L)}m"
        }
    }

    // --- Phase 7: Calls, Signaling & Presence Helpers ---

    const val CALL_RING_TIMEOUT_MS = 45_000L
    const val CALL_STALE_TIMEOUT_MS = 90_000L
    const val MAX_SDP_LENGTH = 16_000
    const val MAX_ICE_CANDIDATE_LENGTH = 1_024

    val FREE_STUN_SERVERS = listOf(
        "stun:stun.l.google.com:19302",
        "stun:stun1.l.google.com:19302"
    )

    fun isCallSessionActive(state: String?): Boolean {
        return state == "RINGING" || state == "ACCEPTED" || state == "CONNECTING" || state == "CONNECTED"
    }

    fun isCallSessionStale(
        state: String?,
        createdAt: Timestamp?,
        updatedAt: Timestamp? = null,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (!isCallSessionActive(state)) return false
        val refMs = updatedAt?.toDate()?.time ?: createdAt?.toDate()?.time ?: return false
        return (nowMs - refMs) > CALL_STALE_TIMEOUT_MS
    }

    fun isValidSdp(sdp: String): Boolean {
        val clean = sdp.trim()
        return clean.isNotEmpty() && clean.length <= MAX_SDP_LENGTH && clean.contains("v=0")
    }

    fun isValidIceCandidate(sdpMid: String, sdpMLineIndex: Int, candidate: String): Boolean {
        return sdpMid.length <= 64 &&
            sdpMLineIndex in 0..32 &&
            candidate.isNotBlank() &&
            candidate.length <= MAX_ICE_CANDIDATE_LENGTH
    }

    fun canSeePresence(visibility: String, isFriend: Boolean): Boolean {
        return when (visibility) {
            "NOBODY" -> false
            "FRIENDS" -> isFriend
            else -> true
        }
    }

    // --- Phase 8: Privacy, Owner Authorization & Error Sanitization Helpers ---

    const val MAX_ADMIN_REASON_LENGTH = 200
    const val MAX_ADMIN_NOTICE_LENGTH = 120
    const val MAX_ERROR_LOG_LENGTH = 200

    fun canSeePrivacyField(visibility: String, isFriend: Boolean, isSelf: Boolean = false): Boolean {
        if (isSelf) return true
        return when (visibility) {
            "NOBODY" -> false
            "FRIENDS" -> isFriend
            else -> true
        }
    }

    fun canAddUserToGroup(groupAddPrivacy: String, isFriend: Boolean): Boolean {
        return when (groupAddPrivacy) {
            "NOBODY" -> false
            "FRIENDS" -> isFriend
            else -> true
        }
    }

    fun isOwnerIdentity(email: String?, emailVerified: Boolean, role: String? = null): Boolean {
        val exactEmail = email?.equals(RESERVED_OWNER_EMAIL, ignoreCase = false) == true
        val roleOk = role == null || role == "OWNER"
        return exactEmail && emailVerified && roleOk
    }

    fun isAccountUsable(accountStatus: String?): Boolean {
        return accountStatus == null || accountStatus == "ACTIVE"
    }

    fun sanitizeErrorLogMessage(raw: String): String {
        return raw
            .replace(Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}"), "[redacted-email]")
            .replace(Regex("(?i)(token|secret|key|password|authorization)\\s*[:=]\\s*\\S+"), "$1=[redacted]")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(MAX_ERROR_LOG_LENGTH)
    }

    fun isRecentUser(createdAt: Timestamp?, nowMs: Long = System.currentTimeMillis(), days: Long = 7L): Boolean {
        val createdMs = createdAt?.toDate()?.time ?: return false
        return (nowMs - createdMs) in 0L..(days * 24L * 60L * 60L * 1000L)
    }
}
