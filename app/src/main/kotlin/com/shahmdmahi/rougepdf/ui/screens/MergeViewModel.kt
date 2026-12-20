package com.shahmdmahi.rougepdf.ui.screens

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahmdmahi.rougepdf.data.AppSessionState
import com.shahmdmahi.rougepdf.data.SafFileRepository
import com.shahmdmahi.rougepdf.data.SettingsRepository
import com.shahmdmahi.rougepdf.data.ToolResultData
import com.shahmdmahi.rougepdf.engine.PdfBoxEngine
import com.shahmdmahi.rougepdf.engine.PdfEngineError
import com.shahmdmahi.rougepdf.engine.PdfEngineResult
import com.shahmdmahi.rougepdf.engine.ProgressUpdate
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class SelectedPdfItem(
    val id: String,
    val uri: Uri,
    val displayName: String,
    val localFile: File,
    val sizeBytes: Long,
    val pageCount: Int,
)

data class MergeUiState(
    val items: List<SelectedPdfItem> = emptyList(),
    val isLoading: Boolean = false,
    val progress: ProgressUpdate? = null,
    val error: PdfEngineError? = null,
)

@HiltViewModel
class MergeViewModel @Inject constructor(
    private val engine: PdfBoxEngine,
    private val safRepository: SafFileRepository,
    private val sessionState: AppSessionState,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(MergeUiState())
    val uiState: StateFlow<MergeUiState> = _uiState.asStateFlow()
    private var activeJob: Job? = null

    fun consumePendingUris() {
        val pending = sessionState.consumePendingMergeUris()
        if (pending.isNotEmpty()) {
            addUris(pending)
        }
    }

    fun addUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val added = mutableListOf<SelectedPdfItem>()
            var lastError: PdfEngineError? = null
            for (uri in uris) {
                val copy = safRepository.copyUriToScratch(uri, prefix = "merge_in_")
                if (copy == null) {
                    lastError = PdfEngineError.IoFailure("Could not read file.")
                    continue
                }
                when (val inspect = engine.inspect(copy.file)) {
                    is PdfEngineResult.Failure -> {
                        copy.file.delete()
                        lastError = inspect.error
                    }

                    is PdfEngineResult.Success -> {
                        val info = inspect.value
                        if (info.isEncrypted) {
                            copy.file.delete()
                            lastError = PdfEngineError.PasswordRequired
                        } else if (info.pageCount == 0) {
                            copy.file.delete()
                            lastError = PdfEngineError.ZeroPages
                        } else {
                            added.add(
                                SelectedPdfItem(
                                    id = "${System.nanoTime()}_${added.size}",
                                    uri = uri,
                                    displayName = copy.displayName,
                                    localFile = copy.file,
                                    sizeBytes = copy.sizeBytes,
                                    pageCount = info.pageCount,
                                ),
                            )
                        }
                    }
                }
            }
            _uiState.update { state ->
                state.copy(
                    items = state.items + added,
                    isLoading = false,
                    error = if (added.isEmpty()) lastError else lastError,
                )
            }
        }
    }

    fun moveUp(index: Int) {
        _uiState.update { state ->
            if (index <= 0 || index >= state.items.size) return@update state
            val list = state.items.toMutableList()
            val item = list.removeAt(index)
            list.add(index - 1, item)
            state.copy(items = list)
        }
    }

    fun moveDown(index: Int) {
        _uiState.update { state ->
            if (index < 0 || index >= state.items.lastIndex) return@update state
            val list = state.items.toMutableList()
            val item = list.removeAt(index)
            list.add(index + 1, item)
            state.copy(items = list)
        }
    }

    fun removeItem(index: Int) {
        _uiState.update { state ->
            if (index !in state.items.indices) return@update state
            val list = state.items.toMutableList()
            val removed = list.removeAt(index)
            removed.localFile.delete()
            state.copy(items = list)
        }
    }

    fun merge(title: String, onSuccess: () -> Unit) {
        val current = _uiState.value.items
        if (current.size < 2) {
            _uiState.update { it.copy(error = PdfEngineError.EmptyInput) }
            return
        }
        val output = safRepository.newScratchOutputFile("rougepdf_merged.pdf")
        activeJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, progress = ProgressUpdate(0, 1)) }
            when (
                val result = engine.merge(
                    inputs = current.map { it.localFile },
                    outputFile = output,
                    onProgress = { p -> _uiState.update { it.copy(progress = p) } },
                )
            ) {
                is PdfEngineResult.Failure -> {
                    _uiState.update { it.copy(isLoading = false, progress = null, error = result.error) }
                }

                is PdfEngineResult.Success -> {
                    val info = result.value
                    settingsRepository.incrementCompletedTasks()
                    sessionState.setLastResult(
                        ToolResultData(
                            toolTitle = title,
                            outputFiles = listOf(info.file),
                            primaryDisplayName = "merged_${info.pageCount}p.pdf",
                            mimeType = "application/pdf",
                            pageCount = info.pageCount,
                            totalSizeBytes = info.sizeBytes,
                        ),
                    )
                    _uiState.update { it.copy(isLoading = false, progress = null) }
                    onSuccess()
                }
            }
        }
    }

    fun cancel() {
        activeJob?.cancel()
        activeJob = null
        _uiState.update { it.copy(isLoading = false, progress = null, error = PdfEngineError.Cancelled) }
    }

    override fun onCleared() {
        _uiState.value.items.forEach { it.localFile.delete() }
        super.onCleared()
    }
}
