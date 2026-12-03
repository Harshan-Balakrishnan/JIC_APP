# Janushan Ice Cream Android — v1.2.0 UX Release Notes

## Customer
- Four-tab navigation: Home, Menu, Orders, Profile.
- Single focused Home hero instead of duplicated hero messaging.
- Global "added to cart" feedback.
- Functional favourites.
- Real order detail/timeline.
- Better cart controls, totals and clear-cart confirmation.
- Better empty states.
- More explicit checkout/payment states.
- Supported payment methods only; card/online are shown as not yet connected.
- Bank receipt messaging accurately describes OCR as an aid, not proof of payment.
- WhatsApp, call and directions actions use current Janushan contact/location information.

## Admin
- Dedicated staff/admin sign-in surface for Firebase builds.
- Administrator claim verification remains server-side.
- Admin sign-out added.
- Existing product, promotion, order and settings controls preserved.

## Brand
- Demo catalogue aligned with current website product names/prices.
- Demo product imagery points at the production Janushan product assets.
- Default hero, phone and address match the production brand information.
- Existing navy / cream / gold design system retained.

## Important
This release is source-upgraded but not build-verified in the current environment because Gradle 9.5.0 cannot be downloaded from services.gradle.org here. A local Android Studio build and physical-device QA pass is still required.
