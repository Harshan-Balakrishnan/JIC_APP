# Janushan Ice Cream Android App — Deep UI/UX + Product Audit

Date: 21 September 2026

## Reference brand

The production website positions Janushan as a premium, cinematic Sri Lankan ice-cream brand: dark navy, warm cream, gold accents, large food imagery, flavour-led discovery and restrained motion.

The current website also establishes the following customer-facing facts used by this app:
- Since 2004
- Vavuniya / Nelukkulam location
- No: 256/4, Kali Kovil Road, Nelukkulam, Vavuniya
- Phone: 024 222 6041
- WhatsApp: 077 601 5041
- Featured flavours: Strawberry, Mango, Chocolate, Vanilla and Mix Fruit

## Problems found in the uploaded app

### Customer UX
1. Home had two competing hero sections. The second hero repeated the first instead of moving the user toward ordering.
2. Five bottom-navigation destinations were too many for the actual feature depth; Rewards was largely informational and had no complete earn/redeem flow.
3. Product discovery was visually attractive but the add-to-cart action had no immediate global feedback.
4. Cart was functional but lacked line totals, a clear item count, a clear-cart action and a checkout explanation.
5. Order history was only a compact summary; there was no order detail/timeline.
6. Profile contained presentation-only rows for addresses and notifications.
7. Firebase admin access had no dedicated sign-in surface.
8. Checkout exposed card/online payment options even though the project explicitly rejects those gateways until a provider is connected.
9. Bank receipt copy overstated what OCR proves.
10. Demo catalogue did not match the current website catalogue/pricing.
11. Product images were absent from demo catalogue, causing generic emoji placeholders.
12. Category state could remain active when a flavour search was launched from Home, producing confusing empty results.

### Admin UX
1. Admin Studio was one long mixed stream of settings, orders, promotions and products.
2. Staff access was not clearly separated from customer profile navigation.
3. The admin surface needed stronger hierarchy and safer authentication boundaries.

### Engineering / architecture
1. `JanushanApp.kt` remains too large and should eventually be split by feature.
2. Room cart identity is still based on `productId`; multi-flavour variants can collide. This remains a production migration item.
3. Demo/Firebase flows still require real-device validation.
4. Payment gateway integrations for CARD/ONLINE are intentionally not complete.

## Improvements implemented in this pass

### October 2026 hardening pass
- Guest customer sessions now use Firebase anonymous authentication so checkout is not blocked by a missing customer login.
- Cart identity now includes selected flavour, preventing variant collisions in Room.
- Existing Room carts migrate from schema v1 to v2 without silently dropping stored items.
- Firebase orders preserve selected flavour data and parse server-stored line items back into order details.
- Ordering can be paused centrally through the admin-configured business closure state.
- Firestore order deletion is disabled to reduce accidental/destructive admin actions.
- App backup is disabled because local app data contains cart/session state.
- Brand palette was tightened around Royal Blue, White and restrained Gold accents; the transparent JIC logo is now the canonical in-app mark.

- Reworked customer navigation to Home / Menu / Orders / Profile.
- Removed the duplicate secondary hero and replaced it with a focused ordering CTA.
- Added global cart feedback through a snackbar event stream.
- Added a functional Favourites screen.
- Replaced dead Profile rows with real actions for favourites, language, WhatsApp, phone and directions.
- Added a dedicated Firebase staff/admin sign-in screen using an administrator claim.
- Added admin sign-out.
- Added order-detail screens with item breakdown and status timeline.
- Reworked the cart with line totals, quantity controls, delete actions, clear-cart confirmation and checkout guidance.
- Hardened checkout so only currently supported payment methods are selectable.
- Clarified bank-receipt OCR limitations.
- Added better empty states and hierarchy.
- Synced demo catalogue names/prices to the current website catalogue.
- Added website product image URLs to the demo catalogue.
- Improved brand defaults: hero copy, address and phone.
- Preserved the existing navy/cream/gold Janushan visual language while reducing unnecessary visual repetition.

## Remaining production work

- Split `JanushanApp.kt` into feature files.
- Add a real Room migration for flavour/variant cart keys.
- Add authenticated customer accounts if customer-specific cloud history/favourites are required.
- Connect an actual card/online payment provider before enabling those methods.
- Add automated UI/instrumentation tests.
- Validate Firebase rules, App Check, Storage rules and admin claims in a production Firebase project.
- Test on physical Android devices at small/large phone sizes and Android 13+.
- Confirm the live product catalogue and prices with the business before publishing; website content can change.

## Build status

The source was statically upgraded, but this environment does not contain a Gradle distribution or the Gradle wrapper JAR, so a genuine Android compilation cannot be claimed here. Run:

```bash
./gradlew test
./gradlew lint
./gradlew assembleDebug
./gradlew assembleRelease
./gradlew bundleRelease
```

Do not treat a source-level review as proof of a Play-ready APK/AAB.
