# Janushan Ice Cream Android App — Project Audit and Verification

Audit date: 2026-10-20  
Input: `JanushanIceCream_APP.zip`  
Scope: source/configuration inspection and checks available in this workspace. This is not a claim of a complete Android device or production audit.

## Executive summary

The supplied project is a Kotlin + Jetpack Compose Android app with Firebase-backed repositories and Cloud Functions, plus a local demo mode. It includes customer browsing/cart/checkout, account flows, order history, admin surfaces, notifications, promotions, scheduled orders, delivery quoting, stock-related controls, and multilingual resource foundations.

The most important release risk was configuration: `USE_FIREBASE=false` was the default and the app has an intentional demo-admin bypass in that mode. The README instructed users to uncomment the Google Services plugin manually, but the app build file did not automatically apply it when Firebase was enabled. This could lead to a release configured against local demo repositories or a Firebase setup that was incomplete. The build configuration now blocks release builds unless Firebase mode is enabled and the real `app/google-services.json` file is present; it also applies the Google Services plugin automatically when configured.

A second issue was order retry idempotency. The Android repository generated a new request ID for every checkout invocation, so retrying after an ambiguous network result could create a second order. It now reuses an idempotency key for the same checkout fingerprint until a successful response is received. The Cloud Function now stores the financial summary in the idempotency record and returns that stored summary on duplicate requests. Transaction retry handling also resets the per-attempt creation flag to reduce duplicate notifications after Firestore transaction retries.

## Architecture observed

- Android: Kotlin, Jetpack Compose, Android Gradle Plugin, Gradle Kotlin DSL.
- UI: `JanushanApp.kt`, `V9Design.kt`, `CustomerAccountScreen.kt`, `AdminDashboard.kt`, reusable components and theme resources.
- State: `AppViewModel.kt`.
- Data: repository interfaces, local demo repositories, Firebase repositories, DataStore-backed cart.
- Backend: Firebase Cloud Functions in `functions/index.js`.
- Security configuration: `firestore.rules`, `storage.rules`, `firebase.json`, and Firestore indexes.
- External services: Firebase Authentication, Firestore, Storage, callable Functions, FCM, App Check, ML Kit OCR, Google Play Integrity for production App Check.
- Firebase production config: not included; only `app/google-services.json.example` is supplied.
- Tests present: four local unit-test files under `app/src/test`.

## Findings and changes

| Priority | Finding | Risk / impact | Action taken | Status |
|---|---|---|---|---|
| P0 | Demo mode defaults to `USE_FIREBASE=false`; the UI/ViewModel intentionally exposes demo-admin behavior in this mode. | A release build could otherwise ship a non-production data path and misleading admin behavior. | Added a release-task guard that fails release builds when Firebase mode is disabled. | Implemented; Gradle execution blocked in this workspace |
| P1 | Firebase setup instructions required a manual plugin edit, and the plugin was not applied by default. | Enabling Firebase alone could leave Google Services resource generation unconfigured. | The Google Services plugin is applied automatically when `USE_FIREBASE=true`; Gradle errors clearly if the real config file is absent. | Implemented; not build-verified |
| P1 | A new checkout request ID was generated for each repository call. | Repeated submission after a timeout/uncertain response could create duplicate orders. | Reuse a SHA-256 checkout fingerprint and persisted request ID until success; clear it only after the callable succeeds. | Implemented; not runtime-verified |
| P1 | Idempotency records stored only order ID, order number, user ID, total, and timestamp. | A duplicate response could omit original subtotal/discount/delivery fee and lead the client to display locally estimated values. | Persisted and returned the order financial summary in the idempotency record. | Implemented; not emulator-tested |
| P2 | Firestore transaction callback's outer `created` flag could retain `true` if the callback were retried after contention. | Potential duplicate “new order” notification in a transaction retry edge case. | Reset `created` at the start of each transaction callback attempt. | Implemented; not concurrency-tested |
| P1 | Production configuration and business data are external prerequisites. | Real orders, delivery fees, product catalogue, payment configuration, App Check, admin claims, and release signing cannot be verified from this ZIP alone. | Documented as external blockers; no credentials or business facts invented. | Blocked pending owner configuration |

## Security and business observations

- Firestore rules deny direct client order creation and restrict order status updates to admins. The intended checkout path is a callable Cloud Function.
- Product and promotion writes require the Firebase admin custom claim in Firestore rules; Storage image writes also require that claim.
- Cloud Functions check authentication and admin claims for sensitive actions and enforce App Check on most callable endpoints.
- The app package contains no real `google-services.json`; production Firebase cannot be exercised here.
- Card/online payment selections are explicitly rejected by the backend until a real gateway is connected. Do not present these as working payment methods.
- Actual delivery coverage, fees, opening hours, bank details, promotions, admin UIDs, privacy policy, account deletion behavior, and signing configuration require real business review.
- Demo data and demo-admin paths remain available for debug/local use. The release guard is a build safety measure, not a substitute for backend authorization or production tests.

## Verification performed

| Check | Result | Notes |
|---|---|---|
| `node --check functions/index.js` | PASS | JavaScript syntax check completed after backend edits. |
| `python tools/validate_v12.py` | PASS | Existing structural checks passed, including selected UI/settings/source markers and wrapper presence. This script does not compile the Android app. |
| `python tools/validate_v11.py` | FAIL (stale check) | The script expects version `1.9.0`; the supplied app declares `2.0.0`. This mismatch is a stale validator expectation, not proof that the app compiles or fails to compile. |
| `./gradlew :app:testDebugUnitTest --no-daemon` | BLOCKED | Gradle attempted to download Gradle 9.5.0, but this workspace cannot resolve `services.gradle.org` (DNS/network unavailable). Unit tests and Android compilation were therefore not executed. |
| Device/emulator smoke test | BLOCKED | No Android device/emulator is attached to this workspace. |
| Firebase Emulator / staging test | BLOCKED | No Firebase project configuration or emulator run was available. |
| Signed release build | BLOCKED | Requires Android SDK/toolchain and real Firebase configuration; do not treat source checks as release verification. |

## Business readiness

| Area | Status | Reason |
|---|---|---|
| Product management | READY WITH LIMITATIONS | UI/repositories and server endpoints exist; real catalogue and Firebase must be configured and tested. |
| Customer browsing/cart | READY WITH LIMITATIONS | Present in source; runtime and device verification still required. |
| Checkout/order creation | READY WITH LIMITATIONS | Server-side callable path and idempotency improvements exist; must test against Firebase Emulator/staging. |
| Payments | BLOCKED | Cash and bank-transfer flows are represented, but real configuration/reconciliation needs testing; card/online gateway is not connected. |
| Order fulfilment | READY WITH LIMITATIONS | Status workflow and delivery/scheduling logic exist; operational rules and real locations/hours must be configured. |
| Customer support | READY WITH LIMITATIONS | Contact actions exist; confirm business phone and support handling. |
| Security | READY WITH LIMITATIONS | Rules/functions contain controls, but deployment, emulator tests, dependency scanning, and a production threat review remain outstanding. |
| Reporting | READY WITH LIMITATIONS | Analytics callable exists; validate totals, date boundaries, and business definitions against actual orders. |
| Maintenance | READY WITH LIMITATIONS | Layered structure and tests exist; CI, monitoring, backup/restore, and operational runbooks remain to be confirmed. |
| Production deployment | BLOCKED | Real Firebase config, App Check, business data, admin claims, privacy disclosures, signing, and release/device testing are outstanding. |

## Required next steps before real customers use it

1. Configure the actual Firebase project and `app/google-services.json`; set `USE_FIREBASE=true`.
2. Deploy and test Firestore rules, Storage rules, indexes, and Cloud Functions in Firebase Emulator/staging.
3. Add tests for same-key concurrent `placeOrder` requests, retry after timeout, price changes, scheduled slot contention, stock confirmation/cancellation, and payment status transitions.
4. Confirm actual product catalogue, delivery coverage/fees, opening hours, bank transfer details, and allowed payment methods.
5. Verify admin custom claims are assigned securely and test customer-to-customer data isolation.
6. Test fresh install, upgrade, checkout, interrupted network, account recovery, notifications, and accessibility on physical Android devices.
7. Configure Play Integrity/App Check for release, privacy policy, account deletion where applicable, Play Data Safety disclosures, signing, crash monitoring, backups, and rollback procedures.
8. Build a signed release candidate and record the actual device/staging test results. Do not call the app error-free until those checks pass.
