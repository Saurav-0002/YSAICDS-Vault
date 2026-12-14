package edu.shoolini.ysaicds.vault.ui.navigation

import edu.shoolini.ysaicds.vault.core.model.AppRole

enum class NavSection(val label: String) {
    CORE("Core"),
    ACADEMICS("Students & Research"),
    DIRECTORY("Department Directory"),
    DOCUMENTS("Documents"),
    SYSTEM("System")
}

/**
 * Top-level Android destinations aligned with YSAICDS Vault modules.
 */
enum class VaultDestination(
    val route: String,
    val title: String,
    val shortLabel: String,
    val section: NavSection,
    val showInBottomBar: Boolean
) {
    DASHBOARD(
        route = "dashboard",
        title = "Dashboard",
        shortLabel = "Home",
        section = NavSection.CORE,
        showInBottomBar = true
    ),
    UG_STUDENTS(
        route = "ug_students",
        title = "UG Students",
        shortLabel = "UG",
        section = NavSection.ACADEMICS,
        showInBottomBar = false
    ),
    PG_STUDENTS(
        route = "pg_students",
        title = "PG Students",
        shortLabel = "PG",
        section = NavSection.ACADEMICS,
        showInBottomBar = false
    ),
    PHD_SCHOLARS(
        route = "phd_scholars",
        title = "PhD Scholars",
        shortLabel = "PhD",
        section = NavSection.ACADEMICS,
        showInBottomBar = true
    ),
    FACULTY_MEMBERS(
        route = "faculty_members",
        title = "Faculty Members",
        shortLabel = "Faculty",
        section = NavSection.DIRECTORY,
        showInBottomBar = true
    ),
    STAFF_DIRECTORY(
        route = "staff_directory",
        title = "Staff Directory",
        shortLabel = "Staff",
        section = NavSection.DIRECTORY,
        showInBottomBar = false
    ),
    DOCUMENT_REPOSITORY(
        route = "document_repository",
        title = "Document Repository",
        shortLabel = "Docs",
        section = NavSection.DOCUMENTS,
        showInBottomBar = true
    ),
    SETTINGS(
        route = "settings",
        title = "Settings",
        shortLabel = "Settings",
        section = NavSection.SYSTEM,
        showInBottomBar = true
    ),
    USER_MANAGEMENT(
        route = "user_management",
        title = "User Accounts",
        shortLabel = "Users",
        section = NavSection.SYSTEM,
        showInBottomBar = false
    ),
    STUDENT_PORTAL(
        route = "student_portal",
        title = "My Vault Portal",
        shortLabel = "Portal",
        section = NavSection.CORE,
        showInBottomBar = true
    )
}

/**
 * Per-module RBAC action capabilities enforced across UI controls.
 */
data class ModuleCapabilities(
    val canView: Boolean,
    val canCreate: Boolean,
    val canEdit: Boolean,
    val canDelete: Boolean,
    val canUploadDocuments: Boolean,
    val canDownloadDocuments: Boolean,
    val isAssignedScopeOnly: Boolean,
    val canManageSystemAdmin: Boolean
) {
    val hasAnyWriteControl: Boolean
        get() = canCreate || canEdit || canDelete || canUploadDocuments
}

/**
 * Central RBAC routing and module capability evaluator for all 6 Supabase `app_role` types.
 */
object RoleNavigationPolicy {

    fun defaultDestinationFor(role: AppRole): VaultDestination =
        if (role == AppRole.STUDENT) VaultDestination.STUDENT_PORTAL else VaultDestination.DASHBOARD

    fun canAccess(role: AppRole, destination: VaultDestination): Boolean {
        if (role == AppRole.STUDENT) {
            return destination == VaultDestination.STUDENT_PORTAL || destination == VaultDestination.SETTINGS
        }
        return when (destination) {
            VaultDestination.STUDENT_PORTAL -> false
            VaultDestination.USER_MANAGEMENT -> role.canManageDepartmentUsers
            VaultDestination.DASHBOARD,
            VaultDestination.UG_STUDENTS,
            VaultDestination.PG_STUDENTS,
            VaultDestination.PHD_SCHOLARS,
            VaultDestination.FACULTY_MEMBERS,
            VaultDestination.STAFF_DIRECTORY,
            VaultDestination.DOCUMENT_REPOSITORY,
            VaultDestination.SETTINGS -> true
        }
    }

    fun visibleDestinations(role: AppRole): List<VaultDestination> =
        VaultDestination.entries.filter { canAccess(role, it) }

    fun bottomBarDestinations(role: AppRole): List<VaultDestination> =
        visibleDestinations(role).filter { it.showInBottomBar }

    fun capabilitiesFor(role: AppRole, destination: VaultDestination): ModuleCapabilities {
        val canView = canAccess(role, destination)
        val isFacultyScoped = role.seesOnlyAssignedStudents && (
            destination == VaultDestination.DASHBOARD ||
                destination == VaultDestination.UG_STUDENTS ||
                destination == VaultDestination.PG_STUDENTS ||
                destination == VaultDestination.PHD_SCHOLARS ||
                destination == VaultDestination.DOCUMENT_REPOSITORY
            )

        return when (destination) {
            VaultDestination.UG_STUDENTS,
            VaultDestination.PG_STUDENTS,
            VaultDestination.PHD_SCHOLARS -> ModuleCapabilities(
                canView = canView,
                canCreate = role.canEditStudents,
                canEdit = role.canEditStudents,
                canDelete = role.canEditStudents,
                canUploadDocuments = role.canUploadDocuments,
                canDownloadDocuments = canView,
                isAssignedScopeOnly = isFacultyScoped,
                canManageSystemAdmin = false
            )

            VaultDestination.FACULTY_MEMBERS -> ModuleCapabilities(
                canView = canView,
                canCreate = role.canEditFaculty,
                canEdit = role.canEditFaculty,
                canDelete = role.canEditFaculty,
                canUploadDocuments = role.canEditFaculty,
                canDownloadDocuments = canView,
                isAssignedScopeOnly = (role == AppRole.FACULTY),
                canManageSystemAdmin = false
            )

            VaultDestination.STAFF_DIRECTORY -> ModuleCapabilities(
                canView = canView,
                canCreate = role.canEditStaff,
                canEdit = role.canEditStaff,
                canDelete = role.canEditStaff,
                canUploadDocuments = role.canEditStaff,
                canDownloadDocuments = canView,
                isAssignedScopeOnly = false,
                canManageSystemAdmin = false
            )

            VaultDestination.DOCUMENT_REPOSITORY -> ModuleCapabilities(
                canView = canView,
                canCreate = role.canUploadDocuments,
                canEdit = role.canEditStudents,
                canDelete = role.canEditStudents,
                canUploadDocuments = role.canUploadDocuments,
                canDownloadDocuments = canView,
                isAssignedScopeOnly = isFacultyScoped,
                canManageSystemAdmin = false
            )

            VaultDestination.SETTINGS -> ModuleCapabilities(
                canView = canView,
                canCreate = role.canManageSystemUsers,
                canEdit = role.canEditDepartmentSettings,
                canDelete = role.canManageSystemUsers,
                canUploadDocuments = false,
                canDownloadDocuments = false,
                isAssignedScopeOnly = false,
                canManageSystemAdmin = role.canManageSystemUsers
            )

            VaultDestination.USER_MANAGEMENT -> ModuleCapabilities(
                canView = canView,
                canCreate = role.canManageDepartmentUsers,
                canEdit = role.canManageDepartmentUsers,
                canDelete = role.canManageSystemUsers,
                canUploadDocuments = false,
                canDownloadDocuments = false,
                isAssignedScopeOnly = false,
                canManageSystemAdmin = role.canManageSystemUsers
            )

            VaultDestination.STUDENT_PORTAL -> ModuleCapabilities(
                canView = canView,
                canCreate = false,
                canEdit = false,
                canDelete = false,
                canUploadDocuments = false,
                canDownloadDocuments = canView,
                isAssignedScopeOnly = true,
                canManageSystemAdmin = false
            )

            VaultDestination.DASHBOARD -> ModuleCapabilities(
                canView = canView,
                canCreate = role.canEditStudents,
                canEdit = role.canEditStudents,
                canDelete = false,
                canUploadDocuments = role.canUploadDocuments,
                canDownloadDocuments = canView,
                isAssignedScopeOnly = isFacultyScoped,
                canManageSystemAdmin = role.canManageSystemUsers
            )
        }
    }
}
