package edu.shoolini.ysaicds.vault.core.model

/**
 * Role definitions aligned strictly with PostgreSQL enum `public.app_role`
 * and web RBAC rules in `ysaicds-vault/js/auth.js`.
 */
enum class AppRole(val wireValue: String, val displayLabel: String) {
    SUPER_ADMIN("super_admin", "Super Admin"),
    DEPT_ADMIN("dept_admin", "Department Admin"),
    FACULTY("faculty", "Faculty"),
    STAFF("staff", "Staff"),
    READ_ONLY("read_only", "Read-Only User"),
    STUDENT("student", "Student");

    val canManageSystemUsers: Boolean
        get() = this == SUPER_ADMIN

    val canManageDepartmentUsers: Boolean
        get() = this == SUPER_ADMIN || this == DEPT_ADMIN

    val canViewSystemLogs: Boolean
        get() = this == SUPER_ADMIN

    val canManageBackups: Boolean
        get() = this == SUPER_ADMIN

    val canEditStudents: Boolean
        get() = this == SUPER_ADMIN || this == DEPT_ADMIN

    val canEditFaculty: Boolean
        get() = this == SUPER_ADMIN || this == DEPT_ADMIN

    val canEditStaff: Boolean
        get() = this == SUPER_ADMIN || this == DEPT_ADMIN

    val canIssueNoc: Boolean
        get() = this == SUPER_ADMIN || this == DEPT_ADMIN

    val canUploadDocuments: Boolean
        get() = this == SUPER_ADMIN || this == DEPT_ADMIN || this == FACULTY || this == STAFF

    val canUpdatePersonalProfile: Boolean
        get() = this == SUPER_ADMIN || this == DEPT_ADMIN || this == FACULTY

    val canEditDepartmentSettings: Boolean
        get() = this == SUPER_ADMIN || this == DEPT_ADMIN

    val seesOnlyAssignedStudents: Boolean
        get() = this == FACULTY

    val isReadOnly: Boolean
        get() = this == READ_ONLY

    val isStudentOnly: Boolean
        get() = this == STUDENT

    val canAccessDirectoryModules: Boolean
        get() = this != STUDENT

    companion object {
        fun fromWire(value: String?): AppRole? {
            val normalized = value?.trim()?.lowercase() ?: return null
            return entries.firstOrNull { it.wireValue == normalized }
        }
    }
}
