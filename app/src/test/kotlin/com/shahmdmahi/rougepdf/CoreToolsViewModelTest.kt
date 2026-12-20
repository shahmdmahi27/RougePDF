package com.shahmdmahi.rougepdf

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.shahmdmahi.rougepdf.data.AppSessionState
import com.shahmdmahi.rougepdf.data.SafFileRepository
import com.shahmdmahi.rougepdf.data.SettingsRepository
import com.shahmdmahi.rougepdf.engine.CompressionPreset
import com.shahmdmahi.rougepdf.engine.PdfBoxEngine
import com.shahmdmahi.rougepdf.engine.PdfEngineError
import com.shahmdmahi.rougepdf.ui.screens.CompressViewModel
import com.shahmdmahi.rougepdf.ui.screens.MergeViewModel
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class CoreToolsViewModelTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var context: Context
    private lateinit var engine: PdfBoxEngine
    private lateinit var saf: SafFileRepository
    private lateinit var session: AppSessionState
    private lateinit var settings: SettingsRepository

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        context = ApplicationProvider.getApplicationContext()
        PDFBoxResourceLoader.init(context)
        engine = PdfBoxEngine(context, tempFolder.newFolder("scratch"))
        saf = SafFileRepository(context)
        session = AppSessionState()
        settings = SettingsRepository(context)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createSimplePdf(name: String, pages: Int): File {
        val file = tempFolder.newFile(name)
        PDDocument().use { doc ->
            repeat(pages) { doc.addPage(PDPage()) }
            doc.save(file)
        }
        return file
    }

    @Test
    fun mergeRequiresAtLeastTwoInputs() = runTest {
        val vm = MergeViewModel(engine, saf, session, settings)
        vm.merge("Merge PDF") {}
        assertThat(vm.uiState.value.error).isEqualTo(PdfEngineError.EmptyInput)
    }

    @Test
    fun compressReportsNonShrunkOnMinimalTextPdf() = runTest {
        val file = createSimplePdf("tiny.pdf", 1)
        val vm = CompressViewModel(engine, saf, session, settings)
        vm.pickPdf(Uri.fromFile(file))
        advanceUntilIdle()
        vm.setPreset(CompressionPreset.LIGHT)
        var finished = false
        vm.compress("Compress") { finished = true }
        advanceUntilIdle()
        if (finished) {
            assertThat(session.lastResult.value?.didShrink).isFalse()
        } else {
            assertThat(vm.uiState.value.error).isNotNull()
        }
    }
}
