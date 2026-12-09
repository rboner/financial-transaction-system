# Test Review Patterns & Calibration

Project test conventions, the mental model behind every redundancy and coverage
call, worked examples, and the consolidated do-not-flag list. Read this with
`checklist.md`. The whole point of this skill is signal over noise, so the
calibration here is as load-bearing as the checks.

---

## §0 - Why this skill exists, and the tone it must hold

It counters a recurring failure mode in agent-written tests:

- Diffs end up half test code. Reading dry generated tests burns review
  attention and *hides* real bugs.
- Agents add tests nobody asked for, and tests for their own mid-development
  *misunderstandings* that nobody cleans up.
- The guiding heuristic: **if a behavior can be proven in 3 tests, it should
  not have 30. If you were checking it by hand, would you really check all 30?**

But volume alone is **not assumed to be harmful**:

- Some tests are *behavior monitors*: they pin a contract (the problem+json
  body, the OpenAPI document, the ledger staying balanced) so a later change
  cannot silently alter it.
- In a money system the edge cases are the product. Tests at the exact
  balance, at the limit, on a replayed key, under concurrent postings and at
  00:00 Istanbul are the ones worth keeping and adding.

**So this reviewer is advisory, not an enforcer.** It trims *low-signal*
redundancy and surfaces *missing edge cases*. If you find yourself flagging
valuable tests because there are "a lot" of them, stop: you have become the
noise. Frame everything as a suggestion the author can decline.

---

## §1 - The mental model: "distinct code path," not "test count"

Every redundancy and coverage finding is a claim about the **branch structure
of the code under test**, never about the test file in isolation.

1. **Read the target.** For each added test, open what it exercises: the
   controller, the service (`MoneyMovementService`, `ReportService`,
   `AccountService`), `PostingRules`, a repository query, a Flyway migration or
   trigger, or a TS helper in `frontend/src/lib`. Map its branches:
   conditionals, `compareTo` boundaries, empty/null/zero, error and access
   paths, catch blocks, loops with an edge at 0/1/N, time boundaries.
2. **Bucket the added tests by which path they drive.** Two tests are redundant
   when they execute the *same* lines and assert the *same* outcome. Different
   input *data* the code treats identically is still one path.
3. **Apply the manual-test heuristic.** Would you check each as a *separate*
   thing by hand? If three "different" tests are one check, that is redundancy.
4. **Coverage is the inverse question.** Which branches or boundaries did the
   *diff* introduce that **no** added test drives? Those are E1/E2 candidates,
   but only when you can name the specific uncovered input.

A test earns its keep if it does at least one of: drives a **distinct branch or
boundary**; documents a **non-obvious edge case**; or **pins a contract** that
could silently regress. A test that does none of these is the bloat.

**Two layers are two paths when the outer one proves more.** The same boundary
may be tested in a unit test and an integration test (limit equality is in both
`PostingRulesTest` and `MoneyMovementIntegrationTest`). The integration test
also proves the `app.transactions` property binding, the persisted `SUCCESS`
row and the balanced ledger posting. It is R1 only when the outer test asserts
nothing the inner one does not.

---

## §2 - Worked examples

### GOOD: many tests, each a distinct branch (do NOT flag)

`MoneyMovementIntegrationTest` has five idempotency tests that look alike
(same customer setup, same deposit or withdrawal, a reused key):

- `retryingWithTheSameKeyReturnsTheFirstResultWithoutPostingAgain`: replay of
  a SUCCESS (`MoneyMovementService.replay`, `replayed() == true`, balance
  unchanged)
- `reusingAKeyForADifferentRequestIsRejected`: fingerprint mismatch,
  `IDEMPOTENCY_KEY_REUSED`
- `idempotencyKeysAreScopedToTheUserWhoSentThem`: lookup is by
  `initiatedBy` + key, so another user's identical key is a new transaction
- `retryingAFailedRequestReturnsTheSameFailure`: replay of a FAILED row, which
  rethrows `MovementFailedException` with `replayed() == true`
- `anUnexpectedPostingErrorIsRecordedAsFailedAndReplayedOnRetry`: the
  `catch (RuntimeException)` path that marks the row `INTERNAL_ERROR`, then its
  replay

Five tests, five **distinct** branches of one method. Flagging this as "too
many idempotency tests" is exactly the failure mode this skill must avoid.

Likewise `PageRequestsTest` folds the accepted values (sizes 1, 20, 100 and
the largest page whose offset still fits in an int) into one
`@ParameterizedTest` and the rejected ones (-1 page, 0, 101) into another,
with the offset overflow as its own case: the boundary values on each side,
nothing in between. That is the target shape.

### REDUNDANT: many tests, one path (flag R1, hypothetical)

`depositOf10Succeeds`, `depositOf250Succeeds`, `depositOf999_99Succeeds`, each
depositing a different valid amount into a fresh account and asserting the
balance went up by that amount. `PostingRules.check` and the posting treat every
amount below the limit identically: one path. Keep one, or, if the amounts
probe the limit, replace them with the limit itself and one cent above it.

### DISTINCT despite looking identical: same leaf, different upstream guard

Bucket by the **whole path**, not the convergence point.

- A passive *source* and a passive *target* both end in `ACCOUNT_INACTIVE`, but
  they are separate `if` guards in `PostingRules.check`. Two cases, not R1
  (`PostingRulesTest.aPassiveSourceOrTargetIsRejected` covers both in one
  method, which is also fine).
- A rejection reached through the service and the same rejection reached
  through HTTP (`ApiIntegrationTest`) are distinct when the HTTP test pins what
  only the web layer adds: status, `application/problem+json`, `$.code`, the
  localized field message.
- An insufficient-funds failure on a withdrawal and on a transfer share
  `PostingRules`, but differ in which account is locked and debited and in
  the `MovementCommand` built upstream. Distinct if each asserts its own side
  effects.

The trap in the other direction: test B = test A + one extra assertion is
**not** a distinct path unless some input branch *produces* that asserted field
differently. A field set unconditionally (say `referenceNumber` on every
transaction) is the same path with a louder assertion. And if the field that
*would* distinguish two branches is the one left unasserted, that is T2.

### BOILERPLATE: status-only endpoint matrix (flag R2, hypothetical)

`listAccountsReturns200`, `getAccountReturns200`, `openAccountReturns201`,
`changeStatusReturns200`, each `assertThat(result).hasStatusOk()` (or
`hasStatus(201)`) and nothing else, for endpoints whose PR adds no custom
access, validation or mapping. One smoke test covers the wiring; the rest are
R2 unless an action has behavior worth pinning (who may call it, what `$.code`
comes back, what is persisted).

---

## §3 - Project test conventions (suggest the native idiom)

When you suggest consolidation or a new case, match how this project writes
tests.

**Backend (Java 21, JUnit 5, AssertJ):**

- **Unit tests** (`*Test.java`, surefire) construct the class directly with no
  Spring context: `new PostingRules(new AppProperties(...))`,
  `BusinessCalendar`, `RequestFingerprint`, `PageRequests`,
  `TransactionSearchCriteria`, `CustomerProfile`. They run in seconds.
- **Integration tests** (`*IntegrationTest.java`, failsafe) extend
  `support/IntegrationTest`: `@SpringBootTest` + `@AutoConfigureMockMvc`
  against a real PostgreSQL container, with `data` (`TestData`), `jdbc`
  (`JdbcClient`) and `clock` (`MutableClock`) injected.
  - Every test builds its own data: `data.customer()`, `data.account(owner,
    CurrencyCode.TRY)`, `data.fundedAccount(owner, "100.00")`, `data.admin()`,
    a fresh `TestData.key()` per request. There is no cleanup and no
    order dependence. Repeated *setup* across distinct tests is the
    convention, not R1; only repeated *coverage* is.
  - Dated history is created by moving the clock first, with an explicit
    Istanbul offset: `clock.set("2019-03-05T23:30:00+03:00")`. Database
    triggers forbid rewriting `created_at`, so suggesting an SQL update of
    timestamps is wrong. The clock resets after each test.
  - HTTP tests use `MockMvcTester`: `assertThat(result).hasStatus(409)`,
    `.bodyJson().extractingPath("$.code").isEqualTo("...")`,
    `hasContentType(MediaType.APPLICATION_PROBLEM_JSON)`.
- **Assertions are AssertJ throughout** (no JUnit `assertEquals`). Money is
  compared with `isEqualByComparingTo("40.00")`. Expected failures use
  `assertThatThrownBy(...).isInstanceOfSatisfying(ApiException.class,
  e -> assertThat(e.code()).isEqualTo(ErrorCode.X))`; a recorded failure is a
  `MovementFailedException` carrying the FAILED transaction.
- **Parametrization idiom is `@ParameterizedTest` + `@CsvSource`**, including
  the text-block form (`delimiter = '|'`, `nullValues = "no header"`, see
  `ApiIntegrationTest`). `@MethodSource`, `@EnumSource`, `@Nested` and
  `@DisplayName` are not used; verify before suggesting them.
- **Names** are camelCase behavior sentences without a `test` prefix
  (`concurrentWithdrawalsCannotOverdrawAnAccount`). That is the T1 baseline.
- **Mocking** is rare and deliberate: `@MockitoSpyBean` +
  `doAnswer(... invocation.callRealMethod())` to inject a concurrent write
  between two queries (`ReportIntegrationTest`) or to observe the transaction's
  read-only flag and isolation (`ReconciliationIntegrationTest`). PostgreSQL is
  never mocked; failure injection uses a temporary PL/pgSQL trigger
  (`anUnexpectedPostingErrorIsRecordedAsFailedAndReplayedOnRetry`).
- **Concurrency tests** start all workers on a `CountDownLatch` and use a fixed
  pool (`ConcurrencyIntegrationTest.runConcurrently`), then assert totals,
  balances and `ledgerBalance` agreement.
- **Prefer cheap layers for matrices.** When suggesting a consolidation or a
  new boundary case, put the value matrix in a unit `@ParameterizedTest` and
  keep one integration test for the wiring and persistence. An integration
  class costs about a minute; a unit test costs milliseconds.
- Sanity-check commands (from `backend/`, after
  `export JAVA_HOME=$(/usr/libexec/java_home -v 21)`):
  - one unit class: `./mvnw -q test -Dtest=PostingRulesTest`
  - one integration class (Docker running):
    `./mvnw -q verify -Dit.test=MoneyMovementIntegrationTest`
  - all: `./mvnw -q test` (unit + ArchUnit) or `./mvnw -q verify` (everything)

**Frontend (TypeScript, Vitest):**

- Tests are pure-function tests under `frontend/src/**` (`lib/amount`,
  `lib/errors`, `lib/format`, `lib/transactionFilters`, `lib/auditDetails`,
  `i18n/locales`, `theme/contrast`); `auditDetails.test.ts` switches the real
  `i18n` instance to `en` first. There is no
  jsdom or Testing Library, so no component tests exist; a diff adding them
  also adds the setup, which is worth reading.
- Parametrization idiom is `it.each([...])` / `describe.each([...])`
  (`amount.test.ts` runs the same table for `tr-TR` and `es-ES`).
- Run: `cd frontend && npx vitest run` (plus `npx tsc -b`, `npx oxlint`).

---

## §4 - Do-not-flag list (consolidated)

If a candidate finding matches any of these, drop it:

1. **Distinct-path tests that merely look similar.** The §2 idempotency
   example. Count is never the trigger; shared code path is.
2. **Behavior-monitor / contract tests.** `OpenApiContractIntegrationTest`, a
   test pinning the problem+json shape, a `$.code`, a header, or a localized
   field message. Simple is not worthless.
3. **One smoke test per endpoint.** Only the full status-only matrix is R2.
4. **Correct boundary isolation.** Controlling time with `MutableClock` is
   isolation, not over-mocking. PostgreSQL is real on purpose.
5. **Spy-and-call-through probes.** `@MockitoSpyBean` with
   `doAnswer(... callRealMethod())` that injects a race or observes
   transaction state is the wiring/chokepoint case, not R5.
6. **Pre-existing tests and pre-existing coverage gaps.** Diff-scoped only.
7. **Status codes that pin a non-obvious contract.** 401 with a body, 403
   `FORBIDDEN`, 409 on a duplicate email, 422 on a business rejection such as
   `INSUFFICIENT_FUNDS`, 503 on `LOCK_TIMEOUT`, a 500 for a non-uniqueness
   constraint violation: behavior, not boilerplate.
8. **Our configuration of the framework.** Flyway triggers and constraints
   (`HistoryProtectionIntegrationTest`), `messages_*.properties` field
   messages, the statement and idle-in-transaction timeouts set by Hikari's
   `connection-init-sql` (the two `show` tests in
   `DatabaseSafeguardsIntegrationTest`), `@Transactional(readOnly, isolation)`
   choices. Ours, not Spring's. The third test there,
   `aStatementRunningPastTheTimeoutIsCancelled`, sets its own
   `set local statement_timeout`, so it checks PostgreSQL rather than our
   value; it is an R3 candidate, but take the quieter reading and leave it.
9. **Structural / invariant tests.** ArchUnit `ModuleBoundaryTest`,
   `locales.test.ts` key/plural/variable parity, `contrast.test.ts` WCAG
   checks, `SensitiveToStringTest` keeping secrets out of logs. Refactor-safety
   nets, not R3 or R5.
10. **Deliberate but surprising behavior.** Ask (R4 as a question); do not
    assert it is wrong.
11. **Style and naming on valuable tests.** T1 is summary-only.
12. **Edge-case suggestions with no named branch.** E1/E2 need a specific
    uncovered input on a branch this diff introduced.
13. **Same leaf via a different upstream guard or layer** (§2). An extra
    assertion on an unconditionally set field does not make a near-duplicate
    distinct (R1); a missing assertion on the differentiating field is T2.
14. **Refuted before; do not re-raise.** Zero amounts asserted with
    `isEqualByComparingTo` instead of a scale check (the UI always formats two
    decimals, and scale is pinned once in `ReportIntegrationTest` and
    `BalanceAtIntegrationTest`); `PageRequestsTest.anUnsortedPageStartsAtPageTimesSize`
    (its `isUnsorted()` pins that the unsorted overload adds no tie-breaker);
    any-exception assertions in `TransactionSearchCriteriaTest` and
    `PageRequestsTest.rejectsUnknownSortFields` (those constructors can only
    throw `VALIDATION_FAILED`); 403 checks without `$.code` (only `FORBIDDEN`
    maps to 403).

When two readings are possible, prefer the quieter one. A missed redundant test
costs one extra test; a wrong "this is redundant" on a valuable edge-case test
teaches authors to ignore this reviewer.

---

## §5 - References

The checks map onto an established test-smell vocabulary:

- **Test-smell taxonomy** (testsmells.org / the TSDetect catalog): *Redundant
  Assertion* and *Duplicate Assert* (R1), *Lazy Test* (R1/R2), *Unknown Test*
  and over-mocked patterns (R5).
- **Agent test behavior at scale:** large-commit studies report agent-authored
  test changes introduce mocks more often than human-authored ones, which
  motivates R5's two-signal guard.
- **Practitioner agent guidance:** "no tests for values that are statically
  defined" backs R3's enum/definition sub-case; "no negative tests for logic
  that was removed" backs R2/E2 scoping.

These inform calibration; they are not gates. When a finding is borderline, the
do-not-flag list and the advisory posture win.
