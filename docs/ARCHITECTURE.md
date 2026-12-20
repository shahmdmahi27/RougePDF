# RougePDF Architecture

## Module Graph
```
:app
 ├── :pdf-engine    (no UI, PdfBox-Android + PdfRenderer + ScanImageProcessor)
 ├── :core-ads      (Google UMP 4.0.0 + GMA 25.6.0 Compose wrappers + AdsGate + InterstitialPolicy)
 └── :core-billing  (Play Billing 9.2.1 + EntitlementCache + BillingPurchaseEvaluator + Fake)
```

## Data Flow & Threading
- **PDF operations**: Run strictly on `Dispatchers.IO` with structured coroutine cancellation and `MemoryUsageSetting.setupTempFileOnly()` pointing to `cacheDir/pdf_scratch`. Every write goes through `AtomicFileOutput` (temp sibling file -> verify non-empty -> rename/sync). Source files are never mutated.
- **Rendering & thumbnails**: `PdfPageRenderer` wraps Android `PdfRenderer` with a `Mutex` (because `PdfRenderer` permits one open page at a time) and an `LruCache<String, Bitmap>` capped at `memoryClass / 12` (clamped 8–32 MB).
- **Encrypted viewing**: `PdfRenderer` cannot open encrypted PDFs. `ViewerViewModel` asks for the user password on a `FLAG_SECURE` screen, clears `CharArray` buffers in `finally`, decrypts via `PdfBoxEngine.decryptToTemp` into `cacheDir/pdf_scratch`, and deletes that temp file in `onCleared()` and on app startup (`CachePurger`).
- **Storage**: Storage Access Framework (`OpenDocument`, `OpenMultipleDocuments`, `CreateDocument`, `OpenDocumentTree`) and the Android Photo Picker (`PickMultipleVisualMedia`) only. Persistable read URI permissions are taken for Room recents and missing/revoked grants are pruned cleanly.
- **Long-running work**: In-process coroutines with visible progress, Cancel button, and `FLAG_KEEP_SCREEN_ON`. No WorkManager foreground service is declared.

## Ad Consent & Billing State Machines
1. On launch, `PlayBillingRepository.start()` reads the cached `Entitlement` from DataStore while connecting to Google Play.
2. `AdsGate.awaitShouldRequestAds()` waits for `Entitlement` to leave `Unknown` (or `1500ms` timeout, failing closed) so paying users never see an ad flash.
3. Only when `Entitlement == Free` does `ConsentManager.gatherConsent()` query UMP. Only when `canRequestAds() == true` is `MobileAds.initialize()` called on `Dispatchers.IO` with `MAX_AD_CONTENT_RATING_PG` and unspecified child/under-age tags.
4. `InterstitialPolicy` permits interstitials exclusively on explicit Done/Home navigation after >=2nd completed task, >=180s apart, and <=3 per session.
5. `PlayBillingRepository` validates client-side only (no server by design), requires `PendingPurchasesParams.enableOneTimeProducts()`, immediately acknowledges purchases with retry, ignores `PENDING` for entitlement, and reconciles on every `onResume` so refunds restore ads.

## Security Boundaries
- `allowBackup="false"`, explicit restrictive `backup_rules.xml` and `data_extraction_rules.xml`.
- `cleartextTrafficPermitted="false"` via `network_security_config.xml`.
- Only `MainActivity` is exported (`MAIN`/`LAUNCHER`, `VIEW`, `SEND`, `SEND_MULTIPLE` for `application/pdf`).
- Minimal `FileProvider` restricted to `<cache-path name="shared_output" path="share/"/>`.
- `FLAG_SECURE` active on `ProtectScreen`, `UnlockScreen`, and Viewer password dialog.
- Passwords held as `CharArray` and zeroed in `finally`.
- Zero WebView, zero dynamic code loading, zero file names logged in release builds (`RougeLogger`).
