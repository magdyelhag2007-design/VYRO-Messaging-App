package com.example.data.repository

import com.example.core.OperationType
import com.example.core.VyroValidation
import com.example.core.handleFirestoreError
import com.example.domain.model.FriendEntry
import com.example.domain.model.GroupChat
import com.example.domain.model.GroupInvite
import com.example.domain.model.GroupMessage
import com.example.domain.model.GroupMessageType
import com.example.domain.model.MessageType
import com.example.domain.model.NotificationType
import com.example.domain.model.UserAccount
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

data class GroupMessageWithMeta(
    val message: GroupMessage,
    val isPendingWrite: Boolean = false
)

data class GroupMessagesPage(
    val items: List<GroupMessageWithMeta> = emptyList(),
    val isFromCache: Boolean = false,
    val hasMore: Boolean = false
)

class GroupRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private val estimate = DocumentSnapshot.ServerTimestampBehavior.ESTIMATE

    private fun requireUid(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google.")

    fun observeGroups(uid: String): Flow<List<GroupChat>> = flow {
        emitAll(
            db.collection("groups")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(GroupChat::class.java, estimate)
                        .sortedByDescending { it.lastMessageAt ?: it.updatedAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logIfActive(uid, error, OperationType.LIST, "groups")
                    throw error
                }
        )
    }

    fun observeGroup(uid: String, groupId: String): Flow<GroupChat?> = flow {
        emitAll(
            db.collection("groups").document(groupId)
                .snapshots()
                .map { snap -> if (snap.exists()) snap.toObject(GroupChat::class.java, estimate) else null }
                .catch { error ->
                    logIfActive(uid, error, OperationType.GET, "groups/$groupId")
                    throw error
                }
        )
    }

    fun observeGroupMessagesPaged(
        uid: String,
        groupId: String,
        limitCount: Long = 50L
    ): Flow<GroupMessagesPage> = flow {
        val safeLimit = limitCount.coerceIn(15L, 250L)
        emitAll(
            db.collection("groups").document(groupId).collection("messages")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(safeLimit)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snap ->
                    val docs = snap.documents
                    val mapped = docs.mapNotNull { doc ->
                        val msg = doc.toObject(GroupMessage::class.java, estimate) ?: return@mapNotNull null
                        GroupMessageWithMeta(
                            message = msg,
                            isPendingWrite = doc.metadata.hasPendingWrites()
                        )
                    }.sortedBy { it.message.createdAt ?: Timestamp(Long.MAX_VALUE / 2000L, 0) }
                    GroupMessagesPage(
                        items = mapped,
                        isFromCache = snap.metadata.isFromCache,
                        hasMore = docs.size >= safeLimit.toInt()
                    )
                }
                .catch { error ->
                    logIfActive(uid, error, OperationType.LIST, "groups/$groupId/messages")
                    throw error
                }
        )
    }

    suspend fun createGroup(
        creator: UserAccount,
        name: String,
        description: String,
        avatarColor: String,
        photoDataUrl: String?,
        selectedFriends: List<FriendEntry>,
        systemText: String
    ): Result<String> {
        return try {
            val uid = requireUid()
            val cleanName = name.trim().take(VyroValidation.MAX_GROUP_NAME_LENGTH)
            val cleanDesc = description.trim().take(VyroValidation.MAX_GROUP_DESCRIPTION_LENGTH)
            require(VyroValidation.isValidGroupName(cleanName)) { "Group name is required" }

            val groupRef = db.collection("groups").document()
            val inviteCode = VyroValidation.generateInviteCode(8)
            val safePhoto = photoDataUrl?.takeIf { it.length <= VyroValidation.MAX_PHOTO_DATA_URL_LENGTH }

            val uniqueFriends = selectedFriends.distinctBy { it.friendUid }.filter { it.friendUid != uid }
            val memberUids = (listOf(uid) + uniqueFriends.map { it.friendUid }).take(VyroValidation.MAX_GROUP_MEMBERS)
            val memberNames = mutableMapOf(uid to creator.displayName)
            val memberUsernames = mutableMapOf(uid to creator.username)
            val memberColors = mutableMapOf(uid to creator.avatarColor)
            val unreadCounts = mutableMapOf(uid to 0L)

            uniqueFriends.forEach { f ->
                if (f.friendUid in memberUids) {
                    memberNames[f.friendUid] = f.displayName.take(60).ifBlank { f.username }
                    memberUsernames[f.friendUid] = VyroValidation.normalizeUsername(f.username)
                    memberColors[f.friendUid] = f.avatarColor
                    unreadCounts[f.friendUid] = 1L
                }
            }

            val groupPayload = mutableMapOf<String, Any>(
                "name" to cleanName,
                "description" to cleanDesc,
                "avatarColor" to avatarColor,
                "creatorUid" to uid,
                "memberUids" to memberUids,
                "adminUids" to listOf(uid),
                "memberNames" to memberNames,
                "memberUsernames" to memberUsernames,
                "memberColors" to memberColors,
                "onlyAdminsEditInfo" to false,
                "onlyAdminsSendMessages" to false,
                "inviteCode" to inviteCode,
                "inviteEnabled" to true,
                "lastMessageText" to systemText.take(160),
                "lastMessageType" to GroupMessageType.SYSTEM.name,
                "lastMessageSenderUid" to uid,
                "lastMessageSenderName" to creator.displayName,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "unreadCounts" to unreadCounts,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (safePhoto != null) groupPayload["photoDataUrl"] = safePhoto

            val inviteRef = db.collection("group_invites").document(inviteCode)
            val sysMsgRef = groupRef.collection("messages").document(VyroValidation.generateClientMessageId())

            val batch = db.batch()
            batch.set(groupRef, groupPayload)
            batch.set(
                inviteRef,
                mapOf(
                    "inviteCode" to inviteCode,
                    "groupId" to groupRef.id,
                    "groupName" to cleanName,
                    "groupAvatarColor" to avatarColor,
                    "createdByUid" to uid,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                sysMsgRef,
                mapOf(
                    "senderUid" to uid,
                    "senderName" to creator.displayName,
                    "senderUsername" to creator.username,
                    "senderAvatarColor" to creator.avatarColor,
                    "type" to GroupMessageType.SYSTEM.name,
                    "systemEvent" to "GROUP_CREATED",
                    "text" to systemText.take(300),
                    "deliveredByUids" to listOf(uid),
                    "readByUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            // Privacy-safe metadata doc for OWNER dashboard aggregate count ONLY
            batch.set(
                db.collection("group_stats").document(groupRef.id),
                mapOf(
                    "groupId" to groupRef.id,
                    "memberCount" to memberUids.size.coerceIn(1, 100),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(groupRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "groups")
            Result.failure(e)
        }
    }

    suspend fun sendGroupMessage(
        group: GroupChat,
        sender: UserAccount,
        text: String,
        replyTo: GroupMessage? = null,
        forwarded: Boolean = false
    ): Result<String> {
        val path = "groups/${group.id}/messages"
        return try {
            val uid = requireUid()
            val clean = text.trim().take(2000)
            require(clean.isNotEmpty()) { "Message text cannot be empty" }
            val msgId = VyroValidation.generateClientMessageId()
            val mentionedUids = VyroValidation.resolveMentionedUids(clean, group.memberUsernames, uid)

            val groupRef = db.collection("groups").document(group.id)
            val msgRef = groupRef.collection("messages").document(msgId)

            val msgPayload = mutableMapOf<String, Any>(
                "senderUid" to uid,
                "senderName" to sender.displayName,
                "senderUsername" to sender.username,
                "senderAvatarColor" to sender.avatarColor,
                "type" to GroupMessageType.TEXT.name,
                "text" to clean,
                "mentionedUids" to mentionedUids,
                "deliveredByUids" to listOf(uid),
                "readByUids" to listOf(uid),
                "edited" to false,
                "deletedForEveryone" to false,
                "pinned" to false,
                "forwarded" to forwarded,
                "createdAt" to FieldValue.serverTimestamp()
            )
            replyTo?.let {
                msgPayload["replyToMessageId"] = it.id
                msgPayload["replyToSenderName"] = it.senderName.take(60)
                msgPayload["replyToText"] = it.text.take(200)
            }

            val groupUpdates = mutableMapOf<String, Any>(
                "lastMessageText" to clean.take(160),
                "lastMessageType" to MessageType.TEXT.name,
                "lastMessageSenderUid" to uid,
                "lastMessageSenderName" to sender.displayName,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            group.memberUids.filter { it != uid }.forEach { memberUid ->
                groupUpdates["unreadCounts.$memberUid"] = FieldValue.increment(1)
            }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(groupRef, groupUpdates)
            // Notify mentioned members (capped at 10 per message)
            mentionedUids.take(10).forEach { targetUid ->
                if (targetUid in group.memberUids && targetUid != uid) {
                    val notifRef = db.collection("users").document(targetUid)
                        .collection("notifications").document("gm_$msgId")
                    batch.set(
                        notifRef,
                        mapOf(
                            "type" to NotificationType.GROUP_MENTION.name,
                            "actorUid" to uid,
                            "actorUsername" to sender.username,
                            "actorDisplayName" to sender.displayName,
                            "actorAvatarColor" to sender.avatarColor,
                            "requestId" to msgId,
                            "conversationId" to group.id,
                            "preview" to "${group.name}: ${clean.take(70)}".take(100),
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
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

    suspend fun editGroupMessage(
        groupId: String,
        messageId: String,
        newText: String,
        isLatest: Boolean
    ): Result<Unit> {
        return try {
            requireUid()
            val clean = newText.trim().take(2000)
            require(clean.isNotEmpty())
            val groupRef = db.collection("groups").document(groupId)
            val batch = db.batch()
            batch.update(
                groupRef.collection("messages").document(messageId),
                mapOf("text" to clean, "edited" to true, "editedAt" to FieldValue.serverTimestamp())
            )
            if (isLatest) {
                batch.update(groupRef, mapOf("lastMessageText" to clean.take(160), "updatedAt" to FieldValue.serverTimestamp()))
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/$groupId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun deleteGroupMessageForMe(groupId: String, messageId: String): Result<Unit> {
        return try {
            val uid = requireUid()
            db.collection("groups").document(groupId).collection("messages").document(messageId)
                .update("deletedForUids", FieldValue.arrayUnion(uid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/$groupId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun deleteGroupMessageForEveryone(
        groupId: String,
        messageId: String,
        isLatest: Boolean,
        isPinned: Boolean
    ): Result<Unit> {
        return try {
            requireUid()
            val groupRef = db.collection("groups").document(groupId)
            val batch = db.batch()
            batch.update(
                groupRef.collection("messages").document(messageId),
                mapOf("text" to "", "deletedForEveryone" to true, "deletedAt" to FieldValue.serverTimestamp(), "pinned" to false)
            )
            val groupUpdates = mutableMapOf<String, Any>()
            if (isLatest) {
                groupUpdates["lastMessageText"] = "🚫"
                groupUpdates["updatedAt"] = FieldValue.serverTimestamp()
            }
            if (isPinned) {
                groupUpdates["pinnedMessageId"] = FieldValue.delete()
                groupUpdates["pinnedMessageText"] = FieldValue.delete()
                groupUpdates["updatedAt"] = FieldValue.serverTimestamp()
            }
            if (groupUpdates.isNotEmpty()) batch.update(groupRef, groupUpdates)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/$groupId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(groupId: String, messageId: String, emoji: String, currentMine: String?): Result<Unit> {
        return try {
            val uid = requireUid()
            val v: Any = if (currentMine == emoji) FieldValue.delete() else emoji.take(8)
            db.collection("groups").document(groupId).collection("messages").document(messageId)
                .update("reactions.$uid", v).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/$groupId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun togglePinMessage(groupId: String, message: GroupMessage, pin: Boolean): Result<Unit> {
        return try {
            requireUid()
            val groupRef = db.collection("groups").document(groupId)
            val batch = db.batch()
            batch.update(groupRef.collection("messages").document(message.id), mapOf("pinned" to pin))
            if (pin) {
                batch.update(
                    groupRef,
                    mapOf(
                        "pinnedMessageId" to message.id,
                        "pinnedMessageText" to message.text.take(200),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.update(
                    groupRef,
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
            handleFirestoreError(e, OperationType.UPDATE, "groups/$groupId/messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun markGroupRead(groupId: String, unreadMessages: List<GroupMessage>): Result<Unit> {
        return try {
            val uid = requireUid()
            val groupRef = db.collection("groups").document(groupId)
            val batch = db.batch()
            batch.update(
                groupRef,
                mapOf("unreadCounts.$uid" to 0L, "updatedAt" to FieldValue.serverTimestamp())
            )
            unreadMessages
                .filter { !it.isSystem() && it.senderUid != uid && uid !in it.readByUids && it.id.isNotBlank() }
                .take(25)
                .forEach { msg ->
                    batch.update(
                        groupRef.collection("messages").document(msg.id),
                        mapOf(
                            "deliveredByUids" to FieldValue.arrayUnion(uid),
                            "readByUids" to FieldValue.arrayUnion(uid)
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

    suspend fun setGroupPreference(groupId: String, field: String, value: Boolean): Result<Unit> {
        require(field in setOf("pinnedBy", "archivedBy", "mutedBy"))
        return try {
            val uid = requireUid()
            db.collection("groups").document(groupId)
                .update(mapOf("$field.$uid" to value, "updatedAt" to FieldValue.serverTimestamp())).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/$groupId")
            Result.failure(e)
        }
    }

    suspend fun clearGroupHistory(groupId: String): Result<Unit> {
        return try {
            val uid = requireUid()
            db.collection("groups").document(groupId)
                .update(
                    mapOf(
                        "clearedAt.$uid" to FieldValue.serverTimestamp(),
                        "unreadCounts.$uid" to 0L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/$groupId")
            Result.failure(e)
        }
    }

    suspend fun updateGroupInfo(
        group: GroupChat,
        actor: UserAccount,
        newName: String,
        newDescription: String,
        newAvatarColor: String,
        newPhotoDataUrl: String?,
        systemText: String
    ): Result<Unit> {
        return try {
            val uid = requireUid()
            val cleanName = newName.trim().take(VyroValidation.MAX_GROUP_NAME_LENGTH)
            val cleanDesc = newDescription.trim().take(VyroValidation.MAX_GROUP_DESCRIPTION_LENGTH)
            require(VyroValidation.isValidGroupName(cleanName))
            val updates = mutableMapOf<String, Any>(
                "name" to cleanName,
                "description" to cleanDesc,
                "avatarColor" to newAvatarColor,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (newPhotoDataUrl != null && newPhotoDataUrl.length <= VyroValidation.MAX_PHOTO_DATA_URL_LENGTH) {
                updates["photoDataUrl"] = newPhotoDataUrl
            }
            val groupRef = db.collection("groups").document(group.id)
            val batch = db.batch()
            batch.update(groupRef, updates)
            batch.set(groupRef.collection("messages").document(VyroValidation.generateClientMessageId()), systemMsgPayload(uid, actor, "INFO_UPDATED", systemText))
            if (group.inviteCode.isNotBlank() && group.inviteEnabled && group.canManageMembers(uid)) {
                batch.update(
                    db.collection("group_invites").document(group.inviteCode),
                    mapOf("groupName" to cleanName, "groupAvatarColor" to newAvatarColor, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/${group.id}")
            Result.failure(e)
        }
    }

    suspend fun addMembers(
        group: GroupChat,
        actor: UserAccount,
        friendsToAdd: List<FriendEntry>,
        systemText: String
    ): Result<Unit> {
        return try {
            val uid = requireUid()
            val newcomers = friendsToAdd.filter { it.friendUid !in group.memberUids }.distinctBy { it.friendUid }
            if (newcomers.isEmpty()) return Result.success(Unit)
            val updatedMembers = (group.memberUids + newcomers.map { it.friendUid }).distinct().take(VyroValidation.MAX_GROUP_MEMBERS)
            val updates = mutableMapOf<String, Any>(
                "memberUids" to updatedMembers,
                "lastMessageText" to systemText.take(160),
                "lastMessageType" to GroupMessageType.SYSTEM.name,
                "lastMessageSenderUid" to uid,
                "lastMessageSenderName" to actor.displayName,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            newcomers.forEach { f ->
                updates["memberNames.${f.friendUid}"] = f.displayName.take(60).ifBlank { f.username }
                updates["memberUsernames.${f.friendUid}"] = VyroValidation.normalizeUsername(f.username)
                updates["memberColors.${f.friendUid}"] = f.avatarColor
                updates["unreadCounts.${f.friendUid}"] = 0L
            }
            val groupRef = db.collection("groups").document(group.id)
            val batch = db.batch()
            batch.update(groupRef, updates)
            batch.set(groupRef.collection("messages").document(VyroValidation.generateClientMessageId()), systemMsgPayload(uid, actor, "MEMBER_ADDED", systemText))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/${group.id}")
            Result.failure(e)
        }
    }

    suspend fun removeMember(
        group: GroupChat,
        actor: UserAccount,
        targetUid: String,
        systemText: String
    ): Result<Unit> {
        return try {
            val uid = requireUid()
            val groupRef = db.collection("groups").document(group.id)
            val batch = db.batch()
            batch.update(
                groupRef,
                mapOf(
                    "memberUids" to group.memberUids.filter { it != targetUid },
                    "adminUids" to group.adminUids.filter { it != targetUid },
                    "memberNames.$targetUid" to FieldValue.delete(),
                    "memberUsernames.$targetUid" to FieldValue.delete(),
                    "memberColors.$targetUid" to FieldValue.delete(),
                    "unreadCounts.$targetUid" to FieldValue.delete(),
                    "lastMessageText" to systemText.take(160),
                    "lastMessageType" to GroupMessageType.SYSTEM.name,
                    "lastMessageSenderUid" to uid,
                    "lastMessageSenderName" to actor.displayName,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(groupRef.collection("messages").document(VyroValidation.generateClientMessageId()), systemMsgPayload(uid, actor, "MEMBER_REMOVED", systemText))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/${group.id}")
            Result.failure(e)
        }
    }

    suspend fun leaveGroup(group: GroupChat, me: UserAccount, systemText: String): Result<Unit> {
        return try {
            val uid = requireUid()
            if (group.isCreator(uid)) return Result.failure(IllegalStateException("Transfer ownership before leaving"))
            val groupRef = db.collection("groups").document(group.id)
            val batch = db.batch()
            // System message first so getAfter/exists passes while user is still departing
            batch.set(groupRef.collection("messages").document(VyroValidation.generateClientMessageId()), systemMsgPayload(uid, me, "MEMBER_LEFT", systemText))
            batch.update(
                groupRef,
                mapOf(
                    "memberUids" to group.memberUids.filter { it != uid },
                    "adminUids" to group.adminUids.filter { it != uid },
                    "memberNames.$uid" to FieldValue.delete(),
                    "memberUsernames.$uid" to FieldValue.delete(),
                    "memberColors.$uid" to FieldValue.delete(),
                    "unreadCounts.$uid" to FieldValue.delete(),
                    "lastMessageText" to systemText.take(160),
                    "lastMessageType" to GroupMessageType.SYSTEM.name,
                    "lastMessageSenderUid" to uid,
                    "lastMessageSenderName" to me.displayName,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/${group.id}")
            Result.failure(e)
        }
    }

    suspend fun setMemberAdminRole(
        group: GroupChat,
        actor: UserAccount,
        targetUid: String,
        promoteToAdmin: Boolean,
        systemText: String
    ): Result<Unit> {
        return try {
            val uid = requireUid()
            val newAdmins = if (promoteToAdmin) (group.adminUids + targetUid).distinct()
            else group.adminUids.filter { it != targetUid || it == group.creatorUid }
            val groupRef = db.collection("groups").document(group.id)
            val batch = db.batch()
            batch.update(groupRef, mapOf("adminUids" to newAdmins, "updatedAt" to FieldValue.serverTimestamp()))
            batch.set(groupRef.collection("messages").document(VyroValidation.generateClientMessageId()), systemMsgPayload(uid, actor, "ROLE_CHANGED", systemText))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/${group.id}")
            Result.failure(e)
        }
    }

    suspend fun transferOwnership(
        group: GroupChat,
        actor: UserAccount,
        newCreatorUid: String,
        systemText: String
    ): Result<Unit> {
        return try {
            val uid = requireUid()
            require(group.isCreator(uid) && newCreatorUid in group.memberUids && newCreatorUid != uid)
            val newAdmins = (group.adminUids + newCreatorUid).distinct()
            val groupRef = db.collection("groups").document(group.id)
            val batch = db.batch()
            batch.update(groupRef, mapOf("creatorUid" to newCreatorUid, "adminUids" to newAdmins, "updatedAt" to FieldValue.serverTimestamp()))
            batch.set(groupRef.collection("messages").document(VyroValidation.generateClientMessageId()), systemMsgPayload(uid, actor, "OWNERSHIP_TRANSFERRED", systemText))
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/${group.id}")
            Result.failure(e)
        }
    }

    suspend fun updateGroupPermissions(
        groupId: String,
        onlyAdminsEditInfo: Boolean,
        onlyAdminsSendMessages: Boolean
    ): Result<Unit> {
        return try {
            requireUid()
            db.collection("groups").document(groupId)
                .update(
                    mapOf(
                        "onlyAdminsEditInfo" to onlyAdminsEditInfo,
                        "onlyAdminsSendMessages" to onlyAdminsSendMessages,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/$groupId")
            Result.failure(e)
        }
    }

    suspend fun regenerateInviteCode(group: GroupChat, enabled: Boolean = true): Result<String> {
        return try {
            val uid = requireUid()
            val newCode = VyroValidation.generateInviteCode(8)
            val batch = db.batch()
            if (group.inviteCode.isNotBlank()) {
                batch.update(
                    db.collection("group_invites").document(group.inviteCode),
                    mapOf("active" to false, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.set(
                db.collection("group_invites").document(newCode),
                mapOf(
                    "inviteCode" to newCode,
                    "groupId" to group.id,
                    "groupName" to group.name,
                    "groupAvatarColor" to group.avatarColor,
                    "createdByUid" to uid,
                    "active" to enabled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("groups").document(group.id),
                mapOf("inviteCode" to newCode, "inviteEnabled" to enabled, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            Result.success(newCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/${group.id}")
            Result.failure(e)
        }
    }

    suspend fun setInviteEnabled(group: GroupChat, enabled: Boolean): Result<Unit> {
        return try {
            requireUid()
            val batch = db.batch()
            batch.update(
                db.collection("groups").document(group.id),
                mapOf("inviteEnabled" to enabled, "updatedAt" to FieldValue.serverTimestamp())
            )
            if (group.inviteCode.isNotBlank()) {
                batch.update(
                    db.collection("group_invites").document(group.inviteCode),
                    mapOf("active" to enabled, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "groups/${group.id}")
            Result.failure(e)
        }
    }

    suspend fun joinGroupByInviteCode(rawCode: String, me: UserAccount, systemText: String): Result<String> {
        val code = VyroValidation.normalizeInviteCode(rawCode)
        if (!VyroValidation.isValidInviteCode(code)) {
            return Result.failure(IllegalArgumentException("Invalid invite code"))
        }
        return try {
            val uid = requireUid()
            val inviteSnap = db.collection("group_invites").document(code).get().await()
            if (!inviteSnap.exists()) return Result.failure(IllegalStateException("Invite code not found"))
            val invite = inviteSnap.toObject(GroupInvite::class.java, estimate)
                ?: return Result.failure(IllegalStateException("Invite invalid"))
            if (!invite.active) return Result.failure(IllegalStateException("Invite link has been revoked"))

            val groupRef = db.collection("groups").document(invite.groupId)
            val groupSnap = groupRef.get().await()
            val group = groupSnap.toObject(GroupChat::class.java, estimate)
                ?: return Result.failure(IllegalStateException("Group unavailable"))
            if (uid in group.memberUids) return Result.success(group.id)

            val batch = db.batch()
            batch.update(
                groupRef,
                mapOf(
                    "memberUids" to (group.memberUids + uid).distinct(),
                    "memberNames.$uid" to me.displayName,
                    "memberUsernames.$uid" to me.username,
                    "memberColors.$uid" to me.avatarColor,
                    "unreadCounts.$uid" to 0L,
                    "lastMessageText" to systemText.take(160),
                    "lastMessageType" to GroupMessageType.SYSTEM.name,
                    "lastMessageSenderUid" to uid,
                    "lastMessageSenderName" to me.displayName,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                groupRef.collection("messages").document(VyroValidation.generateClientMessageId()),
                systemMsgPayload(uid, me, "MEMBER_JOINED_CODE", systemText)
            )
            batch.commit().await()
            Result.success(group.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "group_invites/$code")
            Result.failure(e)
        }
    }

    private fun systemMsgPayload(uid: String, actor: UserAccount, event: String, text: String): Map<String, Any> = mapOf(
        "senderUid" to uid,
        "senderName" to actor.displayName,
        "senderUsername" to actor.username,
        "senderAvatarColor" to actor.avatarColor,
        "type" to GroupMessageType.SYSTEM.name,
        "systemEvent" to event,
        "text" to text.take(300),
        "deliveredByUids" to listOf(uid),
        "readByUids" to listOf(uid),
        "createdAt" to FieldValue.serverTimestamp()
    )

    private fun logIfActive(uid: String, error: Throwable, op: OperationType, path: String) {
        val fsError = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
        if (fsError == null && error is CancellationException) return
        if (auth.currentUser?.uid == uid) handleFirestoreError(fsError ?: error, op, path)
    }
}
