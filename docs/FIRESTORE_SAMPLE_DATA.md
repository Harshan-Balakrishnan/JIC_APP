# Firestore sample documents

Create these documents after connecting Firebase.

## products/waffle_boat
```json
{
  "name": "Waffle Boat",
  "description": "Two generous scoops in a crisp waffle boat with premium toppings.",
  "price": 250,
  "flavour": "Mixed",
  "category": "Waffle",
  "imageUrl": "",
  "available": true,
  "featured": true,
  "popular": true,
  "archived": false,
  "displayOrder": 1,
  "deliveryAvailable": true,
  "flavourRequired": false,
  "flavourOptions": [],
  "stockManaged": false,
  "stockQuantity": 0,
  "lowStockThreshold": 5
}
```

## business_config/delivery
```json
{
  "deliveryEnabled": true,
  "pickupEnabled": true
}
```

## business_config/hours
```json
{
  "acceptingOrders": true,
  "timeZone": "Asia/Colombo",
  "temporaryClosureMessage": "",
  "slotIntervalMinutes": 30,
  "preparationLeadMinutes": 30,
  "advanceBookingDays": 3,
  "slotIntervalMinutes": 30
}
```

Delivery fees, zones, opening hours and reward economics must be set to Janushan Ice Cream's actual business policy before launch. Do not copy example prices/fees into production without approval.
