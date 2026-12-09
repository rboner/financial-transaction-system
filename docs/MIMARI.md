# Mimari ve teknik tercihler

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
- Arayüz her form açılışında yeni bir anahtar üretir ve formu kapatana kadar aynı anahtarı kullanır. Bağlantı koparsa kullanıcının "Tekrar gönder" demesi güvenlidir.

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

Raporlar tek bir SQL sorgusuyla toplanır: `SUM(...) FILTER (WHERE ...)` aynı tarama içinde giriş, çıkış ve durum sayılarını hesaplar. Uygulamaya yalnızca sonuç satırları gelir, işlemler belleğe yüklenmez. Sistem geneli toplamlar para birimine göre ayrılır, çünkü TL ile doları toplamak anlamsızdır. Rapor, ekstre ve işlem detayı sorguları salt okunur bir `REPEATABLE READ` transaction içinde çalışır, böylece bir ekstrenin devreden bakiyesi, toplamları ve satırları aynı anlık görüntüden gelir.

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

**Kenar katmanı.** nginx uygulamanın önündeki geçittir. Giriş denemelerini IP başına dakikada 10 ile sınırlar ve kaba kuvvetle şifre denemeyi yavaşlatır. Genel API'ye daha gevşek bir sınır koyar. Aşımda problem+json biçiminde 429 döner. Her isteğe bir istek kimliği atar.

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
- Biten para hareketleri tür, durum ve hata koduna göre sayılır, kayıt süresi ölçülür. Metrikler ve sağlık sinyalleri ayrı bir yönetim portunda (8081) Prometheus biçiminde yayınlanır. Hazırlık sinyali veritabanını da kapsar ve Compose arayüzü backend hazır olmadan başlatmaz.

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

- **Katmanlar.** Ham renk skalaları (`theme/constants.ts`), rol tablosu (`theme/tokens.ts`: her renk için açık ve koyu modda zayıf, dolgu ve güçlü tonlar), açık ve koyu paletler (`theme/palette.ts`) ve yalnızca renkle ilgili küçük bileşen ayarları (`theme/components.ts`).
- **Okunabilirlik.** Dolgu rengi üzerine yazılan etiketin beyaz mı siyah mı olacağı ve renkli metnin hangi tonda olacağı WCAG AA (4,5:1) kontrastına göre hesaplanır, elle seçilmez.
- **Anlam.** Hesaptan çıkan para `error.text`, giren para `success.text` ile gösterilir. Rozetler `palette.tag` çiftlerini kullanır. Böylece koyu modda renkler kendiliğinden doğru ton alır.
- **Görünüm.** Açık, koyu veya sistem tercihi Zustand ile tutulur ve tarayıcıda saklanır.
- **Para hareketi formu.** Her form açılışında bir idempotency anahtarı üretilir, bağlantı koparsa aynı anahtarla yeniden gönderilir. Tutar, seçilen dilin biçimiyle yazılır.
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

