package edu.shoolini.ysaicds.vault.ui.modules

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SupervisorAccount
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import edu.shoolini.ysaicds.vault.core.model.DashboardStatistics
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.ui.navigation.RoleNavigationPolicy
import edu.shoolini.ysaicds.vault.ui.navigation.VaultDestination
import edu.shoolini.ysaicds.vault.ui.theme.StatusSuccessLight
import edu.shoolini.ysaicds.vault.ui.theme.VaultTealDark

/**
 * Phase 3 module overview screen for Academics, Directory, and Document Repository routes,
 * strictly enforcing RBAC capabilities and RLS scope rules before Phase 4 full CRUD screens.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModuleOverviewScreen(
    destination: VaultDestination,
    session: UserSession,
    stats: DashboardStatistics?,
    onNavigate: (VaultDestination) -> Unit,
    onRefreshClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val capabilities = RoleNavigationPolicy.capabilitiesFor(session.role, destination)
    val isStudentRoute = destination == VaultDestination.UG_STUDENTS ||
        destination == VaultDestination.PG_STUDENTS ||
        destination == VaultDestination.PHD_SCHOLARS

    val (countValue, subtitle, icon) = when (destination) {
        VaultDestination.UG_STUDENTS -> Triple(
            stats?.ugStudentsCount ?: 0,
            if (capabilities.isAssignedScopeOnly) "Assigned UG students (RLS active)" else "Undergraduate students in Supabase",
            Icons.Outlined.School
        )
        VaultDestination.PG_STUDENTS -> Triple(
            stats?.pgStudentsCount ?: 0,
            if (capabilities.isAssignedScopeOnly) "Assigned PG students (RLS active)" else "Postgraduate students in Supabase",
            Icons.Outlined.School
        )
        VaultDestination.PHD_SCHOLARS -> Triple(
            stats?.activePhdScholarsCount ?: 0,
            if (capabilities.isAssignedScopeOnly) "Assigned PhD scholars (RLS active)" else "Active PhD scholars (${stats?.totalPhdScholarsCount ?: 0} total)",
            Icons.Outlined.SupervisorAccount
        )
        VaultDestination.FACULTY_MEMBERS -> Triple(
            stats?.facultyCount ?: 0,
            "Faculty members registered in Supabase",
            Icons.Outlined.Person
        )
        VaultDestination.STAFF_DIRECTORY -> Triple(
            stats?.staffCount ?: 0,
            "Departmental staff members in Supabase",
            Icons.Outlined.Groups
        )
        VaultDestination.DOCUMENT_REPOSITORY -> Triple(
            stats?.documentsCount ?: 0,
            if (capabilities.isAssignedScopeOnly) "Documents within your assigned scope (RLS active)" else "Files in ysaicds-vault-documents metadata",
            Icons.Outlined.Description
        )
        else -> Triple(0, "", Icons.Outlined.Description)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (isStudentRoute) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    VaultDestination.UG_STUDENTS,
                    VaultDestination.PG_STUDENTS,
                    VaultDestination.PHD_SCHOLARS
                ).forEach { tab ->
                    FilterChip(
                        selected = tab == destination,
                        onClick = { onNavigate(tab) },
                        label = { Text(tab.title) }
                    )
                }
            }
        }

        Card(
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = VaultTealDark,
                        modifier = Modifier.size(26.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = destination.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = countValue.toString(),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }
                }

                if (countValue == 0) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = if (capabilities.isAssignedScopeOnly) {
                            "No assigned records are currently visible in this module for your faculty profile."
                        } else {
                            "No records currently exist in this module."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedButton(onClick = onRefreshClick) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Refresh Live Count")
                }
            }
        }

        if (capabilities.isAssignedScopeOnly) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, VaultTealDark.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "Faculty Scope (RLS Enforced): You can inspect and upload documents only for assigned students and unassigned department documents.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
        }

        if (session.role.isReadOnly) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "Read-Only User: Create, Edit, Delete, and Upload actions are permanently hidden for your account.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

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
                    text = "Module RBAC Permissions (${session.role.displayLabel})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                CapabilityRow("View Records", capabilities.canView)
                CapabilityRow("Download Documents", capabilities.canDownloadDocuments)
                if (!session.role.isReadOnly) {
                    CapabilityRow("Upload Documents", capabilities.canUploadDocuments)
                    CapabilityRow("Create Records", capabilities.canCreate)
                    CapabilityRow("Edit Records", capabilities.canEdit)
                    CapabilityRow("Delete Records", capabilities.canDelete)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text(
                    text = "Detailed native CRUD & document workflows for ${destination.title} will be implemented in Phase 4.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CapabilityRow(label: String, allowed: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (allowed) Icons.Outlined.CheckCircle else Icons.Outlined.Lock,
                contentDescription = null,
                tint = if (allowed) StatusSuccessLight else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = if (allowed) "Allowed" else "Hidden / Restricted",
                style = MaterialTheme.typography.labelSmall,
                color = if (allowed) StatusSuccessLight else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
