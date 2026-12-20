package com.shahmdmahi.rougepdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import com.shahmdmahi.rougepdf.billing.Entitlement
import com.shahmdmahi.rougepdf.data.AppSessionState
import com.shahmdmahi.rougepdf.data.AppSettings
import com.shahmdmahi.rougepdf.data.RecentFileEntity
import com.shahmdmahi.rougepdf.data.SafFileRepository
import com.shahmdmahi.rougepdf.data.SettingsRepository
import com.shahmdmahi.rougepdf.engine.CompressionPreset
import com.shahmdmahi.rougepdf.engine.PdfBoxEngine
import com.shahmdmahi.rougepdf.ui.screens.CompressScreen
import com.shahmdmahi.rougepdf.ui.screens.CompressViewModel
import com.shahmdmahi.rougepdf.ui.screens.HomeScreen
import com.shahmdmahi.rougepdf.ui.screens.MergeScreen
import com.shahmdmahi.rougepdf.ui.screens.MergeViewModel
import com.shahmdmahi.rougepdf.ui.screens.ProtectScreen
import com.shahmdmahi.rougepdf.ui.screens.ProtectUnlockViewModel
import com.shahmdmahi.rougepdf.ui.screens.SettingsScreen
import com.shahmdmahi.rougepdf.ui.screens.SplitScreen
import com.shahmdmahi.rougepdf.ui.screens.SplitViewModel
import com.shahmdmahi.rougepdf.ui.theme.RougePdfTheme
import com.shahmdmahi.rougepdf.ui.theme.ThemeMode
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35])
class UiScreenshotAndAccessibilityTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var context: Context
    private lateinit var engine: PdfBoxEngine
    private lateinit var saf: SafFileRepository
    private lateinit var session: AppSessionState
    private lateinit var settings: SettingsRepository
    private lateinit var mergeVm: MergeViewModel
    private lateinit var splitVm: SplitViewModel
    private lateinit var compressVm: CompressViewModel
    private lateinit var protectVm: ProtectUnlockViewModel
    private lateinit var recents: List<RecentFileEntity>

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        PDFBoxResourceLoader.init(context)
        engine = PdfBoxEngine(context, tempFolder.newFolder("scratch"))
        saf = SafFileRepository(context)
        session = AppSessionState()
        settings = SettingsRepository(context)
        mergeVm = MergeViewModel(engine, saf, session, settings)
        splitVm = SplitViewModel(context, engine, saf, session, settings)
        compressVm = CompressViewModel(engine, saf, session, settings)
        protectVm = ProtectUnlockViewModel(engine, saf, session, settings)

        val notesPdf = createSamplePdf("Quarterly_Notes_2026.pdf", 4)
        val appendixPdf = createSamplePdf("Appendix_Budget.pdf", 3)
        val handbookPdf = createSamplePdf("Field_Handbook.pdf", 12)
        val schedulePdf = createSamplePdf("Project_Schedule.pdf", 6)

        recents = listOf(
            RecentFileEntity(
                uriString = Uri.fromFile(notesPdf).toString(),
                displayName = notesPdf.name,
                sizeBytes = notesPdf.length(),
                pageCount = 4,
                isEncrypted = false,
                lastOpenedEpochMs = 1_766_200_000_000L,
            ),
            RecentFileEntity(
                uriString = Uri.fromFile(handbookPdf).toString(),
                displayName = handbookPdf.name,
                sizeBytes = handbookPdf.length(),
                pageCount = 12,
                isEncrypted = false,
                lastOpenedEpochMs = 1_766_190_000_000L,
            ),
            RecentFileEntity(
                uriString = Uri.fromFile(schedulePdf).toString(),
                displayName = schedulePdf.name,
                sizeBytes = schedulePdf.length(),
                pageCount = 6,
                isEncrypted = true,
                lastOpenedEpochMs = 1_766_180_000_000L,
            ),
        )

        mergeVm.addUris(listOf(Uri.fromFile(notesPdf), Uri.fromFile(appendixPdf)))
        splitVm.pickPdf(Uri.fromFile(handbookPdf))
        compressVm.pickPdf(Uri.fromFile(handbookPdf))
        protectVm.pickPdf(Uri.fromFile(schedulePdf))

        waitUntil {
            mergeVm.uiState.value.items.size == 2 &&
                splitVm.uiState.value.pageCount == 12 &&
                compressVm.uiState.value.pageCount == 12 &&
                protectVm.uiState.value.displayName.isNotBlank()
        }
        splitVm.setRangeExpression("1-4, 7-10")
        compressVm.setPreset(CompressionPreset.BALANCED)
    }

    private fun createSamplePdf(name: String, pageCount: Int): File {
        val file = tempFolder.newFile(name)
        PDDocument().use { doc ->
            for (i in 1..pageCount) {
                val page = PDPage(PDRectangle.A4)
                doc.addPage(page)
                PDPageContentStream(doc, page).use { stream ->
                    stream.beginText()
                    stream.setFont(PDType1Font.HELVETICA, 14f)
                    stream.newLineAtOffset(72f, 740f)
                    stream.showText("RougePDF sample document: $name - Page $i")
                    stream.endText()
                }
            }
            doc.save(file)
        }
        return file
    }

    private fun waitUntil(timeoutMs: Long = 8000L, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            Shadows.shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return
            Thread.sleep(50L)
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertThat(condition()).isTrue()
    }

    private fun renderSuite(outputDir: File, isTablet: Boolean) {
        outputDir.mkdirs()
        var activeScreen by mutableIntStateOf(0)

        composeRule.setContent {
            val themeMode = if (activeScreen == 5) ThemeMode.DARK else ThemeMode.LIGHT
            RougePdfTheme(themeMode = themeMode, dynamicColor = false) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    when (activeScreen) {
                        0 -> NavigationSuiteScaffold(
                            navigationSuiteItems = {
                                item(
                                    selected = true,
                                    onClick = {},
                                    icon = { Icon(Icons.Default.GridView, contentDescription = null) },
                                    label = { Text(stringResource(R.string.nav_home)) },
                                )
                                item(
                                    selected = false,
                                    onClick = {},
                                    icon = { Icon(Icons.Default.History, contentDescription = null) },
                                    label = { Text(stringResource(R.string.nav_recents)) },
                                )
                                item(
                                    selected = false,
                                    onClick = {},
                                    icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                    label = { Text(stringResource(R.string.nav_settings)) },
                                )
                            },
                        ) {
                            HomeScreen(
                                recents = recents,
                                entitlement = Entitlement.AdFree,
                                product = null,
                                adUnitId = "",
                                canShowAds = false,
                                onOpenTool = {},
                                onOpenRecent = {},
                                onSeeAllRecents = {},
                                onBuyRemoveAds = {},
                            )
                        }

                        1 -> MergeScreen(onBack = {}, onResultReady = {}, viewModel = mergeVm)

                        2 -> SplitScreen(onBack = {}, onResultReady = {}, viewModel = splitVm)

                        3 -> CompressScreen(onBack = {}, onResultReady = {}, viewModel = compressVm)

                        4 -> ProtectScreen(onBack = {}, onResultReady = {}, viewModel = protectVm)

                        else -> SettingsScreen(
                            settings = AppSettings(themeMode = ThemeMode.DARK, dynamicColor = false),
                            cacheBytes = 128_000L,
                            privacyOptionsRequired = true,
                            entitlement = Entitlement.AdFree,
                            product = null,
                            billingMessage = null,
                            onThemeChange = {},
                            onDynamicColorChange = {},
                            onDefaultPageSizeChange = {},
                            onClearCache = {},
                            onOpenPrivacyOptions = {},
                            onBuyRemoveAds = {},
                            onRestorePurchase = {},
                            onOpenLicenses = {},
                            onOpenPrivacyPolicy = {},
                            onOpenAdInspector = {},
                            onDebugEeaConsentChange = {},
                        )
                    }
                }
            }
        }

        val captures = if (isTablet) {
            listOf(
                0 to "01_home.png",
                1 to "02_merge.png",
                5 to "03_settings.png",
            )
        } else {
            listOf(
                0 to "01_home.png",
                1 to "02_merge.png",
                2 to "03_split.png",
                3 to "04_compress.png",
                4 to "05_protect.png",
                5 to "06_settings.png",
            )
        }

        for ((screenId, filename) in captures) {
            composeRule.runOnIdle { activeScreen = screenId }
            captureDecorView(File(outputDir, filename))
        }
    }

    private fun captureDecorView(outFile: File) {
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            val decor = composeRule.activity.window.decorView
            val w = decor.width
            val h = decor.height
            assertThat(w).isAtLeast(320)
            assertThat(h).isAtLeast(320)
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            decor.draw(canvas)

            val colors = mutableSetOf<Int>()
            val stepX = (w / 64).coerceAtLeast(1)
            val stepY = (h / 64).coerceAtLeast(1)
            var x = 0
            while (x < w) {
                var y = 0
                while (y < h) {
                    colors.add(bmp.getPixel(x, y))
                    y += stepY
                }
                x += stepX
            }
            assertThat(colors.size).isAtLeast(3)

            FileOutputStream(outFile).use { out ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            bmp.recycle()
        }
    }

    @Test
    @Config(qualifiers = "en-rUS-w360dp-h720dp-xxhdpi")
    fun capturePhoneEnScreenshots() {
        renderSuite(File("build/screenshots/en-US/phone"), isTablet = false)
    }

    @Test
    @Config(qualifiers = "bn-rBD-w360dp-h720dp-xxhdpi")
    fun capturePhoneBnScreenshots() {
        renderSuite(File("build/screenshots/bn-BD/phone"), isTablet = false)
    }

    @Test
    @Config(qualifiers = "en-rUS-w800dp-h1280dp-xhdpi")
    fun captureTabletEnScreenshots() {
        renderSuite(File("build/screenshots/en-US/tablet"), isTablet = true)
    }

    @Test
    @Config(qualifiers = "bn-rBD-w800dp-h1280dp-xhdpi")
    fun captureTabletBnScreenshots() {
        renderSuite(File("build/screenshots/bn-BD/tablet"), isTablet = true)
    }

    @Test
    @Config(qualifiers = "en-rUS-w360dp-h720dp-xxhdpi", fontScale = 2.0f)
    fun accessibilityFontScale200RendersCleanly() {
        var showSettings by mutableIntStateOf(0)
        composeRule.setContent {
            RougePdfTheme(themeMode = ThemeMode.LIGHT, dynamicColor = false) {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (showSettings == 0) {
                        HomeScreen(
                            recents = recents,
                            entitlement = Entitlement.AdFree,
                            product = null,
                            adUnitId = "",
                            canShowAds = false,
                            onOpenTool = {},
                            onOpenRecent = {},
                            onSeeAllRecents = {},
                            onBuyRemoveAds = {},
                        )
                    } else {
                        SettingsScreen(
                            settings = AppSettings(themeMode = ThemeMode.LIGHT, dynamicColor = false),
                            cacheBytes = 128_000L,
                            privacyOptionsRequired = true,
                            entitlement = Entitlement.AdFree,
                            product = null,
                            billingMessage = null,
                            onThemeChange = {},
                            onDynamicColorChange = {},
                            onDefaultPageSizeChange = {},
                            onClearCache = {},
                            onOpenPrivacyOptions = {},
                            onBuyRemoveAds = {},
                            onRestorePurchase = {},
                            onOpenLicenses = {},
                            onOpenPrivacyPolicy = {},
                            onOpenAdInspector = {},
                            onDebugEeaConsentChange = {},
                        )
                    }
                }
            }
        }
        composeRule.onNodeWithText("RougePDF").assertIsDisplayed()
        composeRule.onNodeWithText("Merge PDF").assertIsDisplayed()
        composeRule.runOnIdle { showSettings = 1 }
        composeRule.onNodeWithText("Settings").assertIsDisplayed()
        composeRule.onNodeWithText("Appearance").assertIsDisplayed()
    }
}
