<a id="english"></a>

# Financial Transaction and Money Transfer System

[Türkçe sürüm aşağıda](#turkce).

A transaction management system where customers hold balances in several accounts, deposit and withdraw money, and transfer to each other. The backend is written with Spring Boot and PostgreSQL, and a React interface comes with it.

Balances are derived from a double-entry ledger. Every successful transaction writes one debit and one credit entry, and the two always add up to zero. The ledger and the transaction history cannot be deleted or changed at the database level.

Architecture decisions and the alternatives that were ruled out are in [docs/MIMARI.md](docs/MIMARI.md), the endpoints in [docs/API.md](docs/API.md).

## Features

- **Customers and accounts.** Create, update, search and page through customers. Open TRY, USD or EUR accounts per customer. Set accounts active or inactive.
- **Financial transactions.** Deposits, withdrawals and transfers by account number. Amount, limit, balance, currency and account status checks. Every transaction gets a unique reference number (`TRX20261209-00000042`) and a `PENDING`, `SUCCESS` or `FAILED` status.
- **Idempotency.** Every request that moves money needs an `Idempotency-Key` header. A repeated request with the same key returns the first result, and the money never moves twice.
- **Transaction history.** Per account, filtered by date range, type, status and amount range, with paging and sorting. Transaction detail shows the ledger entries.
- **Reporting.** Total money in and out, daily, weekly and monthly reports, account statements with opening and closing balances, and success and failure statistics. Day boundaries follow Istanbul time.
- **Reconciliation.** An endpoint and a nightly job that verify balances agree with the ledger and transactions with their own entries.
- **Interface.** A React interface for customer and administrator roles. It works in Turkish, English and Spanish, and the language can be changed on the sign-in page and in the menu. Built on Material UI with semantic color tokens, with light, dark and system appearance.

## Technologies

| Layer | Choice |
|---|---|
| Backend | Java 21, Spring Boot 4.0, Spring Data JPA (Hibernate 7), Spring Security (JWT) |
| Database | PostgreSQL 17, Flyway migrations |
| API docs | springdoc-openapi (Swagger UI) |
| Tests | JUnit 5, AssertJ, Testcontainers (real PostgreSQL), MockMvc |
| Interface | React 19, TypeScript, Vite, Material UI 7, MUI X Charts and Date Pickers, TanStack Query, Zustand, i18next |
| Running | Docker, Docker Compose, nginx |

## Quick start (Docker)

All you need is Docker.

```bash
docker compose up -d --build
```

Once the services are ready:

| Address | What it is |
|---|---|
| http://localhost:3000 | Interface |
| http://localhost:8080/swagger-ui.html | API docs (Swagger UI) |
| http://127.0.0.1:8081/actuator/health | Health check (the readiness probe includes the database) |
| http://127.0.0.1:8081/actuator/prometheus | Application metrics (Prometheus format) |
| http://127.0.0.1:8081/actuator/info | Name and version of the running build |

The management port (8081) is open only on the machine's own interface and inside the Docker network. It is kept apart from the API because metric scrapers carry no credentials. The interface does not start until the backend reports ready. Backend logs are JSON (ECS) and every line carries the request id.

On first start the administrator from the configuration is created: username `admin`, password `admin12345`. These values are for local trials only. Change `ADMIN_PASSWORD` and `JWT_SECRET` in any other environment.

To see the interface with data, load the demo data (needs `curl` and `jq`):

```bash
scripts/demo-data.sh
```

The script creates two customers, four accounts and a few transactions, including a failed attempt. Customer logins are `ayse` / `ayse12345` and `mehmet` / `mehmet12345`.

The settings Compose reads are listed in `.env.example`. Copy it to `.env` and edit it, and Compose picks it up automatically. `DB_URL` and `DB_USERNAME` are fixed in Compose, where the backend connects to the `postgres` container. Compose does not pass `JWT_TTL`, `MAX_TRANSACTION_AMOUNT` and `DB_POOL_SIZE` to the backend; set them as environment variables when you run the backend directly. If the ports are taken, change them with environment variables:

```bash
BACKEND_PORT=18080 FRONTEND_PORT=3001 docker compose up -d --build
```

## Local development

The backend needs Java 21. Start the database with Docker and run the application with the Maven wrapper:

```bash
docker compose up -d postgres
```

```bash
cd backend && ./mvnw spring-boot:run
```

If Docker is running, one command can do both steps. It starts PostgreSQL 17 in a throwaway Testcontainers container, the same setup the integration tests use, and connects to it automatically. The data is gone when the application stops, while the Compose database keeps its volume:

```bash
cd backend && ./mvnw spring-boot:test-run
```

The interface needs Node 22. Vite forwards `/api` requests to `http://localhost:8080`:

```bash
cd frontend && npm install && npm run dev
```

The interface opens at http://localhost:5173.

## Tests

Tests run in two stages. Unit tests and the architecture rules finish in seconds and need no Docker:

```bash
cd backend && ./mvnw test
```

Everything, including the integration tests:

```bash
cd backend && ./mvnw verify
```

Integration tests start a real PostgreSQL container with Testcontainers, so Docker must be running. Locking, triggers and constraints behave as in production. An in-memory database does not run `SELECT ... FOR UPDATE` and PL/pgSQL triggers the same way.

| Test group | What it verifies |
|---|---|
| `ConcurrencyIntegrationTest` | No deadlock and no lost money across 200 opposing transfers on 16 threads, balances never going negative under concurrent withdrawals, money moving once for concurrent requests with the same key, a transaction that cannot lock its account in time being recorded FAILED with `LOCK_TIMEOUT`, and only one of several concurrent sign-ups with the same email succeeding while the others get `EMAIL_ALREADY_EXISTS` |
| `MoneyMovementIntegrationTest` | Successful transactions, failed transactions being recorded without touching the balance, an amount equal to the single transaction limit being accepted, the date in the reference number following the Istanbul day, idempotency and keys being scoped per user, a customer being unable to withdraw or transfer from another customer's account, the cash account being refused as a transfer source, a transfer target or a status change, and an unexpected posting error being recorded FAILED with `INTERNAL_ERROR` and returned again when the same key is resent |
| `PendingTransactionSweeperIntegrationTest` | A PENDING transaction past the timeout being closed FAILED with `PROCESSING_TIMEOUT`, a transaction exactly at the limit being left alone, a row locked by a running posting being skipped, the same key returning the closed result, and each timed-out transaction being counted once in the metrics |
| `BalanceAtIntegrationTest` | A posting made exactly at the requested moment counting towards the balance at that moment, for customer and cash accounts, and a cash account without entries returning zero with two decimals |
| `HistoryProtectionIntegrationTest` | Ledger and transaction records cannot be changed, not even with SQL, the delete being stopped by the append-only trigger, and a PENDING transaction keeping its amount and creation time until it settles |
| `ReportIntegrationTest` | Daily, weekly and monthly breakdowns, Istanbul day boundaries, the statement balance equation, a deposit committed between the statement's queries not breaking the equation, failed attempts counted on both incoming and outgoing sides, every account-scoped report and the statement returning `FORBIDDEN` to an unauthorized user, and a reversed range, a range over 731 days or a cash account statement returning `VALIDATION_FAILED` while exactly 731 days is accepted |
| `ReconciliationIntegrationTest` | A consistent ledger passing, a balance changed from outside being caught, a successful transaction with extra entries and a failed transaction with entries being caught even when every balance agrees, and the nightly job running inside a read-only `REPEATABLE READ` transaction |
| `AuditLogIntegrationTest` | Account openings, status changes and profile updates recorded with who made them, customer registration and profile updates recorded without personal data, setting the same status again or saving an unchanged customer profile not counting as a change, audit records not being changeable or deletable, and a page of the log being read inside one read-only `REPEATABLE READ` transaction |
| `MovementMetricsIntegrationTest` | Finished money movements counted by type, status and error code, including an unexpected posting error as `INTERNAL_ERROR`, and posting time being measured |
| `CustomerSearchIntegrationTest` | Customer search finding Turkish names typed with a capital dotted İ |
| `ApiIntegrationTest` | The HTTP contract: status codes, error body, a 401 with an error body for a missing or invalid token or one from another issuer, 405 with an `Allow` header, 406 and 415 as problem bodies, a customer getting `FORBIDDEN` from admin-only operations (transaction search, account status, creating customers) and from another customer's accounts, history, balance, profile and account list, including attempts to change that profile or open an account for them, a profile update storing the email in lower case and returning 409 for an email that is taken, headers, JSON format, field errors in the `Accept-Language` language (tr, en, es; anything else gets English), the history filter including both the `from` and `to` days in Istanbul time, the recipient of a rejected transfer not seeing the sender's balance, each party seeing only its own ledger entry in transaction detail with the cash entry hidden from customers, a password of exactly BCrypt's 72-byte limit being accepted while one byte more returns a field error, a repeated email or username returning 409, a non-uniqueness constraint violation returning 500, out-of-range dates, amount filters and pages returning `VALIDATION_FAILED`, and a malformed parameter returning a field error without framework text |
| `ErrorDispatchIntegrationTest` | On a real server, a URL the security firewall rejects (`//`, `;`) returning 400 instead of 401 with a problem body that carries the request id and the original path as `instance`, a path that is not a valid URI (`//` alone) getting the same 400 problem body instead of a 500, while protected paths and a direct `/error` still need a token |
| `ManagementPortIntegrationTest` | On a real server with a separate management port, Prometheus metrics being served there without a token and not served on the API port even with an admin token, readiness reporting UP with the database among its checks, and info showing the build version |
| `UserJourneyIntegrationTest` | One user journey over HTTP only: creating a customer, signing in, opening an account, moving money, the statement and reconciliation |
| `OpenApiContractIntegrationTest` | The running API matching the `docs/openapi.json` contract. After an intended change, `target/openapi.json` is copied over the contract |
| `DatabaseSafeguardsIntegrationTest` | The statement timeout and the idle-in-transaction limit being applied on every connection |
| `ModuleBoundaryTest` | Dependencies between modules being acyclic and one-way |
| Unit tests | App settings that stop startup when invalid, the bootstrap admin settings being checked only when no administrator exists (an existing administrator starts with an empty password, while one over 72 bytes stops the first start), framework 5xx errors returned as `INTERNAL_ERROR` without framework text, request fingerprint, filter validation, paging bounds, posting rule boundaries (an amount equal to the limit, an amount equal to the balance), Istanbul day boundaries, name masking, customer profile, passwords never reaching the logs |

Interface tests run with Vitest. They verify that amounts are read in each language's format ("1.250,50" in Turkish and Spanish, "1,250.50" in English), that the English and Spanish translation files have the same keys as the Turkish source, the plural forms each language needs and the same variables, after which errors resending with the same idempotency key is offered, that a timestamp is dated by the Istanbul day (`formatInstantDate`), that a minimum amount above the maximum marks the amount filters invalid, that the stored audit log details are shown in the selected language with unknown formats left as stored, and that every colored text and badge pair in the theme passes WCAG AA contrast (4.5:1) in light and dark mode:

```bash
cd frontend && npm test
```

Type check and lint:

```bash
cd frontend && npm run build && npm run lint
```

## Configuration

| Variable | Default | Description |
|---|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | `jdbc:postgresql://localhost:5432/finance`, `finance`, `finance` | Database connection |
| `DB_POOL_SIZE` | `20` | Maximum size of the database connection pool |
| `JWT_SECRET` | local development value | Token signing key, at least 32 bytes |
| `JWT_TTL` | `PT8H` | Token lifetime |
| `ADMIN_USERNAME`, `ADMIN_PASSWORD` | `admin`, `admin12345` | Account created on first start when no administrator exists. Checked only then: an empty value, a username over 50 characters, or a password under 8 characters or over 72 bytes stops startup. An installation that already has an administrator starts without them |
| `MAX_TRANSACTION_AMOUNT` | `1000000.00` | Single transaction limit |
| `DB_STATEMENT_TIMEOUT` | `30s` | Longest time a single database statement may run |
| `DB_IDLE_IN_TRANSACTION_TIMEOUT` | `10s` | Longest time an open transaction may wait without running a statement. When exceeded, PostgreSQL closes the connection and its locks are released |
| `MANAGEMENT_PORT` | `8081` | Port of the health and metrics endpoints |
| `LOG_FORMAT` | `ecs` (in Compose) | `ecs` for JSON logs, empty for plain text |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | Allowed origins when the interface talks to the backend directly |

## Project structure

```
backend/
  src/main/java/com/rboner/finance/
    account/          accounts, account access rules
    customer/         customers
    transaction/      money movement, ledger, history, pending transaction sweeper
    report/           reports (aggregated directly in SQL)
    reconciliation/   reconciliation
    audit/            audit log (writes customer and account events to the audit_log table)
    security/         JWT, roles, sign-in
    common/           error handling, paging, request id, money types, Istanbul day boundaries
    config/           application settings, Jackson, OpenAPI
  src/main/resources/db/migration/   Flyway migrations
frontend/             React interface (src/theme: color scales, tokens, light and dark palettes; src/i18n: languages and translation files)
docs/                 architecture document, API guide (English and Turkish), OpenAPI output
scripts/              demo data script
.claude/skills/       Claude Code review and test skills (review-code, adversarial-code-review, test-review, tz-review, verify-change, test-as)
.github/workflows/    CI: backend (javac lint with warnings as errors, unit tests, then integration tests), frontend (oxlint, Vitest, type check and build), Docker image build, and a Claude Code review of every pull request following .claude/skills/review-code (needs a CLAUDE_CODE_OAUTH_TOKEN or ANTHROPIC_API_KEY repository secret and the Claude GitHub App)
```

---

<a id="turkce"></a>

# Finansal İşlem ve Para Transferi Sistemi

[English version above](#english).

Müşterilerin birden fazla hesapta bakiye tuttuğu, para yatırıp çektiği ve birbirine transfer yaptığı bir işlem yönetim sistemi. Backend Spring Boot ve PostgreSQL ile yazıldı, yanında React ile bir arayüz var.

Bakiyeler çift taraflı (double-entry) bir defterden türetilir. Her başarılı işlem bir borç ve bir alacak kaydı yazar, ikisinin toplamı sıfırdır. Defter ve işlem geçmişi veritabanı seviyesinde silinemez ve değiştirilemez.

Mimari kararlar ve elenen alternatifler [docs/MIMARI.md](docs/MIMARI.md) dosyasında, uç noktalar [docs/API.md](docs/API.md) dosyasında.

## Özellikler

- **Müşteri ve hesap yönetimi.** Müşteri oluşturma, güncelleme, arama ve sayfalı listeleme. Müşteri başına TRY, USD veya EUR hesap açma. Hesapları aktif veya pasif yapma.
- **Finansal işlemler.** Para yatırma, çekme ve hesap numarasıyla transfer. Tutar, limit, bakiye, para birimi ve hesap durumu kontrolleri. Her işleme benzersiz bir işlem numarası (`TRX20261209-00000042`) ve `PENDING`, `SUCCESS`, `FAILED` durumları.
- **Idempotency.** Para hareketi yapan her istek `Idempotency-Key` başlığı ister. Aynı anahtarla tekrarlanan istek ilk sonucu döner, para ikinci kez hareket etmez.
- **İşlem geçmişi.** Hesap bazlı geçmiş. Tarih aralığı, işlem türü, durum ve tutar aralığıyla filtreleme, sayfalama ve sıralama. İşlem detayında defter kayıtları.
- **Raporlama.** Toplam para girişi ve çıkışı, günlük, haftalık ve aylık raporlar, devreden ve kapanış bakiyeli hesap ekstresi, başarılı ve başarısız işlem istatistikleri. Gün sınırları İstanbul saatine göre çizilir.
- **Mutabakat.** Bakiyelerin defterle, işlemlerin kendi kayıtlarıyla tutarlı olduğunu doğrulayan uç nokta ve her gece çalışan kontrol.
- **Arayüz.** Müşteri ve yönetici rolleri için React arayüzü. Türkçe, İngilizce ve İspanyolca çalışır, dil giriş ekranından ve menüden değiştirilebilir. Material UI üzerinde semantik renk token'larıyla kurulu, açık, koyu ve sistem görünümünü destekler.

## Teknolojiler

| Katman | Seçim |
|---|---|
| Backend | Java 21, Spring Boot 4.0, Spring Data JPA (Hibernate 7), Spring Security (JWT) |
| Veritabanı | PostgreSQL 17, Flyway migration'ları |
| API dokümanı | springdoc-openapi (Swagger UI) |
| Test | JUnit 5, AssertJ, Testcontainers (gerçek PostgreSQL), MockMvc |
| Arayüz | React 19, TypeScript, Vite, Material UI 7, MUI X Charts ve Date Pickers, TanStack Query, Zustand, i18next |
| Çalıştırma | Docker, Docker Compose, nginx |

## Hızlı başlangıç (Docker)

Gereken tek şey Docker.

```bash
docker compose up -d --build
```

Servisler hazır olunca:

| Adres | İçerik |
|---|---|
| http://localhost:3000 | Arayüz |
| http://localhost:8080/swagger-ui.html | API dokümanı (Swagger UI) |
| http://127.0.0.1:8081/actuator/health | Sağlık kontrolü (hazırlık sinyali veritabanını da kapsar) |
| http://127.0.0.1:8081/actuator/prometheus | Uygulama metrikleri (Prometheus biçimi) |
| http://127.0.0.1:8081/actuator/info | Çalışan derlemenin adı ve sürümü |

Yönetim portu (8081) yalnızca makinenin kendi arayüzüne ve Docker ağına açıktır. API'den ayrı tutulur, çünkü metrik kazıyıcılar kimlik taşımaz. Arayüz, backend hazır olduğunu bildirmeden başlamaz. Backend logları JSON (ECS) biçimindedir ve her satırda istek kimliği bulunur.

İlk açılışta yapılandırmadaki yönetici hesabı oluşturulur: kullanıcı adı `admin`, şifre `admin12345`. Bu değerler yerel deneme içindir. Başka bir ortamda `ADMIN_PASSWORD` ve `JWT_SECRET` mutlaka değiştirilmelidir.

Arayüzü dolu görmek için örnek veri yükleyin (`curl` ve `jq` gerekir):

```bash
scripts/demo-data.sh
```

Betik iki müşteri, dört hesap ve başarısız bir deneme dahil birkaç işlem oluşturur. Müşteri girişleri `ayse` / `ayse12345` ve `mehmet` / `mehmet12345`.

Compose'un okuduğu ayarlar `.env.example` dosyasında listelidir. Kopyalayıp `.env` olarak düzenlerseniz Compose onu otomatik okur. `DB_URL` ve `DB_USERNAME` Compose'da sabittir, backend `postgres` konteynerine bağlanır. `JWT_TTL`, `MAX_TRANSACTION_AMOUNT` ve `DB_POOL_SIZE` Compose tarafından backend'e iletilmez, bu ayarlar backend doğrudan çalıştırıldığında ortam değişkeniyle değiştirilir. Portlar doluysa ortam değişkeniyle de değiştirilebilir:

```bash
BACKEND_PORT=18080 FRONTEND_PORT=3001 docker compose up -d --build
```

## Yerel geliştirme

Backend Java 21 ister. Veritabanını Docker ile başlatıp uygulamayı Maven wrapper ile çalıştırın:

```bash
docker compose up -d postgres
```

```bash
cd backend && ./mvnw spring-boot:run
```

Docker çalışıyorsa iki adım tek komutla yapılabilir. Komut, PostgreSQL 17'yi entegrasyon testlerindeki düzenle geçici bir Testcontainers konteynerinde başlatır ve uygulamayı ona otomatik bağlar. Uygulama durunca veriler silinir; Compose veritabanı ise verilerini volume'da saklar:

```bash
cd backend && ./mvnw spring-boot:test-run
```

Arayüz Node 22 ister. Vite, `/api` isteklerini `http://localhost:8080` adresine yönlendirir:

```bash
cd frontend && npm install && npm run dev
```

Arayüz http://localhost:5173 adresinde açılır.

## Testler

Testler iki aşamada koşar. Birim testleri ve mimari kurallar saniyeler içinde biter, Docker gerektirmez:

```bash
cd backend && ./mvnw test
```

Entegrasyon testleri dahil hepsi:

```bash
cd backend && ./mvnw verify
```

Entegrasyon testleri Testcontainers ile gerçek bir PostgreSQL konteyneri başlatır, bu yüzden Docker'ın çalışıyor olması gerekir. Kilitleme, tetikleyiciler ve kısıtlar üretimdeki gibi davranır. Bellek içi bir veritabanı `SELECT ... FOR UPDATE` ve PL/pgSQL tetikleyicilerini aynı şekilde çalıştırmaz.

| Test grubu | Neyi doğrular |
|---|---|
| `ConcurrencyIntegrationTest` | 16 iş parçacığıyla 200 karşılıklı transferde kilitlenme ve para kaybı olmaması, eşzamanlı çekimlerde bakiyenin eksiye düşmemesi, aynı anahtarla eşzamanlı isteklerde paranın bir kez hareket etmesi, hesap kilidi zamanında alınamayan işlemin `LOCK_TIMEOUT` ile FAILED kaydedilmesi, aynı e-postayla eşzamanlı kayıtlardan yalnızca birinin oluşup diğerlerinin `EMAIL_ALREADY_EXISTS` alması |
| `MoneyMovementIntegrationTest` | Başarılı işlemler, başarısız işlemlerin kaydedilip bakiyeye dokunmaması, tek işlem sınırına eşit tutarın kabul edilmesi, işlem numarasındaki tarihin İstanbul gününe göre atılması, idempotency ve anahtarın kullanıcıya özel olması, müşterinin başka bir müşterinin hesabından para çekememesi ve transfer yapamaması, kasa hesabının transfer kaynağı, transfer hedefi veya durum değişikliği olarak reddedilmesi, beklenmeyen bir kayıt hatasında işlemin `INTERNAL_ERROR` ile FAILED kaydedilip aynı anahtarla tekrar gönderilince bu sonucun dönmesi |
| `PendingTransactionSweeperIntegrationTest` | Zaman aşımını geçen PENDING işlemin `PROCESSING_TIMEOUT` ile FAILED kapatılması, tam sınırdaki işleme dokunulmaması, çalışan bir işlemin kilitlediği satırın atlanması, aynı anahtarın kapanan sonucu döndürmesi, zaman aşımına uğrayan her işlemin metriklerde bir kez sayılması |
| `BalanceAtIntegrationTest` | Geçmiş bir andaki bakiyeye tam o anda yapılan kaydın dahil olması, müşteri ve kasa hesabında, kaydı olmayan kasa hesabında iki ondalıklı sıfır dönmesi |
| `HistoryProtectionIntegrationTest` | Defter ve işlem kayıtlarının SQL ile bile değiştirilememesi, silmenin salt eklemeli tetikleyiciyle durdurulması, PENDING bir işlemin sonuçlanana kadar tutarını ve oluşturulma zamanını koruması |
| `ReportIntegrationTest` | Günlük, haftalık ve aylık kırılımlar, İstanbul saatine göre gün sınırı, ekstre bakiye denklemi, ekstrenin sorguları arasında commit olan bir para yatırmanın denklemi bozmaması, başarısız denemelerin hem gelen hem giden tarafta sayılması, hesap kapsamlı her raporun ve ekstrenin yetkisiz kullanıcıya `FORBIDDEN` dönmesi, ters bir aralığın, 731 günü aşan bir aralığın veya kasa hesabı ekstresinin `VALIDATION_FAILED` dönmesi, tam 731 günün kabul edilmesi |
| `ReconciliationIntegrationTest` | Tutarlı defterin geçmesi, dışarıdan değiştirilen bakiyenin yakalanması, bütün bakiyeler tutsa bile fazla kaydı olan başarılı işlemin ve kaydı olan başarısız işlemin yakalanması, gece görevinin salt okunur `REPEATABLE READ` transaction içinde çalışması |
| `AuditLogIntegrationTest` | Hesap açma, durum değişikliği ve profil güncellemesinin yapanla birlikte, müşteri kaydının ve profil güncellemesinin kişisel veri olmadan kaydedilmesi, aynı durumun tekrar verilmesinin veya değişmemiş müşteri bilgilerinin kaydedilmesinin değişiklik sayılmaması, denetim kayıtlarının değiştirilip silinememesi, kayıt sayfasının tek bir salt okunur `REPEATABLE READ` transaction içinde okunması |
| `MovementMetricsIntegrationTest` | Biten para hareketlerinin tür, durum ve hata koduna göre sayılması (beklenmeyen kayıt hatasının `INTERNAL_ERROR` olarak), kayıt süresinin ölçülmesi |
| `CustomerSearchIntegrationTest` | Müşteri aramasının büyük noktalı İ ile yazılan Türkçe isimleri bulması |
| `ApiIntegrationTest` | HTTP sözleşmesi: durum kodları, hata gövdesi, token'ı olmayan, geçersiz olan veya başka bir yayıncıdan gelen isteğe hata gövdeli 401 dönmesi, 405'in `Allow` başlığıyla, 406 ile 415'in hata gövdesiyle dönmesi, müşterinin yalnızca yöneticiye açık işlemlerden (işlem araması, hesap durumu, müşteri oluşturma) ve başka bir müşterinin hesabından, geçmişinden, bakiyesinden, profilinden ve hesap listesinden `FORBIDDEN` alması, o profili değiştirme ve onun adına hesap açma denemeleri dahil, profil güncellemesinin e-postayı küçük harfle kaydetmesi ve kullanılan bir e-postaya 409 dönmesi, başlıklar, JSON biçimi, alan hatalarının `Accept-Language` diline göre (tr, en, es, diğerleri İngilizce) dönmesi, geçmiş filtresinde `from` ve `to` günlerinin İstanbul saatine göre iki uçta da dahil olması, reddedilen transferin alıcısının gönderenin bakiyesini görmemesi, işlem detayında her tarafın yalnızca kendi defter kaydını görmesi ve kasa kaydının müşteriden gizlenmesi, BCrypt'in 72 baytlık sınırına tam eşit şifrenin kabul edilip bir bayt fazlasının alan hatası dönmesi, tekrarlanan e-posta veya kullanıcı adının 409, benzersizlik dışındaki bir kısıt ihlalinin 500 dönmesi, aralık dışındaki tarih, tutar filtresi ve sayfaların `VALIDATION_FAILED`, hatalı biçimli bir parametrenin çerçeve metni içermeyen bir alan hatası dönmesi |
| `ErrorDispatchIntegrationTest` | Gerçek sunucuda, güvenlik duvarının reddettiği bir URL'nin (`//`, `;`) 401 yerine istek kimliğini ve özgün yolu `instance` olarak taşıyan hata gövdeli 400 dönmesi, geçerli bir URI olmayan yolun (yalnızca `//`) 500 yerine aynı hata gövdeli 400 dönmesi, korumalı yolların ve doğrudan `/error` isteğinin yine token istemesi |
| `ManagementPortIntegrationTest` | Ayrı yönetim portlu gerçek sunucuda, Prometheus metriklerinin orada token'sız sunulması ve API portunda yönetici token'ıyla bile sunulmaması, hazırlık sinyalinin veritabanını da kapsayıp UP dönmesi, info uç noktasının derleme sürümünü göstermesi |
| `UserJourneyIntegrationTest` | Yalnızca HTTP üzerinden tek bir kullanıcı yolculuğu: müşteri oluşturma, giriş, hesap, para hareketi, ekstre, mutabakat |
| `OpenApiContractIntegrationTest` | Çalışan API'nin `docs/openapi.json` sözleşmesiyle aynı olması. Bilinçli bir değişiklikte `target/openapi.json` sözleşmenin üzerine kopyalanır |
| `DatabaseSafeguardsIntegrationTest` | Her bağlantıda sorgu zaman aşımının ve boşta kalan transaction sınırının uygulanması |
| `ModuleBoundaryTest` | Modüller arası bağımlılıkların döngüsüz ve tek yönlü olması |
| Birim testleri | Geçersiz uygulama ayarlarının açılışı durdurması, ilk yönetici ayarlarının yalnızca hiç yönetici yokken denetlenmesi (yöneticisi olan kurulumun boş şifreyle açılması, 72 baytı aşan şifrenin ilk açılışı durdurması), çerçeveden gelen 5xx hatalarının çerçeve metni olmadan `INTERNAL_ERROR` dönmesi, tutar parmak izi, filtre doğrulaması, sayfalama sınırları, işlem kurallarının sınır değerleri (limite eşit tutar, bakiyeye eşit tutar), İstanbul gün sınırı, isim maskeleme, müşteri profili, şifrenin loglara düşmemesi |

Arayüz testleri Vitest ile çalışır. Tutarların her dilin biçimiyle (Türkçe ve İspanyolcada "1.250,50", İngilizcede "1,250.50") doğru okunduğunu, İngilizce ve İspanyolca çeviri dosyalarının Türkçe kaynakla aynı anahtarlara, dilin gerektirdiği çoğul biçimlerine ve aynı değişkenlere sahip olduğunu, hangi hatalardan sonra aynı idempotency anahtarıyla yeniden göndermenin önerildiğini, bir zaman damgasının İstanbul gününe göre tarihlendiğini (`formatInstantDate`), en az tutarın en çok tutardan büyük olmasının tutar filtrelerini geçersiz işaretlediğini, denetim kaydındaki saklanan ayrıntıların seçilen dilde gösterildiğini, tanınmayan biçimlerin saklandığı gibi kaldığını ve temadaki her renkli metin ile rozet çiftinin açık ve koyu modda WCAG AA kontrastını (4,5:1) geçtiğini doğrular:

```bash
cd frontend && npm test
```

Tip kontrolü ve lint:

```bash
cd frontend && npm run build && npm run lint
```

## Yapılandırma

| Değişken | Varsayılan | Açıklama |
|---|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | `jdbc:postgresql://localhost:5432/finance`, `finance`, `finance` | Veritabanı bağlantısı |
| `DB_POOL_SIZE` | `20` | Veritabanı bağlantı havuzunun en büyük boyutu |
| `JWT_SECRET` | yerel geliştirme değeri | Token imza anahtarı, en az 32 bayt |
| `JWT_TTL` | `PT8H` | Token geçerlilik süresi |
| `ADMIN_USERNAME`, `ADMIN_PASSWORD` | `admin`, `admin12345` | Hiç yönetici yoksa ilk açılışta oluşturulan hesap. Yalnızca o zaman denetlenir: boş bir değer, 50 karakteri aşan kullanıcı adı ya da 8 karakterden kısa veya 72 baytı aşan şifre açılışı durdurur. Yöneticisi olan bir kurulum bunlar olmadan da açılır |
| `MAX_TRANSACTION_AMOUNT` | `1000000.00` | Tek işlem limiti |
| `DB_STATEMENT_TIMEOUT` | `30s` | Tek bir veritabanı sorgusunun en uzun süresi |
| `DB_IDLE_IN_TRANSACTION_TIMEOUT` | `10s` | Açık bir transaction'ın sorgu çalıştırmadan bekleyebileceği en uzun süre. Aşılırsa PostgreSQL bağlantıyı kapatır ve kilitler serbest kalır |
| `MANAGEMENT_PORT` | `8081` | Sağlık ve metrik uç noktalarının portu |
| `LOG_FORMAT` | `ecs` (Compose'da) | `ecs` ile JSON log, boş bırakılırsa düz metin |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` | Arayüzün backend'e doğrudan bağlandığı durumlar için izinli kökenler |

## Proje yapısı

```
backend/
  src/main/java/com/rboner/finance/
    account/          hesaplar, hesap erişim kuralları
    customer/         müşteriler
    transaction/      para hareketi, defter, geçmiş, bekleyen işlem temizleyici
    report/           raporlar (doğrudan SQL ile toplama)
    reconciliation/   mutabakat
    audit/            denetim kaydı (müşteri ve hesap olaylarını audit_log tablosuna yazar)
    security/         JWT, roller, giriş
    common/           hata yönetimi, sayfalama, istek kimliği, para tipleri, İstanbul saatine göre gün sınırları
    config/           uygulama ayarları, Jackson, OpenAPI
  src/main/resources/db/migration/   Flyway migration'ları
frontend/             React arayüzü (src/theme: renk skalaları, token'lar, açık ve koyu palet; src/i18n: diller ve çeviri dosyaları)
docs/                 mimari doküman, API rehberi (İngilizce ve Türkçe), OpenAPI çıktısı
scripts/              örnek veri betiği
.claude/skills/       Claude Code inceleme ve test skill'leri (review-code, adversarial-code-review, test-review, tz-review, verify-change, test-as)
.github/workflows/    CI: backend (uyarıları hata sayan javac lint, birim testleri, ardından entegrasyon testleri), arayüz (oxlint, Vitest, tip kontrolü ve derleme), Docker imajlarının derlenmesi ve her pull request'i .claude/skills/review-code kurallarıyla inceleyen Claude Code reviewer (CLAUDE_CODE_OAUTH_TOKEN veya ANTHROPIC_API_KEY repo secret'ı ve Claude GitHub App gerekir)
```
