package edu.shoolini.ysaicds.vault.data.repository

import edu.shoolini.ysaicds.vault.core.model.ActivityLogInsertPayload
import edu.shoolini.ysaicds.vault.core.model.AppRole
import edu.shoolini.ysaicds.vault.core.model.AssignmentType
import edu.shoolini.ysaicds.vault.core.model.DirectoryStatus
import edu.shoolini.ysaicds.vault.core.model.DirectoryStudentRef
import edu.shoolini.ysaicds.vault.core.model.FacultyRecord
import edu.shoolini.ysaicds.vault.core.model.FacultyRowDto
import edu.shoolini.ysaicds.vault.core.model.FacultyStaffProcessor
import edu.shoolini.ysaicds.vault.core.model.FacultyStudentAssignmentDto
import edu.shoolini.ysaicds.vault.core.model.FacultyStudentAssignmentInsertPayload
import edu.shoolini.ysaicds.vault.core.model.FacultyStudentAssignmentRecord
import edu.shoolini.ysaicds.vault.core.model.ProfileLookupDto
import edu.shoolini.ysaicds.vault.core.model.StaffRecord
import edu.shoolini.ysaicds.vault.core.model.StaffRowDto
import edu.shoolini.ysaicds.vault.core.model.StudentRowDto
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.core.supabase.SupabaseClientProvider
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

sealed interface FacultyLoadResult {
    data class Success(
        val faculty: List<FacultyRecord>,
        val assignments: List<FacultyStudentAssignmentRecord>,
        val students: List<DirectoryStudentRef>,
        val isFacultyScoped: Boolean
    ) : FacultyLoadResult
    data class Unauthorized(val message: String) : FacultyLoadResult
    data class Error(val isNetwork: Boolean, val message: String) : FacultyLoadResult
}

sealed interface FacultyMutationResult {
    data class Success(val faculty: FacultyRecord) : FacultyMutationResult
    data class Unauthorized(val message: String) : FacultyMutationResult
    data class Error(val isNetwork: Boolean, val message: String) : FacultyMutationResult
}

sealed interface AssignmentMutationResult {
    data class Success(val assignment: FacultyStudentAssignmentRecord) : AssignmentMutationResult
    data class Unauthorized(val message: String) : AssignmentMutationResult
    data class Error(val isNetwork: Boolean, val message: String) : AssignmentMutationResult
}

sealed interface StaffLoadResult {
    data class Success(val staff: List<StaffRecord>) : StaffLoadResult
    data class Unauthorized(val message: String) : StaffLoadResult
    data class Error(val isNetwork: Boolean, val message: String) : StaffLoadResult
}

sealed interface StaffMutationResult {
    data class Success(val staff: StaffRecord) : StaffMutationResult
    data class Unauthorized(val message: String) : StaffMutationResult
    data class Error(val isNetwork: Boolean, val message: String) : StaffMutationResult
}

sealed interface DirectoryDeleteResult {
    data object Success : DirectoryDeleteResult
    data class Unauthorized(val message: String) : DirectoryDeleteResult
    data class Error(val isNetwork: Boolean, val message: String) : DirectoryDeleteResult
}

sealed interface DirectoryBytesResult {
    data class Success(val fileName: String, val bytes: ByteArray) : DirectoryBytesResult
    data class Unauthorized(val message: String) : DirectoryBytesResult
    data class Error(val isNetwork: Boolean, val message: String) : DirectoryBytesResult
}

interface FacultyStaffRepository {
    suspend fun loadFacultyData(session: UserSession): FacultyLoadResult
    suspend fun createFaculty(
        record: FacultyRecord,
        photoFileName: String? = null,
        photoBytes: ByteArray? = null,
        session: UserSession
    ): FacultyMutationResult
    suspend fun updateFaculty(
        record: FacultyRecord,
        photoFileName: String? = null,
        photoBytes: ByteArray? = null,
        session: UserSession
    ): FacultyMutationResult
    suspend fun updateFacultyStatus(
        record: FacultyRecord,
        newStatus: DirectoryStatus,
        session: UserSession
    ): FacultyMutationResult
    suspend fun uploadFacultyDocument(
        record: FacultyRecord,
        displayName: String,
        fileName: String,
        fileBytes: ByteArray,
        session: UserSession
    ): FacultyMutationResult
    suspend fun deleteFaculty(facultyId: String, session: UserSession): DirectoryDeleteResult

    suspend fun saveFacultyStudentAssignment(
        studentRegNo: String,
        faculty: FacultyRecord,
        assignmentType: AssignmentType,
        facultyEmailOverride: String,
        notes: String,
        session: UserSession
    ): AssignmentMutationResult
    suspend fun deleteFacultyStudentAssignment(
        assignmentId: String,
        facultyName: String,
        session: UserSession
    ): DirectoryDeleteResult

    suspend fun loadStaffDirectory(session: UserSession): StaffLoadResult
    suspend fun createStaff(record: StaffRecord, session: UserSession): StaffMutationResult
    suspend fun updateStaff(record: StaffRecord, session: UserSession): StaffMutationResult
    suspend fun updateStaffStatus(
        record: StaffRecord,
        newStatus: DirectoryStatus,
        session: UserSession
    ): StaffMutationResult
    suspend fun uploadStaffDocument(
        record: StaffRecord,
        displayName: String,
        fileName: String,
        fileBytes: ByteArray,
        session: UserSession
    ): StaffMutationResult
    suspend fun deleteStaff(staffId: String, session: UserSession): DirectoryDeleteResult

    suspend fun downloadStorageBytes(fileName: String, fileRefOrBase64: String): DirectoryBytesResult
}

/**
 * Supabase-backed repository for `public.faculty`, `public.staff`, `public.faculty_student_assignments`,
 * and private bucket `ysaicds-vault-documents`.
 */
class SupabaseFacultyStaffRepository(
    private val supabase: SupabaseClient = SupabaseClientProvider.client,
    private val bucketName: String = SupabaseClientProvider.storageBucketName
) : FacultyStaffRepository {

    override suspend fun loadFacultyData(session: UserSession): FacultyLoadResult {
        return try {
            coroutineScope {
                val facultyDeferred = async {
                    supabase.from("faculty")
                        .select {
                            order("seniority_order", Order.ASCENDING, nullsFirst = false)
                            order("created_at", Order.ASCENDING)
                        }
                        .decodeList<FacultyRowDto>()
                        .map { FacultyRecord.fromDto(it) }
                }
                val assignmentsDeferred = async {
                    supabase.from("faculty_student_assignments")
                        .select()
                        .decodeList<FacultyStudentAssignmentDto>()
                        .map { FacultyStudentAssignmentRecord.fromDto(it) }
                }
                val studentsDeferred = async {
                    supabase.from("students")
                        .select(
                            Columns.list(
                                "reg_no",
                                "name",
                                "student_type",
                                "programme",
                                "batch",
                                "status",
                                "profile_data"
                            )
                        )
                        .decodeList<StudentRowDto>()
                        .map { DirectoryStudentRef.fromStudentDto(it) }
                }

                val allFaculty = FacultyStaffProcessor.sortFacultyBySeniority(facultyDeferred.await())
                val assignments = assignmentsDeferred.await()
                val rawStudents = studentsDeferred.await()

                if (session.role == AppRole.FACULTY) {
                    val ownFaculty = allFaculty.filter {
                        FacultyStaffProcessor.matchesFacultyOwner(it, session, assignments)
                    }
                    val assignedRegNos = assignments
                        .map { it.studentRegNo.trim().lowercase() }
                        .filter { it.isNotEmpty() }
                        .toSet()
                    val scopedStudents = rawStudents.filter {
                        assignedRegNos.contains(it.regNo.trim().lowercase())
                    }
                    FacultyLoadResult.Success(
                        faculty = ownFaculty,
                        assignments = assignments,
                        students = scopedStudents,
                        isFacultyScoped = true
                    )
                } else {
                    FacultyLoadResult.Success(
                        faculty = allFaculty,
                        assignments = assignments,
                        students = rawStudents,
                        isFacultyScoped = false
                    )
                }
            }
        } catch (e: RestException) {
            if (isAuthFailure(e)) {
                FacultyLoadResult.Unauthorized("Your session is no longer authorized. Please sign in again.")
            } else {
                FacultyLoadResult.Error(
                    isNetwork = false,
                    message = "Unable to load Faculty Directory: ${e.message ?: "Database error"}"
                )
            }
        } catch (e: Exception) {
            val net = isNetworkException(e)
            FacultyLoadResult.Error(
                isNetwork = net,
                message = if (net) {
                    "Network error while loading Faculty Directory. Check your connection and retry."
                } else {
                    "Failed to load Faculty Directory: ${e.message ?: "Unexpected error"}"
                }
            )
        }
    }

    override suspend fun createFaculty(
        record: FacultyRecord,
        photoFileName: String?,
        photoBytes: ByteArray?,
        session: UserSession
    ): FacultyMutationResult {
        if (!session.canAddFaculty) {
            return FacultyMutationResult.Error(
                isNetwork = false,
                message = "Access denied: Your account does not have permission to create faculty profiles."
            )
        }
        val cleanId = record.facultyId.trim()
        return try {
            val existing = supabase.from("faculty")
                .select {
                    filter { eq("faculty_id", cleanId) }
                }
                .decodeSingleOrNull<FacultyRowDto>()

            if (existing != null) {
                return FacultyMutationResult.Error(
                    isNetwork = false,
                    message = "Faculty ID '$cleanId' already exists."
                )
            }

            val updatedRecord = if (photoBytes != null && photoBytes.isNotEmpty()) {
                val photoRef = uploadStorageObject(
                    objectPath = buildPhotoPath(cleanId, photoFileName),
                    bytes = photoBytes
                )
                record.copy(photo = photoRef)
            } else {
                record
            }

            val inserted = supabase.from("faculty")
                .insert(updatedRecord.toWritePayload()) { select() }
                .decodeSingle<FacultyRowDto>()

            val saved = FacultyRecord.fromDto(inserted)
            writeAuditLogBestEffort(
                session = session,
                action = "CREATE_FACULTY_MEMBER",
                details = "Created Faculty: ${saved.name} (${saved.facultyId})"
            )
            FacultyMutationResult.Success(saved)
        } catch (e: RestException) {
            mapFacultyRestError(e, "create faculty profile")
        } catch (e: Exception) {
            mapFacultyException(e, "create faculty profile")
        }
    }

    override suspend fun updateFaculty(
        record: FacultyRecord,
        photoFileName: String?,
        photoBytes: ByteArray?,
        session: UserSession
    ): FacultyMutationResult {
        if (!session.canEditFaculty) {
            return FacultyMutationResult.Error(
                isNetwork = false,
                message = "Access denied: Your account does not have permission to update faculty profiles."
            )
        }
        return try {
            val withPhoto = if (photoBytes != null && photoBytes.isNotEmpty()) {
                val photoRef = uploadStorageObject(
                    objectPath = buildPhotoPath(record.facultyId, photoFileName),
                    bytes = photoBytes
                )
                record.copy(photo = photoRef)
            } else {
                record
            }
            persistFacultyUpdate(
                record = withPhoto,
                auditAction = "EDIT_FACULTY_MEMBER",
                auditDetails = "Modified Faculty: ${withPhoto.name} (${withPhoto.facultyId})",
                session = session
            )
        } catch (e: RestException) {
            mapFacultyRestError(e, "update faculty profile")
        } catch (e: Exception) {
            mapFacultyException(e, "update faculty profile")
        }
    }

    override suspend fun updateFacultyStatus(
        record: FacultyRecord,
        newStatus: DirectoryStatus,
        session: UserSession
    ): FacultyMutationResult {
        if (!session.canEditFaculty) {
            return FacultyMutationResult.Error(
                isNetwork = false,
                message = "Access denied: Your account does not have permission to update faculty status."
            )
        }
        val updated = record.copy(status = newStatus)
        return persistFacultyUpdate(
            record = updated,
            auditAction = "FACULTY_STATUS_UPDATE",
            auditDetails = "Updated Faculty ${record.facultyId} status to ${newStatus.displayLabel}",
            session = session
        )
    }

    override suspend fun uploadFacultyDocument(
        record: FacultyRecord,
        displayName: String,
        fileName: String,
        fileBytes: ByteArray,
        session: UserSession
    ): FacultyMutationResult {
        if (!session.canUploadFacultyDocs && !session.canEditFaculty) {
            return FacultyMutationResult.Error(
                isNetwork = false,
                message = "Access denied: Your account does not have permission to upload faculty credentials."
            )
        }
        return try {
            val safeId = sanitizeSegment(record.facultyId, "faculty")
            val safeFile = sanitizeSegment(fileName, "document.pdf")
            val ts = System.currentTimeMillis()
            val storageRef = uploadStorageObject(
                objectPath = "faculty/$safeId/doc_${ts}_$safeFile",
                bytes = fileBytes
            )
            val nowIso = Instant.now().toString()
            val currentDocs = (record.rawProfileData["documents"] as? JsonArray)?.toList().orEmpty()
            val nextDocs = buildJsonArray {
                currentDocs.forEach { add(it) }
                add(
                    buildJsonObject {
                        put("id", JsonPrimitive(ts))
                        put("name", JsonPrimitive(displayName.trim().ifEmpty { fileName }))
                        put("date", JsonPrimitive(nowIso))
                        put("file", JsonPrimitive(storageRef))
                    }
                )
            }
            val mergedProfileMap = record.rawProfileData.toMutableMap()
            mergedProfileMap["documents"] = nextDocs
            val updated = record.copy(rawProfileData = JsonObject(mergedProfileMap))
            persistFacultyUpdate(
                record = updated,
                auditAction = "UPLOAD_FACULTY_DOC",
                auditDetails = "Uploaded document ${displayName.trim()} for Faculty: ${record.name}",
                session = session
            )
        } catch (e: RestException) {
            mapFacultyRestError(e, "upload faculty document")
        } catch (e: Exception) {
            mapFacultyException(e, "upload faculty document")
        }
    }

    override suspend fun deleteFaculty(facultyId: String, session: UserSession): DirectoryDeleteResult {
        if (!session.canDeleteFaculty) {
            return DirectoryDeleteResult.Error(
                isNetwork = false,
                message = "Access denied: Your account does not have permission to delete faculty profiles."
            )
        }
        return try {
            supabase.from("faculty")
                .delete {
                    filter { eq("faculty_id", facultyId.trim()) }
                }
            writeAuditLogBestEffort(
                session = session,
                action = "DELETE_FACULTY",
                details = "Deleted Faculty ID: $facultyId"
            )
            DirectoryDeleteResult.Success
        } catch (e: RestException) {
            mapDeleteRestError(e, "faculty profile '$facultyId'")
        } catch (e: Exception) {
            mapDeleteException(e, "faculty profile '$facultyId'")
        }
    }

    override suspend fun saveFacultyStudentAssignment(
        studentRegNo: String,
        faculty: FacultyRecord,
        assignmentType: AssignmentType,
        facultyEmailOverride: String,
        notes: String,
        session: UserSession
    ): AssignmentMutationResult {
        if (!session.canEditFaculty) {
            return AssignmentMutationResult.Error(
                isNetwork = false,
                message = "Access denied: Your account does not have permission to manage faculty-student mappings."
            )
        }
        val cleanRegNo = studentRegNo.trim()
        if (cleanRegNo.isEmpty()) {
            return AssignmentMutationResult.Error(
                isNetwork = false,
                message = "Student Registration Number is required for assignment."
            )
        }

        val resolvedEmail = facultyEmailOverride.trim()
            .ifEmpty { faculty.email.trim() }
            .lowercase()
            .ifEmpty { null }

        return try {
            val resolvedUserId = if (resolvedEmail != null) {
                runCatching {
                    supabase.from("profiles")
                        .select(Columns.list("id", "email")) {
                            filter { eq("email", resolvedEmail) }
                        }
                        .decodeSingleOrNull<ProfileLookupDto>()
                        ?.id
                }.getOrNull()
            } else {
                null
            }

            val existing = supabase.from("faculty_student_assignments")
                .select {
                    filter { eq("student_reg_no", cleanRegNo) }
                }
                .decodeList<FacultyStudentAssignmentDto>()

            val duplicate = existing.firstOrNull { row ->
                row.assignmentType.equals(assignmentType.wireValue, ignoreCase = true) &&
                    (
                        row.facultyId?.equals(faculty.facultyId, ignoreCase = true) == true ||
                            (resolvedEmail != null && row.facultyEmail?.equals(resolvedEmail, ignoreCase = true) == true)
                        )
            }

            val savedDto = if (duplicate != null) {
                supabase.from("faculty_student_assignments")
                    .update(
                        {
                            val nextUid = resolvedUserId ?: duplicate.facultyUserId
                            if (nextUid == null) setToNull("faculty_user_id") else set("faculty_user_id", nextUid)
                            val nextEmail = resolvedEmail ?: duplicate.facultyEmail
                            if (nextEmail == null) setToNull("faculty_email") else set("faculty_email", nextEmail)
                            set("notes", notes.trim().ifEmpty { duplicate.notes })
                        }
                    ) {
                        filter { eq("id", duplicate.id) }
                        select()
                    }
                    .decodeSingle<FacultyStudentAssignmentDto>()
            } else {
                supabase.from("faculty_student_assignments")
                    .insert(
                        FacultyStudentAssignmentInsertPayload(
                            studentRegNo = cleanRegNo,
                            facultyId = faculty.facultyId.trim().ifEmpty { null },
                            facultyUserId = resolvedUserId,
                            facultyEmail = resolvedEmail,
                            assignmentType = assignmentType.wireValue,
                            notes = notes.trim(),
                            assignedBy = session.userId.ifBlank { null }
                        )
                    ) { select() }
                    .decodeSingle<FacultyStudentAssignmentDto>()
            }

            writeAuditLogBestEffort(
                session = session,
                action = "FACULTY_STUDENT_ASSIGN",
                details = "Assigned $cleanRegNo to ${faculty.name} (${assignmentType.displayLabel})"
            )
            AssignmentMutationResult.Success(FacultyStudentAssignmentRecord.fromDto(savedDto))
        } catch (e: RestException) {
            if (isAuthFailure(e)) {
                AssignmentMutationResult.Unauthorized("Your session is no longer authorized. Please sign in again.")
            } else {
                AssignmentMutationResult.Error(
                    isNetwork = false,
                    message = "Unable to save assignment: ${e.message ?: "Constraint or permission error"}"
                )
            }
        } catch (e: Exception) {
            val net = isNetworkException(e)
            AssignmentMutationResult.Error(
                isNetwork = net,
                message = if (net) {
                    "Network error while saving faculty-student assignment."
                } else {
                    "Failed to save assignment: ${e.message ?: "Unexpected error"}"
                }
            )
        }
    }

    override suspend fun deleteFacultyStudentAssignment(
        assignmentId: String,
        facultyName: String,
        session: UserSession
    ): DirectoryDeleteResult {
        if (!session.canEditFaculty) {
            return DirectoryDeleteResult.Error(
                isNetwork = false,
                message = "Access denied: Your account does not have permission to remove student assignments."
            )
        }
        return try {
            supabase.from("faculty_student_assignments")
                .delete {
                    filter { eq("id", assignmentId) }
                }
            writeAuditLogBestEffort(
                session = session,
                action = "FACULTY_STUDENT_UNASSIGN",
                details = "Removed student assignment $assignmentId from $facultyName"
            )
            DirectoryDeleteResult.Success
        } catch (e: RestException) {
            mapDeleteRestError(e, "student assignment")
        } catch (e: Exception) {
            mapDeleteException(e, "student assignment")
        }
    }

    override suspend fun loadStaffDirectory(session: UserSession): StaffLoadResult {
        return try {
            val rows = supabase.from("staff")
                .select()
                .decodeList<StaffRowDto>()
                .map { StaffRecord.fromDto(it) }
                .let { FacultyStaffProcessor.sortStaff(it) }
            StaffLoadResult.Success(rows)
        } catch (e: RestException) {
            if (isAuthFailure(e)) {
                StaffLoadResult.Unauthorized("Your session is no longer authorized. Please sign in again.")
            } else {
                StaffLoadResult.Error(
                    isNetwork = false,
                    message = "Unable to load Staff Directory: ${e.message ?: "Database error"}"
                )
            }
        } catch (e: Exception) {
            val net = isNetworkException(e)
            StaffLoadResult.Error(
                isNetwork = net,
                message = if (net) {
                    "Network error while loading Staff Directory. Check your connection and retry."
                } else {
                    "Failed to load Staff Directory: ${e.message ?: "Unexpected error"}"
                }
            )
        }
    }

    override suspend fun createStaff(record: StaffRecord, session: UserSession): StaffMutationResult {
        if (!session.canAddStaff) {
            return StaffMutationResult.Error(
                isNetwork = false,
                message = "Access denied: Your account does not have permission to add staff members."
            )
        }
        val cleanId = record.staffId.trim()
        return try {
            val existing = supabase.from("staff")
                .select {
                    filter { eq("staff_id", cleanId) }
                }
                .decodeSingleOrNull<StaffRowDto>()
            if (existing != null) {
                return StaffMutationResult.Error(
                    isNetwork = false,
                    message = "SU Code / Staff ID '$cleanId' already exists."
                )
            }

            val inserted = supabase.from("staff")
                .insert(record.toWritePayload()) { select() }
                .decodeSingle<StaffRowDto>()
            val saved = StaffRecord.fromDto(inserted)
            writeAuditLogBestEffort(
                session = session,
                action = "CREATE_STAFF_MEMBER",
                details = "Created Staff: ${saved.name} (${saved.staffId})"
            )
            StaffMutationResult.Success(saved)
        } catch (e: RestException) {
            mapStaffRestError(e, "create staff profile")
        } catch (e: Exception) {
            mapStaffException(e, "create staff profile")
        }
    }

    override suspend fun updateStaff(record: StaffRecord, session: UserSession): StaffMutationResult {
        if (!session.canEditStaff) {
            return StaffMutationResult.Error(
                isNetwork = false,
                message = "Access denied: Your account does not have permission to edit staff profiles."
            )
        }
        return persistStaffUpdate(
            record = record,
            auditAction = "EDIT_STAFF_MEMBER",
            auditDetails = "Modified Staff: ${record.name} (${record.staffId})",
            session = session
        )
    }

    override suspend fun updateStaffStatus(
        record: StaffRecord,
        newStatus: DirectoryStatus,
        session: UserSession
    ): StaffMutationResult {
        if (!session.canEditStaff) {
            return StaffMutationResult.Error(
                isNetwork = false,
                message = "Access denied: Your account does not have permission to update staff status."
            )
        }
        return persistStaffUpdate(
            record = record.copy(status = newStatus),
            auditAction = "STAFF_STATUS_UPDATE",
            auditDetails = "Updated Staff ${record.staffId} status to ${newStatus.displayLabel}",
            session = session
        )
    }

    override suspend fun uploadStaffDocument(
        record: StaffRecord,
        displayName: String,
        fileName: String,
        fileBytes: ByteArray,
        session: UserSession
    ): StaffMutationResult {
        if (!session.canEditStaff && !session.canUploadVaultDocs) {
            return StaffMutationResult.Error(
                isNetwork = false,
                message = "Access denied: Your account does not have permission to upload staff credentials."
            )
        }
        return try {
            val safeId = sanitizeSegment(record.staffId, "staff")
            val safeFile = sanitizeSegment(fileName, "document.pdf")
            val ts = System.currentTimeMillis()
            val storageRef = uploadStorageObject(
                objectPath = "staff/$safeId/doc_${ts}_$safeFile",
                bytes = fileBytes
            )
            val nowIso = Instant.now().toString()
            val currentDocs = (record.rawProfileData["documents"] as? JsonArray)?.toList().orEmpty()
            val nextDocs = buildJsonArray {
                currentDocs.forEach { add(it) }
                add(
                    buildJsonObject {
                        put("id", JsonPrimitive(ts))
                        put("name", JsonPrimitive(displayName.trim().ifEmpty { fileName }))
                        put("date", JsonPrimitive(nowIso))
                        put("file", JsonPrimitive(storageRef))
                    }
                )
            }
            val mergedProfileMap = record.rawProfileData.toMutableMap()
            mergedProfileMap["documents"] = nextDocs
            persistStaffUpdate(
                record = record.copy(rawProfileData = JsonObject(mergedProfileMap)),
                auditAction = "UPLOAD_STAFF_DOC",
                auditDetails = "Uploaded document ${displayName.trim()} for Staff: ${record.name}",
                session = session
            )
        } catch (e: RestException) {
            mapStaffRestError(e, "upload staff document")
        } catch (e: Exception) {
            mapStaffException(e, "upload staff document")
        }
    }

    override suspend fun deleteStaff(staffId: String, session: UserSession): DirectoryDeleteResult {
        if (!session.canDeleteStaff) {
            return DirectoryDeleteResult.Error(
                isNetwork = false,
                message = "Access denied: Your account does not have permission to delete staff profiles."
            )
        }
        return try {
            supabase.from("staff")
                .delete {
                    filter { eq("staff_id", staffId.trim()) }
                }
            writeAuditLogBestEffort(
                session = session,
                action = "DELETE_STAFF",
                details = "Deleted Staff ID: $staffId"
            )
            DirectoryDeleteResult.Success
        } catch (e: RestException) {
            mapDeleteRestError(e, "staff profile '$staffId'")
        } catch (e: Exception) {
            mapDeleteException(e, "staff profile '$staffId'")
        }
    }

    override suspend fun downloadStorageBytes(
        fileName: String,
        fileRefOrBase64: String
    ): DirectoryBytesResult {
        return try {
            val trimmed = fileRefOrBase64.trim()
            val prefix = "sb://$bucketName/"
            val bytes = when {
                trimmed.startsWith(prefix) -> {
                    val objectPath = trimmed.removePrefix(prefix)
                    supabase.storage.from(bucketName).downloadAuthenticated(objectPath)
                }
                trimmed.startsWith("data:") -> {
                    val b64 = trimmed.substringAfter("base64,", "")
                    android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
                }
                trimmed.startsWith("JVBERi") || trimmed.startsWith("iVBORw0KGgo") || trimmed.startsWith("/9j/") -> {
                    android.util.Base64.decode(trimmed, android.util.Base64.DEFAULT)
                }
                else -> {
                    supabase.storage.from(bucketName).downloadAuthenticated(trimmed.trimStart('/'))
                }
            }
            DirectoryBytesResult.Success(fileName = fileName, bytes = bytes)
        } catch (e: RestException) {
            if (isAuthFailure(e)) {
                DirectoryBytesResult.Unauthorized("Your session is no longer authorized to download this file.")
            } else {
                DirectoryBytesResult.Error(
                    isNetwork = false,
                    message = "Unable to access file: ${e.message ?: "Storage access denied"}"
                )
            }
        } catch (e: Exception) {
            val net = isNetworkException(e)
            DirectoryBytesResult.Error(
                isNetwork = net,
                message = if (net) {
                    "Network error while downloading file from Vault Storage."
                } else {
                    "Failed to open file: ${e.message ?: "Unsupported format"}"
                }
            )
        }
    }

    private suspend fun persistFacultyUpdate(
        record: FacultyRecord,
        auditAction: String,
        auditDetails: String,
        session: UserSession
    ): FacultyMutationResult {
        return try {
            val payload = record.toWritePayload()
            val updated = supabase.from("faculty")
                .update(
                    {
                        set("name", payload.name)
                        if (payload.email == null) setToNull("email") else set("email", payload.email)
                        if (payload.designation == null) setToNull("designation") else set("designation", payload.designation)
                        if (payload.department == null) setToNull("department") else set("department", payload.department)
                        set("status", payload.status)
                        set("profile_data", payload.profileData)
                    }
                ) {
                    filter { eq("faculty_id", payload.facultyId) }
                    select()
                }
                .decodeSingleOrNull<FacultyRowDto>()

            if (updated == null) {
                return FacultyMutationResult.Error(
                    isNetwork = false,
                    message = "Faculty '${payload.facultyId}' was not found or cannot be modified."
                )
            }
            val saved = FacultyRecord.fromDto(updated)
            writeAuditLogBestEffort(session, auditAction, auditDetails)
            FacultyMutationResult.Success(saved)
        } catch (e: RestException) {
            mapFacultyRestError(e, "update faculty profile")
        } catch (e: Exception) {
            mapFacultyException(e, "update faculty profile")
        }
    }

    private suspend fun persistStaffUpdate(
        record: StaffRecord,
        auditAction: String,
        auditDetails: String,
        session: UserSession
    ): StaffMutationResult {
        return try {
            val payload = record.toWritePayload()
            val updated = supabase.from("staff")
                .update(
                    {
                        set("name", payload.name)
                        if (payload.email == null) setToNull("email") else set("email", payload.email)
                        if (payload.designation == null) setToNull("designation") else set("designation", payload.designation)
                        if (payload.department == null) setToNull("department") else set("department", payload.department)
                        set("status", payload.status)
                        set("profile_data", payload.profileData)
                    }
                ) {
                    filter { eq("staff_id", payload.staffId) }
                    select()
                }
                .decodeSingleOrNull<StaffRowDto>()

            if (updated == null) {
                return StaffMutationResult.Error(
                    isNetwork = false,
                    message = "Staff '${payload.staffId}' was not found or cannot be modified."
                )
            }
            val saved = StaffRecord.fromDto(updated)
            writeAuditLogBestEffort(session, auditAction, auditDetails)
            StaffMutationResult.Success(saved)
        } catch (e: RestException) {
            mapStaffRestError(e, "update staff profile")
        } catch (e: Exception) {
            mapStaffException(e, "update staff profile")
        }
    }

    private suspend fun uploadStorageObject(objectPath: String, bytes: ByteArray): String {
        supabase.storage.from(bucketName).upload(objectPath, bytes) {
            upsert = true
        }
        return "sb://$bucketName/$objectPath"
    }

    private fun buildPhotoPath(facultyId: String, fileName: String?): String {
        val safeId = sanitizeSegment(facultyId, "faculty")
        val ext = fileName?.substringAfterLast('.', "")
            ?.lowercase()
            ?.takeIf { it in setOf("jpg", "jpeg", "png", "webp") }
            ?: "jpg"
        return "faculty/$safeId/photo_${System.currentTimeMillis()}.$ext"
    }

    private fun sanitizeSegment(name: String, fallback: String): String {
        val cleaned = name.trim()
            .replace(Regex("[^a-zA-Z0-9._-]+"), "_")
            .trim('_')
        return cleaned.ifEmpty { fallback }
    }

    private suspend fun writeAuditLogBestEffort(session: UserSession, action: String, details: String) {
        runCatching {
            supabase.from("activity_logs").insert(
                ActivityLogInsertPayload(
                    userId = session.userId,
                    username = session.email,
                    userName = session.displayName,
                    action = action,
                    details = details
                )
            )
        }
    }

    private fun mapFacultyRestError(e: RestException, verb: String): FacultyMutationResult =
        if (isAuthFailure(e)) {
            FacultyMutationResult.Unauthorized("Your session is no longer authorized. Please sign in again.")
        } else {
            FacultyMutationResult.Error(
                isNetwork = false,
                message = "Unable to $verb: ${e.message ?: "Permission denied or validation error"}"
            )
        }

    private fun mapFacultyException(e: Exception, verb: String): FacultyMutationResult {
        val net = isNetworkException(e)
        return FacultyMutationResult.Error(
            isNetwork = net,
            message = if (net) "Network error while trying to $verb." else "Failed to $verb: ${e.message ?: "Unexpected error"}"
        )
    }

    private fun mapStaffRestError(e: RestException, verb: String): StaffMutationResult =
        if (isAuthFailure(e)) {
            StaffMutationResult.Unauthorized("Your session is no longer authorized. Please sign in again.")
        } else {
            StaffMutationResult.Error(
                isNetwork = false,
                message = "Unable to $verb: ${e.message ?: "Permission denied or validation error"}"
            )
        }

    private fun mapStaffException(e: Exception, verb: String): StaffMutationResult {
        val net = isNetworkException(e)
        return StaffMutationResult.Error(
            isNetwork = net,
            message = if (net) "Network error while trying to $verb." else "Failed to $verb: ${e.message ?: "Unexpected error"}"
        )
    }

    private fun mapDeleteRestError(e: RestException, label: String): DirectoryDeleteResult =
        if (isAuthFailure(e)) {
            DirectoryDeleteResult.Unauthorized("Your session is no longer authorized. Please sign in again.")
        } else {
            DirectoryDeleteResult.Error(
                isNetwork = false,
                message = "Unable to delete $label: ${e.message ?: "Access denied"}"
            )
        }

    private fun mapDeleteException(e: Exception, label: String): DirectoryDeleteResult {
        val net = isNetworkException(e)
        return DirectoryDeleteResult.Error(
            isNetwork = net,
            message = if (net) "Network error while deleting $label." else "Failed to delete $label: ${e.message}"
        )
    }

    private fun isAuthFailure(e: RestException): Boolean =
        e.statusCode == 401 || e.statusCode == 403 || e.message.orEmpty().contains("jwt", ignoreCase = true)

    private fun isNetworkException(throwable: Throwable): Boolean {
        var current: Throwable? = throwable
        while (current != null) {
            if (current is IOException) return true
            val msg = current.message.orEmpty().lowercase()
            if (msg.contains("unable to resolve host") ||
                msg.contains("failed to connect") ||
                msg.contains("timeout") ||
                msg.contains("network") ||
                msg.contains("connection reset")
            ) {
                return true
            }
            current = current.cause
        }
        return false
    }
}
