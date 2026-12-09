---
name: verify-change
description: |
  Test an in-flight change to the financial transaction system the way a customer or administrator would.
  Reads the diff (committed against origin/main plus staged, unstaged and untracked source), picks the persona
  (admin, ayse, mehmet) whose workflow the change touches, drives the docker-compose stack at http://localhost:3000
  through headless Playwright MCP using the live ARIA tree as the selector contract, and renders a
  PASS/FAIL/PARTIAL verdict from what the page actually does. Backend evidence (curl against the API, JSON backend
  logs correlated by requestId, read-only psql, the reconciliation endpoint) is consulted only when the UI is
  ambiguous or a money movement needs proof that state changed.
  TRIGGERS: "verify this change", "/verify-change", "smoke this locally", "test my diff", "check this in the UI".
user-invocable: true
---

# verify-change

Closes the develop, review, **verify** loop. Four phases: Bootstrap, Context Scouts + Verification Brief, Execute, Verify. The scouts decide what is worth proving; the browser proves behavior; backend evidence explains ambiguity and proves money state; the main agent owns synthesis and judgment.

Optional argument: a base ref (default `origin/main`). Work often happens directly on `main`, so the dirty working tree is frequently the whole target.

The API is assumed at `http://localhost:8080`. If the stack was started with another `BACKEND_PORT`, use that port instead.

## Mindset

You are a bank customer (or the back-office administrator) using a money transfer app. The bar is *"would Ayşe notice her transfer went wrong, or that her balance is off by 0.01?"*, not *"did the endpoint return 201."*

- Use the browser the way a real customer or administrator would. The accessibility tree IS what the user sees; if you can read the page from `browser_snapshot`, you don't need a screenshot.
- Backend evidence is a safety net, not the verification. It exists for *"I can't tell from the UI whether this 5xx'd or whether money moved"* moments, plus the mandatory state check on money-moving cases.
- Money has stronger invariants than most UIs. A green success alert is not proof: the ledger, the balance column and reconciliation must agree.
- Scouts produce test intelligence, not reports. The parent agent turns those cards into a compact Verification Brief and then drives 1 to 3 cases.
- **If a case can't proceed because the demo data doesn't have the needed state, don't give up or fake it.** Dispatch the `data-blocker-resolver` subagent (`prompts/data-blocker-resolver.md`). It picks the cheapest honest path (the public API via curl, or a recipe for you) and either seeds the state or hands you the steps.
- **No subagent tool?** (for example inside a workflow step) Do the scout and resolver work yourself: read each scout card in `prompts/scouts/` as a checklist while writing the brief, and follow `prompts/data-blocker-resolver.md` directly. Say in the brief which scouts ran inline.

## Project map (read on demand)

| File | When to open |
|---|---|
| `references/bug-patterns.md` (this skill) | Always: scan the table, open only entries whose "Diff to scan for" matches touched files. Most diffs match 0 to 2 patterns. |
| `README.md` (English part, top), `docs/MIMARI.md` and `docs/API.md` (English parts, top) | Once per session for orientation: ledger, idempotency, statuses, locking, error codes, endpoint ownership rules. |
| `docs/openapi.json` | When a controller or DTO changed: the contract the `OpenApiContractIntegrationTest` enforces. |
| `frontend/src/App.tsx` | Route table. Paths are Turkish slugs in every language. |
| `frontend/src/api/endpoints.ts`, `frontend/src/api/types.ts` | When the diff touches the API surface: the frontend's side of the contract. |
| `frontend/src/i18n/locales/{tr,en,es}/*.json` | When copy or keys changed. `tr` is the source. |
| `backend/src/main/resources/db/migration/V*.sql` | When a migration or schema assumption changed. `V2__protect_financial_history.sql` holds the immutability triggers. |
| `prompts/scouts/*.md` | Used by scout subagents in Phase 1. |
| `prompts/data-blocker-resolver.md` | Dispatched on demand when a case lacks the data it needs. |

Read narrowly; reason from the diff.

## Phase 0: Bootstrap

1. Confirm the repo: `git rev-parse --show-toplevel`. Run every command with an absolute path or `cd <repo> &&` (shell cwd does not persist).
2. Confirm there's a verification target: `git status --short`, `git diff --stat <base>...HEAD`, `git diff --cached --stat`, `git diff --stat`. No branch diff and no dirty source/config/test changes: abort. The untracked `.claude/` directory (this skill) is a local artifact, not a target.
3. Confirm the driver: the `mcp__playwright__browser_*` tools must be available. This repo has no `.mcp.json`; if the tools are missing, print this snippet for the user to add as `.mcp.json` at the repo root, skip browser execution, and mark every UI case PARTIAL (do not fall back to another browser):
   ```json
   { "mcpServers": { "playwright": { "command": "npx", "args": ["@playwright/mcp@latest", "--headless", "--isolated"] } } }
   ```
4. Generate a fresh `run_id` (`verify-<8-char-hex>`, e.g. `verify-$(openssl rand -hex 4)`). Hold it for the whole session.

## Phase 1: Context Scouts + Verification Brief

Follow `prompts/plan.md`. For app changes, run parallel scout subagents using the cards in `prompts/scouts/` (inline when no subagent tool exists, see Mindset). The Product Scout runs almost every time; the UI/Data Scout runs for nearly every user-facing change; the Adversarial and Code/Regression scouts run when the diff is nontrivial or risky (anything under `transaction/`, `account/`, `security/`, `report/`, `reconciliation/`, or a migration).

Output: a concise Verification Brief printed to chat (not persisted, not gated by `AskUserQuestion`). The user can interrupt with edits; otherwise move to Phase 2 immediately.

## Phase 2: Execute

Follow `prompts/execute.md`. Make sure the stack runs the diff (rebuild when stale), sign in as the persona once per persona, drive each case through the live ARIA tree. Headless. No screenshot loop.

## Phase 3: Verify

Follow `prompts/verify.md`. The agent that drove the cases summarizes them; no separate verifier subagent. Render PASS/FAIL/PARTIAL with citations. Default cleanup is "leave state, leave the stack up." Do NOT call `AskUserQuestion` at the end.

## Hard rules

- **Local stack only.** Every URL you drive or curl is `localhost`/`127.0.0.1` (UI `:3000`, API `:8080`, management `127.0.0.1:8081`). Refuse anything else.
- **No code changes during a verification run.** When a case fails, surface the evidence; never mutate source, tests, migrations or config, even to "fix the test." Rebuilding the images from the current tree is allowed; editing files is not.
- **Tests support, they don't replace.** `./mvnw -q test`, `./mvnw -q verify` and `npx vitest run` may be run as supporting evidence; they never stand in for driving a locally reachable behavior in the UI.
- **Headless browser only.** Use `mcp__playwright__browser_*` (configured with `--headless --isolated`). Never use `mcp__plugin_playwright_playwright__*` (a globally installed plugin that opens a visible Chromium), the built-in browser pane, Claude in Chrome, `open`, or the user's own browser, unless the user explicitly asks for headed debugging. The tool-name prefix is the primary "wrong driver" signal. Observations from a visible window are invalid evidence.
- **No screenshot loop.** Verify via `browser_snapshot`. Screenshot only when the user asks, or to describe a visual artifact that has no ARIA expression (color contrast, layout overlap).
- **Money state is changed only through the application.** psql is read-only (`SELECT` only; a `SELECT ... FOR NO KEY UPDATE` held with `pg_sleep` to force `LOCK_TIMEOUT` writes nothing and is allowed). Never `INSERT`/`UPDATE` money rows by hand: it bypasses double-entry and makes reconciliation fail for reasons unrelated to the diff. The triggers block most of it anyway.
- **Snapshot before non-additive mutations; restore is opt-in.** Take the `pg_dump` when a case changes existing state (account status, a profile) or the user wants a restore point. Runs whose only writes are new movements through the app may skip it, since ledger, transactions and audit log are append-only anyway; say "no snapshot" in the Cleanup line. The snapshot persists at `<git-dir>/verify-change/snapshots/pre-<run_id>.dump` (`<git-dir>` = `git rev-parse --git-dir`).
- **No secrets in output.** Never paste JWTs, `Authorization` headers or `JWT_SECRET` into chat or saved reports. Refer to users by persona username. The demo passwords in the README are public and fine to use.
- **No `AskUserQuestion` ceremony at phase boundaries.** Print the brief to chat (the user can interrupt). Render the verdict to chat (the user can act on it).

## Selecting elements in the browser

Selectors are negotiated at run time from the live accessibility tree. The frontend has no `data-cy`/`data-testid` attributes, and the diff doesn't have to add any to be testable.

The UI ships in Turkish, English and Spanish, and the first language comes from the browser. **Set the language before you rely on any visible text**: the language toggle buttons are named in their own language (`Türkçe`, `English`, `Español`), so `role: button, name: "English"` works whatever the current language is. It sits on the sign-in page and in the menu. Routes (`/hesaplar`, `/musteriler`, ...) are the same in every language.

Preference order (use the first that works):

1. **`browser_snapshot` → role + accessible name** in the language you set. Click via `browser_click` with the snapshot ref.
2. **Language-independent structure**: route paths, endonym language buttons, values you typed or seeded (account numbers like `1000000004`, reference numbers like `TRX20261209-00000042`, amounts).
3. **Visible text** in the set language, only for stable copy (CTAs, headings). Copy comes from `frontend/src/i18n/locales/<lang>/*.json`; read the key there rather than guessing.
4. **CSS class**: last resort. Record the brittleness as a "needs accessible name" finding.

If no stable hook is reachable for an interaction the brief needs, mark the case `couldnt_drive` with a "needs accessible name" finding (file:line of the component). Continue to the next case.

**Snapshot refs invalidate on every re-render.** Re-snapshot before each interaction on dynamic pages.

## Verdict shape

Print the verdict to chat as the final message:

```
verify-change <run_id>: <PASS|FAIL|PARTIAL> (<n_pass> passed / <n_fail> failed / <n_partial> partial)
- Case 1 [<persona>] <route>: <one-line outcome>
- Case 2 [<persona>] <route>: <one-line outcome>
Findings (if any): <pattern letter, file:line, ARIA observation OR requestId/log line OR SQL row>
Data changed: <reference numbers, accounts, status or profile changes; or "none">
Cleanup: state untouched. Snapshot: <path> | no snapshot (additive writes only). Restore: see prompts/verify.md step 7. Stack left up (docker compose stop to stop it).
```

Save a long-form report to `<git-dir>/verify-change/reports/<area>-<run_id>.md` ONLY for FAIL or PARTIAL runs (inside the git dir, so it never shows up in `git status` or a commit). PASS runs don't need a file; the chat verdict is the artifact. If the invoking prompt forbids files or defines its own output schema, put the verdict, the per-case evidence and the deviations in that output instead of a file.

End every run with a short **Data changed** list (reference numbers, accounts, status or profile changes) and the browser state you left (signed out, one tab, language and viewport restored). Later runs share the same database and browser.

## When NOT to use this skill

- Pure backend changes with no UI or API-visible effect: run the relevant tests directly (`cd backend && ./mvnw -q test`, or `./mvnw -q verify -Dit.test=<Name>IntegrationTest`).
- Frontend-only logic that a unit test fully covers (formatting, parsing): `cd frontend && npx tsc -b && npx vitest run && npx oxlint`.
- Reviewing code quality rather than behavior: use a code review skill.
