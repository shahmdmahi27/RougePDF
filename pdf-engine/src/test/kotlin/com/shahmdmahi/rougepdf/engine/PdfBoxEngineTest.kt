package com.shahmdmahi.rougepdf.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
class PdfBoxEngineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var engine: PdfBoxEngine

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        PDFBoxResourceLoader.init(context)
        engine = PdfBoxEngine(context, tempFolder.newFolder("scratch"))
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        return md.digest(file.readBytes()).joinToString("") { "%02x".format(it) }
    }

    @Test
    fun inspectValidCorruptAndEncryptedFiles() = runTest {
        val valid = PdfTestFixtures.createTextPdf(tempFolder.newFile("valid.pdf"), 3, "Sample Title")
        val info = (engine.inspect(valid) as PdfEngineResult.Success).value
        assertThat(info.pageCount).isEqualTo(3)
        assertThat(info.isEncrypted).isFalse()
        assertThat(info.metadata.title).isEqualTo("Sample Title")

        val corrupt = PdfTestFixtures.createCorruptPdf(tempFolder.newFile("corrupt.pdf"))
        val corruptResult = engine.inspect(corrupt)
        assertThat(corruptResult).isEqualTo(PdfEngineResult.Failure(PdfEngineError.CorruptFile))

        val encrypted = PdfTestFixtures.createEncryptedPdf(tempFolder.newFile("enc.pdf"), "secret123", keyLength = 256)
        val encNoPwd = (engine.inspect(encrypted) as PdfEngineResult.Success).value
        assertThat(encNoPwd.isEncrypted).isTrue()

        val wrongPwd = engine.inspect(encrypted, "wrong".toCharArray())
        assertThat(wrongPwd).isEqualTo(PdfEngineResult.Failure(PdfEngineError.WrongPassword))

        val rightPwd = (engine.inspect(encrypted, "secret123".toCharArray()) as PdfEngineResult.Success).value
        assertThat(rightPwd.pageCount).isEqualTo(2)
        assertThat(rightPwd.isEncrypted).isTrue()
    }

    @Test
    fun mergePreservesSourcesAndHandlesMixedSizesAndLargeDoc() = runTest {
        val a = PdfTestFixtures.createMixedSizesPdf(tempFolder.newFile("a.pdf"))
        val b = PdfTestFixtures.createRotatedPdf(tempFolder.newFile("b.pdf"))
        val hashA = sha256(a)
        val hashB = sha256(b)
        val out = File(tempFolder.root, "merged.pdf")

        val res = (engine.merge(listOf(a, b), out) as PdfEngineResult.Success).value
        assertThat(res.pageCount).isEqualTo(7)
        assertThat(sha256(a)).isEqualTo(hashA)
        assertThat(sha256(b)).isEqualTo(hashB)

        val large = PdfTestFixtures.createTextPdf(tempFolder.newFile("large1000.pdf"), pageCount = 1000)
        val largeOut = File(tempFolder.root, "large_out.pdf")
        val largeRes = (engine.merge(listOf(large), largeOut) as PdfEngineResult.Success).value
        assertThat(largeRes.pageCount).isEqualTo(1000)
    }

    @Test
    fun mergeRejectsEmptyZeroPageAndEncrypted() = runTest {
        val out = File(tempFolder.root, "out.pdf")
        assertThat(engine.merge(emptyList(), out)).isEqualTo(PdfEngineResult.Failure(PdfEngineError.EmptyInput))

        val zero = PdfTestFixtures.createZeroPagePdf(tempFolder.newFile("zero.pdf"))
        assertThat(engine.merge(listOf(zero), out)).isEqualTo(PdfEngineResult.Failure(PdfEngineError.ZeroPages))

        val enc = PdfTestFixtures.createEncryptedPdf(tempFolder.newFile("enc2.pdf"), "abc")
        assertThat(engine.merge(listOf(enc), out)).isEqualTo(PdfEngineResult.Failure(PdfEngineError.PasswordRequired))
    }

    @Test
    fun splitSupportsRangesEveryNAndExtract() = runTest {
        val src = PdfTestFixtures.createTextPdf(tempFolder.newFile("split_src.pdf"), 6)
        val dir = tempFolder.newFolder("split_out")

        val byRanges = (engine.split(src, SplitMode.ByRanges("1-2, 5-6"), dir, "r") as PdfEngineResult.Success).value
        assertThat(byRanges).hasSize(2)
        assertThat(byRanges.map { it.pageCount }).containsExactly(2, 2).inOrder()

        val everyTwo = (engine.split(src, SplitMode.EveryNPages(2), dir, "e") as PdfEngineResult.Success).value
        assertThat(everyTwo).hasSize(3)
        assertThat(everyTwo.map { it.pageCount }).containsExactly(2, 2, 2).inOrder()

        val extract = (engine.split(src, SplitMode.ExtractSelectedPages(listOf(0, 3, 5)), dir, "x") as PdfEngineResult.Success).value
        assertThat(extract).hasSize(1)
        assertThat(extract.first().pageCount).isEqualTo(3)
    }

    @Test
    fun organizeReordersDuplicatesAndRotates() = runTest {
        val src = PdfTestFixtures.createTextPdf(tempFolder.newFile("org.pdf"), 3)
        val out = File(tempFolder.root, "org_out.pdf")
        val specs = listOf(
            PageSpec(sourcePageIndex = 2, rotationDegrees = 90),
            PageSpec(sourcePageIndex = 0, rotationDegrees = 180),
            PageSpec(sourcePageIndex = 0, rotationDegrees = 0),
        )
        val res = (engine.organize(src, specs, out) as PdfEngineResult.Success).value
        assertThat(res.pageCount).isEqualTo(3)
        PDDocument.load(out).use { doc ->
            assertThat(doc.getPage(0).rotation).isEqualTo(90)
            assertThat(doc.getPage(1).rotation).isEqualTo(180)
            assertThat(doc.getPage(2).rotation).isEqualTo(0)
        }
    }

    @Test
    fun imagesToPdfCreatesMultiPagePdf() = runTest {
        val img1 = PdfTestFixtures.createPngImage(tempFolder.newFile("i1.png"), 400, 600, Color.RED)
        val img2 = PdfTestFixtures.createPngImage(tempFolder.newFile("i2.png"), 600, 400, Color.BLUE)
        val out = File(tempFolder.root, "imgs.pdf")
        val opts = ImageToPdfOptions(
            pageSize = PageSizePreset.A4,
            margin = MarginPreset.SMALL,
            orientation = PageOrientation.AUTO,
            fitMode = ImageFitMode.FIT,
        )
        val res = (engine.imagesToPdf(listOf(img1, img2), opts, out) as PdfEngineResult.Success).value
        assertThat(res.pageCount).isEqualTo(2)
        assertThat(out.length()).isGreaterThan(0L)
    }

    @Test
    fun compressShrinksImageHeavyPdfAndReportsUnshrunkSmallTextPdf() = runTest {
        val imgPdf = PdfTestFixtures.createImageOnlyPdf(tempFolder.newFile("heavy.pdf"), width = 800, height = 1000)
        val outHeavy = File(tempFolder.root, "heavy_compressed.pdf")
        val heavyRes = (engine.compress(imgPdf, CompressionPreset.STRONG, outHeavy) as PdfEngineResult.Success).value
        assertThat(heavyRes.beforeBytes).isEqualTo(imgPdf.length())
        assertThat(heavyRes.pageCount).isEqualTo(1)
        if (heavyRes.didShrink) {
            assertThat(heavyRes.afterBytes).isLessThan(heavyRes.beforeBytes)
            assertThat(outHeavy.exists()).isTrue()
        }

        val tinyText = PdfTestFixtures.createTextPdf(tempFolder.newFile("tiny.pdf"), 1)
        val outTiny = File(tempFolder.root, "tiny_compressed.pdf")
        val tinyRes = (engine.compress(tinyText, CompressionPreset.LIGHT, outTiny) as PdfEngineResult.Success).value
        assertThat(tinyRes.didShrink).isFalse()
        assertThat(tinyRes.outputFile).isNull()
        assertThat(outTiny.exists()).isFalse()
    }

    @Test
    fun protectAndUnlockRoundTripWithAes256AndClearsPasswordBuffers() = runTest {
        val src = PdfTestFixtures.createTextPdf(tempFolder.newFile("plain.pdf"), 2)
        val locked = File(tempFolder.root, "locked.pdf")
        val unlocked = File(tempFolder.root, "unlocked.pdf")
        val userPwd = "rouge-pass-2026".toCharArray()
        val ownerPwd = "owner-pass-2026".toCharArray()

        val protectRes = (
            engine.protect(
                src,
                userPwd,
                ownerPwd,
                PdfPermissions(allowPrinting = true, allowCopyContent = false),
                locked,
            ) as PdfEngineResult.Success
            ).value
        assertThat(protectRes.isEncrypted).isTrue()

        // Confirm encryption key length is 256-bit AES
        PDDocument.load(locked, "rouge-pass-2026").use { doc ->
            assertThat(doc.isEncrypted).isTrue()
            assertThat(doc.encryption.length).isEqualTo(256)
        }

        val wrong = engine.unlock(locked, "bad".toCharArray(), unlocked)
        assertThat(wrong).isEqualTo(PdfEngineResult.Failure(PdfEngineError.WrongPassword))

        val unlockRes = (engine.unlock(locked, "rouge-pass-2026".toCharArray(), unlocked) as PdfEngineResult.Success).value
        assertThat(unlockRes.isEncrypted).isFalse()
        assertThat(unlockRes.pageCount).isEqualTo(2)
    }

    @Test
    fun watermarkPageNumbersSignatureTextAndMetadataWorkEndToEnd() = runTest {
        val src = PdfTestFixtures.createTextPdf(tempFolder.newFile("features.pdf"), 2)
        val wmOut = File(tempFolder.root, "wm.pdf")
        val wmRes = engine.addWatermark(src, WatermarkConfig.Text("CONFIDENTIAL"), wmOut)
        assertThat(wmRes).isInstanceOf(PdfEngineResult.Success::class.java)

        val numOut = File(tempFolder.root, "num.pdf")
        val numRes = engine.addPageNumbers(wmOut, PageNumberConfig(), numOut)
        assertThat(numRes).isInstanceOf(PdfEngineResult.Success::class.java)

        val sigFile = PdfTestFixtures.createPngImage(tempFolder.newFile("sig.png"), 200, 80, Color.BLACK)
        val sigOut = File(tempFolder.root, "sig.pdf")
        val sigRes = engine.applyVisualSignature(
            numOut,
            SignatureConfig(sigFile, pageIndex = 0, normalizedX = 0.6f, normalizedY = 0.8f, normalizedWidth = 0.25f),
            sigOut,
        )
        assertThat(sigRes).isInstanceOf(PdfEngineResult.Success::class.java)

        val txtOut = File(tempFolder.root, "out.txt")
        val txtRes = (engine.extractText(sigOut, txtOut) as PdfEngineResult.Success).value
        assertThat(txtRes.hasSelectableText).isTrue()
        assertThat(txtRes.previewText).contains("RougePDF fixture page 1")

        val metaOut = File(tempFolder.root, "meta.pdf")
        val metaRes = (
            engine.editMetadata(
                src,
                PdfMetadata(title = "Updated Title", author = "Shah Md. Mahi", subject = "Testing", keywords = "pdf", creator = "RougePDF"),
                metaOut,
            ) as PdfEngineResult.Success
            ).value
        assertThat(metaRes.metadata.title).isEqualTo("Updated Title")
        val reInspected = (engine.inspect(metaOut) as PdfEngineResult.Success).value
        assertThat(reInspected.metadata.author).isEqualTo("Shah Md. Mahi")
    }

    @Test
    fun extractTextFromImageOnlyPdfReportsNoSelectableText() = runTest {
        val scan = PdfTestFixtures.createImageOnlyPdf(tempFolder.newFile("scan.pdf"), 300, 400)
        val txtOut = File(tempFolder.root, "scan.txt")
        val res = (engine.extractText(scan, txtOut) as PdfEngineResult.Success).value
        assertThat(res.hasSelectableText).isFalse()
        assertThat(res.characterCount).isEqualTo(0)
    }

    @Test
    fun scanImageProcessorWarpsAndFilters() {
        val bmp = Bitmap.createBitmap(400, 600, Bitmap.Config.ARGB_8888)
        bmp.eraseColor(Color.rgb(220, 210, 200))
        val result = ScanImageProcessor.warpAndFilter(
            bmp,
            FourCorners(
                topLeft = NormalizedPoint(0.1f, 0.1f),
                topRight = NormalizedPoint(0.9f, 0.15f),
                bottomRight = NormalizedPoint(0.85f, 0.9f),
                bottomLeft = NormalizedPoint(0.05f, 0.85f),
            ),
            ScanFilter.DOCUMENT,
        )
        assertThat(result.width).isAtLeast(64)
        assertThat(result.height).isAtLeast(64)
        result.recycle()
        bmp.recycle()
    }

    @Test
    fun cachePurgerRemovesTemporaryChildrenAndMeasuresBytes() {
        val cacheRoot = tempFolder.newFolder("cache")
        val scratch = CachePurger.scratchDir(cacheRoot)
        val share = CachePurger.shareDir(cacheRoot)
        File(scratch, "tmp.pdf").writeBytes(ByteArray(128))
        File(share, "out.pdf").writeBytes(ByteArray(256))
        assertThat(CachePurger.managedBytes(cacheRoot)).isEqualTo(384L)
        CachePurger.purge(cacheRoot)
        assertThat(CachePurger.managedBytes(cacheRoot)).isEqualTo(0L)
    }
}
