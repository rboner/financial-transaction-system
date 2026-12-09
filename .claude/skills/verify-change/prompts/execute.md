# Phase 2: Execute

Goal: make sure the running stack contains the diff, drive each Verification Brief case through Playwright MCP using the live ARIA tree, and collect backend evidence only where needed. Do NOT assert yet; Phase 3 does that.

All commands run from the repo root: prefix each Bash call with `cd <repo-root> &&` (cwd and shell variables do not persist between calls).

## Mindset

You are a customer at a bank's web app. Click, observe, move on. The browser is headless; the ARIA tree is your eyes. Backend logs and SQL are for ambiguity and for proving money state, not for every click.

Most cases are 4 to 6 calls: navigate, snapshot, click, snapshot, glance at network. Money-moving cases add one SQL read.

## Driver

**Playwright MCP only**: tool names `mcp__playwright__browser_*`, configured with `--headless --isolated` so each session starts with empty storage. Do NOT use `mcp__plugin_playwright_playwright__browser_*` (a separate global plugin that opens a visible Chromium), the built-in browser pane, Claude in Chrome, `open`, or the user's browser. If a visible window opens, close it, discard its observations, and switch. If headless Playwright MCP is unavailable, mark browser execution PARTIAL rather than falling back to headed browsing.

## Selecting Elements And Reading Dense Pages

The ARIA tree from `browser_snapshot` is the source of truth. Re-snapshot before each interaction on dynamic pages (refs invalidate on re-render).

Preference order:

1. `browser_snapshot` → `browser_click` with the snapshot ref (role + accessible name in the language you set).
2. Language-independent hooks: route paths, the endonym language buttons (`Türkçe`, `English`, `Español`), seeded values (account numbers, reference numbers, amounts).
3. Visible text in the set language, for stable copy only (check the key in `frontend/src/i18n/locales/<lang>/`).
4. CSS class: last resort; record the brittleness.

If no stable hook is reachable, mark the case `couldnt_drive` with a "needs accessible name" finding (file:line). Continue to the next case.

### Dense Page Discipline

The admin pages (`/islemler`, `/denetim`, `/musteriler/:id`) and the reports page (`/raporlar`, MUI X charts) produce large trees.

- One full `browser_snapshot` to orient.
- If the target area is dense (roughly >500 nodes, long tables, chart SVGs), switch to focused reads with `browser_evaluate` (DOM reads: a table's rows, an alert's text, a dialog's content).
- Still click through ARIA refs when the control has a stable accessible name. Focused reads are for observation, not a replacement for customer-shaped driving.

### UI control quirks (see `references/bug-patterns.md`, Pattern M)

- **Text fields** (MUI `TextField`): use `browser_type` or `browser_fill_form` on the textbox ref so React's `onChange` fires. Setting `.value` from JS does not update React state and submits stale input.
- **Amount field** (`MovementDialog`): typed in the active language's format. English `1,250.50`; Turkish and Spanish `1.250,50`. A value typed in the wrong format is a test error, not a product bug, unless the diff touched `frontend/src/lib/amount.ts`.
- **Selects** in `TransactionFilters` (MUI select `TextField`): click the `combobox`, then the `option` in the `listbox`. Re-snapshot between the two.
- **Date filters** (`DateFilter`, MUI X `DatePicker`): the field is split into sections (day/month/year spinbuttons). Click the field group and type the digits in the active locale's order, or use the calendar button and pick the day. Read back the visible value before trusting the filter. Only a cleared field or a complete valid date sends a request; a half-typed year or a date outside `minDate`/`maxDate` shows an error outline and sends nothing.
- **Toggle groups** (language, appearance): state is `[pressed]` in the snapshot, not `[checked]`.
- **Movement dialog** has two states: the form, then a success view with the reference number and an OK button. The dialog closing is not evidence; the success alert plus the 201 plus the state read is. After a recorded FAILED result the form stays open with the reference number, editable fields and an enabled submit; the next send is a new transaction with a new key.
- **Forms with server validation** (create customer, profile) use `noValidate`, so an invalid email reaches the API and comes back as a localized field message; a browser-native English bubble is a finding.
- **Transaction drawer** is one dialog named by `drawer.title`; **audit log** `details` render translated (`Active → Inactive`), unknown formats as stored.
- **Account status** (`AccountDetailPage`, admin): a single Button whose label flips between deactivate and activate. Confirm the badge and a follow-up GET, not just the button label.

Do not skip this checklist because a case "looks simple." The most common false PASS (dialog closed + 2xx = "PASS" on stale input) lives in simple-looking cases.

## Steps

### 1. Make sure the stack runs the diff (Pattern A)

```bash
docker compose ps --format '{{.Service}} {{.Status}} {{.Ports}}'
```

The stack is expected up: UI `http://localhost:3000`, API `http://localhost:8080`, management `http://127.0.0.1:8081`. Use the ports `docker compose ps` actually shows.

Freshness check: an image is stale when any file in its directory (tracked, staged, modified or untracked) was written after the image was built, or a tracked file was deleted. File mtimes also move on checkout, so a branch switch after the last build counts as stale, which is the safe direction.

```bash
img_epoch() { local c; c=$(docker inspect --format '{{.Created}}' "$(docker compose images -q "$1")"); date -j -u -f '%Y-%m-%dT%H:%M:%S' "${c%%.*}" +%s; }
for s in backend frontend; do
  img=$(img_epoch $s)
  newest=$(git ls-files -c -o --exclude-standard -- "$s" | grep -v -e '/target/' -e '/dist/' -e '/node_modules/' | xargs -I{} stat -f %m {} 2>/dev/null | sort -n | tail -1)
  deleted=$(git diff --name-only --diff-filter=D HEAD -- "$s" | wc -l | tr -d ' ')
  echo "$s image=$img newest_file=$newest deleted=$deleted"
done
```

Rebuild when `newest_file` is greater than that service's `image`, when `deleted` is not 0, when a service is missing or unhealthy, or when `docker-compose.yml` changed:

```bash
docker compose up -d --build --wait
```

- `--wait` returns once the backend readiness probe (which includes the database) passes. The Postgres volume survives a rebuild; demo data stays.
- Confirm readiness independently: `curl -fsS http://127.0.0.1:8081/actuator/health/readiness`.
- On failure, surface `docker compose logs backend --no-log-prefix --tail 80` verbatim and ABORT. A Flyway validation or checksum error after a migration edit is a Pattern F finding to report, not something to work around.
- For a frontend-only change you can additionally confirm the served bundle has it: `curl -s http://localhost:3000/ | grep -o 'assets/index-[^"]*\.js'`, then grep that asset for a new string or key from the diff.

If the database is empty (fresh volume: no `ayse` user), run `scripts/demo-data.sh` once. Never rerun it on a seeded volume: it is not idempotent and aborts on the first 409.

### 2. Snapshot the database (when a case changes existing state)

```bash
D="$(git rev-parse --git-dir)/verify-change/snapshots" && mkdir -p "$D"
docker compose exec -T postgres pg_dump -U finance -d finance -Fc > "$D/pre-<run_id>.dump"
```

`git rev-parse --git-dir` keeps run artifacts out of the working tree and out of commits, also in a git worktree (where `.git` is a file). Print the absolute path in the verdict.

Read-only cases skip this, and so may runs whose only writes are new movements through the app (state "no snapshot" in the verdict). The ledger, transactions and audit log are append-only (triggers in `V2__protect_financial_history.sql` and `V4__create_audit_log.sql`), so most mutations are additive; the snapshot is for a full restore on demand.

### 3. Drive each case

#### When a case hits a missing-precondition wall

If a case needs state the demo data doesn't have (a PASSIVE account, a customer with no accounts, an EUR account, a balance exactly equal to the amount, a transaction near the limit), or you hit the wall mid-case (the button is disabled, the account isn't listed), the **first move** is to dispatch the **data-blocker-resolver** subagent (`prompts/data-blocker-resolver.md`) with a one-line description of the blocker. It returns `mode: executed`, `mode: recipe`, or `mode: infeasible` (state cannot be produced against the running stack; defer to the named integration test).

**The resolver is not a fallback; it is the first move.** Do NOT silently substitute a curl or in-page `fetch` for a UI click the brief named. Direct-API substitution is acceptable ONLY after the resolver returned `infeasible`, or when the brief's case is explicitly "API-only" (for example an ownership probe on an id the UI never links to). Otherwise the case is PARTIAL (drift rule below).

If the resolver will mutate state and `pre-<run_id>` doesn't exist yet, take it first.

#### Brief↔Execute drift: auto-PARTIAL when the action was substituted

If the brief's action was a UI action ("open the transfer dialog and send", "click deactivate", "filter by FAILED") and you ended up driving it via curl or `fetch(...)`, the case is **PARTIAL by default**, even if all three mutation layers pass. A successful API call does not prove the button is enabled, the dialog validates, the amount parses in this language, or the result renders.

Two ways out:
1. Resolve the data blocker so the real UI element is reachable, then click it. The case can then be PASS.
2. Record the substitution in the verdict line as `[API: PASS, UI: unverified]` with a "needs UI drive" finding.

Not acceptable: drive the API, declare PASS, mention the UI gap only as a side note.

#### a. Sign in as the persona

The JWT lives in `sessionStorage['hesap-defteri.token']` (`frontend/src/api/client.ts`). It survives navigation and reload in the same tab; a new tab has none. Two ways in:

1. **Sign-in form (default for a persona's first case, and always when the diff touches `LoginPage`, `AuthContext` or `security/`).** `browser_navigate` to `http://localhost:3000/`, `browser_snapshot`, click the `English` button (or the brief's language), fill the username and password textboxes, submit, and wait for the landing route (`/musteriler` for admin, `/hesaplar` for customers).
2. **In-page sign-in (switching personas, later cases).** Keeps the token out of the transcript:
   ```js
   async () => {
     sessionStorage.clear();
     const r = await fetch('/api/v1/auth/login', { method: 'POST', headers: { 'Content-Type': 'application/json' },
       body: JSON.stringify({ username: '<persona>', password: '<persona-password>' }) });
     const body = await r.json();
     if (r.ok) sessionStorage.setItem('hesap-defteri.token', body.accessToken);
     return { status: r.status, role: body.user?.role ?? body.code };
   }
   ```
   via `browser_evaluate`, then `browser_navigate` to the target route.

nginx allows 10 sign-ins per minute per IP (burst 5) on `/api/v1/auth/login`. A 429 `TOO_MANY_REQUESTS` from too many persona switches is a test artifact: wait 60 seconds and continue. It is a finding only if the diff touched `frontend/nginx.conf`.

The language choice persists in `localStorage` (`hesap-defteri.language`), so set it once per browser session; `sessionStorage.clear()` keeps it.

#### b. Sanity-check the proxy and log correlation once per run (optional)

Before trusting the UI, prove the browser at `:3000` reaches this compose backend and that you can find its log lines. From the signed-in page, `browser_evaluate`:

```js
async () => {
  const r = await fetch('/api/v1/transactions/00000000-0000-0000-0000-000000000000', {
    headers: { Authorization: `Bearer ${sessionStorage.getItem('hesap-defteri.token')}` } });
  const body = await r.json();
  return { status: r.status, code: body.code, requestId: body.requestId, header: r.headers.get('X-Request-Id') };
}
```

Expect 404 `TRANSACTION_NOT_FOUND` with `requestId` equal to the header. Then:

```bash
docker compose logs backend --no-log-prefix --since 10m | grep '<requestId>'
```

must show a `Request rejected with TRANSACTION_NOT_FOUND` line. If the fetch works but no log line appears, the UI is talking to a different backend or logs are not JSON (`LOG_FORMAT`); ABORT the browser run and surface it. Re-run only after a rebuild or a new browser context.

If you skip this step or cannot read the logs, correlate through the database instead: match the reference number the UI shows to its `transactions` row, and the response `X-Request-Id` of a customer or account change to its `audit_log.request_id`. Say which method you used.

Correlation rule for the rest of the run: nginx overwrites any client `X-Request-Id` with its own (`frontend/proxy_api.inc`), so for browser traffic read the `X-Request-Id` response header from `browser_network_request` and grep the logs for it. For direct curls to `:8080`, send `-H 'X-Request-Id: <run_id>-<n>'` yourself (8 to 64 of `[A-Za-z0-9-]`).

#### c. Drive the case as a customer

1. **Navigate.** `browser_navigate` to `http://localhost:3000<route>`.
2. **Observe.** `browser_snapshot`. On dense pages, orient once, then use focused reads.
3. **Act.** One click / type / select, using the selector order. Re-snapshot first if the page re-rendered.
4. **Re-observe.** `browser_snapshot` (or a focused `browser_evaluate` read for dense tables and dialogs).
5. **Glance at signals.**
   - `browser_network_requests`: no unexpected 5xx; no 404 `NOT_FOUND` on an endpoint the diff renamed (pattern B); a forbidden access returns 403 `FORBIDDEN`, not 500 or 200 (pattern C/H).
   - `browser_console_messages`: JS errors, React key warnings on changed lists, i18next missing-key warnings (pattern K).
   - The page itself: a raw i18n key (`movement.action.transfer`) or an untranslated code (`INSUFFICIENT_FUNDS`) in the ARIA tree is a finding.

5a. **Mutation evidence (mandatory three layers for write cases).** For any POST / PUT / PATCH, ALL three are required:

   1. **Verb fired.** `browser_network_requests` shows the expected method and path. For money: `POST /api/v1/transactions/{deposits|withdrawals|transfers}` carrying an `Idempotency-Key` (check with `browser_network_request` on that entry).
   2. **Expected status.** Success: 201 (replay with the same key: 200 + `Idempotent-Replayed: true`). Expected rejection: the brief's problem+json `code` and status (422 `INSUFFICIENT_FUNDS`, `ACCOUNT_INACTIVE`, `CURRENCY_MISMATCH`, `AMOUNT_LIMIT_EXCEEDED`, `IDEMPOTENCY_KEY_REUSED`, `SAME_ACCOUNT`; 503 `LOCK_TIMEOUT`). A 2xx where a rejection was expected, or the reverse, is a FAIL.
   3. **State actually changed (or provably didn't).**
      - **Money movement**: read the transaction by the reference number the UI showed (or from the response body), read-only:
        ```bash
        docker compose exec -T postgres psql -U finance -d finance -c "
        SELECT t.reference_no, t.type, t.status, t.failure_code, t.amount, count(l.id) AS entries, coalesce(sum(l.amount),0) AS entry_sum
        FROM transactions t LEFT JOIN ledger_entries l ON l.transaction_id = t.id
        WHERE t.reference_no = '<TRX...>' GROUP BY t.id;"
        ```
        SUCCESS needs `entries = 2`, `entry_sum = 0.00`; FAILED needs `entries = 0` and a `failure_code`; `SAME_ACCOUNT` creates no row at all. Then compare the touched accounts' balances before and after (GET `/api/v1/accounts/{id}` or the account page) and check that each equals its ledger sum:
        ```bash
        docker compose exec -T postgres psql -U finance -d finance -c "
        SELECT a.account_number, a.balance, coalesce(sum(l.amount),0) AS ledger_sum
        FROM accounts a LEFT JOIN ledger_entries l ON l.account_id = a.id
        WHERE a.account_number IN ('<n1>','<n2>') GROUP BY a.id;"
        ```
      - **Customer/account changes** (profile update, account opening, status change): a follow-up GET shows the new value, AND an `audit_log` row exists whose `request_id` equals the mutation's `X-Request-Id` (`SELECT action, subject_type, subject_id, details FROM audit_log WHERE request_id = '<id>';`). If the response headers are not visible in the network tool, fall back to the newest row for the subject (`... WHERE subject_id = '<account number or customer id>' ORDER BY id DESC LIMIT 1`) and check its `occurred_at` is from this action. Setting the same status again must NOT add a row.

   Why all three: a 2xx can be a noop (stale React state submits the old value), and a success alert can render from a replayed response. A post-action read is the only reliable signal. JSON keys in responses are camelCase (`referenceNo`, `failureCode`); the SQL columns are snake_case.

   Read-only cases skip this step.
6. **Decide.** If the ARIA tree shows the expected observable, the mutation layers passed, and no concerning network/console signals appeared, the case is provisionally PASS. Only if something is ambiguous, open the backend logs for the request's `requestId`.

**No screenshots** (see SKILL.md hard rules).

## Techniques for states one click cannot reach

- **Unknown outcome (5xx after the server processed the request).** With `mcp__playwright__browser_run_code_unsafe`, route the money POST so it reaches the server and the browser sees a 502: `await page.route('**/api/v1/transactions/deposits', async (route) => { await route.fetch(); await route.fulfill({ status: 502, body: '' }) })` (nginx defines no 502 body, so a bare 502 is what a real gateway error looks like). Submit, observe the locked form and "Try again", then `await page.unrouteAll()` and click it: expect 200 with `Idempotent-Replayed: true` and exactly one row. The same pattern on `/api/v1/auth/me` (503, or `route.abort()`) exercises session restore.
- **`LOCK_TIMEOUT`.** The resolver's held-lock recipe (`FOR NO KEY UPDATE`, never `FOR UPDATE`, which only delays the request), run in the background, then submit within the window.
- **A rule the UI blocks** (deposit on a PASSIVE account: the buttons are disabled). Prove the disabled state in the UI, then send the request with curl against `:8080` and label the case `[UI: blocked as expected, API: <result>]`.
- **Layout at a width.** `browser_resize` to 375x812 or 1280x800, then measure with `browser_evaluate` (`document.documentElement.scrollWidth`, and `scrollWidth > clientWidth` on labels and cells) rather than judging from a screenshot. A wide table scrolling inside its `TableContainer` is the intended layout. Restore 1280x800 afterwards.

## What to watch in real time

Tripwires; flag immediately:

- **5xx** = real failure. Capture the request, the problem+json body and the `requestId`; grep the backend log for the `Unexpected error` stack trace.
- **A 500 body that contains a stack trace, SQL, or a Java class name** = pattern H, high severity (the contract is `include-stacktrace: never`).
- **JS console errors** = SPA breakage.
- **404 `NOT_FOUND` on an `/api/v1/*` path the diff renamed** = pattern B.
- **403 expected, 404 / 200 / 500 received** on a cross-customer id = pattern C.
- **A money response whose amount is a JSON number** instead of a string = pattern E (contract).
- **Any request over 2 s** on a touched endpoint (from `curl -w '%{time_total}'` or network timings) = pattern L.
- **ARIA tree missing a field the diff added, or still showing one it removed.**

## When to open backend logs or SQL beyond step 5a

- A click shows nothing happened: did the request fire (`browser_network_requests`), and what did the backend log for its `requestId`?
- A 2xx returned wrong-shaped data: read the body via `browser_network_request`, compare with `docs/openapi.json`.
- A failure code in the UI looks wrong: the `MoneyMovementService` log line (`Transaction TRX... failed with <CODE>`) shows what the backend decided.

Otherwise: trust the live UI.

## Browser context discipline

At the END of Phase 2: remove any `page.route` handlers, sign out, restore the language and viewport you found, and call `mcp__playwright__browser_close`. If the browser is shared with other runs, attribute console and network errors only to requests made after your start time.

## Phase exit conditions

- All briefed in-scope cases driven (some may have provisional FAILs; Phase 3 makes the call).
- Every money-moving case has its SQL read; every customer/account mutation has its follow-up GET or audit row.
- No screenshot ceremony.

## On error

- **Stack won't come up:** surface the last 80 backend log lines, ABORT.
- **`browser_*` mid-case failure:** capture console + network, mark the case `execution_error`, continue.
- **Log grep finds nothing for a known `requestId`:** confirm `LOG_FORMAT` is `ecs` (`docker compose config | grep LOGGING_STRUCTURED`) and widen `--since`.
