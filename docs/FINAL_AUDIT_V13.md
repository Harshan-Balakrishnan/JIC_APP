# Janushan Ice Cream Premium V13 — Final UX / Business Audit

## Fixed in V13
- Checkout contrast and chip/button readability improved on dark surfaces.
- Customer-facing pickup-only products now show a clear PICKUP ONLY badge.
- Product delivery eligibility remains admin-controlled and is enforced at checkout and server-side order validation.
- Admin-selected banner and mascot images are copied into app-private storage immediately, so demo mode no longer relies on fragile `content://` URIs. Firebase mode also uploads both `content://` and `file://` local selections to Firebase Storage before saving Firestore settings.
- Home supports the existing multi-banner carousel with consistent sizing and auto-slide indicators.
- Offer visibility now respects `active`, `startsAt`, and `endsAt` on customer surfaces.
- Admin offer editor now provides explicit start/end date-time selection and prevents an end before the start. New offers default to a seven-day window.
- Offer cards use consistent dimensions and show a live-style deadline label.
- Customer announcement redesigned as a compact, dismissible, non-blocking card with JANU mascot.
- Splash screen uses the Janushan logo plus JANU mascot with subtle motion.
- Order tracking now has a dedicated animated journey hero, progress indicator, status-specific mascot pose, and admin-controlled success mascot.
- ScoopPoints are surfaced during checkout with estimated eligible points and an explicit earning rule. Rewards screen explains the earning lifecycle.
- Admin campaign rows show the offer window and current deadline state.

## Verification
- Existing V12 static validation passes.
- Gradle wrapper remains 9.5.0.
- A full Gradle APK build could not be completed in this sandbox because `services.gradle.org` is unreachable from the environment; no claim of APK build success is made.

## Device acceptance test
1. Build/install with Android Studio.
2. Admin: choose a banner, save, restart app, verify it remains.
3. Admin: choose mascot poses for Home/Offers/Menu/Checkout/Success/Profile/Admin, save, restart, verify each.
4. Admin: create an offer, set start/end, save, verify it appears only during the active window.
5. Admin: mark a product pickup-only, verify customer sees PICKUP ONLY and Delivery is unavailable for a cart containing it.
6. Customer: complete checkout and verify all text/buttons are readable.
7. Customer: follow an order through statuses and verify tracking animation/mascot changes.
8. Customer: verify ScoopPoints explanation and balance update after order completion.
