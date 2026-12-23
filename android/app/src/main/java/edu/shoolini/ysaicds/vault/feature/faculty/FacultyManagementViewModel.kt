package edu.shoolini.ysaicds.vault.feature.faculty

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import edu.shoolini.ysaicds.vault.core.model.AssignmentType
import edu.shoolini.ysaicds.vault.core.model.DirectoryStatus
import edu.shoolini.ysaicds.vault.core.model.FacultyRecord
import edu.shoolini.ysaicds.vault.core.model.FacultyStaffProcessor
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.core.util.VaultExcelEngine
import edu.shoolini.ysaicds.vault.data.repository.AssignmentMutationResult
import edu.shoolini.ysaicds.vault.data.repository.DirectoryBytesResult
import edu.shoolini.ysaicds.vault.data.repository.DirectoryDeleteResult
import edu.shoolini.ysaicds.vault.data.repository.FacultyLoadResult
import edu.shoolini.ysaicds.vault.data.repository.FacultyMutationResult
import edu.shoolini.ysaicds.vault.data.repository.FacultyStaffRepository
import edu.shoolini.ysaicds.vault.data.repository.SupabaseFacultyStaffRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinates Faculty Directory listing, seniority sorting, search/filtering,
 * photo caching, Faculty-Student Mapping (`faculty_student_assignments`),
 * Faculty-wise PhD Scholar count, and RBAC-gated CRUD.
 */
class FacultyManagementViewModel(
    private val repository: FacultyStaffRepository = SupabaseFacultyStaffRepository(),
    private val onDirectoryChanged: () -> Unit = {}
) : ViewModel() {

    private val _uiState = MutableStateFlow(FacultyManagementUiState())
    val uiState: StateFlow<FacultyManagementUiState> = _uiState.asStateFlow()

    fun ensureLoaded(session: UserSession) {
        val current = _uiState.value
        if (current.loadedForUserId == session.userId && !current.isLoading) {
            return
        }
        loadFaculty(session, isRefresh = false)
    }

    fun refresh(session: UserSession) {
        loadFaculty(session, isRefresh = true)
    }

    fun loadFaculty(session: UserSession, isRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = !isRefresh && it.allFaculty.isEmpty(),
                    isRefreshing = isRefresh,
                    errorMessage = null,
                    isNetworkError = false,
                    isUnauthorized = false
                )
            }
            when (val result = repository.loadFacultyData(session)) {
                is FacultyLoadResult.Success -> {
                    _uiState.update {
                        it.copy(
                            allFaculty = result.faculty,
                            allAssignments = result.assignments,
                            students = result.students,
                            isFacultyScoped = result.isFacultyScoped,
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = null,
                            isNetworkError = false,
                            isUnauthorized = false,
                            loadedForUserId = session.userId
                        ).recompute()
                    }
                    prefetchMissingPhotos(result.faculty)
                }
                is FacultyLoadResult.Unauthorized -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            isUnauthorized = true,
                            errorMessage = result.message
                        )
                    }
                }
                is FacultyLoadResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            isNetworkError = result.isNetwork,
                            errorMessage = result.message,
                            loadedForUserId = session.userId
                        )
                    }
                }
            }
        }
    }

    private fun prefetchMissingPhotos(faculty: List<FacultyRecord>) {
        val refs = faculty.map { it.photo.trim() }
            .filter { it.isNotEmpty() && !_uiState.value.photoCache.containsKey(it) }
            .distinct()
        if (refs.isEmpty()) return

        refs.forEach { photoRef ->
            viewModelScope.launch {
                val res = repository.downloadStorageBytes("photo.jpg", photoRef)
                if (res is DirectoryBytesResult.Success && res.bytes.isNotEmpty()) {
                    _uiState.update { state ->
                        state.copy(photoCache = state.photoCache + (photoRef to res.bytes))
                    }
                }
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update {
            it.copy(filterCriteria = it.filterCriteria.copy(searchQuery = query)).recompute()
        }
    }

    fun onDesignationFilterChanged(designation: String) {
        _uiState.update {
            it.copy(filterCriteria = it.filterCriteria.copy(designationFilter = designation)).recompute()
        }
    }

    fun onDepartmentFilterChanged(department: String) {
        _uiState.update {
            it.copy(filterCriteria = it.filterCriteria.copy(departmentFilter = department)).recompute()
        }
    }

    fun onFacultyTypeFilterChanged(facultyType: String) {
        _uiState.update {
            it.copy(filterCriteria = it.filterCriteria.copy(facultyTypeFilter = facultyType)).recompute()
        }
    }

    fun onStatusFilterChanged(status: DirectoryStatus?) {
        _uiState.update {
            it.copy(filterCriteria = it.filterCriteria.copy(statusFilter = status)).recompute()
        }
    }

    fun clearFilters() {
        _uiState.update {
            it.copy(filterCriteria = edu.shoolini.ysaicds.vault.core.model.FacultyFilterCriteria()).recompute()
        }
    }

    fun openFacultyDetail(faculty: FacultyRecord, initialTab: FacultyDetailTab = FacultyDetailTab.PROFILE) {
        _uiState.update {
            it.copy(
                selectedFaculty = faculty,
                selectedDetailTab = initialTab,
                mutationError = null
            )
        }
    }

    fun selectDetailTab(tab: FacultyDetailTab) {
        _uiState.update { it.copy(selectedDetailTab = tab) }
    }

    fun closeFacultyDetail() {
        _uiState.update { it.copy(selectedFaculty = null) }
    }

    fun openAddFaculty(session: UserSession) {
        if (!session.canAddFaculty) return
        _uiState.update {
            it.copy(editorMode = FacultyEditorMode.Create, mutationError = null)
        }
    }

    fun openEditFaculty(faculty: FacultyRecord, session: UserSession) {
        if (!session.canEditFaculty) return
        _uiState.update {
            it.copy(editorMode = FacultyEditorMode.Edit(faculty), mutationError = null)
        }
    }

    fun closeEditor() {
        _uiState.update { it.copy(editorMode = null, mutationError = null) }
    }

    fun saveFaculty(
        facultyId: String,
        name: String,
        facultyType: String,
        department: String,
        designation: String,
        qualification: String,
        specialization: String,
        email: String,
        mobile: String,
        officeDetails: String,
        joiningDate: String,
        tNo: String,
        srNo: String,
        status: DirectoryStatus,
        photoFileName: String?,
        photoBytes: ByteArray?,
        session: UserSession,
        seniorityOrder: Int? = null
    ) {
        val mode = _uiState.value.editorMode ?: return
        val allowed = if (mode is FacultyEditorMode.Create) session.canAddFaculty else session.canEditFaculty
        if (!allowed) {
            _uiState.update { it.copy(mutationError = "Access denied: Your account does not have permission to modify faculty records.") }
            return
        }
        val cleanId = facultyId.trim()
        val cleanName = name.trim()
        if (cleanId.isEmpty() || cleanName.isEmpty() || designation.trim().isEmpty()) {
            _uiState.update { it.copy(mutationError = "Faculty ID, Full Name, and Designation are required.") }
            return
        }
        val base = when (mode) {
            is FacultyEditorMode.Create -> FacultyRecord(
                facultyId = cleanId,
                name = cleanName
            )
            is FacultyEditorMode.Edit -> mode.existing
        }

        val resolvedSeniorityOrder = when (mode) {
            is FacultyEditorMode.Create -> seniorityOrder?.takeIf { it > 0 }
                ?: ((_uiState.value.allFaculty
                    .mapNotNull {
                        FacultyStaffProcessor.effectiveSeniorityRank(it).takeIf { rank -> rank < Int.MAX_VALUE }
                    }
                    .maxOrNull() ?: 0) + 1)
            is FacultyEditorMode.Edit -> seniorityOrder?.takeIf { it > 0 } ?: mode.existing.seniorityOrder
        }

        val target = base.copy(
            facultyId = base.facultyId,
            tNo = tNo.trim(),
            srNo = srNo.trim(),
            name = cleanName,
            facultyType = facultyType.trim().ifEmpty { "CSE" },
            department = department.trim().ifEmpty { facultyType.trim().ifEmpty { "CSE" } },
            designation = designation.trim(),
            qualification = qualification.trim(),
            specialization = specialization.trim(),
            officeDetails = officeDetails.trim(),
            email = email.trim(),
            mobile = mobile.trim(),
            joiningDate = joiningDate.trim(),
            status = status,
            seniorityOrder = resolvedSeniorityOrder
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, mutationError = null) }
            val res = when (mode) {
                is FacultyEditorMode.Create -> repository.createFaculty(target, photoFileName, photoBytes, session)
                is FacultyEditorMode.Edit -> repository.updateFaculty(target, photoFileName, photoBytes, session)
            }
            when (res) {
                is FacultyMutationResult.Success -> {
                    val updatedList = FacultyStaffProcessor.sortFacultyBySeniority(
                        when (mode) {
                            is FacultyEditorMode.Create -> _uiState.value.allFaculty + res.faculty
                            is FacultyEditorMode.Edit -> _uiState.value.allFaculty.map {
                                if (it.facultyId == res.faculty.facultyId) res.faculty else it
                            }
                        }
                    )
                    val nextPhotos = if (photoBytes != null && res.faculty.photo.isNotBlank()) {
                        _uiState.value.photoCache + (res.faculty.photo to photoBytes)
                    } else {
                        _uiState.value.photoCache
                    }
                    _uiState.update {
                        it.copy(
                            allFaculty = updatedList,
                            photoCache = nextPhotos,
                            editorMode = null,
                            isMutating = false,
                            mutationError = null,
                            actionMessage = if (mode is FacultyEditorMode.Create) {
                                "Added faculty ${res.faculty.name} (${res.faculty.facultyId})."
                            } else {
                                "Updated ${res.faculty.name}."
                            }
                        ).recompute()
                    }
                    onDirectoryChanged()
                }
                is FacultyMutationResult.Unauthorized -> {
                    _uiState.update { it.copy(isMutating = false, isUnauthorized = true, mutationError = res.message) }
                }
                is FacultyMutationResult.Error -> {
                    _uiState.update { it.copy(isMutating = false, mutationError = res.message) }
                }
            }
        }
    }

    fun updateFacultyStatus(faculty: FacultyRecord, newStatus: DirectoryStatus, session: UserSession) {
        if (!session.canEditFaculty) {
            _uiState.update { it.copy(actionMessage = "Access denied: Read-only permissions cannot update status.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            when (val res = repository.updateFacultyStatus(faculty, newStatus, session)) {
                is FacultyMutationResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            allFaculty = state.allFaculty.map {
                                if (it.facultyId == res.faculty.facultyId) res.faculty else it
                            },
                            isMutating = false,
                            actionMessage = "${res.faculty.name} marked as ${newStatus.displayLabel}."
                        ).recompute()
                    }
                }
                is FacultyMutationResult.Unauthorized -> {
                    _uiState.update { it.copy(isMutating = false, isUnauthorized = true, actionMessage = res.message) }
                }
                is FacultyMutationResult.Error -> {
                    _uiState.update { it.copy(isMutating = false, actionMessage = res.message) }
                }
            }
        }
    }

    fun openAssignStudentDialog(faculty: FacultyRecord, session: UserSession) {
        if (!session.canEditFaculty) return
        _uiState.update { it.copy(showAssignmentDialogFor = faculty, mutationError = null) }
    }

    fun closeAssignStudentDialog() {
        _uiState.update { it.copy(showAssignmentDialogFor = null, mutationError = null) }
    }

    fun saveAssignment(
        studentRegNo: String,
        faculty: FacultyRecord,
        assignmentType: AssignmentType,
        facultyEmailOverride: String,
        notes: String,
        session: UserSession
    ) {
        if (!session.canEditFaculty) {
            _uiState.update { it.copy(mutationError = "Access denied: Only administrators can map students.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, mutationError = null) }
            when (
                val res = repository.saveFacultyStudentAssignment(
                    studentRegNo = studentRegNo,
                    faculty = faculty,
                    assignmentType = assignmentType,
                    facultyEmailOverride = facultyEmailOverride,
                    notes = notes,
                    session = session
                )
            ) {
                is AssignmentMutationResult.Success -> {
                    _uiState.update { state ->
                        val nextAssignments = (state.allAssignments.filterNot { it.id == res.assignment.id } + res.assignment)
                        state.copy(
                            allAssignments = nextAssignments,
                            showAssignmentDialogFor = null,
                            isMutating = false,
                            actionMessage = "Assigned ${res.assignment.studentRegNo} (${assignmentType.displayLabel})."
                        ).recompute()
                    }
                    onDirectoryChanged()
                }
                is AssignmentMutationResult.Unauthorized -> {
                    _uiState.update { it.copy(isMutating = false, isUnauthorized = true, mutationError = res.message) }
                }
                is AssignmentMutationResult.Error -> {
                    _uiState.update { it.copy(isMutating = false, mutationError = res.message) }
                }
            }
        }
    }

    fun requestDeleteAssignment(assignment: edu.shoolini.ysaicds.vault.core.model.FacultyStudentAssignmentRecord, session: UserSession) {
        if (!session.canEditFaculty) return
        _uiState.update { it.copy(pendingDeleteAssignment = assignment) }
    }

    fun cancelDeleteAssignment() {
        _uiState.update { it.copy(pendingDeleteAssignment = null) }
    }

    fun confirmDeleteAssignment(session: UserSession) {
        val target = _uiState.value.pendingDeleteAssignment ?: return
        if (!session.canEditFaculty) return
        val facName = _uiState.value.selectedFaculty?.name ?: target.facultyId
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            when (val res = repository.deleteFacultyStudentAssignment(target.id, facName, session)) {
                is DirectoryDeleteResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            allAssignments = state.allAssignments.filterNot { it.id == target.id },
                            pendingDeleteAssignment = null,
                            isMutating = false,
                            actionMessage = "Removed assignment for ${target.studentRegNo}."
                        ).recompute()
                    }
                    onDirectoryChanged()
                }
                is DirectoryDeleteResult.Unauthorized -> {
                    _uiState.update { it.copy(isMutating = false, isUnauthorized = true, pendingDeleteAssignment = null, actionMessage = res.message) }
                }
                is DirectoryDeleteResult.Error -> {
                    _uiState.update { it.copy(isMutating = false, pendingDeleteAssignment = null, actionMessage = res.message) }
                }
            }
        }
    }

    fun uploadFacultyDocument(
        faculty: FacultyRecord,
        displayName: String,
        fileName: String,
        fileBytes: ByteArray,
        session: UserSession
    ) {
        if (!session.canUploadFacultyDocs && !session.canEditFaculty) {
            _uiState.update { it.copy(actionMessage = "Access denied: Your account does not have permission to upload faculty credentials.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            when (val res = repository.uploadFacultyDocument(faculty, displayName, fileName, fileBytes, session)) {
                is FacultyMutationResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            allFaculty = state.allFaculty.map {
                                if (it.facultyId == res.faculty.facultyId) res.faculty else it
                            },
                            isMutating = false,
                            actionMessage = "Uploaded $displayName to ${res.faculty.name}'s portfolio."
                        ).recompute()
                    }
                }
                is FacultyMutationResult.Unauthorized -> {
                    _uiState.update { it.copy(isMutating = false, isUnauthorized = true, actionMessage = res.message) }
                }
                is FacultyMutationResult.Error -> {
                    _uiState.update { it.copy(isMutating = false, actionMessage = res.message) }
                }
            }
        }
    }

    fun importFromExcel(fileName: String, bytes: ByteArray, session: UserSession) {
        if (!session.canImportFaculty) {
            _uiState.update { it.copy(actionMessage = "Access denied: Your account does not have permission to import Faculty spreadsheets.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            val parsed = runCatching { VaultExcelEngine.parseFaculty(bytes, fileName) }
            if (parsed.isFailure) {
                _uiState.update {
                    it.copy(
                        isMutating = false,
                        actionMessage = parsed.exceptionOrNull()?.message ?: "Invalid Faculty Excel format."
                    )
                }
                return@launch
            }
            val rows = parsed.getOrThrow()
            var created = 0
            var updated = 0
            var failed = 0
            val existingById = _uiState.value.allFaculty.associateBy { it.facultyId.trim().lowercase() }
            rows.forEach { row ->
                val existing = existingById[row.facultyId.trim().lowercase()]
                val res = if (existing == null) {
                    repository.createFaculty(row, null, null, session)
                } else {
                    repository.updateFaculty(
                        existing.copy(
                            name = row.name,
                            tNo = row.tNo.ifBlank { existing.tNo },
                            srNo = row.srNo.ifBlank { existing.srNo },
                            designation = row.designation.ifBlank { existing.designation },
                            qualification = row.qualification.ifBlank { existing.qualification },
                            specialization = row.specialization.ifBlank { existing.specialization },
                            facultyType = row.facultyType.ifBlank { existing.facultyType },
                            department = row.department.ifBlank { existing.department },
                            mobile = row.mobile.ifBlank { existing.mobile },
                            email = row.email.ifBlank { existing.email },
                            joiningDate = row.joiningDate.ifBlank { existing.joiningDate },
                            seniorityOrder = row.seniorityOrder ?: existing.seniorityOrder
                        ),
                        null,
                        null,
                        session
                    )
                }
                when (res) {
                    is FacultyMutationResult.Success -> if (existing == null) created++ else updated++
                    is FacultyMutationResult.Unauthorized -> {
                        _uiState.update { it.copy(isMutating = false, isUnauthorized = true, actionMessage = res.message) }
                        return@launch
                    }
                    is FacultyMutationResult.Error -> failed++
                }
            }
            loadFaculty(session, isRefresh = true)
            onDirectoryChanged()
            _uiState.update {
                it.copy(
                    isMutating = false,
                    actionMessage = "Faculty import finished: $created created, $updated updated, $failed skipped."
                )
            }
        }
    }

    fun openDocument(fileName: String, fileRefOrBase64: String, session: UserSession? = null) {
        if (session != null && !session.canDownloadFacultyDocs) {
            _uiState.update { it.copy(actionMessage = "Access denied: Your account does not have permission to download faculty documents.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isOpeningFile = true) }
            when (val res = repository.downloadStorageBytes(fileName, fileRefOrBase64)) {
                is DirectoryBytesResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isOpeningFile = false,
                            openedFile = OpenedDirectoryFile(res.fileName, res.bytes)
                        )
                    }
                }
                is DirectoryBytesResult.Unauthorized -> {
                    _uiState.update { it.copy(isOpeningFile = false, isUnauthorized = true, actionMessage = res.message) }
                }
                is DirectoryBytesResult.Error -> {
                    _uiState.update { it.copy(isOpeningFile = false, actionMessage = res.message) }
                }
            }
        }
    }

    fun consumeOpenedFile() {
        _uiState.update { it.copy(openedFile = null) }
    }

    fun requestDeleteFaculty(faculty: FacultyRecord, session: UserSession) {
        if (!session.canDeleteFaculty) return
        _uiState.update { it.copy(pendingDeleteFaculty = faculty) }
    }

    fun cancelDeleteFaculty() {
        _uiState.update { it.copy(pendingDeleteFaculty = null) }
    }

    fun confirmDeleteFaculty(session: UserSession) {
        val target = _uiState.value.pendingDeleteFaculty ?: return
        if (!session.canDeleteFaculty) return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            when (val res = repository.deleteFaculty(target.facultyId, session)) {
                is DirectoryDeleteResult.Success -> {
                    _uiState.update { state ->
                        val nextSelected = if (state.selectedFaculty?.facultyId == target.facultyId) null else state.selectedFaculty
                        state.copy(
                            allFaculty = state.allFaculty.filterNot { it.facultyId == target.facultyId },
                            selectedFaculty = nextSelected,
                            pendingDeleteFaculty = null,
                            isMutating = false,
                            actionMessage = "Deleted faculty profile ${target.name} (${target.facultyId})."
                        ).recompute()
                    }
                    onDirectoryChanged()
                }
                is DirectoryDeleteResult.Unauthorized -> {
                    _uiState.update { it.copy(isMutating = false, isUnauthorized = true, pendingDeleteFaculty = null, actionMessage = res.message) }
                }
                is DirectoryDeleteResult.Error -> {
                    _uiState.update { it.copy(isMutating = false, pendingDeleteFaculty = null, actionMessage = res.message) }
                }
            }
        }
    }

    fun clearActionMessage() {
        _uiState.update { it.copy(actionMessage = null) }
    }

    fun clear() {
        _uiState.value = FacultyManagementUiState()
    }

    companion object {
        fun provideFactory(
            repository: FacultyStaffRepository = SupabaseFacultyStaffRepository(),
            onDirectoryChanged: () -> Unit = {}
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return FacultyManagementViewModel(
                    repository = repository,
                    onDirectoryChanged = onDirectoryChanged
                ) as T
            }
        }
    }
}
