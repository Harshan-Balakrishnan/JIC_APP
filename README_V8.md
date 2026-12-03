# Janushan Ice Cream — Premium V8

This package builds on Premium V7 Commerce Engine and focuses the next release on consumer-grade visual hierarchy, conversion and retention without removing the existing commerce/security foundation.

### Version
- Version code: 8
- Version name: 1.5.0

### Primary UI entry points
- `ui/V8Design.kt`
- `ui/JanushanApp.kt`
- `ui/components/Components.kt`
- `ui/admin/AdminDashboard.kt`

### Main UX loop
Discover → Search → Product → Cart → Checkout → Track → Reorder → Rewards → Return

### Validation
Use `tools/validate_v8.sh` for source-level validation before the Android Studio rebuild.

## Build Fix 7 / Cross-file Kotlin cleanup
The current V8 source includes an additional cross-file visibility/import cleanup:
- `V8Background` is package-visible because it is called from `JanushanApp.kt`.
- `Product.isPurchasable` is explicitly imported in V8 design code.
- `Components.kt` no longer depends on the private V8-only `BlueLine` token.
- The invalid `ui.components.MiniCartBar` import was removed; the existing `MiniCartBar` in `JanushanApp.kt` is package-visible.
