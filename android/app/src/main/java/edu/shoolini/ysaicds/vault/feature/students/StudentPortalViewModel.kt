package edu.shoolini.ysaicds.vault.feature.students

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import edu.shoolini.ysaicds.vault.core.model.DepartmentNotice
import edu.shoolini.ysaicds.vault.core.model.DocumentRowDto
import edu.shoolini.ysaicds.vault.core.model.FacultyStudentAssignmentRecord
import edu.shoolini.ysaicds.vault.core.model.StudentRowDto
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.data.repository.DirectoryBytesResult
import edu.shoolini.ysaicds.vault.data.repository.StudentPortalResult
import edu.shoolini.ysaicds.vault.data.repository.SupabaseUserManagementRepository
import edu.shoolini.ysaicds.vault.data.repository.UserManagementRepository
import edu.shoolini.ysaicds.vault.feature.faculty.OpenedDirectoryFile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

data class StudentPortalDocItem(
    val title: String,
    val category: String,
    val storageRef: String,
    val fileName: String,
    val uploadDate: String
)

data class StudentPortalUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isDownloadingFile: Boolean = false,
    val errorMessage: String? = null,
    val actionMessage: String? = null,
    val student: StudentRowDto? = null,
    val assignments: List<FacultyStudentAssignmentRecord> = emptyList(),
    val documents: List<StudentPortalDocItem> = emptyList(),
    val notices: List<DepartmentNotice> = emptyList(),
    val openedFile: OpenedDirectoryFile? = null
)

class StudentPortalViewModel(
    private val repository: UserManagementRepository = SupabaseUserManagementRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(StudentPortalUiState())
    val uiState: StateFlow<StudentPortalUiState> = _uiState.asStateFlow()

    private var hasLoaded = false

    fun ensureLoaded(session: UserSession) {
        if (!hasLoaded) {
            load(session, isRefresh = false)
        }
    }

    fun refresh(session: UserSession) {
        load(session, isRefresh = true)
    }

    private fun load(session: UserSession, isRefresh: Boolean) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = !isRefresh && it.student == null,
                    isRefreshing = isRefresh,
                    errorMessage = null
                )
            }
            when (val res = repository.loadStudentPortal(session)) {
                is StudentPortalResult.Success -> {
                    hasLoaded = true
                    val student = res.data.student
                    val mergedDocs = mergeStudentDocuments(student, res.data.documents)
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            student = student,
                            assignments = res.data.assignments,
                            documents = mergedDocs,
                            notices = res.data.notices,
                            errorMessage = null
                        )
                    }
                }
                is StudentPortalResult.Unauthorized -> {
                    _uiState.update {
                        it.copy(isLoading = false, isRefreshing = false, errorMessage = res.message)
                    }
                }
                is StudentPortalResult.Error -> {
                    _uiState.update {
                        it.copy(isLoading = false, isRefreshing = false, errorMessage = res.message)
                    }
                }
            }
        }
    }

    fun openDocument(item: StudentPortalDocItem) {
        if (item.storageRef.isBlank()) {
            _uiState.update { it.copy(actionMessage = "No downloadable file attached to this entry.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isDownloadingFile = true, actionMessage = null) }
            when (val res = repository.downloadStorageBytes(item.storageRef)) {
                is DirectoryBytesResult.Success -> {
                    _uiState.update {
                        it.copy(
                            isDownloadingFile = false,
                            openedFile = OpenedDirectoryFile(fileName = item.fileName, bytes = res.bytes)
                        )
                    }
                }
                is DirectoryBytesResult.Unauthorized -> {
                    _uiState.update {
                        it.copy(isDownloadingFile = false, actionMessage = res.message)
                    }
                }
                is DirectoryBytesResult.Error -> {
                    _uiState.update {
                        it.copy(isDownloadingFile = false, actionMessage = res.message)
                    }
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
        hasLoaded = false
        _uiState.value = StudentPortalUiState()
    }

    private fun mergeStudentDocuments(
        student: StudentRowDto?,
        tableDocs: List<DocumentRowDto>
    ): List<StudentPortalDocItem> {
        val result = mutableListOf<StudentPortalDocItem>()
        val seen = mutableSetOf<String>()

        tableDocs.forEach { d ->
            val ref = d.storagePath.takeIf { it.isNotBlank() } ?: ""
            val title = d.fileName.ifBlank { d.docId }
            val key = "${d.category}|$title|$ref"
            if (ref.isNotBlank() && seen.add(key)) {
                result.add(
                    StudentPortalDocItem(
                        title = title,
                        category = d.category?.ifBlank { "Student Document" } ?: "Student Document",
                        storageRef = ref,
                        fileName = d.fileName.ifBlank { "${d.docId}.pdf" },
                        uploadDate = d.createdAt?.take(10).orEmpty()
                    )
                )
            }
        }

        val embedded = student?.profileData?.get("documents") as? JsonArray
        embedded?.forEach { elem ->
            val obj = elem as? JsonObject ?: return@forEach
            val ref = (obj["fileBase64"] ?: obj["file"])?.jsonPrimitive?.contentOrNull.orEmpty()
            val name = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty().ifBlank { "Document.pdf" }
            val cat = (obj["category"] ?: obj["slot"])?.jsonPrimitive?.contentOrNull.orEmpty().ifBlank { "Vault Document" }
            val date = obj["uploadDate"]?.jsonPrimitive?.contentOrNull.orEmpty().take(10)
            val key = "$cat|$name|$ref"
            if (ref.isNotBlank() && seen.add(key)) {
                result.add(
                    StudentPortalDocItem(
                        title = name,
                        category = cat,
                        storageRef = ref,
                        fileName = name,
                        uploadDate = date
                    )
                )
            }
        }
        return result
    }

    companion object {
        val Factory: ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return StudentPortalViewModel(SupabaseUserManagementRepository()) as T
            }
        }
    }
}
