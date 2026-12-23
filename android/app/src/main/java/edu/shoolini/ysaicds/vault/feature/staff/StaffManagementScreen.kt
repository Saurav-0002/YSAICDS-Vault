package edu.shoolini.ysaicds.vault.feature.staff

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
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FilterList
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import edu.shoolini.ysaicds.vault.core.model.DirectoryStatus
import edu.shoolini.ysaicds.vault.core.model.StaffRecord
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.feature.faculty.DirectoryKeyValue
import edu.shoolini.ysaicds.vault.feature.faculty.DirectoryStatusBadge
import edu.shoolini.ysaicds.vault.feature.faculty.FacultyErrorCard
import edu.shoolini.ysaicds.vault.feature.faculty.InfoChip
import edu.shoolini.ysaicds.vault.feature.faculty.PersonDocumentPortfolioCard
import edu.shoolini.ysaicds.vault.feature.faculty.StatusDropdownFilterChip
import edu.shoolini.ysaicds.vault.ui.components.VaultAvatarBadge
import edu.shoolini.ysaicds.vault.ui.components.openVaultBytesWithSystemViewer
import edu.shoolini.ysaicds.vault.ui.components.readUriBytesAndName
import edu.shoolini.ysaicds.vault.ui.theme.VaultTealDark
import kotlinx.coroutines.delay

/**
 * Native Staff Directory screen implementing YSAICDS web staff fields, SU Code / Name search,
 * status management, profile & credential portfolio inspection, and RBAC/RLS-gated CRUD.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StaffManagementScreen(
    session: UserSession,
    uiState: StaffManagementUiState,
    onRefreshClick: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onStatusSelected: (DirectoryStatus?) -> Unit,
    onClearFilters: () -> Unit,
    onOpenStaffDetail: (StaffRecord) -> Unit,
    onCloseStaffDetail: () -> Unit,
    onAddStaffClick: () -> Unit,
    onEditStaffClick: (StaffRecord) -> Unit,
    onCloseEditor: () -> Unit,
    onSaveStaff: (
        staffId: String,
        name: String,
        designation: String,
        department: String,
        email: String,
        mobile: String,
        joiningDate: String,
        srNo: String,
        status: DirectoryStatus
    ) -> Unit,
    onUpdateStaffStatus: (StaffRecord, DirectoryStatus) -> Unit,
    onUploadDocument: (StaffRecord, String, String, ByteArray) -> Unit,
    onOpenDocument: (String, String) -> Unit,
    onConsumeOpenedFile: () -> Unit,
    onRequestDeleteStaff: (StaffRecord) -> Unit,
    onConfirmDeleteStaff: () -> Unit,
    onCancelDeleteStaff: () -> Unit,
    onClearActionMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val canViewStaffProfile = session.canViewStaffProfile
    val canAddStaff = session.canAddStaff
    val canEditStaff = session.canEditStaff
    val canDeleteStaff = session.canDeleteStaff
    val canUploadStaffDocs = session.canUploadVaultDocs || session.canEditStaff
    val canDownloadStaffDocs = session.canDownloadVaultDocs
    var localDocError by remember { mutableStateOf<String?>(null) }
    var docUploadTitle by remember { mutableStateOf("") }
    var showDocUploadPrompt by remember { mutableStateOf<StaffRecord?>(null) }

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
        val staff = uiState.selectedStaff
        val title = docUploadTitle.trim()
        docUploadTitle = ""
        if (uri != null && staff != null && canUploadStaffDocs) {
            val picked = readUriBytesAndName(context, uri)
            if (picked != null) {
                val (fileName, bytes) = picked
                onUploadDocument(staff, title.ifEmpty { fileName }, fileName, bytes)
            } else {
                localDocError = "Unable to read the selected document."
            }
        }
    }

    if (uiState.selectedStaff != null) {
        BackHandler(onBack = onCloseStaffDetail)
    }

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefreshClick,
        modifier = modifier.fillMaxSize()
    ) {
        val selected = if (canViewStaffProfile) uiState.selectedStaff else null
        if (selected != null) {
            StaffDetailView(
                staff = selected,
                canEditStaff = canEditStaff,
                canDeleteStaff = canDeleteStaff,
                canUploadDocs = canUploadStaffDocs,
                canDownloadDocs = canDownloadStaffDocs,
                isMutating = uiState.isMutating,
                isOpeningFile = uiState.isOpeningFile,
                actionMessage = localDocError ?: uiState.actionMessage,
                onBack = onCloseStaffDetail,
                onEditClick = { onEditStaffClick(selected) },
                onStatusChanged = { newStatus -> onUpdateStaffStatus(selected, newStatus) },
                onUploadDocClick = { showDocUploadPrompt = selected },
                onOpenDocument = onOpenDocument,
                onDeleteClick = { onRequestDeleteStaff(selected) }
            )
        } else {
            StaffDirectoryListView(
                session = session,
                uiState = uiState,
                canViewStaffProfile = canViewStaffProfile,
                canAddStaff = canAddStaff,
                canEditStaff = canEditStaff,
                canDeleteStaff = canDeleteStaff,
                actionMessage = localDocError ?: uiState.actionMessage,
                onRefreshClick = onRefreshClick,
                onSearchQueryChanged = onSearchQueryChanged,
                onStatusSelected = onStatusSelected,
                onClearFilters = onClearFilters,
                onOpenStaffDetail = onOpenStaffDetail,
                onAddStaffClick = onAddStaffClick,
                onEditStaffClick = onEditStaffClick,
                onRequestDeleteStaff = onRequestDeleteStaff
            )
        }
    }

    // Add / Edit Staff Dialog
    uiState.editorMode?.let { mode ->
        StaffEditorDialog(
            mode = mode,
            isSaving = uiState.isMutating,
            errorMessage = uiState.mutationError,
            onDismiss = onCloseEditor,
            onSave = onSaveStaff
        )
    }

    // Upload Document Title Prompt
    showDocUploadPrompt?.let { targetStaff ->
        var titleInput by rememberSaveable { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showDocUploadPrompt = null },
            title = { Text("Upload Staff Document") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter a document title before choosing the file for ${targetStaff.name}.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("Document Title *") },
                        placeholder = { Text("e.g. CV, Contract, Joining Letter") },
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

    // Delete Confirmation Dialog
    uiState.pendingDeleteStaff?.let { pending ->
        AlertDialog(
            onDismissRequest = onCancelDeleteStaff,
            title = { Text("Delete Staff Profile") },
            text = {
                Text("Permanently delete staff profile ${pending.name} (${pending.staffId})?")
            },
            confirmButton = {
                Button(
                    onClick = onConfirmDeleteStaff,
                    enabled = !uiState.isMutating,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (uiState.isMutating) "Deleting..." else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelDeleteStaff, enabled = !uiState.isMutating) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffDirectoryListView(
    session: UserSession,
    uiState: StaffManagementUiState,
    canViewStaffProfile: Boolean,
    canAddStaff: Boolean,
    canEditStaff: Boolean,
    canDeleteStaff: Boolean,
    actionMessage: String?,
    onRefreshClick: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onStatusSelected: (DirectoryStatus?) -> Unit,
    onClearFilters: () -> Unit,
    onOpenStaffDetail: (StaffRecord) -> Unit,
    onAddStaffClick: () -> Unit,
    onEditStaffClick: (StaffRecord) -> Unit,
    onRequestDeleteStaff: (StaffRecord) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Staff Directory",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Department administrative, technical, and lab support personnel",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        IconButton(onClick = onRefreshClick) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Refresh staff directory")
                        }
                        if (canAddStaff) {
                            Button(
                                onClick = onAddStaffClick,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add")
                            }
                        }
                    }
                }

                if (!canAddStaff && !canEditStaff && !canDeleteStaff) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "View-Only Directory: Contact Department Admin for profile updates.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "Showing ${uiState.filteredStaff.size} of ${uiState.allStaff.size} staff members",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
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
                    placeholder = { Text("Search Staff ID (SU Code) or Name...") }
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

        when {
            uiState.isLoading && uiState.allStaff.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator()
                        Text("Loading Staff Directory...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            !uiState.errorMessage.isNullOrBlank() && uiState.allStaff.isEmpty() -> {
                FacultyErrorCard(
                    message = uiState.errorMessage,
                    isNetworkError = uiState.isNetworkError,
                    onRetry = onRefreshClick
                )
            }

            uiState.filteredStaff.isEmpty() -> {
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
                            text = if (uiState.filterCriteria.hasActiveFilters) {
                                "No staff members match your search"
                            } else {
                                "No staff profiles available"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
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
                uiState.filteredStaff.forEach { staff ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenStaffDetail(staff) },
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
                                    initials = staff.initials,
                                    photoBytes = null,
                                    size = 50.dp
                                )
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = staff.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "SU Code: ${staff.staffId}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = FontFamily.Monospace,
                                        color = VaultTealDark
                                    )
                                }
                                DirectoryStatusBadge(status = staff.status)
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (staff.designation.isNotBlank()) {
                                    InfoChip(staff.designation, highlight = true)
                                }
                                if (staff.department.isNotBlank()) {
                                    InfoChip(staff.department)
                                }
                                InfoChip("Docs: ${staff.documents.size}")
                            }

                            HorizontalDivider()

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (staff.mobile.isNotBlank()) DirectoryKeyValue("Contact", staff.mobile)
                                if (staff.email.isNotBlank()) DirectoryKeyValue("Email", staff.email)
                                if (staff.joiningDate.isNotBlank()) DirectoryKeyValue("Date of Joining", staff.joiningDate)
                            }

                            HorizontalDivider()

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (canViewStaffProfile) {
                                    Button(
                                        onClick = { onOpenStaffDetail(staff) },
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Icon(Icons.Outlined.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Profile & Docs")
                                    }
                                } else {
                                    Spacer(modifier = Modifier.width(1.dp))
                                }
                                if (canEditStaff || canDeleteStaff) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (canEditStaff) {
                                            IconButton(onClick = { onEditStaffClick(staff) }) {
                                                Icon(Icons.Outlined.Edit, contentDescription = "Edit staff")
                                            }
                                        }
                                        if (canDeleteStaff) {
                                            IconButton(onClick = { onRequestDeleteStaff(staff) }) {
                                                Icon(
                                                    Icons.Outlined.DeleteOutline,
                                                    contentDescription = "Delete staff",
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
            }
        }
    }
}

@Composable
private fun StaffDetailView(
    staff: StaffRecord,
    canEditStaff: Boolean,
    canDeleteStaff: Boolean,
    canUploadDocs: Boolean,
    canDownloadDocs: Boolean,
    isMutating: Boolean,
    isOpeningFile: Boolean,
    actionMessage: String?,
    onBack: () -> Unit,
    onEditClick: () -> Unit,
    onStatusChanged: (DirectoryStatus) -> Unit,
    onUploadDocClick: () -> Unit,
    onOpenDocument: (String, String) -> Unit,
    onDeleteClick: () -> Unit
) {
    var statusMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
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
                        Text("Back to Staff")
                    }
                    if (canEditStaff || canDeleteStaff) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (canEditStaff) {
                                OutlinedButton(onClick = onEditClick) {
                                    Icon(Icons.Outlined.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Edit")
                                }
                            }
                            if (canDeleteStaff) {
                                IconButton(onClick = onDeleteClick) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete staff",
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
                    VaultAvatarBadge(initials = staff.initials, photoBytes = null, size = 62.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(staff.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(
                            text = "SU Code / Staff ID: ${staff.staffId}",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = FontFamily.Monospace,
                            color = VaultTealDark
                        )
                        if (staff.designation.isNotBlank()) InfoChip(staff.designation, highlight = true)
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Status:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    Box {
                        DirectoryStatusBadge(
                            status = staff.status,
                            modifier = if (canEditStaff) {
                                Modifier.clickable(enabled = !isMutating) { statusMenuExpanded = true }
                            } else {
                                Modifier
                            }
                        )
                        DropdownMenu(expanded = statusMenuExpanded, onDismissRequest = { statusMenuExpanded = false }) {
                            DirectoryStatus.entries.forEach { st ->
                                DropdownMenuItem(
                                    text = { Text(st.displayLabel) },
                                    onClick = {
                                        statusMenuExpanded = false
                                        if (st != staff.status) onStatusChanged(st)
                                    }
                                )
                            }
                        }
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

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Staff Profile Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                HorizontalDivider()
                DirectoryKeyValue("SU Code / Staff ID", staff.staffId)
                if (staff.srNo.isNotBlank()) DirectoryKeyValue("Sr. No.", staff.srNo)
                DirectoryKeyValue("Name", staff.name)
                DirectoryKeyValue("Designation", staff.designation.ifBlank { "-" })
                DirectoryKeyValue("Department", staff.department.ifBlank { "-" })
                DirectoryKeyValue("Contact Number", staff.mobile.ifBlank { "-" })
                DirectoryKeyValue("Email Address", staff.email.ifBlank { "-" })
                DirectoryKeyValue("Date of Joining", staff.joiningDate.ifBlank { "-" })
                DirectoryKeyValue("Status", staff.status.displayLabel)
            }
        }

        PersonDocumentPortfolioCard(
            title = "Staff Credentials Portfolio",
            documents = staff.documents,
            canUpload = canUploadDocs,
            canDownload = canDownloadDocs,
            isMutating = isMutating,
            isOpeningFile = isOpeningFile,
            onUploadClick = onUploadDocClick,
            onOpenDocument = onOpenDocument
        )
    }
}

@Composable
private fun StaffEditorDialog(
    mode: StaffEditorMode,
    isSaving: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onSave: (
        staffId: String,
        name: String,
        designation: String,
        department: String,
        email: String,
        mobile: String,
        joiningDate: String,
        srNo: String,
        status: DirectoryStatus
    ) -> Unit
) {
    val existing = (mode as? StaffEditorMode.Edit)?.existing
    var staffId by remember(mode) { mutableStateOf(existing?.staffId.orEmpty()) }
    var name by remember(mode) { mutableStateOf(existing?.name.orEmpty()) }
    var designation by remember(mode) { mutableStateOf(existing?.designation.orEmpty()) }
    var department by remember(mode) { mutableStateOf(existing?.department.orEmpty()) }
    var email by remember(mode) { mutableStateOf(existing?.email.orEmpty()) }
    var mobile by remember(mode) { mutableStateOf(existing?.mobile.orEmpty()) }
    var joiningDate by remember(mode) { mutableStateOf(existing?.joiningDate.orEmpty()) }
    var srNo by remember(mode) { mutableStateOf(existing?.srNo.orEmpty()) }
    var status by remember(mode) { mutableStateOf(existing?.status ?: DirectoryStatus.ACTIVE) }
    var statusMenuOpen by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = {
            Text(if (mode is StaffEditorMode.Create) "Add Staff Member" else "Edit Staff: ${existing?.name}")
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }

                OutlinedTextField(
                    value = staffId,
                    onValueChange = { staffId = it },
                    enabled = mode is StaffEditorMode.Create && !isSaving,
                    label = { Text("SU Code / Staff ID *") },
                    placeholder = { Text("e.g. SU251") },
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
                OutlinedTextField(
                    value = designation,
                    onValueChange = { designation = it },
                    enabled = !isSaving,
                    label = { Text("Designation *") },
                    placeholder = { Text("e.g. Lab Technician, Office Assistant") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = department,
                    onValueChange = { department = it },
                    enabled = !isSaving,
                    label = { Text("Department (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = mobile,
                    onValueChange = { mobile = it },
                    enabled = !isSaving,
                    label = { Text("Contact Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    enabled = !isSaving,
                    label = { Text("Email Address (Optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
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
                        value = srNo,
                        onValueChange = { srNo = it },
                        enabled = !isSaving,
                        label = { Text("Sr. No.") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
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
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(staffId, name, designation, department, email, mobile, joiningDate, srNo, status)
                },
                enabled = !isSaving
            ) {
                Text(if (isSaving) "Saving..." else if (mode is StaffEditorMode.Create) "Create" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Cancel")
            }
        }
    )
}
