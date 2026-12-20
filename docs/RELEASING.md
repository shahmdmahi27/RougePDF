# Releasing RougePDF

## Versioning Convention
- Release tags follow `vMAJOR.MINOR.PATCH` (for example `v1.0.0`).
- `versionName` equals `MAJOR.MINOR.PATCH`.
- `versionCode` is strictly increasing: `MAJOR * 1_000_000 + MINOR * 10_000 + PATCH * 100`.
  - Example: `v1.0.0` -> `1000000`, `v1.0.1` -> `1000100`, `v1.1.0` -> `1010000`.

## Signing (Play App Signing)
Google Play holds the app signing key; CI holds only the **upload key**.
1. Run `./scripts/gen-upload-key.sh` locally (never on CI, never commit the `.jks`).
2. Store the keystore and passwords in an encrypted password manager.
3. Base64-encode the keystore and add the required secrets in GitHub repository settings.

## GitHub Actions Secrets (Names Only)
- `KEYSTORE_BASE64`
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`
- `PLAY_SERVICE_ACCOUNT_JSON`
- `ADMOB_APP_ID`
- `ADMOB_BANNER_ID`
- `ADMOB_NATIVE_ID`
- `ADMOB_INTERSTITIAL_ID`

## Publishing Plugin
Release workflow `.github/workflows/release.yml` uses **Gradle Play Publisher `4.1.2`** (Apache-2.0, AGP 9.x compatible) to publish the AAB and store listing assets to the `internal` track. Track promotion uses `.github/workflows/promote.yml` via manual `workflow_dispatch`.

## Google Play Billing Testing (License Testers & Internal Track)
1. Upload the first signed AAB to Play Console **Internal testing**.
2. Create one-time product ID `remove_ads` under Monetize > Products > One-time products (or In-app products) and activate it with a buy purchase option.
3. Add test Gmail accounts under **Setup > License testing** and set license response to `RESPOND_NORMALLY`.
4. Opt in using the internal testing link on a physical Android device signed in to the tester account.
5. Verify: localized price renders, purchase succeeds and stops ads, reinstall + **Restore purchase** restores ad-free state, slow test card (pending) grants nothing until approved, refund restores ads on next app resume.
6. **Blocker fallback**: If the Play account cannot yet sell one-time products, build with `-Prougepdf.billingUiEnabled=false` so the purchase UI is hidden cleanly while keeping the real Play Billing code compiled.

## GitHub Actions Cost Control (Linux Runners Only)
- All workflows run strictly on `ubuntu-latest` with Gradle caching enabled.
- Estimated minutes per run:
  - `ci.yml`: ~6–10 min
  - `site.yml`: ~2–3 min
  - `security.yml`: ~3–5 min (CodeQL runs only on public repos)
  - `instrumented.yml` (nightly/manual): ~12–18 min
- **Public repos**: unlimited free GitHub Actions minutes on standard Linux runners.
- **Private repos**: 2,000 free Linux minutes/month on GitHub Free; adjust `instrumented.yml` schedule to weekly or manual if nearing the cap.

## Optional Vercel Hosting (Disabled by Default)
Vercel Hobby plan terms restrict use to **non-commercial** projects. Because RougePDF is monetized with ads and an optional purchase, **GitHub Pages is the default hosting path**. Do not deploy `site/` to Vercel Hobby unless you upgrade to a commercial plan or confirm current Vercel terms permit it.
