package edu.shoolini.ysaicds.vault.feature.phd

import edu.shoolini.ysaicds.vault.core.model.AppRole
import edu.shoolini.ysaicds.vault.core.model.PermissionCatalog
import edu.shoolini.ysaicds.vault.core.model.PhdListTab
import edu.shoolini.ysaicds.vault.core.model.PhdProgressReport
import edu.shoolini.ysaicds.vault.core.model.PhdScholarRecord
import edu.shoolini.ysaicds.vault.core.model.PhdScholarStatus
import edu.shoolini.ysaicds.vault.core.model.PhdVaultCategory
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.data.repository.PhdDeleteResult
import edu.shoolini.ysaicds.vault.data.repository.PhdDocumentBytesResult
import edu.shoolini.ysaicds.vault.data.repository.PhdListResult
import edu.shoolini.ysaicds.vault.data.repository.PhdMutationResult
import edu.shoolini.ysaicds.vault.data.repository.PhdRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PhdManagementViewModelTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `loads seniority sorted scholars present past tabs and faculty counts`() = runTest {
        val repo = FakePhdRepository(
            seed = listOf(
                PhdScholarRecord(regNo = "PHD2025010", name = "Scholar 10", supervisor = "Prof. A"),
                PhdScholarRecord(regNo = "PHD2025002", name = "Scholar 2", supervisor = "Prof. A"),
                PhdScholarRecord(regNo = "PHD2022001", name = "Alumni 1", supervisor = "Prof. B", status = PhdScholarStatus.PASSED_OUT)
            )
        )
        val vm = PhdManagementViewModel(repo)
        val admin = sessionFor(AppRole.SUPER_ADMIN)

        vm.ensureLoaded(admin)
        val state = vm.uiState.value
        assertEquals(2, state.presentCount)
        assertEquals(1, state.pastCount)
        assertEquals(listOf("PHD2025002", "PHD2025010"), state.filteredScholars.map { it.regNo })
        assertEquals(2, state.facultyCounts.first { it.facultyName == "Prof. A" }.supervisedCount)

        vm.onTabSelected(PhdListTab.PAST)
        assertEquals(listOf("PHD2022001"), vm.uiState.value.filteredScholars.map { it.regNo })

        vm.onTabSelected(PhdListTab.PRESENT)
        vm.onSupervisorFilterToggled("Prof. B")
        assertTrue(vm.uiState.value.filteredScholars.isEmpty())
    }

    @Test
    fun `rbac blocks read_only faculty and staff from mutations while allowing document view`() = runTest {
        val scholar = PhdScholarRecord(regNo = "DF20234085", name = "Anitya Gupta")
        val repo = FakePhdRepository(seed = listOf(scholar))
        val vm = PhdManagementViewModel(repo)

        listOf(AppRole.READ_ONLY, AppRole.FACULTY, AppRole.STAFF).forEach { role ->
            val user = sessionFor(role)
            vm.ensureLoaded(user)

            vm.openAddScholar(user)
            assertNull(vm.uiState.value.editorMode)

            vm.openEditScholar(scholar, user)
            assertNull(vm.uiState.value.editorMode)

            vm.toggleSemesterProgress(scholar, "1", true, "", user)
            vm.uploadVaultDocument(scholar, PhdVaultCategory.SYNOPSIS_APPROVAL, "syn.pdf", byteArrayOf(1, 2), null, user)
            vm.requestDeleteScholar(scholar, user)
            assertNull(vm.uiState.value.pendingDeleteScholar)
            assertEquals(0, repo.mutationCalls)
        }

        vm.openDocument("test.pdf", "sb://ysaicds-vault-documents/test.pdf")
        assertEquals("test.pdf", vm.uiState.value.openedDocument?.fileName)
    }

    @Test
    fun `openDocument enforces phd_docs_download and vault_print permissions`() = runTest {
        val scholar = PhdScholarRecord(regNo = "DF20234085", name = "Anitya Gupta")
        val vm = PhdManagementViewModel(FakePhdRepository(seed = listOf(scholar)))

        val noDownload = sessionFor(AppRole.FACULTY).copy(
            permissions = PermissionCatalog.resolveEffectivePermissions(
                AppRole.FACULTY,
                mapOf("phd.docs.download" to false, "vault.print" to true)
            )
        )
        vm.openDocument("test.pdf", "sb://ysaicds-vault-documents/test.pdf", forPrint = false, session = noDownload)
        assertNull(vm.uiState.value.openedDocument)
        assertTrue(vm.uiState.value.actionMessage?.contains("Access denied") == true)

        val noPrint = sessionFor(AppRole.FACULTY).copy(
            permissions = PermissionCatalog.resolveEffectivePermissions(
                AppRole.FACULTY,
                mapOf("phd.docs.download" to true, "vault.print" to false)
            )
        )
        vm.openDocument("test.pdf", "sb://ysaicds-vault-documents/test.pdf", forPrint = true, session = noPrint)
        assertNull(vm.uiState.value.printDocument)
        assertTrue(vm.uiState.value.actionMessage?.contains("Access denied") == true)

        val allowed = sessionFor(AppRole.FACULTY).copy(
            permissions = PermissionCatalog.resolveEffectivePermissions(
                AppRole.FACULTY,
                mapOf("phd.docs.download" to true, "vault.print" to true)
            )
        )
        vm.openDocument("test.pdf", "sb://ysaicds-vault-documents/test.pdf", forPrint = false, session = allowed)
        assertEquals("test.pdf", vm.uiState.value.openedDocument?.fileName)

        vm.openDocument("test.pdf", "sb://ysaicds-vault-documents/test.pdf", forPrint = true, session = allowed)
        assertEquals("test.pdf", vm.uiState.value.printDocument?.fileName)
    }

    @Test
    fun `admin can add edit archive mark progress upload vault doc and trigger dashboard refresh`() = runTest {
        val repo = FakePhdRepository()
        var refreshCount = 0
        val vm = PhdManagementViewModel(repo) { refreshCount++ }
        val admin = sessionFor(AppRole.DEPT_ADMIN)

        vm.ensureLoaded(admin)
        vm.openAddScholar(admin)
        vm.saveScholar(
            regNo = "PHD2026001",
            name = "Rohan Sharma",
            email = "",
            mobile = "9876543210",
            specialization = "AI & ML",
            courseName = "PhD CSE",
            designation = "Scholar",
            phdType = "Regular",
            supervisor = "Prof. Gaurav Gupta",
            coSupervisor = "",
            admissionYear = "2026",
            exitYear = "",
            status = PhdScholarStatus.ACTIVE,
            session = admin
        )
        assertEquals(1, vm.uiState.value.allScholars.size)
        assertEquals(1, refreshCount)

        val created = vm.uiState.value.allScholars.first()
        vm.openScholarDetail(created)
        vm.toggleSemesterProgress(created, "1", true, "Approved by RGC", admin)
        assertTrue(vm.uiState.value.selectedScholar!!.progressReports.first().isSubmitted)

        vm.uploadVaultDocument(
            vm.uiState.value.selectedScholar!!,
            PhdVaultCategory.SYNOPSIS_APPROVAL,
            "SynApp.pdf",
            byteArrayOf(1, 2, 3),
            null,
            admin
        )
        assertEquals(2, refreshCount)

        vm.updateScholarStatus(
            vm.uiState.value.selectedScholar!!,
            PhdScholarStatus.PASSED_OUT,
            "Thesis approved",
            "2026",
            admin
        )
        assertEquals(0, vm.uiState.value.presentCount)
        assertEquals(1, vm.uiState.value.pastCount)
        assertEquals(3, refreshCount)
    }

    private fun sessionFor(role: AppRole) = UserSession(
        userId = "u-${role.wireValue}",
        email = "${role.wireValue}@shooliniuniversity.com",
        fullName = role.displayLabel,
        role = role,
        status = "active"
    )

    private class FakePhdRepository(
        seed: List<PhdScholarRecord> = emptyList()
    ) : PhdRepository {
        private val store = seed.toMutableList()
        var mutationCalls = 0

        override suspend fun getPhdScholars(session: UserSession): PhdListResult =
            PhdListResult.Success(store.toList(), emptyList())

        override suspend fun createScholar(scholar: PhdScholarRecord, session: UserSession): PhdMutationResult {
            mutationCalls++
            store.add(scholar)
            return PhdMutationResult.Success(scholar)
        }

        override suspend fun updateScholar(scholar: PhdScholarRecord, session: UserSession): PhdMutationResult {
            mutationCalls++
            val idx = store.indexOfFirst { it.regNo == scholar.regNo }
            if (idx >= 0) store[idx] = scholar
            return PhdMutationResult.Success(scholar)
        }

        override suspend fun updateScholarStatus(
            scholar: PhdScholarRecord,
            newStatus: PhdScholarStatus,
            reason: String,
            exitYear: String,
            session: UserSession
        ): PhdMutationResult {
            mutationCalls++
            val updated = scholar.copy(status = newStatus, archiveReason = reason, exitYear = exitYear)
            val idx = store.indexOfFirst { it.regNo == scholar.regNo }
            if (idx >= 0) store[idx] = updated
            return PhdMutationResult.Success(updated)
        }

        override suspend fun toggleSemesterProgress(
            scholar: PhdScholarRecord,
            semester: String,
            submitted: Boolean,
            remarks: String,
            session: UserSession
        ): PhdMutationResult {
            mutationCalls++
            val nextReport = PhdProgressReport(
                id = 1L,
                semester = semester,
                status = if (submitted) "Submitted" else "Not Submitted",
                remarks = remarks
            )
            val updatedList = scholar.progressReports.filterNot { it.semester == semester } + nextReport
            val updated = scholar.copy(progressReports = updatedList)
            val idx = store.indexOfFirst { it.regNo == scholar.regNo }
            if (idx >= 0) store[idx] = updated
            return PhdMutationResult.Success(updated)
        }

        override suspend fun uploadVaultDocument(
            scholar: PhdScholarRecord,
            category: PhdVaultCategory,
            fileName: String,
            fileBytes: ByteArray,
            semesterNumber: Int?,
            session: UserSession
        ): PhdMutationResult {
            mutationCalls++
            return PhdMutationResult.Success(scholar)
        }

        override suspend fun downloadDocumentBytes(fileName: String, fileRefOrBase64: String): PhdDocumentBytesResult =
            PhdDocumentBytesResult.Success(fileName, byteArrayOf(1, 2, 3))

        override suspend fun deleteScholar(regNo: String, session: UserSession): PhdDeleteResult {
            mutationCalls++
            store.removeAll { it.regNo == regNo }
            return PhdDeleteResult.Success
        }
    }
}
