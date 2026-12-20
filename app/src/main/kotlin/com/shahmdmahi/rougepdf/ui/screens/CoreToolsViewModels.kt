package com.shahmdmahi.rougepdf.ui.screens

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahmdmahi.rougepdf.data.AppSessionState
import com.shahmdmahi.rougepdf.data.SafFileRepository
import com.shahmdmahi.rougepdf.data.SettingsRepository
import com.shahmdmahi.rougepdf.data.ToolResultData
import com.shahmdmahi.rougepdf.engine.CompressionPreset
import com.shahmdmahi.rougepdf.engine.ExportImageFormat
import com.shahmdmahi.rougepdf.engine.ImageFitMode
import com.shahmdmahi.rougepdf.engine.ImageToPdfOptions
import com.shahmdmahi.rougepdf.engine.MarginPreset
import com.shahmdmahi.rougepdf.engine.PageOrientation
import com.shahmdmahi.rougepdf.engine.PageSizePreset
import com.shahmdmahi.rougepdf.engine.PdfBoxEngine
import com.shahmdmahi.rougepdf.engine.PdfEngineError
import com.shahmdmahi.rougepdf.engine.PdfEngineResult
import com.shahmdmahi.rougepdf.engine.PdfPermissions
import com.shahmdmahi.rougepdf.engine.PdfToImagesOptions
import com.shahmdmahi.rougepdf.engine.ProgressUpdate
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class ImagePickItem(
    val id: String,
    val uri: Uri,
    val displayName: String,
    val localFile: File,
)

data class ImageToPdfUiState(
    val images: List<ImagePickItem> = emptyList(),
    val pageSize: PageSizePreset = PageSizePreset.A4,
    val margin: MarginPreset = MarginPreset.SMALL,
    val orientation: PageOrientation = PageOrientation.AUTO,
    val fitMode: ImageFitMode = ImageFitMode.FIT,
    val isLoading: Boolean = false,
    val progress: ProgressUpdate? = null,
    val error: PdfEngineError? = null,
)

@HiltViewModel
class ImageToPdfViewModel @Inject constructor(
    private val engine: PdfBoxEngine,
    private val safRepository: SafFileRepository,
    private val sessionState: AppSessionState,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ImageToPdfUiState())
    val uiState: StateFlow<ImageToPdfUiState> = _uiState.asStateFlow()
    private var activeJob: Job? = null

    init {
        viewModelScope.launch {
            val defaultSize = settingsRepository.settings.first().defaultPageSize
            _uiState.update { it.copy(pageSize = defaultSize) }
        }
    }

    fun addImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val added = mutableListOf<ImagePickItem>()
            for (uri in uris) {
                val copy = safRepository.copyUriToScratch(uri, prefix = "img_in_") ?: continue
                added.add(
                    ImagePickItem(
                        id = "${System.nanoTime()}_${added.size}",
                        uri = uri,
                        displayName = copy.displayName,
                        localFile = copy.file,
                    ),
                )
            }
            _uiState.update { it.copy(images = it.images + added, isLoading = false) }
        }
    }

    fun moveUp(index: Int) = _uiState.update { s ->
        if (index <= 0 || index >= s.images.size) return@update s
        val list = s.images.toMutableList()
        list.add(index - 1, list.removeAt(index))
        s.copy(images = list)
    }

    fun moveDown(index: Int) = _uiState.update { s ->
        if (index < 0 || index >= s.images.lastIndex) return@update s
        val list = s.images.toMutableList()
        list.add(index + 1, list.removeAt(index))
        s.copy(images = list)
    }

    fun remove(index: Int) = _uiState.update { s ->
        if (index !in s.images.indices) return@update s
        val list = s.images.toMutableList()
        list.removeAt(index).localFile.delete()
        s.copy(images = list)
    }

    fun setPageSize(value: PageSizePreset) = _uiState.update { it.copy(pageSize = value) }
    fun setMargin(value: MarginPreset) = _uiState.update { it.copy(margin = value) }
    fun setOrientation(value: PageOrientation) = _uiState.update { it.copy(orientation = value) }
    fun setFitMode(value: ImageFitMode) = _uiState.update { it.copy(fitMode = value) }

    fun createPdf(title: String, onSuccess: () -> Unit) {
        val state = _uiState.value
        if (state.images.isEmpty()) {
            _uiState.update { it.copy(error = PdfEngineError.EmptyInput) }
            return
        }
        val out = safRepository.newScratchOutputFile("rougepdf_images.pdf")
        val opts = ImageToPdfOptions(state.pageSize, state.margin, state.orientation, state.fitMode)
        activeJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, progress = ProgressUpdate(0, state.images.size)) }
            when (val res = engine.imagesToPdf(state.images.map { it.localFile }, opts, out) { p -> _uiState.update { it.copy(progress = p) } }) {
                is PdfEngineResult.Failure -> _uiState.update { it.copy(isLoading = false, progress = null, error = res.error) }

                is PdfEngineResult.Success -> {
                    val info = res.value
                    settingsRepository.incrementCompletedTasks()
                    sessionState.setLastResult(
                        ToolResultData(
                            toolTitle = title,
                            outputFiles = listOf(info.file),
                            primaryDisplayName = "images_${info.pageCount}p.pdf",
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
        _uiState.update { it.copy(isLoading = false, progress = null, error = PdfEngineError.Cancelled) }
    }

    override fun onCleared() {
        _uiState.value.images.forEach { it.localFile.delete() }
        super.onCleared()
    }
}

data class PdfToImagesUiState(
    val displayName: String = "",
    val pageCount: Int = 0,
    val format: ExportImageFormat = ExportImageFormat.PNG,
    val jpegQuality: Int = 90,
    val pageExpression: String = "",
    val isLoading: Boolean = false,
    val progress: ProgressUpdate? = null,
    val error: PdfEngineError? = null,
)

@HiltViewModel
class PdfToImagesViewModel @Inject constructor(
    private val engine: PdfBoxEngine,
    private val safRepository: SafFileRepository,
    private val sessionState: AppSessionState,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PdfToImagesUiState())
    val uiState: StateFlow<PdfToImagesUiState> = _uiState.asStateFlow()
    private var sourceFile: File? = null
    private var activeJob: Job? = null

    fun pickPdf(uri: Uri) {
        sourceFile?.delete()
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val copy = safRepository.copyUriToScratch(uri, prefix = "pdf2img_") ?: run {
                _uiState.update { it.copy(isLoading = false, error = PdfEngineError.IoFailure("Could not read PDF.")) }
                return@launch
            }
            when (val res = engine.inspect(copy.file)) {
                is PdfEngineResult.Failure -> {
                    copy.file.delete()
                    _uiState.update { it.copy(isLoading = false, error = res.error) }
                }

                is PdfEngineResult.Success -> {
                    val info = res.value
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
                            _uiState.update { it.copy(displayName = copy.displayName, pageCount = info.pageCount, isLoading = false) }
                        }
                    }
                }
            }
        }
    }

    fun setFormat(format: ExportImageFormat) = _uiState.update { it.copy(format = format) }
    fun setQuality(quality: Int) = _uiState.update { it.copy(jpegQuality = quality.coerceIn(50, 100)) }
    fun setPageExpression(expr: String) = _uiState.update { it.copy(pageExpression = expr, error = null) }

    fun export(title: String, onSuccess: () -> Unit) {
        val file = sourceFile ?: run {
            _uiState.update { it.copy(error = PdfEngineError.EmptyInput) }
            return
        }
        val state = _uiState.value
        val outDir = safRepository.newScratchDirectory("pdf_images")
        val base = state.displayName.substringBeforeLast('.').ifBlank { "page" }
        val opts = PdfToImagesOptions(state.format, state.jpegQuality, state.pageExpression)
        activeJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, progress = ProgressUpdate(0, state.pageCount)) }
            when (val res = engine.pdfToImages(file, opts, outDir, base) { p -> _uiState.update { it.copy(progress = p) } }) {
                is PdfEngineResult.Failure -> _uiState.update { it.copy(isLoading = false, progress = null, error = res.error) }

                is PdfEngineResult.Success -> {
                    val files = res.value
                    settingsRepository.incrementCompletedTasks()
                    val mime = if (state.format == ExportImageFormat.PNG) "image/png" else "image/jpeg"
                    sessionState.setLastResult(
                        ToolResultData(
                            toolTitle = title,
                            outputFiles = files,
                            primaryDisplayName = files.firstOrNull()?.name ?: "image.${state.format.extension}",
                            mimeType = mime,
                            pageCount = files.size,
                            totalSizeBytes = files.sumOf { it.length() },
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
        _uiState.update { it.copy(isLoading = false, progress = null, error = PdfEngineError.Cancelled) }
    }

    override fun onCleared() {
        sourceFile?.delete()
        super.onCleared()
    }
}

data class CompressUiState(
    val displayName: String = "",
    val sizeBytes: Long = 0L,
    val pageCount: Int = 0,
    val preset: CompressionPreset = CompressionPreset.BALANCED,
    val isLoading: Boolean = false,
    val progress: ProgressUpdate? = null,
    val error: PdfEngineError? = null,
)

@HiltViewModel
class CompressViewModel @Inject constructor(
    private val engine: PdfBoxEngine,
    private val safRepository: SafFileRepository,
    private val sessionState: AppSessionState,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(CompressUiState())
    val uiState: StateFlow<CompressUiState> = _uiState.asStateFlow()
    private var sourceFile: File? = null
    private var activeJob: Job? = null

    fun consumePendingUri() {
        sessionState.consumePendingSinglePdfUri()?.let { pickPdf(it) }
    }

    fun pickPdf(uri: Uri) {
        sourceFile?.delete()
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val copy = safRepository.copyUriToScratch(uri, prefix = "cmp_") ?: run {
                _uiState.update { it.copy(isLoading = false, error = PdfEngineError.IoFailure("Could not read PDF.")) }
                return@launch
            }
            when (val res = engine.inspect(copy.file)) {
                is PdfEngineResult.Failure -> {
                    copy.file.delete()
                    _uiState.update { it.copy(isLoading = false, error = res.error) }
                }

                is PdfEngineResult.Success -> {
                    val info = res.value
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
                            _uiState.update {
                                it.copy(displayName = copy.displayName, sizeBytes = copy.sizeBytes, pageCount = info.pageCount, isLoading = false)
                            }
                        }
                    }
                }
            }
        }
    }

    fun setPreset(preset: CompressionPreset) = _uiState.update { it.copy(preset = preset) }

    fun compress(title: String, onSuccess: () -> Unit) {
        val file = sourceFile ?: run {
            _uiState.update { it.copy(error = PdfEngineError.EmptyInput) }
            return
        }
        val state = _uiState.value
        val out = safRepository.newScratchOutputFile("compressed.pdf")
        activeJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, progress = ProgressUpdate(0, state.pageCount)) }
            when (val res = engine.compress(file, state.preset, out) { p -> _uiState.update { it.copy(progress = p) } }) {
                is PdfEngineResult.Failure -> _uiState.update { it.copy(isLoading = false, progress = null, error = res.error) }

                is PdfEngineResult.Success -> {
                    val c = res.value
                    settingsRepository.incrementCompletedTasks()
                    val base = state.displayName.substringBeforeLast('.').ifBlank { "document" }
                    sessionState.setLastResult(
                        ToolResultData(
                            toolTitle = title,
                            outputFiles = c.outputFile?.let { listOf(it) }.orEmpty(),
                            primaryDisplayName = if (c.didShrink) "${base}_compressed.pdf" else state.displayName,
                            mimeType = "application/pdf",
                            pageCount = c.pageCount,
                            totalSizeBytes = c.afterBytes,
                            beforeSizeBytes = c.beforeBytes,
                            didShrink = c.didShrink,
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
        _uiState.update { it.copy(isLoading = false, progress = null, error = PdfEngineError.Cancelled) }
    }

    override fun onCleared() {
        sourceFile?.delete()
        super.onCleared()
    }
}

data class SecurityToolUiState(
    val displayName: String = "",
    val isEncrypted: Boolean = false,
    val allowPrinting: Boolean = true,
    val allowCopyContent: Boolean = false,
    val isLoading: Boolean = false,
    val error: PdfEngineError? = null,
    val validationMessage: String? = null,
)

@HiltViewModel
class ProtectUnlockViewModel @Inject constructor(
    private val engine: PdfBoxEngine,
    private val safRepository: SafFileRepository,
    private val sessionState: AppSessionState,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(SecurityToolUiState())
    val uiState: StateFlow<SecurityToolUiState> = _uiState.asStateFlow()
    private var sourceFile: File? = null
    private var activeJob: Job? = null

    fun consumePendingUri() {
        sessionState.consumePendingSinglePdfUri()?.let { pickPdf(it) }
    }

    fun cancel() {
        activeJob?.cancel()
        activeJob = null
        _uiState.update { it.copy(isLoading = false, error = PdfEngineError.Cancelled) }
    }

    fun pickPdf(uri: Uri) {
        sourceFile?.delete()
        _uiState.update { it.copy(isLoading = true, error = null, validationMessage = null) }
        viewModelScope.launch {
            val copy = safRepository.copyUriToScratch(uri, prefix = "sec_") ?: run {
                _uiState.update { it.copy(isLoading = false, error = PdfEngineError.IoFailure("Could not read PDF.")) }
                return@launch
            }
            when (val res = engine.inspect(copy.file)) {
                is PdfEngineResult.Failure -> {
                    copy.file.delete()
                    _uiState.update { it.copy(isLoading = false, error = res.error) }
                }

                is PdfEngineResult.Success -> {
                    sourceFile = copy.file
                    _uiState.update {
                        it.copy(
                            displayName = copy.displayName,
                            isEncrypted = res.value.isEncrypted,
                            isLoading = false,
                        )
                    }
                }
            }
        }
    }

    fun setAllowPrinting(value: Boolean) = _uiState.update { it.copy(allowPrinting = value) }
    fun setAllowCopy(value: Boolean) = _uiState.update { it.copy(allowCopyContent = value) }

    fun protect(
        title: String,
        userPassword: CharArray,
        confirmPassword: CharArray,
        ownerPassword: CharArray,
        mismatchMessage: String,
        onSuccess: () -> Unit,
    ) {
        val file = sourceFile ?: run {
            userPassword.fill('\u0000')
            confirmPassword.fill('\u0000')
            ownerPassword.fill('\u0000')
            _uiState.update { it.copy(error = PdfEngineError.EmptyInput) }
            return
        }
        if (userPassword.isEmpty()) {
            userPassword.fill('\u0000')
            confirmPassword.fill('\u0000')
            ownerPassword.fill('\u0000')
            _uiState.update { it.copy(error = PdfEngineError.PasswordRequired) }
            return
        }
        if (!userPassword.contentEquals(confirmPassword)) {
            userPassword.fill('\u0000')
            confirmPassword.fill('\u0000')
            ownerPassword.fill('\u0000')
            _uiState.update { it.copy(validationMessage = mismatchMessage) }
            return
        }
        confirmPassword.fill('\u0000')
        val out = safRepository.newScratchOutputFile("protected.pdf")
        val state = _uiState.value
        val perms = PdfPermissions(allowPrinting = state.allowPrinting, allowCopyContent = state.allowCopyContent)
        activeJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, validationMessage = null) }
            try {
                when (val res = engine.protect(file, userPassword, ownerPassword, perms, out)) {
                    is PdfEngineResult.Failure -> _uiState.update { it.copy(isLoading = false, error = res.error) }

                    is PdfEngineResult.Success -> {
                        val info = res.value
                        settingsRepository.incrementCompletedTasks()
                        val base = state.displayName.substringBeforeLast('.').ifBlank { "document" }
                        sessionState.setLastResult(
                            ToolResultData(
                                toolTitle = title,
                                outputFiles = listOf(info.file),
                                primaryDisplayName = "${base}_protected.pdf",
                                mimeType = "application/pdf",
                                pageCount = info.pageCount,
                                totalSizeBytes = info.sizeBytes,
                            ),
                        )
                        _uiState.update { it.copy(isLoading = false) }
                        onSuccess()
                    }
                }
            } finally {
                userPassword.fill('\u0000')
                ownerPassword.fill('\u0000')
            }
        }
    }

    fun unlock(title: String, password: CharArray, onSuccess: () -> Unit) {
        val file = sourceFile ?: run {
            password.fill('\u0000')
            _uiState.update { it.copy(error = PdfEngineError.EmptyInput) }
            return
        }
        val out = safRepository.newScratchOutputFile("unlocked.pdf")
        val base = _uiState.value.displayName.substringBeforeLast('.').ifBlank { "document" }
        activeJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            try {
                when (val res = engine.unlock(file, password, out)) {
                    is PdfEngineResult.Failure -> _uiState.update { it.copy(isLoading = false, error = res.error) }

                    is PdfEngineResult.Success -> {
                        val info = res.value
                        settingsRepository.incrementCompletedTasks()
                        sessionState.setLastResult(
                            ToolResultData(
                                toolTitle = title,
                                outputFiles = listOf(info.file),
                                primaryDisplayName = "${base}_unlocked.pdf",
                                mimeType = "application/pdf",
                                pageCount = info.pageCount,
                                totalSizeBytes = info.sizeBytes,
                            ),
                        )
                        _uiState.update { it.copy(isLoading = false) }
                        onSuccess()
                    }
                }
            } finally {
                password.fill('\u0000')
            }
        }
    }

    override fun onCleared() {
        sourceFile?.delete()
        super.onCleared()
    }
}
