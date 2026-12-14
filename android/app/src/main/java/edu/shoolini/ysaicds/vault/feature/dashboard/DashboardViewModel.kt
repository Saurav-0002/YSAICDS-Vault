package edu.shoolini.ysaicds.vault.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.data.repository.DashboardRepository
import edu.shoolini.ysaicds.vault.data.repository.DashboardResult
import edu.shoolini.ysaicds.vault.data.repository.SupabaseDashboardRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Loads live Supabase PostgreSQL department statistics scoped by signed-in user role & RLS.
 */
class DashboardViewModel(
    private val repository: DashboardRepository = SupabaseDashboardRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    fun ensureLoaded(session: UserSession) {
        val current = _uiState.value
        if (current.loadedForUserId == session.userId &&
            current.statistics != null &&
            !current.isLoading
        ) {
            return
        }
        loadStats(session, isRefresh = false)
    }

    fun refresh(session: UserSession) {
        loadStats(session, isRefresh = true)
    }

    fun clear() {
        _uiState.value = DashboardUiState()
    }

    private fun loadStats(session: UserSession, isRefresh: Boolean) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = !isRefresh && it.statistics == null,
                    isRefreshing = isRefresh || it.statistics != null,
                    errorMessage = null,
                    isNetworkError = false,
                    isUnauthorized = false
                )
            }

            when (val result = repository.loadDashboardStats(session)) {
                is DashboardResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            statistics = result.statistics,
                            errorMessage = null,
                            isNetworkError = false,
                            isUnauthorized = false,
                            loadedForUserId = session.userId
                        )
                    }
                }
                is DashboardResult.Unauthorized -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = result.message,
                            isUnauthorized = true
                        )
                    }
                }
                is DashboardResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = result.message,
                            isNetworkError = result.isNetwork,
                            isUnauthorized = false,
                            loadedForUserId = session.userId
                        )
                    }
                }
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return DashboardViewModel(SupabaseDashboardRepository()) as T
            }
        }
    }
}
