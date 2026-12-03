# Janushan Ice Cream — Final Audit & Build Notes

## Result of October 2026 pass

This pass focused on production-minded UX, data integrity and security hardening rather than only cosmetic changes.

### Customer
- Guest checkout is supported through Firebase anonymous authentication.
- Cart feedback remains global and immediate.
- Cart variant identity is flavour-safe.
- Product details keep display localization separate from server-facing product identity.
- Order history reconstructs server-stored line items.
- Reorder uses currently available catalogue products, protecting against stale prices.
- The app visibly handles temporary order pauses.

### Admin
- Admin sign-in remains custom-claim protected.
- Admin order status changes now go through the Cloud Function transition validator.
- Repeated admin navigation no longer creates duplicate order listeners.
- Emergency order pause can be controlled from admin settings.
- Order deletion is disabled; product removal remains archive-based.

### Platform / security
- Release App Check uses Play Integrity; debug uses the debug provider.
- Cleartext HTTP is disabled.
- Android backup is disabled.
- Receipt OCR messaging explicitly avoids claiming that OCR proves payment authenticity.

## Build status

### Verified
- `node --check functions/index.js` — passed.
- `kotlinc` compile of domain model + cart-pricing — passed.
- Structural delimiter checks on the main modified Kotlin files — passed.

### Not verified

A full Gradle build, lint, instrumented test suite, APK, or AAB cannot be honestly claimed in this environment because the source archive is missing the Gradle wrapper JAR/distribution and there is no usable Gradle installation available here.

In Android Studio, configure the production Firebase project and run:

```text
./gradlew test
./gradlew lint
./gradlew assembleDebug
./gradlew assembleRelease
./gradlew bundleRelease
```

Treat any source-only review as pre-build verification, not proof of Play Store readiness.

## Build-stability patch (2026-10-05)

The local cart persistence layer was moved from Room/KSP to Preferences DataStore. The cart is a small client-side cache, while authoritative catalogue prices and order data remain server-side. This removes the Room KSP code-generation dependency that caused the reported `MissingType` failure around `AppDatabase`, and DataStore 1.2.1 is the current stable AndroidX release used here.

## V7 business analytics
- Added `adminGetBusinessAnalytics`, protected by Firebase Auth admin custom claim and App Check.
- Returns server-aggregated 30-day sales/order/payment-review/scheduled-order/top-product metrics.
- Dashboard provides manual refresh plus an automatic refresh on admin entry/status/payment updates.

## V7 final source pass (5 October 2026)
- Fixed a server-side inventory edge case where two flavour variants of the same product could be counted separately during stock validation. Confirmation/cancellation now aggregate quantities by product ID before inventory mutation.
- Added chunked FCM multicast sending so large admin/customer device sets are handled in batches of 500 tokens.
- Added FCM `onNewToken` registration and a protected admin-device unregister path used during admin sign-out.
- Notification taps now support cold-start and already-running/singleTop Activity delivery through `onNewIntent`.
- Added server-side 30-day business analytics callable; the admin dashboard supports automatic entry refresh and manual refresh.
- Made the Firebase reward listener auth-state aware so it can attach correctly after anonymous sign-in instead of permanently stopping on an early unauthenticated state.
- Removed the last stale Room/KSP source references and corrected the `OrderRepository.place` contract to include `promotionId`.
- Added `tools/validate_v7.sh` for repeatable local static checks.

Source-only Kotlin parsing reports no syntax/redeclaration/conflicting-overload/argument-count diagnostics. Android platform/Compose/Firebase symbols cannot be resolved by the standalone compiler without the Gradle dependency graph, so the final Android Studio Gradle build remains the authoritative build check.
