package com.shahmdmahi.rougepdf

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.shahmdmahi.rougepdf.ads.AdsGate
import com.shahmdmahi.rougepdf.ads.ConsentManager
import com.shahmdmahi.rougepdf.ads.InterstitialAdController
import com.shahmdmahi.rougepdf.billing.BillingRepository
import com.shahmdmahi.rougepdf.billing.Entitlement
import com.shahmdmahi.rougepdf.billing.PurchaseUiEvent
import com.shahmdmahi.rougepdf.data.AppSessionState
import com.shahmdmahi.rougepdf.data.PendingExternalAction
import com.shahmdmahi.rougepdf.data.RecentsRepository
import com.shahmdmahi.rougepdf.data.SafFileRepository
import com.shahmdmahi.rougepdf.data.SettingsRepository
import com.shahmdmahi.rougepdf.ui.components.ToolResultScreen
import com.shahmdmahi.rougepdf.ui.navigation.RougeRoute
import com.shahmdmahi.rougepdf.ui.screens.CompressScreen
import com.shahmdmahi.rougepdf.ui.screens.EditMetadataScreen
import com.shahmdmahi.rougepdf.ui.screens.ExtractTextScreen
import com.shahmdmahi.rougepdf.ui.screens.HomeScreen
import com.shahmdmahi.rougepdf.ui.screens.ImageToPdfScreen
import com.shahmdmahi.rougepdf.ui.screens.LicensesScreen
import com.shahmdmahi.rougepdf.ui.screens.MergeScreen
import com.shahmdmahi.rougepdf.ui.screens.OrganizeScreen
import com.shahmdmahi.rougepdf.ui.screens.PageNumbersScreen
import com.shahmdmahi.rougepdf.ui.screens.PdfToImagesScreen
import com.shahmdmahi.rougepdf.ui.screens.PrivacyPolicyScreen
import com.shahmdmahi.rougepdf.ui.screens.ProtectScreen
import com.shahmdmahi.rougepdf.ui.screens.RecentsScreen
import com.shahmdmahi.rougepdf.ui.screens.ScanToPdfScreen
import com.shahmdmahi.rougepdf.ui.screens.SettingsScreen
import com.shahmdmahi.rougepdf.ui.screens.ShareActionScreen
import com.shahmdmahi.rougepdf.ui.screens.SignScreen
import com.shahmdmahi.rougepdf.ui.screens.SplitScreen
import com.shahmdmahi.rougepdf.ui.screens.UnlockScreen
import com.shahmdmahi.rougepdf.ui.screens.ViewerScreen
import com.shahmdmahi.rougepdf.ui.screens.WatermarkScreen
import com.shahmdmahi.rougepdf.ui.theme.RougePdfTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject lateinit var settingsRepository: SettingsRepository

    @Inject lateinit var recentsRepository: RecentsRepository

    @Inject lateinit var safRepository: SafFileRepository

    @Inject lateinit var sessionState: AppSessionState

    @Inject lateinit var billingRepository: BillingRepository

    @Inject lateinit var consentManager: ConsentManager

    @Inject lateinit var interstitialController: InterstitialAdController

    private val externalAction = MutableStateFlow<PendingExternalAction?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        billingRepository.start()
        handleIncomingIntent(intent)

        lifecycleScope.launch {
            val isAdFreeNullable = billingRepository.entitlement.map { ent ->
                when (ent) {
                    Entitlement.Unknown -> null
                    Entitlement.AdFree -> true
                    Entitlement.Free -> false
                }
            }
            val mayRequest = AdsGate.awaitShouldRequestAds(isAdFreeNullable)
            if (mayRequest) {
                val debugEea = BuildConfig.DEBUG && settingsRepository.settings.first().debugEeaConsent
                consentManager.gatherConsent(
                    activity = this@MainActivity,
                    isAdFree = false,
                    debugEeaGeography = debugEea,
                ) { allowed ->
                    if (allowed) {
                        lifecycleScope.launch {
                            consentManager.initializeMobileAdsIfAllowed(isAdFree = false)
                        }
                    }
                }
            }
        }

        setContent {
            val settings by settingsRepository.settings.collectAsState(initial = com.shahmdmahi.rougepdf.data.AppSettings())
            RougePdfTheme(
                themeMode = settings.themeMode,
                dynamicColor = settings.dynamicColor,
            ) {
                RougePdfRoot(
                    activity = this,
                    settingsRepository = settingsRepository,
                    recentsRepository = recentsRepository,
                    safRepository = safRepository,
                    sessionState = sessionState,
                    billingRepository = billingRepository,
                    consentManager = consentManager,
                    interstitialController = interstitialController,
                    externalActionFlow = externalAction,
                    onConsumeExternalAction = { externalAction.value = null },
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        billingRepository.refresh()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val uri = intent.data ?: return
                safRepository.tryTakeReadPermission(uri)
                externalAction.value = PendingExternalAction.ViewPdf(uri)
            }

            Intent.ACTION_SEND -> {
                val uri = readStreamUri(intent) ?: return
                safRepository.tryTakeReadPermission(uri)
                externalAction.value = PendingExternalAction.ShareSinglePdf(uri)
            }

            Intent.ACTION_SEND_MULTIPLE -> {
                val uris = readStreamUris(intent)
                if (uris.isNotEmpty()) {
                    uris.forEach(safRepository::tryTakeReadPermission)
                    externalAction.value = PendingExternalAction.MergeMultiplePdfs(uris)
                }
            }
        }
    }

    private fun readStreamUri(intent: Intent): Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
    } else {
        @Suppress("DEPRECATION")
        intent.getParcelableExtra(Intent.EXTRA_STREAM)
    }

    private fun readStreamUris(intent: Intent): List<Uri> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java).orEmpty()
    } else {
        @Suppress("DEPRECATION")
        intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
    }
}

@Composable
private fun RougePdfRoot(
    activity: MainActivity,
    settingsRepository: SettingsRepository,
    recentsRepository: RecentsRepository,
    safRepository: SafFileRepository,
    sessionState: AppSessionState,
    billingRepository: BillingRepository,
    consentManager: ConsentManager,
    interstitialController: InterstitialAdController,
    externalActionFlow: MutableStateFlow<PendingExternalAction?>,
    onConsumeExternalAction: () -> Unit,
) {
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()

    val settings by settingsRepository.settings.collectAsState(initial = com.shahmdmahi.rougepdf.data.AppSettings())
    val recents by recentsRepository.recents.collectAsState(initial = emptyList())
    val entitlement by billingRepository.entitlement.collectAsState()
    val product by billingRepository.product.collectAsState()
    val canRequestAds by consentManager.canRequestAds.collectAsState()
    val privacyOptionsRequired by consentManager.privacyOptionsRequired.collectAsState()
    val lastResult by sessionState.lastResult.collectAsState()
    val pendingExternal by externalActionFlow.collectAsState()

    val canShowAds = entitlement == Entitlement.Free && canRequestAds
    var showRemoveAdsDialog by remember { mutableStateOf(false) }
    var billingMessage by remember { mutableStateOf<String?>(null) }
    var cacheBytes by remember { mutableLongStateOf(safRepository.managedCacheBytes()) }

    LaunchedEffect(billingRepository) {
        billingRepository.events.collect { event ->
            billingMessage = when (event) {
                PurchaseUiEvent.Purchased -> "Remove ads purchase active."
                PurchaseUiEvent.AlreadyOwned -> "Remove ads restored."
                PurchaseUiEvent.Pending -> "Purchase is pending approval. Ads stop once payment completes."
                PurchaseUiEvent.Cancelled -> null
                is PurchaseUiEvent.Error -> event.message
            }
        }
    }

    LaunchedEffect(pendingExternal) {
        when (val action = pendingExternal) {
            is PendingExternalAction.ViewPdf -> {
                navController.navigate(RougeRoute.Viewer(action.uri.toString()))
                onConsumeExternalAction()
            }

            is PendingExternalAction.ShareSinglePdf -> {
                sessionState.setPendingShareUri(action.uri)
                navController.navigate(RougeRoute.ShareAction)
                onConsumeExternalAction()
            }

            is PendingExternalAction.MergeMultiplePdfs -> {
                sessionState.setPendingMergeUris(action.uris)
                navController.navigate(RougeRoute.Merge)
                onConsumeExternalAction()
            }

            null -> Unit
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val dest = backStackEntry?.destination
    val isHome = dest?.hasRoute<RougeRoute.Home>() == true
    val isRecents = dest?.hasRoute<RougeRoute.Recents>() == true
    val isSettings = dest?.hasRoute<RougeRoute.Settings>() == true
    val showTopLevelChrome = isHome || isRecents || isSettings

    val navigateAfterTaskReady: () -> Unit = {
        interstitialController.recordCompletedTask(entitlement == Entitlement.AdFree, canRequestAds)
        navController.navigate(RougeRoute.Result)
    }

    val navigateDoneHome: () -> Unit = {
        interstitialController.maybeShowOnReturnHome(
            activity = activity,
            isAdFree = entitlement == Entitlement.AdFree,
            canRequestAds = canRequestAds,
        ) {
            sessionState.clearLastResult()
            navController.popBackStack(RougeRoute.Home, inclusive = false)
        }
    }

    val appGraph: @Composable (Modifier) -> Unit = { contentModifier ->
        Box(modifier = contentModifier.fillMaxSize()) {
            NavHost(navController = navController, startDestination = RougeRoute.Home) {
                composable<RougeRoute.Home> {
                    HomeScreen(
                        recents = recents,
                        entitlement = entitlement,
                        product = product,
                        adUnitId = BuildConfig.ADMOB_BANNER_ID,
                        canShowAds = canShowAds,
                        onOpenTool = { route -> navController.navigate(route) },
                        onOpenRecent = { uri -> navController.navigate(RougeRoute.Viewer(uri)) },
                        onSeeAllRecents = {
                            navController.navigate(RougeRoute.Recents) {
                                launchSingleTop = true
                            }
                        },
                        onBuyRemoveAds = { showRemoveAdsDialog = true },
                    )
                }
                composable<RougeRoute.Recents> {
                    RecentsScreen(
                        recents = recents,
                        bannerAdUnitId = BuildConfig.ADMOB_BANNER_ID,
                        nativeAdUnitId = BuildConfig.ADMOB_NATIVE_ID,
                        canShowAds = canShowAds,
                        onOpenRecent = { uri -> navController.navigate(RougeRoute.Viewer(uri)) },
                        onRemoveRecent = { uri -> scope.launch { recentsRepository.remove(uri) } },
                        onClearAll = { scope.launch { recentsRepository.clearAll() } },
                    )
                }
                composable<RougeRoute.Settings> {
                    LaunchedEffect(Unit) { cacheBytes = safRepository.managedCacheBytes() }
                    SettingsScreen(
                        settings = settings,
                        cacheBytes = cacheBytes,
                        privacyOptionsRequired = privacyOptionsRequired,
                        entitlement = entitlement,
                        product = product,
                        billingMessage = billingMessage,
                        onThemeChange = { mode -> scope.launch { settingsRepository.setThemeMode(mode) } },
                        onDynamicColorChange = { enabled -> scope.launch { settingsRepository.setDynamicColor(enabled) } },
                        onDefaultPageSizeChange = { size -> scope.launch { settingsRepository.setDefaultPageSize(size) } },
                        onClearCache = {
                            safRepository.purgeCache()
                            cacheBytes = safRepository.managedCacheBytes()
                        },
                        onOpenPrivacyOptions = { consentManager.showPrivacyOptionsForm(activity) },
                        onBuyRemoveAds = { billingRepository.launchPurchase(activity) },
                        onRestorePurchase = { billingRepository.restorePurchases() },
                        onOpenLicenses = { navController.navigate(RougeRoute.Licenses) },
                        onOpenPrivacyPolicy = { navController.navigate(RougeRoute.PrivacyPolicy) },
                        onOpenAdInspector = { consentManager.openAdInspector(activity) },
                        onDebugEeaConsentChange = { enabled ->
                            scope.launch { settingsRepository.setDebugEeaConsent(enabled) }
                        },
                    )
                }
                composable<RougeRoute.Viewer> { entry ->
                    val route = entry.toRoute<RougeRoute.Viewer>()
                    ViewerScreen(
                        initialUriString = route.uriString,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable<RougeRoute.Merge> {
                    MergeScreen(onBack = { navController.popBackStack() }, onResultReady = navigateAfterTaskReady)
                }
                composable<RougeRoute.Split> {
                    SplitScreen(onBack = { navController.popBackStack() }, onResultReady = navigateAfterTaskReady)
                }
                composable<RougeRoute.Organize> {
                    OrganizeScreen(onBack = { navController.popBackStack() }, onResultReady = navigateAfterTaskReady)
                }
                composable<RougeRoute.ImageToPdf> {
                    ImageToPdfScreen(onBack = { navController.popBackStack() }, onResultReady = navigateAfterTaskReady)
                }
                composable<RougeRoute.PdfToImages> {
                    PdfToImagesScreen(onBack = { navController.popBackStack() }, onResultReady = navigateAfterTaskReady)
                }
                composable<RougeRoute.Compress> {
                    CompressScreen(onBack = { navController.popBackStack() }, onResultReady = navigateAfterTaskReady)
                }
                composable<RougeRoute.Protect> {
                    ProtectScreen(onBack = { navController.popBackStack() }, onResultReady = navigateAfterTaskReady)
                }
                composable<RougeRoute.Unlock> {
                    UnlockScreen(onBack = { navController.popBackStack() }, onResultReady = navigateAfterTaskReady)
                }
                composable<RougeRoute.Watermark> {
                    WatermarkScreen(onBack = { navController.popBackStack() }, onResultReady = navigateAfterTaskReady)
                }
                composable<RougeRoute.PageNumbers> {
                    PageNumbersScreen(onBack = { navController.popBackStack() }, onResultReady = navigateAfterTaskReady)
                }
                composable<RougeRoute.Sign> {
                    SignScreen(onBack = { navController.popBackStack() }, onResultReady = navigateAfterTaskReady)
                }
                composable<RougeRoute.ExtractText> {
                    ExtractTextScreen(onBack = { navController.popBackStack() }, onResultReady = navigateAfterTaskReady)
                }
                composable<RougeRoute.ScanToPdf> {
                    ScanToPdfScreen(onBack = { navController.popBackStack() }, onResultReady = navigateAfterTaskReady)
                }
                composable<RougeRoute.EditMetadata> {
                    EditMetadataScreen(onBack = { navController.popBackStack() }, onResultReady = navigateAfterTaskReady)
                }
                composable<RougeRoute.ShareAction> {
                    val uri = remember { sessionState.consumePendingShareUri()?.toString().orEmpty() }
                    ShareActionScreen(
                        sharedUriString = uri,
                        onSelectAction = { target ->
                            if (target !is RougeRoute.Viewer && uri.isNotBlank()) {
                                sessionState.setPendingSinglePdfUri(Uri.parse(uri))
                            }
                            navController.navigate(target) {
                                popUpTo(RougeRoute.ShareAction) { inclusive = true }
                            }
                        },
                        onBack = { navController.popBackStack() },
                    )
                }
                composable<RougeRoute.Result> {
                    val result = lastResult
                    if (result == null) {
                        LaunchedEffect(Unit) { navController.popBackStack(RougeRoute.Home, inclusive = false) }
                    } else {
                        ToolResultScreen(
                            result = result,
                            safRepository = safRepository,
                            adUnitId = BuildConfig.ADMOB_BANNER_ID,
                            canShowAds = canShowAds,
                            completedTasksCount = settings.completedTasksCount,
                            onRequestReviewEligible = { ts ->
                                scope.launch { settingsRepository.setLastReviewPromptEpochMs(ts) }
                            },
                            onOpenOutputPdf = { uriStr -> navController.navigate(RougeRoute.Viewer(uriStr)) },
                            onDoneHome = navigateDoneHome,
                        )
                    }
                }
                composable<RougeRoute.Licenses> {
                    LicensesScreen(onBack = { navController.popBackStack() })
                }
                composable<RougeRoute.PrivacyPolicy> {
                    PrivacyPolicyScreen(onBack = { navController.popBackStack() })
                }
            }
        }
    }

    if (showTopLevelChrome) {
        NavigationSuiteScaffold(
            navigationSuiteItems = {
                item(
                    selected = isHome,
                    onClick = {
                        navController.navigate(RougeRoute.Home) {
                            popUpTo(RougeRoute.Home) { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                    icon = { Icon(Icons.Default.GridView, contentDescription = stringResource(R.string.nav_home)) },
                    label = { Text(stringResource(R.string.nav_home)) },
                )
                item(
                    selected = isRecents,
                    onClick = {
                        navController.navigate(RougeRoute.Recents) {
                            popUpTo(RougeRoute.Home) { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                    icon = { Icon(Icons.Default.History, contentDescription = stringResource(R.string.nav_recents)) },
                    label = { Text(stringResource(R.string.nav_recents)) },
                )
                item(
                    selected = isSettings,
                    onClick = {
                        navController.navigate(RougeRoute.Settings) {
                            popUpTo(RougeRoute.Home) { inclusive = false }
                            launchSingleTop = true
                        }
                    },
                    icon = { Icon(Icons.Default.Settings, contentDescription = stringResource(R.string.nav_settings)) },
                    label = { Text(stringResource(R.string.nav_settings)) },
                )
            },
        ) {
            Scaffold { innerPadding ->
                appGraph(Modifier.padding(innerPadding))
            }
        }
    } else {
        appGraph(Modifier)
    }

    if (showRemoveAdsDialog) {
        AlertDialog(
            onDismissRequest = { showRemoveAdsDialog = false },
            title = { Text(stringResource(R.string.remove_ads_title)) },
            text = { Text(stringResource(R.string.remove_ads_copy)) },
            confirmButton = {
                Button(
                    onClick = {
                        showRemoveAdsDialog = false
                        billingRepository.launchPurchase(activity)
                    },
                    enabled = product != null,
                ) {
                    Text(
                        product?.let {
                            stringResource(R.string.remove_ads_buy_with_price, it.formattedPrice)
                        } ?: stringResource(R.string.remove_ads_unavailable),
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showRemoveAdsDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }
}
