# Janushan Ice Cream Premium V8 — Product + UI Upgrade

## Design objective
Move the app from a blue card-based prototype into a branded consumer commerce experience that feels premium, fast, warm and recognisably Janushan.

## Customer UX changes
- New visual system: Royal Blue remains the anchor brand colour, while White/Cream are used for content surfaces so the interface does not become visually monotone.
- New Home hierarchy: brand → search → promotion → order method → offers → loyalty → latest order → signature product → popular products → story → store.
- Floating glass-like bottom navigation with clear selected state.
- Product cards now use large food imagery, stronger price hierarchy, favourite affordance and stock states.
- Rewards screen now communicates progress to the next milestone rather than only showing a balance.
- Orders screen now prioritises the active order and exposes a visible preparation/delivery timeline.
- Profile screen is reduced to account, loyalty, support and controlled business access.
- Offline/paused-order states use animated visibility rather than permanently occupying space.

## Motion principles
- Slow hero image breathing/push-in effect.
- Subtle background drift/bubbles.
- Press-scale interactions on primary content cards.
- Animated loyalty progress.
- Active order timeline pulse.
- Splash logo breathing and milk-splash atmosphere.

Animation deliberately avoids continuous large movements that create visual fatigue or cheapen food photography.

## Brand assets
- Existing full JIC logo is preserved for the app launcher and in-app brand mark.
- Adaptive launcher artwork remains inside a conservative safe area to avoid mask clipping.
- No standalone mascot image was present in the V7 project source used for V8. The UI is structured so a future `janu_mascot.png` can be introduced for empty states, rewards and order success without changing navigation or business logic.

## Business-value priorities implemented in the UI
- Faster path to order.
- Higher visibility for promotions.
- Loyalty retention loop.
- One-tap reorder.
- Order tracking visibility.
- Better store contact and direction access.
- Inventory/stock messaging.

## Admin direction
The existing commerce engine, inventory controls, business analytics, order controls, promotions and settings are retained. V8 also refreshes the Business Command Centre visual hierarchy so high-priority metrics and operational attention items are readable at a glance.

## Production gates still required
1. Build and install the release/debug variants in Android Studio.
2. Connect the real Firebase project and enable Firebase App Check enforcement after debug validation.
3. Populate production products, prices, images, delivery settings and promotions.
4. Complete real payment integration before enabling any non-cash payment method.
5. Add production Firebase emulator/instrumentation tests and physical-device QA on at least one low-end Android device.
6. Verify launcher rendering across several Android launchers because adaptive-icon masks vary by device/OEM.
7. Add the real JANU mascot asset as a dedicated transparent PNG if the brand wants mascot-led onboarding and empty states.
