"use strict";
// This tool is intentionally restricted to the local Firestore emulator.
const fs=require("node:fs");
const {validatePublication}=require("../publication-v1.cjs");
function readJson(path){const stat=fs.statSync(path);if(!stat.isFile()||stat.size>4*1024*1024)throw new Error("Invalid input file");return JSON.parse(fs.readFileSync(path,"utf8"));}
function assertEmulatorTarget(host,project){
  if(typeof host!=="string"||!/^(127\.0\.0\.1|localhost):[0-9]{2,5}$/.test(host)||typeof project!=="string"||!/^demo-jic-[a-z0-9-]{3,40}$/.test(project))throw new Error("Use a local emulator and a synthetic demo-jic project.");
}
function prepare(projection,bindings,now=Date.now()){return validatePublication({mode:"erp-preview",projection,bindings},now);}
async function main(){
  const args=process.argv.slice(2);
  if(args.length!==2&&args.length!==4)throw new Error("Usage: node tools/publish-catalogue-emulator.cjs projection.json bindings.json [--apply demo-jic-example]");
  if(args.length===4&&args[2]!=="--apply")throw new Error("Unknown argument");
  const value=prepare(readJson(args[0]),readJson(args[1]));
  if(args.length===2){console.log(JSON.stringify({validated:true,items:value.projection.items.length,website:value.bindings.website.length,android:value.bindings.android.length,mode:value.mode,writePerformed:false}));return;}
  const project=args[3];
  assertEmulatorTarget(process.env.FIRESTORE_EMULATOR_HOST,project);
  // No Admin SDK initialization before the loopback and project checks.
  const {initializeApp}=require("firebase-admin/app");
  const {getFirestore}=require("firebase-admin/firestore");
  initializeApp({projectId:project});
  const db=getFirestore();
  const ref=db.collection("catalogue_publication").doc("current");
  await db.runTransaction(async tx=>{
    const existing=await tx.get(ref);
    const previous=existing.data();
    if(previous&&Date.parse(previous.projection?.generatedAt)>Date.parse(value.projection.generatedAt))throw new Error("An older snapshot cannot replace a newer one");
    tx.set(ref,value);
  });
  console.log(JSON.stringify({validated:true,writePerformed:true,target:"local emulator",items:value.projection.items.length}));
}
if(require.main===module)main().catch(()=>{console.error("Publication stopped. Check input, expiry, and local emulator settings.");process.exitCode=1;});
module.exports={assertEmulatorTarget,prepare};
