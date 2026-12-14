package edu.shoolini.ysaicds.vault.feature.auth

import edu.shoolini.ysaicds.vault.core.model.AppRole
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.data.repository.AuthErrorType
import edu.shoolini.ysaicds.vault.data.repository.AuthRepository
import edu.shoolini.ysaicds.vault.data.repository.AuthResult
import edu.shoolini.ysaicds.vault.data.repository.AuthSessionEvent
import edu.shoolini.ysaicds.vault.data.repository.PasswordResetResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `restoreSession handles saved active session`() = runTest {
        val repo = FakeAuthRepository(
            restoreResult = AuthResult.Success(sampleSession(AppRole.SUPER_ADMIN))
        )
        val vm = LoginViewModel(repo, enableInactivityTicker = false)

        val state = vm.uiState.value
        assertFalse(state.isRestoringSession)
        assertNotNull(state.session)
        assertEquals(AppRole.SUPER_ADMIN, state.session?.role)
        assertNull(state.errorMessage)
    }

    @Test
    fun `restoreSession preserves retry option on network failure`() = runTest {
        val repo = FakeAuthRepository(
            restoreResult = AuthResult.Error(AuthErrorType.NETWORK, "Network offline")
        )
        val vm = LoginViewModel(repo, enableInactivityTicker = false)

        val state = vm.uiState.value
        assertFalse(state.isRestoringSession)
        assertTrue(state.canRetryRestore)
        assertEquals(AuthErrorType.NETWORK, state.errorType)
        assertNull(state.session)
    }

    @Test
    fun `login validates non-empty username without spaces before hitting repository`() = runTest {
        val repo = FakeAuthRepository()
        val vm = LoginViewModel(repo, enableInactivityTicker = false)

        vm.onEmailChanged("   ")
        vm.onPasswordChanged("secret123")
        vm.login()

        assertEquals(0, repo.loginCalls)
        assertEquals(AuthErrorType.VALIDATION, vm.uiState.value.errorType)

        vm.onEmailChanged("bad id with spaces")
        vm.login()
        assertEquals(0, repo.loginCalls)
        assertEquals(AuthErrorType.VALIDATION, vm.uiState.value.errorType)
    }

    @Test
    fun `login accepts employee id and registration number usernames across all RBAC roles`() = runTest {
        val sampleIdentifiers = listOf(
            AppRole.SUPER_ADMIN to "saurabhsharma7707@gmail.com",
            AppRole.DEPT_ADMIN to "SU5001",
            AppRole.FACULTY to "SU5147",
            AppRole.STAFF to "SU6201",
            AppRole.READ_ONLY to "auditor_01",
            AppRole.STUDENT to "24BCA001"
        )
        sampleIdentifiers.forEach { (role, identifier) ->
            val repo = FakeAuthRepository(
                loginResult = AuthResult.Success(sampleSession(role, username = identifier))
            )
            val vm = LoginViewModel(repo, enableInactivityTicker = false)

            vm.onEmailChanged(identifier)
            vm.onPasswordChanged("MySecretPass")
            vm.togglePasswordVisibility()
            assertTrue(vm.uiState.value.isPasswordVisible)

            vm.login()

            val state = vm.uiState.value
            assertEquals(1, repo.loginCalls)
            assertEquals(role, state.session?.role)
            assertEquals(identifier, state.session?.loginIdentifier)
            assertEquals("", state.password)
            assertFalse(state.isPasswordVisible)
            assertNull(state.errorMessage)
        }
    }

    @Test
    fun `login surfaces invalid credentials and inactive account errors`() = runTest {
        val repo = FakeAuthRepository(
            loginResult = AuthResult.Error(AuthErrorType.INVALID_CREDENTIALS, "Invalid email or password.")
        )
        val vm = LoginViewModel(repo, enableInactivityTicker = false)
        vm.onEmailChanged("user@shooliniuniversity.com")
        vm.onPasswordChanged("wrong")
        vm.login()

        assertEquals(AuthErrorType.INVALID_CREDENTIALS, vm.uiState.value.errorType)
        assertEquals("Invalid email or password.", vm.uiState.value.errorMessage)

        repo.loginResult = AuthResult.Error(
            AuthErrorType.ACCOUNT_INACTIVE,
            "This account is inactive. Please contact the administrator."
        )
        vm.onPasswordChanged("still-blocked")
        vm.login()
        assertEquals(AuthErrorType.ACCOUNT_INACTIVE, vm.uiState.value.errorType)
    }

    @Test
    fun `session expiry event clears active session and informs user`() = runTest {
        val repo = FakeAuthRepository(
            restoreResult = AuthResult.Success(sampleSession(AppRole.FACULTY))
        )
        val vm = LoginViewModel(repo, enableInactivityTicker = false)
        assertNotNull(vm.uiState.value.session)

        repo.sessionEvents.emit(AuthSessionEvent.Expired("Your session has expired. Please sign in again."))

        val state = vm.uiState.value
        assertNull(state.session)
        assertEquals(AuthErrorType.SESSION_EXPIRED, state.errorType)
        assertTrue(state.errorMessage.orEmpty().contains("expired"))
    }

    @Test
    fun `inactivity timeout expires session on foreground resume`() = runTest {
        var currentTimeMs = 1_000L
        val repo = FakeAuthRepository(
            restoreResult = AuthResult.Success(sampleSession(AppRole.STAFF))
        )
        val vm = LoginViewModel(
            authRepository = repo,
            timeProvider = { currentTimeMs },
            inactivityTimeoutMs = 15L * 60L * 1000L,
            enableInactivityTicker = false
        )
        assertNotNull(vm.uiState.value.session)

        currentTimeMs += (15L * 60L * 1000L) + 1_000L
        vm.onAppForegrounded()

        assertEquals(1, repo.logoutCalls)
        assertNull(vm.uiState.value.session)
        assertEquals(AuthErrorType.SESSION_EXPIRED, vm.uiState.value.errorType)
    }

    @Test
    fun `logout clears active session`() = runTest {
        val repo = FakeAuthRepository(
            restoreResult = AuthResult.Success(sampleSession(AppRole.READ_ONLY))
        )
        val vm = LoginViewModel(repo, enableInactivityTicker = false)
        assertNotNull(vm.uiState.value.session)

        vm.logout()

        assertEquals(1, repo.logoutCalls)
        assertNull(vm.uiState.value.session)
        assertFalse(vm.uiState.value.isLoading)
    }

    @Test
    fun `sendPasswordReset supports username or email and changePassword validates minimum length`() = runTest {
        val repo = FakeAuthRepository()
        val vm = LoginViewModel(repo, enableInactivityTicker = false)

        vm.sendPasswordReset("   ")
        assertEquals("Enter a valid Username, Employee ID, Registration Number, or Email.", vm.uiState.value.resetFeedback)

        vm.sendPasswordReset("SU5147")
        assertEquals("Reset link sent to SU5147", vm.uiState.value.resetFeedback)

        vm.changePassword("123")
        assertEquals("Password must be at least 6 characters.", vm.uiState.value.resetFeedback)

        vm.changePassword("StrongPass123")
        assertEquals("Password updated", vm.uiState.value.resetFeedback)
    }

    private fun sampleSession(role: AppRole, username: String = "SU5147") = UserSession(
        userId = "user-123",
        email = "user@shooliniuniversity.com",
        fullName = "Dr. Test User",
        role = role,
        status = "active",
        username = username
    )

    private class FakeAuthRepository(
        var restoreResult: AuthResult = AuthResult.Unauthenticated,
        var validateResult: AuthResult = AuthResult.Unauthenticated,
        var loginResult: AuthResult = AuthResult.Unauthenticated
    ) : AuthRepository {
        val sessionEvents = MutableSharedFlow<AuthSessionEvent>()
        var loginCalls = 0
        var logoutCalls = 0

        override fun observeSessionEvents(): Flow<AuthSessionEvent> = sessionEvents
        override suspend fun restoreSession(): AuthResult = restoreResult
        override suspend fun validateActiveSession(): AuthResult = validateResult
        override suspend fun login(email: String, password: String): AuthResult {
            loginCalls++
            return loginResult
        }

        override suspend fun sendPasswordReset(email: String): PasswordResetResult =
            PasswordResetResult.Success("Reset link sent to $email")

        override suspend fun changePassword(newPassword: String): PasswordResetResult =
            PasswordResetResult.Success("Password updated")

        override suspend fun logout() {
            logoutCalls++
        }
    }
}
