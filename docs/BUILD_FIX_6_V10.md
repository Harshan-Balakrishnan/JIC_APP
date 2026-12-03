# Janushan Ice Cream V10 — Build Fix 6

This build fixes the compile errors reported by Android Studio in `JanushanApp.kt`.

## Root causes fixed

1. `V10Cream` and `V10Ink` were file-private declarations in `V9Design.kt` but were referenced from `JanushanApp.kt`.
   - The references in `JanushanApp.kt` now use local color literals so the storefront design file is not coupled to private implementation details.
2. `JanushanApp.kt` used `R.drawable.janu_peeking` without importing the application's generated `R` class.
   - Added `import com.janushan.icecream.R`.
3. `JanushanApp.kt` used `TextAlign.Center` without importing `TextAlign`.
   - Added `import androidx.compose.ui.text.style.TextAlign`.
4. Retained the previous V8/V9 fixes for Compose animation imports, `isPurchasable`, App Check variant separation, Room/KSP removal and launcher label.

## Validation

Run from the project root:

```text
./tools/validate_v10_buildfix6.sh
```

The script performs source/resource checks, cross-file private-reference checks, stale Room/KSP checks, App Check variant checks, delimiter balance checks, duplicate top-level declaration checks, launcher label/version checks and required-file checks.

A complete Gradle build still depends on the Android Studio machine having the configured Gradle 9.5.0 distribution and Android dependencies available.
