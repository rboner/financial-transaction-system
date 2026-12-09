---
name: tz-review
description: >
  Review a PR/diff for time zone and calendar-day correctness against the wire
  contract in docs/API.md (General rules, Dates) and docs/MIMARI.md (sections 8,
  10, 11): UTC Instants on the wire, calendar-day filters read as whole Istanbul
  days with both ends included, reference numbers and report buckets on the
  Istanbul day, and frontend display through lib/format.ts in Europe/Istanbul.
  Catches days derived in UTC, server-default or browser-local time, hardcoded or
  sign-inverted offsets, SQL that buckets a timestamptz without AT TIME ZONE
  :zone, broken inclusive/exclusive range bounds, clock reads that bypass the
  injected Clock, and Instant strings sliced to get a date. Classifies every
  field as Calendar Day or Instant before firing. Triggers: "timezone review",
  "tz review", "review timezones", "check the day boundaries", "is this
  Istanbul-day safe", "datetime review", "/tz-review".
user-invocable: true
argument-hint: "[pr-number | branch | path]"
---

# Timezone Review Skill

Reviewer for date and time handling. It answers one question per date or time value the diff touches: **does this value's shape match the contract for its field, on both sides of the wire?**

The wire contract lives in `docs/API.md` (General rules, Dates bullet) and `docs/MIMARI.md` (§8 Reporting and indexes, §10 Performance and scalability, §11 User interface, Formats). Read the English parts before reviewing. **Every finding must cite one of those sections, or a `references/contract.md` section where the docs are silent.** The distilled contract, the field classifier, file:line anchors and the exemptions live in `references/contract.md`; the eight checks with matchers, severities and fix messages in `references/review-checklist.md`. Read both in full before reviewing.

**The paradigm this skill exists to protect:** the wire and the database carry UTC instants, and every calendar-day meaning (filter `from`/`to`, "today", the reference number date, daily, weekly and monthly report buckets) is an **Istanbul day** that comes only from `BusinessCalendar` (Java) or `AT TIME ZONE :zone` (SQL) on the backend, and from `lib/format.ts` on the frontend. Nearly every finding is a day derived in the wrong zone: UTC, the server or JVM default, the browser's local zone, or a hardcoded offset. Phrase findings accordingly; see the framing rule in `references/contract.md §1`.

Out of scope: general code quality, performance and test quality; test files and demo scripts (exempt, see `contract.md §5`); product decisions about which zone the institution uses or which locale pattern a date is shown in; money, idempotency and locking logic that merely sits next to a timestamp; and pre-existing date code the diff only moves or reformats.

## Argument parsing

Arguments: `$ARGUMENTS`, a review target. Resolution:

- `<integer>` → GitHub PR number on `rboner/financial-transaction-system`. `gh pr diff <n>` + `gh pr view <n> --json title,body,baseRefName,headRefName,files`.
- `<branch-name>` → diff against `origin/main` (or the actual base via `gh pr view <branch> --json baseRefName --jq .baseRefName` if it resolves a PR).
- filesystem path → `git diff -- <path>` and `git status --short -- <path>`.
- empty → current working tree's staged + unstaged + untracked changes.
- **Audit mode** → the caller names paths, a module, or the whole backend and frontend (typically on a clean tree, where a diff would be empty or only the exempt `.claude/`). Review the code as it stands: every date and time use in scope is a candidate, the triage gate and the "introduced by this diff" rule do not apply, and the matchers' full-tree hits are the candidate list rather than a baseline to diff against. Compare counts with the clean-tree baselines in `review-checklist.md` and explain any difference.

## Review procedure

1. Read `references/contract.md` and `references/review-checklist.md` in full. Read the cited sections of `docs/API.md` and `docs/MIMARI.md`; you cite them, so read them rather than recalling them.
2. Resolve the target (see argument parsing). Build a packet: full diff, PR title and body if applicable, changed files list, untracked files from `git status --short` as synthetic new-file diffs.
3. **Triage gate**: if the diff touches no date or time handling (no `java.time` types, no `Clock` or `BusinessCalendar`, no `@DateTimeFormat`, no `created_at` / `occurred_at` SQL, no `date_trunc` / `AT TIME ZONE` / `::date`, no `Date` / `dayjs` / `Intl.DateTimeFormat` / `lib/format.ts` date helpers, no `*At` / `from` / `to` / `periodStart` / `at` fields, no `TIMESTAMP` columns in a new migration), output one line ("Out of scope for tz-review: <reason>") and stop. Don't force the lens.
4. **Classify before you fire.** For every field a candidate finding touches, classify it as **Calendar Day** or **Instant** per `contract.md §2` (the third shape, the derived Istanbul day, is never a wire field). The same expression is right for one shape and a bug for the other: `dayjs(value).format('YYYY-MM-DD')` is correct on a Calendar Day from the date picker and wrong on a `createdAt`. **If you cannot classify a field with confidence, do not fire the check.** Say so in the summary instead.
5. Walk `references/review-checklist.md` TZ1 to TZ8 against the diff. Use each check's `rg` matcher as a mechanical pre-filter, then read the surrounding code; the matcher finds candidates, your reading decides. Honor every skip rule; they encode the correct-usage cases.
6. For a frontend finding, resolve the argument's provenance by walking back local assignments to the API field in `frontend/src/api/types.ts`. Every wire date there is typed `string`, so the TypeScript type cannot tell the shapes apart: take the shape from `docs/openapi.json` (`"format": "date"` is a Calendar Day, `"format": "date-time"` is an Instant), which `OpenApiContractIntegrationTest` pins to the live API. A diff that adds a field must also update `docs/openapi.json`; read the new `format` there or in the backend record (`LocalDate` vs `Instant`). TZ5's criterion is **shape-based, not name-based** (see `review-checklist.md` TZ5).
7. For PRs over 300 LOC or 10 files, and only when running as the main conversation agent, optionally delegate the diff scan to a single Explore subagent (pass it the diff and both reference docs). An already-spawned subagent, or a run without a subagent tool, scans directly: find candidates, then argue against each one, then decide. Never fan out into multiple parallel agents; this is a focused date and time audit.
8. **Output** (this exact shape):

   When there are findings, a table ordered by severity (BLOCKING first), plus the lower-confidence list only if non-empty:

   ```
   <N> timezone finding(s):

   | # | File:Line | Severity | Finding (what breaks) | Doc | Fix |

   Worth a closer look:
   - `path/to/file:LINE`: short description; why you're not fully certain

   Reviewed: <which checks fired against which files>
   ```

   The `Doc` cell is the section: `API §Dates`, `API §Reports`, `MIMARI §8`, `MIMARI §10`, `MIMARI §11`, or `contract §N`. The Finding cell states what actually breaks, for example "a transaction at 23:30 UTC on 8 Dec lands in the 8 Dec bucket, but in Istanbul it happened on 9 Dec, so the daily report and the statement disagree", not "uses `::date`".

   When there are none, exactly two lines: `No timezone concerns detected.` plus one line naming what was checked.

   Never post to GitHub; present the result to the user in the terminal. If the invoking prompt defines its own output channel or schema (for example a run asked to post to a PR, or a structured result with blocking/major/minor), follow that prompt for the channel and this skill for the checks, classification and confidence bar. Map BLOCKING to blocking, HIGH to major, MEDIUM to minor, and keep the check id (`TZ5c`) in each title.

## Confidence and severity

Two separate axes; don't collapse them.

- **Severity** is how bad the bug is: BLOCKING (runtime crash, or a day boundary the rest of the system contradicts, so money lands in the wrong day of a filter, statement, report or reference number) / HIGH / MEDIUM. Assigned per check in `review-checklist.md`. Then weigh likelihood: a systematic shift (every row between 00:00 and 03:00 Istanbul) keeps the check's severity, while a race whose window is the milliseconds or seconds between two reads drops one level. Say which it is in the Finding cell.
- **Confidence** is how sure you are it's real. Only findings you'd stake a `>95%` claim on go in the findings table. `>75%` items go in "worth a closer look" with the reason you're unsure. Below that, drop it silently. **A low-confidence guess about a date is worse than no finding**: it sends a reviewer to re-derive the contract for nothing.

Lower-confidence list: 5 items max.

## Hard rules

- Only flag issues **introduced or worsened by this diff**. Never flag pre-existing code (audit mode excepted, see argument parsing). Scope with `git diff origin/main...HEAD` (run `git fetch origin main` first if the ref may be stale).
- **Classify first, fire second.** An unclassifiable field is not a finding.
- Frame findings as "the day is derived in <wrong zone>, so <value> lands on a different day than `BusinessCalendar` and the reports put it on." Istanbul has a fixed +03:00 offset today, so a fixed-offset shortcut can look right on current data; say where it diverges (the UTC+2 winters before 2016 per MIMARI §8, a different `app.reporting.time-zone`, a browser outside Türkiye, the 00:00 to 03:00 Istanbul window) rather than calling it "unsafe".
- Cite a doc section in every finding. The docs state the contract but not every mechanism; where a check's mechanism is only in `contract.md` (sign-inverted offsets, the slice ban, formatter choice, range bounds, the clock-skew limitation), cite the doc section for the contract and the `contract §N` section for the mechanism. A finding you can anchor to neither is a code-quality opinion, not a tz finding; drop it.
- Report a zero matcher count only if you saw the command's stderr. ripgrep exits with a parse error on lookaround, which is indistinguishable from "no matches" once stderr is discarded.
- Don't propose a fix you haven't checked by reading. TZ5's fix branches on the field's shape; swapping one `lib/format.ts` helper for another mechanically can turn display drift into a `RangeError`.
- Verify a suspected runtime behavior cheaply when it decides a finding: `jshell` for `java.time`, `docker exec yui-finansal-islem-postgres-1 psql -U finance -d finance -Atc "..."` for SQL, `node -e` for `Intl`. Local demo data only; never write to the database from this skill.
