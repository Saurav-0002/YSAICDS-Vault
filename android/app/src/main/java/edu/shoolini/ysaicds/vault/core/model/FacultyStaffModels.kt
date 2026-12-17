package edu.shoolini.ysaicds.vault.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * Operational status for Faculty and Staff directory members.
 */
enum class DirectoryStatus(val wireValue: String, val displayLabel: String) {
    ACTIVE("active", "Active"),
    INACTIVE("inactive", "Inactive"),
    ON_LEAVE("on_leave", "On Leave"),
    RETIRED("retired", "Retired"),
    RESIGNED("resigned", "Resigned");

    companion object {
        fun fromWire(value: String?): DirectoryStatus {
            val normalized = value?.trim()?.lowercase()?.replace(' ', '_').orEmpty()
            return entries.firstOrNull { it.wireValue == normalized } ?: ACTIVE
        }
    }
}

/**
 * Assignment roles enforced by `public.faculty_student_assignments` CHECK constraint:
 * (`research_supervisor`, `co_supervisor`, `academic_assignment`).
 */
enum class AssignmentType(val wireValue: String, val displayLabel: String) {
    RESEARCH_SUPERVISOR("research_supervisor", "Research Supervisor"),
    CO_SUPERVISOR("co_supervisor", "Co-Supervisor"),
    ACADEMIC_ASSIGNMENT("academic_assignment", "Academic Assignment");

    companion object {
        fun fromWire(value: String?): AssignmentType {
            val normalized = value?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.wireValue == normalized } ?: ACADEMIC_ASSIGNMENT
        }
    }
}

data class PersonDocumentRef(
    val id: Long,
    val name: String,
    val date: String = "",
    val fileRef: String = ""
)

@Serializable
data class FacultyRowDto(
    @SerialName("faculty_id")
    val facultyId: String,
    val name: String = "",
    val email: String? = null,
    val designation: String? = null,
    val department: String? = null,
    val status: String = "active",
    @SerialName("seniority_order")
    val seniorityOrder: Int? = null,
    @SerialName("profile_data")
    val profileData: JsonObject = JsonObject(emptyMap()),
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null
)

@Serializable
data class FacultyWritePayload(
    @SerialName("faculty_id")
    val facultyId: String,
    val name: String,
    val email: String? = null,
    val designation: String? = null,
    val department: String? = null,
    val status: String,
    @SerialName("seniority_order")
    val seniorityOrder: Int? = null,
    @SerialName("profile_data")
    val profileData: JsonObject
)

@Serializable
data class StaffRowDto(
    @SerialName("staff_id")
    val staffId: String,
    val name: String = "",
    val email: String? = null,
    val designation: String? = null,
    val department: String? = null,
    val status: String = "active",
    @SerialName("seniority_order")
    val seniorityOrder: Int? = null,
    @SerialName("profile_data")
    val profileData: JsonObject = JsonObject(emptyMap()),
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null
)

@Serializable
data class StaffWritePayload(
    @SerialName("staff_id")
    val staffId: String,
    val name: String,
    val email: String? = null,
    val designation: String? = null,
    val department: String? = null,
    val status: String,
    @SerialName("seniority_order")
    val seniorityOrder: Int? = null,
    @SerialName("profile_data")
    val profileData: JsonObject
)

@Serializable
data class FacultyStudentAssignmentDto(
    val id: String,
    @SerialName("student_reg_no")
    val studentRegNo: String,
    @SerialName("faculty_id")
    val facultyId: String? = null,
    @SerialName("faculty_user_id")
    val facultyUserId: String? = null,
    @SerialName("faculty_email")
    val facultyEmail: String? = null,
    @SerialName("assignment_type")
    val assignmentType: String,
    val notes: String = "",
    @SerialName("assigned_by")
    val assignedBy: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null
)

@Serializable
data class FacultyStudentAssignmentInsertPayload(
    @SerialName("student_reg_no")
    val studentRegNo: String,
    @SerialName("faculty_id")
    val facultyId: String? = null,
    @SerialName("faculty_user_id")
    val facultyUserId: String? = null,
    @SerialName("faculty_email")
    val facultyEmail: String? = null,
    @SerialName("assignment_type")
    val assignmentType: String,
    val notes: String = "",
    @SerialName("assigned_by")
    val assignedBy: String? = null
)

@Serializable
data class ProfileLookupDto(
    val id: String,
    val email: String
)

/**
 * Lightweight student summary used for Faculty-Student Mapping & Faculty-wise PhD counts.
 */
data class DirectoryStudentRef(
    val regNo: String,
    val name: String,
    val studentType: String,
    val programme: String = "",
    val batch: String = "",
    val status: String = "active",
    val supervisor: String = "",
    val coSupervisor: String = "",
    val supervisorId: String = "",
    val coSupervisorId: String = "",
    val academicFacultyId: String = ""
) {
    val normalizedCategory: String
        get() {
            val raw = studentType.trim().uppercase()
            if (raw == "PHD" || raw == "PH.D" || raw == "PH.D.") return "PhD"
            if (raw == "PG") return "PG"
            if (raw == "UG") return "UG"
            val prog = programme.trim().lowercase()
            if (prog.contains("ph.d") || prog.contains("phd")) return "PhD"
            if (prog.startsWith("m.") || prog.contains("mca") || prog.contains("mba") || prog.contains("m.tech") || prog.contains("m.sc")) {
                return "PG"
            }
            return raw.ifEmpty { "UG" }
        }

    val isPhd: Boolean
        get() = normalizedCategory == "PhD"

    val isPresentPhd: Boolean
        get() = isPhd && PhdScholarStatus.fromWire(status).isPresent

    val isActiveStatus: Boolean
        get() = status.trim().equals("active", ignoreCase = true)

    companion object {
        fun fromStudentDto(dto: StudentRowDto): DirectoryStudentRef {
            val pd = dto.profileData
            val resolvedType = dto.studentType?.takeIf { it.isNotBlank() }
                ?: pd["type"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }.orEmpty()
            val resolvedProg = dto.programme?.takeIf { it.isNotBlank() }
                ?: (pd["courseName"] ?: pd["programme"] ?: pd["course"])?.let {
                    runCatching { it.jsonPrimitive.contentOrNull }.getOrNull()
                }.orEmpty()
            val sup = (pd["racSupervisor"] ?: pd["supervisor"])?.let {
                runCatching { it.jsonPrimitive.contentOrNull }.getOrNull()
            }.orEmpty()
            val coSup = pd["coSupervisor"]?.let {
                runCatching { it.jsonPrimitive.contentOrNull }.getOrNull()
            }.orEmpty()
            val supId = pd["supervisorId"]?.let {
                runCatching { it.jsonPrimitive.contentOrNull }.getOrNull()
            }.orEmpty()
            val coSupId = pd["coSupervisorId"]?.let {
                runCatching { it.jsonPrimitive.contentOrNull }.getOrNull()
            }.orEmpty()
            val acadId = (pd["facultyId"] ?: pd["academicAdvisorId"])?.let {
                runCatching { it.jsonPrimitive.contentOrNull }.getOrNull()
            }.orEmpty()
            return DirectoryStudentRef(
                regNo = dto.regNo,
                name = dto.name.ifBlank {
                    pd["name"]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }.orEmpty()
                },
                studentType = resolvedType,
                programme = resolvedProg,
                batch = dto.batch.orEmpty(),
                status = dto.status,
                supervisor = sup,
                coSupervisor = coSup,
                supervisorId = supId,
                coSupervisorId = coSupId,
                academicFacultyId = acadId
            )
        }
    }
}

data class FacultyStudentAssignmentRecord(
    val id: String,
    val studentRegNo: String,
    val facultyId: String = "",
    val facultyUserId: String = "",
    val facultyEmail: String = "",
    val assignmentType: AssignmentType,
    val notes: String = "",
    val assignedBy: String = "",
    val createdAt: String = "",
    val updatedAt: String = ""
) {
    companion object {
        fun fromDto(dto: FacultyStudentAssignmentDto): FacultyStudentAssignmentRecord =
            FacultyStudentAssignmentRecord(
                id = dto.id,
                studentRegNo = dto.studentRegNo,
                facultyId = dto.facultyId.orEmpty(),
                facultyUserId = dto.facultyUserId.orEmpty(),
                facultyEmail = dto.facultyEmail.orEmpty(),
                assignmentType = AssignmentType.fromWire(dto.assignmentType),
                notes = dto.notes,
                assignedBy = dto.assignedBy.orEmpty(),
                createdAt = dto.createdAt.orEmpty(),
                updatedAt = dto.updatedAt.orEmpty()
            )
    }
}

/**
 * Faculty profile preserving Supabase columns + web/Excel `profile_data` fields.
 */
data class FacultyRecord(
    val facultyId: String,
    val tNo: String = "",
    val srNo: String = "",
    val name: String,
    val designation: String = "",
    val department: String = "",
    val facultyType: String = "CSE",
    val qualification: String = "",
    val specialization: String = "",
    val officeDetails: String = "",
    val email: String = "",
    val mobile: String = "",
    val joiningDate: String = "",
    val photo: String = "",
    val status: DirectoryStatus = DirectoryStatus.ACTIVE,
    val seniorityOrder: Int? = null,
    val createdAt: String = "",
    val documents: List<PersonDocumentRef> = emptyList(),
    val rawProfileData: JsonObject = JsonObject(emptyMap())
) {
    val effectiveDepartment: String
        get() = department.ifBlank { facultyType }

    val initials: String
        get() = computeInitials(name)

    fun toWritePayload(): FacultyWritePayload {
        val cleanId = facultyId.trim()
        val cleanName = name.trim()
        val cleanType = facultyType.trim().ifEmpty { "CSE" }
        val cleanDept = department.trim().ifEmpty { cleanType }

        val mergedMap = rawProfileData.toMutableMap()
        mergedMap["facultyId"] = JsonPrimitive(cleanId)
        mergedMap["name"] = JsonPrimitive(cleanName)
        mergedMap["faculty_type"] = JsonPrimitive(cleanType)
        mergedMap["department"] = JsonPrimitive(cleanDept)
        mergedMap["status"] = JsonPrimitive(status.wireValue)

        putOrRemove(mergedMap, "tNo", tNo.trim())
        putOrRemove(mergedMap, "srNo", srNo.trim())
        putOrRemove(mergedMap, "designation", designation.trim())
        putOrRemove(mergedMap, "qualification", qualification.trim())
        putOrRemove(mergedMap, "specialization", specialization.trim())
        putOrRemove(mergedMap, "officeDetails", officeDetails.trim())
        putOrRemove(mergedMap, "email", email.trim())
        putOrRemove(mergedMap, "mobile", mobile.trim())
        putOrRemove(mergedMap, "joiningDate", joiningDate.trim())
        putOrRemove(mergedMap, "photo", photo.trim())
        val resolvedOrder = seniorityOrder?.takeIf { it > 0 }
        if (resolvedOrder != null) {
            mergedMap["seniorityOrder"] = JsonPrimitive(resolvedOrder)
        } else {
            mergedMap.remove("seniorityOrder")
        }

        return FacultyWritePayload(
            facultyId = cleanId,
            name = cleanName,
            email = email.trim().ifEmpty { null },
            designation = designation.trim().ifEmpty { null },
            department = cleanDept.ifEmpty { null },
            status = status.wireValue,
            seniorityOrder = resolvedOrder,
            profileData = JsonObject(mergedMap)
        )
    }

    companion object {
        fun fromDto(dto: FacultyRowDto): FacultyRecord {
            val pd = dto.profileData
            val dept = dto.department?.takeIf { it.isNotBlank() } ?: pd.str("department").orEmpty()
            val rawType = pd.str("faculty_type")
            val resolvedType = when {
                !rawType.isNullOrBlank() -> rawType
                dept.contains("math", ignoreCase = true) -> "Mathematics"
                else -> "CSE"
            }
            val resolvedOrder = dto.seniorityOrder?.takeIf { it > 0 }
                ?: pd["seniorityOrder"]?.jsonPrimitive?.intOrNull?.takeIf { it > 0 }
                ?: pd.str("tNo")?.trim()?.toIntOrNull()?.takeIf { it > 0 }
            return FacultyRecord(
                facultyId = dto.facultyId,
                tNo = pd.str("tNo").orEmpty(),
                srNo = pd.str("srNo").orEmpty(),
                name = dto.name.ifBlank { pd.str("name").orEmpty() },
                designation = dto.designation?.takeIf { it.isNotBlank() } ?: pd.str("designation").orEmpty(),
                department = dept.ifBlank { resolvedType },
                facultyType = resolvedType,
                qualification = pd.str("qualification").orEmpty(),
                specialization = pd.str("specialization").orEmpty(),
                officeDetails = pd.str("officeDetails").orEmpty(),
                email = dto.email?.takeIf { it.isNotBlank() } ?: pd.str("email").orEmpty(),
                mobile = pd.str("mobile").orEmpty(),
                joiningDate = pd.str("joiningDate").orEmpty(),
                photo = pd.str("photo").orEmpty(),
                status = DirectoryStatus.fromWire(dto.status.ifBlank { pd.str("status") }),
                seniorityOrder = resolvedOrder,
                createdAt = dto.createdAt.orEmpty(),
                documents = parseDocuments(pd["documents"] as? JsonArray),
                rawProfileData = pd
            )
        }
    }
}

/**
 * Staff profile preserving Supabase columns + web/Excel `profile_data` fields.
 */
data class StaffRecord(
    val staffId: String,
    val srNo: String = "",
    val name: String,
    val designation: String = "",
    val department: String = "",
    val email: String = "",
    val mobile: String = "",
    val joiningDate: String = "",
    val status: DirectoryStatus = DirectoryStatus.ACTIVE,
    val seniorityOrder: Int? = null,
    val createdAt: String = "",
    val documents: List<PersonDocumentRef> = emptyList(),
    val rawProfileData: JsonObject = JsonObject(emptyMap())
) {
    val initials: String
        get() = computeInitials(name)

    fun toWritePayload(): StaffWritePayload {
        val cleanId = staffId.trim()
        val cleanName = name.trim()

        val mergedMap = rawProfileData.toMutableMap()
        mergedMap["staffId"] = JsonPrimitive(cleanId)
        mergedMap["name"] = JsonPrimitive(cleanName)
        mergedMap["status"] = JsonPrimitive(status.wireValue)

        putOrRemove(mergedMap, "srNo", srNo.trim())
        putOrRemove(mergedMap, "designation", designation.trim())
        putOrRemove(mergedMap, "department", department.trim())
        putOrRemove(mergedMap, "email", email.trim())
        putOrRemove(mergedMap, "mobile", mobile.trim())
        putOrRemove(mergedMap, "joiningDate", joiningDate.trim())

        return StaffWritePayload(
            staffId = cleanId,
            name = cleanName,
            email = email.trim().ifEmpty { null },
            designation = designation.trim().ifEmpty { null },
            department = department.trim().ifEmpty { null },
            status = status.wireValue,
            profileData = JsonObject(mergedMap)
        )
    }

    companion object {
        fun fromDto(dto: StaffRowDto): StaffRecord {
            val pd = dto.profileData
            return StaffRecord(
                staffId = dto.staffId,
                srNo = pd.str("srNo").orEmpty(),
                name = dto.name.ifBlank { pd.str("name").orEmpty() },
                designation = dto.designation?.takeIf { it.isNotBlank() } ?: pd.str("designation").orEmpty(),
                department = dto.department?.takeIf { it.isNotBlank() } ?: pd.str("department").orEmpty(),
                email = dto.email?.takeIf { it.isNotBlank() } ?: pd.str("email").orEmpty(),
                mobile = pd.str("mobile").orEmpty(),
                joiningDate = pd.str("joiningDate").orEmpty(),
                status = DirectoryStatus.fromWire(dto.status.ifBlank { pd.str("status") }),
                documents = parseDocuments(pd["documents"] as? JsonArray),
                rawProfileData = pd
            )
        }
    }
}

/**
 * Unique student assigned to a faculty member, aggregating all verified assignment types without duplicates.
 */
data class FacultyMappedStudent(
    val student: DirectoryStudentRef,
    val regNo: String,
    val name: String,
    val category: String,
    val programme: String,
    val status: String,
    val isActive: Boolean,
    val assignmentTypes: List<AssignmentType>
)

/**
 * Aggregated unique student & UG/PG/PhD counts per faculty member.
 */
data class FacultyStudentSummary(
    val researchSupervisorAssignments: List<FacultyStudentAssignmentRecord> = emptyList(),
    val coSupervisorAssignments: List<FacultyStudentAssignmentRecord> = emptyList(),
    val academicAssignments: List<FacultyStudentAssignmentRecord> = emptyList(),
    val mappedStudents: List<FacultyMappedStudent> = emptyList(),
    val assignedPhdScholarsCount: Int = 0,
    val assignedUgStudentsCount: Int = 0,
    val assignedPgStudentsCount: Int = 0
) {
    val totalUniqueStudentsCount: Int
        get() = mappedStudents.size

    val totalExplicitAssignments: Int
        get() = researchSupervisorAssignments.size +
            coSupervisorAssignments.size +
            academicAssignments.size
}

data class FacultyFilterCriteria(
    val searchQuery: String = "",
    val designationFilter: String = "",
    val departmentFilter: String = "",
    val facultyTypeFilter: String = "",
    val statusFilter: DirectoryStatus? = null
) {
    val hasActiveFilters: Boolean
        get() = searchQuery.isNotBlank() ||
            designationFilter.isNotBlank() ||
            departmentFilter.isNotBlank() ||
            facultyTypeFilter.isNotBlank() ||
            statusFilter != null
}

data class StaffFilterCriteria(
    val searchQuery: String = "",
    val statusFilter: DirectoryStatus? = null
) {
    val hasActiveFilters: Boolean
        get() = searchQuery.isNotBlank() || statusFilter != null
}

object FacultyStaffProcessor {

    /**
     * Seniority weight matching `ysaicds-vault/js/ui.js` (`getDesignationWeight`).
     */
    fun designationWeight(designation: String): Int {
        val d = designation.trim().lowercase()
        if (d.contains("head") || d.contains("dean") || d.contains("director")) return 1
        if (d.contains("professor")) {
            if (d.contains("associate")) return 3
            if (d.contains("assistant")) return 4
            return 2
        }
        if (d.contains("lecturer")) return 5
        if (d.contains("associate")) return 6
        return 10
    }

    fun effectiveSeniorityRank(faculty: FacultyRecord): Int =
        faculty.seniorityOrder?.takeIf { it > 0 }
            ?: faculty.tNo.trim().toIntOrNull()?.takeIf { it > 0 }
            ?: Int.MAX_VALUE

    /**
     * Strict uploaded Excel seniority ordering (`seniority_order` / `T. No`), falling back ONLY
     * to creation timestamp when numeric seniority is absent — never alphabetical or designation-based.
     */
    fun sortFacultyBySeniority(list: List<FacultyRecord>): List<FacultyRecord> =
        list.sortedWith(
            compareBy<FacultyRecord> { effectiveSeniorityRank(it) }
                .thenBy { it.createdAt.ifBlank { "9999-12-31T23:59:59Z" } }
        )

    fun sortStaff(list: List<StaffRecord>): List<StaffRecord> =
        list.sortedWith(
            compareBy<StaffRecord> { it.srNo.trim().toIntOrNull() ?: Int.MAX_VALUE }
                .thenBy { it.name.lowercase() }
        )

    fun filterFaculty(
        list: List<FacultyRecord>,
        criteria: FacultyFilterCriteria
    ): List<FacultyRecord> {
        val q = criteria.searchQuery.trim().lowercase()
        return sortFacultyBySeniority(
            list.filter { f ->
                val matchesSearch = q.isEmpty() ||
                    f.name.lowercase().contains(q) ||
                    f.facultyId.lowercase().contains(q) ||
                    f.email.lowercase().contains(q) ||
                    f.specialization.lowercase().contains(q) ||
                    f.designation.lowercase().contains(q)

                val matchesDes = criteria.designationFilter.isBlank() ||
                    f.designation.equals(criteria.designationFilter, ignoreCase = true)

                val matchesDept = criteria.departmentFilter.isBlank() ||
                    f.effectiveDepartment.equals(criteria.departmentFilter, ignoreCase = true)

                val matchesType = criteria.facultyTypeFilter.isBlank() ||
                    f.facultyType.equals(criteria.facultyTypeFilter, ignoreCase = true)

                val matchesStatus = criteria.statusFilter == null || f.status == criteria.statusFilter

                matchesSearch && matchesDes && matchesDept && matchesType && matchesStatus
            }
        )
    }

    fun filterStaff(
        list: List<StaffRecord>,
        criteria: StaffFilterCriteria
    ): List<StaffRecord> {
        val q = criteria.searchQuery.trim().lowercase()
        return sortStaff(
            list.filter { s ->
                val matchesSearch = q.isEmpty() ||
                    s.name.lowercase().contains(q) ||
                    s.staffId.lowercase().contains(q) ||
                    s.designation.lowercase().contains(q) ||
                    s.email.lowercase().contains(q)
                val matchesStatus = criteria.statusFilter == null || s.status == criteria.statusFilter
                matchesSearch && matchesStatus
            }
        )
    }

    fun distinctDesignations(list: List<FacultyRecord>): List<String> =
        list.map { it.designation.trim() }.filter { it.isNotEmpty() }.distinct().sorted()

    fun distinctDepartments(list: List<FacultyRecord>): List<String> =
        list.map { it.effectiveDepartment.trim() }.filter { it.isNotEmpty() }.distinct().sorted()

    fun distinctFacultyTypes(list: List<FacultyRecord>): List<String> =
        (listOf("CSE", "Mathematics") + list.map { it.facultyType.trim() })
            .filter { it.isNotEmpty() }
            .distinct()
            .sorted()

    fun assignmentsForFaculty(
        faculty: FacultyRecord,
        allAssignments: List<FacultyStudentAssignmentRecord>
    ): List<FacultyStudentAssignmentRecord> {
        val cleanId = faculty.facultyId.trim()
        val cleanEmail = faculty.email.trim().lowercase()
        return allAssignments.filter { a ->
            (cleanId.isNotEmpty() && a.facultyId.trim().equals(cleanId, ignoreCase = true)) ||
                (cleanEmail.isNotEmpty() && a.facultyEmail.trim().equals(cleanEmail, ignoreCase = true))
        }
    }

    /**
     * Combines explicit `faculty_student_assignments` with verified student ID / PhD scholar supervisor mappings
     * (matching unambiguously by verified ID, email, or unique canonical full name and deduplicating per `reg_no`)
     * so every faculty member displays accurate Total, PhD, UG, and PG counts and deduplicated student lists.
     */
    fun summarizeFacultyStudents(
        faculty: FacultyRecord,
        allAssignments: List<FacultyStudentAssignmentRecord>,
        students: List<DirectoryStudentRef>,
        allFaculty: List<FacultyRecord> = emptyList()
    ): FacultyStudentSummary {
        val facIdLower = faculty.facultyId.trim().lowercase()
        val facEmailLower = faculty.email.trim().lowercase()
        val facAssignments = assignmentsForFaculty(faculty, allAssignments)
        val studentsByRegNo = students.associateBy { it.regNo.trim().lowercase() }

        val canonicalCounts = mutableMapOf<String, Int>()
        val sourcePool = if (allFaculty.isEmpty()) listOf(faculty) else allFaculty
        sourcePool.forEach { fac ->
            val canon = normalizePersonNameForMatch(fac.name)
            if (canon.isNotEmpty()) {
                canonicalCounts[canon] = (canonicalCounts[canon] ?: 0) + 1
            }
        }
        val normalizedFacName = normalizePersonNameForMatch(faculty.name)
        val isUniqueFacName = normalizedFacName.isNotEmpty() && (canonicalCounts[normalizedFacName] == 1)

        val resSup = facAssignments.filter { it.assignmentType == AssignmentType.RESEARCH_SUPERVISOR }
        val coSup = facAssignments.filter { it.assignmentType == AssignmentType.CO_SUPERVISOR }
        val acad = facAssignments.filter { it.assignmentType == AssignmentType.ACADEMIC_ASSIGNMENT }

        val typesByReg = linkedMapOf<String, MutableSet<AssignmentType>>()
        val resolvedStudentByReg = mutableMapOf<String, DirectoryStudentRef>()

        fun addMapping(student: DirectoryStudentRef, type: AssignmentType) {
            val key = student.regNo.trim().lowercase()
            if (key.isEmpty()) return
            resolvedStudentByReg.putIfAbsent(key, student)
            typesByReg.getOrPut(key) { linkedSetOf() }.add(type)
        }

        facAssignments.forEach { a ->
            val key = a.studentRegNo.trim().lowercase()
            val st = studentsByRegNo[key] ?: DirectoryStudentRef(
                regNo = a.studentRegNo.trim(),
                name = a.studentRegNo.trim(),
                studentType = "UG"
            )
            addMapping(st, a.assignmentType)
        }

        students.forEach { st ->
            val matchedSupById = facIdLower.isNotEmpty() && st.supervisorId.trim().equals(facIdLower, ignoreCase = true)
            val matchedCoById = facIdLower.isNotEmpty() && st.coSupervisorId.trim().equals(facIdLower, ignoreCase = true)
            val matchedAcadById = facIdLower.isNotEmpty() && st.academicFacultyId.trim().equals(facIdLower, ignoreCase = true)

            var matchedSup = matchedSupById
            var matchedCoSup = matchedCoById

            if (st.isPhd) {
                val supRaw = st.supervisor.trim()
                if (!matchedSup && supRaw.isNotEmpty()) {
                    matchedSup = (facIdLower.isNotEmpty() && supRaw.equals(facIdLower, ignoreCase = true)) ||
                        (facEmailLower.isNotEmpty() && supRaw.equals(facEmailLower, ignoreCase = true)) ||
                        (isUniqueFacName && normalizePersonNameForMatch(supRaw) == normalizedFacName)
                }

                val coRaw = st.coSupervisor.trim()
                if (!matchedCoSup && coRaw.isNotEmpty()) {
                    matchedCoSup = (facIdLower.isNotEmpty() && coRaw.equals(facIdLower, ignoreCase = true)) ||
                        (facEmailLower.isNotEmpty() && coRaw.equals(facEmailLower, ignoreCase = true)) ||
                        (isUniqueFacName && normalizePersonNameForMatch(coRaw) == normalizedFacName)
                }
            }

            if (matchedSup) addMapping(st, AssignmentType.RESEARCH_SUPERVISOR)
            if (matchedCoSup) addMapping(st, AssignmentType.CO_SUPERVISOR)
            if (matchedAcadById) addMapping(st, AssignmentType.ACADEMIC_ASSIGNMENT)
        }

        val typeWeight = mapOf(
            AssignmentType.RESEARCH_SUPERVISOR to 1,
            AssignmentType.CO_SUPERVISOR to 2,
            AssignmentType.ACADEMIC_ASSIGNMENT to 3
        )
        val catWeight = mapOf("PhD" to 1, "PG" to 2, "UG" to 3)

        val mappedStudents = resolvedStudentByReg.entries.map { (regKey, st) ->
            val types = typesByReg[regKey].orEmpty().sortedBy { typeWeight[it] ?: 9 }
            val cat = st.normalizedCategory
            FacultyMappedStudent(
                student = st,
                regNo = st.regNo,
                name = st.name.ifBlank { st.regNo },
                category = cat,
                programme = st.programme.ifBlank { cat },
                status = st.status.ifBlank { "active" },
                isActive = st.isActiveStatus,
                assignmentTypes = types
            )
        }.sortedWith(
            compareBy<FacultyMappedStudent> { catWeight[it.category] ?: 9 }
                .thenBy { it.name.lowercase() }
        )

        return FacultyStudentSummary(
            researchSupervisorAssignments = resSup,
            coSupervisorAssignments = coSup,
            academicAssignments = acad,
            mappedStudents = mappedStudents,
            assignedPhdScholarsCount = mappedStudents.count { it.category == "PhD" },
            assignedUgStudentsCount = mappedStudents.count { it.category == "UG" },
            assignedPgStudentsCount = mappedStudents.count { it.category == "PG" }
        )
    }

    /**
     * Normalizes academic titles (`Prof.`, `Dr.`, punctuation) when matching supervisor text to Faculty names,
     * mirroring `normalizePersonNameForMatch` in `ysaicds-vault/js/db.js`.
     */
    fun normalizePersonNameForMatch(rawName: String?): String {
        val cleaned = rawName.orEmpty()
            .lowercase()
            .replace(Regex("\\b(prof|professor|dr|mr|mrs|ms|er|hod|hos)\\.?\\b"), " ")
            .replace(Regex("[().]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return cleaned
    }

    fun matchesFacultyOwner(faculty: FacultyRecord, session: UserSession, assignments: List<FacultyStudentAssignmentRecord>): Boolean {
        val facId = faculty.facultyId.trim()
        val linkedId = session.linkedFacultyId.trim().ifEmpty { session.employeeId.trim() }
        if (facId.isNotEmpty() && linkedId.isNotEmpty() && facId.equals(linkedId, ignoreCase = true)) {
            return true
        }

        val sessionEmail = session.email.trim().lowercase()
        val facEmail = faculty.email.trim().lowercase()
        if (sessionEmail.isNotEmpty() && facEmail == sessionEmail) return true

        val assignedToUser = assignments.any { a ->
            val emailMatch = sessionEmail.isNotEmpty() && a.facultyEmail.trim().equals(sessionEmail, ignoreCase = true)
            val uidMatch = a.facultyUserId.isNotBlank() && a.facultyUserId == session.userId
            (emailMatch || uidMatch) &&
                a.facultyId.isNotBlank() &&
                a.facultyId.equals(faculty.facultyId, ignoreCase = true)
        }
        return assignedToUser
    }

    private fun parseSortableDate(raw: String): Long {
        val clean = raw.trim()
        if (clean.isEmpty()) return Long.MAX_VALUE
        // Supports yyyy-MM-dd or dd.MM.yyyy
        val isoParts = Regex("^(\\d{4})-(\\d{2})-(\\d{2})$").find(clean)
        if (isoParts != null) {
            val (y, m, d) = isoParts.destructured
            return "$y$m$d".toLongOrNull() ?: Long.MAX_VALUE
        }
        val dotParts = Regex("^(\\d{1,2})[./-](\\d{1,2})[./-](\\d{4})$").find(clean)
        if (dotParts != null) {
            val (d, m, y) = dotParts.destructured
            return "${y.padStart(4, '0')}${m.padStart(2, '0')}${d.padStart(2, '0')}".toLongOrNull() ?: Long.MAX_VALUE
        }
        return Long.MAX_VALUE
    }
}

private fun putOrRemove(target: MutableMap<String, JsonElement>, key: String, value: String) {
    if (value.isNotEmpty()) {
        target[key] = JsonPrimitive(value)
    } else {
        target.remove(key)
    }
}

private fun JsonObject.str(key: String): String? {
    val el = this[key] ?: return null
    return runCatching { el.jsonPrimitive.contentOrNull }.getOrNull()?.trim()
}

private fun parseDocuments(array: JsonArray?): List<PersonDocumentRef> {
    if (array == null) return emptyList()
    return array.mapIndexedNotNull { idx, el ->
        val obj = el as? JsonObject ?: return@mapIndexedNotNull null
        val id = runCatching { obj["id"]?.jsonPrimitive?.longOrNull }.getOrNull() ?: idx.toLong()
        val name = obj.str("name").orEmpty().ifBlank { "Document_${idx + 1}" }
        val date = obj.str("date").orEmpty()
        val fileRef = obj.str("file").orEmpty().ifBlank { obj.str("fileBase64").orEmpty() }
        if (fileRef.isBlank() && name.isBlank()) return@mapIndexedNotNull null
        PersonDocumentRef(id = id, name = name, date = date, fileRef = fileRef)
    }
}

private fun computeInitials(name: String): String {
    val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
    if (parts.isEmpty()) return "?"
    if (parts.size == 1) return parts.first().take(2).uppercase()
    return "${parts.first().first().uppercaseChar()}${parts.last().first().uppercaseChar()}"
}
