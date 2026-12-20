# Architecture and Policy Decisions

All dates are recorded as retrieved on `2026-12-20`.

## Toolchain Decisions

### Built-in Kotlin with AGP 9.5.3
- **Decision**: Use AGP `9.5.3` with Gradle `9.9.4` and JDK 17 (`/home/shahmdmahi/.jdks/temurin-17`). Do not apply `org.jetbrains.kotlin.android` in any Android module because AGP 9+ enables built-in Kotlin by default.
- **Kotlin alignment**: Pin `kotlin = "2.4.21"` to match AboutLibraries `15.3.0` and satisfy Google Mobile Ads `25.6.0` minimum (`2.3.0`). Force `org.jetbrains.kotlin:kotlin-metadata-jvm:2.4.21` across configurations for Hilt `2.61` + KSP `2.3.16`.
- **Source**: https://developer.android.com/build/releases/gradle-plugin (retrieved 2026-12-20) and Maven POM metadata from Google Maven / Maven Central (retrieved 2026-12-20).

### SDK Levels: minSdk 26, compileSdk 37.2, targetSdk 37
- **Decision**: Compile against API `37.2` (`compileSdk { version = release(37) { minorApiLevel = 2 } }`) and target API `37` (Android 17 stable, released 2026-06-16). Compose BOM `2026.12.00` (`animation-android:1.13.1`, `foundation-android:1.13.1`) and Coil `3.7.0` require `compileSdk >= 37.1`; AGP recommends `37.2`. Google Play requires new apps and updates to target API 36+ (effective 2026-08-31).
- **Large screens**: API 37 removes opt-out escapes for orientation and resizability locks on large screens (`>= 600dp`). RougePDF ships adaptive layouts with no locks.
- **Source**: https://developer.android.com/google/play/requirements/target-sdk and https://support.google.com/googleplay/android-developer/answer/11926878 (retrieved 2026-12-20).

### Static Analysis: Detekt 2.0 (`dev.detekt:2.0.0-alpha.8`)
- **Decision**: Use `dev.detekt` `2.0.0-alpha.8` instead of `io.gitlab.arturbosch.detekt:1.23.8`.
- **Reason**: Detekt 1.23.8 is frozen on older Kotlin K1 metadata (~2.0.21) and crashes on Kotlin 2.3+/Gradle 9. Detekt 2.0 uses the Kotlin Analysis API and supports Gradle 9.
- **Source**: https://detekt.dev/docs/gettingstarted/migration-2.0 (retrieved 2026-12-20).

### PDF Engine & Cryptography: PdfBox-Android `2.0.27.0`
- **Decision**: Use `com.tom-roush:pdfbox-android:2.0.27.0` (Apache-2.0) for manipulation and Android `PdfRenderer` for viewing/rendering. Do not add `bcprov-jdk18on` separately because PdfBox-Android transitively pulls BouncyCastle `1.72` (Bouncy Castle License, MIT-equivalent).
- **Encryption**: AES-256 via `StandardProtectionPolicy` with `encryptionKeyLength = 256` (verified in `:pdf-engine` unit tests in Phase 1).
- **Memory**: Use `MemoryUsageSetting.setupTempFileOnly()` backed by `cacheDir/pdf_scratch` for streaming large documents.

### Licensing Tooling: AboutLibraries `15.3.0` Core + Custom M3 UI
- **Decision**: Use `com.mikepenz.aboutlibraries.plugin.android:15.3.0` and `com.mikepenz:aboutlibraries-core:15.3.0` to export `src/main/res/raw/aboutlibraries.json`, and render the in-app Licenses screen using RougePDF Material 3 composables instead of `aboutlibraries-compose-m3` to avoid JetBrains Compose Multiplatform dependency duplication and keep install size small.
- **Google Play Services / AdMob / Billing Licenses**: Those SDKs ship under Google Play / Android Software Development Kit terms (not GPL/AGPL/LGPL/SSPL/non-commercial). Open-source dependencies are checked strictly by `:app:verifyLicenseCompliance` against forbidden copyleft/non-commercial tokens.

### Background Work: In-Process Coroutines (No Foreground Service)
- **Decision**: Execute PDF operations with in-process structured coroutines (`Dispatchers.IO`), visible progress, cancellation, and `FLAG_KEEP_SCREEN_ON` during active work.
- **Reason**: All P0/P1 tools run interactively while the user watches progress. Avoiding a WorkManager foreground service removes Android 14/15 `foregroundServiceType` Play Console declarations and reduces battery/policy surface.

### AdMob & Billing Decisions
- **GMA SDK `25.6.0` Banner API**: Use `AdSize.getLargeAnchoredAdaptiveBannerAdSize` because `getCurrentOrientationAnchoredAdaptiveBannerAdSize` is deprecated in v25.x.
- **UMP SDK `4.0.0`**: Check cached entitlement first; request consent info and show form if required; initialize `MobileAds` off the main thread only when `canRequestAds()` is true and user is `Free`.
- **Play Billing Library `9.2.1`**: Minimum Play requirement is v8.0+; v9.2.1 removes parameterless `enablePendingPurchases()`, so use `PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()` and read `oneTimePurchaseOfferDetailsList` + `offerToken`.
- **Sources**:
  - https://play.google/developer-content-policy/ (retrieved 2026-12-20)
  - https://support.google.com/admob/answer/6128543 (retrieved 2026-12-20)
  - https://developers.google.com/admob/android/privacy/play-data-disclosure (retrieved 2026-12-20)
  - https://developers.google.com/admob/android/quick-start (retrieved 2026-12-20)
  - https://developers.google.com/admob/android/test-ads (retrieved 2026-12-20)
  - https://developers.google.com/admob/android/privacy (retrieved 2026-12-20)
  - https://developers.google.com/admob/android/privacy/release-notes (retrieved 2026-12-20)
  - https://developer.android.com/google/play/billing/integrate (retrieved 2026-12-20)
  - https://developer.android.com/google/play/billing/release-notes (retrieved 2026-12-20)
  - https://developer.android.com/guide/practices/page-sizes (retrieved 2026-12-20)
  - https://developer.android.com/topic/performance/issues/crash (retrieved 2026-12-20)
  - https://developer.android.com/topic/performance/issues/anr (retrieved 2026-12-20)
  - https://developer.android.com/guide/playcore/in-app-review (retrieved 2026-12-20)
  - https://support.google.com/googleplay/android-developer/answer/10787469 (retrieved 2026-12-20)
  - https://support.google.com/googleplay/android-developer/answer/14151465 (retrieved 2026-12-20)

## Brand Palette & Typography (Rouge Design System)
- **Light**: Primary Deep Rouge `#A31621`, Primary Container `#FBE9EB`, On Primary `#FFFFFF`, Background Warm Parchment `#FAF6F1`, Surface `#FFFFFF`, Surface Variant `#F1EAE2`, On Background / Ink `#1C1917`, Outline `#D6CCC2`.
- **Dark**: Primary Luminous Carmine `#F06A72`, Primary Container `#5C1119`, On Primary `#3B060B`, Background Deep Ink `#141211`, Surface `#1E1A19`, Surface Variant `#2A2422`, On Background / Warm Paper `#F4EFEA`, Outline `#463D3A`.
- **Typography**: Self-hosted OFL fonts — `Plus Jakarta Sans` (Latin) and `Noto Sans Bengali` (Bangla), license files kept in `design/fonts/`.
- **Identity differentiation**: Warm parchment, deep ink, and sharp geometric folded-corner mark avoid Acrobat's stark white/red ribbon aesthetic.
