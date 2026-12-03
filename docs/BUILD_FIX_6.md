# Build Fix 6 — V8 cross-file Kotlin compile fixes

This patch fixes the compile failures reported by Android Studio after V8 import.

## Root causes

1. `V8Background` was declared `private` in `V8Design.kt` but called from `JanushanApp.kt`.
2. `V8Design.kt` used the `Product.isPurchasable` extension without importing it.
3. `Components.kt` referenced `BlueLine`, a private V8-only colour declared in another package/file.

## Fixes

- `V8Background` is now a package-visible composable so `JanushanApp.kt` can call it.
- Added `com.janushan.icecream.domain.model.isPurchasable` import.
- Replaced the cross-file `BlueLine` dependency in `Components.kt` with a local `ProductCardBlueLine` token.

These changes are source-level fixes. A complete Gradle build still needs to be performed in Android Studio because the build environment here cannot download Gradle 9.5.0.
