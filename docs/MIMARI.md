<a id="english"></a>

# Architecture and technical choices

[Türkçe sürüm aşağıda](#turkce).

This document explains how the system is built, why it is built this way, and which alternatives were ruled out and why. The money movement design is based on the ideas in chapter 11 (Payment System) and chapter 12 (Digital Wallet) of *System Design Interview Volume 2* by Alex Xu and Sahn Lam. What was taken from the book, and what was deliberately not taken at this scale, are covered under a separate heading.

## 1. Overall structure

There is a single Spring Boot service and a single PostgreSQL database. The service is stateless, and session information is carried inside the JWT. This is why it can be scaled horizontally.

```
Browser ──► nginx (UI + /api proxy) ──► Spring Boot ──► PostgreSQL
                                          │
               controller ── service ── repository
```

The code is packaged by feature: `customer`, `account`, `transaction`, `report`, `reconciliation`, `audit`, `security`. Each package holds its controller, service, repository and DTOs together. Dependencies go one way: the `transaction` package uses the `account` package, and the `account` package uses the `customer` package, never the reverse.

- **Controller** deals only with HTTP: reading parameters, validation, status codes.
- **Service** carries the business rules and the transaction boundary.
- **Repository** is data access. The write side uses JPA, and the reporting side uses plain SQL (`JdbcClient`).

## 2. Data model

```
customers 1 ── n accounts 1 ── n ledger_entries n ── 1 transactions
    │                                                    │
    └─ 1 app_users (login details)          initiated_by ┘
```

| Table | Role |
|---|---|
| `customers` | Customer profile. Email is unique, case-insensitive. |
| `app_users` | Login credentials and role (`ADMIN`, `CUSTOMER`). A customer user is linked to exactly one customer. |
| `accounts` | Account. The `balance` column is a cache of the balance derived from the ledger. Each currency also has a cash account of type `SYSTEM`. |
| `transactions` | A money movement request and its outcome. Transaction number, amount, source and target account, status, idempotency key. |
| `ledger_entries` | Ledger entry. Every successful transaction writes exactly two entries: one negative (DEBIT) and one positive (CREDIT). |
| `audit_log` | Who made changes to customers and accounts, and when. Immutable. |

**Aggregate boundaries.** Transactions and ledger entries are linked to accounts by account ID, not by object reference. The transaction module works without loading the account aggregate, and there is no lazy loading. When a response needs account numbers, all accounts on the page are loaded in a single query.

**Money type.** Amounts are stored as `NUMERIC(19,2)` in the database and as `BigDecimal` in Java. The API returns amounts as strings, not JSON numbers (`"1250.50"`), so no client ever converts them to floating point. This is the recommendation in chapter 11 of the book. When the UI adds amounts, it also sums them as integer minor units (`BigInt`).

**Why deposits and withdrawals work like transfers.** In a double-entry ledger, every movement must have two sides. A deposit is recorded as a transfer from the cash account of the relevant currency to the customer account, and a withdrawal as a transfer from the customer account to the cash account. This way the three transaction types share a single posting path, and the total of the whole ledger stays zero in every currency. The negative balance of a cash account shows the money the system has taken in from outside.

**IDs.** Transaction IDs are time-ordered UUIDs (UUIDv7). Random UUIDs scatter pages in the primary key index. Time-ordered ones are appended to the end of the index, so the write cost stays low.

## 3. Money movement flow

```
request + Idempotency-Key
   │
   ├─ 1. Has this user used this key before?
   │      yes: if it is the same request, return the stored result; if different, return 422
   │
   ├─ 2. Write the transaction as PENDING and commit    (short database transaction)
   │
   └─ 3. Posting transaction                            (single ACID transaction)
          - lock the transaction row (FOR NO KEY UPDATE)
          - lock the customer accounts in ascending id order
          - check the rules: limit, active status, currency, balance
          - if rejected: set the status to FAILED without touching any balance
          - if accepted: update the balances, write the DEBIT and CREDIT entries, set the status to SUCCESS
          commit
```

**Rules before changes.** All rules are checked before anything changes in the balances or the ledger. So an ordinary rejection such as insufficient funds does not need an exception and a rollback: the rejection is returned as a result value, and in the same database transaction only the transaction's status becomes FAILED. Exceptions are used only for truly unexpected situations (lock timeout, database error).

**Why two database transactions.** The request is first persisted as PENDING. This way the idempotency key is claimed before any locks are taken, concurrent requests with the same key are separated by the unique constraint, and if the posting step stops halfway because of an unexpected error, the request still shows up in the history. This is the "track the payment state" idea from chapter 11 of the book.

**Transactions left in PENDING.** The SUCCESS status is committed together with the database transaction that moves the money. So a transaction that is still PENDING after its timeout has never moved any money and can safely be set to FAILED. `PendingTransactionSweeper` picks up these rows every 30 seconds with `FOR UPDATE SKIP LOCKED`. It skips any row held by a posting that is still running. This keeps transactions from staying pending forever if the application crashes between steps 2 and 3.

## 4. Concurrency and locking

**Chosen approach: ordered pessimistic locking.** The posting transaction locks the customer accounts with Hibernate's PESSIMISTIC_WRITE lock, always from the smallest id to the largest. Hibernate writes this lock in PostgreSQL as `SELECT ... FOR NO KEY UPDATE`. Two simultaneous transfers, one from A to B and one from B to A, request their locks in the same order, so one waits for the other and no deadlock occurs. This lock does not conflict with the `FOR KEY SHARE` lock that the foreign key check takes when a transaction or a ledger entry is inserted. So inserting a new transaction does not wait for the account locks of a running posting transaction. The balance check happens after the lock is taken, which means the balance that is checked is the balance that is updated. Two simultaneous withdrawals from the same account cannot push the balance below zero.

**Taking the lock on the first read.** If the account were first read without a lock and then locked, Hibernate could use the stale balance in the persistence context. So the first time the customer account is read in the database transaction, it is read directly with a lock (`FOR NO KEY UPDATE`). Which side is the cash account is known from the transaction type, so there is no need to read it.

**Wait time limit.** At the start of the posting transaction, `lock_timeout` is set to 3 seconds. On a very busy account the request does not wait forever: the transaction becomes FAILED with the `LOCK_TIMEOUT` code and 503 is returned. The client can retry with a new key.

**Hot account problem.** Every deposit and withdrawal touches the cash account of its currency. If the cash account were locked too, all deposits and withdrawals in that currency would queue up on a single row. So the cash account is not locked and its balance is not updated. The ledger entry is written, and the cash balance is summed from the ledger when needed. The running balance (`balance_after`) of customer accounts is stored in the entry, but the cash account's is not.

**Rejected alternatives.**

| Alternative | Why it was not chosen |
|---|---|
| Optimistic locking (`@Version`) and retry | With heavy writes to the same account, conflicts and retries increase. For money movement, a predictable wait is better than repeated failed attempts. `@Version` still stays on accounts and customers as a second line of defense. |
| `SERIALIZABLE` isolation | It gives correct results, but serialization failures require retrying the whole transaction, and the failure rate rises under load. |
| Single conditional update (`UPDATE ... SET balance = balance - x WHERE balance >= x`) | Very efficient for a single account. In a transfer, two accounts and the ledger entry are bound by the same rule, so explicit locks and ordering are more readable and easier to verify. |
| In-application lock (`synchronized`, Redis lock) | It does not work across multiple application instances, or it needs a second infrastructure component. A database lock is already released together with the transaction. |

## 5. Consistency layers

Consistency is not left to a single place. It is protected layer by layer:

1. **Application rules.** The posting service checks the limit, active status, currency and balance.
2. **Database constraints.** A customer account balance cannot be negative (`CHECK`). The sign of a ledger entry must match its direction. A transaction cannot write two entries to the same account. A transaction that is not PENDING must have a completion time, and a FAILED transaction must have an error code. The source and target accounts cannot be the same.
3. **Immutable history.** PL/pgSQL triggers reject UPDATE, DELETE and TRUNCATE on `ledger_entries`. `transactions` cannot be deleted, a settled transaction cannot be reopened, and on a PENDING transaction only the outcome fields can change. Accounts cannot be deleted. They are deactivated. These rules also apply to hand-written SQL that bypasses the application.
4. **Reconciliation.** `GET /api/v1/admin/reconciliation` and the job that runs every night at 03:00 verify the following: every customer account's balance equals its ledger total, every successful transaction has exactly two entries that sum to zero, failed transactions have no entries, and the ledger total is zero in every currency. The queries run in a single snapshot with `REPEATABLE READ`. So a transfer that commits during the check does not appear in one check and go missing from another.

**Historical balance.** `GET /accounts/{id}/balance-at?at=...` reads the balance at any point in time from the ledger, not from the mutable `balance` column. This is the equivalent, at this scale, of the "reproducibility" idea in chapter 12.

## 6. Idempotency

- The key is unique per user: `UNIQUE (initiated_by, idempotency_key)`. Two different users choosing the same key does not cause a conflict.
- The content of the request (type, accounts, amount, description) is turned into a SHA-256 fingerprint and stored. If the same key arrives with a different request, 422 `IDEMPOTENCY_KEY_REUSED` is returned. `10` and `10.00` produce the same fingerprint.
- Concurrent requests with the same key are separated by the unique constraint. One of them writes the record, and the others either get the stored result or, if the transaction is still in progress, get 409 `TRANSACTION_IN_PROGRESS`.
- A repeated successful request returns the first result with 200 and the `Idempotent-Replayed: true` header. A repeated failed request returns the same error and the same transaction number.
- The UI generates a new key every time a form is opened and keeps it until the server records a FAILED result. If the connection drops, it is safe for the user to click "Try again". After a recorded failure the user can change the details and send again from the same form, which uses a new key.

## 7. What was taken from the book and what was not

| Idea in the book | In this project |
|---|---|
| Tracking the payment state persistently (chapter 11) | PENDING, SUCCESS, FAILED statuses. A scheduled job that closes unsettled transactions. |
| Idempotency key and unique constraint (chapter 11) | `Idempotency-Key` header, per-user unique constraint, request fingerprint. |
| Exactly once = at least once + at most once (chapter 11) | The client retries with the same key, and the server does not move the money on the second attempt. |
| Double-entry ledger (chapter 11) | One debit and one credit entry that sum to zero for every successful transaction. |
| Carrying amounts as strings, not doubles (chapter 11) | `NUMERIC`, `BigDecimal`, string in JSON. |
| Reconciliation (chapter 11) | Internal consistency check and a nightly job. There is no external party (bank, PSP), so there is no reconciliation file comparison. |
| Debit first, then credit (chapter 12, the valid order in TC/C and Saga) | In a single database, both sides are written in the same ACID transaction. The intermediate imbalance the book discusses never occurs. |
| Event sourcing and reproducibility (chapter 12) | The ledger behaves like a list of immutable events, and the balance is a view derived from it. Historical balance is read from the ledger, and reconciliation compares the balance with the ledger. |
| CQRS (chapter 12) | A light form: the write side uses JPA and locks, and reports are read with separate SQL queries over the ledger and transaction tables. |

**Deliberately not taken.** The design in chapter 12 of the book is built for a million transactions per second. For this assignment it would be unnecessary complexity:

- **Balance in Redis.** There is no durability or atomicity guarantee, which is also why the book rules it out.
- **2PC, TC/C and Saga.** All of them exist to update accounts in two different databases consistently. Here all accounts are in a single database, and a single ACID transaction is enough. If the accounts are sharded later, an orchestrated Saga and a phase status table, as in chapter 12, will be needed. The PENDING record in the `transactions` table could be the starting point for that table.
- **Kafka, file-based event log, mmap, RocksDB, Raft.** These exist to push a single server's disk performance to the limit and to replicate it. At this scale, PostgreSQL's own WAL and replication do the same job.

## 8. Reporting and indexes

Reports are aggregated with a single SQL query: `SUM(...) FILTER (WHERE ...)` computes money in, money out and status counts within the same scan. Only the result rows reach the application, and transactions are not loaded into memory. System-wide totals are split by currency, because adding TL and dollars together makes no sense. Report, statement, transaction detail and audit log page queries run in a read-only `REPEATABLE READ` transaction, so a statement's opening balance, totals and rows all come from the same snapshot.

Day, week and month boundaries are drawn with `date_trunc(..., created_at AT TIME ZONE 'Europe/Istanbul')`. Timestamps are stored in UTC. The time zone database also knows historical offsets: Türkiye used UTC+2 in winter until 2016, and the report tests caught this.

| Index | For which query |
|---|---|
| `transactions (source_account_id, created_at DESC)` and `(target_account_id, created_at DESC)` | Account history and per-account reports. PostgreSQL combines the two indexes with `BitmapOr`. |
| `transactions (created_at)` | Organization-wide reports and the admin transaction search. |
| `transactions (created_at) WHERE status = 'PENDING'` | The pending transaction sweeper. The partial index contains only pending rows, so it stays small. |
| `transactions (initiated_by, idempotency_key)` unique | Idempotency check. |
| `ledger_entries (account_id, created_at, id)` | Statement, opening balance and historical balance. The last entry before a given moment is found with a single index lookup. |
| `accounts (currency) WHERE type = 'SYSTEM'` unique | A single cash account per currency. |

Pagination can sort only by allowed fields (`createdAt`, `amount`), the page size is at most 100, and ties are ordered by `id`. The client cannot sort by an arbitrary or internal field.

Migrations are ordered with Flyway: schema, history protection triggers, cash accounts, audit log. The admin password is not created in a migration. It is created from configuration on first startup.

## 9. Error handling, security and logging

**Error body.** All errors use the RFC 9457 `application/problem+json` format and carry a machine-readable `code` field (such as `INSUFFICIENT_FUNDS`, `VALIDATION_FAILED`). Validation errors are listed per field. A money movement recorded as FAILED returns the status of its error code (422 for a business rule rejection, 503 for `LOCK_TIMEOUT` and `PROCESSING_TIMEOUT`, and 500 for `INTERNAL_ERROR` when a transaction recorded as FAILED after an unexpected error is resent with the same key), and its body contains the recorded transaction (including the transaction number). Stack traces are never exposed on unexpected errors.

**Authentication and authorization.** Authentication uses JWT (HS256), and there are two roles. The admin sees everything. A customer sees only their own customer record, accounts, transactions and reports, and moves money only from their own accounts. Organization-wide reports and reconciliation are admin-only. Ownership checks live in the service layer, so changing an id in the URL does not expose another customer's data. In a customer's transaction detail, the counterparty's balance is not shown.

**Small but important details.**

- Passwords are stored with BCrypt. A dummy password comparison is also run for a user that does not exist, so the response time does not reveal whether a username exists.
- In the recipient lookup, the owner's name is masked (`Ay** Yı****`). The sender can recognize the recipient, but names cannot be harvested by guessing account numbers.
- The application does not start if the signing key is shorter than 32 bytes.
- A token is accepted only if its issuer (`iss`) is `finance-api`. With a shared HMAC key this separates issuers; it does not stop a holder of the key from forging tokens.
- BCrypt uses at most 72 bytes of a password, so a longer password is rejected as a field error. A Turkish letter takes two bytes.

**Edge layer.** nginx is the gateway in front of the application. It limits login attempts to 10 per minute per IP, which slows down brute-force password guessing. It puts a looser limit on the general API. When a limit is exceeded, it returns 429 in problem+json format. It assigns a request ID to every request. It sends a Content Security Policy and the clickjacking and MIME sniffing headers with the page and its assets; Spring Security sends the latter two with API responses.

**Audit log.** Customer creation and update, account opening and account status changes are published as domain events. A separate `audit` module writes these events to the immutable `audit_log` table, inside the database transaction that makes the change, just before commit. The change and its record are committed together. If the transaction is rolled back, the record is gone too. The customer and account modules know nothing about auditing, and the audit module knows nothing about them. Personal data is not written to the audit log. Money movements are not audited separately, because they are already stored in the `transactions` table together with the user who initiated them.

**Logging.** Every request is assigned an `X-Request-Id` (if the incoming header is valid, it is used), which is added to the log lines and to the error body. In Docker, logs are in JSON (ECS) format, so a log aggregation system can read them directly. The outcomes of money movements, failed logins, account status changes and reconciliation results are logged.

## 10. Performance and scalability

- The service is stateless, and multiple instances can work with the same database. All coordination happens through database locks.
- The time of a ledger entry (`created_at`) is read from the clock of the instance writing the entry, after the locks are taken. Statements and historical balance find an account's last entry by `created_at` order. So with multiple instances, the clock difference between them must stay smaller than the time between two consecutive entries on the same account. NTP ensures this in practice but does not guarantee it. If the difference is larger, the later entry sorts before the earlier one, and the statement's closing balance and the historical balance come out permanently wrong. The definitive fix is to take the time from the database (`clock_timestamp()`) after the locks.
- Requests are handled with virtual threads (Java 21), and the database connection pool (HikariCP) limits the load.
- Locks are kept short. In the posting transaction, only the transaction row and at most two customer accounts are locked, and no external calls are made.
- The hot cash account is not locked (see section 4).
- Reports aggregate in the database and are bounded by an indexed date range.
- Every connection has a 30-second query timeout, so a runaway query cannot exhaust the connection pool. PostgreSQL terminates a transaction that waits 10 seconds without running a query. So an instance that freezes or loses its network connection cannot keep an account locked.
- Completed money movements are counted by type, status and error code, and the posting duration is measured, with histogram buckets up to the 3 second lock timeout. Metrics and health signals are published in Prometheus format on a separate management port (8081). The readiness signal also covers the database, and Compose does not start the UI before the backend is ready.

**Next bottlenecks and their solutions.**

| Bottleneck | Solution |
|---|---|
| Report queries affect the write load | Route reports to a read replica. Reconciliation can run on the replica as well. |
| Page skipping (`OFFSET`) slows down on a very large history | Cursor-based pagination (on `created_at, id`). |
| Write capacity of a single database | Shard accounts by customer, and use the orchestrated Saga from chapter 12 for transfers between shards. |
| Side effects such as notifications and analytics | Publish events with a transactional outbox. The multi-consumer Kafka model in chapter 11. |
| Very large ledger table | Partition the `ledger_entries` and `transactions` tables by month. |

## 11. User interface

The UI is written with React and Material UI. Colors are not used as hard-coded values in components. They are used through semantic tokens in the theme:

- **Identity.** The look follows the Mizan design system in `docs/stitch/DESIGN.md`: petrol primary, ink text on lead-grey paper, Archivo Narrow headings, Source Sans 3 for UI and money, JetBrains Mono for references, 4px controls and 6px panels. The fonts ship from npm, because the CSP blocks external stylesheets.
- **Layers.** The Mizan tokens for light and dark mode (`theme/constants.ts`), a role table (`theme/tokens.ts`: tint, fill and chip-label shades for each hue), light and dark palettes (`theme/palette.ts`), typography variants for the design's roles (`theme/typography.ts`) and component settings (`theme/components.ts`).
- **Readability.** The token pairs are picked from the design system and guarded by `theme/contrast.test.ts`, which checks WCAG AA (4.5:1) for every text color, fill label and badge in both modes.
- **Meaning.** Money coming in is shown with `success.text` and a plus sign; money leaving stays in ink with a true minus sign (U+2212). Red means an error or a failure only. A 2px ochre rule (`ledger.axis`) separates the out and in columns, totals and the balance sit on a double rule, and failed attempts are muted with an unsigned amount. Badges use `palette.tag` pairs. Icons come from `@material-symbols/svg-400/outlined`.
- **Appearance.** The light, dark or system preference is kept with Zustand and stored in the browser.
- **Money movement form.** An idempotency key is generated every time the form is opened, and if the connection drops, the request is resent with the same key. After a recorded FAILED result the next send uses a new key. The amount is typed in the selected language's format.
- **Language support.** The UI works in Turkish, English and Spanish (i18next). On first open, the browser's language is selected, and for an unsupported language it opens in Turkish. The choice is stored in the browser. The texts are in JSON files split by screen group (`src/i18n/locales`). The Turkish files are the source: keys are typed from them, and a missing key breaks the build. A test also checks that English and Spanish have the same keys, the plural forms each language requires, and the same variables.
- **Formats.** Money, numbers and dates are shown in the selected language's format. The time zone is Istanbul in every language, because the day boundary in the reports is the organization's day boundary. Amount input uses the language's separators: "1.250,50" in Turkish and Spanish, "1,250.50" in English. The texts for error codes live in the UI. Field validation messages from the server, however, are translated on the server according to the request's `Accept-Language` header.

## 12. Deliberate limitations

- There is no currency conversion. A transfer between accounts in different currencies is rejected with `CURRENCY_MISMATCH`. Chapter 12 also leaves it out of scope.
- There is no integration with a real bank or payment institution. Deposits and withdrawals are recorded against the cash account.
- There is no token refresh or revocation (refresh token, logout list). The token lifetime is configurable.

## 13. Microservice patterns and the decomposition path

The application is deliberately a modular monolith. By the criteria of Chris Richardson's *Microservices Patterns* itself, a monolith is the right choice for a single-team application of this size. Microservices pay off only in a growing system, when independent teams and independent deployment are needed. So the patterns that help draw service boundaries were applied inside the monolith. The patterns that require a distributed system were designed only as a decomposition path.

| Pattern in the book | Status |
|---|---|
| Decompose by subdomain (chapter 2) | Packages are business modules. An ArchUnit test keeps the dependencies between modules acyclic and one-directional: customer, account, transaction, report and reconciliation, in that order. The test caught a cycle between `config` and security. |
| Timeouts (chapter 3) | The only remote dependency is the database: there is a lock timeout, a per-connection query timeout and an idle transaction timeout. |
| Semantic versioning, API first (chapter 3) | The API is under `/api/v1` and at version `1.0.0`. A breaking change gets `/api/v2`. |
| Handling duplicate messages (chapter 3) | The per-user `UNIQUE (initiated_by, idempotency_key)` constraint on the `transactions` table filters out duplicate requests. The stored request fingerprint rejects reuse of the same key with a different request. There is no separate table (see section 6). |
| Transactional outbox (chapter 3) | Not implemented. There is no message broker and no event-consuming service. With the first external consumer, domain events are written to an `outbox` table in the same database transaction as the posting, and a polling publisher moves them to the broker with `FOR UPDATE SKIP LOCKED`. |
| Saga (chapter 4) | Not needed. All accounts are in a single database, and a single ACID transaction is enough. The book's isolation countermeasures already have counterparts here: the PENDING status is a semantic lock, and rereading under a lock is the "reread value" countermeasure. |
| Aggregate rules (chapter 5) | The transaction aggregate references accounts by ID. The "one transaction, one aggregate" rule is deliberately relaxed for money movement: the accounts and the transaction are updated in a single database transaction. The book considers this acceptable inside a monolith. |
| Domain events (chapter 5) | The customer and account modules publish events, and the audit module consumes them. |
| Event sourcing (chapter 6) | Not implemented in full. The immutable ledger plays the role of the event log, and the balance plays the role of the view derived from it. An event store, snapshots and event versioning would add complexity at this scale. |
| API composition, CQRS (chapter 7) | The account directory gathers another module's data by ID, in a single call per page. A separate CQRS view was not needed, because reports are single indexed queries. |
| API gateway, edge functions (chapter 8) | nginx is the edge: rate limiting, request ID, request logging. |
| Contract and user journey tests (chapters 9, 10) | There is an OpenAPI contract test and a single HTTP user journey test. Unit tests run in the fast phase, and integration tests run in the `verify` phase. |
| Health check, metrics, log aggregation, audit log (chapter 11) | Implemented, see sections 9 and 10. Since there is a single service, a request ID is enough in place of distributed tracing. |
| Deployment as a container (chapter 12) | Layered Docker image, non-root user, readiness-based startup order. |

**Decomposition path (chapter 13, strangler).** If splitting into services becomes necessary, the modules are extracted one at a time in this order, while the monolith keeps running:

1. **Reporting and reconciliation.** These modules only read, so they carry the lowest risk. The new service keeps a CQRS view in its own database, fed by `TransactionCompleted` events published through the outbox. It filters out duplicate events by event ID.
2. **Customer and identity.** Login, JWT issuance and the customer profile are extracted. The other services can already verify the JWT, so there are few dependencies.
3. **Account and ledger.** Extracted last and most carefully, because a transfer changes two accounts. If the accounts are sharded, a transfer becomes an orchestrated saga. The existing PENDING record becomes the saga's state record, and the debit first, credit second order is kept. The debit side becomes the compensatable step, and the credit side becomes the pivot step with no way back.

If integration with an external core banking system is needed, an anti-corruption layer sits in between, so that its model does not corrupt the domain here.

---

<a id="turkce"></a>

# Mimari ve teknik tercihler

[English version above](#english).

Bu doküman sistemin nasıl kurulduğunu, neden böyle kurulduğunu ve hangi alternatiflerin neden elendiğini anlatır. Para hareketi tasarımı, Alex Xu ve Sahn Lam'in *System Design Interview Volume 2* kitabındaki 11. bölüm (Payment System) ve 12. bölüm (Digital Wallet) fikirlerine dayanır. Kitaptan alınanlar ve bu ölçekte bilerek alınmayanlar ayrı bir başlıkta.

## 1. Genel yapı

Tek bir Spring Boot servisi ve tek bir PostgreSQL veritabanı var. Servis durumsuzdur (stateless), oturum bilgisi JWT içinde taşınır. Bu yüzden yatayda çoğaltılabilir.

```
Tarayıcı ──► nginx (arayüz + /api proxy) ──► Spring Boot ──► PostgreSQL
                                               │
                    controller ── service ── repository
```

Kod özellik bazında paketlenmiştir: `customer`, `account`, `transaction`, `report`, `reconciliation`, `audit`, `security`. Her paketin içinde controller, service, repository ve DTO'lar birlikte durur. Bağımlılık tek yönlüdür: `transaction` paketi `account` paketini kullanır, `account` paketi `customer` paketini kullanır, tersi yoktur.

- **Controller** yalnızca HTTP ile ilgilenir: parametre okuma, doğrulama, durum kodu.
- **Service** iş kuralını ve transaction sınırını taşır.
- **Repository** veri erişimidir. Yazma tarafı JPA, rapor tarafı doğrudan SQL (`JdbcClient`) kullanır.

## 2. Veri modeli

```
customers 1 ── n accounts 1 ── n ledger_entries n ── 1 transactions
    │                                                    │
    └─ 1 app_users (giriş bilgisi)          initiated_by ┘
```

| Tablo | Rolü |
|---|---|
| `customers` | Müşteri profili. E-posta küçük harfe duyarsız tekil. |
| `app_users` | Giriş bilgisi ve rol (`ADMIN`, `CUSTOMER`). Müşteri kullanıcısı tek bir müşteriye bağlıdır. |
| `accounts` | Hesap. `balance` sütunu defterden türetilen bakiyenin önbelleğidir. Her para birimi için bir de `SYSTEM` tipinde kasa hesabı vardır. |
| `transactions` | Bir para hareketi isteği ve sonucu. İşlem numarası, tutar, kaynak ve hedef hesap, durum, idempotency anahtarı. |
| `ledger_entries` | Defter kaydı. Başarılı her işlem tam iki kayıt yazar: biri eksi (DEBIT), biri artı (CREDIT). |
| `audit_log` | Müşteri ve hesap değişikliklerinin kimin tarafından, ne zaman yapıldığı. Değiştirilemez. |

**Aggregate sınırları.** İşlem ve defter kayıtları hesaplara nesne referansıyla değil, hesap kimliğiyle bağlıdır. İşlem modülü hesap aggregate'ini yüklemeden çalışır, lazy loading yoktur. Bir yanıt hesap numarası gerektirdiğinde, sayfadaki tüm hesaplar tek sorguda yüklenir.

**Para tipi.** Tutarlar veritabanında `NUMERIC(19,2)`, Java'da `BigDecimal` olarak tutulur. API'de tutar JSON sayısı değil metin olarak döner (`"1250.50"`), böylece hiçbir istemci onu kayan noktalı sayıya çevirmez. Kitabın 11. bölümündeki öneri budur. Arayüz de toplama yaparken kuruşları tam sayı (`BigInt`) olarak toplar.

**Para yatırma ve çekme neden transfer gibi.** Çift taraflı defterde her hareketin iki tarafı olmalı. Para yatırma, ilgili para biriminin kasa hesabından müşteri hesabına; para çekme, müşteri hesabından kasa hesabına yapılan bir transfer olarak kaydedilir. Böylece üç işlem türü tek bir kayıt yolunu paylaşır ve tüm defterin toplamı her para biriminde sıfır kalır. Kasa hesabının eksi bakiyesi, sistemin dışarıdan aldığı parayı gösterir.

**Kimlikler.** İşlem kimlikleri zamana göre sıralı UUID'dir (UUIDv7). Rastgele UUID'ler birincil anahtar indeksinde sayfaları dağıtır. Zamana göre sıralı olanlar indeksin sonuna eklenir, yazma maliyeti düşük kalır.

## 3. Para hareketi akışı

```
istek + Idempotency-Key
   │
   ├─ 1. Bu kullanıcı bu anahtarı daha önce kullandı mı?
   │      evet: aynı istekse kayıtlı sonucu dön, farklı istekse 422 dön
   │
   ├─ 2. İşlemi PENDING olarak yaz, commit et          (kısa transaction)
   │
   └─ 3. Kayıt transaction'ı                            (tek ACID transaction)
          - işlem satırını kilitle (FOR NO KEY UPDATE)
          - müşteri hesaplarını artan id sırasıyla kilitle
          - kuralları denetle: limit, aktiflik, para birimi, bakiye
          - reddedildiyse: hiçbir bakiyeye dokunmadan durumu FAILED yap
          - kabul edildiyse: bakiyeleri güncelle, DEBIT ve CREDIT kaydını yaz, durumu SUCCESS yap
          commit
```

**Kurallar değişiklikten önce.** Tüm kurallar bakiye ve defterde hiçbir şey değişmeden denetlenir. Bu yüzden yetersiz bakiye gibi sıradan bir ret için exception fırlatıp geri almaya gerek yoktur: ret bir sonuç değeri olarak döner ve aynı transaction'da yalnızca işlemin durumu FAILED olur. Exception yalnızca gerçekten beklenmeyen durumlar (kilit zaman aşımı, veritabanı hatası) için kullanılır.

**Neden iki transaction.** İstek önce PENDING olarak kalıcı hale gelir. Böylece idempotency anahtarı kilitler alınmadan önce sahiplenilir, aynı anahtarla gelen eşzamanlı istekler benzersizlik kısıtında ayrılır, ve kayıt adımı beklenmedik bir hatayla yarıda kalırsa istek yine de geçmişte görünür. Kitabın 11. bölümündeki "ödeme durumunu takip et" fikri budur.

**PENDING'de kalan işlemler.** SUCCESS durumu, parayı hareket ettiren transaction ile aynı anda commit olur. Bu yüzden zaman aşımını geçmiş hâlâ PENDING bir işlem, hiç para hareket ettirmemiş demektir ve güvenle FAILED yapılabilir. `PendingTransactionSweeper` her 30 saniyede bu satırları `FOR UPDATE SKIP LOCKED` ile alır. Hâlâ çalışan bir kayıt işleminin tuttuğu satırı atlar. Bu, uygulama 2. ve 3. adım arasında çökerse işlemlerin sonsuza kadar beklemede kalmasını önler.

## 4. Eşzamanlılık ve kilitleme

**Seçilen yol: sıralı kötümser kilit.** Kayıt transaction'ı müşteri hesaplarını Hibernate'in PESSIMISTIC_WRITE kilidiyle kilitler, her zaman küçük id'den büyüğe doğru. Hibernate bu kilidi PostgreSQL'de `SELECT ... FOR NO KEY UPDATE` olarak yazar. A'dan B'ye ve B'den A'ya aynı anda yapılan iki transfer aynı sırayla kilit ister, biri diğerini bekler, kilitlenme (deadlock) oluşmaz. Bu kilit, işlem ve defter kaydı eklenirken yabancı anahtar denetiminin aldığı `FOR KEY SHARE` kilidiyle çakışmaz. Bu yüzden yeni bir işlemin kaydı, süren bir kayıt transaction'ının hesap kilitlerini beklemez. Bakiye kontrolü kilit alındıktan sonra yapılır, yani kontrol edilen bakiye güncellenen bakiyedir. Aynı hesaptan aynı anda gelen iki çekim bakiyeyi eksiye düşüremez.

**Kilidi ilk okumada almak.** Hesap önce kilitsiz okunup sonra kilitlenseydi, Hibernate kalıcılık bağlamındaki eski bakiyeyi kullanabilirdi. Bu yüzden müşteri hesabı transaction içinde ilk kez doğrudan kilitli (`FOR NO KEY UPDATE`) okunur. Hangi tarafın kasa hesabı olduğu işlem türünden bilinir, ayrıca okumaya gerek yoktur.

**Bekleme süresi sınırı.** Kayıt transaction'ı başında `lock_timeout` 3 saniyeye ayarlanır. Çok yoğun bir hesapta istek sonsuza kadar beklemez, işlem `LOCK_TIMEOUT` koduyla FAILED olur ve 503 döner. İstemci yeni bir anahtarla yeniden deneyebilir.

**Sıcak hesap sorunu.** Her para yatırma ve çekme, o para biriminin kasa hesabına dokunur. Kasa hesabı da kilitlenseydi o para birimindeki tüm yatırma ve çekmeler tek bir satırda sıraya girerdi. Bu yüzden kasa hesabı kilitlenmez ve bakiyesi güncellenmez. Defter kaydı yazılır, kasa bakiyesi gerektiğinde defterden toplanır. Müşteri hesaplarının yürüyen bakiyesi (`balance_after`) kayıtta tutulur, kasa hesabınınki tutulmaz.

**Elenen alternatifler.**

| Alternatif | Neden seçilmedi |
|---|---|
| İyimser kilit (`@Version`) ve yeniden deneme | Aynı hesaba yoğun yazmada çakışma ve yeniden deneme sayısı artar. Para hareketinde öngörülebilir bekleme, tekrar tekrar başarısız denemeden iyidir. `@Version` yine de hesap ve müşteri üzerinde ikinci savunma hattı olarak duruyor. |
| `SERIALIZABLE` izolasyon | Doğru sonuç verir ama serileştirme hatalarında tüm transaction'ı yeniden denemek gerekir ve yük altında hata oranı yükselir. |
| Tek koşullu güncelleme (`UPDATE ... SET balance = balance - x WHERE balance >= x`) | Tek hesapta çok verimli. Transferde iki hesap ve defter kaydı aynı kurala bağlı olduğu için açık kilit ve sıralama daha okunur ve daha kolay doğrulanır. |
| Uygulama içi kilit (`synchronized`, Redis kilidi) | Birden fazla uygulama örneğinde çalışmaz veya ikinci bir altyapı bileşeni ister. Veritabanı kilidi zaten transaction ile birlikte serbest kalır. |

## 5. Tutarlılık katmanları

Tutarlılık tek bir yere bırakılmadı, katman katman korunur:

1. **Uygulama kuralları.** Kayıt servisi limit, aktiflik, para birimi ve bakiye kontrolü yapar.
2. **Veritabanı kısıtları.** Müşteri hesabı bakiyesi eksi olamaz (`CHECK`). Defter kaydının işareti yönüyle uyumlu olmalı. Bir işlem aynı hesaba iki kez kayıt yazamaz. PENDING olmayan işlemin tamamlanma zamanı olmalı, FAILED işlemin hata kodu olmalı. Kaynak ve hedef hesap aynı olamaz.
3. **Değiştirilemez geçmiş.** PL/pgSQL tetikleyicileri `ledger_entries` üzerinde UPDATE, DELETE ve TRUNCATE işlemini reddeder. `transactions` silinemez, sonuçlanmış bir işlem yeniden açılamaz, PENDING bir işlemde de yalnızca sonuç alanları değişebilir. Hesaplar silinemez, pasife alınır. Bu kurallar uygulamayı atlayan elle yazılmış SQL için de geçerlidir.
4. **Mutabakat.** `GET /api/v1/admin/reconciliation` ve her gece 03.00'te çalışan görev şunları doğrular: her müşteri hesabının bakiyesi defter toplamına eşit, her başarılı işlemin tam iki kaydı var ve toplamı sıfır, başarısız işlemlerin kaydı yok, her para biriminde defter toplamı sıfır. Sorgular `REPEATABLE READ` ile tek bir anlık görüntüde çalışır. Böylece kontrol sırasında commit olan bir transfer, bir kontrolde görünüp diğerinde eksik kalmaz.

**Geçmiş bakiye.** `GET /accounts/{id}/balance-at?at=...` herhangi bir andaki bakiyeyi değiştirilebilir `balance` sütunundan değil, defterden okur. 12. bölümdeki "yeniden üretilebilirlik" fikrinin bu ölçekteki karşılığıdır.

## 6. Idempotency

- Anahtar kullanıcı başına tekildir: `UNIQUE (initiated_by, idempotency_key)`. İki farklı kullanıcının aynı anahtarı seçmesi çakışma yaratmaz.
- İsteğin içeriği (tür, hesaplar, tutar, açıklama) SHA-256 ile parmak izine dönüştürülür ve saklanır. Aynı anahtar farklı bir istekle gelirse 422 `IDEMPOTENCY_KEY_REUSED` döner. `10` ile `10.00` aynı parmak izini verir.
- Aynı anahtarla aynı anda gelen istekleri benzersizlik kısıtı ayırır. Biri kaydı yazar, diğerleri ya kayıtlı sonucu alır ya da işlem sürüyorsa 409 `TRANSACTION_IN_PROGRESS` alır.
- Tekrarlanan başarılı istek 200 ve `Idempotent-Replayed: true` başlığıyla ilk sonucu döner. Tekrarlanan başarısız istek aynı hatayı ve aynı işlem numarasını döner.
- Arayüz her form açılışında yeni bir anahtar üretir ve sunucu FAILED bir sonuç kaydedene kadar aynı anahtarı kullanır. Bağlantı koparsa kullanıcının "Tekrar gönder" demesi güvenlidir. Kaydedilmiş bir başarısızlıktan sonra kullanıcı bilgileri değiştirip aynı formdan yeniden gönderebilir, bu gönderim yeni bir anahtar kullanır.

## 7. Kitaptan alınanlar ve alınmayanlar

| Kitaptaki fikir | Bu projede |
|---|---|
| Ödeme durumunu kalıcı olarak takip etmek (11. bölüm) | PENDING, SUCCESS, FAILED durumları. Sonuçlanmamış işlemleri kapatan zamanlanmış görev. |
| Idempotency anahtarı ve benzersizlik kısıtı (11. bölüm) | `Idempotency-Key` başlığı, kullanıcı başına benzersizlik kısıtı, istek parmak izi. |
| Tam olarak bir kez = en az bir kez + en fazla bir kez (11. bölüm) | İstemci aynı anahtarla yeniden dener, sunucu ikinci denemede parayı hareket ettirmez. |
| Çift taraflı defter (11. bölüm) | Her başarılı işlemde toplamı sıfır olan bir borç ve bir alacak kaydı. |
| Tutarı double değil metin olarak taşımak (11. bölüm) | `NUMERIC`, `BigDecimal`, JSON'da metin. |
| Mutabakat (11. bölüm) | İç tutarlılık kontrolü ve gece görevi. Dış taraf (banka, PSP) olmadığı için mutabakat dosyası karşılaştırması yok. |
| Önce borç, sonra alacak (12. bölüm, TC/C ve Saga'daki geçerli sıra) | Tek veritabanında iki taraf aynı ACID transaction içinde yazılır. Kitabın tartıştığı ara dengesizlik durumu hiç oluşmaz. |
| Event sourcing ve yeniden üretilebilirlik (12. bölüm) | Defter değiştirilemez olaylar listesi gibi davranır, bakiye ondan türetilen bir görünümdür. Geçmiş bakiye defterden okunur, mutabakat bakiyeyi defterle karşılaştırır. |
| CQRS (12. bölüm) | Hafif hali: yazma tarafı JPA ve kilitlerle, raporlar defter ve işlem tabloları üzerinden ayrı SQL sorgularıyla okunur. |

**Bilerek alınmayanlar.** Kitabın 12. bölümündeki tasarım saniyede bir milyon işlem için kurulmuştur. Bu ödev için gereksiz karmaşıklık olurdu:

- **Redis'te bakiye.** Kalıcılık ve atomiklik garantisi yok, kitap da bu yüzden eliyor.
- **2PC, TC/C ve Saga.** Hepsi iki farklı veritabanındaki hesabı tutarlı güncellemek için var. Burada tüm hesaplar tek veritabanında, tek bir ACID transaction yeterli. Hesaplar ileride parçalanırsa (sharding), 12. bölümdeki gibi orkestrasyonlu Saga ve faz durum tablosu gerekir. `transactions` tablosundaki PENDING kaydı o tablonun başlangıç noktası olabilir.
- **Kafka, dosya tabanlı olay günlüğü, mmap, RocksDB, Raft.** Bunlar tek sunucunun disk performansını sonuna kadar kullanmak ve onu çoğaltmak içindir. Bu ölçekte PostgreSQL'in kendi WAL'i ve replikasyonu aynı işi görür.

## 8. Raporlama ve indeksler

Raporlar tek bir SQL sorgusuyla toplanır: `SUM(...) FILTER (WHERE ...)` aynı tarama içinde giriş, çıkış ve durum sayılarını hesaplar. Uygulamaya yalnızca sonuç satırları gelir, işlemler belleğe yüklenmez. Sistem geneli toplamlar para birimine göre ayrılır, çünkü TL ile doları toplamak anlamsızdır. Rapor, ekstre, işlem detayı ve denetim kaydı sayfası sorguları salt okunur bir `REPEATABLE READ` transaction içinde çalışır, böylece bir ekstrenin devreden bakiyesi, toplamları ve satırları aynı anlık görüntüden gelir.

Gün, hafta ve ay sınırları `date_trunc(..., created_at AT TIME ZONE 'Europe/Istanbul')` ile çizilir. Zaman damgaları UTC saklanır. Saat dilimi veritabanı tarihsel farkları da bilir: Türkiye 2016'ya kadar kışın UTC+2 kullanıyordu ve rapor testleri bunu yakaladı.

| İndeks | Hangi sorgu için |
|---|---|
| `transactions (source_account_id, created_at DESC)` ve `(target_account_id, created_at DESC)` | Hesap geçmişi ve hesap bazlı raporlar. PostgreSQL iki indeksi `BitmapOr` ile birleştirir. |
| `transactions (created_at)` | Kurum geneli raporlar ve yönetici işlem araması. |
| `transactions (created_at) WHERE status = 'PENDING'` | Bekleyen işlem temizleyicisi. Kısmi indeks yalnızca bekleyen satırları içerir, küçük kalır. |
| `transactions (initiated_by, idempotency_key)` benzersiz | Idempotency kontrolü. |
| `ledger_entries (account_id, created_at, id)` | Ekstre, devreden bakiye ve geçmiş bakiye. Belirli bir andan önceki son kayıt tek bir indeks aramasıyla bulunur. |
| `accounts (currency) WHERE type = 'SYSTEM'` benzersiz | Her para birimi için tek kasa hesabı. |

Sayfalama yalnızca izin verilen alanlarla sıralanabilir (`createdAt`, `amount`), sayfa boyutu en fazla 100'dür ve eşit değerlerde `id` ile sıralanır. İstemci rastgele veya iç bir alanla sıralama yaptıramaz.

Migration'lar Flyway ile sıralıdır: şema, geçmiş koruma tetikleyicileri, kasa hesapları, denetim kaydı. Yönetici şifresi migration'da değil, yapılandırmadan ilk açılışta oluşturulur.

## 9. Hata yönetimi, güvenlik ve loglama

**Hata gövdesi.** Tüm hatalar RFC 9457 `application/problem+json` biçimindedir ve makinece okunur bir `code` alanı taşır (`INSUFFICIENT_FUNDS`, `VALIDATION_FAILED` gibi). Doğrulama hataları alan bazında listelenir. FAILED olarak kaydedilen bir para hareketi hata kodunun durumunu döner (iş kuralı reddinde 422, `LOCK_TIMEOUT` ve `PROCESSING_TIMEOUT` için 503, beklenmeyen bir hatadan sonra FAILED kaydedilen işlem aynı anahtarla tekrar gönderildiğinde `INTERNAL_ERROR` için 500) ve gövdesinde kaydedilen işlem (işlem numarası dahil) bulunur. Beklenmeyen hatalarda yığın izi dışarı verilmez.

**Kimlik doğrulama ve yetki.** JWT (HS256) ve iki rol vardır. Yönetici her şeyi görür. Müşteri yalnızca kendi müşteri kaydını, hesaplarını, işlemlerini ve raporlarını görür, yalnızca kendi hesabından para hareket ettirir. Kurum geneli raporlar ve mutabakat yöneticiye özeldir. Sahiplik kontrolü servis katmanındadır, URL'deki bir id'yi değiştirmek başka bir müşterinin verisini açmaz. Bir müşterinin işlem detayında karşı tarafın bakiyesi gösterilmez.

**Küçük ama önemli ayrıntılar.**

- Şifreler BCrypt ile saklanır. Var olmayan kullanıcı için de sahte bir şifre karşılaştırması yapılır, yanıt süresinden kullanıcı adının var olup olmadığı anlaşılmaz.
- Alıcı sorgusunda sahibin adı maskelenir (`Ay** Yı****`). Gönderen alıcıyı tanır ama hesap numarası tahmin ederek isim toplanamaz.
- İmza anahtarı 32 bayttan kısaysa uygulama başlamaz.
- Token yalnızca yayıncısı (`iss`) `finance-api` ise kabul edilir. Paylaşılan HMAC anahtarıyla bu, yayıncıları birbirinden ayırır; anahtara sahip birinin token üretmesini engellemez.
- BCrypt şifrenin en fazla 72 baytını kullanır, bu yüzden daha uzun bir şifre alan hatasıyla reddedilir. Türkçe bir harf iki bayt tutar.

**Kenar katmanı.** nginx uygulamanın önündeki geçittir. Giriş denemelerini IP başına dakikada 10 ile sınırlar ve kaba kuvvetle şifre denemeyi yavaşlatır. Genel API'ye daha gevşek bir sınır koyar. Aşımda problem+json biçiminde 429 döner. Her isteğe bir istek kimliği atar. Sayfa ve dosyalarıyla birlikte bir İçerik Güvenliği Politikası (CSP) ile tıklama tuzağı (clickjacking) ve MIME tahmini başlıklarını gönderir; API yanıtlarında son ikisini Spring Security gönderir.

**Denetim kaydı.** Müşteri oluşturma ve güncelleme, hesap açma ve hesap durumu değişikliği domain olayı olarak yayınlanır. Ayrı bir `audit` modülü bu olayları, değişikliği yapan veritabanı işlemi içinde ve commit'ten hemen önce, değiştirilemez `audit_log` tablosuna yazar. Değişiklik ile kaydı birlikte commit edilir. İşlem geri alınırsa kayıt da kalmaz. Müşteri ve hesap modülleri denetimi bilmez, denetim modülü de onları bilmez. Kişisel veriler denetim kaydına yazılmaz. Para hareketleri zaten `transactions` tablosunda başlatan kullanıcıyla birlikte tutulduğu için ayrıca denetlenmez.

**Loglama.** Her isteğe bir `X-Request-Id` atanır (gelen başlık geçerliyse o kullanılır), log satırlarına ve hata gövdesine eklenir. Docker'da loglar JSON (ECS) biçimindedir, bu yüzden bir log toplama sistemi doğrudan okuyabilir. Para hareketlerinin sonucu, başarısız girişler, hesap durumu değişiklikleri ve mutabakat sonuçları loglanır.

## 10. Performans ve ölçeklenebilirlik

- Servis durumsuz, birden fazla örnek aynı veritabanıyla çalışabilir. Tüm koordinasyon veritabanı kilitleriyle olur.
- Defter kaydının zamanı (`created_at`), kaydı yazan örneğin saatinden kilitler alındıktan sonra okunur. Ekstre ve geçmiş bakiye, hesabın son kaydını `created_at` sırasına göre bulur. Bu yüzden birden fazla örnekte saatler arasındaki fark, aynı hesaba yapılan iki ardışık kayıt arasındaki süreden küçük kalmalıdır. NTP bunu pratikte sağlar ama garanti etmez. Fark daha büyük olursa sonraki kayıt öncekinden önce sıralanır, ekstrenin kapanış bakiyesi ve geçmiş bakiye kalıcı olarak yanlış çıkar. Kesin çözüm, zamanı kilitlerden sonra veritabanından (`clock_timestamp()`) almaktır.
- İstek işleme sanal thread'lerle (Java 21) yapılır, veritabanı bağlantı havuzu (HikariCP) yükü sınırlar.
- Kilitler kısa tutulur. Kayıt transaction'ında yalnızca işlem satırı ve en fazla iki müşteri hesabı kilitlenir, dış çağrı yapılmaz.
- Sıcak kasa hesabı kilitlenmez (bkz. 4. bölüm).
- Raporlar toplamayı veritabanında yapar ve indeksli tarih aralığıyla sınırlıdır.
- Her bağlantıda 30 saniyelik bir sorgu zaman aşımı vardır, kaçak bir sorgu bağlantı havuzunu tüketemez. Sorgu çalıştırmadan 10 saniye bekleyen bir transaction'ı PostgreSQL sonlandırır. Böylece donan veya ağdan kopan bir örnek, bir hesabı kilitli tutamaz.
- Biten para hareketleri tür, durum ve hata koduna göre sayılır, kayıt süresi 3 saniyelik kilit zaman aşımına kadar histogram dilimleriyle ölçülür. Metrikler ve sağlık sinyalleri ayrı bir yönetim portunda (8081) Prometheus biçiminde yayınlanır. Hazırlık sinyali veritabanını da kapsar ve Compose arayüzü backend hazır olmadan başlatmaz.

**Sıradaki darboğazlar ve çözümleri.**

| Darboğaz | Çözüm |
|---|---|
| Rapor sorguları yazma yükünü etkiler | Raporları okuma replikasına yönlendirmek. Mutabakat da replikada çalışabilir. |
| Çok büyük geçmişte sayfa atlama (`OFFSET`) yavaşlar | İmleç tabanlı sayfalama (`created_at, id` üzerinden). |
| Tek veritabanının yazma kapasitesi | Hesapları müşteri bazında parçalamak ve parçalar arası transferde 12. bölümdeki orkestrasyonlu Saga'yı kullanmak. |
| Bildirim, analitik gibi yan etkiler | Transactional outbox ile olay yayımlamak. 11. bölümdeki çok alıcılı Kafka modeli. |
| Çok büyük defter tablosu | `ledger_entries` ve `transactions` tablolarını aylık bölümlemek (partitioning). |

## 11. Arayüz

Arayüz React ve Material UI ile yazıldı. Renkler bileşenlerde sabit değer olarak değil, temadaki semantik token'lar üzerinden kullanılır:

- **Kimlik.** Görünüm `docs/stitch/DESIGN.md` içindeki Mizan tasarım sistemini izler: petrol mavisi ana renk, kurşuni kâğıt üzerinde mürekkep metin, başlıklarda Archivo Narrow, arayüz ve tutarlarda Source Sans 3, numaralarda JetBrains Mono, 4 piksel kontroller ve 6 piksel paneller. CSP dış stil dosyalarını engellediği için yazı tipleri npm paketinden gelir.
- **Katmanlar.** Açık ve koyu mod için Mizan token'ları (`theme/constants.ts`), rol tablosu (`theme/tokens.ts`: her ton için zemin, dolgu ve etiket tonları), açık ve koyu paletler (`theme/palette.ts`), tasarımın rolleri için tipografi varyantları (`theme/typography.ts`) ve bileşen ayarları (`theme/components.ts`).
- **Okunabilirlik.** Token çiftleri tasarım sisteminden seçilir ve `theme/contrast.test.ts` ile korunur: her metin rengi, dolgu etiketi ve rozet iki modda WCAG AA (4,5:1) için denetlenir.
- **Anlam.** Giren para `success.text` ve artı işaretiyle, çıkan para mürekkep renginde ve gerçek eksi işaretiyle (U+2212) gösterilir. Kırmızı yalnızca hata ve başarısızlık demektir. Çıkan ile giren sütunları 2 piksellik aşı sarısı bir çizgiyle (`ledger.axis`) ayrılır, toplamlar ve bakiye çift çizgi üzerinde durur, başarısız denemeler soluk ve işaretsiz tutarla gösterilir. Rozetler `palette.tag` çiftlerini kullanır. Simgeler `@material-symbols/svg-400/outlined` paketinden gelir.
- **Görünüm.** Açık, koyu veya sistem tercihi Zustand ile tutulur ve tarayıcıda saklanır.
- **Para hareketi formu.** Her form açılışında bir idempotency anahtarı üretilir, bağlantı koparsa aynı anahtarla yeniden gönderilir. Kaydedilmiş FAILED bir sonuçtan sonraki gönderim yeni bir anahtar kullanır. Tutar, seçilen dilin biçimiyle yazılır.
- **Dil desteği.** Arayüz Türkçe, İngilizce ve İspanyolca çalışır (i18next). İlk açılışta tarayıcının dili seçilir, desteklenmeyen bir dilde Türkçe açılır. Seçim tarayıcıda saklanır. Metinler ekran gruplarına ayrılmış JSON dosyalarındadır (`src/i18n/locales`). Türkçe dosyalar kaynaktır: anahtarlar onlardan tiplenir, olmayan bir anahtar derlemeyi bozar. Bir test de İngilizce ve İspanyolcanın aynı anahtarlara, dilin gerektirdiği çoğul biçimlerine ve aynı değişkenlere sahip olduğunu denetler.
- **Biçimler.** Para, sayı ve tarih seçilen dilin biçimiyle gösterilir. Saat dilimi her dilde İstanbul'dur, çünkü raporlardaki gün sınırı kurumun gün sınırıdır. Tutar girişi dilin ayraçlarını kullanır: Türkçe ve İspanyolcada "1.250,50", İngilizcede "1,250.50". Hata kodlarının metni arayüzdedir. Sunucudan gelen alan doğrulama mesajları ise istekteki `Accept-Language` başlığına göre sunucuda çevrilir.

## 12. Bilinçli sınırlamalar

- Döviz çevirisi yok. Farklı para birimindeki hesaplar arası transfer `CURRENCY_MISMATCH` ile reddedilir. 12. bölümde de kapsam dışıdır.
- Gerçek bir banka veya ödeme kuruluşu entegrasyonu yok. Para yatırma ve çekme kasa hesabına karşı kaydedilir.
- Token yenileme ve iptal (refresh token, logout listesi) yok. Token süresi yapılandırılabilir.

## 13. Mikroservis desenleri ve ayrıştırma yolu

Uygulama bilerek modüler bir monolittir. Chris Richardson'un *Microservices Patterns* kitabının kendi ölçütüne göre bu boyutta, tek ekipli bir uygulama için monolit doğru seçimdir. Mikroservisler ise ancak büyüyen bir sistemde, bağımsız ekipler ve bağımsız dağıtım gerektiğinde bedelini öder. Bu yüzden servis sınırlarını çizmeye yarayan desenler monolitin içinde uygulandı. Dağıtık sistem gerektiren desenler ise yalnızca bir ayrıştırma yolu olarak tasarlandı.

| Kitaptaki desen | Durum |
|---|---|
| Alt alana göre ayrıştırma (bölüm 2) | Paketler iş modülleridir. ArchUnit testi modüller arası bağımlılıkları döngüsüz ve tek yönlü tutar: müşteri, hesap, işlem, rapor ve mutabakat sırasıyla. Test, `config` ile güvenlik arasındaki bir döngüyü yakaladı. |
| Zaman aşımları (bölüm 3) | Tek uzak bağımlılık veritabanıdır: kilit zaman aşımı, her bağlantıda sorgu zaman aşımı ve boşta kalan transaction zaman aşımı vardır. |
| Anlamsal sürümleme, önce API (bölüm 3) | API `/api/v1` altında ve `1.0.0` sürümündedir. Kırıcı değişiklik `/api/v2` alır. |
| Tekrarlanan mesajları işleme (bölüm 3) | `transactions` tablosundaki kullanıcı başına `UNIQUE (initiated_by, idempotency_key)` kısıtı tekrarlanan istekleri ayıklar. Saklanan istek parmak izi, aynı anahtarın farklı bir istekle kullanılmasını reddeder. Ayrı bir tablo yoktur (bkz. 6. bölüm). |
| Transactional outbox (bölüm 3) | Uygulanmadı. Mesaj aracısı veya olay tüketen bir servis yok. İlk dış tüketicide, domain olayları kayıt işlemiyle aynı transaction'da bir `outbox` tablosuna yazılır ve bir yoklama yayıncısı `FOR UPDATE SKIP LOCKED` ile aracıya taşır. |
| Saga (bölüm 4) | Gerekmiyor. Tüm hesaplar tek veritabanında, tek bir ACID transaction yeterli. Kitabın izolasyon önlemlerinin karşılıkları zaten var: PENDING durumu bir anlamsal kilit, kilit altında yeniden okuma da "reread value" önlemi. |
| Aggregate kuralları (bölüm 5) | İşlem aggregate'i hesaplara kimlikle referans verir. "Bir transaction bir aggregate" kuralı para hareketinde bilerek esnetilir: hesaplar ve işlem tek transaction'da güncellenir. Kitap bunu monolit içinde kabul edilebilir bulur. |
| Domain olayları (bölüm 5) | Müşteri ve hesap modülleri olay yayınlar, denetim modülü tüketir. |
| Event sourcing (bölüm 6) | Tam hali uygulanmadı. Değiştirilemez defter olay günlüğü, bakiye de ondan türetilen görünüm rolündedir. Olay deposu, snapshot ve olay sürümleme bu ölçekte karmaşıklık ekler. |
| API composition, CQRS (bölüm 7) | Hesap dizini başka modülün verisini kimliklerle, sayfa başına tek çağrıda toplar. Ayrı bir CQRS görünümü gerekmedi, raporlar indeksli tek sorgudur. |
| API gateway, kenar işlevleri (bölüm 8) | nginx kenardır: hız sınırı, istek kimliği, istek logu. |
| Sözleşme ve kullanıcı yolculuğu testleri (bölüm 9, 10) | OpenAPI sözleşme testi ve tek bir HTTP kullanıcı yolculuğu testi var. Birim testleri hızlı aşamada, entegrasyon testleri `verify` aşamasında koşar. |
| Sağlık kontrolü, metrikler, log toplama, denetim kaydı (bölüm 11) | Uygulandı, bkz. 9. ve 10. bölümler. Tek servis olduğu için dağıtık izleme yerine istek kimliği yeterlidir. |
| Konteyner olarak dağıtım (bölüm 12) | Katmanlı Docker imajı, root olmayan kullanıcı, hazırlığa bağlı başlatma sırası. |

**Ayrıştırma yolu (bölüm 13, strangler).** Servislere bölmek gerekirse modüller şu sırayla, monolit çalışmaya devam ederken tek tek ayrılır:

1. **Raporlama ve mutabakat.** Yalnızca okuyan modüllerdir, en düşük risklidir. Kendi veritabanında, outbox ile yayınlanan `TransactionCompleted` olaylarından beslenen bir CQRS görünümü tutar. Tekrarlanan olayları olay kimliğiyle ayıklar.
2. **Müşteri ve kimlik.** Giriş, JWT üretimi ve müşteri profili ayrılır. Diğer servisler JWT'yi zaten doğrulayabildiği için bağımlılık azdır.
3. **Hesap ve defter.** En son ve en dikkatli ayrılır, çünkü transfer iki hesabı değiştirir. Hesaplar parçalara bölünürse transfer, orkestrasyonlu bir saga olur. Mevcut PENDING kaydı saganın durum kaydına dönüşür, önce borç sonra alacak sırası korunur. Borç tarafı telafi edilebilir adım, alacak tarafı ise geri dönüşün olmadığı pivot adım olur.

Dış bir çekirdek bankacılık sistemiyle entegrasyon gerekirse, onun modelinin buradaki domain'i bozmaması için arada bir anti-corruption layer bulunur.

