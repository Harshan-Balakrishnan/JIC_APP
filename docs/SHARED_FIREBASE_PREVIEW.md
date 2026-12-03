# Separate Firebase projects: integration boundary

## Confirmed owner decision

The website and Android app use **different Firebase projects**. This document replaces the earlier, incorrect assumption that they share one Firebase project.

Do not deploy a combined Firestore or Storage rules file to either project, configure either client to read the other project's Firebase data, copy authoritative inventory/prices/orders/payment decisions between projects, or treat a publication in one project as automatically available in the other.

Each Firebase project may continue to serve its own app authentication, editorial content, media, notifications and app-specific features during migration. They remain separate until an explicitly approved identity and migration plan says otherwise.

## ERP integration direction

JIC ERP Pro is intended to become the authoritative source for product catalogue, SKU/location mappings, prices, physical inventory, orders, payment reconciliation, POS and accounting.

The website and Android app will consume an ERP-owned, versioned API. They do not need to share Firebase to do this. The ERP API must validate future authenticated requests against approved identity issuers for each client; a token from one Firebase project must not be assumed valid in the other.

## Existing Firestore publication preview

The current catalogue_publication/current implementation is a legacy staging experiment tied to a Firebase project. It is **not** the final cross-channel transport and must not be treated as a live ERP integration. Keep ERP preview flags disabled until the direct ERP API client is implemented and tested, or until a separately approved staging publisher for each Firebase project is designed.

The emulator-only publisher remains local synthetic tooling. It does not deploy rules or write to a production Firebase project.

## Required validation

Before any future Firebase rule change, test that project's own current rules and storage access independently in its own non-production emulator/project. Verify users cannot access another customer's orders or private receipt evidence and only trusted server code can change order/payment state. Do not change either Firebase project's production rules as part of this PR.
