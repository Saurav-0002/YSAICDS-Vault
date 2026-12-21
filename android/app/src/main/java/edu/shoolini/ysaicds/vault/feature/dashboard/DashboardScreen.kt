package edu.shoolini.ysaicds.vault.feature.dashboard

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SupervisorAccount
import androidx.compose.material.icons.outlined.TableView
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import edu.shoolini.ysaicds.vault.R
import edu.shoolini.ysaicds.vault.core.model.ActivityLogItem
import edu.shoolini.ysaicds.vault.core.model.DashboardStatistics
import edu.shoolini.ysaicds.vault.core.model.DepartmentNotice
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.ui.navigation.VaultDestination
import edu.shoolini.ysaicds.vault.ui.theme.StatusSuccessBgLight
import edu.shoolini.ysaicds.vault.ui.theme.StatusSuccessLight
import edu.shoolini.ysaicds.vault.ui.theme.VaultAccentBlue
import edu.shoolini.ysaicds.vault.ui.theme.VaultNavy
import edu.shoolini.ysaicds.vault.ui.theme.VaultTealDark
import edu.shoolini.ysaicds.vault.ui.theme.VaultTealPrimary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private data class StatMetricCardData(
    val title: String,
    val count: Int,
    val subtitle: String,
    val icon: ImageVector,
    val accentColor: Color,
    val destination: VaultDestination
)

/**
 * Responsive Material 3 University ERP Dashboard powered by live Supabase PostgreSQL counts.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    session: UserSession,
    uiState: DashboardUiState,
    onRefreshClick: () -> Unit,
    onNavigate: (VaultDestination) -> Unit,
    notices: List<DepartmentNotice> = emptyList(),
    unreadNotificationsCount: Int = 0,
    onOpenGlobalSearch: () -> Unit = {},
    onOpenNotices: () -> Unit = {},
    onOpenTemplates: () -> Unit = {},
    onOpenActivityLogs: () -> Unit = {},
    modifier: Modifier = Modifier
) {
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            DashboardHeroBanner(
                session = session,
                lastUpdatedMs = uiState.statistics?.lastUpdatedEpochMs ?: 0L
            )

            when {
                uiState.isLoading && uiState.statistics == null -> {
                    DashboardLoadingCard()
                }

                uiState.errorMessage != null && uiState.statistics == null -> {
                    DashboardErrorCard(
                        message = uiState.errorMessage,
                        isNetworkError = uiState.isNetworkError,
                        onRetryClick = onRefreshClick
                    )
                }

                uiState.statistics != null -> {
                    if (uiState.errorMessage != null) {
                        DashboardErrorCard(
                            message = uiState.errorMessage,
                            isNetworkError = uiState.isNetworkError,
                            onRetryClick = onRefreshClick
                        )
                    }

                    val stats = uiState.statistics

                    if (stats.isFacultyScoped) {
                        FacultyScopeBanner(assignedCount = stats.assignedStudentsCount)
                    } else if (session.isReadOnly) {
                        ReadOnlyNoticeBanner()
                    }

                    if (stats.isAllEmpty) {
                        DashboardEmptyCard(
                            isFacultyScoped = stats.isFacultyScoped,
                            onRefreshClick = onRefreshClick
                        )
                    }

                    if (session.canViewDashboardStats) {
                        DashboardMetricsGrid(
                            stats = stats,
                            onNavigate = if (session.canUseQuickNav) onNavigate else { _ -> }
                        )
                    }

                    if (session.canUseQuickNav) {
                        QuickToolsRowCard(
                            isSuperAdmin = session.canViewLogs,
                            unreadNoticesCount = unreadNotificationsCount,
                            onOpenGlobalSearch = onOpenGlobalSearch,
                            onOpenNotices = onOpenNotices,
                            onOpenTemplates = onOpenTemplates,
                            onOpenActivityLogs = onOpenActivityLogs
                        )
                    }

                    if (session.canViewDashboardReports) {
                        StudentDistributionCard(stats = stats)
                    }

                    DashboardNoticesPreviewCard(
                        notices = notices,
                        unreadCount = unreadNotificationsCount,
                        onViewAllClick = onOpenNotices
                    )

                    if (session.canViewLogs) {
                        RecentActivityLogsCard(logs = stats.recentLogs)
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardHeroBanner(
    session: UserSession,
    lastUpdatedMs: Long
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, VaultTealPrimary.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.dashboard_bg),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                VaultNavy.copy(alpha = 0.93f),
                                VaultNavy.copy(alpha = 0.80f),
                                VaultTealDark.copy(alpha = 0.72f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = StatusSuccessBgLight
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VerifiedUser,
                                contentDescription = null,
                                tint = StatusSuccessLight,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "System Online",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = StatusSuccessLight
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = VaultTealPrimary.copy(alpha = 0.22f)
                    ) {
                        Text(
                            text = session.role.displayLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                Text(
                    text = "YSAICDS Vault Dashboard",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                Text(
                    text = "Welcome back, ${session.displayName}. Accessing live department records under your ${session.role.displayLabel} profile.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.88f)
                )

                if (lastUpdatedMs > 0L) {
                    val formattedTime = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
                        .format(Date(lastUpdatedMs))
                    Text(
                        text = "Last synced: $formattedTime",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f)
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardLoadingCard() {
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
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            Text(
                text = "Loading live department statistics...",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DashboardErrorCard(
    message: String,
    isNetworkError: Boolean,
    onRetryClick: () -> Unit
) {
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
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = if (isNetworkError) Icons.Outlined.WifiOff else Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
                Text(
                    text = if (isNetworkError) "Connection Issue" else "Dashboard Load Error",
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

@Composable
private fun DashboardEmptyCard(
    isFacultyScoped: Boolean,
    onRefreshClick: () -> Unit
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
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Inbox,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(34.dp)
            )
            Text(
                text = if (isFacultyScoped) {
                    "No Assigned Student Records Yet"
                } else {
                    "Department Vault Empty"
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (isFacultyScoped) {
                    "Under Supabase RLS, your dashboard shows students assigned as Research Supervisor, Co-Supervisor, or Academic Assignment."
                } else {
                    "No records currently exist in the connected Supabase tables."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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

@Composable
private fun FacultyScopeBanner(assignedCount: Int) {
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
                text = "Faculty Scope Active: Showing $assignedCount assigned student record(s) and authorized documents enforced by Supabase RLS.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun ReadOnlyNoticeBanner() {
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
                text = "Read-Only Access: Viewing live department records. Create, edit, delete, and upload controls are disabled.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
        }
    }
}

@Composable
private fun DashboardMetricsGrid(
    stats: DashboardStatistics,
    onNavigate: (VaultDestination) -> Unit
) {
    val phdSubtitle = if (stats.archivedPhdScholarsCount > 0) {
        "${stats.activePhdScholarsCount} active • ${stats.archivedPhdScholarsCount} archived"
    } else {
        "Active doctoral scholars"
    }

    val cards = listOf(
        StatMetricCardData(
            title = "UG Students",
            count = stats.ugStudentsCount,
            subtitle = if (stats.isFacultyScoped) "Assigned UG" else "Undergraduate",
            icon = Icons.Outlined.School,
            accentColor = VaultTealDark,
            destination = VaultDestination.UG_STUDENTS
        ),
        StatMetricCardData(
            title = "PG Students",
            count = stats.pgStudentsCount,
            subtitle = if (stats.isFacultyScoped) "Assigned PG" else "Postgraduate",
            icon = Icons.Outlined.School,
            accentColor = VaultAccentBlue,
            destination = VaultDestination.PG_STUDENTS
        ),
        StatMetricCardData(
            title = "PhD Scholars",
            count = stats.activePhdScholarsCount,
            subtitle = phdSubtitle,
            icon = Icons.Outlined.SupervisorAccount,
            accentColor = Color(0xFF7C3AED),
            destination = VaultDestination.PHD_SCHOLARS
        ),
        StatMetricCardData(
            title = "Faculty",
            count = stats.facultyCount,
            subtitle = "Department faculty",
            icon = Icons.Outlined.Person,
            accentColor = StatusSuccessLight,
            destination = VaultDestination.FACULTY_MEMBERS
        ),
        StatMetricCardData(
            title = "Staff Members",
            count = stats.staffCount,
            subtitle = "Administrative staff",
            icon = Icons.Outlined.Groups,
            accentColor = Color(0xFF0284C7),
            destination = VaultDestination.STAFF_DIRECTORY
        ),
        StatMetricCardData(
            title = "Documents",
            count = stats.documentsCount,
            subtitle = if (stats.isFacultyScoped) "Authorized files" else "Vault repository",
            icon = Icons.Outlined.Description,
            accentColor = Color(0xFFD97706),
            destination = VaultDestination.DOCUMENT_REPOSITORY
        )
    )

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 600.dp) 3 else 2
        val rows = cards.chunked(columns)

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rowItems.forEach { card ->
                        StatMetricCard(
                            data = card,
                            onClick = { onNavigate(card.destination) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    repeat(columns - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun StatMetricCard(
    data: StatMetricCardData,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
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
                Text(
                    text = data.title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(data.accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = data.icon,
                        contentDescription = null,
                        tint = data.accentColor,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = data.count.toString(),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = data.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StudentDistributionCard(stats: DashboardStatistics) {
    val total = stats.totalStudentsCount
    val ugPct = if (total > 0) ((stats.ugStudentsCount * 100f) / total).roundToInt() else 0
    val pgPct = if (total > 0) ((stats.pgStudentsCount * 100f) / total).roundToInt() else 0
    val phdPct = if (total > 0) (100 - ugPct - pgPct).coerceAtLeast(0) else 0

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Student Distribution",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "$total Active Students",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (total > 0) {
                    if (stats.ugStudentsCount > 0) {
                        Box(
                            modifier = Modifier
                                .weight(stats.ugStudentsCount.toFloat())
                                .fillMaxSize()
                                .background(VaultTealDark)
                        )
                    }
                    if (stats.pgStudentsCount > 0) {
                        Box(
                            modifier = Modifier
                                .weight(stats.pgStudentsCount.toFloat())
                                .fillMaxSize()
                                .background(VaultAccentBlue)
                        )
                    }
                    if (stats.activePhdScholarsCount > 0) {
                        Box(
                            modifier = Modifier
                                .weight(stats.activePhdScholarsCount.toFloat())
                                .fillMaxSize()
                                .background(Color(0xFF7C3AED))
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                DistributionLegendItem("UG", stats.ugStudentsCount, ugPct, VaultTealDark)
                DistributionLegendItem("PG", stats.pgStudentsCount, pgPct, VaultAccentBlue)
                DistributionLegendItem("PhD", stats.activePhdScholarsCount, phdPct, Color(0xFF7C3AED))
            }
        }
    }
}

@Composable
private fun DistributionLegendItem(
    label: String,
    count: Int,
    percent: Int,
    color: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = "$label: $count ($percent%)",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun QuickToolsRowCard(
    isSuperAdmin: Boolean,
    unreadNoticesCount: Int,
    onOpenGlobalSearch: () -> Unit,
    onOpenNotices: () -> Unit,
    onOpenTemplates: () -> Unit,
    onOpenActivityLogs: () -> Unit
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
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Quick Navigation & Tools",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = onOpenGlobalSearch, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Search", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(onClick = onOpenTemplates, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.TableView, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Templates", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = onOpenNotices, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.Notifications, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (unreadNoticesCount > 0) "Notices ($unreadNoticesCount)" else "Notices",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isSuperAdmin) {
                    OutlinedButton(onClick = onOpenActivityLogs, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Outlined.History, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Audit Logs", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardNoticesPreviewCard(
    notices: List<DepartmentNotice>,
    unreadCount: Int,
    onViewAllClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onViewAllClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Notifications,
                        contentDescription = null,
                        tint = VaultTealDark,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Department Notices",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (unreadCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "$unreadCount New",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            if (notices.isEmpty()) {
                Text(
                    text = "No notices posted yet. Tap to view deadlines or manage notices.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                notices.take(3).forEachIndexed { idx, notice ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${notice.title} • ${notice.publishedDate}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (notice.description.isNotBlank()) {
                            Text(
                                text = notice.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (idx < notices.take(3).lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentActivityLogsCard(logs: List<ActivityLogItem>) {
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.History,
                    contentDescription = null,
                    tint = VaultTealDark,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Recent System Activity (Super Admin)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (logs.isEmpty()) {
                Text(
                    text = "No recent activity log entries.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                logs.forEachIndexed { index, item ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "${item.action} • ${item.actorName}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (item.details.isNotBlank()) {
                            Text(
                                text = item.details,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (index < logs.lastIndex) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
        }
    }
}
