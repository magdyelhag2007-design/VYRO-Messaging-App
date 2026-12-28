package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Badge
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.core.UiState
import com.example.core.VyroNotificationHelper
import com.example.core.VyroValidation
import com.example.data.repository.CallSignalingRepository
import com.example.data.repository.GroupRepository
import com.example.data.repository.OwnerAdminRepository
import com.example.data.repository.VyroRepository
import com.example.data.repository.performSignOut
import com.example.domain.model.AccountStatus
import com.example.domain.model.CallLog
import com.example.domain.model.CallStatus
import com.example.domain.model.CallType
import com.example.domain.model.FriendEntry
import com.example.domain.model.FriendRequestStatus
import com.example.domain.model.NotificationType
import com.example.domain.model.StatusPost
import com.example.domain.model.ThemeMode
import com.example.presentation.CallSessionViewModel
import com.example.presentation.ChatViewModel
import com.example.presentation.GroupChatViewModel
import com.example.presentation.OwnerDashboardViewModel
import com.example.presentation.VyroViewModel
import com.example.ui.screens.AccountDisabledScreen
import com.example.ui.screens.ActiveWebRtcCallScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BlockUserConfirmDialog
import com.example.ui.screens.BlockedUsersSheet
import com.example.ui.screens.CallPermissionDialog
import com.example.ui.screens.CallsScreen
import com.example.ui.screens.ChatDetailScreen
import com.example.ui.screens.ChatsScreen
import com.example.ui.screens.CreateGroupSheet
import com.example.ui.screens.EmailVerificationScreen
import com.example.ui.screens.FriendsScreen
import com.example.ui.screens.FriendsSubTab
import com.example.ui.screens.GroupChatScreen
import com.example.ui.screens.IncomingCallFullScreen
import com.example.ui.screens.JoinGroupByCodeDialog
import com.example.ui.screens.NotificationsSheet
import com.example.ui.screens.OwnerDashboardScreen
import com.example.ui.screens.PasswordRecoveryInfoScreen
import com.example.ui.screens.PublicProfileScreen
import com.example.ui.screens.RemoveFriendConfirmDialog
import com.example.ui.screens.SettingsAndProfileScreen
import com.example.ui.screens.StatusesScreen
import com.example.ui.screens.StoryViewerDialog
import com.example.ui.screens.UsernameOnboardingScreen
import com.example.ui.screens.VyroSplashScreen
import kotlinx.coroutines.launch
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class VyroTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    CHATS(R.string.nav_chats, Icons.AutoMirrored.Rounded.Chat, Icons.AutoMirrored.Outlined.Chat, "nav_chats"),
    FRIENDS(R.string.nav_friends, Icons.Rounded.People, Icons.Outlined.People, "nav_friends"),
    STATUSES(R.string.nav_statuses, Icons.Rounded.DonutLarge, Icons.Outlined.DonutLarge, "nav_statuses"),
    CALLS(R.string.nav_calls, Icons.Rounded.Call, Icons.Outlined.Call, "nav_calls"),
    SETTINGS(R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
}

private data class ActiveChatSession(
    val conversationId: String,
    val peerUid: String,
    val peerName: String,
    val peerUsername: String,
    val peerColor: String
)

data class PendingDeepLink(
    val type: String,
    val targetId: String,
    val actorUid: String,
    val actorName: String,
    val actorUsername: String,
    val actorColor: String
)

private data class PendingCallRequest(
    val peerUid: String = "",
    val peerName: String = "",
    val peerUsername: String = "",
    val peerColor: String = "#009E66",
    val type: CallType = CallType.VOICE,
    val incomingCall: CallLog? = null
)

@Composable
fun VyroRootApp(
    isArabic: Boolean,
    themeMode: ThemeMode,
    notifyFriendRequests: Boolean,
    notifyFriendAccepted: Boolean,
    notifyFriendRejected: Boolean,
    notifyNewMessages: Boolean = true,
    notifyIncomingCalls: Boolean = true,
    notifyMissedCalls: Boolean = true,
    notifyCallUpdates: Boolean = true,
    pendingDeepLink: PendingDeepLink? = null,
    onConsumeDeepLink: () -> Unit = {},
    onSetLanguage: (String) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetNotifyRequests: (Boolean) -> Unit,
    onSetNotifyAccepted: (Boolean) -> Unit,
    onSetNotifyRejected: (Boolean) -> Unit,
    onSetNotifyMessages: (Boolean) -> Unit = {},
    onSetNotifyIncomingCalls: (Boolean) -> Unit = {},
    onSetNotifyMissedCalls: (Boolean) -> Unit = {},
    onSetNotifyCallUpdates: (Boolean) -> Unit = {}
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var showPasswordRecoveryFromAuth by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        if (showPasswordRecoveryFromAuth) {
            PasswordRecoveryInfoScreen(
                isArabic = isArabic,
                onBack = { showPasswordRecoveryFromAuth = false }
            )
        } else {
            AuthScreen(
                isArabic = isArabic,
                onToggleLanguage = { onSetLanguage(if (isArabic) "en" else "ar") },
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onOpenPasswordRecovery = { showPasswordRecoveryFromAuth = true }
            )
        }
    } else {
        key(user.uid) {
            VyroAuthenticatedShell(
                currentUserId = user.uid,
                googleDisplayName = user.displayName.orEmpty(),
                userEmail = user.email.orEmpty(),
                userEmailVerified = user.isEmailVerified,
                isArabic = isArabic,
                themeMode = themeMode,
                notifyFriendRequests = notifyFriendRequests,
                notifyFriendAccepted = notifyFriendAccepted,
                notifyFriendRejected = notifyFriendRejected,
                notifyNewMessages = notifyNewMessages,
                notifyIncomingCalls = notifyIncomingCalls,
                notifyMissedCalls = notifyMissedCalls,
                notifyCallUpdates = notifyCallUpdates,
                pendingDeepLink = pendingDeepLink,
                onConsumeDeepLink = onConsumeDeepLink,
                onSetLanguage = onSetLanguage,
                onSetThemeMode = onSetThemeMode,
                onSetNotifyRequests = onSetNotifyRequests,
                onSetNotifyAccepted = onSetNotifyAccepted,
                onSetNotifyRejected = onSetNotifyRejected,
                onSetNotifyMessages = onSetNotifyMessages,
                onSetNotifyIncomingCalls = onSetNotifyIncomingCalls,
                onSetNotifyMissedCalls = onSetNotifyMissedCalls,
                onSetNotifyCallUpdates = onSetNotifyCallUpdates
            )
        }
    }
}

@Composable
private fun VyroAuthenticatedShell(
    currentUserId: String,
    googleDisplayName: String,
    userEmail: String,
    userEmailVerified: Boolean,
    isArabic: Boolean,
    themeMode: ThemeMode,
    notifyFriendRequests: Boolean,
    notifyFriendAccepted: Boolean,
    notifyFriendRejected: Boolean,
    notifyNewMessages: Boolean,
    notifyIncomingCalls: Boolean,
    notifyMissedCalls: Boolean,
    notifyCallUpdates: Boolean,
    pendingDeepLink: PendingDeepLink?,
    onConsumeDeepLink: () -> Unit,
    onSetLanguage: (String) -> Unit,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetNotifyRequests: (Boolean) -> Unit,
    onSetNotifyAccepted: (Boolean) -> Unit,
    onSetNotifyRejected: (Boolean) -> Unit,
    onSetNotifyMessages: (Boolean) -> Unit,
    onSetNotifyIncomingCalls: (Boolean) -> Unit,
    onSetNotifyMissedCalls: (Boolean) -> Unit,
    onSetNotifyCallUpdates: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val vm: VyroViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                VyroViewModel(VyroRepository(db), currentUserId, GroupRepository(db))
            }
        }
    )

    val callVm: CallSessionViewModel = viewModel(
        key = "call_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                CallSessionViewModel(app, CallSignalingRepository(db), currentUserId)
            }
        }
    )
    val activeWebRtcCall by callVm.callState.collectAsStateWithLifecycle()
    val incomingRingCall by callVm.incomingRing.collectAsStateWithLifecycle()
    val callEventMsg by callVm.callEventMessage.collectAsStateWithLifecycle()

    LaunchedEffect(currentUserId) {
        VyroNotificationHelper.ensureChannels(context, isArabic)
        vm.refreshEmailVerification()
        vm.updatePresence(true)
        vm.cleanupExpiredStatuses()
    }

    // Real lifecycle presence (ON_RESUME online, ON_PAUSE offline) + 60s foreground heartbeat
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, currentUserId) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_RESUME -> vm.updatePresence(true)
                androidx.lifecycle.Lifecycle.Event.ON_PAUSE,
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> vm.updatePresence(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            vm.updatePresence(false)
        }
    }
    LaunchedEffect(currentUserId) {
        while (true) {
            kotlinx.coroutines.delay(60_000L)
            if (lifecycleOwner.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                vm.updatePresence(true)
            }
        }
    }

    val accountState by vm.accountState.collectAsStateWithLifecycle()
    val friendsState by vm.friendsState.collectAsStateWithLifecycle()
    val blockedState by vm.blockedState.collectAsStateWithLifecycle()
    val requestsState by vm.requestsState.collectAsStateWithLifecycle()
    val conversationsState by vm.conversationsState.collectAsStateWithLifecycle()
    val groupsState by vm.groupsState.collectAsStateWithLifecycle()
    val statusesState by vm.statusesState.collectAsStateWithLifecycle()
    val callsState by vm.callsState.collectAsStateWithLifecycle()
    val discoverableState by vm.discoverableState.collectAsStateWithLifecycle()
    val notificationsState by vm.notificationsState.collectAsStateWithLifecycle()
    val publicProfileState by vm.publicProfileState.collectAsStateWithLifecycle()
    val searchState by vm.searchState.collectAsStateWithLifecycle()
    val usernameCheckState by vm.usernameCheckState.collectAsStateWithLifecycle()
    val actionMessage by vm.actionMessage.collectAsStateWithLifecycle()
    val isSaving by vm.isSaving.collectAsStateWithLifecycle()
    val emailVerified by vm.emailVerified.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearMessage()
        }
    }
    LaunchedEffect(callEventMsg) {
        callEventMsg?.let {
            snackbarHostState.showSnackbar(it)
            callVm.clearEventMessage()
        }
    }

    var showAuthRecoveryFromError by remember { mutableStateOf(false) }

    when (val acct = accountState) {
        is UiState.Loading -> VyroSplashScreen()
        is UiState.Error -> {
            if (showAuthRecoveryFromError) {
                PasswordRecoveryInfoScreen(
                    isArabic = isArabic,
                    onBack = { showAuthRecoveryFromError = false }
                )
            } else {
                AuthScreen(
                    isArabic = isArabic,
                    onToggleLanguage = { onSetLanguage(if (isArabic) "en" else "ar") },
                    onAuthSuccess = { },
                    onOpenPasswordRecovery = { showAuthRecoveryFromError = true }
                )
            }
        }
        is UiState.Success -> {
            val account = acct.data
            if (account == null) {
                UsernameOnboardingScreen(
                    suggestedName = googleDisplayName,
                    userEmail = userEmail,
                    isArabic = isArabic,
                    themeMode = themeMode,
                    usernameCheckState = usernameCheckState,
                    isSaving = isSaving,
                    errorMessage = actionMessage,
                    onCheckUsername = vm::checkUsernameAvailability,
                    onCreateProfile = vm::createProfile,
                    onSignOut = { performSignOut(credentialManager, scope) }
                )
            } else if (account.accountStatusEnum() == AccountStatus.DISABLED || account.accountStatusEnum() == AccountStatus.BANNED) {
                AccountDisabledScreen(
                    email = account.email,
                    status = account.accountStatusEnum(),
                    reason = account.statusReason,
                    isArabic = isArabic,
                    onSignOut = { performSignOut(credentialManager, scope) }
                )
            } else {
                var selectedTab by remember { mutableStateOf(VyroTab.CHATS) }
                var friendsSubTab by remember { mutableStateOf(FriendsSubTab.FRIENDS) }
                var activeChat by remember { mutableStateOf<ActiveChatSession?>(null) }
                var activeGroupId by remember { mutableStateOf<String?>(null) }
                var pendingCallReq by remember { mutableStateOf<PendingCallRequest?>(null) }
                var deniedCallPermNeedsCam by remember { mutableStateOf<Boolean?>(null) }
                var initialNotifsSeeded by remember { mutableStateOf(false) }
                var viewingStories by remember { mutableStateOf<List<StatusPost>?>(null) }

                LaunchedEffect(account) { callVm.updateAccount(account) }

                val callPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                    androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions()
                ) { grants ->
                    val req = pendingCallReq ?: return@rememberLauncherForActivityResult
                    val micOk = grants[android.Manifest.permission.RECORD_AUDIO] == true ||
                        androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    val camNeeded = req.type == CallType.VIDEO
                    val camOk = !camNeeded || grants[android.Manifest.permission.CAMERA] == true ||
                        androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    if (micOk && camOk) {
                        deniedCallPermNeedsCam = null
                        val incoming = req.incomingCall
                        if (incoming != null) {
                            callVm.acceptIncomingCall(incoming, account, isArabic)
                        } else {
                            callVm.startOutgoingCall(account, req.peerUid, req.peerName, req.peerUsername, req.peerColor, req.type, isArabic)
                        }
                        pendingCallReq = null
                    } else {
                        deniedCallPermNeedsCam = camNeeded && !camOk
                    }
                }

                val notifPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                    androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
                ) { granted ->
                    val msg = if (granted) {
                        if (isArabic) "تم تفعيل إشعارات النظام" else "System notifications enabled"
                    } else {
                        if (isArabic) "تم رفض إذن الإشعارات" else "Notification permission denied"
                    }
                    android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                }

                val launchOrRequestCall: (PendingCallRequest) -> Unit = { req ->
                    val micOk = androidx.core.content.ContextCompat.checkSelfPermission(
                        context, android.Manifest.permission.RECORD_AUDIO
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    val camNeeded = req.type == CallType.VIDEO
                    val camOk = !camNeeded || androidx.core.content.ContextCompat.checkSelfPermission(
                        context, android.Manifest.permission.CAMERA
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    if (micOk && camOk) {
                        val incoming = req.incomingCall
                        if (incoming != null) {
                            callVm.acceptIncomingCall(incoming, account, isArabic)
                        } else {
                            callVm.startOutgoingCall(account, req.peerUid, req.peerName, req.peerUsername, req.peerColor, req.type, isArabic)
                        }
                    } else {
                        pendingCallReq = req
                        val perms = buildList {
                            add(android.Manifest.permission.RECORD_AUDIO)
                            if (camNeeded) add(android.Manifest.permission.CAMERA)
                        }.toTypedArray()
                        callPermissionLauncher.launch(perms)
                    }
                }
                var viewingProfileUid by remember { mutableStateOf<String?>(null) }
                var showCreateGroupSheet by remember { mutableStateOf(false) }
                var showJoinGroupDialog by remember { mutableStateOf(false) }
                var showEmailVerification by remember { mutableStateOf(false) }
                var showPasswordRecovery by remember { mutableStateOf(false) }
                var showOwnerDashboard by remember { mutableStateOf(false) }
                var showNotificationsSheet by remember { mutableStateOf(false) }
                val isVerifiedOwner = VyroValidation.isOwnerIdentity(
                    email = userEmail,
                    emailVerified = emailVerified || userEmailVerified,
                    role = account.role
                )
                var showBlockedSheetFromFriends by remember { mutableStateOf(false) }
                var removeFriendTarget by remember { mutableStateOf<FriendEntry?>(null) }
                var blockUserTarget by remember { mutableStateOf<Pair<String, Triple<String, String, String>>?>(null) }
                var profileReportTarget by remember { mutableStateOf<Triple<String, String, String>?>(null) }

                val friendsList = (friendsState as? UiState.Success)?.data.orEmpty()
                val groupsList = (groupsState as? UiState.Success)?.data.orEmpty()
                val requestsList = (requestsState as? UiState.Success)?.data.orEmpty()
                val blockedList = (blockedState as? UiState.Success)?.data.orEmpty()
                val notificationsList = (notificationsState as? UiState.Success)?.data.orEmpty()

                val incomingRequestCount = remember(requestsList, currentUserId) {
                    requestsList.count { it.toUid == currentUserId && it.statusEnum() == FriendRequestStatus.PENDING }
                }
                val conversationsList = (conversationsState as? UiState.Success)?.data.orEmpty()
                val mutedConversationIds = remember(conversationsList, currentUserId) {
                    conversationsList.filter { it.isMutedFor(currentUserId) }.map { it.id }.toSet()
                }
                val unreadChatsCount = remember(conversationsList, groupsList, currentUserId) {
                    val convUnread = conversationsList
                        .filter { !it.isArchivedFor(currentUserId) && !it.isMutedFor(currentUserId) }
                        .sumOf { it.unreadFor(currentUserId) }
                    val groupUnread = groupsList
                        .filter { !it.isArchivedFor(currentUserId) && !it.isMutedFor(currentUserId) }
                        .sumOf { it.unreadFor(currentUserId) }
                    convUnread + groupUnread
                }
                val mutedGroupIds = remember(groupsList, currentUserId) {
                    groupsList.filter { it.isMutedFor(currentUserId) }.map { it.id }.toSet()
                }
                val callsList = (callsState as? UiState.Success)?.data.orEmpty()
                val missedCallsCount = remember(callsList, currentUserId) {
                    callsList.count { it.calleeUid == currentUserId && it.statusEnum() == CallStatus.MISSED }
                }
                val unreadNotificationsCount = remember(
                    notificationsList,
                    notifyFriendRequests,
                    notifyFriendAccepted,
                    notifyFriendRejected,
                    notifyNewMessages,
                    notifyIncomingCalls,
                    notifyMissedCalls,
                    notifyCallUpdates,
                    mutedConversationIds,
                    mutedGroupIds
                ) {
                    notificationsList.count { n ->
                        !n.read && when (n.typeEnum()) {
                            NotificationType.FRIEND_REQUEST -> notifyFriendRequests
                            NotificationType.FRIEND_ACCEPTED -> notifyFriendAccepted
                            NotificationType.FRIEND_REJECTED -> notifyFriendRejected
                            NotificationType.NEW_MESSAGE -> notifyNewMessages && (n.conversationId == null || n.conversationId !in mutedConversationIds)
                            NotificationType.GROUP_MENTION -> notifyNewMessages && (n.conversationId == null || n.conversationId !in mutedGroupIds)
                            NotificationType.INCOMING_CALL -> notifyIncomingCalls
                            NotificationType.MISSED_CALL -> notifyMissedCalls
                            NotificationType.CALL_ENDED -> notifyCallUpdates
                            NotificationType.ADMIN_NOTICE -> true
                        }
                    }
                }

                // Trigger real Android system notifications for newly arrived unread items (deduplicated)
                LaunchedEffect(notificationsList, notifyFriendRequests, notifyFriendAccepted, notifyFriendRejected, notifyNewMessages, notifyIncomingCalls, notifyMissedCalls, notifyCallUpdates, mutedConversationIds, mutedGroupIds) {
                    if (!initialNotifsSeeded) {
                        VyroNotificationHelper.markExistingAsSeen(notificationsList.map { it.id })
                        initialNotifsSeeded = true
                        return@LaunchedEffect
                    }
                    notificationsList.filter { !it.read }.take(5).forEach { n ->
                        val allowed = when (n.typeEnum()) {
                            NotificationType.FRIEND_REQUEST -> notifyFriendRequests
                            NotificationType.FRIEND_ACCEPTED -> notifyFriendAccepted
                            NotificationType.FRIEND_REJECTED -> notifyFriendRejected
                            NotificationType.NEW_MESSAGE -> notifyNewMessages && (n.conversationId == null || n.conversationId !in mutedConversationIds)
                            NotificationType.GROUP_MENTION -> notifyNewMessages && (n.conversationId == null || n.conversationId !in mutedGroupIds)
                            NotificationType.INCOMING_CALL -> notifyIncomingCalls
                            NotificationType.MISSED_CALL -> notifyMissedCalls
                            NotificationType.CALL_ENDED -> notifyCallUpdates
                            NotificationType.ADMIN_NOTICE -> true
                        }
                        if (allowed) VyroNotificationHelper.showSystemNotification(context, n, isArabic)
                    }
                }

                // Deep-link routing from tapped Android system notifications
                LaunchedEffect(pendingDeepLink) {
                    val dl = pendingDeepLink ?: return@LaunchedEffect
                    when (NotificationType.entries.firstOrNull { it.name == dl.type }) {
                        NotificationType.NEW_MESSAGE -> if (dl.targetId.isNotBlank() && dl.actorUid.isNotBlank()) {
                            activeChat = ActiveChatSession(dl.targetId, dl.actorUid, dl.actorName.ifBlank { "VYRO" }, dl.actorUsername, dl.actorColor)
                        }
                        NotificationType.GROUP_MENTION -> if (dl.targetId.isNotBlank()) activeGroupId = dl.targetId
                        NotificationType.INCOMING_CALL,
                        NotificationType.MISSED_CALL,
                        NotificationType.CALL_ENDED -> selectedTab = VyroTab.CALLS
                        NotificationType.FRIEND_REQUEST,
                        NotificationType.FRIEND_ACCEPTED,
                        NotificationType.FRIEND_REJECTED -> if (dl.actorUid.isNotBlank()) {
                            viewingProfileUid = dl.actorUid
                            vm.loadPublicProfile(dl.actorUid)
                        }
                        NotificationType.ADMIN_NOTICE -> showNotificationsSheet = true
                        null -> Unit
                    }
                    onConsumeDeepLink()
                }

                val openPublicProfile: (String) -> Unit = { uid ->
                    viewingProfileUid = uid
                    vm.loadPublicProfile(uid)
                }

                val activeChatSession = activeChat
                val profileUid = viewingProfileUid
                if (showEmailVerification) {
                    EmailVerificationScreen(
                        email = account.email,
                        isVerified = emailVerified,
                        isArabic = isArabic,
                        onRefresh = vm::refreshEmailVerification,
                        onSendVerification = vm::sendVerificationEmail,
                        onBack = { showEmailVerification = false },
                        onSignOut = { performSignOut(credentialManager, scope) }
                    )
                } else if (showPasswordRecovery) {
                    PasswordRecoveryInfoScreen(
                        isArabic = isArabic,
                        onBack = { showPasswordRecovery = false }
                    )
                } else if (showOwnerDashboard && isVerifiedOwner) {
                    val ownerVm: OwnerDashboardViewModel = viewModel(
                        key = "owner_$currentUserId",
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY])
                                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                OwnerDashboardViewModel(OwnerAdminRepository(db))
                            }
                        }
                    )
                    OwnerDashboardScreen(
                        vm = ownerVm,
                        adminAccount = account,
                        isArabic = isArabic,
                        onBack = { showOwnerDashboard = false }
                    )
                } else if (profileUid != null) {
                    val incomingReq = requestsList.firstOrNull {
                        it.fromUid == profileUid && it.toUid == currentUserId && it.statusEnum() == FriendRequestStatus.PENDING
                    }
                    val outgoingReq = requestsList.firstOrNull {
                        it.fromUid == currentUserId && it.toUid == profileUid && it.statusEnum() == FriendRequestStatus.PENDING
                    }
                    val isBlocked = blockedList.any { it.blockedUid == profileUid }

                    PublicProfileScreen(
                        myUid = currentUserId,
                        profileState = publicProfileState,
                        friends = friendsList,
                        incomingRequest = incomingReq,
                        outgoingRequest = outgoingReq,
                        isBlockedByMe = isBlocked,
                        isArabic = isArabic,
                        onRetry = { vm.loadPublicProfile(profileUid) },
                        onBack = { viewingProfileUid = null },
                        onSendFriendRequest = vm::sendFriendRequest,
                        onCancelRequest = vm::cancelRequest,
                        onAcceptRequest = vm::acceptRequest,
                        onRejectRequest = vm::rejectRequest,
                        onOpenChat = { friend ->
                            val convId = friend.conversationId.ifBlank {
                                VyroValidation.conversationId(currentUserId, friend.friendUid)
                            }
                            viewingProfileUid = null
                            activeChat = ActiveChatSession(convId, friend.friendUid, friend.displayName, friend.username, friend.avatarColor)
                        },
                        onCallFriend = { friend ->
                            launchOrRequestCall(PendingCallRequest(friend.friendUid, friend.displayName, friend.username, friend.avatarColor, CallType.VOICE))
                        },
                        onVideoCallFriend = { friend ->
                            launchOrRequestCall(PendingCallRequest(friend.friendUid, friend.displayName, friend.username, friend.avatarColor, CallType.VIDEO))
                        },
                        onRequestRemoveFriend = { removeFriendTarget = it },
                        onRequestBlockUser = { uid, username, name, color ->
                            blockUserTarget = uid to Triple(username, name, color)
                        },
                        onUnblockUser = vm::unblockUser,
                        onRequestReport = { uid, username, name ->
                            profileReportTarget = Triple(uid, username, name)
                        }
                    )
                } else if (activeChatSession != null) {
                    val chatVm: ChatViewModel = viewModel(
                        key = "chat_${currentUserId}_${activeChatSession.conversationId}",
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY])
                                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                                ChatViewModel(
                                    repository = VyroRepository(db),
                                    currentUserId = currentUserId,
                                    conversationId = activeChatSession.conversationId,
                                    peerUid = activeChatSession.peerUid
                                )
                            }
                        }
                    )
                    val pageState by chatVm.pageState.collectAsStateWithLifecycle()
                    val activeConv by chatVm.conversationState.collectAsStateWithLifecycle()
                    val peerProfile by chatVm.peerProfileState.collectAsStateWithLifecycle()
                    val replyTo by chatVm.replyTo.collectAsStateWithLifecycle()
                    val editingMessage by chatVm.editingMessage.collectAsStateWithLifecycle()
                    val failedSends by chatVm.failedSends.collectAsStateWithLifecycle()
                    val mediaItems by chatVm.mediaItemsState.collectAsStateWithLifecycle()
                    val isPreparingMedia by chatVm.isPreparingMedia.collectAsStateWithLifecycle()
                    val pendingMediaDraft by chatVm.pendingMediaDraft.collectAsStateWithLifecycle()
                    val showStorageGateDialog by chatVm.showStorageGateDialog.collectAsStateWithLifecycle()
                    val chatActionMsg by chatVm.actionMessage.collectAsStateWithLifecycle()

                    LaunchedEffect(chatActionMsg) {
                        chatActionMsg?.let {
                            android.widget.Toast.makeText(context, it, android.widget.Toast.LENGTH_SHORT).show()
                            chatVm.clearMessage()
                        }
                    }

                    val isFriendNow = friendsList.any { it.friendUid == activeChatSession.peerUid }
                    val isBlockedNow = blockedList.any { it.blockedUid == activeChatSession.peerUid }

                    ChatDetailScreen(
                        myUid = currentUserId,
                        peerUid = activeChatSession.peerUid,
                        peerName = activeChatSession.peerName,
                        peerUsername = activeChatSession.peerUsername,
                        peerColor = activeChatSession.peerColor,
                        isArabic = isArabic,
                        isFriend = isFriendNow,
                        isBlockedByMe = isBlockedNow,
                        friends = friendsList,
                        conversation = activeConv,
                        peerProfile = peerProfile,
                        pageState = pageState,
                        replyTo = replyTo,
                        editingMessage = editingMessage,
                        failedSends = failedSends,
                        mediaItems = mediaItems,
                        isCloudStorageConfigured = chatVm.isCloudStorageConfigured,
                        isPreparingMedia = isPreparingMedia,
                        pendingMediaDraft = pendingMediaDraft,
                        showStorageGateDialog = showStorageGateDialog,
                        onSetPreparingMedia = chatVm::setPreparingMedia,
                        onSetPendingMediaDraft = chatVm::setPendingMediaDraft,
                        onCancelPendingMediaDraft = chatVm::cancelPendingMediaDraft,
                        onAttemptUploadDraft = chatVm::attemptUploadDraft,
                        onOpenStorageGateDialog = chatVm::openStorageGateDialog,
                        onDismissStorageGateDialog = chatVm::dismissStorageGateDialog,
                        onBack = {
                            chatVm.stopTypingNow()
                            activeChat = null
                        },
                        onDraftChanged = { text ->
                            chatVm.onDraftChanged(text, sendTyping = account.showTypingIndicator)
                        },
                        onSendText = { text ->
                            chatVm.sendText(
                                text = text,
                                senderAccount = account,
                                peerMutedOrBlocked = isBlockedNow
                            )
                        },
                        onCancelReply = chatVm::cancelReply,
                        onCancelEdit = chatVm::cancelEdit,
                        onRetryFailed = { failed -> chatVm.retryFailed(failed, account) },
                        onDismissFailed = chatVm::dismissFailed,
                        onLoadOlder = chatVm::loadOlderMessages,
                        onMarkDelivered = chatVm::markDelivered,
                        onMarkRead = { msgs ->
                            chatVm.markRead(msgs, sendReadReceipts = account.readReceiptsEnabled)
                        },
                        onToggleReaction = chatVm::toggleReaction,
                        onStartReply = chatVm::startReply,
                        onStartEdit = chatVm::startEdit,
                        onForwardTo = { friend, text ->
                            val targetConvId = friend.conversationId.ifBlank {
                                VyroValidation.conversationId(currentUserId, friend.friendUid)
                            }
                            chatVm.forwardMessageTo(targetConvId, friend.friendUid, text, account) { ok ->
                                if (ok) {
                                    android.widget.Toast.makeText(
                                        context,
                                        context.getString(R.string.forwarded_success),
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        onTogglePinMessage = chatVm::togglePinMessage,
                        onUnpinMessage = chatVm::unpinCurrentMessage,
                        onDeleteForMe = chatVm::deleteForMe,
                        onDeleteForEveryone = chatVm::deleteForEveryone,
                        onTogglePinChat = chatVm::setPinned,
                        onToggleMuteChat = chatVm::setMuted,
                        onToggleArchiveChat = chatVm::setArchived,
                        onClearHistory = chatVm::clearHistory,
                        onOpenProfile = { openPublicProfile(activeChatSession.peerUid) },
                        onRemoveFriend = {
                            val entry = friendsList.firstOrNull { it.friendUid == activeChatSession.peerUid }
                                ?: FriendEntry(
                                    friendUid = activeChatSession.peerUid,
                                    username = activeChatSession.peerUsername,
                                    displayName = activeChatSession.peerName,
                                    avatarColor = activeChatSession.peerColor,
                                    conversationId = activeChatSession.conversationId
                                )
                            removeFriendTarget = entry
                        },
                        onBlockUser = {
                            blockUserTarget = activeChatSession.peerUid to Triple(
                                activeChatSession.peerUsername,
                                activeChatSession.peerName,
                                activeChatSession.peerColor
                            )
                        },
                        onReportUser = {
                            profileReportTarget = Triple(
                                activeChatSession.peerUid,
                                activeChatSession.peerUsername,
                                activeChatSession.peerName
                            )
                        },
                        onShowToast = { msg ->
                            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                        },
                        onStartVoiceCall = {
                            launchOrRequestCall(PendingCallRequest(activeChatSession.peerUid, activeChatSession.peerName, activeChatSession.peerUsername, activeChatSession.peerColor, CallType.VOICE))
                        },
                        onStartVideoCall = {
                            launchOrRequestCall(PendingCallRequest(activeChatSession.peerUid, activeChatSession.peerName, activeChatSession.peerUsername, activeChatSession.peerColor, CallType.VIDEO))
                        }
                    )
                } else if (activeGroupId != null && vm.groupRepository != null) {
                    val gId = activeGroupId!!
                    val groupVm: GroupChatViewModel = viewModel(
                        key = "grp_${currentUserId}_$gId",
                        factory = viewModelFactory {
                            initializer {
                                GroupChatViewModel(vm.groupRepository, currentUserId, gId)
                            }
                        }
                    )
                    GroupChatScreen(
                        vm = groupVm,
                        me = account,
                        allFriends = friendsList,
                        allGroups = groupsList,
                        isArabic = isArabic,
                        onBack = { activeGroupId = null },
                        onForwardToGroup = { targetGroup, text ->
                            scope.launch {
                                vm.groupRepository.sendGroupMessage(targetGroup, account, text, forwarded = true)
                                    .onSuccess {
                                        android.widget.Toast.makeText(
                                            context,
                                            if (isArabic) "تم التحويل إلى ${targetGroup.name}" else "Forwarded to ${targetGroup.name}",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    }
                            }
                        },
                        onShowToast = { msg ->
                            android.widget.Toast.makeText(context, msg, android.widget.Toast.LENGTH_SHORT).show()
                        }
                    )
                } else {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val useRail = maxWidth >= 600.dp

                        Scaffold(
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            contentWindowInsets = WindowInsets.safeDrawing,
                            bottomBar = {
                                if (!useRail) {
                                    NavigationBar(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        tonalElevation = 3.dp,
                                        windowInsets = WindowInsets.navigationBars
                                    ) {
                                        VyroTab.entries.forEach { tab ->
                                            val badgeCount = when (tab) {
                                                VyroTab.CHATS -> unreadChatsCount
                                                VyroTab.FRIENDS -> incomingRequestCount
                                                VyroTab.CALLS -> missedCallsCount
                                                else -> 0
                                            }
                                            NavigationBarItem(
                                                selected = selectedTab == tab,
                                                onClick = { selectedTab = tab },
                                                icon = {
                                                    BadgedBox(badge = {
                                                        if (badgeCount > 0) Badge { Text(badgeCount.toString()) }
                                                    }) {
                                                        Icon(
                                                            imageVector = if (selectedTab == tab) tab.selectedIcon else tab.unselectedIcon,
                                                            contentDescription = stringResource(tab.labelRes)
                                                        )
                                                    }
                                                },
                                                label = { Text(stringResource(tab.labelRes), maxLines = 1) },
                                                modifier = Modifier.testTag(tab.testTag)
                                            )
                                        }
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(innerPadding)
                            ) {
                                if (useRail) {
                                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                                        VyroTab.entries.forEach { tab ->
                                            val badgeCount = when (tab) {
                                                VyroTab.CHATS -> unreadChatsCount
                                                VyroTab.FRIENDS -> incomingRequestCount
                                                VyroTab.CALLS -> missedCallsCount
                                                else -> 0
                                            }
                                            NavigationRailItem(
                                                selected = selectedTab == tab,
                                                onClick = { selectedTab = tab },
                                                icon = {
                                                    BadgedBox(badge = {
                                                        if (badgeCount > 0) Badge { Text(badgeCount.toString()) }
                                                    }) {
                                                        Icon(
                                                            imageVector = if (selectedTab == tab) tab.selectedIcon else tab.unselectedIcon,
                                                            contentDescription = stringResource(tab.labelRes)
                                                        )
                                                    }
                                                },
                                                label = { Text(stringResource(tab.labelRes)) },
                                                modifier = Modifier.testTag(tab.testTag)
                                            )
                                        }
                                    }
                                }

                                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                    when (selectedTab) {
                                        VyroTab.CHATS -> ChatsScreen(
                                            myUid = currentUserId,
                                            isArabic = isArabic,
                                            conversationsState = conversationsState,
                                            groups = groupsList,
                                            friends = friendsList,
                                            statuses = (statusesState as? UiState.Success)?.data.orEmpty(),
                                            incomingRequestCount = incomingRequestCount,
                                            unreadNotificationsCount = unreadNotificationsCount,
                                            onOpenConversation = { cid, pUid, pName, pUser, pColor ->
                                                activeChat = ActiveChatSession(cid, pUid, pName, pUser, pColor)
                                            },
                                            onOpenGroup = { gId -> activeGroupId = gId },
                                            onCreateGroup = { showCreateGroupSheet = true },
                                            onJoinGroupByCode = { showJoinGroupDialog = true },
                                            onOpenSearch = {
                                                friendsSubTab = FriendsSubTab.SEARCH
                                                selectedTab = VyroTab.FRIENDS
                                            },
                                            onOpenRequests = {
                                                friendsSubTab = FriendsSubTab.INCOMING
                                                selectedTab = VyroTab.FRIENDS
                                            },
                                            onOpenNotifications = { showNotificationsSheet = true },
                                            onOpenPublicProfile = openPublicProfile,
                                            onTogglePinConversation = vm::setConversationPinned,
                                            onToggleArchiveConversation = vm::setConversationArchived,
                                            onToggleMuteConversation = vm::setConversationMuted,
                                            onClearConversation = vm::clearConversationHistory,
                                            onTogglePinGroup = vm::setGroupPinned,
                                            onToggleArchiveGroup = vm::setGroupArchived,
                                            onToggleMuteGroup = vm::setGroupMuted,
                                            onClearGroup = vm::clearGroupHistory,
                                            onOpenStatus = { st ->
                                                viewingStories = listOf(st)
                                            }
                                        )

                                        VyroTab.FRIENDS -> FriendsScreen(
                                            myUid = currentUserId,
                                            isArabic = isArabic,
                                            selectedTab = friendsSubTab,
                                            onSelectTab = { friendsSubTab = it },
                                            friendsState = friendsState,
                                            requestsState = requestsState,
                                            discoverableState = discoverableState,
                                            blockedUsers = blockedList,
                                            unreadNotificationsCount = unreadNotificationsCount,
                                            searchState = searchState,
                                            onSearchUsername = vm::searchByUsername,
                                            onClearSearch = vm::clearSearch,
                                            onOpenPublicProfile = openPublicProfile,
                                            onOpenNotifications = { showNotificationsSheet = true },
                                            onOpenBlocked = { showBlockedSheetFromFriends = true },
                                            onSendRequest = vm::sendFriendRequest,
                                            onAcceptRequest = vm::acceptRequest,
                                            onRejectRequest = vm::rejectRequest,
                                            onCancelRequest = vm::cancelRequest,
                                            onRequestRemoveFriend = { removeFriendTarget = it },
                                            onRequestBlockUser = { uid, username, name, color ->
                                                blockUserTarget = uid to Triple(username, name, color)
                                            },
                                            onReportUser = vm::reportUser,
                                            onOpenChat = { friend ->
                                                val convId = friend.conversationId.ifBlank {
                                                    VyroValidation.conversationId(currentUserId, friend.friendUid)
                                                }
                                                activeChat = ActiveChatSession(
                                                    convId,
                                                    friend.friendUid,
                                                    friend.displayName,
                                                    friend.username,
                                                    friend.avatarColor
                                                )
                                            },
                                            onCallFriend = { friend, type ->
                                                launchOrRequestCall(PendingCallRequest(friend.friendUid, friend.displayName, friend.username, friend.avatarColor, type))
                                            }
                                        )

                                        VyroTab.STATUSES -> StatusesScreen(
                                            myUid = currentUserId,
                                            isArabic = isArabic,
                                            statusesState = statusesState,
                                            friends = friendsList,
                                            onPostStatus = { caption, bg, endHex, font, privacy, selected ->
                                                vm.postStatus(caption, bg, endHex, font, privacy, selected)
                                            },
                                            onViewOwnerStatuses = { list ->
                                                viewingStories = list
                                            }
                                        )

                                        VyroTab.CALLS -> CallsScreen(
                                            myUid = currentUserId,
                                            isArabic = isArabic,
                                            callsState = callsState,
                                            onRedial = { pUid, pName, pUser, pColor, type ->
                                                launchOrRequestCall(PendingCallRequest(pUid, pName, pUser, pColor, type))
                                            }
                                        )

                                        VyroTab.SETTINGS -> SettingsAndProfileScreen(
                                            account = account,
                                            blockedUsers = blockedList,
                                            emailVerified = emailVerified,
                                            isArabic = isArabic,
                                            currentThemeMode = themeMode,
                                            notifyFriendRequests = notifyFriendRequests,
                                            notifyFriendAccepted = notifyFriendAccepted,
                                            notifyFriendRejected = notifyFriendRejected,
                                            notifyNewMessages = notifyNewMessages,
                                            notifyIncomingCalls = notifyIncomingCalls,
                                            notifyMissedCalls = notifyMissedCalls,
                                            notifyCallUpdates = notifyCallUpdates,
                                            isSaving = isSaving,
                                            usernameCheckState = usernameCheckState,
                                            onCheckUsername = vm::checkUsernameAvailability,
                                            onUpdateProfile = vm::updateProfile,
                                            onChangeUsername = vm::changeUsername,
                                            onOpenEmailVerification = { showEmailVerification = true },
                                            onOpenPasswordRecovery = { showPasswordRecovery = true },
                                            onToggleFriendRequests = vm::toggleFriendRequestPrivacy,
                                            onSelectOnlineVisibility = vm::updateOnlineVisibility,
                                            onSelectPhotoVisibility = { vis ->
                                                vm.updatePrivacySetting(photoVisibility = vis)
                                            },
                                            onSelectBioVisibility = { vis ->
                                                vm.updatePrivacySetting(bioVisibility = vis)
                                            },
                                            onSelectGroupAddPrivacy = { vis ->
                                                vm.updatePrivacySetting(groupAddPrivacy = vis)
                                            },
                                            onToggleShowTyping = { enabled ->
                                                vm.updatePrivacySetting(showTypingIndicator = enabled)
                                            },
                                            onToggleReadReceipts = { enabled ->
                                                vm.updatePrivacySetting(readReceiptsEnabled = enabled)
                                            },
                                            showOwnerDashboard = isVerifiedOwner,
                                            onOpenOwnerDashboard = {
                                                if (isVerifiedOwner) showOwnerDashboard = true
                                            },
                                            onToggleNotifyRequests = onSetNotifyRequests,
                                            onToggleNotifyAccepted = onSetNotifyAccepted,
                                            onToggleNotifyRejected = onSetNotifyRejected,
                                            onToggleNotifyMessages = onSetNotifyMessages,
                                            onToggleNotifyIncomingCalls = onSetNotifyIncomingCalls,
                                            onToggleNotifyMissedCalls = onSetNotifyMissedCalls,
                                            onToggleNotifyCallUpdates = onSetNotifyCallUpdates,
                                            onRequestSystemNotificationPermission = {
                                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                                                    notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                                }
                                            },
                                            onUnblockUser = vm::unblockUser,
                                            onSelectTheme = { mode ->
                                                onSetThemeMode(mode)
                                                vm.syncPreferencesToCloud(if (isArabic) "ar" else "en", mode)
                                            },
                                            onSelectLanguage = { lang ->
                                                onSetLanguage(lang)
                                                vm.syncPreferencesToCloud(lang, themeMode)
                                            },
                                            onSignOut = { performSignOut(credentialManager, scope) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (showNotificationsSheet) {
                    NotificationsSheet(
                        notifications = notificationsList,
                        notifyRequests = notifyFriendRequests,
                        notifyAccepted = notifyFriendAccepted,
                        notifyRejected = notifyFriendRejected,
                        notifyMessages = notifyNewMessages,
                        notifyIncomingCalls = notifyIncomingCalls,
                        notifyMissedCalls = notifyMissedCalls,
                        notifyCallUpdates = notifyCallUpdates,
                        mutedConversationIds = mutedConversationIds,
                        onDismiss = { showNotificationsSheet = false },
                        onMarkRead = vm::markNotificationRead,
                        onMarkAllRead = vm::markAllNotificationsRead,
                        onOpenProfile = openPublicProfile,
                        onOpenConversation = { cid, pUid, pName, pUser, pColor ->
                            activeChat = ActiveChatSession(cid, pUid, pName, pUser, pColor)
                        },
                        onOpenGroup = { gId -> activeGroupId = gId },
                        onOpenCalls = { selectedTab = VyroTab.CALLS }
                    )
                }

                if (showBlockedSheetFromFriends) {
                    BlockedUsersSheet(
                        blockedUsers = blockedList,
                        isArabic = isArabic,
                        onDismiss = { showBlockedSheetFromFriends = false },
                        onUnblockUser = vm::unblockUser
                    )
                }

                removeFriendTarget?.let { target ->
                    RemoveFriendConfirmDialog(
                        displayName = target.displayName,
                        onConfirm = {
                            vm.removeFriend(target.friendUid)
                            removeFriendTarget = null
                        },
                        onDismiss = { removeFriendTarget = null }
                    )
                }

                blockUserTarget?.let { (uid, info) ->
                    BlockUserConfirmDialog(
                        displayName = info.second,
                        onConfirm = {
                            vm.blockUser(uid, info.first, info.second, info.third)
                            blockUserTarget = null
                            if (viewingProfileUid == uid) viewingProfileUid = null
                        },
                        onDismiss = { blockUserTarget = null }
                    )
                }

                profileReportTarget?.let { (uid, username, name) ->
                    var reason by remember { mutableStateOf(if (isArabic) "إزعاج أو محتوى غير لائق" else "Spam or abusive behavior") }
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { profileReportTarget = null },
                        title = { Text("${stringResource(R.string.report_user)} @$username") },
                        text = {
                            androidx.compose.foundation.layout.Column {
                                Text(name, style = MaterialTheme.typography.titleMedium)
                                androidx.compose.material3.OutlinedTextField(
                                    value = reason,
                                    onValueChange = { reason = it.take(80) },
                                    label = { Text(if (isArabic) "سبب البلاغ" else "Reason") }
                                )
                            }
                        },
                        confirmButton = {
                            androidx.compose.material3.Button(onClick = {
                                vm.reportUser(uid, username, reason)
                                profileReportTarget = null
                            }) { Text(stringResource(R.string.send_cd)) }
                        },
                        dismissButton = {
                            androidx.compose.material3.TextButton(onClick = { profileReportTarget = null }) {
                                Text(stringResource(R.string.cancel))
                            }
                        }
                    )
                }

                if (showCreateGroupSheet) {
                    CreateGroupSheet(
                        friends = friendsList,
                        isArabic = isArabic,
                        isSaving = isSaving,
                        onDismiss = { showCreateGroupSheet = false },
                        onCreate = { name, desc, color, photo, selected ->
                            vm.createGroup(
                                name = name,
                                description = desc,
                                avatarColor = color,
                                photoDataUrl = photo,
                                selectedFriends = selected,
                                systemText = if (isArabic) "أنشأ ${account.displayName} المجموعة" else "${account.displayName} created this group",
                                onCreated = { gId ->
                                    showCreateGroupSheet = false
                                    activeGroupId = gId
                                }
                            )
                        }
                    )
                }

                if (showJoinGroupDialog) {
                    JoinGroupByCodeDialog(
                        isArabic = isArabic,
                        isSaving = isSaving,
                        onDismiss = { showJoinGroupDialog = false },
                        onJoin = { code ->
                            vm.joinGroupByCode(
                                rawCode = code,
                                systemText = if (isArabic) "انضم ${account.displayName} عبر رمز الدعوة" else "${account.displayName} joined via invite code",
                                onJoined = { gId ->
                                    showJoinGroupDialog = false
                                    activeGroupId = gId
                                }
                            )
                        }
                    )
                }

                viewingStories?.let { stories ->
                    StoryViewerDialog(
                        statuses = stories,
                        myUid = currentUserId,
                        isArabic = isArabic,
                        observeViewers = vm::observeStatusViewers,
                        onMarkViewed = vm::markStatusViewed,
                        onReplyPrivately = { ownerUid, ownerName, ownerUsername, ownerColor, _ ->
                            val convId = VyroValidation.conversationId(currentUserId, ownerUid)
                            activeChat = ActiveChatSession(convId, ownerUid, ownerName, ownerUsername, ownerColor)
                        },
                        onDeleteStatus = { statusId -> vm.deleteStatus(statusId) },
                        onDismiss = { viewingStories = null }
                    )
                }

                val incoming = incomingRingCall
                if (incoming != null && activeWebRtcCall == null) {
                    IncomingCallFullScreen(
                        call = incoming,
                        isArabic = isArabic,
                        onAccept = {
                            launchOrRequestCall(
                                PendingCallRequest(
                                    peerUid = incoming.callerUid,
                                    peerName = incoming.callerDisplayName,
                                    peerUsername = incoming.callerUsername,
                                    peerColor = incoming.callerAvatarColor,
                                    type = incoming.typeEnum(),
                                    incomingCall = incoming
                                )
                            )
                        },
                        onReject = { callVm.rejectIncomingCall(incoming, account) }
                    )
                }

                activeWebRtcCall?.let { callState ->
                    ActiveWebRtcCallScreen(
                        state = callState,
                        isArabic = isArabic,
                        onBindLocalRenderer = callVm::bindLocalRenderer,
                        onBindRemoteRenderer = callVm::bindRemoteRenderer,
                        onToggleMute = callVm::toggleMute,
                        onToggleSpeaker = callVm::toggleSpeaker,
                        onToggleCamera = callVm::toggleCamera,
                        onSwitchCamera = callVm::switchCamera,
                        onRetry = callVm::retryConnection,
                        onHangUp = { callVm.hangUp(isArabic) }
                    )
                }

                deniedCallPermNeedsCam?.let { needsCam ->
                    CallPermissionDialog(
                        needsCamera = needsCam,
                        isArabic = isArabic,
                        onRequestAgain = {
                            val req = pendingCallReq
                            deniedCallPermNeedsCam = null
                            if (req != null) launchOrRequestCall(req)
                        },
                        onOpenSettings = {
                            deniedCallPermNeedsCam = null
                            val intent = android.content.Intent(
                                android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                android.net.Uri.fromParts("package", context.packageName, null)
                            )
                            context.startActivity(intent)
                        },
                        onDismiss = {
                            deniedCallPermNeedsCam = null
                            pendingCallReq = null
                        }
                    )
                }
            }
        }
    }
}
