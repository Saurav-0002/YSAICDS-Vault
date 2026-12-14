package edu.shoolini.ysaicds.vault.feature.dashboard

import edu.shoolini.ysaicds.vault.core.model.ActivityLogDto
import edu.shoolini.ysaicds.vault.core.model.AppRole
import edu.shoolini.ysaicds.vault.core.model.AppSettingDto
import edu.shoolini.ysaicds.vault.core.model.DashboardStatistics
import edu.shoolini.ysaicds.vault.core.model.DocumentSummaryDto
import edu.shoolini.ysaicds.vault.core.model.FacultyAssignmentDto
import edu.shoolini.ysaicds.vault.core.model.FacultySummaryDto
import edu.shoolini.ysaicds.vault.core.model.StaffSummaryDto
import edu.shoolini.ysaicds.vault.core.model.StudentSummaryDto
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.data.repository.DashboardRepository
import edu.shoolini.ysaicds.vault.data.repository.DashboardResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DashboardViewModelTest {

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
    fun `fromRows aggregates ug pg active phd faculty staff documents and hides logs for non super admin`() {
        val students = listOf(
            StudentSummaryDto("UG01", "UG", "active"),
            StudentSummaryDto("UG02", "ug", "active"),
            StudentSummaryDto("PG01", "PG", "active"),
            StudentSummaryDto("PHD01", "PhD", "active"),
            StudentSummaryDto("PHD02", "PhD", ""),
            StudentSummaryDto("PHD03", "PhD", "passed_out")
        )
        val faculty = listOf(FacultySummaryDto("F01"), FacultySummaryDto("F02"))
        val staff = listOf(StaffSummaryDto("S01"))
        val docs = listOf(DocumentSummaryDto("D01", "rac", "PHD01"))
        val logs = listOf(ActivityLogDto(1L, "Admin", "USER_LOGIN", "Details", "2026-12-12"))
        val settings = listOf(
            AppSettingDto("notices", JsonArray(listOf(JsonPrimitive("Notice 1"), JsonPrimitive("Notice 2"))))
        )

        val adminStats = DashboardStatistics.fromRows(
            students = students,
            faculty = faculty,
            staff = staff,
            documents = docs,
            logs = logs,
            settings = settings,
            role = AppRole.SUPER_ADMIN,
            timestampMs = 5000L
        )

        assertEquals(2, adminStats.ugStudentsCount)
        assertEquals(1, adminStats.pgStudentsCount)
        assertEquals(2, adminStats.activePhdScholarsCount)
        assertEquals(3, adminStats.totalPhdScholarsCount)
        assertEquals(1, adminStats.archivedPhdScholarsCount)
        assertEquals(5, adminStats.totalStudentsCount)
        assertEquals(2, adminStats.facultyCount)
        assertEquals(1, adminStats.staffCount)
        assertEquals(1, adminStats.documentsCount)
        assertEquals(2, adminStats.noticesCount)
        assertEquals(1, adminStats.recentLogs.size)
        assertFalse(adminStats.isFacultyScoped)
        assertFalse(adminStats.isAllEmpty)

        val facultyStats = DashboardStatistics.fromRows(
            students = students.take(2),
            faculty = faculty,
            staff = staff,
            documents = docs,
            assignments = listOf(
                FacultyAssignmentDto("A1", "UG01", "academic_assignment"),
                FacultyAssignmentDto("A2", "UG02", "research_supervisor")
            ),
            logs = logs,
            role = AppRole.FACULTY
        )
        assertTrue(facultyStats.isFacultyScoped)
        assertEquals(2, facultyStats.assignedStudentsCount)
        assertTrue(facultyStats.recentLogs.isEmpty())
    }

    @Test
    fun `ensureLoaded fetches once per user and refresh forces reload`() = runTest {
        val repo = FakeDashboardRepository(
            nextResult = DashboardResult.Success(
                DashboardStatistics(ugStudentsCount = 10, activePhdScholarsCount = 86, facultyCount = 47)
            )
        )
        val vm = DashboardViewModel(repo)
        val session = sampleSession(AppRole.SUPER_ADMIN)

        vm.ensureLoaded(session)
        assertEquals(1, repo.calls)
        assertNotNull(vm.uiState.value.statistics)
        assertEquals(86, vm.uiState.value.statistics?.activePhdScholarsCount)

        vm.ensureLoaded(session)
        assertEquals(1, repo.calls)

        vm.refresh(session)
        assertEquals(2, repo.calls)

        vm.clear()
        assertNull(vm.uiState.value.statistics)
        assertNull(vm.uiState.value.loadedForUserId)
    }

    @Test
    fun `empty and error and unauthorized states map cleanly`() = runTest {
        val repo = FakeDashboardRepository(
            nextResult = DashboardResult.Success(DashboardStatistics())
        )
        val vm = DashboardViewModel(repo)
        val session = sampleSession(AppRole.READ_ONLY)

        vm.ensureLoaded(session)
        assertTrue(vm.uiState.value.statistics?.isAllEmpty == true)

        repo.nextResult = DashboardResult.Error(isNetwork = true, message = "Offline")
        vm.refresh(session)
        assertTrue(vm.uiState.value.isNetworkError)
        assertEquals("Offline", vm.uiState.value.errorMessage)

        repo.nextResult = DashboardResult.Unauthorized("Session invalid")
        vm.refresh(session)
        assertTrue(vm.uiState.value.isUnauthorized)
    }

    private fun sampleSession(role: AppRole) = UserSession(
        userId = "u-${role.wireValue}",
        email = "user@shooliniuniversity.com",
        fullName = "Test User",
        role = role,
        status = "active"
    )

    private class FakeDashboardRepository(
        var nextResult: DashboardResult
    ) : DashboardRepository {
        var calls = 0
        override suspend fun loadDashboardStats(session: UserSession): DashboardResult {
            calls++
            return nextResult
        }
    }
}
