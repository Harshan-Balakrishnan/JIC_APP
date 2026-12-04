# Android ERP catalogue preview

## Preferred transport: direct ERP API

The direct API preview is read-only and does not require the website and Android app to share a Firebase project. It fetches the versioned publication from the ERP-owned endpoint:

GET /api/public/catalogue.php

The ERP server is authoritative for product name, current LKR price and location availability. Android's local demo product records are used only for presentation metadata such as image, flavour description and display ordering. The owner-maintained Android product-ID to ERP SKU/location bindings must match the app's product IDs exactly.

Build a debug-only preview with:

    gradle :app:assembleDebug -PUSE_ERP_API_PREVIEW=true -PERP_API_BASE_URL=https://your-staging-erp.example

The base URL must be an HTTPS origin only. Do not put credentials, paths, query strings, tokens or secrets in the URL. The feature is disabled by default, and release builds are blocked if either ERP preview mode is enabled.

In API preview mode:
- stale, malformed, missing or unreachable ERP data produces an empty catalogue;
- no cached price or stock state is shown as current;
- each product is marked preview-only and cannot be added to the cart;
- legacy order placement, order updates, receipt submission and payment review are blocked;
- product administration remains read-only;
- no Firebase rules or production data are changed.

The ERP endpoint itself remains disabled until the owner configures exact allowed website origins, private mapping/binding files and upstream rate limiting on an isolated staging server.

## Legacy Firestore emulator preview

The older Firestore preview remains available only for compatibility testing. Use -PUSE_FIREBASE=true -PUSE_ERP_PREVIEW=true in a debug/staging build only. Do not confuse that project-local Firestore experiment with the final cross-channel integration. The website and Android Firebase projects are separate.

The publisher under functions/tools accepts an ERP export and bindings. Two arguments validate only; --apply requires both a loopback Firestore emulator and a synthetic demo-jic project. No cloud publish option exists.

## Order service status

The ERP repository already contains a disabled-by-default public order API, explicit Firebase project identity verification, order idempotency, branch stock holds, staff bank-payment verification and ERP sale fulfilment. These server components are under review and are not yet enabled for customer traffic. Android does not call them yet. The API is initially pickup-only and must not be used for delivery, cash-on-delivery, online card payments or receipt uploads until those workflows are implemented and tested.

Required before any commercial rollout: a non-production Firebase project for Android, a matching ERP project allowlist, exact SKU/location mappings, isolated staging database migration, API edge rate limiting, Android device acceptance, payment/reconciliation tests, and owner approval.
