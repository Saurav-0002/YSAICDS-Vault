package edu.shoolini.ysaicds.vault.feature.staff

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import edu.shoolini.ysaicds.vault.core.model.DirectoryStatus
import edu.shoolini.ysaicds.vault.core.model.StaffFilterCriteria
import edu.shoolini.ysaicds.vault.core.model.StaffRecord
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.data.repository.DirectoryBytesResult
import edu.shoolini.ysaicds.vault.data.repository.DirectoryDeleteResult
import edu.shoolini.ysaicds.vault.data.repository.FacultyStaffRepository
import edu.shoolini.ysaicds.vault.data.repository.StaffLoadResult
import edu.shoolini.ysaicds.vault.data.repository.StaffMutationResult
import edu.shoolini.ysaicds.vault.data.repository.SupabaseFacultyStaffRepository
import edu.shoolini.ysaicds.vault.feature.faculty.OpenedDirectoryFile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinates Staff Directory listing, search by Staff ID/Name, status filtering & management,
 * profile & credential inspection, and RBAC-gated CRUD.
 */
class StaffManagementViewModel(
    private val repository: FacultyStaffRepository = SupabaseFacultyStaffRepository(),
    private val onDirectoryChanged: () -> Unit = {}
) : ViewModel() {

    private val _uiState = MutableStateFlow(StaffManagementUiState())
    val uiState: StateFlow<StaffManagementUiState> = _uiState.asStateFlow()

    fun ensureLoaded(session: UserSession) {
        val current = _uiState.value
        if (current.loadedForUserId == session.userId && !current.isLoading) {
            return
        }
        loadStaff(session, isRefresh = false)
    }

    fun refresh(session: UserSession) {
        loadStaff(session, isRefresh = true)
    }

    fun loadStaff(session: UserSession, isRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = !isRefresh && it.allStaff.isEmpty(),
                    isRefreshing = isRefresh,
                    errorMessage = null,
                    isNetworkError = false,
                    isUnauthorized = false
                )
            }
            when (val res = repository.loadStaffDirectory(session)) {
                is StaffLoadResult.Success -> {
                    _uiState.update {
                        it.copy(
                            allStaff = res.staff,
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = null,
                            isNetworkError = false,
                            isUnauthorized = false,
                            loadedForUserId = session.userId
                        ).recompute()
                    }
                }
                is StaffLoadResult.Unauthorized -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            isUnauthorized = true,
                            errorMessage = res.message
                        )
                    }
                }
                is StaffLoadResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            isNetworkError = res.isNetwork,
                            errorMessage = res.message,
                            loadedForUserId = session.userId
                        )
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

    fun onStatusFilterChanged(status: DirectoryStatus?) {
        _uiState.update {
            it.copy(filterCriteria = it.filterCriteria.copy(statusFilter = status)).recompute()
        }
    }

    fun clearFilters() {
        _uiState.update {
            it.copy(filterCriteria = StaffFilterCriteria()).recompute()
        }
    }

    fun openStaffDetail(staff: StaffRecord) {
        _uiState.update { it.copy(selectedStaff = staff, mutationError = null) }
    }

    fun closeStaffDetail() {
        _uiState.update { it.copy(selectedStaff = null) }
    }

    fun openAddStaff(session: UserSession) {
        if (!session.canAddStaff) return
        _uiState.update { it.copy(editorMode = StaffEditorMode.Create, mutationError = null) }
    }

    fun openEditStaff(staff: StaffRecord, session: UserSession) {
        if (!session.canEditStaff) return
        _uiState.update { it.copy(editorMode = StaffEditorMode.Edit(staff), mutationError = null) }
    }

    fun closeEditor() {
        _uiState.update { it.copy(editorMode = null, mutationError = null) }
    }

    fun saveStaff(
        staffId: String,
        name: String,
        designation: String,
        department: String,
        email: String,
        mobile: String,
        joiningDate: String,
        srNo: String,
        status: DirectoryStatus,
        session: UserSession
    ) {
        val mode = _uiState.value.editorMode ?: return
        val allowed = if (mode is StaffEditorMode.Create) session.canAddStaff else session.canEditStaff
        if (!allowed) {
            _uiState.update { it.copy(mutationError = "Access denied: Your account does not have permission to modify staff records.") }
            return
        }
        val cleanId = staffId.trim()
        val cleanName = name.trim()
        if (cleanId.isEmpty() || cleanName.isEmpty() || designation.trim().isEmpty()) {
            _uiState.update { it.copy(mutationError = "SU Code / Staff ID, Name, and Designation are required.") }
            return
        }
        val base = when (mode) {
            is StaffEditorMode.Create -> StaffRecord(staffId = cleanId, name = cleanName)
            is StaffEditorMode.Edit -> mode.existing
        }

        val target = base.copy(
            staffId = base.staffId,
            srNo = srNo.trim(),
            name = cleanName,
            designation = designation.trim(),
            department = department.trim(),
            email = email.trim(),
            mobile = mobile.trim(),
            joiningDate = joiningDate.trim(),
            status = status
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true, mutationError = null) }
            val res = when (mode) {
                is StaffEditorMode.Create -> repository.createStaff(target, session)
                is StaffEditorMode.Edit -> repository.updateStaff(target, session)
            }
            when (res) {
                is StaffMutationResult.Success -> {
                    val updatedList = when (mode) {
                        is StaffEditorMode.Create -> _uiState.value.allStaff + res.staff
                        is StaffEditorMode.Edit -> _uiState.value.allStaff.map {
                            if (it.staffId == res.staff.staffId) res.staff else it
                        }
                    }
                    _uiState.update {
                        it.copy(
                            allStaff = updatedList,
                            editorMode = null,
                            isMutating = false,
                            mutationError = null,
                            actionMessage = if (mode is StaffEditorMode.Create) {
                                "Added staff ${res.staff.name} (${res.staff.staffId})."
                            } else {
                                "Updated ${res.staff.name}."
                            }
                        ).recompute()
                    }
                    onDirectoryChanged()
                }
                is StaffMutationResult.Unauthorized -> {
                    _uiState.update { it.copy(isMutating = false, isUnauthorized = true, mutationError = res.message) }
                }
                is StaffMutationResult.Error -> {
                    _uiState.update { it.copy(isMutating = false, mutationError = res.message) }
                }
            }
        }
    }

    fun updateStaffStatus(staff: StaffRecord, newStatus: DirectoryStatus, session: UserSession) {
        if (!session.canEditStaff) {
            _uiState.update { it.copy(actionMessage = "Access denied: Only administrators can update staff status.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            when (val res = repository.updateStaffStatus(staff, newStatus, session)) {
                is StaffMutationResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            allStaff = state.allStaff.map {
                                if (it.staffId == res.staff.staffId) res.staff else it
                            },
                            isMutating = false,
                            actionMessage = "${res.staff.name} marked as ${newStatus.displayLabel}."
                        ).recompute()
                    }
                }
                is StaffMutationResult.Unauthorized -> {
                    _uiState.update { it.copy(isMutating = false, isUnauthorized = true, actionMessage = res.message) }
                }
                is StaffMutationResult.Error -> {
                    _uiState.update { it.copy(isMutating = false, actionMessage = res.message) }
                }
            }
        }
    }

    fun uploadStaffDocument(
        staff: StaffRecord,
        displayName: String,
        fileName: String,
        fileBytes: ByteArray,
        session: UserSession
    ) {
        if (!session.canEditStaff && !session.canUploadVaultDocs) {
            _uiState.update { it.copy(actionMessage = "Access denied: Your account does not have permission to upload staff credentials.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            when (val res = repository.uploadStaffDocument(staff, displayName, fileName, fileBytes, session)) {
                is StaffMutationResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            allStaff = state.allStaff.map {
                                if (it.staffId == res.staff.staffId) res.staff else it
                            },
                            isMutating = false,
                            actionMessage = "Uploaded $displayName to ${res.staff.name}'s portfolio."
                        ).recompute()
                    }
                }
                is StaffMutationResult.Unauthorized -> {
                    _uiState.update { it.copy(isMutating = false, isUnauthorized = true, actionMessage = res.message) }
                }
                is StaffMutationResult.Error -> {
                    _uiState.update { it.copy(isMutating = false, actionMessage = res.message) }
                }
            }
        }
    }

    fun openDocument(fileName: String, fileRefOrBase64: String, session: UserSession? = null) {
        if (session != null && !session.canDownloadVaultDocs) {
            _uiState.update { it.copy(actionMessage = "Access denied: Your account does not have permission to download staff documents.") }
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

    fun requestDeleteStaff(staff: StaffRecord, session: UserSession) {
        if (!session.canDeleteStaff) return
        _uiState.update { it.copy(pendingDeleteStaff = staff) }
    }

    fun cancelDeleteStaff() {
        _uiState.update { it.copy(pendingDeleteStaff = null) }
    }

    fun confirmDeleteStaff(session: UserSession) {
        val target = _uiState.value.pendingDeleteStaff ?: return
        if (!session.canDeleteStaff) return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            when (val res = repository.deleteStaff(target.staffId, session)) {
                is DirectoryDeleteResult.Success -> {
                    _uiState.update { state ->
                        val nextSelected = if (state.selectedStaff?.staffId == target.staffId) null else state.selectedStaff
                        state.copy(
                            allStaff = state.allStaff.filterNot { it.staffId == target.staffId },
                            selectedStaff = nextSelected,
                            pendingDeleteStaff = null,
                            isMutating = false,
                            actionMessage = "Deleted staff profile ${target.name} (${target.staffId})."
                        ).recompute()
                    }
                    onDirectoryChanged()
                }
                is DirectoryDeleteResult.Unauthorized -> {
                    _uiState.update { it.copy(isMutating = false, isUnauthorized = true, pendingDeleteStaff = null, actionMessage = res.message) }
                }
                is DirectoryDeleteResult.Error -> {
                    _uiState.update { it.copy(isMutating = false, pendingDeleteStaff = null, actionMessage = res.message) }
                }
            }
        }
    }

    fun clearActionMessage() {
        _uiState.update { it.copy(actionMessage = null) }
    }

    fun clear() {
        _uiState.value = StaffManagementUiState()
    }

    companion object {
        fun provideFactory(
            repository: FacultyStaffRepository = SupabaseFacultyStaffRepository(),
            onDirectoryChanged: () -> Unit = {}
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return StaffManagementViewModel(
                    repository = repository,
                    onDirectoryChanged = onDirectoryChanged
                ) as T
            }
        }
    }
}
