package edu.shoolini.ysaicds.vault.feature.phd

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SupervisorAccount
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import edu.shoolini.ysaicds.vault.core.model.AppRole
import edu.shoolini.ysaicds.vault.core.model.FacultyPhdCount
import edu.shoolini.ysaicds.vault.core.model.PhdDetailTab
import edu.shoolini.ysaicds.vault.core.model.PhdFacultySupervisorOption
import edu.shoolini.ysaicds.vault.core.model.PhdListTab
import edu.shoolini.ysaicds.vault.core.model.PhdMarksRecord
import edu.shoolini.ysaicds.vault.core.model.PhdProgressReport
import edu.shoolini.ysaicds.vault.core.model.PhdScholarProcessor
import edu.shoolini.ysaicds.vault.core.model.PhdScholarRecord
import edu.shoolini.ysaicds.vault.core.model.PhdScholarStatus
import edu.shoolini.ysaicds.vault.core.model.PhdVaultCategory
import edu.shoolini.ysaicds.vault.core.model.PhdVaultStage
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.core.util.VaultExcelEngine
import edu.shoolini.ysaicds.vault.core.util.VaultPrintManager
import edu.shoolini.ysaicds.vault.ui.components.EXCEL_PICKER_MIME_TYPES
import edu.shoolini.ysaicds.vault.ui.components.EXCEL_XLSX_MIME
import edu.shoolini.ysaicds.vault.ui.components.openVaultBytesWithSystemViewer
import edu.shoolini.ysaicds.vault.ui.components.readUriBytesAndName
import edu.shoolini.ysaicds.vault.ui.components.writeBytesToUri
import edu.shoolini.ysaicds.vault.ui.theme.StatusDangerBgLight
import edu.shoolini.ysaicds.vault.ui.theme.StatusDangerLight
import edu.shoolini.ysaicds.vault.ui.theme.StatusSuccessBgLight
import edu.shoolini.ysaicds.vault.ui.theme.StatusSuccessLight
import edu.shoolini.ysaicds.vault.ui.theme.VaultTealDark
import edu.shoolini.ysaicds.vault.ui.theme.VaultTealPrimary
import kotlinx.coroutines.delay

/**
 * Complete native PhD Scholar Management screen implementing Web PhD Module parity:
 * seniority-wise sorting by Registration No, Present/Past tabs, Faculty-wise counts,
 * full scholar profile, RGC details, timeline milestones, semester marks/progress reports,
 * and all PhD Document Vault categories backed by Supabase Storage.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PhdManagementScreen(
    session: UserSession,
    uiState: PhdManagementUiState,
    onRefreshClick: () -> Unit,
    onTabSelected: (PhdListTab) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onSupervisorFilterToggled: (String) -> Unit,
    onPastStatusSelected: (PhdScholarStatus?) -> Unit,
    onAdmissionYearSelected: (String) -> Unit,
    onExitYearSelected: (String) -> Unit,
    onClearFilters: () -> Unit,
    onToggleFacultyBreakdown: () -> Unit,
    onOpenScholarDetail: (PhdScholarRecord) -> Unit,
    onSelectDetailTab: (PhdDetailTab) -> Unit,
    onCloseScholarDetail: () -> Unit,
    onAddScholarClick: () -> Unit,
    onEditScholarClick: (PhdScholarRecord) -> Unit,
    onCloseEditor: () -> Unit,
    onSaveScholar: (
        regNo: String,
        name: String,
        email: String,
        mobile: String,
        specialization: String,
        courseName: String,
        designation: String,
        phdType: String,
        supervisor: String,
        coSupervisor: String,
        admissionYear: String,
        exitYear: String,
        status: PhdScholarStatus
    ) -> Unit,
    onRequestArchiveScholar: (PhdScholarRecord) -> Unit,
    onCancelArchiveScholar: () -> Unit,
    onUpdateScholarStatus: (PhdScholarRecord, PhdScholarStatus, String, String) -> Unit,
    onToggleSemesterProgress: (PhdScholarRecord, String, Boolean, String) -> Unit,
    onUploadVaultDocument: (PhdScholarRecord, PhdVaultCategory, String, ByteArray, Int?) -> Unit,
    onOpenDocument: (String, String) -> Unit,
    onPrintDocument: (String, String) -> Unit = { _, _ -> },
    onConsumeOpenedDocument: () -> Unit,
    onConsumePrintDocument: () -> Unit = {},
    onImportExcel: (String, ByteArray) -> Unit = { _, _ -> },
    onRequestDeleteScholar: (PhdScholarRecord) -> Unit,
    onConfirmDeleteScholar: () -> Unit,
    onCancelDeleteScholar: () -> Unit,
    onClearActionMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val canAddPhd = session.canAddPhd
    val canEditPhd = session.canEditPhd
    val canDeletePhd = session.canDeletePhd
    val canImportPhd = canAddPhd || canEditPhd
    val canExportPhd = session.canExportPhd
    val canUploadPhdDocs = session.canUploadPhdDocs
    val canDownloadPhdDocs = session.canDownloadPhdDocs
    val canPrintPhdDocs = session.canPrintVaultDocs
    val canViewPhdProfile = session.canViewPhdProfile
    val canViewPhdSupervisors = session.canViewPhdSupervisors
    val canViewPhdVault = session.canViewPhdVault
    val canViewPhdMarks = session.canViewPhdMarks
    val canViewPhdProgress = session.canViewPhdProgress
    val isSuperAdmin = session.role == AppRole.SUPER_ADMIN
    var localDocumentNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(uiState.actionMessage) {
        if (!uiState.actionMessage.isNullOrBlank()) {
            delay(3500)
            onClearActionMessage()
        }
    }

    LaunchedEffect(localDocumentNotice) {
        if (!localDocumentNotice.isNullOrBlank()) {
            delay(3500)
            localDocumentNotice = null
        }
    }

    // Open downloaded Vault document via Android FileProvider
    LaunchedEffect(uiState.openedDocument) {
        val doc = uiState.openedDocument ?: return@LaunchedEffect
        val openErr = openVaultBytesWithSystemViewer(context, doc.fileName, doc.bytes)
        if (openErr != null) {
            localDocumentNotice = openErr
        }
        onConsumeOpenedDocument()
    }

    // Print downloaded Vault document via native PrintManager
    LaunchedEffect(uiState.printDocument) {
        val doc = uiState.printDocument ?: return@LaunchedEffect
        val err = VaultPrintManager.printBytes(context, doc.fileName, doc.fileName, doc.bytes)
        if (err != null) {
            localDocumentNotice = err
        }
        onConsumePrintDocument()
    }

    val excelImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && canImportPhd) {
            val picked = readUriBytesAndName(context, uri)
            if (picked != null) {
                onImportExcel(picked.first, picked.second)
            } else {
                localDocumentNotice = "Unable to read the selected spreadsheet."
            }
        }
    }

    val excelExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(EXCEL_XLSX_MIME)
    ) { uri ->
        if (uri != null) {
            val bytes = VaultExcelEngine.exportPhdScholarsXlsx(uiState.filteredScholars)
            val err = writeBytesToUri(context, uri, bytes)
            localDocumentNotice = err ?: "Exported ${uiState.filteredScholars.size} PhD scholars to Excel (.xlsx)."
        }
    }

    // File picker state for uploading into Vault slots or Semester Marks
    var pendingUploadCategory by remember { mutableStateOf<PhdVaultCategory?>(null) }
    var pendingMarksSemester by remember { mutableStateOf<Int?>(null) }
    var showMarksSemesterDialog by remember { mutableStateOf(false) }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val scholar = uiState.selectedScholar
        val category = pendingUploadCategory
        val sem = pendingMarksSemester
        pendingUploadCategory = null
        pendingMarksSemester = null
        if (uri != null && scholar != null && category != null) {
            val picked = readUriBytesAndName(context, uri)
            if (picked == null) {
                localDocumentNotice = "Unable to read the selected file."
            } else {
                onUploadVaultDocument(scholar, category, picked.first, picked.second, sem)
            }
        }
    }

    fun launchVaultUpload(category: PhdVaultCategory) {
        if (!canUploadPhdDocs) return
        if (category == PhdVaultCategory.PHD_MARKS_SEMESTER_WISE) {
            showMarksSemesterDialog = true
        } else {
            pendingUploadCategory = category
            pendingMarksSemester = null
            filePickerLauncher.launch(arrayOf("application/pdf", "image/*"))
        }
    }

    val bannerText = localDocumentNotice ?: uiState.actionMessage

    BackHandler(enabled = uiState.selectedScholar != null) {
        onCloseScholarDetail()
    }

    Box(modifier = modifier.fillMaxSize()) {
        val activeDetailScholar = if (canViewPhdProfile) uiState.selectedScholar else null
        if (activeDetailScholar != null) {
            PhdScholarDetailView(
                scholar = activeDetailScholar,
                activeTab = uiState.selectedDetailTab,
                bannerText = bannerText,
                canEditPhd = canEditPhd,
                canDeletePhd = canDeletePhd,
                canUploadPhdDocs = canUploadPhdDocs,
                canDownloadPhdDocs = canDownloadPhdDocs,
                canPrintPhdDocs = canPrintPhdDocs,
                canViewPhdSupervisors = canViewPhdSupervisors,
                canViewPhdVault = canViewPhdVault,
                canViewPhdMarks = canViewPhdMarks,
                canViewPhdProgress = canViewPhdProgress,
                isSuperAdmin = isSuperAdmin,
                isMutating = uiState.isMutating,
                isOpeningDocument = uiState.isOpeningDocument,
                onBackClick = onCloseScholarDetail,
                onSelectTab = onSelectDetailTab,
                onEditClick = { onEditScholarClick(activeDetailScholar) },
                onArchiveClick = { onRequestArchiveScholar(activeDetailScholar) },
                onRestoreClick = {
                    onUpdateScholarStatus(
                        activeDetailScholar,
                        PhdScholarStatus.ACTIVE,
                        "Restored to Active Scholars",
                        ""
                    )
                },
                onPassOutClick = {
                    onUpdateScholarStatus(
                        activeDetailScholar,
                        PhdScholarStatus.PASSED_OUT,
                        "Completed PhD degree requirements",
                        java.time.Year.now().toString()
                    )
                },
                onToggleSemesterProgress = { sem, submitted, remarks ->
                    onToggleSemesterProgress(activeDetailScholar, sem, submitted, remarks)
                },
                onUploadVaultCategory = ::launchVaultUpload,
                onOpenDocument = onOpenDocument,
                onPrintDocument = onPrintDocument,
                onDismissBanner = {
                    localDocumentNotice = null
                    onClearActionMessage()
                }
            )
        } else {
            PullToRefreshBox(
                isRefreshing = uiState.isRefreshing,
                onRefresh = onRefreshClick,
                modifier = Modifier.fillMaxSize()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (!bannerText.isNullOrBlank()) {
                        ActionFeedbackBanner(
                            text = bannerText,
                            onDismiss = {
                                localDocumentNotice = null
                                onClearActionMessage()
                            }
                        )
                    }

                    // Header Summary Card
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.SupervisorAccount,
                                        contentDescription = null,
                                        tint = VaultTealDark,
                                        modifier = Modifier.size(26.dp)
                                    )
                                    Column {
                                        Text(
                                            text = "PhD Scholar Management",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "${uiState.filteredScholars.size} shown • Sorted by Registration No.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                if (canAddPhd) {
                                    Button(
                                        onClick = onAddScholarClick,
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Add")
                                    }
                                }
                            }

                            if (canImportPhd || canExportPhd) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (canImportPhd) {
                                        OutlinedButton(
                                            onClick = { excelImportLauncher.launch(EXCEL_PICKER_MIME_TYPES) },
                                            enabled = !uiState.isMutating,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Import Excel", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    if (canExportPhd) {
                                        OutlinedButton(
                                            onClick = { excelExportLauncher.launch("PhD_Scholars_Export.xlsx") },
                                            enabled = uiState.filteredScholars.isNotEmpty(),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Export Excel", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Role-specific RLS / Read-Only Notice
                    if (session.seesOnlyAssignedStudents) {
                        RoleInfoNotice(
                            icon = Icons.Outlined.Shield,
                            text = "Faculty Scope (RLS Enforced): Showing only PhD scholars supervised or assigned to you.",
                            isPrimary = true
                        )
                    } else if (session.isReadOnly) {
                        RoleInfoNotice(
                            icon = Icons.Outlined.Lock,
                            text = "Read-Only Access: View scholar profiles, milestones, marks, progress reports, and open Vault documents only.",
                            isPrimary = false
                        )
                    }

                    // Faculty-Wise PhD Scholar Count Panel
                    if (canViewPhdSupervisors && uiState.facultyCounts.isNotEmpty()) {
                        FacultyWiseCountCard(
                            counts = uiState.facultyCounts,
                            selectedSupervisor = uiState.filterCriteria.supervisorFilter,
                            expanded = uiState.showFacultyBreakdown,
                            onToggleExpand = onToggleFacultyBreakdown,
                            onSelectSupervisor = onSupervisorFilterToggled
                        )
                    }

                    // Present Students vs Past / Pass-Out Students Tabs
                    TabRow(
                        selectedTabIndex = if (uiState.activeTab == PhdListTab.PRESENT) 0 else 1,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Tab(
                            selected = uiState.activeTab == PhdListTab.PRESENT,
                            onClick = { onTabSelected(PhdListTab.PRESENT) },
                            text = { Text("Present (${uiState.presentCount})") }
                        )
                        Tab(
                            selected = uiState.activeTab == PhdListTab.PAST,
                            onClick = { onTabSelected(PhdListTab.PAST) },
                            text = { Text("Past / Pass-Out (${uiState.pastCount})") }
                        )
                    }

                    // Search & Filters Card
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = uiState.filterCriteria.searchQuery,
                                onValueChange = onSearchQueryChanged,
                                placeholder = { Text("Search name, reg no, supervisor, specialization...") },
                                leadingIcon = {
                                    Icon(imageVector = Icons.Outlined.Search, contentDescription = null)
                                },
                                trailingIcon = {
                                    if (uiState.filterCriteria.searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { onSearchQueryChanged("") }) {
                                            Icon(imageVector = Icons.Outlined.Close, contentDescription = "Clear search")
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (uiState.filterCriteria.supervisorFilter.isNotBlank() ||
                                uiState.activeTab == PhdListTab.PAST
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (uiState.filterCriteria.supervisorFilter.isNotBlank()) {
                                        FilterChip(
                                            selected = true,
                                            onClick = { onSupervisorFilterToggled(uiState.filterCriteria.supervisorFilter) },
                                            label = { Text("Supervisor: ${uiState.filterCriteria.supervisorFilter}") },
                                            trailingIcon = {
                                                Icon(
                                                    imageVector = Icons.Outlined.Close,
                                                    contentDescription = "Clear supervisor filter",
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        )
                                    }

                                    if (uiState.activeTab == PhdListTab.PAST) {
                                        PastStatusFilterChip(
                                            selected = uiState.filterCriteria.pastStatusFilter,
                                            onSelected = onPastStatusSelected
                                        )
                                        StringFilterDropdownChip(
                                            label = "Adm Year",
                                            selected = uiState.filterCriteria.admissionYearFilter,
                                            options = uiState.availableAdmissionYears,
                                            onSelected = onAdmissionYearSelected
                                        )
                                        StringFilterDropdownChip(
                                            label = "Exit Year",
                                            selected = uiState.filterCriteria.exitYearFilter,
                                            options = uiState.availableExitYears,
                                            onSelected = onExitYearSelected
                                        )
                                    }

                                    if (uiState.filterCriteria.hasActiveFilters) {
                                        TextButton(onClick = onClearFilters) {
                                            Text("Reset")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Body States
                    when {
                        uiState.isLoading && uiState.allScholars.isEmpty() -> {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(32.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    CircularProgressIndicator()
                                    Text(
                                        text = "Loading PhD Scholars from Supabase...",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        uiState.errorMessage != null && uiState.allScholars.isEmpty() -> {
                            PhdErrorCard(
                                message = uiState.errorMessage,
                                isNetworkError = uiState.isNetworkError,
                                onRetryClick = onRefreshClick
                            )
                        }

                        uiState.filteredScholars.isEmpty() -> {
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Inbox,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Text(
                                        text = if (uiState.filterCriteria.hasActiveFilters) {
                                            "No Matching PhD Scholars"
                                        } else if (uiState.activeTab == PhdListTab.PAST) {
                                            "No Past / Pass-Out Scholars"
                                        } else {
                                            "No Present PhD Scholars Found"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = when {
                                            uiState.filterCriteria.hasActiveFilters ->
                                                "Adjust or clear your search query and active filters."
                                            session.seesOnlyAssignedStudents ->
                                                "No PhD scholars are currently assigned to your faculty profile."
                                            else ->
                                                "No records found for this category."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (uiState.filterCriteria.hasActiveFilters) {
                                        OutlinedButton(onClick = onClearFilters) {
                                            Text("Clear Filters")
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            uiState.filteredScholars.forEach { scholar ->
                                PhdScholarListCard(
                                    scholar = scholar,
                                    isPastTab = uiState.activeTab == PhdListTab.PAST,
                                    canViewProfile = canViewPhdProfile,
                                    canViewSupervisors = canViewPhdSupervisors,
                                    canEditPhd = canEditPhd,
                                    canDeletePhd = canDeletePhd,
                                    isSuperAdmin = isSuperAdmin,
                                    onOpenProfile = { if (canViewPhdProfile) onOpenScholarDetail(scholar) },
                                    onEditClick = { onEditScholarClick(scholar) },
                                    onArchiveClick = { onRequestArchiveScholar(scholar) },
                                    onRestoreClick = {
                                        onUpdateScholarStatus(
                                            scholar,
                                            PhdScholarStatus.ACTIVE,
                                            "Restored to Active Scholars",
                                            ""
                                        )
                                    },
                                    onDeleteClick = { onRequestDeleteScholar(scholar) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Add / Edit PhD Scholar Dialog
    uiState.editorMode?.let { mode ->
        PhdScholarEditorDialog(
            mode = mode,
            facultyOptions = uiState.facultyOptions,
            isSaving = uiState.isMutating,
            errorMessage = uiState.mutationError,
            onDismiss = onCloseEditor,
            onSave = onSaveScholar
        )
    }

    // Archive / Change Status Dialog
    uiState.pendingArchiveScholar?.let { target ->
        ArchiveStatusDialog(
            scholar = target,
            isSaving = uiState.isMutating,
            onDismiss = onCancelArchiveScholar,
            onConfirm = { newStatus, reason, exitYear ->
                onUpdateScholarStatus(target, newStatus, reason, exitYear)
            }
        )
    }

    // Permanent Delete Confirmation Dialog
    uiState.pendingDeleteScholar?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!uiState.isMutating) onCancelDeleteScholar() },
            title = { Text("Permanently Delete PhD Scholar") },
            text = {
                Text(
                    "Permanently delete ${target.name} (${target.regNo}) including stored progress reports, marks, and Vault entries? This cannot be undone."
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmDeleteScholar,
                    enabled = !uiState.isMutating,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(if (uiState.isMutating) "Deleting..." else "Delete Permanently")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onCancelDeleteScholar,
                    enabled = !uiState.isMutating
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Semester Number Prompt for PhD Marks Upload
    if (showMarksSemesterDialog) {
        var semInput by remember { mutableStateOf("1") }
        AlertDialog(
            onDismissRequest = { showMarksSemesterDialog = false },
            title = { Text("Upload Semester Marks Sheet") },
            text = {
                OutlinedTextField(
                    value = semInput,
                    onValueChange = { semInput = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Semester Number (1–10)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val semNum = semInput.toIntOrNull()?.coerceIn(1, 10) ?: 1
                        showMarksSemesterDialog = false
                        pendingUploadCategory = PhdVaultCategory.PHD_MARKS_SEMESTER_WISE
                        pendingMarksSemester = semNum
                        filePickerLauncher.launch(arrayOf("application/pdf", "image/*"))
                    }
                ) {
                    Text("Choose File")
                }
            },
            dismissButton = {
                TextButton(onClick = { showMarksSemesterDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun FacultyWiseCountCard(
    counts: List<FacultyPhdCount>,
    selectedSupervisor: String,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onSelectSupervisor: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Faculty-Wise PhD Scholar Count",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${counts.size} supervisor(s) • Tap to ${if (expanded) "collapse" else "expand & filter"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = null
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    counts.forEach { item ->
                        val isSelected = selectedSupervisor.equals(item.facultyName, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) VaultTealDark else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectSupervisor(item.facultyName) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.facultyName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            append("Supervisor: ${item.supervisedCount}")
                                            if (item.coSupervisedCount > 0) {
                                                append(" • Co-Sup: ${item.coSupervisedCount}")
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = VaultTealPrimary.copy(alpha = 0.2f)
                                ) {
                                    Text(
                                        text = "${item.totalCount}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = VaultTealDark,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhdScholarListCard(
    scholar: PhdScholarRecord,
    isPastTab: Boolean,
    canViewProfile: Boolean,
    canViewSupervisors: Boolean,
    canEditPhd: Boolean,
    canDeletePhd: Boolean,
    isSuperAdmin: Boolean,
    onOpenProfile: () -> Unit,
    onEditClick: () -> Unit,
    onArchiveClick: () -> Unit,
    onRestoreClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .then(if (canViewProfile) Modifier.clickable(onClick = onOpenProfile) else Modifier)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = scholar.name.ifBlank { "Unnamed Scholar" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Reg No: ${scholar.regNo}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                PhdStatusBadge(status = scholar.status)
            }

            if (scholar.specialization.isNotBlank() ||
                scholar.courseName.isNotBlank() ||
                (canViewSupervisors && (scholar.effectiveSupervisor.isNotBlank() || scholar.coSupervisor.isNotBlank())) ||
                isPastTab
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (scholar.specialization.isNotBlank()) {
                            MetaLine("Specialization", scholar.specialization)
                        }
                        if (scholar.courseName.isNotBlank()) {
                            MetaLine("Course", scholar.courseName)
                        }
                        if (canViewSupervisors && scholar.effectiveSupervisor.isNotBlank()) {
                            MetaLine("Research Supervisor", scholar.effectiveSupervisor)
                        }
                        if (canViewSupervisors && scholar.coSupervisor.isNotBlank()) {
                            MetaLine("Co-Supervisor", scholar.coSupervisor)
                        }
                        if (isPastTab && (scholar.archiveDate.isNotBlank() || scholar.archiveReason.isNotBlank())) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                            if (scholar.archiveDate.isNotBlank()) {
                                MetaLine("Archived", scholar.archiveDate)
                            }
                            if (scholar.archiveReason.isNotBlank()) {
                                MetaLine("Reason", scholar.archiveReason)
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canViewProfile) {
                    Button(
                        onClick = onOpenProfile,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Profile & Vault")
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                if (canEditPhd || canDeletePhd || (isPastTab && isSuperAdmin)) {
                    Spacer(modifier = Modifier.width(8.dp))
                    if (!isPastTab) {
                        if (canEditPhd) {
                            IconButton(onClick = onEditClick) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Edit scholar",
                                    tint = VaultTealDark
                                )
                            }
                        }
                        if (canEditPhd || canDeletePhd) {
                            IconButton(onClick = onArchiveClick) {
                                Icon(
                                    imageVector = Icons.Outlined.Archive,
                                    contentDescription = "Archive / Move to Past",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    } else {
                        if (isSuperAdmin && canEditPhd) {
                            IconButton(onClick = onRestoreClick) {
                                Icon(
                                    imageVector = Icons.Outlined.Restore,
                                    contentDescription = "Restore to Active",
                                    tint = StatusSuccessLight
                                )
                            }
                        }
                        if (canDeletePhd) {
                            IconButton(onClick = onDeleteClick) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Permanently Delete",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhdScholarDetailView(
    scholar: PhdScholarRecord,
    activeTab: PhdDetailTab,
    bannerText: String?,
    canEditPhd: Boolean,
    canDeletePhd: Boolean,
    canUploadPhdDocs: Boolean,
    canDownloadPhdDocs: Boolean,
    canPrintPhdDocs: Boolean,
    canViewPhdSupervisors: Boolean,
    canViewPhdVault: Boolean,
    canViewPhdMarks: Boolean,
    canViewPhdProgress: Boolean,
    isSuperAdmin: Boolean,
    isMutating: Boolean,
    isOpeningDocument: Boolean,
    onBackClick: () -> Unit,
    onSelectTab: (PhdDetailTab) -> Unit,
    onEditClick: () -> Unit,
    onArchiveClick: () -> Unit,
    onRestoreClick: () -> Unit,
    onPassOutClick: () -> Unit,
    onToggleSemesterProgress: (String, Boolean, String) -> Unit,
    onUploadVaultCategory: (PhdVaultCategory) -> Unit,
    onOpenDocument: (String, String) -> Unit,
    onPrintDocument: (String, String) -> Unit,
    onDismissBanner: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!bannerText.isNullOrBlank()) {
            ActionFeedbackBanner(text = bannerText, onDismiss = onDismissBanner)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(onClick = onBackClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Scholar List")
            }

            if (isOpeningDocument || isMutating) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            }
        }

        // Scholar Identity Header Card
        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, VaultTealPrimary.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val initials = scholar.name.split(" ")
                        .filter { it.isNotBlank() }
                        .take(2)
                        .joinToString("") { it.first().uppercase() }
                        .ifBlank { "P" }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(VaultTealPrimary.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = initials,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = VaultTealDark
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = scholar.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Reg No: ${scholar.regNo}",
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    PhdStatusBadge(status = scholar.status)
                }

                if (canEditPhd || canDeletePhd) {
                    if (canEditPhd) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onEditClick,
                                enabled = !isMutating,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.Edit, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Edit Profile")
                            }
                            if (scholar.status.isPresent) {
                                OutlinedButton(
                                    onClick = onPassOutClick,
                                    enabled = !isMutating,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Mark Pass-Out")
                                }
                            } else if (isSuperAdmin) {
                                OutlinedButton(
                                    onClick = onRestoreClick,
                                    enabled = !isMutating,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Restore Active")
                                }
                            }
                        }
                    }
                    if (scholar.status.isPresent) {
                        TextButton(
                            onClick = onArchiveClick,
                            enabled = !isMutating,
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Outlined.Archive, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Update Status / Move to Past Students")
                        }
                    }
                }
            }
        }

        // Scrollable 5-Tab Bar matching Web PhD Module (permission-filtered)
        val visibleTabs = PhdDetailTab.entries.filter { tab ->
            when (tab) {
                PhdDetailTab.PROFILE -> true
                PhdDetailTab.RGC -> canViewPhdSupervisors
                PhdDetailTab.TIMELINE -> true
                PhdDetailTab.PROGRESS -> canViewPhdProgress || canViewPhdMarks
                PhdDetailTab.VAULT -> canViewPhdVault
            }
        }
        val effectiveTab = if (activeTab in visibleTabs) activeTab else PhdDetailTab.PROFILE
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            visibleTabs.forEach { tab ->
                FilterChip(
                    selected = effectiveTab == tab,
                    onClick = { onSelectTab(tab) },
                    label = {
                        val badge = when (tab) {
                            PhdDetailTab.PROGRESS -> " (${scholar.progressReports.size}/${scholar.phdMarks.size})"
                            else -> ""
                        }
                        Text("${tab.label}$badge")
                    }
                )
            }
        }

        when (effectiveTab) {
            PhdDetailTab.PROFILE -> PhdProfileInfoTab(
                scholar = scholar,
                canUploadPhdDocs = canUploadPhdDocs,
                canDownloadPhdDocs = canDownloadPhdDocs,
                canViewSupervisors = canViewPhdSupervisors,
                onUploadGuide = { onUploadVaultCategory(PhdVaultCategory.GUIDE_COMMITTEE_ALLOCATION) },
                onOpenDoc = onOpenDocument
            )
            PhdDetailTab.RGC -> PhdRgcCommitteeTab(
                scholar = scholar,
                canUploadPhdDocs = canUploadPhdDocs,
                canDownloadPhdDocs = canDownloadPhdDocs,
                onUploadOrder = { onUploadVaultCategory(PhdVaultCategory.GUIDE_COMMITTEE_ALLOCATION) },
                onUploadRevised = { onUploadVaultCategory(PhdVaultCategory.REVISED_COMMITTEE_ORDER) },
                onOpenDoc = onOpenDocument
            )
            PhdDetailTab.TIMELINE -> PhdTimelineMilestonesTab(
                scholar = scholar,
                canDownloadPhdDocs = canDownloadPhdDocs,
                onOpenDoc = onOpenDocument
            )
            PhdDetailTab.PROGRESS -> PhdMarksAndProgressTab(
                scholar = scholar,
                canViewMarks = canViewPhdMarks,
                canViewProgress = canViewPhdProgress,
                canEditPhd = canEditPhd,
                canUploadPhdDocs = canUploadPhdDocs,
                canDownloadPhdDocs = canDownloadPhdDocs,
                isMutating = isMutating,
                onUploadMarks = { onUploadVaultCategory(PhdVaultCategory.PHD_MARKS_SEMESTER_WISE) },
                onUploadProgressNotice = { onUploadVaultCategory(PhdVaultCategory.PROGRESS_REPORT_SEMESTER) },
                onToggleSemesterProgress = onToggleSemesterProgress,
                onOpenDoc = onOpenDocument
            )
            PhdDetailTab.VAULT -> PhdDocumentVaultTab(
                scholar = scholar,
                canUploadPhdDocs = canUploadPhdDocs,
                canDownloadPhdDocs = canDownloadPhdDocs,
                canPrintPhdDocs = canPrintPhdDocs,
                onUploadCategory = onUploadVaultCategory,
                onOpenDoc = onOpenDocument,
                onPrintDoc = onPrintDocument
            )
        }
    }
}

@Composable
private fun PhdProfileInfoTab(
    scholar: PhdScholarRecord,
    canUploadPhdDocs: Boolean,
    canDownloadPhdDocs: Boolean,
    canViewSupervisors: Boolean,
    onUploadGuide: () -> Unit,
    onOpenDoc: (String, String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Scholar Information",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = VaultTealDark
            )
            ProfileRow("Scholar Name", scholar.name)
            ProfileRow("Registration No.", scholar.regNo)
            if (scholar.specialization.isNotBlank()) ProfileRow("Specialization", scholar.specialization)
            if (scholar.courseName.isNotBlank()) ProfileRow("Course / Discipline", scholar.courseName)
            if (scholar.designation.isNotBlank()) ProfileRow("Designation", scholar.designation)
            if (scholar.phdType.isNotBlank()) ProfileRow("Type", scholar.phdType)
            if (scholar.mobile.isNotBlank()) ProfileRow("Mobile", scholar.mobile)
            if (scholar.email.isNotBlank()) ProfileRow("Email", scholar.email)
            if (scholar.admissionYear.isNotBlank()) ProfileRow("Admission Year", scholar.admissionYear)
            if (scholar.admissionDate.isNotBlank()) ProfileRow("Admission Date", scholar.admissionDate)
            if (scholar.exitYear.isNotBlank()) ProfileRow("Exit / Grad Year", scholar.exitYear)
            if (scholar.department.isNotBlank()) ProfileRow("Department", scholar.department)
            if (scholar.researchTopic.isNotBlank()) ProfileRow("Research Topic", scholar.researchTopic)
            if (canViewSupervisors) {
                ProfileRow("Research Supervisor", scholar.effectiveSupervisor.ifBlank { "Not Assigned" })
                ProfileRow("Co-Supervisor", scholar.coSupervisor.ifBlank { "None" })
            }
            ProfileRow("Academic Status", scholar.status.displayLabel)

            if (canViewSupervisors) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                val guideDoc = scholar.getVaultDocument(PhdVaultCategory.GUIDE_COMMITTEE_ALLOCATION)
                VaultSlotActionRow(
                    title = "Guide & Committee Allocation Letter",
                    fileName = guideDoc?.name,
                    canUpload = canUploadPhdDocs,
                    onViewClick = if (canDownloadPhdDocs) guideDoc?.let { { onOpenDoc(it.name, it.fileRefOrBase64) } } else null,
                    onUploadClick = onUploadGuide
                )
            }
        }
    }
}

@Composable
private fun PhdRgcCommitteeTab(
    scholar: PhdScholarRecord,
    canUploadPhdDocs: Boolean,
    canDownloadPhdDocs: Boolean,
    onUploadOrder: () -> Unit,
    onUploadRevised: () -> Unit,
    onOpenDoc: (String, String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Research Guiding Committee (RGC)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = VaultTealDark
            )
            ProfileRow("Supervisor (Convener)", scholar.effectiveSupervisor.ifBlank { "—" })
            ProfileRow("Co-Supervisor", scholar.coSupervisor.ifBlank { "None" })
            if (scholar.racChairman.isNotBlank()) ProfileRow("Chairperson", scholar.racChairman)
            if (scholar.racMembers.isEmpty()) {
                Text(
                    text = "No additional RGC members recorded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                scholar.racMembers.forEachIndexed { idx, member ->
                    ProfileRow("RGC Member ${idx + 1}", member)
                }
            }
            if (scholar.racExternal.isNotBlank()) ProfileRow("External Expert", scholar.racExternal)
            if (scholar.orderNumber.isNotBlank()) ProfileRow("Order Ref No.", scholar.orderNumber)
            if (scholar.guideAllocationDate.isNotBlank()) ProfileRow("Allocation Date", scholar.guideAllocationDate)
            if (scholar.rgcRevisionNote.isNotBlank()) ProfileRow("Revision Note", scholar.rgcRevisionNote)

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            val orderDoc = scholar.getVaultDocument(PhdVaultCategory.GUIDE_COMMITTEE_ALLOCATION)
            VaultSlotActionRow(
                title = "Active Committee Order Document",
                fileName = orderDoc?.name,
                canUpload = canUploadPhdDocs,
                onViewClick = if (canDownloadPhdDocs) orderDoc?.let { { onOpenDoc(it.name, it.fileRefOrBase64) } } else null,
                onUploadClick = onUploadOrder
            )
            val revDoc = scholar.getVaultDocument(PhdVaultCategory.REVISED_COMMITTEE_ORDER)
            VaultSlotActionRow(
                title = "Revised Committee Allocation Letter",
                fileName = revDoc?.name,
                canUpload = canUploadPhdDocs,
                onViewClick = if (canDownloadPhdDocs) revDoc?.let { { onOpenDoc(it.name, it.fileRefOrBase64) } } else null,
                onUploadClick = onUploadRevised
            )

            if (scholar.committeeHistory.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = "Previous RGC Revisions (${scholar.committeeHistory.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                scholar.committeeHistory.forEach { hist ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "Order: ${hist.orderNumber.ifBlank { "-" }} • ${hist.allocationDate.ifBlank { "-" }}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            if (hist.supervisor.isNotBlank()) {
                                Text(
                                    text = "Previous Supervisor: ${hist.supervisor}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (hist.note.isNotBlank()) {
                                Text(
                                    text = hist.note,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (hist.fileRef.isNotBlank() && canDownloadPhdDocs) {
                                TextButton(onClick = {
                                    onOpenDoc(hist.fileName.ifBlank { "Previous_RGC_Order.pdf" }, hist.fileRef)
                                }) {
                                    Text("View Archived Order")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhdTimelineMilestonesTab(
    scholar: PhdScholarRecord,
    canDownloadPhdDocs: Boolean,
    onOpenDoc: (String, String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        MilestoneStageCard(
            title = "1. Synopsis Stage",
            rows = listOfNotNull(
                scholar.synopsisVivaDate.takeIf { it.isNotBlank() }?.let { "Viva Date" to it },
                scholar.synopsisVivaTime.takeIf { it.isNotBlank() }?.let { "Viva Time" to it },
                scholar.synopsisVivaMode.takeIf { it.isNotBlank() }?.let { "Mode" to it },
                scholar.synopsisForwardingDate.takeIf { it.isNotBlank() }?.let { "Forwarding Date" to it },
                scholar.synopsisApprovalDate.takeIf { it.isNotBlank() }?.let { "Approval Date" to it },
                scholar.synopsisApprovalRef.takeIf { it.isNotBlank() }?.let { "Approval Ref" to it }
            ),
            slots = listOf(
                PhdVaultCategory.SYNOPSIS_NOTICE,
                PhdVaultCategory.SYNOPSIS_SUBMISSION,
                PhdVaultCategory.SYNOPSIS_APPROVAL
            ),
            scholar = scholar,
            canDownloadPhdDocs = canDownloadPhdDocs,
            onOpenDoc = onOpenDoc
        )

        MilestoneStageCard(
            title = "2. Pre-Thesis Stage",
            rows = listOfNotNull(
                scholar.preThesisVivaDate.takeIf { it.isNotBlank() }?.let { "Viva Date" to it },
                scholar.preThesisVivaTime.takeIf { it.isNotBlank() }?.let { "Viva Time" to it },
                scholar.preThesisVivaMode.takeIf { it.isNotBlank() }?.let { "Mode" to it },
                scholar.preThesisForwardingDate.takeIf { it.isNotBlank() }?.let { "Forwarding Date" to it },
                scholar.preThesisApprovalDate.takeIf { it.isNotBlank() }?.let { "Approval Date" to it },
                scholar.preThesisApprovalRef.takeIf { it.isNotBlank() }?.let { "Approval Ref" to it }
            ),
            slots = listOf(
                PhdVaultCategory.PRE_THESIS_NOTICE,
                PhdVaultCategory.PRE_THESIS_SUBMISSION,
                PhdVaultCategory.PRE_THESIS_APPROVAL
            ),
            scholar = scholar,
            canDownloadPhdDocs = canDownloadPhdDocs,
            onOpenDoc = onOpenDoc
        )

        MilestoneStageCard(
            title = "3. Final Thesis, Clearances & Defense",
            rows = listOfNotNull(
                scholar.finalVivaDate.takeIf { it.isNotBlank() }?.let { "Final Viva Date" to it },
                scholar.finalVivaTime.takeIf { it.isNotBlank() }?.let { "Final Viva Time" to it },
                scholar.finalVivaMode.takeIf { it.isNotBlank() }?.let { "Mode" to it },
                scholar.thesisForwardingDate.takeIf { it.isNotBlank() }?.let { "Submission Date" to it },
                scholar.plagiarismPercent.takeIf { it.isNotBlank() }?.let { "Similarity Index" to it },
                scholar.feeReceiptNo.takeIf { it.isNotBlank() }?.let { "Fee Receipt No." to it },
                scholar.feeAmountPaid.takeIf { it.isNotBlank() }?.let { "Fee Amount" to it },
                scholar.degreeAwardDate.takeIf { it.isNotBlank() }?.let { "Degree Award Date" to it },
                scholar.thesisApprovalRef.takeIf { it.isNotBlank() }?.let { "Approval Ref" to it },
                "No Dues Clearance" to if (scholar.noDuesCleared || scholar.getVaultDocument(PhdVaultCategory.NO_DUES_FORM) != null) "Cleared" else "Pending"
            ),
            slots = listOf(
                PhdVaultCategory.FINAL_THESIS_NOTICE,
                PhdVaultCategory.FINAL_THESIS_SUBMISSION,
                PhdVaultCategory.PLAGIARISM_REPORT,
                PhdVaultCategory.FEE_RECEIPT,
                PhdVaultCategory.NO_DUES_FORM,
                PhdVaultCategory.FINAL_THESIS_APPROVAL
            ),
            scholar = scholar,
            canDownloadPhdDocs = canDownloadPhdDocs,
            onOpenDoc = onOpenDoc
        )
    }
}

@Composable
private fun MilestoneStageCard(
    title: String,
    rows: List<Pair<String, String>>,
    slots: List<PhdVaultCategory>,
    scholar: PhdScholarRecord,
    canDownloadPhdDocs: Boolean,
    onOpenDoc: (String, String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = VaultTealDark
            )
            rows.forEach { (k, v) -> ProfileRow(k, v) }
            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
            slots.forEach { slot ->
                val doc = scholar.getVaultDocument(slot)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = slot.displayTitle,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    if (doc != null) {
                        if (canDownloadPhdDocs) {
                            TextButton(onClick = { onOpenDoc(doc.name, doc.fileRefOrBase64) }) {
                                Text("View")
                            }
                        } else {
                            Text(
                                text = "Uploaded",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusSuccessLight
                            )
                        }
                    } else {
                        Text(
                            text = "Pending",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PhdMarksAndProgressTab(
    scholar: PhdScholarRecord,
    canViewMarks: Boolean,
    canViewProgress: Boolean,
    canEditPhd: Boolean,
    canUploadPhdDocs: Boolean,
    canDownloadPhdDocs: Boolean,
    isMutating: Boolean,
    onUploadMarks: () -> Unit,
    onUploadProgressNotice: () -> Unit,
    onToggleSemesterProgress: (String, Boolean, String) -> Unit,
    onOpenDoc: (String, String) -> Unit
) {
    val semesterProgress = PhdScholarProcessor.buildSemesterProgressList(scholar.progressReports)
    val progressNotice = scholar.getVaultDocument(PhdVaultCategory.PROGRESS_REPORT_SEMESTER)

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (canViewMarks) {
            // PhD Marks (Semester-wise)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PhD Marks (Semester-wise)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = VaultTealDark
                        )
                        if (canUploadPhdDocs) {
                            OutlinedButton(onClick = onUploadMarks, enabled = !isMutating) {
                                Icon(Icons.Outlined.FileUpload, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Upload Marks")
                            }
                        }
                    }

                    if (scholar.phdMarks.isEmpty()) {
                        Text(
                            text = "No semester-wise marks sheets uploaded yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        scholar.phdMarks.forEach { mark: PhdMarksRecord ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Semester ${mark.semester}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = mark.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                if (canDownloadPhdDocs) {
                                    TextButton(onClick = { onOpenDoc(mark.name, mark.fileRefOrBase64) }) {
                                        Text("View")
                                    }
                                }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }

        if (canViewProgress) {
            // Progress Reports (Every Semester)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Progress Reports (Every Semester)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = VaultTealDark
                    )

                    VaultSlotActionRow(
                        title = "Progress Report Notice",
                        fileName = progressNotice?.name,
                        canUpload = canUploadPhdDocs,
                        onViewClick = if (canDownloadPhdDocs) progressNotice?.let { { onOpenDoc(it.name, it.fileRefOrBase64) } } else null,
                        onUploadClick = onUploadProgressNotice
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    semesterProgress.forEach { report: PhdProgressReport ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Semester ${report.semester}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = listOfNotNull(
                                        report.status,
                                        report.submissionDate.takeIf { it.isNotBlank() },
                                        report.remarks.takeIf { it.isNotBlank() }
                                    ).joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (report.isSubmitted) StatusSuccessLight else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (report.fileRef.isNotBlank() && canDownloadPhdDocs) {
                                    IconButton(
                                        onClick = {
                                            onOpenDoc("Progress_Report_Sem_${report.semester}.pdf", report.fileRef)
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.FileOpen,
                                            contentDescription = "Open progress report",
                                            tint = VaultTealDark
                                        )
                                    }
                                }
                                if (canEditPhd) {
                                    TextButton(
                                        enabled = !isMutating,
                                        onClick = {
                                            onToggleSemesterProgress(
                                                report.semester,
                                                !report.isSubmitted,
                                                report.remarks
                                            )
                                        }
                                    ) {
                                        Text(if (report.isSubmitted) "Mark Pending" else "Mark Submitted")
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun PhdDocumentVaultTab(
    scholar: PhdScholarRecord,
    canUploadPhdDocs: Boolean,
    canDownloadPhdDocs: Boolean,
    canPrintPhdDocs: Boolean,
    onUploadCategory: (PhdVaultCategory) -> Unit,
    onOpenDoc: (String, String) -> Unit,
    onPrintDoc: (String, String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "PhD Document Vault preserving all 15 official PhD document categories (plus Revised RGC Order & Other Official Documents) linked to private Supabase Storage.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp)
            )
        }

        PhdVaultStage.entries.forEach { stage ->
            val stageCategories = PhdVaultCategory.entries.filter { it.stage == stage }
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stage.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = VaultTealDark
                    )

                    stageCategories.forEachIndexed { idx, cat ->
                        when (cat) {
                            PhdVaultCategory.PHD_MARKS_SEMESTER_WISE -> {
                                VaultSlotActionRow(
                                    title = cat.displayTitle,
                                    fileName = if (scholar.phdMarks.isEmpty()) {
                                        null
                                    } else {
                                        "${scholar.phdMarks.size} semester marks sheet(s)"
                                    },
                                    canUpload = canUploadPhdDocs,
                                    onViewClick = if (canDownloadPhdDocs) scholar.phdMarks.lastOrNull()?.let { latest ->
                                        { onOpenDoc(latest.name, latest.fileRefOrBase64) }
                                    } else null,
                                    onPrintClick = if (canPrintPhdDocs) scholar.phdMarks.lastOrNull()?.let { latest ->
                                        { onPrintDoc(latest.name, latest.fileRefOrBase64) }
                                    } else null,
                                    onUploadClick = { onUploadCategory(cat) }
                                )
                            }
                            PhdVaultCategory.OTHER_DOCUMENTS -> {
                                VaultSlotActionRow(
                                    title = cat.displayTitle,
                                    fileName = if (scholar.extraOtherDocs.isEmpty()) {
                                        null
                                    } else {
                                        "${scholar.extraOtherDocs.size} archived file(s)"
                                    },
                                    canUpload = canUploadPhdDocs,
                                    onViewClick = if (canDownloadPhdDocs) scholar.extraOtherDocs.lastOrNull()?.let { latest ->
                                        { onOpenDoc(latest.name, latest.fileRefOrBase64) }
                                    } else null,
                                    onPrintClick = if (canPrintPhdDocs) scholar.extraOtherDocs.lastOrNull()?.let { latest ->
                                        { onPrintDoc(latest.name, latest.fileRefOrBase64) }
                                    } else null,
                                    onUploadClick = { onUploadCategory(cat) }
                                )
                            }
                            else -> {
                                val doc = scholar.getVaultDocument(cat)
                                VaultSlotActionRow(
                                    title = cat.displayTitle,
                                    fileName = doc?.name,
                                    canUpload = canUploadPhdDocs,
                                    onViewClick = if (canDownloadPhdDocs) doc?.let { { onOpenDoc(it.name, it.fileRefOrBase64) } } else null,
                                    onPrintClick = if (canPrintPhdDocs) doc?.let { { onPrintDoc(it.name, it.fileRefOrBase64) } } else null,
                                    onUploadClick = { onUploadCategory(cat) }
                                )
                            }
                        }
                        if (idx < stageCategories.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultSlotActionRow(
    title: String,
    fileName: String?,
    canUpload: Boolean,
    onViewClick: (() -> Unit)?,
    onPrintClick: (() -> Unit)? = null,
    onUploadClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = if (fileName != null) Icons.Outlined.CheckCircle else Icons.Outlined.Description,
                contentDescription = null,
                tint = if (fileName != null) StatusSuccessLight else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = fileName ?: "Pending upload",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onViewClick != null) {
                TextButton(onClick = onViewClick) {
                    Text("Open")
                }
            }
            if (onPrintClick != null) {
                IconButton(onClick = onPrintClick) {
                    Icon(
                        imageVector = Icons.Outlined.Print,
                        contentDescription = "Print document",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (canUpload) {
                TextButton(onClick = onUploadClick) {
                    Text(if (fileName != null) "Replace" else "Upload")
                }
            }
        }
    }
}

@Composable
private fun PhdStatusBadge(status: PhdScholarStatus) {
    val (bg, fg) = when (status) {
        PhdScholarStatus.ACTIVE -> StatusSuccessBgLight to StatusSuccessLight
        PhdScholarStatus.PASSED_OUT, PhdScholarStatus.COMPLETED -> MaterialTheme.colorScheme.primaryContainer to VaultTealDark
        PhdScholarStatus.RUSTICATED -> StatusDangerBgLight to StatusDangerLight
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(shape = RoundedCornerShape(999.dp), color = bg) {
        Text(
            text = status.displayLabel.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun MetaLine(label: String, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProfileRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(0.58f)
        )
    }
}

@Composable
private fun ActionFeedbackBanner(text: String, onDismiss: () -> Unit) {
    Surface(
        color = StatusSuccessBgLight,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, StatusSuccessLight.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = StatusSuccessLight,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = onDismiss, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Outlined.Close, "Dismiss", tint = StatusSuccessLight, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun RoleInfoNotice(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    isPrimary: Boolean
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isPrimary) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isPrimary) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = if (isPrimary) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
private fun PhdErrorCard(message: String, isNetworkError: Boolean, onRetryClick: () -> Unit) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = if (isNetworkError) Icons.Outlined.WifiOff else Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
                Text(
                    text = if (isNetworkError) "Network Error" else "Failed to Load PhD Scholars",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Button(onClick = onRetryClick) {
                Icon(Icons.Outlined.Refresh, null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Retry")
            }
        }
    }
}

@Composable
private fun PastStatusFilterChip(
    selected: PhdScholarStatus?,
    onSelected: (PhdScholarStatus?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = selected != null,
            onClick = { expanded = true },
            leadingIcon = { Icon(Icons.Outlined.FilterList, null, Modifier.size(16.dp)) },
            label = { Text(selected?.displayLabel ?: "Past Status") }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("All Past Statuses") },
                onClick = { expanded = false; onSelected(null) }
            )
            PhdScholarStatus.selectableStatuses
                .filter { !it.isPresent }
                .forEach { st ->
                    DropdownMenuItem(
                        text = { Text(st.displayLabel) },
                        onClick = { expanded = false; onSelected(st) }
                    )
                }
        }
    }
}

@Composable
private fun StringFilterDropdownChip(
    label: String,
    selected: String,
    options: List<String>,
    onSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = selected.isNotBlank(),
            onClick = { expanded = true },
            label = { Text(if (selected.isBlank()) label else "$label: $selected") }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("All") },
                onClick = { expanded = false; onSelected("") }
            )
            options.forEach { opt ->
                DropdownMenuItem(
                    text = { Text(opt) },
                    onClick = { expanded = false; onSelected(opt) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PhdScholarEditorDialog(
    mode: PhdEditorMode,
    facultyOptions: List<PhdFacultySupervisorOption>,
    isSaving: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (
        regNo: String,
        name: String,
        email: String,
        mobile: String,
        specialization: String,
        courseName: String,
        designation: String,
        phdType: String,
        supervisor: String,
        coSupervisor: String,
        admissionYear: String,
        exitYear: String,
        status: PhdScholarStatus
    ) -> Unit
) {
    val existing = (mode as? PhdEditorMode.Edit)?.scholar
    val isCreate = mode is PhdEditorMode.Create
    val stateKey = if (existing == null) "create_phd" else "edit_phd:${existing.regNo}"

    var regNo by rememberSaveable(stateKey) { mutableStateOf(existing?.regNo.orEmpty()) }
    var name by rememberSaveable(stateKey) { mutableStateOf(existing?.name.orEmpty()) }
    var email by rememberSaveable(stateKey) { mutableStateOf(existing?.email.orEmpty()) }
    var mobile by rememberSaveable(stateKey) { mutableStateOf(existing?.mobile.orEmpty()) }
    var specialization by rememberSaveable(stateKey) { mutableStateOf(existing?.specialization.orEmpty()) }
    var courseName by rememberSaveable(stateKey) { mutableStateOf(existing?.courseName.orEmpty().ifBlank { "PhD CSE" }) }
    var designation by rememberSaveable(stateKey) { mutableStateOf(existing?.designation.orEmpty()) }
    var phdType by rememberSaveable(stateKey) { mutableStateOf(existing?.phdType.orEmpty().ifBlank { "Regular" }) }
    var supervisor by rememberSaveable(stateKey) { mutableStateOf(existing?.effectiveSupervisor.orEmpty()) }
    var coSupervisor by rememberSaveable(stateKey) { mutableStateOf(existing?.coSupervisor.orEmpty()) }
    var admissionYear by rememberSaveable(stateKey) {
        mutableStateOf(existing?.admissionYear.orEmpty().ifBlank { java.time.Year.now().toString() })
    }
    var exitYear by rememberSaveable(stateKey) { mutableStateOf(existing?.exitYear.orEmpty()) }
    var status by rememberSaveable(stateKey) { mutableStateOf(existing?.status ?: PhdScholarStatus.ACTIVE) }

    val presetCourses = listOf("PhD CSE", "PhD Data Science", "PhD Mathematics", "PhD Artificial Intelligence")

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = {
            Text(
                text = if (isCreate) "Add PhD Scholar" else "Edit ${existing?.regNo.orEmpty()}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = regNo,
                    onValueChange = { if (isCreate) regNo = it },
                    label = { Text("Registration Number *") },
                    placeholder = { Text("e.g. PHD2026001") },
                    enabled = isCreate && !isSaving,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Scholar Name *") },
                    enabled = !isSaving,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = specialization,
                    onValueChange = { specialization = it },
                    label = { Text("Specialization") },
                    placeholder = { Text("e.g. PhD Data Science") },
                    enabled = !isSaving,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Course / Discipline", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    presetCourses.forEach { preset ->
                        FilterChip(
                            selected = courseName == preset,
                            enabled = !isSaving,
                            onClick = { courseName = preset },
                            label = { Text(preset) }
                        )
                    }
                }

                SupervisorPickerField(
                    label = "Research Supervisor",
                    value = supervisor,
                    facultyOptions = facultyOptions,
                    enabled = !isSaving,
                    onValueChange = { supervisor = it }
                )

                SupervisorPickerField(
                    label = "Co-Supervisor (Optional)",
                    value = coSupervisor,
                    facultyOptions = facultyOptions,
                    enabled = !isSaving,
                    onValueChange = { coSupervisor = it }
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = admissionYear,
                        onValueChange = { admissionYear = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Adm Year") },
                        enabled = !isSaving,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    if (!status.isPresent) {
                        OutlinedTextField(
                            value = exitYear,
                            onValueChange = { exitYear = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Exit Year") },
                            enabled = !isSaving,
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                OutlinedTextField(
                    value = designation,
                    onValueChange = { designation = it },
                    label = { Text("Designation (Optional)") },
                    enabled = !isSaving,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    label = { Text("Mobile (Optional)") },
                    enabled = !isSaving,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email (Optional)") },
                    enabled = !isSaving,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Status", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PhdScholarStatus.selectableStatuses.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            enabled = !isSaving,
                            onClick = { status = st },
                            label = { Text(st.displayLabel) }
                        )
                    }
                }

                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        regNo,
                        name,
                        email,
                        mobile,
                        specialization,
                        courseName,
                        designation,
                        phdType,
                        supervisor,
                        coSupervisor,
                        admissionYear,
                        exitYear,
                        status
                    )
                },
                enabled = !isSaving
            ) {
                Text(if (isSaving) "Saving..." else if (isCreate) "Create" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun SupervisorPickerField(
    label: String,
    value: String,
    facultyOptions: List<PhdFacultySupervisorOption>,
    enabled: Boolean,
    onValueChange: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            trailingIcon = {
                if (facultyOptions.isNotEmpty()) {
                    IconButton(onClick = { expanded = true }, enabled = enabled) {
                        Icon(Icons.Outlined.ExpandMore, "Select faculty")
                    }
                }
            },
            enabled = enabled,
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("None / Clear") },
                onClick = { expanded = false; onValueChange("") }
            )
            facultyOptions.forEach { opt ->
                DropdownMenuItem(
                    text = { Text("${opt.name} (${opt.facultyType})") },
                    onClick = { expanded = false; onValueChange(opt.name) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArchiveStatusDialog(
    scholar: PhdScholarRecord,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (PhdScholarStatus, String, String) -> Unit
) {
    var targetStatus by remember { mutableStateOf(PhdScholarStatus.REMOVED) }
    var reason by remember { mutableStateOf("") }
    var exitYear by remember { mutableStateOf(java.time.Year.now().toString()) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text("Move to Past / Archive Scholar") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Update lifecycle status for ${scholar.name} (${scholar.regNo}):",
                    style = MaterialTheme.typography.bodySmall
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PhdScholarStatus.selectableStatuses
                        .filter { !it.isPresent }
                        .forEach { st ->
                            FilterChip(
                                selected = targetStatus == st,
                                enabled = !isSaving,
                                onClick = { targetStatus = st },
                                label = { Text(st.displayLabel) }
                            )
                        }
                }
                OutlinedTextField(
                    value = exitYear,
                    onValueChange = { exitYear = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Exit / Graduation Year") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Reason / Note") },
                    placeholder = { Text("Archived by Administrator") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(targetStatus, reason, exitYear) },
                enabled = !isSaving
            ) {
                Text(if (isSaving) "Updating..." else "Confirm")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Cancel")
            }
        }
    )
}
