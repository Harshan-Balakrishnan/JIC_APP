# Janushan Ice Cream Premium V4

## Included in this build
- More visible animated milk splash on the launch screen.
- Dynamic in-app logo and promotional banner from Admin Studio.
- Product-level delivery eligibility (pickup-only products automatically block delivery checkout).
- Product-level flavour settings: fixed flavour, optional flavour choices, and required flavour selection.
- Distance-based delivery calculation using the customer's current GPS location and admin-configured store latitude/longitude, base fee, per-km fee, free-delivery threshold and maximum distance.
- Server-side delivery recalculation so the customer cannot safely manipulate the delivery fee sent by the app.
- Bank transfer/deposit payment flow with receipt upload.
- On-device OCR of the receipt before submission and server-side checks for visible amount, account-number match, date and transaction/reference text.
- Payment submissions remain PENDING_REVIEW. Image/OCR matching is not treated as proof that a receipt is genuine; final verification should be tied to the bank/payment-provider ledger or an approved banking API/webhook.
- Admin payment review actions: VERIFY / REJECT.
- Firebase Admin claim enforcement in the app plus Firestore/Storage rules and App Check for callable backend operations.
- Admin order view reads the complete order collection after the admin claim is verified.

## Production security requirements
1. Replace demo mode with Firebase Authentication.
2. Assign the `admin` custom claim only to trusted administrator accounts.
3. Deploy Firestore and Storage rules.
4. Enable App Check enforcement after registering the production app with Play Integrity. Keep the debug provider only for development. See Firebase's current guidance: https://firebase.google.com/docs/app-check/android/play-integrity-provider
5. For bank-transfer automation, connect verification to the bank/payment provider. OCR can validate visible fields but cannot prove that money actually arrived or that an image is not manipulated.
6. Configure the real store GPS coordinates and delivery policy before launch.
7. Configure real bank details and never hard-code private credentials or banking API secrets in the Android app.
8. Add a real payment gateway before enabling CARD or ONLINE in production.
