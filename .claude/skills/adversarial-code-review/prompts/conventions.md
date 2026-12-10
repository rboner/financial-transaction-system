# Financial Transaction System Code Review Conventions

You are reviewing a financial transaction and money transfer system: customers hold TRY, USD and EUR accounts, deposit, withdraw and transfer money. Balances derive from a double-entry ledger. Money correctness is the product: a lost, duplicated or unbalanced movement, a negative customer balance or one customer seeing another's data is the worst possible defect.

Repo root: the directory `git rev-parse --show-toplevel` prints.
- Backend: `backend/` (Java 21, Spring Boot 4, Spring Data JPA on Hibernate 7, Spring Security JWT, PostgreSQL 17, Flyway). Code in `backend/src/main/java/com/rboner/finance/{account,customer,transaction,report,reconciliation,audit,security,common,config}`. Migrations in `backend/src/main/resources/db/migration/V*.sql`. Field messages in `messages.properties`, `messages_tr.properties`, `messages_es.properties`.
- Frontend: `frontend/src` (React 19, TypeScript, Vite, MUI 7, TanStack Query, Zustand, i18next with `tr` as source and `en`, `es` translations in `src/i18n/locales/<lang>/*.json`). nginx config in `frontend/nginx.conf` and `frontend/proxy_api.inc`.
- Docs: `README.md`, `docs/MIMARI.md`, `docs/API.md` (each has an English half on top and a Turkish half below), `docs/openapi.json` (the API contract).

## Severity Levels

- **BLOCKING**: Must fix before submitting. Money moved twice or lost, an unbalanced ledger pair, a path to a negative customer balance, a cross-customer read or write, weakened history protection, an edited applied migration, a leaked stack trace or counterparty balance, broken API contract, failing tests, typecheck or lint.
- **HIGH**: Strong expectation to fix. Lock or isolation mistakes that only bite under concurrency, wrong Istanbul day boundaries, missing error mapping at the HTTP boundary, performance footguns on history or report queries, convention violations that cause real confusion.
- **MEDIUM**: Should fix. Naming, minor convention mismatches, missing edge cases in tests, one-sided doc updates.
- **LOW**: Consider fixing. Suggestions, nits, alternative approaches. Author's discretion.

## Severity Point Map

- **BLOCKING** = 10 points
- **HIGH** = 5 points
- **MEDIUM** = 3 points
- **LOW** = 1 point

## Investigation Methodology

1. **Read the review packet first.** Treat its scope summary, changed-file list, tracked diff text, untracked file payloads and verification results as authoritative.
2. **Read every changed file completely.** Do not skim. Do not skip tests, migrations, locale files or docs. If the user asked for specific paths, keep findings anchored to that scope unless a neighboring file is required to explain impact.
3. **Understand the full context.** Read callers, callees and neighbors. For money movement, trace `TransactionController` -> `MoneyMovementService.execute` -> `LedgerPostingService.post` -> `PostingRules.check` -> `Account.withdraw/deposit` + `LedgerEntry.debit/credit`. For reads, trace controller -> service (`TransactionQueryService`, `ReportService`, `ReconciliationService`) -> repository or `JdbcClient` SQL. For schema changes, read the entity, every `V*.sql`, and the integration tests that cover the table.
4. **Use the packet's verification results as default evidence.** Do not rerun `./mvnw verify` or the whole frontend suite. If verification is missing for an affected area, say so, or run only the narrow command that settles the question (for example `./mvnw -q test -Dtest=PostingRulesTest`).
5. **Docs are part of the contract.** `docs/API.md`, `docs/MIMARI.md` and the README test table describe behavior precisely. A code change that makes them false is a finding.

## What To Check

### Money Movement Correctness
- Every successful transaction writes exactly two `LedgerEntry` rows (one DEBIT negative, one CREDIT positive) that sum to zero, in the same database transaction that updates balances and calls `tx.markSucceeded`. Any path that writes one side, writes outside that transaction, or updates `Account.balance` without the matching entries is BLOCKING.
- All business rules are evaluated in `PostingRules.check` BEFORE any balance or ledger change. A rejection is a returned `Rejection` value that leads to `tx.markFailed(...)` in the same transaction; it is not an exception and not a rollback. A new rule added after `source.withdraw(...)`, or one that throws instead of returning a `Rejection`, breaks the "rules before changes" design.
- Boundary semantics are deliberate: an amount equal to `app.transactions.max-amount` is accepted, an amount equal to the balance is accepted (`PostingRulesTest`). Check `compareTo` direction on any changed comparison.
- `BigDecimal` only, compared with `compareTo`, never `equals` (scale-sensitive: `10` vs `10.00`) and never `double`. Money values that leave the API keep scale 2; judge the response value, not the SQL spelling (a JPQL `coalesce(sum(e.amount), 0)` followed by `.setScale(2)` is correct). Amounts cross the API as strings.
- `SAME_ACCOUNT` is rejected in `MoneyMovementService.transfer` before a transaction row exists; the DB `ck_transactions_distinct_accounts` is the second line. Transfers resolve the target by account number and must filter to `AccountType.CUSTOMER` so SYSTEM cash accounts are never a transfer target.
- Customer callers can operate only their own accounts (`AccountAccess.requireOperable`) and never a SYSTEM account directly.
- Reference numbers come from `transaction_reference_seq` and the Istanbul business day (`calendar.today()`), not the UTC date.

### Concurrency, Locking and Transaction Boundaries
- `LedgerPostingService.post` is `@Transactional(propagation = MANDATORY)` and must run inside `MoneyMovementService`'s `TransactionTemplate`. Calling it outside one, or changing propagation, silently changes the boundary.
- Customer accounts are locked with `AccountRepository.findByIdForUpdate` (PESSIMISTIC_WRITE, rendered as `FOR NO KEY UPDATE`) in ascending id order. Any new lock acquisition must respect that global order or it creates deadlocks between opposite transfers.
- The first read of a customer account inside the posting transaction must be the locking read. Reading it unlocked first (even via `findById` or a lazy association) lets Hibernate reuse the stale entity from the persistence context, so the validated balance is not the updated one.
- SYSTEM cash accounts are never locked and their `balance` column is never updated (hot account). Their balance is summed from the ledger, and `balance_after` is not stored for them. A change that locks or updates cash rows serializes all traffic of a currency: HIGH at least.
- `lock_timeout` is set with `set_config('lock_timeout', ..., true)` (transaction-local) at the start of posting. It is a money-posting rule: `AccountService.changeStatus` and `MoneyMovementService.markFailed` take short row locks without it, bounded by the 30s `statement_timeout`; that is not a finding. `PessimisticLockingFailureException` maps to FAILED `LOCK_TIMEOUT` (503). A catch that swallows other exceptions as lock timeouts, or a non-local `SET`, is a finding.
- SUCCESS commits atomically with the money movement. `PendingTransactionSweeper` relies on this: a PENDING row past `pending-timeout` never moved money, so it is closed FAILED `PROCESSING_TIMEOUT` with `FOR UPDATE SKIP LOCKED`. Anything that moves money in a transaction that does not also flip the status breaks the sweeper's safety argument: BLOCKING.
- No external calls, sleeps, or long work while account locks are held. Remember `idle_in_transaction_session_timeout` (10s) and `statement_timeout` (30s) from `application.yml` `connection-init-sql`; work that holds a transaction open idle will be killed by PostgreSQL.
- `@Version` on `Account` and `Customer` is a second line of defense. `ObjectOptimisticLockingFailureException` maps to 409 `CONCURRENT_MODIFICATION`; check that new update paths surface it rather than a 500.
- Multi-query reads that must agree (statement opening balance, totals and rows; reconciliation checks; transaction detail with entries) run in `@Transactional(readOnly = true, isolation = REPEATABLE_READ)` like `ReportService`, `TransactionQueryService` and `ReconciliationService`. A new read path that issues several queries without that snapshot can show a deposit in one query and miss it in the next.
- Self-invocation bypasses Spring proxies: a `@Transactional` method called from the same bean does not start a transaction. Check every new annotation is reached through the proxy.

### Idempotency
- Every money-moving POST requires `Idempotency-Key` (8 to 100 chars `[A-Za-z0-9_-]`). Uniqueness is `UNIQUE (initiated_by, idempotency_key)`; keys are per user.
- `RequestFingerprint.of(MovementCommand)` hashes type, source id, target id, `amount.stripTrailingZeros().toPlainString()` and description. Any new field on `MovementCommand` or on the request DTOs that affects the outcome MUST be added to the fingerprint, or the same key with a different request replays the old result instead of returning 422 `IDEMPOTENCY_KEY_REUSED`.
- Replay semantics: same key + same fingerprint returns the stored result (200 with `Idempotent-Replayed: true`; a FAILED one re-throws `MovementFailedException` with the same reference number). Still PENDING returns 409 `TRANSACTION_IN_PROGRESS`. A concurrent duplicate is caught as `DataIntegrityViolationException` on the PENDING insert and turned into a replay. Changes to this flow need a concurrency test.
- An unexpected exception during posting marks the row FAILED `INTERNAL_ERROR` via `markFailedQuietly` and rethrows; a resend with the same key must return the recorded FAILED result, not move money.
- Frontend: `MovementDialog` holds the key in a ref (`useRef(crypto.randomUUID())`, read as `idempotencyKey.current`). `canResendSameKey` decides when the same key is resent (network error, 5xx without a recorded transaction, `TRANSACTION_IN_PROGRESS`); the fields stay locked meanwhile. After a recorded FAILED result (`ApiError.transaction`) Submit stays enabled, the fields are editable, and `submit` assigns a new key, so the next send is a new transaction (`docs/MIMARI.md` section 6). Generating a new key on a retry whose outcome is unknown can move money twice: BLOCKING. Keeping the key after a recorded FAILED result only replays that failure: HIGH.

### Security and Access Control
- Authorization lives in the service layer: `AccessPolicy.requireAdmin`, `AccessPolicy.requireCustomerAccess`, `AccountAccess.requireReadable/requireOperable`, `CurrentUser.owns/canAccessCustomer`. A new endpoint or service method that loads a resource by a client-supplied id without one of these checks is an IDOR: BLOCKING.
- `SecurityConfig` permits only `POST /api/v1/auth/login`, Swagger, health/info and the management port; `/api/v1/admin/**` requires ADMIN. That is the only role rule in the filter chain: `GET /api/v1/transactions`, `PATCH /accounts/{id}/status`, `POST /customers` and institution-wide reports rely on the service check alone, and each `requireReadable`/`requireOperable` call site is its own guard. New admin features belong under `/admin` or call `requireAdmin`.
- Account-scoped reports return `FORBIDDEN` to non-owners; institution-wide reports are admin only. In transaction detail a customer sees only their own ledger entry, never the counterparty's balance or the cash entry. The recipient lookup masks the owner name (`Ay** Yı****`). Any response that leaks the counterparty's balance, `balance_after`, or an unmasked name is BLOCKING. The cash account's number (`SYS-CASH-TRY`) is not secret: `TransactionResponse` and the FAILED problem body's `transaction` carry it, history nulls it, the UI labels it via `CASH_SIDE`.
- Login must keep its timing-safe dummy BCrypt comparison for unknown users and a generic `INVALID_CREDENTIALS`. JWT secret must stay at least 32 bytes (startup check). No token or password in logs or `toString` (`SensitiveToStringTest`).
- SQL built with `String.format` (`ReportRepository`, `ReportScope`) may only interpolate fixed fragments from code; any client-supplied value must go through `:named` parameters. Paging goes through `PageRequests`: the sorted overload `of(page, size, sortKey, direction, sortableFields)` whitelists sort keys and tie-breaks by `id`; the unsorted `of(page, size)` serves queries with their own order (statement lines, audit log). Both enforce page >= 0, size 1 to 100, and a `page * size` that fits in an int.
- Errors never expose stack traces (`GlobalExceptionHandler` and `ProblemErrorController` render problem+json without them); 5xx `detail` must not echo exception messages from the database.
- Audit records must not contain personal data (see `CustomerRegistered` and `AuditLogIntegrationTest`).

### Architecture and Module Boundaries
- Packages are modules. `ModuleBoundaryTest` (ArchUnit) enforces acyclic slices and the one-way layer order: Common, Config, Security, Customer, Account, Transaction, Report, Reconciliation, Audit, with the `mayOnlyBeAccessedByLayers` rules in that file. A diff that loosens these rules to allow a new edge is itself a finding; the fix is usually an event, an id reference or moving the code.
- Controllers handle HTTP only (params, `@Valid`, status codes, headers). Business rules and transaction boundaries live in services. Data access in repositories; the write side uses JPA, the reporting side uses `JdbcClient` SQL.
- Transactions and ledger entries reference accounts by id (`sourceAccountId`, `targetAccountId`), not object references. Response mapping loads the page's accounts in one query through `AccountDirectory`; a per-row `findById` in a mapper is an N+1.
- Errors: throw `ApiException(ErrorCode...)`; `GlobalExceptionHandler` and `ProblemFactory` turn them into RFC 9457 `application/problem+json` with `code`, `requestId`, `timestamp`, and `errors` for field validation. A new error path must not return a bare 500 or a non-problem body. New `ErrorCode` values need the right `HttpStatus`.
- Time: inject `Clock` and use `BusinessCalendar` (`today()`, `startOf(day)`, `endExclusive(day)`). Never `Instant.now()`, `LocalDate.now()` or the JVM default zone in main code; tests drive time through `MutableClock`.
- Query values are bounded before SQL: dates and the balance-at instant must be within 1900-01-01..9999-12-31 (`startOf`/`endExclusive` check it; other uses call `BusinessCalendar.requireSupported`), amount filters carry `@Digits(integer = 17, fraction = 2)`, and `PageRequests` rejects an overflowing offset. A new parameter that skips these gives a 500 or wrong rows instead of 400 `VALIDATION_FAILED`. A malformed parameter (`MethodArgumentTypeMismatchException`) returns the localized field message `finance.validation.invalidValue`, never framework text naming Java types.
- `MovementMetrics` counts each finished movement once in `finance.transactions`: `finished` for posted outcomes, `failed(type, INTERNAL_ERROR)` only when `markFailedQuietly` actually marked the row, `PROCESSING_TIMEOUT` only from the sweeper. A new failure path must keep that.
- No-op updates write nothing: `Customer.updateProfile` returns `false` for an unchanged profile, so no save and no `CustomerProfileUpdated` audit row.
- Case-insensitive lookups must match the `lower(email)`/`lower(username)` indexes. Derived `...IgnoreCase` queries render `upper()` in Spring Data JPA 4 (different `ı`/`İ` folding, no index use); new code uses JPQL `lower(x) = lower(:x)` as `CustomerRepository.search` does. Four older lookups (`existsByEmailIgnoreCase`, `existsByEmailIgnoreCaseAndIdNot`, `existsByUsernameIgnoreCase`, `findByUsernameIgnoreCase`) still use the derived form.
- Domain events implementing `AuditableEvent` are written by `AuditListener` at `BEFORE_COMMIT`, so the change and its audit row commit together. Customer and account modules must not call the audit module directly.
- Configuration goes through `AppProperties` (`app.*` in `application.yml`) with env overrides; no hard-coded limits, timeouts or zones in services. `app.reporting.time-zone` is `Europe/Istanbul`.
- Do not suggest rearchitecting (Saga, Kafka, Redis balances, outbox) unless the diff creates a concrete problem; `docs/MIMARI.md` section 7 and 13 record why they were left out.

### Database, Schema and Flyway
- Never edit an existing `V*.sql` file. Flyway checksum validation fails startup on any database that already applied it, and `spring.jpa.hibernate.ddl-auto: validate` fails if the entity and schema disagree. Add a new `V<n+1>__description.sql`. Editing V1 to V4 is BLOCKING.
- History protection (V2): `ledger_entries` is append-only (no UPDATE, DELETE, TRUNCATE), `transactions` cannot be deleted or truncated, `accounts` cannot be deleted, and `guard_transaction_update` allows only the outcome fields of a PENDING row to change. A new column on `transactions` must be added to the immutable tuple in `guard_transaction_update` (via `CREATE OR REPLACE FUNCTION` in a new migration) unless it is an outcome field; otherwise it is silently mutable. Dropping or disabling any of these triggers is BLOCKING.
- Constraints are the second consistency layer: `ck_accounts_customer_balance_non_negative`, `ck_ledger_entries_signed_amount`, `ux_ledger_entries_transaction_account`, `ck_transactions_completion`, `ck_transactions_failure`, `ux_transactions_idempotency`, `ux_accounts_one_system_account_per_currency`. Removing or weakening one needs an explicit reason.
- New enum values must match the CHECK constraints (`type`, `status`, `currency`, `direction`, `role`); `@Enumerated(STRING)` values outside a CHECK fail only at insert time.
- New filters or sorts on `transactions` or `ledger_entries` need a supporting index (see `docs/MIMARI.md` section 8). Use `created_at` ranges as half-open `[from, to)`.
- `NUMERIC(19,2)` for money; `timestamptz` stored in UTC (`hibernate.jdbc.time_zone: UTC`).
- Existing data: a new NOT NULL column needs a default or backfill in the same migration. PL/pgSQL trigger changes must be tested by `HistoryProtectionIntegrationTest`-style raw SQL, because triggers also guard hand-written SQL.

### Reporting, Reconciliation and Business Days
- Day, week and month buckets use `date_trunc(:unit, t.created_at at time zone :zone)` with `:zone` bound from `app.reporting.time-zone` (`Europe/Istanbul`), never a hard-coded or JVM-default zone; filter days convert with `BusinessCalendar.startOf(from)` and `endExclusive(to)`, both ends inclusive as calendar days. Comparing a `LocalDate` against a UTC timestamp, or using `<= end of day`, is a HIGH finding. Remember Türkiye used UTC+2 in winter before 2016.
- Weeks start Monday. Default range is the last 30 days; maximum range is two years.
- Reports aggregate in SQL (`SUM(...) FILTER (WHERE ...)`); loading transactions into memory to sum them is a performance finding. Totals are per currency; summing TRY with USD is BLOCKING.
- Account-level money in/out differs from institution-wide money in/out (deposits vs withdrawals); failed attempts count on both incoming and outgoing sides. Check `ReportScope` when touching these.
- Statement equation: opening balance + in - out = closing balance, all from one REPEATABLE READ snapshot. Historical balance (`balance-at`) reads the ledger (`ledger_entries (account_id, created_at, id)`), never the mutable `balance` column, and includes a posting made exactly at the requested instant.
- Reconciliation checks: customer balance equals ledger total, every SUCCESS has exactly two entries summing to zero, FAILED has none, ledger total is zero per currency, stale PENDING count. A change to posting must keep every check true; a change to reconciliation must not weaken a check.
- Enum literals appear inside SQL strings (`'SUCCESS'`, `'FAILED'`, `'PENDING'`, `'DEPOSIT'`, `'CUSTOMER'`, `'SYSTEM'` in `ReportRepository`, `ReportScope`, `ReconciliationService`, `TransactionRepository`). Import tracing misses them; grep the literal.

### API Contract and HTTP Behavior
- `docs/openapi.json` is the contract; `OpenApiContractIntegrationTest` fails when the running API differs. An intended API change must update `docs/openapi.json` (copy from `backend/target/openapi.json`) and both halves of `docs/API.md` in the same change.
- Status codes: 201 for a new movement, 200 + `Idempotent-Replayed: true` for a replay, 422 for business rejections with `transaction` in the body, 503 for `LOCK_TIMEOUT` and `PROCESSING_TIMEOUT`, 409 for conflicts, 401 with a problem body for missing or invalid tokens, 429 from nginx.
- `Accept-Language` (`tr`, `en`, `es`, anything else English) selects field messages from `messages*.properties`; `code` and `detail` stay language-independent. A new validation message needs keys in all three properties files. `spring.messages.fallback-to-system-locale: false` must stay.
- Every response carries `X-Request-Id`; `RequestIdFilter` accepts a valid incoming header. nginx sets it via `proxy_api.inc`.
- Rate limits live in `frontend/nginx.conf` (`login` zone 10r/m, `api` zone 30r/s) with a problem+json 429 and `Retry-After`. A new public path or location block must keep the limits and the proxy include.

### Frontend Conventions (React 19, TypeScript, MUI 7)
- TypeScript only. Lint is `oxlint` with `.oxlintrc.json` (`react/rules-of-hooks` error). Typecheck is `tsc -b` over the project references (`noUnusedLocals`, `noUnusedParameters`, `erasableSyntaxOnly`).
- Money is `type Money = string`. Never `Number()`, `parseFloat()` or `+x` a Money that is sent, summed or decides a money action (display-only chart values in `ReportsPage`, zero or sign tests, and the UI-only min > max hint `amountRangeInverted` are fine); sums go through integer minor units with `BigInt` (see `AccountsPage`), input through `parseAmount` (locale separators: `1.250,50` in tr/es, `1,250.50` in en), display through `formatMoney`/`formatNumber` (Intl accepts the decimal string directly).
- Dates: display through `lib/format.ts` (`timeZone: 'Europe/Istanbul'` in every language, `formatInstantDate` for the business day). Never `toISOString().split('T')[0]` or the browser's local zone for a business day. `formatDate` throws `RangeError` on an empty or half-typed value: format server-echoed dates, not filter state. `DateFilter` passes on only a cleared field or a date the picker accepts.
- There is no React error boundary: a render-time throw reachable by normal input blanks the whole app (HIGH at least).
- Forms that show server field errors use `noValidate` and clear stale server errors on change; audit `details` display goes through `lib/auditDetails.ts`.
- API calls go through `api/client.ts` `request()` (sends `Accept-Language`, bearer token, `Idempotency-Key`; turns problem+json into `ApiError`). Show errors with `describeError` (text from `errors.json` by `code`) and field errors with `fieldErrorsOf`. Do not show raw `detail` strings to users.
- TanStack Query: mutations invalidate affected queries in `onSettled`; buttons disable while `isPending`; locked fields while the outcome is unknown (`fieldsLocked` in `MovementDialog`). Every data view handles loading, error and empty states.
- i18n: Turkish files under `src/i18n/locales/tr` are the source and type the keys (`i18next.d.ts`, `resources.ts`); a missing key breaks the build. English and Spanish must have the same keys, the plural forms each language needs and the same `{{variables}}` (`locales.test.ts`). No hard-coded user-visible strings in components. A new `ErrorCode`, `TransactionStatus`, `TransactionType` or failure reason needs entries in all three languages.
- Theme: no hard-coded hex, rgb or named colors in components. Colors follow the Mizan design system (`docs/stitch/DESIGN.md`) through `src/theme` (`constants.ts` `MIZAN` tokens, `tokens.ts` `HUE_TOKENS`, `palette.ts`). Money in is `success.text` with `formatMoneyIn`; money out is ink (`text.primary`) with `formatMoneyOut` (U+2212); red is for errors and failures only; `ledger.axis` is only the 2px rule between the out and in columns. Failed rows are muted with `text.secondary` and an unsigned amount, not struck through. New text/background pairs must pass WCAG AA 4.5:1 in light and dark mode (`contrast.test.ts`). Font sizes come from typography variants, not px. Icons render through `components/Icon.tsx` with local `@material-symbols/svg-400/outlined` SVGs.
- State: Zustand stores for persistent UI preferences (`colorModeStore`, `languageStore`); server state stays in TanStack Query. No direct state mutation.
- Token is stored in `sessionStorage` (`tokenStore`); a 401 clears it and calls the unauthorized handler. Do not move it to `localStorage` without a reason.
- Frontend checks are UX only; every rule must also be enforced by the backend.

### Tests
- New behavior needs tests. A bug fix needs a regression test. Missing tests for new money movement, locking, idempotency, access control or report logic is BLOCKING.
- Placement: anything that needs PostgreSQL (locking, triggers, constraints, SQL reports, HTTP contract) extends `support/IntegrationTest` and MUST be named `*IntegrationTest` so failsafe runs it in `verify`. Surefire excludes only `**/*IntegrationTest.java`, so a DB-backed test with another name runs in the fast `test` phase and breaks its seconds-and-no-Docker promise (it needs Docker there). Pure logic belongs in fast unit tests (`PostingRulesTest`, `RequestFingerprintTest`, `BusinessCalendarTest`).
- Integration tests create their own data through `support/TestData` (`customer()`, `account(...)`, `fundedAccount(...)`, `key()`) and must not depend on order or shared rows. Time-dependent tests use `MutableClock` (reset after each test), never sleeps or absolute "now".
- Concurrency claims need `ConcurrencyIntegrationTest`-style proof with real threads and a real database; a mocked repository proves nothing about locks.
- Assert specific outcomes: status code AND `code` field for errors, exact `BigDecimal` values with `isEqualByComparingTo`, ledger entries and balances after a movement, and that a FAILED movement left balances untouched.
- Cover the negative and boundary cases: amount equal to limit and to balance, inactive account, currency mismatch, same account, foreign customer (403), wrong key reuse (422), in-progress key (409), Istanbul midnight boundaries.
- HTTP contract changes belong in `ApiIntegrationTest`; end-to-end flows in `UserJourneyIntegrationTest`.
- Frontend: Vitest unit tests for `lib/` helpers and theme contrast; locale parity in `locales.test.ts`. There is no component-test setup, so dialog or page wiring without a test is not BLOCKING; expect the logic in `lib/` with tests (`transactionFilters.ts`, `auditDetails.ts`) and the wiring verified in the UI. Do not weaken a test to make it pass.

### Performance
- History and report queries must stay bounded: indexed date ranges, page size max 100, no unbounded `findAll()` on `transactions` or `ledger_entries`.
- N+1: response mapping for a page must use `AccountDirectory` or a join, not per-row lookups. `spring.jpa.open-in-view: false` means lazy loading outside a transaction throws.
- Locks stay short: at most the transaction row and two customer accounts in posting.
- Connection pool is HikariCP (`DB_POOL_SIZE`, `connection-timeout: 5000`) with virtual threads; holding a connection across slow work starves the pool.
- Frontend: avoid fetching in components rendered per row; debounce inputs that trigger queries (the recipient lookup only fires on a full 10-digit number).

### Consistency Checks
- A new or renamed enum value (`TransactionStatus`, `TransactionType`, `AccountStatus`, `CurrencyCode`, `ErrorCode`, `UserRole`) fans out to: the Java enum, the DB CHECK constraint (new migration), SQL string literals in reports and reconciliation, `frontend/src/api/types.ts`, `Badges.tsx` color maps, all three locale folders, `messages*.properties` if it has a field message, `docs/API.md` (both halves) and `docs/openapi.json`. Grep string literals, not only imports.
- A new endpoint: service-layer access check, problem+json errors, `docs/API.md` both halves, `docs/openapi.json`, `api/endpoints.ts` and `api/types.ts` if the UI uses it, a test in `ApiIntegrationTest` or the module's integration test.
- A new configuration value: `AppProperties`, `application.yml` with env override, `.env.example` and `docker-compose.yml` if Compose passes it, the README configuration table (both halves).
- README, `docs/MIMARI.md` and `docs/API.md` each have an English and a Turkish half. A change to one half without the matching change to the other is a MEDIUM finding; a doc claim the code no longer satisfies (test table, error table, index table) is at least MEDIUM.
- `scripts/demo-data.sh` uses the public API; an API change can break it.

## Standing Rules

- Every BLOCKING issue must have a concrete suggested fix, not just "this is wrong."
- Do not nitpick formatting the tools already enforce (oxlint, tsc, the compiler). Focus on what tools cannot catch: money correctness, concurrency, security holes, missing tests, broken contracts.
- If there are no tests for new behavior, that is a BLOCKING issue (frontend component wiring excepted; in an audit of existing code, rate the gap by impact).
- If the change is large (>400 lines), note it. When a change mixes refactoring with new behavior, recommend splitting.
- Trust the existing architecture. It is documented in `docs/MIMARI.md`, including rejected alternatives. Do not suggest rearchitecting unless there is a concrete problem the current approach causes.
- Read the base pieces before reviewing code that uses them: `MoneyMovementService`, `LedgerPostingService`, `PostingRules`, `AccountAccess`, `BusinessCalendar`, `GlobalExceptionHandler`, `IntegrationTest`, `TestData`.
- When reviewing access checks, trace the full path: JWT -> `CurrentUserArgumentResolver` -> `CurrentUser` -> service-layer check -> repository query. A controller-only check, or a query that loads by id without an ownership check, is not enough.
- When reviewing a money path, answer explicitly: can money move twice, can it move without both ledger entries, can a customer balance go negative, can a retry with the same key give a different answer?
- Known and accepted, do not flag unless the change makes them worse: the public demo defaults (`JWT_SECRET` and admin password fallbacks, ports published on all interfaces; README marks them local-trial only); `crypto.randomUUID` needing a secure context (other plain-HTTP origins already fail CORS at login); a new key after closing and reopening the movement dialog (documented); the missing error boundary itself; a failed movement logged by both the service and the handler; 403 versus 404 for account and transaction ids (documented); the first weekly or monthly bucket labeled before the range; reconciliation not re-checking statements; per-keystroke admin search queries.
