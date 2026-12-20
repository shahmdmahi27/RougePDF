# Unverified Items

Items that cannot be verified autonomously in this local environment are tracked here explicitly instead of being guessed.

- **Physical API 26+ Android device verification**: Connected Android instrumentation tests passed on the API 36 KVM GitHub Actions emulator (`instrumented.yml` run `50660600049`), and `:pdf-engine` passed on the local API 37 emulator (including 500-page stress). Release-build cold-start timing on real mid-range hardware, CameraX document capture UX, TalkBack audio walkthrough, and 3 GB RAM physical phone stress testing remain to be checked on an Android 8.0+ phone (USB device `ee99c256` is `unauthorized` and previously reported API 25 < `minSdk 26`).
- Google Play Console app creation, first manual AAB upload, and Play App Signing verification (requires owner's Play Console account).
- Live Google AdMob ad serving, fill rates, and real EEA UMP consent form delivery with production publisher ID (requires real AdMob account linked to Play listing and `app-ads.txt` on root domain).
- Live Google Play Billing `remove_ads` purchase, acknowledgement, pending payment transition, and refund revocation against Play servers (requires active payments profile, created one-time product, license testers, and internal test track).
- GitHub Actions automated release/promote workflows (`release.yml`, `promote.yml`) require Play signing & service account secrets (Stages 4–8).
- Google Play closed testing requirement (12 opted-in testers for 14 consecutive days for personal accounts created after 2023-11-13) and production access review.
- Optional formal counsel review of `docs/compliance/privacy-policy.md` and `docs/compliance/terms.md`, and optional native Bengali spot-check.
