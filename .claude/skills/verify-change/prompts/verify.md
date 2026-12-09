# Phase 3: Verify

Goal: render a verdict from what you actually observed in Phase 2. Default cleanup. Print a terse summary to chat. **No `AskUserQuestion`.** **No verifier subagent**: the agent that drove the cases summarizes them.

## No verifier subagent dispatch

The scouts already ran before Execute. Handing verification to a fresh process trades context for latency, not rigor. Render the verdict yourself and apply self-disproval (below).

## Steps

### 1. For each case, decide PASS / FAIL / PARTIAL / EXECUTION_ERROR

- **PASS**: the expected observable from the brief was seen in the post-action ARIA tree, AND no unexpected 4xx/5xx or JS errors appeared. For any mutation, ALL three layers from `prompts/execute.md` step 5a hold:
  - (i) the expected verb and path fired (`browser_network_requests`),
  - (ii) the status matched the brief: 201/200-replay for success, or the expected problem+json `code` for a rejection, AND
  - (iii) the post-state was read: for money, the transaction row by reference number (SUCCESS with 2 entries summing to 0.00, or FAILED with 0 entries and the failure code) plus balances equal to their ledger sums; for customer/account changes, a follow-up GET plus the matching `audit_log` row.

  A success alert, a closed dialog and a 2xx are each NECESSARY and together still NOT sufficient: a replayed or stale-state request can produce all three while nothing changed.
- **FAIL**: any oracle violation: missing observable, unexpected error, money moved when it should not have (or did not when it should), a ledger or reconciliation inconsistency, 403 expected but 200/404/500 received (pattern C), 404 on a renamed endpoint (pattern B), stack trace or internals in an error body (pattern H).
- **PARTIAL**: all briefed oracles passed but a global invariant flagged a perf concern; OR a `couldnt_drive` case; OR insufficient evidence on one oracle; OR dirty source/config/test changes were not inspected and included in the brief; OR the stack could not be confirmed fresh (pattern A); OR **brief↔execute drift**: the brief named a UI action and execute substituted curl or `fetch(...)` without first trying resolver-then-click. Tag that case `[API: PASS, UI: unverified]` with a "needs UI drive" finding.
  - **Behavior proven only by an integration test while locally reachable:** tag `[behavior: integration-only, UI: unverified]` with a "needs in-UI behavior drive" finding. An integration test (`./mvnw -q verify -Dit.test=<Name>IntegrationTest`) may support the case but does not replace it. Only `no-stable-UI-hook` or a state the running stack genuinely cannot produce (a clock placed on an Istanbul midnight, a lock held mid-posting, a crash between PENDING and posting) turns this into a stated deferral naming the covering test, never a silent PASS.
- **EXECUTION_ERROR**: Playwright bailed before reaching the action (stack down, sign-in failed, page never rendered).

### 2. Self-disprove every PASS and every FAIL

The load-bearing step. One sentence each.

- **For every PASS**: try to invalidate it. Did the request hit the changed code path, or route around the diff (for example the UI disabled the button so the new backend rule never ran)? Was the stack actually rebuilt from the diff? Could the observable be a stale TanStack Query render from before the action? Was the success a replay (`Idempotent-Replayed: true`) of an earlier attempt? If there is real doubt, downgrade to PARTIAL.
- **For every FAIL**: try to justify the observed behavior. Is it a test artifact (amount typed in the wrong locale format, nginx 429 from too many sign-ins, a balance changed by an earlier case in this run, demo data from a previous run)? Did you misread the documented contract in `docs/API.md`? If there is a real defense, downgrade severity or turn it into a question.

### 3. Apply global invariants (always)

These run regardless of the brief:

- **Reconciliation (pattern E):** after any mutating case, as admin: `GET /api/v1/admin/reconciliation` must return `"consistent": true`. Via curl against `:8080` with a fresh admin token, or drive `/mutabakat` in the UI. Inconsistent → high-severity FAIL for the run, citing the reported issue list.
- **Ownership (pattern C):** any cross-customer access that returned 200, 404 or 500 instead of 403 `FORBIDDEN` → high-severity FAIL.
- **Error contract (pattern H):** any 5xx whose body is not problem+json with `code` and `requestId`, or that contains a stack trace or SQL → high-severity FAIL. Check the backend log for `Unexpected error` on that `requestId`.
- **Stale frontend (pattern B):** any 404 `NOT_FOUND` on an `/api/v1/*` path the diff renamed → high-severity FAIL. If a controller or DTO changed, compare with `docs/openapi.json`; a mismatch the diff did not update is a finding (the contract test will fail).
- **Migrations (pattern F):** if the diff added or edited a Flyway file, `SELECT version, description, success FROM flyway_schema_history ORDER BY installed_rank;` must show it applied with `success = t`, and the backend must be healthy. An edited V1 to V4 that only "works" on a fresh volume → FAIL (checksum mismatch on any existing database).
- **Perf (pattern L):** a touched endpoint taking over 2 s on demo-sized data, or code that queries inside a per-row loop (repository call in a `map`/`for` over a page) → PARTIAL with a `Perf signals:` line.
- **Dirty-state mismatch:** staged/unstaged/untracked source/config/test changes not included in the brief → PARTIAL.

### 4. Render the verdict to chat

Terse, evidence-cited:

```
verify-change <run_id>: <PASS|FAIL|PARTIAL> (<n_pass> passed / <n_fail> failed / <n_partial> partial)
- Case 1 [<persona>] <route>: <one-line outcome>
- Case 2 [<persona>] <route>: <one-line outcome>
- Case 3 (if applicable)
Findings (FAIL/PARTIAL only): <pattern letter, file:line, ARIA observation OR requestId + log line OR SQL row>
Perf signals (only when pattern L trips on a touched endpoint): <endpoint> <time>s | <file:line of the per-row query>
Stack: <reused, images fresh | rebuilt at <time>>. Reconciliation: <consistent | inconsistent: ... | not needed (read-only run)>
Data changed: <reference numbers, accounts, status or profile changes; or "none">
Cleanup: state untouched. Snapshot: <absolute git-dir path>/verify-change/snapshots/pre-<run_id>.dump (restore: see step 7) | no snapshot (additive writes only). Stack left up.
```

**Coverage honesty**: the verdict cannot read a clean all-pass if the primary behavior was deferred to an integration test while locally reachable; that case counts PARTIAL and the summary carries a qualifier, e.g. `PASS (dialog and validation verified in UI; lock-timeout path integration-test-only)`. A behavior genuinely unreachable against the local stack is stated as a deferral naming the covering test, not hidden.

**Reporting tone**: terse, evidence-cited, no speculation. Every claim points at an ARIA observation, a network entry, a log line by `requestId`, a SQL row, a code path, or "insufficient evidence, recommend manual repro." No fix proposals unless the user asks.

### 5. Save a long-form report (FAIL or PARTIAL only)

PASS runs don't get a file. If the invoking prompt forbids files or defines its own output, put the same content there and skip the file. For FAIL or PARTIAL, write `"$(git rev-parse --git-dir)/verify-change/reports/<area>-<feature>-<run_id>.md"` (create the folder; inside the git dir so it is never committed) and print its absolute path:

```markdown
# Verification: <feature> (<branch>)
Run id: <run_id>  Date: <ISO date>  Verdict: FAIL | PARTIAL

## Verification Brief
<the brief printed before Execute>

## Per-case results
### Case 1: <persona> on <route>
Status: PASS / FAIL / PARTIAL
Language: <tr|en|es>
Action: <semantic description>
Pre-action observable: <ARIA snippet>
Post-action observable: <ARIA snippet>
Network: <method path status, X-Request-Id>
Console: <JS errors, if any>
Backend: <log lines by requestId, SQL rows>
Self-disprove: <one sentence>

## Global-invariant findings
<pattern letter + evidence + severity>

## Notes for human review
<anything surprising; questions; where evidence was thin>
```

`<area>` is the most-touched module (`transaction`, `account`, `report`, `security`, `frontend-accounts`, ...).

### 6. Redact before writing

- Never include a JWT, an `Authorization` header, `JWT_SECRET`, or a password other than the public demo ones.
- Refer to users by persona username. Demo customer names and emails come from `scripts/demo-data.sh` and are fictional; customers the resolver created get `Customer#<id>`.

### 7. Default cleanup: NO `AskUserQuestion`

After rendering the verdict:

- **Stack stays UP.** The user may want to look around.
- **Demo state untouched.** No auto-restore.
- **Snapshot persists** at `"$(git rev-parse --git-dir)/verify-change/snapshots/pre-<run_id>.dump"`.
- **Browser context closed** (done at the end of Phase 2).

Restore commands, for the user to run when they choose (print the relevant one in the verdict, do not run it):

- Back to the snapshot: `docker compose stop backend && docker compose exec -T postgres pg_restore -U finance -d finance --clean --if-exists --single-transaction < "$(git rev-parse --git-dir)/verify-change/snapshots/pre-<run_id>.dump" && docker compose start backend`
- Fresh demo data (wipes the volume): `docker compose down -v && docker compose up -d --build --wait && scripts/demo-data.sh`

## Phase exit

- Verdict printed to chat.
- Long-form report saved IFF FAIL or PARTIAL.
- Cleanup hint printed.
- Skill exits.
