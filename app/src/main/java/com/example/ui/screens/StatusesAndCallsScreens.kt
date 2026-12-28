package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallMissed
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.UiState
import com.example.core.VyroValidation
import com.example.domain.model.CallLog
import com.example.domain.model.CallStatus
import com.example.domain.model.CallType
import com.example.domain.model.FriendEntry
import com.example.domain.model.StatusFontStyle
import com.example.domain.model.StatusPost
import com.example.domain.model.StatusPrivacyMode
import com.example.ui.components.VyroAvatar
import com.example.ui.components.VyroEmptyState
import com.example.ui.theme.AvatarPaletteHex
import kotlinx.coroutines.delay

@Composable
fun StatusesScreen(
    myUid: String,
    isArabic: Boolean,
    statusesState: UiState<List<StatusPost>>,
    friends: List<FriendEntry> = emptyList(),
    onPostStatus: (caption: String, bgHex: String, endHex: String, font: StatusFontStyle, privacy: StatusPrivacyMode, selectedFriends: Set<String>) -> Unit,
    onViewOwnerStatuses: (List<StatusPost>) -> Unit
) {
    var showComposer by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = stringResource(R.string.statuses_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
            )

            when (statusesState) {
                is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                is UiState.Error -> VyroEmptyState(
                    title = if (isArabic) "تعذر تحميل الحالات" else "Could not load statuses",
                    body = statusesState.message
                )
                is UiState.Success -> {
                    val all = statusesState.data
                    val myStatuses = remember(all, myUid) {
                        all.filter { it.ownerUid == myUid }.sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                    }
                    val groupedOthers = remember(all, myUid) {
                        all.filter { it.ownerUid != myUid }
                            .groupBy { it.ownerUid }
                            .values
                            .map { list -> list.sortedBy { it.createdAt?.toDate()?.time ?: 0L } }
                            .sortedByDescending { it.lastOrNull()?.createdAt?.toDate()?.time ?: 0L }
                    }
                    val recentGroups = remember(groupedOthers, myUid) {
                        groupedOthers.filter { list -> list.any { myUid !in it.viewerUids } }
                    }
                    val viewedGroups = remember(groupedOthers, myUid) {
                        groupedOthers.filter { list -> list.all { myUid in it.viewerUids } }
                    }

                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        // My Status Card (Always visible like WhatsApp)
                        item {
                            val latestMine = myStatuses.lastOrNull()
                            Surface(
                                onClick = {
                                    if (myStatuses.isNotEmpty()) onViewOwnerStatuses(myStatuses) else showComposer = true
                                },
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("my_status_card")
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    VyroAvatar(
                                        displayName = if (isArabic) "حالتي" else "My Status",
                                        colorHex = latestMine?.ownerAvatarColor ?: "#009E66",
                                        size = 54.dp,
                                        showStatusRing = myStatuses.isNotEmpty()
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (isArabic) "حالتي" else "My Status",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (latestMine != null) {
                                                if (isArabic) "${myStatuses.size} حالة · ${VyroValidation.formatStatusRemaining(latestMine.createdAt, latestMine.expiresAt, true)}"
                                                else "${myStatuses.size} update(s) · ${VyroValidation.formatStatusRemaining(latestMine.createdAt, latestMine.expiresAt, false)}"
                                            } else {
                                                if (isArabic) "اضغط لإضافة حالة نصية (24 ساعة)" else "Tap to add a 24h status update"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (latestMine != null) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Rounded.Visibility, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(latestMine.externalViewerCount().toString(), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                        }
                                    } else {
                                        Icon(Icons.Rounded.Add, null, tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }

                        if (recentGroups.isNotEmpty()) {
                            item {
                                Text(
                                    text = if (isArabic) "تحديثات جديدة" else "Recent updates",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                                )
                            }
                            items(recentGroups, key = { "rec_${it.first().ownerUid}" }) { list ->
                                StatusGroupRow(
                                    group = list,
                                    hasUnseen = true,
                                    isArabic = isArabic,
                                    onClick = { onViewOwnerStatuses(list) }
                                )
                            }
                        }

                        if (viewedGroups.isNotEmpty()) {
                            item {
                                Text(
                                    text = if (isArabic) "تحديثات تمت مشاهدتها" else "Viewed updates",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 8.dp, start = 4.dp)
                                )
                            }
                            items(viewedGroups, key = { "view_${it.first().ownerUid}" }) { list ->
                                StatusGroupRow(
                                    group = list,
                                    hasUnseen = false,
                                    isArabic = isArabic,
                                    onClick = { onViewOwnerStatuses(list) }
                                )
                            }
                        }

                        if (recentGroups.isEmpty() && viewedGroups.isEmpty() && myStatuses.isEmpty()) {
                            item {
                                Spacer(modifier = Modifier.height(24.dp))
                                VyroEmptyState(
                                    title = if (isArabic) "لا توجد حالات خلال آخر 24 ساعة" else "No active statuses right now",
                                    body = if (isArabic) "شارك حالتك النصية بالألوان والخطوط مع أصدقائك على VYRO." else "Share a colorful text status with your friends on VYRO."
                                )
                            }
                        }

                        item { Spacer(modifier = Modifier.height(80.dp)) }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showComposer = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("fab_new_status")
        ) {
            Icon(Icons.Rounded.Add, stringResource(R.string.add_status))
        }
    }

    if (showComposer) {
        NewStatusComposerSheet(
            friends = friends,
            isArabic = isArabic,
            onDismiss = { showComposer = false },
            onPost = onPostStatus
        )
    }
}

@Composable
private fun StatusGroupRow(
    group: List<StatusPost>,
    hasUnseen: Boolean,
    isArabic: Boolean,
    onClick: () -> Unit
) {
    val latest = group.lastOrNull() ?: return
    val bgStart = VyroValidation.safeHexColor(latest.backgroundColor)
    val bgEnd = latest.gradientEndColor?.let { VyroValidation.safeHexColor(it) } ?: bgStart.copy(alpha = 0.72f)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VyroAvatar(
                displayName = latest.ownerDisplayName,
                colorHex = latest.ownerAvatarColor,
                size = 54.dp,
                showStatusRing = hasUnseen
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(latest.ownerDisplayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(latest.caption, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                Text(
                    text = "${VyroValidation.formatMessageTime(latest.createdAt)} · ${if (isArabic) "${group.size} تحديث" else "${group.size} update(s)"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (hasUnseen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(bgStart, bgEnd)))
            )
        }
    }
}

@Composable
fun StatusViewerDialog(
    status: StatusPost,
    onDismiss: () -> Unit
) {
    val bg = VyroValidation.safeHexColor(status.backgroundColor)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(bg, bg.copy(alpha = 0.72f), Color(0xFF0B101B))))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VyroAvatar(displayName = status.ownerDisplayName, colorHex = status.ownerAvatarColor, size = 44.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(status.ownerDisplayName, color = Color.White, style = MaterialTheme.typography.titleMedium)
                    Text(
                        VyroValidation.formatHandle(status.ownerUsername),
                        color = Color.White.copy(alpha = 0.8f),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, stringResource(R.string.cancel), tint = Color.White)
                }
            }
            Text(
                text = status.caption,
                color = Color.White,
                style = MaterialTheme.typography.headlineMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.align(Alignment.Center).padding(horizontal = 16.dp)
            )
            Row(
                modifier = Modifier.align(Alignment.BottomCenter),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Visibility, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${status.viewerUids.size}",
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
fun CallsScreen(
    myUid: String,
    isArabic: Boolean,
    callsState: UiState<List<CallLog>>,
    onRedial: (peerUid: String, name: String, username: String, color: String, CallType) -> Unit
) {
    var filterMode by remember { mutableStateOf("ALL") } // ALL, MISSED, INCOMING, OUTGOING

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
            Text(
                text = stringResource(R.string.calls_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = if (isArabic) "مكالمات صوتية وفيديو حقيقية عبر WebRTC · STUN مجاني (بدون TURN مدفوع)" else "Real WebRTC voice & video calls · Free STUN (no paid TURN)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val chips = listOf(
                    "ALL" to (if (isArabic) "الكل" else "All"),
                    "MISSED" to (if (isArabic) "فائتة" else "Missed"),
                    "INCOMING" to (if (isArabic) "واردة" else "Incoming"),
                    "OUTGOING" to (if (isArabic) "صادرة" else "Outgoing")
                )
                items(chips, key = { it.first }) { (key, label) ->
                    androidx.compose.material3.FilterChip(
                        selected = filterMode == key,
                        onClick = { filterMode = key },
                        label = { Text(label) },
                        modifier = Modifier.testTag("calls_filter_$key")
                    )
                }
            }
        }

        when (callsState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            is UiState.Error -> VyroEmptyState(
                title = if (isArabic) "تعذر تحميل المكالمات" else "Could not load calls",
                body = callsState.message
            )
            is UiState.Success -> {
                val filtered = remember(callsState.data, filterMode, myUid) {
                    when (filterMode) {
                        "MISSED" -> callsState.data.filter { it.statusEnum() == CallStatus.MISSED }
                        "INCOMING" -> callsState.data.filter { it.calleeUid == myUid }
                        "OUTGOING" -> callsState.data.filter { it.callerUid == myUid }
                        else -> callsState.data
                    }
                }
                if (filtered.isEmpty()) {
                    VyroEmptyState(
                        title = if (isArabic) "لا توجد مكالمات ضمن هذا الفلتر" else "No calls here yet",
                        body = if (isArabic) "يمكنك بدء مكالمة صوتية أو فيديو حقيقية مع أي صديق من قائمة الأصدقاء أو داخل المحادثة." else "Start a real voice or video call with any friend from Friends or inside a chat.",
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered, key = { it.id }) { call ->
                            val isOutgoing = call.callerUid == myUid
                            val peerUid = if (isOutgoing) call.calleeUid else call.callerUid
                            val peerName = if (isOutgoing) call.peerDisplayName else call.callerDisplayName
                            val peerUsername = if (isOutgoing) call.peerUsername else call.callerUsername
                            val peerColor = if (isOutgoing) call.peerAvatarColor else call.callerAvatarColor

                            val status = call.statusEnum()
                            val dirIcon = when {
                                status == CallStatus.MISSED || status == CallStatus.REJECTED -> Icons.AutoMirrored.Rounded.CallMissed
                                isOutgoing -> Icons.AutoMirrored.Rounded.CallMade
                                else -> Icons.AutoMirrored.Rounded.CallReceived
                            }
                            val dirTint = if (status == CallStatus.MISSED || status == CallStatus.REJECTED) {
                                MaterialTheme.colorScheme.error
                            } else MaterialTheme.colorScheme.primary
                            val statusText = when (status) {
                                CallStatus.MISSED -> if (isArabic) "فائتة" else "Missed"
                                CallStatus.REJECTED -> if (isArabic) "مرفوضة" else "Declined"
                                CallStatus.OUTGOING -> if (isArabic) "جارٍ الاتصال…" else "Ringing"
                                CallStatus.COMPLETED -> VyroValidation.formatCallDuration(call.durationSec)
                            }

                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    VyroAvatar(displayName = peerName, colorHex = peerColor, size = 48.dp)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            peerName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = if (status == CallStatus.MISSED) FontWeight.Bold else FontWeight.Medium,
                                            color = if (status == CallStatus.MISSED) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                        )
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(dirIcon, null, tint = dirTint, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "${VyroValidation.formatMessageTime(call.createdAt)} · $statusText",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    IconButton(onClick = { onRedial(peerUid, peerName, peerUsername, peerColor, CallType.VOICE) }) {
                                        Icon(Icons.Rounded.Call, contentDescription = stringResource(R.string.voice_call), tint = MaterialTheme.colorScheme.primary)
                                    }
                                    IconButton(onClick = { onRedial(peerUid, peerName, peerUsername, peerColor, CallType.VIDEO) }) {
                                        Icon(Icons.Rounded.Videocam, contentDescription = stringResource(R.string.video_call), tint = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }
                        item { Spacer(modifier = Modifier.height(80.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
fun ActiveCallOverlay(
    peerName: String,
    peerUsername: String,
    peerColor: String,
    callType: CallType,
    isArabic: Boolean,
    onHangUp: (durationSec: Long) -> Unit
) {
    // Legacy compatibility shim kept to avoid breaking callers; Phase 7 routes all calls to ActiveWebRtcCallScreen.
    LaunchedEffect(Unit) { onHangUp(0L) }
}
