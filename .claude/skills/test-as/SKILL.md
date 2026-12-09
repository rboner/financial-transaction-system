---
name: test-as
description: |
  Ad-hoc "log in as <persona> and try X" runner for the financial transaction system. Uses the running Docker
  Compose stack, signs in as a demo user (admin as ADMIN, ayse or mehmet as CUSTOMER) through the login form, and
  drives one headless Playwright MCP scenario, then reports what happened with a one-line verdict. Use when there is
  no diff to verify against and you just want a flow reproduced in the real UI.
  TRIGGERS: "/test-as", "test as admin", "test as ayse", "log in as <user> and try X", "show me X as a customer".
user-invocable: true
disable-model-invocation: false
---

# test-as

Lighter-weight cousin of `/verify-change`. No diff classification, no test-plan template, no oracles. Just: confirm the stack is up, become a persona, drive a headless browser through one scenario, summarize what happened.

The API is assumed at `http://localhost:8080`. If the stack was started with another `BACKEND_PORT`, use that port instead.

## When to use

- Reproduce a reported flow without a code change in flight (for example "the transfer dialog shows a raw error code").
- Smoke a feature that is already on `main` and see it work end to end through nginx, the backend and PostgreSQL.
- Onboarding: get familiar with the two roles (ADMIN, CUSTOMER), the three languages (tr, en, es) and the money movement dialogs.

## When NOT to use

- You have a diff and want pass/fail verification: use `/verify-change`.
- Concurrency, deadlocks, `PROCESSING_TIMEOUT`, idempotent replay under parallel requests or database safeguards: one browser cannot produce these. Use the integration tests (`ConcurrencyIntegrationTest`, `PendingTransactionSweeperIntegrationTest`, `DatabaseSafeguardsIntegrationTest`) via `cd backend && ./mvnw -q verify`, or parallel `curl` against `:8080`. A single `LOCK_TIMEOUT` and an "outcome unknown" 5xx can be staged; see step 5.
- Pure API contract questions: `ApiIntegrationTest`, `OpenApiContractIntegrationTest`, or Swagger UI at http://localhost:8080/swagger-ui.html.

## Flow

1. **Args**: `<persona-spec> "<scenario in plain English>"`. The persona-spec is one of:
   - `--user=<username>`: `admin`, `ayse` or `mehmet` (passwords are the public demo ones in README.md: `admin12345`, `ayse12345`, `mehmet12345`).
   - `--role=<ADMIN|CUSTOMER>`: `ADMIN` resolves to `admin`, `CUSTOMER` to `ayse`.
   - Optional `--lang=<tr|en|es>` (default `en`). ARIA names depend on it.

   One scenario per run. Examples:
   - `/test-as --user=ayse "send 250.00 from Vadesiz to mehmet's account and open the transaction details"`
   - `/test-as --role=ADMIN "deactivate mehmet's account, then try a deposit on it"`
   - `/test-as --user=mehmet --lang=es "withdraw more than the balance and read the error"`

2. **Confirm scope**: show the user, then continue without waiting:
   - Resolved persona: `curl -s http://localhost:8080/api/v1/auth/login -H 'Content-Type: application/json' -d '{"username":"<u>","password":"<p>"}'`, then `GET /api/v1/auth/me` with the token; print username and role only, never the token.
   - Pages the scenario likely touches, from `frontend/src/App.tsx`:
     - CUSTOMER: `/hesaplar` (My accounts), `/hesaplar/:accountId`, `/profil`, `/raporlar`.
     - ADMIN: `/musteriler` (Customers), `/musteriler/:customerId`, `/hesaplar/:accountId`, `/islemler` (All transactions), `/mutabakat` (Reconciliation), `/denetim` (Audit log), `/raporlar`.
     - A route the role may not use sends the user to `/`, which lands on the role's home (`/hesaplar` for a customer, `/musteriler` for an admin); an admin reaches an account through the customer detail page.
     - `SecurityConfig` gates only `/api/v1/admin/**`; other admin-only API routes (`GET /transactions`, `PATCH /accounts/{id}/status`, `POST /customers`) and ownership rely on service checks, so probe them with the customer's token when the scenario is about access.
   - Data the scenario needs (second currency account, passive account, enough balance). If it is missing, create it first through the UI or the API with the admin token against `:8080`, and say what you created.

3. **Check the env**: reuse the running stack.
   - `docker compose ps` in the project root and `curl -fsS http://127.0.0.1:8081/actuator/health/readiness`.
   - If it is down: `docker compose up -d --build` (the default 8080 would not match the URLs this skill uses).
   - Demo data is present when the ayse login above returns 200. Run `scripts/demo-data.sh` only on a fresh database; a second run aborts with 409 on the existing users.

4. **Sign in**: the JWT lives in `sessionStorage` (`hesap-defteri.token`), not a cookie, so sign in through the form like a user does.
   - Navigate to http://localhost:3000. If `--lang` differs from what the page shows, click the Language toggle (`Türkçe`, `English`, `Español`); the choice persists in `localStorage` (`hesap-defteri.language`).
   - Fill Username and Password, click "Sign in". Expect the role landing page: "My accounts" for CUSTOMER, "Customers" for ADMIN.
   - nginx limits `/api/v1/auth/login` to 10 requests a minute per IP (burst 5, so the 7th rapid attempt gets 429 `TOO_MANY_REQUESTS`). Do scripted curl logins against `:8080`, which bypasses nginx, and keep UI logins to one per run. After a run that hit the limit, wait 60 s so the next run can sign in.
   - Keep tokens out of the transcript: mint them inside the same command that uses them; if a scratch file is unavoidable, delete it before you finish.

5. **Drive headless Playwright**: execute the scenario step by step.
   - Selector preference: ARIA role + accessible name from `browser_snapshot` first, visible text last. The frontend has no `data-cy` or `data-testid` hooks; do not paper over a missing accessible name with a brittle CSS selector, surface it as a finding instead.
   - Account names ("Vadesiz", "Birikim", "Maaş hesabı") are data and stay Turkish whatever the UI language.
   - Money movement lives on the account detail page: "Deposit money", "Withdraw money", "Send money"; the dialog submits with "Deposit", "Withdraw" or "Send" and shows the reference number (`TRX<yyyyMMdd>-<seq>`).
   - After each significant step, `browser_snapshot` and report what changed: balances before and after, the reference number, the status badge (`SUCCESS`, `FAILED`, `PENDING`), field messages.
   - After a recorded FAILED result the dialog keeps the form open with the reference number and says the details can be changed and sent again; that send is a new transaction (new key, new reference number). While the outcome is unknown (network error or 5xx without a recorded transaction) the fields lock and the button reads "Try again", which resends the same key.
   - On an error, read `browser_network_requests` for the problem+json `code` and the `X-Request-Id` response header. Check `browser_console_messages` once at the end. The browser may be shared with earlier runs: attribute only errors from requests you made after your start time.
   - Re-snapshot before each interaction; refs go stale on every re-render.
   - A snapshot can print a link or card without its name. Before filing "needs accessible name", confirm with a role + name lookup (`browser_find`, or a `getByRole` locator); if it resolves, it is not a finding.
   - When the UI blocks the step (money buttons disabled on a PASSIVE account), record the disabled state, then send the request with curl against `:8080` and label that step `API` in the summary.
   - Staged states, from `/verify-change`'s `prompts/execute.md` (Techniques): an "outcome unknown" 502 via `page.route` with `mcp__playwright__browser_run_code_unsafe`, and `LOCK_TIMEOUT` by holding `SELECT ... FOR NO KEY UPDATE` with `pg_sleep` in psql (never `FOR UPDATE`).
   - Layout checks: `browser_resize` to 375x812 and 1280x800 and measure with `browser_evaluate` (`document.documentElement.scrollWidth`, `scrollWidth > clientWidth` on labels and cells). A wide table scrolling inside its `TableContainer` is the intended layout, not overflow. Take a screenshot only for visual claims (contrast, clipping) and give its absolute path: files land in the Playwright MCP output folder, which may sit outside this repo.

6. **Close and summarize**: remove any `page.route` handlers, sign out, restore the viewport (1280x800) and the language you found, leave one tab, close the browser, then print (or, if the invoking prompt defines its own output schema or forbids files, put the same content there):

   ```
   test-as <run_id> [<persona-spec>, <lang>]: <PASS|FAIL|PARTIAL|COULDN'T_DRIVE>
   Scenario: <one line>
   Steps: <numbered, what was done and what the page showed>
   Evidence: balances before/after, reference no., status, problem+json code + X-Request-Id on errors
   Oddities: <raw error codes, untranslated keys, console errors, 5xx, missing accessible names; or "none">
   Data changed: <created accounts, moved money, status changes; or "none">
   Cleanup: browser signed out, one tab, language and viewport restored; stack left running. Stop it with `docker compose down`.
   ```

   `run_id` is `test-as-<8-char-hex>` (`openssl rand -hex 4`). List every row you created in "Data changed"; later runs share the database.

7. **The verdict is about the scenario, not the system.** PASS means the flow ran as the user described it and the page behaved as a customer would expect; FAIL means the page did something wrong (cite what); PARTIAL means some steps ran; COULDN'T_DRIVE means a needed element had no stable accessible name or the data could not be prepared. This is exploration: report what you saw and leave deeper judgment to the user.

## Hard rules

- Local only. Refuse any target other than `localhost` or `127.0.0.1`.
- Headless by default. Use only the `mcp__playwright__browser_*` tools from a Playwright MCP server running headless (`--headless --isolated`). Do not use `mcp__plugin_playwright_playwright__*`, the Claude browser pane, Claude in Chrome, `open`, or the user's Chrome unless the user explicitly asks for headed debugging. If no headless Playwright MCP server is available, say so and stop rather than switching to a visible browser.
- No code changes during a run. When something looks broken, surface the evidence.
- Mutating demo data is fine; the user is exploring. Ledger entries and transactions are immutable through database triggers, so money moved in a run cannot be reverted by hand. If the user wants isolation, they can dump first: `docker compose exec -T postgres pg_dump -U finance -Fc finance > /tmp/finance-pre.dump`. A full reset is `docker compose down -v`, then `up -d --build` and `scripts/demo-data.sh`; it deletes every row, so ask before running it.
- Don't capture logs by default. If the user passes `--record`, note the start time and afterwards pull `docker compose logs --since <start> backend frontend`; backend lines are ECS JSON and carry the request id, nginx access lines carry `request_id=`, so correlate by `X-Request-Id`.
- Never print a JWT. Use no credentials other than the demo ones above.
