package com.example.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.UiState
import com.example.core.VyroValidation
import com.example.core.unwrapFirestoreError
import com.example.data.media.CloudMediaStorageProvider
import com.example.data.media.PreparedMediaDraft
import com.example.data.media.StorageNotConfiguredException
import com.example.data.media.UnconfiguredCloudStorageProvider
import com.example.data.media.VyroMediaEngine
import com.example.data.media.VyroVoicePlayer
import com.example.data.repository.MessagesPageSnapshot
import com.example.data.repository.VyroRepository
import com.example.domain.model.Conversation
import com.example.domain.model.MediaItem
import com.example.domain.model.Message
import com.example.domain.model.MessageType
import com.example.domain.model.PublicProfile
import com.example.domain.model.UserAccount
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FailedOutboundMessage(
    val clientMessageId: String,
    val text: String,
    val replyToMessageId: String? = null,
    val replyToSenderUid: String? = null,
    val replyToText: String? = null,
    val error: String
)

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val repository: VyroRepository,
    val currentUserId: String,
    val conversationId: String,
    val peerUid: String,
    private val cloudStorageProvider: CloudMediaStorageProvider = UnconfiguredCloudStorageProvider()
) : ViewModel() {

    private val _pageLimit = MutableStateFlow(30L)
    val pageLimit: StateFlow<Long> = _pageLimit.asStateFlow()

    val pageState: StateFlow<UiState<MessagesPageSnapshot>> = _pageLimit
        .flatMapLatest { limit -> repository.observeMessagesPaged(currentUserId, conversationId, limit) }
        .map<MessagesPageSnapshot, UiState<MessagesPageSnapshot>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: unwrapFirestoreError(error)).message ?: "Failed to load messages"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val messagesState: StateFlow<UiState<List<Message>>> = pageState
        .map { state ->
            when (state) {
                is UiState.Loading -> UiState.Loading
                is UiState.Error -> UiState.Error(state.message)
                is UiState.Success -> UiState.Success(state.data.items.map { it.message })
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val conversationState: StateFlow<Conversation?> =
        repository.observeConversation(currentUserId, conversationId)
            .catch { emit(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val peerProfileState: StateFlow<PublicProfile?> =
        repository.observePublicProfile(peerUid)
            .catch { emit(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val mediaItemsState: StateFlow<List<MediaItem>> =
        repository.observeConversationMediaItems(currentUserId, conversationId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val isCloudStorageConfigured: Boolean
        get() = cloudStorageProvider.isConfigured

    private val _pendingMediaDraft = MutableStateFlow<PreparedMediaDraft?>(null)
    val pendingMediaDraft: StateFlow<PreparedMediaDraft?> = _pendingMediaDraft.asStateFlow()

    private val _isPreparingMedia = MutableStateFlow(false)
    val isPreparingMedia: StateFlow<Boolean> = _isPreparingMedia.asStateFlow()

    private val _uploadProgress = MutableStateFlow<Float?>(null)
    val uploadProgress: StateFlow<Float?> = _uploadProgress.asStateFlow()

    private val _showStorageGateDialog = MutableStateFlow(false)
    val showStorageGateDialog: StateFlow<Boolean> = _showStorageGateDialog.asStateFlow()

    private var activeUploadJob: Job? = null

    private val _replyTo = MutableStateFlow<Message?>(null)
    val replyTo: StateFlow<Message?> = _replyTo.asStateFlow()

    private val _editingMessage = MutableStateFlow<Message?>(null)
    val editingMessage: StateFlow<Message?> = _editingMessage.asStateFlow()

    private val _failedSends = MutableStateFlow<List<FailedOutboundMessage>>(emptyList())
    val failedSends: StateFlow<List<FailedOutboundMessage>> = _failedSends.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private var typingStopJob: Job? = null
    private var lastTypingSentMs: Long = 0L
    private var isTypingActive: Boolean = false

    fun setPreparingMedia(preparing: Boolean) {
        _isPreparingMedia.value = preparing
    }

    fun setPendingMediaDraft(draft: PreparedMediaDraft?) {
        val old = _pendingMediaDraft.value
        if (old != null && old.localFile.absolutePath != draft?.localFile?.absolutePath) {
            VyroMediaEngine.deleteTempFile(old.localFile)
        }
        _pendingMediaDraft.value = draft
    }

    fun cancelPendingMediaDraft() {
        activeUploadJob?.cancel()
        activeUploadJob = null
        _uploadProgress.value = null
        VyroMediaEngine.deleteTempFile(_pendingMediaDraft.value?.localFile)
        _pendingMediaDraft.value = null
    }

    fun openStorageGateDialog() {
        _showStorageGateDialog.value = true
    }

    fun dismissStorageGateDialog() {
        _showStorageGateDialog.value = false
    }

    /**
     * Attempts real binary upload through the configured CloudMediaStorageProvider.
     * Refuses to fake uploads, send broken links, or stuff large Base64 blobs into Firestore.
     */
    fun attemptUploadDraft(draft: PreparedMediaDraft) {
        if (!cloudStorageProvider.isConfigured) {
            _showStorageGateDialog.value = true
            return
        }
        activeUploadJob?.cancel()
        activeUploadJob = viewModelScope.launch {
            _uploadProgress.value = 0.05f
            val res = cloudStorageProvider.uploadMedia(conversationId, draft) { p ->
                _uploadProgress.value = p
            }
            _uploadProgress.value = null
            res.onFailure { err ->
                if (err is StorageNotConfiguredException) {
                    _showStorageGateDialog.value = true
                } else {
                    _actionMessage.value = err.localizedMessage ?: "Upload failed"
                }
            }
        }
    }

    fun postActionError(msg: String) {
        _actionMessage.value = msg
    }

    fun safeDeleteMediaItem(mediaId: String) {
        viewModelScope.launch {
            repository.safeDeleteMediaItem(conversationId, mediaId).onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not remove media item"
            }
        }
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun loadOlderMessages() {
        _pageLimit.update { (it + 30L).coerceAtMost(300L) }
    }

    fun startReply(message: Message) {
        if (message.deletedForEveryone) return
        _editingMessage.value = null
        _replyTo.value = message
    }

    fun cancelReply() {
        _replyTo.value = null
    }

    fun startEdit(message: Message) {
        if (message.senderUid != currentUserId || message.deletedForEveryone || message.typeEnum() != MessageType.TEXT) return
        _replyTo.value = null
        _editingMessage.value = message
    }

    fun cancelEdit() {
        _editingMessage.value = null
    }

    fun onDraftChanged(text: String, sendTyping: Boolean = true) {
        if (!sendTyping || text.isBlank()) {
            stopTypingNow()
            return
        }
        val now = System.currentTimeMillis()
        if (!isTypingActive || now - lastTypingSentMs > 2_500L) {
            isTypingActive = true
            lastTypingSentMs = now
            viewModelScope.launch { repository.setTypingStatus(conversationId, true) }
        }
        typingStopJob?.cancel()
        typingStopJob = viewModelScope.launch {
            delay(4_000L)
            stopTypingNow()
        }
    }

    fun stopTypingNow() {
        typingStopJob?.cancel()
        if (isTypingActive) {
            isTypingActive = false
            viewModelScope.launch { repository.setTypingStatus(conversationId, false) }
        }
    }

    fun sendText(
        text: String,
        senderAccount: UserAccount?,
        peerMutedOrBlocked: Boolean = false,
        existingClientMsgId: String? = null
    ) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val editing = _editingMessage.value
        if (editing != null && existingClientMsgId == null) {
            val isLatest = (messagesState.value as? UiState.Success)?.data?.lastOrNull()?.id == editing.id
            _editingMessage.value = null
            stopTypingNow()
            viewModelScope.launch {
                repository.editMessage(conversationId, editing.id, clean, isLatest).onFailure {
                    _actionMessage.value = it.localizedMessage ?: "Failed to edit message"
                }
            }
            return
        }

        val reply = if (existingClientMsgId == null) _replyTo.value else null
        val clientMsgId = existingClientMsgId ?: VyroValidation.generateClientMessageId()
        _replyTo.value = null
        stopTypingNow()

        val peerMuted = conversationState.value?.isMutedFor(peerUid) == true || peerMutedOrBlocked
        viewModelScope.launch {
            val result = repository.sendMessage(
                conversationId = conversationId,
                peerUid = peerUid,
                type = MessageType.TEXT,
                text = clean,
                clientMessageId = clientMsgId,
                replyToMessageId = reply?.id,
                replyToSenderUid = reply?.senderUid,
                replyToText = reply?.text?.take(200),
                senderAccount = senderAccount,
                createNotification = !peerMuted && senderAccount != null
            )
            result.onSuccess {
                _failedSends.update { list -> list.filterNot { it.clientMessageId == clientMsgId } }
            }.onFailure { err ->
                val failed = FailedOutboundMessage(
                    clientMessageId = clientMsgId,
                    text = clean,
                    replyToMessageId = reply?.id,
                    replyToSenderUid = reply?.senderUid,
                    replyToText = reply?.text?.take(200),
                    error = err.localizedMessage ?: "Failed to send"
                )
                _failedSends.update { list ->
                    (list.filterNot { it.clientMessageId == clientMsgId }) + failed
                }
            }
        }
    }

    fun retryFailed(failed: FailedOutboundMessage, senderAccount: UserAccount?) {
        _failedSends.update { list -> list.filterNot { it.clientMessageId == failed.clientMessageId } }
        viewModelScope.launch {
            val peerMuted = conversationState.value?.isMutedFor(peerUid) == true
            repository.sendMessage(
                conversationId = conversationId,
                peerUid = peerUid,
                type = MessageType.TEXT,
                text = failed.text,
                clientMessageId = failed.clientMessageId,
                replyToMessageId = failed.replyToMessageId,
                replyToSenderUid = failed.replyToSenderUid,
                replyToText = failed.replyToText,
                senderAccount = senderAccount,
                createNotification = !peerMuted && senderAccount != null
            ).onFailure { err ->
                _failedSends.update { list -> list + failed.copy(error = err.localizedMessage ?: "Retry failed") }
            }
        }
    }

    fun dismissFailed(clientMessageId: String) {
        _failedSends.update { list -> list.filterNot { it.clientMessageId == clientMessageId } }
    }

    fun forwardMessageTo(
        targetConversationId: String,
        targetPeerUid: String,
        text: String,
        senderAccount: UserAccount?,
        onDone: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            repository.sendMessage(
                conversationId = targetConversationId,
                peerUid = targetPeerUid,
                type = MessageType.TEXT,
                text = text,
                forwarded = true,
                senderAccount = senderAccount,
                createNotification = senderAccount != null
            ).onSuccess { onDone(true) }
                .onFailure {
                    _actionMessage.value = it.localizedMessage ?: "Forward failed"
                    onDone(false)
                }
        }
    }

    fun sendMediaMetadata(type: MessageType, mediaName: String, sizeLabel: String, caption: String = "") {
        viewModelScope.launch {
            repository.sendMessage(
                conversationId = conversationId,
                peerUid = peerUid,
                type = type,
                text = caption.ifBlank { mediaName },
                mediaName = mediaName,
                mediaSizeLabel = sizeLabel
            ).onFailure {
                _actionMessage.value = it.localizedMessage ?: "Attachment failed"
            }
        }
    }

    fun sendVoiceNote(durationSec: Long) {
        viewModelScope.launch {
            repository.sendMessage(
                conversationId = conversationId,
                peerUid = peerUid,
                type = MessageType.VOICE,
                text = "Voice note",
                voiceDurationSec = durationSec.coerceAtLeast(1L)
            ).onFailure {
                _actionMessage.value = it.localizedMessage ?: "Voice note failed"
            }
        }
    }

    fun deleteForMe(messageId: String) {
        viewModelScope.launch {
            repository.deleteMessageForMe(conversationId, messageId).onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not delete message"
            }
        }
    }

    fun deleteForEveryone(message: Message) {
        val list = (messagesState.value as? UiState.Success)?.data.orEmpty()
        val isLatest = list.lastOrNull()?.id == message.id
        val isPinned = conversationState.value?.pinnedMessageId == message.id
        viewModelScope.launch {
            repository.deleteMessageForEveryone(conversationId, message.id, isLatest, isPinned).onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not delete message"
            }
        }
    }

    fun toggleReaction(message: Message, emoji: String) {
        val currentMyEmoji = message.reactions[currentUserId]
        viewModelScope.launch {
            repository.toggleMessageReaction(conversationId, message.id, emoji, currentMyEmoji).onFailure {
                _actionMessage.value = it.localizedMessage ?: "Reaction failed"
            }
        }
    }

    fun togglePinMessage(message: Message) {
        val currentlyPinned = conversationState.value?.pinnedMessageId == message.id
        viewModelScope.launch {
            repository.togglePinMessage(conversationId, message, !currentlyPinned).onFailure {
                _actionMessage.value = it.localizedMessage ?: "Pin failed"
            }
        }
    }

    fun unpinCurrentMessage() {
        val pinnedId = conversationState.value?.pinnedMessageId ?: return
        val msg = (messagesState.value as? UiState.Success)?.data?.firstOrNull { it.id == pinnedId }
            ?: Message(id = pinnedId)
        viewModelScope.launch {
            repository.togglePinMessage(conversationId, msg, false)
        }
    }

    fun markDelivered(messages: List<Message>) {
        if (messages.none { it.senderUid != currentUserId && !it.delivered }) return
        viewModelScope.launch {
            repository.markMessagesDelivered(conversationId, messages)
        }
    }

    fun markRead(messages: List<Message>, sendReadReceipts: Boolean = true) {
        val hasUnreadBadge = (conversationState.value?.unreadFor(currentUserId) ?: 0) > 0
        val hasUnreadPeerMsgs = sendReadReceipts && messages.any { it.senderUid != currentUserId && (!it.read || !it.delivered) }
        if (!hasUnreadBadge && !hasUnreadPeerMsgs) return
        viewModelScope.launch {
            repository.markConversationRead(conversationId, messages, sendReadReceipts = sendReadReceipts)
        }
    }

    fun setPinned(pinned: Boolean) {
        viewModelScope.launch { repository.setConversationPinned(conversationId, pinned) }
    }

    fun setArchived(archived: Boolean) {
        viewModelScope.launch { repository.setConversationArchived(conversationId, archived) }
    }

    fun setMuted(muted: Boolean) {
        viewModelScope.launch { repository.setConversationMuted(conversationId, muted) }
    }

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearConversationHistory(conversationId).onFailure {
                _actionMessage.value = it.localizedMessage ?: "Could not clear history"
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        activeUploadJob?.cancel()
        VyroMediaEngine.deleteTempFile(_pendingMediaDraft.value?.localFile)
        VyroVoicePlayer.stop()
        stopTypingNow()
    }
}
