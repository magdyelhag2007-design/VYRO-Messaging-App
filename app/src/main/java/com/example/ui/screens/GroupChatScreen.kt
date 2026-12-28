package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.VyroValidation
import com.example.domain.model.FriendEntry
import com.example.domain.model.GroupChat
import com.example.domain.model.GroupMessage
import com.example.domain.model.GroupRole
import com.example.domain.model.UserAccount
import com.example.presentation.GroupChatViewModel
import com.example.ui.components.VyroAvatar
import kotlinx.coroutines.launch

private val QuickGroupReactions = listOf("❤️", "😂", "👍", "😮", "😢", "🔥")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupChatScreen(
    vm: GroupChatViewModel,
    me: UserAccount,
    allFriends: List<FriendEntry>,
    allGroups: List<GroupChat>,
    isArabic: Boolean,
    onBack: () -> Unit,
    onForwardToGroup: (targetGroup: GroupChat, text: String) -> Unit,
    onShowToast: (String) -> Unit
) {
    var showInfo by remember { mutableStateOf(false) }
    val group by vm.groupState.collectAsStateWithLifecycle()
    val messagesMeta by vm.messagesState.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val replyingTo by vm.replyingTo.collectAsStateWithLifecycle()
    val editingMessage by vm.editingMessage.collectAsStateWithLifecycle()
    val errorMsg by vm.errorMessage.collectAsStateWithLifecycle()
    val infoMsg by vm.infoMessage.collectAsStateWithLifecycle()

    LaunchedEffect(errorMsg) {
        errorMsg?.let { onShowToast(it); vm.clearError() }
    }
    LaunchedEffect(infoMsg) {
        infoMsg?.let { onShowToast(it); vm.clearInfo() }
    }

    val activeGroup = group
    if (showInfo && activeGroup != null) {
        GroupInfoScreen(
            group = activeGroup,
            myUid = me.userId,
            allFriends = allFriends,
            isArabic = isArabic,
            onBack = { showInfo = false },
            onUpdateInfo = { name, desc, color, photo ->
                vm.updateInfo(
                    actor = me,
                    newName = name,
                    newDesc = desc,
                    newColor = color,
                    newPhotoDataUrl = photo,
                    systemText = if (isArabic) "قام ${me.displayName} بتحديث معلومات المجموعة" else "${me.displayName} updated group info",
                    isArabic = isArabic
                )
            },
            onAddMembers = { friends ->
                val names = friends.joinToString(", ") { it.displayName }
                vm.addMembers(
                    actor = me,
                    friends = friends,
                    systemText = if (isArabic) "أضاف ${me.displayName}: $names" else "${me.displayName} added $names",
                    isArabic = isArabic
                )
            },
            onRemoveMember = { targetUid ->
                val name = activeGroup.memberDisplayName(targetUid)
                vm.removeMember(
                    actor = me,
                    targetUid = targetUid,
                    systemText = if (isArabic) "أزال ${me.displayName} العضو $name" else "${me.displayName} removed $name",
                    isArabic = isArabic
                )
            },
            onToggleAdmin = { targetUid, promote ->
                val name = activeGroup.memberDisplayName(targetUid)
                vm.setMemberAdminRole(
                    actor = me,
                    targetUid = targetUid,
                    promote = promote,
                    systemText = if (promote) {
                        if (isArabic) "تمت ترقية $name إلى مشرف" else "$name is now an admin"
                    } else {
                        if (isArabic) "تمت إزالة صلاحية الإشراف من $name" else "$name is no longer an admin"
                    }
                )
            },
            onTransferOwnership = { targetUid ->
                val name = activeGroup.memberDisplayName(targetUid)
                vm.transferOwnership(
                    actor = me,
                    newCreatorUid = targetUid,
                    systemText = if (isArabic) "نقل ${me.displayName} ملكية المجموعة إلى $name" else "${me.displayName} transferred ownership to $name",
                    isArabic = isArabic
                )
            },
            onUpdatePermissions = vm::updatePermissions,
            onToggleInviteEnabled = vm::setInviteEnabled,
            onRegenerateInvite = { vm.regenerateInviteCode(isArabic) },
            onToggleMuted = vm::setMuted,
            onTogglePinned = vm::setPinned,
            onToggleArchived = vm::setArchived,
            onLeaveGroup = {
                vm.leaveGroup(
                    me = me,
                    systemText = if (isArabic) "غادر ${me.displayName} المجموعة" else "${me.displayName} left the group",
                    onLeft = onBack
                )
            },
            onShowToast = onShowToast
        )
        return
    }

    BackHandler { onBack() }

    val context = LocalContext.current
    val clipboard = remember(context) { context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    var inputText by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    var menuExpanded by remember { mutableStateOf(false) }
    var selectedMessage by remember { mutableStateOf<GroupMessage?>(null) }
    var receiptMessage by remember { mutableStateOf<GroupMessage?>(null) }
    var forwardText by remember { mutableStateOf<String?>(null) }
    var confirmClear by remember { mutableStateOf(false) }

    LaunchedEffect(editingMessage?.id) {
        editingMessage?.let { inputText = it.text }
    }

    val clearedMs = activeGroup?.clearedTimestampFor(me.userId)?.toDate()?.time ?: 0L
    val visibleMessages = remember(messagesMeta, searchQuery, clearedMs, me.userId) {
        val q = searchQuery.trim().lowercase()
        messagesMeta.filter { item ->
            val m = item.message
            !m.isHiddenFor(me.userId) &&
                (clearedMs == 0L || (m.createdAt?.toDate()?.time ?: Long.MAX_VALUE) > clearedMs) &&
                (q.isEmpty() || m.text.lowercase().contains(q) || m.senderName.lowercase().contains(q))
        }
    }

    LaunchedEffect(visibleMessages.size, activeGroup?.id) {
        vm.markVisibleAsRead(visibleMessages.map { it.message })
        if (visibleMessages.isNotEmpty() && searchQuery.isEmpty()) {
            listState.animateScrollToItem(visibleMessages.lastIndex)
        }
    }

    val mentionCandidates = remember(inputText, activeGroup) {
        val g = activeGroup ?: return@remember emptyList()
        val atIdx = inputText.lastIndexOf('@')
        if (atIdx < 0) return@remember emptyList()
        val token = inputText.substring(atIdx + 1)
        if (token.contains(' ')) return@remember emptyList()
        g.memberUids.filter { it != me.userId }
            .map { uid -> Triple(uid, g.memberDisplayName(uid), g.memberUsername(uid)) }
            .filter { (_, name, handle) ->
                token.isEmpty() || handle.contains(token, ignoreCase = true) || name.contains(token, ignoreCase = true)
            }
            .take(5)
    }

    val canSend = activeGroup?.canSendMessages(me.userId) ?: true
    val myRole = activeGroup?.roleOf(me.userId) ?: GroupRole.MEMBER
    val isMod = myRole == GroupRole.CREATOR || myRole == GroupRole.ADMIN

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = {
                    if (searchOpen) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = vm::updateSearchQuery,
                            placeholder = { Text(if (isArabic) "ابحث داخل المجموعة…" else "Search messages…") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("group_search_input")
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { if (activeGroup != null) showInfo = true }
                                .testTag("group_header_info_button")
                        ) {
                            VyroAvatar(
                                displayName = activeGroup?.name ?: "G",
                                colorHex = activeGroup?.avatarColor ?: "#009E66",
                                photoDataUrl = activeGroup?.photoDataUrl,
                                size = 40.dp
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeGroup?.name ?: "…",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isArabic) "${activeGroup?.memberUids?.size ?: 0} عضو · اضغط للتفاصيل"
                                    else "${activeGroup?.memberUids?.size ?: 0} members · tap for info",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (searchOpen) { searchOpen = false; vm.updateSearchQuery("") } else onBack()
                        },
                        modifier = Modifier.testTag("group_chat_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { searchOpen = !searchOpen }) {
                        Icon(if (searchOpen) Icons.Rounded.Close else Icons.Rounded.Search, contentDescription = "Search")
                    }
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Menu")
                        }
                        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text(if (isArabic) "معلومات المجموعة" else "Group info") },
                                leadingIcon = { Icon(Icons.Rounded.Info, null) },
                                onClick = { menuExpanded = false; showInfo = true }
                            )
                            activeGroup?.let { g ->
                                DropdownMenuItem(
                                    text = { Text(if (g.isMutedFor(me.userId)) (if (isArabic) "إلغاء الكتم" else "Unmute") else (if (isArabic) "كتم" else "Mute")) },
                                    leadingIcon = { Icon(if (g.isMutedFor(me.userId)) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff, null) },
                                    onClick = { menuExpanded = false; vm.setMuted(!g.isMutedFor(me.userId)) }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (g.isPinnedFor(me.userId)) (if (isArabic) "إلغاء التثبيت" else "Unpin") else (if (isArabic) "تثبيت" else "Pin")) },
                                    leadingIcon = { Icon(Icons.Rounded.PushPin, null) },
                                    onClick = { menuExpanded = false; vm.setPinned(!g.isPinnedFor(me.userId)) }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (g.isArchivedFor(me.userId)) (if (isArabic) "إلغاء الأرشفة" else "Unarchive") else (if (isArabic) "أرشفة" else "Archive")) },
                                    leadingIcon = { Icon(Icons.Rounded.Archive, null) },
                                    onClick = { menuExpanded = false; vm.setArchived(!g.isArchivedFor(me.userId)) }
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(if (isArabic) "مسح المحادثة" else "Clear chat") },
                                leadingIcon = { Icon(Icons.Rounded.DeleteSweep, null) },
                                onClick = { menuExpanded = false; confirmClear = true }
                            )
                            if (activeGroup != null && (!activeGroup.isCreator(me.userId) || activeGroup.memberUids.size <= 1)) {
                                DropdownMenuItem(
                                    text = { Text(if (isArabic) "مغادرة المجموعة" else "Leave group", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.ExitToApp, null, tint = MaterialTheme.colorScheme.error) },
                                    onClick = {
                                        menuExpanded = false
                                        vm.leaveGroup(
                                            me = me,
                                            systemText = if (isArabic) "غادر ${me.displayName} المجموعة" else "${me.displayName} left the group",
                                            onLeft = onBack
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Pinned Message Banner
            activeGroup?.pinnedMessageText?.takeIf { it.isNotBlank() }?.let { pinnedText ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            val idx = visibleMessages.indexOfFirst { it.message.id == activeGroup.pinnedMessageId }
                            if (idx >= 0) scope.launch { listState.animateScrollToItem(idx) }
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.PushPin, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(pinnedText, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    }
                }
            }

            // Messages List
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                itemsIndexed(visibleMessages, key = { _, it -> it.message.id }) { idx, item ->
                    val msg = item.message
                    val prev = visibleMessages.getOrNull(idx - 1)?.message
                    if (prev == null || VyroValidation.dayBucketKey(prev.createdAt) != VyroValidation.dayBucketKey(msg.createdAt)) {
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    text = VyroValidation.formatDateSeparator(msg.createdAt, isArabic),
                                    style = MaterialTheme.typography.labelSmall,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    if (msg.isSystem()) {
                        Box(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), contentAlignment = Alignment.Center) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                            ) {
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }
                    } else {
                        GroupMessageBubble(
                            msg = msg,
                            isMine = msg.senderUid == me.userId,
                            isPending = item.isPendingWrite,
                            totalMembers = activeGroup?.memberUids?.size ?: 1,
                            isArabic = isArabic,
                            onReplyClick = { replyId ->
                                val targetIdx = visibleMessages.indexOfFirst { it.message.id == replyId }
                                if (targetIdx >= 0) scope.launch { listState.animateScrollToItem(targetIdx) }
                            },
                            onClick = { selectedMessage = msg }
                        )
                    }
                }
            }

            // @mention Autocomplete Strip
            if (mentionCandidates.isNotEmpty() && canSend) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(mentionCandidates, key = { it.first }) { (_, name, handle) ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.clickable {
                                val atIdx = inputText.lastIndexOf('@')
                                if (atIdx >= 0) {
                                    inputText = inputText.substring(0, atIdx) + "@$handle "
                                }
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.AlternateEmail, null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(name, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Reply / Edit Preview Strip
            val previewBanner = editingMessage?.let { (if (isArabic) "تعديل الرسالة" else "Editing") to it.text }
                ?: replyingTo?.let { "${it.senderName}" to it.text }
            if (previewBanner != null) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(previewBanner.first, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                            Text(previewBanner.second, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = { vm.cancelReply(); vm.cancelEdit(); inputText = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Cancel")
                        }
                    }
                }
            }

            // Composer or Admins-Only Banner
            if (!canSend) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Lock, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isArabic) "المشرفون فقط يمكنهم إرسال الرسائل هنا" else "Only admins can send messages",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { if (it.length <= 2000) inputText = it },
                            placeholder = { Text(if (isArabic) "اكتب رسالة (استخدم @ للإشارة)…" else "Message (use @ to mention)…") },
                            maxLines = 4,
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("group_message_input")
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = if (inputText.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(enabled = inputText.isNotBlank()) {
                                    val txt = inputText
                                    inputText = ""
                                    vm.sendMessage(me, txt)
                                }
                                .testTag("group_send_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send",
                                    tint = if (inputText.isNotBlank()) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Message Action Dialog
    selectedMessage?.let { msg ->
        val isMine = msg.senderUid == me.userId
        val canDeleteEveryone = !msg.deletedForEveryone && (isMine || isMod)
        AlertDialog(
            onDismissRequest = { selectedMessage = null },
            title = {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(QuickGroupReactions) { emoji ->
                        Surface(
                            shape = CircleShape,
                            color = if (msg.reactions[me.userId] == emoji) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.clickable {
                                vm.toggleReaction(msg, emoji)
                                selectedMessage = null
                            }
                        ) {
                            Text(emoji, fontSize = 20.sp, modifier = Modifier.padding(8.dp))
                        }
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    if (!msg.deletedForEveryone) {
                        ActionRow(Icons.AutoMirrored.Rounded.Reply, if (isArabic) "رد" else "Reply") {
                            vm.startReply(msg); selectedMessage = null
                        }
                        ActionRow(Icons.Rounded.ContentCopy, if (isArabic) "نسخ" else "Copy") {
                            clipboard.setPrimaryClip(ClipData.newPlainText("vyro_group_message", msg.text))
                            onShowToast(if (isArabic) "تم النسخ" else "Copied")
                            selectedMessage = null
                        }
                        ActionRow(Icons.AutoMirrored.Rounded.Forward, if (isArabic) "تحويل لمجموعة" else "Forward to group") {
                            forwardText = msg.text; selectedMessage = null
                        }
                        ActionRow(Icons.Rounded.PushPin, if (msg.pinned) (if (isArabic) "إلغاء التثبيت" else "Unpin") else (if (isArabic) "تثبيت" else "Pin")) {
                            vm.togglePin(msg, !msg.pinned); selectedMessage = null
                        }
                        if (isMine) {
                            ActionRow(Icons.Rounded.Edit, if (isArabic) "تعديل" else "Edit") {
                                vm.startEdit(msg); selectedMessage = null
                            }
                            ActionRow(Icons.Rounded.DoneAll, if (isArabic) "معلومات القراءة" else "Read info") {
                                receiptMessage = msg; selectedMessage = null
                            }
                        }
                    }
                    ActionRow(Icons.Rounded.Delete, if (isArabic) "حذف لديّ" else "Delete for me") {
                        vm.deleteForMe(msg.id); selectedMessage = null
                    }
                    if (canDeleteEveryone) {
                        ActionRow(Icons.Rounded.Delete, if (isArabic) "حذف للجميع" else "Delete for everyone", isDestructive = true) {
                            vm.deleteForEveryone(msg); selectedMessage = null
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedMessage = null }) { Text(if (isArabic) "إغلاق" else "Close") }
            }
        )
    }

    // Read Receipts Dialog
    receiptMessage?.let { msg ->
        val g = activeGroup
        val readNames = msg.readByUids.filter { it != me.userId }.map { g?.memberDisplayName(it) ?: it }
        AlertDialog(
            onDismissRequest = { receiptMessage = null },
            title = { Text(if (isArabic) "معلومات القراءة" else "Message read info") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isArabic) "قرأها (${readNames.size})" else "Read by (${readNames.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (readNames.isEmpty()) {
                        Text(if (isArabic) "لم يقرأها أحد بعد" else "No one has read this yet", style = MaterialTheme.typography.bodySmall)
                    } else {
                        readNames.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { receiptMessage = null }) { Text(if (isArabic) "حسنًا" else "OK") }
            }
        )
    }

    // Forward to group dialog
    forwardText?.let { text ->
        GroupForwardPickerDialog(
            groups = allGroups,
            excludeGroupId = activeGroup?.id.orEmpty(),
            isArabic = isArabic,
            onDismiss = { forwardText = null },
            onSelectGroup = { target ->
                onForwardToGroup(target, text)
                forwardText = null
            }
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(if (isArabic) "مسح سجل المجموعة؟" else "Clear group history?") },
            text = { Text(if (isArabic) "سيتم إخفاء الرسائل السابقة لديك فقط." else "Previous messages will only be hidden on your side.") },
            confirmButton = {
                TextButton(onClick = { vm.clearHistory(); confirmClear = false }) {
                    Text(if (isArabic) "مسح" else "Clear", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(if (isArabic) "إلغاء" else "Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GroupMessageBubble(
    msg: GroupMessage,
    isMine: Boolean,
    isPending: Boolean,
    totalMembers: Int,
    isArabic: Boolean,
    onReplyClick: (String) -> Unit,
    onClick: () -> Unit
) {
    val senderColor = VyroValidation.safeHexColor(msg.senderAvatarColor)
    val othersCount = (totalMembers - 1).coerceAtLeast(1)
    val readCount = msg.readByUids.count { it != msg.senderUid }

    val formattedText = remember(msg.text) {
        buildAnnotatedString {
            append(msg.text)
            Regex("@[a-zA-Z0-9_]{3,24}").findAll(msg.text).forEach { match ->
                addStyle(
                    SpanStyle(fontWeight = FontWeight.Bold, color = if (isMine) Color(0xFFD1FAE5) else Color(0xFF007A4F)),
                    match.range.first,
                    match.range.last + 1
                )
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isMine) {
            VyroAvatar(displayName = msg.senderName, colorHex = msg.senderAvatarColor, size = 30.dp)
            Spacer(modifier = Modifier.width(6.dp))
        }
        Column(horizontalAlignment = if (isMine) Alignment.End else Alignment.Start) {
            Surface(
                shape = RoundedCornerShape(
                    topStart = 16.dp,
                    topEnd = 16.dp,
                    bottomStart = if (isMine) 16.dp else 4.dp,
                    bottomEnd = if (isMine) 4.dp else 16.dp
                ),
                color = if (isMine) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = if (isMine) 0.dp else 1.dp,
                modifier = Modifier
                    .widthIn(max = 290.dp)
                    .combinedClickable(onClick = onClick, onLongClick = onClick)
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    if (!isMine) {
                        Text(
                            text = msg.senderName,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = senderColor
                        )
                    }
                    if (msg.forwarded) {
                        Text(
                            text = if (isArabic) "↳ محوّلة" else "↳ Forwarded",
                            style = MaterialTheme.typography.labelSmall,
                            fontStyle = FontStyle.Italic,
                            color = if (isMine) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (!msg.replyToText.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isMine) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .padding(vertical = 4.dp)
                                .clickable { msg.replyToMessageId?.let(onReplyClick) }
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                                Text(
                                    msg.replyToSenderName.orEmpty(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isMine) Color.White else MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    msg.replyToText,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = if (isMine) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    if (msg.deletedForEveryone) {
                        Text(
                            text = if (isArabic) "🚫 تم حذف هذه الرسالة" else "🚫 This message was deleted",
                            fontStyle = FontStyle.Italic,
                            color = if (isMine) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        Text(
                            text = formattedText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isMine) Color.White else MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        if (msg.pinned) {
                            Icon(Icons.Rounded.PushPin, null, modifier = Modifier.size(11.dp), tint = if (isMine) Color.White.copy(0.8f) else MaterialTheme.colorScheme.primary)
                        }
                        if (msg.edited && !msg.deletedForEveryone) {
                            Text(
                                text = if (isArabic) "معدّلة" else "edited",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = if (isMine) Color.White.copy(0.75f) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = VyroValidation.formatMessageTime(msg.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 10.sp,
                            color = if (isMine) Color.White.copy(0.82f) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (isMine && !msg.deletedForEveryone) {
                            Icon(
                                imageVector = Icons.Rounded.DoneAll,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = when {
                                    isPending -> Color.White.copy(0.45f)
                                    readCount >= othersCount -> Color(0xFF67E8F9)
                                    else -> Color.White.copy(0.75f)
                                }
                            )
                        }
                    }
                }
            }
            if (msg.reactions.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Text(
                        text = msg.reactions.values.groupingBy { it }.eachCount().entries.joinToString(" ") { "${it.key}${if (it.value > 1) it.value else ""}" },
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    isDestructive: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(label, color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyLarge)
    }
}
