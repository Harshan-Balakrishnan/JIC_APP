# Janushan Ice Cream — V9 International Build Fix 5

This package fixes the remaining V9 Compose build errors caused by calling `LocalContext.current` from non-composable click lambdas in the Home store card.

The context is now captured once inside the composable and passed to the non-composable intent helpers.

Launcher identity remains `JIC`; the in-app brand remains `JANUSHAN ICE CREAM`.

Version: 1.6.1 (10)

Before shipping, run Sync → Clean → Rebuild in Android Studio and perform a physical-device test.
