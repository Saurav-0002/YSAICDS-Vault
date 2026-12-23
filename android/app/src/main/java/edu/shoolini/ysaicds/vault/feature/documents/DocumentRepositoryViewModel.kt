package edu.shoolini.ysaicds.vault.feature.documents

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import edu.shoolini.ysaicds.vault.core.model.DocumentFilterCriteria
import edu.shoolini.ysaicds.vault.core.model.DocumentScopeFilter
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.core.model.VaultDocumentRecord
import edu.shoolini.ysaicds.vault.data.repository.DirectoryBytesResult
import edu.shoolini.ysaicds.vault.data.repository.DirectoryDeleteResult
import edu.shoolini.ysaicds.vault.data.repository.DocumentLoadResult
import edu.shoolini.ysaicds.vault.data.repository.DocumentUploadResult
import edu.shoolini.ysaicds.vault.data.repository.DocumentVaultRepository
import edu.shoolini.ysaicds.vault.data.repository.SignedUrlResult
import edu.shoolini.ysaicds.vault.data.repository.SupabaseDocumentVaultRepository
import edu.shoolini.ysaicds.vault.feature.faculty.OpenedDirectoryFile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Coordinates the Central Document Vault: listing repository + entity portfolio documents,
 * validated Storage uploads with progress, signed URL generation, downloads, print jobs, and deletions.
 */
class DocumentRepositoryViewModel(
    private val repository: DocumentVaultRepository = SupabaseDocumentVaultRepository(),
    private val onDocumentsChanged: () -> Unit = {}
) : ViewModel() {

    private val _uiState = MutableStateFlow(DocumentRepositoryUiState())
    val uiState: StateFlow<DocumentRepositoryUiState> = _uiState.asStateFlow()

    fun ensureLoaded(session: UserSession) {
        val current = _uiState.value
        if (current.loadedForUserId == session.userId && !current.isLoading) {
            return
        }
        loadDocuments(session, isRefresh = false)
    }

    fun refresh(session: UserSession) {
        loadDocuments(session, isRefresh = true)
    }

    fun loadDocuments(session: UserSession, isRefresh: Boolean = false) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = !isRefresh && it.allDocuments.isEmpty(),
                    isRefreshing = isRefresh,
                    errorMessage = null,
                    isNetworkError = false,
                    isUnauthorized = false
                )
            }
            when (val res = repository.loadAllDocuments(session)) {
                is DocumentLoadResult.Success -> {
                    _uiState.update {
                        it.copy(
                            allDocuments = res.documents,
                            students = res.students,
                            faculty = res.faculty,
                            staff = res.staff,
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = null,
                            isNetworkError = false,
                            isUnauthorized = false,
                            loadedForUserId = session.userId
                        ).recompute()
                    }
                }
                is DocumentLoadResult.Unauthorized -> {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            isUnauthorized = true,
                            errorMessage = res.message
                        )
                    }
                }
                is DocumentLoadResult.Error -> {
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

    fun onCategorySelected(category: String) {
        _uiState.update {
            it.copy(filterCriteria = it.filterCriteria.copy(categoryFilter = category)).recompute()
        }
    }

    fun onScopeSelected(scope: DocumentScopeFilter) {
        _uiState.update {
            it.copy(filterCriteria = it.filterCriteria.copy(scopeFilter = scope)).recompute()
        }
    }

    fun clearFilters() {
        _uiState.update {
            it.copy(filterCriteria = DocumentFilterCriteria()).recompute()
        }
    }

    fun openUploadDialog(session: UserSession) {
        if (!session.canUploadVaultDocs) return
        _uiState.update { it.copy(showUploadDialog = true, uploadError = null) }
    }

    fun closeUploadDialog() {
        if (_uiState.value.isUploading) return
        _uiState.update { it.copy(showUploadDialog = false, uploadError = null, uploadProgress = 0f) }
    }

    fun uploadDocument(
        title: String,
        category: String,
        description: String,
        scope: DocumentScopeFilter,
        linkedEntityId: String,
        fileName: String,
        explicitMimeType: String?,
        fileBytes: ByteArray,
        session: UserSession
    ) {
        if (!session.canUploadVaultDocs) {
            _uiState.update { it.copy(uploadError = "Access denied: Your account does not have permission to upload documents.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isUploading = true, uploadProgress = 0.35f, uploadError = null) }
            when (
                val res = repository.uploadDocument(
                    title = title,
                    category = category,
                    description = description,
                    scope = scope,
                    linkedEntityId = linkedEntityId,
                    fileName = fileName,
                    explicitMimeType = explicitMimeType,
                    fileBytes = fileBytes,
                    session = session
                )
            ) {
                is DocumentUploadResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            allDocuments = listOf(res.document) + state.allDocuments,
                            showUploadDialog = false,
                            isUploading = false,
                            uploadProgress = 1f,
                            uploadError = null,
                            actionMessage = "Uploaded '${res.document.name}' to Vault Storage."
                        ).recompute()
                    }
                    onDocumentsChanged()
                }
                is DocumentUploadResult.Unauthorized -> {
                    _uiState.update {
                        it.copy(
                            isUploading = false,
                            uploadProgress = 0f,
                            isUnauthorized = true,
                            uploadError = res.message
                        )
                    }
                }
                is DocumentUploadResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isUploading = false,
                            uploadProgress = 0f,
                            uploadError = res.message
                        )
                    }
                }
            }
        }
    }

    fun openDocument(doc: VaultDocumentRecord, forPrint: Boolean = false, session: UserSession? = null) {
        if (session != null) {
            if (forPrint && !session.canPrintVaultDocs) {
                _uiState.update { it.copy(actionMessage = "Access denied: Your account does not have permission to print Vault documents.") }
                return
            }
            if (!forPrint && !session.canDownloadVaultDocs) {
                _uiState.update { it.copy(actionMessage = "Access denied: Your account does not have permission to download Vault documents.") }
                return
            }
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isFileBusy = true) }
            when (val res = repository.downloadDocumentBytes(doc)) {
                is DirectoryBytesResult.Success -> {
                    _uiState.update {
                        if (forPrint) {
                            it.copy(
                                isFileBusy = false,
                                printPayload = DocumentPrintPayload(doc.name, res.fileName, res.bytes)
                            )
                        } else {
                            it.copy(
                                isFileBusy = false,
                                openedFile = OpenedDirectoryFile(res.fileName, res.bytes)
                            )
                        }
                    }
                }
                is DirectoryBytesResult.Unauthorized -> {
                    _uiState.update { it.copy(isFileBusy = false, isUnauthorized = true, actionMessage = res.message) }
                }
                is DirectoryBytesResult.Error -> {
                    _uiState.update { it.copy(isFileBusy = false, actionMessage = res.message) }
                }
            }
        }
    }

    fun generateSignedUrl(doc: VaultDocumentRecord, session: UserSession? = null) {
        if (session != null && !session.canDownloadVaultDocs) {
            _uiState.update { it.copy(actionMessage = "Access denied: Your account does not have permission to download Vault documents.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isFileBusy = true) }
            when (val res = repository.createSignedUrl(doc)) {
                is SignedUrlResult.Success -> {
                    _uiState.update { it.copy(isFileBusy = false, activeSignedUrl = doc.name to res.signedUrl) }
                }
                is SignedUrlResult.Error -> {
                    _uiState.update { it.copy(isFileBusy = false, actionMessage = res.message) }
                }
            }
        }
    }

    fun dismissSignedUrl() {
        _uiState.update { it.copy(activeSignedUrl = null) }
    }

    fun consumeOpenedFile() {
        _uiState.update { it.copy(openedFile = null) }
    }

    fun consumePrintPayload() {
        _uiState.update { it.copy(printPayload = null) }
    }

    fun requestDeleteDocument(doc: VaultDocumentRecord, session: UserSession) {
        if (!session.canDeleteVaultDocs || !doc.canDeleteFromRepository) return
        _uiState.update { it.copy(pendingDeleteDoc = doc) }
    }

    fun cancelDeleteDocument() {
        _uiState.update { it.copy(pendingDeleteDoc = null) }
    }

    fun confirmDeleteDocument(session: UserSession) {
        val target = _uiState.value.pendingDeleteDoc ?: return
        if (!session.canDeleteVaultDocs) return
        viewModelScope.launch {
            _uiState.update { it.copy(isMutating = true) }
            when (val res = repository.deleteDocument(target, session)) {
                is DirectoryDeleteResult.Success -> {
                    _uiState.update { state ->
                        state.copy(
                            allDocuments = state.allDocuments.filterNot { it.docId == target.docId },
                            pendingDeleteDoc = null,
                            isMutating = false,
                            actionMessage = "Deleted '${target.name}'."
                        ).recompute()
                    }
                    onDocumentsChanged()
                }
                is DirectoryDeleteResult.Unauthorized -> {
                    _uiState.update { it.copy(isMutating = false, isUnauthorized = true, pendingDeleteDoc = null, actionMessage = res.message) }
                }
                is DirectoryDeleteResult.Error -> {
                    _uiState.update { it.copy(isMutating = false, pendingDeleteDoc = null, actionMessage = res.message) }
                }
            }
        }
    }

    fun clearActionMessage() {
        _uiState.update { it.copy(actionMessage = null) }
    }

    fun clear() {
        _uiState.value = DocumentRepositoryUiState()
    }

    companion object {
        fun provideFactory(
            repository: DocumentVaultRepository = SupabaseDocumentVaultRepository(),
            onDocumentsChanged: () -> Unit = {}
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return DocumentRepositoryViewModel(
                    repository = repository,
                    onDocumentsChanged = onDocumentsChanged
                ) as T
            }
        }
    }
}
