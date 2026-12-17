package edu.shoolini.ysaicds.vault.core.util

import edu.shoolini.ysaicds.vault.core.model.FacultyRecord
import edu.shoolini.ysaicds.vault.core.model.PhdScholarRecord
import edu.shoolini.ysaicds.vault.core.model.StaffRecord
import edu.shoolini.ysaicds.vault.core.model.StudentCategory
import edu.shoolini.ysaicds.vault.core.model.StudentRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VaultFileValidatorAndExcelTest {

    @Test
    fun `file validator enforces allowed document formats and 20 MB size limit`() {
        val validPdf = VaultFileValidator.validate("thesis.pdf", byteArrayOf(1, 2, 3), "application/pdf")
        assertTrue(validPdf is VaultFileValidator.ValidationResult.Valid)

        val validDocx = VaultFileValidator.validate("template.docx", byteArrayOf(1, 2, 3))
        assertTrue(validDocx is VaultFileValidator.ValidationResult.Valid)

        val validXlsx = VaultFileValidator.validate("phd_list.xlsx", byteArrayOf(1, 2, 3))
        assertTrue(validXlsx is VaultFileValidator.ValidationResult.Valid)

        val emptyFile = VaultFileValidator.validate("empty.pdf", byteArrayOf())
        assertTrue(emptyFile is VaultFileValidator.ValidationResult.Invalid)

        val badExt = VaultFileValidator.validate("script.exe", byteArrayOf(1, 2, 3))
        assertTrue(badExt is VaultFileValidator.ValidationResult.Invalid)

        val oversized = VaultFileValidator.validate(
            "huge.pdf",
            ByteArray(VaultFileValidator.MAX_UPLOAD_BYTES.toInt() + 1)
        )
        assertTrue(oversized is VaultFileValidator.ValidationResult.Invalid)
    }

    @Test
    fun `excel engine exports and imports UG and PG students preserving exact columns`() {
        val original = listOf(
            StudentRecord(
                regNo = "UG2026001",
                rollNo = "SU-2601",
                name = "Aarav Mehta",
                type = StudentCategory.UG,
                programme = "B.Tech AI & ML",
                semester = "3",
                batch = "2026-2030",
                mobile = "9876543201",
                email = "aarav@shooliniuniversity.com",
                admissionDate = "2026-08-01"
            )
        )

        val xlsxBytes = VaultExcelEngine.exportStudentsXlsx(StudentCategory.UG, original)
        val parsed = VaultExcelEngine.parseStudents(xlsxBytes, "ug_export.xlsx", StudentCategory.UG)

        assertEquals(1, parsed.size)
        assertEquals("UG2026001", parsed.first().regNo)
        assertEquals("SU-2601", parsed.first().rollNo)
        assertEquals("Aarav Mehta", parsed.first().name)
        assertEquals("B.Tech AI & ML", parsed.first().programme)
        assertEquals("3", parsed.first().semester)
    }

    @Test
    fun `excel engine preserves exact PhD scholar headers and CSV fallback`() {
        val scholars = listOf(
            PhdScholarRecord(
                regNo = "PHD202601285",
                name = "Sonu",
                designation = "Research Scholar",
                specialization = "PhD CSE",
                courseName = "PhD CSE",
                phdType = "Regular",
                guideAllocationDate = "2026-02-10",
                admissionYear = "2026",
                supervisor = "Prof. Gaurav Gupta",
                coSupervisor = "Dr. Anurag Rana"
            )
        )

        val xlsx = VaultExcelEngine.exportPhdScholarsXlsx(scholars)
        val parsedXlsx = VaultExcelEngine.parsePhdScholars(xlsx, "phd.xlsx")
        assertEquals(1, parsedXlsx.size)
        assertEquals("PHD202601285", parsedXlsx.first().regNo)
        assertEquals("PhD CSE", parsedXlsx.first().specialization)
        assertEquals("Prof. Gaurav Gupta", parsedXlsx.first().supervisor)
        assertEquals("Dr. Anurag Rana", parsedXlsx.first().coSupervisor)

        val csv = """
            Sr. No.,Student Name,Registration No.,Specialization,Research Supervisor,Co-Supervisor
            1,Naeem Akhtar,DF202350433,Ph.D. CSE,Dr. Anurag Rana,None
        """.trimIndent().toByteArray()
        val parsedCsv = VaultExcelEngine.parsePhdScholars(csv, "scholars.csv")
        assertEquals(1, parsedCsv.size)
        assertEquals("DF202350433", parsedCsv.first().regNo)
        assertEquals("Dr. Anurag Rana", parsedCsv.first().supervisor)
    }

    @Test
    fun `excel engine exports and parses Faculty and Staff workbooks cleanly`() {
        val fac = listOf(
            FacultyRecord(
                facultyId = "SU120",
                tNo = "1",
                srNo = "1",
                name = "Prof (Dr) Pankaj Vaidya",
                designation = "Professor (HOS)",
                qualification = "PhD",
                mobile = "70185-04231",
                joiningDate = "13.08.2010",
                facultyType = "CSE",
                seniorityOrder = 2
            ),
            FacultyRecord(
                facultyId = "SU1143",
                tNo = "1",
                srNo = "1",
                name = "Prof. Virender Rihani",
                designation = "Dean Engineering",
                facultyType = "CSE",
                seniorityOrder = 1
            )
        )
        val facXlsx = VaultExcelEngine.exportFacultyXlsx(fac)
        val parsedFac = VaultExcelEngine.parseFaculty(facXlsx, "faculty.xlsx")
        assertEquals(2, parsedFac.size)
        assertEquals(listOf("SU1143", "SU120"), parsedFac.map { it.facultyId })
        assertEquals(listOf(1, 2), parsedFac.map { it.seniorityOrder })
        assertEquals("CSE", parsedFac.first().facultyType)

        val staffXlsx = VaultExcelEngine.exportStaffXlsx(
            listOf(StaffRecord(staffId = "SU251", srNo = "1", name = "Er. Raj Kumar", designation = "Lab Technician"))
        )
        val grid = VaultExcelEngine.readSpreadsheetRows(staffXlsx, "staff.xlsx")
        assertTrue(grid.first().first().contains("Yogananda School"))
        assertEquals("SU Code", grid[1][3])
    }
}
