package com.shahmdmahi.rougepdf.ui.screens

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.shahmdmahi.rougepdf.data.AppSessionState
import com.shahmdmahi.rougepdf.data.SafFileRepository
import com.shahmdmahi.rougepdf.data.SettingsRepository
import com.shahmdmahi.rougepdf.data.ToolResultData
import com.shahmdmahi.rougepdf.engine.PageNumberConfig
import com.shahmdmahi.rougepdf.engine.PageNumberFormat
import com.shahmdmahi.rougepdf.engine.PageNumberPosition
import com.shahmdmahi.rougepdf.engine.PdfBoxEngine
import com.shahmdmahi.rougepdf.engine.PdfEngineError
import com.shahmdmahi.rougepdf.engine.PdfEngineResult
import com.shahmdmahi.rougepdf.engine.PdfMetadata
import com.shahmdmahi.rougepdf.engine.ProgressUpdate
import com.shahmdmahi.rougepdf.engine.SignatureConfig
import com.shahmdmahi.rougepdf.engine.WatermarkConfig
import com.shahmdmahi.rougepdf.engine.WatermarkPosition
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class SinglePdfBaseState(
    val displayName: String = "",
    val pageCount: Int = 0,
    val isLoading: Boolean = false,
    val progress: ProgressUpdate? = null,
    val error: PdfEngineError? = null,
)

@HiltViewModel
class WatermarkViewModel @Inject constructor(
    private val engine: PdfBoxEngine,
    private val safRepository: SafFileRepository,
    private val sessionState: AppSessionState,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _base = MutableStateFlow(SinglePdfBaseState())
    val base: StateFlow<SinglePdfBaseState> = _base.asStateFlow()
    private val _useImage = MutableStateFlow(false)
    val useImage: StateFlow<Boolean> = _useImage.asStateFlow()
    private val _text = MutableStateFlow("DRAFT")
    val text: StateFlow<String> = _text.asStateFlow()
    private val _opacity = MutableStateFlow(0.25f)
    val opacity: StateFlow<Float> = _opacity.asStateFlow()
    private val _position = MutableStateFlow(WatermarkPosition.DIAGONAL)
    val position: StateFlow<WatermarkPosition> = _position.asStateFlow()
    private val _imageName = MutableStateFlow("")
    val imageName: StateFlow<String> = _imageName.asStateFlow()

    private var sourcePdf: File? = null
    private var imageFile: File? = null
    private var activeJob: Job? = null

    fun pickPdf(uri: Uri) {
        sourcePdf?.delete()
        viewModelScope.launch {
            _base.update { it.copy(isLoading = true, error = null) }
            val copy = safRepository.copyUriToScratch(uri, "wm_in_") ?: return@launch _base.update {
                it.copy(isLoading = false, error = PdfEngineError.IoFailure("Could not read PDF."))
            }
            when (val res = engine.inspect(copy.file)) {
                is PdfEngineResult.Failure -> {
                    copy.file.delete()
                    _base.update { it.copy(isLoading = false, error = res.error) }
                }

                is PdfEngineResult.Success -> {
                    if (res.value.isEncrypted) {
                        copy.file.delete()
                        _base.update { it.copy(isLoading = false, error = PdfEngineError.PasswordRequired) }
                    } else {
                        sourcePdf = copy.file
                        _base.update { it.copy(displayName = copy.displayName, pageCount = res.value.pageCount, isLoading = false) }
                    }
                }
            }
        }
    }

    fun pickImage(uri: Uri) {
        imageFile?.delete()
        viewModelScope.launch {
            val copy = safRepository.copyUriToScratch(uri, "wm_img_") ?: return@launch
            imageFile = copy.file
            _imageName.value = copy.displayName
        }
    }

    fun setUseImage(value: Boolean) {
        _useImage.value = value
    }
    fun setText(value: String) {
        _text.value = value
    }
    fun setOpacity(value: Float) {
        _opacity.value = value.coerceIn(0.05f, 1f)
    }
    fun setPosition(value: WatermarkPosition) {
        _position.value = value
    }

    fun apply(title: String, onSuccess: () -> Unit) {
        val pdf = sourcePdf ?: return _base.update { it.copy(error = PdfEngineError.EmptyInput) }
        val config = if (_useImage.value) {
            val img = imageFile ?: return _base.update { it.copy(error = PdfEngineError.EmptyInput) }
            WatermarkConfig.Image(img, opacity = _opacity.value, position = _position.value)
        } else {
            if (_text.value.isBlank()) return _base.update { it.copy(error = PdfEngineError.EmptyInput) }
            WatermarkConfig.Text(_text.value.trim(), opacity = _opacity.value, position = _position.value)
        }
        val out = safRepository.newScratchOutputFile("watermarked.pdf")
        activeJob = viewModelScope.launch {
            _base.update { it.copy(isLoading = true, error = null) }
            when (val res = engine.addWatermark(pdf, config, out) { p -> _base.update { it.copy(progress = p) } }) {
                is PdfEngineResult.Failure -> _base.update { it.copy(isLoading = false, progress = null, error = res.error) }

                is PdfEngineResult.Success -> {
                    settingsRepository.incrementCompletedTasks()
                    sessionState.setLastResult(
                        ToolResultData(title, listOf(res.value.file), "watermarked.pdf", "application/pdf", res.value.pageCount, res.value.sizeBytes),
                    )
                    _base.update { it.copy(isLoading = false, progress = null) }
                    onSuccess()
                }
            }
        }
    }

    fun cancel() {
        activeJob?.cancel()
        _base.update { it.copy(isLoading = false, progress = null, error = PdfEngineError.Cancelled) }
    }

    override fun onCleared() {
        sourcePdf?.delete()
        imageFile?.delete()
        super.onCleared()
    }
}

@HiltViewModel
class PageNumbersViewModel @Inject constructor(
    private val engine: PdfBoxEngine,
    private val safRepository: SafFileRepository,
    private val sessionState: AppSessionState,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _base = MutableStateFlow(SinglePdfBaseState())
    val base: StateFlow<SinglePdfBaseState> = _base.asStateFlow()
    private val _position = MutableStateFlow(PageNumberPosition.BOTTOM_CENTER)
    val position: StateFlow<PageNumberPosition> = _position.asStateFlow()
    private val _format = MutableStateFlow(PageNumberFormat.NUMBER_OF_TOTAL)
    val format: StateFlow<PageNumberFormat> = _format.asStateFlow()
    private val _startText = MutableStateFlow("1")
    val startText: StateFlow<String> = _startText.asStateFlow()

    private var sourcePdf: File? = null
    private var activeJob: Job? = null

    fun pickPdf(uri: Uri) {
        sourcePdf?.delete()
        viewModelScope.launch {
            _base.update { it.copy(isLoading = true, error = null) }
            val copy = safRepository.copyUriToScratch(uri, "num_in_") ?: return@launch _base.update {
                it.copy(isLoading = false, error = PdfEngineError.IoFailure("Could not read PDF."))
            }
            when (val res = engine.inspect(copy.file)) {
                is PdfEngineResult.Failure -> {
                    copy.file.delete()
                    _base.update { it.copy(isLoading = false, error = res.error) }
                }

                is PdfEngineResult.Success -> {
                    if (res.value.isEncrypted) {
                        copy.file.delete()
                        _base.update { it.copy(isLoading = false, error = PdfEngineError.PasswordRequired) }
                    } else {
                        sourcePdf = copy.file
                        _base.update { it.copy(displayName = copy.displayName, pageCount = res.value.pageCount, isLoading = false) }
                    }
                }
            }
        }
    }

    fun setPosition(pos: PageNumberPosition) {
        _position.value = pos
    }
    fun setFormat(fmt: PageNumberFormat) {
        _format.value = fmt
    }
    fun setStartText(value: String) {
        _startText.value = value.filter(Char::isDigit)
    }

    fun apply(title: String, onSuccess: () -> Unit) {
        val pdf = sourcePdf ?: return _base.update { it.copy(error = PdfEngineError.EmptyInput) }
        val start = (_startText.value.toIntOrNull() ?: 1).coerceAtLeast(1)
        val out = safRepository.newScratchOutputFile("numbered.pdf")
        activeJob = viewModelScope.launch {
            _base.update { it.copy(isLoading = true, error = null) }
            val cfg = PageNumberConfig(_position.value, _format.value, start)
            when (val res = engine.addPageNumbers(pdf, cfg, out) { p -> _base.update { it.copy(progress = p) } }) {
                is PdfEngineResult.Failure -> _base.update { it.copy(isLoading = false, progress = null, error = res.error) }

                is PdfEngineResult.Success -> {
                    settingsRepository.incrementCompletedTasks()
                    sessionState.setLastResult(
                        ToolResultData(title, listOf(res.value.file), "numbered.pdf", "application/pdf", res.value.pageCount, res.value.sizeBytes),
                    )
                    _base.update { it.copy(isLoading = false, progress = null) }
                    onSuccess()
                }
            }
        }
    }

    fun cancel() {
        activeJob?.cancel()
        _base.update { it.copy(isLoading = false, progress = null, error = PdfEngineError.Cancelled) }
    }

    override fun onCleared() {
        sourcePdf?.delete()
        super.onCleared()
    }
}

@HiltViewModel
class SignViewModel @Inject constructor(
    private val engine: PdfBoxEngine,
    private val safRepository: SafFileRepository,
    private val sessionState: AppSessionState,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _base = MutableStateFlow(SinglePdfBaseState())
    val base: StateFlow<SinglePdfBaseState> = _base.asStateFlow()
    private val _importedSigName = MutableStateFlow("")
    val importedSigName: StateFlow<String> = _importedSigName.asStateFlow()

    private var sourcePdf: File? = null
    private var importedSigFile: File? = null
    private var activeJob: Job? = null

    fun cancel() {
        activeJob?.cancel()
        activeJob = null
        _base.update { it.copy(isLoading = false, error = PdfEngineError.Cancelled) }
    }

    fun pickPdf(uri: Uri) {
        sourcePdf?.delete()
        viewModelScope.launch {
            _base.update { it.copy(isLoading = true, error = null) }
            val copy = safRepository.copyUriToScratch(uri, "sig_in_") ?: return@launch _base.update {
                it.copy(isLoading = false, error = PdfEngineError.IoFailure("Could not read PDF."))
            }
            when (val res = engine.inspect(copy.file)) {
                is PdfEngineResult.Failure -> {
                    copy.file.delete()
                    _base.update { it.copy(isLoading = false, error = res.error) }
                }

                is PdfEngineResult.Success -> {
                    if (res.value.isEncrypted) {
                        copy.file.delete()
                        _base.update { it.copy(isLoading = false, error = PdfEngineError.PasswordRequired) }
                    } else {
                        sourcePdf = copy.file
                        _base.update { it.copy(displayName = copy.displayName, pageCount = res.value.pageCount, isLoading = false) }
                    }
                }
            }
        }
    }

    fun pickSignatureImage(uri: Uri) {
        importedSigFile?.delete()
        viewModelScope.launch {
            val copy = safRepository.copyUriToScratch(uri, "sig_img_") ?: return@launch
            importedSigFile = copy.file
            _importedSigName.value = copy.displayName
        }
    }

    fun applySignature(
        title: String,
        drawnFile: File?,
        pageIndexZeroBased: Int,
        normX: Float,
        normY: Float,
        normWidth: Float,
        disclosureNote: String,
        onSuccess: () -> Unit,
    ) {
        val pdf = sourcePdf ?: return _base.update { it.copy(error = PdfEngineError.EmptyInput) }
        val sig = drawnFile ?: importedSigFile ?: return _base.update { it.copy(error = PdfEngineError.EmptyInput) }
        val out = safRepository.newScratchOutputFile("signed.pdf")
        activeJob = viewModelScope.launch {
            _base.update { it.copy(isLoading = true, error = null) }
            val cfg = SignatureConfig(sig, pageIndexZeroBased, normX, normY, normWidth)
            when (val res = engine.applyVisualSignature(pdf, cfg, out)) {
                is PdfEngineResult.Failure -> _base.update { it.copy(isLoading = false, error = res.error) }

                is PdfEngineResult.Success -> {
                    settingsRepository.incrementCompletedTasks()
                    sessionState.setLastResult(
                        ToolResultData(
                            toolTitle = title,
                            outputFiles = listOf(res.value.file),
                            primaryDisplayName = "signed.pdf",
                            mimeType = "application/pdf",
                            pageCount = res.value.pageCount,
                            totalSizeBytes = res.value.sizeBytes,
                            note = disclosureNote,
                        ),
                    )
                    _base.update { it.copy(isLoading = false) }
                    onSuccess()
                }
            }
        }
    }

    override fun onCleared() {
        sourcePdf?.delete()
        importedSigFile?.delete()
        super.onCleared()
    }
}

@HiltViewModel
class ExtractTextAndMetadataViewModel @Inject constructor(
    private val engine: PdfBoxEngine,
    private val safRepository: SafFileRepository,
    private val sessionState: AppSessionState,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _base = MutableStateFlow(SinglePdfBaseState())
    val base: StateFlow<SinglePdfBaseState> = _base.asStateFlow()
    private val _metadata = MutableStateFlow(PdfMetadata())
    val metadata: StateFlow<PdfMetadata> = _metadata.asStateFlow()
    private var sourcePdf: File? = null
    private var activeJob: Job? = null

    fun cancel() {
        activeJob?.cancel()
        activeJob = null
        _base.update { it.copy(isLoading = false, error = PdfEngineError.Cancelled) }
    }

    fun pickPdf(uri: Uri) {
        sourcePdf?.delete()
        viewModelScope.launch {
            _base.update { it.copy(isLoading = true, error = null) }
            val copy = safRepository.copyUriToScratch(uri, "meta_in_") ?: return@launch _base.update {
                it.copy(isLoading = false, error = PdfEngineError.IoFailure("Could not read PDF."))
            }
            when (val res = engine.inspect(copy.file)) {
                is PdfEngineResult.Failure -> {
                    copy.file.delete()
                    _base.update { it.copy(isLoading = false, error = res.error) }
                }

                is PdfEngineResult.Success -> {
                    if (res.value.isEncrypted) {
                        copy.file.delete()
                        _base.update { it.copy(isLoading = false, error = PdfEngineError.PasswordRequired) }
                    } else {
                        sourcePdf = copy.file
                        _metadata.value = res.value.metadata
                        _base.update { it.copy(displayName = copy.displayName, pageCount = res.value.pageCount, isLoading = false) }
                    }
                }
            }
        }
    }

    fun updateMetadata(transform: (PdfMetadata) -> PdfMetadata) {
        _metadata.value = transform(_metadata.value)
    }

    fun extractText(title: String, noOcrMessage: String, onSuccess: () -> Unit) {
        val pdf = sourcePdf ?: return _base.update { it.copy(error = PdfEngineError.EmptyInput) }
        val baseName = _base.value.displayName.substringBeforeLast('.').ifBlank { "extracted" }
        val out = safRepository.newScratchOutputFile("$baseName.txt")
        activeJob = viewModelScope.launch {
            _base.update { it.copy(isLoading = true, error = null) }
            when (val res = engine.extractText(pdf, out)) {
                is PdfEngineResult.Failure -> _base.update { it.copy(isLoading = false, error = res.error) }

                is PdfEngineResult.Success -> {
                    val data = res.value
                    settingsRepository.incrementCompletedTasks()
                    sessionState.setLastResult(
                        ToolResultData(
                            toolTitle = title,
                            outputFiles = if (data.hasSelectableText) listOf(data.outputFile) else emptyList(),
                            primaryDisplayName = "$baseName.txt",
                            mimeType = "text/plain",
                            pageCount = _base.value.pageCount,
                            totalSizeBytes = if (data.hasSelectableText) data.outputFile.length() else 0L,
                            textPreview = if (data.hasSelectableText) data.previewText else null,
                            hasSelectableText = data.hasSelectableText,
                            note = if (!data.hasSelectableText) noOcrMessage else null,
                        ),
                    )
                    _base.update { it.copy(isLoading = false) }
                    onSuccess()
                }
            }
        }
    }

    fun saveMetadata(title: String, onSuccess: () -> Unit) {
        val pdf = sourcePdf ?: return _base.update { it.copy(error = PdfEngineError.EmptyInput) }
        val out = safRepository.newScratchOutputFile("metadata_updated.pdf")
        activeJob = viewModelScope.launch {
            _base.update { it.copy(isLoading = true, error = null) }
            when (val res = engine.editMetadata(pdf, _metadata.value, out)) {
                is PdfEngineResult.Failure -> _base.update { it.copy(isLoading = false, error = res.error) }

                is PdfEngineResult.Success -> {
                    settingsRepository.incrementCompletedTasks()
                    sessionState.setLastResult(
                        ToolResultData(
                            toolTitle = title,
                            outputFiles = listOf(res.value.file),
                            primaryDisplayName = "metadata_updated.pdf",
                            mimeType = "application/pdf",
                            pageCount = res.value.pageCount,
                            totalSizeBytes = res.value.sizeBytes,
                        ),
                    )
                    _base.update { it.copy(isLoading = false) }
                    onSuccess()
                }
            }
        }
    }

    override fun onCleared() {
        sourcePdf?.delete()
        super.onCleared()
    }
}
