package edu.shoolini.ysaicds.vault.data.repository

import edu.shoolini.ysaicds.vault.core.model.ActivityLogInsertPayload
import edu.shoolini.ysaicds.vault.core.model.AppRole
import edu.shoolini.ysaicds.vault.core.model.AssignmentType
import edu.shoolini.ysaicds.vault.core.model.FacultyRowDto
import edu.shoolini.ysaicds.vault.core.model.FacultyStaffProcessor
import edu.shoolini.ysaicds.vault.core.model.FacultyStudentAssignmentDto
import edu.shoolini.ysaicds.vault.core.model.FacultyStudentAssignmentInsertPayload
import edu.shoolini.ysaicds.vault.core.model.PhdFacultyOptionDto
import edu.shoolini.ysaicds.vault.core.model.PhdFacultySupervisorOption
import edu.shoolini.ysaicds.vault.core.model.PhdScholarProcessor
import edu.shoolini.ysaicds.vault.core.model.PhdScholarRecord
import edu.shoolini.ysaicds.vault.core.model.PhdScholarStatus
import edu.shoolini.ysaicds.vault.core.model.PhdVaultCategory
import edu.shoolini.ysaicds.vault.core.model.StudentRowDto
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.core.supabase.SupabaseClientProvider
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.from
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
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

sealed interface PhdListResult {
    data class Success(
        val scholars: List<PhdScholarRecord>,
        val facultyOptions: List<PhdFacultySupervisorOption>
    ) : PhdListResult
    data class Unauthorized(val message: String) : PhdListResult
    data class Error(val isNetwork: Boolean, val message: String) : PhdListResult
}

sealed interface PhdMutationResult {
    data class Success(val scholar: PhdScholarRecord) : PhdMutationResult
    data class Unauthorized(val message: String) : PhdMutationResult
    data class Error(val isNetwork: Boolean, val message: String) : PhdMutationResult
}

sealed interface PhdDeleteResult {
    data object Success : PhdDeleteResult
    data class Unauthorized(val message: String) : PhdDeleteResult
    data class Error(val isNetwork: Boolean, val message: String) : PhdDeleteResult
}

sealed interface PhdDocumentBytesResult {
    data class Success(val fileName: String, val bytes: ByteArray) : PhdDocumentBytesResult
    data class Unauthorized(val message: String) : PhdDocumentBytesResult
    data class Error(val isNetwork: Boolean, val message: String) : PhdDocumentBytesResult
}

interface PhdRepository {
    suspend fun getPhdScholars(session: UserSession): PhdListResult
    suspend fun createScholar(scholar: PhdScholarRecord, session: UserSession): PhdMutationResult
    suspend fun updateScholar(scholar: PhdScholarRecord, session: UserSession): PhdMutationResult
    suspend fun updateScholarStatus(
        scholar: PhdScholarRecord,
        newStatus: PhdScholarStatus,
        reason: String,
        exitYear: String,
        session: UserSession
    ): PhdMutationResult
    suspend fun toggleSemesterProgress(
        scholar: PhdScholarRecord,
        semester: String,
        submitted: Boolean,
        remarks: String,
        session: UserSession
    ): PhdMutationResult
    suspend fun uploadVaultDocument(
        scholar: PhdScholarRecord,
        category: PhdVaultCategory,
        fileName: String,
        fileBytes: ByteArray,
        semesterNumber: Int?,
        session: UserSession
    ): PhdMutationResult
    suspend fun downloadDocumentBytes(
        fileName: String,
        fileRefOrBase64: String
    ): PhdDocumentBytesResult
    suspend fun deleteScholar(regNo: String, session: UserSession): PhdDeleteResult
}

/**
 * Manages PhD Scholars, RGC details, semester progress reports, semester marks,
 * and private Supabase Storage Vault documents (`ysaicds-vault-documents`) using existing tables & RLS.
 */
class SupabasePhdRepository(
    private val supabase: SupabaseClient = SupabaseClientProvider.client,
    private val bucketName: String = SupabaseClientProvider.storageBucketName
) : PhdRepository {

    override suspend fun getPhdScholars(session: UserSession): PhdListResult {
        return try {
            coroutineScope {
                val scholarsDeferred = async {
                    supabase.from("students")
                        .select {
                            filter {
                                eq("student_type", "PhD")
                            }
                        }
                        .decodeList<StudentRowDto>()
                }
                val facultyDeferred = async {
                    runCatching {
                        supabase.from("faculty")
                            .select()
                            .decodeList<PhdFacultyOptionDto>()
                            .map { it.toOption() }
                            .filter { it.name.isNotBlank() }
                            .sortedBy { it.name.lowercase() }
                    }.getOrDefault(emptyList())
                }

                val scholars = scholarsDeferred.await()
                    .mapNotNull { PhdScholarRecord.fromDto(it) }
                    .let { PhdScholarProcessor.sortBySeniority(it) }

                PhdListResult.Success(
                    scholars = scholars,
                    facultyOptions = facultyDeferred.await()
                )
            }
        } catch (e: RestException) {
            if (isAuthFailure(e)) {
                PhdListResult.Unauthorized("Your session is no longer authorized. Please sign in again.")
            } else {
                PhdListResult.Error(
                    isNetwork = false,
                    message = "Unable to load PhD Scholars: ${e.message ?: "Database error"}"
                )
            }
        } catch (e: Exception) {
            val net = isNetworkException(e)
            PhdListResult.Error(
                isNetwork = net,
                message = if (net) {
                    "Network error while loading PhD Scholars. Check your connection and retry."
                } else {
                    "Failed to load PhD Scholars: ${e.message ?: "Unexpected error"}"
                }
            )
        }
    }

    override suspend fun createScholar(
        scholar: PhdScholarRecord,
        session: UserSession
    ): PhdMutationResult {
        if (!session.canAddPhd) {
            return PhdMutationResult.Error(
                isNetwork = false,
                message = "Access denied: Your account does not have permission to add PhD scholars."
            )
        }

        val cleanRegNo = scholar.regNo.trim()
        return try {
            val existing = supabase.from("students")
                .select {
                    filter {
                        eq("reg_no", cleanRegNo)
                    }
                }
                .decodeSingleOrNull<StudentRowDto>()

            if (existing != null) {
                return PhdMutationResult.Error(
                    isNetwork = false,
                    message = "Registration Number '$cleanRegNo' already exists."
                )
            }

            val inserted = supabase.from("students")
                .insert(scholar.toWritePayload()) {
                    select()
                }
                .decodeSingle<StudentRowDto>()

            val record = PhdScholarRecord.fromDto(inserted) ?: scholar
            syncSupervisorAssignmentsBestEffort(record, session)
            writeAuditLogBestEffort(
                session = session,
                action = "CREATE_PHD_SCHOLAR",
                details = "Registered PhD scholar: ${record.name} (${record.regNo})"
            )
            PhdMutationResult.Success(record)
        } catch (e: RestException) {
            mapMutationRestError(e, "create PhD scholar")
        } catch (e: Exception) {
            mapMutationException(e, "create PhD scholar")
        }
    }

    override suspend fun updateScholar(
        scholar: PhdScholarRecord,
        session: UserSession
    ): PhdMutationResult {
        if (!session.canEditPhd) {
            return PhdMutationResult.Error(
                isNetwork = false,
                message = "Access denied: Your account does not have permission to edit PhD scholars."
            )
        }

        val result = persistStudentProfileUpdate(
            regNo = scholar.regNo,
            payload = scholar.toWritePayload(),
            fallback = scholar,
            auditAction = "EDIT_PHD_SCHOLAR",
            auditDetails = "Modified PhD profile: ${scholar.name} (${scholar.regNo})",
            session = session
        )
        if (result is PhdMutationResult.Success) {
            syncSupervisorAssignmentsBestEffort(result.scholar, session)
        }
        return result
    }

    override suspend fun updateScholarStatus(
        scholar: PhdScholarRecord,
        newStatus: PhdScholarStatus,
        reason: String,
        exitYear: String,
        session: UserSession
    ): PhdMutationResult {
        if (!session.canEditPhd && !session.canDeletePhd) {
            return PhdMutationResult.Error(
                isNetwork = false,
                message = "Access denied: Your account does not have permission to update PhD scholar status."
            )
        }
        if (newStatus == PhdScholarStatus.ACTIVE && !scholar.status.isPresent && session.role != AppRole.SUPER_ADMIN) {
            return PhdMutationResult.Error(
                isNetwork = false,
                message = "Unauthorized: Only Super Admin can restore archived/past scholars to Active."
            )
        }

        val todayStr = Instant.now().toString().substring(0, 10)
        val updatedScholar = if (newStatus.isPresent) {
            scholar.copy(
                status = PhdScholarStatus.ACTIVE,
                exitYear = "",
                archiveDate = "",
                archivedBy = "",
                archiveReason = ""
            )
        } else {
            scholar.copy(
                status = newStatus,
                exitYear = exitYear.trim().ifBlank { scholar.exitYear },
                archiveDate = scholar.archiveDate.ifBlank { todayStr },
                archivedBy = session.email,
                archiveReason = reason.trim().ifBlank { "Updated to ${newStatus.displayLabel}" }
            )
        }

        return persistStudentProfileUpdate(
            regNo = updatedScholar.regNo,
            payload = updatedScholar.toWritePayload(),
            fallback = updatedScholar,
            auditAction = if (newStatus.isPresent) "RESTORE_PHD_SCHOLAR" else "UPDATE_PHD_STATUS",
            auditDetails = "Updated PhD status for ${updatedScholar.regNo} to ${newStatus.wireValue}",
            session = session
        )
    }

    override suspend fun toggleSemesterProgress(
        scholar: PhdScholarRecord,
        semester: String,
        submitted: Boolean,
        remarks: String,
        session: UserSession
    ): PhdMutationResult {
        if (!session.canEditPhd) {
            return PhdMutationResult.Error(
                isNetwork = false,
                message = "Access denied: Your account does not have permission to update PhD progress reports."
            )
        }

        val nowIso = Instant.now().toString()
        val todayDate = nowIso.substring(0, 10)
        val newStatus = if (submitted) "Submitted" else "Not Submitted"

        val currentArray = (scholar.rawProfileData["progressReports"] as? JsonArray)?.toList().orEmpty()
        var found = false
        val nextArray = buildJsonArray {
            currentArray.forEach { el ->
                val obj = el as? JsonObject
                val rowSem = obj?.get("semester")?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
                if (rowSem == semester) {
                    found = true
                    val rowMap = obj.toMutableMap()
                    rowMap["semester"] = JsonPrimitive(semester)
                    rowMap["status"] = JsonPrimitive(newStatus)
                    if (submitted) {
                        rowMap["submissionDate"] = JsonPrimitive(todayDate)
                    } else {
                        rowMap.remove("submissionDate")
                    }
                    rowMap["remarks"] = JsonPrimitive(remarks.ifBlank { if (submitted) "Submitted" else "Pending report submission" })
                    add(JsonObject(rowMap))
                } else {
                    add(el)
                }
            }
            if (!found) {
                add(
                    buildJsonObject {
                        put("id", JsonPrimitive(System.currentTimeMillis()))
                        put("semester", JsonPrimitive(semester))
                        put("status", JsonPrimitive(newStatus))
                        if (submitted) put("submissionDate", JsonPrimitive(todayDate))
                        put("remarks", JsonPrimitive(remarks.ifBlank { if (submitted) "Submitted" else "Pending report submission" }))
                    }
                )
            }
        }

        val mergedProfile = buildJsonObject {
            scholar.rawProfileData.forEach { (k, v) -> put(k, v) }
            put("progressReports", nextArray)
        }
        val payload = scholar.copy(rawProfileData = mergedProfile).toWritePayload()

        return persistStudentProfileUpdate(
            regNo = scholar.regNo,
            payload = payload,
            fallback = scholar.copy(rawProfileData = mergedProfile),
            auditAction = "UPDATE_PHD_PROGRESS",
            auditDetails = "Marked Semester $semester Progress Report as $newStatus for ${scholar.regNo}",
            session = session
        )
    }

    override suspend fun uploadVaultDocument(
        scholar: PhdScholarRecord,
        category: PhdVaultCategory,
        fileName: String,
        fileBytes: ByteArray,
        semesterNumber: Int?,
        session: UserSession
    ): PhdMutationResult {
        if (!session.canUploadPhdDocs) {
            return PhdMutationResult.Error(
                isNetwork = false,
                message = "Access denied: Your account does not have permission to upload PhD Vault documents."
            )
        }
        if (fileBytes.isEmpty()) {
            return PhdMutationResult.Error(isNetwork = false, message = "Selected file is empty.")
        }

        return try {
            val safeReg = sanitizeSegment(scholar.regNo, "scholar")
            val safeName = sanitizeSegment(fileName, "${category.slotKey}.pdf")
            val objectPath = "students/$safeReg/${category.slotKey}_${System.currentTimeMillis()}_$safeName"

            supabase.storage.from(bucketName).upload(objectPath, fileBytes) {
                upsert = true
            }
            val storageRef = "sb://$bucketName/$objectPath"
            val nowIso = Instant.now().toString()

            val mergedProfile = buildJsonObject {
                scholar.rawProfileData.forEach { (k, v) -> put(k, v) }
                when (category) {
                    PhdVaultCategory.PHD_MARKS_SEMESTER_WISE -> {
                        val sem = semesterNumber ?: 1
                        val currentMarks = (scholar.rawProfileData["phdMarks"] as? JsonArray)?.toList().orEmpty()
                        val filtered = currentMarks.filterNot { el ->
                            val obj = el as? JsonObject ?: return@filterNot false
                            val s = obj["semester"]?.let {
                                runCatching { it.jsonPrimitive.intOrNull ?: it.jsonPrimitive.contentOrNull?.toIntOrNull() }.getOrNull()
                            }
                            s == sem
                        }
                        val nextMarks = buildJsonArray {
                            filtered.forEach { add(it) }
                            add(
                                buildJsonObject {
                                    put("id", JsonPrimitive(System.currentTimeMillis()))
                                    put("semester", JsonPrimitive(sem))
                                    put("name", JsonPrimitive(fileName))
                                    put("fileBase64", JsonPrimitive(storageRef))
                                    put("storagePath", JsonPrimitive(objectPath))
                                    put("uploadDate", JsonPrimitive(nowIso))
                                }
                            )
                        }
                        put("phdMarks", nextMarks)
                    }
                    PhdVaultCategory.OTHER_DOCUMENTS -> {
                        val currentOther = (scholar.rawProfileData["vaultFiles"] as? JsonArray)?.toList().orEmpty()
                        val nextOther = buildJsonArray {
                            currentOther.forEach { add(it) }
                            add(
                                buildJsonObject {
                                    put("name", JsonPrimitive(fileName))
                                    put("fileBase64", JsonPrimitive(storageRef))
                                    put("storagePath", JsonPrimitive(objectPath))
                                    put("uploadDate", JsonPrimitive(nowIso))
                                }
                            )
                        }
                        put("vaultFiles", nextOther)
                    }
                    else -> {
                        val existingVault = scholar.rawProfileData["vault"] as? JsonObject
                        val nextVault = buildJsonObject {
                            existingVault?.forEach { (k, v) -> put(k, v) }
                            put(
                                category.slotKey,
                                buildJsonObject {
                                    put("name", JsonPrimitive(fileName))
                                    put("fileBase64", JsonPrimitive(storageRef))
                                    put("storagePath", JsonPrimitive(objectPath))
                                    put("uploadDate", JsonPrimitive(nowIso))
                                }
                            )
                        }
                        put("vault", nextVault)
                    }
                }
            }

            val payload = scholar.copy(rawProfileData = mergedProfile).toWritePayload()
            persistStudentProfileUpdate(
                regNo = scholar.regNo,
                payload = payload,
                fallback = scholar,
                auditAction = "UPLOAD_PHD_VAULT_DOC",
                auditDetails = "Uploaded ${category.displayTitle} ($fileName) for ${scholar.regNo}",
                session = session
            )
        } catch (e: RestException) {
            mapMutationRestError(e, "upload document")
        } catch (e: Exception) {
            mapMutationException(e, "upload document")
        }
    }

    override suspend fun downloadDocumentBytes(
        fileName: String,
        fileRefOrBase64: String
    ): PhdDocumentBytesResult {
        return try {
            val trimmed = fileRefOrBase64.trim()
            val prefix = "sb://$bucketName/"
            val bytes = when {
                trimmed.startsWith(prefix) -> {
                    val path = trimmed.removePrefix(prefix)
                    supabase.storage.from(bucketName).downloadAuthenticated(path)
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
            PhdDocumentBytesResult.Success(fileName = fileName, bytes = bytes)
        } catch (e: RestException) {
            if (isAuthFailure(e)) {
                PhdDocumentBytesResult.Unauthorized("Your session is no longer authorized to access this document.")
            } else {
                PhdDocumentBytesResult.Error(
                    isNetwork = false,
                    message = "Unable to open document: ${e.message ?: "Access denied"}"
                )
            }
        } catch (e: Exception) {
            val net = isNetworkException(e)
            PhdDocumentBytesResult.Error(
                isNetwork = net,
                message = if (net) {
                    "Network error while downloading document from Vault Storage."
                } else {
                    "Failed to open document: ${e.message ?: "Invalid file format"}"
                }
            )
        }
    }

    override suspend fun deleteScholar(regNo: String, session: UserSession): PhdDeleteResult {
        if (!session.canDeletePhd) {
            return PhdDeleteResult.Error(
                isNetwork = false,
                message = "Access denied: Your account does not have permission to delete PhD scholars."
            )
        }

        return try {
            supabase.from("students")
                .delete {
                    filter {
                        eq("reg_no", regNo)
                    }
                }
            writeAuditLogBestEffort(
                session = session,
                action = "DELETE_PHD_SCHOLAR",
                details = "Permanently deleted PhD profile: $regNo"
            )
            PhdDeleteResult.Success
        } catch (e: RestException) {
            if (isAuthFailure(e)) {
                PhdDeleteResult.Unauthorized("Your session is no longer authorized. Please sign in again.")
            } else {
                PhdDeleteResult.Error(
                    isNetwork = false,
                    message = "Unable to delete scholar '$regNo': ${e.message ?: "Access denied"}"
                )
            }
        } catch (e: Exception) {
            val net = isNetworkException(e)
            PhdDeleteResult.Error(
                isNetwork = net,
                message = if (net) "Network error while deleting scholar." else "Failed to delete scholar: ${e.message}"
            )
        }
    }

    private suspend fun persistStudentProfileUpdate(
        regNo: String,
        payload: edu.shoolini.ysaicds.vault.core.model.StudentWritePayload,
        fallback: PhdScholarRecord,
        auditAction: String,
        auditDetails: String,
        session: UserSession
    ): PhdMutationResult {
        return try {
            val updated = supabase.from("students")
                .update(
                    {
                        set("name", payload.name)
                        if (payload.programme == null) setToNull("programme") else set("programme", payload.programme)
                        if (payload.batch == null) setToNull("batch") else set("batch", payload.batch)
                        if (payload.mobile == null) setToNull("mobile") else set("mobile", payload.mobile)
                        if (payload.email == null) setToNull("email") else set("email", payload.email)
                        if (payload.admissionDate == null) setToNull("admission_date") else set("admission_date", payload.admissionDate)
                        set("status", payload.status)
                        set("profile_data", payload.profileData)
                    }
                ) {
                    filter {
                        eq("reg_no", regNo)
                    }
                    select()
                }
                .decodeSingleOrNull<StudentRowDto>()

            if (updated == null) {
                return PhdMutationResult.Error(
                    isNetwork = false,
                    message = "PhD scholar '$regNo' was not found or cannot be modified."
                )
            }

            val record = PhdScholarRecord.fromDto(updated) ?: fallback
            writeAuditLogBestEffort(session, auditAction, auditDetails)
            PhdMutationResult.Success(record)
        } catch (e: RestException) {
            mapMutationRestError(e, "update PhD scholar")
        } catch (e: Exception) {
            mapMutationException(e, "update PhD scholar")
        }
    }

    private suspend fun syncSupervisorAssignmentsBestEffort(scholar: PhdScholarRecord, session: UserSession) {
        if (!session.canAddPhd && !session.canEditPhd) return
        runCatching {
            val allFaculty = supabase.from("faculty").select().decodeList<FacultyRowDto>()
            if (allFaculty.isEmpty()) return

            val canonicalCounts = mutableMapOf<String, Int>()
            allFaculty.forEach { f ->
                val canon = FacultyStaffProcessor.normalizePersonNameForMatch(f.name)
                if (canon.isNotEmpty()) canonicalCounts[canon] = (canonicalCounts[canon] ?: 0) + 1
            }

            fun matchFaculty(rawNameOrId: String): FacultyRowDto? {
                val raw = rawNameOrId.trim()
                if (raw.isEmpty()) return null
                allFaculty.firstOrNull { it.facultyId.equals(raw, ignoreCase = true) }?.let { return it }
                if (raw.contains("@")) {
                    allFaculty.firstOrNull { !it.email.isNullOrBlank() && it.email.trim().equals(raw, ignoreCase = true) }?.let { return it }
                }
                val target = FacultyStaffProcessor.normalizePersonNameForMatch(raw)
                if (target.isEmpty() || canonicalCounts[target] != 1) return null
                return allFaculty.firstOrNull { FacultyStaffProcessor.normalizePersonNameForMatch(it.name) == target }
            }

            val existing = supabase.from("faculty_student_assignments")
                .select { filter { eq("student_reg_no", scholar.regNo) } }
                .decodeList<FacultyStudentAssignmentDto>()

            suspend fun syncAssignment(fac: FacultyRowDto?, type: AssignmentType, note: String) {
                val sameRoleRows = existing.filter { it.assignmentType.equals(type.wireValue, ignoreCase = true) }
                if (fac == null) {
                    sameRoleRows.filter { it.notes.startsWith("Synced from ") }.forEach { stale ->
                        supabase.from("faculty_student_assignments").delete {
                            filter { eq("id", stale.id) }
                        }
                    }
                    return
                }

                sameRoleRows.filter { !it.facultyId.equals(fac.facultyId, ignoreCase = true) }.forEach { stale ->
                    supabase.from("faculty_student_assignments").delete {
                        filter { eq("id", stale.id) }
                    }
                }

                val alreadyExists = sameRoleRows.any { it.facultyId.equals(fac.facultyId, ignoreCase = true) }
                if (!alreadyExists) {
                    supabase.from("faculty_student_assignments").insert(
                        FacultyStudentAssignmentInsertPayload(
                            studentRegNo = scholar.regNo,
                            facultyId = fac.facultyId,
                            facultyEmail = fac.email?.trim()?.lowercase()?.ifEmpty { null },
                            assignmentType = type.wireValue,
                            notes = note,
                            assignedBy = session.userId.ifBlank { null }
                        )
                    )
                }
            }

            syncAssignment(matchFaculty(scholar.effectiveSupervisor), AssignmentType.RESEARCH_SUPERVISOR, "Synced from PhD supervisor")
            syncAssignment(matchFaculty(scholar.coSupervisor), AssignmentType.CO_SUPERVISOR, "Synced from PhD co-supervisor")
        }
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

    private fun sanitizeSegment(name: String, fallback: String): String {
        val cleaned = name.trim()
            .replace(Regex("[^a-zA-Z0-9._-]+"), "_")
            .trim('_')
        return cleaned.ifEmpty { fallback }
    }

    private fun mapMutationRestError(e: RestException, verb: String): PhdMutationResult {
        return if (isAuthFailure(e)) {
            PhdMutationResult.Unauthorized("Your session is no longer authorized. Please sign in again.")
        } else if (e.statusCode == 409) {
            PhdMutationResult.Error(isNetwork = false, message = "Duplicate Registration Number or constraint conflict.")
        } else {
            PhdMutationResult.Error(
                isNetwork = false,
                message = "Unable to $verb: ${e.message ?: "Permission denied or validation error"}"
            )
        }
    }

    private fun mapMutationException(e: Exception, verb: String): PhdMutationResult {
        val net = isNetworkException(e)
        return PhdMutationResult.Error(
            isNetwork = net,
            message = if (net) "Network error while trying to $verb." else "Failed to $verb: ${e.message ?: "Unexpected error"}"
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
