"use strict";
const STRINGS = ["brandName","tagline","heroTitle","heroSubtitle","heroTitleTa","heroTitleSi","heroSubtitleTa","heroSubtitleSi","storePhone","storeAddress","bankName","bankAccountName","bankAccountNumber","bankBranch","bankInstructions","announcementTitle","announcement","announcementTa","announcementSi","temporaryClosureMessage"];
const IMAGE_URLS = ["bannerImageUrl","logoImageUrl","mascotHomeImageUrl","mascotOffersImageUrl","mascotMenuImageUrl","mascotCheckoutImageUrl","mascotSuccessImageUrl","mascotProfileImageUrl","mascotAdminImageUrl"];
const BOOLS = ["deliveryEnabled","pickupEnabled","cashOnDelivery","cashOnPickup","bankTransfer","cardPayment","onlinePayment","announcementEnabled","acceptingOrders","scheduledOrdersEnabled"];
const MONEY = ["deliveryFee","deliveryBaseFee","deliveryPerKm","deliveryFreeAbove","minimumOrder"];
const LIMITS = {deliveryMaxKm:[0,1000],storeLatitude:[-90,90],storeLongitude:[-180,180],scheduleLeadMinutes:[30,1440],scheduleHorizonDays:[1,14],maxScheduledOrdersPerSlot:[1,50]};
const INT_LIMITS = new Set(["scheduleLeadMinutes","scheduleHorizonDays","maxScheduledOrdersPerSlot"]);
function validUrl(v) {
  if (typeof v!=="string" || v.length>4096) return false;
  if (!v) return true;
  try {return new URL(v).protocol==="https:";} catch {return false;}
}
function validateBusinessSettings(data) {
  if (!data || typeof data!=="object" || Array.isArray(data)) throw new Error("Invalid settings");
  const allowed=new Set([...STRINGS,...IMAGE_URLS,...BOOLS,...MONEY,...Object.keys(LIMITS),"bannerImageUrls","defaultLanguage"]);
  if(Object.keys(data).length!==allowed.size || Object.keys(data).some(k=>!allowed.has(k))) throw new Error("Settings fields are incomplete or unknown");
  for(const k of STRINGS) if(typeof data[k]!=="string" || data[k].length>4096) throw new Error("Invalid "+k);
  for(const k of IMAGE_URLS) if(!validUrl(data[k])) throw new Error("Invalid "+k);
  for(const k of BOOLS) if(typeof data[k]!=="boolean") throw new Error("Invalid "+k);
  for(const k of MONEY) if(!Number.isSafeInteger(data[k]) || data[k]<0 || data[k]>2147483647) throw new Error("Invalid "+k);
  for(const [k,[min,max]] of Object.entries(LIMITS)) if(typeof data[k]!=="number" || !Number.isFinite(data[k]) || data[k]<min || data[k]>max || (INT_LIMITS.has(k)&&!Number.isInteger(data[k]))) throw new Error("Invalid "+k);
  if (!["en","ta","si"].includes(data.defaultLanguage)) throw new Error("Invalid language");
  if(!Array.isArray(data.bannerImageUrls) || data.bannerImageUrls.length>8 || !data.bannerImageUrls.every(validUrl)) throw new Error("Invalid banner images");
  if(data.bankTransfer && !data.bankAccountNumber.trim()) throw new Error("Bank transfer needs an approved account number");
  return { ...data };
}
module.exports={validateBusinessSettings};
