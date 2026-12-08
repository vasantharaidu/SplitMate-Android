# Pangu product redesign and feature roadmap

## Product direction

Build an original, polished Pangu shared-expenses experience informed by common interaction patterns in Splitwise and Settle Up. Do not copy their branding, screen artwork, or proprietary assets. Preserve the existing Kotlin + Jetpack Compose Android client and current Firebase data while improving it incrementally; no Flutter migration or production schema migration is implied by this plan.

## Visual system

- Canvas: warm off-white `#F8FAFC`; elevated white surfaces with clear grouping and generous spacing.
- Brand: multicolour P mark; blue-to-teal hero surfaces; green for positive/settled states; coral for due/negative states; amber and violet for categories and secondary actions.
- Typography: strong page title, clear numeric hierarchy for balances, concise supporting labels.
- Navigation: Home, Groups, Activity, Reports, Profile/Settings. Group detail uses clear Overview, Expenses, Balances, Members and Activity sections.
- Interaction: prominent Add expense action; dedicated Add member action; consistent empty/loading/error states; accessible touch targets; responsive layouts.
- Avoid long unstructured forms on the group overview. Move expense creation/editing into focused flows and separate ledger/history from entry forms.

## Current Kotlin app baseline (verified from branch source)

Already present:
- Firebase-backed groups and secure 64-character invite tokens.
- Join-by-token flow.
- Equal and custom amount/percentage expense splits; single payer selection.
- Expense edit and delete, with immutable add/delete activity events.
- Member removal/rejoin history and owner handoff when leaving.
- Derived member balances and suggested settlements; record-payment action.
- Categories, category charts, CSV/export support and settings/support screens.

Known UX/product gaps:
- Group invitation is presented as “Share secure invite”; there is no clearly named Add member action or concise join instructions.
- A solo group owner cannot leave because there is no successor. The UI does not explain an archive-and-leave path.
- Custom weighted/share splits are missing.
- Expense entry and group detail are dense, vertically stacked forms rather than focused flows.
- No verified in-app support yet for multi-payer expenses, receipt attachments/OCR, recurring expenses, expense comments, multi-currency conversion, advanced search, push notifications, or a durable offline command queue. These must be implemented and tested rather than represented by decorative controls.

## Delivery phases

### Phase 1 — Fix core group flows and redesign primary screens
- Add a visible Add member action with copy/share invitation and explicit join instructions.
- Verify join with a second Firebase account end-to-end; tighten invite authorization and test Firestore rules before production deployment.
- Add weighted/share-based custom splitting with exact-total validation.
- Design the Home dashboard, Groups list, Group Details and Add Expense flows around the Pangu visual system.
- Add a safe solo-owner archive/leave workflow that preserves historical records and keeps archived data access policy explicit.
- Keep the current schema compatible; no destructive data migration.

### Phase 2 — Expense workflow completeness
- Multiple payers on one expense.
- Exact amount, percentage and weighted shares splits with deterministic rounding.
- Receipt attachment, secure Storage rules and optional OCR after permissions/backend setup.
- Expense comments, edit history, search and date/category/member filters.
- Recurring expense templates and scheduled creation with clear timezone behavior.

### Phase 3 — Balances and settlement quality
- Debt simplification that minimizes transfers without changing net balances.
- Partial settlements, settlement notes, correction/reversal history and reminders.
- Member-level balance detail and settlement timeline.
- Currency-safe balance calculations; do not combine unlike currencies.

### Phase 4 — Reports, sync and release hardening
- Monthly/category/member analytics, CSV plus spreadsheet/PDF exports.
- Notification preferences and Firebase Cloud Messaging.
- Offline/pending/synced/error states with idempotent writes and conflict handling.
- Accessibility, dark theme, tablet layouts, localization and performance.
- Firestore Rules Emulator tests, unit tests for split/balance arithmetic, integration tests and signed APK verification.

## Release gates

- Every phase builds successfully before the next phase starts.
- No feature is called complete until its Firestore rules, data behavior, error handling and multi-account flow are tested.
- Never deploy Firestore rules or change production data as part of a UI-only commit without a separate verification step.
- Preserve the existing `design/premium-fintech-refresh` branch; this roadmap is being developed on `feat/pangu-product-redesign`.
