package edu.shoolini.ysaicds.vault.feature.students

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.ui.components.openVaultBytesWithSystemViewer
import edu.shoolini.ysaicds.vault.ui.theme.VaultTealDark
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentPortalScreen(
    session: UserSession,
    uiState: StudentPortalUiState,
    onRefreshClick: () -> Unit,
    onOpenDocument: (StudentPortalDocItem) -> Unit,
    onConsumeOpenedFile: () -> Unit,
    onClearActionMessage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    LaunchedEffect(uiState.openedFile) {
        val opened = uiState.openedFile ?: return@LaunchedEffect
        openVaultBytesWithSystemViewer(context, opened.fileName, opened.bytes)
        onConsumeOpenedFile()
    }

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefreshClick,
        modifier = modifier.fillMaxSize()
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "My Student Vault Portal",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${session.displayName} • Reg No: ${session.linkedStudentRegNo.ifBlank { session.loginIdentifier }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = VaultTealDark,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        IconButton(onClick = onRefreshClick, enabled = !uiState.isRefreshing) {
                            Icon(Icons.Outlined.Refresh, contentDescription = "Refresh portal")
                        }
                    }
                }
            }

            if (!uiState.actionMessage.isNullOrBlank()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = uiState.actionMessage,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onClearActionMessage) { Text("OK") }
                        }
                    }
                }
            }

            when {
                uiState.isLoading -> {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(10.dp))
                            Text("Loading your student profile & vault...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                !uiState.errorMessage.isNullOrBlank() -> {
                    item {
                        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(uiState.errorMessage, color = MaterialTheme.colorScheme.onErrorContainer)
                                Button(onClick = onRefreshClick) { Text("Retry") }
                            }
                        }
                    }
                }
                uiState.student == null -> {
                    item {
                        Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("Student Record Unavailable", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "No linked student record is currently accessible for ${session.linkedStudentRegNo.ifBlank { session.loginIdentifier }}. Contact your department administrator.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
                else -> {
                    val stu = uiState.student
                    val specialization = stu.profileData["specialization"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val supervisor = stu.profileData["supervisor"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    val coSupervisor = stu.profileData["coSupervisor"]?.jsonPrimitive?.contentOrNull.orEmpty()

                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Outlined.School, contentDescription = null, tint = VaultTealDark)
                                    Text("Academic Profile", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                Text("Registration Number: ${stu.regNo}", fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
                                Text("Full Name: ${stu.name}")
                                Text("Category: ${stu.studentType ?: "-"} • Programme: ${stu.programme ?: "-"}")
                                Text("Semester: ${stu.semester ?: "-"} • Batch: ${stu.batch ?: "-"}")
                                if (specialization.isNotBlank()) Text("Specialization: $specialization")
                                if (supervisor.isNotBlank()) Text("Research Supervisor: $supervisor")
                                if (coSupervisor.isNotBlank()) Text("Co-Supervisor: $coSupervisor")
                                if (uiState.assignments.isNotEmpty()) {
                                    uiState.assignments.forEach { a ->
                                        Text("${a.assignmentType.displayLabel}: ${a.facultyId.ifBlank { a.facultyEmail }}")
                                    }
                                }
                                Text("Official Email: ${stu.email?.takeIf { it.isNotBlank() } ?: session.email}")
                                if (!stu.mobile.isNullOrBlank()) Text("Mobile: ${stu.mobile}")
                                Text("Status: ${stu.status.uppercase()}")
                            }
                        }
                    }

                    item {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Outlined.Description, contentDescription = null, tint = VaultTealDark)
                            Text(
                                text = "My Authorized Documents (${uiState.documents.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (uiState.documents.isEmpty()) {
                        item {
                            Card(shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = "No documents have been uploaded to your vault yet.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(16.dp)
                                )
                            }
                        }
                    } else {
                        items(uiState.documents) { doc ->
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(doc.title, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
                                        Text(doc.category, style = MaterialTheme.typography.labelSmall, color = VaultTealDark)
                                        if (doc.uploadDate.isNotBlank()) {
                                            Text("Uploaded: ${doc.uploadDate}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { onOpenDocument(doc) },
                                        enabled = !uiState.isDownloadingFile
                                    ) {
                                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Open")
                                    }
                                }
                            }
                        }
                    }

                    if (uiState.notices.isNotEmpty()) {
                        item {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Outlined.Campaign, contentDescription = null, tint = VaultTealDark)
                                Text("Department Notices", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                        items(uiState.notices.take(8)) { notice ->
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(notice.title, fontWeight = FontWeight.SemiBold)
                                    if (notice.description.isNotBlank()) {
                                        Text(notice.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
