package com.shahmdmahi.rougepdf.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.shahmdmahi.rougepdf.R
import com.shahmdmahi.rougepdf.engine.PageNumberFormat
import com.shahmdmahi.rougepdf.engine.PageNumberPosition
import com.shahmdmahi.rougepdf.engine.WatermarkPosition
import com.shahmdmahi.rougepdf.ui.components.ToolErrorBanner
import com.shahmdmahi.rougepdf.ui.components.ToolProgressOverlay
import com.shahmdmahi.rougepdf.ui.components.ToolScaffold
import com.shahmdmahi.rougepdf.ui.components.pdfErrorMessage
import com.shahmdmahi.rougepdf.ui.theme.RougeRadii
import com.shahmdmahi.rougepdf.ui.theme.RougeSpacing
import java.io.File
import java.io.FileOutputStream

@Composable
fun WatermarkScreen(
    onBack: () -> Unit,
    onResultReady: () -> Unit,
    viewModel: WatermarkViewModel = hiltViewModel(),
) {
    val base by viewModel.base.collectAsState()
    val useImage by viewModel.useImage.collectAsState()
    val text by viewModel.text.collectAsState()
    val opacity by viewModel.opacity.collectAsState()
    val position by viewModel.position.collectAsState()
    val imageName by viewModel.imageName.collectAsState()
    val title = stringResource(R.string.tool_watermark)

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.pickPdf(uri)
    }
    val imgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.pickImage(uri)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ToolScaffold(title = title, onBack = onBack) { modifier ->
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(RougeSpacing.Lg),
                verticalArrangement = Arrangement.spacedBy(RougeSpacing.Md),
            ) {
                base.error?.let { ToolErrorBanner(pdfErrorMessage(it)) }
                OutlinedButton(
                    onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                    modifier = Modifier.fillMaxWidth().height(RougeSpacing.MinTouchTarget),
                ) {
                    Text(base.displayName.ifBlank { stringResource(R.string.action_pick_pdf) })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(RougeSpacing.Sm)) {
                    FilterChip(!useImage, { viewModel.setUseImage(false) }, { Text(stringResource(R.string.watermark_text_mode)) })
                    FilterChip(useImage, { viewModel.setUseImage(true) }, { Text(stringResource(R.string.watermark_image_mode)) })
                }
                if (useImage) {
                    OutlinedButton(
                        onClick = { imgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth().height(RougeSpacing.MinTouchTarget),
                    ) {
                        Text(imageName.ifBlank { stringResource(R.string.watermark_pick_image) })
                    }
                } else {
                    OutlinedTextField(
                        value = text,
                        onValueChange = viewModel::setText,
                        label = { Text(stringResource(R.string.watermark_text_label)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(RougeSpacing.Sm)) {
                    FilterChip(position == WatermarkPosition.DIAGONAL, { viewModel.setPosition(WatermarkPosition.DIAGONAL) }, { Text(stringResource(R.string.watermark_diagonal)) })
                    FilterChip(position == WatermarkPosition.CENTER, { viewModel.setPosition(WatermarkPosition.CENTER) }, { Text(stringResource(R.string.watermark_center)) })
                }
                Text(stringResource(R.string.watermark_opacity_label, (opacity * 100).toInt()))
                Slider(value = opacity, onValueChange = viewModel::setOpacity, valueRange = 0.05f..0.8f)
                Button(
                    onClick = { viewModel.apply(title, onResultReady) },
                    enabled = base.pageCount > 0,
                    modifier = Modifier.fillMaxWidth().height(RougeSpacing.MinTouchTarget),
                ) {
                    Text(stringResource(R.string.action_apply))
                }
            }
        }
        if (base.isLoading) ToolProgressOverlay(base.progress, viewModel::cancel)
    }
}

@Composable
fun PageNumbersScreen(
    onBack: () -> Unit,
    onResultReady: () -> Unit,
    viewModel: PageNumbersViewModel = hiltViewModel(),
) {
    val base by viewModel.base.collectAsState()
    val position by viewModel.position.collectAsState()
    val format by viewModel.format.collectAsState()
    val startText by viewModel.startText.collectAsState()
    val title = stringResource(R.string.tool_page_numbers)

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.pickPdf(uri)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ToolScaffold(title = title, onBack = onBack) { modifier ->
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(RougeSpacing.Lg),
                verticalArrangement = Arrangement.spacedBy(RougeSpacing.Md),
            ) {
                base.error?.let { ToolErrorBanner(pdfErrorMessage(it)) }
                OutlinedButton(
                    onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                    modifier = Modifier.fillMaxWidth().height(RougeSpacing.MinTouchTarget),
                ) {
                    Text(base.displayName.ifBlank { stringResource(R.string.action_pick_pdf) })
                }
                Text(stringResource(R.string.page_numbers_position), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(RougeSpacing.Sm)) {
                    FilterChip(position == PageNumberPosition.BOTTOM_CENTER, { viewModel.setPosition(PageNumberPosition.BOTTOM_CENTER) }, { Text(stringResource(R.string.page_numbers_bottom_center)) })
                    FilterChip(position == PageNumberPosition.BOTTOM_RIGHT, { viewModel.setPosition(PageNumberPosition.BOTTOM_RIGHT) }, { Text(stringResource(R.string.page_numbers_bottom_right)) })
                    FilterChip(position == PageNumberPosition.TOP_RIGHT, { viewModel.setPosition(PageNumberPosition.TOP_RIGHT) }, { Text(stringResource(R.string.page_numbers_top_right)) })
                }
                Text(stringResource(R.string.page_numbers_format), style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(RougeSpacing.Sm)) {
                    FilterChip(format == PageNumberFormat.NUMBER_ONLY, { viewModel.setFormat(PageNumberFormat.NUMBER_ONLY) }, { Text("1") })
                    FilterChip(format == PageNumberFormat.NUMBER_OF_TOTAL, { viewModel.setFormat(PageNumberFormat.NUMBER_OF_TOTAL) }, { Text("1 / N") })
                    FilterChip(format == PageNumberFormat.PAGE_PREFIX, { viewModel.setFormat(PageNumberFormat.PAGE_PREFIX) }, { Text("Page 1") })
                }
                OutlinedTextField(
                    value = startText,
                    onValueChange = viewModel::setStartText,
                    label = { Text(stringResource(R.string.page_numbers_start)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = { viewModel.apply(title, onResultReady) },
                    enabled = base.pageCount > 0,
                    modifier = Modifier.fillMaxWidth().height(RougeSpacing.MinTouchTarget),
                ) {
                    Text(stringResource(R.string.action_apply))
                }
            }
        }
        if (base.isLoading) ToolProgressOverlay(base.progress, viewModel::cancel)
    }
}

@Composable
fun SignScreen(
    onBack: () -> Unit,
    onResultReady: () -> Unit,
    viewModel: SignViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val base by viewModel.base.collectAsState()
    val importedName by viewModel.importedSigName.collectAsState()
    val title = stringResource(R.string.tool_sign)
    val disclosure = stringResource(R.string.sign_honest_note)

    var drawMode by remember { mutableStateOf(true) }
    val strokes = remember { mutableStateListOf<List<Offset>>() }
    var currentStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var pageInput by remember { mutableStateOf("1") }
    var normX by remember { mutableFloatStateOf(0.55f) }
    var normY by remember { mutableFloatStateOf(0.78f) }
    var normW by remember { mutableFloatStateOf(0.32f) }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.pickPdf(uri)
    }
    val imgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) viewModel.pickSignatureImage(uri)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ToolScaffold(title = title, onBack = onBack) { modifier ->
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(RougeSpacing.Lg),
                verticalArrangement = Arrangement.spacedBy(RougeSpacing.Md),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RougeRadii.Medium,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = disclosure,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(RougeSpacing.Md),
                    )
                }
                base.error?.let { ToolErrorBanner(pdfErrorMessage(it)) }

                OutlinedButton(
                    onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                    modifier = Modifier.fillMaxWidth().height(RougeSpacing.MinTouchTarget),
                ) {
                    Text(base.displayName.ifBlank { stringResource(R.string.action_pick_pdf) })
                }

                Row(horizontalArrangement = Arrangement.spacedBy(RougeSpacing.Sm)) {
                    FilterChip(drawMode, { drawMode = true }, { Text(stringResource(R.string.sign_draw_tab)) })
                    FilterChip(!drawMode, { drawMode = false }, { Text(stringResource(R.string.sign_import_tab)) })
                }

                if (drawMode) {
                    Surface(
                        shape = RougeRadii.Medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        color = Color.White,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp),
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .onSizeChanged { canvasSize = it }
                                .pointerInput(Unit) {
                                    detectDragGestures(
                                        onDragStart = { offset -> currentStroke = listOf(offset) },
                                        onDrag = { change, _ ->
                                            change.consume()
                                            currentStroke = currentStroke + change.position
                                        },
                                        onDragEnd = {
                                            if (currentStroke.isNotEmpty()) {
                                                strokes.add(currentStroke)
                                                currentStroke = emptyList()
                                            }
                                        },
                                    )
                                },
                        ) {
                            (strokes + listOf(currentStroke)).forEach { pts ->
                                if (pts.size > 1) {
                                    val path = Path().apply {
                                        moveTo(pts.first().x, pts.first().y)
                                        pts.drop(1).forEach { lineTo(it.x, it.y) }
                                    }
                                    drawPath(
                                        path = path,
                                        color = Color(0xFF1C1917),
                                        style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                                    )
                                }
                            }
                        }
                    }
                    OutlinedButton(onClick = {
                        strokes.clear()
                        currentStroke = emptyList()
                    }) {
                        Text(stringResource(R.string.sign_clear))
                    }
                } else {
                    OutlinedButton(
                        onClick = { imgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth().height(RougeSpacing.MinTouchTarget),
                    ) {
                        Text(importedName.ifBlank { stringResource(R.string.sign_pick_image) })
                    }
                }

                if (base.pageCount > 0) {
                    OutlinedTextField(
                        value = pageInput,
                        onValueChange = { pageInput = it.filter(Char::isDigit) },
                        label = { Text(stringResource(R.string.sign_page_label, base.pageCount)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(stringResource(R.string.sign_x_label, (normX * 100).toInt()))
                    Slider(normX, { normX = it }, valueRange = 0f..0.8f)
                    Text(stringResource(R.string.sign_y_label, (normY * 100).toInt()))
                    Slider(normY, { normY = it }, valueRange = 0f..0.9f)
                    Text(stringResource(R.string.sign_size_label, (normW * 100).toInt()))
                    Slider(normW, { normW = it }, valueRange = 0.1f..0.6f)
                }

                Button(
                    onClick = {
                        val hasCanvas = canvasSize.width > 0 && canvasSize.height > 0
                        val drawn = if (drawMode && strokes.isNotEmpty() && hasCanvas) {
                            renderStrokesToPng(File(context.cacheDir, "pdf_scratch/drawn_sig.png"), strokes, canvasSize)
                        } else {
                            null
                        }
                        val targetPage = ((pageInput.toIntOrNull() ?: 1) - 1).coerceIn(0, (base.pageCount - 1).coerceAtLeast(0))
                        viewModel.applySignature(title, drawn, targetPage, normX, normY, normW, disclosure, onResultReady)
                    },
                    enabled = base.pageCount > 0 && (if (drawMode) strokes.isNotEmpty() else importedName.isNotBlank()),
                    modifier = Modifier.fillMaxWidth().height(RougeSpacing.MinTouchTarget),
                ) {
                    Text(stringResource(R.string.sign_action))
                }
            }
        }
        if (base.isLoading) ToolProgressOverlay(null, viewModel::cancel)
    }
}

private fun renderStrokesToPng(output: File, strokes: List<List<Offset>>, size: IntSize): File {
    output.parentFile?.mkdirs()
    val bmp = Bitmap.createBitmap(size.width.coerceAtLeast(1), size.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.rgb(28, 25, 23)
        style = android.graphics.Paint.Style.STROKE
        strokeWidth = 6f
        strokeCap = android.graphics.Paint.Cap.ROUND
        strokeJoin = android.graphics.Paint.Join.ROUND
    }
    strokes.forEach { pts ->
        if (pts.size > 1) {
            val p = android.graphics.Path()
            p.moveTo(pts.first().x, pts.first().y)
            pts.drop(1).forEach { p.lineTo(it.x, it.y) }
            canvas.drawPath(p, paint)
        }
    }
    try {
        FileOutputStream(output).use { fos ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
        }
    } finally {
        bmp.recycle()
    }
    return output
}

@Composable
fun ExtractTextScreen(
    onBack: () -> Unit,
    onResultReady: () -> Unit,
    viewModel: ExtractTextAndMetadataViewModel = hiltViewModel(),
) {
    val base by viewModel.base.collectAsState()
    val title = stringResource(R.string.tool_extract_text)
    val noOcr = stringResource(R.string.extract_text_no_ocr)
    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.pickPdf(uri)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ToolScaffold(title = title, onBack = onBack) { modifier ->
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .padding(RougeSpacing.Lg),
                verticalArrangement = Arrangement.spacedBy(RougeSpacing.Md),
            ) {
                Text(
                    text = stringResource(R.string.extract_text_no_ocr),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                base.error?.let { ToolErrorBanner(pdfErrorMessage(it)) }
                OutlinedButton(
                    onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                    modifier = Modifier.fillMaxWidth().height(RougeSpacing.MinTouchTarget),
                ) {
                    Text(base.displayName.ifBlank { stringResource(R.string.action_pick_pdf) })
                }
                Button(
                    onClick = { viewModel.extractText(title, noOcr, onResultReady) },
                    enabled = base.pageCount > 0,
                    modifier = Modifier.fillMaxWidth().height(RougeSpacing.MinTouchTarget),
                ) {
                    Text(stringResource(R.string.extract_text_action))
                }
            }
        }
        if (base.isLoading) ToolProgressOverlay(null, viewModel::cancel)
    }
}

@Composable
fun EditMetadataScreen(
    onBack: () -> Unit,
    onResultReady: () -> Unit,
    viewModel: ExtractTextAndMetadataViewModel = hiltViewModel(),
) {
    val base by viewModel.base.collectAsState()
    val meta by viewModel.metadata.collectAsState()
    val title = stringResource(R.string.tool_metadata)
    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.pickPdf(uri)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        ToolScaffold(title = title, onBack = onBack) { modifier ->
            Column(
                modifier = modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(RougeSpacing.Lg),
                verticalArrangement = Arrangement.spacedBy(RougeSpacing.Md),
            ) {
                base.error?.let { ToolErrorBanner(pdfErrorMessage(it)) }
                OutlinedButton(
                    onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                    modifier = Modifier.fillMaxWidth().height(RougeSpacing.MinTouchTarget),
                ) {
                    Text(base.displayName.ifBlank { stringResource(R.string.action_pick_pdf) })
                }
                if (base.pageCount > 0) {
                    OutlinedTextField(meta.title, { v -> viewModel.updateMetadata { it.copy(title = v) } }, label = { Text(stringResource(R.string.meta_title)) }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(meta.author, { v -> viewModel.updateMetadata { it.copy(author = v) } }, label = { Text(stringResource(R.string.meta_author)) }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(meta.subject, { v -> viewModel.updateMetadata { it.copy(subject = v) } }, label = { Text(stringResource(R.string.meta_subject)) }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(meta.keywords, { v -> viewModel.updateMetadata { it.copy(keywords = v) } }, label = { Text(stringResource(R.string.meta_keywords)) }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(meta.creator, { v -> viewModel.updateMetadata { it.copy(creator = v) } }, label = { Text(stringResource(R.string.meta_creator)) }, modifier = Modifier.fillMaxWidth())
                    Button(
                        onClick = { viewModel.saveMetadata(title, onResultReady) },
                        modifier = Modifier.fillMaxWidth().height(RougeSpacing.MinTouchTarget),
                    ) {
                        Text(stringResource(R.string.meta_save_action))
                    }
                }
            }
        }
        if (base.isLoading) ToolProgressOverlay(null, viewModel::cancel)
    }
}
