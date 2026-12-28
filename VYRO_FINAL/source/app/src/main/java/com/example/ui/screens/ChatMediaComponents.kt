package com.example.ui.screens

import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.net.Uri
import android.widget.VideoView
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.R
import com.example.core.VyroMediaConfig
import com.example.core.VyroValidation
import com.example.data.media.PreparedMediaDraft
import com.example.data.media.VoicePlaybackState
import com.example.data.media.VoiceRecordingState
import com.example.domain.model.MediaItem
import com.example.domain.model.MessageType
import kotlinx.coroutines.delay
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttachmentPickerSheet(
    onPickImage: () -> Unit,
    onPickVideo: () -> Unit,
    onPickDocument: () -> Unit,
    onStartVoice: () -> Unit,
    onOpenStorageOptions: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                AttachOptionTile(
                    icon = Icons.Rounded.Image,
                    label = stringResource(R.string.attach_image),
                    tint = Color(0xFF009E66),
                    tag = "attach_photo_option",
                    onClick = { onDismiss(); onPickImage() }
                )
                AttachOptionTile(
                    icon = Icons.Rounded.Videocam,
                    label = stringResource(R.string.attach_video),
                    tint = Color(0xFF0EA5A0),
                    tag = "attach_video_option",
                    onClick = { onDismiss(); onPickVideo() }
                )
                AttachOptionTile(
                    icon = Icons.AutoMirrored.Rounded.InsertDriveFile,
                    label = stringResource(R.string.attach_file),
                    tint = Color(0xFF2563EB),
                    tag = "attach_file_option",
                    onClick = { onDismiss(); onPickDocument() }
                )
                AttachOptionTile(
                    icon = Icons.Rounded.Mic,
                    label = stringResource(R.string.shared_media_tab_voice),
                    tint = Color(0xFFDC2626),
                    tag = "attach_voice_option",
                    onClick = { onDismiss(); onStartVoice() }
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                onClick = { onDismiss(); onOpenStorageOptions() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.CloudQueue, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.media_limits_caption),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.media_storage_local_notice),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun AttachOptionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    tag: String,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(8.dp)
            .testTag(tag)
    ) {
        Surface(
            shape = CircleShape,
            color = tint.copy(alpha = 0.14f),
            modifier = Modifier.size(56.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(26.dp))
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaPreviewSheet(
    draft: PreparedMediaDraft,
    isCloudConfigured: Boolean,
    onAttemptSend: () -> Unit,
    onOpenVideoPreview: (File) -> Unit,
    onOpenImagePreview: (File) -> Unit,
    onOpenDocumentSafely: (File, String) -> Unit,
    onOpenStorageOptions: () -> Unit,
    onCancelAndDiscard: () -> Unit
) {
    val thumbBitmap = remember(draft.thumbnailDataUrl) {
        val bytes = VyroValidation.decodeAvatarBytes(draft.thumbnailDataUrl)
        bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
    }

    ModalBottomSheet(onDismissRequest = onCancelAndDiscard) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.media_preview_title), style = MaterialTheme.typography.titleLarge)

            when (draft.type) {
                MessageType.IMAGE -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        onClick = { onOpenImagePreview(draft.localFile) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp)
                    ) {
                        AsyncImage(
                            model = draft.localFile,
                            contentDescription = draft.fileName,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (draft.originalSizeBytes > draft.sizeBytes) {
                        Text(
                            text = stringResource(
                                R.string.media_compressed_label,
                                VyroValidation.formatFileSize(draft.sizeBytes),
                                VyroValidation.formatFileSize(draft.originalSizeBytes)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                MessageType.VIDEO -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.Black,
                        onClick = { onOpenVideoPreview(draft.localFile) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            if (thumbBitmap != null) {
                                Image(
                                    bitmap = thumbBitmap,
                                    contentDescription = draft.fileName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().alpha(0.8f)
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.9f),
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.PlayArrow, stringResource(R.string.media_play_video), tint = Color.White, modifier = Modifier.size(32.dp))
                                }
                            }
                        }
                    }
                    Text(
                        text = "${stringResource(R.string.media_duration_label, VyroMediaConfig.formatDurationSec(draft.durationSec))} · ${stringResource(R.string.media_file_size_label, VyroValidation.formatFileSize(draft.sizeBytes))}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                MessageType.FILE -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.InsertDriveFile,
                                null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(draft.fileName, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${draft.mimeType} · ${VyroValidation.formatFileSize(draft.sizeBytes)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onOpenDocumentSafely(draft.localFile, draft.mimeType) },
                                modifier = Modifier.testTag("preview_open_doc_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, stringResource(R.string.media_open_safely), tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
                else -> Unit
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${stringResource(R.string.media_sha_label)} · ${draft.sha256Hash.take(12)}…",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!isCloudConfigured) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.CloudQueue, null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.media_storage_gate_title),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Text(
                            text = stringResource(R.string.media_storage_gate_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        TextButton(
                            onClick = onOpenStorageOptions,
                            modifier = Modifier.testTag("view_storage_options_button")
                        ) {
                            Icon(Icons.Rounded.Info, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.media_storage_options_button))
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onCancelAndDiscard,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("media_preview_cancel_button")
                ) {
                    Text(stringResource(R.string.cancel))
                }
                Button(
                    onClick = onAttemptSend,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("media_preview_send_button")
                ) {
                    Text(stringResource(if (isCloudConfigured) R.string.send_cd else R.string.media_storage_options_button))
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun VoiceRecorderBar(
    recordingState: VoiceRecordingState,
    playbackState: VoicePlaybackState,
    onStopRecording: () -> Unit,
    onDiscard: () -> Unit,
    onTogglePreviewPlay: (File) -> Unit,
    onSeekPreview: (Int) -> Unit,
    onAttemptSendVoice: () -> Unit
) {
    val previewKey = "voice_draft_preview"
    val completedFile = recordingState.completedFile

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_recorder_bar")
    ) {
        if (recordingState.isRecording) {
            val pulse by rememberInfiniteTransition(label = "rec_dot").animateFloat(
                0.35f, 1f, infiniteRepeatable(tween(600), RepeatMode.Reverse), label = "alpha"
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDiscard,
                    modifier = Modifier.testTag("voice_cancel_button")
                ) {
                    Icon(Icons.Rounded.Delete, stringResource(R.string.voice_discard_cd), tint = MaterialTheme.colorScheme.error)
                }
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .alpha(pulse)
                        .clip(CircleShape)
                        .background(Color(0xFFDC2626))
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = VyroMediaConfig.formatDurationSec(recordingState.elapsedSec),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.width(10.dp))
                // Live microphone amplitude bars
                Row(
                    modifier = Modifier.weight(1f).height(28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    val bars = if (recordingState.amplitudes.isEmpty()) List(12) { 0.2f } else recordingState.amplitudes.takeLast(20)
                    bars.forEach { amp ->
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .height((amp * 24f).coerceAtLeast(4f).dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    onClick = onStopRecording,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp).testTag("voice_stop_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Stop, stringResource(R.string.stop_recording_cd), tint = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }
        } else if (completedFile != null) {
            val isThisPlaying = playbackState.activeKey == previewKey && playbackState.isPlaying
            val totalMs = if (playbackState.activeKey == previewKey && playbackState.durationMs > 0) {
                playbackState.durationMs
            } else (recordingState.completedDurationSec * 1000L).toInt().coerceAtLeast(1000)
            val posMs = if (playbackState.activeKey == previewKey) playbackState.positionMs else 0

            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDiscard, modifier = Modifier.testTag("voice_discard_button")) {
                        Icon(Icons.Rounded.Delete, stringResource(R.string.voice_discard_cd), tint = MaterialTheme.colorScheme.error)
                    }
                    Surface(
                        onClick = { onTogglePreviewPlay(completedFile) },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(48.dp).testTag("voice_preview_play_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                if (isThisPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                stringResource(R.string.voice_preview_label),
                                tint = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
                        Slider(
                            value = posMs.toFloat().coerceIn(0f, totalMs.toFloat()),
                            onValueChange = { onSeekPreview(it.toInt()) },
                            valueRange = 0f..totalMs.toFloat(),
                            modifier = Modifier.height(28.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${VyroMediaConfig.formatDurationSec((posMs / 1000L))} / ${VyroMediaConfig.formatDurationSec(recordingState.completedDurationSec)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = VyroValidation.formatFileSize(completedFile.length()),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Button(
                        onClick = onAttemptSendVoice,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier.height(48.dp).testTag("voice_send_gate_button")
                    ) {
                        Icon(Icons.Rounded.CloudQueue, null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun InAppVideoPlayerDialog(
    videoFile: File,
    onDismiss: () -> Unit
) {
    var isPlaying by remember { mutableStateOf(true) }
    var posMs by remember { mutableIntStateOf(0) }
    var durMs by remember { mutableIntStateOf(1) }
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }

    LaunchedEffect(videoViewRef, isPlaying) {
        val vv = videoViewRef ?: return@LaunchedEffect
        while (isPlaying) {
            runCatching {
                posMs = vv.currentPosition
                if (vv.duration > 0) durMs = vv.duration
            }
            delay(250L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { videoViewRef?.stopPlayback() }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            AndroidView(
                factory = { ctx ->
                    VideoView(ctx).apply {
                        setVideoURI(Uri.fromFile(videoFile))
                        setOnPreparedListener { mp: MediaPlayer ->
                            durMs = mp.duration.coerceAtLeast(1)
                            start()
                            isPlaying = true
                        }
                        setOnCompletionListener {
                            isPlaying = false
                            posMs = durMs
                        }
                        videoViewRef = this
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
            ) {
                Icon(Icons.Rounded.Close, stringResource(R.string.close_label), tint = Color.White)
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.65f))
                    .padding(16.dp)
            ) {
                Slider(
                    value = posMs.toFloat().coerceIn(0f, durMs.toFloat()),
                    onValueChange = {
                        posMs = it.toInt()
                        runCatching { videoViewRef?.seekTo(it.toInt()) }
                    },
                    valueRange = 0f..durMs.toFloat()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${VyroMediaConfig.formatDurationSec(posMs / 1000L)} / ${VyroMediaConfig.formatDurationSec(durMs / 1000L)}",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium
                    )
                    IconButton(onClick = {
                        val vv = videoViewRef ?: return@IconButton
                        if (isPlaying) {
                            vv.pause(); isPlaying = false
                        } else {
                            vv.start(); isPlaying = true
                        }
                    }) {
                        Icon(
                            if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ImagePreviewDialog(
    imageFile: File,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable(onClick = onDismiss)
        ) {
            AsyncImage(
                model = imageFile,
                contentDescription = imageFile.name,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd).padding(16.dp)
            ) {
                Icon(Icons.Rounded.Close, stringResource(R.string.close_label), tint = Color.White)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SharedMediaSheet(
    items: List<MediaItem>,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val filtered = remember(items, selectedTab) {
        when (selectedTab) {
            0 -> items.filter { it.mediaTypeEnum() == MessageType.IMAGE || it.mediaTypeEnum() == MessageType.VIDEO }
            1 -> items.filter { it.mediaTypeEnum() == MessageType.FILE }
            else -> items.filter { it.mediaTypeEnum() == MessageType.VOICE }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)) {
            Text(
                text = stringResource(R.string.shared_media_title),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
            )
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text(stringResource(R.string.shared_media_tab_media)) })
                Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(stringResource(R.string.shared_media_tab_files)) })
                Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text(stringResource(R.string.shared_media_tab_voice)) })
            }
            if (filtered.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Rounded.CloudQueue, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.shared_media_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.media_limits_caption),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(280.dp).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { item ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                val icon = when (item.mediaTypeEnum()) {
                                    MessageType.IMAGE -> Icons.Rounded.Image
                                    MessageType.VIDEO -> Icons.Rounded.Videocam
                                    MessageType.VOICE -> Icons.Rounded.GraphicEq
                                    else -> Icons.AutoMirrored.Rounded.InsertDriveFile
                                }
                                Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(item.fileName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        text = "${VyroValidation.formatFileSize(item.sizeBytes)} · ${item.uploadStatus}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StorageDecisionDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.CloudQueue, null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text(stringResource(R.string.media_storage_dialog_title)) },
        text = { Text(stringResource(R.string.media_storage_dialog_body), style = MaterialTheme.typography.bodySmall) },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.testTag("storage_dialog_ok_button")) {
                Text(stringResource(R.string.got_it_label))
            }
        }
    )
}

@Composable
fun MicPermissionRationaleDialog(
    onRequest: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Mic, null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text(stringResource(R.string.mic_permission_title)) },
        text = { Text(stringResource(R.string.mic_permission_body)) },
        confirmButton = {
            Button(onClick = onRequest, modifier = Modifier.testTag("mic_permission_allow_button")) {
                Text(stringResource(R.string.accept))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        }
    )
}
