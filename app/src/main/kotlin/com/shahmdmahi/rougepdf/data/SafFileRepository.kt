package com.shahmdmahi.rougepdf.data

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.shahmdmahi.rougepdf.engine.CachePurger
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import javax.inject.Inject
import javax.inject.Singleton

data class LocalPdfCopy(
    val sourceUri: Uri,
    val displayName: String,
    val file: File,
    val sizeBytes: Long,
)

/** Handles Storage Access Framework reads, persistable grants, atomic exports, and FileProvider shares. */
@Singleton
class SafFileRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val resolver: ContentResolver = context.contentResolver

    fun tryTakeReadPermission(uri: Uri) {
        runCatching {
            resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun getDisplayName(uri: Uri): String {
        val fromQuery = runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
        return fromQuery?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment?.substringAfterLast('/') ?: "document.pdf"
    }

    fun isReadable(uri: Uri): Boolean = runCatching {
        resolver.openAssetFileDescriptor(uri, "r")?.use { true } ?: false
    }.getOrDefault(false)

    suspend fun copyUriToScratch(uri: Uri, prefix: String = "input_"): LocalPdfCopy? = withContext(Dispatchers.IO) {
        tryTakeReadPermission(uri)
        val scratch = CachePurger.scratchDir(context.cacheDir)
        val displayName = getDisplayName(uri)
        val extension = displayName.substringAfterLast('.', "bin").take(8)
        val dest = File.createTempFile(prefix, ".$extension", scratch)
        val ok = runCatching {
            resolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output ->
                    input.copyTo(output)
                    output.fd.sync()
                }
                true
            } ?: false
        }.getOrDefault(false)
        if (!ok || !dest.exists() || dest.length() == 0L) {
            dest.delete()
            null
        } else {
            LocalPdfCopy(
                sourceUri = uri,
                displayName = displayName,
                file = dest,
                sizeBytes = dest.length(),
            )
        }
    }

    suspend fun saveFileToUri(source: File, targetUri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            resolver.openOutputStream(targetUri, "wt")?.use { output ->
                FileInputStream(source).use { input ->
                    input.copyTo(output)
                }
                output.flush()
                true
            } ?: false
        }.getOrDefault(false)
    }

    suspend fun saveFilesToTree(files: List<File>, treeUri: Uri, mimeType: String): Int = withContext(Dispatchers.IO) {
        val directory = DocumentFile.fromTreeUri(context, treeUri) ?: return@withContext 0
        var savedCount = 0
        for (file in files) {
            val created = directory.createFile(mimeType, file.name) ?: continue
            if (saveFileToUri(file, created.uri)) {
                savedCount += 1
            }
        }
        savedCount
    }

    fun prepareShareFile(source: File, desiredName: String): Uri {
        val shareDir = CachePurger.shareDir(context.cacheDir)
        val safeName = desiredName.replace(Regex("""[^A-Za-z0-9._-]"""), "_").ifBlank { "output.pdf" }
        val target = File(shareDir, safeName)
        if (source.absolutePath != target.absolutePath) {
            source.copyTo(target, overwrite = true)
        }
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", target)
    }

    fun createShareIntent(file: File, displayName: String, mimeType: String): Intent {
        val uri = prepareShareFile(file, displayName)
        return Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun newScratchOutputFile(name: String): File {
        val safe = name.replace(Regex("""[^A-Za-z0-9._-]"""), "_").ifBlank { "rougepdf_output.pdf" }
        return File(CachePurger.scratchDir(context.cacheDir), safe)
    }

    fun newScratchDirectory(prefix: String): File = File(CachePurger.scratchDir(context.cacheDir), "${prefix}_${System.currentTimeMillis()}").apply { mkdirs() }

    fun managedCacheBytes(): Long = CachePurger.managedBytes(context.cacheDir)

    fun purgeCache() {
        CachePurger.purge(context.cacheDir)
    }
}
