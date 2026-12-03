# Janushan Ice Cream — Premium V5 UI/UX + Business Upgrade

Version: 1.3.0

## Product direction

The app is redesigned around one simple business loop:

**Discover → crave → order → track → return → reward**

The home screen is no longer a collection of empty panels. It now deliberately exposes the actions that move customers toward a purchase while also giving them reasons to return.

## Customer experience improvements

- Royal Blue / White brand-led visual hierarchy with restrained gold accents.
- Full Janushan logo asset used inside the app without cropping.
- Animated milk-inspired background treatment and subtle motion rather than constant aggressive animation.
- Higher-contrast search bar for readability.
- Hero campaign now has a direct **Shop now** call-to-action.
- Quick actions for Pickup, Delivery and Rewards.
- Dedicated Rewards/ScoopPoints tab.
- Dynamic flavour discovery based on the current product catalogue, so catalogue changes can flow into discovery instead of relying on a hard-coded list.
- Promotional campaign cards.
- Latest-order reorder path.
- Persistent mini-cart bar when the cart contains items.
- Signature product section.
- Popular product section.
- Store card with call and map actions.
- Security / delivery / care trust indicators.
- Existing favourites, checkout, order history, bank receipt review and admin features remain in the project.

## Business value

### Conversion
The first screen now has multiple direct paths to ordering and the cart remains visible when a purchase has started.

### Retention
Rewards are elevated into primary navigation. The UX also exposes reorder behaviour so an existing customer does not need to rebuild a frequent order manually.

### Merchandising
Featured products, popular products and promotions are treated as merchandising surfaces rather than plain catalogue rows.

### Operations
Existing admin controls can update catalogue, pricing, stock availability, hero copy, banner, logo, languages, delivery settings, payment methods, announcements and promotions without changing Android source code.

## Important boundary

The Android launcher icon is intentionally **not admin-editable**. It is an application/package asset and changing it requires publishing a new application build. Business content inside the app can be remotely controlled; the packaged application identity cannot safely be treated as runtime business data.

## Competitive patterns adopted

- PickMe Food: clear delivery expectations, self-pickup, promo codes, multiple payment methods and live order support are useful patterns for reducing customer uncertainty.
- McDonald's: deals are surfaced directly in the app and can be connected to mobile orders; rewards and order notifications create repeated engagement.
- Starbucks: order-ahead and loyalty are treated as first-class app behaviours, and scheduled ordering is used to make the app useful for planned visits.
- Baskin-Robbins: the ice-cream-specific app pattern combines mobile ordering, promotions, flavour-of-the-month merchandising and rewards.

These references are used as UX patterns, not copied branding or UI.
