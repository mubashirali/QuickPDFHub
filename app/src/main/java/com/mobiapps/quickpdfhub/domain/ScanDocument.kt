package com.mobiapps.quickpdfhub.domain

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.core.content.FileProvider
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "ScanDocument"

object ScanDocument {

    fun options(asPdf: Boolean): GmsDocumentScannerOptions =
        GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .setResultFormats(
                if (asPdf) GmsDocumentScannerOptions.RESULT_FORMAT_PDF
                else GmsDocumentScannerOptions.RESULT_FORMAT_JPEG,
            )
            .build()

    internal fun baseName(timeMillis: Long): String =
        "Scan_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(timeMillis))

    suspend fun save(
        context: Context,
        result: GmsDocumentScanningResult,
        asPdf: Boolean,
        timeMillis: Long = System.currentTimeMillis(),
    ): WorkResult = withContext(Dispatchers.IO) {
        try {
            val base = baseName(timeMillis)
            val sources = if (asPdf) listOfNotNull(result.pdf?.uri)
            else result.pages.orEmpty().map { it.imageUri }
            if (sources.isEmpty()) return@withContext WorkResult.Error("The scan produced no pages.")

            val files = sources.mapIndexed { i, src ->
                val name = if (asPdf) "$base.pdf" else "${base}_page${i + 1}.jpg"
                File(context.cacheDir, name).also { copy(context, src, it) }
            }
            val uris = files.map { FileProvider.getUriForFile(context, "${context.packageName}.provider", it) }
            val size = files.sumOf { it.length() }

            WorkResult.Success(
                outputUri = uris.first(),
                outputFileName = files.first().name,
                sizeBeforeBytes = size,
                sizeAfterBytes = size,
                outputUris = if (asPdf) emptyList() else uris,
                pageCount = if (asPdf) 0 else files.size,
            )
        } catch (e: Exception) {
            Log.e(TAG, "save failed", e)
            WorkResult.Error("Could not save the scan: ${e.message}")
        }
    }

    private fun copy(context: Context, src: Uri, dest: File) {
        val input = context.contentResolver.openInputStream(src) ?: error("Cannot read scan output.")
        input.use { i -> dest.outputStream().use { i.copyTo(it) } }
    }
}
