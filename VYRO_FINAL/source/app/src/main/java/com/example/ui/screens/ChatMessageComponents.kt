package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import android.graphics.BitmapFactory
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.VyroValidation
import com.example.domain.model.FriendEntry
import com.example.domain.model.MediaUploadStatus
import com.example.domain.model.Message
import com.example.domain.model.MessageDeliveryStatus
import com.example.domain.model.MessageType
import com.example.ui.components.VyroAvatar

val QUICK_REACTIONS = listOf("❤️", "👍", "😂", "😮", "😢", "🔥")

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatMessageBubble(
    message: Message,
    isMine: Boolean,
    isPendingWrite: Boolean,
    isPinned: Boolean,
    isSearchMatch: Boolean,
    isActiveSearchMatch: Boolean,
    myUid: String,
    peerName: String,
    onTapOrLongPress: () -> Unit,
    onClickReplyQuote: (String) -> Unit,
    onToggleReaction: (String) -> Unit
) {
    val alignment = if (isMine) Alignment.CenterEnd else Alignment.CenterStart
    val bubbleShape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = if (isMine) 18.dp else 4.dp,
        bottomEnd = if (isMine) 4.dp else 18.dp
    )
    val bubbleBg = when {
        message.deletedForEveryone -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
        isMine -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val contentColor = when {
        message.deletedForEveryone -> MaterialTheme.colorScheme.onSurfaceVariant
        isMine -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val highlightModifier = when {
        isActiveSearchMatch -> Modifier.border(2.dp, Color(0xFFF59E0B), bubbleShape)
        isSearchMatch -> Modifier.border(1.5.dp, MaterialTheme.colorScheme.secondary, bubbleShape)
        else -> Modifier
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("msg_bubble_${message.id}"),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = alignment) {
            Box(
                modifier = Modifier
                    .widthIn(max = 296.dp)
                    .clip(bubbleShape)
                    .background(bubbleBg)
                    .then(highlightModifier)
                    .combinedClickable(
                        onClick = onTapOrLongPress,
                        onLongClick = onTapOrLongPress
                    )
                    .padding(horizontal = 13.dp, vertical = 9.dp)
            ) {
                Column {
                    if (message.forwarded && !message.deletedForEveryone) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Forward,
                                contentDescription = null,
                                tint = contentColor.copy(alpha = 0.78f),
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.forwarded_label),
                                style = MaterialTheme.typography.labelSmall,
                                fontStyle = FontStyle.Italic,
                                color = contentColor.copy(alpha = 0.78f)
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                    }

                    if (!message.replyToMessageId.isNullOrBlank() && !message.replyToText.isNullOrBlank() && !message.deletedForEveryone) {
                        val replyAuthor = if (message.replyToSenderUid == myUid) {
                            stringResource(R.string.you_label)
                        } else {
                            peerName
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(contentColor.copy(alpha = if (isMine) 0.16f else 0.08f))
                                .clickable { onClickReplyQuote(message.replyToMessageId) }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(if (isMine) Color.White else MaterialTheme.colorScheme.primary)
                            )
                            Spacer(modifier = Modifier.width(7.dp))
                            Column {
                                Text(
                                    text = replyAuthor,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isMine) Color.White else MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = message.replyToText,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    color = contentColor.copy(alpha = 0.85f)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(5.dp))
                    }

                    if (message.deletedForEveryone) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Block,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.message_deleted_placeholder),
                                style = MaterialTheme.typography.bodyMedium,
                                fontStyle = FontStyle.Italic,
                                color = contentColor
                            )
                        }
                    } else {
                        when (message.typeEnum()) {
                            MessageType.TEXT -> {
                                Text(
                                    text = message.text,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = contentColor
                                )
                            }
                            MessageType.VOICE -> {
                                val durSec = message.mediaDurationSec ?: message.voiceDurationSec ?: 0L
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(34.dp)
                                                .clip(CircleShape)
                                                .background(contentColor.copy(alpha = 0.2f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Rounded.PlayArrow, null, tint = contentColor, modifier = Modifier.size(20.dp))
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Icon(Icons.Rounded.GraphicEq, null, tint = contentColor, modifier = Modifier.size(22.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = VyroValidation.formatCallDuration(durSec),
                                            style = MaterialTheme.typography.labelLarge,
                                            color = contentColor
                                        )
                                    }
                                    if (message.uploadStatusEnum() == MediaUploadStatus.LOCAL_ONLY) {
                                        Text(
                                            text = stringResource(R.string.media_not_uploaded_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = contentColor.copy(alpha = 0.78f)
                                        )
                                    }
                                }
                            }
                            MessageType.IMAGE, MessageType.VIDEO, MessageType.FILE -> {
                                val thumbBmp = remember(message.mediaThumbnailDataUrl) {
                                    val bytes = VyroValidation.decodeAvatarBytes(message.mediaThumbnailDataUrl)
                                    bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
                                }
                                val icon = when (message.typeEnum()) {
                                    MessageType.IMAGE -> Icons.Rounded.Image
                                    MessageType.VIDEO -> Icons.Rounded.Videocam
                                    else -> Icons.AutoMirrored.Rounded.InsertDriveFile
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (thumbBmp != null && message.typeEnum() != MessageType.FILE) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(150.dp)
                                                .clip(RoundedCornerShape(12.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Image(
                                                bitmap = thumbBmp,
                                                contentDescription = message.mediaName ?: message.text,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxWidth().height(150.dp)
                                            )
                                            if (message.typeEnum() == MessageType.VIDEO) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(40.dp)
                                                        .clip(CircleShape)
                                                        .background(Color.Black.copy(alpha = 0.55f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(Icons.Rounded.PlayArrow, null, tint = Color.White)
                                                }
                                            }
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(icon, null, tint = contentColor, modifier = Modifier.size(22.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = message.mediaName ?: message.text,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = contentColor,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val sizeTxt = message.mediaSizeBytes?.let { VyroValidation.formatFileSize(it) }
                                                ?: message.mediaSizeLabel
                                            if (!sizeTxt.isNullOrBlank()) {
                                                Text(
                                                    text = sizeTxt,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = contentColor.copy(alpha = 0.78f)
                                                )
                                            }
                                        }
                                    }
                                    if (message.uploadStatusEnum() == MediaUploadStatus.LOCAL_ONLY) {
                                        Text(
                                            text = stringResource(R.string.media_not_uploaded_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = contentColor.copy(alpha = 0.78f)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        modifier = Modifier.align(Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (isPinned && !message.deletedForEveryone) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = stringResource(R.string.pinned_message_label),
                                tint = contentColor.copy(alpha = 0.78f),
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        if (message.edited && !message.deletedForEveryone) {
                            Text(
                                text = stringResource(R.string.edited_label),
                                style = MaterialTheme.typography.labelSmall,
                                fontStyle = FontStyle.Italic,
                                color = contentColor.copy(alpha = 0.74f)
                            )
                        }
                        Text(
                            text = VyroValidation.formatMessageTime(message.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = contentColor.copy(alpha = 0.74f)
                        )
                        if (isMine && !message.deletedForEveryone) {
                            val status = message.deliveryStatus(isPendingWrite)
                            val (statusIcon, statusTint, statusDesc) = when (status) {
                                MessageDeliveryStatus.SENDING -> Triple(
                                    Icons.Rounded.Schedule,
                                    contentColor.copy(alpha = 0.75f),
                                    R.string.status_sending
                                )
                                MessageDeliveryStatus.SENT -> Triple(
                                    Icons.Rounded.Check,
                                    contentColor.copy(alpha = 0.8f),
                                    R.string.status_sent
                                )
                                MessageDeliveryStatus.DELIVERED -> Triple(
                                    Icons.Rounded.DoneAll,
                                    contentColor.copy(alpha = 0.8f),
                                    R.string.status_delivered
                                )
                                MessageDeliveryStatus.READ -> Triple(
                                    Icons.Rounded.DoneAll,
                                    Color(0xFF7CF5E5),
                                    R.string.status_read
                                )
                            }
                            Icon(
                                imageVector = statusIcon,
                                contentDescription = stringResource(statusDesc),
                                tint = statusTint,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }

        // Reaction chips row
        if (message.reactions.isNotEmpty() && !message.deletedForEveryone) {
            val grouped = message.reactions.values.groupingBy { it }.eachCount()
            Row(
                modifier = Modifier.padding(top = 2.dp, start = 6.dp, end = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                grouped.forEach { (emoji, count) ->
                    val reactedByMe = message.reactions[myUid] == emoji
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (reactedByMe) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh,
                        onClick = { onToggleReaction(emoji) },
                        modifier = Modifier.border(
                            width = 1.dp,
                            color = if (reactedByMe) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(12.dp)
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(emoji, fontSize = 13.sp)
                            if (count > 1) {
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(count.toString(), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TypingIndicatorBubble() {
    val transition = rememberInfiniteTransition(label = "typing_dots")
    val a1 by transition.animateFloat(0.25f, 1f, infiniteRepeatable(tween(550), RepeatMode.Reverse), label = "d1")
    val a2 by transition.animateFloat(0.25f, 1f, infiniteRepeatable(tween(550, 180), RepeatMode.Reverse), label = "d2")
    val a3 by transition.animateFloat(0.25f, 1f, infiniteRepeatable(tween(550, 360), RepeatMode.Reverse), label = "d3")

    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
        Surface(
            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 4.dp),
            color = MaterialTheme.colorScheme.surfaceContainer
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(a1, a2, a3).forEach { alphaVal ->
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .alpha(alphaVal)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessageActionsSheet(
    message: Message,
    isMine: Boolean,
    isPinned: Boolean,
    myUid: String,
    onDismiss: () -> Unit,
    onReact: (String) -> Unit,
    onReply: () -> Unit,
    onEdit: () -> Unit,
    onCopy: () -> Unit,
    onForward: () -> Unit,
    onTogglePin: () -> Unit,
    onDeleteForMe: () -> Unit,
    onDeleteForEveryone: () -> Unit,
    onShowInfo: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            if (!message.deletedForEveryone) {
                // Quick Emoji reactions row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    QUICK_REACTIONS.forEach { emoji ->
                        val selected = message.reactions[myUid] == emoji
                        Surface(
                            shape = CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainer,
                            onClick = { onReact(emoji); onDismiss() },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("react_${emoji}")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(emoji, fontSize = 22.sp)
                            }
                        }
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ActionSheetRow(Icons.AutoMirrored.Rounded.Reply, stringResource(R.string.reply_label)) {
                    onDismiss(); onReply()
                }
                if (message.typeEnum() == MessageType.TEXT) {
                    ActionSheetRow(Icons.Rounded.ContentCopy, stringResource(R.string.copy_label)) {
                        onDismiss(); onCopy()
                    }
                    ActionSheetRow(Icons.AutoMirrored.Rounded.Forward, stringResource(R.string.forward_label)) {
                        onDismiss(); onForward()
                    }
                }
                ActionSheetRow(
                    Icons.Rounded.PushPin,
                    stringResource(if (isPinned) R.string.unpin_message else R.string.pin_message)
                ) {
                    onDismiss(); onTogglePin()
                }
                if (isMine && message.typeEnum() == MessageType.TEXT) {
                    ActionSheetRow(Icons.Rounded.Edit, stringResource(R.string.edit_label)) {
                        onDismiss(); onEdit()
                    }
                }
            }
            ActionSheetRow(Icons.Rounded.Info, stringResource(R.string.message_info_title)) {
                onDismiss(); onShowInfo()
            }
            ActionSheetRow(
                Icons.Rounded.Delete,
                stringResource(R.string.delete_for_me),
                tint = MaterialTheme.colorScheme.error
            ) {
                onDismiss(); onDeleteForMe()
            }
            if (isMine && !message.deletedForEveryone) {
                ActionSheetRow(
                    Icons.Rounded.DeleteForever,
                    stringResource(R.string.delete_for_everyone),
                    tint = MaterialTheme.colorScheme.error
                ) {
                    onDismiss(); onDeleteForEveryone()
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun ActionSheetRow(
    icon: ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = tint)
        Spacer(modifier = Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, color = tint)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForwardMessageSheet(
    friends: List<FriendEntry>,
    onSelectFriend: (FriendEntry) -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text(stringResource(R.string.forward_to_title), style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(12.dp))
            if (friends.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_friends_title),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(280.dp)
                ) {
                    items(friends, key = { it.friendUid }) { friend ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            onClick = { onSelectFriend(friend) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                VyroAvatar(
                                    displayName = friend.displayName,
                                    colorHex = friend.avatarColor,
                                    photoDataUrl = friend.photoDataUrl,
                                    size = 42.dp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(friend.displayName, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        VyroValidation.formatHandle(friend.username),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
fun MessageInfoDialog(
    message: Message,
    isPendingWrite: Boolean,
    onDismiss: () -> Unit
) {
    val status = message.deliveryStatus(isPendingWrite)
    val statusLabel = when (status) {
        MessageDeliveryStatus.SENDING -> stringResource(R.string.status_sending)
        MessageDeliveryStatus.SENT -> stringResource(R.string.status_sent)
        MessageDeliveryStatus.DELIVERED -> stringResource(R.string.status_delivered)
        MessageDeliveryStatus.READ -> stringResource(R.string.status_read)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.message_info_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(statusLabel, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                InfoTimeRow(stringResource(R.string.sent_at_label), VyroValidation.formatDetailedDateTime(message.createdAt))
                if (message.delivered || message.deliveredAt != null) {
                    InfoTimeRow(stringResource(R.string.delivered_at_label), VyroValidation.formatDetailedDateTime(message.deliveredAt))
                }
                if (message.read || message.readAt != null) {
                    InfoTimeRow(stringResource(R.string.read_at_label), VyroValidation.formatDetailedDateTime(message.readAt))
                }
                if (message.edited && message.editedAt != null) {
                    InfoTimeRow(stringResource(R.string.edited_at_label), VyroValidation.formatDetailedDateTime(message.editedAt))
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
private fun InfoTimeRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun ClearChatConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.clear_chat_confirm_title)) },
        text = { Text(stringResource(R.string.clear_chat_confirm_body)) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("confirm_clear_chat_button")
            ) {
                Text(stringResource(R.string.clear_chat))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}

@Composable
fun DeleteForEveryoneConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.delete_for_everyone_title)) },
        text = { Text(stringResource(R.string.delete_for_everyone_body)) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = Modifier.testTag("confirm_delete_everyone_button")
            ) {
                Text(stringResource(R.string.delete_for_everyone))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
