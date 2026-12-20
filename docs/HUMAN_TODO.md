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
- [ ] Run `./scripts/gen-upload-key.sh` locally on your computer and back up the `.jks` file and passwords in a password manager.
- [ ] Open Play Console > Create app > Name: `RougePDF`, Default language: `English (US)`, App type: `App`, Free/Paid: `Free`.
- [ ] Confirm **Play App Signing** is enabled when uploading your first manually built signed AAB to **Testing > Internal testing**.
- [ ] Verify **EU trader status (DSA)** under Developer account > Account details.

## 4. Google Cloud Service Account & Play Developer API
- [ ] In Google Cloud Console, create a project and enable **Google Play Android Developer API**.
- [ ] Create a Service Account and download a JSON key (keep strictly outside git).
- [ ] In Play Console > Users and permissions > Invite new users > enter the service account email > grant **Releases** permission for RougePDF only.

## 5. AdMob App, Ad Units & `app-ads.txt`
- [ ] In AdMob, create the Android app **RougePDF** (package `com.shahmdmahi.rougepdf`) and link it to the Play listing once published.
- [ ] Create three ad units:
  - Adaptive Banner (used on Home, Recents, Result)
  - Native Advanced (used in Recents after 3rd item)
  - Interstitial (used on Return Home transition only)
- [ ] Configure Privacy & messaging > **GDPR** (and US state regulations if applicable) in AdMob so Google UMP serves the required consent form.
- [ ] Publish `app-ads.txt` containing your real publisher line (`google.com, pub-XXXXXXXXXXXXXXXX, DIRECT, f08c47fec0942fa0`) at the **root domain** (`https://shahmdmahi27.github.io/app-ads.txt` via your user site repo `shahmdmahi27/shahmdmahi27.github.io`), NOT only under `/RougePDF/app-ads.txt`.

## 6. GitHub Repository Secrets
Add under GitHub > Settings > Secrets and variables > Actions:
- [ ] `KEYSTORE_BASE64` (base64 of your upload `.jks`)
- [ ] `KEYSTORE_PASSWORD`
- [ ] `KEY_ALIAS`
- [ ] `KEY_PASSWORD`
- [ ] `PLAY_SERVICE_ACCOUNT_JSON` (full JSON text of service account key)
- [ ] `ADMOB_APP_ID`
- [ ] `ADMOB_BANNER_ID`
- [ ] `ADMOB_NATIVE_ID`
- [ ] `ADMOB_INTERSTITIAL_ID`

## 7. Play Billing (`remove_ads`)
- [ ] Confirm your Play Console merchant / payments profile is active and eligible to sell one-time products. *(If blocked, pass `-Prougepdf.billingUiEnabled=false` until approved so no non-functional purchase button ships.)*
- [ ] Create one-time product with exact ID `remove_ads`, name `Remove ads`, active buy option, and pricing.
- [ ] Add license testers under Setup > License testing and test purchase, pending state, restore, and refund on the internal testing track.

## 8. Play Console App Content Declarations
- [ ] Complete every form using [docs/compliance/play-console-answers.md](compliance/play-console-answers.md) (Privacy policy URL, Ads: Yes, App access, Content rating IARC, Target audience: 13+ only, Advertising ID, Data safety, Government/Financial/Health/News: No, Camera permission justification).

## 9. Closed Testing & Production Release
- [ ] If your personal Play developer account was created on or after **November 13, 2023**, run a **Closed testing** track with at least **12 opted-in testers** continuously for **14 consecutive days** (recruit 15–20 to buffer dropouts; internal testing does not count). Source: https://support.google.com/googleplay/android-developer/answer/14151465 (retrieved 2026-12-20).
- [ ] After 14 days, submit the Production access questionnaire and wait for Google review.
- [ ] Tag `v1.0.0` and push tag to trigger `.github/workflows/release.yml`, then promote via `.github/workflows/promote.yml` with a staged rollout (for example `0.1`).
