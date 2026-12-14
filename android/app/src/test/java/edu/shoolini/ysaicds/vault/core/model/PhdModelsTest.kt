package edu.shoolini.ysaicds.vault.core.model

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhdModelsTest {

    @Test
    fun `compareRegNoSeniority sorts alphanumeric registration numbers naturally`() {
        val raw = listOf("PHD2026010", "PHD2026002", "DF202454591", "DF20234085", "DF2023409")
        val sorted = raw.sortedWith { a, b -> PhdScholarProcessor.compareRegNoSeniority(a, b) }

        assertEquals(
            listOf("DF2023409", "DF20234085", "DF202454591", "PHD2026002", "PHD2026010"),
            sorted
        )
    }

    @Test
    fun `vault catalog covers all fifteen numbered PhD document categories and resolves slots and marks`() {
        val numberedTitles = PhdVaultCategory.entries.map { it.displayTitle }
        (1..15).forEach { idx ->
            assertTrue(
                "Missing numbered category $idx",
                numberedTitles.any { it.startsWith("$idx.") }
            )
        }

        val dto = StudentRowDto(
            regNo = "DF20234085",
            name = "Anitya Gupta",
            studentType = "PhD",
            programme = "PhD CSE",
            status = "active",
            profileData = buildJsonObject {
                put("specialization", JsonPrimitive("PhD CSE"))
                put("supervisor", JsonPrimitive("Dr. Pankaj Vaidya"))
                put("coSupervisor", JsonPrimitive("Dr. Anurag Rana"))
                put(
                    "vault",
                    buildJsonObject {
                        put(
                            "synopsisApproval",
                            buildJsonObject {
                                put("name", JsonPrimitive("Synopsis_Approval.pdf"))
                                put("fileBase64", JsonPrimitive("sb://ysaicds-vault-documents/students/DF20234085/syn_app.pdf"))
                            }
                        )
                        put(
                            "plagiarismReport",
                            buildJsonObject {
                                put("name", JsonPrimitive("Turnitin.pdf"))
                                put("fileBase64", JsonPrimitive("sb://ysaicds-vault-documents/students/DF20234085/plag.pdf"))
                            }
                        )
                    }
                )
                put("guideAllocationLetter", JsonPrimitive("sb://ysaicds-vault-documents/students/DF20234085/guide.pdf"))
                put(
                    "phdMarks",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("id", JsonPrimitive(10L))
                                put("semester", JsonPrimitive(2))
                                put("name", JsonPrimitive("Sem2_Marks.pdf"))
                                put("fileBase64", JsonPrimitive("sb://ysaicds-vault-documents/students/DF20234085/m2.pdf"))
                            }
                        )
                        add(
                            buildJsonObject {
                                put("id", JsonPrimitive(11L))
                                put("semester", JsonPrimitive(1))
                                put("name", JsonPrimitive("Sem1_Marks.pdf"))
                                put("fileBase64", JsonPrimitive("sb://ysaicds-vault-documents/students/DF20234085/m1.pdf"))
                            }
                        )
                    }
                )
                put(
                    "progressReports",
                    buildJsonArray {
                        add(
                            buildJsonObject {
                                put("id", JsonPrimitive(1L))
                                put("semester", JsonPrimitive("1"))
                                put("status", JsonPrimitive("Submitted"))
                            }
                        )
                    }
                )
            }
        )

        val scholar = PhdScholarRecord.fromDto(dto)
        assertNotNull(scholar)
        assertEquals("Dr. Pankaj Vaidya", scholar!!.effectiveSupervisor)
        assertEquals("Dr. Anurag Rana", scholar.coSupervisor)
        assertNotNull(scholar.getVaultDocument(PhdVaultCategory.GUIDE_COMMITTEE_ALLOCATION))
        assertNotNull(scholar.getVaultDocument(PhdVaultCategory.SYNOPSIS_APPROVAL))
        assertNotNull(scholar.getVaultDocument(PhdVaultCategory.PLAGIARISM_REPORT))
        assertEquals(listOf(1, 2), scholar.phdMarks.map { it.semester })
        assertTrue(scholar.progressReports.first().isSubmitted)

        // Ensure write payload preserves existing vault, phdMarks, progressReports
        val payload = scholar.copy(specialization = "Deep Learning").toWritePayload()
        assertEquals("Deep Learning", payload.profileData["specialization"]?.jsonPrimitive?.contentOrNull)
        assertTrue(payload.profileData["phdMarks"] is JsonArray)
        assertTrue(payload.profileData["progressReports"] is JsonArray)
    }

    @Test
    fun `computeFacultyWiseCounts and Past filtering handle supervisors coSupervisors and past statuses`() {
        val scholars = listOf(
            PhdScholarRecord(
                regNo = "PHD2024001",
                name = "Scholar A",
                supervisor = "Dr. Pankaj Vaidya",
                coSupervisor = "Dr. Anurag Rana",
                admissionYear = "2024",
                status = PhdScholarStatus.ACTIVE
            ),
            PhdScholarRecord(
                regNo = "PHD2022005",
                name = "Scholar B",
                supervisor = "Dr. Pankaj Vaidya",
                coSupervisor = "None",
                admissionYear = "2022",
                exitYear = "2025",
                status = PhdScholarStatus.PASSED_OUT
            ),
            PhdScholarRecord(
                regNo = "PHD2023003",
                name = "Scholar C",
                supervisor = "Dr. Gaurav Gupta",
                coSupervisor = "",
                admissionYear = "2023",
                status = PhdScholarStatus.DROPOUT
            )
        )

        val counts = PhdScholarProcessor.computeFacultyWiseCounts(scholars)
        val vaidya = counts.first { it.facultyName == "Dr. Pankaj Vaidya" }
        val rana = counts.first { it.facultyName == "Dr. Anurag Rana" }
        assertEquals(2, vaidya.supervisedCount)
        assertEquals(0, vaidya.coSupervisedCount)
        assertEquals(0, rana.supervisedCount)
        assertEquals(1, rana.coSupervisedCount)
        assertFalse(counts.any { it.facultyName.equals("None", ignoreCase = true) })

        val present = PhdScholarProcessor.filterScholars(scholars, PhdFilterCriteria(activeTab = PhdListTab.PRESENT))
        assertEquals(listOf("PHD2024001"), present.map { it.regNo })

        val past = PhdScholarProcessor.filterScholars(scholars, PhdFilterCriteria(activeTab = PhdListTab.PAST))
        assertEquals(listOf("PHD2022005", "PHD2023003"), past.map { it.regNo })

        val graduatedOnly = PhdScholarProcessor.filterScholars(
            scholars,
            PhdFilterCriteria(activeTab = PhdListTab.PAST, pastStatusFilter = PhdScholarStatus.PASSED_OUT)
        )
        assertEquals(listOf("PHD2022005"), graduatedOnly.map { it.regNo })
    }
}
