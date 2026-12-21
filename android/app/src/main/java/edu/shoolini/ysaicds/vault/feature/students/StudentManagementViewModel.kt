package edu.shoolini.ysaicds.vault.feature.students

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import edu.shoolini.ysaicds.vault.core.model.StudentCategory
import edu.shoolini.ysaicds.vault.core.model.StudentFilterCriteria
import edu.shoolini.ysaicds.vault.core.model.StudentListProcessor
import edu.shoolini.ysaicds.vault.core.model.StudentRecord
import edu.shoolini.ysaicds.vault.core.model.StudentStatus
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.core.util.VaultExcelEngine
import edu.shoolini.ysaicds.vault.data.repository.StudentDeleteResult
import edu.shoolini.ysaicds.vault.data.repository.StudentListResult
import edu.shoolini.ysaicds.vault.data.repository.StudentMutationResult
import edu.shoolini.ysaicds.vault.data.repository.StudentRepository
import edu.shoolini.ysaicds.vault.data.repository.SupabaseStudentRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinates UG & PG student listing, multi-criteria filtering, pagination, profile inspection,
 * add/edit forms, status updates, and deletions backed by Supabase PostgreSQL.
 */
class StudentManagementViewModel(
    private val repository: StudentRepository = SupabaseStudentRepository(),
    private val onStudentsChanged: () -> Unit = {}
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudentManagementUiState())
    val uiState: StateFlow<StudentManagementUiState> = _uiState.asStateFlow()

    fun ensureLoaded(category: StudentCategory, session: UserSession) {
        val cacheKey = "${session.userId}:${category.wireValue}"
        val current = _uiState.value
        if (current.loadedCategoryForUser == cacheKey && !current.isLoading) {
            return
        }
        loadStudents(category, session, isRefresh = false)
    }

    fun refresh(category: StudentCategory, session: UserSession) {
        loadStudents(category, session, isRefresh = true)
    }

    fun loadStudents(category: StudentCategory, session: UserSession, isRefresh: Boolean = false) {
        val cacheKey = "${session.userId}:${category.wireValue}"
        val switchedCategory = _uiState.value.activeCategory != category
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    activeCategory = category,
                    allStudents = if (switchedCategory) emptyList() else it.allStudents,
                    filterCriteria = if (switchedCategory) StudentFilterCriteria() else it.filterCriteria,
                    currentPage = if (switchedCategory) 1 else it.currentPage,
                    isLoading = !isRefresh && (switchedCategory || it.allStudents.isEmpty()),
                    isRefreshing = isRefresh,
                    errorMessage = null,
                    isNetworkError = false,
                    isUnauthorized = false,
                    selectedStudent = if (switchedCategory) null else it.selectedStudent,
                    editorMode = if (switchedCategory) null else it.editorMode,
                    pendingDeleteStudent = if (switchedCategory) null else it.pendingDeleteStudent
                ).recompute()
            }

            when (val result = repository.getStudents(category, session)) {
                is StudentListResult.Success -> {
                    _uiState.update {
                        it.copy(
                            activeCategory = category,
                            allStudents = result.students,
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = null,
                            isNetworkError = false,
                            isUnauthorized = false,
                            loadedCategoryForUser = cacheKey
                        ).recompute()
                    }
                }
                is StudentListResult.Unauthorized -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = result.message,
                            isUnauthorized = true
                        )
                    }
                }
                is StudentListResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = result.message,
                            isNetworkError = result.isNetwork,
                            loadedCategoryForUser = cacheKey
                        )
                    }
                }
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update {
            it.copy(
                filterCriteria = it.filterCriteria.copy(searchQuery = query),
                currentPage = 1
            ).recompute()
        }
    }

    fun onProgrammeFilterChanged(programme: String) {
        _uiState.update {
            it.copy(
                filterCriteria = it.filterCriteria.copy(programme = programme),
                currentPage = 1
            ).recompute()
        }
    }

    fun onSemesterFilterChanged(semester: String) {
        _uiState.update {
            it.copy(
                filterCriteria = it.filterCriteria.copy(semester = semester),
                currentPage = 1
            ).recompute()
        }
    }

    fun onBatchFilterChanged(batch: String) {
        _uiState.update {
            it.copy(
                filterCriteria = it.filterCriteria.copy(batch = batch),
                currentPage = 1
            ).recompute()
        }
    }

    fun onStatusFilterChanged(status: StudentStatus?) {
        _uiState.update {
            it.copy(
                filterCriteria = it.filterCriteria.copy(status = status),
                currentPage = 1
            ).recompute()
        }
    }

    fun clearFilters() {
        _uiState.update {
            it.copy(
                filterCriteria = StudentFilterCriteria(),
                currentPage = 1
            ).recompute()
        }
    }

    fun nextPage() {
        _uiState.update {
            val maxPage = it.pagedStudents.totalPages
            if (it.currentPage < maxPage) {
                it.copy(currentPage = it.currentPage + 1).recompute()
            } else {
                it
            }
        }
    }

    fun previousPage() {
        _uiState.update {
            if (it.currentPage > 1) {
                it.copy(currentPage = it.currentPage - 1).recompute()
            } else {
                it
            }
        }
    }

    fun openStudentDetail(student: StudentRecord) {
        _uiState.update { it.copy(selectedStudent = student, mutationError = null) }
    }

    fun openStudentByRegNo(category: StudentCategory, regNo: String, session: UserSession) {
        val existing = _uiState.value.allStudents.firstOrNull {
            it.regNo.trim().equals(regNo.trim(), ignoreCase = true)
        }
        if (existing != null && _uiState.value.activeCategory == category) {
            openStudentDetail(existing)
            return
        }
        val cacheKey = "${session.userId}:${category.wireValue}"
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    activeCategory = category,
                    isLoading = it.allStudents.isEmpty() || it.activeCategory != category,
                    errorMessage = null
                )
            }
            when (val result = repository.getStudents(category, session)) {
                is StudentListResult.Success -> {
                    val match = result.students.firstOrNull {
                        it.regNo.trim().equals(regNo.trim(), ignoreCase = true)
                    }
                    _uiState.update {
                        it.copy(
                            activeCategory = category,
                            allStudents = result.students,
                            selectedStudent = match,
                            isLoading = false,
                            isRefreshing = false,
                            loadedCategoryForUser = cacheKey
                        ).recompute()
                    }
                }
                is StudentListResult.Unauthorized -> {
                    _uiState.update { it.copy(isLoading = false, isUnauthorized = true, errorMessage = result.message) }
                }
                is StudentListResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, isNetworkError = result.isNetwork, errorMessage = result.message) }
                }
            }
        }
    }

    fun closeStudentDetail() {
        _uiState.update { it.copy(selectedStudent = null) }
    }

    fun openAddStudent(category: StudentCategory, session: UserSession) {
        if (!session.canAddStudents) return
        _uiState.update {
            it.copy(
                editorMode = StudentEditorMode.Create(category),
                mutationError = null
            )
        }
    }

    fun openEditStudent(student: StudentRecord, session: UserSession) {
        if (!session.canEditStudents) return
        _uiState.update {
            it.copy(
                selectedStudent = null,
                editorMode = StudentEditorMode.Edit(student),
                mutationError = null
            )
        }
    }

    fun closeEditor() {
        _uiState.update { it.copy(editorMode = null, mutationError = null) }
    }

    fun requestDeleteStudent(student: StudentRecord, session: UserSession) {
        if (!session.canDeleteStudents) return
        _uiState.update { it.copy(pendingDeleteStudent = student, mutationError = null) }
    }

    fun cancelDeleteStudent() {
        _uiState.update { it.copy(pendingDeleteStudent = null) }
    }

    fun clearActionMessage() {
        _uiState.update { it.copy(actionMessage = null) }
    }

    fun clear() {
        _uiState.value = StudentManagementUiState()
    }

    fun saveStudent(
        regNo: String,
        rollNo: String,
        name: String,
        programme: String,
        semester: String,
        batch: String,
        mobile: String,
        email: String,
        admissionDate: String,
        status: StudentStatus,
        session: UserSession
    ) {
        val mode = _uiState.value.editorMode ?: return
        val canSave = when (mode) {
            is StudentEditorMode.Create -> session.canAddStudents
            is StudentEditorMode.Edit -> session.canEditStudents
        }
        if (!canSave) {
            _uiState.update {
                it.copy(mutationError = "Access denied: Your account does not have permission to save student records.")
            }
            return
        }
        val cleanRegNo = regNo.trim()
        val cleanName = name.trim()
        val cleanEmail = email.trim()
        val cleanDate = admissionDate.trim()

        if (cleanRegNo.isEmpty()) {
            _uiState.update { it.copy(mutationError = "Registration Number is required.") }
            return
        }
        if (cleanName.isEmpty()) {
            _uiState.update { it.copy(mutationError = "Student Name is required.") }
            return
        }
        if (cleanEmail.isNotEmpty() && !EMAIL_REGEX.matches(cleanEmail)) {
            _uiState.update { it.copy(mutationError = "Please enter a valid email address.") }
            return
        }
        if (cleanDate.isNotEmpty() && StudentRecord.toValidDateOrNull(cleanDate) == null) {
            _uiState.update {
                it.copy(mutationError = "Admission Date must be in YYYY-MM-DD format (e.g. 2026-08-01).")
            }
            return
        }

        val targetCategory = when (mode) {
            is StudentEditorMode.Create -> mode.category
            is StudentEditorMode.Edit -> mode.student.type
        }
        val baseExisting = (mode as? StudentEditorMode.Edit)?.student

        val record = StudentRecord(
            regNo = baseExisting?.regNo ?: cleanRegNo,
            rollNo = rollNo.trim(),
            name = cleanName,
            type = targetCategory,
            programme = programme.trim(),
            semester = semester.trim(),
            batch = batch.trim(),
            mobile = mobile.trim(),
            email = cleanEmail,
            admissionDate = cleanDate,
            status = status,
            nocIssued = baseExisting?.nocIssued ?: "no",
            nocNumber = baseExisting?.nocNumber.orEmpty(),
            nocIssueDate = baseExisting?.nocIssueDate.orEmpty(),
            rawProfileData = baseExisting?.rawProfileData ?: kotlinx.serialization.json.JsonObject(emptyMap())
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, mutationError = null) }
            val result = when (mode) {
                is StudentEditorMode.Create -> repository.createStudent(record, session)
                is StudentEditorMode.Edit -> repository.updateStudent(record, session)
            }

            when (result) {
                is StudentMutationResult.Success -> {
                    val saved = result.student
                    _uiState.update { state ->
                        val updatedList = when (mode) {
                            is StudentEditorMode.Create -> (state.allStudents + saved)
                                .sortedBy { it.regNo.lowercase() }
                            is StudentEditorMode.Edit -> state.allStudents.map {
                                if (it.regNo == saved.regNo) saved else it
                            }
                        }
                        state.copy(
                            allStudents = updatedList,
                            isMutating = false,
                            editorMode = null,
                            mutationError = null,
                            selectedStudent = if (mode is StudentEditorMode.Edit) saved else state.selectedStudent,
                            actionMessage = if (mode is StudentEditorMode.Create) {
                                "${saved.name} (${saved.regNo}) added."
                            } else {
                                "${saved.name} (${saved.regNo}) updated."
                            }
                        ).recompute()
                    }
                    onStudentsChanged()
                }
                is StudentMutationResult.Unauthorized -> {
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            isUnauthorized = true,
                            mutationError = result.message
                        )
                    }
                }
                is StudentMutationResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            mutationError = result.message
                        )
                    }
                }
            }
        }
    }

    fun updateStudentStatus(student: StudentRecord, newStatus: StudentStatus, session: UserSession) {
        if (!session.canEditStudents || student.status == newStatus) return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, mutationError = null) }
            when (val result = repository.updateStudentStatus(student, newStatus, session)) {
                is StudentMutationResult.Success -> {
                    val updated = result.student
                    _uiState.update { state ->
                        state.copy(
                            allStudents = state.allStudents.map {
                                if (it.regNo == updated.regNo) updated else it
                            },
                            selectedStudent = if (state.selectedStudent?.regNo == updated.regNo) updated else state.selectedStudent,
                            isMutating = false,
                            actionMessage = "${updated.name} marked as ${newStatus.displayLabel}."
                        ).recompute()
                    }
                    onStudentsChanged()
                }
                is StudentMutationResult.Unauthorized -> {
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            isUnauthorized = true,
                            mutationError = result.message
                        )
                    }
                }
                is StudentMutationResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            mutationError = result.message
                        )
                    }
                }
            }
        }
    }

    fun confirmDeleteStudent(session: UserSession) {
        val target = _uiState.value.pendingDeleteStudent ?: return
        if (!session.canDeleteStudents) return

        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, mutationError = null) }
            when (val result = repository.deleteStudent(target.regNo, target.type, session)) {
                is StudentDeleteResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            allStudents = state.allStudents.filterNot { it.regNo == target.regNo },
                            pendingDeleteStudent = null,
                            selectedStudent = if (state.selectedStudent?.regNo == target.regNo) null else state.selectedStudent,
                            isMutating = false,
                            actionMessage = "Deleted student ${target.name} (${target.regNo})."
                        ).recompute()
                    }
                    onStudentsChanged()
                }
                is StudentDeleteResult.Unauthorized -> {
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            pendingDeleteStudent = null,
                            isUnauthorized = true,
                            errorMessage = result.message
                        )
                    }
                }
                is StudentDeleteResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            pendingDeleteStudent = null,
                            actionMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun importFromExcel(fileName: String, bytes: ByteArray, category: StudentCategory, session: UserSession) {
        if (!session.canImportStudents) {
            _uiState.update { it.copy(actionMessage = "Access denied: Your account does not have permission to import student Excel files.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            val parsed = runCatching { VaultExcelEngine.parseStudents(bytes, fileName, category) }
            if (parsed.isFailure) {
                _uiState.update {
                    it.copy(
                        isMutating = false,
                        actionMessage = parsed.exceptionOrNull()?.message ?: "Invalid student Excel spreadsheet."
                    )
                }
                return@launch
            }
            val rows = parsed.getOrThrow()
            var created = 0
            var updated = 0
            var failed = 0
            val existingByReg = _uiState.value.allStudents.associateBy { it.regNo.trim().lowercase() }
            rows.forEach { row ->
                val existing = existingByReg[row.regNo.trim().lowercase()]
                val res = if (existing == null) {
                    repository.createStudent(row, session)
                } else {
                    repository.updateStudent(
                        existing.copy(
                            name = row.name,
                            rollNo = row.rollNo.ifBlank { existing.rollNo },
                            programme = row.programme.ifBlank { existing.programme },
                            semester = row.semester.ifBlank { existing.semester },
                            batch = row.batch.ifBlank { existing.batch },
                            mobile = row.mobile.ifBlank { existing.mobile },
                            email = row.email.ifBlank { existing.email },
                            admissionDate = row.admissionDate.ifBlank { existing.admissionDate }
                        ),
                        session
                    )
                }
                when (res) {
                    is StudentMutationResult.Success -> if (existing == null) created++ else updated++
                    is StudentMutationResult.Unauthorized -> {
                        _uiState.update { it.copy(isMutating = false, isUnauthorized = true, actionMessage = res.message) }
                        return@launch
                    }
                    is StudentMutationResult.Error -> failed++
                }
            }
            loadStudents(category, session, isRefresh = true)
            onStudentsChanged()
            _uiState.update {
                it.copy(
                    isMutating = false,
                    actionMessage = "Excel import finished: $created created, $updated updated, $failed skipped."
                )
            }
        }
    }

    private fun StudentManagementUiState.recompute(): StudentManagementUiState {
        val filtered = StudentListProcessor.filterStudents(allStudents, filterCriteria)
        val paged = StudentListProcessor.paginate(filtered, currentPage, pageSize)
        return copy(
            currentPage = paged.currentPage,
            pagedStudents = paged,
            availableProgrammes = StudentListProcessor.distinctProgrammes(allStudents),
            availableSemesters = StudentListProcessor.distinctSemesters(allStudents),
            availableBatches = StudentListProcessor.distinctBatches(allStudents)
        )
    }

    companion object {
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

        fun provideFactory(onStudentsChanged: () -> Unit = {}): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return StudentManagementViewModel(
                        repository = SupabaseStudentRepository(),
                        onStudentsChanged = onStudentsChanged
                    ) as T
                }
            }
    }
}
