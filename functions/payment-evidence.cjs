"use strict";
const {createHash}=require("node:crypto");
const MAX_RECEIPT_BYTES=10*1024*1024;
const TYPES=new Set(["image/jpeg","image/png","image/webp"]);
function receiptPathFor(uid,orderId,path) {
  if(typeof path!=="string" || typeof uid!=="string" || typeof orderId!=="string") throw new Error("Invalid receipt location");
  const parts=path.split("/");
  if(parts.length!==4 || parts[0]!=="payment_receipts" || parts[1]!==uid || parts[2]!==orderId ||
     !/^[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}\.(jpg|png|webp)$/i.test(parts[3])) throw new Error("Invalid receipt location");
  return path;
}
function receiptDigest(bytes,metadata) {
  if(!Buffer.isBuffer(bytes) || !TYPES.has(metadata.contentType) || !Number.isSafeInteger(Number(metadata.size)) ||
     Number(metadata.size)!==bytes.length || bytes.length<12 || bytes.length>MAX_RECEIPT_BYTES) throw new Error("Unsupported receipt image");
  const png=metadata.contentType==="image/png" && bytes.subarray(0,8).equals(Buffer.from([137,80,78,71,13,10,26,10]));
  const jpeg=metadata.contentType==="image/jpeg" && bytes[0]===255 && bytes[1]===216 && bytes[2]===255;
  const webp=metadata.contentType==="image/webp" && bytes.subarray(0,4).toString("ascii")==="RIFF" && bytes.subarray(8,12).toString("ascii")==="WEBP";
  if(!png&&!jpeg&&!webp) throw new Error("Unsupported receipt image");
  return createHash("sha256").update(bytes).digest("hex");
}
function reviewIntent(data) {
  const status=data?.status;
  if(status==="REJECTED") {
    const reason=typeof data.reason==="string"?data.reason.trim():"";
    if(reason.length<3 || reason.length>300) throw new Error("A brief rejection reason is required");
    return {status,reason};
  }
  if(status!=="VERIFIED") throw new Error("Invalid review decision");
  const raw=typeof data.bankReference==="string"?data.bankReference.trim().toUpperCase():"";
  if(raw.length>120 || !/^[A-Z0-9 ._\/-]+$/.test(raw)) throw new Error("Enter the bank-side transaction reference");
  const reference=raw.replace(/[^A-Z0-9]/g,"");
  if(reference.length<6||reference.length>100) throw new Error("Enter a unique bank-side transaction reference");
  if(!Number.isSafeInteger(data.receivedAmountMinor)||data.receivedAmountMinor<=0) throw new Error("Enter the actual credited bank amount");
  return {status,referenceHash:createHash("sha256").update(reference).digest("hex"),referenceSuffix:reference.slice(-4),receivedAmountMinor:data.receivedAmountMinor};
}
function orderAmountMinor(total) {
  // Current Android order amounts are historical integer LKR units.
  if(!Number.isSafeInteger(total)||total<=0||!Number.isSafeInteger(total*100)) throw new Error("Order total requires manual reconciliation");
  return total*100;
}
module.exports={MAX_RECEIPT_BYTES,receiptPathFor,receiptDigest,reviewIntent,orderAmountMinor};
