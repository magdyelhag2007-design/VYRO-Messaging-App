package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class UserRole { USER, OWNER }
enum class AccountStatus { ACTIVE, DISABLED, BANNED }
enum class FriendRequestPrivacy { EVERYONE, NO_ONE }
enum class OnlineVisibility { EVERYONE, FRIENDS, NOBODY }
enum class PrivacyVisibility { EVERYONE, FRIENDS, NOBODY }
enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class FriendRequestStatus { PENDING, ACCEPTED, REJECTED }
enum class MessageType { TEXT, IMAGE, VIDEO, FILE, VOICE }
enum class CallType { VOICE, VIDEO }
enum class CallStatus { OUTGOING, COMPLETED, MISSED, REJECTED }
enum class CallSessionState { RINGING, ACCEPTED, CONNECTING, CONNECTED, REJECTED, ENDED, MISSED, FAILED }

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val username: String = "",
    val bio: String = "",
    val avatarColor: String = "#009E66",
    val photoUrl: String? = null,
    val photoDataUrl: String? = null,
    val role: String = UserRole.USER.name,
    val verified: Boolean = false,
    val accountStatus: String = AccountStatus.ACTIVE.name,
    val statusReason: String? = null,
    val statusUpdatedAt: Timestamp? = null,
    val statusUpdatedByUid: String? = null,
    val termsAccepted: Boolean = false,
    @ServerTimestamp val termsAcceptedAt: Timestamp? = null,
    @ServerTimestamp val usernameChangedAt: Timestamp? = null,
    val friendRequestPrivacy: String = FriendRequestPrivacy.EVERYONE.name,
    val onlineVisibility: String = OnlineVisibility.EVERYONE.name,
    val photoVisibility: String = PrivacyVisibility.EVERYONE.name,
    val bioVisibility: String = PrivacyVisibility.EVERYONE.name,
    val groupAddPrivacy: String = PrivacyVisibility.EVERYONE.name,
    val showTypingIndicator: Boolean = true,
    val readReceiptsEnabled: Boolean = true,
    val appLanguage: String = "ar",
    val themeMode: String = ThemeMode.LIGHT.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleEnum(): UserRole =
        UserRole.entries.firstOrNull { it.name == role } ?: UserRole.USER

    fun accountStatusEnum(): AccountStatus =
        AccountStatus.entries.firstOrNull { it.name == accountStatus } ?: AccountStatus.ACTIVE

    fun privacyEnum(): FriendRequestPrivacy =
        FriendRequestPrivacy.entries.firstOrNull { it.name == friendRequestPrivacy }
            ?: FriendRequestPrivacy.EVERYONE

    fun onlineVisibilityEnum(): OnlineVisibility =
        OnlineVisibility.entries.firstOrNull { it.name == onlineVisibility } ?: OnlineVisibility.EVERYONE

    fun photoVisibilityEnum(): PrivacyVisibility =
        PrivacyVisibility.entries.firstOrNull { it.name == photoVisibility } ?: PrivacyVisibility.EVERYONE

    fun bioVisibilityEnum(): PrivacyVisibility =
        PrivacyVisibility.entries.firstOrNull { it.name == bioVisibility } ?: PrivacyVisibility.EVERYONE

    fun groupAddPrivacyEnum(): PrivacyVisibility =
        PrivacyVisibility.entries.firstOrNull { it.name == groupAddPrivacy } ?: PrivacyVisibility.EVERYONE

    fun themeEnum(): ThemeMode =
        ThemeMode.entries.firstOrNull { it.name == themeMode } ?: ThemeMode.LIGHT
}

@Keep
@IgnoreExtraProperties
data class UsernameEntry(
    @DocumentId val id: String = "",
    val uid: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarColor: String = "#009E66",
    val photoUrl: String? = null,
    val photoDataUrl: String? = null,
    val verified: Boolean = false,
    val friendRequestPrivacy: String = FriendRequestPrivacy.EVERYONE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun privacyEnum(): FriendRequestPrivacy =
        FriendRequestPrivacy.entries.firstOrNull { it.name == friendRequestPrivacy }
            ?: FriendRequestPrivacy.EVERYONE
}

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarColor: String = "#009E66",
    val photoUrl: String? = null,
    val photoDataUrl: String? = null,
    val verified: Boolean = false,
    val friendRequestPrivacy: String = FriendRequestPrivacy.EVERYONE.name,
    val onlineVisibility: String = OnlineVisibility.EVERYONE.name,
    val photoVisibility: String = PrivacyVisibility.EVERYONE.name,
    val bioVisibility: String = PrivacyVisibility.EVERYONE.name,
    val groupAddPrivacy: String = PrivacyVisibility.EVERYONE.name,
    val showTypingIndicator: Boolean = true,
    val readReceiptsEnabled: Boolean = true,
    val online: Boolean = false,
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FriendRequest(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val toUid: String = "",
    val fromUsername: String = "",
    val fromDisplayName: String = "",
    val fromAvatarColor: String = "#009E66",
    val toUsername: String = "",
    val toDisplayName: String = "",
    val toAvatarColor: String = "#0EA5A0",
    val participants: List<String> = emptyList(),
    val status: String = FriendRequestStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun statusEnum(): FriendRequestStatus =
        FriendRequestStatus.entries.firstOrNull { it.name == status }
            ?: FriendRequestStatus.PENDING
}

@Keep
@IgnoreExtraProperties
data class FriendEntry(
    @DocumentId val id: String = "",
    val friendUid: String = "",
    val username: String = "",
    val displayName: String = "",
    val bio: String = "",
    val avatarColor: String = "#009E66",
    val photoUrl: String? = null,
    val photoDataUrl: String? = null,
    val conversationId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class NotificationType {
    FRIEND_REQUEST,
    FRIEND_ACCEPTED,
    FRIEND_REJECTED,
    NEW_MESSAGE,
    GROUP_MENTION,
    INCOMING_CALL,
    MISSED_CALL,
    CALL_ENDED,
    ADMIN_NOTICE
}

@Keep
@IgnoreExtraProperties
data class VyroNotification(
    @DocumentId val id: String = "",
    val type: String = NotificationType.FRIEND_REQUEST.name,
    val actorUid: String = "",
    val actorUsername: String = "",
    val actorDisplayName: String = "",
    val actorAvatarColor: String = "#009E66",
    val requestId: String = "",
    val conversationId: String? = null,
    val preview: String? = null,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun typeEnum(): NotificationType =
        NotificationType.entries.firstOrNull { it.name == type } ?: NotificationType.FRIEND_REQUEST
}

@Keep
@IgnoreExtraProperties
data class BlockedUser(
    @DocumentId val id: String = "",
    val blockedUid: String = "",
    val username: String = "",
    val displayName: String = "",
    val avatarColor: String = "#DC2626",
    val reason: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class MessageDeliveryStatus { SENDING, SENT, DELIVERED, READ }
enum class MediaUploadStatus { LOCAL_ONLY, PENDING_CLOUD, UPLOADING, UPLOADED, FAILED }
enum class MediaStorageProviderType { UNCONFIGURED, FIREBASE_STORAGE, SUPABASE_STORAGE, CLOUDFLARE_R2 }

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantUsernames: Map<String, String> = emptyMap(),
    val participantColors: Map<String, String> = emptyMap(),
    val lastMessageText: String = "",
    val lastMessageType: String = MessageType.TEXT.name,
    val lastMessageSenderUid: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    val unreadCounts: Map<String, Long> = emptyMap(),
    val pinnedBy: Map<String, Boolean> = emptyMap(),
    val archivedBy: Map<String, Boolean> = emptyMap(),
    val mutedBy: Map<String, Boolean> = emptyMap(),
    val clearedAt: Map<String, Timestamp> = emptyMap(),
    val typingBy: Map<String, Timestamp> = emptyMap(),
    val pinnedMessageId: String? = null,
    val pinnedMessageText: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun peerUid(myUid: String): String =
        participantUids.firstOrNull { it != myUid } ?: ""

    fun peerName(myUid: String): String =
        participantNames[peerUid(myUid)].orEmpty().ifBlank { "VYRO" }

    fun peerUsername(myUid: String): String =
        participantUsernames[peerUid(myUid)].orEmpty()

    fun peerColor(myUid: String): String =
        participantColors[peerUid(myUid)].orEmpty().ifBlank { "#009E66" }

    fun unreadFor(myUid: String): Int =
        (unreadCounts[myUid] ?: 0L).toInt().coerceAtLeast(0)

    fun isPinnedFor(myUid: String): Boolean = pinnedBy[myUid] == true
    fun isArchivedFor(myUid: String): Boolean = archivedBy[myUid] == true
    fun isMutedFor(myUid: String): Boolean = mutedBy[myUid] == true
    fun clearedTimestampFor(myUid: String): Timestamp? = clearedAt[myUid]
    fun peerTypingTimestamp(myUid: String): Timestamp? = typingBy[peerUid(myUid)]

    fun lastTypeEnum(): MessageType =
        MessageType.entries.firstOrNull { it.name == lastMessageType } ?: MessageType.TEXT
}

@Keep
@IgnoreExtraProperties
data class Message(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val participantUids: List<String> = emptyList(),
    val type: String = MessageType.TEXT.name,
    val text: String = "",
    val mediaName: String? = null,
    val mediaSizeLabel: String? = null,
    val voiceDurationSec: Long? = null,
    val mediaId: String? = null,
    val mediaMimeType: String? = null,
    val mediaSizeBytes: Long? = null,
    val mediaDurationSec: Long? = null,
    val mediaThumbnailDataUrl: String? = null,
    val mediaUploadStatus: String? = null,
    val mediaStorageProvider: String? = null,
    val delivered: Boolean = false,
    val deliveredAt: Timestamp? = null,
    val read: Boolean = false,
    val readAt: Timestamp? = null,
    val replyToMessageId: String? = null,
    val replyToSenderUid: String? = null,
    val replyToText: String? = null,
    val edited: Boolean = false,
    val editedAt: Timestamp? = null,
    val deletedForEveryone: Boolean = false,
    val deletedAt: Timestamp? = null,
    val deletedForUids: List<String> = emptyList(),
    val pinned: Boolean = false,
    val forwarded: Boolean = false,
    val reactions: Map<String, String> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun typeEnum(): MessageType =
        MessageType.entries.firstOrNull { it.name == type } ?: MessageType.TEXT

    fun uploadStatusEnum(): MediaUploadStatus? =
        MediaUploadStatus.entries.firstOrNull { it.name == mediaUploadStatus }

    fun deliveryStatus(isPendingWrite: Boolean): MessageDeliveryStatus = when {
        isPendingWrite -> MessageDeliveryStatus.SENDING
        read -> MessageDeliveryStatus.READ
        delivered -> MessageDeliveryStatus.DELIVERED
        else -> MessageDeliveryStatus.SENT
    }

    fun isHiddenFor(uid: String): Boolean = uid in deletedForUids
}

@Keep
@IgnoreExtraProperties
data class MediaItem(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val conversationId: String = "",
    val participantUids: List<String> = emptyList(),
    val mediaType: String = MessageType.FILE.name,
    val fileName: String = "",
    val mimeType: String = "",
    val sizeBytes: Long = 0L,
    val sha256Hash: String = "",
    val width: Int? = null,
    val height: Int? = null,
    val durationSec: Long? = null,
    val thumbnailDataUrl: String? = null,
    val storageProvider: String = MediaStorageProviderType.UNCONFIGURED.name,
    val storagePath: String? = null,
    val uploadStatus: String = MediaUploadStatus.LOCAL_ONLY.name,
    val refCount: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun mediaTypeEnum(): MessageType =
        MessageType.entries.firstOrNull { it.name == mediaType } ?: MessageType.FILE

    fun uploadStatusEnum(): MediaUploadStatus =
        MediaUploadStatus.entries.firstOrNull { it.name == uploadStatus } ?: MediaUploadStatus.LOCAL_ONLY

    fun providerEnum(): MediaStorageProviderType =
        MediaStorageProviderType.entries.firstOrNull { it.name == storageProvider }
            ?: MediaStorageProviderType.UNCONFIGURED
}

enum class GroupRole { CREATOR, ADMIN, MEMBER }
enum class GroupMessageType { TEXT, SYSTEM }
enum class StatusFontStyle { DEFAULT, BOLD, SERIF, MONO, ITALIC }
enum class StatusPrivacyMode { CONTACTS, CONTACTS_EXCEPT, ONLY_SHARE_WITH }

@Keep
@IgnoreExtraProperties
data class GroupChat(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val avatarColor: String = "#009E66",
    val photoDataUrl: String? = null,
    val creatorUid: String = "",
    val memberUids: List<String> = emptyList(),
    val adminUids: List<String> = emptyList(),
    val memberNames: Map<String, String> = emptyMap(),
    val memberUsernames: Map<String, String> = emptyMap(),
    val memberColors: Map<String, String> = emptyMap(),
    val onlyAdminsEditInfo: Boolean = false,
    val onlyAdminsSendMessages: Boolean = false,
    val inviteCode: String = "",
    val inviteEnabled: Boolean = true,
    val lastMessageText: String = "",
    val lastMessageType: String = MessageType.TEXT.name,
    val lastMessageSenderUid: String = "",
    val lastMessageSenderName: String? = null,
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    val unreadCounts: Map<String, Long> = emptyMap(),
    val pinnedBy: Map<String, Boolean> = emptyMap(),
    val archivedBy: Map<String, Boolean> = emptyMap(),
    val mutedBy: Map<String, Boolean> = emptyMap(),
    val clearedAt: Map<String, Timestamp> = emptyMap(),
    val pinnedMessageId: String? = null,
    val pinnedMessageText: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun roleOf(uid: String): GroupRole = when {
        uid == creatorUid -> GroupRole.CREATOR
        uid in adminUids -> GroupRole.ADMIN
        else -> GroupRole.MEMBER
    }

    fun canEditInfo(uid: String): Boolean = !onlyAdminsEditInfo || roleOf(uid) != GroupRole.MEMBER
    fun canSendMessages(uid: String): Boolean = !onlyAdminsSendMessages || roleOf(uid) != GroupRole.MEMBER
    fun canManageMembers(uid: String): Boolean = roleOf(uid) != GroupRole.MEMBER
    fun isCreator(uid: String): Boolean = uid == creatorUid
    fun unreadFor(uid: String): Int = (unreadCounts[uid] ?: 0L).toInt().coerceAtLeast(0)
    fun isPinnedFor(uid: String): Boolean = pinnedBy[uid] == true
    fun isArchivedFor(uid: String): Boolean = archivedBy[uid] == true
    fun isMutedFor(uid: String): Boolean = mutedBy[uid] == true
    fun clearedTimestampFor(uid: String): Timestamp? = clearedAt[uid]
    fun memberDisplayName(uid: String): String = memberNames[uid].orEmpty().ifBlank { "Member" }
    fun memberUsername(uid: String): String = memberUsernames[uid].orEmpty()
    fun memberColor(uid: String): String = memberColors[uid].orEmpty().ifBlank { "#009E66" }
}

@Keep
@IgnoreExtraProperties
data class GroupMessage(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val senderUsername: String = "",
    val senderAvatarColor: String = "#009E66",
    val type: String = GroupMessageType.TEXT.name,
    val systemEvent: String? = null,
    val text: String = "",
    val replyToMessageId: String? = null,
    val replyToSenderName: String? = null,
    val replyToText: String? = null,
    val mentionedUids: List<String> = emptyList(),
    val deliveredByUids: List<String> = emptyList(),
    val readByUids: List<String> = emptyList(),
    val edited: Boolean = false,
    val editedAt: Timestamp? = null,
    val deletedForEveryone: Boolean = false,
    val deletedAt: Timestamp? = null,
    val deletedForUids: List<String> = emptyList(),
    val pinned: Boolean = false,
    val forwarded: Boolean = false,
    val reactions: Map<String, String> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun isSystem(): Boolean = type == GroupMessageType.SYSTEM.name
    fun isHiddenFor(uid: String): Boolean = uid in deletedForUids
}

@Keep
@IgnoreExtraProperties
data class GroupInvite(
    @DocumentId val id: String = "",
    val inviteCode: String = "",
    val groupId: String = "",
    val groupName: String = "",
    val groupAvatarColor: String = "#009E66",
    val createdByUid: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StatusPost(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val ownerUsername: String = "",
    val ownerDisplayName: String = "",
    val ownerAvatarColor: String = "#009E66",
    val caption: String = "",
    val backgroundColor: String = "#009E66",
    val gradientEndColor: String? = null,
    val fontStyle: String = StatusFontStyle.DEFAULT.name,
    val privacyMode: String = StatusPrivacyMode.CONTACTS.name,
    val mediaKind: String = "TEXT",
    val visibleToUids: List<String> = emptyList(),
    val viewerUids: List<String> = emptyList(),
    val expiresAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun fontStyleEnum(): StatusFontStyle =
        StatusFontStyle.entries.firstOrNull { it.name == fontStyle } ?: StatusFontStyle.DEFAULT

    fun privacyModeEnum(): StatusPrivacyMode =
        StatusPrivacyMode.entries.firstOrNull { it.name == privacyMode } ?: StatusPrivacyMode.CONTACTS

    fun externalViewerCount(): Int = viewerUids.count { it != ownerUid }
    fun isViewedBy(uid: String): Boolean = uid in viewerUids
}

@Keep
@IgnoreExtraProperties
data class StatusViewer(
    @DocumentId val id: String = "",
    val viewerUid: String = "",
    val displayName: String = "",
    val username: String = "",
    val avatarColor: String = "#009E66",
    @ServerTimestamp val viewedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallLog(
    @DocumentId val id: String = "",
    val callerUid: String = "",
    val calleeUid: String = "",
    val participantUids: List<String> = emptyList(),
    val callerDisplayName: String = "",
    val callerUsername: String = "",
    val callerAvatarColor: String = "#009E66",
    val peerDisplayName: String = "",
    val peerUsername: String = "",
    val peerAvatarColor: String = "#0EA5A0",
    val type: String = CallType.VOICE.name,
    val status: String = CallStatus.OUTGOING.name,
    val durationSec: Long = 0L,
    val state: String? = null,
    val offerSdp: String? = null,
    val answerSdp: String? = null,
    val endedByUid: String? = null,
    val mediaError: String? = null,
    val hasVideo: Boolean = false,
    val answeredAt: Timestamp? = null,
    val endedAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun typeEnum(): CallType =
        CallType.entries.firstOrNull { it.name == type } ?: CallType.VOICE

    fun statusEnum(): CallStatus =
        CallStatus.entries.firstOrNull { it.name == status } ?: CallStatus.OUTGOING

    fun sessionStateEnum(): CallSessionState =
        CallSessionState.entries.firstOrNull { it.name == state }
            ?: when (statusEnum()) {
                CallStatus.OUTGOING -> CallSessionState.RINGING
                CallStatus.COMPLETED -> CallSessionState.ENDED
                CallStatus.MISSED -> CallSessionState.MISSED
                CallStatus.REJECTED -> CallSessionState.REJECTED
            }
}

@Keep
@IgnoreExtraProperties
data class IceCandidateRecord(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val role: String = "offer",
    val sdpMid: String = "",
    val sdpMLineIndex: Int = 0,
    val candidate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

// --- Phase 8: Admin Audit Logs, Sanitized Error Logs & Privacy-Safe Reports ---

enum class AdminAuditAction {
    VERIFY_USER,
    UNVERIFY_USER,
    DISABLE_USER,
    ENABLE_USER,
    BAN_USER,
    UNBAN_USER,
    ADMIN_NOTICE,
    ROLE_CHECK
}

@Keep
@IgnoreExtraProperties
data class AdminAuditLog(
    @DocumentId val id: String = "",
    val adminUid: String = "",
    val adminEmail: String = "",
    val action: String = AdminAuditAction.ROLE_CHECK.name,
    val targetUid: String = "",
    val targetUsername: String = "",
    val reason: String = "",
    val details: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun actionEnum(): AdminAuditAction =
        AdminAuditAction.entries.firstOrNull { it.name == action } ?: AdminAuditAction.ROLE_CHECK
}

@Keep
@IgnoreExtraProperties
data class AbuseReport(
    @DocumentId val id: String = "",
    val reporterUid: String = "",
    val reportedUid: String = "",
    val reportedUsername: String = "",
    val reason: String = "",
    val details: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminErrorLog(
    @DocumentId val id: String = "",
    val reporterUid: String = "",
    val category: String = "RUNTIME",
    val message: String = "",
    val screen: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class OwnerDashboardStats(
    val totalUsers: Int = 0,
    val activeUsers: Int = 0,
    val disabledUsers: Int = 0,
    val bannedUsers: Int = 0,
    val verifiedUsers: Int = 0,
    val newUsersLast7Days: Int = 0,
    val totalGroups: Int = 0,
    val totalConversations: Int = 0,
    val totalReports: Int = 0
)

