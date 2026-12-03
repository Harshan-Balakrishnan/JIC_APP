# One shared Firebase project: staged rules candidate

Owner confirmed that the Android app and website use the same Firebase project. Their files `firestore.rules` and `storage.rules` are independent, incompatible deployment candidates: deploying either set separately can disrupt the other channel. Never deploy either one over the shared live project without a coordinated staging review.

The new `firebase.preview.json` points to a **separate, read-only commercial preview candidate**. It supports the website and Android public editorial reads and the server-owned ERP publication. It blocks direct client commercial catalogue/promotion/image changes. Existing user ownership, order privacy, immutable receipt evidence, and server-only order/payment mutations remain enforced by the candidate. The website's own admin membership document is not automatically promoted into the Android admin custom claim. Owner must approve the identity migration and inventory editing workflow.

Use a synthetic local emulator only, with an explicit demo project and no production credentials:

```
firebase emulators:start --config firebase.preview.json --project demo-jic-shared --only firestore,storage
```

This config is not the default deployment config and no rules have been deployed. Before rollout verify: website active-only reads, Android archived=false catalogue query, owner and cross-user order access, anonymous/private receipt denial, allowed owner receipt creation for eligible orders, immutable files, rejection of unrelated order/UID paths, admin claim review, all required editorial data fields and public-safe classification, and ERP publication expiry. Source review is not emulator validation. Test the exact candidate together with the staging app and website; keep a verified export of current live rules for rollback. No production data or credentials are included.
