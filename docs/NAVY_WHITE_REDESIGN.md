# Janushan Ice Cream — Navy & White Storefront Refresh

## Brand decision

Navy blue and white are the official primary JANUSHAN brand colours. This refresh preserves them as the dominant identity. Gold is a restrained premium accent; flavour colours are limited to product photography, small category indicators and supporting decoration.

## Implemented in this branch

### Design system

- Rebuilt the Material 3 theme tokens in `ui/theme/Theme.kt`.
- Preserved the existing public colour names so current screens continue compiling against the same theme API.
- Established a navy/white Material 3 colour scheme with readable text/surface roles and restrained gold/berry accents.
- Added editorial serif display typography with sans-serif interface typography using Android's built-in font families; no external font dependency was introduced.
- Refined the shared shape system.

### Customer storefront

- Refreshed the active V10 storefront page and card surfaces to a clean white / pale-blue neutral foundation with navy brand moments.
- Reworked the hero banner with stronger navy contrast, a larger photographic stage, restrained gold promotion treatment, brand heritage line and animated mascot.
- The hero can fall back to the first purchasable featured product image when no configured banner image is available; configured banner images remain preferred.
- The home page now places the hero, live catalogue-derived flavour/category rail, search, bestsellers and signature product in a clearer discovery order. The signature product is excluded from the bestseller rail to avoid repeating the same item.
- Hero title and subtitle respect configured Tamil and Sinhala variants when available.
- Added a dynamic flavour/category discovery rail sourced from purchasable catalogue products. Selecting a tag uses the existing search callback.
- Reordered the home journey around brand hero, discovery, search and popular products.
- Removed duplicate pickup/delivery shortcuts because both previously navigated to the same menu and did not actually set fulfilment mode.
- Increased popular product card width and image height for better product photography.
- Added a dedicated navy signature-product panel with product image, description, price and a product-details action.
- Preserved existing favourites, product detail navigation, cart addition, offers, rewards, latest-order tracking, announcements and store contact/directions.

### Navigation

- Refined the active bottom navigation: navy selection, white surface, clearer selected state, larger labels and a minimum 48dp vertical interaction area.

### Receipt privacy

- Stopped retaining raw OCR text from bank-transfer receipt submissions in order documents.
- OCR text is still processed transiently to produce the existing automated checks. The order retains the resulting check flags and receipt URL; final payment confirmation still requires bank-side verification.

### CI

- Added `.github/workflows/android-ci.yml` to run Android debug unit tests and assemble a debug APK on pushes to main/feature branches and pull requests to main.
- The workflow uses demo mode for debug builds; it does not need or commit Firebase configuration.
- The project keeps its existing default compile SDK setting. CI uses the published Android API 36 platform via the `CI_COMPILE_SDK=36` Gradle override because the hosted SDK repository did not offer API 37 during the first CI setup attempts.
- A successful run uploads a temporary debug APK artifact for review.

## Verification status

- The source edits and branch tree were inspected after changes.
- The CI workflow has been added and its initial SDK setup issues were corrected. The latest build-and-test run is pending; do not claim build success until it completes.
- No Firebase Emulator tests or physical-device visual review have yet been run.
- No production deployment, release build or Play Store release was performed.
- This draft branch is not release-ready until CI, Firebase rules tests and device review pass.

## Remaining high-priority work

- Inspect and safely separate public customer-facing configuration from private business settings before tightening currently public settings reads.
- Implement account deletion with an approved data-retention policy for financial/order records.
- Add automated Firestore and Storage rules tests.
- Review upload content validation and receipt retention policy.
- Complete the remaining admin and customer screen redesigns.
