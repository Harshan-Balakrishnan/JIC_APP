# Janushan Ice Cream — Premium V7 Business Engine

## Purpose
V7 moves the application from a branded ordering prototype toward a business operating system.

## Customer improvements
- ASAP or scheduled ordering with configurable lead time and booking horizon.
- Scheduled time is validated again by the Cloud Function; the client cannot bypass it.
- Product stock warnings and sold-out states.
- Cart quantities are capped when a product is stock-managed.
- Order details show scheduled preparation time.

## Admin improvements
- Business Command Centre with today sales, recent order value, open orders, payment reviews, low stock, out-of-stock, scheduled orders and top product.
- Product editor supports stock tracking and low-stock threshold.
- Scheduled-order control is editable without touching code.

## Operations and integrity
- Stock is checked server-side at order creation and decremented atomically when an order is confirmed.
- Confirming a bank-transfer order requires payment verification first.
- Cancelled confirmed orders restore stock once.
- Completed orders earn ScoopPoints once per order using net merchandise spend (subtotal less discount; delivery fees excluded).
- Reward transactions are idempotent using the order ID as the reward ledger document key.
- Low-stock alerts are pushed to registered admin devices.

## Analytics boundary
The admin dashboard now requests a server-aggregated 30-day business window for sales/order metrics. Inventory warning counts still come from the live product feed. This prevents the UI from pretending the latest-100 order stream is lifetime accounting.

## Next high-value phase
1. Admin-editable weekday/special business hours with schedule-slot generation based on real opening hours.
2. Real delivery dispatch/driver assignment.
3. Reward redemption transactions and referral rewards.
4. Automated UI/integration tests against Firebase Emulator Suite and a production-like staging project.
5. Payment gateway integration only after selecting a real Sri Lankan provider and completing its merchant onboarding.
