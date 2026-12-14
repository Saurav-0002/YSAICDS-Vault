package edu.shoolini.ysaicds.vault.feature.documents

import edu.shoolini.ysaicds.vault.core.model.DirectoryStudentRef
import edu.shoolini.ysaicds.vault.core.model.DocumentFilterCriteria
import edu.shoolini.ysaicds.vault.core.model.DocumentListProcessor
import edu.shoolini.ysaicds.vault.core.model.DocumentScopeFilter
import edu.shoolini.ysaicds.vault.core.model.FacultyRecord
import edu.shoolini.ysaicds.vault.core.model.StaffRecord
import edu.shoolini.ysaicds.vault.core.model.VaultDocumentRecord
import edu.shoolini.ysaicds.vault.feature.faculty.OpenedDirectoryFile

data class DocumentPrintPayload(
    val title: String,
    val fileName: String,
    val bytes: ByteArray
)

data class DocumentRepositoryUiState(
    val allDocuments: List<VaultDocumentRecord> = emptyList(),
    val filteredDocuments: List<VaultDocumentRecord> = emptyList(),
    val students: List<DirectoryStudentRef> = emptyList(),
    val faculty: List<FacultyRecord> = emptyList(),
    val staff: List<StaffRecord> = emptyList(),
    val filterCriteria: DocumentFilterCriteria = DocumentFilterCriteria(),
    val showUploadDialog: Boolean = false,
    val pendingDeleteDoc: VaultDocumentRecord? = null,
    val openedFile: OpenedDirectoryFile? = null,
    val printPayload: DocumentPrintPayload? = null,
    val activeSignedUrl: Pair<String, String>? = null, // title -> url
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isUploading: Boolean = false,
    val uploadProgress: Float = 0f,
    val uploadError: String? = null,
    val isFileBusy: Boolean = false,
    val isMutating: Boolean = false,
    val errorMessage: String? = null,
    val isNetworkError: Boolean = false,
    val isUnauthorized: Boolean = false,
    val actionMessage: String? = null,
    val loadedForUserId: String? = null
) {
    fun recompute(): DocumentRepositoryUiState =
        copy(filteredDocuments = DocumentListProcessor.filterDocuments(allDocuments, filterCriteria))
}
