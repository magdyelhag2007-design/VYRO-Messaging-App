package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.UiState
import com.example.core.VyroValidation
import com.example.domain.model.Conversation
import com.example.domain.model.FriendEntry
import com.example.domain.model.GroupChat
import com.example.domain.model.MessageType
import com.example.domain.model.StatusPost
import com.example.ui.components.VyroAvatar
import com.example.ui.components.VyroCountBadge
import com.example.ui.components.VyroEmptyState
import com.example.ui.components.VyroLogoMark

private enum class ChatsFilterTab { ALL, GROUPS, UNREAD, ARCHIVED }

@Composable
fun ChatsScreen(
    myUid: String,
    isArabic: Boolean,
    conversationsState: UiState<List<Conversation>>,
    groups: List<GroupChat> = emptyList(),
    friends: List<FriendEntry>,
    statuses: List<StatusPost>,
    incomingRequestCount: Int,
    unreadNotificationsCount: Int = 0,
    onOpenConversation: (conversationId: String, peerUid: String, peerName: String, peerUsername: String, peerColor: String) -> Unit,
    onOpenGroup: (String) -> Unit = {},
    onCreateGroup: () -> Unit = {},
    onJoinGroupByCode: () -> Unit = {},
    onOpenSearch: () -> Unit,
    onOpenRequests: () -> Unit,
    onOpenNotifications: () -> Unit = {},
    onOpenPublicProfile: (String) -> Unit = {},
    onTogglePinConversation: (String, Boolean) -> Unit = { _, _ -> },
    onToggleArchiveConversation: (String, Boolean) -> Unit = { _, _ -> },
    onToggleMuteConversation: (String, Boolean) -> Unit = { _, _ -> },
    onClearConversation: (String) -> Unit = {},
    onTogglePinGroup: (String, Boolean) -> Unit = { _, _ -> },
    onToggleArchiveGroup: (String, Boolean) -> Unit = { _, _ -> },
    onToggleMuteGroup: (String, Boolean) -> Unit = { _, _ -> },
    onClearGroup: (String) -> Unit = {},
    onOpenStatus: (StatusPost) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filterTab by remember { mutableStateOf(ChatsFilterTab.ALL) }
    var clearTargetId by remember { mutableStateOf<String?>(null) }

    val friendsByUid = remember(friends) { friends.associateBy { it.friendUid } }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VyroLogoMark(size = 36.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "VYRO",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.nav_chats),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box {
                        IconButton(
                            onClick = onOpenNotifications,
                            modifier = Modifier.testTag("chats_notifications_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = stringResource(R.string.notifications_title),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        if (unreadNotificationsCount > 0) {
                            VyroCountBadge(
                                count = unreadNotificationsCount,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                            )
                        }
                    }
                    Box {
                        IconButton(
                            onClick = onOpenRequests,
                            modifier = Modifier.testTag("chats_requests_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PersonAdd,
                                contentDescription = stringResource(R.string.friend_requests_title),
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        if (incomingRequestCount > 0) {
                            VyroCountBadge(
                                count = incomingRequestCount,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onCreateGroup,
                        modifier = Modifier.testTag("chats_new_group_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GroupAdd,
                            contentDescription = if (isArabic) "مجموعة جديدة" else "New group",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(
                        onClick = onJoinGroupByCode,
                        modifier = Modifier.testTag("chats_join_group_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = if (isArabic) "انضمام برمز" else "Join by code",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier.testTag("chats_search_username_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AlternateEmail,
                            contentDescription = stringResource(R.string.search_username_title),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Local search bar
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = {
                    Text(
                        if (isArabic) "ابحث في المحادثات…" else "Search chats…",
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedBorderColor = MaterialTheme.colorScheme.primary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .testTag("chats_filter_input")
            )

            // Filter chips: All / Unread / Archived
            val allConvs = (conversationsState as? UiState.Success)?.data.orEmpty()
            val unreadConvCount = remember(allConvs, myUid) {
                allConvs.count { !it.isArchivedFor(myUid) && it.unreadFor(myUid) > 0 }
            }
            val archivedCount = remember(allConvs, myUid) {
                allConvs.count { it.isArchivedFor(myUid) }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = filterTab == ChatsFilterTab.ALL,
                        onClick = { filterTab = ChatsFilterTab.ALL },
                        label = { Text(stringResource(R.string.chats_filter_all)) },
                        leadingIcon = if (filterTab == ChatsFilterTab.ALL) {
                            { Icon(Icons.Rounded.FilterList, null, Modifier.size(16.dp)) }
                        } else null,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("chats_filter_all")
                    )
                }
                item {
                    val activeGroupCount = groups.count { !it.isArchivedFor(myUid) }
                    FilterChip(
                        selected = filterTab == ChatsFilterTab.GROUPS,
                        onClick = { filterTab = ChatsFilterTab.GROUPS },
                        label = {
                            Text(
                                if (activeGroupCount > 0) "${if (isArabic) "المجموعات" else "Groups"} ($activeGroupCount)"
                                else (if (isArabic) "المجموعات" else "Groups")
                            )
                        },
                        leadingIcon = { Icon(Icons.Rounded.Groups, null, Modifier.size(16.dp)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("chats_filter_groups")
                    )
                }
                item {
                    FilterChip(
                        selected = filterTab == ChatsFilterTab.UNREAD,
                        onClick = { filterTab = ChatsFilterTab.UNREAD },
                        label = {
                            Text(
                                if (unreadConvCount > 0) "${stringResource(R.string.chats_filter_unread)} ($unreadConvCount)"
                                else stringResource(R.string.chats_filter_unread)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("chats_filter_unread")
                    )
                }
                item {
                    FilterChip(
                        selected = filterTab == ChatsFilterTab.ARCHIVED,
                        onClick = { filterTab = ChatsFilterTab.ARCHIVED },
                        label = {
                            Text(
                                if (archivedCount > 0) "${stringResource(R.string.chats_filter_archived)} ($archivedCount)"
                                else stringResource(R.string.chats_filter_archived)
                            )
                        },
                        leadingIcon = { Icon(Icons.Rounded.Archive, null, Modifier.size(16.dp)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("chats_filter_archived")
                    )
                }
            }

            when (conversationsState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is UiState.Error -> {
                    VyroEmptyState(
                        title = if (isArabic) "تعذر تحميل المحادثات" else "Could not load chats",
                        body = conversationsState.message
                    )
                }
                is UiState.Success -> {
                    val q = query.trim().lowercase()
                    val filteredConvs = remember(conversationsState.data, q, filterTab, myUid) {
                        conversationsState.data
                            .filter { conv ->
                                when (filterTab) {
                                    ChatsFilterTab.ALL -> !conv.isArchivedFor(myUid)
                                    ChatsFilterTab.GROUPS -> false
                                    ChatsFilterTab.UNREAD -> !conv.isArchivedFor(myUid) && conv.unreadFor(myUid) > 0
                                    ChatsFilterTab.ARCHIVED -> conv.isArchivedFor(myUid)
                                }
                            }
                            .filter { conv ->
                                q.isEmpty() || conv.peerName(myUid).lowercase().contains(q) ||
                                    conv.peerUsername(myUid).lowercase().contains(q) ||
                                    conv.lastMessageText.lowercase().contains(q)
                            }
                            .sortedWith(
                                compareByDescending<Conversation> { it.isPinnedFor(myUid) }
                                    .thenByDescending { it.lastMessageAt?.toDate()?.time ?: it.updatedAt?.toDate()?.time ?: 0L }
                            )
                    }
                    val filteredGroups = remember(groups, q, filterTab, myUid) {
                        groups
                            .filter { g ->
                                when (filterTab) {
                                    ChatsFilterTab.ALL -> !g.isArchivedFor(myUid)
                                    ChatsFilterTab.GROUPS -> !g.isArchivedFor(myUid)
                                    ChatsFilterTab.UNREAD -> !g.isArchivedFor(myUid) && g.unreadFor(myUid) > 0
                                    ChatsFilterTab.ARCHIVED -> g.isArchivedFor(myUid)
                                }
                            }
                            .filter { g ->
                                q.isEmpty() || g.name.lowercase().contains(q) || g.lastMessageText.lowercase().contains(q)
                            }
                            .sortedWith(
                                compareByDescending<GroupChat> { it.isPinnedFor(myUid) }
                                    .thenByDescending { it.lastMessageAt?.toDate()?.time ?: it.updatedAt?.toDate()?.time ?: 0L }
                            )
                    }
                    if (filteredConvs.isEmpty() && filteredGroups.isEmpty()) {
                        VyroEmptyState(
                            title = when (filterTab) {
                                ChatsFilterTab.GROUPS -> if (isArabic) "لا توجد مجموعات بعد" else "No groups yet"
                                ChatsFilterTab.ARCHIVED -> if (isArabic) "لا توجد محادثات مؤرشفة" else "No archived chats"
                                ChatsFilterTab.UNREAD -> if (isArabic) "لا توجد رسائل غير مقروءة" else "All caught up!"
                                ChatsFilterTab.ALL -> stringResource(R.string.no_chats_title)
                            },
                            body = when (filterTab) {
                                ChatsFilterTab.GROUPS -> if (isArabic) "أنشئ مجموعة جديدة وتواصل مع أصدقائك أو انضم برمز دعوة." else "Create a new group with friends or join via invite code."
                                ChatsFilterTab.ALL -> stringResource(R.string.no_chats_body)
                                else -> if (isArabic) "يمكنك العودة إلى تبويب الكل لعرض جميع محادثاتك." else "Switch to All to see all your conversations."
                            },
                            actionLabel = when (filterTab) {
                                ChatsFilterTab.GROUPS -> if (isArabic) "مجموعة جديدة" else "New group"
                                ChatsFilterTab.ALL -> stringResource(R.string.find_friends_cta)
                                else -> null
                            },
                            actionTestTag = if (filterTab == ChatsFilterTab.GROUPS) "empty_groups_create" else "empty_chats_find_friends",
                            onAction = when (filterTab) {
                                ChatsFilterTab.GROUPS -> onCreateGroup
                                ChatsFilterTab.ALL -> onOpenSearch
                                else -> null
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filteredGroups, key = { "grp_${it.id}" }) { grp ->
                                GroupRow(
                                    group = grp,
                                    myUid = myUid,
                                    isArabic = isArabic,
                                    onClick = { onOpenGroup(grp.id) },
                                    onTogglePin = { onTogglePinGroup(grp.id, !grp.isPinnedFor(myUid)) },
                                    onToggleArchive = { onToggleArchiveGroup(grp.id, !grp.isArchivedFor(myUid)) },
                                    onToggleMute = { onToggleMuteGroup(grp.id, !grp.isMutedFor(myUid)) },
                                    onClearHistory = { onClearGroup(grp.id) }
                                )
                            }
                            items(filteredConvs, key = { it.id }) { conv ->
                                val peerFriend = friendsByUid[conv.peerUid(myUid)]
                                ConversationRow(
                                    conv = conv,
                                    myUid = myUid,
                                    peerPhotoDataUrl = peerFriend?.photoDataUrl,
                                    isArabic = isArabic,
                                    onClick = {
                                        onOpenConversation(
                                            conv.id,
                                            conv.peerUid(myUid),
                                            peerFriend?.displayName ?: conv.peerName(myUid),
                                            peerFriend?.username ?: conv.peerUsername(myUid),
                                            peerFriend?.avatarColor ?: conv.peerColor(myUid)
                                        )
                                    },
                                    onTogglePin = { onTogglePinConversation(conv.id, !conv.isPinnedFor(myUid)) },
                                    onToggleArchive = { onToggleArchiveConversation(conv.id, !conv.isArchivedFor(myUid)) },
                                    onToggleMute = { onToggleMuteConversation(conv.id, !conv.isMutedFor(myUid)) },
                                    onOpenProfile = { onOpenPublicProfile(conv.peerUid(myUid)) },
                                    onClearHistory = { clearTargetId = conv.id }
                                )
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onOpenSearch,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("fab_new_chat")
        ) {
            Icon(
                imageVector = Icons.Rounded.PersonAdd,
                contentDescription = stringResource(R.string.find_friends_cta)
            )
        }
    }

    clearTargetId?.let { convId ->
        ClearChatConfirmDialog(
            onConfirm = {
                onClearConversation(convId)
                clearTargetId = null
            },
            onDismiss = { clearTargetId = null }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationRow(
    conv: Conversation,
    myUid: String,
    peerPhotoDataUrl: String?,
    isArabic: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleArchive: () -> Unit,
    onToggleMute: () -> Unit,
    onOpenProfile: () -> Unit,
    onClearHistory: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val peerName = conv.peerName(myUid)
    val peerUsername = conv.peerUsername(myUid)
    val unread = conv.unreadFor(myUid)
    val isPinned = conv.isPinnedFor(myUid)
    val isArchived = conv.isArchivedFor(myUid)
    val isMuted = conv.isMutedFor(myUid)
    val isTyping = VyroValidation.isPeerTyping(conv.peerTypingTimestamp(myUid))

    val lastPreview = when {
        isTyping -> stringResource(R.string.typing_indicator)
        conv.lastMessageText == "🚫" -> stringResource(R.string.message_deleted_placeholder)
        conv.lastMessageText.isBlank() -> if (isArabic) "ابدأ المحادثة الآن 👋" else "Say hi to start chatting 👋"
        conv.lastMessageSenderUid == myUid -> "${stringResource(R.string.you_label)}: ${conv.lastMessageText}"
        else -> conv.lastMessageText
    }

    Surface(
        color = if (isPinned) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
        else MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = { menuExpanded = true }
            )
            .testTag("chat_row_${conv.id}")
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VyroAvatar(
                    displayName = peerName,
                    colorHex = conv.peerColor(myUid),
                    photoDataUrl = peerPhotoDataUrl,
                    size = 54.dp
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = peerName,
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        if (isPinned) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = stringResource(R.string.pin_chat),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        if (isMuted) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeOff,
                                contentDescription = stringResource(R.string.mute_chat),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = VyroValidation.formatMessageTime(conv.lastMessageAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (unread > 0 && !isMuted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (peerUsername.isNotEmpty()) {
                        Text(
                            text = VyroValidation.formatHandle(peerUsername),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            if (!isTyping) {
                                when (conv.lastTypeEnum()) {
                                    MessageType.IMAGE -> Icon(Icons.Rounded.Image, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    MessageType.VIDEO -> Icon(Icons.Rounded.Videocam, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    MessageType.FILE -> Icon(Icons.Rounded.AttachFile, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    MessageType.VOICE -> Icon(Icons.Rounded.Mic, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.secondary)
                                    MessageType.TEXT -> Unit
                                }
                                if (conv.lastTypeEnum() != MessageType.TEXT) Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = lastPreview,
                                style = MaterialTheme.typography.bodyMedium,
                                color = when {
                                    isTyping -> MaterialTheme.colorScheme.primary
                                    unread > 0 -> MaterialTheme.colorScheme.onBackground
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                fontWeight = if (unread > 0 || isTyping) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (unread > 0) {
                            Spacer(modifier = Modifier.width(8.dp))
                            VyroCountBadge(
                                count = unread,
                                containerColor = if (isMuted) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        modifier = Modifier.testTag("chat_menu_${conv.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(if (isPinned) R.string.unpin_chat else R.string.pin_chat)) },
                            leadingIcon = { Icon(Icons.Rounded.PushPin, null) },
                            onClick = { menuExpanded = false; onTogglePin() }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(if (isMuted) R.string.unmute_chat else R.string.mute_chat)) },
                            leadingIcon = {
                                Icon(if (isMuted) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff, null)
                            },
                            onClick = { menuExpanded = false; onToggleMute() }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(if (isArchived) R.string.unarchive_chat else R.string.archive_chat)) },
                            leadingIcon = {
                                Icon(if (isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive, null)
                            },
                            onClick = { menuExpanded = false; onToggleArchive() }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.open_profile_label)) },
                            leadingIcon = { Icon(Icons.Rounded.Person, null) },
                            onClick = { menuExpanded = false; onOpenProfile() }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.clear_chat), color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Rounded.DeleteSweep, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { menuExpanded = false; onClearHistory() }
                        )
                    }
                }
            }
            HorizontalDivider(
                modifier = Modifier.padding(start = 88.dp, end = 20.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GroupRow(
    group: GroupChat,
    myUid: String,
    isArabic: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleArchive: () -> Unit,
    onToggleMute: () -> Unit,
    onClearHistory: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val unread = group.unreadFor(myUid)
    val isPinned = group.isPinnedFor(myUid)
    val isArchived = group.isArchivedFor(myUid)
    val isMuted = group.isMutedFor(myUid)

    val preview = when {
        group.lastMessageText.isBlank() -> if (isArabic) "مجموعة جديدة" else "New group"
        group.lastMessageSenderUid == myUid -> "${stringResource(R.string.you_label)}: ${group.lastMessageText}"
        !group.lastMessageSenderName.isNullOrBlank() && group.lastMessageType != "SYSTEM" ->
            "${group.lastMessageSenderName}: ${group.lastMessageText}"
        else -> group.lastMessageText
    }

    Surface(
        color = if (isPinned) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
        else MaterialTheme.colorScheme.background,
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = { menuExpanded = true })
            .testTag("group_row_${group.id}")
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VyroAvatar(
                    displayName = group.name,
                    colorHex = group.avatarColor,
                    photoDataUrl = group.photoDataUrl,
                    size = 54.dp
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Groups, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = group.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (isPinned) {
                            Icon(Icons.Rounded.PushPin, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        if (isMuted) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeOff, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = VyroValidation.formatMessageTime(group.lastMessageAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (unread > 0 && !isMuted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = preview,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (unread > 0) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (unread > 0) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (unread > 0) {
                            Spacer(modifier = Modifier.width(8.dp))
                            VyroCountBadge(
                                count = unread,
                                containerColor = if (isMuted) MaterialTheme.colorScheme.outlineVariant else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Options", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(if (isPinned) R.string.unpin_chat else R.string.pin_chat)) },
                            leadingIcon = { Icon(Icons.Rounded.PushPin, null) },
                            onClick = { menuExpanded = false; onTogglePin() }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(if (isMuted) R.string.unmute_chat else R.string.mute_chat)) },
                            leadingIcon = { Icon(if (isMuted) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff, null) },
                            onClick = { menuExpanded = false; onToggleMute() }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(if (isArchived) R.string.unarchive_chat else R.string.archive_chat)) },
                            leadingIcon = { Icon(if (isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive, null) },
                            onClick = { menuExpanded = false; onToggleArchive() }
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.clear_chat), color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Rounded.DeleteSweep, null, tint = MaterialTheme.colorScheme.error) },
                            onClick = { menuExpanded = false; onClearHistory() }
                        )
                    }
                }
            }
            HorizontalDivider(
                modifier = Modifier.padding(start = 88.dp, end = 20.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )
        }
    }
}
