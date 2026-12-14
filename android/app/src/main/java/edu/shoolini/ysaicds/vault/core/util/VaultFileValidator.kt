package edu.shoolini.ysaicds.vault.core.util

/**
 * Validates file extensions, MIME types, and size constraints for YSAICDS Vault uploads.
 */
object VaultFileValidator {
    const val MAX_UPLOAD_BYTES: Long = 20L * 1024L * 1024L // 20 MB

    val SUPPORTED_EXTENSIONS = setOf("pdf", "doc", "docx", "xls", "xlsx", "jpg", "jpeg", "png")

    val SUPPORTED_PICKER_MIME_TYPES = arrayOf(
        "application/pdf",
        "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/vnd.ms-excel",
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
        "image/jpeg",
        "image/png"
    )

    sealed interface ValidationResult {
        data class Valid(
            val cleanFileName: String,
            val extension: String,
            val mimeType: String,
            val sizeBytes: Long
        ) : ValidationResult
        data class Invalid(val reason: String) : ValidationResult
    }

    fun validate(fileName: String, bytes: ByteArray, explicitMime: String? = null): ValidationResult {
        val cleanName = fileName.trim().ifBlank { return ValidationResult.Invalid("File name is empty.") }
        if (bytes.isEmpty()) {
            return ValidationResult.Invalid("Selected file '$cleanName' is empty (0 bytes).")
        }
        if (bytes.size.toLong() > MAX_UPLOAD_BYTES) {
            return ValidationResult.Invalid(
                "File '${cleanName}' (${formatSize(bytes.size.toLong())}) exceeds the 20 MB upload limit."
            )
        }
        val ext = cleanName.substringAfterLast('.', "").lowercase()
        val resolvedExt = if (ext in SUPPORTED_EXTENSIONS) {
            ext
        } else {
            inferExtensionFromMime(explicitMime)
        }
        if (resolvedExt == null || resolvedExt !in SUPPORTED_EXTENSIONS) {
            return ValidationResult.Invalid(
                "Unsupported file type '.$ext'. Allowed formats: PDF, DOC, DOCX, XLS, XLSX, JPG, JPEG, PNG."
            )
        }
        val mime = explicitMime?.takeIf { it.isNotBlank() && it != "application/octet-stream" }
            ?: mimeForExtension(resolvedExt)
        val finalName = if (ext in SUPPORTED_EXTENSIONS) cleanName else "$cleanName.$resolvedExt"
        return ValidationResult.Valid(
            cleanFileName = finalName,
            extension = resolvedExt,
            mimeType = mime,
            sizeBytes = bytes.size.toLong()
        )
    }

    fun mimeForExtension(ext: String): String = when (ext.lowercase()) {
        "pdf" -> "application/pdf"
        "doc" -> "application/msword"
        "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        "xls" -> "application/vnd.ms-excel"
        "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        else -> "application/octet-stream"
    }

    private fun inferExtensionFromMime(mime: String?): String? = when (mime?.lowercase()?.trim()) {
        "application/pdf" -> "pdf"
        "application/msword" -> "doc"
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document" -> "docx"
        "application/vnd.ms-excel" -> "xls"
        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet" -> "xlsx"
        "image/jpeg", "image/jpg" -> "jpg"
        "image/png" -> "png"
        else -> null
    }

    fun formatSize(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(java.util.Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format(java.util.Locale.US, "%.2f MB", mb)
    }
}
