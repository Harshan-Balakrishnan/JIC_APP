# Build Fix 7 — V8 cross-file visibility/import cleanup

The Android Studio build error showed a cascade beginning with `V8Background` and multiple V8 design errors. The project was audited for cross-file Kotlin visibility and imports.

## Fixes

- `V8Background` in `V8Design.kt` is package-visible because it is called from `JanushanApp.kt`.
- `V8Design.kt` explicitly imports `Product.isPurchasable`.
- `Components.kt` no longer references the private `BlueLine` token from `V8Design.kt`; it uses its own local equivalent.
- Removed the invalid/nonexistent `com.janushan.icecream.ui.components.MiniCartBar` import from `V8Design.kt`.
- The existing `MiniCartBar` implementation in `JanushanApp.kt` is now package-visible and can be used by `V8Design.kt`.

## Verification

The repository's static V8 validator passes after these changes. A full Gradle build still has to be run in Android Studio because Gradle 9.5.0 cannot be downloaded from this offline environment.
