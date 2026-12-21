package edu.shoolini.ysaicds.vault.feature.users

import edu.shoolini.ysaicds.vault.core.model.AppRole
import edu.shoolini.ysaicds.vault.core.model.DirectoryPickOption
import edu.shoolini.ysaicds.vault.core.model.PermissionAuditLogRecord
import edu.shoolini.ysaicds.vault.core.model.PermissionCatalog
import edu.shoolini.ysaicds.vault.core.model.UserPermissionFilter
import edu.shoolini.ysaicds.vault.core.model.UserProfile

data class UserManagementUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isSubmitting: Boolean = false,
    val isUnauthorized: Boolean = false,
    val isNetworkError: Boolean = false,
    val errorMessage: String? = null,
    val actionMessage: String? = null,
    val dialogErrorMessage: String? = null,
    val users: List<UserProfile> = emptyList(),
    val facultyOptions: List<DirectoryPickOption> = emptyList(),
    val staffOptions: List<DirectoryPickOption> = emptyList(),
    val studentOptions: List<DirectoryPickOption> = emptyList(),
    val searchQuery: String = "",
    val selectedRoleFilter: AppRole? = null,
    val selectedStatusFilter: String = "ALL",
    val selectedPermissionFilter: UserPermissionFilter = UserPermissionFilter.ALL,
    val selectedTab: Int = 0,
    val createInitialRole: AppRole? = null,
    val viewingUser: UserProfile? = null,
    val editingUser: UserProfile? = null,
    val passwordDialogUser: UserProfile? = null,
    val deletingUser: UserProfile? = null,
    val configuringPermissionsUser: UserProfile? = null,
    val copyingPermissionsToUser: UserProfile? = null,
    val revokingPermissionsUser: UserProfile? = null,
    val showPermissionHistory: Boolean = false,
    val permissionHistoryTargetUser: UserProfile? = null,
    val isLoadingHistory: Boolean = false,
    val permissionHistory: List<PermissionAuditLogRecord> = emptyList(),
    val historyErrorMessage: String? = null
) {
    val totalCount: Int get() = users.size
    val activeCount: Int get() = users.count { it.status.equals("active", ignoreCase = true) }
    val customPermissionsCount: Int get() = users.count { it.hasCustomPermissions }
    val facultyCount: Int get() = users.count { it.role == AppRole.FACULTY.wireValue }
    val staffCount: Int get() = users.count { it.role == AppRole.STAFF.wireValue }
    val studentCount: Int get() = users.count { it.role == AppRole.STUDENT.wireValue }

    val filteredUsers: List<UserProfile>
        get() {
            val q = searchQuery.trim().lowercase()
            return users.filter { user ->
                val matchesRole = selectedRoleFilter == null || user.role.equals(selectedRoleFilter.wireValue, ignoreCase = true)
                val matchesStatus = selectedStatusFilter == "ALL" || user.status.equals(selectedStatusFilter, ignoreCase = true)
                val matchesPerm = when (selectedPermissionFilter) {
                    UserPermissionFilter.ALL -> true
                    UserPermissionFilter.CUSTOM_ONLY -> user.hasCustomPermissions
                    else -> {
                        val roleEnum = AppRole.fromWire(user.role) ?: AppRole.READ_ONLY
                        val eff = PermissionCatalog.resolveEffectivePermissions(roleEnum, user.permissions)
                        when (selectedPermissionFilter) {
                            UserPermissionFilter.HAS_WRITE -> eff["students.edit"] == true || eff["phd.edit"] == true || eff["faculty.edit"] == true || eff["staff.edit"] == true || eff["vault.upload"] == true || eff["vault.delete"] == true
                            UserPermissionFilter.PHD_ACCESS -> eff["phd.view"] == true
                            UserPermissionFilter.PHD_EDIT -> eff["phd.add"] == true || eff["phd.edit"] == true || eff["phd.delete"] == true
                            UserPermissionFilter.STUDENT_EDIT -> eff["students.add"] == true || eff["students.edit"] == true || eff["students.delete"] == true
                            UserPermissionFilter.VAULT_DELETE -> eff["vault.delete"] == true || eff["phd.docs.delete"] == true || eff["students.docs.delete"] == true
                            UserPermissionFilter.ADMIN_MANAGE -> eff["admin.users.manage"] == true || eff["admin.permissions.manage"] == true
                            else -> true
                        }
                    }
                }
                val matchesQuery = q.isEmpty() || listOf(
                    user.fullName,
                    user.effectiveUsername,
                    user.email,
                    user.employeeId.orEmpty(),
                    user.linkedFacultyId.orEmpty(),
                    user.linkedStaffId.orEmpty(),
                    user.linkedStudentRegNo.orEmpty(),
                    user.department.orEmpty(),
                    user.designation.orEmpty(),
                    user.permissionPreset.orEmpty()
                ).any { it.lowercase().contains(q) }
                matchesRole && matchesStatus && matchesPerm && matchesQuery
            }
        }
}
