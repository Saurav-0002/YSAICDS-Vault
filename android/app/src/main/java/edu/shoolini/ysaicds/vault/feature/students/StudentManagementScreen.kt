package edu.shoolini.ysaicds.vault.feature.students

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Lock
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import edu.shoolini.ysaicds.vault.core.model.StudentCategory
import edu.shoolini.ysaicds.vault.core.model.StudentListProcessor
import edu.shoolini.ysaicds.vault.core.model.StudentRecord
import edu.shoolini.ysaicds.vault.core.model.StudentStatus
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.core.util.VaultExcelEngine
import edu.shoolini.ysaicds.vault.ui.components.EXCEL_PICKER_MIME_TYPES
import edu.shoolini.ysaicds.vault.ui.components.EXCEL_XLSX_MIME
import edu.shoolini.ysaicds.vault.ui.components.readUriBytesAndName
import edu.shoolini.ysaicds.vault.ui.components.writeBytesToUri
import edu.shoolini.ysaicds.vault.ui.navigation.VaultDestination
import edu.shoolini.ysaicds.vault.ui.theme.StatusDangerBgLight
import edu.shoolini.ysaicds.vault.ui.theme.StatusDangerLight
import edu.shoolini.ysaicds.vault.ui.theme.StatusSuccessBgLight
import edu.shoolini.ysaicds.vault.ui.theme.StatusSuccessLight
import edu.shoolini.ysaicds.vault.ui.theme.VaultTealDark
import kotlinx.coroutines.delay

/**
 * Complete native UG / PG Student Management screen supporting search, Programme/Semester/Batch/Status
 * filters, pagination, pull-to-refresh, full profile inspection, Add/Edit/Status/Delete (RBAC gated).
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StudentManagementScreen(
    category: StudentCategory,
    session: UserSession,
    uiState: StudentManagementUiState,
    onRefreshClick: () -> Unit,
    onNavigate: (VaultDestination) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onProgrammeSelected: (String) -> Unit,
    onSemesterSelected: (String) -> Unit,
    onBatchSelected: (String) -> Unit,
    onStatusSelected: (StudentStatus?) -> Unit,
    onClearFilters: () -> Unit,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onStudentClick: (StudentRecord) -> Unit,
    onCloseStudentDetail: () -> Unit,
    onAddStudentClick: () -> Unit,
    onEditStudentClick: (StudentRecord) -> Unit,
    onCloseEditor: () -> Unit,
    onSaveStudent: (
        regNo: String,
        rollNo: String,
        name: String,
        programme: String,
        semester: String,
        batch: String,
        mobile: String,
        email: String,
        admissionDate: String,
        status: StudentStatus
    ) -> Unit,
    onChangeStatus: (StudentRecord, StudentStatus) -> Unit,
    onRequestDelete: (StudentRecord) -> Unit,
    onConfirmDelete: () -> Unit,
    onCancelDelete: () -> Unit,
    onClearActionMessage: () -> Unit,
    onImportExcel: (String, ByteArray) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val canAddStudents = session.canAddStudents
    val canEditStudents = session.canEditStudents
    val canDeleteStudents = session.canDeleteStudents
    val canImportStudents = session.canImportStudents
    val canExportStudents = session.canExportStudents
    val canViewStudentProfile = session.canViewStudentProfile
    var excelNotice by remember { mutableStateOf<String?>(null) }
    val filteredStudentsForExport = remember(uiState.allStudents, uiState.filterCriteria) {
        StudentListProcessor.filterStudents(uiState.allStudents, uiState.filterCriteria)
    }

    val excelImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null && session.canImportStudents) {
            val picked = readUriBytesAndName(context, uri)
            if (picked != null) {
                onImportExcel(picked.first, picked.second)
            } else {
                excelNotice = "Unable to read the selected Excel file."
            }
        }
    }

    val excelExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(EXCEL_XLSX_MIME)
    ) { uri ->
        if (uri != null) {
            val bytes = VaultExcelEngine.exportStudentsXlsx(category, filteredStudentsForExport)
            val err = writeBytesToUri(context, uri, bytes)
            excelNotice = err ?: "Exported ${filteredStudentsForExport.size} ${category.wireValue} students to Excel (.xlsx)."
        }
    }

    LaunchedEffect(uiState.actionMessage) {
        if (!uiState.actionMessage.isNullOrBlank()) {
            delay(3500)
            onClearActionMessage()
        }
    }

    LaunchedEffect(excelNotice) {
        if (!excelNotice.isNullOrBlank()) {
            delay(3500)
            excelNotice = null
        }
    }

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefreshClick,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val displayNotice = excelNotice ?: uiState.actionMessage
            if (!displayNotice.isNullOrBlank()) {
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
                            text = displayNotice,
                            style = MaterialTheme.typography.bodySmall,
                            color = StatusSuccessLight,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                excelNotice = null
                                onClearActionMessage()
                            },
                            modifier = Modifier.size(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Dismiss",
                                tint = StatusSuccessLight,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Switch quickly between UG / PG / PhD views
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = category == StudentCategory.UG,
                    onClick = { onNavigate(VaultDestination.UG_STUDENTS) },
                    label = { Text("UG Students") }
                )
                FilterChip(
                    selected = category == StudentCategory.PG,
                    onClick = { onNavigate(VaultDestination.PG_STUDENTS) },
                    label = { Text("PG Students") }
                )
                FilterChip(
                    selected = false,
                    onClick = { onNavigate(VaultDestination.PHD_SCHOLARS) },
                    label = { Text("PhD Scholars") }
                )
            }

            // Header Card with optional Add Student control for Super Admin & Dept Admin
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
                                imageVector = Icons.Outlined.School,
                                contentDescription = null,
                                tint = VaultTealDark,
                                modifier = Modifier.size(26.dp)
                            )
                            Column {
                                Text(
                                    text = "${category.displayLabel} Directory",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${uiState.pagedStudents.totalFilteredCount} matching • ${uiState.allStudents.size} total loaded",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (canAddStudents) {
                            Button(
                                onClick = onAddStudentClick,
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

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (canImportStudents) {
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
                        if (canExportStudents) {
                            OutlinedButton(
                                onClick = { excelExportLauncher.launch("${category.wireValue}_Students_Export.xlsx") },
                                enabled = filteredStudentsForExport.isNotEmpty(),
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

            // Role-specific RLS / Read-Only Notice
            if (session.seesOnlyAssignedStudents) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, VaultTealDark.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Faculty Scope (RLS Enforced): Showing only ${category.wireValue} students assigned to your profile.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            } else if (session.isReadOnly) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "Read-Only Access: View student records and NOC status only. Create, edit, and delete controls are hidden.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            // Search and Multi-Filters Panel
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
                        placeholder = { Text("Search Reg No, Roll No, Name, Batch...") },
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

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        DropdownFilterChip(
                            label = "Programme",
                            selectedValue = uiState.filterCriteria.programme,
                            options = uiState.availableProgrammes,
                            onSelected = onProgrammeSelected
                        )
                        DropdownFilterChip(
                            label = "Semester",
                            selectedValue = uiState.filterCriteria.semester,
                            options = uiState.availableSemesters,
                            onSelected = onSemesterSelected
                        )
                        DropdownFilterChip(
                            label = "Batch",
                            selectedValue = uiState.filterCriteria.batch,
                            options = uiState.availableBatches,
                            onSelected = onBatchSelected
                        )
                        StatusDropdownFilterChip(
                            selectedStatus = uiState.filterCriteria.status,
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

            // Body States: Loading / Error / Empty / List
            when {
                uiState.isLoading && uiState.allStudents.isEmpty() -> {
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
                                text = "Loading ${category.displayLabel} from Supabase...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                uiState.errorMessage != null && uiState.allStudents.isEmpty() -> {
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
                                    imageVector = if (uiState.isNetworkError) Icons.Outlined.WifiOff else Icons.Outlined.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer
                                )
                                Text(
                                    text = if (uiState.isNetworkError) "Network Error" else "Failed to Load Students",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            Text(
                                text = uiState.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Button(onClick = onRefreshClick) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Retry")
                            }
                        }
                    }
                }

                uiState.pagedStudents.items.isEmpty() -> {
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
                                    "No ${category.displayLabel} Match Filters"
                                } else {
                                    "No ${category.displayLabel} Found"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = when {
                                    uiState.filterCriteria.hasActiveFilters ->
                                        "Try clearing or adjusting your search query and filters."
                                    session.seesOnlyAssignedStudents ->
                                        "No ${category.wireValue} students are currently assigned to your faculty profile."
                                    else ->
                                        "No ${category.wireValue} student profiles exist in Supabase yet."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (uiState.filterCriteria.hasActiveFilters) {
                                OutlinedButton(onClick = onClearFilters) {
                                    Text("Clear Filters")
                                }
                            } else {
                                OutlinedButton(onClick = onRefreshClick) {
                                    Icon(
                                        imageVector = Icons.Outlined.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Refresh")
                                }
                            }
                        }
                    }
                }

                else -> {
                    if (uiState.errorMessage != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = uiState.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    uiState.pagedStudents.items.forEach { student ->
                        StudentSummaryCard(
                            student = student,
                            canViewProfile = canViewStudentProfile,
                            canEditStudents = canEditStudents,
                            canDeleteStudents = canDeleteStudents,
                            onClick = { if (canViewStudentProfile) onStudentClick(student) },
                            onEditClick = { onEditStudentClick(student) },
                            onDeleteClick = { onRequestDelete(student) }
                        )
                    }

                    // Pagination Bar
                    val paged = uiState.pagedStudents
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = onPreviousPage,
                                enabled = paged.currentPage > 1
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowLeft,
                                    contentDescription = "Previous page",
                                    modifier = Modifier.size(18.dp)
                                )
                                Text("Prev")
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "Page ${paged.currentPage} of ${paged.totalPages}",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${paged.startItemIndex}–${paged.endItemIndex} of ${paged.totalFilteredCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            OutlinedButton(
                                onClick = onNextPage,
                                enabled = paged.currentPage < paged.totalPages
                            ) {
                                Text("Next")
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                    contentDescription = "Next page",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Complete Student Profile Detail Modal
    if (canViewStudentProfile) {
        uiState.selectedStudent?.let { detailStudent ->
            StudentProfileDetailDialog(
                student = detailStudent,
                canEditStudents = canEditStudents,
                canDeleteStudents = canDeleteStudents,
                isMutating = uiState.isMutating,
                onDismiss = onCloseStudentDetail,
                onEditClick = { onEditStudentClick(detailStudent) },
                onStatusSelected = { newStatus -> onChangeStatus(detailStudent, newStatus) },
                onDeleteClick = { onRequestDelete(detailStudent) }
            )
        }
    }

    // Add / Edit Student Modal
    uiState.editorMode?.let { mode ->
        StudentEditorDialog(
            mode = mode,
            isSaving = uiState.isMutating,
            errorMessage = uiState.mutationError,
            onDismiss = onCloseEditor,
            onSave = onSaveStudent
        )
    }

    // Delete Confirmation Modal
    uiState.pendingDeleteStudent?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!uiState.isMutating) onCancelDelete() },
            title = { Text("Delete Student Profile") },
            text = {
                Text(
                    "Delete ${target.name} (${target.regNo}) from Supabase? This action cannot be undone."
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmDelete,
                    enabled = !uiState.isMutating,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text(if (uiState.isMutating) "Deleting..." else "Delete")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onCancelDelete,
                    enabled = !uiState.isMutating
                ) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun StudentSummaryCard(
    student: StudentRecord,
    canViewProfile: Boolean,
    canEditStudents: Boolean,
    canDeleteStudents: Boolean,
    onClick: () -> Unit,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .then(if (canViewProfile) Modifier.clickable(onClick = onClick) else Modifier)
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
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = student.name.ifBlank { "Unnamed Student" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append("Reg: ${student.regNo}")
                            if (student.rollNo.isNotBlank()) {
                                append("  •  Roll: ${student.rollNo}")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                StudentStatusBadge(status = student.status)
            }

            val metaParts = listOfNotNull(
                student.programme.takeIf { it.isNotBlank() },
                student.semester.takeIf { it.isNotBlank() }?.let { "Sem $it" },
                student.batch.takeIf { it.isNotBlank() }?.let { "Batch $it" }
            )
            if (metaParts.isNotEmpty()) {
                Text(
                    text = metaParts.joinToString("  •  "),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (student.isNocIssued) {
                        StatusSuccessBgLight
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Text(
                        text = if (student.isNocIssued) {
                            if (student.nocNumber.isNotBlank()) "NOC: ${student.nocNumber}" else "NOC Issued"
                        } else {
                            "NOC: Not Issued"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (student.isNocIssued) {
                            StatusSuccessLight
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                if (canEditStudents || canDeleteStudents) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (canEditStudents) {
                            IconButton(
                                onClick = onEditClick,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Edit student",
                                    tint = VaultTealDark,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (canDeleteStudents) {
                            IconButton(
                                onClick = onDeleteClick,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete student",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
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
private fun StudentStatusBadge(status: StudentStatus) {
    val (bgColor, textColor) = when (status) {
        StudentStatus.ACTIVE -> StatusSuccessBgLight to StatusSuccessLight
        StudentStatus.INACTIVE -> StatusDangerBgLight to StatusDangerLight
        StudentStatus.ARCHIVED -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bgColor
    ) {
        Text(
            text = status.displayLabel.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
        )
    }
}

@Composable
private fun DropdownFilterChip(
    label: String,
    selectedValue: String,
    options: List<String>,
    onSelected: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = selectedValue.isNotBlank(),
            onClick = { expanded = true },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Outlined.FilterList,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            },
            label = {
                Text(if (selectedValue.isBlank()) label else "$label: $selectedValue")
            }
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("All ${label}s") },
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
private fun StatusDropdownFilterChip(
    selectedStatus: StudentStatus?,
    onSelected: (StudentStatus?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = selectedStatus != null,
            onClick = { expanded = true },
            label = {
                Text(selectedStatus?.let { "Status: ${it.displayLabel}" } ?: "Status")
            }
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("All Statuses") },
                onClick = {
                    expanded = false
                    onSelected(null)
                }
            )
            StudentStatus.entries.forEach { status ->
                DropdownMenuItem(
                    text = { Text(status.displayLabel) },
                    onClick = {
                        expanded = false
                        onSelected(status)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentProfileDetailDialog(
    student: StudentRecord,
    canEditStudents: Boolean,
    canDeleteStudents: Boolean,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onEditClick: () -> Unit,
    onStatusSelected: (StudentStatus) -> Unit,
    onDeleteClick: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = student.name.ifBlank { student.regNo },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                StudentStatusBadge(status = student.status)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DetailFieldRow("Registration No.", student.regNo)
                if (student.type == StudentCategory.UG || student.rollNo.isNotBlank()) {
                    DetailFieldRow("Roll Number", student.rollNo.ifBlank { "—" })
                }
                DetailFieldRow("Category", student.type.displayLabel)
                DetailFieldRow("Programme", student.programme.ifBlank { "—" })
                DetailFieldRow("Semester", student.semester.ifBlank { "—" })
                DetailFieldRow("Batch", student.batch.ifBlank { "—" })
                DetailFieldRow("Mobile Number", student.mobile.ifBlank { "—" })
                DetailFieldRow("Email", student.email.ifBlank { "—" })
                DetailFieldRow("Admission Date", student.admissionDate.ifBlank { "—" })
                DetailFieldRow(
                    "NOC Status",
                    if (student.isNocIssued) {
                        listOfNotNull(
                            "Issued",
                            student.nocNumber.takeIf { it.isNotBlank() },
                            student.nocIssueDate.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                    } else {
                        "Not Issued"
                    }
                )

                if (canEditStudents) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        text = "Status Management",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        StudentStatus.entries.forEach { st ->
                            FilterChip(
                                selected = student.status == st,
                                enabled = !isMutating,
                                onClick = { onStatusSelected(st) },
                                label = { Text(st.displayLabel) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (canDeleteStudents) {
                    TextButton(
                        onClick = onDeleteClick,
                        enabled = !isMutating,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        )
                    ) {
                        Text("Delete")
                    }
                }
                if (canEditStudents) {
                    Button(
                        onClick = onEditClick,
                        enabled = !isMutating
                    ) {
                        Text("Edit")
                    }
                }
                if (!canEditStudents && !canDeleteStudents) {
                    Button(onClick = onDismiss) {
                        Text("Close")
                    }
                }
            }
        },
        dismissButton = {
            if (canEditStudents || canDeleteStudents) {
                TextButton(onClick = onDismiss) {
                    Text("Close")
                }
            }
        }
    )
}

@Composable
private fun DetailFieldRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.44f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(0.56f)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentEditorDialog(
    mode: StudentEditorMode,
    isSaving: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (
        regNo: String,
        rollNo: String,
        name: String,
        programme: String,
        semester: String,
        batch: String,
        mobile: String,
        email: String,
        admissionDate: String,
        status: StudentStatus
    ) -> Unit
) {
    val existing = (mode as? StudentEditorMode.Edit)?.student
    val category = when (mode) {
        is StudentEditorMode.Create -> mode.category
        is StudentEditorMode.Edit -> mode.student.type
    }
    val isCreate = mode is StudentEditorMode.Create
    val stateKey = when (mode) {
        is StudentEditorMode.Create -> "create:${mode.category.wireValue}"
        is StudentEditorMode.Edit -> "edit:${mode.student.regNo}"
    }

    var regNo by rememberSaveable(stateKey) { mutableStateOf(existing?.regNo.orEmpty()) }
    var rollNo by rememberSaveable(stateKey) { mutableStateOf(existing?.rollNo.orEmpty()) }
    var name by rememberSaveable(stateKey) { mutableStateOf(existing?.name.orEmpty()) }
    var programme by rememberSaveable(stateKey) { mutableStateOf(existing?.programme.orEmpty()) }
    var semester by rememberSaveable(stateKey) { mutableStateOf(existing?.semester.orEmpty()) }
    var batch by rememberSaveable(stateKey) { mutableStateOf(existing?.batch.orEmpty()) }
    var mobile by rememberSaveable(stateKey) { mutableStateOf(existing?.mobile.orEmpty()) }
    var email by rememberSaveable(stateKey) { mutableStateOf(existing?.email.orEmpty()) }
    var admissionDate by rememberSaveable(stateKey) { mutableStateOf(existing?.admissionDate.orEmpty()) }
    var status by rememberSaveable(stateKey) { mutableStateOf(existing?.status ?: StudentStatus.ACTIVE) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = {
            Text(
                text = if (isCreate) {
                    "Add ${category.singularLabel}"
                } else {
                    "Edit ${existing?.regNo.orEmpty()}"
                },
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
                    placeholder = { Text("e.g. ${category.wireValue}2026001") },
                    enabled = isCreate && !isSaving,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = rollNo,
                    onValueChange = { rollNo = it },
                    label = { Text(if (category == StudentCategory.UG) "Roll Number" else "Roll Number (Optional)") },
                    placeholder = { Text("e.g. SU-${category.wireValue}-2601") },
                    enabled = !isSaving,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Student Name *") },
                    enabled = !isSaving,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = programme,
                    onValueChange = { programme = it },
                    label = { Text("Programme") },
                    placeholder = {
                        Text(if (category == StudentCategory.UG) "e.g. B.Tech AI & ML" else "e.g. M.Tech Data Science")
                    },
                    enabled = !isSaving,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = semester,
                        onValueChange = { semester = it },
                        label = { Text("Semester") },
                        placeholder = { Text("1") },
                        enabled = !isSaving,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(0.42f)
                    )
                    OutlinedTextField(
                        value = batch,
                        onValueChange = { batch = it },
                        label = { Text("Batch") },
                        placeholder = { Text("2026-2030") },
                        enabled = !isSaving,
                        singleLine = true,
                        modifier = Modifier.weight(0.58f)
                    )
                }
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    label = { Text("Mobile Number") },
                    enabled = !isSaving,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    enabled = !isSaving,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = admissionDate,
                    onValueChange = { admissionDate = it },
                    label = { Text("Admission Date (YYYY-MM-DD)") },
                    placeholder = { Text("2026-08-01") },
                    enabled = !isSaving,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Status",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StudentStatus.entries.forEach { item ->
                        FilterChip(
                            selected = status == item,
                            enabled = !isSaving,
                            onClick = { status = item },
                            label = { Text(item.displayLabel) }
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
                        rollNo,
                        name,
                        programme,
                        semester,
                        batch,
                        mobile,
                        email,
                        admissionDate,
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
