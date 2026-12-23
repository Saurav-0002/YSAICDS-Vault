package edu.shoolini.ysaicds.vault.feature.documents

import edu.shoolini.ysaicds.vault.core.model.AppRole
import edu.shoolini.ysaicds.vault.core.model.DocumentScopeFilter
import edu.shoolini.ysaicds.vault.core.model.PermissionCatalog
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.core.model.VaultDocumentRecord
import edu.shoolini.ysaicds.vault.core.util.VaultFileValidator
import edu.shoolini.ysaicds.vault.data.repository.DirectoryBytesResult
import edu.shoolini.ysaicds.vault.data.repository.DirectoryDeleteResult
import edu.shoolini.ysaicds.vault.data.repository.DocumentLoadResult
import edu.shoolini.ysaicds.vault.data.repository.DocumentUploadResult
import edu.shoolini.ysaicds.vault.data.repository.DocumentVaultRepository
import edu.shoolini.ysaicds.vault.data.repository.SignedUrlResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DocumentRepositoryViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `read only cannot upload or delete while admin uploads signed-url prints and deletes`() = runTest {
        val repo = FakeDocumentRepo()
        var changedCount = 0
        val vm = DocumentRepositoryViewModel(repo, onDocumentsChanged = { changedCount++ })

        val readOnly = UserSession("ro-1", "viewer@shoolini.edu", "Viewer", AppRole.READ_ONLY, "active")
        vm.ensureLoaded(readOnly)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.filteredDocuments.size)

        vm.openUploadDialog(readOnly)
        assertTrue(!vm.uiState.value.showUploadDialog)

        val firstDoc = vm.uiState.value.filteredDocuments.first()
        vm.requestDeleteDocument(firstDoc, readOnly)
        assertNull(vm.uiState.value.pendingDeleteDoc)

        val admin = UserSession("sa-1", "saurabhsharma7707@gmail.com", "Super Admin", AppRole.SUPER_ADMIN, "active")
        vm.uploadDocument(
            title = "DRC Minutes",
            category = "Circulars",
            description = "Signed PDF",
            scope = DocumentScopeFilter.DEPARTMENT,
            linkedEntityId = "",
            fileName = "drc_minutes.pdf",
            explicitMimeType = "application/pdf",
            fileBytes = byteArrayOf(37, 80, 68, 70),
            session = admin
        )
        advanceUntilIdle()

        assertEquals(3, vm.uiState.value.allDocuments.size)
        val uploaded = vm.uiState.value.allDocuments.first()

        vm.generateSignedUrl(uploaded)
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.activeSignedUrl)

        vm.openDocument(uploaded, forPrint = true)
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.printPayload)

        vm.requestDeleteDocument(uploaded, admin)
        vm.confirmDeleteDocument(admin)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.allDocuments.size)
        assertEquals(2, changedCount)
    }

    @Test
    fun `document filters work by scope category and search query`() = runTest {
        val repo = FakeDocumentRepo()
        val vm = DocumentRepositoryViewModel(repo)
        val staff = UserSession("st-1", "staff@shoolini.edu", "Staff User", AppRole.STAFF, "active")

        vm.ensureLoaded(staff)
        advanceUntilIdle()

        vm.onScopeSelected(DocumentScopeFilter.PHD)
        assertEquals(1, vm.uiState.value.filteredDocuments.size)
        assertEquals("DOC_2", vm.uiState.value.filteredDocuments.first().docId)

        vm.clearFilters()
        vm.onCategorySelected("Office Orders")
        assertEquals(1, vm.uiState.value.filteredDocuments.size)
        assertEquals("DOC_1", vm.uiState.value.filteredDocuments.first().docId)
    }

    @Test
    fun `granular vault download and print permissions gate openDocument and signedUrl`() = runTest {
        val repo = FakeDocumentRepo()
        val vm = DocumentRepositoryViewModel(repo)
        val doc = VaultDocumentRecord(
            docId = "DOC_1",
            name = "Exam Duty Order",
            fileName = "duty.pdf",
            category = "Office Orders",
            scope = DocumentScopeFilter.DEPARTMENT,
            ownerDisplayName = "YSAICDS Department",
            storagePath = "repository/Office_Orders/duty.pdf",
            fileRef = "sb://ysaicds-vault-documents/repository/Office_Orders/duty.pdf",
            uploadDate = "2026-12-01"
        )

        val noDownload = UserSession(
            userId = "st-nodl",
            email = "nodl@shoolini.edu",
            fullName = "No Download Staff",
            role = AppRole.STAFF,
            status = "active",
            permissions = PermissionCatalog.resolveEffectivePermissions(
                AppRole.STAFF,
                mapOf("vault.download" to false, "vault.print" to true)
            )
        )
        vm.openDocument(doc, forPrint = false, session = noDownload)
        advanceUntilIdle()
        assertNull(vm.uiState.value.openedFile)
        assertTrue(vm.uiState.value.actionMessage?.contains("Access denied") == true)

        vm.generateSignedUrl(doc, session = noDownload)
        advanceUntilIdle()
        assertNull(vm.uiState.value.activeSignedUrl)

        val noPrint = noDownload.copy(
            permissions = PermissionCatalog.resolveEffectivePermissions(
                AppRole.STAFF,
                mapOf("vault.download" to true, "vault.print" to false)
            )
        )
        vm.openDocument(doc, forPrint = true, session = noPrint)
        advanceUntilIdle()
        assertNull(vm.uiState.value.printPayload)
        assertTrue(vm.uiState.value.actionMessage?.contains("Access denied") == true)

        val allowed = noDownload.copy(
            permissions = PermissionCatalog.resolveEffectivePermissions(
                AppRole.STAFF,
                mapOf("vault.download" to true, "vault.print" to true)
            )
        )
        vm.openDocument(doc, forPrint = false, session = allowed)
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.openedFile)

        vm.openDocument(doc, forPrint = true, session = allowed)
        advanceUntilIdle()
        assertNotNull(vm.uiState.value.printPayload)
    }

    private class FakeDocumentRepo : DocumentVaultRepository {
        private val store = mutableListOf(
            VaultDocumentRecord(
                docId = "DOC_1",
                name = "Exam Duty Order",
                fileName = "duty.pdf",
                category = "Office Orders",
                scope = DocumentScopeFilter.DEPARTMENT,
                ownerDisplayName = "YSAICDS Department",
                storagePath = "repository/Office_Orders/duty.pdf",
                fileRef = "sb://ysaicds-vault-documents/repository/Office_Orders/duty.pdf",
                uploadDate = "2026-12-01"
            ),
            VaultDocumentRecord(
                docId = "DOC_2",
                name = "Synopsis Notice",
                fileName = "synopsis.pdf",
                category = "Notices",
                scope = DocumentScopeFilter.PHD,
                studentRegNo = "PHD2024001",
                ownerDisplayName = "Sonu (PHD2024001)",
                fileRef = "sb://ysaicds-vault-documents/students/PHD2024001/syn.pdf",
                uploadDate = "2026-12-05",
                isFromDocumentsTable = false
            )
        )

        override suspend fun loadAllDocuments(session: UserSession): DocumentLoadResult =
            DocumentLoadResult.Success(store.toList(), emptyList(), emptyList(), emptyList())

        override suspend fun uploadDocument(
            title: String,
            category: String,
            description: String,
            scope: DocumentScopeFilter,
            linkedEntityId: String,
            fileName: String,
            explicitMimeType: String?,
            fileBytes: ByteArray,
            session: UserSession
        ): DocumentUploadResult {
            val validation = VaultFileValidator.validate(fileName, fileBytes, explicitMimeType)
            if (validation is VaultFileValidator.ValidationResult.Invalid) {
                return DocumentUploadResult.Error(false, validation.reason)
            }
            val created = VaultDocumentRecord(
                docId = "DOC_${store.size + 1}",
                name = title,
                fileName = fileName,
                category = category,
                description = description,
                scope = scope,
                ownerDisplayName = linkedEntityId.ifBlank { "YSAICDS Department" },
                storagePath = "repository/$category/$fileName",
                fileRef = "sb://ysaicds-vault-documents/repository/$category/$fileName",
                fileSize = fileBytes.size.toLong(),
                uploadDate = "2026-12-13"
            )
            store.add(0, created)
            return DocumentUploadResult.Success(created)
        }

        override suspend fun downloadDocumentBytes(doc: VaultDocumentRecord): DirectoryBytesResult =
            DirectoryBytesResult.Success(doc.fileName, byteArrayOf(37, 80, 68, 70))

        override suspend fun createSignedUrl(doc: VaultDocumentRecord): SignedUrlResult =
            SignedUrlResult.Success("https://example.supabase.co/storage/v1/object/sign/${doc.storagePath}?token=abc")

        override suspend fun deleteDocument(doc: VaultDocumentRecord, session: UserSession): DirectoryDeleteResult {
            store.removeAll { it.docId == doc.docId }
            return DirectoryDeleteResult.Success
        }
    }
}
