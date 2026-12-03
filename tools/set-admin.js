// Run ONLY from a trusted machine with GOOGLE_APPLICATION_CREDENTIALS configured.
// Usage: node tools/set-admin.js FIREBASE_UID
const { initializeApp, applicationDefault } = require("firebase-admin/app");
const { getAuth } = require("firebase-admin/auth");
initializeApp({ credential: applicationDefault() });
const uid=process.argv[2];
if(!uid){console.error("Usage: node tools/set-admin.js FIREBASE_UID");process.exit(1);}
getAuth().setCustomUserClaims(uid,{admin:true}).then(()=>{console.log("Admin claim granted to",uid);process.exit(0);}).catch(e=>{console.error(e);process.exit(1);});
