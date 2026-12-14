package edu.shoolini.ysaicds.vault.core.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppRoleTest {

    @Test
    fun `fromWire resolves all six canonical roles case-insensitively`() {
        assertEquals(AppRole.SUPER_ADMIN, AppRole.fromWire("super_admin"))
        assertEquals(AppRole.DEPT_ADMIN, AppRole.fromWire(" DEPT_ADMIN "))
        assertEquals(AppRole.FACULTY, AppRole.fromWire("faculty"))
        assertEquals(AppRole.STAFF, AppRole.fromWire("staff"))
        assertEquals(AppRole.READ_ONLY, AppRole.fromWire("read_only"))
        assertEquals(AppRole.STUDENT, AppRole.fromWire("student"))
        assertNull(AppRole.fromWire(null))
        assertNull(AppRole.fromWire(""))
        assertNull(AppRole.fromWire("guest"))
    }

    @Test
    fun `rbac permissions match YSAICDS web matrix`() {
        assertTrue(AppRole.SUPER_ADMIN.canManageSystemUsers)
        assertTrue(AppRole.SUPER_ADMIN.canViewSystemLogs)
        assertTrue(AppRole.SUPER_ADMIN.canManageBackups)
        assertTrue(AppRole.SUPER_ADMIN.canEditStudents)
        assertTrue(AppRole.SUPER_ADMIN.canUploadDocuments)
        assertFalse(AppRole.SUPER_ADMIN.seesOnlyAssignedStudents)

        assertFalse(AppRole.DEPT_ADMIN.canManageSystemUsers)
        assertTrue(AppRole.DEPT_ADMIN.canEditStudents)
        assertTrue(AppRole.DEPT_ADMIN.canEditFaculty)
        assertTrue(AppRole.DEPT_ADMIN.canEditStaff)
        assertTrue(AppRole.DEPT_ADMIN.canIssueNoc)
        assertTrue(AppRole.DEPT_ADMIN.canUploadDocuments)
        assertTrue(AppRole.DEPT_ADMIN.canUpdatePersonalProfile)

        assertFalse(AppRole.FACULTY.canEditStudents)
        assertTrue(AppRole.FACULTY.canUploadDocuments)
        assertTrue(AppRole.FACULTY.canUpdatePersonalProfile)
        assertTrue(AppRole.FACULTY.seesOnlyAssignedStudents)

        assertFalse(AppRole.STAFF.canEditStudents)
        assertFalse(AppRole.STAFF.canUpdatePersonalProfile)
        assertTrue(AppRole.STAFF.canUploadDocuments)
        assertFalse(AppRole.STAFF.seesOnlyAssignedStudents)

        assertFalse(AppRole.READ_ONLY.canEditStudents)
        assertFalse(AppRole.READ_ONLY.canUploadDocuments)
        assertFalse(AppRole.READ_ONLY.canUpdatePersonalProfile)
        assertFalse(AppRole.READ_ONLY.canIssueNoc)

        assertTrue(AppRole.STUDENT.isStudentOnly)
        assertFalse(AppRole.STUDENT.canAccessDirectoryModules)
        assertFalse(AppRole.STUDENT.canManageDepartmentUsers)
        assertFalse(AppRole.STUDENT.canEditStudents)
        assertFalse(AppRole.STUDENT.canUploadDocuments)
        assertTrue(AppRole.DEPT_ADMIN.canManageDepartmentUsers)
        assertFalse(AppRole.DEPT_ADMIN.canManageSystemUsers)
    }
}
