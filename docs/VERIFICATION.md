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

## Local Emulator Attempt (Blocked by Host Disk Space)
```bash
"$ANDROID_HOME/emulator/emulator" -avd Medium_Phone_API_37.0 -no-window -no-audio -no-boot-anim -memory 2048 -gpu swiftshader_indirect
```
Observed output (exit code 1):
- `FATAL | Not enough space to create userdata partition. Available: 2260.17 MB at /home/shahmdmahi/.android/avd/../avd/Medium_Phone.avd, need 12288.00 MB.`
- `INFO | Increasing RAM size to 4096MB` (host has 7.7Gi RAM total).
- Connected USB phone `ee99c256` (`SM_A500F`) runs Android 7.1.2 (API 25 < `minSdk 26`).
- Therefore connected Android instrumentation tests, cold-start `am start -W` timings, and `dumpsys meminfo` are recorded honestly in `docs/UNVERIFIED.md` (`.github/workflows/instrumented.yml` runs connected tests on KVM GitHub Actions runners once pushed).
