package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AlternateEmail
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonRemove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.UiState
import com.example.core.VyroValidation
import com.example.domain.model.BlockedUser
import com.example.domain.model.CallType
import com.example.domain.model.FriendEntry
import com.example.domain.model.FriendRequest
import com.example.domain.model.FriendRequestPrivacy
import com.example.domain.model.FriendRequestStatus
import com.example.domain.model.UsernameEntry
import com.example.presentation.UsernameSearchState
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.VyroAvatar
import com.example.ui.components.VyroCountBadge
import com.example.ui.components.VyroEmptyState
import com.google.firebase.Timestamp

enum class FriendsSubTab { FRIENDS, SEARCH, INCOMING, SENT }
private enum class FriendSortMode { NAME, RECENT }

@Composable
fun FriendsScreen(
    myUid: String,
    isArabic: Boolean,
    selectedTab: FriendsSubTab,
    onSelectTab: (FriendsSubTab) -> Unit,
    friendsState: UiState<List<FriendEntry>>,
    requestsState: UiState<List<FriendRequest>>,
    discoverableState: UiState<List<UsernameEntry>>,
    blockedUsers: List<BlockedUser>,
    unreadNotificationsCount: Int,
    searchState: UsernameSearchState,
    onSearchUsername: (String) -> Unit,
    onClearSearch: () -> Unit,
    onOpenPublicProfile: (String) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenBlocked: () -> Unit,
    onSendRequest: (UsernameEntry) -> Unit,
    onAcceptRequest: (FriendRequest) -> Unit,
    onRejectRequest: (FriendRequest) -> Unit,
    onCancelRequest: (String) -> Unit,
    onRequestRemoveFriend: (FriendEntry) -> Unit,
    onRequestBlockUser: (uid: String, username: String, name: String, color: String) -> Unit,
    onReportUser: (uid: String, username: String, reason: String) -> Unit,
    onOpenChat: (FriendEntry) -> Unit,
    onCallFriend: (FriendEntry, CallType) -> Unit
) {
    val friendsList = (friendsState as? UiState.Success)?.data.orEmpty()
    val requestsList = (requestsState as? UiState.Success)?.data.orEmpty()
    val incomingPending = remember(requestsList, myUid) {
        requestsList.filter { it.toUid == myUid && it.statusEnum() == FriendRequestStatus.PENDING }
    }
    val outgoingPending = remember(requestsList, myUid) {
        requestsList.filter { it.fromUid == myUid && it.statusEnum() == FriendRequestStatus.PENDING }
    }

    var reportTarget by remember { mutableStateOf<Triple<String, String, String>?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.nav_friends),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onOpenBlocked,
                        modifier = Modifier.testTag("friends_open_blocked_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Block,
                            contentDescription = stringResource(R.string.blocked_users_title),
                            tint = if (blockedUsers.isNotEmpty()) MaterialTheme.colorScheme.error
                            else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.testTag("friends_open_notifications_button")
                    ) {
                        BadgedBox(badge = {
                            if (unreadNotificationsCount > 0) {
                                Badge { Text(unreadNotificationsCount.toString()) }
                            }
                        }) {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = stringResource(R.string.notifications_title),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedTab == FriendsSubTab.FRIENDS,
                        onClick = { onSelectTab(FriendsSubTab.FRIENDS) },
                        label = { Text("${stringResource(R.string.nav_friends)} (${friendsList.size})") },
                        modifier = Modifier.testTag("tab_friends_list")
                    )
                }
                item {
                    FilterChip(
                        selected = selectedTab == FriendsSubTab.SEARCH,
                        onClick = { onSelectTab(FriendsSubTab.SEARCH) },
                        label = { Text(stringResource(R.string.search_button)) },
                        leadingIcon = { Icon(Icons.Rounded.AlternateEmail, null, Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("tab_friends_search")
                    )
                }
                item {
                    FilterChip(
                        selected = selectedTab == FriendsSubTab.INCOMING,
                        onClick = { onSelectTab(FriendsSubTab.INCOMING) },
                        label = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.incoming_requests))
                                if (incomingPending.isNotEmpty()) {
                                    Spacer(modifier = Modifier.width(6.dp))
                                    VyroCountBadge(count = incomingPending.size)
                                }
                            }
                        },
                        modifier = Modifier.testTag("tab_friends_incoming")
                    )
                }
                item {
                    FilterChip(
                        selected = selectedTab == FriendsSubTab.SENT,
                        onClick = { onSelectTab(FriendsSubTab.SENT) },
                        label = {
                            Text(
                                if (outgoingPending.isNotEmpty())
                                    "${stringResource(R.string.outgoing_requests)} (${outgoingPending.size})"
                                else stringResource(R.string.outgoing_requests)
                            )
                        },
                        modifier = Modifier.testTag("tab_friends_sent")
                    )
                }
            }
        }

        when (selectedTab) {
            FriendsSubTab.FRIENDS -> FriendsListSection(
                friendsState = friendsState,
                isArabic = isArabic,
                onFindFriends = { onSelectTab(FriendsSubTab.SEARCH) },
                onOpenProfile = onOpenPublicProfile,
                onOpenChat = onOpenChat,
                onCallFriend = onCallFriend,
                onRequestRemoveFriend = onRequestRemoveFriend,
                onRequestBlockUser = onRequestBlockUser,
                onRequestReport = { uid, username, name -> reportTarget = Triple(uid, username, name) }
            )

            FriendsSubTab.SEARCH -> UsernameSearchSection(
                myUid = myUid,
                isArabic = isArabic,
                friends = friendsList,
                outgoingPending = outgoingPending,
                incomingPending = incomingPending,
                discoverableState = discoverableState,
                searchState = searchState,
                onSearchUsername = onSearchUsername,
                onClearSearch = onClearSearch,
                onOpenProfile = onOpenPublicProfile,
                onSendRequest = onSendRequest,
                onAcceptRequest = onAcceptRequest,
                onOpenChat = { entry ->
                    friendsList.firstOrNull { it.friendUid == entry.uid }?.let(onOpenChat)
                }
            )

            FriendsSubTab.INCOMING -> IncomingRequestsSection(
                requestsState = requestsState,
                incoming = incomingPending,
                onOpenProfile = onOpenPublicProfile,
                onAccept = onAcceptRequest,
                onReject = onRejectRequest
            )

            FriendsSubTab.SENT -> SentRequestsSection(
                requestsState = requestsState,
                outgoing = outgoingPending,
                onOpenProfile = onOpenPublicProfile,
                onCancel = onCancelRequest
            )
        }
    }

    reportTarget?.let { (uid, username, name) ->
        var reason by remember { mutableStateOf(if (isArabic) "إزعاج أو محتوى غير لائق" else "Spam or abusive behavior") }
        AlertDialog(
            onDismissRequest = { reportTarget = null },
            title = { Text("${stringResource(R.string.report_user)} @$username") },
            text = {
                Column {
                    Text(name, style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it.take(80) },
                        label = { Text(if (isArabic) "سبب البلاغ" else "Reason") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onReportUser(uid, username, reason)
                    reportTarget = null
                }) { Text(stringResource(R.string.send_cd)) }
            },
            dismissButton = {
                TextButton(onClick = { reportTarget = null }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}

@Composable
private fun FriendsListSection(
    friendsState: UiState<List<FriendEntry>>,
    isArabic: Boolean,
    onFindFriends: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenChat: (FriendEntry) -> Unit,
    onCallFriend: (FriendEntry, CallType) -> Unit,
    onRequestRemoveFriend: (FriendEntry) -> Unit,
    onRequestBlockUser: (String, String, String, String) -> Unit,
    onRequestReport: (String, String, String) -> Unit
) {
    var filterQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(FriendSortMode.NAME) }

    when (friendsState) {
        is UiState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        is UiState.Error -> VyroEmptyState(
            title = if (isArabic) "خطأ في تحميل الأصدقاء" else "Error loading friends",
            body = friendsState.message
        )
        is UiState.Success -> {
            if (friendsState.data.isEmpty()) {
                VyroEmptyState(
                    title = stringResource(R.string.no_friends_title),
                    body = stringResource(R.string.no_friends_body),
                    actionLabel = stringResource(R.string.find_friends_cta),
                    actionTestTag = "empty_friends_cta",
                    onAction = onFindFriends,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val filtered = remember(friendsState.data, filterQuery, sortMode) {
                    val q = filterQuery.trim().removePrefix("@").lowercase()
                    val base = if (q.isEmpty()) friendsState.data else {
                        friendsState.data.filter {
                            it.displayName.lowercase().contains(q) || it.username.lowercase().contains(q)
                        }
                    }
                    when (sortMode) {
                        FriendSortMode.NAME -> base.sortedBy { it.displayName.lowercase() }
                        FriendSortMode.RECENT -> base.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = filterQuery,
                            onValueChange = { filterQuery = it.take(40) },
                            placeholder = { Text(stringResource(R.string.filter_friends_hint)) },
                            leadingIcon = { Icon(Icons.Rounded.Search, null, modifier = Modifier.size(18.dp)) },
                            trailingIcon = {
                                if (filterQuery.isNotEmpty()) {
                                    IconButton(onClick = { filterQuery = "" }) {
                                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cancel))
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("filter_friends_input")
                        )
                        FilterChip(
                            selected = sortMode == FriendSortMode.RECENT,
                            onClick = {
                                sortMode = if (sortMode == FriendSortMode.NAME) FriendSortMode.RECENT else FriendSortMode.NAME
                            },
                            leadingIcon = { Icon(Icons.Rounded.SortByAlpha, null, modifier = Modifier.size(16.dp)) },
                            label = {
                                Text(
                                    if (sortMode == FriendSortMode.NAME) stringResource(R.string.sort_by_name)
                                    else stringResource(R.string.sort_by_recent)
                                )
                            },
                            modifier = Modifier.testTag("sort_friends_chip")
                        )
                    }

                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.no_matching_friends),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filtered, key = { it.friendUid }) { friend ->
                                var menuOpen by remember { mutableStateOf(false) }
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    tonalElevation = 1.dp,
                                    onClick = { onOpenProfile(friend.friendUid) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("friend_card_${friend.username}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        VyroAvatar(
                                            displayName = friend.displayName,
                                            colorHex = friend.avatarColor,
                                            photoDataUrl = friend.photoDataUrl,
                                            size = 50.dp,
                                            showOnlineDot = true
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = friend.displayName,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = VyroValidation.formatHandle(friend.username),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(
                                            onClick = { onOpenChat(friend) },
                                            modifier = Modifier.testTag("friend_chat_${friend.username}")
                                        ) {
                                            Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = stringResource(R.string.nav_chats), tint = MaterialTheme.colorScheme.primary)
                                        }
                                        IconButton(onClick = { onCallFriend(friend, CallType.VOICE) }) {
                                            Icon(Icons.Rounded.Call, contentDescription = stringResource(R.string.voice_call), tint = MaterialTheme.colorScheme.secondary)
                                        }
                                        Box {
                                            IconButton(onClick = { menuOpen = true }) {
                                                Icon(Icons.Rounded.MoreVert, contentDescription = "More")
                                            }
                                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                                DropdownMenuItem(
                                                    text = { Text(stringResource(R.string.public_profile_title)) },
                                                    leadingIcon = { Icon(Icons.Rounded.AlternateEmail, null) },
                                                    onClick = {
                                                        menuOpen = false
                                                        onOpenProfile(friend.friendUid)
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text(stringResource(R.string.video_call)) },
                                                    leadingIcon = { Icon(Icons.Rounded.Videocam, null) },
                                                    onClick = {
                                                        menuOpen = false
                                                        onCallFriend(friend, CallType.VIDEO)
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text(stringResource(R.string.remove_friend)) },
                                                    leadingIcon = { Icon(Icons.Rounded.PersonRemove, null) },
                                                    onClick = {
                                                        menuOpen = false
                                                        onRequestRemoveFriend(friend)
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text(stringResource(R.string.block_user), color = MaterialTheme.colorScheme.error) },
                                                    leadingIcon = { Icon(Icons.Rounded.Block, null, tint = MaterialTheme.colorScheme.error) },
                                                    onClick = {
                                                        menuOpen = false
                                                        onRequestBlockUser(friend.friendUid, friend.username, friend.displayName, friend.avatarColor)
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text(stringResource(R.string.report_user)) },
                                                    leadingIcon = { Icon(Icons.Rounded.Flag, null) },
                                                    onClick = {
                                                        menuOpen = false
                                                        onRequestReport(friend.friendUid, friend.username, friend.displayName)
                                                    }
                                                )
                                            }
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
}

@Composable
private fun UsernameSearchSection(
    myUid: String,
    isArabic: Boolean,
    friends: List<FriendEntry>,
    outgoingPending: List<FriendRequest>,
    incomingPending: List<FriendRequest>,
    discoverableState: UiState<List<UsernameEntry>>,
    searchState: UsernameSearchState,
    onSearchUsername: (String) -> Unit,
    onClearSearch: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onSendRequest: (UsernameEntry) -> Unit,
    onAcceptRequest: (FriendRequest) -> Unit,
    onOpenChat: (UsernameEntry) -> Unit
) {
    var input by remember { mutableStateOf("") }
    val friendUids = remember(friends) { friends.map { it.friendUid }.toSet() }
    val sentUids = remember(outgoingPending) { outgoingPending.map { it.toUid }.toSet() }
    val incomingByFrom = remember(incomingPending) { incomingPending.associateBy { it.fromUid } }
    val cleanQuery = VyroValidation.normalizeUsername(input)

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = {
                        input = it.filter { ch -> ch.isLetterOrDigit() || ch == '_' || ch == '@' }.take(25)
                        if (input.isEmpty()) onClearSearch()
                    },
                    placeholder = { Text(stringResource(R.string.search_username_hint)) },
                    leadingIcon = { Icon(Icons.Rounded.AlternateEmail, null) },
                    trailingIcon = {
                        if (input.isNotEmpty()) {
                            IconButton(onClick = {
                                input = ""
                                onClearSearch()
                            }) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cancel))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("search_username_input")
                )
                Button(
                    onClick = { onSearchUsername(input) },
                    enabled = VyroValidation.isValidUsername(input),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("search_username_submit")
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.search_button))
                }
            }
        }

        item {
            when (searchState) {
                is UsernameSearchState.Idle -> Unit
                is UsernameSearchState.Searching -> Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator(Modifier.size(28.dp)) }

                is UsernameSearchState.NotFound -> Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = stringResource(R.string.user_not_found),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }

                is UsernameSearchState.Error -> Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = searchState.message,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { onSearchUsername(input) }) {
                            Text(stringResource(R.string.retry_label))
                        }
                    }
                }

                is UsernameSearchState.Found -> {
                    val entry = searchState.entry
                    if (entry.uid != myUid) {
                        UserResultCard(
                            entry = entry,
                            isFriend = entry.uid in friendUids,
                            isSent = entry.uid in sentUids,
                            incomingRequest = incomingByFrom[entry.uid],
                            onOpenProfile = { onOpenProfile(entry.uid) },
                            onSendRequest = { onSendRequest(entry) },
                            onAcceptRequest = { incomingByFrom[entry.uid]?.let(onAcceptRequest) },
                            onOpenChat = { onOpenChat(entry) }
                        )
                    } else {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(R.string.user_not_found),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.discoverable_people),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        when (discoverableState) {
            is UiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(28.dp))
                }
            }
            is UiState.Error -> item {
                Text(discoverableState.message, color = MaterialTheme.colorScheme.error)
            }
            is UiState.Success -> {
                val filteredDiscoverable = discoverableState.data.filter { entry ->
                    entry.uid != myUid && (cleanQuery.isEmpty() ||
                        entry.username.contains(cleanQuery) ||
                        entry.displayName.lowercase().contains(cleanQuery))
                }
                if (filteredDiscoverable.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (cleanQuery.isNotEmpty()) stringResource(R.string.user_not_found)
                                else if (isArabic)
                                    "لا يوجد مستخدمون آخرون قابلون للاكتشاف بعد. سجّل الدخول بحساب آخر لاختبار الإضافة عبر @username!"
                                else
                                    "No other discoverable accounts yet. Sign in with a second account to test @username discovery!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                } else {
                    items(filteredDiscoverable, key = { it.username }) { entry ->
                        UserResultCard(
                            entry = entry,
                            isFriend = entry.uid in friendUids,
                            isSent = entry.uid in sentUids,
                            incomingRequest = incomingByFrom[entry.uid],
                            onOpenProfile = { onOpenProfile(entry.uid) },
                            onSendRequest = { onSendRequest(entry) },
                            onAcceptRequest = { incomingByFrom[entry.uid]?.let(onAcceptRequest) },
                            onOpenChat = { onOpenChat(entry) }
                        )
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(80.dp)) }
    }
}

@Composable
private fun UserResultCard(
    entry: UsernameEntry,
    isFriend: Boolean,
    isSent: Boolean,
    incomingRequest: FriendRequest?,
    onOpenProfile: () -> Unit,
    onSendRequest: () -> Unit,
    onAcceptRequest: () -> Unit,
    onOpenChat: () -> Unit
) {
    val requestsAllowed = entry.privacyEnum() == FriendRequestPrivacy.EVERYONE
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp,
        onClick = onOpenProfile,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("user_result_${entry.username}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VyroAvatar(
                displayName = entry.displayName,
                colorHex = entry.avatarColor,
                photoDataUrl = entry.photoDataUrl,
                verified = entry.verified,
                size = 48.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        entry.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (entry.verified) {
                        Spacer(modifier = Modifier.width(4.dp))
                        VerifiedBadge(size = 16.dp)
                    }
                }
                Text(
                    VyroValidation.formatHandle(entry.username),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            when {
                isFriend -> OutlinedButton(onClick = onOpenChat, shape = RoundedCornerShape(12.dp)) {
                    Text(stringResource(R.string.already_friends))
                }
                incomingRequest != null -> Button(onClick = onAcceptRequest, shape = RoundedCornerShape(12.dp)) {
                    Text(stringResource(R.string.accept))
                }
                isSent -> OutlinedButton(onClick = {}, enabled = false, shape = RoundedCornerShape(12.dp)) {
                    Text(stringResource(R.string.request_sent))
                }
                !requestsAllowed -> Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.Lock, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.privacy_requests_disabled),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                else -> Button(
                    onClick = onSendRequest,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("add_friend_${entry.username}")
                ) {
                    Icon(Icons.Rounded.PersonAdd, null, Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(stringResource(R.string.send_friend_request))
                }
            }
        }
    }
}

@Composable
private fun IncomingRequestsSection(
    requestsState: UiState<List<FriendRequest>>,
    incoming: List<FriendRequest>,
    onOpenProfile: (String) -> Unit,
    onAccept: (FriendRequest) -> Unit,
    onReject: (FriendRequest) -> Unit
) {
    if (requestsState is UiState.Loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    if (incoming.isEmpty()) {
        VyroEmptyState(
            title = stringResource(R.string.no_incoming_title),
            body = stringResource(R.string.no_incoming_body),
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(incoming, key = { "in_${it.id}" }) { req ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                onClick = { onOpenProfile(req.fromUid) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("incoming_request_${req.fromUsername}")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VyroAvatar(displayName = req.fromDisplayName, colorHex = req.fromAvatarColor, size = 48.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(req.fromDisplayName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            VyroValidation.formatHandle(req.fromUsername),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = { onAccept(req) },
                        modifier = Modifier.testTag("accept_request_${req.fromUsername}")
                    ) {
                        Icon(Icons.Rounded.Check, stringResource(R.string.accept), tint = MaterialTheme.colorScheme.primary)
                    }
                    IconButton(
                        onClick = { onReject(req) },
                        modifier = Modifier.testTag("reject_request_${req.fromUsername}")
                    ) {
                        Icon(Icons.Rounded.Close, stringResource(R.string.reject), tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(80.dp)) }
    }
}

@Composable
private fun SentRequestsSection(
    requestsState: UiState<List<FriendRequest>>,
    outgoing: List<FriendRequest>,
    onOpenProfile: (String) -> Unit,
    onCancel: (String) -> Unit
) {
    if (requestsState is UiState.Loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    if (outgoing.isEmpty()) {
        VyroEmptyState(
            title = stringResource(R.string.no_outgoing_title),
            body = stringResource(R.string.no_outgoing_body),
            modifier = Modifier.fillMaxSize()
        )
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(outgoing, key = { "out_${it.id}" }) { req ->
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                onClick = { onOpenProfile(req.toUid) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sent_request_${req.toUsername}")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VyroAvatar(displayName = req.toDisplayName, colorHex = req.toAvatarColor, size = 46.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(req.toDisplayName, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${VyroValidation.formatHandle(req.toUsername)} · ${stringResource(R.string.pending_status_label)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    OutlinedButton(
                        onClick = { onCancel(req.id) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("cancel_request_${req.toUsername}")
                    ) { Text(stringResource(R.string.cancel)) }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(80.dp)) }
    }
}
