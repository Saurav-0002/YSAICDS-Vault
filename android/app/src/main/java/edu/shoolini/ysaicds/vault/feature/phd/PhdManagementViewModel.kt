package edu.shoolini.ysaicds.vault.feature.phd

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import edu.shoolini.ysaicds.vault.core.model.PhdDetailTab
import edu.shoolini.ysaicds.vault.core.model.PhdFilterCriteria
import edu.shoolini.ysaicds.vault.core.model.PhdListTab
import edu.shoolini.ysaicds.vault.core.model.PhdScholarProcessor
import edu.shoolini.ysaicds.vault.core.model.PhdScholarRecord
import edu.shoolini.ysaicds.vault.core.model.PhdScholarStatus
import edu.shoolini.ysaicds.vault.core.model.PhdVaultCategory
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.core.util.VaultExcelEngine
import edu.shoolini.ysaicds.vault.data.repository.PhdDeleteResult
import edu.shoolini.ysaicds.vault.data.repository.PhdDocumentBytesResult
import edu.shoolini.ysaicds.vault.data.repository.PhdListResult
import edu.shoolini.ysaicds.vault.data.repository.PhdMutationResult
import edu.shoolini.ysaicds.vault.data.repository.PhdRepository
import edu.shoolini.ysaicds.vault.data.repository.SupabasePhdRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinates seniority-sorted PhD Scholar management, Present/Past filtering, Faculty-wise counts,
 * semester-wise marks/progress reports, and 15-category Vault Storage integration.
 */
class PhdManagementViewModel(
    private val repository: PhdRepository = SupabasePhdRepository(),
    private val onScholarsChanged: () -> Unit = {}
) : ViewModel() {

    private val _uiState = MutableStateFlow(PhdManagementUiState())
    val uiState: StateFlow<PhdManagementUiState> = _uiState.asStateFlow()

    fun ensureLoaded(session: UserSession) {
        val current = _uiState.value
        if (current.loadedForUserId == session.userId && !current.isLoading) {
            return
        }
        loadScholars(session, isRefresh = false)
    }

    fun refresh(session: UserSession) {
        loadScholars(session, isRefresh = true)
    }

    fun loadScholars(session: UserSession, isRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = !isRefresh && it.allScholars.isEmpty(),
                    isRefreshing = isRefresh,
                    errorMessage = null,
                    isNetworkError = false,
                    isUnauthorized = false
                )
            }

            when (val result = repository.getPhdScholars(session)) {
                is PhdListResult.Success -> {
                    _uiState.update { state ->
                        val refreshedSelected = state.selectedScholar?.let { sel ->
                            result.scholars.firstOrNull { it.regNo == sel.regNo }
                        }
                        state.copy(
                            allScholars = result.scholars,
                            facultyOptions = result.facultyOptions,
                            selectedScholar = refreshedSelected,
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = null,
                            isNetworkError = false,
                            isUnauthorized = false,
                            loadedForUserId = session.userId
                        ).recompute()
                    }
                }
                is PhdListResult.Unauthorized -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = result.message,
                            isUnauthorized = true
                        )
                    }
                }
                is PhdListResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = result.message,
                            isNetworkError = result.isNetwork,
                            loadedForUserId = session.userId
                        )
                    }
                }
            }
        }
    }

    fun onTabSelected(tab: PhdListTab) {
        _uiState.update {
            it.copy(filterCriteria = it.filterCriteria.copy(activeTab = tab)).recompute()
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update {
            it.copy(filterCriteria = it.filterCriteria.copy(searchQuery = query)).recompute()
        }
    }

    fun onSupervisorFilterToggled(facultyName: String) {
        _uiState.update { state ->
            val currentSup = state.filterCriteria.supervisorFilter
            val next = if (currentSup.equals(facultyName, ignoreCase = true)) "" else facultyName
            state.copy(filterCriteria = state.filterCriteria.copy(supervisorFilter = next)).recompute()
        }
    }

    fun onPastStatusFilterChanged(status: PhdScholarStatus?) {
        _uiState.update {
            it.copy(filterCriteria = it.filterCriteria.copy(pastStatusFilter = status)).recompute()
        }
    }

    fun onAdmissionYearFilterChanged(year: String) {
        _uiState.update {
            it.copy(filterCriteria = it.filterCriteria.copy(admissionYearFilter = year)).recompute()
        }
    }

    fun onExitYearFilterChanged(year: String) {
        _uiState.update {
            it.copy(filterCriteria = it.filterCriteria.copy(exitYearFilter = year)).recompute()
        }
    }

    fun clearFilters() {
        _uiState.update { state ->
            state.copy(
                filterCriteria = PhdFilterCriteria(activeTab = state.filterCriteria.activeTab)
            ).recompute()
        }
    }

    fun toggleFacultyBreakdown() {
        _uiState.update { it.copy(showFacultyBreakdown = !it.showFacultyBreakdown) }
    }

    fun openScholarDetail(scholar: PhdScholarRecord, initialTab: PhdDetailTab = PhdDetailTab.PROFILE) {
        _uiState.update {
            it.copy(
                selectedScholar = scholar,
                selectedDetailTab = initialTab,
                mutationError = null
            )
        }
    }

    fun openScholarByRegNo(regNo: String, session: UserSession) {
        val existing = _uiState.value.allScholars.firstOrNull {
            it.regNo.trim().equals(regNo.trim(), ignoreCase = true)
        }
        if (existing != null) {
            openScholarDetail(existing)
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = it.allScholars.isEmpty(), errorMessage = null) }
            when (val result = repository.getPhdScholars(session)) {
                is PhdListResult.Success -> {
                    val match = result.scholars.firstOrNull {
                        it.regNo.trim().equals(regNo.trim(), ignoreCase = true)
                    }
                    _uiState.update {
                        it.copy(
                            allScholars = result.scholars,
                            facultyOptions = result.facultyOptions,
                            selectedScholar = match,
                            isLoading = false,
                            isRefreshing = false,
                            loadedForUserId = session.userId
                        ).recompute()
                    }
                }
                is PhdListResult.Unauthorized -> {
                    _uiState.update { it.copy(isLoading = false, isUnauthorized = true, errorMessage = result.message) }
                }
                is PhdListResult.Error -> {
                    _uiState.update { it.copy(isLoading = false, isNetworkError = result.isNetwork, errorMessage = result.message) }
                }
            }
        }
    }

    fun selectDetailTab(tab: PhdDetailTab) {
        _uiState.update { it.copy(selectedDetailTab = tab) }
    }

    fun closeScholarDetail() {
        _uiState.update { it.copy(selectedScholar = null, mutationError = null) }
    }

    fun openAddScholar(session: UserSession) {
        if (!session.canAddPhd) return
        _uiState.update { it.copy(editorMode = PhdEditorMode.Create, mutationError = null) }
    }

    fun openEditScholar(scholar: PhdScholarRecord, session: UserSession) {
        if (!session.canEditPhd) return
        _uiState.update { it.copy(editorMode = PhdEditorMode.Edit(scholar), mutationError = null) }
    }

    fun closeEditor() {
        _uiState.update { it.copy(editorMode = null, mutationError = null) }
    }

    fun requestArchiveScholar(scholar: PhdScholarRecord, session: UserSession) {
        if (!session.canDeletePhd) return
        _uiState.update { it.copy(pendingArchiveScholar = scholar, mutationError = null) }
    }

    fun cancelArchiveScholar() {
        _uiState.update { it.copy(pendingArchiveScholar = null) }
    }

    fun requestDeleteScholar(scholar: PhdScholarRecord, session: UserSession) {
        if (!session.canDeletePhd) return
        _uiState.update { it.copy(pendingDeleteScholar = scholar, mutationError = null) }
    }

    fun cancelDeleteScholar() {
        _uiState.update { it.copy(pendingDeleteScholar = null) }
    }

    fun consumeOpenedDocument() {
        _uiState.update { it.copy(openedDocument = null) }
    }

    fun clearActionMessage() {
        _uiState.update { it.copy(actionMessage = null) }
    }

    fun clear() {
        _uiState.value = PhdManagementUiState()
    }

    fun saveScholar(
        regNo: String,
        name: String,
        email: String,
        mobile: String,
        specialization: String,
        courseName: String,
        designation: String,
        phdType: String,
        supervisor: String,
        coSupervisor: String,
        admissionYear: String,
        exitYear: String,
        status: PhdScholarStatus,
        session: UserSession
    ) {
        val mode = _uiState.value.editorMode ?: return
        val allowed = if (mode is PhdEditorMode.Create) session.canAddPhd else session.canEditPhd
        if (!allowed) {
            _uiState.update {
                it.copy(mutationError = "Access denied: Your account does not have permission to modify PhD scholar records.")
            }
            return
        }

        val cleanReg = regNo.trim()
        val cleanName = name.trim()
        val cleanEmail = email.trim()

        if (cleanReg.isEmpty()) {
            _uiState.update { it.copy(mutationError = "Registration Number is required.") }
            return
        }
        if (cleanName.isEmpty()) {
            _uiState.update { it.copy(mutationError = "Scholar Name is required.") }
            return
        }
        if (cleanEmail.isNotEmpty() && !EMAIL_REGEX.matches(cleanEmail)) {
            _uiState.update { it.copy(mutationError = "Please enter a valid email address.") }
            return
        }

        val existing = (mode as? PhdEditorMode.Edit)?.scholar
        val record = if (existing != null) {
            existing.copy(
                name = cleanName,
                email = cleanEmail,
                mobile = mobile.trim(),
                specialization = specialization.trim(),
                courseName = courseName.trim(),
                designation = designation.trim(),
                phdType = phdType.trim(),
                supervisor = supervisor.trim(),
                coSupervisor = coSupervisor.trim(),
                admissionYear = admissionYear.trim(),
                exitYear = if (status.isPresent) "" else exitYear.trim(),
                status = status
            )
        } else {
            PhdScholarRecord(
                regNo = cleanReg,
                name = cleanName,
                email = cleanEmail,
                mobile = mobile.trim(),
                specialization = specialization.trim(),
                courseName = courseName.trim(),
                designation = designation.trim(),
                phdType = phdType.trim().ifBlank { "Regular" },
                supervisor = supervisor.trim(),
                coSupervisor = coSupervisor.trim(),
                admissionYear = admissionYear.trim(),
                exitYear = if (status.isPresent) "" else exitYear.trim(),
                status = status
            )
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, mutationError = null) }
            val result = when (mode) {
                is PhdEditorMode.Create -> repository.createScholar(record, session)
                is PhdEditorMode.Edit -> repository.updateScholar(record, session)
            }

            when (result) {
                is PhdMutationResult.Success -> {
                    val saved = result.scholar
                    _uiState.update { state ->
                        val updatedList = when (mode) {
                            is PhdEditorMode.Create -> PhdScholarProcessor.sortBySeniority(state.allScholars + saved)
                            is PhdEditorMode.Edit -> PhdScholarProcessor.sortBySeniority(
                                state.allScholars.map { if (it.regNo == saved.regNo) saved else it }
                            )
                        }
                        state.copy(
                            allScholars = updatedList,
                            selectedScholar = if (state.selectedScholar?.regNo == saved.regNo) saved else state.selectedScholar,
                            editorMode = null,
                            isMutating = false,
                            mutationError = null,
                            actionMessage = if (mode is PhdEditorMode.Create) {
                                "Added PhD scholar ${saved.name} (${saved.regNo})."
                            } else {
                                "Updated ${saved.name} (${saved.regNo})."
                            }
                        ).recompute()
                    }
                    onScholarsChanged()
                }
                is PhdMutationResult.Unauthorized -> {
                    _uiState.update { it.copy(isMutating = false, isUnauthorized = true, mutationError = result.message) }
                }
                is PhdMutationResult.Error -> {
                    _uiState.update { it.copy(isMutating = false, mutationError = result.message) }
                }
            }
        }
    }

    fun updateScholarStatus(
        scholar: PhdScholarRecord,
        newStatus: PhdScholarStatus,
        reason: String,
        exitYear: String,
        session: UserSession
    ) {
        if (!session.canEditPhd && !session.canDeletePhd) return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, mutationError = null) }
            when (val result = repository.updateScholarStatus(scholar, newStatus, reason, exitYear, session)) {
                is PhdMutationResult.Success -> {
                    val updated = result.scholar
                    _uiState.update { state ->
                        state.copy(
                            allScholars = PhdScholarProcessor.sortBySeniority(
                                state.allScholars.map { if (it.regNo == updated.regNo) updated else it }
                            ),
                            selectedScholar = if (state.selectedScholar?.regNo == updated.regNo) updated else state.selectedScholar,
                            pendingArchiveScholar = null,
                            isMutating = false,
                            actionMessage = "${updated.name} status updated to ${newStatus.displayLabel}."
                        ).recompute()
                    }
                    onScholarsChanged()
                }
                is PhdMutationResult.Unauthorized -> {
                    _uiState.update { it.copy(isMutating = false, pendingArchiveScholar = null, isUnauthorized = true) }
                }
                is PhdMutationResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            pendingArchiveScholar = null,
                            actionMessage = result.message
                        )
                    }
                }
            }
        }
    }

    fun toggleSemesterProgress(
        scholar: PhdScholarRecord,
        semester: String,
        submitted: Boolean,
        remarks: String,
        session: UserSession
    ) {
        if (!session.canEditPhd) return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            when (val result = repository.toggleSemesterProgress(scholar, semester, submitted, remarks, session)) {
                is PhdMutationResult.Success -> {
                    val updated = result.scholar
                    _uiState.update { state ->
                        state.copy(
                            allScholars = state.allScholars.map { if (it.regNo == updated.regNo) updated else it },
                            selectedScholar = if (state.selectedScholar?.regNo == updated.regNo) updated else state.selectedScholar,
                            isMutating = false,
                            actionMessage = "Semester $semester Progress Report marked ${if (submitted) "Submitted" else "Not Submitted"}."
                        ).recompute()
                    }
                }
                is PhdMutationResult.Unauthorized -> {
                    _uiState.update { it.copy(isMutating = false, isUnauthorized = true) }
                }
                is PhdMutationResult.Error -> {
                    _uiState.update { it.copy(isMutating = false, actionMessage = result.message) }
                }
            }
        }
    }

    fun uploadVaultDocument(
        scholar: PhdScholarRecord,
        category: PhdVaultCategory,
        fileName: String,
        fileBytes: ByteArray,
        semesterNumber: Int?,
        session: UserSession
    ) {
        if (!session.canUploadPhdDocs) return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            when (val result = repository.uploadVaultDocument(scholar, category, fileName, fileBytes, semesterNumber, session)) {
                is PhdMutationResult.Success -> {
                    val updated = result.scholar
                    _uiState.update { state ->
                        state.copy(
                            allScholars = state.allScholars.map { if (it.regNo == updated.regNo) updated else it },
                            selectedScholar = if (state.selectedScholar?.regNo == updated.regNo) updated else state.selectedScholar,
                            isMutating = false,
                            actionMessage = "Uploaded $fileName to ${category.displayTitle}."
                        ).recompute()
                    }
                    onScholarsChanged()
                }
                is PhdMutationResult.Unauthorized -> {
                    _uiState.update { it.copy(isMutating = false, isUnauthorized = true) }
                }
                is PhdMutationResult.Error -> {
                    _uiState.update { it.copy(isMutating = false, actionMessage = result.message) }
                }
            }
        }
    }

    fun openDocument(fileName: String, fileRefOrBase64: String, forPrint: Boolean = false, session: UserSession? = null) {
        if (session != null) {
            if (forPrint && !session.canPrintVaultDocs) {
                _uiState.update { it.copy(actionMessage = "Access denied: Your account does not have permission to print PhD documents.") }
                return
            }
            if (!forPrint && !session.canDownloadPhdDocs) {
                _uiState.update { it.copy(actionMessage = "Access denied: Your account does not have permission to download PhD documents.") }
                return
            }
        }
        if (fileRefOrBase64.isBlank()) {
            _uiState.update { it.copy(actionMessage = "No document file attached.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isOpeningDocument = true) }
            when (val result = repository.downloadDocumentBytes(fileName, fileRefOrBase64)) {
                is PhdDocumentBytesResult.Success -> {
                    _uiState.update {
                        if (forPrint) {
                            it.copy(
                                isOpeningDocument = false,
                                printDocument = PhdOpenedDocument(result.fileName, result.bytes)
                            )
                        } else {
                            it.copy(
                                isOpeningDocument = false,
                                openedDocument = PhdOpenedDocument(result.fileName, result.bytes)
                            )
                        }
                    }
                }
                is PhdDocumentBytesResult.Unauthorized -> {
                    _uiState.update { it.copy(isOpeningDocument = false, isUnauthorized = true, actionMessage = result.message) }
                }
                is PhdDocumentBytesResult.Error -> {
                    _uiState.update { it.copy(isOpeningDocument = false, actionMessage = result.message) }
                }
            }
        }
    }

    fun consumePrintDocument() {
        _uiState.update { it.copy(printDocument = null) }
    }

    fun importFromExcel(fileName: String, bytes: ByteArray, session: UserSession) {
        if (!session.canImportStudents && !session.canAddPhd) {
            _uiState.update { it.copy(actionMessage = "Access denied: Your account does not have permission to import Excel files.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            val parsed = runCatching { VaultExcelEngine.parsePhdScholars(bytes, fileName) }
            if (parsed.isFailure) {
                _uiState.update {
                    it.copy(
                        isMutating = false,
                        actionMessage = parsed.exceptionOrNull()?.message ?: "Invalid PhD Excel format."
                    )
                }
                return@launch
            }
            val rows = parsed.getOrThrow()
            var imported = 0
            var updated = 0
            var failed = 0
            val existingByReg = _uiState.value.allScholars.associateBy { it.regNo.trim().lowercase() }
            rows.forEach { row ->
                val existing = existingByReg[row.regNo.trim().lowercase()]
                val res = if (existing == null) {
                    repository.createScholar(row, session)
                } else {
                    repository.updateScholar(
                        existing.copy(
                            name = row.name,
                            designation = row.designation.ifBlank { existing.designation },
                            specialization = row.specialization.ifBlank { existing.specialization },
                            courseName = row.courseName.ifBlank { existing.courseName },
                            phdType = row.phdType.ifBlank { existing.phdType },
                            guideAllocationDate = row.guideAllocationDate.ifBlank { existing.guideAllocationDate },
                            admissionYear = row.admissionYear.ifBlank { existing.admissionYear },
                            supervisor = row.supervisor.ifBlank { existing.supervisor },
                            coSupervisor = row.coSupervisor.ifBlank { existing.coSupervisor }
                        ),
                        session
                    )
                }
                when (res) {
                    is PhdMutationResult.Success -> if (existing == null) imported++ else updated++
                    is PhdMutationResult.Unauthorized -> {
                        _uiState.update { it.copy(isMutating = false, isUnauthorized = true, actionMessage = res.message) }
                        return@launch
                    }
                    is PhdMutationResult.Error -> failed++
                }
            }
            refresh(session)
            onScholarsChanged()
            _uiState.update {
                it.copy(
                    isMutating = false,
                    actionMessage = "Excel import finished: $imported created, $updated updated, $failed skipped."
                )
            }
        }
    }

    fun confirmDeleteScholar(session: UserSession) {
        val target = _uiState.value.pendingDeleteScholar ?: return
        if (!session.canDeletePhd) return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            when (val result = repository.deleteScholar(target.regNo, session)) {
                is PhdDeleteResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            allScholars = state.allScholars.filterNot { it.regNo == target.regNo },
                            selectedScholar = if (state.selectedScholar?.regNo == target.regNo) null else state.selectedScholar,
                            pendingDeleteScholar = null,
                            isMutating = false,
                            actionMessage = "Permanently deleted PhD scholar ${target.name} (${target.regNo})."
                        ).recompute()
                    }
                    onScholarsChanged()
                }
                is PhdDeleteResult.Unauthorized -> {
                    _uiState.update { it.copy(isMutating = false, pendingDeleteScholar = null, isUnauthorized = true) }
                }
                is PhdDeleteResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isMutating = false,
                            pendingDeleteScholar = null,
                            actionMessage = result.message
                        )
                    }
                }
            }
        }
    }

    private fun PhdManagementUiState.recompute(): PhdManagementUiState {
        val sortedAll = PhdScholarProcessor.sortBySeniority(allScholars)
        val filtered = PhdScholarProcessor.filterScholars(sortedAll, filterCriteria)
        return copy(
            allScholars = sortedAll,
            filteredScholars = filtered,
            presentCount = sortedAll.count { it.status.isPresent },
            pastCount = sortedAll.count { !it.status.isPresent },
            facultyCounts = PhdScholarProcessor.computeFacultyWiseCounts(sortedAll),
            availableAdmissionYears = PhdScholarProcessor.distinctAdmissionYears(sortedAll),
            availableExitYears = PhdScholarProcessor.distinctExitYears(sortedAll)
        )
    }

    companion object {
        private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

        fun provideFactory(onScholarsChanged: () -> Unit = {}): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PhdManagementViewModel(
                        repository = SupabasePhdRepository(),
                        onScholarsChanged = onScholarsChanged
                    ) as T
                }
            }
    }
}
