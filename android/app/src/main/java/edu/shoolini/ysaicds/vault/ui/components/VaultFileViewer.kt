package edu.shoolini.ysaicds.vault.ui.components

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File

/**
 * Shared URI reader + FileProvider launcher + circular photo/initials avatar across modules.
 */
fun readUriBytesAndName(context: Context, uri: Uri): Pair<String, ByteArray>? {
    return runCatching {
        var displayName = "document.pdf"
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                displayName = cursor.getString(idx) ?: displayName
            }
        }
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return@runCatching null
        displayName to bytes
    }.getOrNull()
}

const val EXCEL_XLSX_MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

val EXCEL_PICKER_MIME_TYPES = arrayOf(
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    "application/vnd.ms-excel",
    "text/csv",
    "text/comma-separated-values"
)

fun writeBytesToUri(context: Context, uri: Uri, bytes: ByteArray): String? {
    return try {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            out.write(bytes)
            out.flush()
        } ?: return "Unable to open destination file for writing."
        null
    } catch (e: Exception) {
        "Export failed: ${e.message ?: "Write error"}"
    }
}

fun openVaultBytesWithSystemViewer(
    context: Context,
    fileName: String,
    bytes: ByteArray
): String? {
    return try {
        val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]+"), "_").ifBlank { "document.pdf" }
        val cacheDir = File(context.cacheDir, "vault_docs").apply { mkdirs() }
        val targetFile = File(cacheDir, safeName)
        targetFile.writeBytes(bytes)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", targetFile)
        val mime = when {
            safeName.endsWith(".png", ignoreCase = true) -> "image/png"
            safeName.endsWith(".jpg", ignoreCase = true) || safeName.endsWith(".jpeg", ignoreCase = true) -> "image/jpeg"
            safeName.endsWith(".webp", ignoreCase = true) -> "image/webp"
            safeName.endsWith(".pdf", ignoreCase = true) -> "application/pdf"
            else -> "*/*"
        }
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(intent)
        null
    } catch (_: ActivityNotFoundException) {
        "No viewer app installed on this device for this file type."
    } catch (e: Exception) {
        "Unable to open document: ${e.message ?: "Unknown error"}"
    }
}

@Composable
fun VaultAvatarBadge(
    initials: String,
    photoBytes: ByteArray? = null,
    size: Dp = 52.dp,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    borderColor: Color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
) {
    val imageBitmap = remember(photoBytes) {
        if (photoBytes == null || photoBytes.isEmpty()) {
            null
        } else {
            runCatching {
                BitmapFactory.decodeByteArray(photoBytes, 0, photoBytes.size)?.asImageBitmap()
            }.getOrNull()
        }
    }

    Surface(
        modifier = Modifier.size(size),
        shape = CircleShape,
        color = containerColor,
        border = BorderStroke(1.5.dp, borderColor)
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(CircleShape)
            )
        } else {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
            }
        }
    }
}
