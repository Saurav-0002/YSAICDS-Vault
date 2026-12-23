package edu.shoolini.ysaicds.vault.feature.operations

import edu.shoolini.ysaicds.vault.core.model.AppRole
import edu.shoolini.ysaicds.vault.core.model.DepartmentDeadline
import edu.shoolini.ysaicds.vault.core.model.DepartmentNotice
import edu.shoolini.ysaicds.vault.core.model.DepartmentTemplateRecord
import edu.shoolini.ysaicds.vault.core.model.DirectoryStudentRef
import edu.shoolini.ysaicds.vault.core.model.FacultyRecord
import edu.shoolini.ysaicds.vault.core.model.FullActivityLogRecord
import edu.shoolini.ysaicds.vault.core.model.GlobalSearchKind
import edu.shoolini.ysaicds.vault.core.model.PermissionCatalog
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.data.repository.ActivityLogsLoadResult
import edu.shoolini.ysaicds.vault.data.repository.DirectoryBytesResult
import edu.shoolini.ysaicds.vault.data.repository.GlobalSearchLoadResult
import edu.shoolini.ysaicds.vault.data.repository.NoticesLoadResult
import edu.shoolini.ysaicds.vault.data.repository.NoticesMutationResult
import edu.shoolini.ysaicds.vault.data.repository.OperationsRepository
import edu.shoolini.ysaicds.vault.data.repository.TemplatesLoadResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class OperationsViewModelTest {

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
    fun `notices unread indicator updates when opened and only admins can post`() = runTest {
        val repo = FakeOpsRepo()
        val vm = OperationsViewModel(repo)
        val faculty = UserSession("f1", "fac@shoolini.edu", "Faculty", AppRole.FACULTY, "active")
        val admin = UserSession("a1", "admin@shoolini.edu", "Dept Admin", AppRole.DEPT_ADMIN, "active")

        vm.loadNoticesAndDeadlines(faculty)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.unreadNotificationsCount) // 1 notice + 1 deadline

        vm.createOrUpdateNotice(null, "Unauthorized", "Desc", "General", "", faculty)
        assertEquals("Access denied: Only administrators can post notices.", vm.uiState.value.actionMessage)

        vm.openNoticesSheet(admin)
        advanceUntilIdle()
        assertEquals(0, vm.uiState.value.unreadNotificationsCount)

        vm.createOrUpdateNotice(null, "DRC Schedule", "Friday 2 PM", "PhD", "2026-12-20", admin)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.notices.size)
    }

    @Test
    fun `activity logs reject non-super-admin and global search respects faculty scope`() = runTest {
        val repo = FakeOpsRepo()
        val vm = OperationsViewModel(repo)
        val faculty = UserSession("f1", "anurag@shoolini.edu", "Dr. Anurag", AppRole.FACULTY, "active")
        val superAdmin = UserSession("s1", "saurabhsharma7707@gmail.com", "Super Admin", AppRole.SUPER_ADMIN, "active")

        vm.openActivityLogsSheet(faculty)
        assertTrue(!vm.uiState.value.showActivityLogsSheet)

        vm.openGlobalSearch(faculty)
        advanceUntilIdle()
        vm.onGlobalSearchKindSelected(GlobalSearchKind.FACULTY)
        assertEquals(listOf("SU200"), vm.uiState.value.globalSearchResults.map { it.id })

        vm.openActivityLogsSheet(superAdmin)
        advanceUntilIdle()
        assertEquals(1, vm.uiState.value.filteredActivityLogs.size)
    }

    @Test
    fun `notice mutations enforce admin_settings_modify granular permission across roles`() = runTest {
        val repo = FakeOpsRepo()
        val vm = OperationsViewModel(repo)
        val staffAllowed = UserSession(
            userId = "st-set",
            email = "st-set@shoolini.edu",
            fullName = "Staff With Settings Perm",
            role = AppRole.STAFF,
            status = "active",
            permissions = PermissionCatalog.resolveEffectivePermissions(
                AppRole.STAFF,
                mapOf("admin.settings.modify" to true)
            )
        )
        val deptAdminDenied = UserSession(
            userId = "da-nop",
            email = "da-nop@shoolini.edu",
            fullName = "Dept Admin Without Settings Perm",
            role = AppRole.DEPT_ADMIN,
            status = "active",
            permissions = PermissionCatalog.resolveEffectivePermissions(
                AppRole.DEPT_ADMIN,
                mapOf("admin.settings.modify" to false)
            )
        )

        vm.loadNoticesAndDeadlines(staffAllowed)
        advanceUntilIdle()
        vm.createOrUpdateNotice(null, "Allowed Notice", "Body", "General", "", staffAllowed)
        advanceUntilIdle()
        assertEquals(2, vm.uiState.value.notices.size)

        vm.createOrUpdateNotice(null, "Blocked Notice", "Body", "General", "", deptAdminDenied)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.actionMessage?.contains("Access denied") == true)
        assertEquals(2, vm.uiState.value.notices.size)

        vm.deleteNotice(vm.uiState.value.notices.first(), deptAdminDenied)
        advanceUntilIdle()
        assertTrue(vm.uiState.value.actionMessage?.contains("Access denied") == true)
        assertEquals(2, vm.uiState.value.notices.size)
    }

    private class FakeOpsRepo : OperationsRepository {
        private var notices = listOf(
            DepartmentNotice("n1", "Semester Registration", "Open till Monday", "Academic", "2026-12-10")
        )
        private val deadlines = listOf(
            DepartmentDeadline("d1", "Progress Report Due", "2026-12-30")
        )

        override suspend fun loadTemplates(session: UserSession): TemplatesLoadResult =
            TemplatesLoadResult.Success(
                listOf(DepartmentTemplateRecord("T1", "Bonafide Template", "bonafide"))
            )

        override suspend fun downloadTemplateBytes(template: DepartmentTemplateRecord): DirectoryBytesResult =
            DirectoryBytesResult.Success("${template.name}.docx", byteArrayOf(1, 2, 3))

        override suspend fun loadNoticesAndDeadlines(session: UserSession): NoticesLoadResult =
            NoticesLoadResult.Success(notices, deadlines)

        override suspend fun saveNotices(notices: List<DepartmentNotice>, session: UserSession): NoticesMutationResult {
            this.notices = notices
            return NoticesMutationResult.Success(notices)
        }

        override suspend fun loadActivityLogs(session: UserSession): ActivityLogsLoadResult =
            ActivityLogsLoadResult.Success(
                listOf(FullActivityLogRecord(1L, "Super Admin", "saurabhsharma7707@gmail.com", "USER_LOGIN", "Signed in", "2026-12-13"))
            )

        override suspend fun loadGlobalSearchCorpus(session: UserSession): GlobalSearchLoadResult {
            val allFac = listOf(
                FacultyRecord(facultyId = "SU120", name = "Prof. Pankaj", email = "pankaj@shoolini.edu"),
                FacultyRecord(facultyId = "SU200", name = "Dr. Anurag", email = "anurag@shoolini.edu")
            )
            val scopedFac = if (session.role == AppRole.FACULTY) {
                allFac.filter { it.email.equals(session.email, ignoreCase = true) }
            } else {
                allFac
            }
            return GlobalSearchLoadResult.Success(
                students = listOf(DirectoryStudentRef("PHD2024", "Sonu", "PhD")),
                faculty = scopedFac,
                staff = emptyList(),
                documents = emptyList(),
                templates = emptyList(),
                notices = notices
            )
        }
    }
}
