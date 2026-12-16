package edu.shoolini.ysaicds.vault.feature.users

import edu.shoolini.ysaicds.vault.core.model.AppRole
import edu.shoolini.ysaicds.vault.core.model.DirectoryPickOption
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
    val createInitialRole: AppRole? = null,
    val viewingUser: UserProfile? = null,
    val editingUser: UserProfile? = null,
    val passwordDialogUser: UserProfile? = null,
    val deletingUser: UserProfile? = null
) {
    val totalCount: Int get() = users.size
    val activeCount: Int get() = users.count { it.status.equals("active", ignoreCase = true) }
    val facultyCount: Int get() = users.count { it.role == AppRole.FACULTY.wireValue }
    val staffCount: Int get() = users.count { it.role == AppRole.STAFF.wireValue }
    val studentCount: Int get() = users.count { it.role == AppRole.STUDENT.wireValue }

    val filteredUsers: List<UserProfile>
        get() {
            val q = searchQuery.trim().lowercase()
            return users.filter { user ->
                val matchesRole = selectedRoleFilter == null || user.role.equals(selectedRoleFilter.wireValue, ignoreCase = true)
                val matchesStatus = selectedStatusFilter == "ALL" || user.status.equals(selectedStatusFilter, ignoreCase = true)
                val matchesQuery = q.isEmpty() || listOf(
                    user.fullName,
                    user.effectiveUsername,
                    user.email,
                    user.employeeId.orEmpty(),
                    user.linkedFacultyId.orEmpty(),
                    user.linkedStaffId.orEmpty(),
                    user.linkedStudentRegNo.orEmpty(),
                    user.department.orEmpty(),
                    user.designation.orEmpty()
                ).any { it.lowercase().contains(q) }
                matchesRole && matchesStatus && matchesQuery
            }
        }
}
