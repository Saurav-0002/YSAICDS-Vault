package edu.shoolini.ysaicds.vault.data.repository

import edu.shoolini.ysaicds.vault.core.model.ActivityLogDto
import edu.shoolini.ysaicds.vault.core.model.AppSettingDto
import edu.shoolini.ysaicds.vault.core.model.DashboardStatistics
import edu.shoolini.ysaicds.vault.core.model.DocumentSummaryDto
import edu.shoolini.ysaicds.vault.core.model.FacultyAssignmentDto
import edu.shoolini.ysaicds.vault.core.model.FacultySummaryDto
import edu.shoolini.ysaicds.vault.core.model.StaffSummaryDto
import edu.shoolini.ysaicds.vault.core.model.StudentSummaryDto
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.core.supabase.SupabaseClientProvider
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Columns
import java.io.IOException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

sealed interface DashboardResult {
    data class Success(val statistics: DashboardStatistics) : DashboardResult
    data class Unauthorized(val message: String) : DashboardResult
    data class Error(val isNetwork: Boolean, val message: String) : DashboardResult
}

interface DashboardRepository {
    suspend fun loadDashboardStats(session: UserSession): DashboardResult
}

/**
 * Fetches live department statistics directly from existing Supabase PostgreSQL tables
 * under active RLS policies (faculty automatically receives only assigned students & docs).
 */
class SupabaseDashboardRepository(
    private val supabase: SupabaseClient = SupabaseClientProvider.client
) : DashboardRepository {

    override suspend fun loadDashboardStats(session: UserSession): DashboardResult {
        return try {
            coroutineScope {
                val studentsDeferred = async {
                    supabase.from("students")
                        .select(Columns.list("reg_no", "student_type", "status"))
                        .decodeList<StudentSummaryDto>()
                }
                val facultyDeferred = async {
                    supabase.from("faculty")
                        .select(Columns.list("faculty_id", "status"))
                        .decodeList<FacultySummaryDto>()
                }
                val staffDeferred = async {
                    supabase.from("staff")
                        .select(Columns.list("staff_id", "status"))
                        .decodeList<StaffSummaryDto>()
                }
                val documentsDeferred = async {
                    supabase.from("documents")
                        .select(Columns.list("doc_id", "category", "student_reg_no"))
                        .decodeList<DocumentSummaryDto>()
                }
                val assignmentsDeferred = async {
                    if (session.role.seesOnlyAssignedStudents) {
                        supabase.from("faculty_student_assignments")
                            .select(Columns.list("id", "student_reg_no", "assignment_type"))
                            .decodeList<FacultyAssignmentDto>()
                    } else {
                        emptyList()
                    }
                }
                val logsDeferred = async {
                    if (session.canViewLogs) {
                        runCatching {
                            supabase.from("activity_logs")
                                .select(Columns.list("id", "user_name", "action", "details", "created_at")) {
                                    limit(30)
                                }
                                .decodeList<ActivityLogDto>()
                        }.getOrDefault(emptyList())
                    } else {
                        emptyList()
                    }
                }
                val settingsDeferred = async {
                    runCatching {
                        supabase.from("app_settings")
                            .select(Columns.list("key", "value"))
                            .decodeList<AppSettingDto>()
                    }.getOrDefault(emptyList())
                }

                val stats = DashboardStatistics.fromRows(
                    students = studentsDeferred.await(),
                    faculty = facultyDeferred.await(),
                    staff = staffDeferred.await(),
                    documents = documentsDeferred.await(),
                    assignments = assignmentsDeferred.await(),
                    logs = logsDeferred.await(),
                    settings = settingsDeferred.await(),
                    role = session.role,
                    canViewLogs = session.canViewLogs
                )
                DashboardResult.Success(stats)
            }
        } catch (e: RestException) {
            val msg = e.message.orEmpty()
            if (e.statusCode == 401 || e.statusCode == 403 || msg.contains("jwt", ignoreCase = true)) {
                DashboardResult.Unauthorized("Your session is no longer authorized. Please sign in again.")
            } else {
                DashboardResult.Error(
                    isNetwork = false,
                    message = "Unable to load department statistics: ${msg.ifBlank { "Database error" }}"
                )
            }
        } catch (e: Exception) {
            val isNetwork = isNetworkException(e)
            DashboardResult.Error(
                isNetwork = isNetwork,
                message = if (isNetwork) {
                    "Network error while loading dashboard statistics. Check your connection and retry."
                } else {
                    "Failed to load dashboard statistics: ${e.message ?: "Unexpected error"}"
                }
            )
        }
    }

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
