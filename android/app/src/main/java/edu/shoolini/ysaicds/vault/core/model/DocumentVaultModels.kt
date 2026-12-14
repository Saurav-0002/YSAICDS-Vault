package edu.shoolini.ysaicds.vault.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

enum class DocumentScopeFilter(val label: String) {
    ALL("All"),
    DEPARTMENT("Department"),
    STUDENTS("UG / PG Students"),
    PHD("PhD Scholars"),
    FACULTY("Faculty"),
    STAFF("Staff")
}

object VaultDocumentCategories {
    val DEPARTMENT_CATEGORIES = listOf(
        "Circulars",
        "Office Orders",
        "Notices",
        "Official Letters",
        "Others"
    )
    val ALL_FILTER_CATEGORIES = listOf("All") + DEPARTMENT_CATEGORIES
}

@Serializable
data class DocumentRowDto(
    @SerialName("doc_id")
    val docId: String,
    @SerialName("student_reg_no")
    val studentRegNo: String? = null,
    @SerialName("faculty_id")
    val facultyId: String? = null,
    @SerialName("staff_id")
    val staffId: String? = null,
    @SerialName("file_name")
    val fileName: String = "",
    @SerialName("storage_path")
    val storagePath: String = "",
    @SerialName("bucket_name")
    val bucketName: String = "ysaicds-vault-documents",
    val category: String? = null,
    @SerialName("mime_type")
    val mimeType: String? = null,
    @SerialName("file_size")
    val fileSize: Long? = null,
    @SerialName("uploaded_by")
    val uploadedBy: String? = null,
    val metadata: JsonObject = JsonObject(emptyMap()),
    @SerialName("created_at")
    val createdAt: String? = null
)

@Serializable
data class DocumentWritePayload(
    @SerialName("doc_id")
    val docId: String,
    @SerialName("student_reg_no")
    val studentRegNo: String? = null,
    @SerialName("faculty_id")
    val facultyId: String? = null,
    @SerialName("staff_id")
    val staffId: String? = null,
    @SerialName("file_name")
    val fileName: String,
    @SerialName("storage_path")
    val storagePath: String,
    @SerialName("bucket_name")
    val bucketName: String,
    val category: String,
    @SerialName("mime_type")
    val mimeType: String? = null,
    @SerialName("file_size")
    val fileSize: Long? = null,
    @SerialName("uploaded_by")
    val uploadedBy: String? = null,
    val metadata: JsonObject
)

/**
 * Unified Document Vault item representing either a row in `public.documents`
 * or an embedded document inside `students` (UG/PG/PhD), `faculty`, or `staff`.
 */
data class VaultDocumentRecord(
    val docId: String,
    val name: String,
    val fileName: String,
    val category: String,
    val description: String = "",
    val scope: DocumentScopeFilter,
    val studentRegNo: String = "",
    val studentType: String = "",
    val ownerDisplayName: String = "",
    val facultyId: String = "",
    val staffId: String = "",
    val storagePath: String = "",
    val bucketName: String = "ysaicds-vault-documents",
    val fileRef: String = "",
    val mimeType: String = "",
    val fileSize: Long = 0L,
    val uploadedByName: String = "",
    val uploadDate: String = "",
    val isFromDocumentsTable: Boolean = true
) {
    val canDeleteFromRepository: Boolean
        get() = isFromDocumentsTable

    companion object {
        fun fromDocumentDto(
            dto: DocumentRowDto,
            studentLookup: Map<String, DirectoryStudentRef> = emptyMap(),
            facultyLookup: Map<String, String> = emptyMap(),
            staffLookup: Map<String, String> = emptyMap()
        ): VaultDocumentRecord {
            val meta = dto.metadata
            val name = metaStr(meta, "name").ifBlank { dto.fileName }.ifBlank { dto.docId }
            val ref = if (dto.storagePath.isNotBlank()) {
                "sb://${dto.bucketName.ifBlank { "ysaicds-vault-documents" }}/${dto.storagePath.trimStart('/')}"
            } else {
                metaStr(meta, "fileBase64")
            }
            val stuReg = dto.studentRegNo.orEmpty().ifBlank { metaStr(meta, "studentRegNo") }
            val facId = dto.facultyId.orEmpty().ifBlank { metaStr(meta, "facultyId") }
            val stfId = dto.staffId.orEmpty().ifBlank { metaStr(meta, "staffId") }
            val student = studentLookup[stuReg.trim().lowercase()]

            val scope = when {
                stuReg.isNotBlank() && student?.isPhd == true -> DocumentScopeFilter.PHD
                stuReg.isNotBlank() -> DocumentScopeFilter.STUDENTS
                facId.isNotBlank() -> DocumentScopeFilter.FACULTY
                stfId.isNotBlank() -> DocumentScopeFilter.STAFF
                else -> DocumentScopeFilter.DEPARTMENT
            }
            val ownerName = when {
                student != null -> "${student.name} (${student.regNo})"
                stuReg.isNotBlank() -> stuReg
                facId.isNotBlank() -> facultyLookup[facId.lowercase()]?.let { "$it ($facId)" } ?: facId
                stfId.isNotBlank() -> staffLookup[stfId.lowercase()]?.let { "$it ($stfId)" } ?: stfId
                else -> "YSAICDS Department"
            }

            return VaultDocumentRecord(
                docId = dto.docId,
                name = name,
                fileName = dto.fileName.ifBlank { name },
                category = dto.category?.takeIf { it.isNotBlank() } ?: metaStr(meta, "category").ifBlank { "Others" },
                description = metaStr(meta, "description"),
                scope = scope,
                studentRegNo = stuReg,
                studentType = student?.studentType.orEmpty(),
                ownerDisplayName = ownerName,
                facultyId = facId,
                staffId = stfId,
                storagePath = dto.storagePath,
                bucketName = dto.bucketName.ifBlank { "ysaicds-vault-documents" },
                fileRef = ref,
                mimeType = dto.mimeType.orEmpty().ifBlank { metaStr(meta, "mimeType") },
                fileSize = dto.fileSize ?: metaLong(meta, "fileSize") ?: 0L,
                uploadedByName = metaStr(meta, "uploadedBy"),
                uploadDate = metaStr(meta, "uploadDate").ifBlank { dto.createdAt.orEmpty() },
                isFromDocumentsTable = true
            )
        }

        fun collectEmbeddedStudentDocuments(dto: StudentRowDto): List<VaultDocumentRecord> {
            val pd = dto.profileData
            val stType = dto.studentType?.takeIf { it.isNotBlank() } ?: metaStr(pd, "type").ifBlank { "UG" }
            val isPhd = stType.trim().equals("PhD", ignoreCase = true)
            val scope = if (isPhd) DocumentScopeFilter.PHD else DocumentScopeFilter.STUDENTS
            val owner = "${dto.name} (${dto.regNo})"
            val results = mutableListOf<VaultDocumentRecord>()

            // PhD vault slots
            val vaultObj = pd["vault"] as? JsonObject
            vaultObj?.forEach { (slotKey, el) ->
                val obj = el as? JsonObject ?: return@forEach
                val ref = metaStr(obj, "fileBase64").ifBlank { metaStr(obj, "storagePath") }
                if (ref.isNotBlank()) {
                    val fName = metaStr(obj, "name").ifBlank { "${slotKey}_${dto.regNo}.pdf" }
                    results.add(
                        VaultDocumentRecord(
                            docId = "STU_${dto.regNo}_VAULT_$slotKey",
                            name = fName,
                            fileName = fName,
                            category = PhdVaultCategory.entries.firstOrNull {
                                it.slotKey == slotKey || it.legacyAliases.any { a -> a.equals(slotKey, ignoreCase = true) }
                            }?.displayTitle ?: slotKey,
                            scope = scope,
                            studentRegNo = dto.regNo,
                            studentType = stType,
                            ownerDisplayName = owner,
                            fileRef = ref,
                            uploadDate = metaStr(obj, "uploadDate"),
                            isFromDocumentsTable = false
                        )
                    )
                }
            }

            // PhD vaultFiles array
            (pd["vaultFiles"] as? JsonArray)?.forEachIndexed { idx, el ->
                val obj = el as? JsonObject ?: return@forEachIndexed
                val ref = metaStr(obj, "fileBase64").ifBlank { metaStr(obj, "storagePath") }
                if (ref.isNotBlank()) {
                    val fName = metaStr(obj, "name").ifBlank { "PhD_File_${idx + 1}.pdf" }
                    val cat = metaStr(obj, "category").ifBlank { "PhD Vault" }
                    results.add(
                        VaultDocumentRecord(
                            docId = "STU_${dto.regNo}_VF_$idx",
                            name = fName,
                            fileName = fName,
                            category = cat,
                            scope = scope,
                            studentRegNo = dto.regNo,
                            studentType = stType,
                            ownerDisplayName = owner,
                            fileRef = ref,
                            uploadDate = metaStr(obj, "uploadDate"),
                            isFromDocumentsTable = false
                        )
                    )
                }
            }

            // General student documents array
            (pd["documents"] as? JsonArray)?.forEachIndexed { idx, el ->
                val obj = el as? JsonObject ?: return@forEachIndexed
                val ref = metaStr(obj, "fileBase64").ifBlank { metaStr(obj, "file") }
                if (ref.isNotBlank()) {
                    val fName = metaStr(obj, "name").ifBlank { "Student_Doc_${idx + 1}.pdf" }
                    results.add(
                        VaultDocumentRecord(
                            docId = "STU_${dto.regNo}_DOC_$idx",
                            name = fName,
                            fileName = fName,
                            category = metaStr(obj, "category").ifBlank { "Student Vault" },
                            scope = scope,
                            studentRegNo = dto.regNo,
                            studentType = stType,
                            ownerDisplayName = owner,
                            fileRef = ref,
                            uploadDate = metaStr(obj, "uploadDate").ifBlank { metaStr(obj, "date") },
                            isFromDocumentsTable = false
                        )
                    )
                }
            }
            return results
        }
    }
}

data class DocumentFilterCriteria(
    val searchQuery: String = "",
    val categoryFilter: String = "All",
    val scopeFilter: DocumentScopeFilter = DocumentScopeFilter.ALL
) {
    val hasActiveFilters: Boolean
        get() = searchQuery.isNotBlank() ||
            categoryFilter != "All" ||
            scopeFilter != DocumentScopeFilter.ALL
}

object DocumentListProcessor {
    fun filterDocuments(
        list: List<VaultDocumentRecord>,
        criteria: DocumentFilterCriteria
    ): List<VaultDocumentRecord> {
        val q = criteria.searchQuery.trim().lowercase()
        return list.filter { doc ->
            val matchesScope = criteria.scopeFilter == DocumentScopeFilter.ALL || doc.scope == criteria.scopeFilter
            val matchesCat = criteria.categoryFilter == "All" ||
                doc.category.equals(criteria.categoryFilter, ignoreCase = true) ||
                doc.category.lowercase().contains(criteria.categoryFilter.lowercase())
            val matchesSearch = q.isEmpty() ||
                doc.name.lowercase().contains(q) ||
                doc.category.lowercase().contains(q) ||
                doc.description.lowercase().contains(q) ||
                doc.ownerDisplayName.lowercase().contains(q) ||
                doc.studentRegNo.lowercase().contains(q) ||
                doc.facultyId.lowercase().contains(q) ||
                doc.staffId.lowercase().contains(q) ||
                doc.uploadedByName.lowercase().contains(q)
            matchesScope && matchesCat && matchesSearch
        }.sortedByDescending { it.uploadDate }
    }
}

private fun metaStr(obj: JsonObject, key: String): String {
    val el = obj[key] ?: return ""
    return runCatching { el.jsonPrimitive.contentOrNull }.getOrNull()?.trim().orEmpty()
}

private fun metaLong(obj: JsonObject, key: String): Long? {
    val el = obj[key] ?: return null
    return runCatching { el.jsonPrimitive.longOrNull }.getOrNull()
}
