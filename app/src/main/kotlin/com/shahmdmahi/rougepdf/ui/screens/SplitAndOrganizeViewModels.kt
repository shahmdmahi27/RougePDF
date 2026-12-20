package com.shahmdmahi.rougepdf.ui.screens

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahmdmahi.rougepdf.data.AppSessionState
import com.shahmdmahi.rougepdf.data.SafFileRepository
import com.shahmdmahi.rougepdf.data.SettingsRepository
import com.shahmdmahi.rougepdf.data.ToolResultData
import com.shahmdmahi.rougepdf.engine.PageSpec
import com.shahmdmahi.rougepdf.engine.PdfBoxEngine
import com.shahmdmahi.rougepdf.engine.PdfEngineError
import com.shahmdmahi.rougepdf.engine.PdfEngineResult
import com.shahmdmahi.rougepdf.engine.PdfPageRenderer
import com.shahmdmahi.rougepdf.engine.ProgressUpdate
import com.shahmdmahi.rougepdf.engine.SplitMode
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

enum class SplitTab {
    RANGES,
    EVERY_N,
    EXTRACT,
}

data class SplitUiState(
    val displayName: String = "",
    val pageCount: Int = 0,
    val tab: SplitTab = SplitTab.RANGES,
    val rangeExpression: String = "",
    val everyNText: String = "2",
    val selectedPages: Set<Int> = emptySet(),
    val isLoading: Boolean = false,
    val progress: ProgressUpdate? = null,
    val error: PdfEngineError? = null,
)

@HiltViewModel
class SplitViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val engine: PdfBoxEngine,
    private val safRepository: SafFileRepository,
    private val sessionState: AppSessionState,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SplitUiState())
    val uiState: StateFlow<SplitUiState> = _uiState.asStateFlow()

    private var sourceFile: File? = null
    private var renderer: PdfPageRenderer? = null
    private var activeJob: Job? = null

    fun pageRenderer(): PdfPageRenderer? = renderer

    fun consumePendingUri() {
        sessionState.consumePendingSinglePdfUri()?.let { pickPdf(it) }
    }

    fun pickPdf(uri: Uri) {
        cleanup()
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val copy = safRepository.copyUriToScratch(uri, prefix = "split_in_")
            if (copy == null) {
                _uiState.update { it.copy(isLoading = false, error = PdfEngineError.IoFailure("Could not read PDF.")) }
                return@launch
            }
            when (val infoRes = engine.inspect(copy.file)) {
                is PdfEngineResult.Failure -> {
                    copy.file.delete()
                    _uiState.update { it.copy(isLoading = false, error = infoRes.error) }
                }

                is PdfEngineResult.Success -> {
                    val info = infoRes.value
                    when {
                        info.isEncrypted -> {
                            copy.file.delete()
                            _uiState.update { it.copy(isLoading = false, error = PdfEngineError.PasswordRequired) }
                        }

                        info.pageCount == 0 -> {
                            copy.file.delete()
                            _uiState.update { it.copy(isLoading = false, error = PdfEngineError.ZeroPages) }
                        }

                        else -> {
                            sourceFile = copy.file
                            renderer = withContext(Dispatchers.IO) {
                                runCatching { PdfPageRenderer(context, copy.file) }.getOrNull()
                            }
                            _uiState.update {
                                it.copy(
                                    displayName = copy.displayName,
                                    pageCount = info.pageCount,
                                    rangeExpression = "1-${info.pageCount}",
                                    selectedPages = emptySet(),
                                    isLoading = false,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    fun setTab(tab: SplitTab) = _uiState.update { it.copy(tab = tab, error = null) }
    fun setRangeExpression(expr: String) = _uiState.update { it.copy(rangeExpression = expr, error = null) }
    fun setEveryN(text: String) = _uiState.update { it.copy(everyNText = text.filter(Char::isDigit), error = null) }

    fun togglePage(index: Int) {
        _uiState.update { state ->
            val next = state.selectedPages.toMutableSet()
            if (!next.add(index)) next.remove(index)
            state.copy(selectedPages = next, error = null)
        }
    }

    fun executeSplit(title: String, onSuccess: () -> Unit) {
        val file = sourceFile ?: run {
            _uiState.update { it.copy(error = PdfEngineError.EmptyInput) }
            return
        }
        val state = _uiState.value
        val mode = when (state.tab) {
            SplitTab.RANGES -> SplitMode.ByRanges(state.rangeExpression)

            SplitTab.EVERY_N -> {
                val n = state.everyNText.toIntOrNull() ?: 0
                SplitMode.EveryNPages(n)
            }

            SplitTab.EXTRACT -> SplitMode.ExtractSelectedPages(state.selectedPages.sorted())
        }
        val baseName = state.displayName.substringBeforeLast('.').ifBlank { "split" }
        val outDir = safRepository.newScratchDirectory("split_out")
        activeJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, progress = ProgressUpdate(0, 1)) }
            when (
                val result = engine.split(
                    input = file,
                    mode = mode,
                    outputDir = outDir,
                    baseName = baseName,
                    onProgress = { p -> _uiState.update { it.copy(progress = p) } },
                )
            ) {
                is PdfEngineResult.Failure -> {
                    _uiState.update { it.copy(isLoading = false, progress = null, error = result.error) }
                }

                is PdfEngineResult.Success -> {
                    val outputs = result.value
                    settingsRepository.incrementCompletedTasks()
                    sessionState.setLastResult(
                        ToolResultData(
                            toolTitle = title,
                            outputFiles = outputs.map { it.file },
                            primaryDisplayName = outputs.first().file.name,
                            mimeType = "application/pdf",
                            pageCount = outputs.sumOf { it.pageCount },
                            totalSizeBytes = outputs.sumOf { it.sizeBytes },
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

    private fun cleanup() {
        renderer?.close()
        renderer = null
        sourceFile?.delete()
        sourceFile = null
    }

    override fun onCleared() {
        cleanup()
        super.onCleared()
    }
}

data class OrganizePageItem(
    val id: Long,
    val sourcePageIndex: Int,
    val rotationDegrees: Int = 0,
)

data class OrganizeUiState(
    val displayName: String = "",
    val pages: List<OrganizePageItem> = emptyList(),
    val isLoading: Boolean = false,
    val progress: ProgressUpdate? = null,
    val error: PdfEngineError? = null,
    val notice: String? = null,
)

@HiltViewModel
class OrganizeViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val engine: PdfBoxEngine,
    private val safRepository: SafFileRepository,
    private val sessionState: AppSessionState,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(OrganizeUiState())
    val uiState: StateFlow<OrganizeUiState> = _uiState.asStateFlow()

    private var sourceFile: File? = null
    private var renderer: PdfPageRenderer? = null
    private var originalCount: Int = 0
    private var nextId: Long = 1L
    private var activeJob: Job? = null

    fun pageRenderer(): PdfPageRenderer? = renderer

    fun consumePendingUri() {
        sessionState.consumePendingSinglePdfUri()?.let { pickPdf(it) }
    }

    fun pickPdf(uri: Uri) {
        cleanup()
        _uiState.update { it.copy(isLoading = true, error = null, notice = null) }
        viewModelScope.launch {
            val copy = safRepository.copyUriToScratch(uri, prefix = "org_in_")
            if (copy == null) {
                _uiState.update { it.copy(isLoading = false, error = PdfEngineError.IoFailure("Could not read PDF.")) }
                return@launch
            }
            when (val infoRes = engine.inspect(copy.file)) {
                is PdfEngineResult.Failure -> {
                    copy.file.delete()
                    _uiState.update { it.copy(isLoading = false, error = infoRes.error) }
                }

                is PdfEngineResult.Success -> {
                    val info = infoRes.value
                    when {
                        info.isEncrypted -> {
                            copy.file.delete()
                            _uiState.update { it.copy(isLoading = false, error = PdfEngineError.PasswordRequired) }
                        }

                        info.pageCount == 0 -> {
                            copy.file.delete()
                            _uiState.update { it.copy(isLoading = false, error = PdfEngineError.ZeroPages) }
                        }

                        else -> {
                            sourceFile = copy.file
                            originalCount = info.pageCount
                            renderer = withContext(Dispatchers.IO) {
                                runCatching { PdfPageRenderer(context, copy.file) }.getOrNull()
                            }
                            _uiState.update {
                                it.copy(
                                    displayName = copy.displayName,
                                    pages = (0 until info.pageCount).map { idx ->
                                        OrganizePageItem(id = nextId++, sourcePageIndex = idx)
                                    },
                                    isLoading = false,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    fun rotate(index: Int, deltaDegrees: Int) {
        _uiState.update { state ->
            if (index !in state.pages.indices) return@update state
            val list = state.pages.toMutableList()
            val item = list[index]
            val rot = ((item.rotationDegrees + deltaDegrees) % 360 + 360) % 360
            list[index] = item.copy(rotationDegrees = rot)
            state.copy(pages = list)
        }
    }

    fun moveEarlier(index: Int) {
        _uiState.update { state ->
            if (index <= 0 || index >= state.pages.size) return@update state
            val list = state.pages.toMutableList()
            val item = list.removeAt(index)
            list.add(index - 1, item)
            state.copy(pages = list)
        }
    }

    fun moveLater(index: Int) {
        _uiState.update { state ->
            if (index < 0 || index >= state.pages.lastIndex) return@update state
            val list = state.pages.toMutableList()
            val item = list.removeAt(index)
            list.add(index + 1, item)
            state.copy(pages = list)
        }
    }

    fun duplicate(index: Int) {
        _uiState.update { state ->
            if (index !in state.pages.indices) return@update state
            val list = state.pages.toMutableList()
            val item = list[index]
            list.add(index + 1, item.copy(id = nextId++))
            state.copy(pages = list)
        }
    }

    fun delete(index: Int, minOneMessage: String) {
        _uiState.update { state ->
            if (state.pages.size <= 1) {
                return@update state.copy(notice = minOneMessage)
            }
            if (index !in state.pages.indices) return@update state
            val list = state.pages.toMutableList()
            list.removeAt(index)
            state.copy(pages = list, notice = null)
        }
    }

    fun reset() {
        _uiState.update { state ->
            state.copy(
                pages = (0 until originalCount).map { idx -> OrganizePageItem(id = nextId++, sourcePageIndex = idx) },
                notice = null,
                error = null,
            )
        }
    }

    fun save(title: String, onSuccess: () -> Unit) {
        val file = sourceFile ?: run {
            _uiState.update { it.copy(error = PdfEngineError.EmptyInput) }
            return
        }
        val specs = _uiState.value.pages.map { PageSpec(it.sourcePageIndex, it.rotationDegrees) }
        val output = safRepository.newScratchOutputFile("rougepdf_organized.pdf")
        activeJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, progress = ProgressUpdate(0, specs.size)) }
            when (
                val res = engine.organize(file, specs, output) { p ->
                    _uiState.update { it.copy(progress = p) }
                }
            ) {
                is PdfEngineResult.Failure -> {
                    _uiState.update { it.copy(isLoading = false, progress = null, error = res.error) }
                }

                is PdfEngineResult.Success -> {
                    val info = res.value
                    settingsRepository.incrementCompletedTasks()
                    sessionState.setLastResult(
                        ToolResultData(
                            toolTitle = title,
                            outputFiles = listOf(info.file),
                            primaryDisplayName = "organized_${info.pageCount}p.pdf",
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

    private fun cleanup() {
        renderer?.close()
        renderer = null
        sourceFile?.delete()
        sourceFile = null
    }

    override fun onCleared() {
        cleanup()
        super.onCleared()
    }
}
