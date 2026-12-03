# Janushan Ice Cream — Android + Firebase

Production-oriented Android Studio project for **Janushan Ice Cream** using Kotlin, Jetpack Compose, Preferences DataStore, Firebase Authentication/Firestore/Storage/Functions/FCM/App Check, multilingual resources (English/Tamil/Sinhala), a secure server-authoritative order backend, and a navy/white premium UI.

The uploaded Janushan artwork is already integrated as the launcher icon and in-app brand artwork.

## 1. Open and run immediately

1. Install current stable Android Studio with JDK 17 support and Android SDK API 37.
2. Extract this folder.
3. Open the **JanushanIceCream** folder in Android Studio.
4. Let Gradle sync.
5. Run the `app` configuration on an Android 8.0+ emulator/device.

The project defaults to **local Demo Mode**, so it can launch without Firebase credentials. Demo mode contains Janushan sample products and a persistent DataStore cart. This is deliberate: Firebase project identifiers and signing secrets cannot be safely fabricated inside a downloadable source archive.

## 2. Production Firebase setup

Before real customers use the app:

1. Create/select the Janushan Ice Cream Firebase project.
2. Register Android app package `com.janushan.icecream`.
3. Download the real `google-services.json` into `app/google-services.json`.
4. In `gradle.properties`, set `USE_FIREBASE=true` (or pass `-PUSE_FIREBASE=true` to Gradle). The Google Services plugin is now applied automatically when Firebase is enabled and the real configuration file exists.
6. Enable Firebase Authentication (Email/Password at minimum), Firestore, Storage, Cloud Functions, FCM and App Check.
7. Configure SHA-256 for the production signing certificate and Play Integrity App Check.
8. Deploy `firestore.rules`, `storage.rules`, indexes and Functions:

```bash
npm install -g firebase-tools
firebase login
cp .firebaserc.example .firebaserc
# edit .firebaserc with your project ID
cd functions
npm install
cd ..
firebase deploy --only firestore:rules,firestore:indexes,storage,functions
```

9. Create real product/business documents. See `docs/FIRESTORE_SAMPLE_DATA.md`.
10. Grant admin custom claims only from a trusted machine. Never ship service-account credentials in the Android app.

## 3. What is included

- Branded navy/white Compose UI and launcher icon.
- Home, Explore, Product Details, persistent Cart, Checkout, Order Success, My Orders, Rewards, Profile and Admin demo screens.
- Preferences DataStore cart persistence.
- Demo/local repositories so the project runs before Firebase configuration.
- Firebase product repository and secure callable checkout integration.
- Cloud Functions for secure order creation, price/product validation, delivery validation, promotions, idempotency, admin product operations, admin order status transitions and FCM notifications.
- Firestore and Storage security rules.
- English, Tamil and Sinhala resource foundations.
- App Check integration (debug provider in debug; Play Integrity in release when Firebase mode is enabled).
- Firebase Messaging service and notification channels.
- Sample unit test.
- Google Play release checklist below.

## 4. Important production gaps you MUST configure with real business data

No source generator can know these facts for Janushan Ice Cream automatically, so the project intentionally does not invent them:

- actual delivery zones and fees;
- minimum-order and free-delivery thresholds;
- branch/pickup address and opening hours;
- ScoopPoints earning/redemption economics;
- real promotion dates/terms;
- Firebase project ID and credentials;
- authorized administrator UIDs;
- Play Console developer/account details;
- privacy-policy contact/retention choices;
- production signing key.

The backend is structured so these values remain server/business-controlled rather than trusted from the Android client.

## 5. Google Play release

The project uses `targetSdk = 36`, matching the Google Play target requirement taking effect 31 August 2026 for new phone/tablet apps and updates. `compileSdk = 37` is used with current Compose/AGP tooling.

Before upload:

1. Set production Firebase and App Check.
2. Replace all development/test products and accounts.
3. Review Firebase rules using Emulator Suite tests.
4. Create a secure upload keystore; never commit it.
5. Increase `versionCode` for every Play upload.
6. Android Studio → Build → Generate Signed Bundle / APK → **Android App Bundle (.aab)**.
7. Test the signed release build on real devices.
8. Prepare Play listing icon/screenshots/feature graphic.
9. Publish a real privacy policy and complete the Play Data Safety form accurately.
10. Implement/verify account deletion requirements for accounts created in-app.
11. Use Internal testing → Closed testing → Production.

## 6. Security rules that should remain true

- Customer devices cannot write product prices, availability or admin fields.
- Customers cannot directly create or alter authoritative order totals/statuses.
- Secure checkout sends product IDs and quantities; Cloud Functions re-read current Firestore product prices.
- Admin actions are checked using Firebase Authentication custom claim `admin=true`.
- Product image writes require admin claim in Storage Rules.
- Reward balances/transactions must remain backend-written.
- FCM is informational; Firestore is the source of truth.
- Never embed a Firebase Admin private key/service account in the APK.

## 7. Project architecture

```text
Compose UI
   ↓
ViewModel
   ↓
Repository interfaces
   ↓
Demo repositories OR Firebase repositories
   ↓
DataStore / Firebase

Secure commerce:
Android → callable Cloud Function → server validation → Firestore → FCM
```

## 8. Admin

The included Android screen is an admin **demo surface**. Production write endpoints are already server-side under `/functions`. Expand the admin Compose editor by calling `adminCreateProduct`, `adminUpdateProduct`, `adminSetProductArchived`, and `adminUpdateOrderStatus`. Keep the backend role checks even if the UI hides admin screens from normal customers.

## 9. Build troubleshooting

- If Gradle cannot find Android SDK 37, install it from Android Studio SDK Manager.
- AGP 9.3 requires Gradle 9.5 and JDK 17; the wrapper/config is prepared for that.
- `USE_FIREBASE=false` is for local demo/debug use only. Release builds are deliberately blocked in this mode because demo repositories include a demo-admin path.
- For a release build, place the real `app/google-services.json` file locally and set `USE_FIREBASE=true`. The Google Services plugin is applied automatically; do not uncomment plugin lines manually.
- If Firebase is enabled without a valid `google-services.json`, Gradle stops with a clear configuration error.
- App Check debug tokens are only for debug builds. Release should use Play Integrity.
- If a Firestore query asks for a composite index, create the indicated index rather than weakening Security Rules.

## 10. Brand name

The official full app/brand name in this project is **Janushan Ice Cream**.


## Premium Admin Studio
The Android admin surface now includes:
- Brand name and tagline editing
- In-app logo replacement
- Home promotional banner replacement
- English/Tamil/Sinhala hero titles and subtitles
- English/Tamil/Sinhala product name, description, flavour and category fields
- Customer language selector
- Pickup/delivery enable/disable controls
- Delivery fee and minimum-order configuration
- Store phone/address
- Cash/card/online payment visibility controls
- Announcement/campaign strip in three languages
- Product add/edit/photo replacement/price/availability/featured/popular/archive
- Campaign creation, editing and activation
- Order status control in the available order feed
- Demo-mode persistence using local device storage
- Firebase Firestore/Storage persistence for products, branding settings and campaigns
- Server-aggregated 30-day admin business analytics callable for sales, order, payment-review and top-product metrics

### Important Android limitation
The actual launcher icon is packaged inside the APK/AAB and cannot be safely replaced at runtime by an admin screen. The supplied JIC transparent logo is already installed as the current launcher icon. A future icon change should be made in the Android resources and then released as a new Play Store version.

### Firebase production notes
For production, configure Firebase Authentication and grant the `admin=true` custom claim only to trusted administrators. Deploy the included Firestore and Storage rules. Delivery orders also require the existing backend address/delivery-zone flow in `functions/index.js`.


## Premium V5 UI

Version 1.3.0 adds the premium home redesign, Rewards tab, dynamic flavour discovery, milk-inspired background motion, hero shopping CTA, persistent mini-cart, reorder affordance and full-logo launcher treatment. See `docs/PREMIUM_V5_UI_UX_AND_BUSINESS.md`.

## Premium V7 Business Engine

Version 1.4.0 adds the business-operating layer on top of the premium customer UI:
- scheduled ASAP or future ordering with server validation and per-slot capacity;
- server-authoritative stock validation, atomic deduction at confirmation and stock restoration on cancellation;
- admin business pulse with recent-window sales/order metrics, low-stock and scheduled-order visibility;
- configurable stock management from the admin product editor;
- promotion minimum-spend/date-window validation and server-side discount recalculation;
- idempotent ScoopPoints earning on completed orders;
- customer/order update notifications with deep links;
- product availability and cart quantity protection against out-of-stock items.

The Android client still intentionally uses a latest-100 order window for the admin business pulse. It must not be treated as lifetime accounting. A production analytics aggregation endpoint is the next major backend step.
