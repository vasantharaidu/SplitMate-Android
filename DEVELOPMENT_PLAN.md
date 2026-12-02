# Pangu — Flutter Development Plan

**Status:** Proposed sequence. Implementation begins only after architecture approval. Every phase must leave the repository buildable and must stop on unresolved failures.

## Phase 0 — Repository and environment baseline

- Confirm architecture decisions, product domain, app identifiers, owned invitation domain and Firebase project separation.
- Install/use the current Flutter stable SDK and pin the toolchain in CI.
- Create `flutter_app/` with Android, iOS and Web targets; preserve existing Kotlin app.
- Add environment configuration templates and secret-handling documentation; never commit service account credentials or signing keys.
- Establish GitHub Actions for `dart format --set-exit-if-changed`, `flutter pub get`, `flutter analyze`, `flutter test`, and web/Android builds.
- Gate: all baseline commands pass; iOS build configuration is generated and inspected on macOS CI.

## Phase 1 — Domain foundation and financial correctness

- Implement Money (integer minor units + ISO currency), Currency, allocation, payer and share value objects.
- Implement equal, exact amount, percentage and shares-based split algorithms with deterministic remainder distribution.
- Implement balance derivation, simplified debt recommendations and partial-settlement arithmetic.
- Add exhaustive unit/property-style tests for rounding, zero/negative/large values, uneven splits, overpayments, multi-payer totals and currency mismatch.
- Gate: pure Dart domain tests pass; no floating-point money types in domain models.

## Phase 2 — Firebase foundation and identity

- Configure dev Firebase project, FlutterFire options via environment-specific setup, Auth, Firestore, Storage, Functions and App Check.
- Implement Google and Apple sign-in, guest-to-permanent account linking, profile creation/update, sign-out and account recovery.
- Add auth repository, profile repository, route guards and session restoration.
- Gate: emulator/provider tests pass; UID remains stable when guest identity is linked; no secrets committed.

## Phase 3 — Groups and invitations

- Implement create/list/detail/archive, roles, member directory, invitation creation/revocation/expiry/usage limits.
- Implement callable join flow, HTTPS invitation landing route, QR generation, Android App Links and iOS Universal Links.
- Add Firestore indexes and rules with emulator tests.
- Gate: owner/admin/member authorization matrix passes; expired/revoked/reused invitations are rejected; web fallback works.

## Phase 4 — Expenses and receipts

- Implement expense creation, multiple payers, four split methods, categories, receipt upload, edit/void, search and filters.
- Persist integer allocations; atomically record entity + audit event + idempotency receipt.
- Implement attachment retry and secure Storage rules.
- Gate: multi-user integration tests pass; no duplicate operation on retry; edit/void preserves history and balance reconciliation.

## Phase 5 — Balances and settlements

- Implement member/group balances, simplified debt recommendations, partial settlement records and reversal audit.
- Implement monthly close snapshots and controlled reopen/correction workflow.
- Gate: ledger-derived balances reconcile to zero per currency (within defined rounding policy); partial settlement and reversal tests pass.

## Phase 6 — Offline and synchronization

- Add durable command outbox, idempotent retry, pending/synced/failed states and conflict policy.
- Test airplane-mode expense entry, reconnect, duplicate retries, concurrent updates and cache behavior on Android/iOS/Web.
- Gate: no silent data loss, no duplicate financial entries, and no pending operation shown as confirmed.

## Phase 7 — Reports, notifications and UX completion

- Implement monthly/category/member reports, Excel XLSX and PDF statements, native share/save.
- Add FCM notifications and in-app notification preferences.
- Complete dark/light themes, responsive mobile/tablet/web layouts, accessibility, localization and multi-currency UX.
- Gate: widget tests cover critical screens; export files open in compatible readers; responsive screenshots reviewed.

## Phase 8 — Hardening and release candidates

- Run Firestore/Storage Rules Emulator tests, integration tests, dependency/security review, App Check enforcement, performance profiling and crash-path review.
- Complete privacy policy, terms, data deletion/export, support, store metadata and permission rationale.
- Produce Android APK and AAB, Web production build, and iOS archive configuration/build on macOS with signing secrets supplied securely by repository owner.
- Gate: all tests/analyze/builds green; staging end-to-end scenarios pass; data migration rehearsal reconciles legacy Pangu records.

## Continuous quality gate

After every implementation phase and meaningful change, run in order:

1. `dart format --output=none --set-exit-if-changed .`
2. `flutter pub get`
3. `flutter analyze`
4. `flutter test`
5. Relevant Firebase Emulator Suite tests.
6. `flutter build web` and `flutter build apk` once platform scaffolding exists.

Do not continue to the next phase while any required command has an unresolved failure. Record the command, failure and corrective commit in the phase notes.

## Release artifacts and external prerequisites

- Android APK/AAB: Android application ID, Play signing configuration and Firebase Android app registration.
- iOS: Apple Developer Team, bundle ID, provisioning profiles/certificates and Firebase iOS app registration; build on macOS.
- Web: hosting domain, Firebase web app registration, OAuth authorized domains, HTTPS hosting and invitation routing.
- App links: owned domain DNS, Android `assetlinks.json`, Apple AASA and production signing identifiers.
- Google/Apple login: provider setup and platform OAuth credentials.
- Push notifications: APNs key/certificate and FCM configuration.

No release credentials or signing secrets should be requested in chat or committed to the repository.
