# Janushan Ice Cream – Build Fix 3

## Root cause
`DemoRepositories.kt` uses the DataStore `edit {}` extension, but it was not imported.

Android Studio therefore reported:
- Unresolved reference `edit`
- Cannot infer type for parameter `preferences`
- Cannot infer type for parameter `V`
- downstream return/type mismatch errors

## Fix
Added:

```kotlin
import androidx.datastore.preferences.core.edit
```

No application logic was changed for this fix.

## Also verified
- `AppCheckInstaller.kt` exists only in `src/debug` and `src/release`.
- No `AppDatabase`, `CartDao`, or `RoomCartRepository` source remains.
