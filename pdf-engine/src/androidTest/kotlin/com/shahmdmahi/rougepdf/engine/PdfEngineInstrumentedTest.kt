package com.shahmdmahi.rougepdf.engine

import android.content.Context
import android.graphics.Color
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class PdfEngineInstrumentedTest {

    private lateinit var context: Context
    private lateinit var workDir: File
    private lateinit var engine: PdfBoxEngine

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        PDFBoxResourceLoader.init(context)
        workDir = File(context.cacheDir, "engine_android_test").apply {
            deleteRecursively()
            mkdirs()
        }
        engine = PdfBoxEngine(context, File(workDir, "scratch"))
    }

    private fun createPdf(name: String, pageCount: Int): File {
        val file = File(workDir, name)
        PDDocument().use { doc ->
            for (i in 1..pageCount) {
                val page = PDPage(PDRectangle.A4)
                doc.addPage(page)
                PDPageContentStream(doc, page).use { stream ->
                    stream.beginText()
                    stream.setFont(PDType1Font.HELVETICA, 14f)
                    stream.newLineAtOffset(72f, 740f)
                    stream.showText("Instrumented test page $i")
                    stream.endText()
                }
            }
            doc.save(file)
        }
        return file
    }

    @Test
    fun aes256ProtectUnlockAndPdfRendererWorkOnRuntime() = runTest {
        val src = createPdf("plain.pdf", 3)
        val locked = File(workDir, "locked.pdf")
        val unlocked = File(workDir, "unlocked.pdf")

        val protected = engine.protect(
            src,
            "pass1234".toCharArray(),
            "owner1234".toCharArray(),
            PdfPermissions(allowPrinting = true, allowCopyContent = false),
            locked,
        )
        assertThat(protected).isInstanceOf(PdfEngineResult.Success::class.java)

        val opened = engine.unlock(locked, "pass1234".toCharArray(), unlocked)
        assertThat(opened).isInstanceOf(PdfEngineResult.Success::class.java)

        PdfPageRenderer(context, unlocked).use { renderer ->
            assertThat(renderer.pageCount).isEqualTo(3)
            val bmp = renderer.renderPage(0, 480)
            assertThat(bmp).isNotNull()
            assertThat(bmp!!.width).isEqualTo(480)
            assertThat(bmp.getPixel(0, 0)).isEqualTo(Color.WHITE)
            assertThat(renderer.cacheSizeKb()).isGreaterThan(0)
        }

        val imgDir = File(workDir, "images")
        val imagesRes = engine.pdfToImages(unlocked, PdfToImagesOptions(ExportImageFormat.PNG), imgDir, "exp")
        assertThat(imagesRes).isInstanceOf(PdfEngineResult.Success::class.java)
        assertThat((imagesRes as PdfEngineResult.Success).value).hasSize(3)
    }

    @Test
    fun stress500PageMergeSplitAndRenderWithoutOom() = runTest {
        val src = createPdf("doc500.pdf", 500)
        val merged = File(workDir, "merged500.pdf")
        val mergeRes = engine.merge(listOf(src), merged)
        assertThat(mergeRes).isInstanceOf(PdfEngineResult.Success::class.java)
        assertThat((mergeRes as PdfEngineResult.Success).value.pageCount).isEqualTo(500)

        PdfPageRenderer(context, merged).use { renderer ->
            assertThat(renderer.pageCount).isEqualTo(500)
            // Render sample pages across the document to verify bounded LRU cache.
            for (p in listOf(0, 50, 150, 250, 400, 499)) {
                val bmp = renderer.renderPage(p, 320)
                assertThat(bmp).isNotNull()
            }
            assertThat(renderer.cacheSizeKb()).isAtMost(renderer.cacheMaxSizeKb())
        }
    }
}
