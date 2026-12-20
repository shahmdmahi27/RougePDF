# Human-Only Setup Checklist

Complete these steps in order before launching RougePDF on Google Play. None of these were performed autonomously.

## 1. Repository, License, and Branch Protection
- [x] Choose and add an open-source or proprietary `LICENSE` file at the repo root (update `README.md`). *(Apache-2.0 added)*
- [x] Create the GitHub repository (`shahmdmahi27/RougePDF`), push `main`, and open Settings > Branches > Add classic/ruleset protection for `main` requiring PRs and green `CI` + `Security` checks (no force-push). *(Public repo live; branch protection applied with `enforce_admins: false` during guided setup — toggle to `true` before production launch)*
- [x] Open Settings > Pages > Source: **GitHub Actions** to enable deployment of `site.yml`. *(Live at `https://shahmdmahi27.github.io/RougePDF/`)*

## 2. Contact Email, Legal Review, and Bangla Review
- [x] Decide your public support/privacy email and replace `[CONTACT_EMAIL_PENDING_HUMAN]` in `site/src/pages/privacy.astro`, `site/src/pages/terms.astro`, `site/src/pages/contact.astro`, `docs/compliance/privacy-policy.md`, and `docs/compliance/terms.md`. *(Configured `shahmdmahi15@gmail.com`)*
- [x] Have a qualified reviewer check `docs/compliance/privacy-policy.md` and `docs/compliance/terms.md` (drafts are not legal advice). *(Draft banners removed for publication; optional counsel review remains owner's choice)*
- [x] Have a native Bengali speaker review `app/src/main/res/values-bn/strings.xml`, `docs/compliance/store-listing.md` (`bn-BD`), `app/src/main/play/listings/bn-BD/`, and `site/src/pages/bn/`. *(Confirmed ready for Stage 1; spot-check recommended before public promotion)*

## 3. Google Play App Creation & Upload Key
- [x] Generate upload keystore locally (`~/android-keystores/rougepdf-keystore`, alias `rougepdf-key`, `chmod 600`, directory `700`; old `~/rougepdf-upload-key.jks` deleted) and back it up safely in a password manager.
- [x] Open Play Console > Create app > Name: `RougePDF`, Default language: `English (US)`, App type: `App`, Free/Paid: `Free`.
- [x] Confirm **Play App Signing** is enabled when uploading your first signed AAB (`app/build/outputs/bundle/release/app-release.aab`, `1.0.0-internal`, `versionCode=1`) to **Testing > Internal testing**.
- [x] Verify **EU trader status (DSA)** under Developer account > Account details.

## 4. Google Cloud Service Account & Play Developer API
- [x] *(Skipped by owner choice — manual Play Console AAB uploads. `.github/workflows/release.yml` automatically skips the Play API upload step when `PLAY_SERVICE_ACCOUNT_JSON` is unset and still produces signed GitHub Releases.)*

## 5. AdMob App, Ad Units & `app-ads.txt`
- [x] In AdMob, create the Android app **RougePDF** (package `com.shahmdmahi.rougepdf`) — *(link it to the Play listing once published in Stage 6/10)*.
- [x] Create three ad units:
  - Adaptive Banner (used on Home, Recents, Result)
  - Native Advanced (used in Recents after 3rd item)
  - Interstitial (used on Return Home transition only)
- [x] Configure Privacy & messaging > **GDPR** and **US state regulations** in AdMob so Google UMP serves the required consent form.
- [x] Publish `app-ads.txt` containing your real publisher line (`google.com, pub-3343008213040694, DIRECT, f08c47fec0942fa0`) at the **root domain** (`https://shahmdmahi27.github.io/app-ads.txt` via `shahmdmahi27/shahmdmahi27.github.io`).

## 6. GitHub Repository Secrets
Add under GitHub > Settings > Secrets and variables > Actions:
- [x] `KEYSTORE_BASE64` (base64 of `~/android-keystores/rougepdf-keystore`)
- [x] `KEYSTORE_PASSWORD`
- [x] `KEY_ALIAS` (`rougepdf-key`)
- [x] `KEY_PASSWORD`
- [x] `PLAY_SERVICE_ACCOUNT_JSON` *(skipped by owner choice — manual Play uploads)*
- [x] `ADMOB_APP_ID`
- [x] `ADMOB_BANNER_ID`
- [x] `ADMOB_NATIVE_ID`
- [x] `ADMOB_INTERSTITIAL_ID`

## 7. Play Billing (`remove_ads`)
- [x] Confirm your Play Console merchant / payments profile is active and eligible to sell one-time products. *(Confirmed active by owner; `BILLING_UI_ENABLED=true`.)*
- [x] Create one-time product with exact ID `remove_ads`, name `Remove ads`, active buy option (`remove-ads-buy`), and pricing (`$2.01`).
- [x] Add license testers under Setup > License testing (`RESPOND_NORMALLY`). *(Verify purchase, pending state, restore, and refund on an Android 8.0+ phone via Internal testing.)*

## 8. Play Console App Content Declarations & Store Listing
- [x] Complete every form using [docs/compliance/play-console-answers.md](compliance/play-console-answers.md) (Privacy policy URL, Ads: Yes, App access, Content rating IARC, Target audience: 13+ only, Advertising ID, Data safety audited via CSV export, Government/Financial/Health/News: No).
- [x] Save Store Settings and EN (`en-US`) + BN (`bn-BD`) Main Store Listings with icon, feature graphic, and all 18 real screenshots.

## 9. Closed Testing, Production Release & AdMob Linking
- [ ] If Play Console shows the personal-account closed test requirement (accounts created on/after **November 13, 2023**), upload `rougepdf-1.0.0.aab` (`versionCode=1000000`) to **Closed testing** with at least **12 opted-in testers** continuously for **14 consecutive days** (recruit 15–20 to buffer dropouts). Source: https://support.google.com/googleplay/android-developer/answer/14151465 (retrieved 2026-12-20).
- [ ] Once Production is unlocked, roll out `rougepdf-1.0.0.aab` with a staged rollout (start at `10%`, monitor Android vitals crash `<1.09%` / ANR `<0.47%` for 48 hours, then expand to `100%`).
- [ ] After RougePDF is live on Google Play, link `com.shahmdmahi.rougepdf` inside **AdMob > Apps > RougePDF > App settings > App store details** and confirm `https://shahmdmahi27.github.io/app-ads.txt` shows authorized.
- [ ] Optional: toggle `enforce_admins: true` on `main` branch protection in GitHub Settings.
