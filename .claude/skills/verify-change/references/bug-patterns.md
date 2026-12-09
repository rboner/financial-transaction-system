# Bug patterns for this project

Scan the table, open only entries whose "Diff to scan for" matches touched files. Most diffs match 0 to 2. Paths are relative to the repo root; Java classes live under `backend/src/main/java/com/rboner/finance/`.

| Letter | Pattern | Diff to scan for |
|---|---|---|
| A | Stale stack | Anything under `backend/`, `frontend/`, or `docker-compose.yml` |
| B | Stale frontend / contract drift | Controllers, `*Dtos.java`, `frontend/src/api/*`, `docs/openapi.json` |
| C | Ownership and role gates | Controllers, `security/AccessPolicy`, `account/AccountAccess`, `security/SecurityConfig`, any query taking an id, `App.tsx` routes |
| D | Idempotency | `transaction/MoneyMovementService`, `RequestFingerprint`, `IdempotentRequest`, `MovementDialog.tsx`, `lib/errors.ts` |
| E | Ledger and money invariants | `transaction/*`, `account/Account*`, `reconciliation/*`, amount types in `common/money`, `frontend/src/lib/amount.ts` |
| F | Migrations | `backend/src/main/resources/db/migration/V*.sql`, JPA entity fields |
| G | Locking and timeouts | `LedgerPostingService`, `MoneyMovementService`, `PendingTransactionSweeper`, `application.yml` timeouts, repository lock queries |
| H | Error contract | `common/error/*`, new exceptions, `@ExceptionHandler`, validation annotations |
| I | Istanbul day boundaries | `common/time/BusinessCalendar`, `report/ReportRepository` SQL, `TransactionSearchCriteria`, `from`/`to` filters, `frontend/src/lib/format.ts` dates |
| J | Amount format per language | `frontend/src/lib/amount.ts`, `lib/format.ts`, `MovementDialog.tsx`, amount filters |
| K | i18n parity | `frontend/src/i18n/locales/**`, `backend/src/main/resources/messages*.properties`, new `t(...)` keys |
| L | Perf | Repository methods, `JdbcClient` SQL, list endpoints, `AccountDirectory`, new loops over pages |
| M | UI control quirks | Any form, dialog, select, date picker or toggle the case drives |
| N | Edge layer | `frontend/nginx.conf`, `frontend/proxy_api.inc` |
| O | Audit log | `audit/*`, domain events (`AccountOpened`, `AccountStatusChanged`, `CustomerRegistered`, `CustomerProfileUpdated`) |

## A. Stale stack

- **Goes wrong:** the browser exercises images built before the diff, so a PASS proves nothing.
- **Test:** Phase 2 step 1 freshness check; rebuild with `docker compose up -d --build --wait`. If freshness cannot be confirmed, the run is PARTIAL.

## B. Stale frontend / contract drift

- **Goes wrong:** an endpoint or JSON field is renamed on one side only. The UI gets 404 `NOT_FOUND`, or renders `undefined`/empty where a value belongs. `docs/openapi.json` not updated makes `OpenApiContractIntegrationTest` fail.
- **Test:** drive the screen that consumes it; check `browser_network_requests` for 404s and the ARIA tree for blank cells. Compare the response with `frontend/src/api/types.ts` and `docs/openapi.json`.
- **Covering tests:** `OpenApiContractIntegrationTest`, `ApiIntegrationTest`.

## C. Ownership and role gates

- **Goes wrong:** a customer reads or moves money on another customer's account, transaction or report; or a forbidden access returns 404/500 instead of 403; or the recipient of a transfer sees the sender's balance; or a customer sees the cash (SYSTEM) ledger entry in transaction detail.
- **Test:** sign in as ayse, request mehmet's resource by id (resolve ids at run time), expect 403 `FORBIDDEN`. Admin-only routes (`/musteriler`, `/islemler`, `/mutabakat`, `/denetim`) must send a customer to `/`, which lands on `/hesaplar`. `SecurityConfig` gates only `/api/v1/admin/**`; `GET /transactions`, `PATCH /accounts/{id}/status` and `POST /customers` rely on the service check, so probe them too. Recipient lookup must show a masked name (`Ay** Yı****`).
- **Covering tests:** `ApiIntegrationTest`, `MoneyMovementIntegrationTest`, `ReportIntegrationTest`.

## D. Idempotency

- **Goes wrong:** a resend moves money twice; the same key with a different request is accepted instead of 422 `IDEMPOTENCY_KEY_REUSED`; the UI generates a new key on "try again" after an unknown outcome; `10` and `10.00` fingerprint differently.
- **Test:** in the UI (`MovementDialog.tsx`), the key stays the same while the outcome is unknown (network error, 5xx without a recorded transaction, `TRANSACTION_IN_PROGRESS`): fields locked, button "Try again", the resend replays with `Idempotent-Replayed: true`. After a recorded FAILED result (a 422, or a 503 `LOCK_TIMEOUT` carrying `transaction`) there is no "Try again", the fields are editable, Submit stays enabled, and the next send carries a new key and a new reference number. Simulate "unknown outcome" by letting the POST reach the server and replacing the response with a 502 (execute.md, Techniques). API probe: same key + same body twice → 201 then 200 with `Idempotent-Replayed: true` and the same `referenceNo`; same key + different amount → 422. Confirm exactly one `transactions` row for the key.
- **Covering tests:** `MoneyMovementIntegrationTest`, `ConcurrencyIntegrationTest`, `RequestFingerprintTest`.

## E. Ledger and money invariants

- **Goes wrong:** a SUCCESS transaction without exactly two entries summing to zero; entries on a FAILED transaction; `accounts.balance` drifting from its ledger sum; a negative customer balance; amounts serialized as JSON numbers; UI sums done in floating point.
- **Test:** the execute.md step 5a SQL, then `GET /api/v1/admin/reconciliation` must return `"consistent": true`. Posting rule boundaries: an amount equal to the balance and equal to `1000000.00` are accepted; one minor unit more is rejected.
- **Covering tests:** `ReconciliationIntegrationTest`, `PostingRulesTest`, `HistoryProtectionIntegrationTest`, `BalanceAtIntegrationTest`.

## F. Migrations

- **Goes wrong:** an edited `V1` to `V4` changes its checksum, so every existing database fails Flyway validation and the backend never becomes ready; an entity field without a migration fails `ddl-auto: validate`; a new migration weakens a history-protection trigger.
- **Test:** add-only `V5__...` files. After the rebuild: backend healthy, `SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank;` shows the new row. Triggers still reject `UPDATE ledger_entries` (the integration test proves it; do not try it on the demo DB).
- **Covering tests:** every integration test starts from migrations; `HistoryProtectionIntegrationTest`.

## G. Locking and timeouts

- **Goes wrong:** accounts locked in an order other than ascending id (deadlock under opposing transfers); the cash account locked (all deposits queue); a lock wait without `lock_timeout` (request hangs); a PENDING transaction never closed.
- **Test:** locally only the lock-timeout path is reachable: the data-blocker-resolver's held-lock recipe, then submit in the UI and expect 503 `LOCK_TIMEOUT`, a FAILED row with that code, and an unchanged balance. Deadlocks and volume races are integration-test-only.
- **Covering tests:** `ConcurrencyIntegrationTest`, `PendingTransactionSweeperIntegrationTest`, `DatabaseSafeguardsIntegrationTest`.

## H. Error contract

- **Goes wrong:** an exception escapes as a 500 where a 4xx belongs; the body is not `application/problem+json` or lacks `code`/`requestId`; a stack trace, SQL, or class name leaks; a failed money movement omits its `transaction`.
- **Test:** trigger the rejection the diff concerns; read the body via `browser_network_request`; grep the backend log by `requestId` for `Unexpected error`.
- **Covering tests:** `ApiIntegrationTest`.

## I. Istanbul day boundaries

- **Goes wrong:** a filter or report day computed in UTC instead of `Europe/Istanbul`; the `to` day excluded; a reference number dated by the UTC day; a date outside 1900-01-01..9999-12-31 giving a 500 instead of 400 `VALIDATION_FAILED`; a half-typed year in `DateFilter` sending a request, or a page formatting live filter state and blanking (there is no error boundary).
- **Test:** locally you cannot move the clock. Use existing rows: a transaction created between 21:00 and 24:00 UTC belongs to the next Istanbul day; filter by that day and confirm it appears. Otherwise defer to the covering tests and state it.
- **Covering tests:** `ReportIntegrationTest`, `BusinessCalendarTest`, `ApiIntegrationTest` (history `from`/`to`), `MoneyMovementIntegrationTest` (reference date).

## J. Amount format per language

- **Goes wrong:** "1.250,50" parsed as 1.25 in English or 125050 in Turkish; a display amount formatted in the wrong locale; rounding beyond two decimals.
- **Test:** drive the same movement in English (`1,250.50`) and Turkish or Spanish (`1.250,50`); the success alert and the SQL `amount` must both be `1250.50`.
- **Covering tests:** `frontend/src/lib/amount.test.ts`, `format.test.ts`.

## K. i18n parity

- **Goes wrong:** a key added in `tr` but not `en`/`es` (raw key or Turkish text in other languages); a missing plural form; a server validation message missing from a `messages_*.properties` file (falls back to English).
- **Test:** switch language with the endonym buttons and re-snapshot the changed screen. For server field messages, submit an invalid field with each language active.
- **Covering tests:** `frontend/src/i18n/locales.test.ts`, `npx tsc -b` (keys are typed from `tr`), `ApiIntegrationTest` (Accept-Language).

## L. Perf

- **Goes wrong:** a per-row query (loading accounts or customers one by one for a history page), a report that loads transactions into memory instead of aggregating in SQL, an unbounded date range.
- **Test:** time the touched endpoint with `curl -s -o /dev/null -w '%{time_total}'` against `:8080`; read the code for repository calls inside loops. SQL statement counts are not observable from the running stack; recommend a follow-up with Hibernate SQL logging if suspected.

## M. UI control quirks

- **Goes wrong (test-side):** JS-set input values that never reach React state; MUI select options clicked before the listbox renders; DatePicker sections typed in the wrong order for the locale; a toggle read from `[checked]` instead of `[pressed]`; the movement dialog's success view mistaken for a closed form.
- **Test:** follow the quirk list in `prompts/execute.md`; always pair the UI observation with the three-layer mutation check.

## N. Edge layer

- **Goes wrong:** the login limit (10/min, burst 5) or the API limit (30 r/s, burst 60) changed or no longer returns problem+json 429 with `Retry-After`; `X-Request-Id` no longer forwarded, breaking log correlation.
- **Test:** only when the diff touches nginx files: burst the sign-in endpoint through `:3000` and expect 429 problem+json; check the backend log line carries the nginx request id.

## O. Audit log

- **Goes wrong:** a customer/account change without an `audit_log` row; a row with personal data in `details`; a no-op status change recorded; an audit row surviving a rolled-back change.
- **Test:** after the mutation, `SELECT action, subject_type, subject_id, details FROM audit_log WHERE request_id = '<X-Request-Id>';`; admin `/denetim` shows it newest first.
- **Covering tests:** `AuditLogIntegrationTest`.
