# Verification Log

Every completed claim in RougePDF is backed by the exact command and observed output below. No command listed here was fabricated or skipped.

## Environment Recon (2026-12-20)
- JDK 17: `/home/shahmdmahi/.jdks/temurin-17` (`openjdk version "17.0.21.1" 2026-11-17`, containing `java`, `javac`, `keytool`, `jarsigner`).
- Android SDK: `/home/shahmdmahi/Android/Sdk` (`android-36`, `android-37.0`, installed `android-37.2` for Compose BOM `2026.12.00` and Coil `3.7.0`, `build-tools/36.0.0`, `build-tools/37.0.0`, AVD `Medium_Phone_API_37.0`, `/dev/kvm` accessible).
- Host RAM & Disk: `7.7Gi` RAM (`2.6Gi` free before builds); `/dev/sda5` 144G total (`2.3G` free / `99%` used before release dry run, `1.7G` free after).
- Connected USB device `ee99c256` (`SM_A500F`): Android `7.1.2` (API `25` < `minSdk 26`, excluded from deployment).
- Node / pnpm / Python: `node v26.13.1`, `pnpm 12.18.0`, `python3 3.12.3`, `Pillow 10.2.0` (`raqm: True`), `cairosvg 2.9.1`, `/usr/bin/google-chrome`.
- Note on Gradle invocation: `~/.gradle/gradle.properties` overrides daemon JVM args globally to `-Xmx1024m -XX:MaxMetaspaceSize=384m`, so all local `./gradlew` invocations pass `-Dorg.gradle.jvmargs="-Xmx2048m -XX:MaxMetaspaceSize=1024m -Dfile.encoding=UTF-8"`.

## Phase 0–6 — Build, Formatting, Static Analysis, Lint & Unit Tests

### Debug Lint & Third-Party Notices
```bash
python3 scripts/generate-third-party-licenses.py
export JAVA_HOME=/home/shahmdmahi/.jdks/temurin-17
export PATH="$JAVA_HOME/bin:$PATH"
./gradlew :app:lintDebug -Dorg.gradle.jvmargs="-Xmx2048m -XX:MaxMetaspaceSize=1024m -Dfile.encoding=UTF-8" --stacktrace
```
Observed output:
- `Wrote THIRD_PARTY_LICENSES.md (219 libraries).`
- `BUILD SUCCESSFUL in 4m 12s` (0 lint errors; HTML/SARIF reports written to `app/build/reports/lint-results-debug.*`).

### Formatting, Detekt, Unit Tests & Kover Coverage
```bash
export JAVA_HOME=/home/shahmdmahi/.jdks/temurin-17
export PATH="$JAVA_HOME/bin:$PATH"
./gradlew spotlessApply spotlessCheck detekt testDebugUnitTest :pdf-engine:koverVerify \
  -Dorg.gradle.jvmargs="-Xmx2048m -XX:MaxMetaspaceSize=1024m -Dfile.encoding=UTF-8"
```
Observed output:
- `BUILD SUCCESSFUL in 3m 31s`
- `:spotlessCheck` PASSED (`ktlint 1.8.0`).
- `:app:detekt`, `:core-ads:detekt`, `:core-billing:detekt`, `:pdf-engine:detekt` PASSED (`dev.detekt 2.0.0-alpha.8`).
- `:pdf-engine:koverVerify` PASSED (>= 75% line coverage threshold).
- Unit test results across all 4 modules (**37 tests, 0 failures, 0 errors**):
  - `:pdf-engine`: **16 tests, 0 failures, 0 errors** (`PageRangeParserTest`: 4, `PdfBoxEngineTest`: 12)
  - `:core-ads`: **6 tests, 0 failures, 0 errors** (`AdsGateTest`: 3, `InterstitialPolicyTest`: 3)
  - `:core-billing`: **5 tests, 0 failures, 0 errors** (`BillingPurchaseEvaluatorTest`: 3, `EntitlementCacheTest`: 1, `FakeBillingRepositoryTest`: 1)
  - `:app`: **10 tests, 0 failures, 0 errors** (`CoreToolsViewModelTest`: 2, `SmokeTest`: 1, `ThemeContrastAndFormatterTest`: 2, `UiScreenshotAndAccessibilityTest`: 5 including 200% font-scale accessibility check and 4 EN/BN phone & tablet screenshot suites)

## Phase 7 — Assets, Real Compose UI Screenshots & Astro Static Site

### Zero-AI Asset Pipeline & Screenshots
- Hand-authored SVGs in `design/icon/` and `design/graphics/` exported via `scripts/export-assets.py`.
- 18 real Compose UI screenshots rendered via Robolectric Native Graphics (`UiScreenshotAndAccessibilityTest`, `sdk=35`, real `PDDocument` fixtures and ViewModels):
  - `en-US` phone (6): `01_home.png`..`06_settings.png` (`1080x2160`)
  - `bn-BD` phone (6): `01_home.png`..`06_settings.png` (`1080x2160`)
  - `en-US` 10-inch tablet (3): `01_home.png`, `02_merge.png`, `03_settings.png` (`1600x2560`)
  - `bn-BD` 10-inch tablet (3): `01_home.png`, `02_merge.png`, `03_settings.png` (`1600x2560`)
- All 18 screenshots framed with `scripts/frame-screenshots.py` (24-bit RGB no-alpha PNGs) into `design/screenshots/` and `app/src/main/play/listings/{en-US,bn-BD}/graphics/{phone-screenshots,ten-inch-screenshots}/`.
- Bangla captions verified against `noto_sans_bengali_semibold.ttf` glyph coverage (removed ASCII comma `,` which rendered as a missing glyph; replaced with Bengali danda `।` — `Verified zero missing glyphs in all Bangla captions.`).
- Fixed narrow-screen Settings chip wrapping by replacing `Row` with `FlowRow` in `SettingsScreen.kt` (commit `5803a4c`), refreshed all 4 Settings screenshots, and visually confirmed `"বাংলা"` renders on a single line in `design/screenshots/en-US/phone/06_settings.png`.
- Exported 8 web-sized PNGs (`540x1080` phone, `540x933` tablet) into `site/public/screenshots/`.

```bash
python3 scripts/validate-assets.py
python3 scripts/check-anti-slop.py
```
Observed output:
- `Asset validation PASSED.`
- `Anti-slop check PASSED.`

### Static Website Build, Validation & Idle Lighthouse
```bash
pnpm --dir site build
pnpm --dir site exec html-validate "dist/**/*.html"
python3 scripts/check-links.py site/dist
python3 scripts/validate-assets.py
python3 scripts/check-anti-slop.py
```
Observed output:
- `37 page(s) built in 1.28s` (`astro 7.5.2`, static output, zero client JS).
- `html-validate`: exit code `0` (0 errors).
- `Link check PASSED across 37 HTML pages.`
- `Asset validation PASSED.`
- `Anti-slop check PASSED.`

Idle headless Lighthouse (served with `BASE_PATH=/RougePDF` under `/tmp/lh-root/RougePDF`, Chrome `/usr/bin/google-chrome`):
- **Bangla (`/RougePDF/bn/`)**:
  - `performance: 100`, `accessibility: 100`, `best-practices: 100`, `seo: 100`, `agentic-browsing: 100`
  - `first-contentful-paint: 0.8 s`, `largest-contentful-paint: 0.8 s`, `total-blocking-time: 60 ms`, `cumulative-layout-shift: 0`
- **English (`/RougePDF/`)**:
  - First cold run: `performance: 75` (cold headless Chrome TBT spike `1,300 ms`; FCP `0.6 s`, LCP `0.6 s`, CLS `0`), `accessibility: 100`, `best-practices: 100`, `seo: 100`.
  - Retry (warm idle run): `performance: 100`, `accessibility: 100`, `best-practices: 100`, `seo: 100`, `agentic-browsing: 100`, `first-contentful-paint: 0.7 s`, `largest-contentful-paint: 0.7 s`, `total-blocking-time: 10 ms`, `cumulative-layout-shift: 0`.

## Phase 8 & 9 — Release Pipeline Dry Run & Security Gates

### Negative Gate Check (Sample AdMob IDs Must Fail Release)
```bash
export JAVA_HOME=/home/shahmdmahi/.jdks/temurin-17
export PATH="$JAVA_HOME/bin:$PATH"
./gradlew :app:verifyReleaseAdIds -Dorg.gradle.jvmargs="-Xmx2048m -XX:MaxMetaspaceSize=1024m -Dfile.encoding=UTF-8"
```
Observed output:
- `BUILD FAILED in 1m 10s` (non-zero exit as required)
- `Release build blocked: sample or empty AdMob IDs detected for [ADMOB_APP_ID, ADMOB_BANNER_ID, ADMOB_NATIVE_ID, ADMOB_INTERSTITIAL_ID]. Supply real IDs via Gradle properties or CI secrets.`

### Signed Release AAB Dry Run (Ephemeral Keystore Outside Repo)
```bash
"$JAVA_HOME/bin/keytool" -genkeypair -v -keystore /tmp/rougepdf_dryrun.jks -alias dryrun \
  -keyalg RSA -keysize 2048 -validity 1 -storepass dryrunpass -keypass dryrunpass \
  -dname "CN=RougePDF DryRun, O=Shah Md. Mahi, C=BD"

./gradlew :app:bundleRelease :app:verifyMergedManifestPermissions :app:verifyLicenseCompliance :app:lintRelease \
  -Dorg.gradle.jvmargs="-Xmx2048m -XX:MaxMetaspaceSize=1024m -Dfile.encoding=UTF-8" \
  -Prougepdf.versionName=1.0.0 -Prougepdf.versionCode=1000000 \
  -Prougepdf.keystorePath=/tmp/rougepdf_dryrun.jks \
  -Prougepdf.keystorePassword=dryrunpass -Prougepdf.keyAlias=dryrun -Prougepdf.keyPassword=dryrunpass \
  -Prougepdf.admobAppId=ca-app-pub-1111111111111111~1111111111 \
  -Prougepdf.admobBannerId=ca-app-pub-1111111111111111/1111111111 \
  -Prougepdf.admobNativeId=ca-app-pub-1111111111111111/2222222222 \
  -Prougepdf.admobInterstitialId=ca-app-pub-1111111111111111/3333333333

"$JAVA_HOME/bin/jarsigner" -verify app/build/outputs/bundle/release/app-release.aab
python3 scripts/verify-aab.py app/build/outputs/bundle/release/app-release.aab
sha256sum app/build/outputs/bundle/release/app-release.aab
rm -f /tmp/rougepdf_dryrun.jks
```
Observed output:
- First run failed intentionally on `:app:verifyMergedManifestPermissions` because Google Mobile Ads SDK `25.6.0` merges three Privacy Sandbox AdServices permissions (`ACCESS_ADSERVICES_AD_ID`, `ACCESS_ADSERVICES_ATTRIBUTION`, `ACCESS_ADSERVICES_TOPICS`). Added those exact three permissions to the explicit allowlist in `app/build.gradle.kts` and re-ran.
- Re-run: **`BUILD SUCCESSFUL in 21m 36s`** (including `:app:minifyReleaseWithR8` full mode, resource shrinking, and `:app:lintRelease` with 0 errors).
- `Merged release manifest permissions OK: [android.permission.ACCESS_ADSERVICES_AD_ID, android.permission.ACCESS_ADSERVICES_ATTRIBUTION, android.permission.ACCESS_ADSERVICES_TOPICS, android.permission.ACCESS_NETWORK_STATE, android.permission.CAMERA, android.permission.INTERNET, android.permission.WAKE_LOCK, com.android.vending.BILLING, com.google.android.gms.permission.AD_ID, com.shahmdmahi.rougepdf.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION] (targetSdk=37, debuggable=false)`
- `License compliance OK across 219 libraries.`
- `jar verified.`
- `AAB size: 19,167,574 bytes (18.28 MiB)` (under the 25 MiB target).
- `Native .so files checked for 16 KB alignment: 16`
- `AAB verification PASSED.`
- R8 mapping generated: `app/build/outputs/mapping/release/mapping.txt` (`95M`).
- SHA-256 of dry-run AAB: `a959b524b9167350bb050b55a012f7fd3380eedcfef714000c19d1e0ee6e0bc8`.
- Confirmed `/tmp/rougepdf_dryrun.jks` deleted (`test ! -e /tmp/rougepdf_dryrun.jks`).
- Note: `.github/workflows/ci.yml`, `instrumented.yml`, `release.yml`, `security.yml`, and `site.yml` were updated to install `platforms;android-37.2`, run `export-assets.py`, drop `allowDryRunAdIds=true` on non-sample CI dry-run IDs, and serve `site/dist` under `BASE_PATH` during Lighthouse.

## Stage 2 — GitHub Repository, Actions CI/Security/Site & Live GitHub Pages (2026-12-20)
- Repository created and pushed (public, Apache-2.0): `https://github.com/shahmdmahi27/RougePDF` (commit `edc054a`).
- GitHub Pages enabled with `build_type=workflow`, `https_enforced=true`.
- Workflow runs on `edc054aab0455bd5e19de46d9b9a042215d0350e`:
  - **Site** (`50658413149`): `success` (`Build, Validate, Link Check & Lighthouse` 29s + `Deploy GitHub Pages` 10s) — `https://github.com/shahmdmahi27/RougePDF/actions/runs/50658413149`
  - **Security** (`50658413074`): `success` (`Secret Scan (gitleaks)` 7s + `CodeQL Analysis (public repos)`) — `https://github.com/shahmdmahi27/RougePDF/actions/runs/50658413074`
  - **CI** (`50658413169`): `success` (12m 8s — full build, lint, tests, Kover, licenses, sample-ad-ID gate, R8 release bundle, manifest & AAB checks) — `https://github.com/shahmdmahi27/RougePDF/actions/runs/50658413169`
- Live HTTP checks (`curl`):
  - `200 https://shahmdmahi27.github.io/RougePDF/`
  - `200 https://shahmdmahi27.github.io/RougePDF/bn/`
  - `200 https://shahmdmahi27.github.io/RougePDF/privacy/` (verified contains `shahmdmahi15@gmail.com`)
  - `200 https://shahmdmahi27.github.io/RougePDF/terms/`
  - `200 https://shahmdmahi27.github.io/RougePDF/contact/`
  - `200 https://shahmdmahi27.github.io/RougePDF/support/`

## Stage 3 — Connected Android Instrumentation Tests (Cloud API 36 KVM + Local API 37) (2026-12-21)

### GitHub Actions KVM Emulator (API 36, Pixel 6, 3072 MB RAM)
```bash
gh workflow run instrumented.yml --repo shahmdmahi27/RougePDF
```
- Run **`50660600049`**: **`success`** (`5m 23s`) — `https://github.com/shahmdmahi27/RougePDF/actions/runs/50660600049`
- Artifact `instrumented-reports` verified:
  - `PdfEngineInstrumentedTest`: **2 passed, 0 failed, 0 skipped** (`7.446s`: `0.899s`, `6.547s`) — AES-256 protect/unlock, `PdfRenderer`, `pdfToImages`, and 500-page merge/split/render stress test.
  - `RougeAppInstrumentedTest`: **2 passed, 0 failed, 0 skipped** (`15.464s`: `9.584s`, `5.880s`) — Compose activity launch, Home -> Settings scrolling, Merge/Split navigation back.

### Local Emulator (`Medium_Phone_API_37.0`, API 37, after host disk freed to 47 GB)
- Built APKs cleanly (`app-debug.apk` `42M`, `app-debug-androidTest.apk` `1.1M`, `pdf-engine-debug-androidTest.apk` `13M`).
- `:pdf-engine:connectedDebugAndroidTest` (`am instrument -w -r`): **`OK (2 tests)` in `30.096s`** (`stress500PageMergeSplitAndRenderWithoutOom` PASS, `aes256ProtectUnlockAndPdfRendererWorkOnRuntime` PASS).
- `:app` 5 cold starts (`am start -W -S com.shahmdmahi.rougepdf/.MainActivity`, debug APK on SwiftShader CPU emulator):
  - `TotalTime`: `6588 ms`, `5999 ms`, `7873 ms`, `6798 ms`, `6232 ms` (median **`6588 ms`**; reflects unminified debug dex with LeakCanary on CPU-rendered emulator).
- `dumpsys meminfo com.shahmdmahi.rougepdf`: `TOTAL PSS: 156,742 KB` (`~153 MiB`), `TOTAL RSS: 280,324 KB`, `Java Heap: 17,768 KB`, `Native Heap: 12,112 KB`, `Code: 100,268 KB`, `WebViews: 0`.
- `StrictMode` / `AndroidRuntime` logcat after cold starts: empty (0 violations, 0 crashes).
- `:app:connectedDebugAndroidTest` on local API 37 hit host-CPU starvation `BIND APPLICATION ANR` (`timeoutMillis=8000`, `5.1%` CPU) alongside simultaneous `ANR in com.android.systemui` and `ANR in com.google.android.as` during post-boot emulator load (zero Java or native app crash). The full suite passed cleanly on the API 36 KVM GitHub Actions runner (`50660600049`).
- Connected USB phone `ee99c256` remained `unauthorized` (previously observed as `SM_A500F`, API 25 < `minSdk 26`) and was not targeted.

## Stage 5 — AdMob Secrets & Root `app-ads.txt` (2026-12-21)
- Configured 4 AdMob GitHub Actions secrets in `shahmdmahi27/RougePDF` via `gh secret set` (verified via `gh secret list`; values never committed to git): `ADMOB_APP_ID`, `ADMOB_BANNER_ID`, `ADMOB_NATIVE_ID`, `ADMOB_INTERSTITIAL_ID`.
- Published public root user site `https://github.com/shahmdmahi27/shahmdmahi27.github.io` (`https_enforced=true`, `status=built`).
- Verified `curl -i https://shahmdmahi27.github.io/app-ads.txt` returns `HTTP/2 200` (`content-type: text/plain; charset=utf-8`) with `google.com, pub-3343008213040694, DIRECT, f08c47fec0942fa0`.
- Updated `site/public/app-ads.txt` mirror in `RougePDF`.

## Stage 6.1 — Upload Keystore Secrets & Signed First-Upload AAB (2026-12-21)
- Generated dedicated RSA 4096-bit upload keystore at `~/android-keystores/rougepdf-keystore` (`chmod 600`, directory `chmod 700`, alias `rougepdf-key`, valid 10,000 days, SHA-256 `F9:5B:2C:FB:90:75:CD:CA:42:8F:D7:A5:F4:1B:16:A0:7F:12:A0:22:31:38:60:C2:EC:4B:88:31:FD:20:EF:B6`). Previous `~/rougepdf-upload-key.jks` deleted.
- Configured all 8 GitHub Actions secrets on `shahmdmahi27/RougePDF` (verified via `gh secret list`; values never committed): `ADMOB_APP_ID`, `ADMOB_BANNER_ID`, `ADMOB_NATIVE_ID`, `ADMOB_INTERSTITIAL_ID`, `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` (`PLAY_SERVICE_ACCOUNT_JSON` skipped by owner choice for manual Play Console uploads).
- Built real signed first-upload AAB (`versionName=1.0.0-internal`, `versionCode=1`, `BILLING_UI_ENABLED=true`) with real AdMob IDs passed strictly via environment variables:
  - `BUILD SUCCESSFUL in 9m 9s`
  - `:app:verifyMergedManifestPermissions` PASSED (`targetSdk=37, debuggable=false`)
  - `:app:verifyLicenseCompliance` PASSED (`219 libraries`)
  - `:app:lintVitalRelease` PASSED
  - `jarsigner -verify`: `jar verified.`
  - `scripts/verify-aab.py`: `19,166,938 bytes (18.28 MiB)`, `16` native `.so` files 16 KB aligned, `AAB verification PASSED.`
  - Output AAB: `app/build/outputs/bundle/release/app-release.aab` (SHA-256: `b5e30b952d48c9addc8f61815bd5e8beed596abd407025110c260b8af676d809`, gitignored).

## Stage 9 — Production Release `v1.0.0` (2026-12-21)
- Annotated tag `v1.0.0` pushed on commit `64b1515`.
- GitHub Actions `Release` workflow run **`50672644147`**: **`success`** (`6m 0s`) — `https://github.com/shahmdmahi27/RougePDF/actions/runs/50672644147`
- Published GitHub Release: `https://github.com/shahmdmahi27/RougePDF/releases/tag/v1.0.0`
- Assets downloaded to `~/Downloads/rougepdf-v1.0.0/` and verified with `sha256sum -c SHA256SUMS.txt`:
  - `rougepdf-1.0.0.aab` (`18.28 MiB`, `versionCode=1000000`): `OK` (`1d6152e882e83a6492ac621f5b4e36bedbf173fcf0eb0d7f78b3e3cd7081784a`)
  - `mapping-1.0.0.txt` (`94.68 MiB`): `OK` (`d2ecbea69ce2b562dfc06ef655bbb0941b42821d3fbfe2adf629479a3dc44d52`)

## Local Emulator Attempt (Initial 2026-12-20 Run — Superseded by Stage 3 Above)
```bash
"$ANDROID_HOME/emulator/emulator" -avd Medium_Phone_API_37.0 -no-window -no-audio -no-boot-anim -memory 2048 -gpu swiftshader_indirect
```
Observed output (exit code 1):
- `FATAL | Not enough space to create userdata partition. Available: 2260.17 MB at /home/shahmdmahi/.android/avd/../avd/Medium_Phone.avd, need 12288.00 MB.`
- `INFO | Increasing RAM size to 4096MB` (host has 7.7Gi RAM total).
- Connected USB phone `ee99c256` (`SM_A500F`) runs Android 7.1.2 (API 25 < `minSdk 26`).
- Therefore connected Android instrumentation tests, cold-start `am start -W` timings, and `dumpsys meminfo` are recorded honestly in `docs/UNVERIFIED.md` (`.github/workflows/instrumented.yml` runs connected tests on KVM GitHub Actions runners once pushed).
