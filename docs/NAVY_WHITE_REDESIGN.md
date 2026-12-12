# Janushan Ice Cream — Navy & White Storefront Refresh

## Brand decision

Navy blue and white are the official primary JANUSHAN brand colours. This refresh preserves them as the dominant identity. Gold is a restrained premium accent; flavour colours are limited to product photography, small category indicators and supporting decoration.

## Implemented in this branch

- Rebuilt the Material 3 theme tokens in `ui/theme/Theme.kt`.
- Preserved existing public colour names (`MidnightNavy`, `Navy`, `RoyalBlue`, `White`, `Cream`, `MilkSoft`, `Gold`, `Ink`) so current screens continue compiling against the same theme API.
- Set a consistent navy/white Material 3 colour scheme with accessible text/surface roles and a restrained gold/berry accent system.
- Added editorial serif display typography with sans-serif interface typography using Android's built-in font families. No external font dependency or licensing uncertainty was introduced.
- Refreshed the active V10 storefront tokens, white page surfaces, navy hero overlay, hero height and signature/product typography in `ui/V9Design.kt`.
- Refined the active bottom navigation in `ui/JanushanApp.kt`: navy selection, white surface, clearer selected state, larger labels and a minimum 48dp vertical interaction area.
- Removed persistent storage of raw OCR text from bank-transfer receipt submissions in `functions/index.js`. OCR text is still processed transiently to produce the existing automated checks; the order stores the resulting check flags and receipt URL rather than a raw OCR preview.

## Design rules going forward

1. Navy and white remain dominant on every customer and admin screen.
2. Gold is a small premium accent, not a competing primary colour.
3. Product/flavour colours may appear only as supporting details and should not recolour the overall application.
4. Product photography, not gradients, mascots or decorative shapes, should lead the storefront.
5. Keep text readable, interactive targets comfortably tappable and status meanings clear without relying on colour alone.
6. Preserve all current order, stock, payment, reward and Firebase server-authoritative behaviour.

## Verification status

This branch contains source edits only. An Android build, unit tests, Firebase Emulator tests and physical-device visual review have not yet been run in this environment. Do not treat this branch as release-ready until those checks pass.

## Remaining high-priority work

- Inspect and safely separate public customer-facing configuration from private business settings before tightening the currently public settings reads.
- Implement account deletion with a data-retention policy for financial/order records.
- Add automated Firestore and Storage rules tests.
- Review upload content validation and receipt retention policy.
- Complete the admin screen redesign and the remaining customer screen polish.
