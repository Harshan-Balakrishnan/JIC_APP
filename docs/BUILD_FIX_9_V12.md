# Janushan Ice Cream — Premium V12 / Build Fix 9

## Critical crash fix

The Menu screen previously placed a `LazyVerticalGrid` inside a `LazyColumn`. That can be measured with an unbounded vertical constraint and can crash the screen when the customer opens Menu. The product catalogue now uses rows inside the parent `LazyColumn`, so Menu and product browsing have one vertical scrolling owner.

## Customer UI improvements

- Menu bottom-navigation icon changed to the Janushan ice-cream icon.
- Offers now has its own safe `Sweet Offers` screen instead of sending customers into the Menu screen.
- Home hero supports up to 8 banner slides with automatic horizontal sliding and indicators.
- Admin can add/remove banner slides; customers see one carousel, not separate banner buttons.
- Added a small dismissible, non-blocking customer heads-up card for time-sensitive messages.
- Checkout readability improved with a dedicated header and checkout mascot.
- Admin Studio readability improved by moving the main settings surface to a light surface and preserving dark surfaces only where intentional.
- Admin order cards now use an explicit white content color on the dark card surface.

## Mascot system

Seven admin-controlled mascot placements are supported:

- Home
- Offers
- Menu
- Checkout
- Success
- Profile
- Admin Studio

Each placement can use a different uploaded image. If no custom image is selected, a built-in Janushan pose is used.

Bundled poses are transparent-background PNGs derived from the mascot images supplied for this build.

## Admin controls

Admin Studio now controls:

- Home banner carousel images
- Mascot image for each supported placement
- Store phone number
- Store address
- Delivery settings
- Minimum order
- Payment methods
- Hero text in English/Tamil/Sinhala
- Customer heads-up title/message and enable/disable switch
- Products, prices, availability, stock and catalogue metadata
- Promotions/offers
- Order state and payment review

## Firebase persistence

The new banner list, mascot placement fields and announcement controls are included in the Firestore settings mapping and branding Storage upload flow.

## Gradle

- Gradle wrapper: 9.5.0
- Gradle daemon toolchain configuration: Java 25
- `local.properties` was removed from the deliverable so it does not contain a machine-specific Android SDK path.

## Verification performed

- Existing V11 validation: PASS
- V12 feature/static audit: PASS
- Menu nested-scroll crash pattern: removed
- Offers route: present
- Banner carousel fields and persistence: present
- Mascot fields and persistence: present
- Required mascot assets: present
- Gradle wrapper 9.5.0: present

## Build limitation

A complete Android APK/AAB build could not be executed in this workspace because the Gradle 9.5.0 distribution is not cached here and outbound access to `services.gradle.org` is unavailable. The source was therefore checked with the project's static validation scripts and Kotlin parsing attempts; those checks did not report syntax errors. Run **Gradle Sync** and `assembleDebug` in Android Studio on the target machine before installing the APK.
