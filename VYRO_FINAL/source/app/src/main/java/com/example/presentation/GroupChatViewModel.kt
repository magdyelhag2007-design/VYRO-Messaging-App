package com.example.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.unwrapFirestoreError
import com.example.data.repository.GroupMessageWithMeta
import com.example.data.repository.GroupRepository
import com.example.domain.model.FriendEntry
import com.example.domain.model.GroupChat
import com.example.domain.model.GroupMessage
import com.example.domain.model.UserAccount
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class GroupChatViewModel(
    private val groupRepository: GroupRepository,
    val currentUserId: String,
    val groupId: String
) : ViewModel() {

    private val pageLimit = MutableStateFlow(50L)

    val groupState: StateFlow<GroupChat?> = groupRepository.observeGroup(currentUserId, groupId)
        .catch { e ->
            val root = unwrapFirestoreError(e)
            if (root == e && e is CancellationException) throw e
            _errorMessage.value = root.message ?: "Failed to load group"
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val messagesState: StateFlow<List<GroupMessageWithMeta>> = pageLimit
        .flatMapLatest { limit ->
            groupRepository.observeGroupMessagesPaged(currentUserId, groupId, limit)
                .map { page ->
                    _hasMoreMessages.value = page.hasMore
                    _isFromCache.value = page.isFromCache
                    page.items
                }
        }
        .catch { e ->
            val root = unwrapFirestoreError(e)
            if (root == e && e is CancellationException) throw e
            _errorMessage.value = root.message ?: "Failed to load group messages"
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _hasMoreMessages = MutableStateFlow(false)
    val hasMoreMessages = _hasMoreMessages.asStateFlow()

    private val _isFromCache = MutableStateFlow(false)
    val isFromCache = _isFromCache.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage = _errorMessage.asStateFlow()

    private val _infoMessage = MutableStateFlow<String?>(null)
    val infoMessage = _infoMessage.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery = _searchQuery.asStateFlow()

    private val _replyingTo = MutableStateFlow<GroupMessage?>(null)
    val replyingTo = _replyingTo.asStateFlow()

    private val _editingMessage = MutableStateFlow<GroupMessage?>(null)
    val editingMessage = _editingMessage.asStateFlow()

    fun clearError() { _errorMessage.value = null }
    fun clearInfo() { _infoMessage.value = null }
    fun updateSearchQuery(q: String) { _searchQuery.value = q }
    fun loadMoreMessages() { pageLimit.value = (pageLimit.value + 40L).coerceAtMost(250L) }
    fun startReply(msg: GroupMessage) { _editingMessage.value = null; _replyingTo.value = msg }
    fun cancelReply() { _replyingTo.value = null }
    fun startEdit(msg: GroupMessage) { _replyingTo.value = null; _editingMessage.value = msg }
    fun cancelEdit() { _editingMessage.value = null }

    fun sendMessage(sender: UserAccount, text: String) {
        val group = groupState.value ?: return
        val reply = _replyingTo.value
        val editing = _editingMessage.value
        viewModelScope.launch {
            if (editing != null) {
                val isLatest = messagesState.value.lastOrNull()?.message?.id == editing.id
                groupRepository.editGroupMessage(groupId, editing.id, text, isLatest)
                    .onSuccess { _editingMessage.value = null }
                    .onFailure { _errorMessage.value = it.localizedMessage ?: "Edit failed" }
            } else {
                _replyingTo.value = null
                groupRepository.sendGroupMessage(group, sender, text, replyTo = reply)
                    .onFailure { _errorMessage.value = it.localizedMessage ?: "Send failed" }
            }
        }
    }

    fun deleteForMe(messageId: String) {
        viewModelScope.launch {
            groupRepository.deleteGroupMessageForMe(groupId, messageId)
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun deleteForEveryone(message: GroupMessage) {
        val isLatest = messagesState.value.lastOrNull()?.message?.id == message.id
        val isPinned = groupState.value?.pinnedMessageId == message.id
        viewModelScope.launch {
            groupRepository.deleteGroupMessageForEveryone(groupId, message.id, isLatest, isPinned)
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun toggleReaction(message: GroupMessage, emoji: String) {
        viewModelScope.launch {
            groupRepository.toggleReaction(groupId, message.id, emoji, message.reactions[currentUserId])
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Reaction failed" }
        }
    }

    fun togglePin(message: GroupMessage, pin: Boolean) {
        viewModelScope.launch {
            groupRepository.togglePinMessage(groupId, message, pin)
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Pin failed" }
        }
    }

    fun markVisibleAsRead(messages: List<GroupMessage>) {
        val group = groupState.value ?: return
        val hasUnreadCount = group.unreadFor(currentUserId) > 0
        val hasUnreadMsgs = messages.any { !it.isSystem() && it.senderUid != currentUserId && currentUserId !in it.readByUids }
        if (!hasUnreadCount && !hasUnreadMsgs) return
        viewModelScope.launch {
            groupRepository.markGroupRead(groupId, messages)
        }
    }

    fun setPinned(pinned: Boolean) {
        viewModelScope.launch { groupRepository.setGroupPreference(groupId, "pinnedBy", pinned) }
    }

    fun setArchived(archived: Boolean) {
        viewModelScope.launch { groupRepository.setGroupPreference(groupId, "archivedBy", archived) }
    }

    fun setMuted(muted: Boolean) {
        viewModelScope.launch { groupRepository.setGroupPreference(groupId, "mutedBy", muted) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            groupRepository.clearGroupHistory(groupId)
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Clear failed" }
        }
    }

    fun updateInfo(
        actor: UserAccount,
        newName: String,
        newDesc: String,
        newColor: String,
        newPhotoDataUrl: String?,
        systemText: String,
        isArabic: Boolean
    ) {
        val group = groupState.value ?: return
        viewModelScope.launch {
            groupRepository.updateGroupInfo(group, actor, newName, newDesc, newColor, newPhotoDataUrl, systemText)
                .onSuccess { _infoMessage.value = if (isArabic) "تم تحديث معلومات المجموعة" else "Group info updated" }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Update failed" }
        }
    }

    fun addMembers(actor: UserAccount, friends: List<FriendEntry>, systemText: String, isArabic: Boolean) {
        val group = groupState.value ?: return
        viewModelScope.launch {
            groupRepository.addMembers(group, actor, friends, systemText)
                .onSuccess { _infoMessage.value = if (isArabic) "تمت إضافة الأعضاء" else "Members added" }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Failed to add members" }
        }
    }

    fun removeMember(actor: UserAccount, targetUid: String, systemText: String, isArabic: Boolean) {
        val group = groupState.value ?: return
        viewModelScope.launch {
            groupRepository.removeMember(group, actor, targetUid, systemText)
                .onSuccess { _infoMessage.value = if (isArabic) "تمت إزالة العضو" else "Member removed" }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Failed to remove member" }
        }
    }

    fun leaveGroup(me: UserAccount, systemText: String, onLeft: () -> Unit) {
        val group = groupState.value ?: return
        viewModelScope.launch {
            groupRepository.leaveGroup(group, me, systemText)
                .onSuccess { onLeft() }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Cannot leave group" }
        }
    }

    fun setMemberAdminRole(actor: UserAccount, targetUid: String, promote: Boolean, systemText: String) {
        val group = groupState.value ?: return
        viewModelScope.launch {
            groupRepository.setMemberAdminRole(group, actor, targetUid, promote, systemText)
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Role update failed" }
        }
    }

    fun transferOwnership(actor: UserAccount, newCreatorUid: String, systemText: String, isArabic: Boolean) {
        val group = groupState.value ?: return
        viewModelScope.launch {
            groupRepository.transferOwnership(group, actor, newCreatorUid, systemText)
                .onSuccess { _infoMessage.value = if (isArabic) "تم نقل ملكية المجموعة" else "Ownership transferred" }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Transfer failed" }
        }
    }

    fun updatePermissions(onlyAdminsEditInfo: Boolean, onlyAdminsSendMessages: Boolean) {
        viewModelScope.launch {
            groupRepository.updateGroupPermissions(groupId, onlyAdminsEditInfo, onlyAdminsSendMessages)
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Permission update failed" }
        }
    }

    fun regenerateInviteCode(isArabic: Boolean) {
        val group = groupState.value ?: return
        viewModelScope.launch {
            groupRepository.regenerateInviteCode(group, enabled = true)
                .onSuccess { _infoMessage.value = if (isArabic) "تم تجديد رمز الدعوة" else "Invite code regenerated" }
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Could not regenerate code" }
        }
    }

    fun setInviteEnabled(enabled: Boolean) {
        val group = groupState.value ?: return
        viewModelScope.launch {
            groupRepository.setInviteEnabled(group, enabled)
                .onFailure { _errorMessage.value = it.localizedMessage ?: "Could not update invite setting" }
        }
    }
}
