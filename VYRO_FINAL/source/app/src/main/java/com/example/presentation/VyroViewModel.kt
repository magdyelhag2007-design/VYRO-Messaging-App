package com.example.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.UiState
import com.example.core.unwrapFirestoreError
import com.example.data.repository.FriendRequestsDisabledException
import com.example.data.repository.GroupRepository
import com.example.data.repository.UserBlockedException
import com.example.data.repository.UsernameAlreadyTakenException
import com.example.data.repository.VyroRepository
import com.example.domain.model.BlockedUser
import com.example.domain.model.CallLog
import com.example.domain.model.CallType
import com.example.domain.model.Conversation
import com.example.domain.model.FriendEntry
import com.example.domain.model.FriendRequest
import com.example.domain.model.FriendRequestPrivacy
import com.example.domain.model.GroupChat
import com.example.domain.model.PublicProfile
import com.example.domain.model.StatusFontStyle
import com.example.domain.model.StatusPost
import com.example.domain.model.StatusPrivacyMode
import com.example.domain.model.StatusViewer
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserAccount
import com.example.domain.model.UsernameEntry
import com.example.domain.model.VyroNotification
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UsernameSearchState {
    data object Idle : UsernameSearchState
    data object Searching : UsernameSearchState
    data class Found(val entry: UsernameEntry) : UsernameSearchState
    data object NotFound : UsernameSearchState
    data class Error(val message: String) : UsernameSearchState
}

sealed interface UsernameCheckState {
    data object Idle : UsernameCheckState
    data object Checking : UsernameCheckState
    data object Available : UsernameCheckState
    data object Taken : UsernameCheckState
    data object Invalid : UsernameCheckState
}

class VyroViewModel(
    private val repository: VyroRepository,
    val currentUserId: String,
    val groupRepository: GroupRepository? = null
) : ViewModel() {

    val accountState: StateFlow<UiState<UserAccount?>> = repository.observeMyAccount(currentUserId)
        .map<UserAccount?, UiState<UserAccount?>> { UiState.Success(it) }
        .catch { e -> handleFlowError(e, "Failed to load account") { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val friendsState: StateFlow<UiState<List<FriendEntry>>> = repository.observeFriends(currentUserId)
        .map<List<FriendEntry>, UiState<List<FriendEntry>>> { UiState.Success(it) }
        .catch { e -> handleFlowError(e, "Failed to load friends") { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val blockedState: StateFlow<UiState<List<BlockedUser>>> = repository.observeBlocked(currentUserId)
        .map<List<BlockedUser>, UiState<List<BlockedUser>>> { UiState.Success(it) }
        .catch { e -> handleFlowError(e, "Failed to load blocked users") { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val requestsState: StateFlow<UiState<List<FriendRequest>>> = repository.observeFriendRequests(currentUserId)
        .map<List<FriendRequest>, UiState<List<FriendRequest>>> { UiState.Success(it) }
        .catch { e -> handleFlowError(e, "Failed to load friend requests") { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val conversationsState: StateFlow<UiState<List<Conversation>>> = repository.observeConversations(currentUserId)
        .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
        .catch { e -> handleFlowError(e, "Failed to load chats") { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val statusesState: StateFlow<UiState<List<StatusPost>>> = repository.observeStatuses(currentUserId)
        .map<List<StatusPost>, UiState<List<StatusPost>>> { UiState.Success(it) }
        .catch { e -> handleFlowError(e, "Failed to load statuses") { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val groupsState: StateFlow<UiState<List<GroupChat>>> =
        (groupRepository?.observeGroups(currentUserId) ?: kotlinx.coroutines.flow.flowOf(emptyList()))
            .map<List<GroupChat>, UiState<List<GroupChat>>> { UiState.Success(it) }
            .catch { e -> handleFlowError(e, "Failed to load groups") { emit(it) } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val callsState: StateFlow<UiState<List<CallLog>>> = repository.observeCalls(currentUserId)
        .map<List<CallLog>, UiState<List<CallLog>>> { UiState.Success(it) }
        .catch { e -> handleFlowError(e, "Failed to load calls") { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val discoverableState: StateFlow<UiState<List<UsernameEntry>>> =
        repository.observeDiscoverableUsers(currentUserId)
            .map<List<UsernameEntry>, UiState<List<UsernameEntry>>> { UiState.Success(it) }
            .catch { e -> handleFlowError(e, "Failed to load discoverable users") { emit(it) } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val notificationsState: StateFlow<UiState<List<VyroNotification>>> =
        repository.observeNotifications(currentUserId)
            .map<List<VyroNotification>, UiState<List<VyroNotification>>> { UiState.Success(it) }
            .catch { e -> handleFlowError(e, "Failed to load notifications") { emit(it) } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _publicProfileState = MutableStateFlow<UiState<PublicProfile?>>(UiState.Loading)
    val publicProfileState = _publicProfileState.asStateFlow()

    private val _searchState = MutableStateFlow<UsernameSearchState>(UsernameSearchState.Idle)
    val searchState = _searchState.asStateFlow()

    private val _usernameCheckState = MutableStateFlow<UsernameCheckState>(UsernameCheckState.Idle)
    val usernameCheckState = _usernameCheckState.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage = _actionMessage.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving = _isSaving.asStateFlow()

    private val _emailVerified = MutableStateFlow(false)
    val emailVerified = _emailVerified.asStateFlow()

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun checkUsernameAvailability(raw: String) {
        viewModelScope.launch {
            _usernameCheckState.value = UsernameCheckState.Checking
            val res = repository.isUsernameAvailable(raw)
            _usernameCheckState.value = res.fold(
                onSuccess = { available ->
                    if (available) UsernameCheckState.Available else UsernameCheckState.Taken
                },
                onFailure = { UsernameCheckState.Invalid }
            )
        }
    }

    fun refreshEmailVerification() {
        viewModelScope.launch {
            repository.reloadAndCheckEmailVerified()
                .onSuccess { verified -> _emailVerified.value = verified }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Verification check failed" }
        }
    }

    fun sendVerificationEmail() {
        viewModelScope.launch {
            repository.sendVerificationEmail()
                .onSuccess { _actionMessage.value = "تم إرسال رسالة التحقق إلى بريدك الإلكتروني" }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Could not send verification email" }
        }
    }

    fun createProfile(
        displayName: String,
        username: String,
        bio: String,
        avatarColor: String,
        photoDataUrl: String?,
        termsAccepted: Boolean,
        language: String,
        themeMode: ThemeMode
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.createAccountProfile(
                displayName = displayName,
                rawUsername = username,
                bio = bio,
                avatarColor = avatarColor,
                photoDataUrl = photoDataUrl,
                termsAccepted = termsAccepted,
                language = language,
                themeMode = themeMode
            )
            _isSaving.value = false
            result.onFailure { err ->
                _actionMessage.value = when (err) {
                    is UsernameAlreadyTakenException ->
                        if (language == "ar") "اسم المستخدم محجوز بالفعل، اختر اسمًا آخر." else "This @username is already taken."
                    else -> err.localizedMessage ?: "Failed to create profile"
                }
            }
        }
    }

    fun updateProfile(
        displayName: String,
        bio: String,
        avatarColor: String,
        photoDataUrl: String?
    ) {
        val account = (accountState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateProfileDetails(account, displayName, bio, avatarColor, photoDataUrl)
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = if (account.appLanguage == "ar") "تم تحديث الملف الشخصي" else "Profile updated"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Update failed"
            }
        }
    }

    fun changeUsername(newRawUsername: String, onDone: (Boolean) -> Unit = {}) {
        val account = (accountState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.changeUsername(account, newRawUsername)
            _isSaving.value = false
            result.onSuccess {
                _actionMessage.value = if (account.appLanguage == "ar") "تم تغيير اسم المستخدم بنجاح" else "Username updated"
                _usernameCheckState.value = UsernameCheckState.Idle
                onDone(true)
            }.onFailure { err ->
                _actionMessage.value = when (err) {
                    is UsernameAlreadyTakenException ->
                        if (account.appLanguage == "ar") "اسم المستخدم محجوز مسبقًا" else "This @username is already taken"
                    else -> err.localizedMessage ?: "Could not update username"
                }
                onDone(false)
            }
        }
    }

    fun toggleFriendRequestPrivacy(allow: Boolean) {
        val account = (accountState.value as? UiState.Success)?.data ?: return
        val privacy = if (allow) FriendRequestPrivacy.EVERYONE else FriendRequestPrivacy.NO_ONE
        viewModelScope.launch {
            repository.updateFriendRequestPrivacy(account, privacy).onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not update privacy"
            }
        }
    }

    fun syncPreferencesToCloud(language: String, themeMode: ThemeMode) {
        val account = (accountState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.updateLanguageAndTheme(language, themeMode)
        }
    }

    fun searchByUsername(raw: String) {
        viewModelScope.launch {
            _searchState.value = UsernameSearchState.Searching
            val res = repository.findByExactUsername(raw)
            _searchState.value = res.fold(
                onSuccess = { entry ->
                    if (entry == null) UsernameSearchState.NotFound else UsernameSearchState.Found(entry)
                },
                onFailure = { UsernameSearchState.Error(it.localizedMessage ?: "Search failed") }
            )
        }
    }

    fun clearSearch() {
        _searchState.value = UsernameSearchState.Idle
    }

    fun loadPublicProfile(targetUid: String) {
        viewModelScope.launch {
            _publicProfileState.value = UiState.Loading
            repository.fetchPublicProfile(targetUid)
                .onSuccess { _publicProfileState.value = UiState.Success(it) }
                .onFailure { _publicProfileState.value = UiState.Error(it.localizedMessage ?: "Failed to load profile") }
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch { repository.markNotificationRead(notificationId) }
    }

    fun markAllNotificationsRead(unread: List<VyroNotification>) {
        viewModelScope.launch { repository.markAllNotificationsRead(unread) }
    }

    fun sendFriendRequest(target: UsernameEntry) {
        val account = (accountState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.sendFriendRequest(account, target).onSuccess { mutualAccepted ->
                _actionMessage.value = if (mutualAccepted) {
                    if (account.appLanguage == "ar") "لديكما طلب متبادل! أصبحتما أصدقاء الآن!" else "Mutual request! You are now friends!"
                } else {
                    if (account.appLanguage == "ar") "تم إرسال طلب الصداقة" else "Friend request sent"
                }
            }.onFailure { err ->
                _actionMessage.value = when (err) {
                    is FriendRequestsDisabledException ->
                        if (account.appLanguage == "ar") "هذا المستخدم لا يستقبل طلبات صداقة حاليًا" else "This user is not accepting friend requests"
                    is UserBlockedException ->
                        if (account.appLanguage == "ar") "لا يمكن إرسال طلب لهذا المستخدم" else "Cannot send request to this user"
                    else -> err.localizedMessage ?: "Failed to send request"
                }
            }
        }
    }

    fun acceptRequest(request: FriendRequest) {
        val account = (accountState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.acceptFriendRequest(account, request).onSuccess {
                _actionMessage.value = if (account.appLanguage == "ar") "أصبحتما أصدقاء الآن!" else "You are now friends!"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not accept request"
            }
        }
    }

    fun rejectRequest(request: FriendRequest) {
        val account = (accountState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.rejectFriendRequest(account, request).onSuccess {
                _actionMessage.value = if (account.appLanguage == "ar") "تم رفض الطلب" else "Request rejected"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not reject request"
            }
        }
    }

    fun cancelRequest(requestId: String) {
        viewModelScope.launch {
            repository.cancelFriendRequest(requestId).onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not cancel request"
            }
        }
    }

    fun removeFriend(friendUid: String) {
        viewModelScope.launch {
            repository.removeFriend(friendUid).onSuccess {
                _actionMessage.value = "Friend removed"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not remove friend"
            }
        }
    }

    fun blockUser(targetUid: String, username: String, displayName: String, avatarColor: String) {
        viewModelScope.launch {
            repository.blockUser(targetUid, username, displayName, avatarColor).onSuccess {
                _actionMessage.value = "User blocked"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not block user"
            }
        }
    }

    fun unblockUser(blockedUid: String) {
        viewModelScope.launch {
            repository.unblockUser(blockedUid).onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not unblock user"
            }
        }
    }

    fun reportUser(reportedUid: String, reportedUsername: String, reason: String) {
        viewModelScope.launch {
            repository.submitReport(reportedUid, reportedUsername, reason).onSuccess {
                _actionMessage.value = "Report submitted"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Report failed"
            }
        }
    }

    fun postStatus(
        caption: String,
        bgColor: String,
        gradientEndColor: String? = null,
        fontStyle: StatusFontStyle = StatusFontStyle.DEFAULT,
        privacyMode: StatusPrivacyMode = StatusPrivacyMode.CONTACTS,
        selectedFriendUids: Set<String> = emptySet()
    ) {
        val account = (accountState.value as? UiState.Success)?.data ?: return
        val friends = (friendsState.value as? UiState.Success)?.data.orEmpty()
        val blocked = (blockedState.value as? UiState.Success)?.data.orEmpty().map { it.blockedUid }.toSet()
        viewModelScope.launch {
            repository.postStatus(
                me = account,
                friendUids = friends.map { it.friendUid },
                caption = caption,
                backgroundColor = bgColor,
                gradientEndColor = gradientEndColor,
                fontStyle = fontStyle,
                privacyMode = privacyMode,
                selectedFriendUids = selectedFriendUids,
                blockedUids = blocked
            ).onSuccess {
                _actionMessage.value = if (account.appLanguage == "ar") "تم نشر الحالة" else "Status posted"
            }.onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to post status"
            }
        }
    }

    fun markStatusViewed(statusId: String) {
        val account = (accountState.value as? UiState.Success)?.data
        viewModelScope.launch {
            repository.markStatusViewed(statusId, account)
        }
    }

    fun observeStatusViewers(statusId: String): Flow<List<StatusViewer>> =
        repository.observeStatusViewers(currentUserId, statusId)

    fun deleteStatus(statusId: String, onDeleted: () -> Unit = {}) {
        val isArabic = (accountState.value as? UiState.Success)?.data?.appLanguage == "ar"
        viewModelScope.launch {
            repository.deleteStatus(statusId)
                .onSuccess {
                    _actionMessage.value = if (isArabic) "تم حذف الحالة" else "Status deleted"
                    onDeleted()
                }
                .onFailure {
                    _actionMessage.value = it.localizedMessage ?: "Failed to delete status"
                }
        }
    }

    fun cleanupExpiredStatuses() {
        viewModelScope.launch {
            repository.cleanupExpiredMyStatuses(currentUserId)
        }
    }

    // --- Groups (Phase 6) ---

    fun createGroup(
        name: String,
        description: String,
        avatarColor: String,
        photoDataUrl: String?,
        selectedFriends: List<FriendEntry>,
        systemText: String,
        onCreated: (String) -> Unit
    ) {
        val account = (accountState.value as? UiState.Success)?.data ?: return
        val repo = groupRepository ?: return
        viewModelScope.launch {
            _isSaving.value = true
            repo.createGroup(account, name, description, avatarColor, photoDataUrl, selectedFriends, systemText)
                .onSuccess { groupId -> onCreated(groupId) }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Could not create group" }
            _isSaving.value = false
        }
    }

    fun joinGroupByCode(rawCode: String, systemText: String, onJoined: (String) -> Unit) {
        val account = (accountState.value as? UiState.Success)?.data ?: return
        val repo = groupRepository ?: return
        viewModelScope.launch {
            _isSaving.value = true
            repo.joinGroupByInviteCode(rawCode, account, systemText)
                .onSuccess { groupId -> onJoined(groupId) }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Invalid or revoked invite code" }
            _isSaving.value = false
        }
    }

    fun setGroupPinned(groupId: String, pinned: Boolean) {
        val repo = groupRepository ?: return
        viewModelScope.launch { repo.setGroupPreference(groupId, "pinnedBy", pinned) }
    }

    fun setGroupArchived(groupId: String, archived: Boolean) {
        val repo = groupRepository ?: return
        viewModelScope.launch { repo.setGroupPreference(groupId, "archivedBy", archived) }
    }

    fun setGroupMuted(groupId: String, muted: Boolean) {
        val repo = groupRepository ?: return
        viewModelScope.launch { repo.setGroupPreference(groupId, "mutedBy", muted) }
    }

    fun clearGroupHistory(groupId: String) {
        val repo = groupRepository ?: return
        viewModelScope.launch { repo.clearGroupHistory(groupId) }
    }

    fun startCall(
        peerUid: String,
        peerDisplayName: String,
        peerUsername: String,
        peerAvatarColor: String,
        type: CallType,
        onStarted: (String) -> Unit
    ) {
        val account = (accountState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.startCallLog(account, peerUid, peerDisplayName, peerUsername, peerAvatarColor, type)
                .onSuccess { onStarted(it) }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Could not start call" }
        }
    }

    fun completeCall(callId: String, durationSec: Long) {
        viewModelScope.launch {
            repository.completeCallLog(callId, durationSec)
        }
    }

    fun updatePresence(online: Boolean) {
        val account = (accountState.value as? UiState.Success)?.data
        val hide = account?.onlineVisibility == com.example.domain.model.OnlineVisibility.NOBODY.name
        viewModelScope.launch {
            repository.updateMyPresence(online, hideOnline = hide)
        }
    }

    fun updateOnlineVisibility(visibility: com.example.domain.model.OnlineVisibility) {
        viewModelScope.launch {
            repository.updateOnlineVisibility(visibility)
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Could not update privacy" }
        }
    }

    fun updatePrivacySetting(
        photoVisibility: com.example.domain.model.PrivacyVisibility? = null,
        bioVisibility: com.example.domain.model.PrivacyVisibility? = null,
        groupAddPrivacy: com.example.domain.model.PrivacyVisibility? = null,
        showTypingIndicator: Boolean? = null,
        readReceiptsEnabled: Boolean? = null
    ) {
        val account = (accountState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            repository.updatePrivacySetting(
                currentAccount = account,
                photoVisibility = photoVisibility ?: account.photoVisibilityEnum(),
                bioVisibility = bioVisibility ?: account.bioVisibilityEnum(),
                groupAddPrivacy = groupAddPrivacy ?: account.groupAddPrivacyEnum(),
                showTypingIndicator = showTypingIndicator ?: account.showTypingIndicator,
                readReceiptsEnabled = readReceiptsEnabled ?: account.readReceiptsEnabled
            ).onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not update privacy"
            }
        }
    }

    fun setConversationPinned(conversationId: String, pinned: Boolean) {
        viewModelScope.launch {
            repository.setConversationPinned(conversationId, pinned)
        }
    }

    fun setConversationArchived(conversationId: String, archived: Boolean) {
        viewModelScope.launch {
            repository.setConversationArchived(conversationId, archived)
        }
    }

    fun setConversationMuted(conversationId: String, muted: Boolean) {
        viewModelScope.launch {
            repository.setConversationMuted(conversationId, muted)
        }
    }

    fun clearConversationHistory(conversationId: String) {
        viewModelScope.launch {
            repository.clearConversationHistory(conversationId).onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not clear chat history"
            }
        }
    }

    private suspend fun handleFlowError(
        error: Throwable,
        fallback: String,
        emitError: suspend (UiState.Error) -> Unit
    ) {
        val root = unwrapFirestoreError(error)
        if (root == error && error is CancellationException) throw error
        emitError(UiState.Error(root.message ?: fallback))
    }
}
