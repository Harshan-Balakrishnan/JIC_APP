# Build Fix 5 — Components.kt isPurchasable

## Root cause
`Components.kt` referenced the `Product.isPurchasable` extension without importing it. Kotlin therefore reported:

`Unresolved reference: isPurchasable`

## Fix
Added the explicit import:

```kotlin
import com.janushan.icecream.domain.model.isPurchasable
```

## Additional V7 hardening
The demo product repository now persists and reloads inventory fields (`stockManaged`, `stockQuantity`, and `lowStockThreshold`) so the offline/demo build does not silently lose inventory configuration after restart.

## Validation
- JavaScript syntax: passed
- Kotlin delimiter sanity: passed
- Legacy Room/KSP removal: passed
- App Check variant separation: passed
- Commerce hooks: passed
- `isPurchasable` import audit: passed

A full Android Studio Gradle compile was not possible in this environment because Gradle 9.5.0 is not cached and external download is unavailable. Android Studio should still perform the final compile/lint/instrumentation verification.
