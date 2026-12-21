package edu.shoolini.ysaicds.vault.feature.users

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import edu.shoolini.ysaicds.vault.core.model.AppRole
import edu.shoolini.ysaicds.vault.core.model.CreateUserAccountRequest
import edu.shoolini.ysaicds.vault.core.model.UpdateUserAccountRequest
import edu.shoolini.ysaicds.vault.core.model.UserPermissionFilter
import edu.shoolini.ysaicds.vault.core.model.UserProfile
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.data.repository.PermissionHistoryResult
import edu.shoolini.ysaicds.vault.data.repository.SupabaseUserManagementRepository
import edu.shoolini.ysaicds.vault.data.repository.UserActionResult
import edu.shoolini.ysaicds.vault.data.repository.UserListResult
import edu.shoolini.ysaicds.vault.data.repository.UserManagementRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class UserManagementViewModel(
    private val repository: UserManagementRepository = SupabaseUserManagementRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(UserManagementUiState())
    val uiState: StateFlow<UserManagementUiState> = _uiState.asStateFlow()

    private var hasLoaded = false

    fun ensureLoaded(session: UserSession) {
        if (!hasLoaded || _uiState.value.users.isEmpty()) {
            load(session, isRefresh = false)
        }
    }

    fun refresh(session: UserSession) {
        load(session, isRefresh = true)
    }

    private fun load(session: UserSession, isRefresh: Boolean) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = !isRefresh && it.users.isEmpty(),
                    isRefreshing = isRefresh,
                    errorMessage = null,
                    isUnauthorized = false,
                    isNetworkError = false
                )
            }
            when (val res = repository.loadUsersAndDirectoryOptions(session)) {
                is UserListResult.Success -> {
                    hasLoaded = true
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            users = res.users,
                            facultyOptions = res.facultyOptions,
                            staffOptions = res.staffOptions,
                            studentOptions = res.studentOptions,
                            errorMessage = null
                        )
                    }
                }
                is UserListResult.Unauthorized -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            isUnauthorized = true,
                            errorMessage = res.message
                        )
                    }
                }
                is UserListResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            isNetworkError = res.isNetwork,
                            errorMessage = res.message
                        )
                    }
                }
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun onRoleFilterSelected(role: AppRole?) {
        _uiState.update { it.copy(selectedRoleFilter = role) }
    }

    fun onStatusFilterSelected(status: String) {
        _uiState.update { it.copy(selectedStatusFilter = status) }
    }

    fun onPermissionFilterSelected(filter: UserPermissionFilter) {
        _uiState.update { it.copy(selectedPermissionFilter = filter) }
    }

    fun onTabSelected(tabIndex: Int) {
        _uiState.update { it.copy(selectedTab = tabIndex) }
    }

    fun openConfigurePermissions(user: UserProfile) {
        _uiState.update { it.copy(configuringPermissionsUser = user, dialogErrorMessage = null, actionMessage = null) }
    }

    fun closeConfigurePermissions() {
        _uiState.update { it.copy(configuringPermissionsUser = null, dialogErrorMessage = null) }
    }

    fun openCopyPermissions(user: UserProfile) {
        _uiState.update { it.copy(copyingPermissionsToUser = user, dialogErrorMessage = null) }
    }

    fun closeCopyPermissions() {
        _uiState.update { it.copy(copyingPermissionsToUser = null, dialogErrorMessage = null) }
    }

    fun requestRevokePermissions(user: UserProfile) {
        _uiState.update { it.copy(revokingPermissionsUser = user, dialogErrorMessage = null) }
    }

    fun cancelRevokePermissions() {
        _uiState.update { it.copy(revokingPermissionsUser = null) }
    }

    fun openPermissionHistory(user: UserProfile? = null) {
        _uiState.update {
            it.copy(
                showPermissionHistory = true,
                permissionHistoryTargetUser = user,
                isLoadingHistory = true,
                historyErrorMessage = null,
                permissionHistory = emptyList()
            )
        }
        viewModelScope.launch {
            when (val res = repository.listPermissionHistory(user?.id, 100)) {
                is PermissionHistoryResult.Success -> {
                    _uiState.update { it.copy(isLoadingHistory = false, permissionHistory = res.items) }
                }
                is PermissionHistoryResult.Error -> {
                    _uiState.update { it.copy(isLoadingHistory = false, historyErrorMessage = res.message) }
                }
            }
        }
    }

    fun closePermissionHistory() {
        _uiState.update { it.copy(showPermissionHistory = false, permissionHistoryTargetUser = null, historyErrorMessage = null) }
    }

    fun saveUserPermissions(
        user: UserProfile,
        preset: String,
        permissions: Map<String, Boolean>,
        session: UserSession
    ) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, dialogErrorMessage = null, actionMessage = null) }
            when (val res = repository.updateUserPermissions(user.id, preset, permissions)) {
                is UserActionResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            configuringPermissionsUser = null,
                            actionMessage = res.message
                        )
                    }
                    load(session, isRefresh = true)
                }
                is UserActionResult.Error -> {
                    _uiState.update { it.copy(isSubmitting = false, dialogErrorMessage = res.message) }
                }
            }
        }
    }

    fun copyUserPermissions(targetUser: UserProfile, sourceUserId: String, session: UserSession) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, dialogErrorMessage = null, actionMessage = null) }
            when (val res = repository.copyUserPermissions(targetUser.id, sourceUserId)) {
                is UserActionResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            copyingPermissionsToUser = null,
                            configuringPermissionsUser = null,
                            actionMessage = res.message
                        )
                    }
                    load(session, isRefresh = true)
                }
                is UserActionResult.Error -> {
                    _uiState.update { it.copy(isSubmitting = false, dialogErrorMessage = res.message) }
                }
            }
        }
    }

    fun resetUserPermissions(user: UserProfile, session: UserSession) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, dialogErrorMessage = null, actionMessage = null) }
            when (val res = repository.resetUserPermissions(user.id)) {
                is UserActionResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            configuringPermissionsUser = null,
                            actionMessage = res.message
                        )
                    }
                    load(session, isRefresh = true)
                }
                is UserActionResult.Error -> {
                    _uiState.update { it.copy(isSubmitting = false, actionMessage = res.message, dialogErrorMessage = res.message) }
                }
            }
        }
    }

    fun confirmRevokeUserPermissions(session: UserSession) {
        val target = _uiState.value.revokingPermissionsUser ?: return
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, actionMessage = null) }
            when (val res = repository.revokeUserPermissions(target.id)) {
                is UserActionResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            revokingPermissionsUser = null,
                            configuringPermissionsUser = null,
                            actionMessage = res.message
                        )
                    }
                    load(session, isRefresh = true)
                }
                is UserActionResult.Error -> {
                    _uiState.update { it.copy(isSubmitting = false, revokingPermissionsUser = null, actionMessage = res.message) }
                }
            }
        }
    }

    fun openCreateDialog(initialRole: AppRole = AppRole.FACULTY) {
        _uiState.update { it.copy(createInitialRole = initialRole, actionMessage = null, dialogErrorMessage = null) }
    }

    fun closeCreateDialog() {
        _uiState.update { it.copy(createInitialRole = null, dialogErrorMessage = null) }
    }

    fun openViewDialog(user: UserProfile) {
        _uiState.update { it.copy(viewingUser = user, dialogErrorMessage = null) }
    }

    fun closeViewDialog() {
        _uiState.update { it.copy(viewingUser = null) }
    }

    fun openEditDialog(user: UserProfile) {
        _uiState.update { it.copy(editingUser = user, dialogErrorMessage = null) }
    }

    fun closeEditDialog() {
        _uiState.update { it.copy(editingUser = null, dialogErrorMessage = null) }
    }

    fun openPasswordDialog(user: UserProfile) {
        _uiState.update { it.copy(passwordDialogUser = user, dialogErrorMessage = null) }
    }

    fun closePasswordDialog() {
        _uiState.update { it.copy(passwordDialogUser = null, dialogErrorMessage = null) }
    }

    fun clearDialogError() {
        _uiState.update { it.copy(dialogErrorMessage = null) }
    }

    fun requestDeleteUser(user: UserProfile) {
        _uiState.update { it.copy(deletingUser = user) }
    }

    fun cancelDeleteUser() {
        _uiState.update { it.copy(deletingUser = null) }
    }

    fun createUser(request: CreateUserAccountRequest, session: UserSession) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, actionMessage = null, dialogErrorMessage = null) }
            when (val res = repository.createUser(request)) {
                is UserActionResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            createInitialRole = null,
                            dialogErrorMessage = null,
                            actionMessage = res.message
                        )
                    }
                    load(session, isRefresh = true)
                }
                is UserActionResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            dialogErrorMessage = res.message,
                            actionMessage = res.message
                        )
                    }
                }
            }
        }
    }

    fun updateUser(request: UpdateUserAccountRequest, session: UserSession) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, actionMessage = null, dialogErrorMessage = null) }
            when (val res = repository.updateUser(request)) {
                is UserActionResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            editingUser = null,
                            dialogErrorMessage = null,
                            actionMessage = res.message
                        )
                    }
                    load(session, isRefresh = true)
                }
                is UserActionResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            dialogErrorMessage = res.message,
                            actionMessage = res.message
                        )
                    }
                }
            }
        }
    }

    fun toggleUserStatus(user: UserProfile, session: UserSession) {
        val nextStatus = if (user.status.equals("active", ignoreCase = true)) "inactive" else "active"
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, actionMessage = null) }
            when (val res = repository.toggleUserStatus(user.id, nextStatus)) {
                is UserActionResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false, actionMessage = res.message) }
                    load(session, isRefresh = true)
                }
                is UserActionResult.Error -> {
                    _uiState.update { it.copy(isSubmitting = false, actionMessage = res.message) }
                }
            }
        }
    }

    fun sendInvite(user: UserProfile, session: UserSession) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, actionMessage = null) }
            when (val res = repository.sendInvite(user.id)) {
                is UserActionResult.Success -> {
                    _uiState.update { it.copy(isSubmitting = false, actionMessage = res.message) }
                    load(session, isRefresh = true)
                }
                is UserActionResult.Error -> {
                    _uiState.update { it.copy(isSubmitting = false, actionMessage = res.message) }
                }
            }
        }
    }

    fun sendPasswordReset(user: UserProfile, session: UserSession) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, actionMessage = null, dialogErrorMessage = null) }
            when (val res = repository.sendPasswordReset(user.id)) {
                is UserActionResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            passwordDialogUser = null,
                            dialogErrorMessage = null,
                            actionMessage = res.message
                        )
                    }
                    load(session, isRefresh = true)
                }
                is UserActionResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            dialogErrorMessage = res.message,
                            actionMessage = res.message
                        )
                    }
                }
            }
        }
    }

    fun setUserPassword(user: UserProfile, newPassword: String, session: UserSession) {
        if (_uiState.value.isSubmitting) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, actionMessage = null, dialogErrorMessage = null) }
            when (val res = repository.setUserPassword(user.id, newPassword)) {
                is UserActionResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            passwordDialogUser = null,
                            dialogErrorMessage = null,
                            actionMessage = res.message
                        )
                    }
                    load(session, isRefresh = true)
                }
                is UserActionResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            dialogErrorMessage = res.message,
                            actionMessage = res.message
                        )
                    }
                }
            }
        }
    }

    fun confirmDeleteUser(session: UserSession) {
        val target = _uiState.value.deletingUser ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, actionMessage = null) }
            when (val res = repository.deleteUser(target.id)) {
                is UserActionResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            deletingUser = null,
                            actionMessage = res.message
                        )
                    }
                    load(session, isRefresh = true)
                }
                is UserActionResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isSubmitting = false,
                            deletingUser = null,
                            actionMessage = res.message
                        )
                    }
                }
            }
        }
    }

    fun clearActionMessage() {
        _uiState.update { it.copy(actionMessage = null) }
    }

    fun clear() {
        hasLoaded = false
        _uiState.value = UserManagementUiState()
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return UserManagementViewModel(SupabaseUserManagementRepository()) as T
            }
        }
    }
}
