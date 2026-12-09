# Phase 1: Context Scouts + Verification Brief

Goal: understand what is worth proving before touching the browser. The output is a compact **Verification Brief**, not a rigid test plan or report file.

## Mindset

The scouts gather context; the main agent synthesizes. Do not paste scout cards together. Resolve disagreement, name uncertainty, and pick 1 to 3 cases that would actually increase confidence.

The central questions:

1. **What behavior changed?**
2. **Which user workflow is at risk?**
3. **What must remain invariant?** (Here usually: money moves at most once, the ledger balances, a customer sees only their own data.)
4. **What persona/data state makes the behavior reachable?**
5. **What evidence would actually prove it works?**

## Phase 1A: Quick Diff Triage

Read just enough to classify the change (all from the repo root):

- `git status --short`
- `git merge-base <base> HEAD` (base defaults to `origin/main`)
- `git diff --stat <base>...HEAD`
- `git diff <base>...HEAD` if small; otherwise read the changed files directly.
- `git diff --cached` for staged changes, `git diff` for unstaged tracked changes.
- **Intent, every run.** `gh pr view --json title,body,number,headRefName 2>/dev/null` if a PR exists for the branch; otherwise `git log <base>..HEAD --format=%B`. On `main` with only dirty changes there is usually no written intent; say so and keep going on the diff.

Dirty worktree rule:

- Staged and unstaged changes are part of the verification target, not background noise.
- If `git status --short` shows dirty files, name them in the brief and include their diffs in the classification.
- If dirty files exist but you cannot inspect them fully, mark the affected cases PARTIAL up front.
- Untracked files that are clearly local artifacts (`.claude/`, `.idea/`, `backend/target/`, `frontend/dist/`) may be listed as excluded; untracked source/config/test files must be inspected or the run is PARTIAL.

Classify:

- **Tiny**: docs/tests/style/copy-only, no product behavior. Usually no scouts. (A copy-only change in one locale still needs the other two locales checked: pattern K.)
- **Small app change**: one visible surface, straightforward route. Product + UI/Data scouts.
- **Normal app change**: user-facing behavior, or backend behavior with UI impact. Product + UI/Data + Adversarial scouts.
- **Risky/deep**: anything in `transaction/` (posting, idempotency, locking, sweeper), `account/` balance or status rules, `security/` (JWT, `AccessPolicy`, roles), `report/` SQL or day boundaries, `reconciliation/`, Flyway migrations, `common/error` (problem+json shape), `nginx.conf`, `docker-compose.yml`. Product + UI/Data + Adversarial + Code/Regression scouts.

## Phase 1B: Spawn Scouts

Run scouts in parallel when applicable. Each scout is read-only and produces one compact card. Without a subagent tool, work through the same cards yourself before writing the brief and list them as "Scouts: <names> (inline)".

| Scout | Prompt | Default use |
|---|---|---|
| Product | `prompts/scouts/product.md` | Almost every app change |
| UI/Data | `prompts/scouts/ui-data.md` | Almost every user-facing change |
| Adversarial | `prompts/scouts/adversarial.md` | Nontrivial diffs |
| Code/Regression | `prompts/scouts/code-regression.md` | Risky/deep/backend diffs |

Tell scouts:

- Do not edit files. Do not run the browser. Do not call the API.
- Spend tokens reading relevant code/docs, but output a tight card.
- Prefer exact route/persona/data/evidence over broad commentary.
- Give them the absolute repo path and the base ref.

Do meaningful local reading while scouts run.

## What The Main Agent Reads

1. **The diff and changed code.** The current implementation is the floor of correct behavior.
2. **`references/bug-patterns.md`**: scan the table; open only matching entries.
3. **`docs/MIMARI.md` / `docs/API.md` English sections** for the touched area (status codes, ownership rules, invariants).

## Always-On Bug Pattern Checks

Apply these even when scouts miss them (letters refer to `references/bug-patterns.md`):

- **Pattern A (stale stack)**: every run. Phase 2 step 1 decides whether the images contain the diff.
- **Pattern C (ownership/role)**: diff touched a controller, `AccessPolicy`, `AccountAccess`, `SecurityConfig` or a query that takes an id: include a non-owner customer case expecting 403 `FORBIDDEN`.
- **Pattern E (ledger invariants)**: diff touched anything that moves money or reads balances: plan the reconciliation check and the per-transaction ledger query.
- **Pattern F (migrations)**: diff added or edited `backend/src/main/resources/db/migration/V*.sql`: plan the Flyway history check and backend startup check before Execute.
- **Pattern I (Istanbul day boundary)**: diff touched dates, `BusinessCalendar`, report SQL, history `from`/`to`: plan evidence on a boundary, or state the deferral to `ReportIntegrationTest`/`BusinessCalendarTest` if the clock cannot be placed there locally.

Diff-triggered checks:

- Renamed/removed endpoint or JSON field: stale frontend case (pattern B) and `docs/openapi.json` drift.
- Posting, idempotency, locking or sweeper changes: adversarial replay/race case (patterns D, G).
- Amount parsing/formatting or locale files: drive in a second language (patterns J, K).
- Repository/query changes on list pages: perf concern (pattern L).

## Synthesizing scout cards (not adopting them)

Scout cards are **hypotheses with evidence**, not verdicts. Two anti-patterns:

- **"Correct" deference.** If a scout writes "Correct" or "Matches expectation" on an outcome where the user is *denied* something they'd reasonably expect to be allowed (or the reverse), do not skip the case. Re-frame it as a product question in the brief: *is this the desired customer behavior, or a UX bug?* (Example shape: "a customer whose account is PASSIVE sees all three action buttons disabled with no explanation: matches code." Code intent is not customer expectation.)
- **Scout coverage gaps.** If you classified the diff as risky/deep but skipped the Code/Regression scout, justify the skip in the brief or rerun it.

When a scout names a case as "worth confirming," it must either appear in "Cases to drive" or be dismissed in the brief with a one-sentence reason. Silent omission is the failure mode.

## Persona Guidance

There is no persona resolver; there are three seeded users (from `scripts/demo-data.sh`) plus whatever the resolver creates.

| Persona | Role | Lands on | Demo data |
|---|---|---|---|
| `admin` / `admin12345` | ADMIN | `/musteriler` | Sees every customer, `/islemler`, `/mutabakat`, `/denetim`, org-wide reports; can set account status. |
| `ayse` / `ayse12345` | CUSTOMER | `/hesaplar` | Three accounts: TRY "Vadesiz" (main), TRY "Birikim" (savings), USD "Dolar". Good for own-account transfers and `CURRENCY_MISMATCH`. |
| `mehmet` / `mehmet12345` | CUSTOMER | `/hesaplar` | One TRY account "Maaş hesabı", including a seeded FAILED `INSUFFICIENT_FUNDS` withdrawal. The natural non-owner for ayse's resources and vice versa. |

- Admin-only behavior: `admin`, plus a customer case proving the gate (an admin route sends a customer to `/`, which lands on `/hesaplar`; the API returns 403).
- Ownership boundary: one customer acting on the other's account/transaction/report id. Expected: 403 `FORBIDDEN`, never 200, 404 leaking existence, or 500.
- A state no persona has (customer without accounts, PASSIVE account, an account at a balance edge): the resolver creates it through the API.
- Never hardcode ids or account numbers in the brief; they depend on the volume's history. Resolve them at execute time (`/customers/me`, `/customers/{id}/accounts`).

## Verification Brief Output

Print this to chat. Do not persist it. Do not ask for approval before moving to Execute.

```md
Verification Brief: <one-line behavior summary>
Branch: <branch>  Base: <ref>  Risk: tiny | small | normal | risky  Scouts: <which ran>
Diff basis: branch=<included|none> staged=<included|none> unstaged=<included|none> untracked=<included|excluded|none>
Stated intent: <"aligned" | "diverged: <why>" | "none provided">

Behavior changed:
Workflows at risk:
Must remain invariant:
Persona/data needed:
Target state space: <when the gate or rule depends on the TARGET object's attributes (account status ACTIVE/PASSIVE, currency same/different, balance below/equal/above amount, amount below/equal/above the limit, transaction PENDING/SUCCESS/FAILED, own/other customer), list the dimensions and boundary picks. Omit only if the gate is purely actor-based.>
Language: <tr|en|es, and why; a second language if patterns J/K apply>
Local feasibility: <local | partial-local | integration-test-only (why)>
Past bug pattern:
Evidence that would prove it:

Cases to drive:
1. [Golden] <persona> on <route>: <action> -> expect <observable>
2. [Adversarial] <persona> on <route>: <action> -> expect <observable>
3. [Boundary] <persona> on <route>: <verify note>

Cleanup: snapshot pre-<run_id> only if mutating; default leaves state for follow-up.
```

Rules:

- Keep 1 to 3 cases. If no meaningful adversarial edge exists, skip it.
- Each case needs a persona, route, action, and falsifiable observable.
- **At least one case must exercise the primary observable BEHAVIOR, not just its configuration surface.** Drive the outcome the change exists to produce: the transfer is rejected and the balance is untouched, the PASSIVE account actually refuses money, the report actually counts the new row. A backend integration test MAY support it but does NOT replace driving it in the UI. Only a `no-stable-UI-hook` verdict, or behavior that cannot be reached against the local stack at all (for example a clock-dependent boundary or a lock held mid-posting), justifies a stated deferral to the named integration test. "It's covered by a test" is not a skip reason when the behavior is locally reachable.
- **Enumerate the target-state boundary when the rule depends on the target.** Fill `Target state space:` and pick at least the extremes. Posting rules are boundary-heavy: an amount equal to the balance and an amount equal to `MAX_TRANSACTION_AMOUNT` (`1000000.00`) must be accepted; one minor unit more must be rejected.
- **Acknowledge stated intent.** "aligned", "diverged: <reason>", or "none provided".
- Dirty source/config/test changes must be included or explicitly excluded. If exclusion could affect behavior, the verdict must be PARTIAL.
- **Do not mark a case infeasible just because demo data lacks the state.** Phase 2 has the data-blocker-resolver. Mark `integration-test-only` only for states the running stack cannot honestly produce.

## Phase Exit

- Verification Brief printed to chat.
- At least one locally drivable case exists, or the run stops with the integration tests to run and why.
- Move to Phase 2 immediately unless the user interrupts.
