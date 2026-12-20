package com.shahmdmahi.rougepdf.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.shahmdmahi.rougepdf.engine.CachePurger
import java.io.File
import java.text.DecimalFormat
import kotlin.math.log10
import kotlin.math.pow

/** Holds the most recent tool output transiently inside app memory for the Result screen. */
data class ToolResultData(
    val toolTitle: String,
    val outputFiles: List<File>,
    val primaryDisplayName: String,
    val mimeType: String,
    val pageCount: Int,
    val totalSizeBytes: Long,
    val beforeSizeBytes: Long? = null,
    val didShrink: Boolean? = null,
    val textPreview: String? = null,
    val hasSelectableText: Boolean? = null,
    val note: String? = null,
) {
    val primaryFile: File?
        get() = outputFiles.firstOrNull()

    fun isSinglePdf(): Boolean = outputFiles.size == 1 && mimeType == "application/pdf"
}

object ByteFormatter {
    fun format(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB")
        val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
        val value = bytes / 1024.0.pow(digitGroups.toDouble())
        val pattern = if (digitGroups == 0) "#,##0" else "#,##0.#"
        return "${DecimalFormat(pattern).format(value)} ${units[digitGroups]}"
    }
}

fun File.asCacheShareUri(context: Context): Uri {
    val shareDir = CachePurger.shareDir(context.cacheDir)
    val copy = File(shareDir, name)
    if (absolutePath != copy.absolutePath) {
        copyTo(copy, overwrite = true)
    }
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", copy)
}
