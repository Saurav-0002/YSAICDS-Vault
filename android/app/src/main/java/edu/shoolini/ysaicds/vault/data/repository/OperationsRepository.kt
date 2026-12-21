package edu.shoolini.ysaicds.vault.data.repository

import edu.shoolini.ysaicds.vault.core.model.ActivityLogInsertPayload
import edu.shoolini.ysaicds.vault.core.model.AppRole
import edu.shoolini.ysaicds.vault.core.model.AppSettingDto
import edu.shoolini.ysaicds.vault.core.model.AppSettingWritePayload
import edu.shoolini.ysaicds.vault.core.model.DepartmentDeadline
import edu.shoolini.ysaicds.vault.core.model.DepartmentNotice
import edu.shoolini.ysaicds.vault.core.model.DepartmentTemplateRecord
import edu.shoolini.ysaicds.vault.core.model.DirectoryStudentRef
import edu.shoolini.ysaicds.vault.core.model.DocumentRowDto
import edu.shoolini.ysaicds.vault.core.model.FacultyRecord
import edu.shoolini.ysaicds.vault.core.model.FacultyRowDto
import edu.shoolini.ysaicds.vault.core.model.FacultyStaffProcessor
import edu.shoolini.ysaicds.vault.core.model.FacultyStudentAssignmentDto
import edu.shoolini.ysaicds.vault.core.model.FacultyStudentAssignmentRecord
import edu.shoolini.ysaicds.vault.core.model.FullActivityLogDto
import edu.shoolini.ysaicds.vault.core.model.FullActivityLogRecord
import edu.shoolini.ysaicds.vault.core.model.StaffRecord
import edu.shoolini.ysaicds.vault.core.model.StaffRowDto
import edu.shoolini.ysaicds.vault.core.model.StudentRowDto
import edu.shoolini.ysaicds.vault.core.model.TemplateRowDto
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.core.model.VaultDocumentRecord
import edu.shoolini.ysaicds.vault.core.supabase.SupabaseClientProvider
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import io.github.jan.supabase.storage.storage
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

sealed interface TemplatesLoadResult {
    data class Success(val templates: List<DepartmentTemplateRecord>) : TemplatesLoadResult
    data class Unauthorized(val message: String) : TemplatesLoadResult
    data class Error(val isNetwork: Boolean, val message: String) : TemplatesLoadResult
}

sealed interface NoticesLoadResult {
    data class Success(
        val notices: List<DepartmentNotice>,
        val deadlines: List<DepartmentDeadline>
    ) : NoticesLoadResult
    data class Unauthorized(val message: String) : NoticesLoadResult
    data class Error(val isNetwork: Boolean, val message: String) : NoticesLoadResult
}

sealed interface NoticesMutationResult {
    data class Success(val notices: List<DepartmentNotice>) : NoticesMutationResult
    data class Unauthorized(val message: String) : NoticesMutationResult
    data class Error(val isNetwork: Boolean, val message: String) : NoticesMutationResult
}

sealed interface ActivityLogsLoadResult {
    data class Success(val logs: List<FullActivityLogRecord>) : ActivityLogsLoadResult
    data class Unauthorized(val message: String) : ActivityLogsLoadResult
    data class Error(val isNetwork: Boolean, val message: String) : ActivityLogsLoadResult
}

sealed interface GlobalSearchLoadResult {
    data class Success(
        val students: List<DirectoryStudentRef>,
        val faculty: List<FacultyRecord>,
        val staff: List<StaffRecord>,
        val documents: List<VaultDocumentRecord>,
        val templates: List<DepartmentTemplateRecord>,
        val notices: List<DepartmentNotice>
    ) : GlobalSearchLoadResult
    data class Unauthorized(val message: String) : GlobalSearchLoadResult
    data class Error(val isNetwork: Boolean, val message: String) : GlobalSearchLoadResult
}

interface OperationsRepository {
    suspend fun loadTemplates(session: UserSession): TemplatesLoadResult
    suspend fun downloadTemplateBytes(template: DepartmentTemplateRecord): DirectoryBytesResult
    suspend fun loadNoticesAndDeadlines(session: UserSession): NoticesLoadResult
    suspend fun saveNotices(notices: List<DepartmentNotice>, session: UserSession): NoticesMutationResult
    suspend fun loadActivityLogs(session: UserSession): ActivityLogsLoadResult
    suspend fun loadGlobalSearchCorpus(session: UserSession): GlobalSearchLoadResult
}

/**
 * Manages Templates (`public.templates`), Notices/Deadlines (`public.app_settings`),
 * System Audit Logs (`public.activity_logs`), and RBAC-enforced Global Search queries.
 */
class SupabaseOperationsRepository(
    private val supabase: SupabaseClient = SupabaseClientProvider.client,
    private val bucketName: String = SupabaseClientProvider.storageBucketName
) : OperationsRepository {

    override suspend fun loadTemplates(session: UserSession): TemplatesLoadResult {
        return try {
            val rows = supabase.from("templates")
                .select()
                .decodeList<TemplateRowDto>()
                .filter { it.isActive }
                .map { DepartmentTemplateRecord.fromDto(it) }
                .sortedBy { it.name.lowercase() }
            TemplatesLoadResult.Success(rows)
        } catch (e: RestException) {
            if (isAuthFailure(e)) {
                TemplatesLoadResult.Unauthorized("Your session is no longer authorized. Please sign in again.")
            } else {
                TemplatesLoadResult.Error(false, "Unable to load templates: ${e.message ?: "Database error"}")
            }
        } catch (e: Exception) {
            val net = isNetworkException(e)
            TemplatesLoadResult.Error(net, if (net) "Network error while loading templates." else "Error: ${e.message}")
        }
    }

    override suspend fun downloadTemplateBytes(template: DepartmentTemplateRecord): DirectoryBytesResult {
        val ref = template.fileRef.ifBlank { template.storagePath }
        if (ref.isBlank()) {
            return DirectoryBytesResult.Error(false, "This template does not have a downloadable file attached yet.")
        }
        return try {
            val trimmed = ref.trim()
            val prefix = "sb://$bucketName/"
            val bytes = when {
                trimmed.startsWith(prefix) ->
                    supabase.storage.from(bucketName).downloadAuthenticated(trimmed.removePrefix(prefix))
                trimmed.startsWith("data:") ->
                    android.util.Base64.decode(trimmed.substringAfter("base64,", ""), android.util.Base64.DEFAULT)
                else ->
                    supabase.storage.from(bucketName).downloadAuthenticated(trimmed.trimStart('/'))
            }
            DirectoryBytesResult.Success(template.fileName.ifBlank { "${template.name}.docx" }, bytes)
        } catch (e: RestException) {
            if (isAuthFailure(e)) {
                DirectoryBytesResult.Unauthorized("Session authorization required.")
            } else {
                DirectoryBytesResult.Error(false, "Unable to download template: ${e.message ?: "Storage error"}")
            }
        } catch (e: Exception) {
            val net = isNetworkException(e)
            DirectoryBytesResult.Error(net, if (net) "Network error downloading template." else "Download failed: ${e.message}")
        }
    }

    override suspend fun loadNoticesAndDeadlines(session: UserSession): NoticesLoadResult {
        return try {
            val rows = supabase.from("app_settings")
                .select()
                .decodeList<AppSettingDto>()
            val byKey = rows.associateBy { it.key.trim().lowercase() }
            val notices = DepartmentNotice.parseList(byKey["notices"]?.value)
                .sortedByDescending { it.publishedDate }
            val deadlines = DepartmentDeadline.parseList(byKey["deadlines"]?.value)
            NoticesLoadResult.Success(notices = notices, deadlines = deadlines)
        } catch (e: RestException) {
            if (isAuthFailure(e)) {
                NoticesLoadResult.Unauthorized("Your session is no longer authorized. Please sign in again.")
            } else {
                NoticesLoadResult.Error(false, "Unable to load notices: ${e.message ?: "Database error"}")
            }
        } catch (e: Exception) {
            val net = isNetworkException(e)
            NoticesLoadResult.Error(net, if (net) "Network error while loading notices." else "Error: ${e.message}")
        }
    }

    override suspend fun saveNotices(notices: List<DepartmentNotice>, session: UserSession): NoticesMutationResult {
        if (!session.role.canEditDepartmentSettings) {
            return NoticesMutationResult.Error(
                isNetwork = false,
                message = "Access denied: Only Super Admin and Department Admin can manage notices."
            )
        }
        return try {
            val payload = AppSettingWritePayload(
                key = "notices",
                value = DepartmentNotice.toJsonArray(notices),
                updatedBy = session.userId.ifBlank { null },
                updatedAt = Instant.now().toString()
            )
            supabase.from("app_settings")
                .upsert(payload) {
                    onConflict = "key"
                }
            writeAuditLogBestEffort(
                session = session,
                action = "UPDATE_NOTICES",
                details = "Updated department notices (${notices.size} active notices)"
            )
            NoticesMutationResult.Success(notices.sortedByDescending { it.publishedDate })
        } catch (e: RestException) {
            if (isAuthFailure(e)) {
                NoticesMutationResult.Unauthorized("Your session is no longer authorized.")
            } else {
                NoticesMutationResult.Error(false, "Unable to save notice: ${e.message ?: "Permission denied"}")
            }
        } catch (e: Exception) {
            val net = isNetworkException(e)
            NoticesMutationResult.Error(net, if (net) "Network error saving notice." else "Failed: ${e.message}")
        }
    }

    override suspend fun loadActivityLogs(session: UserSession): ActivityLogsLoadResult {
        if (!session.canViewLogs) {
            return ActivityLogsLoadResult.Error(
                isNetwork = false,
                message = "Access denied: Your account does not have permission to view activity logs."
            )
        }
        return try {
            val logs = supabase.from("activity_logs")
                .select {
                    order("created_at", Order.DESCENDING)
                    limit(100)
                }
                .decodeList<FullActivityLogDto>()
                .map { FullActivityLogRecord.fromDto(it) }
            ActivityLogsLoadResult.Success(logs)
        } catch (e: RestException) {
            if (isAuthFailure(e)) {
                ActivityLogsLoadResult.Unauthorized("Your session is no longer authorized.")
            } else {
                ActivityLogsLoadResult.Error(false, "Unable to load activity logs: ${e.message ?: "Access denied"}")
            }
        } catch (e: Exception) {
            val net = isNetworkException(e)
            ActivityLogsLoadResult.Error(net, if (net) "Network error loading activity logs." else "Error: ${e.message}")
        }
    }

    override suspend fun loadGlobalSearchCorpus(session: UserSession): GlobalSearchLoadResult {
        return try {
            coroutineScope {
                val assignmentsDeferred = async {
                    if (session.role == AppRole.FACULTY) {
                        runCatching {
                            supabase.from("faculty_student_assignments")
                                .select()
                                .decodeList<FacultyStudentAssignmentDto>()
                                .map { FacultyStudentAssignmentRecord.fromDto(it) }
                        }.getOrDefault(emptyList())
                    } else {
                        emptyList()
                    }
                }
                val studentsDeferred = async {
                    runCatching {
                        supabase.from("students")
                            .select()
                            .decodeList<StudentRowDto>()
                    }.getOrDefault(emptyList())
                }
                val facultyDeferred = async {
                    runCatching {
                        supabase.from("faculty")
                            .select()
                            .decodeList<FacultyRowDto>()
                            .map { FacultyRecord.fromDto(it) }
                    }.getOrDefault(emptyList())
                }
                val staffDeferred = async {
                    runCatching {
                        supabase.from("staff")
                            .select()
                            .decodeList<StaffRowDto>()
                            .map { StaffRecord.fromDto(it) }
                    }.getOrDefault(emptyList())
                }
                val docsDeferred = async {
                    runCatching {
                        supabase.from("documents")
                            .select()
                            .decodeList<DocumentRowDto>()
                    }.getOrDefault(emptyList())
                }
                val templatesDeferred = async {
                    runCatching {
                        supabase.from("templates")
                            .select()
                            .decodeList<TemplateRowDto>()
                            .filter { it.isActive }
                            .map { DepartmentTemplateRecord.fromDto(it) }
                    }.getOrDefault(emptyList())
                }
                val settingsDeferred = async {
                    runCatching {
                        supabase.from("app_settings")
                            .select()
                            .decodeList<AppSettingDto>()
                    }.getOrDefault(emptyList())
                }

                val assignments = assignmentsDeferred.await()
                val rawStudents = studentsDeferred.await().map { DirectoryStudentRef.fromStudentDto(it) }
                val rawFaculty = facultyDeferred.await()

                // Enforce strict RBAC scope for FACULTY users in Global Search
                val scopedStudents = if (session.role == AppRole.FACULTY) {
                    val assignedSet = assignments.map { it.studentRegNo.trim().lowercase() }.toSet()
                    rawStudents.filter { assignedSet.contains(it.regNo.trim().lowercase()) }
                } else {
                    rawStudents
                }
                val scopedFaculty = if (session.role == AppRole.FACULTY) {
                    rawFaculty.filter { FacultyStaffProcessor.matchesFacultyOwner(it, session, assignments) }
                } else {
                    rawFaculty
                }
                val staff = staffDeferred.await()

                val studentLookup = scopedStudents.associateBy { it.regNo.trim().lowercase() }
                val facultyLookup = scopedFaculty.associate { it.facultyId.lowercase() to it.name }
                val staffLookup = staff.associate { it.staffId.lowercase() to it.name }

                val docs = docsDeferred.await()
                    .filter { dto ->
                        if (session.role != AppRole.FACULTY) {
                            true
                        } else {
                            dto.studentRegNo == null ||
                                studentLookup.containsKey(dto.studentRegNo.trim().lowercase())
                        }
                    }
                    .map { VaultDocumentRecord.fromDocumentDto(it, studentLookup, facultyLookup, staffLookup) }

                val byKey = settingsDeferred.await().associateBy { it.key.trim().lowercase() }
                val notices = DepartmentNotice.parseList(byKey["notices"]?.value)

                GlobalSearchLoadResult.Success(
                    students = scopedStudents,
                    faculty = scopedFaculty,
                    staff = staff,
                    documents = docs,
                    templates = templatesDeferred.await(),
                    notices = notices
                )
            }
        } catch (e: RestException) {
            if (isAuthFailure(e)) {
                GlobalSearchLoadResult.Unauthorized("Your session is no longer authorized.")
            } else {
                GlobalSearchLoadResult.Error(false, "Global search failed: ${e.message ?: "Database error"}")
            }
        } catch (e: Exception) {
            val net = isNetworkException(e)
            GlobalSearchLoadResult.Error(net, if (net) "Network error during search." else "Search failed: ${e.message}")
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
