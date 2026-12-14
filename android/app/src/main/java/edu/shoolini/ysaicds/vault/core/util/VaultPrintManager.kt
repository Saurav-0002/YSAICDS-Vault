package edu.shoolini.ysaicds.vault.core.util

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Rect
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.print.pdf.PrintedPdfDocument
import java.io.FileOutputStream
import kotlin.math.min

/**
 * Native Android PrintManager bridge supporting PDF files and scanned images without third-party dependencies.
 */
object VaultPrintManager {

    fun printBytes(context: Context, jobTitle: String, fileName: String, bytes: ByteArray): String? {
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: return "Android Print Service is unavailable on this device."

        val lower = fileName.lowercase()
        val isPdf = lower.endsWith(".pdf") ||
            (bytes.size >= 4 && bytes[0] == '%'.code.toByte() && bytes[1] == 'P'.code.toByte() && bytes[2] == 'D'.code.toByte() && bytes[3] == 'F'.code.toByte())
        val isImage = lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".webp")

        return try {
            val adapter: PrintDocumentAdapter = when {
                isPdf -> RawPdfPrintAdapter(jobTitle.ifBlank { fileName }, bytes)
                isImage -> ImagePdfPrintAdapter(context, jobTitle.ifBlank { fileName }, bytes)
                else -> return "Direct printing is supported for PDF and image files. Open the file externally to print .$lower."
            }
            printManager.print(jobTitle.ifBlank { fileName }, adapter, PrintAttributes.Builder().build())
            null
        } catch (e: Exception) {
            "Unable to start print job: ${e.message ?: "Unexpected error"}"
        }
    }

    private class RawPdfPrintAdapter(
        private val documentName: String,
        private val pdfBytes: ByteArray
    ) : PrintDocumentAdapter() {
        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes?,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            val info = PrintDocumentInfo.Builder(documentName)
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                .build()
            callback.onLayoutFinished(info, true)
        }

        override fun onWrite(
            pages: Array<out PageRange>?,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onWriteCancelled()
                return
            }
            try {
                FileOutputStream(destination.fileDescriptor).use { out ->
                    out.write(pdfBytes)
                    out.flush()
                }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                callback.onWriteFailed(e.message)
            }
        }
    }

    private class ImagePdfPrintAdapter(
        private val context: Context,
        private val documentName: String,
        private val imageBytes: ByteArray
    ) : PrintDocumentAdapter() {
        private var currentAttributes: PrintAttributes? = null

        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes?,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            currentAttributes = newAttributes
            val info = PrintDocumentInfo.Builder(documentName)
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_PHOTO)
                .setPageCount(1)
                .build()
            callback.onLayoutFinished(info, true)
        }

        override fun onWrite(
            pages: Array<out PageRange>?,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onWriteCancelled()
                return
            }
            val attrs = currentAttributes ?: PrintAttributes.Builder().build()
            val bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
            if (bitmap == null) {
                callback.onWriteFailed("Invalid image file.")
                return
            }
            val pdfDoc = PrintedPdfDocument(context, attrs)
            try {
                val page = pdfDoc.startPage(0)
                val canvas: Canvas = page.canvas
                val margin = 24
                val availW = (canvas.width - margin * 2).coerceAtLeast(1)
                val availH = (canvas.height - margin * 2).coerceAtLeast(1)
                val scale = min(availW.toFloat() / bitmap.width, availH.toFloat() / bitmap.height)
                val drawW = (bitmap.width * scale).toInt()
                val drawH = (bitmap.height * scale).toInt()
                val left = (canvas.width - drawW) / 2
                val top = (canvas.height - drawH) / 2
                canvas.drawBitmap(bitmap, null, Rect(left, top, left + drawW, top + drawH), null)
                pdfDoc.finishPage(page)

                FileOutputStream(destination.fileDescriptor).use { out ->
                    pdfDoc.writeTo(out)
                }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                callback.onWriteFailed(e.message)
            } finally {
                pdfDoc.close()
                bitmap.recycle()
            }
        }
    }
}
