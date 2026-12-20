# Google Play Console App Content Answers

Prepared using official Google Play, AdMob, UMP, and Play Billing docs retrieved `2026-12-20`.

## Core Declarations
- **Privacy Policy URL**: `https://shahmdmahi27.github.io/RougePDF/privacy/` (replace if hosting on custom root domain; ensure reachable with HTTP 200 and updated contact email).
- **Ads**: **Yes**, my app contains ads (Google AdMob).
- **App Access**: All functionality is available without special access or login.
- **Target Audience and Content**: **13–15, 16–17, 18 and over** (explicitly EXCLUDE under-13 age groups so the Google Play Families Policy does not apply).
- **News / Government / Financial / Health Features**: **No** to all.
- **Advertising ID**: **Yes**, used for **Advertising or marketing** and **Analytics / Fraud prevention** via Google AdMob (which also merges Privacy Sandbox permissions `ACCESS_ADSERVICES_AD_ID`, `ACCESS_ADSERVICES_ATTRIBUTION`, and `ACCESS_ADSERVICES_TOPICS`).
- **Foreground Service Declaration**: **Not applicable** (RougePDF does not declare or use any foreground service).
- **Permissions Declaration (`CAMERA`)**: Used solely for the user-initiated **Scan to PDF** tool to photograph document pages locally; images never leave the device.
- **EU Trader Status (DSA)**: Human owner must verify and declare trader vs. non-trader status in Play Console > Developer account > Account details.

## Content Rating (IARC) Questionnaire
- **Category**: Utility, Productivity, Communication, or Other.
- **Violence, sexuality, profanity, controlled substances, gambling**: **No** to all.
- **User-to-user interaction / content sharing with strangers**: **No** (Android system Share sheet only).
- **Shares user's physical location**: **No**.
- **Digital purchases**: **Yes** (one optional non-consumable `remove_ads` purchase).
- **Expected rating**: Everyone / PEGI 3 / USK 0 (adjust AdMob `maxAdContentRating` if IARC returns higher).

## Data Safety Form (Mapped to AdMob, UMP & Play Billing)
Sources:
- https://developers.google.com/admob/android/privacy/play-data-disclosure (retrieved 2026-12-20)
- https://support.google.com/googleplay/android-developer/answer/10787469 (retrieved 2026-12-20)

- **Does your app collect or share any of the required user data types?**: **Yes** (solely due to Google Mobile Ads SDK).
- **Is all of the user data collected by your app encrypted in transit?**: **Yes** (TLS; app sets `cleartextTrafficPermitted="false"`).
- **Do you provide a way for users to request that their data be deleted?**: No developer-held account or document data exists to delete; provide developer contact email for inquiries and note users can reset Advertising ID in Android Settings.
- **Document / file data**: **Not collected, not shared** (all PDF work is strictly local).
- **Data types to declare (Google Mobile Ads SDK automatic behavior)**:
  1. **Location > Approximate location** — Collected: Yes, Shared: Yes, Ephemeral: No, Required: No (not requested after Remove ads / refused consent). Purposes: **Advertising or marketing, Analytics, Fraud prevention, security, and compliance**.
  2. **App activity > App interactions** — Collected: Yes, Shared: Yes. Purposes: **Advertising or marketing, Analytics, Fraud prevention, security, and compliance**.
  3. **App info and performance > Crash logs & Diagnostics** — Collected: Yes, Shared: Yes. Purposes: **Analytics, Fraud prevention, security, and compliance**.
  4. **Device or other IDs > Device or other IDs (Advertising ID)** — Collected: Yes, Shared: Yes. Purposes: **Advertising or marketing, Analytics, Fraud prevention, security, and compliance**.
- **Purchase history (Play Billing)**: Handled by Google Play for the optional `remove_ads` one-time purchase; disclose Financial info > Purchase history if Play Console prompts for third-party billing acknowledgment (no card/bank data ever touches RougePDF).
