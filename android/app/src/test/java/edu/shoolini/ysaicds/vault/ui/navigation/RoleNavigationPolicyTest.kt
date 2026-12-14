package edu.shoolini.ysaicds.vault.ui.navigation

import edu.shoolini.ysaicds.vault.core.model.AppRole
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoleNavigationPolicyTest {

    @Test
    fun `all ten destinations and role navigation rules are enforced`() {
        assertEquals(10, VaultDestination.entries.size)
        assertEquals(9, RoleNavigationPolicy.visibleDestinations(AppRole.SUPER_ADMIN).size)
        assertEquals(9, RoleNavigationPolicy.visibleDestinations(AppRole.DEPT_ADMIN).size)
        assertEquals(8, RoleNavigationPolicy.visibleDestinations(AppRole.FACULTY).size)
        assertEquals(8, RoleNavigationPolicy.visibleDestinations(AppRole.STAFF).size)
        assertEquals(8, RoleNavigationPolicy.visibleDestinations(AppRole.READ_ONLY).size)
        assertEquals(
            listOf(VaultDestination.SETTINGS, VaultDestination.STUDENT_PORTAL),
            RoleNavigationPolicy.visibleDestinations(AppRole.STUDENT)
        )
    }

    @Test
    fun `read only role never receives create edit delete upload or admin controls`() {
        RoleNavigationPolicy.visibleDestinations(AppRole.READ_ONLY).forEach { destination ->
            val caps = RoleNavigationPolicy.capabilitiesFor(AppRole.READ_ONLY, destination)
            assertTrue("READ_ONLY can view $destination", caps.canView)
            assertFalse("READ_ONLY cannot create on $destination", caps.canCreate)
            assertFalse("READ_ONLY cannot edit on $destination", caps.canEdit)
            assertFalse("READ_ONLY cannot delete on $destination", caps.canDelete)
            assertFalse("READ_ONLY cannot upload on $destination", caps.canUploadDocuments)
            assertFalse("READ_ONLY cannot manage system admin on $destination", caps.canManageSystemAdmin)
            assertFalse("READ_ONLY has no write controls on $destination", caps.hasAnyWriteControl)
        }
        assertFalse(RoleNavigationPolicy.canAccess(AppRole.READ_ONLY, VaultDestination.USER_MANAGEMENT))
        assertFalse(RoleNavigationPolicy.canAccess(AppRole.READ_ONLY, VaultDestination.STUDENT_PORTAL))
    }

    @Test
    fun `faculty role is scoped to assigned students and authorized documents`() {
        val studentCaps = RoleNavigationPolicy.capabilitiesFor(AppRole.FACULTY, VaultDestination.PHD_SCHOLARS)
        val facultyDirCaps = RoleNavigationPolicy.capabilitiesFor(AppRole.FACULTY, VaultDestination.FACULTY_MEMBERS)
        val docCaps = RoleNavigationPolicy.capabilitiesFor(AppRole.FACULTY, VaultDestination.DOCUMENT_REPOSITORY)
        val staffCaps = RoleNavigationPolicy.capabilitiesFor(AppRole.FACULTY, VaultDestination.STAFF_DIRECTORY)
        val settingsCaps = RoleNavigationPolicy.capabilitiesFor(AppRole.FACULTY, VaultDestination.SETTINGS)

        assertTrue(studentCaps.isAssignedScopeOnly)
        assertFalse(studentCaps.canCreate)
        assertFalse(studentCaps.canEdit)
        assertFalse(studentCaps.canDelete)
        assertTrue(studentCaps.canUploadDocuments)

        assertTrue(facultyDirCaps.isAssignedScopeOnly)
        assertFalse(facultyDirCaps.canCreate)
        assertFalse(facultyDirCaps.canEdit)
        assertFalse(facultyDirCaps.canUploadDocuments)

        assertTrue(docCaps.isAssignedScopeOnly)
        assertTrue(docCaps.canUploadDocuments)
        assertFalse(docCaps.canDelete)

        assertFalse(staffCaps.isAssignedScopeOnly)
        assertFalse(staffCaps.canEdit)
        assertFalse(staffCaps.canUploadDocuments)

        assertFalse(settingsCaps.canEdit)
        assertFalse(settingsCaps.canManageSystemAdmin)
    }

    @Test
    fun `dept admin can edit records while super admin tools remain hidden`() {
        val phdCaps = RoleNavigationPolicy.capabilitiesFor(AppRole.DEPT_ADMIN, VaultDestination.PHD_SCHOLARS)
        val settingsCaps = RoleNavigationPolicy.capabilitiesFor(AppRole.DEPT_ADMIN, VaultDestination.SETTINGS)

        assertTrue(phdCaps.canCreate)
        assertTrue(phdCaps.canEdit)
        assertTrue(phdCaps.canDelete)
        assertFalse(phdCaps.isAssignedScopeOnly)

        assertTrue(settingsCaps.canEdit)
        assertFalse(settingsCaps.canManageSystemAdmin)
    }

    @Test
    fun `super admin has full module and system administration capabilities`() {
        val settingsCaps = RoleNavigationPolicy.capabilitiesFor(AppRole.SUPER_ADMIN, VaultDestination.SETTINGS)
        val dashCaps = RoleNavigationPolicy.capabilitiesFor(AppRole.SUPER_ADMIN, VaultDestination.DASHBOARD)

        assertTrue(settingsCaps.canManageSystemAdmin)
        assertTrue(settingsCaps.canCreate)
        assertTrue(settingsCaps.canEdit)
        assertTrue(dashCaps.canManageSystemAdmin)
    }
}
