package edu.shoolini.ysaicds.vault.feature.faculty

import edu.shoolini.ysaicds.vault.core.model.AppRole
import edu.shoolini.ysaicds.vault.core.model.AssignmentType
import edu.shoolini.ysaicds.vault.core.model.DirectoryStatus
import edu.shoolini.ysaicds.vault.core.model.DirectoryStudentRef
import edu.shoolini.ysaicds.vault.core.model.FacultyRecord
import edu.shoolini.ysaicds.vault.core.model.FacultyStaffProcessor
import edu.shoolini.ysaicds.vault.core.model.FacultyStudentAssignmentRecord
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
class FacultyManagementViewModelTest {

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
    fun `faculty role sees only own profile and cannot invoke write operations`() = runTest {
        val repo = FakeFacultyStaffRepository()
        val vm = FacultyManagementViewModel(repository = repo)
        val facultySession = UserSession("fac-uid", "anurag@shooliniuniversity.com", "Dr. Anurag Rana", AppRole.FACULTY, "active")

        vm.ensureLoaded(facultySession)
        advanceUntilIdle()

        val state = vm.uiState.value
        assertTrue(state.isFacultyScoped)
        assertEquals(listOf("SU200"), state.filteredFaculty.map { it.facultyId })
        assertEquals(1, state.students.size)

        vm.openAddFaculty(facultySession)
        assertNull(vm.uiState.value.editorMode)

        vm.openAssignStudentDialog(state.filteredFaculty.first(), facultySession)
        assertNull(vm.uiState.value.showAssignmentDialogFor)

        vm.saveAssignment(
            studentRegNo = "PHD2024001",
            faculty = state.filteredFaculty.first(),
            assignmentType = AssignmentType.ACADEMIC_ASSIGNMENT,
            facultyEmailOverride = "",
            notes = "",
            session = facultySession
        )
        assertEquals("Access denied: Only administrators can map students.", vm.uiState.value.mutationError)
    }

    @Test
    fun `read only and staff roles are blocked from faculty edits and mappings`() = runTest {
        val repo = FakeFacultyStaffRepository()
        val vm = FacultyManagementViewModel(repository = repo)
        val readOnly = UserSession("ro-1", "ro@shoolini.edu", "Viewer", AppRole.READ_ONLY, "active")
        val staff = UserSession("st-1", "st@shoolini.edu", "Staff", AppRole.STAFF, "active")

        vm.ensureLoaded(readOnly)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.filteredFaculty.size)

        val target = vm.uiState.value.filteredFaculty.first()
        vm.openEditFaculty(target, readOnly)
        assertNull(vm.uiState.value.editorMode)

        vm.updateFacultyStatus(target, DirectoryStatus.INACTIVE, staff)
        assertEquals("Access denied: Read-only permissions cannot update status.", vm.uiState.value.actionMessage)

        vm.requestDeleteFaculty(target, readOnly)
        assertNull(vm.uiState.value.pendingDeleteFaculty)
    }

    @Test
    fun `super admin manages faculty CRUD photos PhD counts and student assignments`() = runTest {
        val repo = FakeFacultyStaffRepository()
        var dashboardRefreshCount = 0
        val vm = FacultyManagementViewModel(
            repository = repo,
            onDirectoryChanged = { dashboardRefreshCount++ }
        )
        val admin = UserSession("sa-1", "saurabhsharma7707@gmail.com", "Super Admin", AppRole.SUPER_ADMIN, "active")

        vm.ensureLoaded(admin)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.filteredFaculty.size)

        // Create new faculty with photo
        vm.openAddFaculty(admin)
        vm.saveFaculty(
            facultyId = "SU999",
            name = "Dr. Kavita Mehta",
            facultyType = "CSE",
            department = "CSE",
            designation = "Associate Professor",
            qualification = "Ph.D.",
            specialization = "AI",
            email = "kavita@shooliniuniversity.com",
            mobile = "9876543210",
            officeDetails = "Block C",
            joiningDate = "2023-07-15",
            tNo = "15",
            srNo = "15",
            status = DirectoryStatus.ACTIVE,
            photoFileName = "avatar.png",
            photoBytes = byteArrayOf(1, 2, 3),
            session = admin
        )
        advanceUntilIdle()

        val created = vm.uiState.value.allFaculty.firstOrNull { it.facultyId == "SU999" }
        assertNotNull(created)
        assertNotNull(vm.uiState.value.photoBytesFor(created!!))

        // Map a PhD student as Research Supervisor and verify PhD scholar count increments
        vm.openAssignStudentDialog(created, admin)
        vm.saveAssignment(
            studentRegNo = "PHD2024001",
            faculty = created,
            assignmentType = AssignmentType.RESEARCH_SUPERVISOR,
            facultyEmailOverride = created.email,
            notes = "RGC Lead",
            session = admin
        )
        advanceUntilIdle()

        val summary = vm.uiState.value.summaryFor(created)
        assertEquals(1, summary.researchSupervisorAssignments.size)
        assertEquals(1, summary.assignedPhdScholarsCount)
        assertEquals(3, created.seniorityOrder)
        assertEquals(listOf("SU120", "SU200", "SU999"), vm.uiState.value.filteredFaculty.map { it.facultyId })

        // Remove the assignment
        vm.requestDeleteAssignment(summary.researchSupervisorAssignments.first(), admin)
        vm.confirmDeleteAssignment(admin)
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.summaryFor(created).totalExplicitAssignments)
        assertTrue(dashboardRefreshCount >= 3)
    }

    private class FakeFacultyStaffRepository : FacultyStaffRepository {
        val facultyStore = mutableListOf(
            FacultyRecord(
                facultyId = "SU120",
                name = "Prof. Pankaj Vaidya",
                designation = "Professor",
                department = "CSE",
                facultyType = "CSE",
                email = "pankaj@shooliniuniversity.com",
                seniorityOrder = 1
            ),
            FacultyRecord(
                facultyId = "SU200",
                name = "Dr. Anurag Rana",
                designation = "Associate Professor",
                department = "CSE",
                facultyType = "CSE",
                email = "anurag@shooliniuniversity.com",
                seniorityOrder = 2
            )
        )
        val assignmentStore = mutableListOf(
            FacultyStudentAssignmentRecord(
                id = "asgn-1",
                studentRegNo = "PHD2024001",
                facultyId = "SU200",
                facultyEmail = "anurag@shooliniuniversity.com",
                assignmentType = AssignmentType.RESEARCH_SUPERVISOR
            )
        )
        val studentsStore = listOf(
            DirectoryStudentRef(regNo = "PHD2024001", name = "Naeem Akhtar", studentType = "PhD", supervisor = "Dr. Anurag Rana"),
            DirectoryStudentRef(regNo = "UG2025001", name = "Karan", studentType = "UG")
        )
        val staffStore = mutableListOf(
            StaffRecord(staffId = "SU251", name = "Er. Raj Kumar", designation = "Lab Technician")
        )

        override suspend fun loadFacultyData(session: UserSession): FacultyLoadResult {
            return if (session.role == AppRole.FACULTY) {
                val myAsgn = assignmentStore.filter {
                    it.facultyEmail.equals(session.email, ignoreCase = true)
                }
                val own = facultyStore.filter {
                    FacultyStaffProcessor.matchesFacultyOwner(it, session, myAsgn)
                }
                val regSet = myAsgn.map { it.studentRegNo.lowercase() }.toSet()
                FacultyLoadResult.Success(
                    faculty = own,
                    assignments = myAsgn,
                    students = studentsStore.filter { regSet.contains(it.regNo.lowercase()) },
                    isFacultyScoped = true
                )
            } else {
                FacultyLoadResult.Success(facultyStore.toList(), assignmentStore.toList(), studentsStore, isFacultyScoped = false)
            }
        }

        override suspend fun createFaculty(
            record: FacultyRecord,
            photoFileName: String?,
            photoBytes: ByteArray?,
            session: UserSession
        ): FacultyMutationResult {
            val saved = if (photoBytes != null) record.copy(photo = "sb://ysaicds-vault-documents/faculty/${record.facultyId}/photo.png") else record
            facultyStore.add(saved)
            return FacultyMutationResult.Success(saved)
        }

        override suspend fun updateFaculty(
            record: FacultyRecord,
            photoFileName: String?,
            photoBytes: ByteArray?,
            session: UserSession
        ): FacultyMutationResult {
            val idx = facultyStore.indexOfFirst { it.facultyId == record.facultyId }
            if (idx >= 0) facultyStore[idx] = record
            return FacultyMutationResult.Success(record)
        }

        override suspend fun updateFacultyStatus(record: FacultyRecord, newStatus: DirectoryStatus, session: UserSession): FacultyMutationResult {
            val updated = record.copy(status = newStatus)
            val idx = facultyStore.indexOfFirst { it.facultyId == record.facultyId }
            if (idx >= 0) facultyStore[idx] = updated
            return FacultyMutationResult.Success(updated)
        }

        override suspend fun uploadFacultyDocument(
            record: FacultyRecord,
            displayName: String,
            fileName: String,
            fileBytes: ByteArray,
            session: UserSession
        ): FacultyMutationResult {
            val doc = PersonDocumentRef(id = 1L, name = displayName, fileRef = "sb://ysaicds-vault-documents/faculty/${record.facultyId}/$fileName")
            val updated = record.copy(documents = record.documents + doc)
            return FacultyMutationResult.Success(updated)
        }

        override suspend fun deleteFaculty(facultyId: String, session: UserSession): DirectoryDeleteResult {
            facultyStore.removeAll { it.facultyId == facultyId }
            return DirectoryDeleteResult.Success
        }

        override suspend fun saveFacultyStudentAssignment(
            studentRegNo: String,
            faculty: FacultyRecord,
            assignmentType: AssignmentType,
            facultyEmailOverride: String,
            notes: String,
            session: UserSession
        ): AssignmentMutationResult {
            val record = FacultyStudentAssignmentRecord(
                id = "asgn-${assignmentStore.size + 1}",
                studentRegNo = studentRegNo,
                facultyId = faculty.facultyId,
                facultyEmail = facultyEmailOverride.ifBlank { faculty.email },
                assignmentType = assignmentType,
                notes = notes
            )
            assignmentStore.add(record)
            return AssignmentMutationResult.Success(record)
        }

        override suspend fun deleteFacultyStudentAssignment(assignmentId: String, facultyName: String, session: UserSession): DirectoryDeleteResult {
            assignmentStore.removeAll { it.id == assignmentId }
            return DirectoryDeleteResult.Success
        }

        override suspend fun loadStaffDirectory(session: UserSession): StaffLoadResult =
            StaffLoadResult.Success(staffStore.toList())

        override suspend fun createStaff(record: StaffRecord, session: UserSession): StaffMutationResult =
            StaffMutationResult.Success(record)

        override suspend fun updateStaff(record: StaffRecord, session: UserSession): StaffMutationResult =
            StaffMutationResult.Success(record)

        override suspend fun updateStaffStatus(record: StaffRecord, newStatus: DirectoryStatus, session: UserSession): StaffMutationResult =
            StaffMutationResult.Success(record.copy(status = newStatus))

        override suspend fun uploadStaffDocument(record: StaffRecord, displayName: String, fileName: String, fileBytes: ByteArray, session: UserSession): StaffMutationResult =
            StaffMutationResult.Success(record)

        override suspend fun deleteStaff(staffId: String, session: UserSession): DirectoryDeleteResult =
            DirectoryDeleteResult.Success

        override suspend fun downloadStorageBytes(fileName: String, fileRefOrBase64: String): DirectoryBytesResult =
            DirectoryBytesResult.Success(fileName, byteArrayOf(1, 2, 3))
    }
}
