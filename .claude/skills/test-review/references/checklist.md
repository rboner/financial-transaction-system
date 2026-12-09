# Test Review Checklist

Walk these against the tests the diff **adds or rewrites**. Each check has:
what it catches, how to detect it, severity, the message shape, and, most
important, **what NOT to flag**, because a noisy test reviewer is the problem
this skill was built to fix. When detection needs judgment, read the code under
test first (`patterns.md §1`, the "distinct code path" model).

Two families:

- **R / T: redundancy and low signal** (primary mandate: trim the bloat).
- **E: edge-case coverage gaps** (secondary mandate: catch happy-path-only
  tests on branches *this diff introduces*). Fire E checks conservatively; the
  money edge cases in E3 are where they matter most.

---

## R1 - Many tests, one code path ("30 where 3 would do")

**Catches:** several test methods driving the *same* branch with inputs that do
not change which lines run (different valid amounts, descriptions, account
numbers, orderings), all asserting the same outcome.

**Detect:** group the added tests by the code path they exercise. Within a
group, ask whether each test makes a *different* branch, boundary or error mode
run. Two traps produce false R1s; check both (`patterns.md §2`):

- **Bucket by the full path, not the leaf.** Two tests can end in the same
  `ErrorCode` or the same `LedgerPostingService` call yet each prove a
  different upstream guard (`PostingRules` source vs target check), a different
  entry point (service vs HTTP, deposit vs transfer), or a different replay
  branch. That is distinct coverage.
- **An extra assertion does not prove a distinct path.** Test B = test A + one
  assertion is distinct only if some input branch produces that field
  differently. A field set unconditionally is not a new path.

Same boundary at two layers (unit `PostingRulesTest` and an
`*IntegrationTest`) is R1 only when the integration test asserts nothing beyond
the unit test: no persisted status, no ledger rows, no HTTP contract.

**Severity:** HIGH when a cluster of 4 or more tests collapses to 1 or 2 paths.
MEDIUM for smaller clusters (3 into 1). LOW for one obvious duplicate pair.
Integration-test duplicates weigh a little more than unit duplicates: each
costs container time on every `./mvnw verify`.

**Message shape:** "These N tests (`names`) all drive `<the one path>`; the
inputs do not change which branch runs. Consider one `@ParameterizedTest` with
`@CsvSource` (or `it.each` in Vitest) holding the boundary values, keeping the
clearest representative, or folding the one extra assertion into its sibling
and dropping the duplicate. If they are integration tests, consider moving the
value matrix to a unit test and keeping one integration case."

**Do NOT flag:** tests that look alike but each hit a distinct branch,
boundary, error path or upstream guard. Many tests on many paths is good; many
tests on *one* path is bloat.

---

## R2 - Boilerplate endpoint tests with trivial assertions

**Catches:** new endpoints in a `*Controller` each getting a matrix of
`MockMvcTester` tests whose only assertion is `hasStatusOk()` /
`hasStatus(201)`, or that a JSON path merely exists. They assert Spring MVC
wired up, not that the feature behaves.

**Detect:** an added test asserts the status (maybe a key's presence) and
nothing about feature logic, on an endpoint with no custom behavior in the
diff. Look for one such test per verb with near-identical bodies.

**Severity:** MEDIUM for a full matrix; LOW for one or two.

**Message shape:** "These assert only the status on endpoints with no custom
logic in this diff; they test Spring MVC, not the feature. If the endpoint has
access rules, validation or mapping worth pinning, assert *that* (`$.code`,
the persisted row, who gets `FORBIDDEN`); otherwise one smoke test covers the
wiring."

**Do NOT flag:** a status that pins a non-obvious contract (401 with a
problem body, 403 `FORBIDDEN` for another customer's account, 409 on a
duplicate, 422 on a business rejection, 503 `LOCK_TIMEOUT`, `Idempotency-Key`
missing returning 400). One happy-path smoke test per new endpoint is fine.

---

## R3 - Re-testing the framework, library or language

**Catches:** assertions about what Spring, Jakarta Validation, Hibernate,
Jackson, the JDK or React already guarantee: that `@NotNull` rejects null with
no custom message, that `@CreationTimestamp` sets a time, that a record's
accessor returns its component, that `BigDecimal.add` adds, that a JPA
`save` then `findById` round-trips, that a Zustand setter updates state.

**Detect:** remove the feature code and the test still passes because the
framework provides the behavior.

**Severity:** MEDIUM.

**Message shape:** "This asserts framework behavior (`<what>`), not this
project's logic, so it cannot catch a regression in our code. Consider
dropping it or retargeting it at the custom behavior."

**Do NOT flag:** tests that pin *our configuration* of a framework feature:
the localized message in `messages_tr/en/es.properties` for a field,
`@JsonFormat` or Jackson settings in `JacksonConfig` that shape money and
instants, Flyway triggers and constraints, the Hikari `connection-init-sql`
timeouts, a `@Transactional` isolation or read-only choice, security rules in
`SecurityConfig`.

**Sub-case: asserting a static definition the same diff just wrote** (an
`ErrorCode` constant's status, a `TransactionType` enum's members, a constant
map). It restates the source, so a typo changes both together. It earns its
keep only when it pins a rename or removal invariant (the old code is gone, the
new status is now 422). A bare "the enum has these values" is LOW and
summary-only.

---

## R4 - Misunderstanding-artifact tests

**Catches:** the agent misunderstood the task, was corrected, and left a test
asserting the wrong-turn behavior or an implementation detail that no longer
maps to any requirement.

**Detect:** judgment. Signals: the assertion contradicts the PR description,
`README.md`, `docs/MIMARI.md` or `docs/API.md`; the test pins an internal
detail (a package-private helper's intermediate value, a specific SQL string,
call order) rather than observable behavior; the name maps to nothing in the
diff.

**Two-signal rule (required):** surface R4 (always as a question) only when
**two independent signals** hold, e.g. the assertion contradicts the documented
behavior *and* pins an internal detail.

**Severity:** MEDIUM, only at MEDIUM confidence or phrased as a question.

**Message shape:** "This asserts `<X>`, which does not seem to match the
documented behavior (`<Y>` in `docs/API.md`). If it pins an earlier iteration,
it may be safe to drop. Can you confirm it maps to a requirement?"

**Do NOT flag:** a deliberate, surprising choice. When the *order itself is
the contract* (ascending-id lock order to avoid deadlocks, newest-first history
sorting, statement rows in posting order), asserting the sequence is correct.

---

## R5 - Tautological, vacuous or over-mocked tests

**Catches:** tests that cannot fail or that test the mock: asserting a value
the test itself set; `@MockitoBean` replacing the service or repository under
test and then asserting what it was stubbed to return; `isNotNull()` as the
only check; `verify(mock).x()` with no observable effect.

**Detect:** the assertion holds regardless of the production code, or the real
logic under test is stubbed away so only plumbing runs.

**Two-signal rule (required):** before a remove-grade R5, require both: (a) the
assertions touch only the mock(s), and (b) no first-party behavior is observed
anywhere in the test (no balance, no persisted row, no response body). If only
one holds, it is at most a "closer look" note.

**Severity:** MEDIUM for over-mocked into meaninglessness; LOW for a single
tautological assertion.

**Message shape:** "`<test>` stubs `<the thing under test>` / asserts a value
it set up, so it cannot fail when the real logic breaks. Consider exercising
the real path against the Testcontainers database or asserting an observable
effect."

**Do NOT flag:**
- `MutableClock` control (`clock.set(...)`); that is correct time isolation.
- `@MockitoSpyBean` + `doAnswer(... invocation.callRealMethod())` used to
  inject a concurrent write between two queries or to capture
  `TransactionSynchronizationManager` state. The real method still runs and the
  test asserts a real outcome; the spy is the probe.
- A temporary PL/pgSQL trigger that forces a failure; it exercises the real
  error path.
- **Wiring tests** that observe a call edge the diff introduces (an event
  listener such as `AuditListener` recording an `AuditableEvent` like
  `AccountOpened`, metrics recorded
  by `MovementMetrics`) when the call itself is the contract.

---

## T1 - Low-signal, machine-shaped tests

**Catches:** tests that communicate nothing: `test1`, `itWorks`,
`testDeposit`, `shouldWork`, against a project baseline of behavior-sentence
names; walls of near-identical setup with no edge intent.

**Severity:** LOW, summary-only.

**Message shape:** "This block reads as generated; names do not say what
behavior is pinned. If kept, a rename to the scenario each covers (the
project style is a sentence such as `anAmountEqualToTheSingleTransactionLimitIsAllowed`)
helps the next reader; otherwise they are candidates to thin out."

**Do NOT flag:** terse names that clearly map to a scenario, or any valuable
test. Raise only when low signal compounds with redundancy.

---

## T2 - Distinct branch left unpinned (weak assertion)

**Catches:** a test that *drives* a real branch but whose assertion does not
pin what makes it distinct. The fix is to **strengthen the assertion**, never
to consolidate or delete. It is not R1 (the branch is distinct), not E1 (the
branch is reached) and not R5 (the test can fail).

**Detect, five shapes in this stack:**

- **Any-exception assertion:** `assertThatThrownBy(...)` or
  `isInstanceOf(ApiException.class)` without checking `code()`. It passes on a
  `NullPointerException` or the wrong rejection. Project norm:
  `isInstanceOfSatisfying(ApiException.class, e ->
  assertThat(e.code()).isEqualTo(ErrorCode.X))`.
- **Status without code:** `hasStatus(422)` with no `$.code`, when several
  codes share that status (`INSUFFICIENT_FUNDS`, `ACCOUNT_INACTIVE`,
  `CURRENCY_MISMATCH`, `SAME_ACCOUNT`, `AMOUNT_LIMIT_EXCEEDED`,
  `IDEMPOTENCY_KEY_REUSED` are all 422).
- **Response but not ledger:** a money-movement test that checks the returned
  `TransactionResponse` but never the balance, the ledger rows, or that a
  FAILED attempt left the balance untouched. In a double-entry system the
  posting is the behavior.
- **Executed but unpinned:** two tests hit distinct branches yet assert
  identical output, because the one differing field (status, error code,
  `replayed()`, direction of the entry) is omitted.
- **Scale-blind money comparison:** `isEqualByComparingTo(...)` where the
  two-decimal scale is itself the contract. `JacksonConfig` serializes
  `BigDecimal` with `ToStringSerializer`, so `0` and `0.00` reach the client as
  different strings. Native idiom when scale matters:
  `isEqualTo(new BigDecimal("0.00"))` (see
  `BalanceAtIntegrationTest.aCashAccountWithNoEntriesYetHasATwoDecimalZeroBalance`)
  or the JSON path's string value.

**Severity:** LOW, summary-only.

**Message shape:** "`<test>` drives `<the branch>` but does not pin what
distinguishes it (`<the missing code / balance / ledger / scale>`). Consider
asserting `<the differentiating value>`."

**Do NOT flag:** a weak assertion backed by a stronger one in the same test, or
a tolerance check where each member is pinned elsewhere.

---

## E1 - Happy-path-only on a branch this diff introduces

**Catches:** the diff adds branching or boundary logic (a new rule in
`PostingRules`, a new filter in `TransactionSearchCriteria`, a new report
bucket, a new access check, a new status transition) and the added tests cover
only the nominal case.

**Detect:** list the branches and boundaries the *diff* introduces; for each,
check whether any added test drives it. Fire only when an introduced branch has
**zero** added coverage and its behavior is observable.

**Severity:** HIGH when the uncovered branch changes money, a balance, a
persisted status, a response, or what another user can see. MEDIUM when the
only observable difference is a log line, a metric tag or an internal message.
No observable difference: not a finding.

**Message shape:** "This diff adds `<the branch>` at `<File.java:line>` but the
tests cover only `<nominal>`. Consider a case for `<the specific input: the
limit itself and one cent above / an empty period / 00:00 Istanbul / a passive
target / another customer's account>`."

**Do NOT flag:** pre-existing branches, defensive code with no observable
difference, or anything without a named uncovered input.

---

## E2 - Untested error, validation or access path

**Catches:** a new `throw new ApiException(ErrorCode.X)`, a new
`Rejection.of(...)`, a new Jakarta constraint, a new `requireReadable` /
`requireAdmin` call, or a new guard, with no test asserting the failure.

**Severity:** HIGH for authorization guards (`AccountAccess`, `AccessPolicy`,
`SecurityConfig` rules) and for money-integrity guards (any rule whose miss
would let money move, overdraw, cross currencies or post twice). MEDIUM for
input validation.

`SecurityConfig` role-gates only `/api/v1/admin/**`. Admin-only routes outside
it (`GET /api/v1/transactions`, `PATCH /accounts/{id}/status`,
`POST /customers`, institution-wide reports) and every ownership check depend
on the service call alone, and each `requireReadable` / `requireOperable` /
`requireCustomerAccess` call site is its own guard: bucket them per call site,
not per helper. As of commit `86a0c9c` the customer-caller 403s for those
admin routes, cross-customer history, balance-at, profile, account list,
profile update, account opening, transfer source and statement, and the cash
account guards (admin transfer source, customer transfer target, status
change) are covered in `ApiIntegrationTest`
(`customersCannotReadAnotherCustomersData`,
`customersCannotChangeAnotherCustomersProfileOrOpenAccountsForThem`),
`MoneyMovementIntegrationTest.theCashAccountCannotBeUsedDirectly` and
`ReportIntegrationTest.reversedOrTooLongRangesAndCashAccountStatementsAreRejected`;
grep before calling one of them missing.

**Message shape:** "`<File.java:line>` adds `<the guard>` but no test
exercises the rejection. Consider asserting that `<the rejected input>`
returns `<ErrorCode / status>` and leaves the balance and ledger unchanged."

**Do NOT flag:** error paths not introduced by this diff; guards with no
reachable failing input.

---

## E3 - Money edge cases (how E1/E2 apply to this system)

When the diff touches money movement, balances, idempotency, locking,
reporting periods or time, these are the boundaries to look for. Each is a
finding only when the diff introduces or changes the branch and no added test
drives it.

- **Exact balance.** Moving the whole balance succeeds; one cent more fails
  with `INSUFFICIENT_FUNDS` and leaves the balance and ledger untouched.
  (`PostingRulesTest.theWholeBalanceCanBeMovedButNotOneCentMore` is the shape.)
- **Limit equality.** An amount equal to `app.transactions.max-amount`
  succeeds; the limit + 0.01 fails with `AMOUNT_LIMIT_EXCEEDED`. A test of only
  "way above" or only "well below" misses an off-by-one between `>` and `>=`.
- **Scale and rounding.** `10`, `10.0` and `10.00` are the same amount (see
  `RequestFingerprintTest`); three decimals are rejected; a new computation
  does not silently round.
- **Idempotent replay.** Same key + same body returns the first result with
  `replayed() == true` and no second posting; same key + different body is
  `IDEMPOTENCY_KEY_REUSED`; keys are scoped per user; a FAILED result replays
  as the same failure; a key still PENDING yields `TRANSACTION_IN_PROGRESS`.
- **Concurrent postings.** Assert conservation (sum of balances unchanged,
  `ledgerBalance` equals the stored balance) and no negative balance, not just
  "no exception". A concurrency test whose workers never overlap is vacuous:
  no start latch or barrier, a single-thread executor for supposedly parallel
  work, or futures submitted and joined one by one. Flag that as R5/T2.
- **Lock order and timeouts.** Opposing transfers (A to B and B to A) must not
  deadlock; a posting that cannot get its row lock within `lock-timeout` is
  recorded FAILED with `LOCK_TIMEOUT`.
- **Pending sweeper.** A PENDING row older than the timeout becomes FAILED
  with `PROCESSING_TIMEOUT`; one exactly at the cutoff is left alone; a row
  locked by a running posting is skipped.
- **Istanbul day boundaries.** Business days run from 00:00 to 00:00
  Europe/Istanbul, not UTC. Cases: 23:59:59+03:00 and 00:00+03:00 land on
  different days; 21:00Z is already tomorrow in Istanbul; a `to` date filter
  includes its whole day; weekly and monthly buckets start where documented.
  Set times with `clock.set("...+03:00")` before creating the rows.
- **Inclusive instants.** Balance-at-a-moment counts a posting made exactly at
  that moment (`BalanceAtIntegrationTest`); a new time-range query needs the
  same "exactly at" and "one microsecond before" pair.
- **Snapshot consistency.** A report or reconciliation reading several queries
  must stay consistent when a deposit commits between them (opening + credits
  - debits = closing).
- **Corrupted-state detectors.** The integration database is shared and never
  cleaned, and the V2/V4 triggers make `ledger_entries`, `transactions` and
  `audit_log` rows impossible to delete or fix afterwards. A test that plants
  a bad ledger row must do it inside a rolled-back transaction
  (`TransactionTemplate` + `status.setRollbackOnly()`, as
  `ReconciliationIntegrationTest.runWithABalancedPairOfEntriesAddedTo` does);
  reverting with an UPDATE works only for `accounts.balance`. Suggesting a
  committed corruption would permanently break every test that asserts
  `consistent == true` across the database (the journey test included).
- **Visibility.** A customer cannot read or move another customer's account
  (`FORBIDDEN`); the recipient of a transfer does not see the sender's balance
  or ledger entry; the cash (system) account's entries stay hidden from
  customers.

---

## Cross-cutting calibration (read before firing anything)

- **Diff-scoped, always.** Never a pre-existing test or a pre-existing gap.
- **Read the code under test.** You cannot judge redundancy or coverage from
  the test file alone.
- **Distinct code path beats test count.** 12 tests on 12 branches is good;
  4 tests on 1 branch is bloat.
- **Behavior-monitor and contract tests are legitimate**
  (`OpenApiContractIntegrationTest`, problem+json shape, localized messages).
- **Clock control and spy-with-call-through are correct isolation**, not
  over-mocking.
- **Structural and invariant tests are their own category.** ArchUnit
  `ModuleBoundaryTest`, `locales.test.ts` parity, `contrast.test.ts`,
  `SensitiveToStringTest`. Do not bucket them as R3 or R5.
- **Advisory voice.** "Consider consolidating," "looks like," "can you
  confirm." Never "delete this," never a blocking verdict.
- **When unsure, summarize or ask.** Individual call-outs are HIGH severity at
  95% or higher confidence only.
