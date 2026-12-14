package edu.shoolini.ysaicds.vault.core.model

import edu.shoolini.ysaicds.vault.core.util.VaultExcelEngine
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

@Serializable
data class TemplateRowDto(
    @SerialName("template_id")
    val templateId: String,
    val name: String = "",
    val category: String? = null,
    @SerialName("storage_path")
    val storagePath: String? = null,
    val content: JsonObject = JsonObject(emptyMap()),
    @SerialName("is_active")
    val isActive: Boolean = true,
    @SerialName("created_at")
    val createdAt: String? = null,
    @SerialName("updated_at")
    val updatedAt: String? = null
)

@Serializable
data class AppSettingWritePayload(
    val key: String,
    val value: JsonElement,
    @SerialName("updated_by")
    val updatedBy: String? = null,
    @SerialName("updated_at")
    val updatedAt: String
)

data class DepartmentTemplateRecord(
    val templateId: String,
    val name: String,
    val category: String,
    val storagePath: String = "",
    val fileRef: String = "",
    val fileName: String = "",
    val isDefault: Boolean = false,
    val isActive: Boolean = true,
    val updatedAt: String = ""
) {
    companion object {
        fun fromDto(dto: TemplateRowDto): DepartmentTemplateRecord {
            val content = dto.content
            val fileContent = str(content, "fileContent").ifBlank { str(content, "fileBase64") }
            val resolvedPath = dto.storagePath.orEmpty().ifBlank { str(content, "storagePath") }
            val resolvedRef = when {
                fileContent.isNotBlank() -> fileContent
                resolvedPath.isNotBlank() -> "sb://ysaicds-vault-documents/${resolvedPath.trimStart('/')}"
                else -> ""
            }
            val versionFileName = (content["versions"] as? JsonArray)
                ?.lastOrNull()
                ?.let { it as? JsonObject }
                ?.let { str(it, "fileName") }
                .orEmpty()
            return DepartmentTemplateRecord(
                templateId = dto.templateId,
                name = dto.name.ifBlank { str(content, "name") }.ifBlank { dto.templateId },
                category = dto.category?.takeIf { it.isNotBlank() } ?: str(content, "category").ifBlank { "custom_document" },
                storagePath = resolvedPath,
                fileRef = resolvedRef,
                fileName = versionFileName.ifBlank { "${dto.name.ifBlank { dto.templateId }}.docx" },
                isDefault = bool(content, "isDefault"),
                isActive = dto.isActive,
                updatedAt = dto.updatedAt.orEmpty().ifBlank { dto.createdAt.orEmpty() }
            )
        }
    }
}

data class TemplateCategorySpec(
    val key: String,
    val title: String,
    val description: String
)

object YsaicdsTemplateCatalog {
    val OFFICIAL_DOCUMENT_TYPES = listOf(
        TemplateCategorySpec("character", "Character Certificate", "Certify character conduct and moral standing."),
        TemplateCategorySpec("bonafide", "Bonafide Certificate", "Proof of active student status in school."),
        TemplateCategorySpec("noc", "NOC", "No objection for internship or external collaboration."),
        TemplateCategorySpec("recommendation_letter", "Recommendation Letter", "General reference or academic recommendation."),
        TemplateCategorySpec("lor", "Letter of Recommendation (LOR)", "Official recommendation letter for higher studies."),
        TemplateCategorySpec("internship", "Internship Certificate", "Certify completion of industry internship."),
        TemplateCategorySpec("training", "Training Certificate", "Certify completion of short term academic training."),
        TemplateCategorySpec("experience", "Experience Certificate", "Certify research or teaching experience."),
        TemplateCategorySpec("offer_letter", "Offer Letter", "Offer admission or academic placement."),
        TemplateCategorySpec("appointment_letter", "Appointment Letter", "Official appointment for research staff / fellows."),
        TemplateCategorySpec("relieving_letter", "Relieving Letter", "Relieve staff or scholars from current duties."),
        TemplateCategorySpec("joining_letter", "Joining Letter", "Report joining of duty or fellowship."),
        TemplateCategorySpec("id_card", "Identity Card", "Official school identity card generation."),
        TemplateCategorySpec("fee_certificate", "Fee Certificate", "Certify tuition fee structure and payments."),
        TemplateCategorySpec("migration", "Migration Certificate", "Allow migration to other universities."),
        TemplateCategorySpec("provisional_certificate", "Provisional Certificate", "Provisional degree certification."),
        TemplateCategorySpec("degree_certificate", "Degree Certificate", "Final degree certificate."),
        TemplateCategorySpec("transcript", "Transcript", "Official academic marks transcript."),
        TemplateCategorySpec("hall_ticket", "Hall Ticket / Admit Card", "Entrance/semester exam admit card."),
        TemplateCategorySpec("synopsis_viva", "Synopsis Viva Notice", "PhD synopsis viva-voce examination notice."),
        TemplateCategorySpec("thesis_viva", "Thesis Viva Notice", "PhD final thesis defense notice."),
        TemplateCategorySpec("seminar_notice", "Seminar Notice", "Notice for school seminars and research talks."),
        TemplateCategorySpec("workshop_notice", "Workshop Notice", "Notice for coding bootcamps and workshops."),
        TemplateCategorySpec("meeting_notice", "Meeting Notice", "DRC meeting notice."),
        TemplateCategorySpec("circular", "Circular", "General circulars for school faculty and students."),
        TemplateCategorySpec("office_order", "Office Order", "Official order issued by school authority."),
        TemplateCategorySpec("memorandum", "Memorandum", "Official internal school memorandum."),
        TemplateCategorySpec("custom_document", "Any Custom Document", "Create and manage custom formats.")
    )

    val EXCEL_TEMPLATES = listOf(
        VaultExcelEngine.ModuleSchema.UG_STUDENTS,
        VaultExcelEngine.ModuleSchema.PG_STUDENTS,
        VaultExcelEngine.ModuleSchema.PHD_STUDENTS,
        VaultExcelEngine.ModuleSchema.FACULTY,
        VaultExcelEngine.ModuleSchema.STAFF
    )
}

data class DepartmentNotice(
    val id: String,
    val title: String,
    val description: String,
    val category: String = "General",
    val publishedDate: String = "",
    val expiryDate: String = "",
    val createdBy: String = ""
) {
    fun toJsonObject(): JsonObject = buildJsonObject {
        put("id", JsonPrimitive(id))
        put("title", JsonPrimitive(title))
        put("desc", JsonPrimitive(description))
        put("description", JsonPrimitive(description))
        put("category", JsonPrimitive(category))
        put("date", JsonPrimitive(publishedDate))
        if (expiryDate.isNotBlank()) put("expiryDate", JsonPrimitive(expiryDate))
        if (createdBy.isNotBlank()) put("createdBy", JsonPrimitive(createdBy))
    }

    companion object {
        fun parseList(element: JsonElement?): List<DepartmentNotice> {
            val array = element as? JsonArray ?: return emptyList()
            return array.mapIndexedNotNull { idx, el ->
                val obj = el as? JsonObject ?: return@mapIndexedNotNull null
                val title = str(obj, "title")
                if (title.isBlank()) return@mapIndexedNotNull null
                DepartmentNotice(
                    id = str(obj, "id").ifBlank { "notice_${idx + 1}_${title.hashCode()}" },
                    title = title,
                    description = str(obj, "desc").ifBlank { str(obj, "description") },
                    category = str(obj, "category").ifBlank { "Department Notice" },
                    publishedDate = str(obj, "date").ifBlank { str(obj, "publishedDate") },
                    expiryDate = str(obj, "expiryDate"),
                    createdBy = str(obj, "createdBy")
                )
            }
        }

        fun toJsonArray(list: List<DepartmentNotice>): JsonArray = buildJsonArray {
            list.forEach { add(it.toJsonObject()) }
        }
    }
}

data class DepartmentDeadline(
    val id: String,
    val title: String,
    val date: String
) {
    companion object {
        fun parseList(element: JsonElement?): List<DepartmentDeadline> {
            val array = element as? JsonArray ?: return emptyList()
            return array.mapIndexedNotNull { idx, el ->
                val obj = el as? JsonObject ?: return@mapIndexedNotNull null
                val title = str(obj, "title")
                if (title.isBlank()) return@mapIndexedNotNull null
                DepartmentDeadline(
                    id = str(obj, "id").ifBlank { "deadline_${idx + 1}" },
                    title = title,
                    date = str(obj, "date")
                )
            }
        }
    }
}

@Serializable
data class FullActivityLogDto(
    val id: Long,
    @SerialName("user_id")
    val userId: String? = null,
    val username: String? = null,
    @SerialName("user_name")
    val userName: String? = null,
    val action: String,
    val details: String? = null,
    @SerialName("created_at")
    val createdAt: String? = null
)

data class FullActivityLogRecord(
    val id: Long,
    val actorName: String,
    val username: String,
    val action: String,
    val details: String,
    val createdAt: String
) {
    companion object {
        fun fromDto(dto: FullActivityLogDto): FullActivityLogRecord = FullActivityLogRecord(
            id = dto.id,
            actorName = dto.userName?.takeIf { it.isNotBlank() } ?: dto.username.orEmpty().ifBlank { "System" },
            username = dto.username.orEmpty(),
            action = dto.action,
            details = dto.details.orEmpty(),
            createdAt = dto.createdAt.orEmpty()
        )
    }
}

enum class GlobalSearchKind(val label: String) {
    UG_STUDENT("UG Student"),
    PG_STUDENT("PG Student"),
    PHD_SCHOLAR("PhD Scholar"),
    FACULTY("Faculty"),
    STAFF("Staff"),
    DOCUMENT("Document"),
    TEMPLATE("Template"),
    NOTICE("Notice")
}

data class GlobalSearchResultItem(
    val id: String,
    val kind: GlobalSearchKind,
    val title: String,
    val subtitle: String
)

object GlobalSearchEngine {
    fun search(
        query: String,
        kindFilter: GlobalSearchKind?,
        students: List<DirectoryStudentRef>,
        faculty: List<FacultyRecord>,
        staff: List<StaffRecord>,
        documents: List<VaultDocumentRecord>,
        templates: List<DepartmentTemplateRecord>,
        notices: List<DepartmentNotice>
    ): List<GlobalSearchResultItem> {
        val q = query.trim().lowercase()
        val results = mutableListOf<GlobalSearchResultItem>()

        if (kindFilter == null || kindFilter == GlobalSearchKind.UG_STUDENT || kindFilter == GlobalSearchKind.PG_STUDENT || kindFilter == GlobalSearchKind.PHD_SCHOLAR) {
            students.forEach { st ->
                val kind = when {
                    st.studentType.equals("PhD", ignoreCase = true) -> GlobalSearchKind.PHD_SCHOLAR
                    st.studentType.equals("PG", ignoreCase = true) -> GlobalSearchKind.PG_STUDENT
                    else -> GlobalSearchKind.UG_STUDENT
                }
                if (kindFilter != null && kindFilter != kind) return@forEach
                if (q.isEmpty() ||
                    st.name.lowercase().contains(q) ||
                    st.regNo.lowercase().contains(q) ||
                    st.programme.lowercase().contains(q) ||
                    st.supervisor.lowercase().contains(q)
                ) {
                    results.add(
                        GlobalSearchResultItem(
                            id = st.regNo,
                            kind = kind,
                            title = st.name,
                            subtitle = "${st.regNo} • ${st.programme.ifBlank { st.studentType }}"
                        )
                    )
                }
            }
        }

        if (kindFilter == null || kindFilter == GlobalSearchKind.FACULTY) {
            faculty.forEach { f ->
                if (q.isEmpty() ||
                    f.name.lowercase().contains(q) ||
                    f.facultyId.lowercase().contains(q) ||
                    f.email.lowercase().contains(q) ||
                    f.designation.lowercase().contains(q)
                ) {
                    results.add(
                        GlobalSearchResultItem(
                            id = f.facultyId,
                            kind = GlobalSearchKind.FACULTY,
                            title = f.name,
                            subtitle = "${f.facultyId} • ${f.designation}"
                        )
                    )
                }
            }
        }

        if (kindFilter == null || kindFilter == GlobalSearchKind.STAFF) {
            staff.forEach { s ->
                if (q.isEmpty() ||
                    s.name.lowercase().contains(q) ||
                    s.staffId.lowercase().contains(q) ||
                    s.designation.lowercase().contains(q)
                ) {
                    results.add(
                        GlobalSearchResultItem(
                            id = s.staffId,
                            kind = GlobalSearchKind.STAFF,
                            title = s.name,
                            subtitle = "${s.staffId} • ${s.designation}"
                        )
                    )
                }
            }
        }

        if (kindFilter == null || kindFilter == GlobalSearchKind.DOCUMENT) {
            documents.forEach { d ->
                if (q.isEmpty() ||
                    d.name.lowercase().contains(q) ||
                    d.category.lowercase().contains(q) ||
                    d.ownerDisplayName.lowercase().contains(q)
                ) {
                    results.add(
                        GlobalSearchResultItem(
                            id = d.docId,
                            kind = GlobalSearchKind.DOCUMENT,
                            title = d.name,
                            subtitle = "${d.category} • ${d.ownerDisplayName}"
                        )
                    )
                }
            }
        }

        if (kindFilter == null || kindFilter == GlobalSearchKind.TEMPLATE) {
            templates.forEach { t ->
                if (q.isEmpty() || t.name.lowercase().contains(q) || t.category.lowercase().contains(q)) {
                    results.add(
                        GlobalSearchResultItem(
                            id = t.templateId,
                            kind = GlobalSearchKind.TEMPLATE,
                            title = t.name,
                            subtitle = "Template • ${t.category}"
                        )
                    )
                }
            }
        }

        if (kindFilter == null || kindFilter == GlobalSearchKind.NOTICE) {
            notices.forEach { n ->
                if (q.isEmpty() || n.title.lowercase().contains(q) || n.description.lowercase().contains(q)) {
                    results.add(
                        GlobalSearchResultItem(
                            id = n.id,
                            kind = GlobalSearchKind.NOTICE,
                            title = n.title,
                            subtitle = "${n.category} • ${n.publishedDate}"
                        )
                    )
                }
            }
        }

        return results.take(80)
    }
}

private fun str(obj: JsonObject, key: String): String =
    obj[key]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.trim().orEmpty()

private fun bool(obj: JsonObject, key: String): Boolean =
    obj[key]?.let { runCatching { it.jsonPrimitive.booleanOrNull }.getOrNull() } ?: false
