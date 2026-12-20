package com.shahmdmahi.rougepdf.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** In-memory handoff for transient tool results, share intents, and pre-selected URIs. */
@Singleton
class AppSessionState @Inject constructor() {
    private val _lastResult = MutableStateFlow<ToolResultData?>(null)
    val lastResult: StateFlow<ToolResultData?> = _lastResult.asStateFlow()

    private val _pendingMergeUris = MutableStateFlow<List<Uri>>(emptyList())
    val pendingMergeUris: StateFlow<List<Uri>> = _pendingMergeUris.asStateFlow()

    private val _pendingShareUri = MutableStateFlow<Uri?>(null)
    val pendingShareUri: StateFlow<Uri?> = _pendingShareUri.asStateFlow()

    private val _pendingSinglePdfUri = MutableStateFlow<Uri?>(null)
    val pendingSinglePdfUri: StateFlow<Uri?> = _pendingSinglePdfUri.asStateFlow()

    fun setLastResult(result: ToolResultData) {
        _lastResult.value = result
    }

    fun clearLastResult() {
        _lastResult.value = null
    }

    fun setPendingMergeUris(uris: List<Uri>) {
        _pendingMergeUris.value = uris
    }

    fun consumePendingMergeUris(): List<Uri> {
        val current = _pendingMergeUris.value
        _pendingMergeUris.value = emptyList()
        return current
    }

    fun setPendingShareUri(uri: Uri?) {
        _pendingShareUri.value = uri
    }

    fun consumePendingShareUri(): Uri? {
        val current = _pendingShareUri.value
        _pendingShareUri.value = null
        return current
    }

    fun setPendingSinglePdfUri(uri: Uri?) {
        _pendingSinglePdfUri.value = uri
    }

    fun consumePendingSinglePdfUri(): Uri? {
        val current = _pendingSinglePdfUri.value
        _pendingSinglePdfUri.value = null
        return current
    }
}

sealed interface PendingExternalAction {
    data class ViewPdf(val uri: Uri) : PendingExternalAction
    data class ShareSinglePdf(val uri: Uri) : PendingExternalAction
    data class MergeMultiplePdfs(val uris: List<Uri>) : PendingExternalAction
}

fun extractPdfNameHint(context: Context, uri: Uri): String = SafFileRepository(context).getDisplayName(uri)
