package edu.shoolini.ysaicds.vault.feature.dashboard

import edu.shoolini.ysaicds.vault.core.model.DashboardStatistics

/**
 * Immutable UI state for the YSAICDS Vault native dashboard.
 */
data class DashboardUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val statistics: DashboardStatistics? = null,
    val errorMessage: String? = null,
    val isNetworkError: Boolean = false,
    val isUnauthorized: Boolean = false,
    val loadedForUserId: String? = null
)
