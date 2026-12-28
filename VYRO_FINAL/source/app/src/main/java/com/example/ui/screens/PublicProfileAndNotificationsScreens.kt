package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.UiState
import com.example.core.VyroValidation
import com.example.domain.model.BlockedUser
import com.example.domain.model.FriendEntry
import com.example.domain.model.FriendRequest
import com.example.domain.model.FriendRequestPrivacy
import com.example.domain.model.NotificationType
import com.example.domain.model.PublicProfile
import com.example.domain.model.UsernameEntry
import com.example.domain.model.VyroNotification
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.VyroAvatar
import com.example.ui.components.VyroEmptyState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PublicProfileScreen(
    myUid: String,
    profileState: UiState<PublicProfile?>,
    friends: List<FriendEntry>,
    incomingRequest: FriendRequest?,
    outgoingRequest: FriendRequest?,
    isBlockedByMe: Boolean,
    isArabic: Boolean,
    onRetry: () -> Unit,
    onBack: () -> Unit,
    onSendFriendRequest: (UsernameEntry) -> Unit,
    onCancelRequest: (String) -> Unit,
    onAcceptRequest: (FriendRequest) -> Unit,
    onRejectRequest: (FriendRequest) -> Unit,
    onOpenChat: (FriendEntry) -> Unit,
    onCallFriend: (FriendEntry) -> Unit,
    onVideoCallFriend: (FriendEntry) -> Unit = {},
    onRequestRemoveFriend: (FriendEntry) -> Unit,
    onRequestBlockUser: (uid: String, username: String, name: String, color: String) -> Unit,
    onUnblockUser: (String) -> Unit,
    onRequestReport: (uid: String, username: String, name: String) -> Unit
) {
    BackHandler { onBack() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.public_profile_title)) },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("public_profile_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.back_cd)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        when (profileState) {
            is UiState.Loading -> Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }

            is UiState.Error -> VyroEmptyState(
                title = if (isArabic) "تعذّر تحميل الملف الشخصي" else "Could not load profile",
                body = profileState.message,
                actionLabel = stringResource(R.string.retry_label),
                actionTestTag = "public_profile_retry_button",
                onAction = onRetry,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            )

            is UiState.Success -> {
                val profile = profileState.data
                if (profile == null) {
                    VyroEmptyState(
                        title = stringResource(R.string.public_profile_title),
                        body = stringResource(R.string.profile_not_found),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    )
                    return@Scaffold
                }

                val friendEntry = friends.firstOrNull { it.friendUid == profile.uid }
                val isFriend = friendEntry != null
                val isSelf = profile.uid == myUid
                val requestsAllowed = profile.friendRequestPrivacy == FriendRequestPrivacy.EVERYONE.name

                val statusLabel = when {
                    isBlockedByMe -> stringResource(R.string.status_blocked)
                    isFriend -> stringResource(R.string.status_friend)
                    incomingRequest != null -> stringResource(R.string.status_pending_incoming)
                    outgoingRequest != null -> stringResource(R.string.status_pending_sent)
                    else -> stringResource(R.string.status_not_friends)
                }

                val canSeePhoto = VyroValidation.canSeePrivacyField(profile.photoVisibility, isFriend, isSelf)
                val canSeeBio = VyroValidation.canSeePrivacyField(profile.bioVisibility, isFriend, isSelf)
                val canSeeOnline = VyroValidation.canSeePrivacyField(profile.onlineVisibility, isFriend, isSelf)

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            VyroAvatar(
                                displayName = profile.displayName,
                                colorHex = profile.avatarColor,
                                photoDataUrl = if (canSeePhoto) profile.photoDataUrl else null,
                                verified = profile.verified,
                                size = 104.dp,
                                showStatusRing = true,
                                showOnlineDot = canSeeOnline && profile.online
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = profile.displayName,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                if (profile.verified) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    VerifiedBadge(size = 20.dp)
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.AlternateEmail,
                                    null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = profile.username,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (isBlockedByMe) MaterialTheme.colorScheme.errorContainer
                                    else MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = statusLabel,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isBlockedByMe) MaterialTheme.colorScheme.onErrorContainer
                                        else MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                    )
                                }
                                if (canSeeOnline && profile.online) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = stringResource(R.string.online_status_label),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }

                            if (canSeeBio && profile.bio.isNotBlank()) {
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = profile.bio,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }

                    if (!isSelf) {
                        when {
                            isBlockedByMe -> {
                                Button(
                                    onClick = { onUnblockUser(profile.uid) },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("profile_unblock_button")
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.unblock_user))
                                }
                            }

                            friendEntry != null -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = { onOpenChat(friendEntry) },
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(52.dp)
                                            .testTag("profile_start_chat_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.Chat, null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(stringResource(R.string.start_chat_label))
                                    }
                                    OutlinedButton(
                                        onClick = { onCallFriend(friendEntry) },
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .height(52.dp)
                                            .testTag("profile_call_button")
                                    ) {
                                        Icon(Icons.Rounded.Call, contentDescription = stringResource(R.string.voice_call))
                                    }
                                    OutlinedButton(
                                        onClick = { onVideoCallFriend(friendEntry) },
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .height(52.dp)
                                            .testTag("profile_video_call_button")
                                    ) {
                                        Icon(Icons.Rounded.Videocam, contentDescription = stringResource(R.string.video_call))
                                    }
                                }
                            }

                            incomingRequest != null -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = { onAcceptRequest(incomingRequest) },
                                        shape = RoundedCornerShape(16.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(52.dp)
                                            .testTag("profile_accept_button")
                                    ) {
                                        Icon(Icons.Rounded.Check, null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.accept))
                                    }
                                    OutlinedButton(
                                        onClick = { onRejectRequest(incomingRequest) },
                                        shape = RoundedCornerShape(16.dp),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(52.dp)
                                            .testTag("profile_reject_button")
                                    ) {
                                        Icon(Icons.Rounded.Close, null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.reject))
                                    }
                                }
                            }

                            outgoingRequest != null -> {
                                OutlinedButton(
                                    onClick = { onCancelRequest(outgoingRequest.id) },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("profile_cancel_request_button")
                                ) {
                                    Icon(Icons.Rounded.Close, null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.cancel_request))
                                }
                            }

                            !requestsAllowed -> {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(R.string.privacy_requests_disabled),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            else -> {
                                Button(
                                    onClick = {
                                        onSendFriendRequest(
                                            UsernameEntry(
                                                uid = profile.uid,
                                                username = profile.username,
                                                displayName = profile.displayName,
                                                bio = profile.bio,
                                                avatarColor = profile.avatarColor,
                                                photoUrl = profile.photoUrl,
                                                photoDataUrl = profile.photoDataUrl,
                                                verified = profile.verified,
                                                friendRequestPrivacy = profile.friendRequestPrivacy
                                            )
                                        )
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("profile_add_friend_button")
                                ) {
                                    Icon(Icons.Rounded.PersonAdd, null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(stringResource(R.string.send_friend_request))
                                }
                            }
                        }

                        // Secondary safety actions
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column {
                                if (friendEntry != null) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onRequestRemoveFriend(friendEntry) }
                                            .padding(horizontal = 16.dp, vertical = 14.dp)
                                            .testTag("profile_remove_friend_row"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.PersonRemove, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(stringResource(R.string.remove_friend), style = MaterialTheme.typography.titleMedium)
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                                if (!isBlockedByMe) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                onRequestBlockUser(profile.uid, profile.username, profile.displayName, profile.avatarColor)
                                            }
                                            .padding(horizontal = 16.dp, vertical = 14.dp)
                                            .testTag("profile_block_row"),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Rounded.Block, null, tint = MaterialTheme.colorScheme.error)
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Text(
                                            stringResource(R.string.block_user),
                                            style = MaterialTheme.typography.titleMedium,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onRequestReport(profile.uid, profile.username, profile.displayName)
                                        }
                                        .padding(horizontal = 16.dp, vertical = 14.dp)
                                        .testTag("profile_report_row"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Rounded.Flag, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Text(stringResource(R.string.report_user), style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsSheet(
    notifications: List<VyroNotification>,
    notifyRequests: Boolean,
    notifyAccepted: Boolean,
    notifyRejected: Boolean,
    notifyMessages: Boolean = true,
    notifyIncomingCalls: Boolean = true,
    notifyMissedCalls: Boolean = true,
    notifyCallUpdates: Boolean = true,
    mutedConversationIds: Set<String> = emptySet(),
    onDismiss: () -> Unit,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: (List<VyroNotification>) -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenConversation: (conversationId: String, peerUid: String, peerName: String, peerUsername: String, peerColor: String) -> Unit = { _, _, _, _, _ -> },
    onOpenGroup: (groupId: String) -> Unit = {},
    onOpenCalls: () -> Unit = {}
) {
    val visible = notifications.filter { n ->
        when (n.typeEnum()) {
            NotificationType.FRIEND_REQUEST -> notifyRequests
            NotificationType.FRIEND_ACCEPTED -> notifyAccepted
            NotificationType.FRIEND_REJECTED -> notifyRejected
            NotificationType.NEW_MESSAGE -> notifyMessages && (n.conversationId == null || n.conversationId !in mutedConversationIds)
            NotificationType.GROUP_MENTION -> notifyMessages
            NotificationType.INCOMING_CALL -> notifyIncomingCalls
            NotificationType.MISSED_CALL -> notifyMissedCalls
            NotificationType.CALL_ENDED -> notifyCallUpdates
            NotificationType.ADMIN_NOTICE -> true
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Notifications, null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.notifications_title), style = MaterialTheme.typography.titleLarge)
                }
                if (visible.any { !it.read }) {
                    TextButton(
                        onClick = { onMarkAllRead(visible) },
                        modifier = Modifier.testTag("mark_all_notifications_read")
                    ) {
                        Icon(Icons.Rounded.DoneAll, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.mark_all_read))
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (visible.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_notifications),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 28.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                ) {
                    items(visible, key = { it.id }) { notif ->
                        val text = when (notif.typeEnum()) {
                            NotificationType.FRIEND_REQUEST -> stringResource(R.string.notif_friend_request, notif.actorDisplayName)
                            NotificationType.FRIEND_ACCEPTED -> stringResource(R.string.notif_friend_accepted, notif.actorDisplayName)
                            NotificationType.FRIEND_REJECTED -> stringResource(R.string.notif_friend_rejected, notif.actorDisplayName)
                            NotificationType.NEW_MESSAGE -> notif.preview?.takeIf { it.isNotBlank() }?.let {
                                "${notif.actorDisplayName}: $it"
                            } ?: stringResource(R.string.notif_new_message, notif.actorDisplayName)
                            NotificationType.GROUP_MENTION -> notif.preview?.takeIf { it.isNotBlank() }?.let {
                                "@ ${notif.actorDisplayName}: $it"
                            } ?: "${notif.actorDisplayName} mentioned you"
                            NotificationType.INCOMING_CALL ->
                                if (notif.preview == "VIDEO") "${notif.actorDisplayName} · Video call"
                                else "${notif.actorDisplayName} · Voice call"
                            NotificationType.MISSED_CALL -> "Missed call · ${notif.actorDisplayName}"
                            NotificationType.CALL_ENDED ->
                                if (notif.preview == "REJECTED") "${notif.actorDisplayName} declined the call"
                                else "Call ended · ${notif.actorDisplayName}"
                            NotificationType.ADMIN_NOTICE ->
                                notif.preview?.takeIf { it.isNotBlank() }?.let { "VYRO: $it" }
                                    ?: "Administrative notice from VYRO"
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (notif.read) MaterialTheme.colorScheme.surfaceContainer
                            else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            onClick = {
                                if (!notif.read) onMarkRead(notif.id)
                                onDismiss()
                                when {
                                    notif.typeEnum() == NotificationType.GROUP_MENTION && !notif.conversationId.isNullOrBlank() ->
                                        onOpenGroup(notif.conversationId)
                                    notif.typeEnum() == NotificationType.NEW_MESSAGE && !notif.conversationId.isNullOrBlank() ->
                                        onOpenConversation(
                                            notif.conversationId,
                                            notif.actorUid,
                                            notif.actorDisplayName,
                                            notif.actorUsername,
                                            notif.actorAvatarColor
                                        )
                                    notif.typeEnum() == NotificationType.INCOMING_CALL ||
                                        notif.typeEnum() == NotificationType.MISSED_CALL ||
                                        notif.typeEnum() == NotificationType.CALL_ENDED -> onOpenCalls()
                                    else -> onOpenProfile(notif.actorUid)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("notification_item_${notif.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                VyroAvatar(
                                    displayName = notif.actorDisplayName,
                                    colorHex = notif.actorAvatarColor,
                                    size = 42.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(text, style = MaterialTheme.typography.bodyMedium, fontWeight = if (notif.read) FontWeight.Normal else FontWeight.SemiBold)
                                    Text(
                                        text = "${VyroValidation.formatHandle(notif.actorUsername)} · ${VyroValidation.formatMessageTime(notif.createdAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (!notif.read) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.notifications_push_note),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BlockedUsersSheet(
    blockedUsers: List<BlockedUser>,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onUnblockUser: (String) -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Text(stringResource(R.string.blocked_users_title), style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(12.dp))
            if (blockedUsers.isEmpty()) {
                Text(
                    text = if (isArabic) "لا يوجد مستخدمون محظورون." else "No blocked users.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                blockedUsers.forEach { blocked ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VyroAvatar(displayName = blocked.displayName, colorHex = blocked.avatarColor, size = 44.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(blocked.displayName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                VyroValidation.formatHandle(blocked.username),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        OutlinedButton(
                            onClick = { onUnblockUser(blocked.blockedUid) },
                            modifier = Modifier.testTag("unblock_${blocked.username}")
                        ) {
                            Text(stringResource(R.string.unblock_user))
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun RemoveFriendConfirmDialog(
    displayName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.remove_friend_confirm_title)) },
        text = { Text(stringResource(R.string.remove_friend_confirm_body, displayName)) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("confirm_remove_friend_button")
            ) {
                Text(stringResource(R.string.remove_friend))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
fun BlockUserConfirmDialog(
    displayName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.block_user_confirm_title)) },
        text = { Text(stringResource(R.string.block_user_confirm_body, displayName)) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("confirm_block_user_button")
            ) {
                Text(stringResource(R.string.block_user))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
