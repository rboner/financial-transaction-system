# The date and time contract

Distilled from `docs/API.md` (General rules, Dates bullet; Reports) and
`docs/MIMARI.md` (§8, §10, §11), which are authoritative. When this file and
those disagree, those win, and fix this one.

Anchors give the symbol and a `file:line` checked at commit `0a8016d`
(2026-12-09). Lines drift; if one no longer matches, grep the symbol. Java paths
below are relative to `backend/src/main/java/com/rboner/finance/` unless they
start with `backend/` or `frontend/`.

## 1. Ground truth and framing

- **Instants are UTC.** "Timestamps in responses are UTC ISO-8601"
  (`docs/API.md:14`). "Timestamps are stored in UTC" (`docs/MIMARI.md:137`).
- **Calendar days are Istanbul days.** "`from` and `to` in filters are calendar
  days (`2026-12-01`), both ends are inclusive, and they are interpreted in
  Istanbul time" (`docs/API.md:14`). Report buckets use
  `date_trunc(..., created_at AT TIME ZONE 'Europe/Istanbul')`
  (`docs/MIMARI.md:137`); weeks start on Monday (`docs/API.md:106`).
- **The UI shows Istanbul time in every language**, "because the day boundary in
  the reports is the organization's day boundary" (`docs/MIMARI.md:201`).
- **Historical offsets are real.** Türkiye used UTC+2 in winter until 2016
  (`docs/MIMARI.md:137`). Checked: `Europe/Istanbul` at `2015-01-10T00:00Z` is
  `+02:00`.

Framing rule. Istanbul is a fixed `+03:00` today, so a shortcut that assumes
UTC+3, or that steps days in 24 hour units, happens to agree with the calendar on
current data. That is exactly why these bugs pass a casual test. State where the
value diverges:

- Good: "the day is taken in UTC, so a transfer at 22:30 UTC on 8 Dec (01:30 on
  9 Dec in Istanbul) is filed under 8 Dec, while the daily report and the
  statement put it on 9 Dec."
- Bad: "this is not timezone-safe."

Divergence windows to name: 00:00 to 03:00 Istanbul (21:00 to 24:00 UTC);
instants before 2016 (UTC+2 winters); a deployment with a different
`app.reporting.time-zone`; a browser outside Türkiye; a JVM or database session
whose default zone is not Istanbul.

## 2. Field classifier

Two wire shapes plus one derived value. **Classify every field a finding touches
before firing.** The type source is `docs/openapi.json` (`format: date` or
`date-time`), which `OpenApiContractIntegrationTest`
(`backend/src/test/java/com/rboner/finance/contract/OpenApiContractIntegrationTest.java:33`)
pins to the live API. `frontend/src/api/types.ts` types every one of them as
`string`, so it cannot classify.

### Calendar Day: `"2026-12-09"`

- Wire fields (`format: date`): `from`, `to` on `SummaryReport`,
  `PeriodicReport`, `AccountStatement`, `StatusStatistics`; `periodStart` on
  `PeriodBucket`. Request params `from`, `to` on history, admin search and all
  report endpoints.
- Backend: `LocalDate`, request params with
  `@DateTimeFormat(iso = DateTimeFormat.ISO.DATE)`
  (`transaction/TransactionController.java:99-100`, `:118-119`;
  `report/ReportController.java:42-43`).
- Meaning: the whole Istanbul day. Turned into instants only by
  `BusinessCalendar.startOf(day)` (inclusive) and
  `BusinessCalendar.endExclusive(day)` (exclusive), see §3.
- Frontend producers: `todayIso()`, `daysAgoIso(n)` (`frontend/src/lib/format.ts:66`,
  `:70`), `DateFilter` (`frontend/src/components/DateFilter.tsx:33-36`, emits
  `YYYY-MM-DD` only for a cleared field or a date the picker accepts, so a
  half-typed year never becomes a filter). Display: `formatDate(isoDate)`
  (`frontend/src/lib/format.ts:64`).

### Instant: `"2026-12-09T09:12:44.120Z"`

- Wire fields (`format: date-time`): `createdAt`, `updatedAt`, `completedAt`,
  `expiresAt`, `checkedAt`, `occurredAt`, `at` (balance-at).
- The problem body's `timestamp` is also an Instant, but `docs/openapi.json`
  has no error-body schema, so classify it from the code:
  `problem.setProperty("timestamp", clock.instant())`
  (`common/error/ProblemFactory.java:35`).
- Backend: `java.time.Instant` in entities and DTO records
  (`transaction/FinancialTransaction.java:74`, `:77`;
  `transaction/TransactionDtos.java:40`), produced by the injected `Clock`
  (`config/TimeConfig.java:15`, `Clock.systemUTC()`), stored in `TIMESTAMPTZ`
  columns (`backend/src/main/resources/db/migration/V1__create_core_schema.sql:69-70`),
  with Hibernate `jdbc.time_zone: UTC` (`backend/src/main/resources/application.yml:21`).
  JDBC reads go through `rs.getTimestamp(...).toInstant()`
  (`audit/AuditLog.java:64`, `report/ReportRepository.java:138`). The one
  Instant request param is `at` with `ISO.DATE_TIME`
  (`transaction/TransactionController.java:135`).
- Wire precision varies. Seen live: 9 fractional digits (`expiresAt`), 6
  (`createdAt` from the database), 3 (the `docs/API.md` example). Any
  fixed-length string operation on an Instant is wrong.
- Frontend display: `formatDateTime(iso)` and `formatInstantDate(iso)`
  (`frontend/src/lib/format.ts:57`, `:61`); both format through
  `Intl.DateTimeFormat` with `timeZone: 'Europe/Istanbul'` (`:7`, `:28`).

### Derived Istanbul day (never a wire field of its own)

- "Today": `BusinessCalendar.today()` (`common/time/BusinessCalendar.java:34`).
  Report default range: `ReportController.endOrToday` / `startOrDefault`
  (`report/ReportController.java:78`, `:82`), last 30 days inclusive.
- Reference number date: `"TRX" + calendar.today().format(BASIC_ISO_DATE)`
  (`transaction/MoneyMovementService.java:205`).
- Report buckets: `date_trunc(:unit, t.created_at at time zone :zone)::date`
  with `:zone` bound from `calendar.zone()`
  (`report/ReportRepository.java:63`, `:72`; `report/ReportService.java:60`).
- Frontend: `formatInstantDate(createdAt)` for "the day this happened"
  (`frontend/src/pages/AccountDetailPage.tsx:104`), `todayIso()` for today.

**If you cannot classify a field with confidence, do not fire the check.**

## 3. Repo anchors

| Thing | Where |
|---|---|
| Contract text | `docs/API.md:14` (Dates), `:84` (balance-at), `:101`, `:106` (Reports); `docs/MIMARI.md:137` (§8), `:173` (§10), `:201` (§11) |
| Wire schema, shape source | `docs/openapi.json`; pinned by `OpenApiContractIntegrationTest` |
| `BusinessCalendar` (`today`, `startOf`, `endExclusive`, `requireSupported` for days and instants, `zone`) | `common/time/BusinessCalendar.java:34`, `:38`, `:42`, `:46`, `:53`, `:60` |
| Supported range 1900-01-01..9999-12-31 (Istanbul days), else 400 `VALIDATION_FAILED` | `docs/API.md:14`; `BusinessCalendar.java:17-18`; enforced by `startOf`/`endExclusive`, and explicitly in `ReportController.endOrToday` (`report/ReportController.java:79`) and `TransactionController.balanceAt` (`transaction/TransactionController.java:136`) |
| `Clock` and `BusinessCalendar` beans | `config/TimeConfig.java:14-21` |
| Configured zone `app.reporting.time-zone: Europe/Istanbul` | `backend/src/main/resources/application.yml:79`, bound to `AppProperties.Reporting(ZoneId timeZone)` (`config/AppProperties.java:27`) |
| Filter days to instants | `TransactionController.criteria` (`transaction/TransactionController.java:149-150`); `ReportService` (`report/ReportService.java:53`, `:60`, `:71-72`, `:85-86`) |
| Half-open range predicates | `TransactionSearchCriteria` (`transaction/TransactionSearchCriteria.java:40`, `:43`); `ReportRepository` SQL `created_at >= :from and created_at < :to` (`report/ReportRepository.java:53`, `:66`, `:98`, `:111`, `:128`, `:157`, `:175`) |
| Report range cap | `ReportService.validateRange`, `MAX_RANGE_DAYS = 731` on `LocalDate` (`report/ReportService.java:32`, `:115`) |
| Period units (`day`, `week`, `month`) | `ReportDtos.Period` (`report/ReportDtos.java:17-20`) |
| Frontend formatters and day helpers | `frontend/src/lib/format.ts:7`, `:57-74` |
| Test pins | `BusinessCalendarTest` (`backend/src/test/java/com/rboner/finance/common/BusinessCalendarTest.java:23`, `:29`, supported range `:38-58`); `ReportIntegrationTest` daily and weekly buckets (`backend/src/test/java/com/rboner/finance/report/ReportIntegrationTest.java:82`, `:96`); `formatInstantDate` cases (`frontend/src/lib/format.test.ts:4-11`); `MutableClock` replaces the `Clock` bean in integration tests (`backend/src/test/java/com/rboner/finance/support/TestClockConfiguration.java`) |

### Sign-inverted offsets (the constructor-trap equivalent)

Two spellings of "UTC+3" mean UTC-3. Both checked on this stack:

- PostgreSQL treats a numeric `AT TIME ZONE '+03'` as POSIX, so positive is
  **west**: `timestamptz '2026-12-08 22:30Z' at time zone '+03'` gives
  `2026-12-08 19:30`, not `2026-12-09 01:30`.
- `Etc/GMT+3` is UTC-3 in both Java (`ZoneId.of("Etc/GMT+3")` → `-03:00`) and
  PostgreSQL.

`ZoneOffset.ofHours(3)` and `'+03:00'` in Java or `Intl` have the right sign but
drop the history (UTC+2 winters before 2016) and ignore
`app.reporting.time-zone`.

### Days derived in the wrong zone (checked on this stack)

- `LocalDate.now(clock)` with the UTC `Clock` bean returns the **UTC** date:
  at `2026-12-08T22:30Z` it is `2026-12-08`, while `calendar.today()` is
  `2026-12-09`.
- `instant.truncatedTo(ChronoUnit.DAYS)` is UTC midnight
  (`2026-12-08T00:00:00Z`), not an Istanbul day start.
- PostgreSQL `created_at::date` on a `timestamptz` uses the session `TimeZone`.
  The project never sets it explicitly, but PgJDBC sets each session's zone to
  the JVM default zone. The backend container's JVM is UTC, so
  `timestamptz '2026-12-08 22:30Z'::date` is `2026-12-08` while the Istanbul
  day is `2026-12-09`; a backend run directly on a Mac set to Istanbul would
  get Istanbul sessions and hide the bug. Main code does not depend on the
  session zone (every bucket uses `AT TIME ZONE :zone`); say this when you
  reason about TZ7.
- On a naive `timestamp` column the established bucketing expression converts
  the other way: `timestamp '2026-12-08 22:30' at time zone 'Europe/Istanbul'`
  reads the value as Istanbul local time, so the bucket is `2026-12-08` for a
  UTC value whose Istanbul day is `2026-12-09`. This is why every timestamp
  column is `TIMESTAMPTZ`.
- Frontend: slicing `"2026-12-08T23:12:08.489226Z"` (a real `createdAt` from the
  demo data) to 10 characters gives `2026-12-08`; the Istanbul day is
  `2026-12-09` (02:12 local).
- Frontend: `formatDate(instant)` builds `"<instant>T12:00:00Z"`, an Invalid
  Date, and `Intl.DateTimeFormat#format` throws
  `RangeError: Invalid time value`. `formatDateTime("2026-12-09")` shows a
  made-up `03:00`, because a date-only string parses as UTC midnight.

### The range contract

`from` and `to` are inclusive calendar days; the backend turns them into the
half-open instant range `[startOf(from), endExclusive(to))` and every predicate
uses `>=` on the start and `<` on the end. Statement opening balance is the last
entry `< startOf(from)` (`report/ReportRepository.java:82`). Breaking either
bound drops or double-counts the edge day, and the statement's opening and
closing balances then disagree with the previous and next period. Watch the
name trap: `from`/`to` are `LocalDate` at the controller and in report DTOs, but
`TransactionSearchCriteria.from`/`to` are already-converted `Instant`s with an
exclusive `to`.

`balance-at` takes an Instant (`docs/API.md:84`) and its ledger lookup is
inclusive, `createdAt <= :at` (`transaction/LedgerEntryRepository.java:16`,
`:21`). A caller that starts from a day D must convert it through
`BusinessCalendar` (or an Istanbul-aware conversion on the frontend), never
`D + "T00:00:00Z"`, which is 03:00 Istanbul on D. Because the lookup is
inclusive, `at = endExclusive(D)` also counts an entry stamped exactly at the
next midnight.

### The clock-skew limitation (standing, documented)

`docs/MIMARI.md:173` (§10): a ledger entry's `created_at` comes from the writing
instance's clock (`transaction/LedgerPostingService.java:65`), and statements and
balance-at find the last entry by `created_at` order
(`report/ReportRepository.java:83`). With several instances, clock skew larger
than the gap between two entries on one account reorders them permanently. The
documented fix is `clock_timestamp()` after the locks. This is a standing
property, not a regression. A diff is in scope only when it **adds** a new
dependency on cross-instance timestamp order, or mixes clock sources on one
column (database `now()` / `clock_timestamp()` for some rows and `clock.instant()`
for others) that is ordered or range-compared.

### Two readings of one movement (standing, not a contract)

One movement has several clock reads milliseconds apart: the reference number
date (`calendar.today()` in `registerPending`), `transactions.created_at`
(the PENDING row), and `ledger_entries.created_at` / `completed_at` (taken
after the locks, `transaction/LedgerPostingService.java:65`). Summary,
periodic and status reports, history filters and `failedAttempts` bucket by
`transactions.created_at`; statement lines, totals and opening and closing
balances use `ledger_entries.created_at` (`report/ReportRepository.java:98`,
`:128`). Near Istanbul midnight one movement can therefore fall on day D in
one view and D+1 in the other. No doc promises these agree (a finding on the
reference-number variant was refuted for that reason), and the ledger must be
ordered by posting time. Treat it like the clock-skew limitation: in scope
only when a diff adds a new comparison or report that mixes two of these
readings for one day, and then at most a "worth a closer look" item unless a
doc or test asserts they match.

### Sanctioned helpers that look like violations

- `daysAgoIso(days)` steps 24 hours with `setUTCDate` and then formats in
  Istanbul (`frontend/src/lib/format.ts:70-74`). Correct because it only ever
  starts from "now", where the offset is fixed. Do not copy the pattern for
  historical dates.
- `DateFilter` runs `dayjs(value)` on a Calendar Day (`toDayjs`, `minDate`,
  `maxDate`), keeps the typed value as a local `Dayjs` draft, and formats it
  back with `YYYY-MM-DD` only when MUI reports no `validationError`
  (`frontend/src/components/DateFilter.tsx:13`, `:31-35`). Browser-local is
  harmless there because no instant is involved.
- `formatDate(isoDate)` appends `T12:00:00Z` so noon UTC lands on the same day in
  Istanbul (`frontend/src/lib/format.ts:64`). It throws `RangeError` on an
  empty or half-typed string just as on an Instant, so callers format a
  Calendar Day the server echoed (`ReportsPage.tsx:136` uses
  `summary.data.from`/`to`), never live filter state.

## 4. Naming conventions

- `*At` and `at` are Instants. `from`, `to`, `periodStart` are Calendar Days on
  the wire.
- Backend locals `start` / `end` in `ReportService` are Instants already
  converted by `BusinessCalendar`; `end` in `ReportController` is a `LocalDate`.
  Same names, different types; read the declaration.
- Frontend state `from` / `to` in `ReportsPage` and `StatementView` are Calendar
  Day strings (`frontend/src/pages/ReportsPage.tsx:54-55`,
  `frontend/src/components/StatementView.tsx:19-20`).

## 5. Exemptions

Global to every check; where a matcher in `review-checklist.md` omits a glob,
that is shorthand and the exemption still applies.

- Tests: `backend/src/test/**`, `frontend/src/**/*.test.{ts,tsx}`. Tests build
  fixed instants and `Clock.fixed(...)` deliberately.
- Demo and tooling: `scripts/**`, `docs/**`, `frontend/dist/**`,
  `backend/target/**`, `node_modules/**`, and `.claude/**` (this skill's own
  examples would otherwise match its matchers).
- Existing Flyway migrations `V1` to `V4`: frozen (Flyway checksums them), so
  editing one is its own problem, not a tz finding. A **new** migration in the
  diff is in scope (TZ1, TZ7).
- Instrumentation: Micrometer `Timer` samples and counters (`transaction/MovementMetrics.java:26-44`),
  `System.nanoTime()` elapsed measurement, log message text.
- Genuine durations on Instants are correct and not findings: token TTL
  (`security/JwtTokenService.java:33`), pending timeout and sweep cutoff
  (`transaction/PendingTransactionSweeper.java:43`), stale-pending cutoff in
  `ReconciliationService` (`reconciliation/ReconciliationService.java:51`).
