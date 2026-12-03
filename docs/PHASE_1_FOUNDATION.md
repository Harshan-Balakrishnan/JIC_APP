# Phase 1 - customer app foundation

- Existing order status operations already use a callable. Rules now prevent direct order writes. This avoids bypassing transition, stock and reward coordination.
- New checkout request IDs are bounded and content fingerprints prevent mismatched replay; retries return their original result before checking current opening or scheduling conditions. Older records without fingerprints remain readable.
- Business settings update uses a server-side admin-only callable, validates a complete settings payload, and writes brand, hours, delivery and audit together. Deploy the callable, app and rules as a coordinated **staging** release. Do not deploy the rules alone.
- Added source test workflow and shared catalogue contract snapshot. These are not emulator, device or full Gradle tests; the wrapper JAR is missing and the repository has previously tracked build artifacts. Ignore future outputs; existing tracked generated files require a reviewed cleanup commit, with no history rewrite.
- Tests still required: Firebase allowed/denied rule and callable integration tests; replay during closure, concurrent retry, settings batch success/failure; Android Gradle unit/lint/debug/release builds and device tests. Do not enable production ordering until shared ERP stock ownership, SKU mapping and payment reconciliation have been implemented and verified.
