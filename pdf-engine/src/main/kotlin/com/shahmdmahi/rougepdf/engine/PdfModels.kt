package com.shahmdmahi.rougepdf.engine

import java.io.File

sealed interface PdfEngineError {
    data object CorruptFile : PdfEngineError
    data object PasswordRequired : PdfEngineError
    data object WrongPassword : PdfEngineError
    data object ZeroPages : PdfEngineError
    data object EmptyInput : PdfEngineError
    data class InvalidPageRange(val detail: String) : PdfEngineError
    data object InsufficientStorage : PdfEngineError
    data class IoFailure(val detail: String) : PdfEngineError
    data object Cancelled : PdfEngineError
}

sealed interface PdfEngineResult<out T> {
    data class Success<T>(val value: T) : PdfEngineResult<T>
    data class Failure(val error: PdfEngineError) : PdfEngineResult<Nothing>
}

data class PdfInfo(
    val file: File,
    val pageCount: Int,
    val sizeBytes: Long,
    val isEncrypted: Boolean,
    val metadata: PdfMetadata = PdfMetadata(),
)

data class PdfMetadata(
    val title: String = "",
    val author: String = "",
    val subject: String = "",
    val keywords: String = "",
    val creator: String = "",
)

sealed interface SplitMode {
    data class ByRanges(val expression: String) : SplitMode
    data class EveryNPages(val pagesPerSplit: Int) : SplitMode
    data class ExtractSelectedPages(val zeroBasedPageIndices: List<Int>) : SplitMode
}

data class PageSpec(
    val sourcePageIndex: Int,
    val rotationDegrees: Int = 0,
)

enum class PageSizePreset(val widthPoints: Float?, val heightPoints: Float?) {
    A4(595.28f, 841.89f),
    LETTER(612f, 792f),
    FIT_IMAGE(null, null),
}

enum class MarginPreset(val points: Float) {
    NONE(0f),
    SMALL(18f),
    MEDIUM(36f),
}

enum class PageOrientation {
    AUTO,
    PORTRAIT,
    LANDSCAPE,
}

enum class ImageFitMode {
    FIT,
    FILL,
    CENTER,
}

data class ImageToPdfOptions(
    val pageSize: PageSizePreset = PageSizePreset.A4,
    val margin: MarginPreset = MarginPreset.SMALL,
    val orientation: PageOrientation = PageOrientation.AUTO,
    val fitMode: ImageFitMode = ImageFitMode.FIT,
)

enum class ExportImageFormat(val extension: String) {
    PNG("png"),
    JPEG("jpg"),
}

data class PdfToImagesOptions(
    val format: ExportImageFormat = ExportImageFormat.PNG,
    val jpegQuality: Int = 90,
    val pageExpression: String = "",
    val renderDpi: Int = 150,
)

enum class CompressionPreset(val jpegQuality: Int, val maxImageDimension: Int, val stripMetadata: Boolean) {
    LIGHT(jpegQuality = 85, maxImageDimension = 2000, stripMetadata = false),
    BALANCED(jpegQuality = 65, maxImageDimension = 1400, stripMetadata = false),
    STRONG(jpegQuality = 45, maxImageDimension = 1000, stripMetadata = true),
}

data class CompressionResult(
    val outputFile: File?,
    val beforeBytes: Long,
    val afterBytes: Long,
    val pageCount: Int,
    val didShrink: Boolean,
)

data class PdfPermissions(
    val allowPrinting: Boolean = true,
    val allowCopyContent: Boolean = false,
    val allowModifying: Boolean = false,
)

enum class WatermarkPosition {
    DIAGONAL,
    CENTER,
}

sealed interface WatermarkConfig {
    val opacity: Float

    data class Text(
        val text: String,
        val fontSize: Float = 42f,
        override val opacity: Float = 0.25f,
        val position: WatermarkPosition = WatermarkPosition.DIAGONAL,
    ) : WatermarkConfig

    data class Image(
        val imageFile: File,
        val scaleFraction: Float = 0.35f,
        override val opacity: Float = 0.25f,
        val position: WatermarkPosition = WatermarkPosition.CENTER,
    ) : WatermarkConfig
}

enum class PageNumberPosition {
    BOTTOM_CENTER,
    BOTTOM_RIGHT,
    TOP_RIGHT,
}

enum class PageNumberFormat {
    NUMBER_ONLY,
    NUMBER_OF_TOTAL,
    PAGE_PREFIX,
}

data class PageNumberConfig(
    val position: PageNumberPosition = PageNumberPosition.BOTTOM_CENTER,
    val format: PageNumberFormat = PageNumberFormat.NUMBER_OF_TOTAL,
    val startNumber: Int = 1,
    val fontSize: Float = 10f,
)

data class SignatureConfig(
    val signatureImageFile: File,
    val pageIndex: Int,
    val normalizedX: Float,
    val normalizedY: Float,
    val normalizedWidth: Float,
)

data class TextExtractionResult(
    val outputFile: File,
    val characterCount: Int,
    val hasSelectableText: Boolean,
    val previewText: String,
)

enum class ScanFilter {
    ORIGINAL,
    DOCUMENT,
    GRAYSCALE,
    BLACK_AND_WHITE,
}

data class NormalizedPoint(
    val x: Float,
    val y: Float,
)

data class FourCorners(
    val topLeft: NormalizedPoint = NormalizedPoint(0.05f, 0.05f),
    val topRight: NormalizedPoint = NormalizedPoint(0.95f, 0.05f),
    val bottomRight: NormalizedPoint = NormalizedPoint(0.95f, 0.95f),
    val bottomLeft: NormalizedPoint = NormalizedPoint(0.05f, 0.95f),
)

data class ProgressUpdate(
    val completed: Int,
    val total: Int,
) {
    val fraction: Float
        get() = if (total <= 0) 0f else (completed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
}
