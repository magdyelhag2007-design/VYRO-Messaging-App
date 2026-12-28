package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.VyroValidation
import com.example.domain.model.CallLog
import com.example.domain.model.CallType
import com.example.presentation.ActiveCallUiState
import com.example.presentation.CallUiPhase
import com.example.ui.components.VyroAvatar
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer

@Composable
fun IncomingCallFullScreen(
    call: CallLog,
    isArabic: Boolean,
    onAccept: () -> Unit,
    onReject: () -> Unit
) {
    val isVideo = call.typeEnum() == CallType.VIDEO
    val pulse by rememberInfiniteTransition(label = "ring_pulse").animateFloat(
        initialValue = 1f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "ring_scale"
    )

    Dialog(
        onDismissRequest = onReject,
        properties = DialogProperties(usePlatformDefaultWidth = false, dismissOnBackPress = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF063D2B), Color(0xFF0A5C40), Color(0xFF06251B))
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(28.dp)
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.16f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.Call,
                            contentDescription = null,
                            tint = Color(0xFF6EE7B7),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isVideo) {
                                if (isArabic) "مكالمة فيديو واردة" else "Incoming video call"
                            } else {
                                if (isArabic) "مكالمة صوتية واردة" else "Incoming voice call"
                            },
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                Spacer(modifier = Modifier.height(36.dp))

                Box(contentAlignment = Alignment.Center) {
                    Box(
                        modifier = Modifier
                            .size(144.dp)
                            .scale(pulse)
                            .clip(CircleShape)
                            .background(Color(0xFF34D399).copy(alpha = 0.22f))
                    )
                    VyroAvatar(
                        displayName = call.callerDisplayName,
                        colorHex = call.callerAvatarColor,
                        size = 112.dp,
                        showStatusRing = true
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))
                Text(
                    text = call.callerDisplayName,
                    color = Color.White,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = VyroValidation.formatHandle(call.callerUsername),
                    color = Color(0xFF6EE7B7),
                    style = MaterialTheme.typography.titleMedium
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(bottom = 36.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        onClick = onReject,
                        shape = CircleShape,
                        color = Color(0xFFEF476F),
                        modifier = Modifier
                            .size(72.dp)
                            .testTag("incoming_reject_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Rounded.CallEnd,
                                contentDescription = if (isArabic) "رفض المكالمة" else "Decline call",
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        if (isArabic) "رفض" else "Decline",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        onClick = onAccept,
                        shape = CircleShape,
                        color = Color(0xFF10B981),
                        modifier = Modifier
                            .size(72.dp)
                            .testTag("incoming_accept_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.Call,
                                contentDescription = if (isArabic) "قبول المكالمة" else "Accept call",
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        if (isArabic) "قبول" else "Accept",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
fun ActiveWebRtcCallScreen(
    state: ActiveCallUiState,
    isArabic: Boolean,
    onBindLocalRenderer: (SurfaceViewRenderer) -> Unit,
    onBindRemoteRenderer: (SurfaceViewRenderer) -> Unit,
    onToggleMute: () -> Unit,
    onToggleSpeaker: () -> Unit,
    onToggleCamera: () -> Unit,
    onSwitchCamera: () -> Unit,
    onRetry: () -> Unit,
    onHangUp: () -> Unit
) {
    val isVideo = state.callType == CallType.VIDEO
    val statusLabel = when (state.phase) {
        CallUiPhase.OUTGOING_RINGING -> if (isArabic) "جارٍ الرنين…" else "Ringing…"
        CallUiPhase.INCOMING_RINGING -> if (isArabic) "مكالمة واردة…" else "Incoming…"
        CallUiPhase.CONNECTING -> if (isArabic) "جارٍ الاتصال (WebRTC)…" else "Connecting (WebRTC)…"
        CallUiPhase.CONNECTED -> VyroValidation.formatCallDuration(state.durationSec)
        CallUiPhase.RECONNECTING -> if (isArabic) "ضعف الاتصال — إعادة الربط…" else "Reconnecting…"
        CallUiPhase.FAILED -> if (isArabic) "فشل الاتصال" else "Connection failed"
        CallUiPhase.IDLE -> ""
    }

    Dialog(
        onDismissRequest = onHangUp,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF063D2B), Color(0xFF0C2E24), Color(0xFF071A15))
                    )
                )
        ) {
            if (isVideo) {
                // Fullscreen remote video surface
                var remoteRef: SurfaceViewRenderer? = remember { null }
                AndroidView(
                    factory = { ctx ->
                        SurfaceViewRenderer(ctx).apply {
                            setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                            remoteRef = this
                            onBindRemoteRenderer(this)
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                DisposableEffect(Unit) {
                    onDispose {
                        try { remoteRef?.release() } catch (_: Exception) {}
                    }
                }
                if (!state.hasRemoteVideo) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color(0xFF06251B).copy(alpha = 0.86f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            VyroAvatar(displayName = state.peerName, colorHex = state.peerColor, size = 104.dp, showStatusRing = true)
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = if (isArabic) "بانتظار فيديو ${state.peerName}…" else "Waiting for ${state.peerName}'s video…",
                                color = Color.White.copy(alpha = 0.88f),
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }

                // Local camera PIP preview
                var localRef: SurfaceViewRenderer? = remember { null }
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = 84.dp, end = 16.dp)
                        .size(width = 108.dp, height = 152.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .border(2.dp, Color(0xFF34D399), RoundedCornerShape(18.dp))
                        .background(Color(0xFF0B1F19))
                ) {
                    AndroidView(
                        factory = { ctx ->
                            SurfaceViewRenderer(ctx).apply {
                                setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                                setZOrderMediaOverlay(true)
                                localRef = this
                                onBindLocalRenderer(this)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                    if (!state.isCameraEnabled) {
                        Box(
                            modifier = Modifier.fillMaxSize().background(Color(0xFF071A15)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.VideocamOff, null, tint = Color.White.copy(alpha = 0.7f))
                        }
                    }
                }
                DisposableEffect(Unit) {
                    onDispose {
                        try { localRef?.release() } catch (_: Exception) {}
                    }
                }
            }

            // Header bar (name + status + STUN badge)
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!isVideo) {
                    Spacer(modifier = Modifier.height(36.dp))
                    VyroAvatar(displayName = state.peerName, colorHex = state.peerColor, size = 112.dp, showStatusRing = true)
                    Spacer(modifier = Modifier.height(18.dp))
                }
                Text(
                    text = state.peerName,
                    color = Color.White,
                    style = if (isVideo) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = VyroValidation.formatHandle(state.peerUsername),
                    color = Color(0xFF6EE7B7),
                    style = MaterialTheme.typography.labelLarge
                )
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = when (state.phase) {
                        CallUiPhase.CONNECTED -> Color(0xFF10B981).copy(alpha = 0.25f)
                        CallUiPhase.FAILED -> Color(0xFFEF476F).copy(alpha = 0.30f)
                        else -> Color.White.copy(alpha = 0.16f)
                    }
                ) {
                    Text(
                        text = statusLabel,
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Security, null, tint = Color(0xFF6EE7B7), modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isArabic) "WebRTC مباشر (STUN مجاني · بدون TURN مدفوع)" else "WebRTC P2P (Free STUN · no paid TURN)",
                        color = Color.White.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            // Failure / Retry Banner
            if (state.phase == CallUiPhase.FAILED || !state.errorMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFF2B1018).copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, null, tint = Color(0xFFFCA5A5), modifier = Modifier.size(28.dp))
                        Text(
                            text = state.errorMessage ?: if (isArabic) "تعذر الاتصال عبر الشبكة الحالية." else "Could not connect over the current network.",
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                            textAlign = TextAlign.Center
                        )
                        if (state.phase == CallUiPhase.FAILED) {
                            Text(
                                text = if (isArabic) "ملاحظة: الشبكات المقيّدة جدًا قد تتطلب خادم TURN (مجاني مستضاف ذاتيًا أو بموافقة المالك)." else "Note: Strict symmetric NAT networks may require a TURN relay.",
                                color = Color.White.copy(alpha = 0.74f),
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = onRetry,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF009E66)),
                                modifier = Modifier.testTag("call_retry_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (isArabic) "إعادة المحاولة" else "Retry")
                            }
                        }
                    }
                }
            }

            // Controls bar
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 28.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CallControlCircle(
                    icon = if (state.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    contentDescription = stringResource(R.string.mute_cd),
                    active = state.isMuted,
                    onClick = onToggleMute,
                    testTag = "call_mute_button"
                )
                if (isVideo) {
                    CallControlCircle(
                        icon = if (state.isCameraEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                        contentDescription = if (isArabic) "تشغيل/إيقاف الكاميرا" else "Toggle camera",
                        active = !state.isCameraEnabled,
                        onClick = onToggleCamera,
                        testTag = "call_camera_toggle_button"
                    )
                    CallControlCircle(
                        icon = Icons.Rounded.Cameraswitch,
                        contentDescription = if (isArabic) "تبديل الكاميرا" else "Switch camera",
                        active = false,
                        onClick = onSwitchCamera,
                        testTag = "call_switch_camera_button"
                    )
                }
                CallControlCircle(
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = stringResource(R.string.speaker_cd),
                    active = state.isSpeakerOn,
                    onClick = onToggleSpeaker,
                    testTag = "call_speaker_button"
                )
                Surface(
                    onClick = onHangUp,
                    shape = CircleShape,
                    color = Color(0xFFEF476F),
                    modifier = Modifier
                        .size(64.dp)
                        .testTag("end_call_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Rounded.CallEnd,
                            contentDescription = stringResource(R.string.end_call_cd),
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CallControlCircle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (active) Color.White else Color.White.copy(alpha = 0.16f),
        modifier = Modifier
            .size(54.dp)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = contentDescription,
                tint = if (active) Color(0xFF063D2B) else Color.White,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
fun CallPermissionDialog(
    needsCamera: Boolean,
    isArabic: Boolean,
    onRequestAgain: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                if (needsCamera) Icons.Rounded.Videocam else Icons.Rounded.Mic,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                if (needsCamera) {
                    if (isArabic) "أذونات الكاميرا والميكروفون مطلوبة" else "Camera & Mic permissions required"
                } else {
                    if (isArabic) "إذن الميكروفون مطلوب" else "Microphone permission required"
                }
            )
        },
        text = {
            Text(
                if (needsCamera) {
                    if (isArabic) "لإجراء مكالمة فيديو حقيقية، اسمح لـ VYRO بالوصول إلى الكاميرا والميكروفون." else "To place a real video call, allow VYRO access to your camera and microphone."
                } else {
                    if (isArabic) "لإجراء مكالمة صوتية حقيقية، اسمح لـ VYRO بالوصول إلى الميكروفون." else "To place a real voice call, allow VYRO access to your microphone."
                }
            )
        },
        confirmButton = {
            Button(onClick = onRequestAgain) {
                Text(if (isArabic) "منح الإذن" else "Grant")
            }
        },
        dismissButton = {
            Row {
                OutlinedButton(onClick = onOpenSettings) {
                    Icon(Icons.Rounded.Settings, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(if (isArabic) "الإعدادات" else "Settings")
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.cancel))
                }
            }
        }
    )
}
