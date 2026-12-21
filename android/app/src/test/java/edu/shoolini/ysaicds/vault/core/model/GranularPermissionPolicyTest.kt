package edu.shoolini.ysaicds.vault.core.model

import edu.shoolini.ysaicds.vault.ui.navigation.RoleNavigationPolicy
import edu.shoolini.ysaicds.vault.ui.navigation.VaultDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GranularPermissionPolicyTest {

    @Test
    fun `catalog contains exact 65 atomic permissions across 8 groups A to H`() {
        assertEquals(8, PermissionCatalog.GROUPS.size)
        assertEquals(listOf("A", "B", "C", "D", "E", "F", "G", "H"), PermissionCatalog.GROUPS.map { it.id })
        assertEquals(65, PermissionCatalog.ALL_KEYS.size)
        assertEquals(65, PermissionCatalog.ALL_KEYS.toSet().size)
    }

    @Test
    fun `same role staff accounts can have independent customized permissions`() {
        val staffCertOnlyPerms = PermissionCatalog.allFalseMap().toMutableMap().apply {
            put("dashboard.view", true)
            put("students.view", true)
            put("students.profile", true)
            put("templates.view", true)
            put("templates.download", true)
        }
        val staffVaultUploaderPerms = PermissionCatalog.allFalseMap().toMutableMap().apply {
            put("dashboard.view", true)
            put("vault.view", true)
            put("vault.upload", true)
            put("vault.download", true)
            put("phd.view", true)
        }

        val staffA = UserSession(
            userId = "st-a",
            email = "a@shoolini.com",
            fullName = "Staff A",
            role = AppRole.STAFF,
            status = "active",
            permissions = PermissionCatalog.resolveEffectivePermissions(AppRole.STAFF, staffCertOnlyPerms)
        )
        val staffB = UserSession(
            userId = "st-b",
            email = "b@shoolini.com",
            fullName = "Staff B",
            role = AppRole.STAFF,
            status = "active",
            permissions = PermissionCatalog.resolveEffectivePermissions(AppRole.STAFF, staffVaultUploaderPerms)
        )

        assertTrue(staffA.canViewStudents)
        assertFalse(staffA.canUploadVaultDocs)
        assertFalse(staffA.canViewPhd)

        assertTrue(staffB.canUploadVaultDocs)
        assertTrue(staffB.canViewPhd)
        assertFalse(staffB.canViewStudents)
        assertFalse(staffB.canDeleteVaultDocs)

        assertTrue(RoleNavigationPolicy.canAccess(staffA, VaultDestination.UG_STUDENTS))
        assertFalse(RoleNavigationPolicy.canAccess(staffA, VaultDestination.DOCUMENT_REPOSITORY))
        assertTrue(RoleNavigationPolicy.canAccess(staffB, VaultDestination.DOCUMENT_REPOSITORY))
        assertFalse(RoleNavigationPolicy.canAccess(staffB, VaultDestination.UG_STUDENTS))
    }

    @Test
    fun `read only role cannot obtain write permissions even if forced in raw map`() {
        val tampered = PermissionCatalog.ALL_KEYS.associateWith { true }
        val resolved = PermissionCatalog.resolveEffectivePermissions(AppRole.READ_ONLY, tampered)
        val readOnlySession = UserSession(
            userId = "ro-1",
            email = "ro@shoolini.com",
            fullName = "Auditor",
            role = AppRole.READ_ONLY,
            status = "active",
            permissions = resolved
        )

        PermissionCatalog.WRITE_KEYS.forEach { writeKey ->
            assertFalse("Write key $writeKey must remain false for READ_ONLY", readOnlySession.hasPermission(writeKey))
        }
        assertTrue(readOnlySession.canViewStudents)
        assertTrue(readOnlySession.canDownloadVaultDocs)
    }

    @Test
    fun `super admin retains all 65 permissions regardless of raw map`() {
        val session = UserSession(
            userId = "sa-1",
            email = "saurabhsharma7707@gmail.com",
            fullName = "Super Admin",
            role = AppRole.SUPER_ADMIN,
            status = "active",
            permissions = PermissionCatalog.allFalseMap()
        )
        assertEquals(65, session.permissionSummary.enabledCount)
        PermissionCatalog.ALL_KEYS.forEach { key ->
            assertTrue(session.hasPermission(key))
        }
    }

    @Test
    fun `dept admin default session grants add edit delete for students phd and staff`() {
        val deptAdmin = UserSession(
            userId = "da-1",
            email = "da@shoolini.com",
            fullName = "Dept Admin",
            role = AppRole.DEPT_ADMIN,
            status = "active"
        )
        assertTrue(deptAdmin.canAddStudents)
        assertTrue(deptAdmin.canAddPhd)
        assertTrue(deptAdmin.canAddStaff)
        assertFalse(deptAdmin.canViewLogs)
        assertFalse(deptAdmin.canManagePermissions)
    }

    @Test
    fun `revoking permissions removes module visibility cleanly`() {
        val revokedSession = UserSession(
            userId = "fac-1",
            email = "fac@shoolini.com",
            fullName = "Faculty User",
            role = AppRole.FACULTY,
            status = "active",
            permissions = PermissionCatalog.allFalseMap(),
            hasCustomPermissions = true
        )
        assertFalse(RoleNavigationPolicy.canAccess(revokedSession, VaultDestination.DASHBOARD))
        assertFalse(RoleNavigationPolicy.canAccess(revokedSession, VaultDestination.PHD_SCHOLARS))
        assertEquals(listOf(VaultDestination.SETTINGS), RoleNavigationPolicy.visibleDestinations(revokedSession))
    }
}
