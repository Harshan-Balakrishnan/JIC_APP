const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { initializeApp } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
const { getFirestore, FieldValue, Timestamp } = require("firebase-admin/firestore");
const { getMessaging } = require("firebase-admin/messaging");
const { getStorage } = require("firebase-admin/storage");
const { MAX_RECEIPT_BYTES, receiptPathFor, receiptDigest, reviewIntent, orderAmountMinor } = require("./payment-evidence.cjs");
const { validRequestId, fingerprintCheckout, matchingFingerprint } = require("./checkout-idempotency.cjs");
const { validateBusinessSettings } = require("./business-settings.cjs");
const { blocksCheckout } = require("./publication-v1.cjs");
initializeApp();
const db = getFirestore();

function requireAuth(request) {
  if (!request.auth) throw new HttpsError("unauthenticated", "Authentication required.");
  return request.auth.uid;
}
function requireAdmin(request) {
  requireAuth(request);
  if (request.auth.token.admin !== true) throw new HttpsError("permission-denied", "Administrator access required.");
}
function int(v, fallback=0) { const n=Number(v); return Number.isInteger(n)?n:fallback; }
function aggregateOrderItems(items) {
  const totals = new Map();
  for (const item of (Array.isArray(items) ? items : [])) {
    const productId = String(item?.productId || "").trim();
    const quantity = int(item?.quantity, 0);
    if (!productId || quantity <= 0) continue;
    totals.set(productId, (totals.get(productId) || 0) + quantity);
  }
  return [...totals.entries()].map(([productId, quantity]) => ({ productId, quantity }));
}

async function audit(adminUid, action, targetId, changes={}) {
  await db.collection("admin_audit_logs").add({adminUid, action, targetId, changes, createdAt: FieldValue.serverTimestamp()});
}

async function userTokens(uid) {
  const snap=await db.collection("users").doc(uid).collection("devices").get();
  return snap.docs.map(d=>d.data().token).filter(Boolean);
}
async function sendToTokens(tokens, data) {
  if(!tokens.length) return;
  try {
    const messaging = getMessaging();
    for (let i = 0; i < tokens.length; i += 500) {
      await messaging.sendEachForMulticast({tokens: tokens.slice(i, i + 500), data});
    }
  } catch(e) { console.error("FCM send failed", e.message); }
}
async function notifyUser(uid, title, body, data={}) { await sendToTokens(await userTokens(uid), {title, body, ...data}); }
async function notifyAdmins(title, body, data={}) {
  const users=await db.collection("admin_devices").get();
  let tokens=[];
  for(const u of users.docs){ const d=await u.ref.collection("devices").get(); tokens.push(...d.docs.map(x=>x.data().token).filter(Boolean)); }
  await sendToTokens(tokens,{title,body,...data});
}

exports.registerDevice = onCall({enforceAppCheck:true}, async request => {
  const uid=requireAuth(request); const token=String(request.data?.token||"").trim(); const deviceId=String(request.data?.deviceId||"").trim(); const language=String(request.data?.language||"en");
  if(!token||!deviceId) throw new HttpsError("invalid-argument","Invalid device registration.");
  await db.collection("users").doc(uid).collection("devices").doc(deviceId).set({token,platform:"android",language,updatedAt:FieldValue.serverTimestamp()},{merge:true});
  return {success:true};
});
exports.unregisterDevice = onCall({enforceAppCheck:true}, async request => {
  const uid=requireAuth(request); const deviceId=String(request.data?.deviceId||"").trim();
  if(!deviceId) throw new HttpsError("invalid-argument","Missing device ID.");
  await db.collection("users").doc(uid).collection("devices").doc(deviceId).delete(); return {success:true};
});
exports.registerAdminDevice = onCall({enforceAppCheck:true}, async request => {
  requireAdmin(request); const uid=request.auth.uid; const token=String(request.data?.token||"").trim(); const deviceId=String(request.data?.deviceId||"").trim();
  if(!token||!deviceId) throw new HttpsError("invalid-argument","Invalid device registration.");
  await db.collection("admin_devices").doc(uid).collection("devices").doc(deviceId).set({token,updatedAt:FieldValue.serverTimestamp()},{merge:true}); return {success:true};
});
exports.unregisterAdminDevice = onCall({enforceAppCheck:true}, async request => {
  requireAdmin(request);
  const deviceId = String(request.data?.deviceId || "").trim();
  if (!deviceId) throw new HttpsError("invalid-argument", "Missing device ID.");
  await db.collection("admin_devices").doc(request.auth.uid).collection("devices").doc(deviceId).delete();
  return {success:true};
});


async function activePromotion(promotionId, subtotal, items) {
  if(!promotionId) return {discount:0,promotionId:null,promotionTitle:null};
  const snap=await db.collection("promotions").doc(promotionId).get(); if(!snap.exists) throw new HttpsError("failed-precondition","Promotion no longer exists.");
  const p=snap.data(); const now=Date.now(); const start=p.startsAt?.toMillis?.() ?? Number(p.startsAt||0); const end=p.endsAt?.toMillis?.() ?? Number(p.endsAt||Number.MAX_SAFE_INTEGER);
  if(p.active!==true||now<start||now>end) throw new HttpsError("failed-precondition","Promotion is not active.");
  if(subtotal<int(p.minimumSpend)) throw new HttpsError("failed-precondition","Minimum spend not reached.");
  const productIds=Array.isArray(p.productIds)?p.productIds:[]; const categories=Array.isArray(p.categories)?p.categories:[];
  let eligible=items.filter(i => (!productIds.length&&!categories.length)||productIds.includes(i.productId)||categories.includes(i.category)).reduce((s,i)=>s+i.lineTotal,0);
  const promotionType=String(p.type||"PERCENTAGE").toUpperCase();
  const promotionValue = Number.isFinite(Number(p.value)) ? int(p.value) : int(p.percentage);
  let discount=0; if(promotionType==="PERCENTAGE") discount=Math.floor(eligible*Math.min(100,Math.max(0,promotionValue))/100); else discount=Math.max(0,promotionValue);
  discount=Math.min(discount,eligible);
  return {discount,promotionId:snap.id,promotionTitle:String(p.title||"")};
}

async function resolveDelivery(uid, addressId, discountedSubtotal, latitude=null, longitude=null) {
  const cfg=(await db.collection("business_config").doc("delivery").get()).data()||{};
  if(cfg.deliveryEnabled!==true) throw new HttpsError("failed-precondition","Delivery is currently unavailable.");
  let address={};
  if(addressId){ const a=await db.collection("users").doc(uid).collection("addresses").doc(addressId).get(); if(!a.exists) throw new HttpsError("failed-precondition","Delivery address not found."); address=a.data()||{}; }
  const lat=Number(latitude ?? address.latitude); const lng=Number(longitude ?? address.longitude);
  const storeLat=Number(cfg.storeLatitude); const storeLng=Number(cfg.storeLongitude);
  let distance=0;
  if(Number.isFinite(lat)&&Number.isFinite(lng)&&Number.isFinite(storeLat)&&Number.isFinite(storeLng)&&storeLat!==0&&storeLng!==0){
    const toRad=x=>x*Math.PI/180; const dLat=toRad(lat-storeLat); const dLng=toRad(lng-storeLng); const a=Math.sin(dLat/2)**2+Math.cos(toRad(storeLat))*Math.cos(toRad(lat))*Math.sin(dLng/2)**2; distance=6371*2*Math.atan2(Math.sqrt(a),Math.sqrt(1-a));
  } else if(Number(cfg.deliveryMaxKm)>0){
    throw new HttpsError("failed-precondition","Customer location is required for delivery.");
  }
  const maxKm=Number(cfg.deliveryMaxKm||0); if(maxKm>0&&distance>maxKm) throw new HttpsError("failed-precondition","We don't currently deliver to this location.");
  const minimum=int(cfg.minimumOrder||0); if(discountedSubtotal>0 && discountedSubtotal<minimum) throw new HttpsError("failed-precondition",`Minimum order for delivery is Rs. ${minimum}.`);
  const freeAbove=int(cfg.deliveryFreeAbove||0); let fee=0; if(freeAbove>0&&discountedSubtotal>=freeAbove) fee=0; else fee=Math.max(int(cfg.deliveryFee||0),int(cfg.deliveryBaseFee||0)+Math.ceil(distance*Number(cfg.deliveryPerKm||0)));
  return {deliveryFee:fee,deliveryDistanceKm:Number(distance.toFixed(2)),deliveryAddress:{recipientName:String(address.recipientName||""),phoneNumber:String(address.phoneNumber||""),addressLine:String(address.addressLine||""),city:String(address.city||""),notes:String(address.notes||"")},latitude:Number.isFinite(lat)?lat:null,longitude:Number.isFinite(lng)?lng:null};
}

async function businessOpen(fulfilment) {
  const cfg=(await db.collection("business_config").doc("hours").get()).data()||{};
  if(cfg.acceptingOrders===false) throw new HttpsError("failed-precondition",cfg.temporaryClosureMessage||"Orders are temporarily paused.");
  // The global pause is authoritative here; scheduled timestamps are additionally validated for lead time, horizon and slot capacity.
  const delivery=(await db.collection("business_config").doc("delivery").get()).data()||{};
  if(fulfilment==="PICKUP"&&delivery.pickupEnabled===false) throw new HttpsError("failed-precondition","Pickup is unavailable.");
  if(fulfilment==="DELIVERY"&&delivery.deliveryEnabled===false) throw new HttpsError("failed-precondition","Delivery is unavailable.");
}

exports.getDeliveryQuote = onCall({enforceAppCheck:true}, async request => {
  const uid=requireAuth(request); const latitude=Number(request.data?.latitude); const longitude=Number(request.data?.longitude);
  if(!Number.isFinite(latitude)||!Number.isFinite(longitude)) throw new HttpsError("invalid-argument","Valid customer location is required.");
  const result=await resolveDelivery(uid,null,0,latitude,longitude); return {deliverable:true,fee:result.deliveryFee,distanceKm:result.deliveryDistanceKm,message:result.deliveryFee===0?"Free delivery":"Delivery available."};
});

exports.adminGetBusinessAnalytics = onCall({enforceAppCheck:true}, async request => {
  requireAdmin(request);
  const data = request.data || {};
  const days = Math.min(90, Math.max(1, int(data.days, 30)));
  const now = Date.now();
  const from = Number.isFinite(Number(data.fromMillis)) ? Number(data.fromMillis) : now - days * 24 * 60 * 60 * 1000;
  const to = Number.isFinite(Number(data.toMillis)) ? Number(data.toMillis) : now;
  if (from >= to || to - from > 90 * 24 * 60 * 60 * 1000) throw new HttpsError("invalid-argument", "Analytics range must be between 1 and 90 days.");

  const snap = await db.collection("orders")
    .where("createdAt", ">=", Timestamp.fromMillis(from))
    .where("createdAt", "<=", Timestamp.fromMillis(to))
    .orderBy("createdAt", "desc")
    .limit(10000)
    .get();

  const orders = snap.docs.map(d => d.data() || {});
  const active = orders.filter(o => String(o.status || "") !== "CANCELLED");
  const open = active.filter(o => !["COMPLETED", "CANCELLED"].includes(String(o.status || "")));
  const pendingPayments = orders.filter(o => ["PENDING_REVIEW", "AWAITING_RECEIPT"].includes(String(o.paymentStatus || "")));
  const parts = new Intl.DateTimeFormat("en-CA", {timeZone:"Asia/Colombo", year:"numeric", month:"2-digit", day:"2-digit"}).formatToParts(new Date(now));
  const dateParts = Object.fromEntries(parts.filter(x => x.type !== "literal").map(x => [x.type, x.value]));
  const todayMs = Date.parse(`${dateParts.year}-${dateParts.month}-${dateParts.day}T00:00:00+05:30`);
  const today = active.filter(o => { const t = o.createdAt?.toMillis?.() ?? Number(o.createdAt || 0); return t >= todayMs; });
  const sales = active.reduce((sum, o) => sum + Math.max(0, int(o.total, 0)), 0);
  const todaySales = today.reduce((sum, o) => sum + Math.max(0, int(o.total, 0)), 0);
  const scheduled = active.filter(o => String(o.timingType || "ASAP") === "SCHEDULED");
  const productUnits = new Map();
  for (const order of active) for (const item of (Array.isArray(order.items) ? order.items : [])) {
    const name = String(item.productName || item.productId || "Unknown product");
    const qty = Math.max(0, int(item.quantity, 0));
    productUnits.set(name, (productUnits.get(name) || 0) + qty);
  }
  const top = [...productUnits.entries()].sort((a,b) => b[1] - a[1])[0] || ["No sales yet", 0];
  return {
    fromMillis: from,
    toMillis: to,
    orderCount: orders.length,
    todayOrders: today.length,
    todaySales,
    openOrders: open.length,
    pendingPayments: pendingPayments.length,
    rangeSales: sales,
    averageOrderValue: active.length ? Math.floor(sales / active.length) : 0,
    scheduledOrders: scheduled.length,
    topProductName: top[0],
    topProductUnits: top[1]
  };
});

exports.placeOrder = onCall({enforceAppCheck:true}, async request => {
  const uid = requireAuth(request);
  const data = request.data || {};
  const items = Array.isArray(data.items) ? data.items : [];
  const fulfilment = String(data.fulfilmentType || "");
  const timingType = String(data.timingType || "ASAP").toUpperCase();
  const scheduledStartAt = data.scheduledStartAt == null ? null : Number(data.scheduledStartAt);
  const requestId = String(data.requestId || "").trim();

  if (!items.length || items.length > 50) throw new HttpsError("invalid-argument", "Invalid cart.");
  if (!["PICKUP", "DELIVERY"].includes(fulfilment)) throw new HttpsError("invalid-argument", "Invalid fulfilment type.");
  if (!["ASAP", "SCHEDULED"].includes(timingType)) throw new HttpsError("invalid-argument", "Invalid order timing.");
  if (!validRequestId(requestId)) throw new HttpsError("invalid-argument", "Invalid request ID.");
  const fingerprint = fingerprintCheckout(data);

  const idem = db.collection("order_requests").doc(`${uid}_${requestId}`);
  const existing = await idem.get();
  if (existing.exists) {
    const prior = existing.data() || {};
    if (!matchingFingerprint(prior, fingerprint)) throw new HttpsError("already-exists", "This request ID belongs to a different checkout.");
    // Older idempotency records may not contain the full financial summary;
    // recover it from the authoritative order document when possible.
    const priorOrder = prior.orderId
      ? ((await db.collection("orders").doc(String(prior.orderId)).get()).data() || {})
      : {};
    return {
      orderId: prior.orderId,
      orderNumber: prior.orderNumber,
      subtotal: int(prior.subtotal, int(priorOrder.subtotal, 0)),
      discount: int(prior.discount, int(priorOrder.discount, 0)),
      promotionTitle: String(prior.promotionTitle || priorOrder.promotionTitle || ""),
      deliveryFee: int(prior.deliveryFee, int(priorOrder.deliveryFee, 0)),
      total: int(prior.total, int(priorOrder.total, 0)),
      duplicate: true
    };
  }
  const publicationRef=db.collection("catalogue_publication").doc("current");
  const projectionExists=(await publicationRef.get()).exists;
  if(blocksCheckout({mode:process.env.JIC_ERP_CATALOGUE_MODE,publicationExists:projectionExists})) throw new HttpsError("failed-precondition","ERP catalogue preview is read-only. Contact Janushan to confirm your order.");
  const brand = (await db.collection("settings").doc("brand").get()).data() || {};
  await businessOpen(fulfilment);

  if (timingType === "SCHEDULED") {
    if (brand.scheduledOrdersEnabled === false) throw new HttpsError("failed-precondition", "Scheduled ordering is currently unavailable.");
    if (!Number.isFinite(scheduledStartAt)) throw new HttpsError("invalid-argument", "Choose a valid scheduled time.");
    const leadMs = Math.max(30, int(brand.scheduleLeadMinutes, 45)) * 60 * 1000;
    const horizonMs = Math.min(14, Math.max(1, int(brand.scheduleHorizonDays, 7))) * 24 * 60 * 60 * 1000;
    const nowMs = Date.now();
    if (scheduledStartAt < nowMs + leadMs) throw new HttpsError("failed-precondition", `Scheduled orders need at least ${Math.ceil(leadMs / 60000)} minutes notice.`);
    if (scheduledStartAt > nowMs + horizonMs) throw new HttpsError("failed-precondition", "That scheduled time is outside the available booking window.");
    if (scheduledStartAt % (15 * 60 * 1000) !== 0) throw new HttpsError("invalid-argument", "Scheduled time must use a 15-minute boundary.");
  } else if (scheduledStartAt != null) {
    throw new HttpsError("invalid-argument", "ASAP orders must not include a scheduled time.");
  }

  const slotId = timingType === "SCHEDULED" ? String(scheduledStartAt) : null;
  const slotRef = slotId ? db.collection("order_slots").doc(slotId) : null;
  const maxOrdersPerSlot = Math.max(1, Math.min(50, int(brand.maxScheduledOrdersPerSlot, 8)));

  const validated = [];
  let subtotal = 0;
  for (const raw of items) {
    const productId = String(raw.productId || "").trim();
    const quantity = Number(raw.quantity);
    if (!productId || !Number.isInteger(quantity) || quantity < 1 || quantity > 50) throw new HttpsError("invalid-argument", "Invalid product quantity.");
    const ps = await db.collection("products").doc(productId).get();
    if (!ps.exists) throw new HttpsError("failed-precondition", "A product no longer exists.");
    const p = ps.data() || {};
    if (p.archived === true || p.available !== true) throw new HttpsError("failed-precondition", `${p.name || "A product"} is unavailable.`);
    if (fulfilment === "DELIVERY" && p.deliveryAvailable === false) throw new HttpsError("failed-precondition", `${p.name || "This product"} is pickup-only.`);
    const requestedFlavour = String(raw.flavour || p.flavour || "").trim();
    const options = Array.isArray(p.flavourOptions) ? p.flavourOptions.map(String) : [];
    if (p.flavourRequired === true && (!requestedFlavour || !options.map(x => x.toLowerCase()).includes(requestedFlavour.toLowerCase()))) throw new HttpsError("failed-precondition", `${p.name || "This product"} requires a valid flavour selection.`);
    const price = Number(p.price);
    if (!Number.isInteger(price) || price < 0) throw new HttpsError("failed-precondition", "Invalid product price.");
    const lineTotal = price * quantity;
    subtotal += lineTotal;
    validated.push({
      productId,
      productName: String(p.name || ""),
      unitPrice: price,
      quantity,
      lineTotal,
      imageUrl: String(p.imageUrl || ""),
      category: String(p.category || ""),
      flavour: requestedFlavour
    });
  }

  const aggregateStock = aggregateOrderItems(validated);
  for (const stockItem of aggregateStock) {
    const snap = await db.collection("products").doc(stockItem.productId).get();
    if (!snap.exists) throw new HttpsError("failed-precondition", "A product no longer exists.");
    const p = snap.data() || {};
    if (p.stockManaged === true && int(p.stockQuantity, 0) < stockItem.quantity) {
      throw new HttpsError("failed-precondition", `${p.name || "This product"} does not have enough stock.`);
    }
  }

  const promo = await activePromotion(data.promotionId || null, subtotal, validated);
  const discountedSubtotal = Math.max(0, subtotal - promo.discount);
  let deliveryFee = 0, deliveryDistanceKm = 0, deliveryAddress = null, deliveryZoneId = null, deliveryZoneName = null;
  if (fulfilment === "DELIVERY") {
    const latitude = Number(data.deliveryLatitude);
    const longitude = Number(data.deliveryLongitude);
    if (!Number.isFinite(latitude) || !Number.isFinite(longitude)) throw new HttpsError("invalid-argument", "Valid delivery location is required.");
    const d = await resolveDelivery(uid, null, discountedSubtotal, latitude, longitude);
    deliveryFee = d.deliveryFee;
    deliveryDistanceKm = d.deliveryDistanceKm;
    deliveryAddress = { ...d.deliveryAddress, addressLine: String(data.deliveryAddress || d.deliveryAddress.addressLine || "") };
    deliveryZoneId = "distance";
    deliveryZoneName = "Automatic distance pricing";
  }

  const total = discountedSubtotal + deliveryFee;
  const orderRef = db.collection("orders").doc();
  const orderNumber = `JIC-${Date.now().toString().slice(-6)}`;
  const now = FieldValue.serverTimestamp();
  const requestedPayment = String(data.paymentMethod || (fulfilment === "DELIVERY" ? "CASH_ON_DELIVERY" : "CASH_ON_PICKUP"));
  const allowedPayments = ["CASH_ON_DELIVERY", "CASH_ON_PICKUP", "BANK_TRANSFER", "CARD", "ONLINE"];
  if (!allowedPayments.includes(requestedPayment)) throw new HttpsError("invalid-argument", "Unsupported payment method.");
  const enabled = {
    CASH_ON_DELIVERY: brand.cashOnDelivery === true,
    CASH_ON_PICKUP: brand.cashOnPickup !== false,
    BANK_TRANSFER: brand.bankTransfer === true,
    CARD: brand.cardPayment === true,
    ONLINE: brand.onlinePayment === true
  };
  if (!enabled[requestedPayment]) throw new HttpsError("failed-precondition", "This payment method is currently unavailable.");
  if (requestedPayment === "CASH_ON_DELIVERY" && fulfilment !== "DELIVERY") throw new HttpsError("failed-precondition", "Cash on delivery requires delivery.");
  if (requestedPayment === "CASH_ON_PICKUP" && fulfilment !== "PICKUP") throw new HttpsError("failed-precondition", "Cash at store requires pickup.");
  if (requestedPayment === "BANK_TRANSFER" && !String(brand.bankAccountNumber || "").trim()) throw new HttpsError("failed-precondition", "Bank transfer is not configured yet.");
  if (requestedPayment === "CARD" || requestedPayment === "ONLINE") throw new HttpsError("failed-precondition", "The selected payment gateway is not connected yet.");

  const order = {
    orderNumber,
    userId: uid,
    items: validated,
    fulfilmentType: fulfilment,
    deliveryAddress,
    deliveryLatitude: fulfilment === "DELIVERY" ? Number(data.deliveryLatitude) : null,
    deliveryLongitude: fulfilment === "DELIVERY" ? Number(data.deliveryLongitude) : null,
    deliveryZoneId,
    deliveryZoneName,
    paymentMethod: requestedPayment,
    paymentStatus: requestedPayment === "BANK_TRANSFER" ? "AWAITING_RECEIPT" : "NOT_REQUIRED",
    subtotal,
    discount: promo.discount,
    promotionId: promo.promotionId,
    promotionTitle: promo.promotionTitle,
    deliveryFee,
    deliveryDistanceKm,
    total,
    status: "PENDING",
    customerNote: String(data.customerNote || "").trim().slice(0, 300),
    requestId,
    timingType,
    scheduledStartAt: timingType === "SCHEDULED" ? Timestamp.fromMillis(scheduledStartAt) : null,
    stockDeducted: false,
    createdAt: now,
    updatedAt: now
  };

  let created = false;
  await db.runTransaction(async tx => {
    // Firestore may rerun the callback after contention; reset this per attempt so
    // an already-created order is not announced twice after a retry.
    created = false;
    const e = await tx.get(idem);
    if (e.exists) {
      if (!matchingFingerprint(e.data() || {}, fingerprint)) throw new HttpsError("already-exists", "This request ID belongs to a different checkout.");
      return;
    }
    // Repeat the guard inside the same transaction as order creation, after legitimate replay.
    const publicationAtCommit=await tx.get(publicationRef);
    if(blocksCheckout({mode:process.env.JIC_ERP_CATALOGUE_MODE,publicationExists:publicationAtCommit.exists})) throw new HttpsError("failed-precondition","ERP catalogue preview is read-only.");
    let slot = null;
    if (slotRef) {
      const slotSnap = await tx.get(slotRef);
      slot = slotSnap.data() || {};
      const count = Math.max(0, int(slot.count, 0));
      if (count >= maxOrdersPerSlot) throw new HttpsError("resource-exhausted", "That scheduled time is full. Please choose another slot.");
    }
    tx.set(orderRef, order);
    tx.set(idem, {
      orderId: orderRef.id,
      orderNumber,
      userId: uid,
      fingerprint,
      subtotal,
      discount: promo.discount,
      promotionTitle: promo.promotionTitle,
      deliveryFee,
      total,
      createdAt: now
    });
    if (slotRef) {
      tx.set(slotRef, { count: Math.max(0, int(slot?.count, 0)) + 1, scheduledStartAt: Timestamp.fromMillis(scheduledStartAt), updatedAt: now }, { merge: true });
    }
    created = true;
  });

  const final = (await idem.get()).data();
  if (created) {
    const scheduleText = timingType === "SCHEDULED" ? ` • scheduled ${new Date(scheduledStartAt).toLocaleString("en-LK")}` : "";
    notifyAdmins("New Janushan Order 🍨", `${orderNumber} • Rs. ${total} • ${fulfilment}${scheduleText}`, { type: "NEW_ORDER", orderId: orderRef.id, orderNumber }).catch(console.error);
  }
  return {
    orderId: final.orderId,
    orderNumber: final.orderNumber,
    subtotal: int(final.subtotal, subtotal),
    discount: int(final.discount, promo.discount),
    promotionTitle: String(final.promotionTitle || promo.promotionTitle || ""),
    deliveryFee: int(final.deliveryFee, deliveryFee),
    total: int(final.total, total),
    duplicate: !created
  };
});


/** Atomic owner settings update: public brand and the trusted checkout settings agree. */
exports.adminUpdateBusinessSettings = onCall({enforceAppCheck:true}, async request => {
  requireAdmin(request);
  let brand;
  try { brand = validateBusinessSettings(request.data); }
  catch (e) { throw new HttpsError("invalid-argument", e.message); }
  const batch = db.batch();
  batch.set(db.collection("settings").doc("brand"), {...brand, updatedAt:FieldValue.serverTimestamp()}, {merge:true});
  batch.set(db.collection("business_config").doc("hours"), {
    acceptingOrders:brand.acceptingOrders, temporaryClosureMessage:brand.temporaryClosureMessage,
    updatedAt:FieldValue.serverTimestamp()
  }, {merge:true});
  batch.set(db.collection("business_config").doc("delivery"), {
    deliveryEnabled:brand.deliveryEnabled,pickupEnabled:brand.pickupEnabled,
    deliveryFee:brand.deliveryFee,deliveryBaseFee:brand.deliveryBaseFee,
    deliveryPerKm:brand.deliveryPerKm,deliveryFreeAbove:brand.deliveryFreeAbove,
    deliveryMaxKm:brand.deliveryMaxKm,storeLatitude:brand.storeLatitude,
    storeLongitude:brand.storeLongitude,minimumOrder:brand.minimumOrder,
    updatedAt:FieldValue.serverTimestamp()
  }, {merge:true});
  batch.set(db.collection("admin_audit_logs").doc(), {
    adminUid:request.auth.uid,action:"BUSINESS_SETTINGS_UPDATED",targetId:"brand",
    changes:{acceptingOrders:brand.acceptingOrders,deliveryEnabled:brand.deliveryEnabled,pickupEnabled:brand.pickupEnabled},
    createdAt:FieldValue.serverTimestamp()
  });
  await batch.commit();
  return {success:true};
});

exports.adminCreateProduct = onCall({enforceAppCheck:true}, async request => {
  requireAdmin(request);
  const d = request.data || {};
  const name = String(d.name || "").trim();
  const price = Number(d.price);
  const stockManaged = d.stockManaged === true;
  const stockQuantity = Math.max(0, int(d.stockQuantity, 0));
  const lowStockThreshold = Math.max(0, int(d.lowStockThreshold, 5));
  if (!name || !Number.isInteger(price) || price < 0) throw new HttpsError("invalid-argument", "Invalid product.");
  const ref = db.collection("products").doc();
  await ref.set({
    name,
    description: String(d.description || ""),
    price,
    flavour: String(d.flavour || ""),
    category: String(d.category || ""),
    imageUrl: String(d.imageUrl || ""),
    available: d.available !== false,
    featured: d.featured === true,
    popular: d.popular === true,
    archived: false,
    displayOrder: int(d.displayOrder),
    nameTa: String(d.nameTa || ""),
    nameSi: String(d.nameSi || ""),
    descriptionTa: String(d.descriptionTa || ""),
    descriptionSi: String(d.descriptionSi || ""),
    flavourTa: String(d.flavourTa || ""),
    flavourSi: String(d.flavourSi || ""),
    categoryTa: String(d.categoryTa || ""),
    categorySi: String(d.categorySi || ""),
    deliveryAvailable: d.deliveryAvailable !== false,
    flavourRequired: d.flavourRequired === true,
    flavourOptions: Array.isArray(d.flavourOptions) ? d.flavourOptions.map(String).slice(0, 30) : [],
    stockManaged,
    stockQuantity,
    lowStockThreshold,
    createdAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp()
  });
  await audit(request.auth.uid, "PRODUCT_CREATED", ref.id, { stockManaged, stockQuantity, lowStockThreshold });
  return { productId: ref.id };
});

exports.adminUpdateProduct = onCall({enforceAppCheck:true}, async request => {
  requireAdmin(request);
  const d = request.data || {};
  const id = String(d.productId || "");
  if (!id) throw new HttpsError("invalid-argument", "Missing product ID.");
  const ref = db.collection("products").doc(id);
  const before = (await ref.get()).data();
  if (!before) throw new HttpsError("not-found", "Product not found.");
  const price = Number(d.price);
  const stockQuantity = Math.max(0, int(d.stockQuantity, int(before.stockQuantity, 0)));
  const lowStockThreshold = Math.max(0, int(d.lowStockThreshold, int(before.lowStockThreshold, 5)));
  if (!Number.isInteger(price) || price < 0) throw new HttpsError("invalid-argument", "Invalid price.");
  const patch = {
    name: String(d.name || "").trim(),
    description: String(d.description || ""),
    price,
    flavour: String(d.flavour || ""),
    category: String(d.category || ""),
    imageUrl: String(d.imageUrl || ""),
    available: d.available === true,
    featured: d.featured === true,
    popular: d.popular === true,
    deliveryAvailable: d.deliveryAvailable !== false,
    flavourRequired: d.flavourRequired === true,
    flavourOptions: Array.isArray(d.flavourOptions) ? d.flavourOptions.map(String).slice(0, 30) : [],
    stockManaged: d.stockManaged === true,
    stockQuantity,
    lowStockThreshold,
    updatedAt: FieldValue.serverTimestamp()
  };
  await ref.update(patch);
  await audit(request.auth.uid, "PRODUCT_UPDATED", id, { oldPrice: before.price, newPrice: price, oldStock: before.stockQuantity || 0, newStock: stockQuantity });
  return { success: true };
});

exports.adminSetProductArchived = onCall({enforceAppCheck:true}, async request => {
  requireAdmin(request);const id=String(request.data?.productId||"");const archived=request.data?.archived===true;if(!id)throw new HttpsError("invalid-argument","Missing product ID.");const patch=archived?{archived:true,available:false,featured:false,popular:false,updatedAt:FieldValue.serverTimestamp()}:{archived:false,updatedAt:FieldValue.serverTimestamp()};await db.collection("products").doc(id).update(patch);await audit(request.auth.uid,archived?"PRODUCT_ARCHIVED":"PRODUCT_RESTORED",id);return {success:true};
});

const transitions = {
  PENDING: ["CONFIRMED", "CANCELLED"],
  CONFIRMED: ["PREPARING", "CANCELLED"],
  PREPARING: ["READY"],
  READY: ["OUT_FOR_DELIVERY", "COMPLETED"],
  OUT_FOR_DELIVERY: ["COMPLETED"],
  COMPLETED: [],
  CANCELLED: []
};

exports.adminUpdateOrderStatus = onCall({enforceAppCheck:true}, async request => {
  requireAdmin(request);
  const id = String(request.data?.orderId || "");
  const next = String(request.data?.newStatus || "");
  if (!id || !Object.prototype.hasOwnProperty.call(transitions, next)) throw new HttpsError("invalid-argument", "Invalid order status.");
  const ref = db.collection("orders").doc(id);
  let result = null;

  await db.runTransaction(async tx => {
    const snap = await tx.get(ref);
    if (!snap.exists) throw new HttpsError("not-found", "Order not found.");
    const order = snap.data() || {};
    const old = String(order.status || "PENDING");
    let allowed = (transitions[old] || []).includes(next);
    if (order.fulfilmentType === "PICKUP" && old === "READY" && next === "OUT_FOR_DELIVERY") allowed = false;
    if (!allowed) throw new HttpsError("failed-precondition", "Invalid order status transition.");
    if (next === "CONFIRMED" && String(order.paymentMethod || "") === "BANK_TRANSFER" && String(order.paymentStatus || "") !== "VERIFIED") {
      throw new HttpsError("failed-precondition", "Verify the bank transfer before confirming this order.");
    }

    const updates = { status: next, updatedAt: FieldValue.serverTimestamp() };
    const stockAlerts = [];

    if (next === "CONFIRMED" && order.stockDeducted !== true) {
      const uniqueItems = aggregateOrderItems(order.items).slice(0, 50);
      const productRefs = uniqueItems.map(item => db.collection("products").doc(item.productId));
      const productSnaps = await Promise.all(productRefs.map(productRef => tx.get(productRef)));
      productSnaps.forEach((productSnap, index) => {
        const item = uniqueItems[index];
        if (!productSnap.exists) throw new HttpsError("failed-precondition", "A product in this order no longer exists.");
        const product = productSnap.data() || {};
        if (product.stockManaged === true) {
          const current = Math.max(0, int(product.stockQuantity));
          const quantity = Math.max(1, int(item.quantity));
          if (current < quantity) throw new HttpsError("failed-precondition", `${product.name || "A product"} has insufficient stock.`);
        }
      });
      productSnaps.forEach((productSnap, index) => {
        const item = uniqueItems[index];
        const product = productSnap.data() || {};
        if (product.stockManaged === true) {
          const current = Math.max(0, int(product.stockQuantity));
          const quantity = Math.max(1, int(item.quantity));
          const remaining = current - quantity;
          tx.update(productRefs[index], { stockQuantity: remaining, available: remaining > 0, updatedAt: FieldValue.serverTimestamp() });
          if (remaining <= int(product.lowStockThreshold, 5)) stockAlerts.push({ name: String(product.name || item.productId), remaining });
        }
      });
      updates.stockDeducted = true;
      updates.stockDeductedAt = FieldValue.serverTimestamp();
    }

    if (next === "CANCELLED") {
      const uniqueItems = aggregateOrderItems(order.items).slice(0, 50);
      const productRefs = order.stockDeducted === true ? uniqueItems.map(item => db.collection("products").doc(item.productId)) : [];
      const slotMillis = String(order.timingType || "ASAP") === "SCHEDULED" && order.scheduledStartAt
        ? (typeof order.scheduledStartAt.toMillis === "function" ? order.scheduledStartAt.toMillis() : Number(order.scheduledStartAt))
        : null;
      const slotRef = Number.isFinite(slotMillis) ? db.collection("order_slots").doc(String(slotMillis)) : null;
      const reads = [...productRefs.map(productRef => tx.get(productRef)), ...(slotRef ? [tx.get(slotRef)] : [])];
      const readResults = await Promise.all(reads);
      const productSnaps = readResults.slice(0, productRefs.length);
      const slotSnap = slotRef ? readResults[productRefs.length] : null;

      if (order.stockDeducted === true && order.stockRestored !== true) {
        productSnaps.forEach((productSnap, index) => {
          if (!productSnap.exists) return;
          const product = productSnap.data() || {};
          if (product.stockManaged === true) {
            const quantity = Math.max(1, int(uniqueItems[index].quantity));
            tx.update(productRefs[index], { stockQuantity: Math.max(0, int(product.stockQuantity)) + quantity, available: true, updatedAt: FieldValue.serverTimestamp() });
          }
        });
        updates.stockRestored = true;
        updates.stockRestoredAt = FieldValue.serverTimestamp();
      }
      if (slotSnap?.exists) {
        const slot = slotSnap.data() || {};
        tx.update(slotRef, { count: Math.max(0, int(slot.count) - 1), updatedAt: FieldValue.serverTimestamp() });
      }
    }

    let rewardPointsAwarded = 0;
    if (next === "COMPLETED") {
      const eligibleSpend = Math.max(0, Number(order.subtotal || 0) - Number(order.discount || 0));
      const points = Math.max(0, Math.floor(eligibleSpend / 100));
      if (points > 0 && String(order.userId || "").trim()) {
        const rewardRef = db.collection("users").doc(String(order.userId)).collection("reward_summary").doc("summary");
        const rewardTxnRef = db.collection("users").doc(String(order.userId)).collection("reward_transactions").doc(id);
        const [rewardSnap, rewardTxnSnap] = await Promise.all([tx.get(rewardRef), tx.get(rewardTxnRef)]);
        if (!rewardTxnSnap.exists) {
          const current = rewardSnap.data() || {};
          tx.set(rewardRef, {
            balance: Math.max(0, int(current.balance)) + points,
            lifetimeEarned: Math.max(0, int(current.lifetimeEarned)) + points,
            lifetimeRedeemed: Math.max(0, int(current.lifetimeRedeemed)),
            updatedAt: FieldValue.serverTimestamp()
          }, { merge: true });
          tx.set(rewardTxnRef, {
            type: "ORDER_EARNED",
            orderId: id,
            orderNumber: String(order.orderNumber || ""),
            points,
            createdAt: FieldValue.serverTimestamp()
          });
          updates.rewardPointsAwarded = points;
          rewardPointsAwarded = points;
        }
      }
    }

    tx.update(ref, updates);
    result = { order, old, next, stockAlerts, rewardPointsAwarded };
  });

  await audit(request.auth.uid, "ORDER_STATUS_UPDATED", id, {
    oldStatus: result.old,
    newStatus: result.next,
    stockAlerts: result.stockAlerts,
    rewardPointsAwarded: result.rewardPointsAwarded
  });

  if (result.stockAlerts.length) {
    notifyAdmins("Low stock alert ⚠️", result.stockAlerts.map(x => `${x.name}: ${x.remaining} left`).join(" • "), { type: "LOW_STOCK" }).catch(console.error);
  }

  const copy = {
    CONFIRMED: ["Order confirmed 🍨", `Order ${result.order.orderNumber} has been confirmed.`],
    PREPARING: ["We're preparing your order", `${result.order.orderNumber} is being prepared.`],
    READY: ["Your order is ready 🎉", result.order.fulfilmentType === "PICKUP" ? `${result.order.orderNumber} is ready for pickup.` : `${result.order.orderNumber} is ready for dispatch.`],
    OUT_FOR_DELIVERY: ["Your order is on the way 🛵", `${result.order.orderNumber} has left for delivery.`],
    COMPLETED: ["Order completed", result.rewardPointsAwarded > 0 ? `You earned ${result.rewardPointsAwarded} ScoopPoints. Thanks for choosing Janushan Ice Cream!` : `Thanks for choosing Janushan Ice Cream.`],
    CANCELLED: ["Order cancelled", `${result.order.orderNumber} was cancelled.`]
  };
  if (copy[next]) notifyUser(result.order.userId, copy[next][0], copy[next][1], { type: "ORDER_UPDATE", orderId: id, orderNumber: String(result.order.orderNumber || "") }).catch(console.error);
  return { success: true, rewardPointsAwarded: result.rewardPointsAwarded };
});


exports.verifyBankReceipt = onCall({enforceAppCheck:true}, async request => {
  const uid=requireAuth(request);
  const id=String(request.data?.orderId||"").trim();
  if(!id||id.length>128||id.includes("/")) throw new HttpsError("invalid-argument","Invalid order.");
  let path;
  try { path=receiptPathFor(uid,id,request.data?.receiptPath); }
  catch { throw new HttpsError("invalid-argument","Invalid receipt location."); }
  const ref=db.collection("orders").doc(id);
  const prior=await ref.get();
  const order=prior.data();
  if(!prior.exists||order.userId!==uid) throw new HttpsError("permission-denied","Order unavailable.");
  if(order.paymentMethod!=="BANK_TRANSFER"||order.status!=="PENDING"||!["AWAITING_RECEIPT","REJECTED","PENDING_REVIEW"].includes(order.paymentStatus)) throw new HttpsError("failed-precondition","This order cannot accept a receipt.");
  let sha;
  try {
    const file=getStorage().bucket().file(path);
    const [metadata]=await file.getMetadata();
    const size=Number(metadata.size);
    if(!Number.isSafeInteger(size)||size<12||size>MAX_RECEIPT_BYTES) throw new Error("Invalid size");
    const [bytes]=await file.download();
    sha=receiptDigest(bytes,metadata);
  } catch { throw new HttpsError("failed-precondition","The receipt image cannot be validated. Please select a JPEG, PNG or WebP image."); }
  const claim=db.collection("payment_receipt_claims").doc(sha);
  await db.runTransaction(async tx=>{
    const snap=await tx.get(ref), claimSnap=await tx.get(claim), current=snap.data();
    if(!current||current.userId!==uid||current.paymentMethod!=="BANK_TRANSFER"||current.status!=="PENDING") throw new HttpsError("failed-precondition","This order cannot accept a receipt.");
    if(current.paymentStatus==="PENDING_REVIEW"&&current.receiptHash===sha) return;
    if(!["AWAITING_RECEIPT","REJECTED","PENDING_REVIEW"].includes(current.paymentStatus)||
       (current.paymentStatus==="PENDING_REVIEW"&&current.receiptHash)) throw new HttpsError("failed-precondition","Wait for the current review before resubmitting.");
    if(claimSnap.exists) throw new HttpsError("failed-precondition","This receipt image has already been submitted. Contact Janushan for reconciliation.");
    tx.create(claim,{orderId:id,userId:uid,createdAt:FieldValue.serverTimestamp()});
    // The screenshot and customer-provided OCR are never proof of a bank credit.
    tx.update(ref,{receiptPath:path,receiptHash:sha,receiptUrl:FieldValue.delete(),receiptOcrPreview:FieldValue.delete(),receiptAutoChecks:FieldValue.delete(),paymentReviewReason:FieldValue.delete(),paymentStatus:"PENDING_REVIEW",receiptSubmittedAt:FieldValue.serverTimestamp(),updatedAt:FieldValue.serverTimestamp()});
    tx.set(db.collection("payment_audit_logs").doc(),{userId:uid,orderId:id,action:"BANK_RECEIPT_RECEIVED",createdAt:FieldValue.serverTimestamp()});
  });
  return {status:"PENDING_REVIEW",message:"Receipt received. Only a bank-side reconciliation can confirm payment."};
});

exports.adminReviewPayment = onCall({enforceAppCheck:true}, async request => {
  requireAdmin(request);
  const id=String(request.data?.orderId||"").trim();
  if(!id||id.length>128||id.includes("/")) throw new HttpsError("invalid-argument","Invalid order.");
  let decision;
  try { decision=reviewIntent(request.data); }
  catch(e) { throw new HttpsError("invalid-argument",e.message); }
  const ref=db.collection("orders").doc(id);
  const bankClaim=decision.status==="VERIFIED"?db.collection("payment_verifications").doc(decision.referenceHash):null;
  await db.runTransaction(async tx=>{
    const snap=await tx.get(ref);
    if(!snap.exists) throw new HttpsError("not-found","Order not found.");
    const order=snap.data();
    const previous=bankClaim?await tx.get(bankClaim):null;
    if(order.paymentMethod!=="BANK_TRANSFER") throw new HttpsError("failed-precondition","Not a bank transfer.");
    if(decision.status==="VERIFIED"&&order.paymentStatus==="VERIFIED"&&order.bankReferenceHash===decision.referenceHash&&order.bankReceivedAmountMinor===decision.receivedAmountMinor) return;
    if(order.status!=="PENDING"||order.paymentStatus!=="PENDING_REVIEW"||!order.receiptHash||!order.receiptPath) throw new HttpsError("failed-precondition","Only a pending order with private receipt evidence can be reviewed.");
    const fields={paymentStatus:decision.status,paymentReviewedBy:request.auth.uid,paymentReviewedAt:FieldValue.serverTimestamp(),updatedAt:FieldValue.serverTimestamp()};
    if(decision.status==="VERIFIED"){
      let expected;
      try { expected=orderAmountMinor(order.total); }
      catch { throw new HttpsError("failed-precondition","Order total requires reconciliation."); }
      if(decision.receivedAmountMinor!==expected) throw new HttpsError("failed-precondition","The actual credited amount must match the order total. Reconcile any variance separately.");
      if(previous.exists) throw new HttpsError("failed-precondition","This bank reference has already been reconciled. Check the original credit.");
      tx.create(bankClaim,{orderId:id,amountMinor:decision.receivedAmountMinor,referenceSuffix:decision.referenceSuffix,reviewedBy:request.auth.uid,createdAt:FieldValue.serverTimestamp()});
      Object.assign(fields,{bankReferenceHash:decision.referenceHash,bankReferenceSuffix:decision.referenceSuffix,bankReceivedAmountMinor:decision.receivedAmountMinor});
    } else fields.paymentReviewReason=decision.reason;
    tx.update(ref,fields);
    tx.set(db.collection("payment_audit_logs").doc(),{adminUid:request.auth.uid,orderId:id,action:"BANK_PAYMENT_REVIEWED",status:decision.status,createdAt:FieldValue.serverTimestamp()});
  });
  return {success:true,status:decision.status};
});

// One-time trusted local tooling should assign the first admin claim. Do NOT expose a public makeAdmin endpoint.
exports.health = onCall(async () => ({ok:true,service:"Janushan Ice Cream"}));
