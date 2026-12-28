package com.example.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.UiState
import com.example.core.unwrapFirestoreError
import com.example.data.repository.OwnerAdminRepository
import com.example.domain.model.AbuseReport
import com.example.domain.model.AccountStatus
import com.example.domain.model.AdminAuditLog
import com.example.domain.model.AdminErrorLog
import com.example.domain.model.OwnerDashboardStats
import com.example.domain.model.UserAccount
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class OwnerUserFilter { ALL, ACTIVE, VERIFIED, DISABLED, BANNED }

class OwnerDashboardViewModel(
    private val repository: OwnerAdminRepository
) : ViewModel() {

    val usersState: StateFlow<UiState<List<UserAccount>>> = repository.observeAllUsers()
        .map<List<UserAccount>, UiState<List<UserAccount>>> { UiState.Success(it) }
        .catch { e -> handleFlowError(e, "Failed to load users") { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val auditLogsState: StateFlow<UiState<List<AdminAuditLog>>> = repository.observeAuditLogs()
        .map<List<AdminAuditLog>, UiState<List<AdminAuditLog>>> { UiState.Success(it) }
        .catch { e -> handleFlowError(e, "Failed to load audit logs") { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val reportsState: StateFlow<UiState<List<AbuseReport>>> = repository.observeReports()
        .map<List<AbuseReport>, UiState<List<AbuseReport>>> { UiState.Success(it) }
        .catch { e -> handleFlowError(e, "Failed to load reports") { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val errorLogsState: StateFlow<UiState<List<AdminErrorLog>>> = repository.observeErrorLogs()
        .map<List<AdminErrorLog>, UiState<List<AdminErrorLog>>> { UiState.Success(it) }
        .catch { e -> handleFlowError(e, "Failed to load error logs") { emit(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _countsState = MutableStateFlow(0 to 0) // groupsCount to conversationsCount

    val statsState: StateFlow<OwnerDashboardStats> = combine(
        usersState,
        reportsState,
        _countsState
    ) { usersUi, reportsUi, (groupsCount, convsCount) ->
        val users = (usersUi as? UiState.Success)?.data.orEmpty()
        val reportsCount = (reportsUi as? UiState.Success)?.data?.size ?: 0
        OwnerAdminRepository.computeStats(
            users = users,
            reportsCount = reportsCount,
            groupsCount = groupsCount,
            conversationsCount = convsCount
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), OwnerDashboardStats())

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _statusFilter = MutableStateFlow(OwnerUserFilter.ALL)
    val statusFilter: StateFlow<OwnerUserFilter> = _statusFilter.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    init {
        refreshCounts()
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query.take(40)
    }

    fun setStatusFilter(filter: OwnerUserFilter) {
        _statusFilter.value = filter
    }

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun refreshCounts() {
        viewModelScope.launch {
            repository.fetchPrivacySafeCounts()
                .onSuccess { _countsState.value = it }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to load counts" }
        }
    }

    fun toggleVerified(target: UserAccount, verified: Boolean, reason: String, isArabic: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.setUserVerified(target, verified, reason)
                .onSuccess {
                    _actionMessage.value = when {
                        verified && isArabic -> "تم منح علامة التوثيق لـ @${target.username}"
                        verified -> "Verified @${target.username}"
                        isArabic -> "تمت إزالة علامة التوثيق من @${target.username}"
                        else -> "Removed verification from @${target.username}"
                    }
                }
                .onFailure {
                    _actionMessage.value = it.localizedMessage ?: "Verification update failed"
                }
            _isBusy.value = false
        }
    }

    fun changeAccountStatus(
        target: UserAccount,
        newStatus: AccountStatus,
        reason: String,
        isArabic: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.setAccountStatus(target, newStatus, reason)
                .onSuccess {
                    _actionMessage.value = if (isArabic) {
                        "تم تحديث حالة @${target.username} إلى ${newStatus.name}"
                    } else {
                        "Updated @${target.username} to ${newStatus.name}"
                    }
                }
                .onFailure {
                    _actionMessage.value = it.localizedMessage ?: "Status update failed"
                }
            _isBusy.value = false
        }
    }

    fun sendAdminNotice(
        target: UserAccount,
        adminAccount: UserAccount,
        text: String,
        isArabic: Boolean
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.sendAdminNotice(target, adminAccount, text)
                .onSuccess {
                    _actionMessage.value = if (isArabic) {
                        "تم إرسال إشعار إداري إلى @${target.username}"
                    } else {
                        "Admin notice sent to @${target.username}"
                    }
                }
                .onFailure {
                    _actionMessage.value = it.localizedMessage ?: "Failed to send notice"
                }
            _isBusy.value = false
        }
    }

    private suspend fun handleFlowError(
        error: Throwable,
        fallback: String,
        emitError: suspend (UiState.Error) -> Unit
    ) {
        val root = unwrapFirestoreError(error)
        if (root == error && error is CancellationException) throw error
        emitError(UiState.Error(root.message ?: fallback))
    }
}
