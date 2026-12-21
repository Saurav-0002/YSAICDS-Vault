package edu.shoolini.ysaicds.vault.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

data class PermissionDefinition(
    val key: String,
    val groupId: String,
    val label: String,
    val description: String,
    val isWrite: Boolean = false
)

data class PermissionGroupDefinition(
    val id: String,
    val code: String,
    val title: String,
    val permissions: List<PermissionDefinition>
)

data class PermissionPresetOption(
    val id: String,
    val label: String,
    val shortBadge: String
)

data class PermissionSummary(
    val enabledCount: Int,
    val totalCount: Int,
    val label: String,
    val groupCounts: Map<String, Pair<Int, Int>>
)

@Serializable
data class PermissionAuditLogRecord(
    val id: String = "",
    @SerialName("admin_user_id")
    val adminUserId: String = "",
    @SerialName("admin_username")
    val adminUsername: String = "",
    @SerialName("admin_name")
    val adminName: String = "",
    @SerialName("target_user_id")
    val targetUserId: String = "",
    @SerialName("target_username")
    val targetUsername: String = "",
    @SerialName("target_name")
    val targetName: String = "",
    val action: String = "",
    @SerialName("previous_preset")
    val previousPreset: String? = null,
    @SerialName("new_preset")
    val newPreset: String? = null,
    @SerialName("previous_permissions")
    val previousPermissions: Map<String, Boolean> = emptyMap(),
    @SerialName("new_permissions")
    val newPermissions: Map<String, Boolean> = emptyMap(),
    val summary: String = "",
    @SerialName("created_at")
    val createdAt: String = ""
)

object PermissionCatalog {

    val GROUPS: List<PermissionGroupDefinition> = listOf(
        PermissionGroupDefinition(
            id = "A",
            code = "dashboard",
            title = "A. Dashboard Access",
            permissions = listOf(
                PermissionDefinition("dashboard.view", "A", "View Dashboard", "Open main dashboard overview"),
                PermissionDefinition("dashboard.stats", "A", "View Department Statistics", "View live UG/PG/PhD/Faculty/Staff counts"),
                PermissionDefinition("dashboard.reports", "A", "View Reports", "Access dashboard summary charts & reports"),
                PermissionDefinition("dashboard.quick_nav", "A", "View Quick Navigation Tools", "Use dashboard shortcut cards & quick actions")
            )
        ),
        PermissionGroupDefinition(
            id = "B",
            code = "students",
            title = "B. Student Management",
            permissions = listOf(
                PermissionDefinition("students.view", "B", "View Student List", "Browse UG & PG student directories"),
                PermissionDefinition("students.profile", "B", "View Student Profiles", "Open individual student profile records"),
                PermissionDefinition("students.add", "B", "Add Students", "Create new UG & PG student records", isWrite = true),
                PermissionDefinition("students.edit", "B", "Edit Student Records", "Modify existing UG & PG student fields", isWrite = true),
                PermissionDefinition("students.delete", "B", "Delete Student Records", "Remove UG & PG student entries", isWrite = true),
                PermissionDefinition("students.import", "B", "Import Student Excel", "Bulk import UG/PG students from Excel", isWrite = true),
                PermissionDefinition("students.export", "B", "Export Student Excel", "Export UG/PG lists to Excel spreadsheets"),
                PermissionDefinition("students.docs.view", "B", "View Student Documents", "View uploaded UG/PG student vault documents"),
                PermissionDefinition("students.docs.upload", "B", "Upload Student Documents", "Upload files to UG/PG student vault", isWrite = true),
                PermissionDefinition("students.docs.download", "B", "Download Documents", "Download UG/PG student documents"),
                PermissionDefinition("students.docs.delete", "B", "Delete Documents", "Delete UG/PG student documents", isWrite = true)
            )
        ),
        PermissionGroupDefinition(
            id = "C",
            code = "phd",
            title = "C. PhD Scholars Module",
            permissions = listOf(
                PermissionDefinition("phd.view", "C", "View PhD Scholars", "Access PhD Scholars module & seniority list"),
                PermissionDefinition("phd.profile", "C", "View PhD Student Profiles", "Open detailed PhD scholar profile view"),
                PermissionDefinition("phd.add", "C", "Add PhD Scholars", "Enroll new PhD scholar records", isWrite = true),
                PermissionDefinition("phd.edit", "C", "Edit PhD Scholar Records", "Update PhD scholar metadata & status", isWrite = true),
                PermissionDefinition("phd.delete", "C", "Delete PhD Scholar Records", "Delete PhD scholar records", isWrite = true),
                PermissionDefinition("phd.supervisor.view", "C", "View Supervisor Information", "View Research Supervisor & Co-Supervisor details"),
                PermissionDefinition("phd.vault.view", "C", "View Student Vault", "Browse 15-category PhD Document Vault"),
                PermissionDefinition("phd.docs.upload", "C", "Upload PhD Documents", "Upload documents into PhD Vault categories", isWrite = true),
                PermissionDefinition("phd.docs.download", "C", "Download PhD Documents", "Download documents from PhD Vault"),
                PermissionDefinition("phd.docs.delete", "C", "Delete PhD Documents", "Remove documents from PhD Vault", isWrite = true),
                PermissionDefinition("phd.marks.view", "C", "View Semester-wise Marks", "View PhD course work semester-wise marks"),
                PermissionDefinition("phd.progress.view", "C", "View Progress Reports", "View semester progress report records"),
                PermissionDefinition("phd.export", "C", "Export PhD Records", "Export PhD scholars & seniority lists to Excel")
            )
        ),
        PermissionGroupDefinition(
            id = "D",
            code = "faculty",
            title = "D. Faculty Management",
            permissions = listOf(
                PermissionDefinition("faculty.view", "D", "View Faculty Directory", "Browse seniority-ordered Faculty Directory"),
                PermissionDefinition("faculty.profile", "D", "View Faculty Profiles", "Open detailed Faculty member profiles"),
                PermissionDefinition("faculty.assigned_students.view", "D", "View Students Assigned to Faculty", "View Students Under This Faculty mapping & counts"),
                PermissionDefinition("faculty.add", "D", "Add Faculty", "Add new Faculty directory records", isWrite = true),
                PermissionDefinition("faculty.edit", "D", "Edit Faculty", "Edit Faculty profiles & student assignments", isWrite = true),
                PermissionDefinition("faculty.delete", "D", "Delete Faculty", "Delete Faculty records", isWrite = true),
                PermissionDefinition("faculty.import", "D", "Import Faculty Excel", "Bulk import Faculty list from Excel", isWrite = true),
                PermissionDefinition("faculty.export", "D", "Export Faculty Excel", "Export Faculty list preserving seniority order"),
                PermissionDefinition("faculty.docs.upload", "D", "Upload Faculty Documents", "Upload Faculty documents & photos", isWrite = true),
                PermissionDefinition("faculty.docs.download", "D", "Download Faculty Documents", "Download Faculty files & CVs")
            )
        ),
        PermissionGroupDefinition(
            id = "E",
            code = "staff",
            title = "E. Staff Management",
            permissions = listOf(
                PermissionDefinition("staff.view", "E", "View Staff Directory", "Browse Staff directory listing"),
                PermissionDefinition("staff.profile", "E", "View Staff Profiles", "Open Staff profile & contact details"),
                PermissionDefinition("staff.add", "E", "Add Staff", "Add new Staff records", isWrite = true),
                PermissionDefinition("staff.edit", "E", "Edit Staff", "Edit existing Staff records", isWrite = true),
                PermissionDefinition("staff.delete", "E", "Delete Staff", "Delete Staff directory entries", isWrite = true),
                PermissionDefinition("staff.import", "E", "Import Staff Excel", "Bulk import Staff directory from Excel", isWrite = true),
                PermissionDefinition("staff.export", "E", "Export Staff Excel", "Export Staff directory to Excel")
            )
        ),
        PermissionGroupDefinition(
            id = "F",
            code = "vault",
            title = "F. Document Vault",
            permissions = listOf(
                PermissionDefinition("vault.view", "F", "View Documents", "Access Central Document Repository"),
                PermissionDefinition("vault.upload", "F", "Upload Documents", "Upload departmental & official documents", isWrite = true),
                PermissionDefinition("vault.download", "F", "Download Documents", "Download files via secure signed URLs"),
                PermissionDefinition("vault.print", "F", "Print Documents", "Preview & print documents"),
                PermissionDefinition("vault.delete", "F", "Delete Documents", "Delete documents from Vault & Storage", isWrite = true),
                PermissionDefinition("vault.categories.manage", "F", "Manage Document Categories", "Manage repository category organization", isWrite = true),
                PermissionDefinition("vault.restricted.access", "F", "Access Restricted Documents", "View/handle confidential restricted documents", isWrite = true)
            )
        ),
        PermissionGroupDefinition(
            id = "G",
            code = "templates",
            title = "G. Templates",
            permissions = listOf(
                PermissionDefinition("templates.view", "G", "View Templates", "Browse official notices & document templates"),
                PermissionDefinition("templates.download", "G", "Download Templates", "Download & generate official templates/NOCs"),
                PermissionDefinition("templates.upload", "G", "Upload Templates", "Upload new department templates", isWrite = true),
                PermissionDefinition("templates.edit", "G", "Edit Templates", "Edit or customize existing templates", isWrite = true),
                PermissionDefinition("templates.delete", "G", "Delete Templates", "Delete templates from repository", isWrite = true)
            )
        ),
        PermissionGroupDefinition(
            id = "H",
            code = "admin",
            title = "H. Reports & Administration",
            permissions = listOf(
                PermissionDefinition("admin.reports.view", "H", "View Reports", "Access departmental reports & analytics"),
                PermissionDefinition("admin.export.pdf", "H", "Export PDF", "Generate and export PDF reports"),
                PermissionDefinition("admin.export.excel", "H", "Export Excel", "Export system reports to Excel"),
                PermissionDefinition("admin.logs.view", "H", "View Activity Logs", "Inspect departmental activity & audit logs"),
                PermissionDefinition("admin.settings.view", "H", "View System Settings", "Open System Settings & configuration info"),
                PermissionDefinition("admin.settings.modify", "H", "Modify System Settings", "Modify backups, notice settings & configs", isWrite = true),
                PermissionDefinition("admin.users.manage", "H", "Manage User Accounts", "Create, edit, activate/deactivate user logins", isWrite = true),
                PermissionDefinition("admin.permissions.manage", "H", "Manage User Permissions", "Assign, copy, reset & revoke user permissions", isWrite = true)
            )
        )
    )

    val ALL_KEYS: List<String> = GROUPS.flatMap { grp -> grp.permissions.map { it.key } }

    val WRITE_KEYS: Set<String> = GROUPS.flatMap { grp ->
        grp.permissions.filter { it.isWrite }.map { it.key }
    }.toSet()

    val PRESETS: List<PermissionPresetOption> = listOf(
        PermissionPresetOption("super_admin", "Super Admin – Full System Access", "Full System"),
        PermissionPresetOption("dept_admin", "Department Admin – Department Administration", "Dept Admin"),
        PermissionPresetOption("faculty", "Faculty – Faculty Academic Access", "Faculty Access"),
        PermissionPresetOption("staff", "Staff – Administrative Access", "Staff Access"),
        PermissionPresetOption("read_only", "Read Only – View and Download Only", "View & Download Only"),
        PermissionPresetOption("custom", "Custom Access – Individually Configured", "Custom Access")
    )

    fun allFalseMap(): Map<String, Boolean> = ALL_KEYS.associateWith { false }

    fun presetPermissions(preset: String, fallbackRole: AppRole = AppRole.READ_ONLY): Map<String, Boolean> {
        val target = if (preset == "custom") fallbackRole.wireValue else preset
        return when (target) {
            "super_admin" -> ALL_KEYS.associateWith { true }
            "dept_admin" -> ALL_KEYS.associateWith {
                it !in setOf("vault.restricted.access", "admin.logs.view", "admin.permissions.manage")
            }
            "read_only" -> ALL_KEYS.associateWith {
                it !in WRITE_KEYS && it != "admin.logs.view" && it != "admin.settings.view"
            }
            "faculty" -> {
                val enabled = setOf(
                    "dashboard.view", "dashboard.stats", "dashboard.reports", "dashboard.quick_nav",
                    "students.view", "students.profile", "students.export", "students.docs.view", "students.docs.download",
                    "phd.view", "phd.profile", "phd.supervisor.view", "phd.vault.view", "phd.docs.download",
                    "phd.marks.view", "phd.progress.view", "phd.export",
                    "faculty.view", "faculty.profile", "faculty.assigned_students.view", "faculty.docs.download",
                    "staff.view", "staff.profile",
                    "vault.view", "vault.upload", "vault.download", "vault.print",
                    "templates.view", "templates.download",
                    "admin.reports.view", "admin.export.pdf", "admin.export.excel"
                )
                ALL_KEYS.associateWith { it in enabled }
            }
            "staff" -> {
                val enabled = setOf(
                    "dashboard.view", "dashboard.stats", "dashboard.reports", "dashboard.quick_nav",
                    "students.view", "students.profile", "students.export", "students.docs.view", "students.docs.download",
                    "phd.view", "phd.profile", "phd.supervisor.view", "phd.vault.view", "phd.docs.download",
                    "phd.marks.view", "phd.progress.view", "phd.export",
                    "faculty.view", "faculty.profile", "faculty.assigned_students.view", "faculty.export", "faculty.docs.download",
                    "staff.view", "staff.profile", "staff.export",
                    "vault.view", "vault.upload", "vault.download", "vault.print",
                    "templates.view", "templates.download",
                    "admin.reports.view", "admin.export.pdf", "admin.export.excel"
                )
                ALL_KEYS.associateWith { it in enabled }
            }
            "student" -> {
                val enabled = setOf("students.profile", "students.docs.view", "students.docs.download", "vault.download", "vault.print")
                ALL_KEYS.associateWith { it in enabled }
            }
            else -> allFalseMap()
        }
    }

    fun resolveEffectivePermissions(
        role: AppRole,
        rawPermissions: Map<String, Boolean>?
    ): Map<String, Boolean> {
        if (role == AppRole.SUPER_ADMIN) {
            return presetPermissions("super_admin", role)
        }
        val base = presetPermissions(role.wireValue, role)
        val raw = rawPermissions ?: kotlin.collections.emptyMap()
        val result = LinkedHashMap<String, Boolean>(ALL_KEYS.size)
        for (key in ALL_KEYS) {
            val value = raw[key] ?: (base[key] ?: false)
            result[key] = if (role == AppRole.READ_ONLY && key in WRITE_KEYS) false else value
        }
        return result
    }

    fun summarize(permissions: Map<String, Boolean>, role: AppRole? = null): PermissionSummary {
        if (role == AppRole.SUPER_ADMIN) {
            val groupCounts = GROUPS.associate { it.id to (it.permissions.size to it.permissions.size) }
            return PermissionSummary(
                enabledCount = ALL_KEYS.size,
                totalCount = ALL_KEYS.size,
                label = "${ALL_KEYS.size}/${ALL_KEYS.size} Full Access",
                groupCounts = groupCounts
            )
        }
        var totalEnabled = 0
        val groupCounts = LinkedHashMap<String, Pair<Int, Int>>()
        for (grp in GROUPS) {
            var ge = 0
            for (perm in grp.permissions) {
                if (permissions[perm.key] == true) {
                    ge++
                    totalEnabled++
                }
            }
            groupCounts[grp.id] = ge to grp.permissions.size
        }
        return PermissionSummary(
            enabledCount = totalEnabled,
            totalCount = ALL_KEYS.size,
            label = "$totalEnabled/${ALL_KEYS.size} Permissions",
            groupCounts = groupCounts
        )
    }

    fun presetLabel(presetId: String): String {
        return PRESETS.firstOrNull { it.id == presetId }?.label
            ?: if (presetId == "student") "Student – Portal Access" else presetId.ifBlank { "Custom Access" }
    }
}
