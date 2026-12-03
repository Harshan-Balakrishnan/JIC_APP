"use strict";
const {test}=require("node:test"), assert=require("node:assert/strict");
const {receiptPathFor,receiptDigest,reviewIntent,orderAmountMinor}=require("./payment-evidence.cjs");
const filename="12345678-1234-1234-1234-123456789abc.png";
test("receipt location is exact account/order identity",()=> {
 const path="payment_receipts/test-user/test-order/"+filename;
 assert.equal(receiptPathFor("test-user","test-order",path),path);
 assert.throws(()=>receiptPathFor("other","test-order",path));
 assert.throws(()=>receiptPathFor("test-user","different",path));
});
test("receipt digest validates claimed size and image type, not payment authenticity",()=> {
 const bytes=Buffer.from([137,80,78,71,13,10,26,10,1,2,3,4]);
 assert.equal(receiptDigest(bytes,{contentType:"image/png",size:12}).length,64);
 assert.throws(()=>receiptDigest(bytes,{contentType:"image/jpeg",size:12}));
 assert.throws(()=>receiptDigest(bytes,{contentType:"image/png",size:100}));
});
test("bank reference normalization prevents equivalent duplicate references",()=> {
 const a=reviewIntent({status:"VERIFIED",bankReference:"JIC-TEST-12345",receivedAmountMinor:12500});
 const b=reviewIntent({status:"VERIFIED",bankReference:"jic test 12345",receivedAmountMinor:12500});
 assert.equal(a.referenceHash,b.referenceHash);
 assert.throws(()=>reviewIntent({status:"VERIFIED",bankReference:"123",receivedAmountMinor:12500}));
 assert.throws(()=>reviewIntent({status:"VERIFIED",bankReference:"TEST123456",receivedAmountMinor:12.5}));
});
test("exact credit amount and rejection reason",()=>{
 assert.equal(orderAmountMinor(125),12500);
 assert.throws(()=>orderAmountMinor(0));assert.throws(()=>orderAmountMinor(1.25));
 assert.throws(()=>reviewIntent({status:"REJECTED",reason:""}));
 assert.equal(reviewIntent({status:"REJECTED",reason:"Not credited"}).status,"REJECTED");
});
