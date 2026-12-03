# Janushan Ice Cream — Launcher Icon Notes

The uploaded Janushan logo is used as the source artwork.

The adaptive launcher foreground contains the entire logo scaled into the Android adaptive-icon safe zone. The artwork is not cropped.

Android adaptive icons are rendered with device-specific masks. Android's official guidance defines the inner safe region and recommends keeping essential logo artwork inside that region. See: https://developer.android.com/develop/ui/compose/system/icon_design_adaptive

Because the complete Janushan logo contains text around the perimeter, making it large enough to touch the mask edge would cause clipping on some launchers. The V5 asset therefore prioritises **full-logo visibility over oversized artwork**.
