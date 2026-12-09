<a id="english"></a>

# API guide

[Türkçe sürüm aşağıda](#turkce).

All endpoints live under `/api/v1`. In the running application the interactive documentation is at `/swagger-ui.html`, and the machine-readable schema is at `/v3/api-docs` and in the [openapi.json](openapi.json) file in this folder.

## General rules

- **Authentication.** Every endpoint except `POST /auth/login` requires `Authorization: Bearer <token>`.
- **Amounts.** Carried as decimal strings in requests and responses: `"1250.50"`. At most two decimal places, and the value must be greater than zero.
- **Idempotency.** The three POST requests that move money require an `Idempotency-Key` header (8 to 100 characters of letters, digits, `-` or `_`; a UUID is recommended). A request repeated with the same key returns the first result.
- **Dates.** `from` and `to` in filters are calendar days (`2026-12-01`), both ends are inclusive, and they are interpreted in Istanbul time. Dates, and the `at` moment of `balance-at`, must fall between 1900-01-01 and 9999-12-31; anything outside returns `VALIDATION_FAILED`. Timestamps in responses are UTC ISO-8601.
- **Paging.** `page` (starts at 0; `page` × `size` may not exceed 2147483647), `size` (1 to 100), `sort` and `direction` (`ASC`, `DESC`). Response: `content`, `page`, `size`, `totalElements`, `totalPages`.
- **Language.** The `Accept-Language` header (`tr`, `en`, `es`) sets the language of the field messages in validation errors. If the header is missing or another language is requested, English is returned. `code` and `detail` do not depend on the language; the client picks the text to show based on the code.
- **Request ID.** Every response carries an `X-Request-Id` header. Sharing this value when reporting an error makes the logs easier to find.

## Error format

```json
{
  "title": "INSUFFICIENT_FUNDS",
  "status": 422,
  "detail": "Account 1000000001 balance is not sufficient for 5000.00",
  "instance": "/api/v1/transactions/withdrawals",
  "code": "INSUFFICIENT_FUNDS",
  "timestamp": "2026-12-09T09:30:00Z",
  "requestId": "7f1c2b9e-...",
  "transaction": { "referenceNo": "TRX20261209-00000008", "status": "FAILED", "...": "..." },
  "replayed": false
}
```

| HTTP | Code | Meaning |
|---|---|---|
| 400 | `VALIDATION_FAILED` | Field validation failed. The `errors` array lists each field and its message. |
| 400 | `MALFORMED_REQUEST` | The body could not be read. |
| 400 | `IDEMPOTENCY_KEY_MISSING` | A money movement request has no `Idempotency-Key`. |
| 400 | `BAD_REQUEST` | The URL was rejected before reaching the API, for example because it contains `//` or `;`. |
| 401 | `UNAUTHORIZED`, `INVALID_CREDENTIALS` | The token is missing, invalid or expired, or the sign-in credentials are wrong. |
| 403 | `FORBIDDEN` | The resource belongs to another customer, or the operation is for administrators only. |
| 404 | `CUSTOMER_NOT_FOUND`, `ACCOUNT_NOT_FOUND`, `TRANSACTION_NOT_FOUND` | The record does not exist. |
| 404 | `NOT_FOUND` | No such endpoint exists. |
| 405 | `METHOD_NOT_ALLOWED` | The path does not support this HTTP method. The `Allow` header lists the supported ones. |
| 406 | `NOT_ACCEPTABLE` | The `Accept` header asks for a format the API cannot produce. |
| 409 | `EMAIL_ALREADY_EXISTS`, `USERNAME_ALREADY_EXISTS` | A unique field conflict. |
| 409 | `TRANSACTION_IN_PROGRESS` | The first request with the same key is still being processed. |
| 409 | `CONCURRENT_MODIFICATION` | The record was changed by another request at the same time. |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | The body is not in a supported format; send `Content-Type: application/json`. |
| 422 | `IDEMPOTENCY_KEY_REUSED` | The key was already used with a different request. |
| 422 | `SAME_ACCOUNT` | The source and target accounts are the same. No transaction record is created. |
| 422 | `INSUFFICIENT_FUNDS`, `ACCOUNT_INACTIVE`, `CURRENCY_MISMATCH`, `AMOUNT_LIMIT_EXCEEDED` | A business rule rejected the request. The transaction was recorded as FAILED, and the body contains `transaction`. |
| 429 | `TOO_MANY_REQUESTS` | The rate limit at the nginx edge layer was exceeded: 10 sign-in attempts per minute per IP. Wait as the `Retry-After` header says, then retry. |
| 500 | `INTERNAL_ERROR` | An unexpected server error. For a money movement, the first response has no `transaction`, and whether the money moved is unknown. Send it again with the same key and the recorded result is returned (200 if it succeeded, `transaction` in the body if it is FAILED). Use a new key only after you have seen a FAILED result. |
| 503 | `LOCK_TIMEOUT` | The account is too busy. The transaction was recorded as FAILED and can be retried with a new key. |
| 503 | `PROCESSING_TIMEOUT` | The pending transaction did not complete before the timeout and was closed as FAILED; no money moved. The body contains `transaction`, and it can be retried with a new key. |

## Endpoints

### Authentication

| Method | Path | Description |
|---|---|---|
| POST | `/auth/login` | Gets a token with a username and password. |
| GET | `/auth/me` | The signed-in user. |

### Customers

| Method | Path | Who | Description |
|---|---|---|---|
| POST | `/customers` | Administrator | Creates a customer and their sign-in credentials. |
| GET | `/customers?q=&page=&size=&sort=&direction=` | Administrator | Searches by first name, last name or email. Sorting: `createdAt`, `lastName`, `email`. |
| GET | `/customers/me` | Customer | Their own profile. |
| GET | `/customers/{id}` | Administrator, owner | Customer detail. |
| PUT | `/customers/{id}` | Administrator, owner | Updates first name, last name, email and phone. |

### Accounts

| Method | Path | Who | Description |
|---|---|---|---|
| POST | `/customers/{id}/accounts` | Administrator, owner | Opens an account. Body: `currency` (`TRY`, `USD`, `EUR`), optional `name`. |
| GET | `/customers/{id}/accounts` | Administrator, owner | The customer's accounts and their balances. |
| GET | `/accounts/{id}` | Administrator, owner | Account detail and current balance. |
| PATCH | `/accounts/{id}/status` | Administrator | Body: `{"status": "ACTIVE"}` or `"PASSIVE"`. No money can move on a passive account. |
| GET | `/accounts/lookup?accountNumber=` | Any signed-in user | Finds the transfer recipient. The owner's name is masked. |
| GET | `/accounts/{id}/balance-at?at=2026-12-01T00:00:00Z` | Administrator, owner | The balance at a past moment, computed from the ledger. |

### Transactions

| Method | Path | Who | Description |
|---|---|---|---|
| POST | `/transactions/deposits` | Administrator, owner | Body: `accountId`, `amount`, optional `description`. |
| POST | `/transactions/withdrawals` | Administrator, owner | Body: `accountId`, `amount`, optional `description`. |
| POST | `/transactions/transfers` | Administrator, owner of the source account | Body: `fromAccountId`, `toAccountNumber`, `amount`, optional `description`. |
| GET | `/transactions/{id}` | Administrator, either party | Transaction detail and ledger entries. A customer sees only the entry for their own account. |
| GET | `/accounts/{id}/transactions` | Administrator, owner | Account history. Filters: `from`, `to`, `type`, `status`, `minAmount`, `maxAmount`. `minAmount` and `maxAmount` take at most 17 digits before and 2 after the decimal point. Sorting: `createdAt`, `amount`. |
| GET | `/transactions` | Administrator | All transactions, with the same filters and an optional `accountId`. |

A successful money movement returns `201 Created`. A repeat with the same key returns `200 OK` and `Idempotent-Replayed: true`.

### Reports

If `accountId` is given, the report covers that account (administrator or the account's owner). If it is not given, the report is institution-wide and only an administrator can see it. If no dates are given, the last 30 days are used; a range of at most two years can be requested.

| Method | Path | Description |
|---|---|---|
| GET | `/reports/summary?accountId=&from=&to=` | Per currency: total money in, money out, net, transfer volume and status counts. For an account, money in is money that arrived in the account. Institution-wide, money in is deposits and money out is withdrawals. |
| GET | `/reports/periodic?period=DAILY\|WEEKLY\|MONTHLY&accountId=&from=&to=` | The same totals broken down by day, week (starting on Monday) or month. |
| GET | `/reports/accounts/{id}/statement?from=&to=&page=&size=` | Account statement: opening balance carried forward, total in and out, closing balance, the number of failed attempts in the period, and lines with a running balance. |
| GET | `/reports/status-statistics?accountId=&from=&to=` | Total, successful, failed and pending counts per transaction type, the success rate, and the failure reasons. |

### Administration

| Method | Path | Description |
|---|---|---|
| GET | `/admin/reconciliation` | Compares balances and records against the ledger. Returns a `consistent` field and a list of every inconsistency found. |
| GET | `/admin/audit-log?subjectType=&subjectId=&page=&size=` | The audit log of customer and account changes, newest first. `subjectType`: `CUSTOMER` or `ACCOUNT`. |

## Example flow

```bash
TOKEN=$(curl -s localhost:8080/api/v1/auth/login -H 'Content-Type: application/json' \
  -d '{"username":"ayse","password":"ayse12345"}' | jq -r .accessToken)
```

```bash
curl -s localhost:8080/api/v1/transactions/transfers \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -H "Idempotency-Key: $(uuidgen)" \
  -d '{"fromAccountId": 4, "toAccountNumber": "1000000004", "amount": "250.00", "description": "Kira"}'
```

Response:

```json
{
  "id": "01a257ed-c267-7731-9bdb-2ca296d02fc4",
  "referenceNo": "TRX20261209-00000004",
  "type": "TRANSFER",
  "status": "SUCCESS",
  "amount": "250.00",
  "currency": "TRY",
  "sourceAccountNumber": "1000000001",
  "targetAccountNumber": "1000000004",
  "description": "Kira",
  "failureCode": null,
  "failureReason": null,
  "createdAt": "2026-12-09T09:12:44.120Z",
  "completedAt": "2026-12-09T09:12:44.131Z"
}
```

---

<a id="turkce"></a>

# API rehberi

[English version above](#english).

Tüm uç noktalar `/api/v1` altındadır. Çalışan uygulamada etkileşimli doküman `/swagger-ui.html` adresindedir, makinece okunur şema `/v3/api-docs` adresinde ve bu klasördeki [openapi.json](openapi.json) dosyasındadır.

## Genel kurallar

- **Kimlik doğrulama.** `POST /auth/login` dışındaki tüm uç noktalar `Authorization: Bearer <token>` ister.
- **Tutarlar.** İstekte ve yanıtta ondalık metin olarak taşınır: `"1250.50"`. En fazla iki ondalık basamak, sıfırdan büyük olmalı.
- **Idempotency.** Para hareketi yapan üç POST isteği `Idempotency-Key` başlığı ister (8 ile 100 karakter arası harf, rakam, `-` veya `_`; UUID önerilir). Aynı anahtarla tekrarlanan istek ilk sonucu döner.
- **Tarihler.** Filtrelerdeki `from` ve `to` takvim günüdür (`2026-12-01`), iki uç da dahildir ve İstanbul saatine göre yorumlanır. Tarihler ve `balance-at` isteğindeki `at` anı 1900-01-01 ile 9999-12-31 arasında olmalıdır, dışındaki değerler `VALIDATION_FAILED` döner. Yanıtlardaki zaman damgaları UTC ISO-8601'dir.
- **Sayfalama.** `page` (0'dan başlar; `page` × `size` 2147483647'yi aşamaz), `size` (1 ile 100 arası), `sort` ve `direction` (`ASC`, `DESC`). Yanıt: `content`, `page`, `size`, `totalElements`, `totalPages`.
- **Dil.** `Accept-Language` başlığı (`tr`, `en`, `es`) doğrulama hatalarındaki alan mesajlarının dilini belirler. Başlık yoksa veya başka bir dil istenirse İngilizce döner. `code` ve `detail` dilden bağımsızdır, istemci gösterilecek metni koda göre seçer.
- **İstek kimliği.** Her yanıt bir `X-Request-Id` başlığı taşır. Hata bildirirken bu değeri paylaşmak logları bulmayı kolaylaştırır.

## Hata biçimi

```json
{
  "title": "INSUFFICIENT_FUNDS",
  "status": 422,
  "detail": "Account 1000000001 balance is not sufficient for 5000.00",
  "instance": "/api/v1/transactions/withdrawals",
  "code": "INSUFFICIENT_FUNDS",
  "timestamp": "2026-12-09T09:30:00Z",
  "requestId": "7f1c2b9e-...",
  "transaction": { "referenceNo": "TRX20261209-00000008", "status": "FAILED", "...": "..." },
  "replayed": false
}
```

| HTTP | Kod | Anlamı |
|---|---|---|
| 400 | `VALIDATION_FAILED` | Alan doğrulaması başarısız. `errors` dizisi alan ve mesajı listeler. |
| 400 | `MALFORMED_REQUEST` | Gövde okunamadı. |
| 400 | `IDEMPOTENCY_KEY_MISSING` | Para hareketi isteğinde `Idempotency-Key` yok. |
| 400 | `BAD_REQUEST` | URL API'ye ulaşmadan reddedildi, örneğin `//` veya `;` içeriyor. |
| 401 | `UNAUTHORIZED`, `INVALID_CREDENTIALS` | Token yok, geçersiz veya süresi dolmuş, ya da giriş bilgisi hatalı. |
| 403 | `FORBIDDEN` | Kaynak başka bir müşteriye ait veya işlem yöneticiye özel. |
| 404 | `CUSTOMER_NOT_FOUND`, `ACCOUNT_NOT_FOUND`, `TRANSACTION_NOT_FOUND` | Kayıt yok. |
| 404 | `NOT_FOUND` | Böyle bir uç nokta yok. |
| 405 | `METHOD_NOT_ALLOWED` | Yol bu HTTP yöntemini desteklemiyor. `Allow` başlığı desteklenenleri listeler. |
| 406 | `NOT_ACCEPTABLE` | `Accept` başlığı API'nin üretemediği bir biçim istiyor. |
| 409 | `EMAIL_ALREADY_EXISTS`, `USERNAME_ALREADY_EXISTS` | Tekil alan çakışması. |
| 409 | `TRANSACTION_IN_PROGRESS` | Aynı anahtarla gelen ilk istek hâlâ işleniyor. |
| 409 | `CONCURRENT_MODIFICATION` | Kayıt aynı anda başka bir istekle değişti. |
| 415 | `UNSUPPORTED_MEDIA_TYPE` | Gövde desteklenen bir biçimde değil; `Content-Type: application/json` gönderin. |
| 422 | `IDEMPOTENCY_KEY_REUSED` | Anahtar daha önce farklı bir istekle kullanılmış. |
| 422 | `SAME_ACCOUNT` | Kaynak ve hedef hesap aynı. İşlem kaydı oluşmaz. |
| 422 | `INSUFFICIENT_FUNDS`, `ACCOUNT_INACTIVE`, `CURRENCY_MISMATCH`, `AMOUNT_LIMIT_EXCEEDED` | İş kuralı reddetti. İşlem FAILED olarak kaydedildi, gövdede `transaction` var. |
| 429 | `TOO_MANY_REQUESTS` | nginx kenar katmanındaki hız sınırı aşıldı: girişte IP başına dakikada 10 deneme. `Retry-After` başlığına göre bekleyip yeniden deneyin. |
| 500 | `INTERNAL_ERROR` | Beklenmeyen sunucu hatası. Para hareketinde ilk yanıtta `transaction` yoktur ve paranın hareket edip etmediği bilinmez. Aynı anahtarla tekrar gönderin, kaydedilen sonuç döner (başarılıysa 200, FAILED ise gövdede `transaction`). Yeni anahtar ancak FAILED sonuç görüldükten sonra kullanılmalıdır. |
| 503 | `LOCK_TIMEOUT` | Hesap çok meşgul. İşlem FAILED kaydedildi, yeni bir anahtarla yeniden denenebilir. |
| 503 | `PROCESSING_TIMEOUT` | Bekleyen işlem zaman aşımına kadar tamamlanmadı ve FAILED kapatıldı, para hareket etmedi. Gövdede `transaction` vardır, yeni bir anahtarla yeniden denenebilir. |

## Uç noktalar

### Kimlik doğrulama

| Yöntem | Yol | Açıklama |
|---|---|---|
| POST | `/auth/login` | Kullanıcı adı ve şifreyle token alır. |
| GET | `/auth/me` | Oturumdaki kullanıcı. |

### Müşteriler

| Yöntem | Yol | Kim | Açıklama |
|---|---|---|---|
| POST | `/customers` | Yönetici | Müşteri ve giriş bilgisi oluşturur. |
| GET | `/customers?q=&page=&size=&sort=&direction=` | Yönetici | Ad, soyad veya e-postayla arar. Sıralama: `createdAt`, `lastName`, `email`. |
| GET | `/customers/me` | Müşteri | Kendi profili. |
| GET | `/customers/{id}` | Yönetici, sahibi | Müşteri detayı. |
| PUT | `/customers/{id}` | Yönetici, sahibi | Ad, soyad, e-posta, telefon günceller. |

### Hesaplar

| Yöntem | Yol | Kim | Açıklama |
|---|---|---|---|
| POST | `/customers/{id}/accounts` | Yönetici, sahibi | Hesap açar. Gövde: `currency` (`TRY`, `USD`, `EUR`), isteğe bağlı `name`. |
| GET | `/customers/{id}/accounts` | Yönetici, sahibi | Müşterinin hesapları ve bakiyeleri. |
| GET | `/accounts/{id}` | Yönetici, sahibi | Hesap detayı ve güncel bakiye. |
| PATCH | `/accounts/{id}/status` | Yönetici | Gövde: `{"status": "ACTIVE"}` veya `"PASSIVE"`. Pasif hesapta para hareketi yapılamaz. |
| GET | `/accounts/lookup?accountNumber=` | Oturum açmış herkes | Transfer alıcısını bulur. Sahip adı maskelenir. |
| GET | `/accounts/{id}/balance-at?at=2026-12-01T00:00:00Z` | Yönetici, sahibi | Geçmiş bir andaki bakiye, defterden hesaplanır. |

### İşlemler

| Yöntem | Yol | Kim | Açıklama |
|---|---|---|---|
| POST | `/transactions/deposits` | Yönetici, sahibi | Gövde: `accountId`, `amount`, isteğe bağlı `description`. |
| POST | `/transactions/withdrawals` | Yönetici, sahibi | Gövde: `accountId`, `amount`, isteğe bağlı `description`. |
| POST | `/transactions/transfers` | Yönetici, kaynak hesabın sahibi | Gövde: `fromAccountId`, `toAccountNumber`, `amount`, isteğe bağlı `description`. |
| GET | `/transactions/{id}` | Yönetici, taraflardan biri | İşlem detayı ve defter kayıtları. Müşteri yalnızca kendi hesabının kaydını görür. |
| GET | `/accounts/{id}/transactions` | Yönetici, sahibi | Hesap geçmişi. Filtreler: `from`, `to`, `type`, `status`, `minAmount`, `maxAmount`. `minAmount` ve `maxAmount` ondalık ayırıcıdan önce en fazla 17, sonra en fazla 2 basamak alır. Sıralama: `createdAt`, `amount`. |
| GET | `/transactions` | Yönetici | Tüm işlemler, aynı filtrelerle ve isteğe bağlı `accountId` ile. |

Başarılı para hareketi `201 Created` döner. Aynı anahtarla tekrarı `200 OK` ve `Idempotent-Replayed: true` döner.

### Raporlar

`accountId` verilirse rapor o hesabı kapsar (yönetici veya hesabın sahibi). Verilmezse kurum geneli rapordur ve yalnızca yönetici görebilir. Tarih verilmezse son 30 gün kullanılır, en fazla iki yıllık aralık istenebilir.

| Yöntem | Yol | Açıklama |
|---|---|---|
| GET | `/reports/summary?accountId=&from=&to=` | Para birimi başına toplam giriş, çıkış, net, transfer hacmi ve durum sayıları. Hesapta giriş, hesaba gelen paradır. Kurum genelinde giriş para yatırma, çıkış para çekmedir. |
| GET | `/reports/periodic?period=DAILY\|WEEKLY\|MONTHLY&accountId=&from=&to=` | Gün, hafta (pazartesi başlar) veya ay kırılımında aynı toplamlar. |
| GET | `/reports/accounts/{id}/statement?from=&to=&page=&size=` | Hesap ekstresi: devreden bakiye, toplam giren ve çıkan, kapanış bakiyesi, dönemdeki başarısız deneme sayısı ve yürüyen bakiyeli satırlar. |
| GET | `/reports/status-statistics?accountId=&from=&to=` | İşlem türüne göre toplam, başarılı, başarısız ve bekleyen sayıları, başarı oranı ve başarısızlık nedenleri. |

### Yönetim

| Yöntem | Yol | Açıklama |
|---|---|---|
| GET | `/admin/reconciliation` | Bakiyeleri ve kayıtları defterle karşılaştırır. `consistent` alanı ve bulunan her tutarsızlığın listesi döner. |
| GET | `/admin/audit-log?subjectType=&subjectId=&page=&size=` | Müşteri ve hesap değişikliklerinin denetim kaydı, en yeni önce. `subjectType`: `CUSTOMER` veya `ACCOUNT`. |

## Örnek akış

```bash
TOKEN=$(curl -s localhost:8080/api/v1/auth/login -H 'Content-Type: application/json' \
  -d '{"username":"ayse","password":"ayse12345"}' | jq -r .accessToken)
```

```bash
curl -s localhost:8080/api/v1/transactions/transfers \
  -H "Authorization: Bearer $TOKEN" -H 'Content-Type: application/json' \
  -H "Idempotency-Key: $(uuidgen)" \
  -d '{"fromAccountId": 4, "toAccountNumber": "1000000004", "amount": "250.00", "description": "Kira"}'
```

Yanıt:

```json
{
  "id": "01a257ed-c267-7731-9bdb-2ca296d02fc4",
  "referenceNo": "TRX20261209-00000004",
  "type": "TRANSFER",
  "status": "SUCCESS",
  "amount": "250.00",
  "currency": "TRY",
  "sourceAccountNumber": "1000000001",
  "targetAccountNumber": "1000000004",
  "description": "Kira",
  "failureCode": null,
  "failureReason": null,
  "createdAt": "2026-12-09T09:12:44.120Z",
  "completedAt": "2026-12-09T09:12:44.131Z"
}
```
