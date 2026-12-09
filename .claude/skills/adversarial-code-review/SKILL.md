---
name: adversarial-code-review
description: Adversarial multi-agent code review for the financial transaction system (Spring Boot ledger backend + React frontend). A Reviewer finds issues aggressively, an Adversary challenges each finding, a Referee evaluates, then both refine with Referee feedback before a final verdict. Higher signal-to-noise than single-pass reviews. Use when asked for an "adversarial review", "deep review", "review this diff / commit / range / branch", "review before I submit the assignment", or a thorough check of money movement, locking, idempotency, ledger, report, migration or i18n changes.
user-invocable: true
---

# Adversarial Code Review

Five-phase adversarial code review that separates recall (finding issues) from precision (filtering noise) through structured debate with a feedback loop.

## When to use

- Changes that warrant thorough review (100+ lines, multiple files, money movement, locking, security, migrations)
- When you want high confidence that real issues are caught AND false positives are filtered out
- When a single-pass review might miss subtle issues (lock ordering, idempotency replay, snapshot reads, Istanbul day boundaries) or produce noise

## Architecture

### Prompt Construction

Every agent receives the SAME convention base and the SAME review packet. Before spawning any agent:

1. Read `.claude/skills/adversarial-code-review/prompts/conventions.md` once and store the full content
2. Build the review packet once during preflight (see below)
3. For each phase, read the phase-specific prompt from `.claude/skills/adversarial-code-review/prompts/`
4. Construct the full agent prompt as:
   ```
   [Reasoning preamble]
   \n\n---\n\n
   [conventions.md content]
   \n\n---\n\n
   [Role-specific prompt content]
   \n\n---\n\n
   [Context: review packet, prior phase outputs, etc.]
   ```
5. Spawn a subagent on the strongest available model at high effort for each phase. Do not do the phase work yourself; preserve the parent context for orchestration.

**Inline fallback.** If no subagent tool is available (for example inside a workflow step), run the five phases yourself, in order, each with the stance its prompt file describes. Write each phase's full output before starting the next, and run 4a and 4b one after the other. Re-read the code at every phase rather than trusting the previous phase's claims. Say in the final report that the phases ran inline.

### Reasoning Preamble

Prepend this EXACT text to EVERY agent prompt:

```
You MUST apply maximum reasoning effort. Think deeply, trace through every code path, and verify every claim against the actual codebase. Do not take shortcuts. Do not speculate about code you haven't read; use the Read tool to examine every file before making claims. Every assertion must be backed by evidence from the code.
```

### Agent Configuration

All agents MUST be spawned with:
- `subagent_type: "Explore"`

Agents read code; they do not edit files, commit, or run the full test suites again. Preflight owns verification. When a finding depends on runtime behavior and the local stack is already running, agents may send read-only probes: logins and GET requests to `http://localhost:8080`, `SELECT`/`EXPLAIN` through `docker exec yui-finansal-islem-postgres-1 psql -U finance -d finance`. Never POST/PUT/PATCH/DELETE and never write to the database; describe the repro instead.

### Review Packet Preflight

Before Phase 1, build one authoritative review packet and reuse it across every phase. Run every command from the repo root (`git rev-parse --show-toplevel`) (use absolute paths; the shell cwd may reset).

1. Resolve scope first.
- If the user provided file or directory paths without a diff, this is an audit: the packet holds the full contents of every file in scope (no diff), every line is in scope, and the "no tests for new behavior" rule becomes "untested guard or behavior, rated by impact".
- If the user provided paths together with a commit or range, review only those paths of that diff unless they explicitly ask for a wider review.
- If the user gave a commit, range or branch, diff it: `git diff <base>..<head> -- <paths>` (for one commit, `git show <sha>`).
- If the user did not specify a scope, review staged, unstaged and untracked changes in the worktree, excluding `.claude/` and `.idea/` (tooling, not product code) unless the user names them.
- If the worktree is clean, or its only changes are under `.claude/` or `.idea/`, and no scope was given, do not review an empty packet. Ask which commits or paths to review (offer `git log --oneline -10` as options).
2. Capture tracked diffs.
- Use `git diff <range> -- <paths>`, `git diff --cached -- <paths>` and `git diff -- <paths>` as applicable.
- Record the changed file list for the resolved scope.
3. Capture untracked files.
- Use `git status --short -- . ':!.claude' ':!.idea'` to identify `??` files in scope.
- For each untracked file, include the full contents or a synthetic new-file diff so agents can review it even when `git diff` is empty.
4. Collect one-time verification. Store each command and its verbatim result (tail of the output is fine when it passes; keep every failure line).
- Anything under `backend/src/main/**` (Java, Flyway migrations, `application.yml`, `messages*.properties`), any `*IntegrationTest`, or `docs/openapi.json` in scope: `cd backend && export JAVA_HOME=$(/usr/libexec/java_home -v 21) && ./mvnw -q verify` (unit tests, `ModuleBoundaryTest`, Testcontainers PostgreSQL and `OpenApiContractIntegrationTest`, which compares the running API with `docs/openapi.json`; minutes, Docker must be running). `verify` includes `test`, so do not run both. If Docker is not available, run `./mvnw -q test` and record that the integration phase was NOT run.
- Other backend changes (unit tests only): `./mvnw -q test` (seconds, no Docker).
- `-q` prints no counts; take them from `backend/target/surefire-reports/` and `failsafe-reports/` when the packet should carry them.
- Frontend in scope (`frontend/**`): `cd frontend && npx tsc -b && npx vitest run && npx oxlint`. The two `only-export-components` warnings in `auth/AuthContext.tsx` are pre-existing.
- Docs only (`README.md`, `docs/MIMARI.md`, `docs/API.md`): no build; note that the change is docs-only.
5. Package the context.
- Scope summary
- Changed file list
- Tracked diff text
- Untracked file payloads
- Verification commands and results
- Any user-provided review context

Pass the same review packet to every phase. Agents may read neighboring files for context, but findings must stay anchored to the resolved review scope.

## Phases

### Phase 1: Reviewer

**Prompt file:** `prompts/reviewer.md`
**Input:** The authoritative review packet
**Output:** Aggressive findings list

Spawn the Reviewer agent. Wait for completion. Store the full output.

### Phase 2: Adversary

**Prompt file:** `prompts/adversary.md`
**Input:** The review packet + the Reviewer's complete findings report
**Output:** Per-finding challenge/accept decisions with evidence

Spawn the Adversary agent. Wait for completion. Store the full output.

### Phase 3: Referee Round 1

**Prompt file:** `prompts/referee-r1.md`
**Input:** The review packet + Reviewer's report + Adversary's report
**Output:** Per-finding preliminary verdict + structured notes for Round 2

Spawn the Referee R1 agent. Wait for completion. Store the full output.

### Phase 4: Round 2 (PARALLEL)

Spawn TWO agents simultaneously:

**4a: Reviewer Round 2**
**Prompt file:** `prompts/reviewer-r2.md`
**Input:** The review packet + their original report + Adversary's report + Referee R1 notes
**Output:** Refined findings

**4b: Adversary Round 2**
**Prompt file:** `prompts/adversary-r2.md`
**Input:** The review packet + Reviewer's original report + their original report + Referee R1 notes
**Output:** Refined challenges

Both agents work independently; launch them in parallel.

### Phase 5: Referee Final

**Prompt file:** `prompts/referee-final.md`
**Input:** The review packet + ALL prior outputs: Reviewer R1 + Adversary R1 + Referee R1 + Reviewer R2 + Adversary R2
**Output:** The final review report

Spawn the Referee Final agent. Wait for completion.

**Present the Referee Final's output directly to the user as the review result.** This is the definitive review; do not summarize or reinterpret it. Do not apply fixes unless the user asks.

If the invoking prompt defines its own output schema or channel (for example a structured result with blocking/major/minor), deliver the Referee Final's findings through it instead: map BLOCKING to blocking, HIGH to major, MEDIUM and LOW to minor, keep the `[B1]`/`[H1]` tag at the start of each title, and include a fix for every finding if the schema asks for one. The method and the bar stay the same.

## Canonical Severity Points

- BLOCKING = 10
- HIGH = 5
- MEDIUM = 3
- LOW = 1

## Scoring Summary

These scores create game-theoretic incentives that drive accuracy:

| Agent | Reward | Penalty | Behavior this creates |
|-------|--------|---------|-----------------------|
| Reviewer | +[severity points] for each finding reported | -2x [severity points] if Referee rejects it as fabricated or exaggerated | Cast a wide net without inventing evidence |
| Adversary | +[severity points] for each correct dismissal | -2x [severity points] for each wrong dismissal | Only dismiss when >67% confident |
| Referee | +1 per correct judgment | -1 per incorrect judgment | Pure accuracy, no bias toward either side |
