"use strict";
const {createHash}=require("node:crypto");
function validRequestId(id) { return typeof id === "string" && /^[A-Za-z0-9_-]{16,128}$/.test(id); }
function fingerprintCheckout(data) {
  const fulfilment=String(data.fulfilmentType || "");
  const timing=String(data.timingType || "ASAP").toUpperCase();
  const items=(Array.isArray(data.items)?data.items:[]).map(x=>[
    String(x?.productId || "").trim(),String(x?.flavour || "").trim(),Number(x?.quantity)
  ]).sort((a,b)=>JSON.stringify(a).localeCompare(JSON.stringify(b),"en"));
  // Hash the effective submitted intent, never a client-claimed price or fee.
  return createHash("sha256").update(JSON.stringify({
    items,fulfilment,timing,scheduledStartAt:data.scheduledStartAt==null?null:Number(data.scheduledStartAt),
    paymentMethod:String(data.paymentMethod || (fulfilment==="DELIVERY"?"CASH_ON_DELIVERY":"CASH_ON_PICKUP")),
    promotionId:String(data.promotionId || ""),
    deliveryAddress:fulfilment==="DELIVERY"?String(data.deliveryAddress || ""):"",
    deliveryLatitude:fulfilment==="DELIVERY"?Number(data.deliveryLatitude):null,
    deliveryLongitude:fulfilment==="DELIVERY"?Number(data.deliveryLongitude):null,
    customerNote:String(data.customerNote || "").trim().slice(0,300)
  })).digest("hex");
}
function matchingFingerprint(record,fingerprint) {
  // Existing records predate the fingerprint; preserve their replay behavior.
  return !record.fingerprint || record.fingerprint===fingerprint;
}
module.exports={validRequestId,fingerprintCheckout,matchingFingerprint};
