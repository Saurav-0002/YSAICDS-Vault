package edu.shoolini.ysaicds.vault.feature.faculty

import edu.shoolini.ysaicds.vault.core.model.DirectoryStudentRef
import edu.shoolini.ysaicds.vault.core.model.FacultyFilterCriteria
import edu.shoolini.ysaicds.vault.core.model.FacultyRecord
import edu.shoolini.ysaicds.vault.core.model.FacultyStaffProcessor
import edu.shoolini.ysaicds.vault.core.model.FacultyStudentAssignmentRecord
import edu.shoolini.ysaicds.vault.core.model.FacultyStudentSummary

sealed interface FacultyEditorMode {
    data object Create : FacultyEditorMode
    data class Edit(val existing: FacultyRecord) : FacultyEditorMode
}

enum class FacultyDetailTab(val label: String) {
    PROFILE("Profile"),
    ASSIGNMENTS("Assigned Students"),
    DOCUMENTS("Documents")
}

data class OpenedDirectoryFile(
    val fileName: String,
    val bytes: ByteArray
)

data class FacultyManagementUiState(
    val allFaculty: List<FacultyRecord> = emptyList(),
    val filteredFaculty: List<FacultyRecord> = emptyList(),
    val allAssignments: List<FacultyStudentAssignmentRecord> = emptyList(),
    val students: List<DirectoryStudentRef> = emptyList(),
    val facultySummaries: Map<String, FacultyStudentSummary> = emptyMap(),
    val photoCache: Map<String, ByteArray> = emptyMap(),
    val filterCriteria: FacultyFilterCriteria = FacultyFilterCriteria(),
    val designationOptions: List<String> = emptyList(),
    val departmentOptions: List<String> = emptyList(),
    val facultyTypeOptions: List<String> = listOf("CSE", "Mathematics"),
    val isFacultyScoped: Boolean = false,
    val selectedFaculty: FacultyRecord? = null,
    val selectedDetailTab: FacultyDetailTab = FacultyDetailTab.PROFILE,
    val editorMode: FacultyEditorMode? = null,
    val showAssignmentDialogFor: FacultyRecord? = null,
    val pendingDeleteFaculty: FacultyRecord? = null,
    val pendingDeleteAssignment: FacultyStudentAssignmentRecord? = null,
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
    fun summaryFor(faculty: FacultyRecord): FacultyStudentSummary =
        facultySummaries[faculty.facultyId] ?: FacultyStudentSummary()

    fun photoBytesFor(faculty: FacultyRecord): ByteArray? =
        faculty.photo.takeIf { it.isNotBlank() }?.let { photoCache[it] }

    fun recompute(): FacultyManagementUiState {
        val filtered = FacultyStaffProcessor.filterFaculty(allFaculty, filterCriteria)
        val summaries = allFaculty.associate { fac ->
            fac.facultyId to FacultyStaffProcessor.summarizeFacultyStudents(
                faculty = fac,
                allAssignments = allAssignments,
                students = students,
                allFaculty = allFaculty
            )
        }
        val refreshedSelected = selectedFaculty?.let { current ->
            allFaculty.firstOrNull { it.facultyId == current.facultyId } ?: current
        }
        return copy(
            filteredFaculty = filtered,
            facultySummaries = summaries,
            designationOptions = FacultyStaffProcessor.distinctDesignations(allFaculty),
            departmentOptions = FacultyStaffProcessor.distinctDepartments(allFaculty),
            facultyTypeOptions = FacultyStaffProcessor.distinctFacultyTypes(allFaculty),
            selectedFaculty = refreshedSelected
        )
    }
}
