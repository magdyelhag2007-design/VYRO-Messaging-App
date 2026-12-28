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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.VyroValidation
import com.example.domain.model.BlockedUser
import com.example.domain.model.FriendRequestPrivacy
import com.example.domain.model.PrivacyVisibility
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserAccount
import com.example.presentation.UsernameCheckState
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.VyroAvatar
import com.example.ui.theme.AvatarPaletteHex
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsAndProfileScreen(
    account: UserAccount,
    blockedUsers: List<BlockedUser>,
    emailVerified: Boolean,
    isArabic: Boolean,
    currentThemeMode: ThemeMode,
    notifyFriendRequests: Boolean,
    notifyFriendAccepted: Boolean,
    notifyFriendRejected: Boolean,
    notifyNewMessages: Boolean = true,
    notifyIncomingCalls: Boolean = true,
    notifyMissedCalls: Boolean = true,
    notifyCallUpdates: Boolean = true,
    isSaving: Boolean,
    usernameCheckState: UsernameCheckState,
    onCheckUsername: (String) -> Unit,
    onUpdateProfile: (displayName: String, bio: String, colorHex: String, photoDataUrl: String?) -> Unit,
    onChangeUsername: (newRawUsername: String, onDone: (Boolean) -> Unit) -> Unit,
    onOpenEmailVerification: () -> Unit,
    onOpenPasswordRecovery: () -> Unit,
    onToggleFriendRequests: (Boolean) -> Unit,
    onSelectOnlineVisibility: (com.example.domain.model.OnlineVisibility) -> Unit = {},
    onSelectPhotoVisibility: (PrivacyVisibility) -> Unit = {},
    onSelectBioVisibility: (PrivacyVisibility) -> Unit = {},
    onSelectGroupAddPrivacy: (PrivacyVisibility) -> Unit = {},
    onToggleShowTyping: (Boolean) -> Unit = {},
    onToggleReadReceipts: (Boolean) -> Unit = {},
    showOwnerDashboard: Boolean = false,
    onOpenOwnerDashboard: () -> Unit = {},
    onToggleNotifyRequests: (Boolean) -> Unit,
    onToggleNotifyAccepted: (Boolean) -> Unit,
    onToggleNotifyRejected: (Boolean) -> Unit,
    onToggleNotifyMessages: (Boolean) -> Unit = {},
    onToggleNotifyIncomingCalls: (Boolean) -> Unit = {},
    onToggleNotifyMissedCalls: (Boolean) -> Unit = {},
    onToggleNotifyCallUpdates: (Boolean) -> Unit = {},
    onRequestSystemNotificationPermission: () -> Unit = {},
    onUnblockUser: (String) -> Unit,
    onSelectTheme: (ThemeMode) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onSignOut: () -> Unit
) {
    var showEditProfile by remember { mutableStateOf(false) }
    var showBlockedSheet by remember { mutableStateOf(false) }
    var showSignOutConfirm by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
        }

        // Profile Hero Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        VyroAvatar(
                            displayName = account.displayName,
                            colorHex = account.avatarColor,
                            photoDataUrl = account.photoDataUrl,
                            verified = account.verified,
                            size = 68.dp,
                            showStatusRing = true
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = account.displayName,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (account.verified) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    VerifiedBadge(size = 18.dp)
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.AlternateEmail,
                                    null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = account.username,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = account.bio,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                        IconButton(
                            onClick = { showEditProfile = true },
                            modifier = Modifier.testTag("edit_profile_button")
                        ) {
                            Icon(Icons.Rounded.Edit, stringResource(R.string.edit_profile_title))
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${stringResource(R.string.member_since_label)}: ${VyroValidation.formatAccountDate(account.createdAt)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = stringResource(R.string.account_status_active),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        // Owner Dashboard Entry — rendered ONLY for verified magdyelhajj@gmail.com OWNER session (server-enforced too)
        if (showOwnerDashboard) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    onClick = onOpenOwnerDashboard,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_owner_dashboard_card")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AdminPanelSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isArabic) "لوحة المالك" else "Owner Dashboard",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = if (isArabic) "الإحصائيات، التوثيق، إدارة الحسابات، سجل التدقيق" else "Stats, verification, moderation & audit logs",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // Account & Security Section
        item {
            Text(
                text = stringResource(R.string.account_security_section),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenEmailVerification() }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("email_verification_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (emailVerified) Icons.Rounded.MarkEmailRead else Icons.Rounded.MarkEmailUnread,
                            contentDescription = null,
                            tint = if (emailVerified) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.email_verification_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (emailVerified) stringResource(R.string.email_verified_badge)
                                else stringResource(R.string.email_unverified_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (emailVerified) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenPasswordRecovery() }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("password_security_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Key,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.password_recovery_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = account.email,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Privacy Section
        item {
            Text(
                text = stringResource(R.string.privacy_section),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Lock, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.allow_friend_requests), style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (isArabic) "تحكم في ظهورك وإمكانية إرسال طلبات إليك" else "Control whether strangers can send friend requests",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = account.privacyEnum() == FriendRequestPrivacy.EVERYONE,
                            onCheckedChange = onToggleFriendRequests,
                            modifier = Modifier.testTag("privacy_friend_requests_switch")
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = if (isArabic) "من يرى حالة الاتصال (متصل / آخر ظهور)" else "Who can see my online status",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        val currentVis = com.example.domain.model.OnlineVisibility.entries
                            .firstOrNull { it.name == account.onlineVisibility }
                            ?: com.example.domain.model.OnlineVisibility.EVERYONE
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                com.example.domain.model.OnlineVisibility.EVERYONE to (if (isArabic) "الجميع" else "Everyone"),
                                com.example.domain.model.OnlineVisibility.FRIENDS to (if (isArabic) "الأصدقاء" else "Friends"),
                                com.example.domain.model.OnlineVisibility.NOBODY to (if (isArabic) "لا أحد" else "Nobody")
                            ).forEach { (vis, label) ->
                                FilterChip(
                                    selected = currentVis == vis,
                                    onClick = { onSelectOnlineVisibility(vis) },
                                    label = { Text(label) },
                                    modifier = Modifier.testTag("online_vis_${vis.name}")
                                )
                            }
                        }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PrivacyVisibilityChipRow(
                        title = if (isArabic) "من يرى صورتي الشخصية" else "Who can see my profile photo",
                        current = account.photoVisibilityEnum(),
                        isArabic = isArabic,
                        tagPrefix = "photo_vis",
                        onSelect = onSelectPhotoVisibility
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PrivacyVisibilityChipRow(
                        title = if (isArabic) "من يرى النبذة (Bio)" else "Who can see my bio",
                        current = account.bioVisibilityEnum(),
                        isArabic = isArabic,
                        tagPrefix = "bio_vis",
                        onSelect = onSelectBioVisibility
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PrivacyVisibilityChipRow(
                        title = if (isArabic) "من يمكنه إضافتي للمجموعات" else "Who can add me to groups",
                        current = account.groupAddPrivacyEnum(),
                        isArabic = isArabic,
                        tagPrefix = "group_add_vis",
                        onSelect = onSelectGroupAddPrivacy
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isArabic) "إظهار مؤشر الكتابة" else "Show typing indicator",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (isArabic) "عند الإيقاف لن يُرسل للطرف الآخر أنك تكتب" else "When off, others won't see when you type",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = account.showTypingIndicator,
                            onCheckedChange = onToggleShowTyping,
                            modifier = Modifier.testTag("privacy_typing_switch")
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isArabic) "مؤشرات القراءة (الصحّين الأزرقين)" else "Read receipts",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = if (isArabic) "عند الإيقاف لن يُرسل تأكيد قراءة الرسائل" else "When off, opening chats won't mark messages read",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = account.readReceiptsEnabled,
                            onCheckedChange = onToggleReadReceipts,
                            modifier = Modifier.testTag("privacy_read_receipts_switch")
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showBlockedSheet = true }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("blocked_users_row"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Block, null, tint = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.blocked_users_title),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = blockedUsers.size.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (isArabic) {
                                "توضيح أمان صريح: تُنقل بيانات VYRO عبر TLS وتُحمى بقواعد صلاحيات Firestore على الخادم، ولا يدّعي التطبيق تشفيرًا طرفيًا (E2EE) حاليًا. خصوصية الحالات تُضبط من شاشة إنشاء الحالة."
                            } else {
                                "Security disclosure: VYRO uses TLS in transit and server-side Firestore rules. It does not currently claim end-to-end encryption (E2EE). Status audience privacy is configured inside the status composer."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Notifications Section
        item {
            Text(
                text = stringResource(R.string.notifications_section),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    NotificationToggleRow(
                        label = stringResource(R.string.notify_new_messages_label),
                        checked = notifyNewMessages,
                        testTag = "notify_messages_switch",
                        onCheckedChange = onToggleNotifyMessages
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NotificationToggleRow(
                        label = stringResource(R.string.notify_friend_requests_label),
                        checked = notifyFriendRequests,
                        testTag = "notify_requests_switch",
                        onCheckedChange = onToggleNotifyRequests
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NotificationToggleRow(
                        label = stringResource(R.string.notify_friend_accepted_label),
                        checked = notifyFriendAccepted,
                        testTag = "notify_accepted_switch",
                        onCheckedChange = onToggleNotifyAccepted
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NotificationToggleRow(
                        label = stringResource(R.string.notify_friend_rejected_label),
                        checked = notifyFriendRejected,
                        testTag = "notify_rejected_switch",
                        onCheckedChange = onToggleNotifyRejected
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NotificationToggleRow(
                        label = if (isArabic) "إشعارات المكالمات الواردة" else "Incoming call notifications",
                        checked = notifyIncomingCalls,
                        testTag = "notify_incoming_calls_switch",
                        onCheckedChange = onToggleNotifyIncomingCalls
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NotificationToggleRow(
                        label = if (isArabic) "إشعارات المكالمات الفائتة" else "Missed call notifications",
                        checked = notifyMissedCalls,
                        testTag = "notify_missed_calls_switch",
                        onCheckedChange = onToggleNotifyMissedCalls
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    NotificationToggleRow(
                        label = if (isArabic) "تحديثات حالة المكالمات" else "Call status updates",
                        checked = notifyCallUpdates,
                        testTag = "notify_call_updates_switch",
                        onCheckedChange = onToggleNotifyCallUpdates
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    val ctx = LocalContext.current
                    val notifGranted = com.example.core.VyroNotificationHelper.hasNotificationPermission(ctx)
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        if (!notifGranted) {
                            OutlinedButton(
                                onClick = onRequestSystemNotificationPermission,
                                modifier = Modifier.fillMaxWidth().testTag("enable_system_notifications_btn")
                            ) {
                                Icon(Icons.Rounded.Notifications, null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (isArabic) "تفعيل إشعارات النظام (Android)" else "Enable system notifications")
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        Text(
                            text = if (isArabic) {
                                "ملاحظة تقنية صريحة: إشعارات النظام الحالية تعمل أثناء تشغيل VYRO عبر مزامنة Firestore الفورية. إشعارات الدفع الحقيقية عند إغلاق التطبيق بالكامل (FCM) تتطلب خادم إرسال آمن (Cloud Functions ضمن خطة Blaze أو خادم خارجي معتمد)."
                            } else {
                                "Honest note: System notifications currently trigger while VYRO is active via live Firestore sync. True killed-app push delivery (FCM) requires a trusted sender backend (Cloud Functions on Blaze plan or an approved external server)."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Appearance & Language
        item {
            Text(
                text = stringResource(R.string.appearance_section),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.DarkMode, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.theme_mode_label), style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = currentThemeMode == ThemeMode.LIGHT,
                            onClick = { onSelectTheme(ThemeMode.LIGHT) },
                            label = { Text(stringResource(R.string.theme_light)) },
                            modifier = Modifier.testTag("theme_light_chip")
                        )
                        FilterChip(
                            selected = currentThemeMode == ThemeMode.DARK,
                            onClick = { onSelectTheme(ThemeMode.DARK) },
                            label = { Text(stringResource(R.string.theme_dark)) },
                            modifier = Modifier.testTag("theme_dark_chip")
                        )
                        FilterChip(
                            selected = currentThemeMode == ThemeMode.SYSTEM,
                            onClick = { onSelectTheme(ThemeMode.SYSTEM) },
                            label = { Text(stringResource(R.string.theme_system)) },
                            modifier = Modifier.testTag("theme_system_chip")
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(14.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Language, null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.language_label), style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = isArabic,
                            onClick = { onSelectLanguage("ar") },
                            label = { Text(stringResource(R.string.lang_arabic)) },
                            modifier = Modifier.testTag("lang_ar_chip")
                        )
                        FilterChip(
                            selected = !isArabic,
                            onClick = { onSelectLanguage("en") },
                            label = { Text(stringResource(R.string.lang_english)) },
                            modifier = Modifier.testTag("lang_en_chip")
                        )
                    }
                }
            }
        }

        // Sign Out
        item {
            OutlinedButton(
                onClick = { showSignOutConfirm = true },
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, null, Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.sign_out))
            }
            Spacer(modifier = Modifier.height(80.dp))
        }
    }

    if (showEditProfile) {
        val context = LocalContext.current
        val scope = rememberCoroutineScope()
        var name by remember { mutableStateOf(account.displayName) }
        var bio by remember { mutableStateOf(account.bio) }
        var color by remember { mutableStateOf(account.avatarColor) }
        var photoDataUrl by remember { mutableStateOf(account.photoDataUrl) }
        var photoError by remember { mutableStateOf<String?>(null) }
        var newUsername by remember { mutableStateOf(account.username) }
        val photoTooLargeText = stringResource(R.string.photo_too_large_error)

        val photoPicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia()
        ) { uri ->
            if (uri != null) {
                photoError = null
                scope.launch {
                    val encoded = withContext(Dispatchers.IO) {
                        VyroValidation.encodeCompressedAvatar(context, uri)
                    }
                    if (encoded != null) {
                        photoDataUrl = encoded
                    } else {
                        photoError = photoTooLargeText
                    }
                }
            }
        }

        val cleanNewUsername = VyroValidation.normalizeUsername(newUsername)
        val isUsernameChanged = cleanNewUsername != account.username
        val isNewUsernameValid = VyroValidation.isValidUsername(cleanNewUsername)

        AlertDialog(
            onDismissRequest = { showEditProfile = false },
            title = { Text(stringResource(R.string.edit_profile_title)) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        VyroAvatar(
                            displayName = name.ifBlank { "V" },
                            colorHex = color,
                            photoDataUrl = photoDataUrl,
                            verified = account.verified,
                            size = 64.dp
                        )
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("edit_profile_pick_photo_button")
                        ) {
                            Icon(Icons.Rounded.AddAPhoto, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                if (photoDataUrl == null) stringResource(R.string.pick_photo)
                                else stringResource(R.string.change_photo)
                            )
                        }
                    }

                    if (photoError != null) {
                        Text(
                            text = photoError.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AvatarPaletteHex) { hex ->
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(VyroValidation.safeHexColor(hex))
                                    .border(
                                        width = if (hex == color) 3.dp else 0.dp,
                                        color = if (hex == color) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable { color = hex }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(60) },
                        label = { Text(stringResource(R.string.display_name_label)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_name_input")
                    )

                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it.take(200) },
                        label = { Text(stringResource(R.string.bio_label)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_profile_bio_input")
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    Text(
                        text = stringResource(R.string.change_username_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = newUsername,
                            onValueChange = { input ->
                                newUsername = input.filter { it.isLetterOrDigit() || it == '_' || it == '@' }.take(25)
                            },
                            leadingIcon = { Icon(Icons.Rounded.AlternateEmail, null, modifier = Modifier.size(18.dp)) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("edit_username_input")
                        )
                        OutlinedButton(
                            onClick = { onCheckUsername(newUsername) },
                            enabled = isNewUsernameValid && usernameCheckState != UsernameCheckState.Checking,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("edit_check_username_button")
                        ) {
                            Text(stringResource(R.string.check_availability))
                        }
                    }

                    when {
                        newUsername.isNotEmpty() && !isNewUsernameValid -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    stringResource(R.string.username_invalid),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                        isUsernameChanged && usernameCheckState is UsernameCheckState.Available -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.CheckCircle, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    "@$cleanNewUsername — ${stringResource(R.string.username_available)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        isUsernameChanged && usernameCheckState is UsernameCheckState.Taken -> {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.ErrorOutline, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    stringResource(R.string.username_taken),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    if (isUsernameChanged && isNewUsernameValid) {
                        OutlinedButton(
                            onClick = {
                                onChangeUsername(cleanNewUsername) { success ->
                                    if (success) showEditProfile = false
                                }
                            },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_new_username_button")
                        ) {
                            Text(stringResource(R.string.save_username))
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateProfile(name, bio, color, photoDataUrl)
                        showEditProfile = false
                    },
                    enabled = name.isNotBlank() && !isSaving,
                    modifier = Modifier.testTag("save_profile_dialog_button")
                ) { Text(stringResource(R.string.save_label)) }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfile = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }

    if (showBlockedSheet) {
        BlockedUsersSheet(
            blockedUsers = blockedUsers,
            isArabic = isArabic,
            onDismiss = { showBlockedSheet = false },
            onUnblockUser = onUnblockUser
        )
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text(stringResource(R.string.sign_out)) },
            text = {
                Text(if (isArabic) "هل تريد تسجيل الخروج من حسابك في VYRO؟" else "Sign out of your VYRO account?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutConfirm = false
                        onSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.sign_out)) }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun NotificationToggleRow(
    label: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Rounded.Notifications, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun PrivacyVisibilityChipRow(
    title: String,
    current: PrivacyVisibility,
    isArabic: Boolean,
    tagPrefix: String,
    onSelect: (PrivacyVisibility) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium)
        Spacer(modifier = Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                PrivacyVisibility.EVERYONE to (if (isArabic) "الجميع" else "Everyone"),
                PrivacyVisibility.FRIENDS to (if (isArabic) "الأصدقاء" else "Friends"),
                PrivacyVisibility.NOBODY to (if (isArabic) "لا أحد" else "Nobody")
            ).forEach { (vis, label) ->
                FilterChip(
                    selected = current == vis,
                    onClick = { onSelect(vis) },
                    label = { Text(label) },
                    modifier = Modifier.testTag("${tagPrefix}_${vis.name}")
                )
            }
        }
    }
}

