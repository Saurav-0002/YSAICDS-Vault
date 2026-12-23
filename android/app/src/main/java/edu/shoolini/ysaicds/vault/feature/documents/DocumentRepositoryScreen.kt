package edu.shoolini.ysaicds.vault.feature.documents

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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Print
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import edu.shoolini.ysaicds.vault.core.model.DirectoryStudentRef
import edu.shoolini.ysaicds.vault.core.model.DocumentScopeFilter
import edu.shoolini.ysaicds.vault.core.model.FacultyRecord
import edu.shoolini.ysaicds.vault.core.model.StaffRecord
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.core.model.VaultDocumentCategories
import edu.shoolini.ysaicds.vault.core.model.VaultDocumentRecord
import edu.shoolini.ysaicds.vault.core.util.VaultFileValidator
import edu.shoolini.ysaicds.vault.core.util.VaultPrintManager
import edu.shoolini.ysaicds.vault.feature.faculty.FacultyErrorCard
import edu.shoolini.ysaicds.vault.feature.faculty.InfoChip
import edu.shoolini.ysaicds.vault.ui.components.openVaultBytesWithSystemViewer
import edu.shoolini.ysaicds.vault.ui.components.readUriBytesAndName
import edu.shoolini.ysaicds.vault.ui.theme.VaultTealDark
import kotlinx.coroutines.delay

/**
 * Central Mobile Document Vault screen covering repository uploads/deletions,
 * student/PhD/faculty/staff document filtering, Storage signed URLs, FileProvider preview,
 * and native Android PrintManager printing.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DocumentRepositoryScreen(
    session: UserSession,
    uiState: DocumentRepositoryUiState,
    onRefreshClick: () -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onCategorySelected: (String) -> Unit,
    onScopeSelected: (DocumentScopeFilter) -> Unit,
    onClearFilters: () -> Unit,
    onOpenUploadDialog: () -> Unit,
    onCloseUploadDialog: () -> Unit,
    onUploadDocument: (
        title: String,
        category: String,
        description: String,
        scope: DocumentScopeFilter,
        linkedEntityId: String,
        fileName: String,
        explicitMimeType: String?,
        fileBytes: ByteArray
    ) -> Unit,
    onOpenDocument: (VaultDocumentRecord) -> Unit,
    onPrintDocument: (VaultDocumentRecord) -> Unit,
    onGenerateSignedUrl: (VaultDocumentRecord) -> Unit,
    onDismissSignedUrl: () -> Unit,
    onConsumeOpenedFile: () -> Unit,
    onConsumePrintPayload: () -> Unit,
    onRequestDeleteDocument: (VaultDocumentRecord) -> Unit,
    onConfirmDeleteDocument: () -> Unit,
    onCancelDeleteDocument: () -> Unit,
    onClearActionMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val canUpload = session.canUploadVaultDocs
    val canDownload = session.canDownloadVaultDocs
    val canPrint = session.canPrintVaultDocs
    val canDelete = session.canDeleteVaultDocs
    var localNotice by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(uiState.actionMessage) {
        if (!uiState.actionMessage.isNullOrBlank()) {
            delay(3500)
            onClearActionMessage()
        }
    }

    LaunchedEffect(localNotice) {
        if (!localNotice.isNullOrBlank()) {
            delay(3500)
            localNotice = null
        }
    }

    LaunchedEffect(uiState.openedFile) {
        val opened = uiState.openedFile ?: return@LaunchedEffect
        val err = openVaultBytesWithSystemViewer(context, opened.fileName, opened.bytes)
        if (err != null) localNotice = err
        onConsumeOpenedFile()
    }

    LaunchedEffect(uiState.printPayload) {
        val payload = uiState.printPayload ?: return@LaunchedEffect
        val err = VaultPrintManager.printBytes(context, payload.title, payload.fileName, payload.bytes)
        if (err != null) localNotice = err
        onConsumePrintPayload()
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
                                text = "Document Repository",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Centralized private Storage vault (`ysaicds-vault-documents`) across department & student portfolios",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            IconButton(onClick = onRefreshClick) {
                                Icon(Icons.Outlined.Refresh, contentDescription = "Refresh documents")
                            }
                            if (canUpload) {
                                Button(onClick = onOpenUploadDialog, shape = RoundedCornerShape(10.dp)) {
                                    Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Upload")
                                }
                            }
                        }
                    }

                    if (!canUpload) {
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
                                Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "Read-Only Access: View, download, and print documents only.",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "Showing ${uiState.filteredDocuments.size} of ${uiState.allDocuments.size} documents",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            val toastMsg = localNotice ?: uiState.actionMessage
            AnimatedVisibility(visible = !toastMsg.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = toastMsg.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (uiState.isFileBusy) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            // Search & Filter Card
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
                        placeholder = { Text("Search filename, category, Reg No., owner...") }
                    )

                    // Scope Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DocumentScopeFilter.entries.forEach { scope ->
                            FilterChip(
                                selected = uiState.filterCriteria.scopeFilter == scope,
                                onClick = { onScopeSelected(scope) },
                                label = { Text(scope.label) }
                            )
                        }
                    }

                    // Department Category Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VaultDocumentCategories.ALL_FILTER_CATEGORIES.forEach { cat ->
                            FilterChip(
                                selected = uiState.filterCriteria.categoryFilter == cat,
                                onClick = { onCategorySelected(cat) },
                                label = { Text(cat) }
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

            // List / States
            when {
                uiState.isLoading && uiState.allDocuments.isEmpty() -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator()
                            Text("Loading Document Vault...", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }

                !uiState.errorMessage.isNullOrBlank() && uiState.allDocuments.isEmpty() -> {
                    FacultyErrorCard(
                        message = uiState.errorMessage,
                        isNetworkError = uiState.isNetworkError,
                        onRetry = onRefreshClick
                    )
                }

                uiState.filteredDocuments.isEmpty() -> {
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
                                    "No matching documents found"
                                } else {
                                    "Document Repository is Empty"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Supported formats: PDF, DOC, DOCX, XLS, XLSX, JPG, JPEG, PNG (up to 20 MB).",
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
                    uiState.filteredDocuments.forEach { doc ->
                        VaultDocumentCard(
                            doc = doc,
                            canDownload = canDownload,
                            canPrint = canPrint,
                            canDelete = canDelete && doc.canDeleteFromRepository,
                            isBusy = uiState.isFileBusy,
                            onPreviewClick = { onOpenDocument(doc) },
                            onPrintClick = { onPrintDocument(doc) },
                            onSignedUrlClick = { onGenerateSignedUrl(doc) },
                            onDeleteClick = { onRequestDeleteDocument(doc) }
                        )
                    }
                }
            }
        }
    }

    if (uiState.showUploadDialog) {
        RepositoryUploadDialog(
            students = uiState.students,
            faculty = uiState.faculty,
            staff = uiState.staff,
            isUploading = uiState.isUploading,
            uploadProgress = uiState.uploadProgress,
            errorMessage = uiState.uploadError,
            onDismiss = onCloseUploadDialog,
            onUpload = onUploadDocument
        )
    }

    uiState.activeSignedUrl?.let { (docName, url) ->
        AlertDialog(
            onDismissRequest = onDismissSignedUrl,
            title = { Text("Secure Signed Link (1 Hour)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(docName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = url,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        clipboard.setText(AnnotatedString(url))
                        localNotice = "Signed URL copied to clipboard."
                        onDismissSignedUrl()
                    }
                ) {
                    Text("Copy Link")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissSignedUrl) { Text("Close") }
            }
        )
    }

    uiState.pendingDeleteDoc?.let { pending ->
        AlertDialog(
            onDismissRequest = onCancelDeleteDocument,
            title = { Text("Delete Document") },
            text = { Text("Permanently remove '${pending.name}' from Vault Storage and database?") },
            confirmButton = {
                Button(
                    onClick = onConfirmDeleteDocument,
                    enabled = !uiState.isMutating,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(if (uiState.isMutating) "Deleting..." else "Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = onCancelDeleteDocument, enabled = !uiState.isMutating) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VaultDocumentCard(
    doc: VaultDocumentRecord,
    canDownload: Boolean,
    canPrint: Boolean,
    canDelete: Boolean,
    isBusy: Boolean,
    onPreviewClick: () -> Unit,
    onPrintClick: () -> Unit,
    onSignedUrlClick: () -> Unit,
    onDeleteClick: () -> Unit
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (doc.isFromDocumentsTable) Icons.Outlined.Description else Icons.Outlined.FolderOpen,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = doc.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = doc.ownerDisplayName,
                        style = MaterialTheme.typography.bodySmall,
                        color = VaultTealDark,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (canDelete) {
                    IconButton(onClick = onDeleteClick) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete document",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                InfoChip(doc.category, highlight = true)
                InfoChip(doc.scope.label)
                if (doc.fileSize > 0L) {
                    InfoChip(VaultFileValidator.formatSize(doc.fileSize))
                }
                if (doc.uploadDate.isNotBlank()) {
                    InfoChip(doc.uploadDate.take(10))
                }
            }

            if (doc.description.isNotBlank()) {
                Text(
                    text = doc.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (canDownload) {
                    Button(
                        onClick = onPreviewClick,
                        enabled = !isBusy && doc.fileRef.isNotBlank(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Open / Save")
                    }
                }
                if (canPrint) {
                    OutlinedButton(
                        onClick = onPrintClick,
                        enabled = !isBusy && doc.fileRef.isNotBlank(),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Print")
                    }
                }
                if (canDownload && (doc.storagePath.isNotBlank() || doc.fileRef.startsWith("sb://"))) {
                    IconButton(onClick = onSignedUrlClick, enabled = !isBusy) {
                        Icon(Icons.Outlined.Link, contentDescription = "Create signed URL")
                    }
                }
            }
        }
    }
}

@Composable
private fun RepositoryUploadDialog(
    students: List<DirectoryStudentRef>,
    faculty: List<FacultyRecord>,
    staff: List<StaffRecord>,
    isUploading: Boolean,
    uploadProgress: Float,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onUpload: (
        title: String,
        category: String,
        description: String,
        scope: DocumentScopeFilter,
        linkedEntityId: String,
        fileName: String,
        explicitMimeType: String?,
        fileBytes: ByteArray
    ) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(VaultDocumentCategories.DEPARTMENT_CATEGORIES.first()) }
    var description by remember { mutableStateOf("") }
    var scope by remember { mutableStateOf(DocumentScopeFilter.DEPARTMENT) }
    var linkedEntityId by remember { mutableStateOf("") }
    var pickedFileName by remember { mutableStateOf<String?>(null) }
    var pickedMime by remember { mutableStateOf<String?>(null) }
    var pickedBytes by remember { mutableStateOf<ByteArray?>(null) }
    var localErr by remember { mutableStateOf<String?>(null) }
    var catMenuOpen by remember { mutableStateOf(false) }
    var scopeMenuOpen by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri)
            val result = readUriBytesAndName(context, uri)
            if (result != null) {
                val (fName, fBytes) = result
                when (val validation = VaultFileValidator.validate(fName, fBytes, mime)) {
                    is VaultFileValidator.ValidationResult.Valid -> {
                        pickedFileName = validation.cleanFileName
                        pickedMime = validation.mimeType
                        pickedBytes = fBytes
                        localErr = null
                        if (title.isBlank()) title = fName.substringBeforeLast('.')
                    }
                    is VaultFileValidator.ValidationResult.Invalid -> {
                        pickedBytes = null
                        localErr = validation.reason
                    }
                }
            } else {
                localErr = "Unable to read the selected file."
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isUploading) onDismiss() },
        title = { Text("Upload to Document Vault") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val err = localErr ?: errorMessage
                if (!err.isNullOrBlank()) {
                    Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                if (isUploading) {
                    LinearProgressIndicator(progress = { uploadProgress.coerceIn(0.1f, 1f) }, modifier = Modifier.fillMaxWidth())
                    Text("Uploading to private Supabase Storage...", style = MaterialTheme.typography.labelSmall)
                }

                OutlinedButton(
                    onClick = { picker.launch(VaultFileValidator.SUPPORTED_PICKER_MIME_TYPES) },
                    enabled = !isUploading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(pickedFileName ?: "Select File (PDF, DOC/X, XLS/X, JPG, PNG)")
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    enabled = !isUploading,
                    label = { Text("Document Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = scope.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Target Scope") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isUploading) { scopeMenuOpen = true }
                    )
                    DropdownMenu(expanded = scopeMenuOpen, onDismissRequest = { scopeMenuOpen = false }) {
                        listOf(
                            DocumentScopeFilter.DEPARTMENT,
                            DocumentScopeFilter.STUDENTS,
                            DocumentScopeFilter.PHD,
                            DocumentScopeFilter.FACULTY,
                            DocumentScopeFilter.STAFF
                        ).forEach { s ->
                            DropdownMenuItem(
                                text = { Text(s.label) },
                                onClick = {
                                    scope = s
                                    linkedEntityId = ""
                                    scopeMenuOpen = false
                                }
                            )
                        }
                    }
                }

                if (scope != DocumentScopeFilter.DEPARTMENT) {
                    val suggestions = when (scope) {
                        DocumentScopeFilter.STUDENTS -> students.filter { !it.isPhd }.map { it.regNo to "${it.name} (${it.regNo})" }
                        DocumentScopeFilter.PHD -> students.filter { it.isPhd }.map { it.regNo to "${it.name} (${it.regNo})" }
                        DocumentScopeFilter.FACULTY -> faculty.map { it.facultyId to "${it.name} (${it.facultyId})" }
                        DocumentScopeFilter.STAFF -> staff.map { it.staffId to "${it.name} (${it.staffId})" }
                        else -> emptyList()
                    }.filter {
                        linkedEntityId.isBlank() ||
                            it.first.contains(linkedEntityId, ignoreCase = true) ||
                            it.second.contains(linkedEntityId, ignoreCase = true)
                    }.take(4)

                    OutlinedTextField(
                        value = linkedEntityId,
                        onValueChange = { linkedEntityId = it },
                        enabled = !isUploading,
                        label = {
                            Text(
                                when (scope) {
                                    DocumentScopeFilter.FACULTY -> "Faculty ID / SU Code *"
                                    DocumentScopeFilter.STAFF -> "Staff SU Code *"
                                    else -> "Student Registration No. *"
                                }
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    suggestions.forEach { (id, label) ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isUploading) { linkedEntityId = id }
                        ) {
                            Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp))
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        enabled = !isUploading,
                        label = { Text("Category *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isUploading) { catMenuOpen = true }
                    )
                    DropdownMenu(expanded = catMenuOpen, onDismissRequest = { catMenuOpen = false }) {
                        VaultDocumentCategories.DEPARTMENT_CATEGORIES.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c) },
                                onClick = {
                                    category = c
                                    catMenuOpen = false
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    enabled = !isUploading,
                    label = { Text("Description (Optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bytes = pickedBytes
                    val fName = pickedFileName
                    if (bytes == null || fName == null) {
                        localErr = "Please select a valid document file first."
                    } else if (scope != DocumentScopeFilter.DEPARTMENT && linkedEntityId.isBlank()) {
                        localErr = "Please enter the Registration No. or SU Code for ${scope.label}."
                    } else {
                        onUpload(title, category, description, scope, linkedEntityId, fName, pickedMime, bytes)
                    }
                },
                enabled = !isUploading
            ) {
                Text(if (isUploading) "Uploading..." else "Upload")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isUploading) { Text("Cancel") }
        }
    )
}
