package edu.shoolini.ysaicds.vault.feature.students

import edu.shoolini.ysaicds.vault.core.model.PagedStudents
import edu.shoolini.ysaicds.vault.core.model.StudentCategory
import edu.shoolini.ysaicds.vault.core.model.StudentFilterCriteria
import edu.shoolini.ysaicds.vault.core.model.StudentListProcessor
import edu.shoolini.ysaicds.vault.core.model.StudentRecord

sealed interface StudentEditorMode {
    data class Create(val category: StudentCategory) : StudentEditorMode
    data class Edit(val student: StudentRecord) : StudentEditorMode
}

/**
 * Immutable UI state for UG / PG Student management with search, multi-filters, pagination, and CRUD modals.
 */
data class StudentManagementUiState(
    val activeCategory: StudentCategory = StudentCategory.UG,
    val allStudents: List<StudentRecord> = emptyList(),
    val filterCriteria: StudentFilterCriteria = StudentFilterCriteria(),
    val currentPage: Int = 1,
    val pageSize: Int = StudentListProcessor.DEFAULT_PAGE_SIZE,
    val pagedStudents: PagedStudents = StudentListProcessor.paginate(emptyList(), 1),
    val availableProgrammes: List<String> = emptyList(),
    val availableSemesters: List<String> = emptyList(),
    val availableBatches: List<String> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isMutating: Boolean = false,
    val errorMessage: String? = null,
    val isNetworkError: Boolean = false,
    val isUnauthorized: Boolean = false,
    val mutationError: String? = null,
    val actionMessage: String? = null,
    val selectedStudent: StudentRecord? = null,
    val editorMode: StudentEditorMode? = null,
    val pendingDeleteStudent: StudentRecord? = null,
    val loadedCategoryForUser: String? = null
)
