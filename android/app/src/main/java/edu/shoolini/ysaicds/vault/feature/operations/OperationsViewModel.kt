package edu.shoolini.ysaicds.vault.feature.operations

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import edu.shoolini.ysaicds.vault.core.model.DepartmentNotice
import edu.shoolini.ysaicds.vault.core.model.DepartmentTemplateRecord
import edu.shoolini.ysaicds.vault.core.model.GlobalSearchKind
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.core.util.VaultExcelEngine
import edu.shoolini.ysaicds.vault.data.repository.ActivityLogsLoadResult
import edu.shoolini.ysaicds.vault.data.repository.DirectoryBytesResult
import edu.shoolini.ysaicds.vault.data.repository.GlobalSearchLoadResult
import edu.shoolini.ysaicds.vault.data.repository.NoticesLoadResult
import edu.shoolini.ysaicds.vault.data.repository.NoticesMutationResult
import edu.shoolini.ysaicds.vault.data.repository.OperationsRepository
import edu.shoolini.ysaicds.vault.data.repository.SupabaseOperationsRepository
import edu.shoolini.ysaicds.vault.data.repository.TemplatesLoadResult
import edu.shoolini.ysaicds.vault.feature.faculty.OpenedDirectoryFile
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinates Department Notices/Notifications, Templates Hub, System Activity Logs (Super Admin),
 * and RBAC-scoped Global Search.
 */
class OperationsViewModel(
    private val repository: OperationsRepository = SupabaseOperationsRepository(),
    private val onNoticesChanged: () -> Unit = {}
) : ViewModel() {

    private val _uiState = MutableStateFlow(OperationsUiState())
    val uiState: StateFlow<OperationsUiState> = _uiState.asStateFlow()

    fun loadNoticesAndDeadlines(session: UserSession) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingNotices = true) }
            when (val res = repository.loadNoticesAndDeadlines(session)) {
                is NoticesLoadResult.Success -> {
                    _uiState.update {
                        it.copy(
                            notices = res.notices,
                            deadlines = res.deadlines,
                            isLoadingNotices = false,
                            errorMessage = null
                        )
                    }
                }
                is NoticesLoadResult.Unauthorized -> {
                    _uiState.update { it.copy(isLoadingNotices = false, isUnauthorized = true, errorMessage = res.message) }
                }
                is NoticesLoadResult.Error -> {
                    _uiState.update { it.copy(isLoadingNotices = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun openNoticesSheet(session: UserSession) {
        _uiState.update { state ->
            val markSeen = state.notices.map { it.id }.toSet() +
                state.deadlines.map { "dl_${it.id}" }.toSet()
            state.copy(
                showNoticesSheet = true,
                seenNoticeIds = state.seenNoticeIds + markSeen
            )
        }
        loadNoticesAndDeadlines(session)
    }

    fun closeNoticesSheet() {
        _uiState.update { it.copy(showNoticesSheet = false) }
    }

    fun createOrUpdateNotice(
        existingId: String?,
        title: String,
        description: String,
        category: String,
        expiryDate: String,
        session: UserSession
    ) {
        if (!session.role.canEditDepartmentSettings) {
            _uiState.update { it.copy(actionMessage = "Access denied: Only administrators can post notices.") }
            return
        }
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) {
            _uiState.update { it.copy(actionMessage = "Notice title cannot be empty.") }
            return
        }
        val nextNotice = DepartmentNotice(
            id = existingId ?: "NTC_${System.currentTimeMillis()}",
            title = cleanTitle,
            description = description.trim(),
            category = category.trim().ifEmpty { "Department Notice" },
            publishedDate = LocalDate.now().toString(),
            expiryDate = expiryDate.trim(),
            createdBy = session.displayName
        )
        val nextList = if (existingId == null) {
            listOf(nextNotice) + _uiState.value.notices
        } else {
            _uiState.value.notices.map { if (it.id == existingId) nextNotice else it }
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSavingNotice = true) }
            when (val res = repository.saveNotices(nextList, session)) {
                is NoticesMutationResult.Success -> {
                    _uiState.update {
                        it.copy(
                            notices = res.notices,
                            isSavingNotice = false,
                            seenNoticeIds = it.seenNoticeIds + nextNotice.id,
                            actionMessage = if (existingId == null) "Notice posted." else "Notice updated."
                        )
                    }
                    onNoticesChanged()
                }
                is NoticesMutationResult.Unauthorized -> {
                    _uiState.update { it.copy(isSavingNotice = false, isUnauthorized = true, actionMessage = res.message) }
                }
                is NoticesMutationResult.Error -> {
                    _uiState.update { it.copy(isSavingNotice = false, actionMessage = res.message) }
                }
            }
        }
    }

    fun deleteNotice(notice: DepartmentNotice, session: UserSession) {
        if (!session.role.canEditDepartmentSettings) return
        val nextList = _uiState.value.notices.filterNot { it.id == notice.id }
        viewModelScope.launch {
            _uiState.update { it.copy(isSavingNotice = true) }
            when (val res = repository.saveNotices(nextList, session)) {
                is NoticesMutationResult.Success -> {
                    _uiState.update {
                        it.copy(
                            notices = res.notices,
                            isSavingNotice = false,
                            actionMessage = "Removed notice '${notice.title}'."
                        )
                    }
                    onNoticesChanged()
                }
                is NoticesMutationResult.Unauthorized -> {
                    _uiState.update { it.copy(isSavingNotice = false, isUnauthorized = true, actionMessage = res.message) }
                }
                is NoticesMutationResult.Error -> {
                    _uiState.update { it.copy(isSavingNotice = false, actionMessage = res.message) }
                }
            }
        }
    }

    // --- Templates ---

    fun openTemplatesSheet(session: UserSession) {
        _uiState.update { it.copy(showTemplatesSheet = true, errorMessage = null) }
        loadTemplates(session)
    }

    fun closeTemplatesSheet() {
        _uiState.update { it.copy(showTemplatesSheet = false) }
    }

    fun onTemplateSearchChanged(query: String) {
        _uiState.update { it.copy(templateSearchQuery = query) }
    }

    fun loadTemplates(session: UserSession) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingTemplates = true) }
            when (val res = repository.loadTemplates(session)) {
                is TemplatesLoadResult.Success -> {
                    _uiState.update {
                        it.copy(
                            templates = res.templates,
                            isLoadingTemplates = false,
                            errorMessage = null
                        )
                    }
                }
                is TemplatesLoadResult.Unauthorized -> {
                    _uiState.update { it.copy(isLoadingTemplates = false, isUnauthorized = true, errorMessage = res.message) }
                }
                is TemplatesLoadResult.Error -> {
                    _uiState.update { it.copy(isLoadingTemplates = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun downloadTemplate(template: DepartmentTemplateRecord) {
        viewModelScope.launch {
            when (val res = repository.downloadTemplateBytes(template)) {
                is DirectoryBytesResult.Success -> {
                    _uiState.update { it.copy(openedFile = OpenedDirectoryFile(res.fileName, res.bytes)) }
                }
                is DirectoryBytesResult.Unauthorized -> {
                    _uiState.update { it.copy(isUnauthorized = true, actionMessage = res.message) }
                }
                is DirectoryBytesResult.Error -> {
                    _uiState.update { it.copy(actionMessage = res.message) }
                }
            }
        }
    }

    fun openExcelTemplate(schema: VaultExcelEngine.ModuleSchema) {
        val bytes = VaultExcelEngine.buildSampleTemplateXlsx(schema)
        val fileName = "YSAICDS_${schema.name}_Template.xlsx"
        _uiState.update { it.copy(openedFile = OpenedDirectoryFile(fileName, bytes)) }
    }

    // --- Activity Logs (Super Admin only) ---

    fun openActivityLogsSheet(session: UserSession) {
        if (!session.canViewLogs) {
            _uiState.update { it.copy(actionMessage = "Access denied: Your account does not have permission to access audit logs.") }
            return
        }
        _uiState.update { it.copy(showActivityLogsSheet = true, isLoadingLogs = true) }
        viewModelScope.launch {
            when (val res = repository.loadActivityLogs(session)) {
                is ActivityLogsLoadResult.Success -> {
                    _uiState.update { it.copy(activityLogs = res.logs, isLoadingLogs = false, errorMessage = null) }
                }
                is ActivityLogsLoadResult.Unauthorized -> {
                    _uiState.update { it.copy(isLoadingLogs = false, isUnauthorized = true, errorMessage = res.message) }
                }
                is ActivityLogsLoadResult.Error -> {
                    _uiState.update { it.copy(isLoadingLogs = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun closeActivityLogsSheet() {
        _uiState.update { it.copy(showActivityLogsSheet = false) }
    }

    fun onActivityLogFilterChanged(query: String) {
        _uiState.update { it.copy(activityLogFilter = query) }
    }

    // --- Global Search ---

    fun openGlobalSearch(session: UserSession) {
        _uiState.update { it.copy(showGlobalSearchDialog = true) }
        refreshGlobalSearchCorpus(session)
    }

    fun closeGlobalSearch() {
        _uiState.update { it.copy(showGlobalSearchDialog = false) }
    }

    fun onGlobalSearchQueryChanged(query: String) {
        _uiState.update { it.copy(globalSearchQuery = query).recomputeSearch() }
    }

    fun onGlobalSearchKindSelected(kind: GlobalSearchKind?) {
        _uiState.update { it.copy(globalSearchKindFilter = kind).recomputeSearch() }
    }

    fun refreshGlobalSearchCorpus(session: UserSession) {
        viewModelScope.launch {
            _uiState.update { it.copy(isSearchingGlobal = true) }
            when (val res = repository.loadGlobalSearchCorpus(session)) {
                is GlobalSearchLoadResult.Success -> {
                    _uiState.update {
                        it.copy(
                            corpusStudents = res.students,
                            corpusFaculty = res.faculty,
                            corpusStaff = res.staff,
                            corpusDocuments = res.documents,
                            corpusTemplates = res.templates,
                            corpusNotices = res.notices,
                            hasLoadedSearchCorpus = true,
                            isSearchingGlobal = false,
                            errorMessage = null
                        ).recomputeSearch()
                    }
                }
                is GlobalSearchLoadResult.Unauthorized -> {
                    _uiState.update { it.copy(isSearchingGlobal = false, isUnauthorized = true, errorMessage = res.message) }
                }
                is GlobalSearchLoadResult.Error -> {
                    _uiState.update { it.copy(isSearchingGlobal = false, errorMessage = res.message) }
                }
            }
        }
    }

    fun consumeOpenedFile() {
        _uiState.update { it.copy(openedFile = null) }
    }

    fun clearActionMessage() {
        _uiState.update { it.copy(actionMessage = null) }
    }

    fun clear() {
        _uiState.value = OperationsUiState()
    }

    companion object {
        fun provideFactory(
            repository: OperationsRepository = SupabaseOperationsRepository(),
            onNoticesChanged: () -> Unit = {}
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return OperationsViewModel(
                    repository = repository,
                    onNoticesChanged = onNoticesChanged
                ) as T
            }
        }
    }
}
