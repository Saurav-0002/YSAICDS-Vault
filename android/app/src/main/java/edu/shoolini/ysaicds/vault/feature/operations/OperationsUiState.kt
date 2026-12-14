package edu.shoolini.ysaicds.vault.feature.operations

import edu.shoolini.ysaicds.vault.core.model.DepartmentDeadline
import edu.shoolini.ysaicds.vault.core.model.DepartmentNotice
import edu.shoolini.ysaicds.vault.core.model.DepartmentTemplateRecord
import edu.shoolini.ysaicds.vault.core.model.DirectoryStudentRef
import edu.shoolini.ysaicds.vault.core.model.FacultyRecord
import edu.shoolini.ysaicds.vault.core.model.FullActivityLogRecord
import edu.shoolini.ysaicds.vault.core.model.GlobalSearchEngine
import edu.shoolini.ysaicds.vault.core.model.GlobalSearchKind
import edu.shoolini.ysaicds.vault.core.model.GlobalSearchResultItem
import edu.shoolini.ysaicds.vault.core.model.StaffRecord
import edu.shoolini.ysaicds.vault.core.model.VaultDocumentRecord
import edu.shoolini.ysaicds.vault.feature.faculty.OpenedDirectoryFile

data class OperationsUiState(
    // Notices & Deadlines
    val notices: List<DepartmentNotice> = emptyList(),
    val deadlines: List<DepartmentDeadline> = emptyList(),
    val seenNoticeIds: Set<String> = emptySet(),
    val showNoticesSheet: Boolean = false,
    val isLoadingNotices: Boolean = false,
    val isSavingNotice: Boolean = false,

    // Templates
    val templates: List<DepartmentTemplateRecord> = emptyList(),
    val templateSearchQuery: String = "",
    val showTemplatesSheet: Boolean = false,
    val isLoadingTemplates: Boolean = false,

    // Activity Logs (Super Admin only)
    val activityLogs: List<FullActivityLogRecord> = emptyList(),
    val activityLogFilter: String = "",
    val showActivityLogsSheet: Boolean = false,
    val isLoadingLogs: Boolean = false,

    // Global Search
    val showGlobalSearchDialog: Boolean = false,
    val globalSearchQuery: String = "",
    val globalSearchKindFilter: GlobalSearchKind? = null,
    val isSearchingGlobal: Boolean = false,
    val corpusStudents: List<DirectoryStudentRef> = emptyList(),
    val corpusFaculty: List<FacultyRecord> = emptyList(),
    val corpusStaff: List<StaffRecord> = emptyList(),
    val corpusDocuments: List<VaultDocumentRecord> = emptyList(),
    val corpusTemplates: List<DepartmentTemplateRecord> = emptyList(),
    val corpusNotices: List<DepartmentNotice> = emptyList(),
    val globalSearchResults: List<GlobalSearchResultItem> = emptyList(),
    val hasLoadedSearchCorpus: Boolean = false,

    // Shared
    val openedFile: OpenedDirectoryFile? = null,
    val errorMessage: String? = null,
    val actionMessage: String? = null,
    val isUnauthorized: Boolean = false
) {
    val unreadNotificationsCount: Int
        get() = notices.count { !seenNoticeIds.contains(it.id) } + deadlines.count { !seenNoticeIds.contains("dl_${it.id}") }

    val filteredTemplates: List<DepartmentTemplateRecord>
        get() {
            val q = templateSearchQuery.trim().lowercase()
            return if (q.isEmpty()) templates else templates.filter {
                it.name.lowercase().contains(q) || it.category.lowercase().contains(q)
            }
        }

    val filteredActivityLogs: List<FullActivityLogRecord>
        get() {
            val q = activityLogFilter.trim().lowercase()
            return if (q.isEmpty()) activityLogs else activityLogs.filter {
                it.action.lowercase().contains(q) ||
                    it.actorName.lowercase().contains(q) ||
                    it.details.lowercase().contains(q)
            }
        }

    fun recomputeSearch(): OperationsUiState = copy(
        globalSearchResults = GlobalSearchEngine.search(
            query = globalSearchQuery,
            kindFilter = globalSearchKindFilter,
            students = corpusStudents,
            faculty = corpusFaculty,
            staff = corpusStaff,
            documents = corpusDocuments,
            templates = corpusTemplates,
            notices = corpusNotices
        )
    )
}
