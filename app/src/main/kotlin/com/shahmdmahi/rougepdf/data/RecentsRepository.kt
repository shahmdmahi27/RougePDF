package com.shahmdmahi.rougepdf.data

import android.net.Uri
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class RecentsRepository @Inject constructor(
    private val dao: RecentFileDao,
    private val saf: SafFileRepository,
) {
    val recents: Flow<List<RecentFileEntity>> = dao.observeRecents()

    suspend fun recordOpened(
        uri: Uri,
        displayName: String,
        sizeBytes: Long,
        pageCount: Int,
        isEncrypted: Boolean,
    ) {
        saf.tryTakeReadPermission(uri)
        dao.upsert(
            RecentFileEntity(
                uriString = uri.toString(),
                displayName = displayName,
                sizeBytes = sizeBytes,
                pageCount = pageCount,
                isEncrypted = isEncrypted,
                lastOpenedEpochMs = System.currentTimeMillis(),
            ),
        )
    }

    suspend fun remove(uriString: String) {
        dao.deleteByUri(uriString)
    }

    suspend fun clearAll() {
        dao.clearAll()
    }

    suspend fun pruneUnreadable(): Int {
        val current = dao.observeRecents().first()
        var removed = 0
        for (entry in current) {
            val readable = runCatching { saf.isReadable(Uri.parse(entry.uriString)) }.getOrDefault(false)
            if (!readable) {
                dao.deleteByUri(entry.uriString)
                removed += 1
            }
        }
        return removed
    }
}
