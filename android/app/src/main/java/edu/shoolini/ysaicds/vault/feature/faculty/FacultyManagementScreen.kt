package edu.shoolini.ysaicds.vault.feature.faculty

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import edu.shoolini.ysaicds.vault.core.model.AssignmentType
import edu.shoolini.ysaicds.vault.core.model.DirectoryStatus
import edu.shoolini.ysaicds.vault.core.model.DirectoryStudentRef
import edu.shoolini.ysaicds.vault.core.model.FacultyMappedStudent
import edu.shoolini.ysaicds.vault.core.model.FacultyRecord
import edu.shoolini.ysaicds.vault.core.model.FacultyStaffProcessor
import edu.shoolini.ysaicds.vault.core.model.FacultyStudentAssignmentRecord
import edu.shoolini.ysaicds.vault.core.model.FacultyStudentSummary
import edu.shoolini.ysaicds.vault.core.model.PersonDocumentRef
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.core.util.VaultExcelEngine
import edu.shoolini.ysaicds.vault.ui.components.EXCEL_PICKER_MIME_TYPES
import edu.shoolini.ysaicds.vault.ui.components.EXCEL_XLSX_MIME
import edu.shoolini.ysaicds.vault.ui.components.VaultAvatarBadge
import edu.shoolini.ysaicds.vault.ui.components.openVaultBytesWithSystemViewer
import edu.shoolini.ysaicds.vault.ui.components.readUriBytesAndName
import edu.shoolini.ysaicds.vault.ui.components.writeBytesToUri
import edu.shoolini.ysaicds.vault.ui.theme.StatusDangerBgLight
import edu.shoolini.ysaicds.vault.ui.theme.StatusDangerLight
import edu.shoolini.ysaicds.vault.ui.theme.StatusSuccessBgLight
import edu.shoolini.ysaicds.vault.ui.theme.StatusSuccessLight
import edu.shoolini.ysaicds.vault.ui.theme.StatusWarningBgLight
import edu.shoolini.ysaicds.vault.ui.theme.StatusWarningLight
import edu.shoolini.ysaicds.vault.ui.theme.VaultTealDark
import kotlinx.coroutines.delay

/**
 * Native Faculty Directory & Faculty-Student Mapping screen.
 * Preserves YSAICDS web fields, seniority ordering, photo avatars, PhD Scholar counts,
 * `faculty_student_assignments` management, and strict RBAC/RLS enforcement.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FacultyManagementScreen(
    session: UserSession,
    uiState: FacultyManagementUiState,
    onRefreshClick: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onDesignationSelected: (String) -> Unit,
    onDepartmentSelected: (String) -> Unit,
    onFacultyTypeSelected: (String) -> Unit,
    onStatusSelected: (DirectoryStatus?) -> Unit,
    onClearFilters: () -> Unit,
    onOpenFacultyDetail: (FacultyRecord, FacultyDetailTab) -> Unit,
    onSelectDetailTab: (FacultyDetailTab) -> Unit,
    onCloseFacultyDetail: () -> Unit,
    onAddFacultyClick: () -> Unit,
    onEditFacultyClick: (FacultyRecord) -> Unit,
    onCloseEditor: () -> Unit,
    onSaveFaculty: (
        facultyId: String,
        name: String,
        facultyType: String,
        department: String,
        designation: String,
        qualification: String,
        specialization: String,
        email: String,
        mobile: String,
        officeDetails: String,
        joiningDate: String,
        tNo: String,
        srNo: String,
        seniorityOrder: Int?,
        status: DirectoryStatus,
        photoFileName: String?,
        photoBytes: ByteArray?
    ) -> Unit,
    onUpdateFacultyStatus: (FacultyRecord, DirectoryStatus) -> Unit,
    onOpenAssignStudent: (FacultyRecord) -> Unit,
    onCloseAssignStudent: () -> Unit,
    onSaveAssignment: (
        studentRegNo: String,
        faculty: FacultyRecord,
        assignmentType: AssignmentType,
        facultyEmailOverride: String,
        notes: String
    ) -> Unit,
    onRequestDeleteAssignment: (FacultyStudentAssignmentRecord) -> Unit,
    onConfirmDeleteAssignment: () -> Unit,
    onCancelDeleteAssignment: () -> Unit,
    onUploadDocument: (FacultyRecord, String, String, ByteArray) -> Unit,
    onOpenDocument: (String, String) -> Unit,
    onConsumeOpenedFile: () -> Unit,
    onRequestDeleteFaculty: (FacultyRecord) -> Unit,
    onConfirmDeleteFaculty: () -> Unit,
    onCancelDeleteFaculty: () -> Unit,
    onClearActionMessage: () -> Unit,
    onOpenStudentProfile: (FacultyMappedStudent) -> Unit = {},
    onImportExcel: (String, ByteArray) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val canViewFacultyProfile = session.canViewFacultyProfile
    val canViewFacultyAssignedStudents = session.canViewFacultyAssignedStudents
    val canAddFaculty = session.canAddFaculty
    val canEditFaculty = session.canEditFaculty
    val canDeleteFaculty = session.canDeleteFaculty
    val canImportFaculty = session.canImportFaculty
    val canExportFaculty = session.canExportFaculty
    val canUploadFacultyDocs = session.canUploadFacultyDocs
    val canDownloadFacultyDocs = session.canDownloadFacultyDocs
    var localDocError by remember { mutableStateOf<String?>(null) }
    var docUploadTitle by remember { mutableStateOf("") }
    var showDocUploadPrompt by remember { mutableStateOf<FacultyRecord?>(null) }

    LaunchedEffect(uiState.actionMessage) {
        if (!uiState.actionMessage.isNullOrBlank()) {
            delay(3500)
            onClearActionMessage()
        }
    }

    LaunchedEffect(localDocError) {
        if (!localDocError.isNullOrBlank()) {
            delay(3500)
            localDocError = null
        }
    }

    LaunchedEffect(uiState.openedFile) {
        val opened = uiState.openedFile ?: return@LaunchedEffect
        val err = openVaultBytesWithSystemViewer(context, opened.fileName, opened.bytes)
        if (err != null) localDocError = err
        onConsumeOpenedFile()
    }

    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val faculty = uiState.selectedFaculty
        val title = docUploadTitle.trim()
        docUploadTitle = ""
        if (uri != null && faculty != null && canUploadFacultyDocs) {
            val picked = readUriBytesAndName(context, uri)
            if (picked != null) {
                val (fileName, bytes) = picked
                onUploadDocument(faculty, title.ifEmpty { fileName }, fileName, bytes)
            } else {
                localDocError = "Unable to read the selected document."
            }
        }
    }

    if (uiState.selectedFaculty != null) {
        BackHandler(onBack = onCloseFacultyDetail)
    }

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefreshClick,
        modifier = modifier.fillMaxSize()
    ) {
        val selected = if (canViewFacultyProfile) uiState.selectedFaculty else null
        if (selected != null) {
            FacultyDetailView(
                faculty = selected,
                photoBytes = uiState.photoBytesFor(selected),
                summary = uiState.summaryFor(selected),
                allStudents = uiState.students,
                activeTab = uiState.selectedDetailTab,
                canEditFaculty = canEditFaculty,
                canDeleteFaculty = canDeleteFaculty,
                canViewAssignedStudents = canViewFacultyAssignedStudents,
                canUploadDocs = canUploadFacultyDocs,
                canDownloadDocs = canDownloadFacultyDocs,
                isMutating = uiState.isMutating,
                isOpeningFile = uiState.isOpeningFile,
                actionMessage = localDocError ?: uiState.actionMessage,
                onSelectTab = onSelectDetailTab,
                onBack = onCloseFacultyDetail,
                onEditClick = { onEditFacultyClick(selected) },
                onStatusChanged = { newStatus -> onUpdateFacultyStatus(selected, newStatus) },
                onAssignStudentClick = { onOpenAssignStudent(selected) },
                onDeleteAssignmentClick = onRequestDeleteAssignment,
                onUploadDocClick = { showDocUploadPrompt = selected },
                onOpenDocClick = onOpenDocument,
                onOpenStudentProfile = onOpenStudentProfile,
                onDeleteFacultyClick = { onRequestDeleteFaculty(selected) }
            )
        } else {
            FacultyDirectoryListView(
                session = session,
                uiState = uiState,
                canViewFacultyProfile = canViewFacultyProfile,
                canViewAssignedStudents = canViewFacultyAssignedStudents,
                canAddFaculty = canAddFaculty,
                canEditFaculty = canEditFaculty,
                canDeleteFaculty = canDeleteFaculty,
                canImportFaculty = canImportFaculty,
                canExportFaculty = canExportFaculty,
                actionMessage = localDocError ?: uiState.actionMessage,
                onRefreshClick = onRefreshClick,
                onSearchQueryChanged = onSearchQueryChanged,
                onDesignationSelected = onDesignationSelected,
                onDepartmentSelected = onDepartmentSelected,
                onFacultyTypeSelected = onFacultyTypeSelected,
                onStatusSelected = onStatusSelected,
                onClearFilters = onClearFilters,
                onOpenFacultyDetail = onOpenFacultyDetail,
                onAddFacultyClick = onAddFacultyClick,
                onEditFacultyClick = onEditFacultyClick,
                onOpenAssignStudent = onOpenAssignStudent,
                onRequestDeleteFaculty = onRequestDeleteFaculty,
                onImportExcel = onImportExcel,
                onSetLocalNotice = { localDocError = it }
            )
        }
    }

    // Add / Edit Faculty Dialog
    uiState.editorMode?.let { mode ->
        FacultyEditorDialog(
            mode = mode,
            isSaving = uiState.isMutating,
            errorMessage = uiState.mutationError,
            onDismiss = onCloseEditor,
            onSave = onSaveFaculty
        )
    }

    // Map Student to Faculty Dialog
    uiState.showAssignmentDialogFor?.let { targetFaculty ->
        FacultyStudentAssignmentDialog(
            faculty = targetFaculty,
            students = uiState.students,
            isSaving = uiState.isMutating,
            errorMessage = uiState.mutationError,
            onDismiss = onCloseAssignStudent,
            onAssign = { regNo, type, emailOverride, notes ->
                onSaveAssignment(regNo, targetFaculty, type, emailOverride, notes)
            }
        )
    }

    // Upload Document Title Prompt
    showDocUploadPrompt?.let { targetFaculty ->
        var titleInput by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showDocUploadPrompt = null },
            title = { Text("Upload Credential File") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Provide a display title before choosing the PDF or image for ${targetFaculty.name}.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("Document Title *") },
                        placeholder = { Text("e.g. CV, Joining Letter, PhD Degree") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        docUploadTitle = titleInput.trim()
                        showDocUploadPrompt = null
                        docPickerLauncher.launch(arrayOf("application/pdf", "image/*"))
                    },
                    enabled = titleInput.isNotBlank()
                ) {
                    Text("Choose File")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDocUploadPrompt = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Confirm Delete Faculty
    uiState.pendingDeleteFaculty?.let { pending ->
        AlertDialog(
            onDismissRequest = onCancelDeleteFaculty,
            title = { Text("Delete Faculty Profile") },
            text = {
                Text(
                    "Are you sure you want to permanently remove ${pending.name} (${pending.facultyId})? Associated assignment links will also be removed."
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmDeleteFaculty,
                    enabled = !uiState.isMutating,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (uiState.isMutating) "Deleting..." else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelDeleteFaculty, enabled = !uiState.isMutating) {
                    Text("Cancel")
                }
            }
        )
    }

    // Confirm Unlink Student Assignment
    uiState.pendingDeleteAssignment?.let { assignment ->
        AlertDialog(
            onDismissRequest = onCancelDeleteAssignment,
            title = { Text("Remove Student Mapping") },
            text = {
                Text(
                    "Remove ${assignment.assignmentType.displayLabel} mapping for student ${assignment.studentRegNo}?"
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmDeleteAssignment,
                    enabled = !uiState.isMutating,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (uiState.isMutating) "Removing..." else "Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelDeleteAssignment, enabled = !uiState.isMutating) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FacultyDirectoryListView(
    session: UserSession,
    uiState: FacultyManagementUiState,
    canViewFacultyProfile: Boolean,
    canViewAssignedStudents: Boolean,
    canAddFaculty: Boolean,
    canEditFaculty: Boolean,
    canDeleteFaculty: Boolean,
    canImportFaculty: Boolean,
    canExportFaculty: Boolean,
    actionMessage: String?,
    onRefreshClick: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onDesignationSelected: (String) -> Unit,
    onDepartmentSelected: (String) -> Unit,
    onFacultyTypeSelected: (String) -> Unit,
    onStatusSelected: (DirectoryStatus?) -> Unit,
    onClearFilters: () -> Unit,
    onOpenFacultyDetail: (FacultyRecord, FacultyDetailTab) -> Unit,
    onAddFacultyClick: () -> Unit,
    onEditFacultyClick: (FacultyRecord) -> Unit,
    onOpenAssignStudent: (FacultyRecord) -> Unit,
    onRequestDeleteFaculty: (FacultyRecord) -> Unit,
    onImportExcel: (String, ByteArray) -> Unit,
    onSetLocalNotice: (String) -> Unit
) {
    val context = LocalContext.current
    val excelImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && canImportFaculty) {
            val picked = readUriBytesAndName(context, uri)
            if (picked != null) {
                onImportExcel(picked.first, picked.second)
            } else {
                onSetLocalNotice("Unable to read the selected spreadsheet.")
            }
        }
    }
    val excelExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(EXCEL_XLSX_MIME)
    ) { uri ->
        if (uri != null) {
            val bytes = VaultExcelEngine.exportFacultyXlsx(uiState.filteredFaculty)
            val err = writeBytesToUri(context, uri, bytes)
            onSetLocalNotice(err ?: "Exported ${uiState.filteredFaculty.size} faculty members to Excel (.xlsx).")
        }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (uiState.isFacultyScoped) "My Faculty Profile" else "Faculty Directory",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (uiState.isFacultyScoped) {
                                "Own profile and assigned student supervision only"
                            } else {
                                "Department faculty profiles, PhD counts, and student mappings"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(onClick = onRefreshClick) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Refresh faculty directory")
                        }
                        if (canAddFaculty) {
                            Button(
                                onClick = onAddFacultyClick,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add")
                            }
                        }
                    }
                }

                if (!uiState.isFacultyScoped && (canImportFaculty || canExportFaculty)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (canImportFaculty) {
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
                        if (canExportFaculty) {
                            OutlinedButton(
                                onClick = { excelExportLauncher.launch("Faculty_Members_Export.xlsx") },
                                enabled = uiState.filteredFaculty.isNotEmpty(),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Export Excel", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }

                // Role / Scope Notice
                if (uiState.isFacultyScoped) {
                    FacultyNoticePill(
                        icon = Icons.Outlined.Shield,
                        text = "Faculty Scope: Viewing your linked faculty profile and assigned students under RLS.",
                        isWarning = false
                    )
                } else if (session.isReadOnly) {
                    FacultyNoticePill(
                        icon = Icons.Outlined.Lock,
                        text = "Read-Only Access: View profiles and download credentials only.",
                        isWarning = false
                    )
                }

                // Count pill
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Showing ${uiState.filteredFaculty.size} of ${uiState.allFaculty.size} faculty",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        AnimatedVisibility(visible = !actionMessage.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = actionMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        // Search & Filters (shown when not strictly 1 own profile or when filtering)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = uiState.filterCriteria.searchQuery,
                    onValueChange = onSearchQueryChanged,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    trailingIcon = {
                        if (uiState.filterCriteria.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChanged("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    placeholder = { Text("Search Faculty ID, Name, Email...") }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FilterList,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    DropdownFilterChip(
                        label = "Type",
                        selected = uiState.filterCriteria.facultyTypeFilter,
                        options = uiState.facultyTypeOptions,
                        onSelected = onFacultyTypeSelected
                    )
                    DropdownFilterChip(
                        label = "Designation",
                        selected = uiState.filterCriteria.designationFilter,
                        options = uiState.designationOptions,
                        onSelected = onDesignationSelected
                    )
                    DropdownFilterChip(
                        label = "Department",
                        selected = uiState.filterCriteria.departmentFilter,
                        options = uiState.departmentOptions,
                        onSelected = onDepartmentSelected
                    )
                    StatusDropdownFilterChip(
                        selected = uiState.filterCriteria.statusFilter,
                        onSelected = onStatusSelected
                    )
                    if (uiState.filterCriteria.hasActiveFilters) {
                        TextButton(onClick = onClearFilters) {
                            Text("Reset")
                        }
                    }
                }
            }
        }

        // Loading / Error / Empty / List States
        when {
            uiState.isLoading && uiState.allFaculty.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator()
                        Text("Loading Faculty Directory...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            !uiState.errorMessage.isNullOrBlank() && uiState.allFaculty.isEmpty() -> {
                FacultyErrorCard(
                    message = uiState.errorMessage,
                    isNetworkError = uiState.isNetworkError,
                    onRetry = onRefreshClick
                )
            }

            uiState.filteredFaculty.isEmpty() -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Inbox,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = if (uiState.isFacultyScoped) {
                                "No linked Faculty profile found"
                            } else if (uiState.filterCriteria.hasActiveFilters) {
                                "No faculty members match your filters"
                            } else {
                                "No faculty profiles available"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (uiState.isFacultyScoped) {
                                "No faculty record matches ${session.email}. Contact the Department Admin to link your faculty email."
                            } else if (uiState.filterCriteria.hasActiveFilters) {
                                "Try clearing search or filter selections."
                            } else {
                                "Add a faculty profile or pull to refresh."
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
                uiState.filteredFaculty.forEach { faculty ->
                    val summary = uiState.summaryFor(faculty)
                    FacultyMemberCard(
                        faculty = faculty,
                        photoBytes = uiState.photoBytesFor(faculty),
                        summary = summary,
                        canViewProfile = canViewFacultyProfile,
                        canViewAssignedStudents = canViewAssignedStudents,
                        canEditFaculty = canEditFaculty,
                        canDeleteFaculty = canDeleteFaculty,
                        onOpenProfile = { if (canViewFacultyProfile) onOpenFacultyDetail(faculty, FacultyDetailTab.PROFILE) },
                        onOpenAssignments = {
                            if (canEditFaculty) {
                                onOpenAssignStudent(faculty)
                            } else if (canViewFacultyProfile && canViewAssignedStudents) {
                                onOpenFacultyDetail(faculty, FacultyDetailTab.ASSIGNMENTS)
                            }
                        },
                        onEditClick = { onEditFacultyClick(faculty) },
                        onDeleteClick = { onRequestDeleteFaculty(faculty) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FacultyMemberCard(
    faculty: FacultyRecord,
    photoBytes: ByteArray?,
    summary: FacultyStudentSummary,
    canViewProfile: Boolean,
    canViewAssignedStudents: Boolean,
    canEditFaculty: Boolean,
    canDeleteFaculty: Boolean,
    onOpenProfile: () -> Unit,
    onOpenAssignments: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (canViewProfile) Modifier.clickable(onClick = onOpenProfile) else Modifier),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                VaultAvatarBadge(
                    initials = faculty.initials,
                    photoBytes = photoBytes,
                    size = 54.dp
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = faculty.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "ID: ${faculty.facultyId}",
                        style = MaterialTheme.typography.labelMedium,
                        fontFamily = FontFamily.Monospace,
                        color = VaultTealDark
                    )
                }
                DirectoryStatusBadge(status = faculty.status)
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                faculty.seniorityOrder?.takeIf { it > 0 }?.let { seq ->
                    InfoChip(text = "#$seq")
                }
                if (faculty.designation.isNotBlank()) {
                    InfoChip(text = faculty.designation, highlight = true)
                }
                InfoChip(text = faculty.facultyType.ifBlank { "CSE" })
                if (faculty.effectiveDepartment.isNotBlank() &&
                    !faculty.effectiveDepartment.equals(faculty.facultyType, ignoreCase = true)
                ) {
                    InfoChip(text = faculty.effectiveDepartment)
                }
                InfoChip(
                    text = "Total Students: ${summary.totalUniqueStudentsCount}",
                    highlight = summary.totalUniqueStudentsCount > 0
                )
                if (summary.assignedPhdScholarsCount > 0) {
                    InfoChip(text = "PhD: ${summary.assignedPhdScholarsCount}")
                }
                if (summary.assignedUgStudentsCount > 0) {
                    InfoChip(text = "UG: ${summary.assignedUgStudentsCount}")
                }
                if (summary.assignedPgStudentsCount > 0) {
                    InfoChip(text = "PG: ${summary.assignedPgStudentsCount}")
                }
            }

            HorizontalDivider()

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (faculty.qualification.isNotBlank()) {
                    DirectoryKeyValue("Qualification", faculty.qualification)
                }
                if (faculty.specialization.isNotBlank()) {
                    DirectoryKeyValue("Specialization", faculty.specialization)
                }
                if (faculty.email.isNotBlank()) {
                    DirectoryKeyValue("Email", faculty.email)
                }
                if (faculty.mobile.isNotBlank()) {
                    DirectoryKeyValue("Phone", faculty.mobile)
                }
                if (faculty.officeDetails.isNotBlank()) {
                    DirectoryKeyValue("Office", faculty.officeDetails)
                }
                if (faculty.joiningDate.isNotBlank()) {
                    DirectoryKeyValue("Joining Date", faculty.joiningDate)
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (canViewProfile) {
                        Button(
                            onClick = onOpenProfile,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Outlined.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Profile")
                        }
                    }
                    if (canEditFaculty || (canViewProfile && canViewAssignedStudents)) {
                        OutlinedButton(
                            onClick = onOpenAssignments,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Icon(Icons.Outlined.School, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (canEditFaculty) "Map Students" else "Students (${summary.totalUniqueStudentsCount})")
                        }
                    }
                }
                if (canEditFaculty || canDeleteFaculty) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (canEditFaculty) {
                            IconButton(onClick = onEditClick) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit faculty")
                            }
                        }
                        if (canDeleteFaculty) {
                            IconButton(onClick = onDeleteClick) {
                                Icon(
                                    Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete faculty",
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FacultyDetailView(
    faculty: FacultyRecord,
    photoBytes: ByteArray?,
    summary: FacultyStudentSummary,
    allStudents: List<DirectoryStudentRef>,
    activeTab: FacultyDetailTab,
    canEditFaculty: Boolean,
    canDeleteFaculty: Boolean,
    canViewAssignedStudents: Boolean,
    canUploadDocs: Boolean,
    canDownloadDocs: Boolean,
    isMutating: Boolean,
    isOpeningFile: Boolean,
    actionMessage: String?,
    onSelectTab: (FacultyDetailTab) -> Unit,
    onBack: () -> Unit,
    onEditClick: () -> Unit,
    onStatusChanged: (DirectoryStatus) -> Unit,
    onAssignStudentClick: () -> Unit,
    onDeleteAssignmentClick: (FacultyStudentAssignmentRecord) -> Unit,
    onUploadDocClick: () -> Unit,
    onOpenDocClick: (String, String) -> Unit,
    onOpenStudentProfile: (FacultyMappedStudent) -> Unit,
    onDeleteFacultyClick: () -> Unit
) {
    val studentsByRegNo = remember(allStudents) {
        allStudents.associateBy { it.regNo.trim().lowercase() }
    }
    var statusMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Back & Header Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Back to Faculty")
                    }
                    if (canEditFaculty || canDeleteFaculty) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (canEditFaculty) {
                                OutlinedButton(onClick = onEditClick) {
                                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Edit")
                                }
                            }
                            if (canDeleteFaculty) {
                                IconButton(onClick = onDeleteFacultyClick) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete faculty",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VaultAvatarBadge(
                        initials = faculty.initials,
                        photoBytes = photoBytes,
                        size = 68.dp
                    )
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = faculty.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "SU Code / Faculty ID: ${faculty.facultyId}",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = VaultTealDark
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (faculty.designation.isNotBlank()) InfoChip(faculty.designation, highlight = true)
                            InfoChip(faculty.facultyType.ifBlank { "CSE" })
                        }
                    }
                }

                // Status & Metrics Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Status:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Box {
                            DirectoryStatusBadge(
                                status = faculty.status,
                                modifier = if (canEditFaculty) {
                                    Modifier.clickable(enabled = !isMutating) { statusMenuExpanded = true }
                                } else {
                                    Modifier
                                }
                            )
                            DropdownMenu(
                                expanded = statusMenuExpanded,
                                onDismissRequest = { statusMenuExpanded = false }
                            ) {
                                DirectoryStatus.entries.forEach { st ->
                                    DropdownMenuItem(
                                        text = { Text(st.displayLabel) },
                                        onClick = {
                                            statusMenuExpanded = false
                                            if (st != faculty.status) onStatusChanged(st)
                                        }
                                    )
                                }
                            }
                        }
                    }
                    if (canViewAssignedStudents || canEditFaculty) {
                        InfoChip("Total Students: ${summary.totalUniqueStudentsCount}", highlight = summary.totalUniqueStudentsCount > 0)
                    }
                }
            }
        }

        AnimatedVisibility(visible = !actionMessage.isNullOrBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = actionMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        // Tabs
        val visibleTabs = FacultyDetailTab.entries.filter { tab ->
            when (tab) {
                FacultyDetailTab.PROFILE -> true
                FacultyDetailTab.ASSIGNMENTS -> canViewAssignedStudents || canEditFaculty
                FacultyDetailTab.DOCUMENTS -> canDownloadDocs || canUploadDocs
            }
        }
        val effectiveTab = if (activeTab in visibleTabs) activeTab else FacultyDetailTab.PROFILE
        TabRow(selectedTabIndex = visibleTabs.indexOf(effectiveTab).coerceAtLeast(0)) {
            visibleTabs.forEach { tab ->
                val countSuffix = when (tab) {
                    FacultyDetailTab.ASSIGNMENTS -> " (${summary.totalUniqueStudentsCount})"
                    FacultyDetailTab.DOCUMENTS -> " (${faculty.documents.size})"
                    FacultyDetailTab.PROFILE -> ""
                }
                Tab(
                    selected = effectiveTab == tab,
                    onClick = { onSelectTab(tab) },
                    text = { Text("${tab.label}$countSuffix", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                )
            }
        }

        when (effectiveTab) {
            FacultyDetailTab.PROFILE -> {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Faculty Profile Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        HorizontalDivider()
                        DirectoryKeyValue("Faculty ID / SU Code", faculty.facultyId)
                        faculty.seniorityOrder?.takeIf { it > 0 }?.let { seq ->
                            DirectoryKeyValue("Seniority Position", "#$seq")
                        }
                        if (faculty.tNo.isNotBlank()) DirectoryKeyValue("T. No.", faculty.tNo)
                        if (faculty.srNo.isNotBlank()) DirectoryKeyValue("Sr. No.", faculty.srNo)
                        DirectoryKeyValue("Full Name", faculty.name)
                        DirectoryKeyValue("Designation", faculty.designation.ifBlank { "-" })
                        DirectoryKeyValue("Department", faculty.effectiveDepartment.ifBlank { "-" })
                        DirectoryKeyValue("Faculty Type", faculty.facultyType.ifBlank { "CSE" })
                        DirectoryKeyValue("Qualification", faculty.qualification.ifBlank { "-" })
                        DirectoryKeyValue("Specialization", faculty.specialization.ifBlank { "-" })
                        DirectoryKeyValue("Office Details", faculty.officeDetails.ifBlank { "-" })
                        DirectoryKeyValue("Email Address", faculty.email.ifBlank { "-" })
                        DirectoryKeyValue("Mobile Number", faculty.mobile.ifBlank { "-" })
                        DirectoryKeyValue("Date of Joining", faculty.joiningDate.ifBlank { "-" })
                        DirectoryKeyValue("Status", faculty.status.displayLabel)
                    }
                }

                if (canViewAssignedStudents || canEditFaculty) {
                    Spacer(modifier = Modifier.height(12.dp))

                    StudentsUnderFacultyCard(
                        faculty = faculty,
                        summary = summary,
                        onOpenStudentProfile = onOpenStudentProfile
                    )
                }
            }

            FacultyDetailTab.ASSIGNMENTS -> {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Summary Metrics & Assign Button
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Faculty-Student Mapping",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                if (canEditFaculty) {
                                    Button(onClick = onAssignStudentClick, enabled = !isMutating) {
                                        Icon(Icons.Outlined.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Assign Student")
                                    }
                                }
                            }
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                InfoChip("Total Unique Students: ${summary.totalUniqueStudentsCount}", highlight = true)
                                InfoChip("PhD: ${summary.assignedPhdScholarsCount}", highlight = summary.assignedPhdScholarsCount > 0)
                                InfoChip("UG: ${summary.assignedUgStudentsCount}")
                                InfoChip("PG: ${summary.assignedPgStudentsCount}")
                                InfoChip("Research Supervisor: ${summary.researchSupervisorAssignments.size}")
                                InfoChip("Co-Supervisor: ${summary.coSupervisorAssignments.size}")
                                InfoChip("Academic Assignment: ${summary.academicAssignments.size}")
                            }
                        }
                    }

                    AssignmentGroupCard(
                        title = "Research Supervisor Assignments",
                        assignments = summary.researchSupervisorAssignments,
                        studentsByRegNo = studentsByRegNo,
                        canManage = canEditFaculty,
                        onDeleteAssignment = onDeleteAssignmentClick
                    )
                    AssignmentGroupCard(
                        title = "Co-Supervisor Assignments",
                        assignments = summary.coSupervisorAssignments,
                        studentsByRegNo = studentsByRegNo,
                        canManage = canEditFaculty,
                        onDeleteAssignment = onDeleteAssignmentClick
                    )
                    AssignmentGroupCard(
                        title = "Academic Assignments",
                        assignments = summary.academicAssignments,
                        studentsByRegNo = studentsByRegNo,
                        canManage = canEditFaculty,
                        onDeleteAssignment = onDeleteAssignmentClick
                    )

                    // Legacy PhD scholar supervisor matches not yet explicitly in faculty_student_assignments
                    val explicitRegNos = remember(summary) {
                        (summary.researchSupervisorAssignments +
                            summary.coSupervisorAssignments +
                            summary.academicAssignments)
                            .map { it.studentRegNo.trim().lowercase() }
                            .toSet()
                    }
                    val normalizedFacName = remember(faculty.name) {
                        FacultyStaffProcessor.normalizePersonNameForMatch(faculty.name)
                    }
                    val syncedPhdMatches = remember(allStudents, explicitRegNos, normalizedFacName) {
                        if (normalizedFacName.isEmpty()) {
                            emptyList()
                        } else {
                            allStudents.filter { st ->
                                st.isPhd &&
                                    !explicitRegNos.contains(st.regNo.trim().lowercase()) &&
                                    (FacultyStaffProcessor.normalizePersonNameForMatch(st.supervisor) == normalizedFacName ||
                                        FacultyStaffProcessor.normalizePersonNameForMatch(st.coSupervisor) == normalizedFacName)
                            }
                        }
                    }
                    if (syncedPhdMatches.isNotEmpty()) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Linked PhD Scholars from Scholar Profiles (${syncedPhdMatches.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                syncedPhdMatches.forEach { phd ->
                                    val roleLabel = if (FacultyStaffProcessor.normalizePersonNameForMatch(phd.supervisor) == normalizedFacName) {
                                        "Supervisor (PhD Record)"
                                    } else {
                                        "Co-Supervisor (PhD Record)"
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(phd.name, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                            Text(
                                                "${phd.regNo} • $roleLabel",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    HorizontalDivider()
                                }
                            }
                        }
                    }
                }
            }

            FacultyDetailTab.DOCUMENTS -> {
                PersonDocumentPortfolioCard(
                    title = "Faculty Credentials Portfolio",
                    documents = faculty.documents,
                    canUpload = canUploadDocs,
                    canDownload = canDownloadDocs,
                    isMutating = isMutating,
                    isOpeningFile = isOpeningFile,
                    onUploadClick = onUploadDocClick,
                    onOpenDocument = onOpenDocClick
                )
            }
        }
    }
}

@Composable
private fun StudentsUnderFacultyCard(
    faculty: FacultyRecord,
    summary: FacultyStudentSummary,
    onOpenStudentProfile: (FacultyMappedStudent) -> Unit
) {
    var studentSearch by remember(faculty.facultyId) { mutableStateOf("") }
    var categoryFilter by remember(faculty.facultyId) { mutableStateOf("ALL") }
    var assignmentFilter by remember(faculty.facultyId) { mutableStateOf<AssignmentType?>(null) }
    var statusFilter by remember(faculty.facultyId) { mutableStateOf("ALL") }

    val filteredStudents = remember(
        summary.mappedStudents,
        studentSearch,
        categoryFilter,
        assignmentFilter,
        statusFilter
    ) {
        val q = studentSearch.trim().lowercase()
        summary.mappedStudents.filter { item ->
            val matchesCat = categoryFilter == "ALL" || item.category.equals(categoryFilter, ignoreCase = true)
            val matchesAssign = assignmentFilter == null || item.assignmentTypes.contains(assignmentFilter)
            val matchesStatus = when (statusFilter) {
                "ACTIVE" -> item.isActive
                "INACTIVE" -> !item.isActive
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                item.name.lowercase().contains(q) ||
                item.regNo.lowercase().contains(q) ||
                item.programme.lowercase().contains(q)
            matchesCat && matchesAssign && matchesStatus && matchesQuery
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Students Under This Faculty",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Verified automatically from supervision and academic mapping records",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                InfoChip(
                    text = "Total: ${summary.totalUniqueStudentsCount}",
                    highlight = summary.totalUniqueStudentsCount > 0
                )
            }

            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                InfoChip("PhD: ${summary.assignedPhdScholarsCount}", highlight = summary.assignedPhdScholarsCount > 0)
                InfoChip("UG: ${summary.assignedUgStudentsCount}")
                InfoChip("PG: ${summary.assignedPgStudentsCount}")
            }

            OutlinedTextField(
                value = studentSearch,
                onValueChange = { studentSearch = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                trailingIcon = {
                    if (studentSearch.isNotEmpty()) {
                        IconButton(onClick = { studentSearch = "" }) {
                            Icon(Icons.Outlined.Close, contentDescription = "Clear search")
                        }
                    }
                },
                placeholder = { Text("Search student name or Registration No...") }
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("ALL" to "All Types", "PhD" to "PhD", "PG" to "PG", "UG" to "UG").forEach { (key, label) ->
                    FilterChip(
                        selected = categoryFilter == key,
                        onClick = { categoryFilter = key },
                        label = { Text(label) }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = assignmentFilter == null,
                    onClick = { assignmentFilter = null },
                    label = { Text("All Roles") }
                )
                AssignmentType.entries.forEach { roleType ->
                    FilterChip(
                        selected = assignmentFilter == roleType,
                        onClick = { assignmentFilter = if (assignmentFilter == roleType) null else roleType },
                        label = { Text(roleType.displayLabel) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("ALL" to "All Status", "ACTIVE" to "Active", "INACTIVE" to "Inactive").forEach { (key, label) ->
                    FilterChip(
                        selected = statusFilter == key,
                        onClick = { statusFilter = key },
                        label = { Text(label) }
                    )
                }
            }

            HorizontalDivider()

            if (filteredStudents.isEmpty()) {
                Text(
                    text = if (summary.totalUniqueStudentsCount == 0) {
                        "No verified students currently mapped to ${faculty.name}."
                    } else {
                        "No students match the selected search or filter criteria."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                filteredStudents.forEachIndexed { idx, item ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenStudentProfile(item) }
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${idx + 1}. ${item.name}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (item.isActive) StatusSuccessBgLight else StatusDangerBgLight
                                ) {
                                    Text(
                                        text = item.status.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (item.isActive) StatusSuccessLight else StatusDangerLight,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Reg No: ${item.regNo} • ${item.category} • ${item.programme}",
                                style = MaterialTheme.typography.bodySmall,
                                color = VaultTealDark
                            )
                            @OptIn(ExperimentalLayoutApi::class)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                item.assignmentTypes.forEach { t ->
                                    InfoChip(text = t.displayLabel, highlight = t == AssignmentType.RESEARCH_SUPERVISOR)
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
private fun AssignmentGroupCard(
    title: String,
    assignments: List<FacultyStudentAssignmentRecord>,
    studentsByRegNo: Map<String, DirectoryStudentRef>,
    canManage: Boolean,
    onDeleteAssignment: (FacultyStudentAssignmentRecord) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "$title (${assignments.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            if (assignments.isEmpty()) {
                Text(
                    text = "No assignments recorded in this category.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                assignments.forEach { assignment ->
                    val student = studentsByRegNo[assignment.studentRegNo.trim().lowercase()]
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = student?.let { "${it.name} (${it.studentType})" } ?: assignment.studentRegNo,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Reg No: ${assignment.studentRegNo}",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                                color = VaultTealDark
                            )
                            if (assignment.notes.isNotBlank()) {
                                Text(
                                    text = "Notes: ${assignment.notes}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (canManage) {
                            IconButton(onClick = { onDeleteAssignment(assignment) }) {
                                Icon(
                                    imageVector = Icons.Outlined.LinkOff,
                                    contentDescription = "Remove assignment",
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
private fun FacultyEditorDialog(
    mode: FacultyEditorMode,
    isSaving: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (
        facultyId: String,
        name: String,
        facultyType: String,
        department: String,
        designation: String,
        qualification: String,
        specialization: String,
        email: String,
        mobile: String,
        officeDetails: String,
        joiningDate: String,
        tNo: String,
        srNo: String,
        seniorityOrder: Int?,
        status: DirectoryStatus,
        photoFileName: String?,
        photoBytes: ByteArray?
    ) -> Unit
) {
    val context = LocalContext.current
    val existing = (mode as? FacultyEditorMode.Edit)?.existing
    var facultyId by remember(mode) { mutableStateOf(existing?.facultyId.orEmpty()) }
    var name by remember(mode) { mutableStateOf(existing?.name.orEmpty()) }
    var facultyType by remember(mode) { mutableStateOf(existing?.facultyType?.ifBlank { "CSE" } ?: "CSE") }
    var department by remember(mode) { mutableStateOf(existing?.effectiveDepartment.orEmpty()) }
    var designation by remember(mode) { mutableStateOf(existing?.designation.orEmpty()) }
    var qualification by remember(mode) { mutableStateOf(existing?.qualification.orEmpty()) }
    var specialization by remember(mode) { mutableStateOf(existing?.specialization.orEmpty()) }
    var email by remember(mode) { mutableStateOf(existing?.email.orEmpty()) }
    var mobile by remember(mode) { mutableStateOf(existing?.mobile.orEmpty()) }
    var officeDetails by remember(mode) { mutableStateOf(existing?.officeDetails.orEmpty()) }
    var joiningDate by remember(mode) { mutableStateOf(existing?.joiningDate.orEmpty()) }
    var tNo by remember(mode) { mutableStateOf(existing?.tNo.orEmpty()) }
    var srNo by remember(mode) { mutableStateOf(existing?.srNo.orEmpty()) }
    var seniorityOrderText by remember(mode) {
        mutableStateOf(existing?.seniorityOrder?.takeIf { it > 0 }?.toString().orEmpty())
    }
    var status by remember(mode) { mutableStateOf(existing?.status ?: DirectoryStatus.ACTIVE) }
    var photoName by remember(mode) { mutableStateOf<String?>(null) }
    var photoBytes by remember(mode) { mutableStateOf<ByteArray?>(null) }
    var photoErr by remember { mutableStateOf<String?>(null) }
    var typeMenuOpen by remember { mutableStateOf(false) }
    var statusMenuOpen by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val picked = readUriBytesAndName(context, uri)
            if (picked != null) {
                photoName = picked.first
                photoBytes = picked.second
                photoErr = null
            } else {
                photoErr = "Could not read selected image."
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = {
            Text(if (mode is FacultyEditorMode.Create) "Add Faculty Member" else "Edit Faculty: ${existing?.name}")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!errorMessage.isNullOrBlank() || !photoErr.isNullOrBlank()) {
                    Text(
                        text = photoErr ?: errorMessage.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                // Optional Photo Picker Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VaultAvatarBadge(
                        initials = if (name.isNotBlank()) FacultyRecord(facultyId = facultyId, name = name).initials else "?",
                        photoBytes = photoBytes,
                        size = 48.dp
                    )
                    OutlinedButton(
                        onClick = { photoPicker.launch(arrayOf("image/*")) },
                        enabled = !isSaving
                    ) {
                        Icon(Icons.Outlined.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(photoName ?: if (existing?.photo?.isNotBlank() == true) "Change Photo" else "Select Photo")
                    }
                }

                OutlinedTextField(
                    value = facultyId,
                    onValueChange = { facultyId = it },
                    enabled = mode is FacultyEditorMode.Create && !isSaving,
                    label = { Text("Faculty ID / SU Code *") },
                    placeholder = { Text("e.g. SU120") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    enabled = !isSaving,
                    label = { Text("Full Name *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = facultyType,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Faculty Type *") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isSaving) { typeMenuOpen = true }
                        )
                        DropdownMenu(expanded = typeMenuOpen, onDismissRequest = { typeMenuOpen = false }) {
                            listOf("CSE", "Mathematics").forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option) },
                                    onClick = {
                                        facultyType = option
                                        if (department.isBlank() || department == "CSE" || department == "Mathematics") {
                                            department = option
                                        }
                                        typeMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedTextField(
                            value = status.displayLabel,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Status") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isSaving) { statusMenuOpen = true }
                        )
                        DropdownMenu(expanded = statusMenuOpen, onDismissRequest = { statusMenuOpen = false }) {
                            DirectoryStatus.entries.forEach { st ->
                                DropdownMenuItem(
                                    text = { Text(st.displayLabel) },
                                    onClick = {
                                        status = st
                                        statusMenuOpen = false
                                    }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = department,
                    onValueChange = { department = it },
                    enabled = !isSaving,
                    label = { Text("Department") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = designation,
                    onValueChange = { designation = it },
                    enabled = !isSaving,
                    label = { Text("Designation *") },
                    placeholder = { Text("e.g. Associate Professor") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = qualification,
                    onValueChange = { qualification = it },
                    enabled = !isSaving,
                    label = { Text("Qualification") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = specialization,
                    onValueChange = { specialization = it },
                    enabled = !isSaving,
                    label = { Text("Specialization") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    enabled = !isSaving,
                    label = { Text("Email Address") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    enabled = !isSaving,
                    label = { Text("Mobile Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = officeDetails,
                    onValueChange = { officeDetails = it },
                    enabled = !isSaving,
                    label = { Text("Office Details") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = joiningDate,
                    onValueChange = { joiningDate = it },
                    enabled = !isSaving,
                    label = { Text("Date of Joining") },
                    placeholder = { Text("YYYY-MM-DD or DD.MM.YYYY") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = tNo,
                        onValueChange = { tNo = it },
                        enabled = !isSaving,
                        label = { Text("T. No.") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = srNo,
                        onValueChange = { srNo = it },
                        enabled = !isSaving,
                        label = { Text("Sr. No.") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = seniorityOrderText,
                    onValueChange = { input -> seniorityOrderText = input.filter { it.isDigit() } },
                    enabled = !isSaving,
                    label = { Text("Seniority Position (Optional)") },
                    placeholder = {
                        Text(
                            if (mode is FacultyEditorMode.Create) "Leave blank to append at end"
                            else "Uploaded Excel sequence"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        facultyId,
                        name,
                        facultyType,
                        department,
                        designation,
                        qualification,
                        specialization,
                        email,
                        mobile,
                        officeDetails,
                        joiningDate,
                        tNo,
                        srNo,
                        seniorityOrderText.trim().toIntOrNull()?.takeIf { it > 0 },
                        status,
                        photoName,
                        photoBytes
                    )
                },
                enabled = !isSaving
            ) {
                Text(if (isSaving) "Saving..." else if (mode is FacultyEditorMode.Create) "Create" else "Save")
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
private fun FacultyStudentAssignmentDialog(
    faculty: FacultyRecord,
    students: List<DirectoryStudentRef>,
    isSaving: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onAssign: (
        studentRegNo: String,
        assignmentType: AssignmentType,
        facultyEmailOverride: String,
        notes: String
    ) -> Unit
) {
    var studentFilter by remember { mutableStateOf("") }
    var selectedRegNo by remember { mutableStateOf("") }
    var assignmentType by remember { mutableStateOf(AssignmentType.RESEARCH_SUPERVISOR) }
    var facultyEmail by remember(faculty.facultyId) { mutableStateOf(faculty.email) }
    var notes by remember { mutableStateOf("") }
    var roleMenuOpen by remember { mutableStateOf(false) }

    val matchingStudents = remember(students, studentFilter) {
        val q = studentFilter.trim().lowercase()
        students.filter {
            q.isEmpty() ||
                it.name.lowercase().contains(q) ||
                it.regNo.lowercase().contains(q) ||
                it.studentType.lowercase().contains(q)
        }.take(25)
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text("Assign Student to ${faculty.name}") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!errorMessage.isNullOrBlank()) {
                    Text(errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                OutlinedTextField(
                    value = studentFilter,
                    onValueChange = { studentFilter = it },
                    enabled = !isSaving,
                    label = { Text("Search Student (UG / PG / PhD)") },
                    placeholder = { Text("Type name or registration no.") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (matchingStudents.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        matchingStudents.take(6).forEach { st ->
                            val isSelected = selectedRegNo.equals(st.regNo, ignoreCase = true)
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = !isSaving) { selectedRegNo = st.regNo }
                            ) {
                                Text(
                                    text = "${st.name} (${st.regNo} • ${st.studentType})",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = selectedRegNo,
                    onValueChange = { selectedRegNo = it },
                    enabled = !isSaving,
                    label = { Text("Selected Student Reg No. *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = assignmentType.displayLabel,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Assignment Role *") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isSaving) { roleMenuOpen = true }
                    )
                    DropdownMenu(expanded = roleMenuOpen, onDismissRequest = { roleMenuOpen = false }) {
                        AssignmentType.entries.forEach { t ->
                            DropdownMenuItem(
                                text = { Text(t.displayLabel) },
                                onClick = {
                                    assignmentType = t
                                    roleMenuOpen = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = facultyEmail,
                    onValueChange = { facultyEmail = it },
                    enabled = !isSaving,
                    label = { Text("Faculty Login Email (for RLS)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    enabled = !isSaving,
                    label = { Text("Notes (Optional)") },
                    placeholder = { Text("e.g. RGC Guide / Coursework Advisor") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onAssign(selectedRegNo, assignmentType, facultyEmail, notes) },
                enabled = !isSaving && selectedRegNo.isNotBlank()
            ) {
                Text(if (isSaving) "Assigning..." else "Assign Student")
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
internal fun PersonDocumentPortfolioCard(
    title: String,
    documents: List<PersonDocumentRef>,
    canUpload: Boolean,
    canDownload: Boolean = true,
    isMutating: Boolean,
    isOpeningFile: Boolean,
    onUploadClick: () -> Unit,
    onOpenDocument: (String, String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (canUpload) {
                    Button(onClick = onUploadClick, enabled = !isMutating) {
                        Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Upload")
                    }
                }
            }

            if (documents.isEmpty()) {
                Text(
                    text = "No documents uploaded yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                documents.forEach { doc ->
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(doc.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                if (doc.date.isNotBlank()) {
                                    Text(
                                        text = doc.date.take(10),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        if (canDownload) {
                            OutlinedButton(
                                onClick = { onOpenDocument("${doc.name}.pdf", doc.fileRef) },
                                enabled = !isOpeningFile && doc.fileRef.isNotBlank()
                            ) {
                                Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Open")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DirectoryStatusBadge(
    status: DirectoryStatus,
    modifier: Modifier = Modifier
) {
    val (bg, fg) = when (status) {
        DirectoryStatus.ACTIVE -> StatusSuccessBgLight to StatusSuccessLight
        DirectoryStatus.ON_LEAVE -> StatusWarningBgLight to StatusWarningLight
        DirectoryStatus.INACTIVE, DirectoryStatus.RETIRED, DirectoryStatus.RESIGNED ->
            StatusDangerBgLight to StatusDangerLight
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Text(
            text = status.displayLabel,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
internal fun DirectoryKeyValue(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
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
internal fun InfoChip(text: String, highlight: Boolean = false) {
    Surface(
        color = if (highlight) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(6.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = if (highlight) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun FacultyNoticePill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    isWarning: Boolean
) {
    Surface(
        color = if (isWarning) StatusWarningBgLight else MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isWarning) StatusWarningLight else MaterialTheme.colorScheme.onSecondaryContainer,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = if (isWarning) StatusWarningLight else MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
private fun DropdownFilterChip(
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
                text = { Text("All $label") },
                onClick = {
                    expanded = false
                    onSelected("")
                }
            )
            options.forEach { opt ->
                DropdownMenuItem(
                    text = { Text(opt) },
                    onClick = {
                        expanded = false
                        onSelected(opt)
                    }
                )
            }
        }
    }
}

@Composable
internal fun StatusDropdownFilterChip(
    selected: DirectoryStatus?,
    onSelected: (DirectoryStatus?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = selected != null,
            onClick = { expanded = true },
            label = { Text(selected?.displayLabel ?: "Status") }
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("All Statuses") },
                onClick = {
                    expanded = false
                    onSelected(null)
                }
            )
            DirectoryStatus.entries.forEach { st ->
                DropdownMenuItem(
                    text = { Text(st.displayLabel) },
                    onClick = {
                        expanded = false
                        onSelected(st)
                    }
                )
            }
        }
    }
}

@Composable
internal fun FacultyErrorCard(
    message: String,
    isNetworkError: Boolean,
    onRetry: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (isNetworkError) Icons.Outlined.WifiOff else Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
                Text(
                    text = if (isNetworkError) "Connection Issue" else "Unable to Load Directory",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Button(onClick = onRetry) {
                Text("Retry")
            }
        }
    }
}
