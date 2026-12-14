package edu.shoolini.ysaicds.vault.feature.phd

import edu.shoolini.ysaicds.vault.core.model.FacultyPhdCount
import edu.shoolini.ysaicds.vault.core.model.PhdDetailTab
import edu.shoolini.ysaicds.vault.core.model.PhdFacultySupervisorOption
import edu.shoolini.ysaicds.vault.core.model.PhdFilterCriteria
import edu.shoolini.ysaicds.vault.core.model.PhdListTab
import edu.shoolini.ysaicds.vault.core.model.PhdScholarRecord

sealed interface PhdEditorMode {
    data object Create : PhdEditorMode
    data class Edit(val scholar: PhdScholarRecord) : PhdEditorMode
}

data class PhdOpenedDocument(
    val fileName: String,
    val bytes: ByteArray
)

/**
 * Immutable UI state for PhD Scholar Management, Faculty-wise counts, Marks, Progress, and 15-category Vault.
 */
data class PhdManagementUiState(
    val allScholars: List<PhdScholarRecord> = emptyList(),
    val filteredScholars: List<PhdScholarRecord> = emptyList(),
    val presentCount: Int = 0,
    val pastCount: Int = 0,
    val facultyCounts: List<FacultyPhdCount> = emptyList(),
    val facultyOptions: List<PhdFacultySupervisorOption> = emptyList(),
    val availableAdmissionYears: List<String> = emptyList(),
    val availableExitYears: List<String> = emptyList(),
    val filterCriteria: PhdFilterCriteria = PhdFilterCriteria(),
    val showFacultyBreakdown: Boolean = false,
    val selectedScholar: PhdScholarRecord? = null,
    val selectedDetailTab: PhdDetailTab = PhdDetailTab.PROFILE,
    val editorMode: PhdEditorMode? = null,
    val pendingArchiveScholar: PhdScholarRecord? = null,
    val pendingDeleteScholar: PhdScholarRecord? = null,
    val openedDocument: PhdOpenedDocument? = null,
    val printDocument: PhdOpenedDocument? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isMutating: Boolean = false,
    val isOpeningDocument: Boolean = false,
    val errorMessage: String? = null,
    val isNetworkError: Boolean = false,
    val isUnauthorized: Boolean = false,
    val mutationError: String? = null,
    val actionMessage: String? = null,
    val loadedForUserId: String? = null
) {
    val activeTab: PhdListTab
        get() = filterCriteria.activeTab
}
