package edu.shoolini.ysaicds.vault.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

/**
 * PhD scholar academic lifecycle statuses aligned with `ysaicds-vault/js/ui.js`.
 */
enum class PhdScholarStatus(val wireValue: String, val displayLabel: String) {
    ACTIVE("active", "Active"),
    PASSED_OUT("passed_out", "Passed Out / Graduated"),
    COMPLETED("completed", "Pass-Out (Completed)"),
    DROPOUT("dropout", "Dropped Out"),
    WITHDRAWN("withdrawn", "Withdrawn"),
    REMOVED("removed", "Removed / Archived"),
    RUSTICATED("rusticated", "Rusticated / Terminated");

    val isPresent: Boolean
        get() = this == ACTIVE

    companion object {
        fun fromWire(value: String?): PhdScholarStatus {
            val normalized = value?.trim()?.lowercase().orEmpty()
            if (normalized.isEmpty()) return ACTIVE
            return entries.firstOrNull { it.wireValue == normalized } ?: ACTIVE
        }

        val selectableStatuses: List<PhdScholarStatus> = listOf(
            ACTIVE,
            PASSED_OUT,
            DROPOUT,
            WITHDRAWN,
            REMOVED,
            RUSTICATED
        )
    }
}

enum class PhdListTab(val label: String) {
    PRESENT("Present Students"),
    PAST("Past / Pass-Out")
}

enum class PhdDetailTab(val label: String) {
    PROFILE("Info & Supervisor"),
    RGC("RGC Committee"),
    TIMELINE("Timeline & Exams"),
    PROGRESS("Marks & Progress"),
    VAULT("Document Vault")
}

enum class PhdVaultStage(val title: String) {
    ALLOCATION("1. Supervisor & Committee Allocation"),
    SYNOPSIS("2. Synopsis Stage Documents"),
    PROGRESS("3. Progress & Coursework"),
    PRE_THESIS("4. Pre-Thesis Stage Documents"),
    FINAL_THESIS("5. Final Thesis, Clearances & Graduation"),
    OTHER("6. Other Documents")
}

/**
 * Exact PhD Document Vault slot definitions preserved from `ysaicds-vault/js/ui.js` & `phd-classifier.js`,
 * covering all 14+ official categories, marks, and progress report notices.
 */
enum class PhdVaultCategory(
    val slotKey: String,
    val legacyAliases: List<String>,
    val displayTitle: String,
    val stage: PhdVaultStage,
    val isSingleFileSlot: Boolean = true
) {
    GUIDE_COMMITTEE_ALLOCATION(
        slotKey = "racCommitteeOrder",
        legacyAliases = listOf(
            "guideLetter",
            "racCommitteeOrder",
            "guideAllocationLetter",
            "research supervisor & committee allocation letter",
            "guide allocation letter",
            "rgc letter"
        ),
        displayTitle = "1. Guide & Committee Allocation Letter",
        stage = PhdVaultStage.ALLOCATION
    ),
    REVISED_COMMITTEE_ORDER(
        slotKey = "revisedCommitteeOrder",
        legacyAliases = listOf(
            "revisedCommitteeOrder",
            "revised supervisor & committee allocation letter"
        ),
        displayTitle = "Revised Guide & Committee Allocation Letter",
        stage = PhdVaultStage.ALLOCATION
    ),
    SYNOPSIS_NOTICE(
        slotKey = "synopsisNotice",
        legacyAliases = listOf("synopsisNotice", "synopsis viva notice", "synopsis notice"),
        displayTitle = "2. Synopsis Notice",
        stage = PhdVaultStage.SYNOPSIS
    ),
    SYNOPSIS_SUBMISSION(
        slotKey = "synopsisSubmission",
        legacyAliases = listOf("synopsisSubmission", "synopsis forwarding letter", "synopsis documents"),
        displayTitle = "3. Synopsis Submission Letter",
        stage = PhdVaultStage.SYNOPSIS
    ),
    SYNOPSIS_APPROVAL(
        slotKey = "synopsisApproval",
        legacyAliases = listOf("synopsisApproval", "synopsis approval letter", "synopsis approval"),
        displayTitle = "4. Synopsis Approval Letter",
        stage = PhdVaultStage.SYNOPSIS
    ),
    PHD_MARKS_SEMESTER_WISE(
        slotKey = "phdMarks",
        legacyAliases = listOf("phdMarks", "marks sheet"),
        displayTitle = "5. PhD Marks (Semester-wise)",
        stage = PhdVaultStage.PROGRESS,
        isSingleFileSlot = false
    ),
    PROGRESS_REPORT_SEMESTER(
        slotKey = "progressReportNotice",
        legacyAliases = listOf(
            "progressReportNotice",
            "progress reports",
            "progress report notice (every semester)"
        ),
        displayTitle = "6. Progress Report (Every Semester)",
        stage = PhdVaultStage.PROGRESS,
        isSingleFileSlot = true
    ),
    PRE_THESIS_NOTICE(
        slotKey = "preThesisNotice",
        legacyAliases = listOf("preThesisNotice", "pre-thesis viva notice", "pre-thesis notice"),
        displayTitle = "7. Pre-Thesis Notice",
        stage = PhdVaultStage.PRE_THESIS
    ),
    PRE_THESIS_SUBMISSION(
        slotKey = "preThesisSubmission",
        legacyAliases = listOf("preThesisSubmission", "pre-thesis submission forwarding letter"),
        displayTitle = "8. Pre-Thesis Submission Letter",
        stage = PhdVaultStage.PRE_THESIS
    ),
    PRE_THESIS_APPROVAL(
        slotKey = "preThesisApproval",
        legacyAliases = listOf("preThesisApproval", "pre-thesis approval letter"),
        displayTitle = "9. Pre-Thesis Approval Letter",
        stage = PhdVaultStage.PRE_THESIS
    ),
    FINAL_THESIS_NOTICE(
        slotKey = "finalThesisNotice",
        legacyAliases = listOf("finalThesisNotice", "final viva notice", "viva documents"),
        displayTitle = "10. Final Thesis Notice",
        stage = PhdVaultStage.FINAL_THESIS
    ),
    FINAL_THESIS_SUBMISSION(
        slotKey = "finalThesisSubmission",
        legacyAliases = listOf(
            "finalThesisSubmission",
            "thesisSubmission",
            "thesis submission forwarding letter",
            "thesis submission receipt",
            "thesis"
        ),
        displayTitle = "11. Final Thesis Submission Letter",
        stage = PhdVaultStage.FINAL_THESIS
    ),
    NO_DUES_FORM(
        slotKey = "noDues",
        legacyAliases = listOf("noDues", "noDuesFile", "no dues slip", "no dues", "no dues form"),
        displayTitle = "12. No Dues Form",
        stage = PhdVaultStage.FINAL_THESIS
    ),
    FEE_RECEIPT(
        slotKey = "feeReceipt",
        legacyAliases = listOf("feeReceipt", "feeSlipFile", "fee slip", "fee receipt"),
        displayTitle = "13. Fee Receipt",
        stage = PhdVaultStage.FINAL_THESIS
    ),
    PLAGIARISM_REPORT(
        slotKey = "plagiarismReport",
        legacyAliases = listOf("plagiarismReport", "plagiarismFile", "plagiarism report"),
        displayTitle = "14. Plagiarism Report",
        stage = PhdVaultStage.FINAL_THESIS
    ),
    FINAL_THESIS_APPROVAL(
        slotKey = "finalThesisApproval",
        legacyAliases = listOf(
            "finalThesisApproval",
            "thesisApproval",
            "thesis approval letter",
            "degree notification"
        ),
        displayTitle = "15. Final Thesis Approval Letter",
        stage = PhdVaultStage.FINAL_THESIS
    ),
    OTHER_DOCUMENTS(
        slotKey = "customDocument",
        legacyAliases = listOf("customDocument", "other", "other official document"),
        displayTitle = "Other Official Documents",
        stage = PhdVaultStage.OTHER,
        isSingleFileSlot = false
    )
}

data class PhdVaultFileRef(
    val name: String,
    val fileRefOrBase64: String,
    val storagePath: String = "",
    val uploadDate: String = ""
) {
    val isStorageReference: Boolean
        get() = fileRefOrBase64.startsWith("sb://") || storagePath.isNotBlank()
}

data class PhdProgressReport(
    val id: Long,
    val semester: String,
    val status: String,
    val submissionDate: String = "",
    val remarks: String = "",
    val fileRef: String = ""
) {
    val isSubmitted: Boolean
        get() = status.equals("Submitted", ignoreCase = true) ||
            status.equals("approved", ignoreCase = true)
}

data class PhdMarksRecord(
    val id: Long,
    val semester: Int,
    val name: String,
    val fileRefOrBase64: String,
    val uploadDate: String = ""
)

data class PhdCommitteeHistoryItem(
    val orderNumber: String = "",
    val allocationDate: String = "",
    val supervisor: String = "",
    val coSupervisor: String = "",
    val members: List<String> = emptyList(),
    val note: String = "",
    val fileRef: String = "",
    val fileName: String = ""
)

data class PhdFacultySupervisorOption(
    val facultyId: String,
    val name: String,
    val facultyType: String,
    val department: String
)

data class FacultyPhdCount(
    val facultyName: String,
    val supervisedCount: Int,
    val coSupervisedCount: Int
) {
    val totalCount: Int
        get() = supervisedCount + coSupervisedCount
}

@Serializable
data class PhdFacultyOptionDto(
    @SerialName("faculty_id")
    val facultyId: String,
    val name: String = "",
    val department: String? = null,
    @SerialName("profile_data")
    val profileData: JsonObject = JsonObject(emptyMap())
) {
    fun toOption(): PhdFacultySupervisorOption {
        val ft = profileData["faculty_type"]?.let {
            runCatching { it.jsonPrimitive.contentOrNull }.getOrNull()
        }.orEmpty().ifBlank {
            if (department.orEmpty().contains("math", ignoreCase = true)) "Mathematics" else "CSE"
        }
        return PhdFacultySupervisorOption(
            facultyId = facultyId,
            name = name.trim(),
            facultyType = ft,
            department = department.orEmpty()
        )
    }
}

/**
 * Full PhD Scholar domain model preserving all Web PhD Module top-level columns + `profile_data` JSONB.
 */
data class PhdScholarRecord(
    val regNo: String,
    val name: String,
    val email: String = "",
    val mobile: String = "",
    val specialization: String = "",
    val courseName: String = "",
    val designation: String = "",
    val phdType: String = "",
    val department: String = "",
    val researchTopic: String = "",
    val supervisor: String = "",
    val coSupervisor: String = "",
    val admissionYear: String = "",
    val exitYear: String = "",
    val admissionDate: String = "",
    val status: PhdScholarStatus = PhdScholarStatus.ACTIVE,
    val archiveDate: String = "",
    val archivedBy: String = "",
    val archiveReason: String = "",
    val racChairman: String = "",
    val racSupervisor: String = "",
    val racMembers: List<String> = emptyList(),
    val racExternal: String = "",
    val orderNumber: String = "",
    val guideAllocationDate: String = "",
    val rgcRevisionNote: String = "",
    val synopsisVivaDate: String = "",
    val synopsisVivaTime: String = "",
    val synopsisVivaMode: String = "",
    val synopsisForwardingDate: String = "",
    val synopsisApprovalDate: String = "",
    val synopsisApprovalRef: String = "",
    val preThesisVivaDate: String = "",
    val preThesisVivaTime: String = "",
    val preThesisVivaMode: String = "",
    val preThesisForwardingDate: String = "",
    val preThesisApprovalDate: String = "",
    val preThesisApprovalRef: String = "",
    val finalVivaDate: String = "",
    val finalVivaTime: String = "",
    val finalVivaMode: String = "",
    val thesisForwardingDate: String = "",
    val degreeAwardDate: String = "",
    val thesisApprovalRef: String = "",
    val plagiarismPercent: String = "",
    val plagiarismDate: String = "",
    val feeReceiptNo: String = "",
    val feeAmountPaid: String = "",
    val feeReceiptDate: String = "",
    val noDuesRef: String = "",
    val noDuesCleared: Boolean = false,
    val vaultFilesBySlot: Map<String, PhdVaultFileRef> = emptyMap(),
    val extraOtherDocs: List<PhdVaultFileRef> = emptyList(),
    val progressReports: List<PhdProgressReport> = emptyList(),
    val phdMarks: List<PhdMarksRecord> = emptyList(),
    val committeeHistory: List<PhdCommitteeHistoryItem> = emptyList(),
    val rawProfileData: JsonObject = JsonObject(emptyMap())
) {
    val effectiveSupervisor: String
        get() = supervisor.ifBlank { racSupervisor }

    val effectiveCourse: String
        get() = courseName.ifBlank { specialization }

    fun getVaultDocument(category: PhdVaultCategory): PhdVaultFileRef? {
        vaultFilesBySlot[category.slotKey]?.let { return it }
        category.legacyAliases.forEach { alias ->
            vaultFilesBySlot[alias]?.let { return it }
        }
        return null
    }

    fun toWritePayload(): StudentWritePayload {
        val cleanRegNo = regNo.trim()
        val cleanName = name.trim()
        val cleanEmail = email.trim().ifEmpty { null }
        val cleanMobile = mobile.trim().ifEmpty { null }
        val cleanCourse = courseName.trim().ifEmpty { null }
        val cleanAdmYear = admissionYear.trim().ifEmpty { null }
        val cleanAdmDate = StudentRecord.toValidDateOrNull(admissionDate)

        val mergedMap = rawProfileData.toMutableMap()
        mergedMap["regNo"] = JsonPrimitive(cleanRegNo)
        mergedMap["name"] = JsonPrimitive(cleanName)
        mergedMap["type"] = JsonPrimitive("PhD")
        mergedMap["status"] = JsonPrimitive(status.wireValue)

        putOrRemoveString(mergedMap, "email", email.trim())
        putOrRemoveString(mergedMap, "mobile", mobile.trim())
        putOrRemoveString(mergedMap, "specialization", specialization.trim())
        if (courseName.trim().isNotEmpty()) {
            mergedMap["courseName"] = JsonPrimitive(courseName.trim())
            mergedMap["course"] = JsonPrimitive(courseName.trim())
        } else {
            mergedMap.remove("courseName")
            mergedMap.remove("course")
            mergedMap.remove("programme")
        }
        putOrRemoveString(mergedMap, "designation", designation.trim())
        putOrRemoveString(mergedMap, "phdType", phdType.trim())
        putOrRemoveString(mergedMap, "department", department.trim())
        putOrRemoveString(mergedMap, "researchTopic", researchTopic.trim())
        putOrRemoveString(mergedMap, "supervisor", supervisor.trim())
        putOrRemoveString(mergedMap, "coSupervisor", coSupervisor.trim())
        putOrRemoveString(mergedMap, "admissionYear", admissionYear.trim())
        if (exitYear.trim().isNotEmpty() && !status.isPresent) {
            mergedMap["exitYear"] = exitYear.trim().toIntOrNull()?.let(::JsonPrimitive)
                ?: JsonPrimitive(exitYear.trim())
        } else {
            mergedMap.remove("exitYear")
        }
        if (cleanAdmDate != null) {
            mergedMap["admissionDate"] = JsonPrimitive(cleanAdmDate)
        }
        if (status.isPresent) {
            mergedMap.remove("archiveDate")
            mergedMap.remove("archiveReason")
            mergedMap.remove("archivedBy")
        } else {
            if (archiveDate.isNotBlank()) mergedMap["archiveDate"] = JsonPrimitive(archiveDate)
            if (archiveReason.isNotBlank()) mergedMap["archiveReason"] = JsonPrimitive(archiveReason)
            if (archivedBy.isNotBlank()) mergedMap["archivedBy"] = JsonPrimitive(archivedBy)
        }
        val mergedProfileData = JsonObject(mergedMap)

        return StudentWritePayload(
            regNo = cleanRegNo,
            rollNo = null,
            name = cleanName,
            studentType = "PhD",
            programme = cleanCourse,
            semester = null,
            batch = cleanAdmYear,
            mobile = cleanMobile,
            email = cleanEmail,
            admissionDate = cleanAdmDate,
            status = status.wireValue,
            profileData = mergedProfileData
        )
    }

    companion object {
        private fun putOrRemoveString(
            target: MutableMap<String, JsonElement>,
            key: String,
            value: String
        ) {
            if (value.isNotEmpty()) {
                target[key] = JsonPrimitive(value)
            } else {
                target.remove(key)
            }
        }

        fun fromDto(dto: StudentRowDto): PhdScholarRecord? {
            val pd = dto.profileData
            val typeStr = dto.studentType?.takeIf { it.isNotBlank() } ?: pd.str("type")
            if (!typeStr.orEmpty().trim().equals("PhD", ignoreCase = true)) return null

            val resolvedStatus = PhdScholarStatus.fromWire(
                dto.status.ifBlank { pd.str("status") }
            )

            val vaultMap = mutableMapOf<String, PhdVaultFileRef>()
            val vaultObj = pd["vault"] as? JsonObject
            vaultObj?.forEach { (slotKey, el) ->
                parseVaultEntry(el, defaultName = "${slotKey}_${dto.regNo}.pdf")?.let {
                    vaultMap[slotKey] = it
                }
            }

            // Legacy direct file keys on root of profile_data (mirroring ui.js getVaultDoc fallbacks)
            val legacyRootMappings = listOf(
                "racCommitteeOrder" to "racCommitteeOrder",
                "guideAllocationLetter" to "guideLetter",
                "synopsisNotice" to "synopsisNotice",
                "synopsisSubmission" to "synopsisSubmission",
                "synopsisApproval" to "synopsisApproval",
                "progressReportNotice" to "progressReportNotice",
                "preThesisNotice" to "preThesisNotice",
                "preThesisSubmission" to "preThesisSubmission",
                "preThesisApproval" to "preThesisApproval",
                "finalThesisNotice" to "finalThesisNotice",
                "thesisSubmission" to "finalThesisSubmission",
                "thesisApproval" to "finalThesisApproval",
                "noDuesFile" to "noDues",
                "plagiarismFile" to "plagiarismReport",
                "feeSlipFile" to "feeReceipt"
            )
            legacyRootMappings.forEach { (pdKey, slotKey) ->
                if (!vaultMap.containsKey(slotKey)) {
                    val ref = pd.str(pdKey)
                    if (!ref.isNullOrBlank()) {
                        vaultMap[slotKey] = PhdVaultFileRef(
                            name = "${slotKey}_${dto.regNo}.pdf",
                            fileRefOrBase64 = ref
                        )
                    }
                }
            }

            // Extra "Other" vault files
            val otherDocs = mutableListOf<PhdVaultFileRef>()
            (pd["vaultFiles"] as? JsonArray)?.forEachIndexed { idx, el ->
                parseVaultEntry(el, defaultName = "Other_Doc_${idx + 1}.pdf")?.let {
                    otherDocs.add(it)
                }
            }
            vaultMap["customDocument"]?.let { singleCustom ->
                if (otherDocs.none { it.fileRefOrBase64 == singleCustom.fileRefOrBase64 }) {
                    otherDocs.add(0, singleCustom)
                }
            }

            // Legacy documents array fallbacks inside profile_data.documents
            (pd["documents"] as? JsonArray)?.forEach { el ->
                val obj = el as? JsonObject ?: return@forEach
                val fileRef = obj.str("fileBase64") ?: obj.str("file") ?: return@forEach
                val name = obj.str("name") ?: "Document_${dto.regNo}.pdf"
                val uploadDate = obj.str("uploadDate").orEmpty()
                val slotTag = (obj.str("slotKey") ?: obj.str("slot") ?: obj.str("docType")).orEmpty()
                    .trim()
                    .lowercase()

                val matchedCat = PhdVaultCategory.entries.firstOrNull { cat ->
                    cat.legacyAliases.any { it.equals(slotTag, ignoreCase = true) }
                }
                if (matchedCat != null && matchedCat != PhdVaultCategory.OTHER_DOCUMENTS) {
                    if (!vaultMap.containsKey(matchedCat.slotKey)) {
                        vaultMap[matchedCat.slotKey] = PhdVaultFileRef(name, fileRef, uploadDate = uploadDate)
                    }
                } else if (slotTag.isEmpty() || slotTag == "other" || slotTag == "customdocument" || slotTag == "other official document") {
                    if (otherDocs.none { it.fileRefOrBase64 == fileRef }) {
                        otherDocs.add(PhdVaultFileRef(name, fileRef, uploadDate = uploadDate))
                    }
                }
            }

            val progressList = (pd["progressReports"] as? JsonArray)?.mapIndexedNotNull { idx, el ->
                val obj = el as? JsonObject ?: return@mapIndexedNotNull null
                val sem = obj.str("semester") ?: return@mapIndexedNotNull null
                PhdProgressReport(
                    id = obj["id"]?.let { runCatching { it.jsonPrimitive.longOrNull }.getOrNull() } ?: (idx + 1L),
                    semester = sem,
                    status = obj.str("status") ?: "Not Submitted",
                    submissionDate = obj.str("submissionDate").orEmpty(),
                    remarks = obj.str("remarks").orEmpty(),
                    fileRef = obj.str("file").orEmpty()
                )
            }.orEmpty()

            val marksList = (pd["phdMarks"] as? JsonArray)?.mapIndexedNotNull { idx, el ->
                val obj = el as? JsonObject ?: return@mapIndexedNotNull null
                val semInt = obj["semester"]?.let {
                    runCatching { it.jsonPrimitive.intOrNull ?: it.jsonPrimitive.contentOrNull?.toIntOrNull() }.getOrNull()
                } ?: return@mapIndexedNotNull null
                val ref = obj.str("fileBase64") ?: obj.str("file").orEmpty()
                PhdMarksRecord(
                    id = obj["id"]?.let { runCatching { it.jsonPrimitive.longOrNull }.getOrNull() } ?: (idx + 1L),
                    semester = semInt,
                    name = obj.str("name") ?: "Semester_${semInt}_Marks.pdf",
                    fileRefOrBase64 = ref,
                    uploadDate = obj.str("uploadDate").orEmpty()
                )
            }.orEmpty().sortedBy { it.semester }

            val historyList = (pd["committeeHistory"] as? JsonArray)?.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val members = (obj["members"] as? JsonArray)?.mapNotNull { m ->
                    runCatching { m.jsonPrimitive.contentOrNull }.getOrNull()
                }.orEmpty()
                PhdCommitteeHistoryItem(
                    orderNumber = obj.str("orderNumber").orEmpty(),
                    allocationDate = obj.str("allocationDate").orEmpty(),
                    supervisor = obj.str("supervisor").orEmpty(),
                    coSupervisor = obj.str("coSupervisor").orEmpty(),
                    members = members,
                    note = obj.str("note").orEmpty(),
                    fileRef = obj.str("fileBase64").orEmpty(),
                    fileName = obj.str("fileName").orEmpty()
                )
            }.orEmpty()

            val racMembers = buildList {
                listOf("racMember1", "racMember2", "racMember3", "racMember4", "racMember5").forEach { key ->
                    pd.str(key)?.takeIf { it.isNotBlank() }?.let { add(it) }
                }
                if (isEmpty()) {
                    (pd["racMembers"] as? JsonArray)?.forEach { el ->
                        runCatching { el.jsonPrimitive.contentOrNull }.getOrNull()
                            ?.takeIf { it.isNotBlank() }
                            ?.let { add(it) }
                    }
                }
            }

            return PhdScholarRecord(
                regNo = dto.regNo.trim(),
                name = dto.name.ifBlank { pd.str("name").orEmpty() }.trim(),
                email = dto.email ?: pd.str("email").orEmpty(),
                mobile = dto.mobile ?: pd.str("mobile").orEmpty(),
                specialization = pd.str("specialization") ?: pd.str("researchArea").orEmpty(),
                courseName = pd.str("courseName") ?: pd.str("course") ?: dto.programme ?: pd.str("programme").orEmpty(),
                designation = pd.str("designation").orEmpty(),
                phdType = pd.str("phdType").orEmpty(),
                department = pd.str("department").orEmpty(),
                researchTopic = pd.str("researchTopic") ?: pd.str("thesisTitle").orEmpty(),
                supervisor = pd.str("supervisor").orEmpty(),
                coSupervisor = pd.str("coSupervisor").orEmpty(),
                admissionYear = pd.str("admissionYear") ?: dto.batch ?: pd.str("batch").orEmpty(),
                exitYear = pd.str("exitYear").orEmpty(),
                admissionDate = dto.admissionDate ?: pd.str("admissionDate").orEmpty(),
                status = resolvedStatus,
                archiveDate = pd.str("archiveDate").orEmpty(),
                archivedBy = pd.str("archivedBy").orEmpty(),
                archiveReason = pd.str("archiveReason").orEmpty(),
                racChairman = pd.str("racChairman").orEmpty(),
                racSupervisor = pd.str("racSupervisor").orEmpty(),
                racMembers = racMembers,
                racExternal = pd.str("racExternal").orEmpty(),
                orderNumber = pd.str("orderNumber").orEmpty(),
                guideAllocationDate = pd.str("guideAllocationDate").orEmpty(),
                rgcRevisionNote = pd.str("rgcRevisionNote").orEmpty(),
                synopsisVivaDate = pd.str("synopsisVivaDate") ?: pd.str("synopsisPresentationDate").orEmpty(),
                synopsisVivaTime = pd.str("synopsisVivaTime") ?: pd.str("vivaTime").orEmpty(),
                synopsisVivaMode = pd.str("synopsisVivaMode").orEmpty(),
                synopsisForwardingDate = pd.str("synopsisForwardingDate") ?: pd.str("synopsisSubmissionDate").orEmpty(),
                synopsisApprovalDate = pd.str("synopsisApprovalDate").orEmpty(),
                synopsisApprovalRef = pd.str("synopsisApprovalRef").orEmpty(),
                preThesisVivaDate = pd.str("preThesisVivaDate") ?: pd.str("preThesisDate").orEmpty(),
                preThesisVivaTime = pd.str("preThesisVivaTime").orEmpty(),
                preThesisVivaMode = pd.str("preThesisVivaMode").orEmpty(),
                preThesisForwardingDate = pd.str("preThesisForwardingDate") ?: pd.str("preThesisSubmissionDate").orEmpty(),
                preThesisApprovalDate = pd.str("preThesisApprovalDate").orEmpty(),
                preThesisApprovalRef = pd.str("preThesisApprovalRef").orEmpty(),
                finalVivaDate = pd.str("finalVivaDate") ?: pd.str("vivaDate").orEmpty(),
                finalVivaTime = pd.str("finalVivaTime").orEmpty(),
                finalVivaMode = pd.str("finalVivaMode").orEmpty(),
                thesisForwardingDate = pd.str("thesisForwardingDate") ?: pd.str("thesisSubmissionDate").orEmpty(),
                degreeAwardDate = pd.str("degreeAwardDate").orEmpty(),
                thesisApprovalRef = pd.str("thesisApprovalRef").orEmpty(),
                plagiarismPercent = pd.str("plagiarismPercent").orEmpty(),
                plagiarismDate = pd.str("plagiarismDate").orEmpty(),
                feeReceiptNo = pd.str("feeReceiptNo").orEmpty(),
                feeAmountPaid = pd.str("feeAmountPaid").orEmpty(),
                feeReceiptDate = pd.str("feeReceiptDate").orEmpty(),
                noDuesRef = pd.str("noDuesRef").orEmpty(),
                noDuesCleared = pd.boolField("noDuesCleared"),
                vaultFilesBySlot = vaultMap,
                extraOtherDocs = otherDocs,
                progressReports = progressList,
                phdMarks = marksList,
                committeeHistory = historyList,
                rawProfileData = pd
            )
        }

        private fun parseVaultEntry(element: JsonElement, defaultName: String): PhdVaultFileRef? {
            return when (element) {
                is JsonPrimitive -> {
                    val raw = element.contentOrNull?.trim().orEmpty()
                    if (raw.isEmpty()) null else PhdVaultFileRef(defaultName, raw)
                }
                is JsonObject -> {
                    val data = element.str("fileBase64") ?: element.str("file") ?: element.str("storagePath")
                    if (data.isNullOrBlank()) return null
                    PhdVaultFileRef(
                        name = element.str("name") ?: defaultName,
                        fileRefOrBase64 = data,
                        storagePath = element.str("storagePath").orEmpty(),
                        uploadDate = element.str("uploadDate").orEmpty()
                    )
                }
                else -> null
            }
        }

        private fun JsonObject.str(key: String): String? =
            this[key]?.let { el ->
                runCatching {
                    val prim = el.jsonPrimitive
                    prim.contentOrNull?.takeIf { it != "null" }
                }.getOrNull()
            }

        private fun JsonObject.boolField(key: String): Boolean {
            val el = this[key] ?: return false
            return runCatching {
                val prim = el.jsonPrimitive
                prim.contentOrNull.equals("true", ignoreCase = true)
            }.getOrDefault(false)
        }
    }
}

data class PhdFilterCriteria(
    val activeTab: PhdListTab = PhdListTab.PRESENT,
    val searchQuery: String = "",
    val supervisorFilter: String = "",
    val pastStatusFilter: PhdScholarStatus? = null,
    val admissionYearFilter: String = "",
    val exitYearFilter: String = ""
) {
    val hasActiveFilters: Boolean
        get() = searchQuery.isNotBlank() ||
            supervisorFilter.isNotBlank() ||
            (activeTab == PhdListTab.PAST && (
                pastStatusFilter != null ||
                    admissionYearFilter.isNotBlank() ||
                    exitYearFilter.isNotBlank()
                ))
}

object PhdScholarProcessor {
    val STANDARD_SEMESTERS = listOf("1", "2", "3", "4", "5", "6", "7", "8")

    /**
     * Natural alphanumeric ascending comparison mirroring JS
     * `(a.regNo || '').localeCompare(b.regNo || '', undefined, { numeric: true, sensitivity: 'base' })`.
     */
    fun compareRegNoSeniority(a: String, b: String): Int {
        val left = a.trim().lowercase()
        val right = b.trim().lowercase()
        var i = 0
        var j = 0
        while (i < left.length && j < right.length) {
            val c1 = left[i]
            val c2 = right[j]
            if (c1.isDigit() && c2.isDigit()) {
                var numEnd1 = i
                while (numEnd1 < left.length && left[numEnd1].isDigit()) numEnd1++
                var numEnd2 = j
                while (numEnd2 < right.length && right[numEnd2].isDigit()) numEnd2++

                val s1 = left.substring(i, numEnd1).trimStart('0').ifEmpty { "0" }
                val s2 = right.substring(j, numEnd2).trimStart('0').ifEmpty { "0" }
                if (s1.length != s2.length) return s1.length.compareTo(s2.length)
                val numCmp = s1.compareTo(s2)
                if (numCmp != 0) return numCmp
                // Tie-break on leading zero count
                val lenCmp = (numEnd1 - i).compareTo(numEnd2 - j)
                if (lenCmp != 0) return lenCmp

                i = numEnd1
                j = numEnd2
            } else {
                if (c1 != c2) return c1.compareTo(c2)
                i++
                j++
            }
        }
        return (left.length - i).compareTo(right.length - j)
    }

    fun sortBySeniority(scholars: List<PhdScholarRecord>): List<PhdScholarRecord> =
        scholars.sortedWith { a, b -> compareRegNoSeniority(a.regNo, b.regNo) }

    fun filterScholars(
        scholars: List<PhdScholarRecord>,
        criteria: PhdFilterCriteria
    ): List<PhdScholarRecord> {
        val q = criteria.searchQuery.trim().lowercase()
        val supFilter = criteria.supervisorFilter.trim()

        return sortBySeniority(
            scholars.filter { scholar ->
                val matchesTab = when (criteria.activeTab) {
                    PhdListTab.PRESENT -> scholar.status.isPresent
                    PhdListTab.PAST -> !scholar.status.isPresent
                }
                if (!matchesTab) return@filter false

                val matchesQuery = q.isEmpty() ||
                    scholar.name.lowercase().contains(q) ||
                    scholar.regNo.lowercase().contains(q) ||
                    scholar.effectiveSupervisor.lowercase().contains(q) ||
                    scholar.coSupervisor.lowercase().contains(q) ||
                    scholar.specialization.lowercase().contains(q) ||
                    scholar.courseName.lowercase().contains(q) ||
                    scholar.researchTopic.lowercase().contains(q)

                val matchesSup = supFilter.isEmpty() ||
                    scholar.effectiveSupervisor.equals(supFilter, ignoreCase = true) ||
                    scholar.coSupervisor.equals(supFilter, ignoreCase = true)

                if (criteria.activeTab == PhdListTab.PAST) {
                    val pastStatus = criteria.pastStatusFilter
                    val matchesStatus = pastStatus == null ||
                        scholar.status == pastStatus ||
                        (pastStatus == PhdScholarStatus.PASSED_OUT && scholar.status == PhdScholarStatus.COMPLETED)
                    val matchesAdm = criteria.admissionYearFilter.isBlank() ||
                        scholar.admissionYear == criteria.admissionYearFilter
                    val matchesExit = criteria.exitYearFilter.isBlank() ||
                        scholar.exitYear == criteria.exitYearFilter
                    matchesQuery && matchesSup && matchesStatus && matchesAdm && matchesExit
                } else {
                    matchesQuery && matchesSup
                }
            }
        )
    }

    /**
     * Aggregates Faculty-wise PhD Scholar counts across Research Supervisor and Co-Supervisor roles.
     */
    fun computeFacultyWiseCounts(scholars: List<PhdScholarRecord>): List<FacultyPhdCount> {
        val supCounts = mutableMapOf<String, Int>()
        val coSupCounts = mutableMapOf<String, Int>()
        val canonicalNames = mutableMapOf<String, String>()

        fun normalizeKey(name: String): String = name.trim().lowercase()

        scholars.forEach { scholar ->
            val sup = scholar.effectiveSupervisor.trim()
            if (sup.isNotEmpty() && !sup.equals("none", ignoreCase = true) && sup != "-") {
                val key = normalizeKey(sup)
                canonicalNames.putIfAbsent(key, sup)
                supCounts[key] = (supCounts[key] ?: 0) + 1
            }
            val coSup = scholar.coSupervisor.trim()
            if (coSup.isNotEmpty() && !coSup.equals("none", ignoreCase = true) && coSup != "-") {
                val key = normalizeKey(coSup)
                canonicalNames.putIfAbsent(key, coSup)
                coSupCounts[key] = (coSupCounts[key] ?: 0) + 1
            }
        }

        return canonicalNames.keys.map { key ->
            FacultyPhdCount(
                facultyName = canonicalNames.getValue(key),
                supervisedCount = supCounts[key] ?: 0,
                coSupervisedCount = coSupCounts[key] ?: 0
            )
        }.sortedWith(compareByDescending<FacultyPhdCount> { it.totalCount }.thenBy { it.facultyName })
    }

    fun buildSemesterProgressList(existing: List<PhdProgressReport>): List<PhdProgressReport> {
        val standard = STANDARD_SEMESTERS.map { sem ->
            existing.firstOrNull { it.semester.trim() == sem } ?: PhdProgressReport(
                id = sem.toLong(),
                semester = sem,
                status = "Not Submitted",
                remarks = "Pending report submission"
            )
        }
        val extra = existing.filter { !STANDARD_SEMESTERS.contains(it.semester.trim()) }
        return standard + extra
    }

    fun distinctAdmissionYears(scholars: List<PhdScholarRecord>): List<String> =
        scholars.map { it.admissionYear.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sortedDescending()

    fun distinctExitYears(scholars: List<PhdScholarRecord>): List<String> =
        scholars.map { it.exitYear.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .sortedDescending()
}
