package edu.shoolini.ysaicds.vault.feature.users

import edu.shoolini.ysaicds.vault.core.model.AccountSetupMode
import edu.shoolini.ysaicds.vault.core.model.AppRole
import edu.shoolini.ysaicds.vault.core.model.CreateUserAccountRequest
import edu.shoolini.ysaicds.vault.core.model.DirectoryPickOption
import edu.shoolini.ysaicds.vault.core.model.PermissionAuditLogRecord
import edu.shoolini.ysaicds.vault.core.model.StudentPortalData
import edu.shoolini.ysaicds.vault.core.model.UpdateUserAccountRequest
import edu.shoolini.ysaicds.vault.core.model.UserPermissionFilter
import edu.shoolini.ysaicds.vault.core.model.UserProfile
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.data.repository.DirectoryBytesResult
import edu.shoolini.ysaicds.vault.data.repository.PermissionHistoryResult
import edu.shoolini.ysaicds.vault.data.repository.StudentPortalResult
import edu.shoolini.ysaicds.vault.data.repository.UserActionResult
import edu.shoolini.ysaicds.vault.data.repository.UserListResult
import edu.shoolini.ysaicds.vault.data.repository.UserManagementRepository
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
class UserManagementViewModelTest {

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
    fun `loadUsers populates stats and filters by query, role, and status`() = runTest {
        val repo = FakeUserManagementRepository(
            users = listOf(
                UserProfile(
                    id = "1",
                    email = "fac1@shooliniuniversity.com",
                    fullName = "Dr. Anurag Rana",
                    role = "faculty",
                    status = "active",
                    username = "SU5147",
                    employeeId = "SU5147",
                    linkedFacultyId = "SU5147"
                ),
                UserProfile(
                    id = "2",
                    email = "staff1@shooliniuniversity.com",
                    fullName = "Rajesh Kumar",
                    role = "staff",
                    status = "inactive",
                    username = "SU6201",
                    employeeId = "SU6201",
                    linkedStaffId = "SU6201"
                ),
                UserProfile(
                    id = "3",
                    email = "stu1@shooliniuniversity.com",
                    fullName = "Aarav Sharma",
                    role = "student",
                    status = "active",
                    username = "24BCA001",
                    linkedStudentRegNo = "24BCA001"
                )
            )
        )

        val vm = UserManagementViewModel(repo)
        val session = superAdminSession()
        vm.ensureLoaded(session)

        assertEquals(3, vm.uiState.value.totalCount)
        assertEquals(2, vm.uiState.value.activeCount)
        assertEquals(1, vm.uiState.value.facultyCount)
        assertEquals(1, vm.uiState.value.staffCount)
        assertEquals(1, vm.uiState.value.studentCount)

        vm.onSearchQueryChanged("SU5147")
        assertEquals(1, vm.uiState.value.filteredUsers.size)
        assertEquals("SU5147", vm.uiState.value.filteredUsers.first().effectiveUsername)

        vm.onSearchQueryChanged("")
        vm.onRoleFilterSelected(AppRole.STUDENT)
        assertEquals(1, vm.uiState.value.filteredUsers.size)
        assertEquals("24BCA001", vm.uiState.value.filteredUsers.first().effectiveUsername)

        vm.onRoleFilterSelected(null)
        vm.onStatusFilterSelected("inactive")
        assertEquals(1, vm.uiState.value.filteredUsers.size)
        assertEquals("SU6201", vm.uiState.value.filteredUsers.first().effectiveUsername)
    }

    @Test
    fun `createUser sends request, clears dialog, and reloads directory`() = runTest {
        val repo = FakeUserManagementRepository()
        val vm = UserManagementViewModel(repo)
        val session = superAdminSession()

        vm.openCreateDialog(AppRole.FACULTY)
        assertEquals(AppRole.FACULTY, vm.uiState.value.createInitialRole)

        vm.createUser(
            CreateUserAccountRequest(
                role = AppRole.FACULTY,
                fullName = "Dr. Test Faculty",
                officialEmail = "test.faculty@shooliniuniversity.com",
                employeeId = "SU5999",
                username = "SU5999",
                setupMode = AccountSetupMode.PASSWORD,
                password = "Password123"
            ),
            session = session
        )

        assertNull(vm.uiState.value.createInitialRole)
        assertEquals("SU5999", repo.lastCreated?.username)
        assertTrue(vm.uiState.value.actionMessage.orEmpty().contains("SU5999"))
    }

    @Test
    fun `unauthorized role receives error when loading users`() = runTest {
        val repo = FakeUserManagementRepository()
        val vm = UserManagementViewModel(repo)
        vm.ensureLoaded(
            UserSession(
                userId = "u2",
                email = "fac@shoolini.com",
                fullName = "Faculty",
                role = AppRole.FACULTY,
                status = "active"
            )
        )

        assertTrue(vm.uiState.value.isUnauthorized)
    }

    @Test
    fun `createUser error keeps dialog open and exposes dialogErrorMessage`() = runTest {
        val repo = FakeUserManagementRepository(
            createError = "Employee ID \"SU5147\" is already linked to another user account."
        )
        val vm = UserManagementViewModel(repo)
        val session = superAdminSession()

        vm.openCreateDialog(AppRole.FACULTY)
        vm.createUser(
            CreateUserAccountRequest(
                role = AppRole.FACULTY,
                fullName = "Dr. Duplicate",
                officialEmail = "dup@shooliniuniversity.com",
                employeeId = "SU5147",
                username = "SU5147",
                setupMode = AccountSetupMode.PASSWORD,
                password = "Password123"
            ),
            session = session
        )

        assertEquals(AppRole.FACULTY, vm.uiState.value.createInitialRole)
        assertEquals(
            "Employee ID \"SU5147\" is already linked to another user account.",
            vm.uiState.value.dialogErrorMessage
        )

        vm.clearDialogError()
        assertNull(vm.uiState.value.dialogErrorMessage)
    }

    @Test
    fun `permission actions update, copy, reset, revoke and load history`() = runTest {
        val u1 = UserProfile(
            id = "u-1",
            email = "staff1@shooliniuniversity.com",
            fullName = "Staff One",
            role = "staff",
            status = "active",
            username = "SU6001",
            hasCustomPermissions = true,
            permissions = mapOf("phd.view" to true, "phd.edit" to true)
        )
        val u2 = UserProfile(
            id = "u-2",
            email = "staff2@shooliniuniversity.com",
            fullName = "Staff Two",
            role = "staff",
            status = "active",
            username = "SU6002",
            hasCustomPermissions = false
        )
        val repo = FakeUserManagementRepository(users = listOf(u1, u2))
        val vm = UserManagementViewModel(repo)
        val session = superAdminSession()
        vm.ensureLoaded(session)

        vm.onPermissionFilterSelected(UserPermissionFilter.CUSTOM_ONLY)
        assertEquals(1, vm.uiState.value.filteredUsers.size)
        assertEquals("SU6001", vm.uiState.value.filteredUsers.first().effectiveUsername)
        vm.onPermissionFilterSelected(UserPermissionFilter.ALL)

        vm.saveUserPermissions(u2, "custom", mapOf("phd.view" to true, "students.add" to true), session)
        assertEquals("u-2", repo.lastPermUserId)
        assertNull(vm.uiState.value.configuringPermissionsUser)

        vm.copyUserPermissions(u2, "u-1", session)
        assertEquals("u-1", repo.lastCopySourceId)

        vm.resetUserPermissions(u1, session)
        assertEquals("u-1", repo.lastResetUserId)

        vm.requestRevokePermissions(u1)
        vm.confirmRevokeUserPermissions(session)
        assertEquals("u-1", repo.lastRevokeUserId)
        assertNull(vm.uiState.value.revokingPermissionsUser)

        vm.openPermissionHistory(u1)
        assertEquals(1, vm.uiState.value.permissionHistory.size)
        vm.closePermissionHistory()
    }

    private fun superAdminSession() = UserSession(
        userId = "sa-1",
        email = "saurabhsharma7707@gmail.com",
        fullName = "Saurav Sharma",
        role = AppRole.SUPER_ADMIN,
        status = "active"
    )

    private class FakeUserManagementRepository(
        var users: List<UserProfile> = emptyList(),
        var createError: String? = null
    ) : UserManagementRepository {
        var lastCreated: CreateUserAccountRequest? = null
        var lastPermUserId: String? = null
        var lastCopySourceId: String? = null
        var lastResetUserId: String? = null
        var lastRevokeUserId: String? = null

        override suspend fun loadUsersAndDirectoryOptions(session: UserSession): UserListResult {
            if (!session.canManageUsers && !session.canManagePermissions) {
                return UserListResult.Unauthorized("Unauthorized")
            }
            return UserListResult.Success(
                users = users,
                facultyOptions = listOf(DirectoryPickOption("SU5147", "Dr. Anurag Rana")),
                staffOptions = emptyList(),
                studentOptions = listOf(DirectoryPickOption("24BCA001", "Aarav Sharma"))
            )
        }

        override suspend fun createUser(request: CreateUserAccountRequest): UserActionResult {
            lastCreated = request
            createError?.let { return UserActionResult.Error(it) }
            return UserActionResult.Success("Created account ${request.username}")
        }

        override suspend fun updateUser(request: UpdateUserAccountRequest): UserActionResult =
            UserActionResult.Success("Updated")

        override suspend fun toggleUserStatus(userId: String, nextStatus: String): UserActionResult =
            UserActionResult.Success("Status set to $nextStatus")

        override suspend fun sendInvite(userId: String): UserActionResult =
            UserActionResult.Success("Invite sent")

        override suspend fun sendPasswordReset(userId: String): UserActionResult =
            UserActionResult.Success("Reset sent")

        override suspend fun setUserPassword(userId: String, newPassword: String): UserActionResult =
            UserActionResult.Success("Password set")

        override suspend fun deleteUser(userId: String): UserActionResult =
            UserActionResult.Success("Deleted")

        override suspend fun listPermissionHistory(userId: String?, limit: Int): PermissionHistoryResult =
            PermissionHistoryResult.Success(
                listOf(
                    PermissionAuditLogRecord(
                        id = "h1",
                        adminName = "Saurav Sharma",
                        targetUserId = userId ?: "u-1",
                        targetName = "Staff One",
                        action = "UPDATE_PERMISSIONS",
                        previousPreset = "staff",
                        newPreset = "custom",
                        summary = "Updated custom permissions"
                    )
                )
            )

        override suspend fun updateUserPermissions(
            userId: String,
            preset: String,
            permissions: Map<String, Boolean>
        ): UserActionResult {
            lastPermUserId = userId
            return UserActionResult.Success("Permissions updated")
        }

        override suspend fun applyPermissionPreset(userId: String, preset: String): UserActionResult =
            UserActionResult.Success("Preset applied")

        override suspend fun copyUserPermissions(userId: String, sourceUserId: String): UserActionResult {
            lastCopySourceId = sourceUserId
            return UserActionResult.Success("Copied")
        }

        override suspend fun resetUserPermissions(userId: String): UserActionResult {
            lastResetUserId = userId
            return UserActionResult.Success("Reset")
        }

        override suspend fun revokeUserPermissions(userId: String): UserActionResult {
            lastRevokeUserId = userId
            return UserActionResult.Success("Revoked")
        }

        override suspend fun loadStudentPortal(session: UserSession): StudentPortalResult =
            StudentPortalResult.Success(StudentPortalData(null, emptyList(), emptyList(), emptyList()))

        override suspend fun downloadStorageBytes(storageRefOrPath: String): DirectoryBytesResult =
            DirectoryBytesResult.Success("test.pdf", ByteArray(0))
    }
}
