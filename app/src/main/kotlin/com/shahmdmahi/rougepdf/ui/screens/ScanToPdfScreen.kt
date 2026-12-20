package com.shahmdmahi.rougepdf.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewModelScope
import com.shahmdmahi.rougepdf.R
import com.shahmdmahi.rougepdf.data.AppSessionState
import com.shahmdmahi.rougepdf.data.SafFileRepository
import com.shahmdmahi.rougepdf.data.SettingsRepository
import com.shahmdmahi.rougepdf.data.ToolResultData
import com.shahmdmahi.rougepdf.engine.FourCorners
import com.shahmdmahi.rougepdf.engine.ImageToPdfOptions
import com.shahmdmahi.rougepdf.engine.MarginPreset
import com.shahmdmahi.rougepdf.engine.NormalizedPoint
import com.shahmdmahi.rougepdf.engine.PageSizePreset
import com.shahmdmahi.rougepdf.engine.PdfBoxEngine
import com.shahmdmahi.rougepdf.engine.PdfEngineError
import com.shahmdmahi.rougepdf.engine.PdfEngineResult
import com.shahmdmahi.rougepdf.engine.ScanFilter
import com.shahmdmahi.rougepdf.engine.ScanImageProcessor
import com.shahmdmahi.rougepdf.ui.components.ToolErrorBanner
import com.shahmdmahi.rougepdf.ui.components.ToolProgressOverlay
import com.shahmdmahi.rougepdf.ui.components.ToolScaffold
import com.shahmdmahi.rougepdf.ui.components.pdfErrorMessage
import com.shahmdmahi.rougepdf.ui.theme.RougeSpacing
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import javax.inject.Inject
import kotlin.math.hypot

data class ScanUiState(
    val capturedPages: List<File> = emptyList(),
    val pendingRawFile: File? = null,
    val corners: FourCorners = FourCorners(),
    val filter: ScanFilter = ScanFilter.DOCUMENT,
    val isLoading: Boolean = false,
    val error: PdfEngineError? = null,
)

@HiltViewModel
class ScanViewModel @Inject constructor(
    private val engine: PdfBoxEngine,
    private val safRepository: SafFileRepository,
    private val sessionState: AppSessionState,
    private val settingsRepository: SettingsRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ScanUiState())
    val uiState: StateFlow<ScanUiState> = _uiState.asStateFlow()
    private var activeJob: kotlinx.coroutines.Job? = null

    fun cancel() {
        activeJob?.cancel()
        activeJob = null
        _uiState.update { it.copy(isLoading = false, error = PdfEngineError.Cancelled) }
    }

    fun onCaptured(file: File) {
        _uiState.update { it.copy(pendingRawFile = file, corners = FourCorners(), error = null) }
    }

    fun updateCorners(corners: FourCorners) {
        _uiState.update { it.copy(corners = corners) }
    }

    fun setFilter(filter: ScanFilter) {
        _uiState.update { it.copy(filter = filter) }
    }

    fun commitPendingPage() {
        val state = _uiState.value
        val raw = state.pendingRawFile ?: return
        _uiState.update { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            val processed = withContext(Dispatchers.IO) {
                val decoded = BitmapFactory.decodeFile(raw.absolutePath) ?: return@withContext null
                val warped = ScanImageProcessor.warpAndFilter(decoded, state.corners, state.filter)
                decoded.recycle()
                val out = safRepository.newScratchOutputFile("scan_page_${System.currentTimeMillis()}.jpg")
                FileOutputStream(out).use { fos ->
                    warped.compress(Bitmap.CompressFormat.JPEG, 88, fos)
                }
                warped.recycle()
                raw.delete()
                out
            }
            if (processed == null) {
                _uiState.update { it.copy(isLoading = false, error = PdfEngineError.CorruptFile) }
            } else {
                _uiState.update {
                    it.copy(
                        pendingRawFile = null,
                        capturedPages = it.capturedPages + processed,
                        isLoading = false,
                    )
                }
            }
        }
    }

    fun discardPending() {
        _uiState.value.pendingRawFile?.delete()
        _uiState.update { it.copy(pendingRawFile = null) }
    }

    fun buildPdf(title: String, onSuccess: () -> Unit) {
        val pages = _uiState.value.capturedPages
        if (pages.isEmpty()) {
            _uiState.update { it.copy(error = PdfEngineError.EmptyInput) }
            return
        }
        val out = safRepository.newScratchOutputFile("rougepdf_scan.pdf")
        activeJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            val opts = ImageToPdfOptions(pageSize = PageSizePreset.A4, margin = MarginPreset.SMALL)
            when (val res = engine.imagesToPdf(pages, opts, out)) {
                is PdfEngineResult.Failure -> _uiState.update { it.copy(isLoading = false, error = res.error) }

                is PdfEngineResult.Success -> {
                    settingsRepository.incrementCompletedTasks()
                    sessionState.setLastResult(
                        ToolResultData(
                            toolTitle = title,
                            outputFiles = listOf(res.value.file),
                            primaryDisplayName = "scanned_${res.value.pageCount}p.pdf",
                            mimeType = "application/pdf",
                            pageCount = res.value.pageCount,
                            totalSizeBytes = res.value.sizeBytes,
                        ),
                    )
                    _uiState.update { it.copy(isLoading = false) }
                    onSuccess()
                }
            }
        }
    }

    override fun onCleared() {
        _uiState.value.pendingRawFile?.delete()
        _uiState.value.capturedPages.forEach { it.delete() }
        super.onCleared()
    }
}

@Composable
fun ScanToPdfScreen(
    onBack: () -> Unit,
    onResultReady: () -> Unit,
    viewModel: ScanViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.uiState.collectAsState()
    val title = stringResource(R.string.tool_scan)

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }

    val imageCapture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY).build() }

    Box(modifier = Modifier.fillMaxSize()) {
        ToolScaffold(title = title, onBack = onBack) { modifier ->
            when {
                !hasCameraPermission -> {
                    Column(
                        modifier = modifier
                            .fillMaxSize()
                            .padding(RougeSpacing.Xl),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(stringResource(R.string.scan_permission_title), style = MaterialTheme.typography.headlineSmall)
                        Text(
                            stringResource(R.string.scan_permission_body),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(vertical = RougeSpacing.Md),
                        )
                        Button(
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            modifier = Modifier.height(RougeSpacing.MinTouchTarget),
                        ) {
                            Text(stringResource(R.string.scan_grant_camera))
                        }
                    }
                }

                state.pendingRawFile != null -> {
                    ManualCropPane(
                        rawFile = state.pendingRawFile!!,
                        corners = state.corners,
                        filter = state.filter,
                        onCornersChange = viewModel::updateCorners,
                        onFilterChange = viewModel::setFilter,
                        onDiscard = viewModel::discardPending,
                        onAccept = viewModel::commitPendingPage,
                        modifier = modifier,
                    )
                }

                else -> {
                    Column(
                        modifier = modifier
                            .fillMaxSize()
                            .padding(RougeSpacing.Lg),
                        verticalArrangement = Arrangement.spacedBy(RougeSpacing.Md),
                    ) {
                        state.error?.let { ToolErrorBanner(pdfErrorMessage(it)) }
                        AndroidView(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            factory = { ctx ->
                                val previewView = PreviewView(ctx)
                                val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                                cameraProviderFuture.addListener(
                                    {
                                        runCatching {
                                            val provider = cameraProviderFuture.get()
                                            val preview = Preview.Builder().build().also {
                                                it.surfaceProvider = previewView.surfaceProvider
                                            }
                                            provider.unbindAll()
                                            provider.bindToLifecycle(
                                                lifecycleOwner,
                                                CameraSelector.DEFAULT_BACK_CAMERA,
                                                preview,
                                                imageCapture,
                                            )
                                        }
                                    },
                                    ContextCompat.getMainExecutor(ctx),
                                )
                                previewView
                            },
                        )

                        if (state.capturedPages.isNotEmpty()) {
                            Text(
                                text = pluralStringResource(R.plurals.page_count, state.capturedPages.size, state.capturedPages.size),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(RougeSpacing.Md),
                        ) {
                            Button(
                                onClick = {
                                    val dest = File(context.cacheDir, "pdf_scratch/raw_scan_${System.currentTimeMillis()}.jpg")
                                    dest.parentFile?.mkdirs()
                                    val outputOptions = ImageCapture.OutputFileOptions.Builder(dest).build()
                                    imageCapture.takePicture(
                                        outputOptions,
                                        ContextCompat.getMainExecutor(context),
                                        object : ImageCapture.OnImageSavedCallback {
                                            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                                viewModel.onCaptured(dest)
                                            }

                                            override fun onError(exception: ImageCaptureException) {
                                                dest.delete()
                                            }
                                        },
                                    )
                                },
                                modifier = Modifier.weight(1f).height(RougeSpacing.MinTouchTarget),
                            ) {
                                Text(stringResource(R.string.scan_capture))
                            }
                            if (state.capturedPages.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { viewModel.buildPdf(title, onResultReady) },
                                    modifier = Modifier.weight(1f).height(RougeSpacing.MinTouchTarget),
                                ) {
                                    Text(stringResource(R.string.scan_finish_pdf))
                                }
                            }
                        }
                    }
                }
            }
        }
        if (state.isLoading) ToolProgressOverlay(null, viewModel::cancel)
    }
}

@Composable
private fun ManualCropPane(
    rawFile: File,
    corners: FourCorners,
    filter: ScanFilter,
    onCornersChange: (FourCorners) -> Unit,
    onFilterChange: (ScanFilter) -> Unit,
    onDiscard: () -> Unit,
    onAccept: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val previewBitmap = remember(rawFile) { BitmapFactory.decodeFile(rawFile.absolutePath) }
    DisposableEffect(previewBitmap) {
        onDispose { previewBitmap?.recycle() }
    }
    var boxSize by remember { mutableStateOf(IntSize.Zero) }
    var activeCorner by remember { mutableStateOf<Int?>(null) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(RougeSpacing.Lg),
        verticalArrangement = Arrangement.spacedBy(RougeSpacing.Md),
    ) {
        Text(
            text = stringResource(R.string.scan_manual_crop_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp)
                .onSizeChanged { boxSize = it }
                .pointerInput(corners, boxSize) {
                    detectDragGestures(
                        onDragStart = { start ->
                            val w = boxSize.width.toFloat().coerceAtLeast(1f)
                            val h = boxSize.height.toFloat().coerceAtLeast(1f)
                            val pts = listOf(corners.topLeft, corners.topRight, corners.bottomRight, corners.bottomLeft)
                            val idx = pts.indices.minByOrNull {
                                hypot((pts[it].x * w - start.x).toDouble(), (pts[it].y * h - start.y).toDouble())
                            }
                            activeCorner = idx
                        },
                        onDragEnd = { activeCorner = null },
                        onDrag = { change, _ ->
                            val idx = activeCorner ?: return@detectDragGestures
                            change.consume()
                            val nx = (change.position.x / boxSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val ny = (change.position.y / boxSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                            val p = NormalizedPoint(nx, ny)
                            val next = when (idx) {
                                0 -> corners.copy(topLeft = p)
                                1 -> corners.copy(topRight = p)
                                2 -> corners.copy(bottomRight = p)
                                else -> corners.copy(bottomLeft = p)
                            }
                            onCornersChange(next)
                        },
                    )
                },
        ) {
            previewBitmap?.let { bmp ->
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                val tl = Offset(corners.topLeft.x * size.width, corners.topLeft.y * size.height)
                val tr = Offset(corners.topRight.x * size.width, corners.topRight.y * size.height)
                val br = Offset(corners.bottomRight.x * size.width, corners.bottomRight.y * size.height)
                val bl = Offset(corners.bottomLeft.x * size.width, corners.bottomLeft.y * size.height)
                val path = Path().apply {
                    moveTo(tl.x, tl.y)
                    lineTo(tr.x, tr.y)
                    lineTo(br.x, br.y)
                    lineTo(bl.x, bl.y)
                    close()
                }
                drawPath(path, color = Color(0xFFA31621), style = Stroke(width = 5f))
                listOf(tl, tr, br, bl).forEach { pt ->
                    drawCircle(color = Color(0xFFA31621), radius = 16f, center = pt)
                    drawCircle(color = Color.White, radius = 8f, center = pt)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(RougeSpacing.Sm)) {
            FilterChip(filter == ScanFilter.ORIGINAL, { onFilterChange(ScanFilter.ORIGINAL) }, { Text(stringResource(R.string.scan_filter_original)) })
            FilterChip(filter == ScanFilter.DOCUMENT, { onFilterChange(ScanFilter.DOCUMENT) }, { Text(stringResource(R.string.scan_filter_document)) })
            FilterChip(filter == ScanFilter.GRAYSCALE, { onFilterChange(ScanFilter.GRAYSCALE) }, { Text(stringResource(R.string.scan_filter_grayscale)) })
            FilterChip(filter == ScanFilter.BLACK_AND_WHITE, { onFilterChange(ScanFilter.BLACK_AND_WHITE) }, { Text(stringResource(R.string.scan_filter_bw)) })
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(RougeSpacing.Md),
        ) {
            OutlinedButton(
                onClick = onDiscard,
                modifier = Modifier.weight(1f).height(RougeSpacing.MinTouchTarget),
            ) {
                Text(stringResource(R.string.action_cancel))
            }
            Button(
                onClick = onAccept,
                modifier = Modifier.weight(1f).height(RougeSpacing.MinTouchTarget),
            ) {
                Text(stringResource(R.string.scan_add_page))
            }
        }
    }
}
