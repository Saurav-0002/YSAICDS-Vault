package edu.shoolini.ysaicds.vault.feature.students

import edu.shoolini.ysaicds.vault.core.model.AppRole
import edu.shoolini.ysaicds.vault.core.model.StudentCategory
import edu.shoolini.ysaicds.vault.core.model.StudentRecord
import edu.shoolini.ysaicds.vault.core.model.StudentStatus
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.data.repository.StudentDeleteResult
import edu.shoolini.ysaicds.vault.data.repository.StudentListResult
import edu.shoolini.ysaicds.vault.data.repository.StudentMutationResult
import edu.shoolini.ysaicds.vault.data.repository.StudentRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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
class StudentManagementViewModelTest {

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
    fun `loads ug and pg lists filters and paginates`() = runTest {
        val fakeRepo = FakeStudentRepository(
            ugSeed = (1..22).map { i ->
                StudentRecord(
                    regNo = "UG2026${i.toString().padStart(2, '0')}",
                    rollNo = "R-$i",
                    name = "UG Student $i",
                    type = StudentCategory.UG,
                    programme = if (i % 2 == 0) "B.Tech CSE" else "BCA",
                    semester = "2",
                    batch = "2026-2030"
                )
            },
            pgSeed = listOf(
                StudentRecord(
                    regNo = "PG202601",
                    name = "Isha Sharma",
                    type = StudentCategory.PG,
                    programme = "M.Tech Data Science",
                    semester = "1",
                    batch = "2026-2028"
                )
            )
        )
        val vm = StudentManagementViewModel(fakeRepo)
        val admin = sessionFor(AppRole.SUPER_ADMIN)

        vm.ensureLoaded(StudentCategory.UG, admin)
        assertEquals(20, vm.uiState.value.pagedStudents.items.size)
        assertEquals(2, vm.uiState.value.pagedStudents.totalPages)

        vm.nextPage()
        assertEquals(2, vm.uiState.value.currentPage)
        assertEquals(2, vm.uiState.value.pagedStudents.items.size)

        vm.onProgrammeFilterChanged("BCA")
        assertEquals(1, vm.uiState.value.currentPage)
        assertEquals(11, vm.uiState.value.pagedStudents.totalFilteredCount)

        vm.ensureLoaded(StudentCategory.PG, admin)
        assertEquals(StudentCategory.PG, vm.uiState.value.activeCategory)
        assertEquals(1, vm.uiState.value.allStudents.size)
    }

    @Test
    fun `rbac blocks read_only faculty and staff from creating editing or deleting`() = runTest {
        val fakeRepo = FakeStudentRepository(
            ugSeed = listOf(
                StudentRecord(regNo = "UG100", name = "Assigned Student", type = StudentCategory.UG)
            )
        )
        val vm = StudentManagementViewModel(fakeRepo)

        listOf(AppRole.READ_ONLY, AppRole.FACULTY, AppRole.STAFF).forEach { role ->
            val session = sessionFor(role)
            vm.ensureLoaded(StudentCategory.UG, session)
            val student = vm.uiState.value.allStudents.first()

            vm.openAddStudent(StudentCategory.UG, session)
            assertNull(vm.uiState.value.editorMode)

            vm.openEditStudent(student, session)
            assertNull(vm.uiState.value.editorMode)

            vm.updateStudentStatus(student, StudentStatus.INACTIVE, session)
            vm.requestDeleteStudent(student, session)
            assertNull(vm.uiState.value.pendingDeleteStudent)

            assertEquals(0, fakeRepo.createCalls)
            assertEquals(0, fakeRepo.updateCalls)
            assertEquals(0, fakeRepo.statusCalls)
            assertEquals(0, fakeRepo.deleteCalls)
        }
    }

    @Test
    fun `admin create edit status update and delete succeed and notify dashboard refresh`() = runTest {
        val fakeRepo = FakeStudentRepository()
        var dashboardRefreshCount = 0
        val vm = StudentManagementViewModel(fakeRepo) {
            dashboardRefreshCount++
        }
        val deptAdmin = sessionFor(AppRole.DEPT_ADMIN)

        vm.ensureLoaded(StudentCategory.PG, deptAdmin)
        vm.openAddStudent(StudentCategory.PG, deptAdmin)
        assertNotNull(vm.uiState.value.editorMode)

        // Validation guard: invalid date rejected before repository
        vm.saveStudent(
            regNo = "PG202699",
            rollNo = "",
            name = "Neha Verma",
            programme = "M.Sc AI",
            semester = "1",
            batch = "2026-2028",
            mobile = "9999999999",
            email = "neha@shooliniuniversity.com",
            admissionDate = "12-08-2026",
            status = StudentStatus.ACTIVE,
            session = deptAdmin
        )
        assertEquals(0, fakeRepo.createCalls)
        assertTrue(vm.uiState.value.mutationError.orEmpty().contains("YYYY-MM-DD"))

        // Valid creation
        vm.saveStudent(
            regNo = "PG202699",
            rollNo = "",
            name = "Neha Verma",
            programme = "M.Sc AI",
            semester = "1",
            batch = "2026-2028",
            mobile = "9999999999",
            email = "neha@shooliniuniversity.com",
            admissionDate = "2026-08-12",
            status = StudentStatus.ACTIVE,
            session = deptAdmin
        )
        assertEquals(1, fakeRepo.createCalls)
        assertEquals(1, vm.uiState.value.allStudents.size)
        assertNull(vm.uiState.value.editorMode)
        assertEquals(1, dashboardRefreshCount)

        // Status management
        val created = vm.uiState.value.allStudents.first()
        vm.updateStudentStatus(created, StudentStatus.INACTIVE, deptAdmin)
        assertEquals(1, fakeRepo.statusCalls)
        assertEquals(StudentStatus.INACTIVE, vm.uiState.value.allStudents.first().status)
        assertEquals(2, dashboardRefreshCount)

        // Edit
        vm.openEditStudent(vm.uiState.value.allStudents.first(), deptAdmin)
        vm.saveStudent(
            regNo = "PG202699",
            rollNo = "",
            name = "Neha S. Verma",
            programme = "M.Sc AI & DS",
            semester = "2",
            batch = "2026-2028",
            mobile = "9999999999",
            email = "neha@shooliniuniversity.com",
            admissionDate = "2026-08-12",
            status = StudentStatus.INACTIVE,
            session = deptAdmin
        )
        assertEquals(1, fakeRepo.updateCalls)
        assertEquals("Neha S. Verma", vm.uiState.value.allStudents.first().name)
        assertEquals(3, dashboardRefreshCount)

        // Delete
        vm.requestDeleteStudent(vm.uiState.value.allStudents.first(), deptAdmin)
        vm.confirmDeleteStudent(deptAdmin)
        assertEquals(1, fakeRepo.deleteCalls)
        assertTrue(vm.uiState.value.allStudents.isEmpty())
        assertEquals(4, dashboardRefreshCount)
    }

    private fun sessionFor(role: AppRole) = UserSession(
        userId = "id-${role.wireValue}",
        email = "${role.wireValue}@shooliniuniversity.com",
        fullName = role.displayLabel,
        role = role,
        status = "active"
    )

    private class FakeStudentRepository(
        ugSeed: List<StudentRecord> = emptyList(),
        pgSeed: List<StudentRecord> = emptyList()
    ) : StudentRepository {
        private val store = (ugSeed + pgSeed).toMutableList()
        var createCalls = 0
        var updateCalls = 0
        var statusCalls = 0
        var deleteCalls = 0

        override suspend fun getStudents(
            category: StudentCategory,
            session: UserSession
        ): StudentListResult {
            return StudentListResult.Success(store.filter { it.type == category })
        }

        override suspend fun createStudent(
            student: StudentRecord,
            session: UserSession
        ): StudentMutationResult {
            createCalls++
            store.add(student)
            return StudentMutationResult.Success(student)
        }

        override suspend fun updateStudent(
            student: StudentRecord,
            session: UserSession
        ): StudentMutationResult {
            updateCalls++
            val idx = store.indexOfFirst { it.regNo == student.regNo }
            if (idx >= 0) store[idx] = student
            return StudentMutationResult.Success(student)
        }

        override suspend fun updateStudentStatus(
            student: StudentRecord,
            newStatus: StudentStatus,
            session: UserSession
        ): StudentMutationResult {
            statusCalls++
            val updated = student.copy(status = newStatus)
            val idx = store.indexOfFirst { it.regNo == student.regNo }
            if (idx >= 0) store[idx] = updated
            return StudentMutationResult.Success(updated)
        }

        override suspend fun deleteStudent(
            regNo: String,
            category: StudentCategory,
            session: UserSession
        ): StudentDeleteResult {
            deleteCalls++
            store.removeAll { it.regNo == regNo }
            return StudentDeleteResult.Success
        }
    }
}
