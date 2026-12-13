# Stitch ile ekran yenileme

Bu klasör Hesap Defteri'nin ekranlarını Google Stitch'te yeniden tasarlamak için gerekenleri içerir:

| Dosya | Ne işe yarar |
|---|---|
| `DESIGN.md` | Kurumsal kimlik ve tasarım sistemi. Stitch'e içe aktarılır (İngilizce, Stitch'in DESIGN.md biçiminde) |
| `prompts.md` | Stitch'e sırayla yapıştırılacak prompt'lar: 5 grup, 9 durum varyantı, tutarlılık ve koyu tema prompt'ları |
| `logo-mark-light.png`, `logo-mark-dark.png` | Logo işareti, Stitch'e görsel olarak yüklemek için |
| `logo-mark.svg`, `favicon.svg` | Uygulamada kullanılacak vektör logo ve favicon |

Prompt'lar İngilizce, ekran metinleri Türkçe. Google, Stitch'e isteğin İngilizce yazılmasını öneriyor. Arayüz dili ise ayrıca belirtilmezse İngilizceye kayıyor. Bu yüzden her prompt "bütün metinler Türkçe, tırnak içindeki gibi" kuralını tekrarlıyor.

## Nasıl kullanılır

1. Stitch'te yeni bir proje açın, platform olarak Web seçin.
2. **Edit Theme**'de temayı kilitleyin. Google bunu ilk ekrandan önce yapmayı öneriyor, sonradan tema değiştirmek ekranları bozuyor:
   - Color mode: **Light**
   - Headline font: **Archivo Narrow**, body font: **Source Sans 3**, label font: **Source Sans 3**
   - Roundness: **4** (ROUND_FOUR)
   - Custom color: **#155A6B**, variant: **Fidelity**
   - Override primary **#155A6B**, secondary **#46565D**, tertiary **#A86F0C**, neutral **#57666D**
3. `DESIGN.md`'yi projeye içe aktarın. Import seçeneği yoksa içeriğini ilk mesaja ekleyin.
4. Logonun birebir çıkması için `logo-mark-light.png`'yi ilk prompt'la birlikte görsel olarak yükleyin.
5. `prompts.md`'deki grupları sırayla gönderin (1'den 5'e). Her grup bir mesaj. 5. grupta cihazı Mobile'a çevirin.
6. Durum varyantları için ilgili ekranı kopyalayıp prompt'u kopyaya gönderin. Her prompt tek bir değişiklik yapar.
7. Ekranlar birbirinden farklılaşırsa, etkilenen ekranları Shift ile seçip tutarlılık prompt'unu gönderin.
8. Açık tema bittiyse koyu temayı ayrı bir proje kopyasında üretin (Stitch tema başına tek renk modu tutuyor).
9. Dışa aktarma: her ekran `< >` simgesinden HTML + Tailwind olarak ya da Figma'ya kopyalanarak alınır. Uygulamaya taşırken renkler `frontend/src/theme` token'larına, ölçüler MUI bileşen ayarlarına çevrilir.

## Ekran listesi

Toplam **23 ana ekran** ve **9 durum varyantı**. Her ekran uygulamada bugün olan bir sayfaya, diyaloğa ya da duruma karşılık geliyor. Kodda karşılığı olmayan ekran (gösterge paneli, PDF ekstre, şifre sıfırlama gibi) eklenmedi.

### Müşteri (masaüstü)

| # | Ekran | Rota | İçerik |
|---|---|---|---|
| 1 | Giriş | her yol, oturum yokken | Sol: petrol marka paneli, slogan, iki satırlık defter örneği. Sağ: dil seçici, kullanıcı adı, şifre, "Giriş yap" |
| 2 | Hesaplarım | `/hesaplar` | Para birimi başına toplamlar, "Hesap aç", hesap satırları (ad, hesap no, bakiye, gerekirse "Pasif") |
| 3 | Hesap detayı, İşlem geçmişi | `/hesaplar/:id` | Bakiye (çift çizgili), Para gönder / yatır / çek, hesap bilgileri, 7 filtre, Tarih / İşlem / Karşı hesap / Çıkan / Giren / Durum tablosu, sayfalama |
| 4 | Hesap detayı, Hesap ekstresi | aynı sayfa, 2. sekme | Tarih aralığı, devreden / giren / çıkan / kapanış şeridi, yürüyen bakiyeli tablo |
| 5 | Raporlar | `/raporlar` | Hesap, tarih ve kırılım filtresi, 5'li toplam şeridi, Giren/Çıkan grafiği, başarı oranı tablosu |
| 6 | Para gönder | diyalog | Alıcı hesap no (canlı alıcı adı), tutar, açıklama, Vazgeç / Gönder |
| 7 | İşlem detayı | sağ çekmece | İşlem bilgileri ve "Defter kaydı" T-hesabı (Borç / Alacak, denge ekseni) |
| 8 | Yeni hesap | diyalog | Para birimi (TRY / USD / EUR), hesap adı, "Hesabı aç" |
| 9 | Profilim | `/profil` | Ad, soyad, e-posta, telefon, "Bilgileri kaydet", kaydedildi mesajı |

### Yönetim (masaüstü)

| # | Ekran | Rota | İçerik |
|---|---|---|---|
| 10 | Müşteriler | `/musteriler` | Arama, Ad soyad / E-posta / Telefon / Kayıt tarihi tablosu, sayfalama, "Müşteri ekle" |
| 11 | Müşteri detayı | `/musteriler/:id` | Hesaplar listesi, "Hesap aç", satır içi müşteri bilgileri formu |
| 12 | Yeni müşteri | diyalog | Ad, soyad, e-posta, telefon, kullanıcı adı, geçici şifre |
| 13 | Tüm işlemler | `/islemler` | 7 filtre, Tarih / İşlem no / Tür / Gönderen / Alıcı / Tutar / Durum tablosu |
| 14 | Mutabakat | `/mutabakat` | Sonuç bandı, 4 kontrol, para birimi pozisyonları (toplam sıfır), "Yeniden kontrol et" |
| 15 | Denetim kaydı | `/denetim` | Kayıt türü ve no filtresi, Zaman / İşlem / Kayıt / Ayrıntı / Yapan tablosu |
| 16 | Raporlar (kurum) | `/raporlar` | Para birimi başına toplam şeritleri, para birimi seçicili grafik, başarısızlık nedenleri |
| 17 | Hesap detayı, yönetici, pasif | `/hesaplar/:id` | "Müşteriye dön", kapalı para butonları, "Aktifleştir", bilgi bandı |
| 18 | Mutabakat, tutarsızlık | `/mutabakat` | Kırmızı sonuç bandı, "Kaldı" kontrolleri, sıfır olmayan defter toplamı |
| 19 | İşlem detayı, başarısız | sağ çekmece | "Neden" satırı, T-hesap yerine "deftere kayıt yazılmadı" uyarısı |

### Mobil

| # | Ekran |
|---|---|
| 20 | Giriş |
| 21 | Hesaplarım |
| 22 | Hesap detayı (filtreler "Filtrele" düğmesinin arkasında, işlemler satır kartı olarak) |
| 23 | Para gönder (tam ekran) |

### Durum varyantları

Para yatır / çek diyaloğu, gönderim başarılı, kaydedilmiş başarısızlık, sonuç belirsiz ("Tekrar gönder"), alıcı bulunamadı, Hesaplarım boş, filtreye uyan işlem yok, müşteri tarafında pasif hesap, giriş hatası.

## Kurumsal kimlik: Mizan

Üç ayrı kimlik yönü hazırlandı ve puanlandı. "Mizan" kazandı (43/50). Diğer ikisinden (Çift Çizgi 38, Denge Ekseni 36) iyi fikirler eklendi.

**Fikir.** Mizan muhasebede borç ile alacağın buluştuğu tablo, kelime olarak da terazi demek. Hesap Defteri kendini bir girişim gibi değil, iyi işleyen bir kamu kurumu gibi sunar: kesin, sakin, denetlenebilir. Kartlar yerine çizgili tablolar kullanılır. Renk olarak tek bir petrol mavisi mürekkep, zemin olarak serin kurşuni bir kâğıt seçildi.

**Logo.** Kare köşeli üç dikdörtgen: üstte bir kiriş, altında eşit boyda iki sütun. Sol sütun dolu, sağ sütun içi boş. Hem bir T-hesap hem bir terazi gibi okunur. Sütunlar hiçbir zaman farklı boyda çizilmez, çünkü defter denktir. Yazı "Hesap Defteri", Archivo Narrow 600 ile ve sadece baş harfleri büyük yazılır.

**Renkler (açık tema).**

| Rol | Renk |
|---|---|
| Zemin | #F3F5F6 |
| Panel | #FFFFFF |
| Tablo başlığı, filtre bandı | #E8ECEE |
| Çizgi | #D3DADD |
| Mürekkep (metin, tutarlar) | #14232A |
| Petrol (ana renk) | #155A6B |
| Denge ekseni (yalnızca çizgi) | #A86F0C |
| Başarı / Giren | #1B6A42 |
| Hata | #B3261E |
| Bekleme | #8A5200 |
| Bilgi | #1E4E9A |

Bütün metin renkleri arka planlarına karşı en az 4,5:1 kontrast veriyor (WCAG formülüyle hesaplandı). Koyu tema token'ları `DESIGN.md`'de.

**Yazı tipleri.**
- Archivo Narrow 600: yalnızca başlıklar.
- Source Sans 3: arayüz ve bütün tutarlar. Tutarlarda sabit genişlikli rakamlar kullanılır.
- JetBrains Mono: hesap no ve işlem no.

Üçü de Stitch'in font listesinde ve Türkçe karakterleri (latin-ext) destekliyor.

**Defter işaretleri.** Bunlar yalnızca paranın gösterildiği yerlerde kullanılır:
- Çıkan ile Giren sütunları arasında ve T-hesabın ortasında 2px'lik bir aşı sarısı çizgi, yani denge ekseni.
- Toplamların ve ana bakiyenin altında çift çizgi.
- İşlem no ve hesap no mono yazı tipiyle.

**Ses.** Resmi "siz" ve sade Türkçe. Buton metinleri fiille başlar. Para hareket ettiğinde tutar ve işlem no birlikte verilir. Ünlem ve emoji kullanılmaz.

## Bugünkü arayüzden farklar

Tasarım bu noktalarda mevcut uygulamayı değiştiriyor. Uygulamaya taşırken bunlar kod değişikliği demek:

- **Müşteri gezinmesi.** Müşteri tarafında yan menü yerine üst çubuk var: logo, "Hesaplarım", "Raporlar" ve kullanıcı menüsü. Görünüm, dil, Profilim ve çıkış kullanıcı menüsüne taşınıyor. Yönetim tarafı 240px yan menüde kalıyor.
- **Tutar renkleri.** Çıkan tutarlar artık kırmızı değil, mürekkep rengi ve "−" işaretiyle gösteriliyor. Kırmızı yalnızca hata ve başarısızlık için kullanılıyor. Giren tutarlar yeşil ve "+" işaretli. Raporlardaki Çıkan çubukları da kırmızı yerine taralı gri.
- **Başarısız denemeler.** Üstleri çizilmiyor. Satır soluk gösteriliyor, durum etiketi ve neden açıklıyor.
- **"Pasif" etiketi.** Kırmızı yerine gri ve "block" simgeli, çünkü bir hata değil.
- **Hesap listesi.** Ayrı kartlar yerine tek panelde çizgili satırlar.
- **Profil formu.** "Telefon" alanının etiketine "(isteğe bağlı)" eklendi; yönetici formuyla aynı.
- **Boş hesap listesi.** Bu duruma bir "Hesap aç" butonu eklendi.

## Bilinen sınırlar

- **Prompt uzunluğu.** Stitch'in resmi bir uzunluk sınırı bulunamadı. Bir kullanıcı 5.000 karakterin üstünde bileşenlerin düştüğünü bildirdi. Prompt'lar bu yüzden 5.000'in altında; ilki 4.974 karakter.
- **Türkçe desteği.** Stitch'in Türkçeyi ne kadar iyi işlediğine dair resmi bir bilgi yok. İngilizce metin sızarsa `prompts.md`'deki dil düzeltme prompt'u kullanılır.
- **Ekran sayısı.** Stitch bir istekte en fazla 5 ekran üretiyor, bazen daha azını. Eksik çıkan ekran aynı grubun prompt'undan tek başına istenebilir.
- **Mobil.** Aynı projede masaüstü ve mobil ekranların karışıp karışamayacağı doğrulanmadı. Gerekirse mobil için ayrı proje açılıp aynı `DESIGN.md` içe aktarılır.
- **Logo.** Stitch logoyu tarif üzerinden yaklaşık çizebilir. Birebir sonuç için PNG'yi yükleyin ya da dışa aktarımdan sonra `logo-mark.svg` ile değiştirin.
