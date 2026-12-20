package com.shahmdmahi.rougepdf.ui.screens

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahmdmahi.rougepdf.data.RecentsRepository
import com.shahmdmahi.rougepdf.data.SafFileRepository
import com.shahmdmahi.rougepdf.engine.PdfBoxEngine
import com.shahmdmahi.rougepdf.engine.PdfEngineError
import com.shahmdmahi.rougepdf.engine.PdfEngineResult
import com.shahmdmahi.rougepdf.engine.PdfPageRenderer
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

data class ViewerUiState(
    val displayName: String = "",
    val pageCount: Int = 0,
    val currentPageIndex: Int = 0,
    val isLoading: Boolean = false,
    val needsPassword: Boolean = false,
    val wrongPassword: Boolean = false,
    val error: PdfEngineError? = null,
    val missingFile: Boolean = false,
    val nightMode: Boolean = false,
    val showThumbnails: Boolean = false,
    val isReady: Boolean = false,
)

@HiltViewModel
class ViewerViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val engine: PdfBoxEngine,
    private val safRepository: SafFileRepository,
    private val recentsRepository: RecentsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ViewerUiState())
    val uiState: StateFlow<ViewerUiState> = _uiState.asStateFlow()

    private var activeSourceUri: Uri? = null
    private var copiedSourceFile: File? = null
    private var decryptedTempFile: File? = null
    private var activeRenderer: PdfPageRenderer? = null

    fun renderer(): PdfPageRenderer? = activeRenderer

    fun openUri(uriString: String) {
        val uri = runCatching { Uri.parse(uriString) }.getOrNull()
        if (uri == null) {
            _uiState.update { it.copy(missingFile = true, isLoading = false) }
            return
        }
        if (activeSourceUri == uri && activeRenderer != null) return
        closeResources()
        activeSourceUri = uri
        _uiState.update {
            it.copy(
                isLoading = true,
                error = null,
                missingFile = false,
                needsPassword = false,
                wrongPassword = false,
                isReady = false,
            )
        }
        viewModelScope.launch {
            val copy = safRepository.copyUriToScratch(uri, prefix = "view_")
            if (copy == null) {
                recentsRepository.remove(uriString)
                _uiState.update { it.copy(isLoading = false, missingFile = true) }
                return@launch
            }
            copiedSourceFile = copy.file
            when (val inspect = engine.inspect(copy.file)) {
                is PdfEngineResult.Failure -> {
                    _uiState.update { it.copy(isLoading = false, error = inspect.error) }
                }

                is PdfEngineResult.Success -> {
                    val info = inspect.value
                    recentsRepository.recordOpened(
                        uri = uri,
                        displayName = copy.displayName,
                        sizeBytes = copy.sizeBytes,
                        pageCount = info.pageCount,
                        isEncrypted = info.isEncrypted,
                    )
                    if (info.isEncrypted) {
                        _uiState.update {
                            it.copy(
                                isLoading = false,
                                displayName = copy.displayName,
                                needsPassword = true,
                            )
                        }
                    } else if (info.pageCount == 0) {
                        _uiState.update { it.copy(isLoading = false, error = PdfEngineError.ZeroPages) }
                    } else {
                        openRendererOnFile(copy.file, copy.displayName)
                    }
                }
            }
        }
    }

    fun unlockAndOpen(password: CharArray) {
        val source = copiedSourceFile ?: return
        val pwdCopy = password.copyOf()
        _uiState.update { it.copy(isLoading = true, wrongPassword = false, error = null) }
        viewModelScope.launch {
            try {
                when (val result = engine.decryptToTemp(source, pwdCopy)) {
                    is PdfEngineResult.Failure -> {
                        if (result.error == PdfEngineError.WrongPassword) {
                            _uiState.update { it.copy(isLoading = false, wrongPassword = true) }
                        } else {
                            _uiState.update { it.copy(isLoading = false, error = result.error) }
                        }
                    }

                    is PdfEngineResult.Success -> {
                        decryptedTempFile = result.value
                        _uiState.update { it.copy(needsPassword = false, wrongPassword = false) }
                        openRendererOnFile(result.value, _uiState.value.displayName)
                    }
                }
            } finally {
                pwdCopy.fill('\u0000')
            }
        }
    }

    private suspend fun openRendererOnFile(file: File, displayName: String) {
        val opened = withContext(Dispatchers.IO) {
            runCatching { PdfPageRenderer(context, file) }.getOrNull()
        }
        if (opened == null) {
            _uiState.update { it.copy(isLoading = false, error = PdfEngineError.CorruptFile) }
            return
        }
        activeRenderer = opened
        _uiState.update {
            it.copy(
                displayName = displayName,
                pageCount = opened.pageCount,
                currentPageIndex = 0,
                isLoading = false,
                isReady = true,
                error = null,
            )
        }
    }

    fun updateCurrentPage(index: Int) {
        val maxIdx = (_uiState.value.pageCount - 1).coerceAtLeast(0)
        _uiState.update { it.copy(currentPageIndex = index.coerceIn(0, maxIdx)) }
    }

    fun toggleNightMode() {
        _uiState.update { it.copy(nightMode = !it.nightMode) }
    }

    fun toggleThumbnails() {
        _uiState.update { it.copy(showThumbnails = !it.showThumbnails) }
    }

    private fun closeResources() {
        activeRenderer?.close()
        activeRenderer = null
        decryptedTempFile?.delete()
        decryptedTempFile = null
        copiedSourceFile?.delete()
        copiedSourceFile = null
    }

    override fun onCleared() {
        closeResources()
        super.onCleared()
    }
}
