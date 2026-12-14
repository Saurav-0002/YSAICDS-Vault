package edu.shoolini.ysaicds.vault.data.repository

import edu.shoolini.ysaicds.vault.core.model.ActivityLogInsertPayload
import edu.shoolini.ysaicds.vault.core.model.StudentCategory
import edu.shoolini.ysaicds.vault.core.model.StudentRecord
import edu.shoolini.ysaicds.vault.core.model.StudentRowDto
import edu.shoolini.ysaicds.vault.core.model.StudentStatus
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.core.supabase.SupabaseClientProvider
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.PostgrestUpdate
import java.io.IOException
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

sealed interface StudentListResult {
    data class Success(val students: List<StudentRecord>) : StudentListResult
    data class Unauthorized(val message: String) : StudentListResult
    data class Error(val isNetwork: Boolean, val message: String) : StudentListResult
}

sealed interface StudentMutationResult {
    data class Success(val student: StudentRecord) : StudentMutationResult
    data class Unauthorized(val message: String) : StudentMutationResult
    data class Error(val isNetwork: Boolean, val message: String) : StudentMutationResult
}

sealed interface StudentDeleteResult {
    data object Success : StudentDeleteResult
    data class Unauthorized(val message: String) : StudentDeleteResult
    data class Error(val isNetwork: Boolean, val message: String) : StudentDeleteResult
}

interface StudentRepository {
    suspend fun getStudents(category: StudentCategory, session: UserSession): StudentListResult
    suspend fun createStudent(student: StudentRecord, session: UserSession): StudentMutationResult
    suspend fun updateStudent(student: StudentRecord, session: UserSession): StudentMutationResult
    suspend fun updateStudentStatus(
        student: StudentRecord,
        newStatus: StudentStatus,
        session: UserSession
    ): StudentMutationResult
    suspend fun deleteStudent(
        regNo: String,
        category: StudentCategory,
        session: UserSession
    ): StudentDeleteResult
}

/**
 * Manages UG & PG student records in the existing Supabase `public.students` table
 * under active RLS policies.
 */
class SupabaseStudentRepository(
    private val supabase: SupabaseClient = SupabaseClientProvider.client
) : StudentRepository {

    override suspend fun getStudents(
        category: StudentCategory,
        session: UserSession
    ): StudentListResult {
        return try {
            val rows = supabase.from("students")
                .select {
                    filter {
                        eq("student_type", category.wireValue)
                    }
                }
                .decodeList<StudentRowDto>()

            val records = rows.mapNotNull { StudentRecord.fromDto(it) }
                .sortedBy { it.regNo.lowercase() }
            StudentListResult.Success(records)
        } catch (e: RestException) {
            if (isAuthFailure(e)) {
                StudentListResult.Unauthorized("Your session is no longer authorized. Please sign in again.")
            } else {
                StudentListResult.Error(
                    isNetwork = false,
                    message = "Unable to load ${category.displayLabel}: ${e.message ?: "Database error"}"
                )
            }
        } catch (e: Exception) {
            val net = isNetworkException(e)
            StudentListResult.Error(
                isNetwork = net,
                message = if (net) {
                    "Network error while loading ${category.displayLabel}. Check your connection and retry."
                } else {
                    "Failed to load ${category.displayLabel}: ${e.message ?: "Unexpected error"}"
                }
            )
        }
    }

    override suspend fun createStudent(
        student: StudentRecord,
        session: UserSession
    ): StudentMutationResult {
        if (!session.role.canEditStudents) {
            return StudentMutationResult.Error(
                isNetwork = false,
                message = "Access denied: Only Super Admin and Department Admin can add students."
            )
        }

        val cleanRegNo = student.regNo.trim()
        return try {
            val existing = supabase.from("students")
                .select {
                    filter {
                        eq("reg_no", cleanRegNo)
                    }
                }
                .decodeSingleOrNull<StudentRowDto>()

            if (existing != null) {
                return StudentMutationResult.Error(
                    isNetwork = false,
                    message = "Registration Number '$cleanRegNo' already exists."
                )
            }

            val inserted = supabase.from("students")
                .insert(student.toWritePayload()) {
                    select()
                }
                .decodeSingle<StudentRowDto>()

            val record = StudentRecord.fromDto(inserted) ?: student
            writeAuditLogBestEffort(
                session = session,
                action = "CREATE_STUDENT",
                details = "Created ${record.type.wireValue} student profile: ${record.name} (${record.regNo})"
            )
            StudentMutationResult.Success(record)
        } catch (e: RestException) {
            mapMutationRestError(e, "create student")
        } catch (e: Exception) {
            mapMutationException(e, "create student")
        }
    }

    override suspend fun updateStudent(
        student: StudentRecord,
        session: UserSession
    ): StudentMutationResult {
        if (!session.role.canEditStudents) {
            return StudentMutationResult.Error(
                isNetwork = false,
                message = "Access denied: Only Super Admin and Department Admin can edit students."
            )
        }

        return try {
            val payload = student.toWritePayload()
            val updated = supabase.from("students")
                .update(
                    {
                        setOptionalString("roll_no", payload.rollNo)
                        set("name", payload.name)
                        setOptionalString("programme", payload.programme)
                        setOptionalString("semester", payload.semester)
                        setOptionalString("batch", payload.batch)
                        setOptionalString("mobile", payload.mobile)
                        setOptionalString("email", payload.email)
                        setOptionalString("admission_date", payload.admissionDate)
                        set("status", payload.status)
                        set("profile_data", payload.profileData)
                    }
                ) {
                    filter {
                        eq("reg_no", payload.regNo)
                    }
                    select()
                }
                .decodeSingleOrNull<StudentRowDto>()

            if (updated == null) {
                return StudentMutationResult.Error(
                    isNetwork = false,
                    message = "Student record '${payload.regNo}' was not found or cannot be modified."
                )
            }

            val record = StudentRecord.fromDto(updated) ?: student
            writeAuditLogBestEffort(
                session = session,
                action = "EDIT_STUDENT",
                details = "Updated ${record.type.wireValue} student profile: ${record.name} (${record.regNo})"
            )
            StudentMutationResult.Success(record)
        } catch (e: RestException) {
            mapMutationRestError(e, "update student")
        } catch (e: Exception) {
            mapMutationException(e, "update student")
        }
    }

    override suspend fun updateStudentStatus(
        student: StudentRecord,
        newStatus: StudentStatus,
        session: UserSession
    ): StudentMutationResult {
        if (!session.role.canEditStudents) {
            return StudentMutationResult.Error(
                isNetwork = false,
                message = "Access denied: Only Super Admin and Department Admin can change student status."
            )
        }

        val updatedProfileData = buildJsonObject {
            student.rawProfileData.forEach { (k, v) -> put(k, v) }
            put("status", JsonPrimitive(newStatus.wireValue))
        }

        return try {
            val updated = supabase.from("students")
                .update(
                    {
                        set("status", newStatus.wireValue)
                        set("profile_data", updatedProfileData)
                    }
                ) {
                    filter {
                        eq("reg_no", student.regNo)
                    }
                    select()
                }
                .decodeSingleOrNull<StudentRowDto>()

            if (updated == null) {
                return StudentMutationResult.Error(
                    isNetwork = false,
                    message = "Student record '${student.regNo}' was not found or cannot be modified."
                )
            }

            val record = StudentRecord.fromDto(updated) ?: student.copy(status = newStatus)
            writeAuditLogBestEffort(
                session = session,
                action = "UPDATE_STUDENT_STATUS",
                details = "Changed status of ${record.name} (${record.regNo}) to ${newStatus.wireValue}"
            )
            StudentMutationResult.Success(record)
        } catch (e: RestException) {
            mapMutationRestError(e, "update student status")
        } catch (e: Exception) {
            mapMutationException(e, "update student status")
        }
    }

    override suspend fun deleteStudent(
        regNo: String,
        category: StudentCategory,
        session: UserSession
    ): StudentDeleteResult {
        if (!session.role.canEditStudents) {
            return StudentDeleteResult.Error(
                isNetwork = false,
                message = "Access denied: Only Super Admin and Department Admin can delete students."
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
                action = "DELETE_STUDENT",
                details = "Deleted ${category.wireValue} student profile: $regNo"
            )
            StudentDeleteResult.Success
        } catch (e: RestException) {
            if (isAuthFailure(e)) {
                StudentDeleteResult.Unauthorized("Your session is no longer authorized. Please sign in again.")
            } else {
                StudentDeleteResult.Error(
                    isNetwork = false,
                    message = "Unable to delete student '$regNo': ${e.message ?: "Access denied"}"
                )
            }
        } catch (e: Exception) {
            val net = isNetworkException(e)
            StudentDeleteResult.Error(
                isNetwork = net,
                message = if (net) {
                    "Network error while deleting student. Check your connection and retry."
                } else {
                    "Failed to delete student: ${e.message ?: "Unexpected error"}"
                }
            )
        }
    }

    private suspend fun writeAuditLogBestEffort(
        session: UserSession,
        action: String,
        details: String
    ) {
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

    private fun mapMutationRestError(e: RestException, verb: String): StudentMutationResult {
        return if (e.statusCode == 401 || e.message.orEmpty().contains("jwt", ignoreCase = true)) {
            StudentMutationResult.Unauthorized("Your session is no longer authorized. Please sign in again.")
        } else if (e.statusCode == 409) {
            StudentMutationResult.Error(
                isNetwork = false,
                message = "Duplicate Registration Number or constraint conflict."
            )
        } else {
            StudentMutationResult.Error(
                isNetwork = false,
                message = "Unable to $verb: ${e.message ?: "Permission denied or validation error"}"
            )
        }
    }

    private fun mapMutationException(e: Exception, verb: String): StudentMutationResult {
        val net = isNetworkException(e)
        return StudentMutationResult.Error(
            isNetwork = net,
            message = if (net) {
                "Network error while trying to $verb. Check your connection and retry."
            } else {
                "Failed to $verb: ${e.message ?: "Unexpected error"}"
            }
        )
    }

    private fun PostgrestUpdate.setOptionalString(column: String, value: String?) {
        if (value == null) setToNull(column) else set(column, value)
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
