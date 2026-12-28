package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.VyroValidation
import com.example.domain.model.FriendEntry
import com.example.domain.model.GroupChat
import com.example.ui.components.VyroAvatar

private val GroupAvatarPalette = listOf(
    "#009E66", "#0D9488", "#0284C7", "#2563EB", "#7C3AED", "#DB2777", "#EA580C", "#475569"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateGroupSheet(
    friends: List<FriendEntry>,
    isArabic: Boolean,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onCreate: (name: String, description: String, avatarColor: String, photoDataUrl: String?, selected: List<FriendEntry>) -> Unit
) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var avatarColor by remember { mutableStateOf(GroupAvatarPalette.first()) }
    var photoDataUrl by remember { mutableStateOf<String?>(null) }
    var selectedUids by remember { mutableStateOf(setOf<String>()) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            photoDataUrl = VyroValidation.encodeCompressedAvatar(context, uri)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.GroupAdd, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (isArabic) "مجموعة جديدة" else "New group",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(14.dp))

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clickable {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                        .testTag("create_group_photo_button"),
                    contentAlignment = Alignment.Center
                ) {
                    VyroAvatar(
                        displayName = name.ifBlank { "G" },
                        colorHex = avatarColor,
                        photoDataUrl = photoDataUrl,
                        size = 64.dp
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(24.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.AddAPhoto, null, tint = Color.White, modifier = Modifier.size(13.dp))
                        }
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= VyroValidation.MAX_GROUP_NAME_LENGTH) name = it },
                    label = { Text(if (isArabic) "اسم المجموعة" else "Group name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("create_group_name_input")
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = description,
                onValueChange = { if (it.length <= VyroValidation.MAX_GROUP_DESCRIPTION_LENGTH) description = it },
                label = { Text(if (isArabic) "وصف المجموعة (اختياري)" else "Description (optional)") },
                maxLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_group_desc_input")
            )
            Spacer(modifier = Modifier.height(10.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(GroupAvatarPalette) { hex ->
                    val selected = hex == avatarColor
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(VyroValidation.safeHexColor(hex))
                            .border(
                                width = if (selected) 2.5.dp else 0.dp,
                                color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                shape = CircleShape
                            )
                            .clickable { avatarColor = hex },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = if (isArabic) "اختر الأعضاء من أصدقائك (${selectedUids.size})" else "Select members from friends (${selectedUids.size})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))

            if (friends.isEmpty()) {
                Text(
                    text = if (isArabic) "لا يوجد أصدقاء بعد. يمكنك إنشاء المجموعة ثم مشاركة رمز الدعوة." else "No friends yet. You can create the group and share the invite code.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(friends, key = { it.friendUid }) { friend ->
                        val checked = friend.friendUid in selectedUids
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (checked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedUids = if (checked) selectedUids - friend.friendUid
                                    else selectedUids + friend.friendUid
                                }
                                .testTag("create_group_member_${friend.username}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                VyroAvatar(
                                    displayName = friend.displayName,
                                    colorHex = friend.avatarColor,
                                    photoDataUrl = friend.photoDataUrl,
                                    size = 38.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(friend.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(VyroValidation.formatHandle(friend.username), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { on ->
                                        selectedUids = if (on) selectedUids + friend.friendUid
                                        else selectedUids - friend.friendUid
                                    }
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = {
                    val chosen = friends.filter { it.friendUid in selectedUids }
                    onCreate(name, description, avatarColor, photoDataUrl, chosen)
                },
                enabled = VyroValidation.isValidGroupName(name) && !isSaving,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("create_group_submit_button")
            ) {
                Text(if (isArabic) "إنشاء المجموعة" else "Create group")
            }
        }
    }
}

@Composable
fun JoinGroupByCodeDialog(
    isArabic: Boolean,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onJoin: (String) -> Unit
) {
    var code by remember { mutableStateOf("") }
    val normalized = VyroValidation.normalizeInviteCode(code)

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.QrCode2, null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text(if (isArabic) "الانضمام برمز دعوة" else "Join with invite code") },
        text = {
            Column {
                Text(
                    text = if (isArabic) "أدخل رمز دعوة المجموعة (6–24 حرفًا ورقمًا)." else "Enter the group invite code (6–24 letters/numbers).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = VyroValidation.normalizeInviteCode(it) },
                    label = { Text(if (isArabic) "رمز الدعوة" else "Invite code") },
                    placeholder = { Text("ABCD1234") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("join_group_code_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onJoin(normalized) },
                enabled = VyroValidation.isValidInviteCode(normalized) && !isSaving,
                modifier = Modifier.testTag("join_group_submit_button")
            ) {
                Text(if (isArabic) "انضمام" else "Join")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isArabic) "إلغاء" else "Cancel")
            }
        }
    )
}

@Composable
fun GroupForwardPickerDialog(
    groups: List<GroupChat>,
    excludeGroupId: String,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onSelectGroup: (GroupChat) -> Unit
) {
    val targets = remember(groups, excludeGroupId) { groups.filter { it.id != excludeGroupId } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isArabic) "تحويل إلى مجموعة" else "Forward to group") },
        text = {
            if (targets.isEmpty()) {
                Text(
                    text = if (isArabic) "لا توجد مجموعات أخرى متاحة." else "No other groups available.",
                    style = MaterialTheme.typography.bodyMedium
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.heightIn(max = 260.dp)
                ) {
                    items(targets, key = { it.id }) { g ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectGroup(g) }
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                VyroAvatar(displayName = g.name, colorHex = g.avatarColor, photoDataUrl = g.photoDataUrl, size = 38.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(g.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isArabic) "إغلاق" else "Close") }
        }
    )
}
