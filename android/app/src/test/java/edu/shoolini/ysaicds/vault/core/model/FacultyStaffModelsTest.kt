package edu.shoolini.ysaicds.vault.core.model

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FacultyStaffModelsTest {

    @Test
    fun `faculty seniority sorting orders designations and joining dates accurately`() {
        val list = listOf(
            FacultyRecord(facultyId = "SU300", name = "Dr. Neha Sharma", designation = "Assistant Professor", joiningDate = "2022-08-01"),
            FacultyRecord(facultyId = "SU120", name = "Prof (Dr) Pankaj Vaidya", designation = "Professor (HOS)", joiningDate = "2010-08-13"),
            FacultyRecord(facultyId = "SU2045", name = "Dr. Ramesh Kumar", designation = "Associate Professor", joiningDate = "2018-05-10"),
            FacultyRecord(facultyId = "SU100", name = "Prof. Brij Bhushan", designation = "Head & Professor", joiningDate = "2015-01-10")
        )

        val sorted = FacultyStaffProcessor.sortFacultyBySeniority(list)
        assertEquals(listOf("SU100", "SU120", "SU2045", "SU300"), sorted.map { it.facultyId })
    }

    @Test
    fun `faculty filters match id name email designation department type and status`() {
        val list = listOf(
            FacultyRecord(
                facultyId = "SU120",
                name = "Prof. Pankaj Vaidya",
                email = "pankaj@shooliniuniversity.com",
                designation = "Professor",
                department = "CSE",
                facultyType = "CSE",
                status = DirectoryStatus.ACTIVE
            ),
            FacultyRecord(
                facultyId = "SU2045",
                name = "Dr. Ramesh Kumar",
                email = "ramesh@shooliniuniversity.com",
                designation = "Associate Professor",
                department = "Mathematics",
                facultyType = "Mathematics",
                status = DirectoryStatus.ON_LEAVE
            )
        )

        val byEmail = FacultyStaffProcessor.filterFaculty(
            list,
            FacultyFilterCriteria(searchQuery = "ramesh@shooliniuniversity.com")
        )
        assertEquals(listOf("SU2045"), byEmail.map { it.facultyId })

        val byIdAndFilters = FacultyStaffProcessor.filterFaculty(
            list,
            FacultyFilterCriteria(
                searchQuery = "SU120",
                designationFilter = "Professor",
                departmentFilter = "CSE",
                facultyTypeFilter = "CSE",
                statusFilter = DirectoryStatus.ACTIVE
            )
        )
        assertEquals(listOf("SU120"), byIdAndFilters.map { it.facultyId })
    }

    @Test
    fun `faculty student summary groups all assignment types and avoids double counting PhD scholars`() {
        val faculty = FacultyRecord(
            facultyId = "SU101",
            name = "Dr. Gaurav Gupta",
            email = "gaurav@shooliniuniversity.com"
        )
        val students = listOf(
            DirectoryStudentRef(
                regNo = "PHD2024001",
                name = "Sonu",
                studentType = "PhD",
                supervisor = "Prof. Gaurav Gupta"
            ),
            DirectoryStudentRef(
                regNo = "PHD2024002",
                name = "Asha",
                studentType = "PhD",
                coSupervisor = "Dr. Gaurav Gupta"
            ),
            DirectoryStudentRef(
                regNo = "UG2025001",
                name = "Rohan",
                studentType = "UG"
            )
        )
        val assignments = listOf(
            FacultyStudentAssignmentRecord(
                id = "a1",
                studentRegNo = "PHD2024001",
                facultyId = "SU101",
                assignmentType = AssignmentType.RESEARCH_SUPERVISOR
            ),
            FacultyStudentAssignmentRecord(
                id = "a2",
                studentRegNo = "PHD2024002",
                facultyId = "SU101",
                assignmentType = AssignmentType.CO_SUPERVISOR
            ),
            FacultyStudentAssignmentRecord(
                id = "a3",
                studentRegNo = "UG2025001",
                facultyId = "SU101",
                assignmentType = AssignmentType.ACADEMIC_ASSIGNMENT
            )
        )

        val summary = FacultyStaffProcessor.summarizeFacultyStudents(faculty, assignments, students)
        assertEquals(1, summary.researchSupervisorAssignments.size)
        assertEquals(1, summary.coSupervisorAssignments.size)
        assertEquals(1, summary.academicAssignments.size)
        assertEquals(3, summary.totalExplicitAssignments)
        assertEquals(2, summary.assignedPhdScholarsCount)
    }

    @Test
    fun `faculty and staff payloads preserve Excel and unknown profile_data fields`() {
        val rawFacultyJson = buildJsonObject {
            put("legacyTag", JsonPrimitive("excel_batch_2025"))
            put("tNo", JsonPrimitive("1"))
        }
        val faculty = FacultyRecord(
            facultyId = "SU120",
            tNo = "1",
            srNo = "1",
            name = "Prof. Pankaj Vaidya",
            designation = "Professor",
            facultyType = "CSE",
            rawProfileData = rawFacultyJson
        )
        val facPayload = faculty.toWritePayload()
        assertEquals("excel_batch_2025", (facPayload.profileData["legacyTag"] as JsonPrimitive).content)
        assertEquals("1", (facPayload.profileData["tNo"] as JsonPrimitive).content)
        assertEquals("CSE", (facPayload.profileData["faculty_type"] as JsonPrimitive).content)

        val staff = StaffRecord(
            staffId = "SU251",
            srNo = "1",
            name = "Er. Raj Kumar",
            designation = "Lab Technician",
            mobile = "98164-81695",
            rawProfileData = buildJsonObject { put("customNote", JsonPrimitive("CSE Lab")) }
        )
        val staffPayload = staff.toWritePayload()
        assertEquals("SU251", staffPayload.staffId)
        assertEquals("CSE Lab", (staffPayload.profileData["customNote"] as JsonPrimitive).content)
    }

    @Test
    fun `staff search and faculty owner matching respect constraints`() {
        val staffList = listOf(
            StaffRecord(staffId = "SU5147", srNo = "2", name = "Saurabh Sharma", designation = "Office Assistant"),
            StaffRecord(staffId = "SU251", srNo = "1", name = "Er. Raj Kumar", designation = "Lab Technician")
        )
        val filtered = FacultyStaffProcessor.filterStaff(staffList, StaffFilterCriteria(searchQuery = "SU251"))
        assertEquals(listOf("SU251"), filtered.map { it.staffId })

        val fac = FacultyRecord(facultyId = "SU777", name = "Dr. Meera", email = "meera@shooliniuniversity.com")
        val facultySession = UserSession("uid-1", "meera@shooliniuniversity.com", "Dr. Meera", AppRole.FACULTY, "active")
        val otherSession = UserSession("uid-2", "other@shooliniuniversity.com", "Other", AppRole.FACULTY, "active")

        assertTrue(FacultyStaffProcessor.matchesFacultyOwner(fac, facultySession, emptyList()))
        assertFalse(FacultyStaffProcessor.matchesFacultyOwner(fac, otherSession, emptyList()))
    }
}
