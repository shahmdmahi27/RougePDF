package com.shahmdmahi.rougepdf.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.exifinterface.media.ExifInterface
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import com.tom_roush.pdfbox.util.Matrix as PdfMatrix

/**
 * Offline streaming PDF engine backed by PdfBox-Android and Android PdfRenderer.
 * Never mutates source files; always writes atomically via [AtomicFileOutput].
 */
class PdfBoxEngine(
    private val context: Context,
    private val scratchDir: File = CachePurger.scratchDir(context.cacheDir),
) {
    private fun ensureInitialized() {
        if (initialized.compareAndSet(false, true)) {
            PDFBoxResourceLoader.init(context.applicationContext)
        }
        if (!scratchDir.exists()) {
            scratchDir.mkdirs()
        }
    }

    private fun tempFileMemory(): MemoryUsageSetting = MemoryUsageSetting.setupTempFileOnly().setTempDir(scratchDir)

    private fun loadDocument(file: File, password: CharArray? = null): PDDocument {
        ensureInitialized()
        if (!file.exists() || file.length() == 0L) {
            throw IOException("Source PDF does not exist or is empty.")
        }
        val pwdString = password?.let { String(it) } ?: ""
        return PDDocument.load(file, pwdString, tempFileMemory())
    }

    private inline fun <T> runEngineCall(hasPassword: Boolean = false, block: () -> PdfEngineResult<T>): PdfEngineResult<T> = try {
        block()
    } catch (_: CancellationException) {
        PdfEngineResult.Failure(PdfEngineError.Cancelled)
    } catch (_: InvalidPasswordException) {
        if (hasPassword) {
            PdfEngineResult.Failure(PdfEngineError.WrongPassword)
        } else {
            PdfEngineResult.Failure(PdfEngineError.PasswordRequired)
        }
    } catch (ex: IOException) {
        val msg = ex.message.orEmpty()
        when {
            msg.contains("ENOSPC", ignoreCase = true) || msg.contains("No space", ignoreCase = true) ->
                PdfEngineResult.Failure(PdfEngineError.InsufficientStorage)

            msg.contains("Header doesn't contain versioninfo", ignoreCase = true) ||
                msg.contains("End-of-File", ignoreCase = true) ||
                msg.contains("Missing root object", ignoreCase = true) ||
                msg.contains("Invalid dictionary", ignoreCase = true) ->
                PdfEngineResult.Failure(PdfEngineError.CorruptFile)

            else -> PdfEngineResult.Failure(PdfEngineError.IoFailure(msg.ifEmpty { "Read/write failure." }))
        }
    } catch (_: IllegalArgumentException) {
        PdfEngineResult.Failure(PdfEngineError.CorruptFile)
    } catch (_: OutOfMemoryError) {
        PdfEngineResult.Failure(PdfEngineError.InsufficientStorage)
    }

    suspend fun inspect(file: File, password: CharArray? = null): PdfEngineResult<PdfInfo> = withContext(Dispatchers.IO) {
        val pwdCopy = password?.copyOf()
        try {
            if (!file.exists() || file.length() == 0L) {
                return@withContext PdfEngineResult.Failure(PdfEngineError.CorruptFile)
            }
            ensureInitialized()
            val pwdString = pwdCopy?.let { String(it) } ?: ""
            try {
                PDDocument.load(file, pwdString, tempFileMemory()).use { doc ->
                    val info = doc.documentInformation
                    PdfEngineResult.Success(
                        PdfInfo(
                            file = file,
                            pageCount = doc.numberOfPages,
                            sizeBytes = file.length(),
                            isEncrypted = doc.isEncrypted,
                            metadata = PdfMetadata(
                                title = info.title.orEmpty(),
                                author = info.author.orEmpty(),
                                subject = info.subject.orEmpty(),
                                keywords = info.keywords.orEmpty(),
                                creator = info.creator.orEmpty(),
                            ),
                        ),
                    )
                }
            } catch (_: InvalidPasswordException) {
                if (pwdCopy == null || pwdCopy.isEmpty()) {
                    PdfEngineResult.Success(
                        PdfInfo(
                            file = file,
                            pageCount = 0,
                            sizeBytes = file.length(),
                            isEncrypted = true,
                        ),
                    )
                } else {
                    PdfEngineResult.Failure(PdfEngineError.WrongPassword)
                }
            }
        } catch (_: IOException) {
            PdfEngineResult.Failure(PdfEngineError.CorruptFile)
        } finally {
            pwdCopy?.fill('\u0000')
        }
    }

    suspend fun merge(
        inputs: List<File>,
        outputFile: File,
        onProgress: (ProgressUpdate) -> Unit = {},
    ): PdfEngineResult<PdfInfo> = withContext(Dispatchers.IO) {
        if (inputs.isEmpty()) return@withContext PdfEngineResult.Failure(PdfEngineError.EmptyInput)
        runEngineCall {
            ensureInitialized()
            val openedDocs = mutableListOf<PDDocument>()
            var totalPages = 0
            try {
                for (input in inputs) {
                    currentCoroutineContext().ensureActive()
                    val doc = loadDocument(input)
                    if (doc.isEncrypted) {
                        doc.close()
                        return@runEngineCall PdfEngineResult.Failure(PdfEngineError.PasswordRequired)
                    }
                    if (doc.numberOfPages == 0) {
                        doc.close()
                        return@runEngineCall PdfEngineResult.Failure(PdfEngineError.ZeroPages)
                    }
                    totalPages += doc.numberOfPages
                    openedDocs.add(doc)
                }
                PDDocument(tempFileMemory()).use { dest ->
                    var copied = 0
                    for (source in openedDocs) {
                        for (i in 0 until source.numberOfPages) {
                            currentCoroutineContext().ensureActive()
                            dest.importPage(source.getPage(i))
                            copied++
                            if (copied % 5 == 0 || copied == totalPages) {
                                onProgress(ProgressUpdate(copied, totalPages))
                            }
                        }
                    }
                    AtomicFileOutput.write(outputFile) { temp ->
                        dest.save(temp)
                    }
                    PdfEngineResult.Success(
                        PdfInfo(
                            file = outputFile,
                            pageCount = dest.numberOfPages,
                            sizeBytes = outputFile.length(),
                            isEncrypted = false,
                        ),
                    )
                }
            } finally {
                openedDocs.forEach { runCatching { it.close() } }
            }
        }
    }

    suspend fun split(
        input: File,
        mode: SplitMode,
        outputDir: File,
        baseName: String,
        onProgress: (ProgressUpdate) -> Unit = {},
    ): PdfEngineResult<List<PdfInfo>> = withContext(Dispatchers.IO) {
        runEngineCall {
            loadDocument(input).use { source ->
                if (source.isEncrypted) {
                    return@runEngineCall PdfEngineResult.Failure(PdfEngineError.PasswordRequired)
                }
                val pageCount = source.numberOfPages
                if (pageCount == 0) {
                    return@runEngineCall PdfEngineResult.Failure(PdfEngineError.ZeroPages)
                }
                val groups = resolveSplitGroups(mode, pageCount)
                when (groups) {
                    is PdfEngineResult.Failure -> return@runEngineCall groups

                    is PdfEngineResult.Success -> {
                        val outputs = mutableListOf<PdfInfo>()
                        val totalParts = groups.value.size
                        outputDir.mkdirs()
                        groups.value.forEachIndexed { index, indices ->
                            currentCoroutineContext().ensureActive()
                            val partFile = File(outputDir, "${baseName}_part_${index + 1}.pdf")
                            PDDocument(tempFileMemory()).use { partDoc ->
                                for (pageIndex in indices) {
                                    currentCoroutineContext().ensureActive()
                                    partDoc.importPage(source.getPage(pageIndex))
                                }
                                AtomicFileOutput.write(partFile) { temp ->
                                    partDoc.save(temp)
                                }
                                outputs.add(
                                    PdfInfo(
                                        file = partFile,
                                        pageCount = partDoc.numberOfPages,
                                        sizeBytes = partFile.length(),
                                        isEncrypted = false,
                                    ),
                                )
                            }
                            onProgress(ProgressUpdate(index + 1, totalParts))
                        }
                        PdfEngineResult.Success(outputs)
                    }
                }
            }
        }
    }

    private fun resolveSplitGroups(mode: SplitMode, pageCount: Int): PdfEngineResult<List<List<Int>>> = when (mode) {
        is SplitMode.ByRanges -> PageRangeParser.parseToGroups(mode.expression, pageCount)

        is SplitMode.EveryNPages -> {
            if (mode.pagesPerSplit <= 0) {
                PdfEngineResult.Failure(PdfEngineError.InvalidPageRange("Pages per split must be at least 1."))
            } else {
                PdfEngineResult.Success((0 until pageCount).chunked(mode.pagesPerSplit))
            }
        }

        is SplitMode.ExtractSelectedPages -> {
            val selected = mode.zeroBasedPageIndices.distinct()
            when {
                selected.isEmpty() -> PdfEngineResult.Failure(PdfEngineError.EmptyInput)

                selected.any { it !in 0 until pageCount } ->
                    PdfEngineResult.Failure(PdfEngineError.InvalidPageRange("Selected page out of bounds."))

                else -> PdfEngineResult.Success(listOf(selected))
            }
        }
    }

    suspend fun organize(
        input: File,
        pageSpecs: List<PageSpec>,
        outputFile: File,
        onProgress: (ProgressUpdate) -> Unit = {},
    ): PdfEngineResult<PdfInfo> = withContext(Dispatchers.IO) {
        if (pageSpecs.isEmpty()) return@withContext PdfEngineResult.Failure(PdfEngineError.EmptyInput)
        runEngineCall {
            loadDocument(input).use { source ->
                if (source.isEncrypted) {
                    return@runEngineCall PdfEngineResult.Failure(PdfEngineError.PasswordRequired)
                }
                val pageCount = source.numberOfPages
                if (pageCount == 0) return@runEngineCall PdfEngineResult.Failure(PdfEngineError.ZeroPages)
                if (pageSpecs.any { it.sourcePageIndex !in 0 until pageCount }) {
                    return@runEngineCall PdfEngineResult.Failure(PdfEngineError.InvalidPageRange("Page index out of bounds."))
                }
                PDDocument(tempFileMemory()).use { dest ->
                    pageSpecs.forEachIndexed { idx, spec ->
                        currentCoroutineContext().ensureActive()
                        val imported = dest.importPage(source.getPage(spec.sourcePageIndex))
                        val normalized = ((imported.rotation + spec.rotationDegrees) % 360 + 360) % 360
                        imported.rotation = normalized
                        onProgress(ProgressUpdate(idx + 1, pageSpecs.size))
                    }
                    AtomicFileOutput.write(outputFile) { temp ->
                        dest.save(temp)
                    }
                    PdfEngineResult.Success(
                        PdfInfo(
                            file = outputFile,
                            pageCount = dest.numberOfPages,
                            sizeBytes = outputFile.length(),
                            isEncrypted = false,
                        ),
                    )
                }
            }
        }
    }

    suspend fun imagesToPdf(
        imageFiles: List<File>,
        options: ImageToPdfOptions,
        outputFile: File,
        onProgress: (ProgressUpdate) -> Unit = {},
    ): PdfEngineResult<PdfInfo> = withContext(Dispatchers.IO) {
        if (imageFiles.isEmpty()) return@withContext PdfEngineResult.Failure(PdfEngineError.EmptyInput)
        runEngineCall {
            ensureInitialized()
            PDDocument(tempFileMemory()).use { doc ->
                imageFiles.forEachIndexed { index, imgFile ->
                    currentCoroutineContext().ensureActive()
                    val bitmap = decodeOrientedBitmap(imgFile, maxDimension = 2400)
                        ?: return@runEngineCall PdfEngineResult.Failure(PdfEngineError.CorruptFile)
                    try {
                        val pageRect = resolvePageRect(bitmap.width, bitmap.height, options)
                        val page = PDPage(pageRect)
                        doc.addPage(page)
                        val pdImage = JPEGFactory.createFromImage(doc, bitmap, 0.90f)
                        PDPageContentStream(doc, page).use { stream ->
                            drawImageOnPage(stream, pdImage, pageRect, options)
                        }
                    } finally {
                        bitmap.recycle()
                    }
                    onProgress(ProgressUpdate(index + 1, imageFiles.size))
                }
                AtomicFileOutput.write(outputFile) { temp ->
                    doc.save(temp)
                }
                PdfEngineResult.Success(
                    PdfInfo(
                        file = outputFile,
                        pageCount = doc.numberOfPages,
                        sizeBytes = outputFile.length(),
                        isEncrypted = false,
                    ),
                )
            }
        }
    }

    private fun resolvePageRect(imgW: Int, imgH: Int, options: ImageToPdfOptions): PDRectangle {
        if (options.pageSize == PageSizePreset.FIT_IMAGE) {
            val margin = options.margin.points
            return PDRectangle(imgW.toFloat() + margin * 2f, imgH.toFloat() + margin * 2f)
        }
        val baseW = options.pageSize.widthPoints ?: PDRectangle.A4.width
        val baseH = options.pageSize.heightPoints ?: PDRectangle.A4.height
        val landscape = when (options.orientation) {
            PageOrientation.AUTO -> imgW > imgH
            PageOrientation.PORTRAIT -> false
            PageOrientation.LANDSCAPE -> true
        }
        return if (landscape) PDRectangle(max(baseW, baseH), min(baseW, baseH)) else PDRectangle(min(baseW, baseH), max(baseW, baseH))
    }

    private fun drawImageOnPage(
        stream: PDPageContentStream,
        image: PDImageXObject,
        rect: PDRectangle,
        options: ImageToPdfOptions,
    ) {
        val margin = options.margin.points
        val availW = max(1f, rect.width - margin * 2f)
        val availH = max(1f, rect.height - margin * 2f)
        val imgW = image.width.toFloat()
        val imgH = image.height.toFloat()
        val (drawW, drawH) = when (options.fitMode) {
            ImageFitMode.FIT -> {
                val scale = min(availW / imgW, availH / imgH)
                imgW * scale to imgH * scale
            }

            ImageFitMode.FILL -> {
                val scale = max(availW / imgW, availH / imgH)
                imgW * scale to imgH * scale
            }

            ImageFitMode.CENTER -> {
                val scale = min(1f, min(availW / imgW, availH / imgH))
                imgW * scale to imgH * scale
            }
        }
        val x = (rect.width - drawW) / 2f
        val y = (rect.height - drawH) / 2f
        stream.drawImage(image, x, y, drawW, drawH)
    }

    suspend fun pdfToImages(
        input: File,
        options: PdfToImagesOptions,
        outputDir: File,
        baseName: String,
        onProgress: (ProgressUpdate) -> Unit = {},
    ): PdfEngineResult<List<File>> = withContext(Dispatchers.IO) {
        val inspectResult = inspect(input)
        if (inspectResult is PdfEngineResult.Failure) return@withContext inspectResult
        val info = (inspectResult as PdfEngineResult.Success).value
        if (info.isEncrypted) return@withContext PdfEngineResult.Failure(PdfEngineError.PasswordRequired)
        if (info.pageCount == 0) return@withContext PdfEngineResult.Failure(PdfEngineError.ZeroPages)

        val indicesResult = PageRangeParser.parseToFlatIndices(options.pageExpression, info.pageCount)
        if (indicesResult is PdfEngineResult.Failure) return@withContext indicesResult
        val indices = (indicesResult as PdfEngineResult.Success).value

        runEngineCall {
            outputDir.mkdirs()
            val files = mutableListOf<File>()
            val descriptor = ParcelFileDescriptor.open(input, ParcelFileDescriptor.MODE_READ_ONLY)
            descriptor.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val scale = (options.renderDpi / 72f).coerceIn(1f, 3f)
                    indices.forEachIndexed { pos, pageIdx ->
                        currentCoroutineContext().ensureActive()
                        renderer.openPage(pageIdx).use { page ->
                            val targetW = (page.width * scale).roundToInt().coerceIn(64, 3000)
                            val targetH = (page.height * scale).roundToInt().coerceIn(64, 3000)
                            val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            try {
                                bitmap.eraseColor(android.graphics.Color.WHITE)
                                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                                val outFile = File(outputDir, "${baseName}_page_${pageIdx + 1}.${options.format.extension}")
                                AtomicFileOutput.write(outFile) { temp ->
                                    FileOutputStream(temp).use { fos ->
                                        val compressFormat = when (options.format) {
                                            ExportImageFormat.PNG -> Bitmap.CompressFormat.PNG
                                            ExportImageFormat.JPEG -> Bitmap.CompressFormat.JPEG
                                        }
                                        val quality = options.jpegQuality.coerceIn(50, 100)
                                        bitmap.compress(compressFormat, quality, fos)
                                        fos.fd.sync()
                                    }
                                }
                                files.add(outFile)
                            } finally {
                                bitmap.recycle()
                            }
                        }
                        onProgress(ProgressUpdate(pos + 1, indices.size))
                    }
                }
            }
            PdfEngineResult.Success(files)
        }
    }

    suspend fun compress(
        input: File,
        preset: CompressionPreset,
        outputFile: File,
        onProgress: (ProgressUpdate) -> Unit = {},
    ): PdfEngineResult<CompressionResult> = withContext(Dispatchers.IO) {
        val beforeBytes = input.length()
        runEngineCall {
            loadDocument(input).use { doc ->
                if (doc.isEncrypted) return@runEngineCall PdfEngineResult.Failure(PdfEngineError.PasswordRequired)
                val pageCount = doc.numberOfPages
                if (pageCount == 0) return@runEngineCall PdfEngineResult.Failure(PdfEngineError.ZeroPages)

                if (preset.stripMetadata) {
                    doc.documentCatalog.metadata = null
                    doc.documentInformation.title = null
                    doc.documentInformation.author = null
                    doc.documentInformation.subject = null
                    doc.documentInformation.keywords = null
                }

                for (pageIndex in 0 until pageCount) {
                    currentCoroutineContext().ensureActive()
                    val page = doc.getPage(pageIndex)
                    val resources = page.resources
                    if (resources != null) {
                        recompressResources(doc, resources, preset)
                    }
                    onProgress(ProgressUpdate(pageIndex + 1, pageCount))
                }

                val candidate = File.createTempFile("rouge_compress_", ".pdf", scratchDir)
                try {
                    doc.save(candidate)
                    val afterBytes = candidate.length()
                    if (afterBytes in 1 until beforeBytes) {
                        AtomicFileOutput.write(outputFile) { temp ->
                            candidate.copyTo(temp, overwrite = true)
                        }
                        PdfEngineResult.Success(
                            CompressionResult(
                                outputFile = outputFile,
                                beforeBytes = beforeBytes,
                                afterBytes = outputFile.length(),
                                pageCount = pageCount,
                                didShrink = true,
                            ),
                        )
                    } else {
                        PdfEngineResult.Success(
                            CompressionResult(
                                outputFile = null,
                                beforeBytes = beforeBytes,
                                afterBytes = beforeBytes,
                                pageCount = pageCount,
                                didShrink = false,
                            ),
                        )
                    }
                } finally {
                    candidate.delete()
                }
            }
        }
    }

    private fun recompressResources(doc: PDDocument, resources: PDResources, preset: CompressionPreset) {
        val quality = preset.jpegQuality / 100f
        val xObjectNames = resources.xObjectNames?.toList().orEmpty()
        for (name: COSName in xObjectNames) {
            val xObj = runCatching { resources.getXObject(name) }.getOrNull()
            if (xObj is PDImageXObject) {
                val raw = runCatching { xObj.image }.getOrNull()
                if (raw != null) {
                    val scaled = scaleDownIfNeeded(raw, preset.maxImageDimension)
                    try {
                        val recompressed = JPEGFactory.createFromImage(doc, scaled, quality)
                        val newLength = recompressed.cosObject.length
                        val oldLength = xObj.cosObject.length
                        if (newLength > 0 && newLength < oldLength) {
                            resources.put(name, recompressed)
                        }
                    } finally {
                        if (scaled !== raw) scaled.recycle()
                        raw.recycle()
                    }
                }
            }
        }
    }

    suspend fun protect(
        input: File,
        userPassword: CharArray,
        ownerPassword: CharArray,
        permissions: PdfPermissions,
        outputFile: File,
    ): PdfEngineResult<PdfInfo> = withContext(Dispatchers.IO) {
        val userCopy = userPassword.copyOf()
        val ownerCopy = ownerPassword.copyOf()
        try {
            if (userCopy.isEmpty()) {
                return@withContext PdfEngineResult.Failure(PdfEngineError.InvalidPageRange("Password cannot be empty."))
            }
            val effectiveOwner = if (ownerCopy.isEmpty()) userCopy else ownerCopy
            runEngineCall {
                loadDocument(input).use { doc ->
                    if (doc.isEncrypted) return@runEngineCall PdfEngineResult.Failure(PdfEngineError.PasswordRequired)
                    if (doc.numberOfPages == 0) return@runEngineCall PdfEngineResult.Failure(PdfEngineError.ZeroPages)
                    val access = AccessPermission().apply {
                        setCanPrint(permissions.allowPrinting)
                        setCanExtractContent(permissions.allowCopyContent)
                        setCanModify(permissions.allowModifying)
                        setCanAssembleDocument(permissions.allowModifying)
                        setCanModifyAnnotations(permissions.allowModifying)
                        setCanFillInForm(permissions.allowModifying)
                        setCanExtractForAccessibility(true)
                    }
                    val policy = StandardProtectionPolicy(String(effectiveOwner), String(userCopy), access).apply {
                        encryptionKeyLength = 256
                        setPermissions(access)
                    }
                    doc.protect(policy)
                    AtomicFileOutput.write(outputFile) { temp ->
                        doc.save(temp)
                    }
                    PdfEngineResult.Success(
                        PdfInfo(
                            file = outputFile,
                            pageCount = doc.numberOfPages,
                            sizeBytes = outputFile.length(),
                            isEncrypted = true,
                        ),
                    )
                }
            }
        } finally {
            userCopy.fill('\u0000')
            ownerCopy.fill('\u0000')
        }
    }

    suspend fun unlock(
        input: File,
        password: CharArray,
        outputFile: File,
    ): PdfEngineResult<PdfInfo> = withContext(Dispatchers.IO) {
        val pwdCopy = password.copyOf()
        try {
            runEngineCall(hasPassword = pwdCopy.isNotEmpty()) {
                loadDocument(input, pwdCopy).use { doc ->
                    doc.isAllSecurityToBeRemoved = true
                    AtomicFileOutput.write(outputFile) { temp ->
                        doc.save(temp)
                    }
                    PdfEngineResult.Success(
                        PdfInfo(
                            file = outputFile,
                            pageCount = doc.numberOfPages,
                            sizeBytes = outputFile.length(),
                            isEncrypted = false,
                        ),
                    )
                }
            }
        } finally {
            pwdCopy.fill('\u0000')
        }
    }

    suspend fun decryptToTemp(input: File, password: CharArray): PdfEngineResult<File> = withContext(Dispatchers.IO) {
        val temp = File.createTempFile("rouge_unlocked_", ".pdf", scratchDir)
        when (val res = unlock(input, password, temp)) {
            is PdfEngineResult.Success -> PdfEngineResult.Success(temp)

            is PdfEngineResult.Failure -> {
                temp.delete()
                res
            }
        }
    }

    suspend fun addWatermark(
        input: File,
        config: WatermarkConfig,
        outputFile: File,
        onProgress: (ProgressUpdate) -> Unit = {},
    ): PdfEngineResult<PdfInfo> = withContext(Dispatchers.IO) {
        runEngineCall {
            loadDocument(input).use { doc ->
                if (doc.isEncrypted) return@runEngineCall PdfEngineResult.Failure(PdfEngineError.PasswordRequired)
                val pageCount = doc.numberOfPages
                if (pageCount == 0) return@runEngineCall PdfEngineResult.Failure(PdfEngineError.ZeroPages)

                val imageObject = if (config is WatermarkConfig.Image) {
                    val bmp = decodeOrientedBitmap(config.imageFile, 1200)
                        ?: return@runEngineCall PdfEngineResult.Failure(PdfEngineError.CorruptFile)
                    try {
                        LosslessFactory.createFromImage(doc, bmp)
                    } finally {
                        bmp.recycle()
                    }
                } else {
                    null
                }

                val graphicsState = PDExtendedGraphicsState().apply {
                    nonStrokingAlphaConstant = config.opacity.coerceIn(0.05f, 1f)
                }

                for (i in 0 until pageCount) {
                    currentCoroutineContext().ensureActive()
                    val page = doc.getPage(i)
                    val box = page.mediaBox
                    PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { stream ->
                        stream.setGraphicsStateParameters(graphicsState)
                        when (config) {
                            is WatermarkConfig.Text -> drawTextWatermark(stream, box, config)

                            is WatermarkConfig.Image -> {
                                if (imageObject != null) {
                                    drawImageWatermark(stream, box, imageObject, config)
                                }
                            }
                        }
                    }
                    onProgress(ProgressUpdate(i + 1, pageCount))
                }
                AtomicFileOutput.write(outputFile) { temp -> doc.save(temp) }
                PdfEngineResult.Success(PdfInfo(outputFile, pageCount, outputFile.length(), false))
            }
        }
    }

    private fun drawTextWatermark(stream: PDPageContentStream, box: PDRectangle, config: WatermarkConfig.Text) {
        val font = PDType1Font.HELVETICA_BOLD
        val size = config.fontSize.coerceIn(12f, 120f)
        val textWidth = font.getStringWidth(config.text) / 1000f * size
        stream.beginText()
        stream.setFont(font, size)
        stream.setNonStrokingColor(163, 22, 33)
        if (config.position == WatermarkPosition.DIAGONAL) {
            val angle = atan2(box.height.toDouble(), box.width.toDouble())
            val matrix = PdfMatrix.getRotateInstance(angle, box.width / 2f, box.height / 2f)
            matrix.translate(-textWidth / 2f, -size / 3f)
            stream.setTextMatrix(matrix)
        } else {
            stream.newLineAtOffset((box.width - textWidth) / 2f, box.height / 2f)
        }
        stream.showText(config.text)
        stream.endText()
    }

    private fun drawImageWatermark(
        stream: PDPageContentStream,
        box: PDRectangle,
        image: PDImageXObject,
        config: WatermarkConfig.Image,
    ) {
        val targetW = box.width * config.scaleFraction.coerceIn(0.1f, 0.9f)
        val targetH = targetW * (image.height.toFloat() / max(1, image.width))
        val x = (box.width - targetW) / 2f
        val y = (box.height - targetH) / 2f
        stream.drawImage(image, x, y, targetW, targetH)
    }

    suspend fun addPageNumbers(
        input: File,
        config: PageNumberConfig,
        outputFile: File,
        onProgress: (ProgressUpdate) -> Unit = {},
    ): PdfEngineResult<PdfInfo> = withContext(Dispatchers.IO) {
        runEngineCall {
            loadDocument(input).use { doc ->
                if (doc.isEncrypted) return@runEngineCall PdfEngineResult.Failure(PdfEngineError.PasswordRequired)
                val pageCount = doc.numberOfPages
                if (pageCount == 0) return@runEngineCall PdfEngineResult.Failure(PdfEngineError.ZeroPages)
                val font = PDType1Font.HELVETICA
                val size = config.fontSize.coerceIn(8f, 24f)
                val lastNumber = config.startNumber + pageCount - 1
                for (i in 0 until pageCount) {
                    currentCoroutineContext().ensureActive()
                    val page = doc.getPage(i)
                    val box = page.mediaBox
                    val current = config.startNumber + i
                    val label = when (config.format) {
                        PageNumberFormat.NUMBER_ONLY -> "$current"
                        PageNumberFormat.NUMBER_OF_TOTAL -> "$current / $lastNumber"
                        PageNumberFormat.PAGE_PREFIX -> "Page $current"
                    }
                    val textW = font.getStringWidth(label) / 1000f * size
                    val margin = 24f
                    val (x, y) = when (config.position) {
                        PageNumberPosition.BOTTOM_CENTER -> ((box.width - textW) / 2f) to margin
                        PageNumberPosition.BOTTOM_RIGHT -> (box.width - textW - margin) to margin
                        PageNumberPosition.TOP_RIGHT -> (box.width - textW - margin) to (box.height - margin - size)
                    }
                    PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { stream ->
                        stream.beginText()
                        stream.setFont(font, size)
                        stream.setNonStrokingColor(40, 36, 34)
                        stream.newLineAtOffset(x, y)
                        stream.showText(label)
                        stream.endText()
                    }
                    onProgress(ProgressUpdate(i + 1, pageCount))
                }
                AtomicFileOutput.write(outputFile) { temp -> doc.save(temp) }
                PdfEngineResult.Success(PdfInfo(outputFile, pageCount, outputFile.length(), false))
            }
        }
    }

    suspend fun applyVisualSignature(
        input: File,
        config: SignatureConfig,
        outputFile: File,
    ): PdfEngineResult<PdfInfo> = withContext(Dispatchers.IO) {
        runEngineCall {
            loadDocument(input).use { doc ->
                if (doc.isEncrypted) return@runEngineCall PdfEngineResult.Failure(PdfEngineError.PasswordRequired)
                val pageCount = doc.numberOfPages
                if (pageCount == 0) return@runEngineCall PdfEngineResult.Failure(PdfEngineError.ZeroPages)
                if (config.pageIndex !in 0 until pageCount) {
                    return@runEngineCall PdfEngineResult.Failure(PdfEngineError.InvalidPageRange("Invalid signature page."))
                }
                val bmp = decodeOrientedBitmap(config.signatureImageFile, 1200)
                    ?: return@runEngineCall PdfEngineResult.Failure(PdfEngineError.CorruptFile)
                try {
                    val sigImage = LosslessFactory.createFromImage(doc, bmp)
                    val page = doc.getPage(config.pageIndex)
                    val box = page.mediaBox
                    val drawW = (box.width * config.normalizedWidth.coerceIn(0.08f, 0.8f))
                    val drawH = drawW * (bmp.height.toFloat() / max(1, bmp.width))
                    val x = (box.width * config.normalizedX.coerceIn(0f, 1f)).coerceIn(0f, max(0f, box.width - drawW))
                    val topY = box.height * config.normalizedY.coerceIn(0f, 1f)
                    val pdfY = (box.height - topY - drawH).coerceIn(0f, max(0f, box.height - drawH))
                    PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { stream ->
                        stream.drawImage(sigImage, x, pdfY, drawW, drawH)
                    }
                    AtomicFileOutput.write(outputFile) { temp -> doc.save(temp) }
                    PdfEngineResult.Success(PdfInfo(outputFile, pageCount, outputFile.length(), false))
                } finally {
                    bmp.recycle()
                }
            }
        }
    }

    suspend fun extractText(
        input: File,
        outputFile: File,
    ): PdfEngineResult<TextExtractionResult> = withContext(Dispatchers.IO) {
        runEngineCall {
            loadDocument(input).use { doc ->
                if (doc.isEncrypted) return@runEngineCall PdfEngineResult.Failure(PdfEngineError.PasswordRequired)
                if (doc.numberOfPages == 0) return@runEngineCall PdfEngineResult.Failure(PdfEngineError.ZeroPages)
                val stripper = PDFTextStripper()
                val text = stripper.getText(doc).orEmpty()
                val trimmed = text.trim()
                val hasText = trimmed.isNotEmpty()
                AtomicFileOutput.write(outputFile) { temp ->
                    temp.writeText(if (hasText) text else " ", Charsets.UTF_8)
                }
                PdfEngineResult.Success(
                    TextExtractionResult(
                        outputFile = outputFile,
                        characterCount = trimmed.length,
                        hasSelectableText = hasText,
                        previewText = trimmed.take(2000),
                    ),
                )
            }
        }
    }

    suspend fun editMetadata(
        input: File,
        metadata: PdfMetadata,
        outputFile: File,
    ): PdfEngineResult<PdfInfo> = withContext(Dispatchers.IO) {
        runEngineCall {
            loadDocument(input).use { doc ->
                if (doc.isEncrypted) return@runEngineCall PdfEngineResult.Failure(PdfEngineError.PasswordRequired)
                if (doc.numberOfPages == 0) return@runEngineCall PdfEngineResult.Failure(PdfEngineError.ZeroPages)
                doc.documentInformation.apply {
                    title = metadata.title.ifBlank { null }
                    author = metadata.author.ifBlank { null }
                    subject = metadata.subject.ifBlank { null }
                    keywords = metadata.keywords.ifBlank { null }
                    creator = metadata.creator.ifBlank { null }
                }
                AtomicFileOutput.write(outputFile) { temp -> doc.save(temp) }
                PdfEngineResult.Success(
                    PdfInfo(
                        file = outputFile,
                        pageCount = doc.numberOfPages,
                        sizeBytes = outputFile.length(),
                        isEncrypted = false,
                        metadata = metadata,
                    ),
                )
            }
        }
    }

    private fun decodeOrientedBitmap(file: File, maxDimension: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth / sample, bounds.outHeight / sample) > maxDimension) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
        val orientation = runCatching {
            ExifInterface(file.absolutePath).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return decoded
        }
        val rotated = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        if (rotated !== decoded) decoded.recycle()
        return rotated
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val maxSide = max(bitmap.width, bitmap.height)
        if (maxSide <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / maxSide.toFloat()
        val newW = max(1, (bitmap.width * ratio).roundToInt())
        val newH = max(1, (bitmap.height * ratio).roundToInt())
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    companion object {
        private val initialized = AtomicBoolean(false)

        fun distance(ax: Float, ay: Float, bx: Float, by: Float): Float = hypot((bx - ax).toDouble(), (by - ay).toDouble()).toFloat()
    }
}
