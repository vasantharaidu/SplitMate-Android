# Pangu — Proposed Firebase Schema

**Status:** Proposed for architecture review. This is a new versioned schema; it does not authorize changing or deleting existing production documents.

## Design rules

- Firestore document IDs are stable opaque IDs; Firebase UID is the identity key.
- Money values are integer minor units, never floating-point numbers.
- Every group has a single base ISO-4217 currency.
- Timestamps are Firestore server timestamps where possible.
- Critical writes carry an idempotency `operationId`.
- Ledger/audit records are append-only. Corrections are explicit events/tombstones.
- Authorization is enforced in rules and trusted Cloud Functions, not by hiding UI controls.

## Collections

### `users/{uid}`

| Field | Type | Purpose |
|---|---|---|
| displayName | string | Public display name |
| email | string? | Private account email; avoid exposing to other members |
| photoURL | string? | Avatar URL |
| providerIds | string[] | Linked provider identifiers |
| defaultCurrency | string | ISO-4217 preference |
| locale | string | Formatting preference |
| createdAt / updatedAt | timestamp | Lifecycle |
| accountStatus | string | active / deletion_pending / deleted |

### `groups/{groupId}`

| Field | Type | Purpose |
|---|---|---|
| name | string | Group display name |
| ownerUid | string | Immutable initial owner identity |
| adminUids | string[] | Authorized administrators |
| memberUids | string[] | Current active membership; bounded size |
| baseCurrency | string | Group ledger currency |
| schemaVersion | integer | Schema evolution |
| settings | map | Group policy and defaults |
| createdAt / updatedAt | timestamp | Lifecycle |
| archivedAt | timestamp? | Archive without deletion |

Group membership details live in `groups/{groupId}/members/{uid}`: `uid`, `displayNameSnapshot`, `role`, `joinedAt`, `status`, `leftAt`. This supports historical member identity after leaving. Group summary documents are projections only, never the financial source of truth.

### `groups/{groupId}/invitations/{inviteId}`

Fields: `tokenHash`, `createdByUid`, `roleOnJoin`, `expiresAt`, `maxUses`, `useCount`, `revokedAt`, `createdAt`. Store a hash of the opaque invitation token rather than the raw token. Joining is performed by a trusted function that validates expiry, revocation, capacity and identity, then atomically creates membership and increments usage. Public lookup must not disclose group member data.

### `groups/{groupId}/expenses/{expenseId}`

| Field | Type | Purpose |
|---|---|---|
| title / note | string | Expense description |
| amountMinor | integer | Positive total in group base currency |
| currency | string | Must equal group currency unless explicit conversion metadata exists |
| categoryId | string | Category reference |
| incurredAt | timestamp | Expense date |
| createdAt / updatedAt | timestamp | Server lifecycle |
| createdByUid | string | Creator |
| status | string | active / voided |
| splitMethod | string | equal / exact / percentage / shares |
| splitTotalMinor | integer | Exact allocation sum |
| conversion | map? | Source currency, source minor units, rate numerator/denominator, rate timestamp and target minor units |
| receiptRefs | string[] | Storage object paths |
| operationId | string | Idempotency key |

Payers: `groups/{groupId}/expenses/{expenseId}/payers/{uid}` with `uid`, `amountMinor`, `displayNameSnapshot`. The sum of payer allocations equals `amountMinor`.

Shares: `groups/{groupId}/expenses/{expenseId}/shares/{uid}` with `uid`, `shareMinor`, `inputValue` (integer basis points or shares units), and `displayNameSnapshot`. The sum of `shareMinor` equals `amountMinor`. Exact integer allocations are stored; original percentage/share inputs are retained for audit/explanation.

### `groups/{groupId}/ledgerEvents/{eventId}`

Append-only financial ledger events: `eventType` (expense_created, expense_edited, expense_voided, settlement_recorded, settlement_reversed, month_closed), `entityId`, `actorUid`, `operationId`, `before` / `after` snapshots or references, `reason`, `createdAt`. Deny client update/delete. Prefer trusted Functions for writes that must atomically update the entity and audit event.

### `groups/{groupId}/settlements/{settlementId}`

Fields: `fromUid`, `toUid`, `amountMinor`, `currency`, `paidAt`, `recordedByUid`, `note`, `status` (confirmed / reversed), `operationId`, `createdAt`. Partial payments are separate settlement records. Reversal is a new event, never destructive deletion.

### `groups/{groupId}/monthlyClosings/{YYYY-MM}`

Fields: `periodStart`, `periodEnd`, `currency`, `ledgerWatermark`, `balancesMinorByUid`, `totalExpenseMinor`, `totalSettledMinor`, `closedByUid`, `closedAt`, `reopenedAt`, `reopenedByUid`. A closing snapshots the ledger at a watermark; it does not mutate old entries.

### `groups/{groupId}/categories/{categoryId}`

Fields: `name`, `iconKey`, `createdByUid`, `isArchived`, `createdAt`, `updatedAt`.

### `groups/{groupId}/notifications/{notificationId}`

Fields: `recipientUid`, `type`, `entityId`, `title`, `body`, `readAt`, `createdAt`. Do not store secrets or unnecessary personal information.

### `groups/{groupId}/operationReceipts/{operationId}`

Server-owned idempotency receipts: `actorUid`, `operationType`, `resultEntityId`, `payloadHash`, `createdAt`. A repeated operation ID with a different payload is rejected.

## Firebase Storage paths

- `users/{uid}/avatars/{fileId}`
- `groups/{groupId}/receipts/{expenseId}/{fileId}`
- `groups/{groupId}/exports/{uid}/{fileId}` (optional temporary exports)

Storage rules validate authentication, current group membership, path ownership, MIME type, maximum file size and permitted delete/update behavior. Receipt metadata is recorded in Firestore. Never trust client-supplied MIME type alone.

## Indexes and query patterns

Expected composite indexes include:
- expenses by `incurredAt desc` and `status`
- expenses by `categoryId` and `incurredAt desc`
- settlements by `paidAt desc`
- ledgerEvents by `createdAt desc`
- notifications by `recipientUid` and `createdAt desc`

Group lists query current membership. Search should use bounded date/category/member filters; Firestore is not a full-text search engine. For initial scale, client-side search is limited to a paged local result set; external search infrastructure is a separate decision.

## Security and atomicity

- Users read/update only their permitted profile fields.
- Current members read group data; admin-only operations validate role from trusted membership documents.
- Client expense creation is validated or routed through a callable Function; payer and share UIDs must be current group members.
- Expense entity update + ledger audit + idempotency receipt must be one atomic transaction/batch in trusted backend logic.
- Settlement creation validates payer/payee, positive integer amount, currency, outstanding balances and idempotency.
- Storage rules require membership and enforce upload limits.
- Deny direct writes to immutable ledger/audit and operation receipt records.
- Use Firebase Emulator Suite tests for positive and negative access cases.

## Existing-data compatibility

Current Android collections use `groups/{id}`, `groups/{id}/expenses`, `groups/{id}/settlements`, and top-level `invites/{code}`, with legacy fields such as `memberIds`, `memberNames`, `amount`, `paidBy` and `shares`. The new model is intentionally normalized and versioned. A migration adapter must map legacy data to integer minor units, preserve IDs/timestamps, validate currency assumptions, and reconcile totals before any production cutover. Do not infer currency for legacy records without an explicit approved rule.
