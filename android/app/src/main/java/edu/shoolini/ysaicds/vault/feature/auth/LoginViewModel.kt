package edu.shoolini.ysaicds.vault.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import edu.shoolini.ysaicds.vault.data.repository.AuthErrorType
import edu.shoolini.ysaicds.vault.data.repository.AuthRepository
import edu.shoolini.ysaicds.vault.data.repository.AuthResult
import edu.shoolini.ysaicds.vault.data.repository.AuthSessionEvent
import edu.shoolini.ysaicds.vault.data.repository.PasswordResetResult
import edu.shoolini.ysaicds.vault.data.repository.SupabaseAuthRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinates Supabase Auth sign-in, session persistence, `public.profiles` RBAC verification,
 * inactivity/token expiry handling, and logout.
 */
class LoginViewModel(
    private val authRepository: AuthRepository = SupabaseAuthRepository(),
    private val timeProvider: () -> Long = { System.currentTimeMillis() },
    private val inactivityTimeoutMs: Long = DEFAULT_INACTIVITY_TIMEOUT_MS,
    private val enableInactivityTicker: Boolean = true
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private var lastInteractionMs: Long = timeProvider()
    private var inactivityJob: Job? = null
    private var permissionSyncJob: Job? = null

    init {
        observeAuthSessionEvents()
        restoreSession()
    }

    fun onEmailChanged(value: String) {
        _uiState.update {
            it.copy(
                email = value,
                errorMessage = null,
                errorType = null
            )
        }
    }

    fun onPasswordChanged(value: String) {
        _uiState.update {
            it.copy(
                password = value,
                errorMessage = null,
                errorType = null
            )
        }
    }

    fun togglePasswordVisibility() {
        _uiState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
    }

    fun recordUserInteraction() {
        if (_uiState.value.session != null) {
            lastInteractionMs = timeProvider()
            _uiState.update { it.copy(statusNotice = null) }
        }
    }

    fun onAppForegrounded() {
        if (_uiState.value.session == null) return
        val elapsedMs = timeProvider() - lastInteractionMs
        if (elapsedMs >= inactivityTimeoutMs) {
            handleInactivityExpiry()
            return
        }
        viewModelScope.launch {
            when (val result = authRepository.validateActiveSession()) {
                is AuthResult.Success -> {
                    _uiState.update { it.copy(session = result.session, statusNotice = null) }
                }
                is AuthResult.SessionExpired -> {
                    stopInactivityTicker()
                    _uiState.update {
                        it.copy(
                            session = null,
                            password = "",
                            isPasswordVisible = false,
                            errorType = AuthErrorType.SESSION_EXPIRED,
                            errorMessage = result.message,
                            statusNotice = null
                        )
                    }
                }
                is AuthResult.Unauthenticated -> {
                    stopInactivityTicker()
                    _uiState.update {
                        it.copy(
                            session = null,
                            password = "",
                            isPasswordVisible = false,
                            errorType = AuthErrorType.SESSION_EXPIRED,
                            errorMessage = "Your session has ended. Please sign in again.",
                            statusNotice = null
                        )
                    }
                }
                is AuthResult.Error -> {
                    if (result.type == AuthErrorType.NETWORK) {
                        _uiState.update { it.copy(statusNotice = result.message) }
                    } else {
                        stopInactivityTicker()
                        _uiState.update {
                            it.copy(
                                session = null,
                                password = "",
                                isPasswordVisible = false,
                                errorType = result.type,
                                errorMessage = result.message,
                                statusNotice = null
                            )
                        }
                    }
                }
            }
        }
    }

    fun restoreSession() {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isRestoringSession = true,
                    canRetryRestore = false,
                    errorMessage = null,
                    errorType = null
                )
            }
            when (val result = authRepository.restoreSession()) {
                is AuthResult.Success -> {
                    lastInteractionMs = timeProvider()
                    startInactivityTicker()
                    startPermissionSyncTicker()
                    _uiState.update {
                        it.copy(
                            isRestoringSession = false,
                            canRetryRestore = false,
                            session = result.session,
                            password = "",
                            errorMessage = null,
                            errorType = null,
                            statusNotice = null
                        )
                    }
                }
                is AuthResult.Unauthenticated -> {
                    stopInactivityTicker()
                    stopPermissionSyncTicker()
                    _uiState.update {
                        it.copy(
                            isRestoringSession = false,
                            canRetryRestore = false,
                            session = null
                        )
                    }
                }
                is AuthResult.SessionExpired -> {
                    stopInactivityTicker()
                    stopPermissionSyncTicker()
                    _uiState.update {
                        it.copy(
                            isRestoringSession = false,
                            canRetryRestore = false,
                            session = null,
                            errorType = AuthErrorType.SESSION_EXPIRED,
                            errorMessage = result.message
                        )
                    }
                }
                is AuthResult.Error -> {
                    stopInactivityTicker()
                    stopPermissionSyncTicker()
                    _uiState.update {
                        it.copy(
                            isRestoringSession = false,
                            canRetryRestore = result.type == AuthErrorType.NETWORK,
                            session = null,
                            errorType = result.type,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun login() {
        val currentState = _uiState.value
        val trimmedIdentifier = currentState.email.trim()
        if (trimmedIdentifier.isEmpty()) {
            _uiState.update {
                it.copy(
                    errorType = AuthErrorType.VALIDATION,
                    errorMessage = "Please enter your Username, Employee ID, Registration Number, or Email."
                )
            }
            return
        }
        if (trimmedIdentifier.contains(' ')) {
            _uiState.update {
                it.copy(
                    errorType = AuthErrorType.VALIDATION,
                    errorMessage = "Username / ID cannot contain spaces."
                )
            }
            return
        }
        if (currentState.password.isEmpty()) {
            _uiState.update {
                it.copy(
                    errorType = AuthErrorType.VALIDATION,
                    errorMessage = "Please enter your password."
                )
            }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    canRetryRestore = false,
                    errorMessage = null,
                    errorType = null
                )
            }
            when (val result = authRepository.login(trimmedIdentifier, currentState.password)) {
                is AuthResult.Success -> {
                    lastInteractionMs = timeProvider()
                    startInactivityTicker()
                    startPermissionSyncTicker()
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            email = result.session.loginIdentifier,
                            session = result.session,
                            password = "",
                            isPasswordVisible = false,
                            errorMessage = null,
                            errorType = null,
                            statusNotice = null
                        )
                    }
                }
                is AuthResult.Unauthenticated -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            session = null,
                            errorType = AuthErrorType.UNKNOWN,
                            errorMessage = "Unable to start session. Please sign in again."
                        )
                    }
                }
                is AuthResult.SessionExpired -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            session = null,
                            errorType = AuthErrorType.SESSION_EXPIRED,
                            errorMessage = result.message
                        )
                    }
                }
                is AuthResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            errorType = result.type,
                            errorMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun logout() {
        stopInactivityTicker()
        stopPermissionSyncTicker()
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null, errorType = null) }
            authRepository.logout()
            _uiState.update {
                LoginUiState(
                    email = it.email,
                    isRestoringSession = false
                )
            }
        }
    }

    fun sendPasswordReset(targetIdentifier: String, onCompleted: ((String) -> Unit)? = null) {
        val cleanIdentifier = targetIdentifier.trim()
        if (cleanIdentifier.isEmpty() || cleanIdentifier.contains(' ')) {
            _uiState.update { it.copy(resetFeedback = "Enter a valid Username, Employee ID, Registration Number, or Email.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSendingReset = true, resetFeedback = null) }
            when (val res = authRepository.sendPasswordReset(cleanIdentifier)) {
                is PasswordResetResult.Success -> {
                    _uiState.update { it.copy(isSendingReset = false, resetFeedback = res.message) }
                    onCompleted?.invoke(res.message)
                }
                is PasswordResetResult.Error -> {
                    _uiState.update { it.copy(isSendingReset = false, resetFeedback = res.message) }
                    onCompleted?.invoke(res.message)
                }
            }
        }
    }

    fun changePassword(newPassword: String, onCompleted: ((Boolean, String) -> Unit)? = null) {
        val pwd = newPassword
        if (pwd.length < 6) {
            val msg = "Password must be at least 6 characters."
            _uiState.update { it.copy(resetFeedback = msg) }
            onCompleted?.invoke(false, msg)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSendingReset = true, resetFeedback = null) }
            when (val res = authRepository.changePassword(pwd)) {
                is PasswordResetResult.Success -> {
                    _uiState.update { it.copy(isSendingReset = false, resetFeedback = res.message) }
                    onCompleted?.invoke(true, res.message)
                }
                is PasswordResetResult.Error -> {
                    _uiState.update { it.copy(isSendingReset = false, resetFeedback = res.message) }
                    onCompleted?.invoke(false, res.message)
                }
            }
        }
    }

    fun clearResetFeedback() {
        _uiState.update { it.copy(resetFeedback = null) }
    }

    fun expireSessionForInactivity() {
        handleInactivityExpiry()
    }

    private fun observeAuthSessionEvents() {
        viewModelScope.launch {
            authRepository.observeSessionEvents().collect { event ->
                when (event) {
                    is AuthSessionEvent.Expired -> {
                        if (_uiState.value.session != null) {
                            stopInactivityTicker()
                            _uiState.update {
                                it.copy(
                                    session = null,
                                    password = "",
                                    isPasswordVisible = false,
                                    errorType = AuthErrorType.SESSION_EXPIRED,
                                    errorMessage = event.message,
                                    statusNotice = null
                                )
                            }
                        }
                    }
                    is AuthSessionEvent.RefreshNetworkWarning -> {
                        if (_uiState.value.session != null) {
                            _uiState.update { it.copy(statusNotice = event.message) }
                        }
                    }
                }
            }
        }
    }

    private fun startInactivityTicker() {
        if (!enableInactivityTicker) return
        stopInactivityTicker()
        inactivityJob = viewModelScope.launch {
            while (true) {
                delay(INACTIVITY_POLL_INTERVAL_MS)
                if (_uiState.value.session == null) break
                if (timeProvider() - lastInteractionMs >= inactivityTimeoutMs) {
                    handleInactivityExpiry()
                    break
                }
            }
        }
    }

    private fun stopInactivityTicker() {
        inactivityJob?.cancel()
        inactivityJob = null
    }

    private fun startPermissionSyncTicker() {
        if (!enableInactivityTicker) return
        stopPermissionSyncTicker()
        permissionSyncJob = viewModelScope.launch {
            while (true) {
                delay(PERMISSION_SYNC_INTERVAL_MS)
                val current = _uiState.value.session ?: break
                when (val result = authRepository.validateActiveSession()) {
                    is AuthResult.Success -> {
                        val next = result.session
                        if (next.permissions != current.permissions ||
                            next.role != current.role ||
                            next.permissionsUpdatedAt != current.permissionsUpdatedAt
                        ) {
                            _uiState.update {
                                it.copy(
                                    session = next,
                                    statusNotice = "Access permissions synchronized from server."
                                )
                            }
                        }
                    }
                    is AuthResult.Error -> {
                        if (result.type == AuthErrorType.ACCOUNT_INACTIVE) {
                            stopInactivityTicker()
                            _uiState.update {
                                it.copy(
                                    session = null,
                                    password = "",
                                    errorType = result.type,
                                    errorMessage = result.message
                                )
                            }
                            break
                        }
                    }
                    else -> Unit
                }
            }
        }
    }

    private fun stopPermissionSyncTicker() {
        permissionSyncJob?.cancel()
        permissionSyncJob = null
    }

    private fun handleInactivityExpiry() {
        stopInactivityTicker()
        stopPermissionSyncTicker()
        viewModelScope.launch {
            authRepository.logout()
            _uiState.update {
                LoginUiState(
                    email = it.email,
                    isRestoringSession = false,
                    errorType = AuthErrorType.SESSION_EXPIRED,
                    errorMessage = "Your session expired after 15 minutes of inactivity. Please sign in again."
                )
            }
        }
    }

    override fun onCleared() {
        stopInactivityTicker()
        stopPermissionSyncTicker()
        super.onCleared()
    }

    companion object {
        const val DEFAULT_INACTIVITY_TIMEOUT_MS: Long = 15L * 60L * 1000L
        private const val INACTIVITY_POLL_INTERVAL_MS: Long = 30L * 1000L
        private const val PERMISSION_SYNC_INTERVAL_MS: Long = 25L * 1000L

        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return LoginViewModel(SupabaseAuthRepository()) as T
            }
        }
    }
}
