# RougePDF

Offline PDF toolkit for Android by **Shah Md. Mahi** (`com.shahmdmahi.rougepdf`).

Every tool is free with no limits, no account, no subscription, and no RougePDF watermark on user output. Documents never leave the device.

## Architecture
Four Gradle modules:
- `:app` — Jetpack Compose Material 3 UI, type-safe Navigation Compose, Hilt DI, Room recents, DataStore settings, CameraX manual scanner, EN/BN localization.
- `:pdf-engine` — UI-free PDF engine wrapping `PdfBox-Android` (Apache-2.0, temp-file streaming) and Android `PdfRenderer` (mutex-protected, memory-class-aware LRU cache).
- `:core-ads` — Google UMP consent management (`4.0.0`) and Google Mobile Ads (`25.6.0`) wrappers (anchored adaptive banner, Recents native ad, policy-capped interstitial).
- `:core-billing` — Google Play Billing Library (`9.2.1`) behind `BillingRepository` for the single non-consumable `remove_ads` product, plus `FakeBillingRepository`.

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) and [docs/DECISIONS.md](docs/DECISIONS.md).

## Important AdMob Warning (Invalid Traffic)
Never tap your own live ads. Debug builds always use Google's official sample app and ad unit IDs. Release builds fail automatically in `:app:verifyReleaseAdIds` if any sample or blank ad ID is present.

## Build and Verify Locally
Ensure JDK 17 is active:
```bash
export JAVA_HOME=/home/shahmdmahi/.jdks/temurin-17
export PATH="$JAVA_HOME/bin:$PATH"

./gradlew spotlessCheck detekt lintDebug testDebugUnitTest :pdf-engine:koverVerify :app:verifyLicenseCompliance assembleDebug
python3 scripts/validate-assets.py
python3 scripts/check-anti-slop.py
```

## Static Website
```bash
pnpm --dir site install --frozen-lockfile
pnpm --dir site build
pnpm --dir site exec html-validate "dist/**/*.html"
python3 scripts/check-links.py site/dist
```

## Release and Compliance
- Release guide, signing, license testers, and CI secrets: [docs/RELEASING.md](docs/RELEASING.md)
- Human-only setup checklist: [docs/HUMAN_TODO.md](docs/HUMAN_TODO.md)
- Compliance documentation: [docs/compliance/](docs/compliance/)
- Verification log: [docs/VERIFICATION.md](docs/VERIFICATION.md)
- Unverified items: [docs/UNVERIFIED.md](docs/UNVERIFIED.md)
- Third-party notices: [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md)

## License
Pending owner selection (see [docs/HUMAN_TODO.md](docs/HUMAN_TODO.md)).
