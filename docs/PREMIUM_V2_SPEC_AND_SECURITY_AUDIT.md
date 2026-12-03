# Janushan Ice Cream — Premium App V2 Audit & Implementation Notes

**Review date:** 5 October 2026

## Product direction

The app should not behave like a generic food-ordering template. Janushan already has a strong visual identity: premium ice cream, Royal Blue/Navy, White/Milk, restrained Gold, large product imagery, flavour-led discovery, and the phrase **A Scoop of Happiness**. The mobile experience should turn those brand assets into a fast ordering system rather than an information-heavy catalogue.

## Customer experience target

The intended journey is:

1. Launch → branded splash with restrained milk motion.
2. Home → one strong hero, immediate menu access, featured scoop, flavours and active offers.
3. Menu → search, category filters, product imagery, favourites and one-tap add-to-cart.
4. Product → clear price, flavour choice, quantity and persistent add-to-cart action.
5. Cart → quantity controls, line totals, clear-cart confirmation and transparent checkout hand-off.
6. Checkout → pickup/delivery choice, location-based delivery calculation, supported payment methods only, and clear bank-receipt verification rules.
7. Success/Orders → order number, live status, item breakdown and reorder capability.

## Admin experience target

The admin area is treated as a protected control room rather than a second customer tab. It can manage the live catalogue, availability, promotions, branding, delivery configuration, payment visibility, store information, announcements and emergency order-pause state from inside the app.

Destructive order deletion is intentionally disabled in Firestore. Product removal is modeled as archival instead of destructive deletion.

## Security hardening applied

- Firebase anonymous customer sessions remove the need to force a customer account before checkout while still giving each customer an authenticated UID for order ownership.
- Administrator access remains claim-based (`admin == true`) and uses a dedicated sign-in surface.
- Firebase App Check is installed with Play Integrity for release builds and the debug provider for debug builds.
- Callable functions remain App Check protected for ordering, admin order-status transitions and payment review operations.
- Customer orders cannot be created directly through Firestore; order creation is server-side and re-prices products from the server catalogue.
- Bank receipt OCR is explicitly treated as a screening aid, not proof of payment.
- Firestore prevents customers from editing other users' data and prevents direct customer order writes.
- Direct order deletion has been removed.
- Android cleartext traffic is explicitly disabled.
- Android backup is disabled to reduce unintended persistence of app state.
- Admin order status updates now use the server-side transition validator rather than a direct Firestore update.

## Data integrity hardening applied

### Variant-safe cart

The previous Room cart used `productId` as the primary key. That is unsafe for a product that supports multiple flavour selections because two variants can overwrite each other. The cart now uses a `cartKey` based on product ID + selected flavour, with a Room 1→2 migration so existing carts are preserved.

### Order detail integrity

Firebase order documents now preserve the selected flavour and the Android client parses server-stored line items back into order history.

### Server-side flavour validation

When a product requires flavour selection, the order function checks that the requested flavour is actually one of the server-configured options before accepting the order.

## Branding/UI changes applied

- Stronger Royal Blue/White emphasis while retaining premium Midnight Navy depth.
- Transparent JIC mark is now the canonical in-app logo instead of placing the mark inside an unrelated cream circular container.
- System launch background now matches the brand blue to avoid a white startup flash.
- Splash duration reduced from 1.3 seconds to 0.9 seconds.
- Customer order pause is visible in Home when staff temporarily stop ordering.
- Global add-to-cart behavior respects the same order-pause state.
- A completed order can be used for a safe reorder flow based on the current live product catalogue rather than blindly reusing old prices.
- Language UI no longer contains a dead clickable presentation row.

## Current live website baseline

The live Janushan website currently presents the brand as **Premium Ice Cream • Since 2004**, lists the featured flavours **Strawberry, Mango, Chocolate, Vanilla and Mix Fruit**, and identifies the Nelukkulam, Vavuniya store at **No: 256/4, Kali Kovil Road**. The site currently shows a seven-item starter catalogue and also instructs customers to confirm current availability through phone or WhatsApp, so the mobile app should treat the Firebase catalogue as the operational source of truth rather than hard-coding website content.

## Verification performed in this environment

- JavaScript Cloud Functions syntax check: passed with `node --check`.
- Kotlin domain model + cart-pricing compilation: passed with `kotlinc`.
- Structural brace/parenthesis sanity checks for the main modified Kotlin files: balanced.

A complete Android build cannot honestly be claimed from this environment because the project archive does not contain the Gradle wrapper JAR/distribution needed for a real Gradle sync/build. The final APK/AAB still requires Android Studio/Gradle with the Firebase project configured.

## Mandatory production release checklist

1. Add the real `google-services.json` for the production Firebase project.
2. Enable Firebase Authentication providers required by the business; anonymous auth must be enabled for guest checkout.
3. Assign the `admin` custom claim only to the intended staff accounts.
4. Deploy Firestore rules, Storage rules and Cloud Functions.
5. Enforce App Check in the Firebase console for the production services used by the app; a client-side installer alone is not enforcement.
6. Configure Play Integrity for the production Android app and register the correct SHA-256 fingerprints.
7. Confirm real bank-transfer details before enabling `BANK_TRANSFER`.
8. Keep CARD/ONLINE disabled until a real payment provider is connected and tested end-to-end.
9. Populate the real product catalogue, prices, images and availability.
10. Test on real low-end and mid-range Android phones, slow networks and permission-denied scenarios before publishing.
11. Add automated UI/instrumentation tests before treating the app as production-stable.

## What should not be faked

No design pass can make an app mathematically "flawless." The correct standard is controlled failure: network loss, unavailable products, revoked admin access, duplicate taps, stale prices, denied location permission, invalid receipts and payment configuration errors must all fail safely and explain what the user can do next.
