# The eight checks

Each check gives a doc anchor, a mechanical `rg` pre-filter, skip rules, a
severity, and a fix message. **The matcher finds candidates; your reading of the
surrounding code decides.** Classify the field first (`contract.md §2`); an
unclassifiable field is not a finding.

**How to run the matchers.** Run from the repository root, always pass the path
`.` and redirect stdin from `/dev/null`. Without a path, ripgrep searches stdin
when stdin is not a terminal, and in an agent shell that hangs until the tool
times out. **Every matcher here is plain `rg`, no lookaround.** ripgrep's default
engine rejects `(?<!...)` with `regex parse error` and exit code 2, which looks
exactly like "no matches" if stderr is discarded. Use `\b`, and if you ever need
lookaround, pass `--pcre2`. Never report a zero count without seeing stderr.

Matchers scan the whole tree so you can see the baseline; for a review,
intersect the hits with the diff's changed lines (in audit mode every hit is a
candidate). Clean-tree counts below were taken at commit `0a8016d`; a jump in a count on the PR branch is where to look.

All matchers assume the exemptions in `contract.md §5`, which are global to every
check.

Doc labels: `API §Dates` = `docs/API.md` General rules, Dates bullet;
`API §Reports` = `docs/API.md` Reports; `MIMARI §8`, `§10`, `§11` =
`docs/MIMARI.md` sections 8 (Reporting and indexes), 10 (Performance and
scalability), 11 (User interface, Formats); `contract §N` = this skill's
`references/contract.md`.

---

## TZ1: An instant typed or stored as a local or zoned value

**Doc anchor:** API §Dates ("Timestamps in responses are UTC ISO-8601"), MIMARI §8
("Timestamps are stored in UTC"). **Severity:** HIGH; BLOCKING when the column
feeds the `AT TIME ZONE :zone` bucketing or a date filter (`contract §3`, "Days
derived in the wrong zone": on a naive `timestamp` that expression converts the
wrong way).

```
rg -n '\b(LocalDateTime|ZonedDateTime|OffsetDateTime|toLocalDateTime|JsonFormat|WRITE_DATES_AS_TIMESTAMPS)\b|java\.util\.Date\b|java\.sql\.Date\b' \
  -g 'backend/src/main/**/*.java' . </dev/null
rg -n -i '\btimestamp\b|\bdate\b|\btime\b' \
  -g 'backend/src/main/resources/db/migration/*.sql' . </dev/null
```

Clean tree: 0 and 0 (every column is `TIMESTAMPTZ`; `\btimestamp\b` does not
match `TIMESTAMPTZ`).

**Fire** on:

- a new entity field, DTO record component, JDBC row mapping or request param
  for a moment in time typed `LocalDateTime`, `ZonedDateTime`,
  `OffsetDateTime`, `java.util.Date` or `java.sql.Timestamp` that reaches the
  wire or the database;
- a new migration column `TIMESTAMP` / `TIMESTAMP WITHOUT TIME ZONE` for an
  instant;
- `@JsonFormat` (pattern or `timezone`) on an `Instant`, or a Jackson setting
  (`WRITE_DATES_AS_TIMESTAMPS`, a custom serializer) that changes how `Instant`
  leaves the API; the frontend and `docs/openapi.json` expect ISO-8601 with `Z`;
- a new date filter param typed `Instant` or `LocalDateTime` instead of
  `LocalDate` with `@DateTimeFormat(iso = DateTimeFormat.ISO.DATE)`, or the
  reverse (`balance-at` style moment params must stay `Instant` with
  `ISO.DATE_TIME`);
- a new day or moment param that reaches SQL without passing
  `BusinessCalendar` (`startOf`, `endExclusive`, or `requireSupported`): it
  skips the 1900-01-01..9999-12-31 bound (`docs/API.md:14`), so an extreme
  value becomes a 500 or silently wrong rows instead of 400
  `VALIDATION_FAILED`. **MEDIUM.**

**Skip** `rs.getDate("period_start").toLocalDate()` on a SQL `date` result
(`report/ReportRepository.java:75`): that value is already a Calendar Day.
**Skip** `Timestamp.from(instant)` and `rs.getTimestamp(...).toInstant()`; both
keep the instant.

**Fix message:** cite API §Dates / MIMARI §8. Use `Instant` end to end, a
`TIMESTAMPTZ` column, and Jackson's default `Instant` output. Filter params are
`LocalDate` + `ISO.DATE` and become instants only through `BusinessCalendar`.
Update `docs/openapi.json` with the new `format` (`date` or `date-time`);
`OpenApiContractIntegrationTest` fails otherwise.

---

## TZ2: Hardcoded, default or sign-inverted zone

**Doc anchor:** MIMARI §8 (historical offsets; the configured zone), mechanism in
`contract §3` ("Sign-inverted offsets"). **Severity:** BLOCKING for a
sign-inverted spelling; HIGH for a fixed `+03:00` or a default zone that decides
a day; MEDIUM for a literal `Europe/Istanbul` in Java or SQL that bypasses
`app.reporting.time-zone` (correct today, drifts from configuration).

```
rg -n 'ZoneOffset\.of|ZoneId\.(of|systemDefault)\(|TimeZone\.|systemDefaultZone|Etc/GMT|GMT[+-]|UTC[+-][0-9]|[+-]0?3:?00\b|Europe/Istanbul|time zone '"'"'[+-]' \
  -g 'backend/src/main/**/*.{java,yml,sql}' -g 'frontend/src/**/*.{ts,tsx}' \
  -g '!**/*.test.*' . </dev/null
```

Clean tree: 2 hits, both sanctioned: `application.yml:79`
(`time-zone: Europe/Istanbul`) and `frontend/src/lib/format.ts:7`
(`TIME_ZONE`).

**Fire** on `AT TIME ZONE '+03'` or `'+3'` (PostgreSQL reads it as UTC-3),
`Etc/GMT+3` (UTC-3 in Java and PostgreSQL), `ZoneOffset.ofHours(3)`, `'+03:00'`,
`GMT+3`, `ZoneId.systemDefault()`, `TimeZone.getDefault()`,
`Clock.systemDefaultZone()`, and a second `'Europe/Istanbul'` constant on the
frontend outside `lib/format.ts`.

**Skip** the two sanctioned hits above, and `ZoneOffset.UTC` used only to build a
fixed `Clock` in tests (exempt anyway).

**Fix message:** cite MIMARI §8 and `contract §3`. Backend: take the zone from
`BusinessCalendar.zone()` (bound from `app.reporting.time-zone`) and in SQL bind
it as `:zone`, as `ReportRepository.periodic` does. Frontend: route through
`lib/format.ts`. For a sign-inverted spelling, state the concrete wrong value:
`timestamptz '2026-12-08 22:30Z' at time zone '+03'` is `2026-12-08 19:30`, six
hours from the intended `2026-12-09 01:30`.

---

## TZ3: A day derived from an instant in UTC or the default zone (Java)

**Doc anchor:** API §Dates, MIMARI §8; mechanism in `contract §3` ("Days derived in
the wrong zone"). **Severity:** BLOCKING when the day decides which rows a
filter, statement or report includes, a bucket label, or the reference number
date; HIGH otherwise.

```
rg -n 'truncatedTo\(|atStartOfDay\(|LocalDate\.ofInstant\(|\.toLocalDate\(\)|atZone\(|atOffset\(|ZoneOffset\.UTC' \
  -g 'backend/src/main/**/*.java' . </dev/null
```

Clean tree: 6 hits, all correct: `BusinessCalendar.java:30`, `:31`, `:35`,
`:39`, `:43` and `ReportRepository.java:75` (SQL `date` to `LocalDate`).

**Fire** on `instant.truncatedTo(ChronoUnit.DAYS)` (UTC midnight),
`LocalDate.ofInstant(x, ZoneOffset.UTC)`, `atZone(ZoneOffset.UTC).toLocalDate()`,
`day.atStartOfDay()` (no zone: a `LocalDateTime`) or
`day.atStartOfDay(ZoneOffset.UTC)`, and any day or day boundary computed outside
`BusinessCalendar`.

**Skip** code inside `BusinessCalendar` itself, and `.toLocalDate()` on a value
that is already a SQL `date`.

**Fix message:** cite API §Dates. Use `calendar.today()`,
`calendar.startOf(day)`, `calendar.endExclusive(day)`, or
`LocalDate.ofInstant(instant, calendar.zone())`. Worked example: at
`2026-12-08T22:30Z`, `truncatedTo(DAYS)` gives `2026-12-08T00:00Z` while the
Istanbul day starts at `2026-12-08T21:00Z` and is `2026-12-09`.

---

## TZ4: Calendar arithmetic done in elapsed time

**Doc anchor:** API §Dates, API §Reports (last 30 days, weeks from Monday), MIMARI
§8 (historical offsets). **Severity:** HIGH; MEDIUM when the result only seeds a
UI default or a hint.

```
rg -n 'Duration\.ofDays|ChronoUnit\.(DAYS|WEEKS|MONTHS)|\.(plus|minus)Days\(|\.(plus|minus)\([^)]*DAYS|86_?400' \
  -g 'backend/src/main/**/*.java' . </dev/null
rg -n '86_?400_?000|24 \* 60 \* 60|3_?600_?000|getTime\(\) *-|Date\.now\(\) *-' \
  -g 'frontend/src/**/*.{ts,tsx}' -g '!**/*.test.*' . </dev/null
```

Clean tree: backend 4 hits, all `LocalDate` math and correct
(`ReportController.java:83`, `ReportService.java:119`, `BusinessCalendar.java:31`,
`:43`); frontend 0.

**Fire** when an `Instant` or epoch-millisecond value is stepped by days, weeks
or months to find a day boundary or a day range: `instant.plus(1, DAYS)`,
`instant.minus(Duration.ofDays(30))` for "the last 30 days",
`ChronoUnit.DAYS.between(instantA, instantB)` as a day count,
`Date.now() - n * 86400000` turned into a filter date. These agree with the
calendar only while the offset is constant; they drift by an hour across the
pre-2016 UTC+2 winters and for any other configured zone, and they do not land
on Istanbul midnight unless the start already did.

**Skip** genuine durations, which are elapsed time by definition and correct on
`Instant`: token TTL, `pending-timeout`, sweep and stale-pending cutoffs, lock
and statement timeouts, metrics. **Skip** `LocalDate` arithmetic
(`plusDays`, `minusDays`, `ChronoUnit.DAYS.between(LocalDate, LocalDate)`).
**Skip** `daysAgoIso` (`contract §3`, sanctioned helpers).

**Fix message:** cite API §Dates. Do the arithmetic on `LocalDate`
(`calendar.today().minusDays(29)`), then convert once with
`calendar.startOf(...)` / `calendar.endExclusive(...)`. On the frontend use
`todayIso()` / `daysAgoIso(n)` and send Calendar Days; the backend owns the
conversion.

---

## TZ5: Frontend formatter against the field's shape

**Doc anchors:** MIMARI §11 (Formats: Istanbul in every language), API §Dates;
formatter mechanics in `contract §2` and `§3`.

```
rg -n '\b(formatDate|formatInstantDate|formatDateTime)\(|toLocale(Date|Time)?String\(|new Intl\.DateTimeFormat\(|\.get(Hours|Minutes|Date|Day|Month|FullYear)\(\)' \
  -g 'frontend/src/**/*.{ts,tsx}' -g '!**/*.test.*' . </dev/null
```

Clean tree: 17 hits, all correct (formatters in `lib/format.ts` plus call
sites whose argument shape matches).

Resolve each argument's provenance by walking back local assignments to the API
field in `frontend/src/api/types.ts`, then take its shape from
`docs/openapi.json` (`format: date` = Calendar Day, `format: date-time` =
Instant). Three sub-checks; evaluate each independently.

**5a: Instant displayed without the Istanbul zone.** `toLocaleString()`,
`toLocaleDateString()`, `toLocaleTimeString()`, `new Intl.DateTimeFormat(...)`
without `timeZone`, `dayjs(instant).format(...)`, or `Date#getHours()` /
`getDate()` / `getDay()` on an Instant. Display follows the browser, so a user
outside Türkiye sees a different day than the reports. **MEDIUM.**

**5b: Calendar Day passed to an instant formatter.** `formatDateTime(day)` shows
a made-up `03:00` (a date-only string parses as UTC midnight);
`formatInstantDate(day)` shows the right day only because Istanbul is east of
UTC. **MEDIUM.**

**5c: Instant passed to `formatDate`.** `formatDate` appends `T12:00:00Z`, so an
Instant becomes an Invalid Date and `Intl.DateTimeFormat#format` throws
`RangeError: Invalid time value` at render time. **BLOCKING**: a crash, not
display drift. The app has no error boundary, so the whole page goes blank.
The same crash follows from a Calendar Day that can be empty or half-typed:
before commit `0a8016d`, `ReportsPage` formatted its filter state with
`formatDate(from)`, and clearing or retyping a date blanked the app. Format
the value the server echoed (`summary.data.from`), not live input.

### The criterion is shape-based, not name-based

- **Shape resolves to Instant** → it must go through `formatDateTime` or
  `formatInstantDate`.
- **Shape resolves to Calendar Day** → it must go through `formatDate`.
- **Shape unknown or ambiguous** (a new field missing from `docs/openapi.json`, a
  value assembled from several sources) → **do not fire.** Low confidence is not
  a finding.

**Skip** `lib/format.ts` itself, and `dayjs` on a Calendar Day in `DateFilter`
(`contract §3`, sanctioned helpers).

### Fix messages, by sub-check

- **5a.** Cite MIMARI §11. Use `formatDateTime(iso)` for a moment,
  `formatInstantDate(iso)` for "the day this happened". If a new format is
  needed, add it to `lib/format.ts` through its `dateFormat(...)` cache, which
  pins `timeZone: 'Europe/Istanbul'`.
- **5b.** Cite API §Dates. Use `formatDate(day)`.
- **5c.** Cite API §Dates and MIMARI §11. Use `formatInstantDate(iso)` (date
  only) or `formatDateTime(iso)`. State that this throws `RangeError` at runtime.
  Do not "fix" it by slicing the Instant first; that is TZ8.

---

## TZ6: Clock reads that bypass `Clock` and `BusinessCalendar`

**Doc anchor:** API §Dates (Istanbul day), MIMARI §10 (`created_at` comes from the
instance clock; the clock-skew limitation, `contract §3`).

- **TZ6a**: `LocalDate.now(...)`, `LocalDateTime.now(...)`, `YearMonth.now(...)`
  used as "today" or a period, with or without an argument. **BLOCKING.**
  `LocalDate.now(clock)` is the sneaky one: the `Clock` bean is UTC, so it
  returns the UTC date.
- **TZ6b**: `Instant.now()`, `System.currentTimeMillis()`, `new Date()`,
  `Clock.systemUTC()` outside `TimeConfig`, used as a domain timestamp. The
  instant is right, but it bypasses the injected `Clock`, so `MutableClock`
  tests cannot control it and two code paths can disagree. **MEDIUM.**
- **TZ6c**: SQL `current_date`, `now()::date`, `localtimestamp` in a query or new
  migration (a day in the session zone: **BLOCKING**), or `now()` /
  `clock_timestamp()` written to a column that application code also writes
  from `clock.instant()` and that is ordered or range-compared (two clock
  sources on one column, MIMARI §10: **HIGH**).

```
rg -n '\b(Instant|LocalDate|LocalDateTime|ZonedDateTime|OffsetDateTime|LocalTime|Year|YearMonth)\.now\(|System\.currentTimeMillis|new Date\(\)|Clock\.system|ZoneId\.systemDefault|TimeZone\.getDefault' \
  -g 'backend/src/main/**/*.java' . </dev/null
rg -n -i '\b(now\(\)|current_date|current_timestamp|localtimestamp|clock_timestamp|statement_timestamp|transaction_timestamp)' \
  -g 'backend/src/main/**/*.{java,sql}' . </dev/null
```

Clean tree: Java 1 hit (`TimeConfig.java:15`, `Clock.systemUTC()`, the
sanctioned bean); SQL 5 hits, all `DEFAULT now()` in the frozen `V1` migration.

**Confirm the match is code, not prose.** These matchers are line-oriented and
have no notion of comments or strings.

**Skip**: `TimeConfig.clock()`; Micrometer timers and `System.nanoTime()`
instrumentation; `DEFAULT now()` on a `TIMESTAMPTZ` column the application always
sets explicitly (a fallback, not a second source); the frontend's `new Date()`
inside `todayIso` / `daysAgoIso`. **Fire** on a new clock-skew dependency only
when the diff adds it (`contract §3`, "The clock-skew limitation"): never report
the standing limitation as a regression.

**Fix message:** cite API §Dates or MIMARI §10. Inject `Clock` and use
`clock.instant()` for moments, `BusinessCalendar.today()` for the Istanbul day.
In SQL, bind the instant from Java or derive the day with
`AT TIME ZONE :zone`. For two clock sources on one ordered column, pick one: the
application `Clock` (current design) or `clock_timestamp()` after the locks (the
documented future fix), not both.

---

## TZ7: SQL day derivation and range bounds

**Doc anchor:** MIMARI §8 (`date_trunc(..., created_at AT TIME ZONE ...)`),
API §Dates (both ends inclusive), API §Reports (weeks start on Monday);
mechanism in `contract §3` ("The range contract"). **Severity:** BLOCKING.

```
rg -n -i 'date_trunc|at time zone|::date\b|::timestamp\b|\bdate\(|extract\(|date_part|to_char\(|\bbetween\s+:|[<>]=? *:[a-z]' \
  -g 'backend/src/main/**/*.{java,sql}' . </dev/null
rg -n 'startOf\(|endExclusive\(|lessThanOrEqualTo|LessThanEqual|greaterThan\(|lessThan\(' \
  -g 'backend/src/main/**/*.java' . </dev/null
```

Clean tree: SQL 12 hits (`ReportRepository` range predicates and the one
`date_trunc ... at time zone :zone`, two stale-pending cutoffs, the balance-at
`<= :at`), all correct. Java 14 hits; the only `LessThanEqual` /
`lessThanOrEqualTo` uses are balance-at (inclusive by design) and the amount
filter.

**Fire** on:

- `created_at::date`, `date(created_at)`, `date_trunc('day', created_at)`,
  `extract(dow from created_at)`, `to_char(created_at, ...)` on a `timestamptz`
  without `AT TIME ZONE :zone` first: the day is in the session zone (UTC in the
  container), not Istanbul;
- a new bucketing expression that does not mirror
  `date_trunc(:unit, t.created_at at time zone :zone)::date`, or a weekly bucket
  that is not ISO Monday;
- range bounds that break `[startOf(from), endExclusive(to))`: `<= :to` or
  `between :from and :to` against `endExclusive(to)` (counts the next day's first
  instant), `< startOf(to)` (drops the whole `to` day), `> :from` (drops the
  first instant), or a statement opening balance not taken as the last entry
  `< startOf(from)`. Any of these makes the statement's opening and closing
  balances disagree with the adjacent period.

**Skip** cutoff predicates on a genuine duration (`created_at < :cutoff` for
stale pending rows) and balance-at's inclusive `<= :at`, which takes a moment,
not a day.

**Fix message:** cite MIMARI §8 / API §Dates. Derive days with
`(<col> at time zone :zone)` bound from `calendar.zone()`; filter with
`>= :from and < :to` where `:from = calendar.startOf(from)` and
`:to = calendar.endExclusive(to)`. Worked example:
`timestamptz '2026-12-08 22:30Z'::date` is `2026-12-08`;
`(timestamptz '2026-12-08 22:30Z' at time zone 'Europe/Istanbul')::date` is
`2026-12-09`.

---

## TZ8: Frontend day taken from an Instant string, or sent in the wrong shape

**Doc anchor:** API §Dates, MIMARI §11; mechanism in `contract §3` ("Days derived
in the wrong zone"). **Severity:** HIGH for a displayed or compared day; BLOCKING
when the value is sent as a filter (`from` / `to` as an Instant is rejected with
400, every time) or decides which rows the user sees.

```
rg -n '\.(slice|substring|substr)\(0, ?(10|16|19)\)|split\(.T.\)|toISOString\(\)|dayjs\(' \
  -g 'frontend/src/**/*.{ts,tsx}' -g '!**/*.test.*' . </dev/null
```

Clean tree: 4 hits, all correct: `MovementDialog.tsx:122` (slices account
digits, not a date) and `DateFilter.tsx:13`, `:31`, `:32` (`dayjs` on a
Calendar Day).

**Fire** on:

- `createdAt.slice(0, 10)`, `.substring(0, 10)`, `.split('T')[0]` or any
  fixed-length cut of an Instant to get its day: that is the UTC day. Worked
  example from the demo data: `"2026-12-08T23:12:08.489226Z"` slices to
  `2026-12-08`, but it is 02:12 on `2026-12-09` in Istanbul. Fractional digits
  vary on the wire (3, 6 and 9 seen), so `slice(0, 16)` / `(0, 19)` are equally
  unreliable for a time;
- `new Date().toISOString().slice(0, 10)` (or `dayjs().format('YYYY-MM-DD')`) as
  "today" or a filter default: UTC or browser-local today, wrong between 00:00
  and 03:00 Istanbul or outside Türkiye;
- `dayjs(instant)` and its `.format(...)`, `.startOf('day')`, `.date()`;
- a filter that sends an Instant or `YYYY-MM-DDTHH:mm` as `from` / `to`, or that
  shifts `to` by one day to make it exclusive (the backend already treats `to`
  as inclusive).

**Regression this check would have caught:** before commit `ae65915`,
`AccountDetailPage.tsx:103` rendered
`formatDate(data.createdAt.slice(0, 10))`, so an account opened between 00:00
and 03:00 Istanbul showed the previous day. This matcher and the TZ5 matcher
both hit that line in `git show ae65915^:frontend/src/pages/AccountDetailPage.tsx`.
The fix was `formatInstantDate(data.createdAt)`, pinned by
`frontend/src/lib/format.test.ts`.

**Skip** slices of non-date strings, and `dayjs` on a Calendar Day.

**Fix message:** cite API §Dates and MIMARI §11. "The Istanbul day of this
instant" is `formatInstantDate(iso)` for display; if a `YYYY-MM-DD` value is
needed, add a helper to `lib/format.ts` that formats with
`Intl.DateTimeFormat('en-CA', { timeZone: TIME_ZONE })`, as `todayIso` does.
Today is `todayIso()`, N days ago is `daysAgoIso(n)`. Send filters as Calendar
Days exactly as `DateFilter` emits them.
