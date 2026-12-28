package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.VyroValidation
import com.example.domain.model.FriendEntry
import com.example.domain.model.StatusFontStyle
import com.example.domain.model.StatusPost
import com.example.domain.model.StatusPrivacyMode
import com.example.domain.model.StatusViewer
import com.example.ui.components.VyroAvatar
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow

private data class StatusGradientPreset(val startHex: String, val endHex: String)

private val StatusPresets = listOf(
    StatusGradientPreset("#009E66", "#065F46"),
    StatusGradientPreset("#0D9488", "#115E59"),
    StatusGradientPreset("#0284C7", "#1E3A8A"),
    StatusGradientPreset("#7C3AED", "#4C1D95"),
    StatusGradientPreset("#DB2777", "#831843"),
    StatusGradientPreset("#EA580C", "#7C2D12"),
    StatusGradientPreset("#334155", "#0F172A")
)

fun statusFontFamily(style: StatusFontStyle): FontFamily = when (style) {
    StatusFontStyle.SERIF -> FontFamily.Serif
    StatusFontStyle.MONO -> FontFamily.Monospace
    else -> FontFamily.Default
}

fun statusFontWeight(style: StatusFontStyle): FontWeight =
    if (style == StatusFontStyle.BOLD) FontWeight.ExtraBold else FontWeight.SemiBold

fun statusFontStyle(style: StatusFontStyle): FontStyle =
    if (style == StatusFontStyle.ITALIC) FontStyle.Italic else FontStyle.Normal

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewStatusComposerSheet(
    friends: List<FriendEntry>,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onPost: (caption: String, bgHex: String, endHex: String, font: StatusFontStyle, privacy: StatusPrivacyMode, selectedFriends: Set<String>) -> Unit
) {
    var caption by remember { mutableStateOf("") }
    var preset by remember { mutableStateOf(StatusPresets.first()) }
    var fontStyle by remember { mutableStateOf(StatusFontStyle.DEFAULT) }
    var privacy by remember { mutableStateOf(StatusPrivacyMode.CONTACTS) }
    var selectedFriends by remember { mutableStateOf(setOf<String>()) }
    var showMediaNotice by remember { mutableStateOf(false) }

    val startColor = VyroValidation.safeHexColor(preset.startHex)
    val endColor = VyroValidation.safeHexColor(preset.endHex)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isArabic) "إضافة حالة جديدة" else "New status",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.clickable { showMediaNotice = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.PhotoCamera, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isArabic) "صورة / فيديو" else "Photo / Video", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            // Live Gradient Preview Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(startColor, endColor)))
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = caption.ifBlank { if (isArabic) "اكتب حالتك هنا…" else "Type a status…" },
                    color = Color.White.copy(alpha = if (caption.isBlank()) 0.65f else 1f),
                    fontFamily = statusFontFamily(fontStyle),
                    fontWeight = statusFontWeight(fontStyle),
                    fontStyle = statusFontStyle(fontStyle),
                    fontSize = 20.sp,
                    textAlign = TextAlign.Center,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }

            OutlinedTextField(
                value = caption,
                onValueChange = { if (it.length <= 300) caption = it },
                placeholder = { Text(if (isArabic) "ماذا يدور في ذهنك؟" else "What's on your mind?") },
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("status_caption_input")
            )

            // Background Gradient Picker
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(StatusPresets) { p ->
                    val chosen = p == preset
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(VyroValidation.safeHexColor(p.startHex), VyroValidation.safeHexColor(p.endHex))))
                            .border(
                                width = if (chosen) 2.5.dp else 0.dp,
                                color = if (chosen) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                shape = CircleShape
                            )
                            .clickable { preset = p },
                        contentAlignment = Alignment.Center
                    ) {
                        if (chosen) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }

            // Font Style Chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(StatusFontStyle.entries) { st ->
                    FilterChip(
                        selected = fontStyle == st,
                        onClick = { fontStyle = st },
                        label = {
                            Text(
                                text = when (st) {
                                    StatusFontStyle.DEFAULT -> if (isArabic) "عادي" else "Default"
                                    StatusFontStyle.BOLD -> if (isArabic) "عريض" else "Bold"
                                    StatusFontStyle.SERIF -> if (isArabic) "كلاسيكي" else "Serif"
                                    StatusFontStyle.MONO -> if (isArabic) "رقمي" else "Mono"
                                    StatusFontStyle.ITALIC -> if (isArabic) "مائل" else "Italic"
                                },
                                fontFamily = statusFontFamily(st),
                                fontWeight = statusFontWeight(st),
                                fontStyle = statusFontStyle(st)
                            )
                        }
                    )
                }
            }

            // Privacy Mode Selector
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Lock, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isArabic) "خصوصية الحالة (تنتهي بعد 24 ساعة)" else "Status privacy (expires in 24h)", style = MaterialTheme.typography.labelLarge)
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(StatusPrivacyMode.entries) { mode ->
                        FilterChip(
                            selected = privacy == mode,
                            onClick = { privacy = mode; if (mode == StatusPrivacyMode.CONTACTS) selectedFriends = emptySet() },
                            label = {
                                Text(
                                    when (mode) {
                                        StatusPrivacyMode.CONTACTS -> if (isArabic) "كل الأصدقاء" else "My friends"
                                        StatusPrivacyMode.CONTACTS_EXCEPT -> if (isArabic) "باستثناء…" else "Except…"
                                        StatusPrivacyMode.ONLY_SHARE_WITH -> if (isArabic) "أصدقاء محددون" else "Only share…"
                                    }
                                )
                            }
                        )
                    }
                }
            }

            if (privacy != StatusPrivacyMode.CONTACTS && friends.isNotEmpty()) {
                LazyColumn(modifier = Modifier.heightIn(max = 130.dp)) {
                    items(friends, key = { it.friendUid }) { f ->
                        val checked = f.friendUid in selectedFriends
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedFriends = if (checked) selectedFriends - f.friendUid else selectedFriends + f.friendUid }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            VyroAvatar(displayName = f.displayName, colorHex = f.avatarColor, size = 30.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(f.displayName, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { on -> selectedFriends = if (on) selectedFriends + f.friendUid else selectedFriends - f.friendUid }
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    onPost(caption, preset.startHex, preset.endHex, fontStyle, privacy, selectedFriends)
                    onDismiss()
                },
                enabled = caption.isNotBlank() && (privacy != StatusPrivacyMode.ONLY_SHARE_WITH || selectedFriends.isNotEmpty()),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("status_post_button")
            ) {
                Text(if (isArabic) "نشر الحالة" else "Post status")
            }
        }
    }

    if (showMediaNotice) {
        AlertDialog(
            onDismissRequest = { showMediaNotice = false },
            icon = { Icon(Icons.Rounded.CloudOff, null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text(if (isArabic) "حالات الصور والفيديو مؤقتًا غير متاحة" else "Photo/Video status pending storage") },
            text = {
                Text(
                    if (isArabic) "لضمان بقاء VYRO مجانيًا دون تخزين ملفات ثقيلة داخل قاعدة البيانات، يتم تفعيل رفع الصور والفيديو بعد اختيار مزوّد التخزين السحابي المجاني في قرار المرحلة الخامسة (Supabase أو Cloudflare R2 أو Blaze). حالات النص مفعّلة بالكامل وتنتهي تلقائيًا بعد 24 ساعة."
                    else "To keep VYRO free without bloating the database, photo/video status uploads await the Phase 5 cloud storage provider decision. Text statuses work in real time and expire automatically after 24 hours."
                )
            },
            confirmButton = {
                TextButton(onClick = { showMediaNotice = false }) { Text(if (isArabic) "حسنًا" else "OK") }
            }
        )
    }
}

@Composable
fun StoryViewerDialog(
    statuses: List<StatusPost>,
    initialIndex: Int = 0,
    myUid: String,
    isArabic: Boolean,
    observeViewers: (statusId: String) -> Flow<List<StatusViewer>>,
    onMarkViewed: (statusId: String) -> Unit,
    onReplyPrivately: (ownerUid: String, ownerName: String, ownerUsername: String, ownerColor: String, statusCaption: String) -> Unit,
    onDeleteStatus: (statusId: String) -> Unit,
    onDismiss: () -> Unit
) {
    if (statuses.isEmpty()) {
        onDismiss()
        return
    }
    var currentIndex by remember(statuses) { mutableIntStateOf(initialIndex.coerceIn(0, statuses.lastIndex)) }
    var isPaused by remember { mutableStateOf(false) }
    var showViewersSheet by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var progress by remember(currentIndex) { mutableFloatStateOf(0f) }

    val status = statuses.getOrElse(currentIndex) { statuses.first() }
    val isMine = status.ownerUid == myUid
    val startColor = VyroValidation.safeHexColor(status.backgroundColor)
    val endColor = status.gradientEndColor?.let { VyroValidation.safeHexColor(it) } ?: startColor.copy(alpha = 0.72f)
    val font = status.fontStyleEnum()

    LaunchedEffect(status.id) {
        if (!isMine && myUid !in status.viewerUids) {
            onMarkViewed(status.id)
        }
    }

    LaunchedEffect(currentIndex, isPaused, showViewersSheet, confirmDelete) {
        if (isPaused || showViewersSheet || confirmDelete) return@LaunchedEffect
        val steps = 100
        val stepDelay = 50L // 5s per story segment
        val startStep = (progress * steps).toInt()
        for (i in startStep..steps) {
            if (isPaused || showViewersSheet || confirmDelete) return@LaunchedEffect
            progress = i / steps.toFloat()
            delay(stepDelay)
        }
        if (currentIndex < statuses.lastIndex) {
            currentIndex++
        } else {
            onDismiss()
        }
    }

    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 50, easing = LinearEasing),
        label = "story_progress"
    )

    val viewersFlow = remember(status.id, isMine) {
        if (isMine) observeViewers(status.id) else null
    }
    val viewers by (viewersFlow?.collectAsStateWithLifecycle(initialValue = emptyList())
        ?: remember { mutableStateOf(emptyList()) })

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(startColor, endColor, Color(0xFF090D16))))
                .pointerInput(currentIndex, statuses.size) {
                    detectTapGestures(
                        onPress = {
                            isPaused = true
                            tryAwaitRelease()
                            isPaused = false
                        },
                        onTap = { offset ->
                            if (offset.x < size.width * 0.35f) {
                                if (currentIndex > 0) currentIndex-- else progress = 0f
                            } else {
                                if (currentIndex < statuses.lastIndex) currentIndex++ else onDismiss()
                            }
                        }
                    )
                }
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // Segmented Progress Bars + Header
            Column(modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    statuses.forEachIndexed { idx, _ ->
                        val seg = when {
                            idx < currentIndex -> 1f
                            idx == currentIndex -> animatedProgress
                            else -> 0f
                        }
                        LinearProgressIndicator(
                            progress = { seg },
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.3f),
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    VyroAvatar(displayName = status.ownerDisplayName, colorHex = status.ownerAvatarColor, size = 42.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (isMine) (if (isArabic) "حالتي" else "My Status") else status.ownerDisplayName,
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (isPaused) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(Icons.Rounded.Pause, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                            }
                        }
                        Text(
                            text = "${VyroValidation.formatMessageTime(status.createdAt)} · ${VyroValidation.formatStatusRemaining(status.createdAt, status.expiresAt, isArabic)}",
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    if (isMine) {
                        IconButton(onClick = { confirmDelete = true }, modifier = Modifier.testTag("story_delete_button")) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = Color.White)
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                    }
                }
            }

            // Story Caption Body
            Text(
                text = status.caption,
                color = Color.White,
                fontFamily = statusFontFamily(font),
                fontWeight = statusFontWeight(font),
                fontStyle = statusFontStyle(font),
                fontSize = 26.sp,
                lineHeight = 34.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
            )

            // Bottom Bar: Owner viewers sheet OR Private Reply CTA
            Box(modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter).padding(bottom = 8.dp)) {
                if (isMine) {
                    Surface(
                        onClick = { showViewersSheet = true },
                        shape = RoundedCornerShape(24.dp),
                        color = Color.Black.copy(alpha = 0.38f),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .testTag("story_viewers_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Visibility, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isArabic) "المشاهدات: ${status.externalViewerCount()}" else "Views: ${status.externalViewerCount()}",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                } else {
                    Surface(
                        onClick = {
                            onDismiss()
                            onReplyPrivately(
                                status.ownerUid,
                                status.ownerDisplayName,
                                status.ownerUsername,
                                status.ownerAvatarColor,
                                status.caption
                            )
                        },
                        shape = RoundedCornerShape(24.dp),
                        color = Color.Black.copy(alpha = 0.42f),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .testTag("story_reply_privately_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Reply, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isArabic) "رد خاص" else "Reply privately",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }
    }

    if (showViewersSheet && isMine) {
        AlertDialog(
            onDismissRequest = { showViewersSheet = false },
            title = {
                Text(
                    if (isArabic) "المشاهدون (${viewers.size})" else "Viewed by (${viewers.size})"
                )
            },
            text = {
                if (viewers.isEmpty()) {
                    Text(
                        if (isArabic) "لم يشاهد هذه الحالة أحد بعد. قائمة الأسماء مرئية لك فقط."
                        else "No views yet. This list is strictly private to you.",
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    LazyColumn(modifier = Modifier.heightIn(max = 260.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(viewers, key = { it.viewerUid }) { v ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                VyroAvatar(displayName = v.displayName, colorHex = v.avatarColor, size = 38.dp)
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(v.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(VyroValidation.formatHandle(v.username), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Text(VyroValidation.formatMessageTime(v.viewedAt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showViewersSheet = false }) { Text(if (isArabic) "إغلاق" else "Close") }
            }
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(if (isArabic) "حذف الحالة؟" else "Delete status?") },
            text = { Text(if (isArabic) "سيتم حذف هذه الحالة فورًا قبل انتهاء الـ 24 ساعة." else "This status will be removed immediately.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        onDeleteStatus(status.id)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(if (isArabic) "حذف" else "Delete") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(if (isArabic) "إلغاء" else "Cancel") }
            }
        )
    }
}
