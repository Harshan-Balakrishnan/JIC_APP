# Janushan Ice Cream — Final Build Fix

This package fixes the compile errors reported in Android Studio:

1. `V9Design.kt` no longer references the private `isPromotionCurrentlyActive()` helper from `JanushanApp.kt`; it has its own local helper.
2. `Components.kt` uses `Icons.Default.Storefront` and explicitly imports `Storefront`.
3. `JanushanApp.kt` uses `Storefront` for the store-pickup icon as well, avoiding the unresolved `Store` symbol.

The project retains the V13 features and structure from the supplied Premium V13 package.

## Verification limitation

A Gradle compilation could not be executed in this environment because the Gradle 9.5.0 distribution is not available locally and external access to `services.gradle.org` is unavailable. Therefore this package is source-corrected but has not been falsely represented as a completed APK build here.

## 2026-10-20 audit hardening

- Release builds now fail early unless Firebase mode is enabled and a real `app/google-services.json` is present. Demo mode remains available for local debug use.
- The Google Services Gradle plugin is applied automatically when `USE_FIREBASE=true`; setup instructions no longer require a manual plugin edit.
- Checkout retries reuse a persisted request key for the same checkout fingerprint until a successful response is received.
- The `placeOrder` Cloud Function stores the order's financial summary in the idempotency record, returns the original summary for duplicate requests, and recovers the summary from the order document for older records when possible.
- Reset the transaction callback's `created` flag on each attempt to reduce duplicate notifications after Firestore transaction retries.
- Verification: `node --check functions/index.js`, `python tools/validate_v12.py`, and custom source guards passed. Android Gradle tests/build remain blocked because this workspace cannot download Gradle 9.5.0 from `services.gradle.org`; no Android compilation or device test is claimed.
