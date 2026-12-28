package com.example

import com.example.core.VyroValidation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VyroValidationTest {

    @Test
    fun normalizeAndValidateUsername() {
        assertEquals("ahmad_vyro", VyroValidation.normalizeUsername("  @Ahmad_Vyro "))
        assertTrue(VyroValidation.isValidUsername("@ahmad_01"))
        assertTrue(VyroValidation.isValidUsername("vyro_user_99"))
        assertFalse(VyroValidation.isValidUsername("ab"))
        assertFalse(VyroValidation.isValidUsername("bad user!"))
        assertFalse(VyroValidation.isValidUsername("a".repeat(25)))
    }

    @Test
    fun deterministicConversationAndRequestIds() {
        val convAB = VyroValidation.conversationId("uid_a", "uid_b")
        val convBA = VyroValidation.conversationId("uid_b", "uid_a")
        assertEquals(convAB, convBA)
        assertEquals("uid_a_uid_b", convAB)

        assertEquals("alice_bob", VyroValidation.friendRequestId("alice", "bob"))
        assertEquals("bob_alice", VyroValidation.friendRequestId("bob", "alice"))
    }

    @Test
    fun formatHelpers() {
        assertEquals("@vyro_dev", VyroValidation.formatHandle("VYRO_DEV"))
        assertEquals("02:05", VyroValidation.formatCallDuration(125))
        assertEquals("AH", VyroValidation.initials("Ahmad Hassan"))
        assertEquals("1.5 MB", VyroValidation.formatFileSize((1.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun phase2AccountValidationAndFormatting() {
        assertEquals("magdyelhajj@gmail.com", VyroValidation.RESERVED_OWNER_EMAIL)
        assertTrue(VyroValidation.MAX_PHOTO_DATA_URL_LENGTH < 60_000)
        assertEquals("—", VyroValidation.formatAccountDate(null))
        val formatted = VyroValidation.formatAccountDate(com.google.firebase.Timestamp(1735689600L, 0))
        assertTrue(formatted.isNotBlank() && formatted != "—")
    }

    @Test
    fun phase4MessagingHelpers() {
        val id1 = VyroValidation.generateClientMessageId()
        val id2 = VyroValidation.generateClientMessageId()
        assertTrue(id1.startsWith("m_") && id1 != id2)

        val nowMs = 1_735_732_800_000L // 2025-01-01T12:00:00Z
        val freshTs = com.google.firebase.Timestamp((nowMs - 2_000L) / 1000L, 0)
        val staleTs = com.google.firebase.Timestamp((nowMs - 20_000L) / 1000L, 0)
        val veryStaleTs = com.google.firebase.Timestamp((nowMs - 300_000L) / 1000L, 0)

        assertTrue(VyroValidation.isPeerTyping(freshTs, nowMs))
        assertFalse(VyroValidation.isPeerTyping(staleTs, nowMs))
        assertFalse(VyroValidation.isPeerTyping(null, nowMs))

        assertTrue(VyroValidation.isPresenceOnlineFresh(true, freshTs, nowMs))
        assertFalse(VyroValidation.isPresenceOnlineFresh(false, freshTs, nowMs))
        assertFalse(VyroValidation.isPresenceOnlineFresh(true, veryStaleTs, nowMs))

        assertEquals("اليوم", VyroValidation.formatDateSeparator(freshTs, isArabic = true, nowMs = nowMs))
        assertEquals("Today", VyroValidation.formatDateSeparator(freshTs, isArabic = false, nowMs = nowMs))
        assertEquals("متصل الآن", VyroValidation.formatLastSeen(true, freshTs, isArabic = true, nowMs = nowMs))
        assertEquals("Online", VyroValidation.formatLastSeen(true, freshTs, isArabic = false, nowMs = nowMs))
    }

    @Test
    fun phase5MediaConfigValidation() {
        val validImg = com.example.core.VyroMediaConfig.validateMediaFile(
            type = com.example.domain.model.MessageType.IMAGE,
            fileName = "photo.jpg",
            mimeType = "image/jpeg",
            sizeBytes = 1024L * 1024L
        )
        assertTrue(validImg is com.example.core.MediaValidationResult.Valid)

        val oversizedVideo = com.example.core.VyroMediaConfig.validateMediaFile(
            type = com.example.domain.model.MessageType.VIDEO,
            fileName = "big.mp4",
            mimeType = "video/mp4",
            sizeBytes = 20L * 1024L * 1024L,
            durationSec = 30L
        )
        assertEquals(
            com.example.core.MediaValidationError.TOO_LARGE,
            (oversizedVideo as com.example.core.MediaValidationResult.Invalid).error
        )

        val tooLongVideo = com.example.core.VyroMediaConfig.validateMediaFile(
            type = com.example.domain.model.MessageType.VIDEO,
            fileName = "long.mp4",
            mimeType = "video/mp4",
            sizeBytes = 4L * 1024L * 1024L,
            durationSec = 120L
        )
        assertEquals(
            com.example.core.MediaValidationError.VIDEO_TOO_LONG,
            (tooLongVideo as com.example.core.MediaValidationResult.Invalid).error
        )

        val validPdf = com.example.core.VyroMediaConfig.validateMediaFile(
            type = com.example.domain.model.MessageType.FILE,
            fileName = "report.pdf",
            mimeType = "application/pdf",
            sizeBytes = 500_000L
        )
        assertTrue(validPdf is com.example.core.MediaValidationResult.Valid)

        val validZip = com.example.core.VyroMediaConfig.validateMediaFile(
            type = com.example.domain.model.MessageType.FILE,
            fileName = "archive.zip",
            mimeType = "application/zip",
            sizeBytes = 2L * 1024L * 1024L
        )
        assertTrue(validZip is com.example.core.MediaValidationResult.Valid)

        val blockedApk = com.example.core.VyroMediaConfig.validateMediaFile(
            type = com.example.domain.model.MessageType.FILE,
            fileName = "malware.apk",
            mimeType = "application/vnd.android.package-archive",
            sizeBytes = 100_000L
        )
        assertEquals(
            com.example.core.MediaValidationError.BLOCKED_EXECUTABLE,
            (blockedApk as com.example.core.MediaValidationResult.Invalid).error
        )

        val lowDisk = com.example.core.VyroMediaConfig.validateMediaFile(
            type = com.example.domain.model.MessageType.VOICE,
            fileName = "note.m4a",
            mimeType = "audio/mp4",
            sizeBytes = 200_000L,
            durationSec = 10L,
            availableDiskBytes = 1_000_000L
        )
        assertEquals(
            com.example.core.MediaValidationError.LOW_DISK_SPACE,
            (lowDisk as com.example.core.MediaValidationResult.Invalid).error
        )

        val validVoice = com.example.core.VyroMediaConfig.validateMediaFile(
            type = com.example.domain.model.MessageType.VOICE,
            fileName = "note.m4a",
            mimeType = "audio/mp4",
            sizeBytes = 150_000L,
            durationSec = 25L
        )
        assertTrue(validVoice is com.example.core.MediaValidationResult.Valid)

        val longVoice = com.example.core.VyroMediaConfig.validateMediaFile(
            type = com.example.domain.model.MessageType.VOICE,
            fileName = "note.m4a",
            mimeType = "audio/mp4",
            sizeBytes = 1_000_000L,
            durationSec = 240L
        )
        assertEquals(
            com.example.core.MediaValidationError.VOICE_TOO_LONG,
            (longVoice as com.example.core.MediaValidationResult.Invalid).error
        )

        assertTrue(com.example.core.VyroMediaConfig.isValidSha256("a".repeat(64)))
        assertFalse(com.example.core.VyroMediaConfig.isValidSha256("short"))
        assertEquals("report_1.pdf", com.example.core.VyroMediaConfig.safeFileName("report/1.pdf", "doc"))
    }

    @Test
    fun phase6GroupsAndStatusValidation() {
        // Group name validation
        assertTrue(VyroValidation.isValidGroupName("VYRO Team"))
        assertFalse(VyroValidation.isValidGroupName("   "))
        assertFalse(VyroValidation.isValidGroupName("a".repeat(61)))

        // Invite code generation & normalization
        val code = VyroValidation.generateInviteCode(8)
        assertEquals(8, code.length)
        assertTrue(VyroValidation.isValidInviteCode(code))
        assertEquals("AB12CD34", VyroValidation.normalizeInviteCode(" ab-12 cd_34 "))
        assertFalse(VyroValidation.isValidInviteCode("ABC"))

        // @mention extraction & member UID resolution (excludes sender)
        val handles = VyroValidation.extractMentions("Hey @Bob_1 and @alice and @bob_1!")
        assertEquals(listOf("bob_1", "alice"), handles)

        val members = mapOf("u1" to "alice", "u2" to "bob_1", "u3" to "carol")
        val resolved = VyroValidation.resolveMentionedUids("Hi @alice @bob_1 @unknown", members, senderUid = "u1")
        assertEquals(listOf("u2"), resolved)

        // Status 24h expiry logic
        val nowMs = 1_735_732_800_000L // 2025-01-01T12:00:00Z
        val freshCreated = com.google.firebase.Timestamp((nowMs - 2 * 3600_000L) / 1000L, 0)
        val expiredCreated = com.google.firebase.Timestamp((nowMs - 25 * 3600_000L) / 1000L, 0)
        assertFalse(VyroValidation.isStatusExpired(freshCreated, null, nowMs))
        assertTrue(VyroValidation.isStatusExpired(expiredCreated, null, nowMs))
        assertEquals("Expires in 22h", VyroValidation.formatStatusRemaining(freshCreated, null, isArabic = false, nowMs = nowMs))
        assertEquals("تنتهي خلال 22س", VyroValidation.formatStatusRemaining(freshCreated, null, isArabic = true, nowMs = nowMs))
        assertEquals("Expired", VyroValidation.formatStatusRemaining(expiredCreated, null, isArabic = false, nowMs = nowMs))
    }

    @Test
    fun phase7CallsNotificationsAndPresenceValidation() {
        // Free Google STUN only — zero paid TURN relays bundled
        assertTrue(VyroValidation.FREE_STUN_SERVERS.isNotEmpty())
        assertTrue(VyroValidation.FREE_STUN_SERVERS.all { it.startsWith("stun:") })
        assertFalse(VyroValidation.FREE_STUN_SERVERS.any { it.startsWith("turn:") || it.startsWith("turns:") })

        // Active vs terminal call states
        assertTrue(VyroValidation.isCallSessionActive("RINGING"))
        assertTrue(VyroValidation.isCallSessionActive("ACCEPTED"))
        assertTrue(VyroValidation.isCallSessionActive("CONNECTING"))
        assertTrue(VyroValidation.isCallSessionActive("CONNECTED"))
        assertFalse(VyroValidation.isCallSessionActive("REJECTED"))
        assertFalse(VyroValidation.isCallSessionActive("ENDED"))
        assertFalse(VyroValidation.isCallSessionActive("MISSED"))
        assertFalse(VyroValidation.isCallSessionActive("FAILED"))
        assertFalse(VyroValidation.isCallSessionActive(null))

        // Stale call timeout detection (> 90s while active)
        val nowMs = 1_735_732_800_000L
        val freshTs = com.google.firebase.Timestamp((nowMs - 30_000L) / 1000L, 0)
        val staleTs = com.google.firebase.Timestamp((nowMs - 120_000L) / 1000L, 0)
        assertFalse(VyroValidation.isCallSessionStale("RINGING", freshTs, null, nowMs))
        assertTrue(VyroValidation.isCallSessionStale("RINGING", staleTs, null, nowMs))
        assertFalse(VyroValidation.isCallSessionStale("RINGING", staleTs, freshTs, nowMs))
        assertFalse(VyroValidation.isCallSessionStale("ENDED", staleTs, null, nowMs))

        // SDP & ICE validation bounds
        assertTrue(VyroValidation.isValidSdp("v=0\r\no=- 123 2 IN IP4 127.0.0.1\r\n"))
        assertFalse(VyroValidation.isValidSdp("   "))
        assertFalse(VyroValidation.isValidSdp("invalid-sdp-without-header"))
        assertFalse(VyroValidation.isValidSdp("v=0\n" + "a".repeat(VyroValidation.MAX_SDP_LENGTH + 1)))

        assertTrue(VyroValidation.isValidIceCandidate("audio", 0, "candidate:1 1 udp 2122260223 192.0.2.1 54321 typ host"))
        assertFalse(VyroValidation.isValidIceCandidate("a".repeat(65), 0, "candidate:1"))
        assertFalse(VyroValidation.isValidIceCandidate("audio", 33, "candidate:1"))
        assertFalse(VyroValidation.isValidIceCandidate("audio", 0, "   "))
        assertFalse(VyroValidation.isValidIceCandidate("audio", 0, "c".repeat(VyroValidation.MAX_ICE_CANDIDATE_LENGTH + 1)))

        // Online presence visibility policy
        assertTrue(VyroValidation.canSeePresence("EVERYONE", isFriend = false))
        assertTrue(VyroValidation.canSeePresence("EVERYONE", isFriend = true))
        assertFalse(VyroValidation.canSeePresence("FRIENDS", isFriend = false))
        assertTrue(VyroValidation.canSeePresence("FRIENDS", isFriend = true))
        assertFalse(VyroValidation.canSeePresence("NOBODY", isFriend = false))
        assertFalse(VyroValidation.canSeePresence("NOBODY", isFriend = true))
    }

    @Test
    fun phase8PrivacyOwnerAndSecurityHelpers() {
        // Privacy visibility matrix (self always allowed)
        assertTrue(VyroValidation.canSeePrivacyField("NOBODY", isFriend = true, isSelf = true))
        assertFalse(VyroValidation.canSeePrivacyField("NOBODY", isFriend = true, isSelf = false))
        assertTrue(VyroValidation.canSeePrivacyField("FRIENDS", isFriend = true))
        assertFalse(VyroValidation.canSeePrivacyField("FRIENDS", isFriend = false))
        assertTrue(VyroValidation.canSeePrivacyField("EVERYONE", isFriend = false))

        // Group add privacy
        assertTrue(VyroValidation.canAddUserToGroup("EVERYONE", isFriend = false))
        assertTrue(VyroValidation.canAddUserToGroup("FRIENDS", isFriend = true))
        assertFalse(VyroValidation.canAddUserToGroup("FRIENDS", isFriend = false))
        assertFalse(VyroValidation.canAddUserToGroup("NOBODY", isFriend = true))

        // Strict OWNER verification (exact case, email_verified=true, role check)
        assertTrue(VyroValidation.isOwnerIdentity("magdyelhajj@gmail.com", emailVerified = true, role = "OWNER"))
        assertTrue(VyroValidation.isOwnerIdentity("magdyelhajj@gmail.com", emailVerified = true, role = null))
        assertFalse(VyroValidation.isOwnerIdentity("magdyelhajj@gmail.com", emailVerified = false, role = "OWNER"))
        assertFalse(VyroValidation.isOwnerIdentity("magdyelhajj@gmail.com", emailVerified = true, role = "USER"))
        assertFalse(VyroValidation.isOwnerIdentity("MagdyElhajj@gmail.com", emailVerified = true, role = "OWNER"))
        assertFalse(VyroValidation.isOwnerIdentity("magdyelhag2007@gmail.com", emailVerified = true, role = "OWNER"))

        // Account status usability (DISABLED and BANNED blocked)
        assertTrue(VyroValidation.isAccountUsable("ACTIVE"))
        assertTrue(VyroValidation.isAccountUsable(null))
        assertFalse(VyroValidation.isAccountUsable("DISABLED"))
        assertFalse(VyroValidation.isAccountUsable("BANNED"))

        // Error log redaction & length cap
        val raw = "Auth fail for alice@example.com with token=abc123SECRET and key: xyz999 " + "x".repeat(300)
        val clean = VyroValidation.sanitizeErrorLogMessage(raw)
        assertFalse(clean.contains("alice@example.com"))
        assertFalse(clean.contains("abc123SECRET"))
        assertFalse(clean.contains("xyz999"))
        assertTrue(clean.contains("[redacted-email]"))
        assertTrue(clean.contains("[redacted]"))
        assertTrue(clean.length <= VyroValidation.MAX_ERROR_LOG_LENGTH)

        // Recent user (7-day window)
        val nowMs = 1_735_732_800_000L
        val threeDaysAgo = com.google.firebase.Timestamp((nowMs - 3 * 86_400_000L) / 1000L, 0)
        val tenDaysAgo = com.google.firebase.Timestamp((nowMs - 10 * 86_400_000L) / 1000L, 0)
        assertTrue(VyroValidation.isRecentUser(threeDaysAgo, nowMs))
        assertFalse(VyroValidation.isRecentUser(tenDaysAgo, nowMs))
        assertFalse(VyroValidation.isRecentUser(null, nowMs))
    }
}

