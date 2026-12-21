package edu.shoolini.ysaicds.vault.feature.users

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import edu.shoolini.ysaicds.vault.core.model.AppRole
import edu.shoolini.ysaicds.vault.core.model.PermissionAuditLogRecord
import edu.shoolini.ysaicds.vault.core.model.PermissionCatalog
import edu.shoolini.ysaicds.vault.core.model.UserProfile
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.ui.theme.VaultTealDark
import edu.shoolini.ysaicds.vault.ui.theme.VaultTealPrimary

private const val SUPER_ADMIN_EMAIL = "saurabhsharma7707@gmail.com"

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PermissionConfiguratorSection(
    targetRole: AppRole,
    callerSession: UserSession,
    preset: String,
    permissions: Map<String, Boolean>,
    onPresetChanged: (String, Map<String, Boolean>) -> Unit,
    onPermissionsChanged: (Map<String, Boolean>) -> Unit,
    modifier: Modifier = Modifier
) {
    val isTargetReadOnly = targetRole == AppRole.READ_ONLY
    val isTargetSuperAdmin = targetRole == AppRole.SUPER_ADMIN
    val isCallerSuperAdmin = callerSession.role == AppRole.SUPER_ADMIN
    val summary = remember(permissions, targetRole) {
        PermissionCatalog.summarize(permissions, targetRole)
    }

    val expandedGroups = remember {
        mutableStateMapOf<String, Boolean>().apply {
            put("A", true)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Configure User Permissions",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Text(
                    text = "${summary.enabledCount}/${summary.totalCount} Enabled",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PermissionCatalog.PRESETS.forEach { presetOpt ->
                val enabledOpt = !isTargetSuperAdmin && (isCallerSuperAdmin || presetOpt.id != "super_admin")
                FilterChip(
                    selected = preset == presetOpt.id,
                    enabled = enabledOpt,
                    onClick = {
                        val nextMap = if (presetOpt.id == "custom") {
                            permissions
                        } else {
                            PermissionCatalog.presetPermissions(presetOpt.id, targetRole).let { raw ->
                                if (isTargetReadOnly) {
                                    raw.mapValues { (k, v) -> if (k in PermissionCatalog.WRITE_KEYS) false else v }
                                } else {
                                    raw
                                }
                            }
                        }
                        onPresetChanged(presetOpt.id, nextMap)
                    },
                    label = { Text(presetOpt.shortBadge) }
                )
            }
        }

        if (isTargetReadOnly) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Read-Only Guard Active: Write/edit/delete/upload controls stay disabled.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        } else if (isTargetSuperAdmin) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.Shield, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(
                        text = "Super Admin always retains full access across all ${PermissionCatalog.ALL_KEYS.size} permissions.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        PermissionCatalog.GROUPS.forEach { group ->
            val isOpen = expandedGroups[group.id] == true
            val counts = summary.groupCounts[group.id] ?: (0 to group.permissions.size)
            Card(
                shape = RoundedCornerShape(12.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandedGroups[group.id] = !isOpen }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = group.title,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${counts.first} of ${counts.second} enabled",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (!isTargetSuperAdmin) {
                            TextButton(
                                onClick = {
                                    val next = permissions.toMutableMap()
                                    val enableAll = counts.first < counts.second
                                    group.permissions.forEach { p ->
                                        val blockedByReadOnly = isTargetReadOnly && p.isWrite
                                        val blockedByCaller = !isCallerSuperAdmin && !callerSession.hasPermission(p.key)
                                        if (!blockedByReadOnly && !blockedByCaller) {
                                            next[p.key] = enableAll
                                        } else if (!enableAll) {
                                            next[p.key] = false
                                        }
                                    }
                                    onPermissionsChanged(next)
                                }
                            ) {
                                Text(if (counts.first < counts.second) "Select All" else "Deselect All")
                            }
                        }
                        Icon(
                            imageVector = if (isOpen) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                            contentDescription = null
                        )
                    }

                    if (isOpen) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            group.permissions.forEach { perm ->
                                val writeBlocked = isTargetReadOnly && perm.isWrite
                                val callerBlocked = !isTargetSuperAdmin && !isCallerSuperAdmin && !callerSession.hasPermission(perm.key)
                                val isLocked = isTargetSuperAdmin || writeBlocked || callerBlocked
                                val checked = if (isTargetSuperAdmin) true else (!writeBlocked && !callerBlocked && (permissions[perm.key] == true))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = perm.label,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(4.dp),
                                                color = if (perm.isWrite) {
                                                    MaterialTheme.colorScheme.tertiaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                                }
                                            ) {
                                                Text(
                                                    text = if (perm.isWrite) "WRITE" else "READ",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = when {
                                                writeBlocked -> "Blocked for Read-Only role"
                                                callerBlocked -> "Exceeds your own authority"
                                                else -> perm.description
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = checked,
                                        enabled = !isLocked,
                                        onCheckedChange = { nextVal ->
                                            val nextMap = permissions.toMutableMap()
                                            nextMap[perm.key] = nextVal
                                            onPermissionsChanged(nextMap)
                                        }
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ConfigureUserPermissionsDialog(
    targetUser: UserProfile,
    callerSession: UserSession,
    isSubmitting: Boolean,
    serverError: String?,
    onDismiss: () -> Unit,
    onSavePermissions: (String, Map<String, Boolean>) -> Unit,
    onOpenCopyDialog: () -> Unit,
    onResetDefaults: () -> Unit,
    onRequestRevokeAll: () -> Unit,
    onOpenHistory: () -> Unit
) {
    val targetRole = AppRole.fromWire(targetUser.role) ?: AppRole.READ_ONLY
    val isProtectedPrimary = targetUser.email.equals(SUPER_ADMIN_EMAIL, ignoreCase = true)
    var preset by remember(targetUser.id) {
        mutableStateOf(
            if (targetUser.hasCustomPermissions) "custom"
            else (targetUser.permissionPreset?.takeIf { it.isNotBlank() } ?: targetRole.wireValue)
        )
    }
    var permissions by remember(targetUser.id) {
        mutableStateOf(PermissionCatalog.resolveEffectivePermissions(targetRole, targetUser.permissions))
    }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = {
            Column {
                Text("Configure Permissions")
                Text(
                    text = "${targetUser.effectiveName} (${targetUser.effectiveUsername})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!isProtectedPrimary) {
                        OutlinedButton(onClick = onOpenCopyDialog, enabled = !isSubmitting) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Copy")
                        }
                        OutlinedButton(onClick = onResetDefaults, enabled = !isSubmitting) {
                            Icon(Icons.Outlined.RestartAlt, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset")
                        }
                        OutlinedButton(
                            onClick = onRequestRevokeAll,
                            enabled = !isSubmitting,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        ) {
                            Icon(Icons.Outlined.Block, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Revoke All")
                        }
                    }
                    OutlinedButton(onClick = onOpenHistory, enabled = !isSubmitting) {
                        Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("History")
                    }
                }

                PermissionConfiguratorSection(
                    targetRole = targetRole,
                    callerSession = callerSession,
                    preset = preset,
                    permissions = permissions,
                    onPresetChanged = { nextPreset, nextMap ->
                        preset = nextPreset
                        permissions = nextMap
                    },
                    onPermissionsChanged = { nextMap ->
                        preset = "custom"
                        permissions = nextMap
                    }
                )

                if (!serverError.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = serverError,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (!isProtectedPrimary) {
                Button(
                    onClick = { onSavePermissions(preset, permissions) },
                    enabled = !isSubmitting
                ) {
                    Text(if (isSubmitting) "Saving..." else "Save Permissions")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text("Close")
            }
        }
    )
}

@Composable
fun CopyUserPermissionsDialog(
    targetUser: UserProfile,
    allUsers: List<UserProfile>,
    isSubmitting: Boolean,
    serverError: String?,
    onDismiss: () -> Unit,
    onConfirmCopy: (String) -> Unit
) {
    val candidates = remember(targetUser.id, allUsers) {
        allUsers.filter { it.id != targetUser.id }
    }
    var selectedSourceId by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        title = { Text("Copy Permissions") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Select a source account to copy its permission profile to ${targetUser.effectiveName}:",
                    style = MaterialTheme.typography.bodySmall
                )
                candidates.forEach { src ->
                    val roleEnum = AppRole.fromWire(src.role) ?: AppRole.READ_ONLY
                    val eff = PermissionCatalog.resolveEffectivePermissions(roleEnum, src.permissions)
                    val sum = PermissionCatalog.summarize(eff, roleEnum)
                    val isSelected = selectedSourceId == src.id
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        border = BorderStroke(1.dp, if (isSelected) VaultTealPrimary else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedSourceId = src.id }
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = "${src.effectiveName} (${src.effectiveUsername})",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${roleEnum.displayLabel} • ${sum.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                if (!serverError.isNullOrBlank()) {
                    Text(serverError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmCopy(selectedSourceId) },
                enabled = !isSubmitting && selectedSourceId.isNotBlank()
            ) {
                Text(if (isSubmitting) "Copying..." else "Copy Permissions")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancel") }
        }
    )
}

@Composable
fun PermissionHistoryDialog(
    targetUser: UserProfile?,
    isLoading: Boolean,
    errorMessage: String?,
    history: List<PermissionAuditLogRecord>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (targetUser != null) "Permission History: ${targetUser.effectiveName}"
                else "Permission Audit History"
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when {
                    isLoading -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    }
                    !errorMessage.isNullOrBlank() -> {
                        Text(errorMessage, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    history.isEmpty() -> {
                        Text("No permission changes recorded yet.", style = MaterialTheme.typography.bodySmall)
                    }
                    else -> {
                        history.forEach { entry ->
                            Card(
                                shape = RoundedCornerShape(10.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = entry.action,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = VaultTealDark
                                        )
                                        Text(
                                            text = entry.createdAt.take(19).replace("T", " "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "${entry.targetName.ifBlank { entry.targetUsername }} (${entry.targetUsername})",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (entry.summary.isNotBlank()) {
                                        Text(entry.summary, style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text(
                                        text = "By ${entry.adminName.ifBlank { entry.adminUsername }} • ${entry.previousPreset ?: "-"} -> ${entry.newPreset ?: "-"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = FontFamily.Monospace,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
