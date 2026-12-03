# Premium V5 phone test checklist

Run these manually on the physical Android phone after Gradle sync/build.

## Customer
- Cold launch shows the brand splash and reaches Home quickly.
- Full JIC logo is visible in the launcher and inside the app.
- Home background has subtle motion without blocking text or causing frame drops.
- Search text remains readable on the white search field.
- Hero Shop now opens Menu.
- Pickup, Delivery and Rewards quick actions open the expected destinations.
- Rewards tab loads without empty/blank content.
- Adding the same product twice increases quantity instead of duplicating the line.
- Adding the same product with a different flavour creates a separate cart line.
- Mini-cart appears as soon as the cart has an item and opens Cart.
- Reorder does not add an unavailable product.
- Store phone button opens the dialler.
- Directions works with configured GPS or falls back to address search.
- Offline banner appears only when connectivity is actually unavailable.
- Orders cannot be placed when ordering is paused.
- Product availability and delivery eligibility are respected.

## Admin
- Admin login remains claim-protected in Firebase mode.
- Product add/edit/archive works.
- Price and availability changes appear in customer catalogue.
- Promotion add/edit/toggle works.
- Brand, banner, logo, language and announcement changes propagate.
- Delivery and payment toggles behave correctly at checkout.
- Order status and payment review stay server-authorised.

## Release
- Connect the real `google-services.json`.
- Enable Firebase App Check enforcement for the production app after testing debug/release providers.
- Configure Play Integrity fingerprints.
- Verify Cloud Functions deployment and callable permissions.
- Test on low-end and high-resolution phones.
- Test process death, rotation, offline/online transitions, and cold start.
- Run release AAB build and Play Console pre-launch checks.
