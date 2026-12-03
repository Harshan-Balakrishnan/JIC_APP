# Janushan Ice Cream – Build Fix 2

## Fix applied
The project had `AppCheckInstaller` declared in both:
- `app/src/main/java/com/janushan/icecream/AppCheckInstaller.kt`
- `app/src/debug/java/com/janushan/icecream/AppCheckInstaller.kt`
- `app/src/release/java/com/janushan/icecream/AppCheckInstaller.kt`

For the debug build, the main + debug declarations were compiled together and caused:

`Redeclaration: object AppCheckInstaller`

The main declaration has been removed. The implementation is now selected by build variant:
- Debug → `src/debug/.../AppCheckInstaller.kt`
- Release → `src/release/.../AppCheckInstaller.kt`

Do not create another `AppCheckInstaller.kt` under `src/main`.

## Android Studio steps
1. Close the old project.
2. Extract this ZIP.
3. Open the extracted `JanushanIceCream_Final` folder.
4. Sync Gradle.
5. Build > Clean Project.
6. Build > Rebuild Project.

The "Start AGP Upgrade Assistant" suggestion is unrelated to the redeclaration error and should not be used to fix it.

## DemoRepositories.kt
The current V2 source contains the DataStore-based cart repository and does not contain the removed Room/AppDatabase/KSP layer. If Android Studio still reports many errors in `DemoRepositories.kt` after the AppCheck redeclaration is fixed, capture the first expanded error under `DemoRepositories.kt`; downstream red markers can be caused by one earlier compile failure.
