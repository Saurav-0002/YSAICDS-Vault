package edu.shoolini.ysaicds.vault.core.model

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StudentModelsTest {

    @Test
    fun `fromDto and toWritePayload preserve extra profile_data keys and SQL fields`() {
        val dto = StudentRowDto(
            regNo = "UG2026001",
            rollNo = "SU-UG-2601",
            name = "Aarav Mehta",
            studentType = "UG",
            programme = "B.Tech AI & ML",
            semester = "3",
            batch = "2026-2030",
            mobile = "9876543201",
            email = "aarav@shooliniuniversity.com",
            admissionDate = "2026-08-01",
            status = "active",
            profileData = buildJsonObject {
                put("nocIssued", JsonPrimitive("yes"))
                put("nocNumber", JsonPrimitive("NOC/UG/2026/101"))
                put("nocIssueDate", JsonPrimitive("2026-09-01"))
                put("customNote", JsonPrimitive("Preserve me"))
            }
        )

        val record = StudentRecord.fromDto(dto)
        assertNotNull(record)
        assertEquals(StudentCategory.UG, record!!.type)
        assertTrue(record.isNocIssued)
        assertEquals("NOC/UG/2026/101", record.nocNumber)

        val edited = record.copy(semester = "4", name = "Aarav K. Mehta")
        val payload = edited.toWritePayload()

        assertEquals("UG2026001", payload.regNo)
        assertEquals("SU-UG-2601", payload.rollNo)
        assertEquals("4", payload.semester)
        assertEquals("yes", payload.profileData["nocIssued"]?.jsonPrimitive?.contentOrNull)
        assertEquals("Preserve me", payload.profileData["customNote"]?.jsonPrimitive?.contentOrNull)
        assertEquals("4", payload.profileData["semester"]?.jsonPrimitive?.contentOrNull)
    }

    @Test
    fun `invalid admissionDate maps to null for PostgreSQL date safety`() {
        assertEquals("2026-08-01", StudentRecord.toValidDateOrNull(" 2026-08-01 "))
        assertNull(StudentRecord.toValidDateOrNull(""))
        assertNull(StudentRecord.toValidDateOrNull("01/08/2026"))
    }

    @Test
    fun `filterStudents and paginate filter accurately by query programme semester batch status`() {
        val list = (1..25).map { idx ->
            StudentRecord(
                regNo = "UG2026${idx.toString().padStart(3, '0')}",
                rollNo = "SU-$idx",
                name = if (idx == 5) "Riya Sharma" else "Student $idx",
                type = StudentCategory.UG,
                programme = if (idx % 2 == 0) "B.Tech CSE" else "B.Tech AI & ML",
                semester = if (idx <= 12) "1" else "3",
                batch = if (idx <= 12) "2026-2030" else "2025-2029",
                status = if (idx == 5) StudentStatus.INACTIVE else StudentStatus.ACTIVE
            )
        }

        val page1 = StudentListProcessor.paginate(list, requestedPage = 1, pageSize = 20)
        assertEquals(20, page1.items.size)
        assertEquals(2, page1.totalPages)
        assertEquals(1, page1.startItemIndex)
        assertEquals(20, page1.endItemIndex)

        val page2 = StudentListProcessor.paginate(list, requestedPage = 2, pageSize = 20)
        assertEquals(5, page2.items.size)
        assertEquals(21, page2.startItemIndex)
        assertEquals(25, page2.endItemIndex)

        val filtered = StudentListProcessor.filterStudents(
            list,
            StudentFilterCriteria(
                searchQuery = "Riya",
                programme = "B.Tech AI & ML",
                semester = "1",
                batch = "2026-2030",
                status = StudentStatus.INACTIVE
            )
        )
        assertEquals(1, filtered.size)
        assertEquals("UG2026005", filtered.first().regNo)

        assertEquals(listOf("B.Tech AI & ML", "B.Tech CSE"), StudentListProcessor.distinctProgrammes(list))
        assertEquals(listOf("1", "3"), StudentListProcessor.distinctSemesters(list))
        assertEquals(listOf("2026-2030", "2025-2029"), StudentListProcessor.distinctBatches(list))
        assertFalse(StudentFilterCriteria().hasActiveFilters)
    }
}
