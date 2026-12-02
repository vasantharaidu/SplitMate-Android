# Pangu — Proposed Flutter Architecture

**Status:** Proposal for review. No Flutter application migration or Firebase schema migration is authorized until this architecture is approved.

## 1. Repository assessment

The current repository is a private, Android-only Kotlin + Jetpack Compose application under `SplitMate_Android_Starter/SplitMateAndroid`. It uses Firebase Authentication (currently anonymous sign-in) and Cloud Firestore. It has no Flutter project, iOS target, web target, Firebase Storage setup, Cloud Functions project, or automated Flutter test pipeline. The existing Android source and Firebase data must be preserved while the Flutter client is introduced.

## 2. Product and platform strategy

Build a single Flutter application for Android, iOS, and Web, with a responsive, original Pangu design. Keep the existing Kotlin Android app available during the migration; do not replace or delete it until the Flutter app has passed the agreed release gates and a data-compatibility plan is verified.

Recommended repository layout:

```text
/
├── ARCHITECTURE.md
├── FIREBASE_SCHEMA.md
├── DEVELOPMENT_PLAN.md
├── flutter_app/                 # Flutter workspace and all platform targets
│   ├── lib/
│   │   ├── app/                 # bootstrap, routing, theme, responsive shell
│   │   ├── core/                # money, currency, errors, auth, sync, utilities
│   │   ├── features/
│   │   │   ├── authentication/
│   │   │   ├── profile/
│   │   │   ├── groups/
│   │   │   ├── invitations/
│   │   │   ├── expenses/
│   │   │   ├── balances/
│   │   │   ├── settlements/
│   │   │   ├── reports/
│   │   │   └── notifications/
│   │   └── shared/              # reusable widgets and design tokens
│   ├── test/
│   ├── integration_test/
│   ├── android/
│   ├── ios/
│   └── web/
├── firebase/
│   ├── firestore.rules
│   ├── firestore.indexes.json
│   ├── storage.rules
│   └── functions/               # trusted invite/ledger operations
└── SplitMate_Android_Starter/   # existing Kotlin app retained during migration
```

## 3. Clean architecture

Use feature-first Clean Architecture with explicit dependency direction:

- **Presentation:** Flutter pages, responsive widgets, form validation, Riverpod state/controllers. No direct Firebase SDK calls in widgets.
- **Domain:** entities, value objects, use cases, repository interfaces, validation and pure financial algorithms. No Flutter or Firebase imports.
- **Data:** repository implementations, Firestore/Storage data sources, DTOs, converters, offline command queue, and error mapping.
- **Infrastructure:** Firebase initialization, Auth providers, callable Functions, App Check, deep-link handling, logging and platform adapters.

Dependency flow: Presentation → Domain ← Data. Firebase-specific code remains in Data/Infrastructure.

### Proposed stack

| Concern | Proposed technology |
|---|---|
| UI | Flutter stable, Material 3, custom Pangu design system |
| State / dependency injection | Riverpod |
| Navigation / deep links | go_router + verified HTTPS links |
| Models / serialization | immutable models + code generation |
| Backend | Firebase Auth, Firestore, Storage, Cloud Functions |
| Security | Firestore + Storage Rules, App Check, server-side validation |
| Local persistence | Firestore offline cache plus a small durable local outbox for user commands |
| Export | XLSX and PDF generation in Dart; platform share/save adapters |
| Notifications | Firebase Cloud Messaging |
| Tests | flutter_test, unit tests, widget tests, integration tests, Firebase Emulator Suite |
| CI | GitHub Actions: format, analyze, test, web build, Android build; iOS build on macOS runner |

Package choices and pinned versions will be finalized against the current Flutter stable release during Phase 0, not guessed in advance.

## 4. Financial domain invariants

1. Store money as signed integer minor units (for example, paise for INR); never use `double` for amounts, shares, rates, balances or settlement calculations.
2. Every group has one explicit ISO-4217 base currency. Each expense and settlement records its currency. Cross-currency entries require an explicit conversion rate, source/target currency, rate timestamp and rounded target minor-unit amount. Never add unlike currencies.
3. Splits are represented as exact integer minor-unit allocations. Percentage and shares-based inputs are converted using deterministic largest-remainder allocation; the allocated sum must equal the expense total exactly.
4. The ledger is the source of truth. Balances are derived from active expenses and confirmed settlements, not trusted client-maintained totals.
5. Expense edits/deletes create immutable audit events. Deletion is a tombstone/void operation, not destructive removal of financial history.
6. Every mutation has a client-generated operation ID for idempotency. Critical multi-document writes use a trusted callable Cloud Function or Firestore transaction; offline commands are queued and visibly marked pending until acknowledged.
7. Settlement supports partial payments. A payment cannot exceed the outstanding amount unless explicitly represented as an overpayment/credit with a supported business rule.
8. Monthly closing creates a dated, currency-specific snapshot and closing record. It does not erase ledger entries; corrections are new audited events.
9. All calculations are pure Dart domain functions and independently tested, including rounding, negative balances, partial payments and currency boundaries.

## 5. Authentication and account lifecycle

- Firebase Authentication supports Google, Apple and email/password recovery (email/password is the fallback and account recovery path; anonymous auth may be offered only as a temporary guest state).
- Link guest credentials to a permanent provider rather than replacing the Firebase UID, preventing orphaned groups.
- User profile documents are keyed by Firebase UID. Public group member profiles expose only display name and avatar metadata needed by group members.
- Apple Sign In is implemented for supported Apple platforms and web configuration; Google provider configuration is required per platform.
- Web OAuth authorized domains, iOS URL schemes/capabilities, Android SHA fingerprints and provider credentials are environment setup prerequisites, not values to commit.

## 6. Invitation and deep-link design

Use a short, revocable invitation document with expiry, usage limits and role policy. A trusted Cloud Function validates the invite and adds the authenticated user atomically. Do not allow clients to self-assign arbitrary group membership.

Invitation URLs use a domain controlled by the product, for example `https://<owned-domain>/join/<opaque-token>`. Web opens an invitation landing/join page; Android uses verified Android App Links; iOS uses Universal Links; if the app is absent, the landing page offers platform-specific install/open instructions. QR codes encode the same HTTPS invitation URL. Do not use Firebase Dynamic Links. A real domain, DNS, Android `assetlinks.json`, Apple AASA file and signing identifiers are required before verified links can be production-tested.

## 7. Authorization model

- Any active group member may read group details, member names, expenses, balances and permitted history, and may add expenses.
- Group roles are owner/admin/member. Only authorized admins can change group settings and manage membership.
- Expense payer(s) and split participants must be valid group members at the time of the transaction; former-member historical records remain readable in the ledger.
- Only the transaction creator or an admin may edit/void an expense, subject to policy; every change is audited.
- Only the payer/recipient or an admin may record/correct a settlement under the settlement policy.
- Firestore/Storage rules enforce ownership, membership, field validation, file limits and immutable audit history. Privileged invitation, role and ledger operations are server validated.
- App Check is enabled before public launch. Emulator tests cover allowed and denied operations.

## 8. Offline and synchronization

Firestore persistence provides cached reads and queued writes where supported. The app distinguishes cached, pending, synced and failed states. Critical ledger operations use idempotent operation IDs and a durable outbox; retries must not duplicate expenses or payments. Conflicts never silently overwrite another user's update. The UI does not claim a pending operation is settled until the server confirms it. Web persistence is opt-in and must account for shared-device privacy.

## 9. Quality, privacy and operations

- No secrets, service-account keys, signing keys or provider private keys in Git. Firebase client configuration is environment-specific and must be reviewed; server credentials live in GitHub/Firebase secrets.
- Use separate Firebase development/staging/production projects.
- Structured logs must avoid tokens, payment details and unnecessary personal data.
- Add crash/error reporting only after privacy review and consent requirements.
- Accessibility: semantic labels, keyboard navigation on web, scalable text, contrast and screen-reader support.
- Responsive navigation: bottom navigation on compact mobile layouts; navigation rail/sidebar on tablet and desktop/web.
- Release readiness includes privacy policy, terms, account deletion workflow, data export, support contact, store metadata and platform compliance.

## 10. Migration and compatibility

The Flutter app will initially use a versioned schema and a staging Firebase project. Before any production migration, inventory existing Pangu groups, expenses, settlements, invitation records and Firebase UIDs. A one-way, idempotent migration tool will preserve document IDs and original timestamps and produce reconciliation totals. Do not rename or delete current collections until migration has been verified against backups. Existing anonymous users need a safe account-linking/recovery flow; anonymous UIDs cannot be reconstructed after app data loss.

## 11. Architecture approval gates

Before implementation, confirm:
- The proposed `flutter_app/` location and retention of the existing Kotlin app during migration.
- The owned HTTPS domain to use for App Links / Universal Links (or agree to defer verified links until one exists).
- The currency policy: one base currency per group, with explicit recorded conversions for foreign-currency expenses.
- The role and edit/void policy described above.

No major application rewrite, production Firestore schema migration, or deployment of new production rules should occur until this proposal is approved.
