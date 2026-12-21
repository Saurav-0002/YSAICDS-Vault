package edu.shoolini.ysaicds.vault.data.repository

import edu.shoolini.ysaicds.vault.core.model.AppRole
import edu.shoolini.ysaicds.vault.core.model.CreateUserAccountRequest
import edu.shoolini.ysaicds.vault.core.model.DepartmentNotice
import edu.shoolini.ysaicds.vault.core.model.DirectoryPickOption
import edu.shoolini.ysaicds.vault.core.model.DocumentRowDto
import edu.shoolini.ysaicds.vault.core.model.FacultyRecord
import edu.shoolini.ysaicds.vault.core.model.FacultyRowDto
import edu.shoolini.ysaicds.vault.core.model.FacultyStudentAssignmentDto
import edu.shoolini.ysaicds.vault.core.model.FacultyStudentAssignmentRecord
import edu.shoolini.ysaicds.vault.core.model.PermissionAuditLogRecord
import edu.shoolini.ysaicds.vault.core.model.StaffRecord
import edu.shoolini.ysaicds.vault.core.model.StaffRowDto
import edu.shoolini.ysaicds.vault.core.model.StudentPortalData
import edu.shoolini.ysaicds.vault.core.model.StudentRowDto
import edu.shoolini.ysaicds.vault.core.model.UpdateUserAccountRequest
import edu.shoolini.ysaicds.vault.core.model.UserProfile
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.core.supabase.EdgeFunctionClient
import edu.shoolini.ysaicds.vault.core.supabase.EdgeFunctionException
import edu.shoolini.ysaicds.vault.core.supabase.SupabaseClientProvider
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.storage.storage
import java.io.IOException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

sealed interface UserListResult {
    data class Success(
        val users: List<UserProfile>,
        val facultyOptions: List<DirectoryPickOption>,
        val staffOptions: List<DirectoryPickOption>,
        val studentOptions: List<DirectoryPickOption>
    ) : UserListResult
    data class Unauthorized(val message: String) : UserListResult
    data class Error(val isNetwork: Boolean, val message: String) : UserListResult
}

sealed interface UserActionResult {
    data class Success(val message: String, val user: UserProfile? = null) : UserActionResult
    data class Error(val message: String) : UserActionResult
}

sealed interface StudentPortalResult {
    data class Success(val data: StudentPortalData) : StudentPortalResult
    data class Unauthorized(val message: String) : StudentPortalResult
    data class Error(val isNetwork: Boolean, val message: String) : StudentPortalResult
}

sealed interface PermissionHistoryResult {
    data class Success(val items: List<PermissionAuditLogRecord>) : PermissionHistoryResult
    data class Error(val message: String) : PermissionHistoryResult
}

interface UserManagementRepository {
    suspend fun loadUsersAndDirectoryOptions(session: UserSession): UserListResult
    suspend fun createUser(request: CreateUserAccountRequest): UserActionResult
    suspend fun updateUser(request: UpdateUserAccountRequest): UserActionResult
    suspend fun toggleUserStatus(userId: String, nextStatus: String): UserActionResult
    suspend fun sendInvite(userId: String): UserActionResult
    suspend fun sendPasswordReset(userId: String): UserActionResult
    suspend fun setUserPassword(userId: String, newPassword: String): UserActionResult
    suspend fun deleteUser(userId: String): UserActionResult
    suspend fun listPermissionHistory(userId: String? = null, limit: Int = 100): PermissionHistoryResult
    suspend fun updateUserPermissions(userId: String, preset: String, permissions: Map<String, Boolean>): UserActionResult
    suspend fun applyPermissionPreset(userId: String, preset: String): UserActionResult
    suspend fun copyUserPermissions(userId: String, sourceUserId: String): UserActionResult
    suspend fun resetUserPermissions(userId: String): UserActionResult
    suspend fun revokeUserPermissions(userId: String): UserActionResult
    suspend fun loadStudentPortal(session: UserSession): StudentPortalResult
    suspend fun downloadStorageBytes(storageRefOrPath: String): DirectoryBytesResult
}

@Serializable
private data class NoticeSettingRow(
    val key: String = "",
    val value: JsonArray = JsonArray(emptyList())
)

class SupabaseUserManagementRepository(
    private val supabase: SupabaseClient = SupabaseClientProvider.client
) : UserManagementRepository {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    override suspend fun loadUsersAndDirectoryOptions(session: UserSession): UserListResult {
        if (!session.canManageUsers && !session.canManagePermissions) {
            return UserListResult.Unauthorized("Only Super Admin or authorized administrators can manage user accounts and permissions.")
        }

        val token = resolveValidAccessToken(forceRefresh = false)
            ?: return UserListResult.Unauthorized("Session expired. Please sign in again.")

        return try {
            coroutineScope {
                val usersDeferred = async {
                    val req = buildJsonObject { put("action", "list_users") }.toString()
                    val raw = postAdminWithTokenRefresh(req, initialToken = token)
                    val arr = json.parseToJsonElement(raw).jsonObject["users"]?.jsonArray ?: JsonArray(emptyList())
                    arr.map { json.decodeFromJsonElement<UserProfile>(it) }
                }

                val facultyDeferred = async {
                    runCatching {
                        supabase.from("faculty").select().decodeList<FacultyRowDto>().map { row ->
                            val fac = FacultyRecord.fromDto(row)
                            DirectoryPickOption(
                                id = fac.facultyId,
                                name = fac.name,
                                email = fac.email,
                                mobile = fac.mobile,
                                department = fac.department,
                                designation = fac.designation,
                                qualification = fac.qualification,
                                facultyType = fac.facultyType,
                                specialization = fac.specialization,
                                status = fac.status.wireValue
                            )
                        }.sortedBy { it.id.lowercase() }
                    }.getOrDefault(emptyList())
                }

                val staffDeferred = async {
                    runCatching {
                        supabase.from("staff").select().decodeList<StaffRowDto>().map { row ->
                            val st = StaffRecord.fromDto(row)
                            DirectoryPickOption(
                                id = st.staffId,
                                name = st.name,
                                email = st.email,
                                mobile = st.mobile,
                                department = st.department,
                                designation = st.designation,
                                status = st.status.wireValue
                            )
                        }.sortedBy { it.id.lowercase() }
                    }.getOrDefault(emptyList())
                }

                val studentDeferred = async {
                    runCatching {
                        supabase.from("students").select().decodeList<StudentRowDto>().map { row ->
                            DirectoryPickOption(
                                id = row.regNo,
                                name = row.name,
                                email = row.email.orEmpty(),
                                mobile = row.mobile.orEmpty(),
                                programme = row.programme.orEmpty(),
                                semester = row.semester.orEmpty(),
                                status = row.status
                            )
                        }.sortedBy { it.id.lowercase() }
                    }.getOrDefault(emptyList())
                }

                UserListResult.Success(
                    users = usersDeferred.await(),
                    facultyOptions = facultyDeferred.await(),
                    staffOptions = staffDeferred.await(),
                    studentOptions = studentDeferred.await()
                )
            }
        } catch (e: EdgeFunctionException) {
            if (e.httpStatus == 401 || e.httpStatus == 403) {
                UserListResult.Unauthorized(e.message)
            } else {
                UserListResult.Error(false, e.message)
            }
        } catch (e: Exception) {
            UserListResult.Error(isNetworkException(e), e.message ?: "Failed to load user accounts.")
        }
    }

    override suspend fun createUser(request: CreateUserAccountRequest): UserActionResult {
        val token = resolveValidAccessToken(forceRefresh = false)
            ?: return UserActionResult.Error("Session expired. Please sign in again.")

        return invokeAdminAction(token) {
            put("action", "create_user")
            put("payload", buildJsonObject {
                put("role", request.role.wireValue)
                put("fullName", request.fullName.trim())
                put("officialEmail", request.officialEmail.trim())
                if (request.employeeId.isNotBlank()) put("employeeId", request.employeeId.trim())
                if (request.regNo.isNotBlank()) put("regNo", request.regNo.trim())
                if (request.username.isNotBlank()) put("username", request.username.trim())
                if (request.mobile.isNotBlank()) put("mobile", request.mobile.trim())
                if (request.department.isNotBlank()) put("department", request.department.trim())
                if (request.designation.isNotBlank()) put("designation", request.designation.trim())
                if (request.qualification.isNotBlank()) put("qualification", request.qualification.trim())
                if (request.facultyType.isNotBlank()) put("facultyType", request.facultyType.trim())
                if (request.specialization.isNotBlank()) put("specialization", request.specialization.trim())
                put("status", request.status)
                put("setupMode", request.setupMode.wireValue)
                if (request.password.isNotEmpty()) put("password", request.password)
                put("sendResetEmail", request.sendResetEmail)
                if (!request.permissionPreset.isNullOrBlank()) {
                    put("permissionPreset", request.permissionPreset)
                }
                if (!request.permissions.isNullOrEmpty()) {
                    put("permissions", buildJsonObject {
                        request.permissions.forEach { (k, v) -> put(k, v) }
                    })
                }
                put("redirectTo", WEB_APP_URL)
            })
        }
    }

    override suspend fun updateUser(request: UpdateUserAccountRequest): UserActionResult {
        val token = resolveValidAccessToken(forceRefresh = false)
            ?: return UserActionResult.Error("Session expired. Please sign in again.")

        return invokeAdminAction(token) {
            put("action", "update_user")
            put("payload", buildJsonObject {
                put("userId", request.userId)
                put("username", request.username.trim())
                put("officialEmail", request.officialEmail.trim())
                put("fullName", request.fullName.trim())
                put("role", request.role.wireValue)
                put("status", request.status)
                put("employeeId", request.employeeId.trim())
                put("department", request.department.trim())
                put("designation", request.designation.trim())
                put("mobile", request.mobile.trim())
                put("qualification", request.qualification.trim())
                put("facultyType", request.facultyType.trim())
                put("specialization", request.specialization.trim())
            })
        }
    }

    override suspend fun toggleUserStatus(userId: String, nextStatus: String): UserActionResult {
        val token = resolveValidAccessToken(forceRefresh = false)
            ?: return UserActionResult.Error("Session expired. Please sign in again.")

        return invokeAdminAction(token) {
            put("action", "toggle_status")
            put("userId", userId)
            put("status", nextStatus)
        }
    }

    override suspend fun sendInvite(userId: String): UserActionResult {
        val token = resolveValidAccessToken(forceRefresh = false)
            ?: return UserActionResult.Error("Session expired. Please sign in again.")

        return invokeAdminAction(token) {
            put("action", "send_invite")
            put("userId", userId)
            put("redirectTo", WEB_APP_URL)
        }
    }

    override suspend fun sendPasswordReset(userId: String): UserActionResult {
        val token = resolveValidAccessToken(forceRefresh = false)
            ?: return UserActionResult.Error("Session expired. Please sign in again.")

        return invokeAdminAction(token) {
            put("action", "send_password_reset")
            put("userId", userId)
            put("redirectTo", WEB_APP_URL)
        }
    }

    override suspend fun setUserPassword(userId: String, newPassword: String): UserActionResult {
        val token = resolveValidAccessToken(forceRefresh = false)
            ?: return UserActionResult.Error("Session expired. Please sign in again.")

        return invokeAdminAction(token) {
            put("action", "set_password")
            put("userId", userId)
            put("newPassword", newPassword)
        }
    }

    override suspend fun deleteUser(userId: String): UserActionResult {
        val token = resolveValidAccessToken(forceRefresh = false)
            ?: return UserActionResult.Error("Session expired. Please sign in again.")

        return invokeAdminAction(token) {
            put("action", "delete_user")
            put("userId", userId)
        }
    }

    override suspend fun listPermissionHistory(userId: String?, limit: Int): PermissionHistoryResult {
        val token = resolveValidAccessToken(forceRefresh = false)
            ?: return PermissionHistoryResult.Error("Session expired. Please sign in again.")

        return try {
            val req = buildJsonObject {
                put("action", "list_permission_history")
                if (!userId.isNullOrBlank()) put("userId", userId)
                put("limit", limit)
            }.toString()
            val raw = postAdminWithTokenRefresh(req, initialToken = token)
            val arr = json.parseToJsonElement(raw).jsonObject["history"]?.jsonArray ?: JsonArray(emptyList())
            val records = arr.map { json.decodeFromJsonElement<PermissionAuditLogRecord>(it) }
            PermissionHistoryResult.Success(records)
        } catch (e: Exception) {
            PermissionHistoryResult.Error(e.message ?: "Unable to load permission audit history.")
        }
    }

    override suspend fun updateUserPermissions(
        userId: String,
        preset: String,
        permissions: Map<String, Boolean>
    ): UserActionResult {
        val token = resolveValidAccessToken(forceRefresh = false)
            ?: return UserActionResult.Error("Session expired. Please sign in again.")
        return invokeAdminAction(token) {
            put("action", "update_permissions")
            put("payload", buildJsonObject {
                put("userId", userId)
                put("preset", preset)
                put("permissions", buildJsonObject {
                    permissions.forEach { (k, v) -> put(k, v) }
                })
            })
        }
    }

    override suspend fun applyPermissionPreset(userId: String, preset: String): UserActionResult {
        val token = resolveValidAccessToken(forceRefresh = false)
            ?: return UserActionResult.Error("Session expired. Please sign in again.")
        return invokeAdminAction(token) {
            put("action", "apply_preset")
            put("payload", buildJsonObject {
                put("userId", userId)
                put("preset", preset)
            })
        }
    }

    override suspend fun copyUserPermissions(userId: String, sourceUserId: String): UserActionResult {
        val token = resolveValidAccessToken(forceRefresh = false)
            ?: return UserActionResult.Error("Session expired. Please sign in again.")
        return invokeAdminAction(token) {
            put("action", "copy_permissions")
            put("payload", buildJsonObject {
                put("userId", userId)
                put("sourceUserId", sourceUserId)
            })
        }
    }

    override suspend fun resetUserPermissions(userId: String): UserActionResult {
        val token = resolveValidAccessToken(forceRefresh = false)
            ?: return UserActionResult.Error("Session expired. Please sign in again.")
        return invokeAdminAction(token) {
            put("action", "reset_permissions")
            put("payload", buildJsonObject {
                put("userId", userId)
            })
        }
    }

    override suspend fun revokeUserPermissions(userId: String): UserActionResult {
        val token = resolveValidAccessToken(forceRefresh = false)
            ?: return UserActionResult.Error("Session expired. Please sign in again.")
        return invokeAdminAction(token) {
            put("action", "revoke_permissions")
            put("payload", buildJsonObject {
                put("userId", userId)
            })
        }
    }

    override suspend fun loadStudentPortal(session: UserSession): StudentPortalResult {
        if (session.role != AppRole.STUDENT) {
            return StudentPortalResult.Unauthorized("Student Portal is reserved for Student accounts.")
        }
        val regNo = session.linkedStudentRegNo.ifBlank { session.loginIdentifier }

        return try {
            coroutineScope {
                val studentDef = async {
                    supabase.from("students")
                        .select {
                            filter { eq("reg_no", regNo) }
                        }
                        .decodeSingleOrNull<StudentRowDto>()
                }
                val assignDef = async {
                    runCatching {
                        supabase.from("faculty_student_assignments")
                            .select { filter { eq("student_reg_no", regNo) } }
                            .decodeList<FacultyStudentAssignmentDto>()
                            .map { FacultyStudentAssignmentRecord.fromDto(it) }
                    }.getOrDefault(emptyList())
                }
                val docsDef = async {
                    runCatching {
                        supabase.from("documents")
                            .select { filter { eq("student_reg_no", regNo) } }
                            .decodeList<DocumentRowDto>()
                    }.getOrDefault(emptyList())
                }
                val noticesDef = async {
                    runCatching {
                        val row = supabase.from("app_settings")
                            .select { filter { eq("key", "notices") } }
                            .decodeSingleOrNull<NoticeSettingRow>()
                        DepartmentNotice.parseList(row?.value)
                    }.getOrDefault(emptyList())
                }

                StudentPortalResult.Success(
                    StudentPortalData(
                        student = studentDef.await(),
                        assignments = assignDef.await(),
                        documents = docsDef.await(),
                        notices = noticesDef.await()
                    )
                )
            }
        } catch (e: Exception) {
            StudentPortalResult.Error(isNetworkException(e), e.message ?: "Unable to load student portal.")
        }
    }

    override suspend fun downloadStorageBytes(storageRefOrPath: String): DirectoryBytesResult {
        val clean = storageRefOrPath.trim()
        val objectPath = when {
            clean.startsWith("sb://") -> {
                val withoutScheme = clean.removePrefix("sb://")
                val slashIdx = withoutScheme.indexOf('/')
                if (slashIdx > 0) withoutScheme.substring(slashIdx + 1) else clean
            }
            else -> clean
        }
        if (objectPath.isBlank()) {
            return DirectoryBytesResult.Error(false, "Invalid document storage reference.")
        }
        return try {
            val bytes = supabase.storage
                .from(SupabaseClientProvider.storageBucketName)
                .downloadAuthenticated(objectPath)
            val fileName = objectPath.substringAfterLast('/').ifBlank { "document" }
            DirectoryBytesResult.Success(fileName, bytes)
        } catch (e: Exception) {
            DirectoryBytesResult.Error(isNetworkException(e), e.message ?: "Unable to download document.")
        }
    }

    private suspend fun resolveValidAccessToken(forceRefresh: Boolean = false): String? {
        if (forceRefresh || supabase.auth.currentAccessTokenOrNull().isNullOrBlank()) {
            runCatching { supabase.auth.refreshCurrentSession() }
        }
        return supabase.auth.currentAccessTokenOrNull()?.takeIf { it.isNotBlank() }
    }

    private suspend fun postAdminWithTokenRefresh(bodyJson: String, initialToken: String): String {
        return try {
            EdgeFunctionClient.post("admin-user-management", bodyJson, accessToken = initialToken)
        } catch (e: EdgeFunctionException) {
            if (e.httpStatus != 401) throw e
            val refreshed = resolveValidAccessToken(forceRefresh = true) ?: throw e
            EdgeFunctionClient.post("admin-user-management", bodyJson, accessToken = refreshed)
        }
    }

    private suspend fun invokeAdminAction(
        token: String,
        builder: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit
    ): UserActionResult {
        return try {
            val req = buildJsonObject { builder() }.toString()
            val raw = postAdminWithTokenRefresh(req, initialToken = token)
            val obj = json.parseToJsonElement(raw).jsonObject
            val msg = obj["message"]?.jsonPrimitive?.contentOrNull ?: "Operation completed."
            val userElem = obj["user"]
            val user = if (userElem != null && userElem.toString() != "null") {
                runCatching { json.decodeFromJsonElement<UserProfile>(userElem) }.getOrNull()
            } else {
                null
            }
            UserActionResult.Success(message = msg, user = user)
        } catch (e: EdgeFunctionException) {
            UserActionResult.Error(e.message)
        } catch (e: Exception) {
            val msg = if (isNetworkException(e)) {
                "Network error while contacting server. Please check your connection."
            } else {
                e.message ?: "Server request failed."
            }
            UserActionResult.Error(msg)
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
                msg.contains("network")
            ) {
                return true
            }
            current = current.cause
        }
        return false
    }

    companion object {
        private const val WEB_APP_URL = "https://ysaicds-vault.vercel.app/"
    }
}
