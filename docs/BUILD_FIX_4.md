# Janushan Ice Cream Premium V6 — Build Fix 4

## Root cause fixed
Android Studio reported three compile errors in `JanushanApp.kt` around `TrustPill` and `RewardMetric`:

- `Expression 'weight' of type 'Float' cannot be invoked as a function`
- `Expression 'weight' of type 'Float' cannot be invoked as a function`
- a cascading `@Composable invocations can only happen from the context of a @Composable function` error

The root cause was that both helper composables used `Modifier.weight(1f)` internally but were declared without the required `RowScope` receiver.

## Fix
The helper declarations are now:

```kotlin
@Composable
private fun RowScope.TrustPill(...)

@Composable
private fun RowScope.RewardMetric(...)
```

This makes `Modifier.weight(1f)` resolve against the surrounding `RowScope` correctly.

## Validation performed
- Confirmed exactly two `AppCheckInstaller.kt` files remain, one in `debug` and one in `release` source sets.
- Confirmed no Room/AppDatabase/CartDao/RoomCartRepository references remain.
- Confirmed no KSP plugin/dependency remains.
- Confirmed `androidx.datastore.preferences.core.edit` is imported for the DataStore cart implementation.
- Confirmed Kotlin source files have balanced raw braces.
- Reviewed all `Modifier.weight(...)` usages in `JanushanApp.kt`; the previously invalid helper-scope usages are now receiver-scoped.
- Confirmed current Material 3 API supports the lambda form of `LinearProgressIndicator(progress = { ... })`.

## Final verification in Android Studio
The final end-to-end verification must still be run on the user's Android Studio installation because this environment cannot download the Gradle 9.5.0 distribution.

Run:

1. `File > Sync Project with Gradle Files`
2. `Build > Clean Project`
3. `Build > Rebuild Project`
4. Install the debug build on the physical device.
5. Exercise Home, Menu, Rewards, Orders, Profile, Cart and Checkout.
