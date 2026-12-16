package edu.shoolini.ysaicds.vault.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SupervisorAccount
import androidx.compose.material.icons.outlined.TableView
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import edu.shoolini.ysaicds.vault.R
import edu.shoolini.ysaicds.vault.core.model.GlobalSearchKind
import edu.shoolini.ysaicds.vault.core.model.StudentCategory
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.feature.dashboard.DashboardScreen
import edu.shoolini.ysaicds.vault.feature.dashboard.DashboardUiState
import edu.shoolini.ysaicds.vault.feature.documents.DocumentRepositoryViewModel
import edu.shoolini.ysaicds.vault.feature.faculty.FacultyManagementViewModel
import edu.shoolini.ysaicds.vault.feature.operations.ActivityLogsDialog
import edu.shoolini.ysaicds.vault.feature.operations.DepartmentNoticesDialog
import edu.shoolini.ysaicds.vault.feature.operations.GlobalSearchDialog
import edu.shoolini.ysaicds.vault.feature.operations.OperationsViewModel
import edu.shoolini.ysaicds.vault.feature.operations.TemplatesHubDialog
import edu.shoolini.ysaicds.vault.feature.operations.destinationForSearchKind
import edu.shoolini.ysaicds.vault.feature.phd.PhdManagementViewModel
import edu.shoolini.ysaicds.vault.feature.staff.StaffManagementViewModel
import edu.shoolini.ysaicds.vault.feature.students.StudentManagementViewModel
import edu.shoolini.ysaicds.vault.feature.students.StudentPortalViewModel
import edu.shoolini.ysaicds.vault.feature.users.UserManagementViewModel
import edu.shoolini.ysaicds.vault.ui.components.openVaultBytesWithSystemViewer
import edu.shoolini.ysaicds.vault.ui.navigation.NavSection
import edu.shoolini.ysaicds.vault.ui.navigation.RoleNavigationPolicy
import edu.shoolini.ysaicds.vault.ui.navigation.VaultDestination
import edu.shoolini.ysaicds.vault.ui.settings.SettingsScreen
import edu.shoolini.ysaicds.vault.ui.theme.VaultTealDark
import kotlinx.coroutines.launch

/**
 * Primary Material 3 navigation shell combining a responsive Drawer (all 8 YSAICDS modules),
 * Workspace Tools (Global Search, Notices, Templates, Activity Logs), and mobile Bottom Bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultMainShell(
    session: UserSession,
    dashboardState: DashboardUiState,
    studentViewModel: StudentManagementViewModel,
    phdViewModel: PhdManagementViewModel,
    facultyViewModel: FacultyManagementViewModel,
    staffViewModel: StaffManagementViewModel,
    documentViewModel: DocumentRepositoryViewModel,
    operationsViewModel: OperationsViewModel,
    userManagementViewModel: UserManagementViewModel,
    studentPortalViewModel: StudentPortalViewModel,
    statusNotice: String?,
    isDarkTheme: Boolean,
    isSigningOut: Boolean,
    isSendingPasswordReset: Boolean,
    passwordResetFeedback: String?,
    onUserInteraction: () -> Unit,
    onToggleTheme: () -> Unit,
    onRefreshDashboard: () -> Unit,
    onSendSettingsPasswordReset: () -> Unit,
    onChangePassword: (String) -> Unit,
    onLogoutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val studentState by studentViewModel.uiState.collectAsState()
    val phdState by phdViewModel.uiState.collectAsState()
    val facultyState by facultyViewModel.uiState.collectAsState()
    val staffState by staffViewModel.uiState.collectAsState()
    val documentState by documentViewModel.uiState.collectAsState()
    val operationsState by operationsViewModel.uiState.collectAsState()
    val userMgmtState by userManagementViewModel.uiState.collectAsState()
    val studentPortalState by studentPortalViewModel.uiState.collectAsState()

    val visibleDestinations = RoleNavigationPolicy.visibleDestinations(session.role)
    val bottomDestinations = RoleNavigationPolicy.bottomBarDestinations(session.role)
    val defaultDestination = RoleNavigationPolicy.defaultDestinationFor(session.role)

    var currentRoute by rememberSaveable(session.userId) {
        mutableStateOf(defaultDestination.route)
    }
    val currentDestination = visibleDestinations.firstOrNull { it.route == currentRoute }
        ?: defaultDestination

    LaunchedEffect(currentDestination, session.userId) {
        when (currentDestination) {
            VaultDestination.UG_STUDENTS -> studentViewModel.ensureLoaded(StudentCategory.UG, session)
            VaultDestination.PG_STUDENTS -> studentViewModel.ensureLoaded(StudentCategory.PG, session)
            VaultDestination.PHD_SCHOLARS -> phdViewModel.ensureLoaded(session)
            VaultDestination.FACULTY_MEMBERS -> facultyViewModel.ensureLoaded(session)
            VaultDestination.STAFF_DIRECTORY -> staffViewModel.ensureLoaded(session)
            VaultDestination.DOCUMENT_REPOSITORY -> documentViewModel.ensureLoaded(session)
            VaultDestination.USER_MANAGEMENT -> userManagementViewModel.ensureLoaded(session)
            VaultDestination.STUDENT_PORTAL -> studentPortalViewModel.ensureLoaded(session)
            else -> Unit
        }
    }

    val context = LocalContext.current
    LaunchedEffect(operationsState.openedFile) {
        val opened = operationsState.openedFile ?: return@LaunchedEffect
        openVaultBytesWithSystemViewer(context, opened.fileName, opened.bytes)
        operationsViewModel.consumeOpenedFile()
    }

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    fun navigateTo(destination: VaultDestination) {
        onUserInteraction()
        currentRoute = if (RoleNavigationPolicy.canAccess(session.role, destination)) {
            destination.route
        } else {
            defaultDestination.route
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        modifier = modifier,
        drawerContent = {
            ModalDrawerSheet {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ysaicds_logo),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                        )
                        Column {
                            Text(
                                text = stringResource(id = R.string.app_name),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = session.role.displayLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = VaultTealDark,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    NavSection.entries.forEach { section ->
                        val items = visibleDestinations.filter { it.section == section }
                        if (items.isNotEmpty()) {
                            Text(
                                text = section.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
                            )
                            items.forEach { destination ->
                                NavigationDrawerItem(
                                    label = { Text(destination.title) },
                                    selected = destination == currentDestination,
                                    icon = { Icon(iconForDestination(destination), contentDescription = null) },
                                    onClick = {
                                        navigateTo(destination)
                                        scope.launch { drawerState.close() }
                                    },
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }

                    if (session.role.canAccessDirectoryModules) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                        Text(
                            text = "WORKSPACE TOOLS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 6.dp)
                        )
                        NavigationDrawerItem(
                            label = { Text("Global Search") },
                            selected = false,
                            icon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            onClick = {
                                scope.launch { drawerState.close() }
                                operationsViewModel.openGlobalSearch(session)
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                        )
                        NavigationDrawerItem(
                            label = { Text("Notices & Deadlines") },
                            selected = false,
                            icon = { Icon(Icons.Outlined.Notifications, contentDescription = null) },
                            onClick = {
                                scope.launch { drawerState.close() }
                                operationsViewModel.openNoticesSheet(session)
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                        )
                        NavigationDrawerItem(
                            label = { Text("Templates & Excel Formats") },
                            selected = false,
                            icon = { Icon(Icons.Outlined.TableView, contentDescription = null) },
                            onClick = {
                                scope.launch { drawerState.close() }
                                operationsViewModel.openTemplatesSheet(session)
                            },
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                        )
                        if (session.role.canViewSystemLogs) {
                            NavigationDrawerItem(
                                label = { Text("Activity Logs (Super Admin)") },
                                selected = false,
                                icon = { Icon(Icons.Outlined.History, contentDescription = null) },
                                onClick = {
                                    scope.launch { drawerState.close() }
                                    operationsViewModel.openActivityLogsSheet(session)
                                },
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                            )
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                    NavigationDrawerItem(
                        label = { Text(if (isSigningOut) "Signing Out..." else "Sign Out") },
                        selected = false,
                        icon = { Icon(Icons.AutoMirrored.Outlined.Logout, contentDescription = null) },
                        onClick = {
                            if (!isSigningOut) {
                                scope.launch { drawerState.close() }
                                onLogoutClick()
                            }
                        },
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }
        }
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onUserInteraction
                ),
            topBar = {
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = {
                            onUserInteraction()
                            scope.launch { drawerState.open() }
                        }) {
                            Icon(Icons.Outlined.Menu, contentDescription = "Open navigation menu")
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = currentDestination.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${session.displayName} • ${session.role.displayLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        if (session.role.canAccessDirectoryModules) {
                            IconButton(onClick = {
                                onUserInteraction()
                                operationsViewModel.openGlobalSearch(session)
                            }) {
                                Icon(Icons.Outlined.Search, contentDescription = "Global search")
                            }
                            IconButton(onClick = {
                                onUserInteraction()
                                operationsViewModel.openNoticesSheet(session)
                            }) {
                                BadgedBox(
                                    badge = {
                                        if (operationsState.unreadNotificationsCount > 0) {
                                            Badge { Text(operationsState.unreadNotificationsCount.toString()) }
                                        }
                                    }
                                ) {
                                    Icon(Icons.Outlined.Notifications, contentDescription = "Notices & alerts")
                                }
                            }
                        }
                        if (currentDestination != VaultDestination.SETTINGS) {
                            IconButton(
                                onClick = {
                                    onUserInteraction()
                                    when (currentDestination) {
                                        VaultDestination.UG_STUDENTS -> studentViewModel.refresh(StudentCategory.UG, session)
                                        VaultDestination.PG_STUDENTS -> studentViewModel.refresh(StudentCategory.PG, session)
                                        VaultDestination.PHD_SCHOLARS -> phdViewModel.refresh(session)
                                        VaultDestination.FACULTY_MEMBERS -> facultyViewModel.refresh(session)
                                        VaultDestination.STAFF_DIRECTORY -> staffViewModel.refresh(session)
                                        VaultDestination.DOCUMENT_REPOSITORY -> documentViewModel.refresh(session)
                                        VaultDestination.USER_MANAGEMENT -> userManagementViewModel.refresh(session)
                                        VaultDestination.STUDENT_PORTAL -> studentPortalViewModel.refresh(session)
                                        VaultDestination.DASHBOARD -> onRefreshDashboard()
                                        VaultDestination.SETTINGS -> Unit
                                    }
                                },
                                enabled = !dashboardState.isRefreshing &&
                                    !studentState.isRefreshing &&
                                    !phdState.isRefreshing &&
                                    !facultyState.isRefreshing &&
                                    !staffState.isRefreshing &&
                                    !documentState.isRefreshing &&
                                    !userMgmtState.isRefreshing &&
                                    !studentPortalState.isRefreshing
                            ) {
                                Icon(Icons.Outlined.Refresh, contentDescription = "Refresh")
                            }
                        }
                        IconButton(onClick = {
                            onUserInteraction()
                            onToggleTheme()
                        }) {
                            Icon(
                                imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                contentDescription = "Toggle theme"
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            bottomBar = {
                NavigationBar {
                    bottomDestinations.forEach { destination ->
                        NavigationBarItem(
                            selected = destination == currentDestination,
                            onClick = { navigateTo(destination) },
                            icon = { Icon(iconForDestination(destination), contentDescription = destination.title) },
                            label = {
                                Text(
                                    text = destination.shortLabel,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                AnimatedVisibility(visible = !statusNotice.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WifiOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = statusNotice.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                when (currentDestination) {
                    VaultDestination.DASHBOARD -> {
                        DashboardScreen(
                            session = session,
                            uiState = dashboardState,
                            onRefreshClick = onRefreshDashboard,
                            onNavigate = ::navigateTo,
                            notices = operationsState.notices,
                            unreadNotificationsCount = operationsState.unreadNotificationsCount,
                            onOpenGlobalSearch = { onUserInteraction(); operationsViewModel.openGlobalSearch(session) },
                            onOpenNotices = { onUserInteraction(); operationsViewModel.openNoticesSheet(session) },
                            onOpenTemplates = { onUserInteraction(); operationsViewModel.openTemplatesSheet(session) },
                            onOpenActivityLogs = { onUserInteraction(); operationsViewModel.openActivityLogsSheet(session) }
                        )
                    }

                    VaultDestination.UG_STUDENTS -> {
                        StudentRoute(
                            category = StudentCategory.UG,
                            session = session,
                            uiState = studentState,
                            viewModel = studentViewModel,
                            onUserInteraction = onUserInteraction,
                            onNavigate = ::navigateTo
                        )
                    }

                    VaultDestination.PG_STUDENTS -> {
                        StudentRoute(
                            category = StudentCategory.PG,
                            session = session,
                            uiState = studentState,
                            viewModel = studentViewModel,
                            onUserInteraction = onUserInteraction,
                            onNavigate = ::navigateTo
                        )
                    }

                    VaultDestination.PHD_SCHOLARS -> {
                        PhdRoute(
                            session = session,
                            uiState = phdState,
                            viewModel = phdViewModel,
                            onUserInteraction = onUserInteraction
                        )
                    }

                    VaultDestination.FACULTY_MEMBERS -> {
                        FacultyRoute(
                            session = session,
                            uiState = facultyState,
                            viewModel = facultyViewModel,
                            onUserInteraction = onUserInteraction,
                            onOpenStudentProfile = { mapped ->
                                when (mapped.category) {
                                    "PhD" -> {
                                        phdViewModel.openScholarByRegNo(mapped.regNo, session)
                                        navigateTo(VaultDestination.PHD_SCHOLARS)
                                    }
                                    "PG" -> {
                                        studentViewModel.openStudentByRegNo(StudentCategory.PG, mapped.regNo, session)
                                        navigateTo(VaultDestination.PG_STUDENTS)
                                    }
                                    else -> {
                                        studentViewModel.openStudentByRegNo(StudentCategory.UG, mapped.regNo, session)
                                        navigateTo(VaultDestination.UG_STUDENTS)
                                    }
                                }
                            }
                        )
                    }

                    VaultDestination.STAFF_DIRECTORY -> {
                        StaffRoute(
                            session = session,
                            uiState = staffState,
                            viewModel = staffViewModel,
                            onUserInteraction = onUserInteraction
                        )
                    }

                    VaultDestination.DOCUMENT_REPOSITORY -> {
                        DocumentRepositoryRoute(
                            session = session,
                            uiState = documentState,
                            viewModel = documentViewModel,
                            onUserInteraction = onUserInteraction
                        )
                    }

                    VaultDestination.USER_MANAGEMENT -> {
                        UserManagementRoute(
                            session = session,
                            uiState = userMgmtState,
                            viewModel = userManagementViewModel,
                            onUserInteraction = onUserInteraction
                        )
                    }

                    VaultDestination.STUDENT_PORTAL -> {
                        StudentPortalRoute(
                            session = session,
                            uiState = studentPortalState,
                            viewModel = studentPortalViewModel,
                            onUserInteraction = onUserInteraction
                        )
                    }

                    VaultDestination.SETTINGS -> {
                        SettingsScreen(
                            session = session,
                            isDarkTheme = isDarkTheme,
                            isSigningOut = isSigningOut,
                            isSendingReset = isSendingPasswordReset,
                            resetFeedback = passwordResetFeedback,
                            onToggleTheme = onToggleTheme,
                            onSendPasswordReset = onSendSettingsPasswordReset,
                            onChangePassword = onChangePassword,
                            onOpenUserManagement = {
                                onUserInteraction()
                                navigateTo(VaultDestination.USER_MANAGEMENT)
                            },
                            onOpenActivityLogs = { onUserInteraction(); operationsViewModel.openActivityLogsSheet(session) },
                            onLogoutClick = onLogoutClick
                        )
                    }
                }
            }
        }
    }

    if (operationsState.showGlobalSearchDialog) {
        GlobalSearchDialog(
            uiState = operationsState,
            onQueryChanged = operationsViewModel::onGlobalSearchQueryChanged,
            onKindSelected = operationsViewModel::onGlobalSearchKindSelected,
            onResultClick = { item ->
                operationsViewModel.closeGlobalSearch()
                val targetDest = destinationForSearchKind(item.kind)
                if (targetDest != null) {
                    navigateTo(targetDest)
                } else if (item.kind == GlobalSearchKind.TEMPLATE) {
                    operationsViewModel.openTemplatesSheet(session)
                } else if (item.kind == GlobalSearchKind.NOTICE) {
                    operationsViewModel.openNoticesSheet(session)
                }
            },
            onDismiss = operationsViewModel::closeGlobalSearch
        )
    }

    if (operationsState.showNoticesSheet) {
        DepartmentNoticesDialog(
            session = session,
            uiState = operationsState,
            onCreateOrUpdateNotice = { id, title, desc, cat, exp ->
                operationsViewModel.createOrUpdateNotice(id, title, desc, cat, exp, session)
            },
            onDeleteNotice = { n -> operationsViewModel.deleteNotice(n, session) },
            onDismiss = operationsViewModel::closeNoticesSheet
        )
    }

    if (operationsState.showTemplatesSheet) {
        TemplatesHubDialog(
            uiState = operationsState,
            onSearchChanged = operationsViewModel::onTemplateSearchChanged,
            onDownloadTemplate = operationsViewModel::downloadTemplate,
            onDownloadExcelTemplate = operationsViewModel::openExcelTemplate,
            onDismiss = operationsViewModel::closeTemplatesSheet
        )
    }

    if (operationsState.showActivityLogsSheet) {
        ActivityLogsDialog(
            uiState = operationsState,
            onFilterChanged = operationsViewModel::onActivityLogFilterChanged,
            onDismiss = operationsViewModel::closeActivityLogsSheet
        )
    }
}

private fun iconForDestination(destination: VaultDestination): ImageVector {
    return when (destination) {
        VaultDestination.DASHBOARD -> Icons.Outlined.Dashboard
        VaultDestination.UG_STUDENTS -> Icons.Outlined.School
        VaultDestination.PG_STUDENTS -> Icons.Outlined.School
        VaultDestination.PHD_SCHOLARS -> Icons.Outlined.SupervisorAccount
        VaultDestination.FACULTY_MEMBERS -> Icons.Outlined.Person
        VaultDestination.STAFF_DIRECTORY -> Icons.Outlined.Groups
        VaultDestination.DOCUMENT_REPOSITORY -> Icons.Outlined.Description
        VaultDestination.SETTINGS -> Icons.Outlined.Settings
        VaultDestination.USER_MANAGEMENT -> Icons.Outlined.ManageAccounts
        VaultDestination.STUDENT_PORTAL -> Icons.Outlined.School
    }
}
