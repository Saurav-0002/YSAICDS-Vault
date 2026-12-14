package edu.shoolini.ysaicds.vault.feature.staff

import edu.shoolini.ysaicds.vault.core.model.AppRole
import edu.shoolini.ysaicds.vault.core.model.AssignmentType
import edu.shoolini.ysaicds.vault.core.model.DirectoryStatus
import edu.shoolini.ysaicds.vault.core.model.FacultyRecord
import edu.shoolini.ysaicds.vault.core.model.PersonDocumentRef
import edu.shoolini.ysaicds.vault.core.model.StaffRecord
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.data.repository.AssignmentMutationResult
import edu.shoolini.ysaicds.vault.data.repository.DirectoryBytesResult
import edu.shoolini.ysaicds.vault.data.repository.DirectoryDeleteResult
import edu.shoolini.ysaicds.vault.data.repository.FacultyLoadResult
import edu.shoolini.ysaicds.vault.data.repository.FacultyMutationResult
import edu.shoolini.ysaicds.vault.data.repository.FacultyStaffRepository
import edu.shoolini.ysaicds.vault.data.repository.StaffLoadResult
import edu.shoolini.ysaicds.vault.data.repository.StaffMutationResult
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
class StaffManagementViewModelTest {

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
    fun `staff search by ID and name plus RBAC write blocking work properly`() = runTest {
        val repo = FakeStaffRepository()
        val vm = StaffManagementViewModel(repository = repo)
        val staffUser = UserSession("st-1", "raj@shoolini.edu", "Er. Raj Kumar", AppRole.STAFF, "active")

        vm.ensureLoaded(staffUser)
        advanceUntilIdle()

        assertEquals(2, vm.uiState.value.filteredStaff.size)
        vm.onSearchQueryChanged("SU5147")
        assertEquals(listOf("SU5147"), vm.uiState.value.filteredStaff.map { it.staffId })

        vm.clearFilters()
        assertEquals(2, vm.uiState.value.filteredStaff.size)

        vm.openAddStaff(staffUser)
        assertNull(vm.uiState.value.editorMode)

        vm.updateStaffStatus(vm.uiState.value.allStaff.first(), DirectoryStatus.INACTIVE, staffUser)
        assertEquals("Access denied: Only administrators can update staff status.", vm.uiState.value.actionMessage)
    }

    @Test
    fun `dept admin creates edits updates status uploads document and deletes staff`() = runTest {
        val repo = FakeStaffRepository()
        var changedCount = 0
        val vm = StaffManagementViewModel(repository = repo, onDirectoryChanged = { changedCount++ })
        val admin = UserSession("da-1", "hod@shoolini.edu", "Dept Admin", AppRole.DEPT_ADMIN, "active")

        vm.ensureLoaded(admin)
        advanceUntilIdle()

        // Create
        vm.openAddStaff(admin)
        vm.saveStaff(
            staffId = "SU5090",
            name = "Mr. Sanjay",
            designation = "Lab Technician",
            department = "CSE",
            email = "sanjay@shoolini.edu",
            mobile = "62840-45713",
            joiningDate = "2024-02-01",
            srNo = "3",
            status = DirectoryStatus.ACTIVE,
            session = admin
        )
        advanceUntilIdle()

        val created = vm.uiState.value.allStaff.firstOrNull { it.staffId == "SU5090" }
        assertNotNull(created)

        // Status change
        vm.updateStaffStatus(created!!, DirectoryStatus.ON_LEAVE, admin)
        advanceUntilIdle()
        assertEquals(
            DirectoryStatus.ON_LEAVE,
            vm.uiState.value.allStaff.first { it.staffId == "SU5090" }.status
        )

        // Document upload
        vm.uploadStaffDocument(
            staff = vm.uiState.value.allStaff.first { it.staffId == "SU5090" },
            displayName = "Appointment Letter",
            fileName = "appointment.pdf",
            fileBytes = byteArrayOf(4, 5, 6),
            session = admin
        )
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.allStaff.first { it.staffId == "SU5090" }.documents.size)

        // Delete
        vm.requestDeleteStaff(vm.uiState.value.allStaff.first { it.staffId == "SU5090" }, admin)
        vm.confirmDeleteStaff(admin)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.allStaff.none { it.staffId == "SU5090" })
        assertEquals(2, changedCount)
    }

    private class FakeStaffRepository : FacultyStaffRepository {
        val staffStore = mutableListOf(
            StaffRecord(staffId = "SU251", srNo = "1", name = "Er. Raj Kumar", designation = "Lab Technician"),
            StaffRecord(staffId = "SU5147", srNo = "2", name = "Mr. Saurabh Sharma", designation = "Office Assistant")
        )

        override suspend fun loadStaffDirectory(session: UserSession): StaffLoadResult =
            StaffLoadResult.Success(staffStore.toList())

        override suspend fun createStaff(record: StaffRecord, session: UserSession): StaffMutationResult {
            staffStore.add(record)
            return StaffMutationResult.Success(record)
        }

        override suspend fun updateStaff(record: StaffRecord, session: UserSession): StaffMutationResult {
            val idx = staffStore.indexOfFirst { it.staffId == record.staffId }
            if (idx >= 0) staffStore[idx] = record
            return StaffMutationResult.Success(record)
        }

        override suspend fun updateStaffStatus(record: StaffRecord, newStatus: DirectoryStatus, session: UserSession): StaffMutationResult {
            val updated = record.copy(status = newStatus)
            val idx = staffStore.indexOfFirst { it.staffId == record.staffId }
            if (idx >= 0) staffStore[idx] = updated
            return StaffMutationResult.Success(updated)
        }

        override suspend fun uploadStaffDocument(
            record: StaffRecord,
            displayName: String,
            fileName: String,
            fileBytes: ByteArray,
            session: UserSession
        ): StaffMutationResult {
            val updated = record.copy(
                documents = record.documents + PersonDocumentRef(1L, displayName, "2026-12-13", "sb://bucket/staff/${record.staffId}/$fileName")
            )
            val idx = staffStore.indexOfFirst { it.staffId == record.staffId }
            if (idx >= 0) staffStore[idx] = updated
            return StaffMutationResult.Success(updated)
        }

        override suspend fun deleteStaff(staffId: String, session: UserSession): DirectoryDeleteResult {
            staffStore.removeAll { it.staffId == staffId }
            return DirectoryDeleteResult.Success
        }

        override suspend fun loadFacultyData(session: UserSession): FacultyLoadResult =
            FacultyLoadResult.Success(emptyList(), emptyList(), emptyList(), isFacultyScoped = false)

        override suspend fun createFaculty(record: FacultyRecord, photoFileName: String?, photoBytes: ByteArray?, session: UserSession): FacultyMutationResult =
            FacultyMutationResult.Success(record)

        override suspend fun updateFaculty(record: FacultyRecord, photoFileName: String?, photoBytes: ByteArray?, session: UserSession): FacultyMutationResult =
            FacultyMutationResult.Success(record)

        override suspend fun updateFacultyStatus(record: FacultyRecord, newStatus: DirectoryStatus, session: UserSession): FacultyMutationResult =
            FacultyMutationResult.Success(record)

        override suspend fun uploadFacultyDocument(record: FacultyRecord, displayName: String, fileName: String, fileBytes: ByteArray, session: UserSession): FacultyMutationResult =
            FacultyMutationResult.Success(record)

        override suspend fun deleteFaculty(facultyId: String, session: UserSession): DirectoryDeleteResult =
            DirectoryDeleteResult.Success

        override suspend fun saveFacultyStudentAssignment(studentRegNo: String, faculty: FacultyRecord, assignmentType: AssignmentType, facultyEmailOverride: String, notes: String, session: UserSession): AssignmentMutationResult =
            AssignmentMutationResult.Error(false, "Unused")

        override suspend fun deleteFacultyStudentAssignment(assignmentId: String, facultyName: String, session: UserSession): DirectoryDeleteResult =
            DirectoryDeleteResult.Success

        override suspend fun downloadStorageBytes(fileName: String, fileRefOrBase64: String): DirectoryBytesResult =
            DirectoryBytesResult.Success(fileName, byteArrayOf(1))
    }
}
