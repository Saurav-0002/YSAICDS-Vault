package edu.shoolini.ysaicds.vault.feature.staff

import edu.shoolini.ysaicds.vault.core.model.DirectoryStatus
import edu.shoolini.ysaicds.vault.core.model.FacultyStaffProcessor
import edu.shoolini.ysaicds.vault.core.model.StaffFilterCriteria
import edu.shoolini.ysaicds.vault.core.model.StaffRecord
import edu.shoolini.ysaicds.vault.feature.faculty.OpenedDirectoryFile

sealed interface StaffEditorMode {
    data object Create : StaffEditorMode
    data class Edit(val existing: StaffRecord) : StaffEditorMode
}

data class StaffManagementUiState(
    val allStaff: List<StaffRecord> = emptyList(),
    val filteredStaff: List<StaffRecord> = emptyList(),
    val filterCriteria: StaffFilterCriteria = StaffFilterCriteria(),
    val selectedStaff: StaffRecord? = null,
    val editorMode: StaffEditorMode? = null,
    val pendingDeleteStaff: StaffRecord? = null,
    val openedFile: OpenedDirectoryFile? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isMutating: Boolean = false,
    val isOpeningFile: Boolean = false,
    val errorMessage: String? = null,
    val isNetworkError: Boolean = false,
    val isUnauthorized: Boolean = false,
    val mutationError: String? = null,
    val actionMessage: String? = null,
    val loadedForUserId: String? = null
) {
    fun recompute(): StaffManagementUiState {
        val filtered = FacultyStaffProcessor.filterStaff(allStaff, filterCriteria)
        val refreshedSelected = selectedStaff?.let { current ->
            allStaff.firstOrNull { it.staffId == current.staffId } ?: current
        }
        return copy(
            filteredStaff = filtered,
            selectedStaff = refreshedSelected
        )
    }
}
