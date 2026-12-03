# Janushan Ice Cream — JIC 2.0.0

## Final V11 safety and customer-experience pass

This build is based on the V10 Signature Commerce project and adds a defensive customer account flow, password reset, auth-state synchronisation, guarded external intents, safer notification deep links, resilient repository results, and a transparent in-app JIC logo on the home header.

### Customer
- Guest-first browsing and ordering remains available.
- Guest sessions can be upgraded to email/password without replacing the Firebase UID.
- Sign in, secure account creation, password visibility and password reset are available.
- Orders are re-observed after customer authentication changes.
- Home uses the transparent JIC brand mark.
- JANU mascot is used for account onboarding and empty-order states.

### Reliability
- Phone, Maps, WhatsApp and Share intents are resolved before launch and guarded by exception handling.
- Notification deep-link routes are allow-listed before navigation.
- Customer/admin Firestore observation flows use error recovery instead of allowing a listener failure to kill the feature scope.
- Repository calls made from admin UI are protected against unexpected exceptions.

### Security notes
- Customer accounts use Firebase Authentication.
- Guest-to-account upgrade uses Firebase credential linking to retain the current anonymous UID.
- Firestore user profile writes remain restricted to the authenticated owner and permitted fields.
- Admin access still depends on the server-side `admin` custom claim and existing App Check / callable function protections.

### Verification
- No direct `startActivity(...)` calls remain outside `ExternalActions.kt`.
- No Room/AppDatabase/KSP remnants remain.
- No duplicate AppCheckInstaller declaration remains.
- `app_name` is `JIC`.
- Launcher artwork remains the full JIC logo.
- Kotlin delimiter balance and source-reference audits pass.

A complete Gradle/AAB build still needs to be performed in the developer's Android Studio environment because this workspace cannot download Gradle 9.5.0 or reproduce the user's installed Android SDK/Firebase configuration.
