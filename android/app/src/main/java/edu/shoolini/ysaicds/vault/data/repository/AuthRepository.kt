package edu.shoolini.ysaicds.vault.data.repository

import edu.shoolini.ysaicds.vault.BuildConfig
import edu.shoolini.ysaicds.vault.core.model.AppRole
import edu.shoolini.ysaicds.vault.core.model.PermissionCatalog
import edu.shoolini.ysaicds.vault.core.model.UserProfile
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.core.supabase.EdgeFunctionClient
import edu.shoolini.ysaicds.vault.core.supabase.EdgeFunctionException
import edu.shoolini.ysaicds.vault.core.supabase.SupabaseClientProvider
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.SignOutScope
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.auth.exception.AuthRestException
import io.github.jan.supabase.auth.status.RefreshFailureCause
import io.github.jan.supabase.auth.status.SessionStatus
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.from
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

enum class AuthErrorType {
    VALIDATION,
    INVALID_CREDENTIALS,
    EMAIL_NOT_CONFIRMED,
    PROFILE_MISSING,
    ACCOUNT_INACTIVE,
    INVALID_ROLE,
    NETWORK,
    SESSION_EXPIRED,
    UNKNOWN
}

sealed interface AuthResult {
    data class Success(val session: UserSession) : AuthResult
    data object Unauthenticated : AuthResult
    data class SessionExpired(
        val message: String = "Your session has expired. Please sign in again."
    ) : AuthResult
    data class Error(val type: AuthErrorType, val message: String) : AuthResult
}

sealed interface AuthSessionEvent {
    data class Expired(val message: String) : AuthSessionEvent
    data class RefreshNetworkWarning(val message: String) : AuthSessionEvent
}

sealed interface PasswordResetResult {
    data class Success(val message: String) : PasswordResetResult
    data class Error(val message: String) : PasswordResetResult
}

interface AuthRepository {
    fun observeSessionEvents(): Flow<AuthSessionEvent>
    suspend fun restoreSession(): AuthResult
    suspend fun validateActiveSession(): AuthResult
    suspend fun login(email: String, password: String): AuthResult
    suspend fun sendPasswordReset(email: String): PasswordResetResult
    suspend fun changePassword(newPassword: String): PasswordResetResult
    suspend fun logout()
}

class SupabaseAuthRepository(
    private val supabase: SupabaseClient = SupabaseClientProvider.client
) : AuthRepository {

    private val jsonParser = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    override fun observeSessionEvents(): Flow<AuthSessionEvent> {
        var wasAuthenticated = false
        return supabase.auth.sessionStatus
            .mapNotNull { status ->
                when (status) {
                    is SessionStatus.Authenticated -> {
                        wasAuthenticated = true
                        null
                    }
                    is SessionStatus.NotAuthenticated -> {
                        val expired = wasAuthenticated && !status.isSignOut
                        wasAuthenticated = false
                        if (expired) {
                            AuthSessionEvent.Expired(
                                "Your session has expired. Please sign in again."
                            )
                        } else {
                            null
                        }
                    }
                    is SessionStatus.RefreshFailure -> {
                        when (val cause = status.cause) {
                            is RefreshFailureCause.InternalServerError -> {
                                if (wasAuthenticated) {
                                    wasAuthenticated = false
                                    AuthSessionEvent.Expired(
                                        "Your session has expired. Please sign in again."
                                    )
                                } else {
                                    null
                                }
                            }
                            is RefreshFailureCause.NetworkError -> {
                                if (wasAuthenticated) {
                                    AuthSessionEvent.RefreshNetworkWarning(
                                        "Offline or unstable network. Session will renew automatically when reconnected."
                                    )
                                } else {
                                    null
                                }
                            }
                        }
                    }
                    is SessionStatus.Initializing -> null
                }
            }
    }

    override suspend fun restoreSession(): AuthResult {
        return try {
            supabase.auth.awaitInitialization()
            supabase.auth.currentSessionOrNull() ?: return AuthResult.Unauthenticated
            validateActiveSession()
        } catch (e: Exception) {
            if (isNetworkException(e)) {
                AuthResult.Error(
                    AuthErrorType.NETWORK,
                    "Network error while restoring your session. Please check your connection and retry."
                )
            } else {
                AuthResult.Unauthenticated
            }
        }
    }

    override suspend fun validateActiveSession(): AuthResult {
        supabase.auth.currentSessionOrNull() ?: return AuthResult.Unauthenticated

        val user = try {
            supabase.auth.retrieveUserForCurrentSession(updateSession = true)
        } catch (e: Exception) {
            if (isNetworkException(e)) {
                return AuthResult.Error(
                    AuthErrorType.NETWORK,
                    "Network error while verifying your session. Please check your connection and retry."
                )
            }
            val refreshedUser = runCatching {
                supabase.auth.refreshCurrentSession()
                supabase.auth.retrieveUserForCurrentSession(updateSession = true)
            }.getOrNull()
            if (refreshedUser != null) {
                refreshedUser
            } else {
                signOutQuietly()
                return AuthResult.SessionExpired("Your session has expired. Please sign in again.")
            }
        }

        return verifyAndBuildSession(
            userId = user.id,
            authEmail = user.email.orEmpty()
        )
    }

    override suspend fun login(email: String, password: String): AuthResult {
        val cleanIdentifier = email.trim()
        if (cleanIdentifier.isEmpty() || password.isEmpty()) {
            return AuthResult.Error(
                AuthErrorType.VALIDATION,
                "Please enter both Username / ID and password."
            )
        }

        return try {
            val reqBody = buildJsonObject {
                put("action", "login")
                put("identifier", cleanIdentifier)
                put("password", password)
            }.toString()

            val raw = EdgeFunctionClient.post(
                functionName = "auth-username-login",
                bodyJson = reqBody
            )

            val root = jsonParser.parseToJsonElement(raw).jsonObject
            val sessionObj = root["session"]?.jsonObject
                ?: return AuthResult.Error(
                    AuthErrorType.UNKNOWN,
                    "Authentication response missing session tokens."
                )
            val accessToken = sessionObj["access_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val refreshToken = sessionObj["refresh_token"]?.jsonPrimitive?.contentOrNull.orEmpty()
            if (accessToken.isBlank() || refreshToken.isBlank()) {
                return AuthResult.Error(
                    AuthErrorType.UNKNOWN,
                    "Authentication response incomplete. Please try again."
                )
            }

            supabase.auth.importAuthToken(
                accessToken = accessToken,
                refreshToken = refreshToken,
                retrieveUser = true,
                autoRefresh = true
            )

            val authUser = supabase.auth.currentUserOrNull()
                ?: supabase.auth.retrieveUserForCurrentSession(updateSession = true)

            verifyAndBuildSession(
                userId = authUser.id,
                authEmail = authUser.email.orEmpty()
            )
        } catch (e: EdgeFunctionException) {
            when (e.httpStatus) {
                401 -> AuthResult.Error(AuthErrorType.INVALID_CREDENTIALS, e.message)
                403 -> {
                    val lower = e.message.lowercase()
                    val type = if (lower.contains("inactive")) {
                        AuthErrorType.ACCOUNT_INACTIVE
                    } else {
                        AuthErrorType.PROFILE_MISSING
                    }
                    AuthResult.Error(type, e.message)
                }
                else -> AuthResult.Error(AuthErrorType.UNKNOWN, e.message)
            }
        } catch (e: AuthRestException) {
            mapAuthException(e)
        } catch (e: Exception) {
            mapAuthException(e)
        }
    }

    override suspend fun sendPasswordReset(email: String): PasswordResetResult {
        val cleanIdentifier = email.trim()
        if (cleanIdentifier.isEmpty()) {
            return PasswordResetResult.Error("Please enter your Username, Employee ID, Registration Number, or Email.")
        }
        return try {
            val reqBody = buildJsonObject {
                put("action", "request_password_reset")
                put("identifier", cleanIdentifier)
                put("redirectTo", WEB_APP_URL)
            }.toString()

            val raw = EdgeFunctionClient.post(
                functionName = "auth-username-login",
                bodyJson = reqBody
            )
            val msg = runCatching {
                jsonParser.parseToJsonElement(raw).jsonObject["message"]?.jsonPrimitive?.contentOrNull
            }.getOrNull()

            PasswordResetResult.Success(
                msg ?: "If an active account matches that identifier, password reset instructions have been sent to its registered official email address."
            )
        } catch (e: EdgeFunctionException) {
            PasswordResetResult.Error(e.message)
        } catch (e: Exception) {
            if (isNetworkException(e)) {
                PasswordResetResult.Error("Network error while sending password reset request.")
            } else {
                PasswordResetResult.Error(e.message ?: "Unable to request password reset.")
            }
        }
    }

    override suspend fun changePassword(newPassword: String): PasswordResetResult {
        if (newPassword.length < 6) {
            return PasswordResetResult.Error("Password must be at least 6 characters.")
        }
        return try {
            supabase.auth.updateUser {
                password = newPassword
            }
            PasswordResetResult.Success("Your password has been updated across Website and Android.")
        } catch (e: Exception) {
            if (isNetworkException(e)) {
                PasswordResetResult.Error("Network error while updating password.")
            } else {
                PasswordResetResult.Error(e.message ?: "Unable to update password.")
            }
        }
    }

    override suspend fun logout() {
        signOutQuietly()
    }

    private suspend fun verifyAndBuildSession(userId: String, authEmail: String): AuthResult {
        val profile = try {
            supabase.from("profiles")
                .select {
                    filter {
                        eq("id", userId)
                    }
                }
                .decodeSingleOrNull<UserProfile>()
        } catch (e: Exception) {
            if (isNetworkException(e)) {
                return AuthResult.Error(
                    AuthErrorType.NETWORK,
                    "Network error while loading your department profile. Please check your connection and retry."
                )
            }
            signOutQuietly()
            return AuthResult.Error(
                AuthErrorType.UNKNOWN,
                "Unable to verify user profile: ${e.message ?: "Access denied"}"
            )
        }

        if (profile == null) {
            signOutQuietly()
            return AuthResult.Error(
                AuthErrorType.PROFILE_MISSING,
                "User profile not found in system. Please contact the administrator."
            )
        }

        if (!profile.status.trim().equals("active", ignoreCase = true)) {
            signOutQuietly()
            return AuthResult.Error(
                AuthErrorType.ACCOUNT_INACTIVE,
                "This account is inactive. Please contact the administrator."
            )
        }

        val role = AppRole.fromWire(profile.role)
        if (role == null) {
            signOutQuietly()
            return AuthResult.Error(
                AuthErrorType.INVALID_ROLE,
                "Account role is missing or unauthorized. Please contact the administrator."
            )
        }

        val resolvedEmail = profile.email.ifBlank { authEmail }
        val resolvedPermissions = PermissionCatalog.resolveEffectivePermissions(role, profile.permissions)
        return AuthResult.Success(
            UserSession(
                userId = userId,
                email = resolvedEmail,
                fullName = profile.fullName.trim(),
                role = role,
                status = profile.status,
                username = profile.effectiveUsername.ifBlank { resolvedEmail },
                employeeId = profile.employeeId.orEmpty(),
                linkedFacultyId = profile.linkedFacultyId.orEmpty(),
                linkedStaffId = profile.linkedStaffId.orEmpty(),
                linkedStudentRegNo = profile.linkedStudentRegNo.orEmpty(),
                department = profile.department.orEmpty(),
                designation = profile.designation.orEmpty(),
                mobile = profile.mobile.orEmpty(),
                permissionPreset = profile.permissionPreset?.takeIf { it.isNotBlank() } ?: role.wireValue,
                permissions = resolvedPermissions,
                hasCustomPermissions = profile.hasCustomPermissions,
                permissionsUpdatedAt = profile.permissionsUpdatedAt,
                permissionsUpdatedByName = profile.permissionsUpdatedByName.orEmpty()
            )
        )
    }

    companion object {
        private const val WEB_APP_URL = "https://ysaicds-vault.vercel.app/"
    }

    private suspend fun signOutQuietly() {
        try {
            supabase.auth.signOut(SignOutScope.LOCAL)
        } catch (_: Exception) {
            // Ignore cleanup errors when clearing invalid local session state
        }
    }

    private fun mapAuthException(exception: Exception): AuthResult.Error {
        if (isNetworkException(exception)) {
            return AuthResult.Error(
                AuthErrorType.NETWORK,
                "Network error while contacting Supabase Auth. Please check your internet connection."
            )
        }
        val rawMessage = exception.message
        val msg = rawMessage.orEmpty().lowercase()
        return when {
            msg.contains("invalid login credentials") ||
                msg.contains("invalid_credentials") ||
                msg.contains("invalid credentials") -> AuthResult.Error(
                AuthErrorType.INVALID_CREDENTIALS,
                "Invalid email or password."
            )
            msg.contains("email not confirmed") ||
                msg.contains("email_not_confirmed") -> AuthResult.Error(
                AuthErrorType.EMAIL_NOT_CONFIRMED,
                "Email address is not confirmed. Please confirm your account before signing in."
            )
            exception is RestException && (msg.contains("jwt") || msg.contains("expired")) -> AuthResult.Error(
                AuthErrorType.SESSION_EXPIRED,
                "Your session has expired. Please sign in again."
            )
            rawMessage.isNullOrBlank() -> AuthResult.Error(
                AuthErrorType.UNKNOWN,
                "Authentication failed. Please try again."
            )
            else -> AuthResult.Error(AuthErrorType.UNKNOWN, rawMessage)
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
