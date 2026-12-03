# Build Fix 8 — Customer Account screen

## Root causes fixed

1. `CustomerAccountScreen.kt` used Material 3 `TopAppBar` without opting into `ExperimentalMaterial3Api`.
2. `CustomerAccountScreen.kt` used `JanushanLogo(...)` without importing `com.janushan.icecream.ui.components.JanushanLogo`.

## Fixes

- Added the file-level `ExperimentalMaterial3Api` opt-in.
- Added the missing `JanushanLogo` import.
- Re-ran resource, cross-file private reference, V11 feature, Kotlin delimiter, and archive integrity audits.

## Build note

The final Gradle/AAB build must still be run in Android Studio with the project's configured Android SDK and downloaded Gradle 9.5.0 distribution.
