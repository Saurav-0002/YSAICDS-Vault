package edu.shoolini.ysaicds.vault.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Mirrors row schema of `public.profiles` in Supabase PostgreSQL.
 */
@Serializable
data class UserProfile(
    val id: String,
    val email: String = "",
    @SerialName("full_name")
    val fullName: String = "",
    val role: String = "read_only",
    val status: String = "active",
    val username: String? = null,
    @SerialName("employee_id")
    val employeeId: String? = null,
    @SerialName("linked_faculty_id")
    val linkedFacultyId: String? = null,
    @SerialName("linked_staff_id")
    val linkedStaffId: String? = null,
    @SerialName("linked_student_reg_no")
    val linkedStudentRegNo: String? = null,
    val department: String? = null,
    val designation: String? = null,
    val mobile: String? = null,
    val qualification: String? = null,
    @SerialName("faculty_type")
    val facultyType: String? = null,
    val specialization: String? = null,
    @SerialName("permission_preset")
    val permissionPreset: String? = null,
    val permissions: Map<String, Boolean> = emptyMap(),
    @SerialName("has_custom_permissions")
    val hasCustomPermissions: Boolean = false,
    @SerialName("permissions_updated_at")
    val permissionsUpdatedAt: String? = null,
    @SerialName("permissions_updated_by")
    val permissionsUpdatedBy: String? = null,
    @SerialName("permissions_updated_by_name")
    val permissionsUpdatedByName: String? = null,
    @SerialName("invited_at")
    val invitedAt: String? = null,
    @SerialName("last_password_reset_at")
    val lastPasswordResetAt: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null
) {
    val effectiveUsername: String
        get() = username?.trim()?.takeIf { it.isNotEmpty() } ?: email

    val effectiveName: String
        get() = fullName.trim().takeIf { it.isNotEmpty() } ?: effectiveUsername
}

/**
 * Verified authenticated session after confirming both Supabase Auth and `public.profiles`.
 */
data class UserSession(
    val userId: String,
    val email: String,
    val fullName: String,
    val role: AppRole,
    val status: String,
    val username: String = email,
    val employeeId: String = "",
    val linkedFacultyId: String = "",
    val linkedStaffId: String = "",
    val linkedStudentRegNo: String = "",
    val department: String = "",
    val designation: String = "",
    val mobile: String = "",
    val permissionPreset: String = role.wireValue,
    val permissions: Map<String, Boolean> = PermissionCatalog.resolveEffectivePermissions(role, null),
    val hasCustomPermissions: Boolean = false,
    val permissionsUpdatedAt: String? = null,
    val permissionsUpdatedByName: String = ""
) {
    val effectivePermissions: Map<String, Boolean>
        get() = PermissionCatalog.resolveEffectivePermissions(role, permissions)

    val permissionSummary: PermissionSummary
        get() = PermissionCatalog.summarize(effectivePermissions, role)

    fun hasPermission(key: String): Boolean {
        if (!status.trim().equals("active", ignoreCase = true)) return false
        if (role == AppRole.SUPER_ADMIN) return true
        if (role == AppRole.READ_ONLY && key in PermissionCatalog.WRITE_KEYS) return false
        return effectivePermissions[key] == true
    }

    val canViewDashboard: Boolean get() = hasPermission("dashboard.view")
    val canViewDashboardStats: Boolean get() = hasPermission("dashboard.stats")
    val canViewDashboardReports: Boolean get() = hasPermission("dashboard.reports")
    val canUseQuickNav: Boolean get() = hasPermission("dashboard.quick_nav")

    val canViewStudents: Boolean get() = hasPermission("students.view")
    val canViewStudentProfile: Boolean get() = hasPermission("students.profile")
    val canAddStudents: Boolean get() = hasPermission("students.add")
    val canEditStudents: Boolean get() = hasPermission("students.edit")
    val canDeleteStudents: Boolean get() = hasPermission("students.delete")
    val canImportStudents: Boolean get() = hasPermission("students.import")
    val canExportStudents: Boolean get() = hasPermission("students.export")
    val canViewStudentDocs: Boolean get() = hasPermission("students.docs.view")
    val canUploadStudentDocs: Boolean get() = hasPermission("students.docs.upload")
    val canDownloadStudentDocs: Boolean get() = hasPermission("students.docs.download")
    val canDeleteStudentDocs: Boolean get() = hasPermission("students.docs.delete")

    val canViewPhd: Boolean get() = hasPermission("phd.view")
    val canViewPhdProfile: Boolean get() = hasPermission("phd.profile")
    val canAddPhd: Boolean get() = hasPermission("phd.add")
    val canEditPhd: Boolean get() = hasPermission("phd.edit")
    val canDeletePhd: Boolean get() = hasPermission("phd.delete")
    val canViewPhdSupervisors: Boolean get() = hasPermission("phd.supervisor.view")
    val canViewPhdVault: Boolean get() = hasPermission("phd.vault.view")
    val canUploadPhdDocs: Boolean get() = hasPermission("phd.docs.upload")
    val canDownloadPhdDocs: Boolean get() = hasPermission("phd.docs.download")
    val canDeletePhdDocs: Boolean get() = hasPermission("phd.docs.delete")
    val canViewPhdMarks: Boolean get() = hasPermission("phd.marks.view")
    val canViewPhdProgress: Boolean get() = hasPermission("phd.progress.view")
    val canExportPhd: Boolean get() = hasPermission("phd.export")

    val canViewFaculty: Boolean get() = hasPermission("faculty.view")
    val canViewFacultyProfile: Boolean get() = hasPermission("faculty.profile")
    val canViewFacultyAssignedStudents: Boolean get() = hasPermission("faculty.assigned_students.view")
    val canAddFaculty: Boolean get() = hasPermission("faculty.add")
    val canEditFaculty: Boolean get() = hasPermission("faculty.edit")
    val canDeleteFaculty: Boolean get() = hasPermission("faculty.delete")
    val canImportFaculty: Boolean get() = hasPermission("faculty.import")
    val canExportFaculty: Boolean get() = hasPermission("faculty.export")
    val canUploadFacultyDocs: Boolean get() = hasPermission("faculty.docs.upload")
    val canDownloadFacultyDocs: Boolean get() = hasPermission("faculty.docs.download")

    val canViewStaff: Boolean get() = hasPermission("staff.view")
    val canViewStaffProfile: Boolean get() = hasPermission("staff.profile")
    val canAddStaff: Boolean get() = hasPermission("staff.add")
    val canEditStaff: Boolean get() = hasPermission("staff.edit")
    val canDeleteStaff: Boolean get() = hasPermission("staff.delete")
    val canImportStaff: Boolean get() = hasPermission("staff.import")
    val canExportStaff: Boolean get() = hasPermission("staff.export")

    val canViewVault: Boolean get() = hasPermission("vault.view")
    val canUploadVaultDocs: Boolean get() = hasPermission("vault.upload")
    val canDownloadVaultDocs: Boolean get() = hasPermission("vault.download")
    val canPrintVaultDocs: Boolean get() = hasPermission("vault.print")
    val canDeleteVaultDocs: Boolean get() = hasPermission("vault.delete")
    val canManageVaultCategories: Boolean get() = hasPermission("vault.categories.manage")
    val canAccessRestrictedDocs: Boolean get() = hasPermission("vault.restricted.access")

    val canViewTemplates: Boolean get() = hasPermission("templates.view")
    val canDownloadTemplates: Boolean get() = hasPermission("templates.download")
    val canUploadTemplates: Boolean get() = hasPermission("templates.upload")
    val canEditTemplates: Boolean get() = hasPermission("templates.edit")
    val canDeleteTemplates: Boolean get() = hasPermission("templates.delete")

    val canViewAdminReports: Boolean get() = hasPermission("admin.reports.view")
    val canExportAdminPdf: Boolean get() = hasPermission("admin.export.pdf")
    val canExportAdminExcel: Boolean get() = hasPermission("admin.export.excel")
    val canViewLogs: Boolean get() = hasPermission("admin.logs.view")
    val canViewSettings: Boolean get() = hasPermission("admin.settings.view")
    val canModifySettings: Boolean get() = hasPermission("admin.settings.modify")
    val canManageUsers: Boolean get() = role == AppRole.SUPER_ADMIN || hasPermission("admin.users.manage")
    val canManagePermissions: Boolean get() = role == AppRole.SUPER_ADMIN || hasPermission("admin.permissions.manage")

    val seesOnlyAssignedStudents: Boolean get() = role == AppRole.FACULTY
    val isReadOnly: Boolean get() = role == AppRole.READ_ONLY
    val isStudentOnly: Boolean get() = role == AppRole.STUDENT
    val canAccessDirectoryModules: Boolean
        get() = !isStudentOnly && (canViewDashboard || canViewStudents || canViewPhd || canViewFaculty || canViewStaff || canViewVault || canViewTemplates)

    val displayName: String
        get() = fullName.ifBlank { username.ifBlank { email } }

    val loginIdentifier: String
        get() = username.ifBlank { email }

    val initials: String
        get() = displayName
            .split(" ")
            .filter { it.isNotBlank() }
            .take(2)
            .joinToString("") { it.first().uppercase() }
            .ifBlank { "U" }
}
