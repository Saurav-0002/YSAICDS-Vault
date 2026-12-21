package edu.shoolini.ysaicds.vault.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement

@Serializable
data class StudentSummaryDto(
    @SerialName("reg_no")
    val regNo: String,
    @SerialName("student_type")
    val studentType: String? = null,
    val status: String = "active"
)

@Serializable
data class FacultySummaryDto(
    @SerialName("faculty_id")
    val facultyId: String,
    val status: String = "active"
)

@Serializable
data class StaffSummaryDto(
    @SerialName("staff_id")
    val staffId: String,
    val status: String = "active"
)

@Serializable
data class DocumentSummaryDto(
    @SerialName("doc_id")
    val docId: String,
    val category: String? = null,
    @SerialName("student_reg_no")
    val studentRegNo: String? = null
)

@Serializable
data class FacultyAssignmentDto(
    val id: String,
    @SerialName("student_reg_no")
    val studentRegNo: String,
    @SerialName("assignment_type")
    val assignmentType: String
)

@Serializable
data class ActivityLogDto(
    val id: Long,
    @SerialName("user_name")
    val userName: String? = null,
    val action: String,
    val details: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null
)

@Serializable
data class AppSettingDto(
    val key: String,
    val value: JsonElement
)

data class ActivityLogItem(
    val id: Long,
    val actorName: String,
    val action: String,
    val details: String,
    val createdAt: String
)

/**
 * Aggregated department overview statistics derived directly from Supabase PostgreSQL rows
 * respecting Row Level Security (RLS) per signed-in role.
 */
data class DashboardStatistics(
    val ugStudentsCount: Int = 0,
    val pgStudentsCount: Int = 0,
    val activePhdScholarsCount: Int = 0,
    val totalPhdScholarsCount: Int = 0,
    val facultyCount: Int = 0,
    val staffCount: Int = 0,
    val documentsCount: Int = 0,
    val assignedStudentsCount: Int = 0,
    val isFacultyScoped: Boolean = false,
    val noticesCount: Int = 0,
    val tasksCount: Int = 0,
    val recentLogs: List<ActivityLogItem> = emptyList(),
    val lastUpdatedEpochMs: Long = 0L
) {
    val archivedPhdScholarsCount: Int
        get() = (totalPhdScholarsCount - activePhdScholarsCount).coerceAtLeast(0)

    val totalStudentsCount: Int
        get() = ugStudentsCount + pgStudentsCount + activePhdScholarsCount

    val isAllEmpty: Boolean
        get() = totalStudentsCount == 0 &&
            facultyCount == 0 &&
            staffCount == 0 &&
            documentsCount == 0

    companion object {
        fun fromRows(
            students: List<StudentSummaryDto>,
            faculty: List<FacultySummaryDto>,
            staff: List<StaffSummaryDto>,
            documents: List<DocumentSummaryDto>,
            assignments: List<FacultyAssignmentDto> = emptyList(),
            logs: List<ActivityLogDto> = emptyList(),
            settings: List<AppSettingDto> = emptyList(),
            role: AppRole,
            canViewLogs: Boolean = role.canViewSystemLogs,
            timestampMs: Long = System.currentTimeMillis()
        ): DashboardStatistics {
            val ugCount = students.count {
                it.studentType.orEmpty().trim().equals("UG", ignoreCase = true)
            }
            val pgCount = students.count {
                it.studentType.orEmpty().trim().equals("PG", ignoreCase = true)
            }
            val phdStudents = students.filter {
                it.studentType.orEmpty().trim().equals("PhD", ignoreCase = true)
            }
            val activePhdCount = phdStudents.count {
                val st = it.status.trim()
                st.isEmpty() || st.equals("active", ignoreCase = true)
            }

            val distinctAssignedRegNos = assignments
                .map { it.studentRegNo.trim() }
                .filter { it.isNotEmpty() }
                .toSet()

            val settingsByKey = settings.associateBy { it.key.trim().lowercase() }
            val noticesCount = (settingsByKey["notices"]?.value as? JsonArray)?.size ?: 0
            val tasksCount = (settingsByKey["tasks"]?.value as? JsonArray)?.size ?: 0

            val logItems = if (canViewLogs) {
                logs.sortedByDescending { it.id }
                    .take(5)
                    .map {
                        ActivityLogItem(
                            id = it.id,
                            actorName = it.userName?.takeIf(String::isNotBlank) ?: "System",
                            action = it.action,
                            details = it.details.orEmpty(),
                            createdAt = it.createdAt.orEmpty()
                        )
                    }
            } else {
                emptyList()
            }

            return DashboardStatistics(
                ugStudentsCount = ugCount,
                pgStudentsCount = pgCount,
                activePhdScholarsCount = activePhdCount,
                totalPhdScholarsCount = phdStudents.size,
                facultyCount = faculty.size,
                staffCount = staff.size,
                documentsCount = documents.size,
                assignedStudentsCount = if (role.seesOnlyAssignedStudents) {
                    maxOf(distinctAssignedRegNos.size, students.size)
                } else {
                    0
                },
                isFacultyScoped = role.seesOnlyAssignedStudents,
                noticesCount = noticesCount,
                tasksCount = tasksCount,
                recentLogs = logItems,
                lastUpdatedEpochMs = timestampMs
            )
        }
    }
}
