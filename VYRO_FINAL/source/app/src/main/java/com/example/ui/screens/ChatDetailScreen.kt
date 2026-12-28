package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.core.content.ContextCompat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PermMedia
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.MediaValidationError
import com.example.core.UiState
import com.example.core.VyroMediaConfig
import com.example.core.VyroValidation
import com.example.data.media.MediaPrepareOutcome
import com.example.data.media.PreparedMediaDraft
import com.example.data.media.VyroMediaEngine
import com.example.data.media.VyroVoicePlayer
import com.example.data.media.VyroVoiceRecorder
import com.example.data.repository.MessageWithMeta
import com.example.data.repository.MessagesPageSnapshot
import com.example.domain.model.Conversation
import com.example.domain.model.FriendEntry
import com.example.domain.model.MediaItem
import com.example.domain.model.Message
import com.example.domain.model.PublicProfile
import com.example.presentation.FailedOutboundMessage
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.VyroAvatar
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ChatDetailScreen(
    myUid: String,
    peerUid: String,
    peerName: String,
    peerUsername: String,
    peerColor: String,
    isArabic: Boolean,
    isFriend: Boolean,
    isBlockedByMe: Boolean,
    friends: List<FriendEntry>,
    conversation: Conversation?,
    peerProfile: PublicProfile?,
    pageState: UiState<MessagesPageSnapshot>,
    replyTo: Message?,
    editingMessage: Message?,
    failedSends: List<FailedOutboundMessage>,
    mediaItems: List<MediaItem>,
    isCloudStorageConfigured: Boolean,
    isPreparingMedia: Boolean,
    pendingMediaDraft: PreparedMediaDraft?,
    showStorageGateDialog: Boolean,
    onSetPreparingMedia: (Boolean) -> Unit,
    onSetPendingMediaDraft: (PreparedMediaDraft?) -> Unit,
    onCancelPendingMediaDraft: () -> Unit,
    onAttemptUploadDraft: (PreparedMediaDraft) -> Unit,
    onOpenStorageGateDialog: () -> Unit,
    onDismissStorageGateDialog: () -> Unit,
    onBack: () -> Unit,
    onDraftChanged: (String) -> Unit,
    onSendText: (String) -> Unit,
    onCancelReply: () -> Unit,
    onCancelEdit: () -> Unit,
    onRetryFailed: (FailedOutboundMessage) -> Unit,
    onDismissFailed: (String) -> Unit,
    onLoadOlder: () -> Unit,
    onMarkDelivered: (List<Message>) -> Unit,
    onMarkRead: (List<Message>) -> Unit,
    onToggleReaction: (Message, String) -> Unit,
    onStartReply: (Message) -> Unit,
    onStartEdit: (Message) -> Unit,
    onForwardTo: (FriendEntry, String) -> Unit,
    onTogglePinMessage: (Message) -> Unit,
    onUnpinMessage: () -> Unit,
    onDeleteForMe: (String) -> Unit,
    onDeleteForEveryone: (Message) -> Unit,
    onTogglePinChat: (Boolean) -> Unit,
    onToggleMuteChat: (Boolean) -> Unit,
    onToggleArchiveChat: (Boolean) -> Unit,
    onClearHistory: () -> Unit,
    onOpenProfile: () -> Unit,
    onRemoveFriend: () -> Unit,
    onBlockUser: () -> Unit,
    onReportUser: () -> Unit,
    onShowToast: (String) -> Unit,
    onStartVoiceCall: () -> Unit = {},
    onStartVideoCall: () -> Unit = {}
) {
    BackHandler {
        onBack()
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var draft by remember { mutableStateOf("") }
    var menuExpanded by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var activeMatchPos by remember { mutableIntStateOf(0) }

    var selectedMsgForActions by remember { mutableStateOf<MessageWithMeta?>(null) }
    var infoDialogTarget by remember { mutableStateOf<MessageWithMeta?>(null) }
    var forwardTargetText by remember { mutableStateOf<String?>(null) }
    var deleteEveryoneTarget by remember { mutableStateOf<Message?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showAttachSheet by remember { mutableStateOf(false) }
    var showSharedMediaSheet by remember { mutableStateOf(false) }
    var showMicRationale by remember { mutableStateOf(false) }
    var previewVideoFile by remember { mutableStateOf<File?>(null) }
    var previewImageFile by remember { mutableStateOf<File?>(null) }

    // Real voice recorder & single-active player engines with strict release
    val voiceRecorder = remember { VyroVoiceRecorder(context.applicationContext) }
    val recordingState by voiceRecorder.state.collectAsStateWithLifecycle()
    val playbackState by VyroVoicePlayer.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        VyroMediaEngine.cleanupStaleTempFiles(context.applicationContext)
    }
    LaunchedEffect(recordingState.error) {
        recordingState.error?.let {
            onShowToast(it)
            voiceRecorder.clearError()
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            voiceRecorder.release()
            VyroVoicePlayer.stop()
        }
    }

    fun showValidationError(outcome: MediaPrepareOutcome) {
        when (outcome) {
            is MediaPrepareOutcome.Rejected -> {
                val msg = when (outcome.error) {
                    MediaValidationError.EMPTY_FILE -> context.getString(R.string.media_err_empty)
                    MediaValidationError.TOO_LARGE -> context.getString(
                        R.string.media_err_too_large,
                        VyroValidation.formatFileSize(outcome.maxBytes ?: 0L)
                    )
                    MediaValidationError.UNSUPPORTED_TYPE -> context.getString(R.string.media_err_unsupported)
                    MediaValidationError.BLOCKED_EXECUTABLE -> context.getString(R.string.media_err_blocked_exec)
                    MediaValidationError.VIDEO_TOO_LONG -> context.getString(
                        R.string.media_err_video_long,
                        VyroMediaConfig.formatDurationSec(outcome.maxDurationSec ?: VyroMediaConfig.MAX_VIDEO_DURATION_SEC)
                    )
                    MediaValidationError.VOICE_TOO_LONG -> context.getString(
                        R.string.media_err_voice_long,
                        VyroMediaConfig.formatDurationSec(outcome.maxDurationSec ?: VyroMediaConfig.MAX_VOICE_DURATION_SEC)
                    )
                    MediaValidationError.LOW_DISK_SPACE -> context.getString(R.string.media_err_low_disk)
                }
                onShowToast(msg)
            }
            is MediaPrepareOutcome.Failed -> onShowToast(outcome.reason)
            is MediaPrepareOutcome.Success -> onSetPendingMediaDraft(outcome.draft)
        }
    }

    // Zero-permission Android Photo Picker launchers (Google Play Policy compliant)
    val imagePickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                onSetPreparingMedia(true)
                val outcome = VyroMediaEngine.prepareImage(context.applicationContext, uri)
                onSetPreparingMedia(false)
                showValidationError(outcome)
            }
        }
    }
    val videoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                onSetPreparingMedia(true)
                val outcome = VyroMediaEngine.prepareVideo(context.applicationContext, uri)
                onSetPreparingMedia(false)
                showValidationError(outcome)
            }
        }
    }
    val documentPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                onSetPreparingMedia(true)
                val outcome = VyroMediaEngine.prepareDocument(context.applicationContext, uri)
                onSetPreparingMedia(false)
                showValidationError(outcome)
            }
        }
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceRecorder.startRecording()
        } else {
            onShowToast(context.getString(R.string.mic_permission_denied))
        }
    }

    fun triggerVoiceRecording() {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            voiceRecorder.startRecording()
        } else {
            showMicRationale = true
        }
    }

    // Periodic tick to expire stale typing / online indicators honestly
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(5_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    // Sync composer text when entering edit mode
    LaunchedEffect(editingMessage?.id) {
        if (editingMessage != null) {
            draft = editingMessage.text
        }
    }

    val pageData = (pageState as? UiState.Success)?.data
    val clearedCutoffMs = conversation?.clearedTimestampFor(myUid)?.toDate()?.time ?: 0L
    val visibleItems = remember(pageData?.items, myUid, clearedCutoffMs) {
        pageData?.items.orEmpty().filter { meta ->
            val msg = meta.message
            val msgMs = msg.createdAt?.toDate()?.time ?: Long.MAX_VALUE
            !msg.isHiddenFor(myUid) && msgMs >= clearedCutoffMs
        }
    }
    val visibleMessages = remember(visibleItems) { visibleItems.map { it.message } }

    val searchMatchIndices = remember(visibleMessages, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) emptyList()
        else visibleMessages.mapIndexedNotNull { idx, msg ->
            if (!msg.deletedForEveryone && msg.text.lowercase().contains(q)) idx else null
        }
    }
    LaunchedEffect(searchQuery) {
        activeMatchPos = if (searchMatchIndices.isNotEmpty()) searchMatchIndices.lastIndex else 0
    }

    // Scroll to bottom on new incoming/outgoing message (when not searching)
    LaunchedEffect(visibleItems.size) {
        if (visibleItems.isNotEmpty() && searchQuery.isBlank()) {
            listState.animateScrollToItem(visibleItems.lastIndex)
            onMarkDelivered(visibleMessages)
            onMarkRead(visibleMessages)
        }
    }

    val isPinnedChat = conversation?.isPinnedFor(myUid) == true
    val isMutedChat = conversation?.isMutedFor(myUid) == true
    val isArchivedChat = conversation?.isArchivedFor(myUid) == true
    val pinnedId = conversation?.pinnedMessageId
    val pinnedText = conversation?.pinnedMessageText
    val canSeePeerOnline = peerProfile != null && VyroValidation.canSeePrivacyField(peerProfile.onlineVisibility, isFriend)
    val canSeePeerPhoto = peerProfile == null || VyroValidation.canSeePrivacyField(peerProfile.photoVisibility, isFriend)
    val isPeerTyping = (peerProfile?.showTypingIndicator != false) &&
        VyroValidation.isPeerTyping(conversation?.peerTypingTimestamp(myUid), nowMs)
    val isPeerOnline = peerProfile != null && canSeePeerOnline && VyroValidation.isPresenceOnlineFresh(
        online = peerProfile.online,
        lastSeenAt = peerProfile.lastSeenAt,
        nowMs = nowMs
    )
    val resolvedName = peerProfile?.displayName?.takeIf { it.isNotBlank() } ?: peerName
    val resolvedUsername = peerProfile?.username?.takeIf { it.isNotBlank() } ?: peerUsername
    val resolvedColor = peerProfile?.avatarColor?.takeIf { it.isNotBlank() } ?: peerColor
    val resolvedPhoto = if (canSeePeerPhoto) peerProfile?.photoDataUrl else null
    val isVerifiedPeer = peerProfile?.verified == true

    val subtitleText = when {
        isPeerTyping -> stringResource(R.string.typing_indicator)
        canSeePeerOnline -> VyroValidation.formatLastSeen(peerProfile.online, peerProfile.lastSeenAt, isArabic, nowMs)
            .ifBlank { VyroValidation.formatHandle(resolvedUsername) }
        else -> VyroValidation.formatHandle(resolvedUsername)
    }

    fun scrollToMessageId(msgId: String) {
        val idx = visibleMessages.indexOfFirst { it.id == msgId }
        if (idx >= 0) {
            scope.launch { listState.animateScrollToItem(idx) }
        }
    }

    val copiedTextMsg = stringResource(R.string.copied_snackbar)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Top App Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("chat_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.back_cd))
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenProfile)
                        .padding(vertical = 2.dp, horizontal = 4.dp)
                ) {
                    VyroAvatar(
                        displayName = resolvedName,
                        colorHex = resolvedColor,
                        photoDataUrl = resolvedPhoto,
                        size = 42.dp,
                        showOnlineDot = isPeerOnline
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = resolvedName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (isVerifiedPeer) {
                                Spacer(modifier = Modifier.width(4.dp))
                                VerifiedBadge(size = 15.dp)
                            }
                        }
                        Text(
                            text = subtitleText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isPeerTyping || isPeerOnline) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (isFriend && !isBlockedByMe) {
                    IconButton(
                        onClick = onStartVoiceCall,
                        modifier = Modifier.testTag("chat_voice_call_button")
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = stringResource(R.string.voice_call), tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(
                        onClick = onStartVideoCall,
                        modifier = Modifier.testTag("chat_video_call_button")
                    ) {
                        Icon(Icons.Rounded.Videocam, contentDescription = stringResource(R.string.video_call), tint = MaterialTheme.colorScheme.primary)
                    }
                }
                IconButton(
                    onClick = {
                        showSearchBar = !showSearchBar
                        if (!showSearchBar) searchQuery = ""
                    },
                    modifier = Modifier.testTag("chat_search_toggle_button")
                ) {
                    Icon(Icons.Rounded.Search, stringResource(R.string.search_in_chat))
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("chat_more_button")
                    ) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "More")
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.open_profile_label)) },
                            leadingIcon = { Icon(Icons.Rounded.Person, null) },
                            onClick = { menuExpanded = false; onOpenProfile() }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.shared_media_title)) },
                            leadingIcon = { Icon(Icons.Rounded.PermMedia, null) },
                            onClick = { menuExpanded = false; showSharedMediaSheet = true }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(if (isPinnedChat) R.string.unpin_chat else R.string.pin_chat)) },
                            leadingIcon = { Icon(Icons.Rounded.PushPin, null) },
                            onClick = { menuExpanded = false; onTogglePinChat(!isPinnedChat) }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(if (isMutedChat) R.string.unmute_chat else R.string.mute_chat)) },
                            leadingIcon = {
                                Icon(if (isMutedChat) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff, null)
                            },
                            onClick = { menuExpanded = false; onToggleMuteChat(!isMutedChat) }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(if (isArchivedChat) R.string.unarchive_chat else R.string.archive_chat)) },
                            leadingIcon = {
                                Icon(if (isArchivedChat) Icons.Rounded.Unarchive else Icons.Rounded.Archive, null)
                            },
                            onClick = { menuExpanded = false; onToggleArchiveChat(!isArchivedChat) }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.clear_chat)) },
                            leadingIcon = { Icon(Icons.Rounded.DeleteSweep, null) },
                            onClick = { menuExpanded = false; showClearConfirm = true }
                        )
                        HorizontalDivider()
                        if (isFriend) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.remove_friend)) },
                                leadingIcon = { Icon(Icons.Rounded.PersonRemove, null) },
                                onClick = { menuExpanded = false; onRemoveFriend() }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.report_user)) },
                            leadingIcon = { Icon(Icons.Rounded.Flag, null) },
                            onClick = { menuExpanded = false; onReportUser() }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.block_user), color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Rounded.Block, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { menuExpanded = false; onBlockUser() }
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // In-Chat Search Bar
        AnimatedVisibility(visible = showSearchBar) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(stringResource(R.string.search_in_chat_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_in_search_input")
                    )
                    if (searchQuery.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (searchMatchIndices.isEmpty()) "0"
                            else "${activeMatchPos + 1}/${searchMatchIndices.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        IconButton(
                            enabled = searchMatchIndices.isNotEmpty(),
                            onClick = {
                                val next = (activeMatchPos - 1 + searchMatchIndices.size) % searchMatchIndices.size
                                activeMatchPos = next
                                scope.launch { listState.animateScrollToItem(searchMatchIndices[next]) }
                            }
                        ) {
                            Icon(Icons.Rounded.KeyboardArrowUp, "Previous match")
                        }
                        IconButton(
                            enabled = searchMatchIndices.isNotEmpty(),
                            onClick = {
                                val next = (activeMatchPos + 1) % searchMatchIndices.size
                                activeMatchPos = next
                                scope.launch { listState.animateScrollToItem(searchMatchIndices[next]) }
                            }
                        ) {
                            Icon(Icons.Rounded.KeyboardArrowDown, "Next match")
                        }
                    }
                    IconButton(onClick = { showSearchBar = false; searchQuery = "" }) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.cancel))
                    }
                }
            }
        }

        // Pinned message banner
        if (!pinnedId.isNullOrBlank() && !pinnedText.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { scrollToMessageId(pinnedId) }
                    .testTag("pinned_message_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.PushPin, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.pinned_message_label),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = pinnedText,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onUnpinMessage) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.unpin_message), modifier = Modifier.size(18.dp))
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }

        // Offline / Cache Sync Banner
        if (pageData?.isFromCache == true) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.CloudOff, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.offline_sync_banner),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        // Non-friend or Blocked info banner
        if (isBlockedByMe) {
            Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.Block, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onErrorContainer)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.blocked_chat_banner),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        } else if (!isFriend) {
            Surface(color = MaterialTheme.colorScheme.surfaceVariant, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.not_friends_chat_banner),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }

        // Messages area
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (pageState) {
                is UiState.Loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                is UiState.Error -> Text(
                    text = pageState.message,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                )
                is UiState.Success -> {
                    if (visibleItems.isEmpty() && !isPeerTyping) {
                        Column(
                            modifier = Modifier.align(Alignment.Center).padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            VyroAvatar(displayName = resolvedName, colorHex = resolvedColor, photoDataUrl = resolvedPhoto, size = 72.dp)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(text = resolvedName, style = MaterialTheme.typography.titleLarge)
                            Text(
                                text = if (isArabic) "ابدأ محادثتك النصية مع @$resolvedUsername"
                                else "Start your private chat with @$resolvedUsername",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        val activeMatchMsgIndex = searchMatchIndices.getOrNull(activeMatchPos) ?: -1
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            if (pageData?.hasMore == true) {
                                item(key = "load_older") {
                                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                        TextButton(
                                            onClick = onLoadOlder,
                                            modifier = Modifier.testTag("load_older_messages_button")
                                        ) {
                                            Text(stringResource(R.string.load_older_messages))
                                        }
                                    }
                                }
                            }
                            itemsIndexed(visibleItems, key = { _, item -> item.message.id }) { index, meta ->
                                val msg = meta.message
                                val showSeparator = index == 0 ||
                                    VyroValidation.dayBucketKey(visibleItems[index - 1].message.createdAt) !=
                                    VyroValidation.dayBucketKey(msg.createdAt)
                                if (showSeparator) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                                        ) {
                                            Text(
                                                text = VyroValidation.formatDateSeparator(msg.createdAt, isArabic, nowMs),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                                ChatMessageBubble(
                                    message = msg,
                                    isMine = msg.senderUid == myUid,
                                    isPendingWrite = meta.isPendingWrite,
                                    isPinned = pinnedId == msg.id,
                                    isSearchMatch = index in searchMatchIndices,
                                    isActiveSearchMatch = index == activeMatchMsgIndex,
                                    myUid = myUid,
                                    peerName = resolvedName,
                                    onTapOrLongPress = { selectedMsgForActions = meta },
                                    onClickReplyQuote = { scrollToMessageId(it) },
                                    onToggleReaction = { emoji -> onToggleReaction(msg, emoji) }
                                )
                            }
                            if (isPeerTyping) {
                                item(key = "typing_indicator") {
                                    TypingIndicatorBubble()
                                }
                            }
                        }
                    }
                }
            }
        }

        // Failed Outbound Retry Strip (idempotent clientMessageId prevents duplicates)
        if (failedSends.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                failedSends.forEach { failed ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = failed.text,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.send_failed_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                        IconButton(onClick = { onRetryFailed(failed) }) {
                            Icon(Icons.Rounded.Refresh, stringResource(R.string.retry_label), tint = MaterialTheme.colorScheme.primary)
                        }
                        IconButton(onClick = { onDismissFailed(failed.clientMessageId) }) {
                            Icon(Icons.Rounded.Close, stringResource(R.string.cancel))
                        }
                    }
                }
            }
        }

        // Reply / Edit Preview Bar
        if (replyTo != null || editingMessage != null) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (editingMessage != null) Icons.Rounded.Edit else Icons.AutoMirrored.Rounded.Reply,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (editingMessage != null) stringResource(R.string.editing_message_label)
                            else "${stringResource(R.string.replying_to_label)} ${if (replyTo?.senderUid == myUid) stringResource(R.string.you_label) else resolvedName}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = editingMessage?.text ?: replyTo?.text.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            if (editingMessage != null) {
                                onCancelEdit()
                                draft = ""
                            } else {
                                onCancelReply()
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.cancel))
                    }
                }
            }
        }

        // Preparing media indicator strip
        if (isPreparingMedia) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.media_preparing_label),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // Phase 5 Composer Bar (switches cleanly to live VoiceRecorderBar when recording/previewing)
        if (recordingState.isRecording || recordingState.completedFile != null) {
            VoiceRecorderBar(
                recordingState = recordingState,
                playbackState = playbackState,
                onStopRecording = { voiceRecorder.stopRecording() },
                onDiscard = {
                    VyroVoicePlayer.stop()
                    voiceRecorder.cancelAndDiscard()
                },
                onTogglePreviewPlay = { file ->
                    VyroVoicePlayer.togglePlay("voice_draft_preview", file)
                },
                onSeekPreview = { ms ->
                    VyroVoicePlayer.seekTo("voice_draft_preview", ms)
                },
                onAttemptSendVoice = {
                    val file = recordingState.completedFile ?: return@VoiceRecorderBar
                    scope.launch {
                        val outcome = VyroMediaEngine.prepareVoiceFile(
                            context.applicationContext,
                            file,
                            recordingState.completedDurationSec
                        )
                        when (outcome) {
                            is MediaPrepareOutcome.Success -> {
                                onAttemptUploadDraft(outcome.draft)
                            }
                            else -> showValidationError(outcome)
                        }
                    }
                }
            )
        } else {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    IconButton(
                        enabled = !isBlockedByMe && editingMessage == null,
                        onClick = { showAttachSheet = true },
                        modifier = Modifier.testTag("chat_attach_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AttachFile,
                            contentDescription = stringResource(R.string.attach_cd),
                            tint = if (!isBlockedByMe && editingMessage == null) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedTextField(
                        value = draft,
                        onValueChange = {
                            val next = it.take(2000)
                            draft = next
                            if (editingMessage == null) onDraftChanged(next)
                        },
                        enabled = !isBlockedByMe,
                        placeholder = { Text(stringResource(R.string.message_hint)) },
                        maxLines = 5,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                            unfocusedBorderColor = Color.Transparent,
                            focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    if (draft.isNotBlank() || editingMessage != null) {
                        Surface(
                            onClick = {
                                if (!isBlockedByMe && draft.isNotBlank()) {
                                    val text = draft
                                    draft = ""
                                    onSendText(text)
                                }
                            },
                            enabled = !isBlockedByMe && draft.isNotBlank(),
                            shape = CircleShape,
                            color = if (!isBlockedByMe && draft.isNotBlank()) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_send_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (editingMessage != null) Icons.Rounded.Edit else Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = stringResource(R.string.send_cd),
                                    tint = if (!isBlockedByMe && draft.isNotBlank()) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        Surface(
                            onClick = {
                                if (!isBlockedByMe) triggerVoiceRecording()
                            },
                            enabled = !isBlockedByMe,
                            shape = CircleShape,
                            color = if (!isBlockedByMe) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_voice_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = stringResource(R.string.voice_note_cd),
                                    tint = if (!isBlockedByMe) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Bottom sheets & dialogs
    selectedMsgForActions?.let { meta ->
        val msg = meta.message
        MessageActionsSheet(
            message = msg,
            isMine = msg.senderUid == myUid,
            isPinned = pinnedId == msg.id,
            myUid = myUid,
            onDismiss = { selectedMsgForActions = null },
            onReact = { emoji -> onToggleReaction(msg, emoji) },
            onReply = { onStartReply(msg) },
            onEdit = { onStartEdit(msg) },
            onCopy = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                cm?.setPrimaryClip(ClipData.newPlainText("VYRO message", msg.text))
                onShowToast(copiedTextMsg)
            },
            onForward = { forwardTargetText = msg.text },
            onTogglePin = { onTogglePinMessage(msg) },
            onDeleteForMe = { onDeleteForMe(msg.id) },
            onDeleteForEveryone = { deleteEveryoneTarget = msg },
            onShowInfo = { infoDialogTarget = meta }
        )
    }

    infoDialogTarget?.let { meta ->
        MessageInfoDialog(
            message = meta.message,
            isPendingWrite = meta.isPendingWrite,
            onDismiss = { infoDialogTarget = null }
        )
    }

    forwardTargetText?.let { text ->
        ForwardMessageSheet(
            friends = friends,
            onSelectFriend = { friend ->
                onForwardTo(friend, text)
                forwardTargetText = null
            },
            onDismiss = { forwardTargetText = null }
        )
    }

    deleteEveryoneTarget?.let { msg ->
        DeleteForEveryoneConfirmDialog(
            onConfirm = {
                onDeleteForEveryone(msg)
                deleteEveryoneTarget = null
            },
            onDismiss = { deleteEveryoneTarget = null }
        )
    }

    if (showClearConfirm) {
        ClearChatConfirmDialog(
            onConfirm = {
                onClearHistory()
                showClearConfirm = false
            },
            onDismiss = { showClearConfirm = false }
        )
    }

    if (showAttachSheet) {
        AttachmentPickerSheet(
            onPickImage = {
                imagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            },
            onPickVideo = {
                videoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
            },
            onPickDocument = {
                documentPickerLauncher.launch(VyroMediaConfig.ALLOWED_DOCUMENT_MIMES.toTypedArray())
            },
            onStartVoice = { triggerVoiceRecording() },
            onOpenStorageOptions = onOpenStorageGateDialog,
            onDismiss = { showAttachSheet = false }
        )
    }

    pendingMediaDraft?.let { draftMedia ->
        MediaPreviewSheet(
            draft = draftMedia,
            isCloudConfigured = isCloudStorageConfigured,
            onAttemptSend = { onAttemptUploadDraft(draftMedia) },
            onOpenVideoPreview = { file -> previewVideoFile = file },
            onOpenImagePreview = { file -> previewImageFile = file },
            onOpenDocumentSafely = { file, mime ->
                if (!VyroMediaEngine.openFileSafely(context, file, mime)) {
                    onShowToast(context.getString(R.string.media_open_failed))
                }
            },
            onOpenStorageOptions = onOpenStorageGateDialog,
            onCancelAndDiscard = onCancelPendingMediaDraft
        )
    }

    previewVideoFile?.let { vf ->
        InAppVideoPlayerDialog(videoFile = vf, onDismiss = { previewVideoFile = null })
    }

    previewImageFile?.let { imgFile ->
        ImagePreviewDialog(imageFile = imgFile, onDismiss = { previewImageFile = null })
    }

    if (showSharedMediaSheet) {
        SharedMediaSheet(items = mediaItems, onDismiss = { showSharedMediaSheet = false })
    }

    if (showStorageGateDialog) {
        StorageDecisionDialog(onDismiss = onDismissStorageGateDialog)
    }

    if (showMicRationale) {
        MicPermissionRationaleDialog(
            onRequest = {
                showMicRationale = false
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onDismiss = { showMicRationale = false }
        )
    }
}
