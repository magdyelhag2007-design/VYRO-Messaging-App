package com.example.data.repository

import com.example.core.OperationType
import com.example.core.VyroValidation
import com.example.core.handleFirestoreError
import com.example.domain.model.AccountStatus
import com.example.domain.model.BlockedUser
import com.example.domain.model.CallLog
import com.example.domain.model.CallStatus
import com.example.domain.model.CallType
import com.example.domain.model.Conversation
import com.example.domain.model.FriendEntry
import com.example.domain.model.FriendRequest
import com.example.domain.model.FriendRequestPrivacy
import com.example.domain.model.FriendRequestStatus
import com.example.domain.model.MediaItem
import com.example.domain.model.MediaStorageProviderType
import com.example.domain.model.MediaUploadStatus
import com.example.domain.model.Message
import com.example.domain.model.MessageType
import com.example.domain.model.NotificationType
import com.example.domain.model.OnlineVisibility
import com.example.domain.model.PrivacyVisibility
import com.example.domain.model.PublicProfile
import com.example.domain.model.StatusFontStyle
import com.example.domain.model.StatusPost
import com.example.domain.model.StatusPrivacyMode
import com.example.domain.model.StatusViewer
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserAccount
import com.example.domain.model.UserRole
import com.example.domain.model.UsernameEntry
import com.example.domain.model.VyroNotification
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class MessageWithMeta(
    val message: Message,
    val isPendingWrite: Boolean = false,
    val isFromCache: Boolean = false
)

data class MessagesPageSnapshot(
    val items: List<MessageWithMeta> = emptyList(),
    val isFromCache: Boolean = false,
    val hasPendingWrites: Boolean = false,
    val hasMore: Boolean = false
)

class UsernameAlreadyTakenException : IllegalStateException("Username is already taken")
class FriendRequestsDisabledException : IllegalStateException("User is not accepting friend requests")
class UserBlockedException : IllegalStateException("Cannot send request due to block settings")

class VyroRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun requireEmail(): String =
        auth.currentUser?.email?.takeIf { it.isNotBlank() } ?: "user@vyro.app"

    private fun isVerifiedOwnerSession(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(VyroValidation.RESERVED_OWNER_EMAIL, ignoreCase = false) &&
            user.isEmailVerified
    }

    // --- Email Verification Helpers (Real FirebaseUser API) ---

    suspend fun reloadAndCheckEmailVerified(): Result<Boolean> {
        return try {
            val user = auth.currentUser ?: return Result.success(false)
            user.reload().await()
            Result.success(user.isEmailVerified)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendVerificationEmail(): Result<Unit> {
        return try {
            val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
            if (user.isEmailVerified) return Result.success(Unit)
            user.sendEmailVerification().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Real-Time Streams ---

    fun observeMyAccount(uid: String): Flow<UserAccount?> = flow {
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(UserAccount::class.java, estimate) else null
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeFriends(uid: String): Flow<List<FriendEntry>> = flow {
        val path = "users/$uid/friends"
        emitAll(
            db.collection("users").document(uid).collection("friends")
                .snapshots()
                .map { snap ->
                    snap.toObjects(FriendEntry::class.java, estimate)
                        .sortedBy { it.displayName.lowercase() }
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeBlocked(uid: String): Flow<List<BlockedUser>> = flow {
        val path = "users/$uid/blocked"
        emitAll(
            db.collection("users").document(uid).collection("blocked")
                .snapshots()
                .map { snap ->
                    snap.toObjects(BlockedUser::class.java, estimate)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeNotifications(uid: String): Flow<List<VyroNotification>> = flow {
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(VyroNotification::class.java, estimate)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun fetchPublicProfile(targetUid: String): Result<PublicProfile?> {
        val path = "public_profiles/$targetUid"
        return try {
            requireUserId()
            val snap = db.collection("public_profiles").document(targetUid).get().await()
            if (!snap.exists()) Result.success(null)
            else Result.success(snap.toObject(PublicProfile::class.java, estimate))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/notifications/$notificationId"
        return try {
            db.collection("users").document(uid).collection("notifications")
                .document(notificationId)
                .update("read", true)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(unread: List<VyroNotification>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val targets = unread.filter { !it.read && it.id.isNotBlank() }.take(30)
        if (targets.isEmpty()) return Result.success(Unit)
        return try {
            val batch = db.batch()
            targets.forEach { n ->
                batch.update(
                    db.collection("users").document(uid).collection("notifications").document(n.id),
                    mapOf("read" to true)
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid/notifications")
            Result.failure(e)
        }
    }

    fun observeFriendRequests(uid: String): Flow<List<FriendRequest>> = flow {
        val path = "friend_requests"
        emitAll(
            db.collection("friend_requests")
                .whereArrayContains("participants", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FriendRequest::class.java, estimate)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeConversations(uid: String): Flow<List<Conversation>> = flow {
        val path = "conversations"
        emitAll(
            db.collection("conversations")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Conversation::class.java, estimate)
                        .sortedByDescending { it.lastMessageAt ?: it.updatedAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observePublicProfile(targetUid: String): Flow<PublicProfile?> = flow {
        val path = "public_profiles/$targetUid"
        emitAll(
            db.collection("public_profiles").document(targetUid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(PublicProfile::class.java, estimate) else null
                }
                .catch { error ->
                    logStreamErrorIfActive(auth.currentUser?.uid ?: "", error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeConversation(uid: String, conversationId: String): Flow<Conversation?> = flow {
        val path = "conversations/$conversationId"
        emitAll(
            db.collection("conversations").document(conversationId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) snap.toObject(Conversation::class.java, estimate) else null
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.GET, path)
                    throw error
                }
        )
    }

    fun observeMessages(uid: String, conversationId: String): Flow<List<Message>> =
        observeMessagesPaged(uid, conversationId, limitCount = 50L).map { page ->
            page.items.map { it.message }
        }

    fun observeMessagesPaged(
        uid: String,
        conversationId: String,
        limitCount: Long
    ): Flow<MessagesPageSnapshot> = flow {
        val path = "conversations/$conversationId/messages"
        val safeLimit = limitCount.coerceIn(10L, 300L)
        emitAll(
            db.collection("conversations").document(conversationId).collection("messages")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(safeLimit)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snap ->
                    val docs = snap.documents
                    val mapped = docs.mapNotNull { doc ->
                        val msg = doc.toObject(Message::class.java, estimate) ?: return@mapNotNull null
                        MessageWithMeta(
                            message = msg,
                            isPendingWrite = doc.metadata.hasPendingWrites(),
                            isFromCache = doc.metadata.isFromCache
                        )
                    }.sortedBy { it.message.createdAt ?: Timestamp(Long.MAX_VALUE / 2000L, 0) }
                    MessagesPageSnapshot(
                        items = mapped,
                        isFromCache = snap.metadata.isFromCache,
                        hasPendingWrites = snap.metadata.hasPendingWrites(),
                        hasMore = docs.size >= safeLimit.toInt()
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeConversationMediaItems(uid: String, conversationId: String): Flow<List<MediaItem>> = flow {
        val path = "conversations/$conversationId/media_items"
        emitAll(
            db.collection("conversations").document(conversationId)
                .collection("media_items")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(60)
                .snapshots()
                .map { snap -> snap.toObjects(MediaItem::class.java, estimate) }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createMediaItemMetadata(
        conversationId: String,
        peerUid: String,
        mediaId: String,
        mediaType: MessageType,
        fileName: String,
        mimeType: String,
        sizeBytes: Long,
        sha256Hash: String,
        width: Int? = null,
        height: Int? = null,
        durationSec: Long? = null,
        thumbnailDataUrl: String? = null,
        storageProvider: MediaStorageProviderType = MediaStorageProviderType.UNCONFIGURED,
        storagePath: String? = null,
        uploadStatus: MediaUploadStatus = MediaUploadStatus.LOCAL_ONLY
    ): Result<String> {
        val path = "conversations/$conversationId/media_items/$mediaId"
        return try {
            val uid = requireUserId()
            val payload = mutableMapOf<String, Any>(
                "ownerUid" to uid,
                "conversationId" to conversationId,
                "participantUids" to listOf(uid, peerUid).sorted(),
                "mediaType" to mediaType.name,
                "fileName" to fileName.take(160),
                "mimeType" to mimeType.take(120),
                "sizeBytes" to sizeBytes,
                "sha256Hash" to sha256Hash,
                "storageProvider" to storageProvider.name,
                "uploadStatus" to uploadStatus.name,
                "refCount" to 1L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            width?.let { payload["width"] = it }
            height?.let { payload["height"] = it }
            durationSec?.let { payload["durationSec"] = it }
            thumbnailDataUrl?.takeIf { it.length <= 30_000 }?.let { payload["thumbnailDataUrl"] = it }
            storagePath?.take(300)?.let { payload["storagePath"] = it }

            db.collection("conversations").document(conversationId)
                .collection("media_items").document(mediaId)
                .set(payload)
                .await()
            Result.success(mediaId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun safeDeleteMediaItem(conversationId: String, mediaId: String): Result<Boolean> {
        val path = "conversations/$conversationId/media_items/$mediaId"
        return try {
            requireUserId()
            val ref = db.collection("conversations").document(conversationId)
                .collection("media_items").document(mediaId)
            val snap = ref.get().await()
            if (!snap.exists()) return Result.success(false)
            val refs = snap.getLong("refCount") ?: 1L
            if (refs > 1L) {
                ref.update(
                    mapOf(
                        "refCount" to refs - 1L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(false) // Shared elsewhere; decremented only
            } else {
                ref.delete().await()
                Result.success(true)  // Safe to delete binary blob too
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeStatuses(uid: String): Flow<List<StatusPost>> = flow {
        val path = "statuses"
        emitAll(
            db.collection("statuses")
                .whereArrayContains("visibleToUids", uid)
                .snapshots()
                .map { snap ->
                    val nowMs = System.currentTimeMillis()
                    snap.toObjects(StatusPost::class.java, estimate)
                        .filter { !VyroValidation.isStatusExpired(it.createdAt, it.expiresAt, nowMs) }
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeStatusViewers(ownerUid: String, statusId: String): Flow<List<StatusViewer>> = flow {
        val path = "statuses/$statusId/viewers"
        emitAll(
            db.collection("statuses").document(statusId).collection("viewers")
                .orderBy("viewedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StatusViewer::class.java, estimate)
                        .filter { it.viewerUid != ownerUid }
                }
                .catch { error ->
                    logStreamErrorIfActive(ownerUid, error, OperationType.LIST, path)
                    emit(emptyList())
                }
        )
    }

    fun observeCalls(uid: String): Flow<List<CallLog>> = flow {
        val path = "calls"
        emitAll(
            db.collection("calls")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CallLog::class.java, estimate)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    fun observeDiscoverableUsers(uid: String): Flow<List<UsernameEntry>> = flow {
        val path = "usernames"
        emitAll(
            db.collection("usernames")
                .whereEqualTo("friendRequestPrivacy", FriendRequestPrivacy.EVERYONE.name)
                .limit(20)
                .snapshots()
                .map { snap ->
                    snap.toObjects(UsernameEntry::class.java, estimate)
                        .filter { it.uid != uid }
                        .sortedBy { it.username }
                }
                .catch { error ->
                    logStreamErrorIfActive(uid, error, OperationType.LIST, path)
                    throw error
                }
        )
    }

    // --- Profile, Unique @Username & RBAC Account Creation ---

    suspend fun isUsernameAvailable(rawUsername: String): Result<Boolean> {
        val clean = VyroValidation.normalizeUsername(rawUsername)
        if (!VyroValidation.isValidUsername(clean)) return Result.success(false)
        val path = "usernames/$clean"
        return try {
            val uid = requireUserId()
            val snap = db.collection("usernames").document(clean).get().await()
            val available = !snap.exists() || snap.getString("uid") == uid
            Result.success(available)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun findByExactUsername(rawUsername: String): Result<UsernameEntry?> {
        val clean = VyroValidation.normalizeUsername(rawUsername)
        if (!VyroValidation.isValidUsername(clean)) {
            return Result.failure(IllegalArgumentException("Invalid @username format"))
        }
        val path = "usernames/$clean"
        return try {
            requireUserId()
            val snap = db.collection("usernames").document(clean).get().await()
            if (!snap.exists()) {
                Result.success(null)
            } else {
                Result.success(snap.toObject(UsernameEntry::class.java, estimate))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun createAccountProfile(
        displayName: String,
        rawUsername: String,
        bio: String,
        avatarColor: String,
        photoDataUrl: String?,
        termsAccepted: Boolean,
        language: String,
        themeMode: ThemeMode
    ): Result<Unit> {
        val cleanName = displayName.trim().take(60)
        val cleanUsername = VyroValidation.normalizeUsername(rawUsername)
        val cleanBio = bio.trim().take(200).ifEmpty { "Available on VYRO" }
        return try {
            val uid = requireUserId()
            require(termsAccepted) { "Terms and Privacy Policy must be accepted" }
            require(cleanName.isNotEmpty()) { "Display name is required" }
            require(VyroValidation.isValidUsername(cleanUsername)) { "Invalid username" }
            val safePhotoData = photoDataUrl?.takeIf { it.length <= VyroValidation.MAX_PHOTO_DATA_URL_LENGTH }
            val email = requireEmail()
            val photoUrl = auth.currentUser?.photoUrl?.toString()?.take(500)
            // Note: server rules enforce role == OWNER ONLY when auth token email is verified magdyelhajj@gmail.com
            val assignedRole = if (isVerifiedOwnerSession()) UserRole.OWNER.name else UserRole.USER.name

            val userRef = db.collection("users").document(uid)
            val publicRef = db.collection("public_profiles").document(uid)
            val usernameRef = db.collection("usernames").document(cleanUsername)
            val roleRef = db.collection("system_roles").document(uid)

            db.runTransaction { tx ->
                val existingUser = tx.get(userRef)
                if (existingUser.exists()) return@runTransaction // Prevent duplicate account creation
                val existingUsername = tx.get(usernameRef)
                if (existingUsername.exists() && existingUsername.getString("uid") != uid) {
                    throw UsernameAlreadyTakenException()
                }
                val userPayload = mapOf(
                    "userId" to uid,
                    "email" to email,
                    "displayName" to cleanName,
                    "username" to cleanUsername,
                    "bio" to cleanBio,
                    "avatarColor" to avatarColor,
                    "photoUrl" to photoUrl,
                    "photoDataUrl" to safePhotoData,
                    "role" to assignedRole,
                    "verified" to false, // Strictly locked; managed by OWNER in Phase 8
                    "accountStatus" to AccountStatus.ACTIVE.name,
                    "termsAccepted" to true,
                    "termsAcceptedAt" to FieldValue.serverTimestamp(),
                    "friendRequestPrivacy" to FriendRequestPrivacy.EVERYONE.name,
                    "onlineVisibility" to OnlineVisibility.EVERYONE.name,
                    "appLanguage" to if (language == "en") "en" else "ar",
                    "themeMode" to themeMode.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }

                val publicPayload = mapOf(
                    "uid" to uid,
                    "username" to cleanUsername,
                    "displayName" to cleanName,
                    "bio" to cleanBio,
                    "avatarColor" to avatarColor,
                    "photoUrl" to photoUrl,
                    "photoDataUrl" to safePhotoData,
                    "verified" to false,
                    "friendRequestPrivacy" to FriendRequestPrivacy.EVERYONE.name,
                    "online" to true,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }

                val usernamePayload = mapOf(
                    "uid" to uid,
                    "username" to cleanUsername,
                    "displayName" to cleanName,
                    "bio" to cleanBio,
                    "avatarColor" to avatarColor,
                    "photoUrl" to photoUrl,
                    "photoDataUrl" to safePhotoData,
                    "verified" to false,
                    "friendRequestPrivacy" to FriendRequestPrivacy.EVERYONE.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }

                tx.set(userRef, userPayload)
                tx.set(publicRef, publicPayload)
                tx.set(usernameRef, usernamePayload)
                if (assignedRole == UserRole.OWNER.name) {
                    val ownerRoleDoc = mapOf(
                        "uid" to uid,
                        "role" to UserRole.OWNER.name,
                        "email" to VyroValidation.RESERVED_OWNER_EMAIL,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                    tx.set(roleRef, ownerRoleDoc)
                    tx.set(db.collection("system_roles").document("primary_owner"), ownerRoleDoc)
                }
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "usernames/$cleanUsername")
            Result.failure(e)
        }
    }

    suspend fun updateProfileDetails(
        currentAccount: UserAccount,
        displayName: String,
        bio: String,
        avatarColor: String,
        photoDataUrl: String? = currentAccount.photoDataUrl
    ): Result<Unit> {
        val cleanName = displayName.trim().take(60)
        val cleanBio = bio.trim().take(200)
        val safePhotoData = photoDataUrl?.takeIf { it.length <= VyroValidation.MAX_PHOTO_DATA_URL_LENGTH }
        return try {
            val uid = requireUserId()
            require(cleanName.isNotEmpty()) { "Display name required" }
            val userUpdates = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "bio" to cleanBio,
                "avatarColor" to avatarColor,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (safePhotoData != null) userUpdates["photoDataUrl"] = safePhotoData

            val batch = db.batch()
            batch.update(db.collection("users").document(uid), userUpdates)
            // Enforce privacy settings when mirroring profile updates to public documents
            val publicUpdates = userUpdates.toMutableMap()
            if (currentAccount.photoVisibilityEnum() == PrivacyVisibility.NOBODY) {
                publicUpdates["photoDataUrl"] = ""
            }
            if (currentAccount.bioVisibilityEnum() == PrivacyVisibility.NOBODY) {
                publicUpdates["bio"] = ""
            }
            batch.update(db.collection("public_profiles").document(uid), publicUpdates)
            batch.update(db.collection("usernames").document(currentAccount.username), publicUpdates)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}")
            Result.failure(e)
        }
    }

    suspend fun changeUsername(
        currentAccount: UserAccount,
        newRawUsername: String
    ): Result<Unit> {
        val newClean = VyroValidation.normalizeUsername(newRawUsername)
        val oldClean = currentAccount.username
        if (!VyroValidation.isValidUsername(newClean)) {
            return Result.failure(IllegalArgumentException("Use 3–24 lowercase letters, numbers, or _"))
        }
        if (newClean == oldClean) return Result.success(Unit)

        return try {
            val uid = requireUserId()
            val newRef = db.collection("usernames").document(newClean)
            val oldRef = db.collection("usernames").document(oldClean)
            val userRef = db.collection("users").document(uid)
            val publicRef = db.collection("public_profiles").document(uid)

            db.runTransaction { tx ->
                val targetSnap = tx.get(newRef)
                if (targetSnap.exists() && targetSnap.getString("uid") != uid) {
                    throw UsernameAlreadyTakenException()
                }
                val newUsernamePayload = mapOf(
                    "uid" to uid,
                    "username" to newClean,
                    "displayName" to currentAccount.displayName,
                    "bio" to currentAccount.bio,
                    "avatarColor" to currentAccount.avatarColor,
                    "photoUrl" to currentAccount.photoUrl,
                    "photoDataUrl" to currentAccount.photoDataUrl,
                    "verified" to currentAccount.verified,
                    "friendRequestPrivacy" to currentAccount.friendRequestPrivacy,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }

                tx.set(newRef, newUsernamePayload)
                if (oldClean.isNotBlank()) tx.delete(oldRef)
                tx.update(
                    userRef,
                    mapOf(
                        "username" to newClean,
                        "usernameChangedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                tx.update(
                    publicRef,
                    mapOf(
                        "username" to newClean,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "usernames/$newClean")
            Result.failure(e)
        }
    }

    suspend fun updateFriendRequestPrivacy(
        currentAccount: UserAccount,
        privacy: FriendRequestPrivacy
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            val updates = mapOf(
                "friendRequestPrivacy" to privacy.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.update(db.collection("users").document(uid), updates)
            batch.update(db.collection("public_profiles").document(uid), updates)
            batch.update(db.collection("usernames").document(currentAccount.username), updates)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}")
            Result.failure(e)
        }
    }

    suspend fun updateLanguageAndTheme(language: String, themeMode: ThemeMode): Result<Unit> {
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).update(
                mapOf(
                    "appLanguage" to if (language == "en") "en" else "ar",
                    "themeMode" to themeMode.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/${auth.currentUser?.uid}")
            Result.failure(e)
        }
    }

    // --- Friend Requests & Friendship Lifecycle ---

    suspend fun sendFriendRequest(
        me: UserAccount,
        target: UsernameEntry
    ): Result<Boolean> {
        val reqId = try {
            VyroValidation.friendRequestId(me.userId, target.uid)
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val path = "friend_requests/$reqId"
        return try {
            val uid = requireUserId()
            check(uid == me.userId) { "Session mismatch" }
            if (target.uid == uid) return Result.failure(IllegalArgumentException("Cannot add yourself"))

            val myBlock = db.collection("users").document(uid)
                .collection("blocked").document(target.uid).get().await()
            if (myBlock.exists()) return Result.failure(UserBlockedException())

            // Mutual request check: if peer already sent a PENDING request to us, accept it atomically!
            val reverseReqId = VyroValidation.friendRequestId(target.uid, uid)
            val reverseSnap = try {
                db.collection("friend_requests").document(reverseReqId).get().await()
            } catch (_: Exception) {
                null
            }
            if (reverseSnap != null && reverseSnap.exists() &&
                reverseSnap.getString("status") == FriendRequestStatus.PENDING.name
            ) {
                val reverseReq = reverseSnap.toObject(FriendRequest::class.java, estimate)
                if (reverseReq != null) {
                    val acceptRes = acceptFriendRequest(me, reverseReq)
                    return acceptRes.map { true } // true = mutually accepted immediately
                }
            }

            if (target.privacyEnum() != FriendRequestPrivacy.EVERYONE) {
                return Result.failure(FriendRequestsDisabledException())
            }

            val reqRef = db.collection("friend_requests").document(reqId)
            val existingSnap = reqRef.get().await()
            val notifId = "fr_in_$reqId"
            val notifRef = db.collection("users").document(target.uid)
                .collection("notifications").document(notifId)
            val batch = db.batch()

            if (existingSnap.exists()) {
                val status = existingSnap.getString("status")
                if (status == FriendRequestStatus.PENDING.name || status == FriendRequestStatus.ACCEPTED.name) {
                    return Result.success(false)
                }
                batch.update(
                    reqRef,
                    mapOf(
                        "status" to FriendRequestStatus.PENDING.name,
                        "fromUsername" to me.username,
                        "fromDisplayName" to me.displayName,
                        "fromAvatarColor" to me.avatarColor,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                val payload = mapOf(
                    "fromUid" to uid,
                    "toUid" to target.uid,
                    "fromUsername" to me.username,
                    "fromDisplayName" to me.displayName,
                    "fromAvatarColor" to me.avatarColor,
                    "toUsername" to target.username,
                    "toDisplayName" to target.displayName,
                    "toAvatarColor" to target.avatarColor,
                    "participants" to listOf(uid, target.uid),
                    "status" to FriendRequestStatus.PENDING.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(reqRef, payload)
                batch.set(
                    notifRef,
                    mapOf(
                        "type" to NotificationType.FRIEND_REQUEST.name,
                        "actorUid" to uid,
                        "actorUsername" to me.username,
                        "actorDisplayName" to me.displayName,
                        "actorAvatarColor" to me.avatarColor,
                        "requestId" to reqId,
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(false)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun acceptFriendRequest(me: UserAccount, request: FriendRequest): Result<Unit> {
        val path = "friend_requests/${request.id}"
        return try {
            val uid = requireUserId()
            check(request.toUid == uid) { "Only the recipient can accept this request" }

            val reqRef = db.collection("friend_requests").document(request.id)
            val currentReqSnap = reqRef.get().await()
            if (!currentReqSnap.exists() ||
                currentReqSnap.getString("status") == FriendRequestStatus.ACCEPTED.name
            ) {
                return Result.success(Unit) // Prevent duplicate accept
            }

            val convId = VyroValidation.conversationId(request.fromUid, uid)
            val convRef = db.collection("conversations").document(convId)
            val convExists = convRef.get().await().exists()

            val peerProfile = try {
                db.collection("public_profiles").document(request.fromUid).get().await()
                    .toObject(PublicProfile::class.java, estimate)
            } catch (_: Exception) {
                null
            }

            val notifRef = db.collection("users").document(request.fromUid)
                .collection("notifications").document("fr_acc_${request.id}")
            val notifExists = try {
                notifRef.get().await().exists()
            } catch (_: Exception) {
                true
            }

            val batch = db.batch()
            batch.update(
                reqRef,
                mapOf(
                    "status" to FriendRequestStatus.ACCEPTED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.set(
                db.collection("users").document(uid).collection("friends").document(request.fromUid),
                mapOf(
                    "friendUid" to request.fromUid,
                    "username" to (peerProfile?.username ?: request.fromUsername),
                    "displayName" to (peerProfile?.displayName ?: request.fromDisplayName),
                    "bio" to (peerProfile?.bio ?: "Available on VYRO"),
                    "avatarColor" to (peerProfile?.avatarColor ?: request.fromAvatarColor),
                    "photoUrl" to peerProfile?.photoUrl,
                    "photoDataUrl" to peerProfile?.photoDataUrl,
                    "conversationId" to convId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
            )

            batch.set(
                db.collection("users").document(request.fromUid).collection("friends").document(uid),
                mapOf(
                    "friendUid" to uid,
                    "username" to me.username,
                    "displayName" to me.displayName,
                    "bio" to me.bio,
                    "avatarColor" to me.avatarColor,
                    "photoUrl" to me.photoUrl,
                    "photoDataUrl" to me.photoDataUrl,
                    "conversationId" to convId,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
            )

            if (!convExists) {
                val sorted = listOf(uid, request.fromUid).sorted()
                batch.set(
                    convRef,
                    mapOf(
                        "participantUids" to sorted,
                        "participantNames" to mapOf(
                            uid to me.displayName,
                            request.fromUid to (peerProfile?.displayName ?: request.fromDisplayName)
                        ),
                        "participantUsernames" to mapOf(
                            uid to me.username,
                            request.fromUid to (peerProfile?.username ?: request.fromUsername)
                        ),
                        "participantColors" to mapOf(
                            uid to me.avatarColor,
                            request.fromUid to (peerProfile?.avatarColor ?: request.fromAvatarColor)
                        ),
                        "lastMessageText" to "",
                        "lastMessageType" to MessageType.TEXT.name,
                        "lastMessageSenderUid" to "",
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "unreadCounts" to mapOf(uid to 0L, request.fromUid to 0L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                // Privacy-safe metadata doc for OWNER dashboard aggregate count ONLY (zero message text/participants)
                batch.set(
                    db.collection("conversation_stats").document(convId),
                    mapOf(
                        "conversationId" to convId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            if (!notifExists) {
                batch.set(
                    notifRef,
                    mapOf(
                        "type" to NotificationType.FRIEND_ACCEPTED.name,
                        "actorUid" to uid,
                        "actorUsername" to me.username,
                        "actorDisplayName" to me.displayName,
                        "actorAvatarColor" to me.avatarColor,
                        "requestId" to request.id,
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun rejectFriendRequest(me: UserAccount, request: FriendRequest): Result<Unit> {
        val path = "friend_requests/${request.id}"
        return try {
            val uid = requireUserId()
            val reqRef = db.collection("friend_requests").document(request.id)
            val notifRef = db.collection("users").document(request.fromUid)
                .collection("notifications").document("fr_rej_${request.id}")
            val notifExists = try {
                notifRef.get().await().exists()
            } catch (_: Exception) {
                true
            }

            val batch = db.batch()
            batch.update(
                reqRef,
                mapOf(
                    "status" to FriendRequestStatus.REJECTED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (!notifExists) {
                batch.set(
                    notifRef,
                    mapOf(
                        "type" to NotificationType.FRIEND_REJECTED.name,
                        "actorUid" to uid,
                        "actorUsername" to me.username,
                        "actorDisplayName" to me.displayName,
                        "actorAvatarColor" to me.avatarColor,
                        "requestId" to request.id,
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun cancelFriendRequest(requestId: String): Result<Unit> {
        val path = "friend_requests/$requestId"
        return try {
            requireUserId()
            db.collection("friend_requests").document(requestId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun removeFriend(friendUid: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/friends/$friendUid"
        return try {
            // Note: deliberately keeps both user accounts and old conversations intact.
            val batch = db.batch()
            batch.delete(db.collection("users").document(uid).collection("friends").document(friendUid))
            batch.delete(db.collection("users").document(friendUid).collection("friends").document(uid))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun blockUser(
        targetUid: String,
        targetUsername: String,
        targetDisplayName: String,
        targetAvatarColor: String,
        reason: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/blocked/$targetUid"
        return try {
            val outReqRef = db.collection("friend_requests").document(VyroValidation.friendRequestId(uid, targetUid))
            val inReqRef = db.collection("friend_requests").document(VyroValidation.friendRequestId(targetUid, uid))
            val outExists = try { outReqRef.get().await().exists() } catch (_: Exception) { false }
            val inExists = try { inReqRef.get().await().exists() } catch (_: Exception) { false }

            val batch = db.batch()
            batch.set(
                db.collection("users").document(uid).collection("blocked").document(targetUid),
                mapOf(
                    "blockedUid" to targetUid,
                    "username" to VyroValidation.normalizeUsername(targetUsername),
                    "displayName" to targetDisplayName.trim().take(60).ifEmpty { targetUsername },
                    "avatarColor" to targetAvatarColor,
                    "reason" to reason?.trim()?.take(200),
                    "createdAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
            )
            batch.delete(db.collection("users").document(uid).collection("friends").document(targetUid))
            batch.delete(db.collection("users").document(targetUid).collection("friends").document(uid))
            if (outExists) batch.delete(outReqRef)
            if (inExists) batch.delete(inReqRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun unblockUser(blockedUid: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/blocked/$blockedUid"
        return try {
            db.collection("users").document(uid).collection("blocked").document(blockedUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun submitReport(
        reportedUid: String,
        reportedUsername: String,
        reason: String,
        details: String? = null
    ): Result<Unit> {
        val path = "reports"
        return try {
            val uid = requireUserId()
            db.collection("reports").document().set(
                mapOf(
                    "reporterUid" to uid,
                    "reportedUid" to reportedUid,
                    "reportedUsername" to VyroValidation.normalizeUsername(reportedUsername),
                    "reason" to reason.trim().take(80).ifEmpty { "Spam" },
                    "details" to details?.trim()?.take(500),
                    "createdAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- Messaging ---

    suspend fun updateMyPresence(online: Boolean, hideOnline: Boolean = false): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            val effectiveOnline = if (hideOnline) false else online
            db.collection("public_profiles").document(uid)
                .update(
                    mapOf(
                        "online" to effectiveOnline,
                        "lastSeenAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateOnlineVisibility(visibility: OnlineVisibility): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val batch = db.batch()
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "onlineVisibility" to visibility.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val publicOnlineUpdate = mutableMapOf<String, Any>(
                "onlineVisibility" to visibility.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (visibility == OnlineVisibility.NOBODY) {
                publicOnlineUpdate["online"] = false
            }
            batch.update(db.collection("public_profiles").document(uid), publicOnlineUpdate)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePrivacySetting(
        currentAccount: UserAccount,
        photoVisibility: PrivacyVisibility = currentAccount.photoVisibilityEnum(),
        bioVisibility: PrivacyVisibility = currentAccount.bioVisibilityEnum(),
        groupAddPrivacy: PrivacyVisibility = currentAccount.groupAddPrivacyEnum(),
        showTypingIndicator: Boolean = currentAccount.showTypingIndicator,
        readReceiptsEnabled: Boolean = currentAccount.readReceiptsEnabled
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val batch = db.batch()
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "photoVisibility" to photoVisibility.name,
                    "bioVisibility" to bioVisibility.name,
                    "groupAddPrivacy" to groupAddPrivacy.name,
                    "showTypingIndicator" to showTypingIndicator,
                    "readReceiptsEnabled" to readReceiptsEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val publicUpdates = mutableMapOf<String, Any>(
                "photoVisibility" to photoVisibility.name,
                "bioVisibility" to bioVisibility.name,
                "groupAddPrivacy" to groupAddPrivacy.name,
                "showTypingIndicator" to showTypingIndicator,
                "readReceiptsEnabled" to readReceiptsEnabled,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            // Enforce NOBODY visibility at data level by clearing public fields
            publicUpdates["photoDataUrl"] = if (photoVisibility == PrivacyVisibility.NOBODY) "" else currentAccount.photoDataUrl.orEmpty()
            publicUpdates["bio"] = if (bioVisibility == PrivacyVisibility.NOBODY) "" else currentAccount.bio
            batch.update(db.collection("public_profiles").document(uid), publicUpdates)
            if (currentAccount.username.isNotBlank()) {
                val usernameUpdates = mutableMapOf<String, Any>(
                    "photoDataUrl" to if (photoVisibility == PrivacyVisibility.NOBODY) "" else currentAccount.photoDataUrl.orEmpty(),
                    "bio" to if (bioVisibility == PrivacyVisibility.NOBODY) "" else currentAccount.bio,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.update(db.collection("usernames").document(currentAccount.username), usernameUpdates)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setTypingStatus(conversationId: String, isTyping: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            val value: Any = if (isTyping) FieldValue.serverTimestamp() else FieldValue.delete()
            db.collection("conversations").document(conversationId)
                .update(
                    mapOf(
                        "typingBy.$uid" to value,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setConversationPinned(conversationId: String, pinned: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            db.collection("conversations").document(conversationId)
                .update(
                    mapOf(
                        "pinnedBy.$uid" to pinned,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId")
            Result.failure(e)
        }
    }

    suspend fun setConversationArchived(conversationId: String, archived: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            db.collection("conversations").document(conversationId)
                .update(
                    mapOf(
                        "archivedBy.$uid" to archived,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId")
            Result.failure(e)
        }
    }

    suspend fun setConversationMuted(conversationId: String, muted: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            db.collection("conversations").document(conversationId)
                .update(
                    mapOf(
                        "mutedBy.$uid" to muted,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId")
            Result.failure(e)
        }
    }

    suspend fun clearConversationHistory(conversationId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return try {
            db.collection("conversations").document(conversationId)
                .update(
                    mapOf(
                        "clearedAt.$uid" to FieldValue.serverTimestamp(),
                        "unreadCounts.$uid" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "conversations/$conversationId")
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        conversationId: String,
        peerUid: String,
        type: MessageType,
        text: String,
        mediaName: String? = null,
        mediaSizeLabel: String? = null,
        voiceDurationSec: Long? = null,
        clientMessageId: String? = null,
        replyToMessageId: String? = null,
        replyToSenderUid: String? = null,
        replyToText: String? = null,
        forwarded: Boolean = false,
        senderAccount: UserAccount? = null,
        createNotification: Boolean = false
    ): Result<String> {
        val path = "conversations/$conversationId/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(2000)
            require(cleanText.isNotEmpty() || !mediaName.isNullOrBlank() || type == MessageType.VOICE) {
                "Empty message"
            }
            val participants = listOf(uid, peerUid).sorted()
            val convRef = db.collection("conversations").document(conversationId)
            val msgId = clientMessageId?.takeIf { it.isNotBlank() } ?: VyroValidation.generateClientMessageId()
            val msgRef = convRef.collection("messages").document(msgId)

            val previewText = when (type) {
                MessageType.TEXT -> cleanText.take(160)
                MessageType.IMAGE -> mediaName?.let { "📷 $it" } ?: "📷 Photo"
                MessageType.VIDEO -> mediaName?.let { "🎬 $it" } ?: "🎬 Video"
                MessageType.FILE -> mediaName?.let { "📎 $it" } ?: "📎 File"
                MessageType.VOICE -> "🎤 ${VyroValidation.formatCallDuration(voiceDurationSec ?: 0L)}"
            }

            val msgPayload = mutableMapOf<String, Any>(
                "senderUid" to uid,
                "participantUids" to participants,
                "type" to type.name,
                "text" to cleanText,
                "delivered" to false,
                "read" to false,
                "edited" to false,
                "deletedForEveryone" to false,
                "pinned" to false,
                "forwarded" to forwarded,
                "createdAt" to FieldValue.serverTimestamp()
            )
            mediaName?.take(160)?.let { msgPayload["mediaName"] = it }
            mediaSizeLabel?.take(40)?.let { msgPayload["mediaSizeLabel"] = it }
            voiceDurationSec?.coerceIn(0L, 3600L)?.let { msgPayload["voiceDurationSec"] = it }
            replyToMessageId?.takeIf { it.isNotBlank() }?.let { msgPayload["replyToMessageId"] = it }
            replyToSenderUid?.takeIf { it.isNotBlank() }?.let { msgPayload["replyToSenderUid"] = it }
            replyToText?.take(200)?.takeIf { it.isNotBlank() }?.let { msgPayload["replyToText"] = it }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(
                convRef,
                mapOf(
                    "lastMessageText" to previewText.take(500),
                    "lastMessageType" to type.name,
                    "lastMessageSenderUid" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "unreadCounts.$peerUid" to FieldValue.increment(1),
                    "typingBy.$uid" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (createNotification && senderAccount != null && type == MessageType.TEXT) {
                val notifRef = db.collection("users").document(peerUid)
                    .collection("notifications").document("msg_$msgId")
                batch.set(
                    notifRef,
                    mapOf(
                        "type" to NotificationType.NEW_MESSAGE.name,
                        "actorUid" to uid,
                        "actorUsername" to senderAccount.username,
                        "actorDisplayName" to senderAccount.displayName,
                        "actorAvatarColor" to senderAccount.avatarColor,
                        "requestId" to msgId,
                        "conversationId" to conversationId,
                        "preview" to previewText.take(100),
                        "read" to false,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(msgId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun editMessage(
        conversationId: String,
        messageId: String,
        newText: String,
        isLatestMessage: Boolean
    ): Result<Unit> {
        val path = "conversations/$conversationId/messages/$messageId"
        return try {
            requireUserId()
            val clean = newText.trim().take(2000)
            require(clean.isNotEmpty()) { "Message text cannot be empty" }
            val convRef = db.collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document(messageId)
            val batch = db.batch()
            batch.update(
                msgRef,
                mapOf(
                    "text" to clean,
                    "edited" to true,
                    "editedAt" to FieldValue.serverTimestamp()
                )
            )
            if (isLatestMessage) {
                batch.update(
                    convRef,
                    mapOf(
                        "lastMessageText" to clean.take(160),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessageForMe(conversationId: String, messageId: String): Result<Unit> {
        val path = "conversations/$conversationId/messages/$messageId"
        return try {
            val uid = requireUserId()
            db.collection("conversations").document(conversationId)
                .collection("messages").document(messageId)
                .update("deletedForUids", FieldValue.arrayUnion(uid))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessageForEveryone(
        conversationId: String,
        messageId: String,
        isLatestMessage: Boolean,
        isPinnedMessage: Boolean
    ): Result<Unit> {
        val path = "conversations/$conversationId/messages/$messageId"
        return try {
            requireUserId()
            val convRef = db.collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document(messageId)
            val batch = db.batch()
            batch.update(
                msgRef,
                mapOf(
                    "text" to "",
                    "deletedForEveryone" to true,
                    "deletedAt" to FieldValue.serverTimestamp(),
                    "pinned" to false
                )
            )
            val convUpdates = mutableMapOf<String, Any>()
            if (isLatestMessage) {
                convUpdates["lastMessageText"] = "🚫"
                convUpdates["updatedAt"] = FieldValue.serverTimestamp()
            }
            if (isPinnedMessage) {
                convUpdates["pinnedMessageId"] = FieldValue.delete()
                convUpdates["pinnedMessageText"] = FieldValue.delete()
                convUpdates["updatedAt"] = FieldValue.serverTimestamp()
            }
            if (convUpdates.isNotEmpty()) batch.update(convRef, convUpdates)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleMessageReaction(
        conversationId: String,
        messageId: String,
        emoji: String,
        currentMyEmoji: String?
    ): Result<Unit> {
        val path = "conversations/$conversationId/messages/$messageId"
        return try {
            val uid = requireUserId()
            val value: Any = if (currentMyEmoji == emoji) FieldValue.delete() else emoji.take(8)
            db.collection("conversations").document(conversationId)
                .collection("messages").document(messageId)
                .update("reactions.$uid", value)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun togglePinMessage(
        conversationId: String,
        message: Message,
        pin: Boolean
    ): Result<Unit> {
        val path = "conversations/$conversationId/messages/${message.id}"
        return try {
            requireUserId()
            val convRef = db.collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document(message.id)
            val batch = db.batch()
            batch.update(msgRef, mapOf("pinned" to pin))
            if (pin) {
                batch.update(
                    convRef,
                    mapOf(
                        "pinnedMessageId" to message.id,
                        "pinnedMessageText" to message.text.take(200),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    convRef,
                    mapOf(
                        "pinnedMessageId" to FieldValue.delete(),
                        "pinnedMessageText" to FieldValue.delete(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markMessagesDelivered(conversationId: String, messages: List<Message>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val targets = messages.filter { it.senderUid != uid && !it.delivered && it.id.isNotBlank() }.take(25)
        if (targets.isEmpty()) return Result.success(Unit)
        return try {
            val batch = db.batch()
            targets.forEach { msg ->
                batch.update(
                    db.collection("conversations").document(conversationId)
                        .collection("messages").document(msg.id),
                    mapOf(
                        "delivered" to true,
                        "deliveredAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun markConversationRead(
        conversationId: String,
        unreadMessages: List<Message>,
        sendReadReceipts: Boolean = true
    ): Result<Unit> {
        val path = "conversations/$conversationId"
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            batch.update(
                db.collection("conversations").document(conversationId),
                mapOf(
                    "unreadCounts.$uid" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (sendReadReceipts) {
                unreadMessages
                    .filter { it.senderUid != uid && (!it.read || !it.delivered) && it.id.isNotBlank() }
                    .take(25)
                    .forEach { msg ->
                        val updates = mutableMapOf<String, Any>(
                            "read" to true,
                            "readAt" to FieldValue.serverTimestamp()
                        )
                        if (!msg.delivered) {
                            updates["delivered"] = true
                            updates["deliveredAt"] = FieldValue.serverTimestamp()
                        }
                        batch.update(
                            db.collection("conversations").document(conversationId)
                                .collection("messages").document(msg.id),
                            updates
                        )
                    }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Statuses (Phase 6 Enhanced) ---

    suspend fun postStatus(
        me: UserAccount,
        friendUids: List<String>,
        caption: String,
        backgroundColor: String,
        gradientEndColor: String? = null,
        fontStyle: StatusFontStyle = StatusFontStyle.DEFAULT,
        privacyMode: StatusPrivacyMode = StatusPrivacyMode.CONTACTS,
        selectedFriendUids: Set<String> = emptySet(),
        blockedUids: Set<String> = emptySet()
    ): Result<Unit> {
        val path = "statuses"
        return try {
            val uid = requireUserId()
            val clean = caption.trim().take(300)
            require(clean.isNotEmpty()) { "Status caption cannot be empty" }
            val eligibleFriends = friendUids.filter { it != uid && it !in blockedUids }.distinct()
            val scopedFriends = when (privacyMode) {
                StatusPrivacyMode.CONTACTS -> eligibleFriends
                StatusPrivacyMode.CONTACTS_EXCEPT -> eligibleFriends.filter { it !in selectedFriendUids }
                StatusPrivacyMode.ONLY_SHARE_WITH -> eligibleFriends.filter { it in selectedFriendUids }
            }
            val visible = (listOf(uid) + scopedFriends).distinct().take(100)
            val expiresAt = Timestamp(java.util.Date(System.currentTimeMillis() + VyroValidation.STATUS_TTL_MS))
            val payload = mutableMapOf<String, Any>(
                "ownerUid" to uid,
                "ownerUsername" to me.username,
                "ownerDisplayName" to me.displayName,
                "ownerAvatarColor" to me.avatarColor,
                "caption" to clean,
                "backgroundColor" to backgroundColor,
                "fontStyle" to fontStyle.name,
                "privacyMode" to privacyMode.name,
                "mediaKind" to "TEXT",
                "visibleToUids" to visible,
                "viewerUids" to listOf(uid),
                "expiresAt" to expiresAt,
                "createdAt" to FieldValue.serverTimestamp()
            )
            gradientEndColor?.takeIf { it.matches(Regex("^#[0-9A-Fa-f]{6}$")) }?.let {
                payload["gradientEndColor"] = it
            }
            db.collection("statuses").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markStatusViewed(statusId: String, viewer: UserAccount? = null): Result<Unit> {
        val path = "statuses/$statusId"
        return try {
            val uid = requireUserId()
            val statusRef = db.collection("statuses").document(statusId)
            val batch = db.batch()
            batch.update(statusRef, "viewerUids", FieldValue.arrayUnion(uid))
            if (viewer != null && viewer.userId == uid) {
                batch.set(
                    statusRef.collection("viewers").document(uid),
                    mapOf(
                        "viewerUid" to uid,
                        "displayName" to viewer.displayName.take(60).ifBlank { viewer.username },
                        "username" to VyroValidation.normalizeUsername(viewer.username),
                        "avatarColor" to viewer.avatarColor,
                        "viewedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStatus(statusId: String): Result<Unit> {
        val path = "statuses/$statusId"
        return try {
            requireUserId()
            db.collection("statuses").document(statusId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun cleanupExpiredMyStatuses(uid: String): Result<Int> {
        return try {
            val snap = db.collection("statuses")
                .whereArrayContains("visibleToUids", uid)
                .get()
                .await()
            val nowMs = System.currentTimeMillis()
            val expiredMine = snap.documents.filter { doc ->
                val owner = doc.getString("ownerUid")
                val created = doc.getTimestamp("createdAt")
                val expires = doc.getTimestamp("expiresAt")
                owner == uid && VyroValidation.isStatusExpired(created, expires, nowMs)
            }.take(20)
            if (expiredMine.isEmpty()) return Result.success(0)
            val batch = db.batch()
            expiredMine.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(expiredMine.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // --- Call Logs ---

    suspend fun startCallLog(
        me: UserAccount,
        peerUid: String,
        peerDisplayName: String,
        peerUsername: String,
        peerAvatarColor: String,
        type: CallType
    ): Result<String> {
        val path = "calls"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("calls").document()
            docRef.set(
                mapOf(
                    "callerUid" to uid,
                    "calleeUid" to peerUid,
                    "participantUids" to listOf(uid, peerUid).sorted(),
                    "callerDisplayName" to me.displayName,
                    "callerUsername" to me.username,
                    "callerAvatarColor" to me.avatarColor,
                    "peerDisplayName" to peerDisplayName.take(60),
                    "peerUsername" to VyroValidation.normalizeUsername(peerUsername),
                    "peerAvatarColor" to peerAvatarColor,
                    "type" to type.name,
                    "status" to CallStatus.OUTGOING.name,
                    "durationSec" to 0L,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun completeCallLog(callId: String, durationSec: Long): Result<Unit> {
        val path = "calls/$callId"
        return try {
            requireUserId()
            val status = if (durationSec >= 2L) CallStatus.COMPLETED else CallStatus.MISSED
            db.collection("calls").document(callId).update(
                mapOf(
                    "status" to status.name,
                    "durationSec" to durationSec.coerceIn(0L, 86400L)
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfActive(
        uid: String,
        error: Throwable,
        operationType: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val toLog = firestoreError ?: error
        if (auth.currentUser?.uid == uid) {
            handleFirestoreError(toLog, operationType, path)
        }
    }
}
