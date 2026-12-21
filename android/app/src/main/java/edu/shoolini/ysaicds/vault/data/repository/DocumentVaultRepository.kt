package edu.shoolini.ysaicds.vault.data.repository

import edu.shoolini.ysaicds.vault.core.model.ActivityLogInsertPayload
import edu.shoolini.ysaicds.vault.core.model.AppRole
import edu.shoolini.ysaicds.vault.core.model.DirectoryStudentRef
import edu.shoolini.ysaicds.vault.core.model.DocumentRowDto
import edu.shoolini.ysaicds.vault.core.model.DocumentScopeFilter
import edu.shoolini.ysaicds.vault.core.model.DocumentWritePayload
import edu.shoolini.ysaicds.vault.core.model.FacultyRecord
import edu.shoolini.ysaicds.vault.core.model.FacultyRowDto
import edu.shoolini.ysaicds.vault.core.model.StaffRecord
import edu.shoolini.ysaicds.vault.core.model.StaffRowDto
import edu.shoolini.ysaicds.vault.core.model.StudentRowDto
import edu.shoolini.ysaicds.vault.core.model.UserSession
import edu.shoolini.ysaicds.vault.core.model.VaultDocumentRecord
import edu.shoolini.ysaicds.vault.core.supabase.SupabaseClientProvider
import edu.shoolini.ysaicds.vault.core.util.VaultFileValidator
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.exceptions.RestException
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.storage.storage
import java.io.IOException
import java.time.Instant
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

sealed interface DocumentLoadResult {
    data class Success(
        val documents: List<VaultDocumentRecord>,
        val students: List<DirectoryStudentRef>,
        val faculty: List<FacultyRecord>,
        val staff: List<StaffRecord>
    ) : DocumentLoadResult
    data class Unauthorized(val message: String) : DocumentLoadResult
    data class Error(val isNetwork: Boolean, val message: String) : DocumentLoadResult
}

sealed interface DocumentUploadResult {
    data class Success(val document: VaultDocumentRecord) : DocumentUploadResult
    data class Unauthorized(val message: String) : DocumentUploadResult
    data class Error(val isNetwork: Boolean, val message: String) : DocumentUploadResult
}

sealed interface SignedUrlResult {
    data class Success(val signedUrl: String) : SignedUrlResult
    data class Error(val message: String) : SignedUrlResult
}

interface DocumentVaultRepository {
    suspend fun loadAllDocuments(session: UserSession): DocumentLoadResult
    suspend fun uploadDocument(
        title: String,
        category: String,
        description: String,
        scope: DocumentScopeFilter,
        linkedEntityId: String,
        fileName: String,
        explicitMimeType: String?,
        fileBytes: ByteArray,
        session: UserSession
    ): DocumentUploadResult
    suspend fun downloadDocumentBytes(doc: VaultDocumentRecord): DirectoryBytesResult
    suspend fun createSignedUrl(doc: VaultDocumentRecord): SignedUrlResult
    suspend fun deleteDocument(doc: VaultDocumentRecord, session: UserSession): DirectoryDeleteResult
}

/**
 * Manages centralized repository uploads/downloads/signed URLs/deletions against `public.documents`
 * and private bucket `ysaicds-vault-documents`, plus unified read views over Student/Faculty/Staff portfolios.
 */
class SupabaseDocumentVaultRepository(
    private val supabase: SupabaseClient = SupabaseClientProvider.client,
    private val bucketName: String = SupabaseClientProvider.storageBucketName
) : DocumentVaultRepository {

    override suspend fun loadAllDocuments(session: UserSession): DocumentLoadResult {
        return try {
            coroutineScope {
                val repoDocsDeferred = async {
                    supabase.from("documents")
                        .select()
                        .decodeList<DocumentRowDto>()
                }
                val studentsDeferred = async {
                    runCatching {
                        supabase.from("students")
                            .select()
                            .decodeList<StudentRowDto>()
                    }.getOrDefault(emptyList())
                }
                val facultyDeferred = async {
                    if (session.role == AppRole.FACULTY) {
                        emptyList()
                    } else {
                        runCatching {
                            supabase.from("faculty")
                                .select()
                                .decodeList<FacultyRowDto>()
                                .map { FacultyRecord.fromDto(it) }
                        }.getOrDefault(emptyList())
                    }
                }
                val staffDeferred = async {
                    runCatching {
                        supabase.from("staff")
                            .select()
                            .decodeList<StaffRowDto>()
                            .map { StaffRecord.fromDto(it) }
                    }.getOrDefault(emptyList())
                }

                val studentRows = studentsDeferred.await()
                val studentRefs = studentRows.map { DirectoryStudentRef.fromStudentDto(it) }
                val studentMap = studentRefs.associateBy { it.regNo.trim().lowercase() }
                val facultyList = facultyDeferred.await()
                val facultyMap = facultyList.associate { it.facultyId.lowercase() to it.name }
                val staffList = staffDeferred.await()
                val staffMap = staffList.associate { it.staffId.lowercase() to it.name }

                val centralDocs = repoDocsDeferred.await().map { dto ->
                    VaultDocumentRecord.fromDocumentDto(dto, studentMap, facultyMap, staffMap)
                }

                val studentPortfolioDocs = studentRows.flatMap { VaultDocumentRecord.collectEmbeddedStudentDocuments(it) }
                val facultyDocs = facultyList.flatMap { f ->
                    f.documents.map { d ->
                        VaultDocumentRecord(
                            docId = "FAC_${f.facultyId}_${d.id}",
                            name = d.name,
                            fileName = d.name,
                            category = "Faculty Credentials",
                            scope = DocumentScopeFilter.FACULTY,
                            facultyId = f.facultyId,
                            ownerDisplayName = "${f.name} (${f.facultyId})",
                            fileRef = d.fileRef,
                            uploadDate = d.date,
                            isFromDocumentsTable = false
                        )
                    }
                }
                val staffDocs = staffList.flatMap { s ->
                    s.documents.map { d ->
                        VaultDocumentRecord(
                            docId = "STF_${s.staffId}_${d.id}",
                            name = d.name,
                            fileName = d.name,
                            category = "Staff Credentials",
                            scope = DocumentScopeFilter.STAFF,
                            staffId = s.staffId,
                            ownerDisplayName = "${s.name} (${s.staffId})",
                            fileRef = d.fileRef,
                            uploadDate = d.date,
                            isFromDocumentsTable = false
                        )
                    }
                }

                val allCombined = (centralDocs + studentPortfolioDocs + facultyDocs + staffDocs)
                    .sortedByDescending { it.uploadDate }

                DocumentLoadResult.Success(
                    documents = allCombined,
                    students = studentRefs,
                    faculty = facultyList,
                    staff = staffList
                )
            }
        } catch (e: RestException) {
            if (isAuthFailure(e)) {
                DocumentLoadResult.Unauthorized("Your session is no longer authorized. Please sign in again.")
            } else {
                DocumentLoadResult.Error(false, "Unable to load Document Vault: ${e.message ?: "Database error"}")
            }
        } catch (e: Exception) {
            val net = isNetworkException(e)
            DocumentLoadResult.Error(
                isNetwork = net,
                message = if (net) {
                    "Network error while loading Document Vault. Check your connection and retry."
                } else {
                    "Failed to load Document Vault: ${e.message ?: "Unexpected error"}"
                }
            )
        }
    }

    override suspend fun uploadDocument(
        title: String,
        category: String,
        description: String,
        scope: DocumentScopeFilter,
        linkedEntityId: String,
        fileName: String,
        explicitMimeType: String?,
        fileBytes: ByteArray,
        session: UserSession
    ): DocumentUploadResult {
        if (!session.canUploadVaultDocs) {
            return DocumentUploadResult.Error(
                isNetwork = false,
                message = "Access denied: Your account does not have permission to upload documents to the Vault."
            )
        }

        val validation = VaultFileValidator.validate(fileName, fileBytes, explicitMimeType)
        if (validation is VaultFileValidator.ValidationResult.Invalid) {
            return DocumentUploadResult.Error(isNetwork = false, message = validation.reason)
        }
        val valid = validation as VaultFileValidator.ValidationResult.Valid

        return try {
            val nowTs = System.currentTimeMillis()
            val nowIso = Instant.now().toString()
            val docId = "DOC_$nowTs"
            val cleanCategory = category.trim().ifEmpty { "Others" }
            val safeCat = sanitizeSegment(cleanCategory, "Others")
            val safeFile = sanitizeSegment(valid.cleanFileName, "$docId.${valid.extension}")
            val storagePath = "repository/$safeCat/${docId}_$safeFile"

            supabase.storage.from(bucketName).upload(storagePath, fileBytes) {
                upsert = true
            }
            val storageRef = "sb://$bucketName/$storagePath"

            val studentRegNo = if (scope == DocumentScopeFilter.STUDENTS || scope == DocumentScopeFilter.PHD) {
                linkedEntityId.trim().ifEmpty { null }
            } else {
                null
            }
            val facultyId = if (scope == DocumentScopeFilter.FACULTY) {
                linkedEntityId.trim().ifEmpty { null }
            } else {
                null
            }
            val staffId = if (scope == DocumentScopeFilter.STAFF) {
                linkedEntityId.trim().ifEmpty { null }
            } else {
                null
            }

            val displayTitle = title.trim().ifEmpty { valid.cleanFileName }
            val metadataJson = buildJsonObject {
                put("docId", JsonPrimitive(docId))
                put("name", JsonPrimitive(displayTitle))
                put("fileName", JsonPrimitive(valid.cleanFileName))
                put("category", JsonPrimitive(cleanCategory))
                if (description.isNotBlank()) put("description", JsonPrimitive(description.trim()))
                if (studentRegNo != null) put("studentRegNo", JsonPrimitive(studentRegNo))
                if (facultyId != null) put("facultyId", JsonPrimitive(facultyId))
                if (staffId != null) put("staffId", JsonPrimitive(staffId))
                put("storagePath", JsonPrimitive(storagePath))
                put("bucketName", JsonPrimitive(bucketName))
                put("mimeType", JsonPrimitive(valid.mimeType))
                put("fileSize", JsonPrimitive(valid.sizeBytes))
                put("fileBase64", JsonPrimitive(storageRef))
                put("uploadedBy", JsonPrimitive(session.displayName))
                put("uploadDate", JsonPrimitive(nowIso))
            }

            val payload = DocumentWritePayload(
                docId = docId,
                studentRegNo = studentRegNo,
                facultyId = facultyId,
                staffId = staffId,
                fileName = valid.cleanFileName,
                storagePath = storagePath,
                bucketName = bucketName,
                category = cleanCategory,
                mimeType = valid.mimeType,
                fileSize = valid.sizeBytes,
                uploadedBy = session.userId.ifBlank { null },
                metadata = metadataJson
            )

            val inserted = supabase.from("documents")
                .insert(payload) { select() }
                .decodeSingle<DocumentRowDto>()

            writeAuditLogBestEffort(
                session = session,
                action = "UPLOAD_DOCUMENT",
                details = "Uploaded '$displayTitle' ($cleanCategory) to Document Repository"
            )

            DocumentUploadResult.Success(VaultDocumentRecord.fromDocumentDto(inserted))
        } catch (e: RestException) {
            if (isAuthFailure(e)) {
                DocumentUploadResult.Unauthorized("Your session is no longer authorized. Please sign in again.")
            } else {
                DocumentUploadResult.Error(false, "Unable to upload document: ${e.message ?: "Permission or constraint error"}")
            }
        } catch (e: Exception) {
            val net = isNetworkException(e)
            DocumentUploadResult.Error(
                isNetwork = net,
                message = if (net) "Network error while uploading document." else "Upload failed: ${e.message ?: "Unexpected error"}"
            )
        }
    }

    override suspend fun downloadDocumentBytes(doc: VaultDocumentRecord): DirectoryBytesResult {
        val ref = doc.fileRef.ifBlank { doc.storagePath }
        return try {
            val trimmed = ref.trim()
            val prefix = "sb://$bucketName/"
            val bytes = when {
                trimmed.startsWith(prefix) -> {
                    val path = trimmed.removePrefix(prefix)
                    supabase.storage.from(bucketName).downloadAuthenticated(path)
                }
                trimmed.startsWith("sb://") -> {
                    val afterScheme = trimmed.removePrefix("sb://")
                    val bucket = afterScheme.substringBefore('/', bucketName)
                    val path = afterScheme.substringAfter('/', "")
                    supabase.storage.from(bucket).downloadAuthenticated(path)
                }
                trimmed.startsWith("data:") -> {
                    val b64 = trimmed.substringAfter("base64,", "")
                    android.util.Base64.decode(b64, android.util.Base64.DEFAULT)
                }
                trimmed.startsWith("JVBERi") || trimmed.startsWith("iVBORw0KGgo") || trimmed.startsWith("/9j/") -> {
                    android.util.Base64.decode(trimmed, android.util.Base64.DEFAULT)
                }
                else -> {
                    supabase.storage.from(doc.bucketName.ifBlank { bucketName }).downloadAuthenticated(trimmed.trimStart('/'))
                }
            }
            DirectoryBytesResult.Success(fileName = doc.fileName.ifBlank { doc.name }, bytes = bytes)
        } catch (e: RestException) {
            if (isAuthFailure(e)) {
                DirectoryBytesResult.Unauthorized("Session authorization required to download this document.")
            } else {
                DirectoryBytesResult.Error(false, "Unable to download document: ${e.message ?: "Access denied"}")
            }
        } catch (e: Exception) {
            val net = isNetworkException(e)
            DirectoryBytesResult.Error(
                isNetwork = net,
                message = if (net) "Network error while downloading document." else "Download failed: ${e.message}"
            )
        }
    }

    override suspend fun createSignedUrl(doc: VaultDocumentRecord): SignedUrlResult {
        val rawPath = when {
            doc.storagePath.isNotBlank() -> doc.storagePath.trimStart('/')
            doc.fileRef.startsWith("sb://$bucketName/") -> doc.fileRef.removePrefix("sb://$bucketName/")
            else -> return SignedUrlResult.Error("This document is stored inline and has no cloud signed URL.")
        }
        return try {
            val signed = supabase.storage.from(doc.bucketName.ifBlank { bucketName })
                .createSignedUrl(path = rawPath, expiresIn = 3600.seconds)
            SignedUrlResult.Success(signed)
        } catch (e: Exception) {
            SignedUrlResult.Error("Unable to create signed URL: ${e.message ?: "Storage error"}")
        }
    }

    override suspend fun deleteDocument(doc: VaultDocumentRecord, session: UserSession): DirectoryDeleteResult {
        if (!session.canDeleteVaultDocs) {
            return DirectoryDeleteResult.Error(
                isNetwork = false,
                message = "Access denied: You do not have permission to delete repository documents."
            )
        }
        if (!doc.canDeleteFromRepository) {
            return DirectoryDeleteResult.Error(
                isNetwork = false,
                message = "Portfolio documents are managed directly inside the corresponding Student/Faculty/Staff profile."
            )
        }
        return try {
            val path = doc.storagePath.ifBlank {
                doc.fileRef.removePrefix("sb://$bucketName/")
            }.trimStart('/')
            if (path.isNotBlank() && !path.startsWith("data:")) {
                runCatching {
                    supabase.storage.from(doc.bucketName.ifBlank { bucketName }).delete(listOf(path))
                }
            }
            supabase.from("documents")
                .delete {
                    filter { eq("doc_id", doc.docId) }
                }
            writeAuditLogBestEffort(
                session = session,
                action = "DELETE_DOCUMENT",
                details = "Deleted repository document '${doc.name}' (${doc.docId})"
            )
            DirectoryDeleteResult.Success
        } catch (e: RestException) {
            if (isAuthFailure(e)) {
                DirectoryDeleteResult.Unauthorized("Your session is no longer authorized. Please sign in again.")
            } else {
                DirectoryDeleteResult.Error(false, "Unable to delete document: ${e.message ?: "Access denied"}")
            }
        } catch (e: Exception) {
            val net = isNetworkException(e)
            DirectoryDeleteResult.Error(net, if (net) "Network error while deleting document." else "Delete failed: ${e.message}")
        }
    }

    private suspend fun writeAuditLogBestEffort(session: UserSession, action: String, details: String) {
        runCatching {
            supabase.from("activity_logs").insert(
                ActivityLogInsertPayload(
                    userId = session.userId,
                    username = session.email,
                    userName = session.displayName,
                    action = action,
                    details = details
                )
            )
        }
    }

    private fun sanitizeSegment(name: String, fallback: String): String {
        val cleaned = name.trim().replace(Regex("[^a-zA-Z0-9._-]+"), "_").trim('_')
        return cleaned.ifEmpty { fallback }
    }

    private fun isAuthFailure(e: RestException): Boolean =
        e.statusCode == 401 || e.statusCode == 403 || e.message.orEmpty().contains("jwt", ignoreCase = true)

    private fun isNetworkException(throwable: Throwable): Boolean {
        var current: Throwable? = throwable
        while (current != null) {
            if (current is IOException) return true
            val msg = current.message.orEmpty().lowercase()
            if (msg.contains("unable to resolve host") ||
                msg.contains("failed to connect") ||
                msg.contains("timeout") ||
                msg.contains("network") ||
                msg.contains("connection reset")
            ) {
                return true
            }
            current = current.cause
        }
        return false
    }
}
