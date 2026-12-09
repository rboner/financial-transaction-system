# Finansal İşlem ve Para Transferi Sistemi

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
| `MoneyMovementIntegrationTest` | Başarılı işlemler, başarısız işlemlerin kaydedilip bakiyeye dokunmaması, tek işlem sınırına eşit tutarın kabul edilmesi, işlem numarasındaki tarihin İstanbul gününe göre atılması, idempotency ve anahtarın kullanıcıya özel olması, yetki, beklenmeyen bir kayıt hatasında işlemin `INTERNAL_ERROR` ile FAILED kaydedilip aynı anahtarla tekrar gönderilince bu sonucun dönmesi |
| `PendingTransactionSweeperIntegrationTest` | Zaman aşımını geçen PENDING işlemin `PROCESSING_TIMEOUT` ile FAILED kapatılması, tam sınırdaki işleme dokunulmaması, çalışan bir işlemin kilitlediği satırın atlanması, aynı anahtarın kapanan sonucu döndürmesi |
| `BalanceAtIntegrationTest` | Geçmiş bir andaki bakiyeye tam o anda yapılan kaydın dahil olması, müşteri ve kasa hesabında, kaydı olmayan kasa hesabında iki ondalıklı sıfır dönmesi |
| `HistoryProtectionIntegrationTest` | Defter ve işlem kayıtlarının SQL ile bile değiştirilememesi |
| `ReportIntegrationTest` | Günlük, haftalık ve aylık kırılımlar, İstanbul saatine göre gün sınırı, ekstre bakiye denklemi, ekstrenin sorguları arasında commit olan bir para yatırmanın denklemi bozmaması, başarısız denemelerin hem gelen hem giden tarafta sayılması, hesap kapsamlı her raporun yetkisiz kullanıcıya `FORBIDDEN` dönmesi |
| `ReconciliationIntegrationTest` | Tutarlı defterin geçmesi, dışarıdan değiştirilen bakiyenin yakalanması, gece görevinin salt okunur `REPEATABLE READ` transaction içinde çalışması |
| `AuditLogIntegrationTest` | Hesap açma ve durum değişikliğinin yapanla birlikte, müşteri kaydının kişisel veri olmadan kaydedilmesi, aynı durumun tekrar verilmesinin değişiklik sayılmaması, denetim kayıtlarının değiştirilip silinememesi |
| `MovementMetricsIntegrationTest` | Biten para hareketlerinin tür, durum ve hata koduna göre sayılması, kayıt süresinin ölçülmesi |
| `ApiIntegrationTest` | HTTP sözleşmesi: durum kodları, hata gövdesi, token'ı olmayan veya geçersiz olan isteğe hata gövdeli 401 dönmesi, başlıklar, JSON biçimi, alan hatalarının `Accept-Language` diline göre (tr, en, es, diğerleri İngilizce) dönmesi, geçmiş filtresinde `from` ve `to` günlerinin İstanbul saatine göre iki uçta da dahil olması, reddedilen transferin alıcısının gönderenin bakiyesini görmemesi, işlem detayında her tarafın yalnızca kendi defter kaydını görmesi ve kasa kaydının müşteriden gizlenmesi, tekrarlanan e-posta veya kullanıcı adının 409, benzersizlik dışındaki bir kısıt ihlalinin 500 dönmesi |
| `UserJourneyIntegrationTest` | Yalnızca HTTP üzerinden tek bir kullanıcı yolculuğu: müşteri oluşturma, giriş, hesap, para hareketi, ekstre, mutabakat |
| `OpenApiContractIntegrationTest` | Çalışan API'nin `docs/openapi.json` sözleşmesiyle aynı olması. Bilinçli bir değişiklikte `target/openapi.json` sözleşmenin üzerine kopyalanır |
| `DatabaseSafeguardsIntegrationTest` | Her bağlantıda sorgu zaman aşımının ve boşta kalan transaction sınırının uygulanması |
| `ModuleBoundaryTest` | Modüller arası bağımlılıkların döngüsüz ve tek yönlü olması |
| Birim testleri | Tutar parmak izi, filtre doğrulaması, sayfalama sınırları, işlem kurallarının sınır değerleri (limite eşit tutar, bakiyeye eşit tutar), İstanbul gün sınırı, isim maskeleme, müşteri profili, şifrenin loglara düşmemesi |

Arayüz testleri Vitest ile çalışır. Tutarların her dilin biçimiyle (Türkçe ve İspanyolcada "1.250,50", İngilizcede "1,250.50") doğru okunduğunu, İngilizce ve İspanyolca çeviri dosyalarının Türkçe kaynakla aynı anahtarlara, dilin gerektirdiği çoğul biçimlerine ve aynı değişkenlere sahip olduğunu, hangi hatalardan sonra aynı idempotency anahtarıyla yeniden göndermenin önerildiğini, bir zaman damgasının İstanbul gününe göre tarihlendiğini (`formatInstantDate`) ve temadaki her renkli metin ile rozet çiftinin açık ve koyu modda WCAG AA kontrastını (4,5:1) geçtiğini doğrular:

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
| `ADMIN_USERNAME`, `ADMIN_PASSWORD` | `admin`, `admin12345` | Hiç yönetici yoksa ilk açılışta oluşturulan hesap |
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
docs/                 mimari doküman, API rehberi, OpenAPI çıktısı
scripts/              örnek veri betiği
```
