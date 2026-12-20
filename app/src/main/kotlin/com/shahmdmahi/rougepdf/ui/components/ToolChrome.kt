package com.shahmdmahi.rougepdf.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.google.android.play.core.review.ReviewManagerFactory
import com.shahmdmahi.rougepdf.R
import com.shahmdmahi.rougepdf.ads.AnchoredBannerAdSlot
import com.shahmdmahi.rougepdf.data.ByteFormatter
import com.shahmdmahi.rougepdf.data.SafFileRepository
import com.shahmdmahi.rougepdf.data.ToolResultData
import com.shahmdmahi.rougepdf.engine.PdfEngineError
import com.shahmdmahi.rougepdf.engine.ProgressUpdate
import com.shahmdmahi.rougepdf.ui.theme.RougeRadii
import com.shahmdmahi.rougepdf.ui.theme.RougeSpacing
import kotlinx.coroutines.launch

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** Enables FLAG_SECURE on password-handling screens so screenshots and recents hide sensitive fields. */
@Composable
fun FlagSecureEffect() {
    val context = LocalContext.current
    DisposableEffect(context) {
        val window = context.findActivity()?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}

/** Keeps the screen on during active local PDF processing. */
@Composable
fun KeepScreenOnEffect(enabled: Boolean) {
    val context = LocalContext.current
    DisposableEffect(context, enabled) {
        val window = context.findActivity()?.window
        if (enabled) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            if (enabled) window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}

@Composable
fun pdfErrorMessage(error: PdfEngineError): String = when (error) {
    PdfEngineError.CorruptFile -> stringResource(R.string.error_corrupt)
    PdfEngineError.PasswordRequired -> stringResource(R.string.error_password_required)
    PdfEngineError.WrongPassword -> stringResource(R.string.error_wrong_password)
    PdfEngineError.ZeroPages -> stringResource(R.string.error_zero_pages)
    PdfEngineError.EmptyInput -> stringResource(R.string.error_empty_input)
    is PdfEngineError.InvalidPageRange -> stringResource(R.string.error_invalid_range, error.detail)
    PdfEngineError.InsufficientStorage -> stringResource(R.string.error_storage)
    is PdfEngineError.IoFailure -> stringResource(R.string.error_io)
    PdfEngineError.Cancelled -> stringResource(R.string.error_cancelled)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ToolScaffold(
    title: String,
    onBack: () -> Unit,
    actions: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (Modifier) -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                        )
                    }
                },
                actions = { actions() },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onBackground,
                ),
            )
        },
        bottomBar = bottomBar,
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        content(Modifier.padding(padding))
    }
}

@Composable
fun ToolErrorBanner(message: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.errorContainer,
        shape = RougeRadii.Medium,
    ) {
        Row(
            modifier = Modifier.padding(RougeSpacing.Md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RougeSpacing.Sm),
        ) {
            Icon(
                imageVector = Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
        }
    }
}

@Composable
fun ToolProgressOverlay(
    progress: ProgressUpdate?,
    onCancel: () -> Unit,
) {
    KeepScreenOnEffect(enabled = true)
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(RougeSpacing.Xl),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (progress != null && progress.total > 0) {
                LinearProgressIndicator(
                    progress = { progress.fraction },
                    modifier = Modifier.fillMaxWidth(0.8f),
                )
                Spacer(Modifier.height(RougeSpacing.Md))
                Text(
                    text = "${progress.completed} / ${progress.total}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                CircularProgressIndicator()
            }
            Spacer(Modifier.height(RougeSpacing.Lg))
            Text(
                text = stringResource(R.string.processing_label),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(RougeSpacing.Xl))
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.height(RougeSpacing.MinTouchTarget),
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    }
}

@Composable
fun ToolResultScreen(
    result: ToolResultData,
    safRepository: SafFileRepository,
    adUnitId: String,
    canShowAds: Boolean,
    completedTasksCount: Int,
    onRequestReviewEligible: (Long) -> Unit,
    onOpenOutputPdf: (String) -> Unit,
    onDoneHome: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var saveMessage by remember { mutableStateOf<String?>(null) }
    var saveFailed by remember { mutableStateOf(false) }

    val savedText = stringResource(R.string.result_saved)
    val saveFailedText = stringResource(R.string.result_save_failed)

    val createDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(result.mimeType),
    ) { uri ->
        val file = result.primaryFile ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            scope.launch {
                val ok = safRepository.saveFileToUri(file, uri)
                saveFailed = !ok
                saveMessage = if (ok) savedText else saveFailedText
            }
        }
    }

    val openTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { treeUri ->
        if (treeUri != null) {
            scope.launch {
                val count = safRepository.saveFilesToTree(result.outputFiles, treeUri, result.mimeType)
                saveFailed = count == 0
                saveMessage = if (count > 0) savedText else saveFailedText
            }
        }
    }

    // Trigger Play In-App Review directly after 2nd+ completed task without gating question.
    LaunchedEffect(completedTasksCount) {
        val activity = context.findActivity() ?: return@LaunchedEffect
        if (completedTasksCount >= 2 && result.didShrink != false) {
            val manager = ReviewManagerFactory.create(context)
            manager.requestReviewFlow().addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    manager.launchReviewFlow(activity, task.result)
                    onRequestReviewEligible(System.currentTimeMillis())
                }
            }
        }
    }

    ToolScaffold(
        title = result.toolTitle,
        onBack = onDoneHome,
        bottomBar = {
            if (canShowAds) {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    tonalElevation = 0.dp,
                ) {
                    Box(modifier = Modifier.padding(top = RougeSpacing.Lg)) {
                        AnchoredBannerAdSlot(adUnitId = adUnitId, canShowAds = true)
                    }
                }
            }
        },
    ) { modifier ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = RougeSpacing.Lg, vertical = RougeSpacing.Md),
            verticalArrangement = Arrangement.spacedBy(RougeSpacing.Lg),
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RougeRadii.Large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier.padding(RougeSpacing.Lg),
                    verticalArrangement = Arrangement.spacedBy(RougeSpacing.Sm),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(RougeSpacing.Sm),
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp),
                        )
                        Text(
                            text = stringResource(R.string.result_title),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Text(
                        text = result.primaryDisplayName,
                        style = MaterialTheme.typography.titleMedium,
                    )

                    if (result.beforeSizeBytes != null) {
                        Text(
                            text = stringResource(
                                R.string.compress_before_after,
                                ByteFormatter.format(result.beforeSizeBytes),
                                ByteFormatter.format(result.totalSizeBytes),
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    if (result.didShrink == false) {
                        Text(
                            text = stringResource(R.string.compress_not_shrunk),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else {
                        val sizeLine = ByteFormatter.format(result.totalSizeBytes)
                        val detailLine = when {
                            result.outputFiles.size > 1 ->
                                "${pluralStringResource(R.plurals.file_count, result.outputFiles.size, result.outputFiles.size)}  |  $sizeLine"

                            result.pageCount > 0 ->
                                "${pluralStringResource(R.plurals.page_count, result.pageCount, result.pageCount)}  |  $sizeLine"

                            else -> sizeLine
                        }
                        Text(
                            text = detailLine,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    result.note?.let { note ->
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (!result.textPreview.isNullOrBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RougeRadii.Medium,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Text(
                        text = result.textPreview,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(RougeSpacing.Md),
                    )
                }
            }

            saveMessage?.let { msg ->
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RougeRadii.Medium,
                    color = if (saveFailed) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                ) {
                    Text(
                        text = msg,
                        modifier = Modifier.padding(RougeSpacing.Md),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }

            if (result.outputFiles.isNotEmpty() && result.didShrink != false) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(RougeSpacing.Md),
                ) {
                    Button(
                        onClick = {
                            if (result.outputFiles.size == 1) {
                                createDocLauncher.launch(result.primaryDisplayName)
                            } else {
                                openTreeLauncher.launch(null)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(RougeSpacing.MinTouchTarget),
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(RougeSpacing.Sm))
                        Text(stringResource(R.string.action_save))
                    }

                    if (result.outputFiles.size == 1 && result.primaryFile != null) {
                        OutlinedButton(
                            onClick = {
                                val intent = safRepository.createShareIntent(
                                    result.primaryFile!!,
                                    result.primaryDisplayName,
                                    result.mimeType,
                                )
                                context.startActivity(
                                    android.content.Intent.createChooser(intent, result.primaryDisplayName),
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(RougeSpacing.MinTouchTarget),
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(RougeSpacing.Sm))
                            Text(stringResource(R.string.action_share))
                        }
                    }
                }

                if (result.isSinglePdf() && result.primaryFile != null) {
                    OutlinedButton(
                        onClick = {
                            val uri = safRepository.prepareShareFile(result.primaryFile!!, result.primaryDisplayName)
                            onOpenOutputPdf(uri.toString())
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(RougeSpacing.MinTouchTarget),
                    ) {
                        Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(RougeSpacing.Sm))
                        Text(stringResource(R.string.action_open))
                    }
                }
            }

            // Extra clearance above anchored banner to prevent accidental clicks.
            TextButton(
                onClick = onDoneHome,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(RougeSpacing.MinTouchTarget),
            ) {
                Text(stringResource(R.string.action_done))
            }
            Spacer(Modifier.height(RougeSpacing.Lg))
        }
    }
}
