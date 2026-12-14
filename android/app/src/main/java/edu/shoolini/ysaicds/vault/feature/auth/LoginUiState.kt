package edu.shoolini.ysaicds.vault.feature.auth

import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.data.repository.AuthErrorType

/**
 * Immutable UI state for Phase 2 Supabase authentication, session persistence, and expiry handling.
 */
data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val isPasswordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val isRestoringSession: Boolean = true,
    val canRetryRestore: Boolean = false,
    val errorMessage: String? = null,
    val errorType: AuthErrorType? = null,
    val statusNotice: String? = null,
    val isSendingReset: Boolean = false,
    val resetFeedback: String? = null,
    val session: UserSession? = null
) {
    val canSubmit: Boolean
        get() = !isLoading && !isRestoringSession && email.isNotBlank() && password.isNotBlank()
}
