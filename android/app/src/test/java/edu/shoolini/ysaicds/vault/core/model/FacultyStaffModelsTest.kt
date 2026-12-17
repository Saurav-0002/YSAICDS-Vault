package edu.shoolini.ysaicds.vault.core.model

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FacultyStaffModelsTest {

    @Test
    fun `faculty seniority sorting strictly preserves uploaded Excel sequence over designation joining date and name`() {
        val list = listOf(
            FacultyRecord(
                facultyId = "SU0002",
                name = "Test Appended",
                designation = "Professor",
                joiningDate = "2008-01-01",
                seniorityOrder = null,
                createdAt = "2026-12-14T19:11:18Z"
            ),
            FacultyRecord(
                facultyId = "SU1104",
                name = "Dr. Puneet Kapoor",
                designation = "Assistant Professor",
                joiningDate = "2024-08-01",
                tNo = "12",
                seniorityOrder = 12
            ),
            FacultyRecord(
                facultyId = "SU1143",
                name = "Prof. Virender Rihani",
                designation = "Dean Engineering",
                joiningDate = "",
                tNo = "1",
                seniorityOrder = 1
            ),
            FacultyRecord(
                facultyId = "SU1796",
                name = "Mr. Arsh Patial",
                designation = "Assistant Professor",
                joiningDate = "2025-01-10",
                tNo = "38",
                seniorityOrder = 38
            ),
            FacultyRecord(
                facultyId = "SU089",
                name = "Prof. Neeraj Gandotra",
                designation = "Professor",
                joiningDate = "2010-08-13",
                tNo = "39",
                seniorityOrder = 39
            )
        )

        val sorted = FacultyStaffProcessor.sortFacultyBySeniority(list)
        assertEquals(listOf("SU1143", "SU1104", "SU1796", "SU089", "SU0002"), sorted.map { it.facultyId })

        val filtered = FacultyStaffProcessor.filterFaculty(
            sorted,
            FacultyFilterCriteria(designationFilter = "Assistant Professor")
        )
        assertEquals(listOf("SU1104", "SU1796"), filtered.map { it.facultyId })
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

        val linkedSession = UserSession(
            userId = "uid-3",
            email = "alt@shooliniuniversity.com",
            fullName = "Dr. Meera",
            role = AppRole.FACULTY,
            status = "active",
            linkedFacultyId = "SU777"
        )
        assertTrue(FacultyStaffProcessor.matchesFacultyOwner(fac, linkedSession, emptyList()))
    }

    @Test
    fun `faculty student summary deduplicates multi-role assignments computes UG PG PhD counts and refuses partial or ambiguous names`() {
        val fac1 = FacultyRecord(facultyId = "SU437", name = "Dr. Brij Bhushan Sharma")
        val dupA = FacultyRecord(facultyId = "SU901", name = "Dr. Sam Verma")
        val dupB = FacultyRecord(facultyId = "SU902", name = "Prof. Sam Verma")
        val facPool = listOf(fac1, dupA, dupB)

        val students = listOf(
            // Matches fac1 via exact canonical name + also has explicit academic assignment -> counts once
            DirectoryStudentRef(regNo = "PHD001", name = "Scholar One", studentType = "PhD", supervisor = "Dr Brij Bhushan Sharma"),
            // Explicit co-supervisor assignment
            DirectoryStudentRef(regNo = "PHD002", name = "Scholar Two", studentType = "PhD"),
            // UG & PG via explicit academic assignments
            DirectoryStudentRef(regNo = "UG001", name = "UG Student", studentType = "UG", programme = "B.Tech CSE"),
            DirectoryStudentRef(regNo = "PG001", name = "PG Student", studentType = "PG", programme = "MCA"),
            // Partial name MUST NOT match fac1
            DirectoryStudentRef(regNo = "PHD003", name = "Partial Name", studentType = "PhD", supervisor = "Dr. Brij Bhushan"),
            // Ambiguous canonical name across dupA and dupB MUST NOT auto-match by name
            DirectoryStudentRef(regNo = "PHD004", name = "Ambiguous Name", studentType = "PhD", supervisor = "Dr. Sam Verma")
        )

        val assignments = listOf(
            FacultyStudentAssignmentRecord(id = "1", studentRegNo = "PHD001", facultyId = "SU437", assignmentType = AssignmentType.ACADEMIC_ASSIGNMENT),
            FacultyStudentAssignmentRecord(id = "2", studentRegNo = "PHD002", facultyId = "SU437", assignmentType = AssignmentType.CO_SUPERVISOR),
            FacultyStudentAssignmentRecord(id = "3", studentRegNo = "UG001", facultyId = "SU437", assignmentType = AssignmentType.ACADEMIC_ASSIGNMENT),
            FacultyStudentAssignmentRecord(id = "4", studentRegNo = "PG001", facultyId = "SU437", assignmentType = AssignmentType.ACADEMIC_ASSIGNMENT)
        )

        val summary = FacultyStaffProcessor.summarizeFacultyStudents(fac1, assignments, students, facPool)
        assertEquals(4, summary.totalUniqueStudentsCount)
        assertEquals(2, summary.assignedPhdScholarsCount)
        assertEquals(1, summary.assignedUgStudentsCount)
        assertEquals(1, summary.assignedPgStudentsCount)

        val phd001 = summary.mappedStudents.first { it.regNo == "PHD001" }
        assertEquals(listOf(AssignmentType.RESEARCH_SUPERVISOR, AssignmentType.ACADEMIC_ASSIGNMENT), phd001.assignmentTypes)

        val dupSummary = FacultyStaffProcessor.summarizeFacultyStudents(dupA, assignments, students, facPool)
        assertEquals(0, dupSummary.totalUniqueStudentsCount)
    }
}
