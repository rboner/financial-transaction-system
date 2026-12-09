---
name: test-review
description: >
  Review the QUALITY of tests added or changed by a PR or diff in this
  financial transaction system (JUnit 5 + AssertJ unit tests, Testcontainers
  *IntegrationTest classes, ArchUnit rules, Vitest). Judges redundancy, signal
  and edge-case coverage, NOT whether tests pass. Flags many tests driving one
  code path, status-only endpoint tests, tests that re-test Spring/JPA/JDK,
  tautological or over-mocked tests, and leftover "misunderstanding-artifact"
  tests; separately surfaces missing money edge cases (exact balance, limit
  equality, idempotent replay, concurrent postings, Istanbul day boundaries)
  on branches the same diff introduces. Advisory and non-blocking. Triggers:
  "test review", "review the tests", "are these tests redundant", "test
  quality review", "trim redundant tests", "/test-review".
user-invocable: true
argument-hint: "[pr-number | branch | path]"
---

# Test Review Skill

Reviewer for the **tests** a change adds or rewrites. It answers one question
per test cluster: **does this test earn its keep, or is it noise the next
reader and editor will have to wade through?** It looks only at test files;
production code is read only to understand what the tests drive.

The motivating problem: agents generate tests by reflex. Diffs end up half test
code, reviewers burn attention on dry generated tests and miss real bugs, and
redundant tests pile up that nobody asked for. The job is to separate tests
that document behavior and pin contracts from boilerplate that inflates the
diff, and, in the other direction, to catch a change that introduces a real
branch or boundary (in a money system, usually a balance, limit, key or time
boundary) and tests only the happy path.

The check catalog lives in `references/checklist.md`. The project's test
conventions, the "distinct code path" model, worked examples and the
**do-not-flag** list live in `references/patterns.md`. Read both in full before
reviewing.

**Posture: advisory, non-blocking.** This reviewer never emits a blocking
verdict and never demands deletion. It points at tests that look redundant and
at branches that look under-tested, cites *why*, and leaves the call to the
author. A noisy test reviewer is exactly the problem it was built to fix: hold
a high bar.

## Out of scope

- **Whether tests pass or assert the intended behavior.** That is the build
  and the feature reviewer. You assess test *value and shape*, not green/red.
- **Pre-existing tests the diff does not touch.** Diff-scoped, except in
  audit mode (below).
- **Demanding more tests in general.** The only "add a test" findings allowed
  are concrete edge-case gaps on a branch *this diff introduces* (checklist
  E1/E2). Never a generic "coverage is low."
- **Style and naming nits on otherwise valuable tests.**
- **README test table drift.** `README.md` ("Tests") lists what each test class
  verifies; keeping it in sync is a docs concern, not a test-quality finding.

When a diff adds no test code (or only trivial test churn), output the short
"no test-quality concerns" summary and stop.

## Argument parsing

Arguments: `$ARGUMENTS`, a review target. The repo is
`<repo-root>`, default branch `main`, remote
`origin` on GitHub.

- `<integer>`: GitHub PR number. `gh pr diff <n>` +
  `gh pr view <n> --json title,body,baseRefName,headRefName,files`.
- `<branch-name>`: `git diff main...<branch>` (or the real base from
  `gh pr view <branch> --json baseRefName --jq .baseRefName` when it resolves a
  PR).
- filesystem path: `git diff -- <path>` and `git status --short -- <path>`.
- empty: the working tree's staged + unstaged + untracked changes.
- **Audit mode**: the caller names test paths, a module, or "the whole
  suite" on a clean tree. Treat every test in scope as added and every
  production branch it drives as introduced; the relevance gate (step 3) and
  the "pre-existing" exclusions do not apply. E1/E2 fire on any production
  branch with zero coverage and a named input. Read every test file in scope
  in full, and grep `backend/src/test` before claiming a gap.

## Review procedure

1. Read `references/checklist.md` and `references/patterns.md` in full.
2. Resolve the target. Build a packet: the full diff restricted to test files,
   the PR title/body if any, and the changed test-file list. Test files are:
   - Backend unit (surefire, `./mvnw test`):
     `backend/src/test/java/**/*Test.java` not ending in `IntegrationTest`,
     including the ArchUnit `architecture/ModuleBoundaryTest.java`.
   - Backend integration (failsafe, `./mvnw verify`):
     `backend/src/test/java/**/*IntegrationTest.java`. They extend
     `support/IntegrationTest` (real PostgreSQL 17 via Testcontainers).
   - Frontend (Vitest): `frontend/src/**/*.test.ts`, `*.test.tsx`.
   - **Excluded as review targets:** `support/IntegrationTest.java`,
     `support/TestData.java`, `support/MutableClock.java`,
     `support/TestClockConfiguration.java`, `TestcontainersConfiguration.java`,
     `TestFinanceApplication.java`. They hold no assertions, but when the diff
     changes them, read them: a `TestData` or clock change alters what every
     integration test means. `support/DatabaseSafeguardsIntegrationTest.java`
     is a real test class and IS a review target.
3. **Relevance gate (MANDATORY).** If the diff adds no test code, or only
   trivially churns tests (a rename, an import fix, a cosmetic assertion tweak,
   a refactor that keeps the same set of tests), emit the short "no concerns"
   summary and stop. *Exception:* small assertion **additions that pin new
   behavior the same diff introduces** are in scope even when tiny; a few
   one-line `assertThat` additions across files can be the feature's contract
   surface. A diff that regenerates `docs/openapi.json` alongside a real API
   change is a contract update, not churn.
4. **Read the tests against the feature.** For every test cluster the diff adds
   or rewrites, understand *which code path it drives*. Read the code under
   test (controller, service, `PostingRules`, repository query, Flyway
   migration, TS helper), not just the test file. Redundancy and coverage are
   claims about the target's branch structure. Use `patterns.md §1`.
5. Walk `checklist.md` against the added or changed tests. For each finding:
   - One-line summary, `file:line` anchor (the test method, or the cluster's
     first line)
   - Category + severity (scale below) and confidence (HIGH / MEDIUM)
   - The *reason*: name the duplicated code path, or the specific uncovered
     branch and input. Vague findings are not findings.
   - A concrete, minimal suggestion (fold these N into one
     `@ParameterizedTest`; assert the error `code()` instead of any exception;
     add a case at the limit and one cent above it).
6. When a claim depends on runtime behavior you are unsure of, you may run the
   narrowest check (commands in `patterns.md §3`). Unit tests take seconds;
   one integration class takes about a minute and needs Docker. Never edit
   tests or production code: this skill only reports.
7. For diffs touching many test files or more than 400 added test lines,
   you may delegate the read to a single Explore subagent with the test diff,
   the code under test, the checklist and `patterns.md`. Without a subagent
   tool, read inline and then do a second, skeptical pass of every candidate
   against `patterns.md §4` before reporting. Do not fan out into parallel
   agents; this is a focused quality pass, not adversarial review.
8. **Output (terminal only):**
   - Verdict (advisory, never blocking): `clean` | `minor redundancy` |
     `coverage gap`
   - One-line summary (e.g. "added 14 tests; 5 drive the same deposit path,
     limit equality on the new daily cap untested")
   - Findings table sorted by severity then confidence; redundancy findings
     (R/T) above coverage findings (E)
   - Closing note: the single highest-value change (the one consolidation or
     the one missing case that matters most)
   - These four elements are the closed set. Do not add a non-actionable
     section; the reasoning that led you not to flag something stays internal.

   Drop LOW-confidence findings unless that is all there is. Keep
   high-confidence LOW-severity findings; those are the quick wins.

   Never post to GitHub. Present the review in the terminal. If the invoking
   prompt defines its own output schema or channel, follow it for the channel
   and this skill for the checks and the bar: map HIGH to major and
   MEDIUM/LOW to minor (there is no blocking tier), label each finding's title
   with its row type and check (`[Call-out, E2 HIGH]`, `[R1 LOW]`), and keep
   the caps.

## Severity scale (advisory, there is no BLOCKING tier)

Severity means "how much noise / how big a coverage hole," never "must fix."

- **HIGH** = 5: a cluster of clearly redundant tests driving one
  already-tested code path (the "30 where 3 would do" case), OR a concrete,
  meaningful branch the diff introduces with zero coverage (E1/E2 with a named
  branch). In this system that includes any untested guard whose failure would
  move money wrongly or expose another customer's data. Worth calling out
  individually.
- **MEDIUM** = 3: status-only endpoint tests; over-mocked tests that no longer
  exercise real logic; a suspected misunderstanding-artifact test; a
  thin-coverage hint that is real but not load-bearing. "Worth a closer look."
- **LOW** = 1: a single duplicated assertion, a tautological test, a dry name
  on an otherwise fine test. Summary only, briefly.

Both caps apply inside the findings table. Mark a row as a **call-out** only
for HIGH severity at 95% or higher confidence, at most 5 per run. Every other
row is a **closer look** row, at most 6 per run. When in doubt, use a closer
look row or leave the item for the one-line summary.
