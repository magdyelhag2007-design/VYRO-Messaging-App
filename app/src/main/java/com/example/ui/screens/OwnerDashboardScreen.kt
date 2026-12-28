package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.UiState
import com.example.core.VyroValidation
import com.example.domain.model.AccountStatus
import com.example.domain.model.AdminAuditLog
import com.example.domain.model.AbuseReport
import com.example.domain.model.AdminErrorLog
import com.example.domain.model.OwnerDashboardStats
import com.example.domain.model.UserAccount
import com.example.domain.model.UserRole
import com.example.presentation.OwnerDashboardViewModel
import com.example.presentation.OwnerUserFilter
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.VyroAvatar

private data class ModerationDialogState(
    val target: UserAccount,
    val newStatus: AccountStatus
)

private data class VerifyDialogState(
    val target: UserAccount,
    val verify: Boolean
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerDashboardScreen(
    vm: OwnerDashboardViewModel,
    adminAccount: UserAccount,
    isArabic: Boolean,
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val usersState by vm.usersState.collectAsStateWithLifecycle()
    val auditLogsState by vm.auditLogsState.collectAsStateWithLifecycle()
    val reportsState by vm.reportsState.collectAsStateWithLifecycle()
    val errorLogsState by vm.errorLogsState.collectAsStateWithLifecycle()
    val stats by vm.statsState.collectAsStateWithLifecycle()
    val searchQuery by vm.searchQuery.collectAsStateWithLifecycle()
    val statusFilter by vm.statusFilter.collectAsStateWithLifecycle()
    val isBusy by vm.isBusy.collectAsStateWithLifecycle()
    val actionMessage by vm.actionMessage.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) }
    var moderationTarget by remember { mutableStateOf<ModerationDialogState?>(null) }
    var verifyTarget by remember { mutableStateOf<VerifyDialogState?>(null) }
    var noticeTarget by remember { mutableStateOf<UserAccount?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearMessage()
        }
    }

    val tabs = listOf(
        if (isArabic) "الإحصائيات" else "Overview",
        if (isArabic) "المستخدمون" else "Users",
        if (isArabic) "سجل التدقيق" else "Audit Log",
        if (isArabic) "البلاغات والأخطاء" else "Reports & Errors"
    )

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AdminPanelSettings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isArabic) "لوحة المالك" else "Owner Dashboard")
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("owner_dashboard_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = if (isArabic) "رجوع" else "Back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = vm::refreshCounts,
                        modifier = Modifier.testTag("owner_refresh_counts_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = if (isArabic) "تحديث الإحصائيات" else "Refresh stats"
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Privacy-first guarantee banner
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isArabic) {
                            "وضع الخصوصية الصارم: هذه اللوحة مخصصة للحساب الموثق ${VyroValidation.RESERVED_OWNER_EMAIL} ولا تتيح قراءة محتوى الرسائل الخاصة."
                        } else {
                            "Privacy-first lock: restricted to verified ${VyroValidation.RESERVED_OWNER_EMAIL}. Zero access to private message contents."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            PrimaryScrollableTabRow(selectedTabIndex = selectedTab) {
                tabs.forEachIndexed { idx, label ->
                    Tab(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        text = { Text(label) },
                        modifier = Modifier.testTag("owner_tab_$idx")
                    )
                }
            }

            when (selectedTab) {
                0 -> OwnerOverviewTab(stats = stats, isArabic = isArabic)
                1 -> OwnerUsersTab(
                    usersState = usersState,
                    adminUid = adminAccount.userId.ifBlank { adminAccount.id },
                    searchQuery = searchQuery,
                    statusFilter = statusFilter,
                    isBusy = isBusy,
                    isArabic = isArabic,
                    onSearchChanged = vm::setSearchQuery,
                    onFilterChanged = vm::setStatusFilter,
                    onRequestVerify = { user, verify -> verifyTarget = VerifyDialogState(user, verify) },
                    onRequestStatus = { user, status -> moderationTarget = ModerationDialogState(user, status) },
                    onRequestNotice = { user -> noticeTarget = user }
                )
                2 -> OwnerAuditLogsTab(logsState = auditLogsState, isArabic = isArabic)
                3 -> OwnerReportsAndErrorsTab(
                    reportsState = reportsState,
                    errorLogsState = errorLogsState,
                    isArabic = isArabic
                )
            }
        }
    }

    verifyTarget?.let { state ->
        ReasonInputDialog(
            title = if (state.verify) {
                if (isArabic) "توثيق @${state.target.username}" else "Verify @${state.target.username}"
            } else {
                if (isArabic) "إزالة توثيق @${state.target.username}" else "Remove verification from @${state.target.username}"
            },
            label = if (isArabic) "سبب التغيير (يُسجّل في سجل التدقيق)" else "Reason (recorded in audit log)",
            confirmLabel = if (state.verify) {
                if (isArabic) "منح التوثيق" else "Verify"
            } else {
                if (isArabic) "إزالة التوثيق" else "Unverify"
            },
            isArabic = isArabic,
            onDismiss = { verifyTarget = null },
            onConfirm = { reason ->
                vm.toggleVerified(state.target, state.verify, reason, isArabic)
                verifyTarget = null
            }
        )
    }

    moderationTarget?.let { state ->
        val actionLabel = when (state.newStatus) {
            AccountStatus.DISABLED -> if (isArabic) "تعطيل" else "Disable"
            AccountStatus.BANNED -> if (isArabic) "حظر" else "Ban"
            AccountStatus.ACTIVE -> if (isArabic) "إعادة تفعيل" else "Reactivate"
        }
        ReasonInputDialog(
            title = "$actionLabel @${state.target.username}",
            label = if (isArabic) "السبب الإداري (إلزامي لسجل التدقيق)" else "Moderation reason (logged)",
            confirmLabel = actionLabel,
            isDestructive = state.newStatus != AccountStatus.ACTIVE,
            isArabic = isArabic,
            onDismiss = { moderationTarget = null },
            onConfirm = { reason ->
                vm.changeAccountStatus(state.target, state.newStatus, reason, isArabic)
                moderationTarget = null
            }
        )
    }

    noticeTarget?.let { target ->
        ReasonInputDialog(
            title = if (isArabic) "إرسال إشعار إداري إلى @${target.username}" else "Send notice to @${target.username}",
            label = if (isArabic) "نص الإشعار الرسمي (حتى 120 حرفًا)" else "Official notice text (max 120 chars)",
            confirmLabel = if (isArabic) "إرسال" else "Send",
            maxChars = VyroValidation.MAX_ADMIN_NOTICE_LENGTH,
            isArabic = isArabic,
            onDismiss = { noticeTarget = null },
            onConfirm = { text ->
                vm.sendAdminNotice(target, adminAccount, text, isArabic)
                noticeTarget = null
            }
        )
    }
}

@Composable
private fun OwnerOverviewTab(stats: OwnerDashboardStats, isArabic: Boolean) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatMetricCard(
                    title = if (isArabic) "إجمالي المستخدمين" else "Total Users",
                    value = stats.totalUsers.toString(),
                    modifier = Modifier.weight(1f)
                )
                StatMetricCard(
                    title = if (isArabic) "النشطون" else "Active",
                    value = stats.activeUsers.toString(),
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatMetricCard(
                    title = if (isArabic) "جدد (7 أيام)" else "New (7d)",
                    value = stats.newUsersLast7Days.toString(),
                    modifier = Modifier.weight(1f)
                )
                StatMetricCard(
                    title = if (isArabic) "الموثقون" else "Verified",
                    value = stats.verifiedUsers.toString(),
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatMetricCard(
                    title = if (isArabic) "المعطلون" else "Disabled",
                    value = stats.disabledUsers.toString(),
                    isWarning = stats.disabledUsers > 0,
                    modifier = Modifier.weight(1f)
                )
                StatMetricCard(
                    title = if (isArabic) "المحظورون" else "Banned",
                    value = stats.bannedUsers.toString(),
                    isWarning = stats.bannedUsers > 0,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        item {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        }
        item {
            Text(
                text = if (isArabic) "إحصائيات مجمعة بدون محتوى خاص" else "Privacy-safe aggregate counts",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatMetricCard(
                    title = if (isArabic) "المحادثات" else "Conversations",
                    value = stats.totalConversations.toString(),
                    modifier = Modifier.weight(1f)
                )
                StatMetricCard(
                    title = if (isArabic) "المجموعات" else "Groups",
                    value = stats.totalGroups.toString(),
                    modifier = Modifier.weight(1f)
                )
                StatMetricCard(
                    title = if (isArabic) "البلاغات" else "Reports",
                    value = stats.totalReports.toString(),
                    isWarning = stats.totalReports > 0,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun StatMetricCard(
    title: String,
    value: String,
    isWarning: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isWarning) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = if (isWarning) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun OwnerUsersTab(
    usersState: UiState<List<UserAccount>>,
    adminUid: String,
    searchQuery: String,
    statusFilter: OwnerUserFilter,
    isBusy: Boolean,
    isArabic: Boolean,
    onSearchChanged: (String) -> Unit,
    onFilterChanged: (OwnerUserFilter) -> Unit,
    onRequestVerify: (UserAccount, Boolean) -> Unit,
    onRequestStatus: (UserAccount, AccountStatus) -> Unit,
    onRequestNotice: (UserAccount) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChanged,
            placeholder = {
                Text(if (isArabic) "بحث بـ @username أو الاسم" else "Search @username or name")
            },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("owner_user_search_input")
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                OwnerUserFilter.ALL to (if (isArabic) "الكل" else "All"),
                OwnerUserFilter.ACTIVE to (if (isArabic) "نشط" else "Active"),
                OwnerUserFilter.VERIFIED to (if (isArabic) "موثق" else "Verified"),
                OwnerUserFilter.DISABLED to (if (isArabic) "معطل" else "Disabled"),
                OwnerUserFilter.BANNED to (if (isArabic) "محظور" else "Banned")
            ).forEach { (filter, label) ->
                FilterChip(
                    selected = statusFilter == filter,
                    onClick = { onFilterChanged(filter) },
                    label = { Text(label) },
                    modifier = Modifier.testTag("owner_filter_${filter.name}")
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))

        when (usersState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            is UiState.Error -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(usersState.message, color = MaterialTheme.colorScheme.error)
            }
            is UiState.Success -> {
                val q = VyroValidation.normalizeUsername(searchQuery)
                val rawQ = searchQuery.trim().lowercase()
                val filtered = usersState.data.filter { user ->
                    val statusOk = when (statusFilter) {
                        OwnerUserFilter.ALL -> true
                        OwnerUserFilter.ACTIVE -> user.accountStatusEnum() == AccountStatus.ACTIVE
                        OwnerUserFilter.VERIFIED -> user.verified
                        OwnerUserFilter.DISABLED -> user.accountStatusEnum() == AccountStatus.DISABLED
                        OwnerUserFilter.BANNED -> user.accountStatusEnum() == AccountStatus.BANNED
                    }
                    val queryOk = rawQ.isBlank() ||
                        user.username.lowercase().contains(q) ||
                        user.displayName.lowercase().contains(rawQ)
                    statusOk && queryOk
                }
                if (filtered.isEmpty()) {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.People, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (isArabic) "لا توجد حسابات مطابقة" else "No matching accounts")
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered, key = { it.userId.ifBlank { it.id } }) { user ->
                            OwnerUserCard(
                                user = user,
                                isSelfOrOwner = user.userId == adminUid || user.roleEnum() == UserRole.OWNER,
                                isBusy = isBusy,
                                isArabic = isArabic,
                                onToggleVerify = { onRequestVerify(user, !user.verified) },
                                onSetStatus = { status -> onRequestStatus(user, status) },
                                onSendNotice = { onRequestNotice(user) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OwnerUserCard(
    user: UserAccount,
    isSelfOrOwner: Boolean,
    isBusy: Boolean,
    isArabic: Boolean,
    onToggleVerify: () -> Unit,
    onSetStatus: (AccountStatus) -> Unit,
    onSendNotice: () -> Unit
) {
    val status = user.accountStatusEnum()
    val statusColor = when (status) {
        AccountStatus.ACTIVE -> MaterialTheme.colorScheme.primary
        AccountStatus.DISABLED -> Color(0xFFD97706)
        AccountStatus.BANNED -> MaterialTheme.colorScheme.error
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                VyroAvatar(
                    displayName = user.displayName,
                    colorHex = user.avatarColor,
                    photoDataUrl = user.photoDataUrl,
                    verified = user.verified,
                    size = 46.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = user.displayName.ifBlank { user.username },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (user.verified) {
                            Spacer(modifier = Modifier.width(4.dp))
                            VerifiedBadge(size = 16.dp)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AlternateEmail, null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "${user.username} · ${VyroValidation.formatAccountDate(user.createdAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = statusColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = if (user.roleEnum() == UserRole.OWNER) "OWNER" else status.name,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (!user.statusReason.isNullOrBlank()) {
                Text(
                    text = "${if (isArabic) "السبب:" else "Reason:"} ${user.statusReason}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onToggleVerify,
                    enabled = !isBusy,
                    modifier = Modifier.testTag("owner_verify_${user.username}")
                ) {
                    Icon(Icons.Rounded.Verified, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        if (user.verified) (if (isArabic) "إزالة التوثيق" else "Unverify")
                        else (if (isArabic) "توثيق" else "Verify")
                    )
                }
                if (!isSelfOrOwner) {
                    OutlinedButton(
                        onClick = onSendNotice,
                        enabled = !isBusy,
                        modifier = Modifier.testTag("owner_notice_${user.username}")
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(if (isArabic) "إشعار" else "Notice")
                    }
                    if (status == AccountStatus.ACTIVE) {
                        OutlinedButton(
                            onClick = { onSetStatus(AccountStatus.DISABLED) },
                            enabled = !isBusy,
                            modifier = Modifier.testTag("owner_disable_${user.username}")
                        ) {
                            Text(if (isArabic) "تعطيل" else "Disable")
                        }
                        OutlinedButton(
                            onClick = { onSetStatus(AccountStatus.BANNED) },
                            enabled = !isBusy,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.testTag("owner_ban_${user.username}")
                        ) {
                            Icon(Icons.Rounded.Block, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isArabic) "حظر" else "Ban")
                        }
                    } else {
                        Button(
                            onClick = { onSetStatus(AccountStatus.ACTIVE) },
                            enabled = !isBusy,
                            modifier = Modifier.testTag("owner_enable_${user.username}")
                        ) {
                            Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (isArabic) "تفعيل" else "Reactivate")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OwnerAuditLogsTab(logsState: UiState<List<AdminAuditLog>>, isArabic: Boolean) {
    when (logsState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is UiState.Error -> Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
            Text(logsState.message, color = MaterialTheme.colorScheme.error)
        }
        is UiState.Success -> {
            if (logsState.data.isEmpty()) {
                Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(if (isArabic) "لا توجد عمليات إدارية مسجّلة بعد" else "No audit log entries yet")
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(logsState.data, key = { it.id }) { log ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${log.action} · @${log.targetUsername.ifBlank { log.targetUid.take(8) }}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (log.reason.isNotBlank()) {
                                        Text(
                                            text = log.reason,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    Text(
                                        text = "${log.adminEmail} · ${VyroValidation.formatMessageTime(log.createdAt)}",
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
private fun OwnerReportsAndErrorsTab(
    reportsState: UiState<List<AbuseReport>>,
    errorLogsState: UiState<List<AdminErrorLog>>,
    isArabic: Boolean
) {
    val reports = (reportsState as? UiState.Success)?.data.orEmpty()
    val errors = (errorLogsState as? UiState.Success)?.data.orEmpty()

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Flag, null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isArabic) "البلاغات (${reports.size})" else "Abuse Reports (${reports.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (reports.isEmpty()) {
            item {
                Text(
                    text = if (isArabic) "لا توجد بلاغات حاليًا" else "No reports right now",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(reports, key = { "rep_${it.id}" }) { rep ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("@${rep.reportedUsername}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        Text(rep.reason, style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = VyroValidation.formatMessageTime(rep.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(6.dp)) }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.BugReport, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isArabic) "سجل الأخطاء المنقّى (${errors.size})" else "Sanitized Error Logs (${errors.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
        if (errors.isEmpty()) {
            item {
                Text(
                    text = if (isArabic) "لا توجد أخطاء مسجّلة" else "No sanitized error logs",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(errors, key = { "err_${it.id}" }) { err ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("${err.category} · ${err.screen}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        Text(err.message, style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = VyroValidation.formatMessageTime(err.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReasonInputDialog(
    title: String,
    label: String,
    confirmLabel: String,
    isDestructive: Boolean = false,
    maxChars: Int = VyroValidation.MAX_ADMIN_REASON_LENGTH,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var input by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it.take(maxChars) },
                label = { Text(label) },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("owner_reason_input")
            )
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(input.trim()) },
                colors = if (isDestructive) ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                else ButtonDefaults.buttonColors(),
                modifier = Modifier.testTag("owner_reason_confirm_button")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isArabic) "إلغاء" else "Cancel")
            }
        }
    )
}
