# API rehberi

Tüm uç noktalar `/api/v1` altındadır. Çalışan uygulamada etkileşimli doküman `/swagger-ui.html` adresindedir, makinece okunur şema `/v3/api-docs` adresinde ve bu klasördeki [openapi.json](openapi.json) dosyasındadır.

## Genel kurallar

- **Kimlik doğrulama.** `POST /auth/login` dışındaki tüm uç noktalar `Authorization: Bearer <token>` ister.
- **Tutarlar.** İstekte ve yanıtta ondalık metin olarak taşınır: `"1250.50"`. En fazla iki ondalık basamak, sıfırdan büyük olmalı.
- **Idempotency.** Para hareketi yapan üç POST isteği `Idempotency-Key` başlığı ister (8 ile 100 karakter arası harf, rakam, `-` veya `_`; UUID önerilir). Aynı anahtarla tekrarlanan istek ilk sonucu döner.
- **Tarihler.** Filtrelerdeki `from` ve `to` takvim günüdür (`2026-12-01`), iki uç da dahildir ve İstanbul saatine göre yorumlanır. Yanıtlardaki zaman damgaları UTC ISO-8601'dir.
- **Sayfalama.** `page` (0'dan başlar), `size` (1 ile 100 arası), `sort` ve `direction` (`ASC`, `DESC`). Yanıt: `content`, `page`, `size`, `totalElements`, `totalPages`.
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
| 401 | `UNAUTHORIZED`, `INVALID_CREDENTIALS` | Token yok, geçersiz veya süresi dolmuş, ya da giriş bilgisi hatalı. |
| 403 | `FORBIDDEN` | Kaynak başka bir müşteriye ait veya işlem yöneticiye özel. |
| 404 | `CUSTOMER_NOT_FOUND`, `ACCOUNT_NOT_FOUND`, `TRANSACTION_NOT_FOUND` | Kayıt yok. |
| 404 | `NOT_FOUND` | Böyle bir uç nokta yok. |
| 405 | `METHOD_NOT_ALLOWED` | Yol bu HTTP yöntemini desteklemiyor. |
| 409 | `EMAIL_ALREADY_EXISTS`, `USERNAME_ALREADY_EXISTS` | Tekil alan çakışması. |
| 409 | `TRANSACTION_IN_PROGRESS` | Aynı anahtarla gelen ilk istek hâlâ işleniyor. |
| 409 | `CONCURRENT_MODIFICATION` | Kayıt aynı anda başka bir istekle değişti. |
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
| GET | `/accounts/{id}/transactions` | Yönetici, sahibi | Hesap geçmişi. Filtreler: `from`, `to`, `type`, `status`, `minAmount`, `maxAmount`. Sıralama: `createdAt`, `amount`. |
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
