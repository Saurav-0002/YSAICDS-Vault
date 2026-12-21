package edu.shoolini.ysaicds.vault.feature.users

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.MailOutline
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import edu.shoolini.ysaicds.vault.core.model.AccountSetupMode
import edu.shoolini.ysaicds.vault.core.model.AppRole
import edu.shoolini.ysaicds.vault.core.model.CreateUserAccountRequest
import edu.shoolini.ysaicds.vault.core.model.DirectoryPickOption
import edu.shoolini.ysaicds.vault.core.model.PermissionCatalog
import edu.shoolini.ysaicds.vault.core.model.UpdateUserAccountRequest
import edu.shoolini.ysaicds.vault.core.model.UserPermissionFilter
import edu.shoolini.ysaicds.vault.core.model.UserProfile
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.ui.theme.StatusDangerBgLight
import edu.shoolini.ysaicds.vault.ui.theme.StatusDangerLight
import edu.shoolini.ysaicds.vault.ui.theme.StatusSuccessBgLight
import edu.shoolini.ysaicds.vault.ui.theme.StatusSuccessLight
import edu.shoolini.ysaicds.vault.ui.theme.VaultTealDark
import edu.shoolini.ysaicds.vault.ui.theme.VaultTealPrimary

private const val PRIMARY_SUPER_ADMIN_EMAIL = "saurabhsharma7707@gmail.com"

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UserManagementScreen(
    session: UserSession,
    uiState: UserManagementUiState,
    onRefreshClick: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onRoleFilterSelected: (AppRole?) -> Unit,
    onStatusFilterSelected: (String) -> Unit,
    onOpenCreateDialog: (AppRole) -> Unit,
    onCloseCreateDialog: () -> Unit,
    onCreateUser: (CreateUserAccountRequest) -> Unit,
    onOpenViewDialog: (UserProfile) -> Unit,
    onCloseViewDialog: () -> Unit,
    onOpenEditDialog: (UserProfile) -> Unit,
    onCloseEditDialog: () -> Unit,
    onUpdateUser: (UpdateUserAccountRequest) -> Unit,
    onToggleStatus: (UserProfile) -> Unit,
    onSendInvite: (UserProfile) -> Unit,
    onOpenPasswordDialog: (UserProfile) -> Unit,
    onClosePasswordDialog: () -> Unit,
    onSendPasswordReset: (UserProfile) -> Unit,
    onSetUserPassword: (UserProfile, String) -> Unit,
    onRequestDelete: (UserProfile) -> Unit,
    onConfirmDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onTabSelected: (Int) -> Unit = {},
    onPermissionFilterSelected: (UserPermissionFilter) -> Unit = {},
    onOpenConfigurePermissions: (UserProfile) -> Unit = {},
    onCloseConfigurePermissions: () -> Unit = {},
    onSaveUserPermissions: (UserProfile, String, Map<String, Boolean>) -> Unit = { _, _, _ -> },
    onOpenCopyPermissions: (UserProfile) -> Unit = {},
    onCloseCopyPermissions: () -> Unit = {},
    onConfirmCopyPermissions: (UserProfile, String) -> Unit = { _, _ -> },
    onResetUserPermissions: (UserProfile) -> Unit = {},
    onRequestRevokePermissions: (UserProfile) -> Unit = {},
    onCancelRevokePermissions: () -> Unit = {},
    onConfirmRevokePermissions: () -> Unit = {},
    onOpenPermissionHistory: (UserProfile?) -> Unit = {},
    onClosePermissionHistory: () -> Unit = {},
    onClearActionMessage: () -> Unit,
    onClearDialogError: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isSuperAdmin = session.role == AppRole.SUPER_ADMIN
    val canManageUsers = session.canManageUsers
    val canManagePermissions = session.canManagePermissions
    val users = uiState.filteredUsers

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefreshClick,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "User Account Management",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Synchronized accounts across Website & Android. Faculty & Staff log in with Employee ID; Students with Reg No.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = onRefreshClick, enabled = !uiState.isRefreshing) {
                                Icon(Icons.Outlined.Refresh, contentDescription = "Refresh users")
                            }
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SummaryStatChip("Total", uiState.totalCount)
                            SummaryStatChip("Active", uiState.activeCount)
                            SummaryStatChip("Custom Perms", uiState.customPermissionsCount)
                            SummaryStatChip("Faculty", uiState.facultyCount)
                            SummaryStatChip("Staff", uiState.staffCount)
                            SummaryStatChip("Students", uiState.studentCount)
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (canManageUsers) {
                                Button(onClick = { onOpenCreateDialog(AppRole.FACULTY) }) {
                                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Create Faculty")
                                }
                                OutlinedButton(onClick = { onOpenCreateDialog(AppRole.STAFF) }) {
                                    Text("+ Create Staff")
                                }
                                OutlinedButton(onClick = { onOpenCreateDialog(AppRole.STUDENT) }) {
                                    Text("+ Create Student")
                                }
                                if (isSuperAdmin) {
                                    OutlinedButton(onClick = { onOpenCreateDialog(AppRole.DEPT_ADMIN) }) {
                                        Text("+ Admin / Read-Only")
                                    }
                                } else {
                                    OutlinedButton(onClick = { onOpenCreateDialog(AppRole.READ_ONLY) }) {
                                        Text("+ Read-Only")
                                    }
                                }
                            }
                            if (canManagePermissions) {
                                OutlinedButton(onClick = { onOpenPermissionHistory(null) }) {
                                    Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Permission History")
                                }
                            }
                        }

                        if (canManagePermissions && canManageUsers) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = uiState.selectedTab == 0,
                                    onClick = { onTabSelected(0) },
                                    label = { Text("User Accounts") }
                                )
                                FilterChip(
                                    selected = uiState.selectedTab == 1,
                                    onClick = { onTabSelected(1) },
                                    label = { Text("Manage Permissions (${PermissionCatalog.ALL_KEYS.size})") }
                                )
                            }
                        }
                    }
                }
            }

            if (!uiState.actionMessage.isNullOrBlank()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = uiState.actionMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onClearActionMessage) {
                                Text("Dismiss")
                            }
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchQueryChanged,
                    label = { Text("Search users by Name, Username, Emp ID, Reg No, Email") },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = uiState.selectedRoleFilter == null,
                            onClick = { onRoleFilterSelected(null) },
                            label = { Text("All Roles") }
                        )
                        AppRole.entries.forEach { role ->
                            if (isSuperAdmin || role != AppRole.SUPER_ADMIN) {
                                FilterChip(
                                    selected = uiState.selectedRoleFilter == role,
                                    onClick = {
                                        onRoleFilterSelected(if (uiState.selectedRoleFilter == role) null else role)
                                    },
                                    label = { Text(role.displayLabel) }
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("ALL" to "All Status", "active" to "Active", "inactive" to "Inactive").forEach { (key, label) ->
                            FilterChip(
                                selected = uiState.selectedStatusFilter == key,
                                onClick = { onStatusFilterSelected(key) },
                                label = { Text(label) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UserPermissionFilter.entries.forEach { pf ->
                            FilterChip(
                                selected = uiState.selectedPermissionFilter == pf,
                                onClick = { onPermissionFilterSelected(pf) },
                                label = { Text(pf.label) }
                            )
                        }
                    }
                }
            }

            when {
                uiState.isLoading -> {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(10.dp))
                            Text("Loading system user accounts...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                !uiState.errorMessage.isNullOrBlank() -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = uiState.errorMessage,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Button(onClick = onRefreshClick) { Text("Retry") }
                            }
                        }
                    }
                }
                users.isEmpty() -> {
                    item {
                        Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "No matching user accounts found.",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(24.dp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                else -> {
                    items(users, key = { it.id }) { user ->
                        UserAccountCard(
                            user = user,
                            session = session,
                            permissionsFocused = uiState.selectedTab == 1,
                            isSubmitting = uiState.isSubmitting,
                            onView = { onOpenViewDialog(user) },
                            onEdit = { onOpenEditDialog(user) },
                            onToggleStatus = { onToggleStatus(user) },
                            onSendInvite = { onSendInvite(user) },
                            onManagePassword = { onOpenPasswordDialog(user) },
                            onDelete = { onRequestDelete(user) },
                            onConfigurePermissions = { onOpenConfigurePermissions(user) },
                            onCopyPermissions = { onOpenCopyPermissions(user) },
                            onResetPermissions = { onResetUserPermissions(user) },
                            onRevokePermissions = { onRequestRevokePermissions(user) },
                            onViewPermissionHistory = { onOpenPermissionHistory(user) }
                        )
                    }
                }
            }
        }
    }

    val createRole = uiState.createInitialRole
    if (createRole != null) {
        CreateUserAccountDialog(
            initialRole = createRole,
            callerSession = session,
            isSuperAdmin = isSuperAdmin,
            existingUsers = uiState.users,
            facultyOptions = uiState.facultyOptions,
            staffOptions = uiState.staffOptions,
            studentOptions = uiState.studentOptions,
            isSubmitting = uiState.isSubmitting,
            serverError = uiState.dialogErrorMessage,
            onClearServerError = onClearDialogError,
            onDismiss = onCloseCreateDialog,
            onSubmit = onCreateUser
        )
    }

    uiState.viewingUser?.let { user ->
        AlertDialog(
            onDismissRequest = onCloseViewDialog,
            title = { Text(user.effectiveName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Login Username: ${user.effectiveUsername}", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    Text("Official Email: ${user.email}")
                    Text("Role: ${AppRole.fromWire(user.role)?.displayLabel ?: user.role}")
                    Text("Status: ${user.status.uppercase()}")
                    if (!user.employeeId.isNullOrBlank()) Text("Employee ID: ${user.employeeId}")
                    if (!user.linkedFacultyId.isNullOrBlank()) Text("Linked Faculty ID: ${user.linkedFacultyId}")
                    if (!user.linkedStaffId.isNullOrBlank()) Text("Linked Staff ID: ${user.linkedStaffId}")
                    if (!user.linkedStudentRegNo.isNullOrBlank()) Text("Linked Student Reg No: ${user.linkedStudentRegNo}")
                    if (!user.department.isNullOrBlank()) Text("Department: ${user.department}")
                    if (!user.designation.isNullOrBlank()) Text("Designation: ${user.designation}")
                    if (!user.mobile.isNullOrBlank()) Text("Mobile: ${user.mobile}")
                    if (!user.createdAt.isNullOrBlank()) Text("Created: ${user.createdAt.take(10)}")
                }
            },
            confirmButton = {
                TextButton(onClick = onCloseViewDialog) { Text("Close") }
            }
        )
    }

    uiState.editingUser?.let { user ->
        EditUserAccountDialog(
            user = user,
            isSuperAdmin = isSuperAdmin,
            isSubmitting = uiState.isSubmitting,
            serverError = uiState.dialogErrorMessage,
            onDismiss = onCloseEditDialog,
            onSubmit = onUpdateUser
        )
    }

    uiState.passwordDialogUser?.let { user ->
        PasswordManagementDialog(
            user = user,
            isSubmitting = uiState.isSubmitting,
            serverError = uiState.dialogErrorMessage,
            onDismiss = onClosePasswordDialog,
            onSendResetEmail = { onSendPasswordReset(user) },
            onSetPassword = { pwd -> onSetUserPassword(user, pwd) }
        )
    }

    uiState.deletingUser?.let { user ->
        AlertDialog(
            onDismissRequest = onCancelDelete,
            title = { Text("Delete Login Account?") },
            text = {
                Text("Delete login account for ${user.effectiveName} (${user.effectiveUsername})? Linked student, faculty, or staff directory records will be preserved.")
            },
            confirmButton = {
                Button(
                    onClick = onConfirmDelete,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    enabled = !uiState.isSubmitting
                ) { Text("Delete Login") }
            },
            dismissButton = {
                TextButton(onClick = onCancelDelete, enabled = !uiState.isSubmitting) { Text("Cancel") }
            }
        )
    }

    uiState.configuringPermissionsUser?.let { target ->
        ConfigureUserPermissionsDialog(
            targetUser = target,
            callerSession = session,
            isSubmitting = uiState.isSubmitting,
            serverError = uiState.dialogErrorMessage,
            onDismiss = onCloseConfigurePermissions,
            onSavePermissions = { preset, perms -> onSaveUserPermissions(target, preset, perms) },
            onOpenCopyDialog = { onOpenCopyPermissions(target) },
            onResetDefaults = { onResetUserPermissions(target) },
            onRequestRevokeAll = { onRequestRevokePermissions(target) },
            onOpenHistory = { onOpenPermissionHistory(target) }
        )
    }

    uiState.copyingPermissionsToUser?.let { target ->
        CopyUserPermissionsDialog(
            targetUser = target,
            allUsers = uiState.users,
            isSubmitting = uiState.isSubmitting,
            serverError = uiState.dialogErrorMessage,
            onDismiss = onCloseCopyPermissions,
            onConfirmCopy = { sourceUserId -> onConfirmCopyPermissions(target, sourceUserId) }
        )
    }

    uiState.revokingPermissionsUser?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!uiState.isSubmitting) onCancelRevokePermissions() },
            title = { Text("Revoke All Custom Permissions?") },
            text = {
                Text("Revoke all module and action permissions for ${target.effectiveName} (${target.effectiveUsername})? They will not be able to access protected modules until permissions are reassigned.")
            },
            confirmButton = {
                Button(
                    onClick = onConfirmRevokePermissions,
                    enabled = !uiState.isSubmitting,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (uiState.isSubmitting) "Revoking..." else "Confirm Revoke")
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelRevokePermissions, enabled = !uiState.isSubmitting) { Text("Cancel") }
            }
        )
    }

    if (uiState.showPermissionHistory) {
        PermissionHistoryDialog(
            targetUser = uiState.permissionHistoryTargetUser,
            isLoading = uiState.isLoadingHistory,
            errorMessage = uiState.historyErrorMessage,
            history = uiState.permissionHistory,
            onDismiss = onClosePermissionHistory
        )
    }
}

@Composable
private fun SummaryStatChip(label: String, count: Int) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
    ) {
        Text(
            text = "$label: $count",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UserAccountCard(
    user: UserProfile,
    session: UserSession,
    permissionsFocused: Boolean,
    isSubmitting: Boolean,
    onView: () -> Unit,
    onEdit: () -> Unit,
    onToggleStatus: () -> Unit,
    onSendInvite: () -> Unit,
    onManagePassword: () -> Unit,
    onDelete: () -> Unit,
    onConfigurePermissions: () -> Unit,
    onCopyPermissions: () -> Unit,
    onResetPermissions: () -> Unit,
    onRevokePermissions: () -> Unit,
    onViewPermissionHistory: () -> Unit
) {
    val isActive = user.status.equals("active", ignoreCase = true)
    val isProtectedPrimary = user.email.equals(PRIMARY_SUPER_ADMIN_EMAIL, ignoreCase = true)
    val isSelf = user.id == session.userId
    val canDelete = session.role == AppRole.SUPER_ADMIN && !isProtectedPrimary && !isSelf
    val canEditTargetPerms = session.canManagePermissions && (
        session.role == AppRole.SUPER_ADMIN ||
            (user.role !in listOf(AppRole.SUPER_ADMIN.wireValue, AppRole.DEPT_ADMIN.wireValue) && !isSelf)
        )
    val roleEnum = AppRole.fromWire(user.role) ?: AppRole.READ_ONLY
    val roleLabel = roleEnum.displayLabel
    val effPerms = PermissionCatalog.resolveEffectivePermissions(roleEnum, user.permissions)
    val permSummary = PermissionCatalog.summarize(effPerms, roleEnum)
    val presetTag = if (user.hasCustomPermissions) "Custom" else PermissionCatalog.presetLabel(user.permissionPreset ?: user.role).substringBefore("–").trim()

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = user.effectiveUsername,
                        style = MaterialTheme.typography.titleMedium,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = VaultTealDark
                    )
                    Text(
                        text = user.effectiveName,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = user.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isActive) StatusSuccessBgLight else StatusDangerBgLight
                    ) {
                        Text(
                            text = if (isActive) "ACTIVE" else "INACTIVE",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isActive) StatusSuccessLight else StatusDangerLight,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = roleLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            val linkBadge = when {
                !user.linkedFacultyId.isNullOrBlank() -> "Linked Faculty: ${user.linkedFacultyId}"
                !user.linkedStaffId.isNullOrBlank() -> "Linked Staff: ${user.linkedStaffId}"
                !user.linkedStudentRegNo.isNullOrBlank() -> "Linked Student: ${user.linkedStudentRegNo}"
                !user.employeeId.isNullOrBlank() -> "Employee ID: ${user.employeeId}"
                else -> "Directory Unlinked"
            }
            Text(
                text = "$linkBadge • Perms: $presetTag (${permSummary.label}) • Updated: ${(user.permissionsUpdatedAt ?: user.createdAt)?.take(10) ?: "-"}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (canEditTargetPerms) {
                    TextButton(onClick = onConfigurePermissions, enabled = !isSubmitting) {
                        Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Permissions")
                    }
                    if (!isProtectedPrimary && permissionsFocused) {
                        TextButton(onClick = onCopyPermissions, enabled = !isSubmitting) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy")
                        }
                        TextButton(onClick = onResetPermissions, enabled = !isSubmitting) {
                            Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset")
                        }
                        TextButton(onClick = onRevokePermissions, enabled = !isSubmitting) {
                            Icon(Icons.Outlined.Block, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(4.dp))
                            Text("Revoke", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    if (permissionsFocused) {
                        TextButton(onClick = onViewPermissionHistory, enabled = !isSubmitting) {
                            Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("History")
                        }
                    }
                }
                if (!permissionsFocused) {
                    TextButton(onClick = onView) {
                        Icon(Icons.Outlined.PersonOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Profile")
                    }
                    if (session.canManageUsers) {
                        TextButton(onClick = onEdit, enabled = !isSubmitting) {
                            Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Edit")
                        }
                        if (!isProtectedPrimary && !isSelf) {
                            TextButton(onClick = onToggleStatus, enabled = !isSubmitting) {
                                Icon(Icons.Outlined.PersonOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isActive) "Deactivate" else "Activate")
                            }
                        }
                        TextButton(onClick = onSendInvite, enabled = !isSubmitting) {
                            Icon(Icons.Outlined.MailOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Invite")
                        }
                        TextButton(onClick = onManagePassword, enabled = !isSubmitting) {
                            Icon(Icons.Outlined.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Password")
                        }
                    }
                    if (canDelete) {
                        TextButton(onClick = onDelete, enabled = !isSubmitting) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                            Spacer(Modifier.width(4.dp))
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateUserAccountDialog(
    initialRole: AppRole,
    callerSession: UserSession,
    isSuperAdmin: Boolean,
    existingUsers: List<UserProfile>,
    facultyOptions: List<DirectoryPickOption>,
    staffOptions: List<DirectoryPickOption>,
    studentOptions: List<DirectoryPickOption>,
    isSubmitting: Boolean,
    serverError: String?,
    onClearServerError: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: (CreateUserAccountRequest) -> Unit
) {
    val allowedRoles = if (isSuperAdmin) {
        listOf(AppRole.FACULTY, AppRole.STAFF, AppRole.STUDENT, AppRole.DEPT_ADMIN, AppRole.READ_ONLY, AppRole.SUPER_ADMIN)
    } else {
        listOf(AppRole.FACULTY, AppRole.STAFF, AppRole.STUDENT, AppRole.READ_ONLY)
    }

    var selectedRole by remember(initialRole) { mutableStateOf(initialRole) }
    var idValue by remember { mutableStateOf("") }
    var fullName by remember { mutableStateOf("") }
    var officialEmail by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var department by remember { mutableStateOf("YSAICDS") }
    var designation by remember { mutableStateOf("") }
    var qualification by remember { mutableStateOf("") }
    var facultyType by remember { mutableStateOf("") }
    var specialization by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("active") }
    var setupMode by remember { mutableStateOf(AccountSetupMode.PASSWORD) }
    var password by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var sendResetAfterCreate by remember { mutableStateOf(false) }
    var showPickerDropdown by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showPermissionConfigurator by remember { mutableStateOf(false) }
    var permissionPreset by remember(initialRole) { mutableStateOf(initialRole.wireValue) }
    var customPermissions by remember(initialRole) {
        mutableStateOf(PermissionCatalog.presetPermissions(initialRole.wireValue, initialRole))
    }

    val autoUsername = if (selectedRole == AppRole.SUPER_ADMIN) {
        idValue.trim().ifEmpty { officialEmail.trim() }
    } else {
        idValue.trim()
    }

    val linkedIds = remember(existingUsers, selectedRole) {
        when (selectedRole) {
            AppRole.FACULTY -> existingUsers.mapNotNull { it.linkedFacultyId?.lowercase() }.toSet()
            AppRole.STAFF -> existingUsers.mapNotNull { it.linkedStaffId?.lowercase() }.toSet()
            AppRole.STUDENT -> existingUsers.mapNotNull { it.linkedStudentRegNo?.lowercase() }.toSet()
            else -> emptySet()
        }
    }

    val pickOptions = when (selectedRole) {
        AppRole.FACULTY -> facultyOptions
        AppRole.STAFF -> staffOptions
        AppRole.STUDENT -> studentOptions
        else -> emptyList()
    }.filter { !linkedIds.contains(it.id.lowercase()) }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text("Create User Account") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Select Role", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    allowedRoles.forEach { role ->
                        FilterChip(
                            selected = selectedRole == role,
                            onClick = {
                                selectedRole = role
                                idValue = ""
                                fullName = ""
                                officialEmail = ""
                                mobile = ""
                                designation = ""
                                qualification = ""
                                facultyType = ""
                                specialization = ""
                                validationError = null
                                permissionPreset = role.wireValue
                                customPermissions = PermissionCatalog.presetPermissions(role.wireValue, role)
                            },
                            label = { Text(role.displayLabel) }
                        )
                    }
                }

                if (pickOptions.isNotEmpty()) {
                    Box {
                        OutlinedButton(
                            onClick = { showPickerDropdown = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Outlined.Badge, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Link Existing ${selectedRole.displayLabel} Record (${pickOptions.size} unlinked)")
                        }
                        DropdownMenu(
                            expanded = showPickerDropdown,
                            onDismissRequest = { showPickerDropdown = false }
                        ) {
                            pickOptions.take(30).forEach { opt ->
                                DropdownMenuItem(
                                    text = { Text("${opt.id} — ${opt.name}") },
                                    onClick = {
                                        showPickerDropdown = false
                                        idValue = opt.id
                                        fullName = opt.name
                                        if (opt.email.isNotBlank()) officialEmail = opt.email
                                        if (opt.mobile.isNotBlank()) mobile = opt.mobile
                                        if (opt.department.isNotBlank()) department = opt.department
                                        if (opt.designation.isNotBlank()) designation = opt.designation
                                        if (opt.qualification.isNotBlank()) qualification = opt.qualification
                                        if (opt.facultyType.isNotBlank()) facultyType = opt.facultyType
                                        if (opt.specialization.isNotBlank()) specialization = opt.specialization
                                    }
                                )
                            }
                        }
                    }
                }

                val idLabel = when (selectedRole) {
                    AppRole.FACULTY -> "Faculty ID / Employee ID *"
                    AppRole.STAFF -> "Staff ID / Employee ID *"
                    AppRole.DEPT_ADMIN -> "Employee ID *"
                    AppRole.STUDENT -> "Student Registration Number *"
                    AppRole.READ_ONLY -> "Assigned Username *"
                    AppRole.SUPER_ADMIN -> "Username (Optional, defaults to Email)"
                }

                OutlinedTextField(
                    value = idValue,
                    onValueChange = { idValue = it; validationError = null },
                    label = { Text(idLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = autoUsername,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Login Username (Auto-Populated)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it; validationError = null },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = officialEmail,
                    onValueChange = { officialEmail = it; validationError = null },
                    label = { Text("Official Email (For Invite & Recovery) *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    label = { Text("Mobile Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (selectedRole != AppRole.STUDENT) {
                    OutlinedTextField(
                        value = department,
                        onValueChange = { department = it },
                        label = { Text("Department") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (selectedRole == AppRole.FACULTY || selectedRole == AppRole.STAFF) {
                    OutlinedTextField(
                        value = designation,
                        onValueChange = { designation = it },
                        label = { Text("Designation") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (selectedRole == AppRole.FACULTY) {
                    OutlinedTextField(
                        value = qualification,
                        onValueChange = { qualification = it },
                        label = { Text("Qualification") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = facultyType,
                        onValueChange = { facultyType = it },
                        label = { Text("Faculty Type") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = specialization,
                        onValueChange = { specialization = it },
                        label = { Text("Specialization") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text("Credential Setup", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccountSetupMode.entries.forEach { mode ->
                        FilterChip(
                            selected = setupMode == mode,
                            onClick = { setupMode = mode },
                            label = { Text(mode.label) }
                        )
                    }
                }

                if (setupMode == AccountSetupMode.PASSWORD) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = { password = it; validationError = null },
                        label = { Text("Initial Password (Min 6 chars) *") },
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = "Toggle password"
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = sendResetAfterCreate, onCheckedChange = { sendResetAfterCreate = it })
                        Text("Also send password reset/setup email", style = MaterialTheme.typography.bodySmall)
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("active" to "Active", "inactive" to "Inactive").forEach { (st, label) ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(label) })
                    }
                }

                if (callerSession.canManagePermissions) {
                    OutlinedButton(
                        onClick = { showPermissionConfigurator = !showPermissionConfigurator },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        val sum = PermissionCatalog.summarize(customPermissions, selectedRole)
                        Text(
                            if (showPermissionConfigurator) "Hide Configure User Permissions (${sum.enabledCount}/${sum.totalCount})"
                            else "Configure User Permissions (${sum.enabledCount}/${sum.totalCount})"
                        )
                    }

                    if (showPermissionConfigurator) {
                        PermissionConfiguratorSection(
                            targetRole = selectedRole,
                            callerSession = callerSession,
                            preset = permissionPreset,
                            permissions = customPermissions,
                            onPresetChanged = { nextPreset, nextMap ->
                                permissionPreset = nextPreset
                                customPermissions = nextMap
                            },
                            onPermissionsChanged = { nextMap ->
                                permissionPreset = "custom"
                                customPermissions = nextMap
                            }
                        )
                    }
                }

                val activeError = validationError ?: serverError
                if (!activeError.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = activeError,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onClearServerError()
                    val cleanName = fullName.trim()
                    val cleanEmail = officialEmail.trim()
                    val cleanId = idValue.trim()
                    val emailRegex = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")
                    when {
                        selectedRole != AppRole.SUPER_ADMIN && cleanId.isEmpty() ->
                            validationError = "Employee ID / Registration Number / Username is required."
                        cleanName.isEmpty() -> validationError = "Full Name is required."
                        !emailRegex.matches(cleanEmail) -> validationError = "Valid official email is required."
                        setupMode == AccountSetupMode.PASSWORD && password.length < 6 ->
                            validationError = "Password must be at least 6 characters."
                        else -> onSubmit(
                            CreateUserAccountRequest(
                                role = selectedRole,
                                fullName = cleanName,
                                officialEmail = cleanEmail,
                                employeeId = if (selectedRole in listOf(AppRole.FACULTY, AppRole.STAFF, AppRole.DEPT_ADMIN)) cleanId else "",
                                regNo = if (selectedRole == AppRole.STUDENT) cleanId else "",
                                username = autoUsername,
                                mobile = mobile.trim(),
                                department = department.trim(),
                                designation = designation.trim(),
                                qualification = qualification.trim(),
                                facultyType = facultyType.trim(),
                                specialization = specialization.trim(),
                                status = status,
                                setupMode = setupMode,
                                password = password,
                                sendResetEmail = sendResetAfterCreate,
                                permissionPreset = if (callerSession.canManagePermissions) permissionPreset else null,
                                permissions = if (callerSession.canManagePermissions) customPermissions else null
                            )
                        )
                    }
                },
                enabled = !isSubmitting
            ) {
                Text(if (isSubmitting) "Creating..." else "Create Account")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditUserAccountDialog(
    user: UserProfile,
    isSuperAdmin: Boolean,
    isSubmitting: Boolean,
    serverError: String?,
    onDismiss: () -> Unit,
    onSubmit: (UpdateUserAccountRequest) -> Unit
) {
    val isProtectedPrimary = user.email.equals(PRIMARY_SUPER_ADMIN_EMAIL, ignoreCase = true)
    val allowedRoles = if (isSuperAdmin) {
        AppRole.entries
    } else {
        listOf(AppRole.FACULTY, AppRole.STAFF, AppRole.READ_ONLY, AppRole.STUDENT)
    }

    var username by remember(user.id) { mutableStateOf(user.effectiveUsername) }
    var officialEmail by remember(user.id) { mutableStateOf(user.email) }
    var fullName by remember(user.id) { mutableStateOf(user.fullName) }
    var employeeId by remember(user.id) { mutableStateOf(user.employeeId.orEmpty()) }
    var department by remember(user.id) { mutableStateOf(user.department.orEmpty()) }
    var designation by remember(user.id) { mutableStateOf(user.designation.orEmpty()) }
    var mobile by remember(user.id) { mutableStateOf(user.mobile.orEmpty()) }
    var role by remember(user.id) { mutableStateOf(AppRole.fromWire(user.role) ?: AppRole.READ_ONLY) }
    var status by remember(user.id) { mutableStateOf(user.status) }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text("Edit User Account") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    readOnly = !user.linkedStudentRegNo.isNullOrBlank(),
                    label = { Text("Login Username *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = officialEmail,
                    onValueChange = { officialEmail = it },
                    label = { Text("Official Email *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = employeeId,
                    onValueChange = { employeeId = it },
                    label = { Text("Employee ID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = department,
                    onValueChange = { department = it },
                    label = { Text("Department") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = designation,
                    onValueChange = { designation = it },
                    label = { Text("Designation") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    label = { Text("Mobile") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (!isProtectedPrimary) {
                    Text("Role", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        allowedRoles.forEach { r ->
                            FilterChip(selected = role == r, onClick = { role = r }, label = { Text(r.displayLabel) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("active" to "Active", "inactive" to "Inactive").forEach { (st, lbl) ->
                            FilterChip(selected = status == st, onClick = { status = st }, label = { Text(lbl) })
                        }
                    }
                }
                if (!serverError.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = serverError,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(
                        UpdateUserAccountRequest(
                            userId = user.id,
                            username = username.trim(),
                            officialEmail = officialEmail.trim(),
                            fullName = fullName.trim(),
                            role = role,
                            status = status,
                            employeeId = employeeId.trim(),
                            department = department.trim(),
                            designation = designation.trim(),
                            mobile = mobile.trim(),
                            qualification = user.qualification.orEmpty(),
                            facultyType = user.facultyType.orEmpty(),
                            specialization = user.specialization.orEmpty()
                        )
                    )
                },
                enabled = !isSubmitting && fullName.isNotBlank() && officialEmail.contains("@")
            ) { Text(if (isSubmitting) "Saving..." else "Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancel") }
        }
    )
}

@Composable
private fun PasswordManagementDialog(
    user: UserProfile,
    isSubmitting: Boolean,
    serverError: String?,
    onDismiss: () -> Unit,
    onSendResetEmail: () -> Unit,
    onSetPassword: (String) -> Unit
) {
    var newPwd by remember { mutableStateOf("") }
    var showPwd by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text("Password Management") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Account: ${user.effectiveName} (${user.effectiveUsername})", style = MaterialTheme.typography.bodySmall)
                OutlinedButton(
                    onClick = onSendResetEmail,
                    enabled = !isSubmitting,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.MailOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Send Reset Email to ${user.email}")
                }
                HorizontalDivider()
                Text("Or Set New Password Directly:", style = MaterialTheme.typography.labelMedium)
                OutlinedTextField(
                    value = newPwd,
                    onValueChange = { newPwd = it },
                    label = { Text("New Password (Min 6 chars)") },
                    visualTransformation = if (showPwd) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPwd = !showPwd }) {
                            Icon(
                                imageVector = if (showPwd) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = "Toggle password"
                            )
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!serverError.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = serverError,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSetPassword(newPwd) },
                enabled = !isSubmitting && newPwd.length >= 6
            ) { Text("Set Password") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Close") }
        }
    )
}
