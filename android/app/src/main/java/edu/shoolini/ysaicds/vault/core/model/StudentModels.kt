package edu.shoolini.ysaicds.vault.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

enum class StudentCategory(val wireValue: String, val displayLabel: String, val singularLabel: String) {
    UG("UG", "UG Students", "UG Student"),
    PG("PG", "PG Students", "PG Student");

    companion object {
        fun fromWire(value: String?): StudentCategory? {
            val normalized = value?.trim()?.uppercase() ?: return null
            return entries.firstOrNull { it.wireValue == normalized }
        }
    }
}

enum class StudentStatus(val wireValue: String, val displayLabel: String) {
    ACTIVE("active", "Active"),
    INACTIVE("inactive", "Inactive"),
    ARCHIVED("archived", "Archived");

    companion object {
        fun fromWire(value: String?): StudentStatus {
            val normalized = value?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.wireValue == normalized } ?: ACTIVE
        }
    }
}

@Serializable
data class StudentRowDto(
    @SerialName("reg_no")
    val regNo: String,
    @SerialName("roll_no")
    val rollNo: String? = null,
    val name: String = "",
    @SerialName("student_type")
    val studentType: String? = null,
    val programme: String? = null,
    val semester: String? = null,
    val batch: String? = null,
    val mobile: String? = null,
    val email: String? = null,
    @SerialName("admission_date")
    val admissionDate: String? = null,
    val status: String = "active",
    @SerialName("profile_data")
    val profileData: JsonObject = JsonObject(emptyMap()),
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null
)

@Serializable
data class StudentWritePayload(
    @SerialName("reg_no")
    val regNo: String,
    @SerialName("roll_no")
    val rollNo: String? = null,
    val name: String,
    @SerialName("student_type")
    val studentType: String,
    val programme: String? = null,
    val semester: String? = null,
    val batch: String? = null,
    val mobile: String? = null,
    val email: String? = null,
    @SerialName("admission_date")
    val admissionDate: String? = null,
    val status: String,
    @SerialName("profile_data")
    val profileData: JsonObject
)

@Serializable
data class ActivityLogInsertPayload(
    @SerialName("user_id")
    val userId: String? = null,
    val username: String,
    @SerialName("user_name")
    val userName: String,
    val action: String,
    val details: String
)

/**
 * Full UG / PG student domain record preserving SQL column mapping + web `profile_data` parity.
 */
data class StudentRecord(
    val regNo: String,
    val rollNo: String = "",
    val name: String,
    val type: StudentCategory,
    val programme: String = "",
    val semester: String = "",
    val batch: String = "",
    val mobile: String = "",
    val email: String = "",
    val admissionDate: String = "",
    val status: StudentStatus = StudentStatus.ACTIVE,
    val nocIssued: String = "no",
    val nocNumber: String = "",
    val nocIssueDate: String = "",
    val rawProfileData: JsonObject = JsonObject(emptyMap())
) {
    val isNocIssued: Boolean
        get() = nocIssued.equals("yes", ignoreCase = true)

    fun toWritePayload(): StudentWritePayload {
        val cleanRegNo = regNo.trim()
        val cleanRollNo = rollNo.trim().ifEmpty { null }
        val cleanName = name.trim()
        val cleanProg = programme.trim().ifEmpty { null }
        val cleanSem = semester.trim().ifEmpty { null }
        val cleanBatch = batch.trim().ifEmpty { null }
        val cleanMobile = mobile.trim().ifEmpty { null }
        val cleanEmail = email.trim().ifEmpty { null }
        val cleanAdmDate = toValidDateOrNull(admissionDate)

        // Preserve any extra web JSONB keys (e.g. NOC metadata, documents, remarks) while updating edited fields
        val mergedProfileData = buildJsonObject {
            rawProfileData.forEach { (k, v) -> put(k, v) }
            put("regNo", JsonPrimitive(cleanRegNo))
            if (cleanRollNo != null) put("rollNo", JsonPrimitive(cleanRollNo)) else removeKeySafe(this)
            put("name", JsonPrimitive(cleanName))
            put("type", JsonPrimitive(type.wireValue))
            put("programme", JsonPrimitive(programme.trim()))
            put("semester", JsonPrimitive(semester.trim()))
            put("batch", JsonPrimitive(batch.trim()))
            put("mobile", JsonPrimitive(mobile.trim()))
            put("email", JsonPrimitive(email.trim()))
            put("admissionDate", JsonPrimitive(cleanAdmDate.orEmpty()))
            put("status", JsonPrimitive(status.wireValue))
            if (!rawProfileData.containsKey("nocIssued")) {
                put("nocIssued", JsonPrimitive(nocIssued.ifBlank { "no" }))
            }
        }

        return StudentWritePayload(
            regNo = cleanRegNo,
            rollNo = cleanRollNo,
            name = cleanName,
            studentType = type.wireValue,
            programme = cleanProg,
            semester = cleanSem,
            batch = cleanBatch,
            mobile = cleanMobile,
            email = cleanEmail,
            admissionDate = cleanAdmDate,
            status = status.wireValue,
            profileData = mergedProfileData
        )
    }

    companion object {
        private val DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

        fun toValidDateOrNull(raw: String?): String? {
            val clean = raw?.trim().orEmpty()
            return if (DATE_REGEX.matches(clean)) clean else null
        }

        fun fromDto(dto: StudentRowDto): StudentRecord? {
            val pd = dto.profileData
            val typeStr = dto.studentType?.takeIf { it.isNotBlank() }
                ?: pd.stringField("type")
            val category = StudentCategory.fromWire(typeStr) ?: return null

            return StudentRecord(
                regNo = dto.regNo.trim(),
                rollNo = dto.rollNo ?: pd.stringField("rollNo").orEmpty(),
                name = dto.name.ifBlank { pd.stringField("name").orEmpty() }.trim(),
                type = category,
                programme = dto.programme ?: pd.stringField("programme").orEmpty(),
                semester = dto.semester ?: pd.stringField("semester").orEmpty(),
                batch = dto.batch ?: pd.stringField("batch") ?: pd.stringField("admissionYear").orEmpty(),
                mobile = dto.mobile ?: pd.stringField("mobile").orEmpty(),
                email = dto.email ?: pd.stringField("email").orEmpty(),
                admissionDate = dto.admissionDate ?: pd.stringField("admissionDate").orEmpty(),
                status = StudentStatus.fromWire(dto.status.ifBlank { pd.stringField("status") }),
                nocIssued = pd.stringField("nocIssued") ?: "no",
                nocNumber = pd.stringField("nocNumber").orEmpty(),
                nocIssueDate = pd.stringField("nocIssueDate").orEmpty(),
                rawProfileData = pd
            )
        }

        private fun JsonObject.stringField(key: String): String? =
            this[key]?.let { element ->
                runCatching { element.jsonPrimitive.contentOrNull }.getOrNull()
            }

        private fun removeKeySafe(builder: kotlinx.serialization.json.JsonObjectBuilder) {
            // Note: rollNo is already omitted when null if not in rawProfileData;
            // if rollNo was cleared on edit, overwrite with empty string for parity with web UI forms.
            builder.put("rollNo", JsonPrimitive(""))
        }
    }
}

data class StudentFilterCriteria(
    val searchQuery: String = "",
    val programme: String = "",
    val semester: String = "",
    val batch: String = "",
    val status: StudentStatus? = null
) {
    val hasActiveFilters: Boolean
        get() = searchQuery.isNotBlank() ||
            programme.isNotBlank() ||
            semester.isNotBlank() ||
            batch.isNotBlank() ||
            status != null
}

data class PagedStudents(
    val items: List<StudentRecord>,
    val currentPage: Int,
    val totalPages: Int,
    val totalFilteredCount: Int,
    val startItemIndex: Int,
    val endItemIndex: Int
)

object StudentListProcessor {
    const val DEFAULT_PAGE_SIZE = 20

    fun filterStudents(
        students: List<StudentRecord>,
        criteria: StudentFilterCriteria
    ): List<StudentRecord> {
        val q = criteria.searchQuery.trim().lowercase()
        val prog = criteria.programme.trim()
        val sem = criteria.semester.trim()
        val batch = criteria.batch.trim()
        val status = criteria.status

        return students.filter { student ->
            val matchesQuery = if (q.isEmpty()) {
                true
            } else {
                student.regNo.lowercase().contains(q) ||
                    student.rollNo.lowercase().contains(q) ||
                    student.name.lowercase().contains(q) ||
                    student.programme.lowercase().contains(q) ||
                    student.semester.lowercase().contains(q) ||
                    student.batch.lowercase().contains(q) ||
                    student.email.lowercase().contains(q) ||
                    student.mobile.lowercase().contains(q)
            }
            val matchesProgramme = prog.isEmpty() || student.programme.equals(prog, ignoreCase = true)
            val matchesSemester = sem.isEmpty() || student.semester.equals(sem, ignoreCase = true)
            val matchesBatch = batch.isEmpty() || student.batch.equals(batch, ignoreCase = true)
            val matchesStatus = status == null || student.status == status

            matchesQuery && matchesProgramme && matchesSemester && matchesBatch && matchesStatus
        }
    }

    fun paginate(
        filtered: List<StudentRecord>,
        requestedPage: Int,
        pageSize: Int = DEFAULT_PAGE_SIZE
    ): PagedStudents {
        if (filtered.isEmpty() || pageSize <= 0) {
            return PagedStudents(
                items = emptyList(),
                currentPage = 1,
                totalPages = 1,
                totalFilteredCount = 0,
                startItemIndex = 0,
                endItemIndex = 0
            )
        }
        val totalPages = ((filtered.size - 1) / pageSize) + 1
        val safePage = requestedPage.coerceIn(1, totalPages)
        val fromIndex = (safePage - 1) * pageSize
        val toIndex = minOf(fromIndex + pageSize, filtered.size)
        return PagedStudents(
            items = filtered.subList(fromIndex, toIndex),
            currentPage = safePage,
            totalPages = totalPages,
            totalFilteredCount = filtered.size,
            startItemIndex = fromIndex + 1,
            endItemIndex = toIndex
        )
    }

    fun distinctProgrammes(students: List<StudentRecord>): List<String> =
        students.map { it.programme.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()

    fun distinctSemesters(students: List<StudentRecord>): List<String> =
        students.map { it.semester.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sortedWith(compareBy({ it.toIntOrNull() ?: Int.MAX_VALUE }, { it }))

    fun distinctBatches(students: List<StudentRecord>): List<String> =
        students.map { it.batch.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sortedDescending()
}
