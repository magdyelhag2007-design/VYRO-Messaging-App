package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.VyroValidation
import com.example.domain.model.FriendEntry
import com.example.domain.model.GroupChat
import com.example.domain.model.GroupRole
import com.example.ui.components.VyroAvatar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupInfoScreen(
    group: GroupChat,
    myUid: String,
    allFriends: List<FriendEntry>,
    isArabic: Boolean,
    onBack: () -> Unit,
    onUpdateInfo: (name: String, description: String, color: String, photoDataUrl: String?) -> Unit,
    onAddMembers: (List<FriendEntry>) -> Unit,
    onRemoveMember: (targetUid: String) -> Unit,
    onToggleAdmin: (targetUid: String, promote: Boolean) -> Unit,
    onTransferOwnership: (newCreatorUid: String) -> Unit,
    onUpdatePermissions: (onlyAdminsEdit: Boolean, onlyAdminsSend: Boolean) -> Unit,
    onToggleInviteEnabled: (Boolean) -> Unit,
    onRegenerateInvite: () -> Unit,
    onToggleMuted: (Boolean) -> Unit,
    onTogglePinned: (Boolean) -> Unit,
    onToggleArchived: (Boolean) -> Unit,
    onLeaveGroup: () -> Unit,
    onShowToast: (String) -> Unit
) {
    BackHandler { onBack() }

    val context = LocalContext.current
    val clipboard = remember(context) { context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager }
    val myRole = group.roleOf(myUid)
    val isCreator = myRole == GroupRole.CREATOR
    val canEditInfo = group.canEditInfo(myUid)
    val canManageMembers = group.canManageMembers(myUid)

    var showEditDialog by remember { mutableStateOf(false) }
    var showAddMembersDialog by remember { mutableStateOf(false) }
    var confirmLeave by remember { mutableStateOf(false) }
    var transferTargetUid by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && canEditInfo) {
            val encoded = VyroValidation.encodeCompressedAvatar(context, uri)
            if (encoded != null) {
                onUpdateInfo(group.name, group.description, group.avatarColor, encoded)
            }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text(if (isArabic) "معلومات المجموعة" else "Group info") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("group_info_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (canEditInfo) {
                        IconButton(onClick = { showEditDialog = true }, modifier = Modifier.testTag("group_info_edit_button")) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit")
                        }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Header Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(20.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(86.dp)
                                .clickable(enabled = canEditInfo) {
                                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }
                        ) {
                            VyroAvatar(
                                displayName = group.name,
                                colorHex = group.avatarColor,
                                photoDataUrl = group.photoDataUrl,
                                size = 86.dp
                            )
                            if (canEditInfo) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(28.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Rounded.AddAPhoto, null, tint = Color.White, modifier = Modifier.size(15.dp))
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(group.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (isArabic) "مجموعة · ${group.memberUids.size} عضو" else "Group · ${group.memberUids.size} members",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (group.description.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = group.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Quick Toggles (Per User)
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        ToggleRow(
                            icon = Icons.Rounded.NotificationsOff,
                            label = if (isArabic) "كتم الإشعارات" else "Mute notifications",
                            checked = group.isMutedFor(myUid),
                            onCheckedChange = onToggleMuted
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ToggleRow(
                            icon = Icons.Rounded.PushPin,
                            label = if (isArabic) "تثبيت المجموعة" else "Pin group",
                            checked = group.isPinnedFor(myUid),
                            onCheckedChange = onTogglePinned
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        ToggleRow(
                            icon = Icons.Rounded.Archive,
                            label = if (isArabic) "أرشفة المجموعة" else "Archive group",
                            checked = group.isArchivedFor(myUid),
                            onCheckedChange = onToggleArchived
                        )
                    }
                }
            }

            // Creator Permissions Panel
            if (isCreator) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(vertical = 8.dp)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.Shield, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (isArabic) "صلاحيات المجموعة (المنشئ فقط)" else "Group permissions (Creator only)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            ToggleRow(
                                icon = Icons.Rounded.Edit,
                                label = if (isArabic) "المشرفون فقط يعدّلون المعلومات" else "Only admins edit info",
                                checked = group.onlyAdminsEditInfo,
                                onCheckedChange = { onUpdatePermissions(it, group.onlyAdminsSendMessages) }
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            ToggleRow(
                                icon = Icons.Rounded.AdminPanelSettings,
                                label = if (isArabic) "المشرفون فقط يرسلون الرسائل" else "Only admins send messages",
                                checked = group.onlyAdminsSendMessages,
                                onCheckedChange = { onUpdatePermissions(group.onlyAdminsEditInfo, it) }
                            )
                        }
                    }
                }
            }

            // Invite Code Card
            if (group.inviteCode.isNotBlank() && (canManageMembers || group.inviteEnabled)) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Link, null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isArabic) "رمز الدعوة" else "Invite code",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                }
                                if (isCreator) {
                                    Switch(
                                        checked = group.inviteEnabled,
                                        onCheckedChange = onToggleInviteEnabled
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = if (group.inviteEnabled) group.inviteCode else (if (isArabic) "الرمز معطّل" else "Invite revoked"),
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        color = if (group.inviteEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row {
                                        if (group.inviteEnabled) {
                                            IconButton(
                                                onClick = {
                                                    clipboard.setPrimaryClip(ClipData.newPlainText("vyro_invite_code", group.inviteCode))
                                                    onShowToast(if (isArabic) "تم نسخ رمز الدعوة" else "Invite code copied")
                                                }
                                            ) {
                                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy")
                                            }
                                        }
                                        if (isCreator) {
                                            IconButton(onClick = onRegenerateInvite) {
                                                Icon(Icons.Rounded.Refresh, contentDescription = "Regenerate")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Members Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isArabic) "الأعضاء (${group.memberUids.size})" else "Members (${group.memberUids.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (canManageMembers) {
                        OutlinedButton(
                            onClick = { showAddMembersDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("group_add_members_button")
                        ) {
                            Icon(Icons.Rounded.PersonAdd, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isArabic) "إضافة" else "Add")
                        }
                    }
                }
            }

            // Member Rows
            items(group.memberUids.sortedBy { group.roleOf(it).ordinal }, key = { it }) { uid ->
                val role = group.roleOf(uid)
                val name = group.memberDisplayName(uid)
                val handle = group.memberUsername(uid)
                val isMe = uid == myUid
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VyroAvatar(displayName = name, colorHex = group.memberColor(uid), size = 44.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = if (isMe) "$name (${if (isArabic) "أنت" else "You"})" else name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                if (role != GroupRole.MEMBER) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (role == GroupRole.CREATOR) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = when (role) {
                                                GroupRole.CREATOR -> if (isArabic) "المنشئ" else "Creator"
                                                GroupRole.ADMIN -> if (isArabic) "مشرف" else "Admin"
                                                GroupRole.MEMBER -> ""
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (role == GroupRole.CREATOR) MaterialTheme.colorScheme.onPrimaryContainer
                                            else MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            if (handle.isNotBlank()) {
                                Text(
                                    VyroValidation.formatHandle(handle),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (!isMe && canManageMembers && role != GroupRole.CREATOR) {
                            if (isCreator) {
                                IconButton(onClick = { onToggleAdmin(uid, role != GroupRole.ADMIN) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = if (role == GroupRole.ADMIN) "Demote" else "Promote",
                                        tint = if (role == GroupRole.ADMIN) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { transferTargetUid = uid }) {
                                    Icon(Icons.Rounded.SwapHoriz, contentDescription = "Transfer ownership")
                                }
                            }
                            IconButton(onClick = { onRemoveMember(uid) }) {
                                Icon(Icons.Rounded.PersonRemove, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }

            // Leave Group Button
            item {
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        if (isCreator && group.memberUids.size > 1) {
                            onShowToast(
                                if (isArabic) "انقل ملكية المجموعة أولًا قبل المغادرة"
                                else "Transfer ownership before leaving"
                            )
                        } else {
                            confirmLeave = true
                        }
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("group_leave_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.ExitToApp, null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (isArabic) "مغادرة المجموعة" else "Leave group")
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    if (showEditDialog) {
        var newName by remember { mutableStateOf(group.name) }
        var newDesc by remember { mutableStateOf(group.description) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text(if (isArabic) "تعديل معلومات المجموعة" else "Edit group info") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { if (it.length <= VyroValidation.MAX_GROUP_NAME_LENGTH) newName = it },
                        label = { Text(if (isArabic) "اسم المجموعة" else "Name") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = newDesc,
                        onValueChange = { if (it.length <= VyroValidation.MAX_GROUP_DESCRIPTION_LENGTH) newDesc = it },
                        label = { Text(if (isArabic) "الوصف" else "Description") },
                        maxLines = 3
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateInfo(newName, newDesc, group.avatarColor, group.photoDataUrl)
                        showEditDialog = false
                    },
                    enabled = VyroValidation.isValidGroupName(newName)
                ) {
                    Text(if (isArabic) "حفظ" else "Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text(if (isArabic) "إلغاء" else "Cancel") }
            }
        )
    }

    if (showAddMembersDialog) {
        val candidates = remember(allFriends, group.memberUids) {
            allFriends.filter { it.friendUid !in group.memberUids }
        }
        var selected by remember { mutableStateOf(setOf<String>()) }
        AlertDialog(
            onDismissRequest = { showAddMembersDialog = false },
            title = { Text(if (isArabic) "إضافة أعضاء" else "Add members") },
            text = {
                if (candidates.isEmpty()) {
                    Text(if (isArabic) "كل أصدقائك أعضاء بالفعل." else "All your friends are already in this group.")
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        items(candidates, key = { it.friendUid }) { f ->
                            val checked = f.friendUid in selected
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selected = if (checked) selected - f.friendUid else selected + f.friendUid }
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                VyroAvatar(displayName = f.displayName, colorHex = f.avatarColor, size = 36.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(f.displayName, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Checkbox(checked = checked, onCheckedChange = { on -> selected = if (on) selected + f.friendUid else selected - f.friendUid })
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddMembers(candidates.filter { it.friendUid in selected })
                        showAddMembersDialog = false
                    },
                    enabled = selected.isNotEmpty()
                ) {
                    Text(if (isArabic) "إضافة (${selected.size})" else "Add (${selected.size})")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddMembersDialog = false }) { Text(if (isArabic) "إلغاء" else "Cancel") }
            }
        )
    }

    if (confirmLeave) {
        AlertDialog(
            onDismissRequest = { confirmLeave = false },
            title = { Text(if (isArabic) "مغادرة المجموعة؟" else "Leave group?") },
            text = { Text(if (isArabic) "لن تتمكن من إرسال أو استقبال رسائل جديدة في ${group.name}." else "You will stop receiving messages in ${group.name}.") },
            confirmButton = {
                Button(
                    onClick = { confirmLeave = false; onLeaveGroup() },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(if (isArabic) "مغادرة" else "Leave") }
            },
            dismissButton = {
                TextButton(onClick = { confirmLeave = false }) { Text(if (isArabic) "إلغاء" else "Cancel") }
            }
        )
    }

    transferTargetUid?.let { target ->
        AlertDialog(
            onDismissRequest = { transferTargetUid = null },
            title = { Text(if (isArabic) "نقل ملكية المجموعة" else "Transfer ownership") },
            text = {
                Text(
                    if (isArabic) "هل تريد نقل ملكية المجموعة إلى ${group.memberDisplayName(target)}؟ ستصبح مشرفًا بعدها."
                    else "Transfer creator role to ${group.memberDisplayName(target)}? You will remain an admin."
                )
            },
            confirmButton = {
                Button(onClick = { onTransferOwnership(target); transferTargetUid = null }) {
                    Text(if (isArabic) "تأكيد النقل" else "Transfer")
                }
            },
            dismissButton = {
                TextButton(onClick = { transferTargetUid = null }) { Text(if (isArabic) "إلغاء" else "Cancel") }
            }
        )
    }
}

@Composable
private fun ToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
