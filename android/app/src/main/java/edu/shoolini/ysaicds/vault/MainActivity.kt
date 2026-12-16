package edu.shoolini.ysaicds.vault

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import edu.shoolini.ysaicds.vault.feature.auth.LoginScreen
import edu.shoolini.ysaicds.vault.feature.auth.LoginViewModel
import edu.shoolini.ysaicds.vault.feature.dashboard.DashboardViewModel
import edu.shoolini.ysaicds.vault.feature.documents.DocumentRepositoryViewModel
import edu.shoolini.ysaicds.vault.feature.faculty.FacultyManagementViewModel
import edu.shoolini.ysaicds.vault.feature.operations.OperationsViewModel
import edu.shoolini.ysaicds.vault.feature.phd.PhdManagementViewModel
import edu.shoolini.ysaicds.vault.feature.staff.StaffManagementViewModel
import edu.shoolini.ysaicds.vault.feature.students.StudentManagementViewModel
import edu.shoolini.ysaicds.vault.feature.students.StudentPortalViewModel
import edu.shoolini.ysaicds.vault.feature.users.UserManagementViewModel
import edu.shoolini.ysaicds.vault.ui.VaultMainShell
import edu.shoolini.ysaicds.vault.ui.theme.VaultTealDark
import edu.shoolini.ysaicds.vault.ui.theme.VaultTealPrimary
import edu.shoolini.ysaicds.vault.ui.theme.YsaicdsVaultTheme

/**
 * Single-activity Compose entry point for YSAICDS Vault Android.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            YsaicdsVaultAppRoot()
        }
    }
}

@Composable
private fun YsaicdsVaultAppRoot(
    loginViewModel: LoginViewModel = viewModel(factory = LoginViewModel.Factory),
    dashboardViewModel: DashboardViewModel = viewModel(factory = DashboardViewModel.Factory)
) {
    val systemDark = isSystemInDarkTheme()
    var isDarkTheme by rememberSaveable { mutableStateOf(systemDark) }
    val uiState by loginViewModel.uiState.collectAsState()
    val dashboardState by dashboardViewModel.uiState.collectAsState()
    val lifecycleOwner = LocalLifecycleOwner.current

    val refreshDashboardOnMutation: () -> Unit = remember(loginViewModel, dashboardViewModel) {
        {
            loginViewModel.uiState.value.session?.let { currentSession ->
                dashboardViewModel.refresh(currentSession)
            }
        }
    }

    val studentViewModel: StudentManagementViewModel = viewModel(
        factory = remember(refreshDashboardOnMutation) {
            StudentManagementViewModel.provideFactory(onStudentsChanged = refreshDashboardOnMutation)
        }
    )
    val phdViewModel: PhdManagementViewModel = viewModel(
        factory = remember(refreshDashboardOnMutation) {
            PhdManagementViewModel.provideFactory(onScholarsChanged = refreshDashboardOnMutation)
        }
    )
    val facultyViewModel: FacultyManagementViewModel = viewModel(
        factory = remember(refreshDashboardOnMutation) {
            FacultyManagementViewModel.provideFactory(onDirectoryChanged = refreshDashboardOnMutation)
        }
    )
    val staffViewModel: StaffManagementViewModel = viewModel(
        factory = remember(refreshDashboardOnMutation) {
            StaffManagementViewModel.provideFactory(onDirectoryChanged = refreshDashboardOnMutation)
        }
    )
    val documentViewModel: DocumentRepositoryViewModel = viewModel(
        factory = remember(refreshDashboardOnMutation) {
            DocumentRepositoryViewModel.provideFactory(onDocumentsChanged = refreshDashboardOnMutation)
        }
    )
    val operationsViewModel: OperationsViewModel = viewModel(
        factory = remember(refreshDashboardOnMutation) {
            OperationsViewModel.provideFactory(onNoticesChanged = refreshDashboardOnMutation)
        }
    )
    val userManagementViewModel: UserManagementViewModel = viewModel(
        factory = UserManagementViewModel.Factory
    )
    val studentPortalViewModel: StudentPortalViewModel = viewModel(
        factory = StudentPortalViewModel.Factory
    )

    val studentState by studentViewModel.uiState.collectAsState()
    val phdState by phdViewModel.uiState.collectAsState()
    val facultyState by facultyViewModel.uiState.collectAsState()
    val staffState by staffViewModel.uiState.collectAsState()
    val documentState by documentViewModel.uiState.collectAsState()
    val operationsState by operationsViewModel.uiState.collectAsState()

    val activeSession = uiState.session

    LaunchedEffect(activeSession?.userId) {
        if (activeSession != null) {
            if (!activeSession.role.isStudentOnly) {
                dashboardViewModel.ensureLoaded(activeSession)
                operationsViewModel.loadNoticesAndDeadlines(activeSession)
            } else {
                studentPortalViewModel.ensureLoaded(activeSession)
            }
        } else {
            dashboardViewModel.clear()
            studentViewModel.clear()
            phdViewModel.clear()
            facultyViewModel.clear()
            staffViewModel.clear()
            documentViewModel.clear()
            operationsViewModel.clear()
            userManagementViewModel.clear()
            studentPortalViewModel.clear()
        }
    }

    LaunchedEffect(
        dashboardState.isUnauthorized,
        studentState.isUnauthorized,
        phdState.isUnauthorized,
        facultyState.isUnauthorized,
        staffState.isUnauthorized,
        documentState.isUnauthorized,
        operationsState.isUnauthorized
    ) {
        if ((dashboardState.isUnauthorized ||
                studentState.isUnauthorized ||
                phdState.isUnauthorized ||
                facultyState.isUnauthorized ||
                staffState.isUnauthorized ||
                documentState.isUnauthorized ||
                operationsState.isUnauthorized) &&
            activeSession != null
        ) {
            loginViewModel.onAppForegrounded()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                loginViewModel.onAppForegrounded()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    YsaicdsVaultTheme(darkTheme = isDarkTheme) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            when {
                uiState.isRestoringSession -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = CircleShape,
                            border = BorderStroke(2.dp, VaultTealPrimary),
                            color = Color.White,
                            modifier = Modifier.size(92.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.ysaicds_logo),
                                contentDescription = stringResource(id = R.string.app_name),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(CircleShape)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = stringResource(id = R.string.app_name),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(id = R.string.app_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = VaultTealDark,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        CircularProgressIndicator()
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Verifying encrypted Vault session...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} • ${BuildConfig.BUILD_MAINTAINER}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                activeSession != null -> {
                    VaultMainShell(
                        session = activeSession,
                        dashboardState = dashboardState,
                        studentViewModel = studentViewModel,
                        phdViewModel = phdViewModel,
                        facultyViewModel = facultyViewModel,
                        staffViewModel = staffViewModel,
                        documentViewModel = documentViewModel,
                        operationsViewModel = operationsViewModel,
                        userManagementViewModel = userManagementViewModel,
                        studentPortalViewModel = studentPortalViewModel,
                        statusNotice = uiState.statusNotice,
                        isDarkTheme = isDarkTheme,
                        isSigningOut = uiState.isLoading,
                        isSendingPasswordReset = uiState.isSendingReset,
                        passwordResetFeedback = uiState.resetFeedback,
                        onUserInteraction = loginViewModel::recordUserInteraction,
                        onToggleTheme = { isDarkTheme = !isDarkTheme },
                        onRefreshDashboard = { dashboardViewModel.refresh(activeSession) },
                        onSendSettingsPasswordReset = {
                            loginViewModel.recordUserInteraction()
                            loginViewModel.sendPasswordReset(activeSession.email)
                        },
                        onChangePassword = { newPwd ->
                            loginViewModel.recordUserInteraction()
                            loginViewModel.changePassword(newPwd)
                        },
                        onLogoutClick = {
                            operationsViewModel.clear()
                            documentViewModel.clear()
                            facultyViewModel.clear()
                            staffViewModel.clear()
                            phdViewModel.clear()
                            studentViewModel.clear()
                            dashboardViewModel.clear()
                            userManagementViewModel.clear()
                            studentPortalViewModel.clear()
                            loginViewModel.logout()
                        }
                    )
                }

                else -> {
                    LoginScreen(
                        uiState = uiState,
                        isDarkTheme = isDarkTheme,
                        onToggleTheme = { isDarkTheme = !isDarkTheme },
                        onEmailChanged = loginViewModel::onEmailChanged,
                        onPasswordChanged = loginViewModel::onPasswordChanged,
                        onTogglePasswordVisibility = loginViewModel::togglePasswordVisibility,
                        onLoginClick = loginViewModel::login,
                        onRetryRestoreClick = loginViewModel::restoreSession,
                        onSendPasswordReset = { targetEmail -> loginViewModel.sendPasswordReset(targetEmail) },
                        onDismissResetFeedback = loginViewModel::clearResetFeedback
                    )
                }
            }
        }
    }
}
