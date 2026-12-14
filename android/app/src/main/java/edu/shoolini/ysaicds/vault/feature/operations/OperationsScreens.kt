package edu.shoolini.ysaicds.vault.feature.operations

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TableView
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import edu.shoolini.ysaicds.vault.core.model.DepartmentNotice
import edu.shoolini.ysaicds.vault.core.model.DepartmentTemplateRecord
import edu.shoolini.ysaicds.vault.core.model.GlobalSearchKind
import edu.shoolini.ysaicds.vault.core.model.GlobalSearchResultItem
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.core.model.YsaicdsTemplateCatalog
import edu.shoolini.ysaicds.vault.core.util.VaultExcelEngine
import edu.shoolini.ysaicds.vault.feature.faculty.InfoChip
import edu.shoolini.ysaicds.vault.ui.navigation.VaultDestination
import edu.shoolini.ysaicds.vault.ui.theme.VaultTealDark

/**
 * RBAC-aware Global Search modal across Students, PhD Scholars, Faculty, Staff, Documents, Templates, and Notices.
 */
@Composable
fun GlobalSearchDialog(
    uiState: OperationsUiState,
    onQueryChanged: (String) -> Unit,
    onKindSelected: (GlobalSearchKind?) -> Unit,
    onResultClick: (GlobalSearchResultItem) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Search, contentDescription = null, tint = VaultTealDark)
                Text("Global Vault Search")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = uiState.globalSearchQuery,
                    onValueChange = onQueryChanged,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Search students, PhD, faculty, docs, notices...") },
                    trailingIcon = {
                        if (uiState.globalSearchQuery.isNotEmpty()) {
                            IconButton(onClick = { onQueryChanged("") }) {
                                Icon(Icons.Outlined.Close, contentDescription = "Clear")
                            }
                        }
                    }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = uiState.globalSearchKindFilter == null,
                        onClick = { onKindSelected(null) },
                        label = { Text("All") }
                    )
                    GlobalSearchKind.entries.forEach { k ->
                        FilterChip(
                            selected = uiState.globalSearchKindFilter == k,
                            onClick = { onKindSelected(k) },
                            label = { Text(k.label) }
                        )
                    }
                }

                if (uiState.isSearchingGlobal && !uiState.hasLoadedSearchCorpus) {
                    Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (uiState.globalSearchResults.isEmpty()) {
                    Text(
                        text = if (uiState.globalSearchQuery.isBlank()) {
                            "No accessible records indexed yet."
                        } else {
                            "No authorized records match '${uiState.globalSearchQuery}'."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        uiState.globalSearchResults.forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onResultClick(item) }
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        InfoChip(item.kind.label, highlight = true)
                                    }
                                    Text(
                                        text = item.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

/**
 * Department Notices & Deadlines Center with real unread counter and admin notice editor (`app_settings.notices`).
 */
@Composable
fun DepartmentNoticesDialog(
    session: UserSession,
    uiState: OperationsUiState,
    onCreateOrUpdateNotice: (id: String?, title: String, desc: String, category: String, expiryDate: String) -> Unit,
    onDeleteNotice: (DepartmentNotice) -> Unit,
    onDismiss: () -> Unit
) {
    val canManageNotices = session.role.canEditDepartmentSettings
    var showForm by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<DepartmentNotice?>(null) }
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Academic") }
    var expiry by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Notifications, contentDescription = null, tint = VaultTealDark)
                    Text("Notices & Deadlines")
                }
                if (canManageNotices && !showForm) {
                    TextButton(
                        onClick = {
                            editTarget = null
                            title = ""
                            desc = ""
                            category = "Academic"
                            expiry = ""
                            showForm = true
                        }
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text("Post")
                    }
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (showForm && canManageNotices) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = if (editTarget == null) "Post Department Notice" else "Edit Notice",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = { Text("Title *") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = category,
                                onValueChange = { category = it },
                                label = { Text("Category (Academic / PhD / Exam / Circular)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = desc,
                                onValueChange = { desc = it },
                                label = { Text("Notice Details") },
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = expiry,
                                onValueChange = { expiry = it },
                                label = { Text("Expiry Date (Optional, YYYY-MM-DD)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        onCreateOrUpdateNotice(editTarget?.id, title, desc, category, expiry)
                                        showForm = false
                                    },
                                    enabled = !uiState.isSavingNotice && title.isNotBlank()
                                ) {
                                    Text(if (uiState.isSavingNotice) "Saving..." else "Publish")
                                }
                                TextButton(onClick = { showForm = false }) { Text("Cancel") }
                            }
                        }
                    }
                }

                if (uiState.isLoadingNotices) {
                    Box(modifier = Modifier.fillMaxWidth().padding(18.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    if (uiState.deadlines.isNotEmpty()) {
                        Text("PhD Deadlines", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        uiState.deadlines.forEach { dl ->
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(dl.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                    InfoChip(dl.date)
                                }
                            }
                        }
                    }

                    Text("Department Notices (${uiState.notices.size})", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                    if (uiState.notices.isEmpty()) {
                        Text(
                            text = "No notices have been posted yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        uiState.notices.forEach { notice ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = notice.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (canManageNotices) {
                                            IconButton(
                                                onClick = { onDeleteNotice(notice) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    Icons.Outlined.DeleteOutline,
                                                    contentDescription = "Delete notice",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        InfoChip(notice.category, highlight = true)
                                        if (notice.publishedDate.isNotBlank()) InfoChip("Posted: ${notice.publishedDate}")
                                        if (notice.expiryDate.isNotBlank()) InfoChip("Expires: ${notice.expiryDate}")
                                    }
                                    if (notice.description.isNotBlank()) {
                                        Text(notice.description, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

/**
 * Department Document Templates & Official Excel Format Hub (`public.templates` + `VaultExcelEngine`).
 */
@Composable
fun TemplatesHubDialog(
    uiState: OperationsUiState,
    onSearchChanged: (String) -> Unit,
    onDownloadTemplate: (DepartmentTemplateRecord) -> Unit,
    onDownloadExcelTemplate: (VaultExcelEngine.ModuleSchema) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Description, contentDescription = null, tint = VaultTealDark)
                Text("Templates & Excel Formats")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = uiState.templateSearchQuery,
                    onValueChange = onSearchChanged,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Search certificate, notice, or Excel templates...") }
                )

                Text("Official Excel Import Templates (.xlsx)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(
                    text = "Preserves exact web column headers for bulk import & data parity.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                YsaicdsTemplateCatalog.EXCEL_TEMPLATES
                    .filter {
                        uiState.templateSearchQuery.isBlank() ||
                            it.sheetName.contains(uiState.templateSearchQuery, ignoreCase = true)
                    }
                    .forEach { schema ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Outlined.TableView, contentDescription = null, tint = VaultTealDark, modifier = Modifier.size(18.dp))
                                    Column {
                                        Text("${schema.sheetName} Excel Template", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                        Text("${schema.headers.size} columns (.xlsx)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                OutlinedButton(onClick = { onDownloadExcelTemplate(schema) }) {
                                    Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Open")
                                }
                            }
                        }
                    }

                HorizontalDivider()
                Text(
                    text = "Uploaded Cloud Templates (${uiState.filteredTemplates.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                if (uiState.isLoadingTemplates) {
                    Box(modifier = Modifier.fillMaxWidth().padding(14.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (uiState.filteredTemplates.isEmpty()) {
                    Text(
                        text = "No custom DOCX/PDF templates uploaded in Supabase `public.templates` yet. Below are the 28 supported YSAICDS document formats:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    YsaicdsTemplateCatalog.OFFICIAL_DOCUMENT_TYPES
                        .filter {
                            uiState.templateSearchQuery.isBlank() ||
                                it.title.contains(uiState.templateSearchQuery, ignoreCase = true)
                        }
                        .forEach { spec ->
                            Column(modifier = Modifier.padding(vertical = 2.dp)) {
                                Text("• ${spec.title}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text("  ${spec.description}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                } else {
                    uiState.filteredTemplates.forEach { tmpl ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tmpl.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                    Text(tmpl.category, style = MaterialTheme.typography.labelSmall, color = VaultTealDark)
                                }
                                OutlinedButton(
                                    onClick = { onDownloadTemplate(tmpl) },
                                    enabled = tmpl.fileRef.isNotBlank() || tmpl.storagePath.isNotBlank()
                                ) {
                                    Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Preview")
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

/**
 * Super Admin System Audit Logs Viewer (`public.activity_logs`).
 */
@Composable
fun ActivityLogsDialog(
    uiState: OperationsUiState,
    onFilterChanged: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.History, contentDescription = null, tint = VaultTealDark)
                Text("System Activity Logs")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = uiState.activityLogFilter,
                    onValueChange = onFilterChanged,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Filter by action, user, or details...") }
                )

                if (uiState.isLoadingLogs) {
                    Box(modifier = Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (uiState.filteredActivityLogs.isEmpty()) {
                    Text(
                        text = "No matching audit log entries.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        uiState.filteredActivityLogs.forEach { log ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    InfoChip(log.action, highlight = true)
                                    Text(
                                        text = log.createdAt.take(16).replace('T', ' '),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(log.actorName, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                if (log.details.isNotBlank()) {
                                    Text(log.details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

fun destinationForSearchKind(kind: GlobalSearchKind): VaultDestination? = when (kind) {
    GlobalSearchKind.UG_STUDENT -> VaultDestination.UG_STUDENTS
    GlobalSearchKind.PG_STUDENT -> VaultDestination.PG_STUDENTS
    GlobalSearchKind.PHD_SCHOLAR -> VaultDestination.PHD_SCHOLARS
    GlobalSearchKind.FACULTY -> VaultDestination.FACULTY_MEMBERS
    GlobalSearchKind.STAFF -> VaultDestination.STAFF_DIRECTORY
    GlobalSearchKind.DOCUMENT -> VaultDestination.DOCUMENT_REPOSITORY
    GlobalSearchKind.TEMPLATE, GlobalSearchKind.NOTICE -> null
}
