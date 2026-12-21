package edu.shoolini.ysaicds.vault.ui.navigation

import edu.shoolini.ysaicds.vault.core.model.AppRole
import edu.shoolini.ysaicds.vault.core.model.PermissionCatalog
import edu.shoolini.ysaicds.vault.core.model.UserSession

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

    fun defaultDestinationFor(session: UserSession): VaultDestination {
        if (session.role == AppRole.STUDENT) return VaultDestination.STUDENT_PORTAL
        val visible = visibleDestinations(session)
        return visible.firstOrNull { it == VaultDestination.DASHBOARD }
            ?: visible.firstOrNull()
            ?: VaultDestination.SETTINGS
    }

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

    fun canAccess(session: UserSession, destination: VaultDestination): Boolean {
        if (session.role == AppRole.STUDENT) {
            return destination == VaultDestination.STUDENT_PORTAL || destination == VaultDestination.SETTINGS
        }
        if (session.role == AppRole.SUPER_ADMIN) {
            return destination != VaultDestination.STUDENT_PORTAL
        }
        return when (destination) {
            VaultDestination.STUDENT_PORTAL -> false
            VaultDestination.DASHBOARD -> session.canViewDashboard
            VaultDestination.UG_STUDENTS,
            VaultDestination.PG_STUDENTS -> session.canViewStudents
            VaultDestination.PHD_SCHOLARS -> session.canViewPhd
            VaultDestination.FACULTY_MEMBERS -> session.canViewFaculty || session.canViewFacultyProfile
            VaultDestination.STAFF_DIRECTORY -> session.canViewStaff || session.canViewStaffProfile
            VaultDestination.DOCUMENT_REPOSITORY -> session.canViewVault
            VaultDestination.USER_MANAGEMENT -> session.canManageUsers || session.canManagePermissions
            VaultDestination.SETTINGS -> true
        }
    }

    fun visibleDestinations(role: AppRole): List<VaultDestination> =
        VaultDestination.entries.filter { canAccess(role, it) }

    fun visibleDestinations(session: UserSession): List<VaultDestination> =
        VaultDestination.entries.filter { canAccess(session, it) }

    fun bottomBarDestinations(role: AppRole): List<VaultDestination> =
        visibleDestinations(role).filter { it.showInBottomBar }

    fun bottomBarDestinations(session: UserSession): List<VaultDestination> =
        visibleDestinations(session).filter { it.showInBottomBar }

    fun capabilitiesFor(session: UserSession, destination: VaultDestination): ModuleCapabilities {
        if (session.role == AppRole.SUPER_ADMIN) {
            return capabilitiesFor(session.role, destination)
        }
        val canView = canAccess(session, destination)
        val isFacultyScoped = session.seesOnlyAssignedStudents && (
            destination == VaultDestination.DASHBOARD ||
                destination == VaultDestination.UG_STUDENTS ||
                destination == VaultDestination.PG_STUDENTS ||
                destination == VaultDestination.PHD_SCHOLARS ||
                destination == VaultDestination.DOCUMENT_REPOSITORY
            )

        return when (destination) {
            VaultDestination.UG_STUDENTS,
            VaultDestination.PG_STUDENTS -> ModuleCapabilities(
                canView = canView,
                canCreate = session.canAddStudents,
                canEdit = session.canEditStudents,
                canDelete = session.canDeleteStudents,
                canUploadDocuments = session.canUploadStudentDocs,
                canDownloadDocuments = session.canDownloadStudentDocs,
                isAssignedScopeOnly = isFacultyScoped,
                canManageSystemAdmin = false
            )

            VaultDestination.PHD_SCHOLARS -> ModuleCapabilities(
                canView = canView,
                canCreate = session.canAddPhd,
                canEdit = session.canEditPhd,
                canDelete = session.canDeletePhd,
                canUploadDocuments = session.canUploadPhdDocs,
                canDownloadDocuments = session.canDownloadPhdDocs,
                isAssignedScopeOnly = isFacultyScoped,
                canManageSystemAdmin = false
            )

            VaultDestination.FACULTY_MEMBERS -> ModuleCapabilities(
                canView = canView,
                canCreate = session.canAddFaculty,
                canEdit = session.canEditFaculty,
                canDelete = session.canDeleteFaculty,
                canUploadDocuments = session.canUploadFacultyDocs,
                canDownloadDocuments = session.canDownloadFacultyDocs,
                isAssignedScopeOnly = session.role == AppRole.FACULTY,
                canManageSystemAdmin = false
            )

            VaultDestination.STAFF_DIRECTORY -> ModuleCapabilities(
                canView = canView,
                canCreate = session.canAddStaff,
                canEdit = session.canEditStaff,
                canDelete = session.canDeleteStaff,
                canUploadDocuments = session.canUploadVaultDocs,
                canDownloadDocuments = session.canDownloadVaultDocs,
                isAssignedScopeOnly = false,
                canManageSystemAdmin = false
            )

            VaultDestination.DOCUMENT_REPOSITORY -> ModuleCapabilities(
                canView = canView,
                canCreate = session.canUploadVaultDocs,
                canEdit = session.canManageVaultCategories,
                canDelete = session.canDeleteVaultDocs,
                canUploadDocuments = session.canUploadVaultDocs,
                canDownloadDocuments = session.canDownloadVaultDocs,
                isAssignedScopeOnly = isFacultyScoped,
                canManageSystemAdmin = false
            )

            VaultDestination.SETTINGS -> ModuleCapabilities(
                canView = canView,
                canCreate = session.canManageUsers,
                canEdit = session.canModifySettings,
                canDelete = session.role == AppRole.SUPER_ADMIN,
                canUploadDocuments = false,
                canDownloadDocuments = false,
                isAssignedScopeOnly = false,
                canManageSystemAdmin = session.canManageUsers || session.canManagePermissions
            )

            VaultDestination.USER_MANAGEMENT -> ModuleCapabilities(
                canView = canView,
                canCreate = session.canManageUsers,
                canEdit = session.canManageUsers || session.canManagePermissions,
                canDelete = session.role == AppRole.SUPER_ADMIN,
                canUploadDocuments = false,
                canDownloadDocuments = false,
                isAssignedScopeOnly = false,
                canManageSystemAdmin = session.canManagePermissions
            )

            VaultDestination.STUDENT_PORTAL -> ModuleCapabilities(
                canView = canView,
                canCreate = false,
                canEdit = false,
                canDelete = false,
                canUploadDocuments = false,
                canDownloadDocuments = session.canDownloadStudentDocs || session.canDownloadVaultDocs,
                isAssignedScopeOnly = true,
                canManageSystemAdmin = false
            )

            VaultDestination.DASHBOARD -> ModuleCapabilities(
                canView = canView,
                canCreate = session.canAddStudents || session.canAddPhd,
                canEdit = session.canEditStudents || session.canEditPhd,
                canDelete = false,
                canUploadDocuments = session.canUploadVaultDocs,
                canDownloadDocuments = session.canDownloadVaultDocs,
                isAssignedScopeOnly = isFacultyScoped,
                canManageSystemAdmin = session.canManageUsers || session.canManagePermissions
            )
        }
    }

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
