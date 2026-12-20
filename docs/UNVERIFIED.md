# Unverified Items

Items that cannot be verified autonomously in this local environment are tracked here explicitly instead of being guessed.

- **Connected Android instrumentation tests (`:pdf-engine:connectedDebugAndroidTest`, `:app:connectedDebugAndroidTest`), cold-start timing (`am start -W`), and `dumpsys meminfo` / 3 GB RAM 500-page stress runtime**: Local AVD `Medium_Phone_API_37.0` failed to boot because `/` (`/dev/sda5`) had only `2260.17 MB` free while the AVD requires `12288.00 MB` for its userdata partition (`FATAL | Not enough space to create userdata partition.`), and the emulator automatically raised RAM to `4096 MB` on a `7.7 GiB` host. The connected USB device `ee99c256` (`SM_A500F`) runs Android `7.1.2` (API `25`), below `minSdk 26`. Both suites are compiled and configured to run on KVM Linux runners in `.github/workflows/instrumented.yml` once pushed to GitHub.
- Google Play Console app creation, first manual AAB upload, and Play App Signing verification (requires owner's Play Console account).
- Live Google AdMob ad serving, fill rates, and real EEA UMP consent form delivery with production publisher ID (requires real AdMob account linked to Play listing and `app-ads.txt` on root domain).
- Live Google Play Billing `remove_ads` purchase, acknowledgement, pending payment transition, and refund revocation against Play servers (requires active payments profile, created one-time product, license testers, and internal test track).
- GitHub Pages live deployment, branch protection rules, Dependabot, gitleaks, CodeQL, and Actions workflow execution on GitHub servers (no remote repo created or pushed autonomously; LICENSE choice belongs to owner).
- Google Play closed testing requirement (12 opted-in testers for 14 consecutive days for personal accounts created after 2023-11-13) and production access review.
- Physical mid-range Android device (API 26+) cold-start timing, CameraX document capture UX, TalkBack audio walkthrough, and 3 GB RAM device stress verification.
- Native Bengali linguistic review of all Bangla UI strings, store listing text, screenshot captions, and website copy.
- Legal review of `docs/compliance/privacy-policy.md` and `docs/compliance/terms.md`.
