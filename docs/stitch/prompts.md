# Stitch prompts

Paste each block into Stitch as one message, in order. Each block stays under 5,000 characters, because Stitch starts dropping components above that. Batch 1 sets the rules, and every later batch refers back to a screen from an earlier one.

---

## Batch 1: Customer web app, core screens (4 screens)

```text
Design a web app called "Hesap Defteri": a calm, exact double-entry money app for retail customers in Turkey. Vibe: a well-run public utility, not a startup. Ruled ledger tables, petrol-blue ink on cool grey paper.

PLATFORM: Web, desktop-first, 1440px wide.

GLOBAL RULES (every screen, now and later):
- Light theme only. Never switch to dark mode.
- All UI text is Turkish, exactly as written in quotes below. Never invent English labels.
- Icons: Material Symbols Outlined, weight 400. Every icon sits next to a visible label.
- Money format tr-TR: "₺26.000,00", "$1.200,00". Outgoing amounts use "−" and incoming "+". Dates "10 Ara 2026 14:32".
- No illustrations, emoji, stock photos, gradients, glass, pill shapes or all-caps labels.
- Customer shell: 56px white top bar with a 1px bottom divider. Left: logo (petrol square mark: a beam above two equal columns, the right one hollow) and the wordmark "Hesap Defteri". Centre-left nav tabs "Hesaplarım", "Raporlar" (active tab: petrol text with a 3px petrol underline). Right: user menu "Ayşe Yılmaz" with a chevron. Content centred, 960px wide. Keep this top bar identical on every customer screen.

DESIGN SYSTEM (follow the project theme and DESIGN.md):
- Colors: page #F3F5F6, panels #FFFFFF, table headers and filter bars #E8ECEE, borders #D3DADD, text #14232A, primary petrol #155A6B, ochre #A86F0C for the balance axis only.
- Fonts: headings Archivo Narrow 600; UI and amounts Source Sans 3 (tabular figures); account numbers and references JetBrains Mono.
- Radius: 4px buttons and inputs, 6px panels and dialogs, 2px status chips (rectangular, never pills). Flat panels with 1px #D3DADD borders, no shadows except dialogs and drawers.
- Ledger devices: (a) the main balance figure has a 3px double rule under it; (b) in tables, a 2px ochre vertical line separates the "Çıkan" and "Giren" columns; (c) "Çıkan" amounts are ink with "−", "Giren" amounts are green with "+". Outgoing money is never red; red means failure only.
- Status chips: "Başarılı" (check_circle, green tint), "Başarısız" (cancel, red tint), "Beklemede" (schedule, amber tint), "Aktif" (check_circle, green tint), "Pasif" (block, grey).

SCREENS:

1. Giriş (sign in). Split layout. Left half: petrol #155A6B panel with the white logo and wordmark at the top, the tagline "Her kuruşun iki tarafı var. Biri çıkarken diğeri girer, toplam hep sıfırdır." in large white Archivo Narrow, under it a small two-row ledger sample in white ("Transfer, kira | −₺4.500,00 |" and "Transfer, kira | | +₺4.500,00") with an ochre vertical rule between the amount columns, and at the bottom "Bakiyeler, silinemeyen bir defterden hesaplanır.". Right half: white, 480px, language toggle "TR EN ES" top right, title "Giriş yap", text "Hesaplarınızı görmek ve işlem yapmak için oturum açın.", fields "Kullanıcı adı" and "Şifre", full-width primary button "Giriş yap". No sign-up or forgot-password links.

2. Hesaplarım. Title "Hesaplarım", under it "₺36.750,50 toplam, $1.200,00 toplam". Primary button "Hesap aç" (add icon) on the right. A single bordered panel listing accounts as ruled rows (not separate cards): name with the account number in mono below, balance right-aligned large. Rows: "Vadesiz" 1000000001 ₺26.000,00; "Birikim" 1000000002 ₺10.750,50 with chip "Pasif"; "Dolar" 1000000003 $1.200,00. Rows are clickable, with a chevron.

3. Hesap detayı, tab "İşlem geçmişi". Back link "Hesaplarım". Summary panel: account name "Vadesiz", label "Kullanılabilir bakiye", balance "₺26.000,00" at 36px with the double rule; buttons on the right: primary "Para gönder", secondary "Para yatır", "Para çek". Below, a row of facts: "Hesap no" 1000000001, "Para birimi" TRY, "Açılış" 10 Kas 2026, "Durum" chip "Aktif". Second panel: tabs "İşlem geçmişi" | "Hesap ekstresi", then a sunken filter bar: "Başlangıç", "Bitiş" (date fields), "İşlem türü" (Tümü), "Durum" (Tümü), "En az tutar", "En çok tutar", "Sıralama" (En yeni önce). Table columns: "Tarih" | "İşlem" (description with the reference in mono below) | "Karşı hesap" | "Çıkan" | "Giren" | "Durum". Rows: 10 Ara 2026 09:07 "ATM" TRX20261210-00000006, Kasa, −₺2.000,00, Başarılı; 10 Ara 2026 09:06 "Birikime aktarım", 1000000002, −₺10.000,00, Başarılı; 10 Ara 2026 09:05 "Kira payı", 1000000004, −₺4.500,00, Başarılı; 10 Ara 2026 09:01 "Maaş", Kasa, +₺42.500,00, Başarılı. Pagination "Sayfa başına 20", "1–4 / 4".

4. Hesap detayı, tab "Hesap ekstresi". Same summary panel as screen 3. Filter bar with "Başlangıç" 10 Kas 2026 and "Bitiş" 10 Ara 2026 only. A ruled KPI strip of four cells split by 1px rules: "Devreden bakiye" ₺0,00, "Toplam giren" +₺42.500,00, "Toplam çıkan" −₺16.500,00, "Kapanış bakiyesi" ₺26.000,00. Table: "Tarih" | "İşlem" | "Karşı hesap" | "Çıkan" | "Giren" | "Bakiye". First row tinted "Devreden bakiye" ₺0,00; four movement rows with running balance (₺42.500,00, ₺38.000,00, ₺28.000,00, ₺26.000,00); last row "Kapanış bakiyesi" ₺26.000,00 with a double rule under the balance.
```

---

## Batch 2: Customer reports, dialogs, drawer and profile (5 screens)

```text
Add 5 screens to the customer app. Copy the exact top bar, logo, nav tabs, fonts, colors and table style from the "Hesap detayı, İşlem geçmişi" screen. Light theme only. All text in Turkish exactly as quoted. Dialogs are 480px wide, 6px radius, white, with a soft shadow over a dimmed copy of the "Hesap detayı" screen.

5. Raporlar. Title "Raporlar", text "Hesabınızın para girişi, çıkışı ve işlem sonuçları.". Filter panel: "Hesap" (Vadesiz (1000000001)), "Başlangıç", "Bitiş", "Kırılım" (Günlük). Panel "Toplam para girişi ve çıkışı", subtitle "10 Kas 2026 ile 10 Ara 2026 arası", ruled strip: "Giren (TRY)" ₺42.500,00, "Çıkan" ₺16.500,00, "Net" ₺26.000,00, "Transfer hacmi" ₺14.500,00, "İşlem sayısı" 4 (0 başarısız). Panel "Günlük hareketler": bar chart with petrol "Giren" bars above a 2px ochre zero line and slate hatched "Çıkan" bars below it, direct labels. Panel "Başarılı ve başarısız işlemler", "Başarı oranı %100,0", thin progress bar, table "İşlem türü" | "Toplam" | "Başarılı" | "Başarısız" | "Beklemede" | "Başarı oranı" with rows "Para yatırma", "Para çekme", "Transfer".

6. Para gönder (dialog). Title "Para gönder". Context line "Vadesiz, 1000000001. Bakiye ₺26.000,00.". Field "Alıcı hesap numarası" (mono digits "1000000004", helper "Alıcı: Me**** De***"). Field "Tutar": large right-aligned amount "4.500,00" with fixed suffix "TRY", helper "Örnek: 1.250,50". Field "Açıklama (isteğe bağlı)" with "Kira payı". Actions right-aligned: text button "Vazgeç", primary button "Gönder".

7. İşlem detayı (right drawer, 480px, full height, over the dimmed history screen). Header "İşlem detayı" with a close icon button. Definition list, labels left in secondary grey, values right: "İşlem no" TRX20261210-00000004 (mono), "Tür" Transfer, "Durum" chip "Başarılı", "Tutar" ₺4.500,00, "Gönderen" 1000000001, "Alıcı" 1000000004, "Açıklama" Kira payı, "Oluşturulma" 10 Ara 2026 09:05, "Sonuçlanma" 10 Ara 2026 09:05. Section "Defter kaydı": a T-account with a 2px ink top rule and a 2px ochre vertical axis in the middle. Left column "Borç (çıkan)": ₺4.500,00, 1000000001, "Kalan bakiye ₺38.000,00". Right column "Alacak (giren)": ₺4.500,00, 1000000004, "Karşı hesap". Footer row "İki tarafın toplamı eşit" and ₺4.500,00 over a double rule. No red or green on the T-account amounts.

8. Yeni hesap (dialog over "Hesaplarım"). Title "Yeni hesap". Select "Para birimi" showing "Türk lirası (TRY)" (options "ABD doları (USD)", "Euro (EUR)"). Field "Hesap adı (isteğe bağlı)" with placeholder "Örnek: Birikim". Actions "Vazgeç", primary "Hesabı aç".

9. Profilim. Title "Profilim", text "İletişim bilgilerinizi güncel tutun.". One bordered panel with a two-column form: "Ad" Ayşe, "Soyad" Yılmaz, "E-posta" ayse@example.com, "Telefon (isteğe bağlı)" +90 532 000 00 01. A success banner "Bilgiler kaydedildi." (check_circle, green tint). Primary button "Bilgileri kaydet" bottom left.
```

---

## Batch 3: Back office, core screens (5 screens)

```text
Add 5 back-office screens for operations staff of "Hesap Defteri". Same fonts, colors, chips, table style and ledger rules as the customer screens, but denser. Light theme only. All text in Turkish exactly as quoted.

ADMIN SHELL (identical on every admin screen): 240px left sidebar on #E8ECEE. Top: logo mark, wordmark "Hesap Defteri", a 1px vertical rule and "Yönetim" in small grey text. Nav items with icons: "Müşteriler" (group), "Tüm işlemler" (receipt_long), "Raporlar" (bar_chart), "Mutabakat" (balance), "Denetim kaydı" (history_edu). Active item: #E0EDF0 fill, 3px petrol left bar, petrol text, filled icon. Sidebar bottom: segmented control "Görünüm" (Açık / Sistem / Koyu), select "Dil" (Türkçe), username "admin" with caption "Yönetici", secondary button "Çıkış yap" (logout icon). Content area: white panels on #F3F5F6, 24px padding, max 1440px. Tables: 36px sunken header row, 40px rows, 14px text, 1px row rules, amounts right-aligned tabular, references in mono.

10. Müşteriler. Title "Müşteriler", text "Müşteri kaydı oluşturun, hesaplarını ve işlemlerini yönetin.", primary button "Müşteri ekle" (add icon). Panel with a search field "Ad, soyad veya e-posta ile ara" (search icon) on a sunken band, then a table "Ad soyad" | "E-posta" | "Telefon" | "Kayıt tarihi": Ayşe Yılmaz, ayse@example.com, +90 532 000 00 01, 09 Ara 2026 14:32; Mehmet Demir, mehmet@example.com, –, 02 Ara 2026 09:10; plus 6 more realistic Turkish names. Rows clickable. Footer: "Sayfa başına 20", "1–20 / 134", first/previous/next/last icon buttons.

11. Müşteri detayı. Back link "Müşteriler". Title "Ayşe Yılmaz", text "ayse@example.com", primary button "Hesap aç". Section "Hesaplar": one bordered panel with ruled rows: "Vadesiz" 1000000001 ₺26.000,00; "Birikim" 1000000002 ₺10.750,50 with chip "Pasif"; "Dolar" 1000000003 $1.200,00. Section "Müşteri bilgileri": panel with a two-column form "Ad", "Soyad", "E-posta", "Telefon" and primary button "Bilgileri kaydet".

12. Yeni müşteri (dialog over Müşteriler, 560px). Title "Yeni müşteri". Two-column form: "Ad" | "Soyad"; "E-posta" full width; "Telefon (isteğe bağlı)" full width; "Kullanıcı adı" (helper "Harf, rakam, nokta, alt çizgi veya tire") | "Geçici şifre" (helper "En az 8 karakter"). Actions "Vazgeç", primary "Müşteriyi oluştur".

13. Tüm işlemler. Title "Tüm işlemler", text "Kurumdaki her para hareketi, başarısız denemeler dahil.". Filter band: "Başlangıç", "Bitiş", "İşlem türü", "Durum", "En az tutar", "En çok tutar", "Sıralama". Table "Tarih" | "İşlem no" | "Tür" | "Gönderen" | "Alıcı" | "Tutar" | "Durum": 09 Ara 2026 14:32, TRX20261209-00000042, Transfer, 1000000001, 1000000007, ₺8.500,00, Başarılı; 09 Ara 2026 11:02, TRX20261209-00000041, Para yatırma, Kasa, 1000000012, €1.500,00, Başarılı; 08 Ara 2026 17:45, TRX20261208-00000039, Para çekme, 1000000004, Kasa, ₺2.000,00, Başarısız (row text muted grey, not struck through); 08 Ara 2026 17:44, TRX20261208-00000038, Transfer, 1000000003, 1000000009, $250,00, Beklemede; plus 6 more rows. Pagination footer.

14. Mutabakat. Title "Mutabakat", text "Defterin kendi içinde tutarlı olduğunu doğrular. Her gece 03.00'te otomatik çalışır.", secondary button "Yeniden kontrol et" (refresh icon). Green banner "Defter tutarlı. Son kontrol 10 Ara 2026 03:00.". Panel with 4 check rows, each a green check_circle with the word "Geçti", a title and a grey detail: "Hesap bakiyeleri defterle aynı"; "Her başarılı işlemin iki tarafı eşit"; "Başarısız işlemler bakiyeye dokunmamış"; "Takılı kalan işlem yok". Panel "Para birimi pozisyonları": table "Para birimi" | "Müşteri bakiyeleri" | "Kasa hesabı" | "Defter toplamı": TRY ₺1.284.350,25 | −₺1.284.350,25 | ₺0,00; USD $42.100,00 | −$42.100,00 | $0,00; EUR €18.750,50 | −€18.750,50 | €0,00. Each "Defter toplamı" has a check icon and a double rule under the column. Footnote "Müşterilere yatırılan her lira kasa hesabından çıkmış görünür. Bu yüzden iki sütunun toplamı sıfır olmalı.".
```

---

## Batch 4: Back office, remaining screens and states (5 screens)

```text
Add 5 more back-office screens. Copy the exact admin sidebar, fonts, colors, chips and table style from the "Tüm işlemler" screen. Light theme only. All text in Turkish exactly as quoted.

15. Denetim kaydı. Title "Denetim kaydı", text "Müşteri ve hesaplarda kimin neyi, ne zaman değiştirdiği. Kayıtlar silinemez.". Filter band: select "Kayıt türü" (Tümü), field "Müşteri no veya hesap no". Table "Zaman" | "İşlem" | "Kayıt" | "Ayrıntı" | "Yapan": 10 Ara 2026 09:14, Hesap durumu değişti, chip "Hesap" + 1000000012 (mono), Aktif → Pasif, admin; 09 Ara 2026 16:02, Hesap açıldı, Hesap 1000000012, Müşteri 12, EUR, admin; 09 Ara 2026 15:58, Müşteri bilgileri güncellendi, chip "Müşteri" + 12, empty, admin; 09 Ara 2026 15:40, Müşteri oluşturuldu, Müşteri 12, empty, admin. Rows are not clickable. Pagination "Sayfa başına 50".

16. Raporlar (kurum). Title "Raporlar", text "Kurum genelinde para girişi, çıkışı ve işlem sonuçları.". Filter panel "Başlangıç", "Bitiş", "Kırılım" (Günlük), no account select. Panel "Toplam para girişi ve çıkışı", "10 Kas 2026 ile 10 Ara 2026 arası", one ruled strip per currency: TRY "Yatırılan" ₺2.450.000,00, "Çekilen" ₺1.165.649,75, "Net" ₺1.284.350,25, "Transfer hacmi" ₺612.300,00, "İşlem sayısı" 1.284 (37 başarısız); a smaller USD strip. Panel "Günlük hareketler" with a currency toggle "TRY USD EUR" and the Giren/Çıkan chart (petrol bars above a 2px ochre zero line, slate hatched bars below). Panel "Başarılı ve başarısız işlemler", "Başarı oranı %97,1", progress bar, table rows: Para yatırma 512 / 510 / 2 / 0 / %99,6; Para çekme 401 / 380 / 21 / 0 / %94,8; Transfer 371 / 356 / 14 / 1 / %96,0. List "Başarısızlık nedenleri": "Yetersiz bakiye: 21", "Hesap pasif: 9", "İşlem limiti aşıldı: 4".

17. Hesap detayı, yönetici görünümü, pasif hesap. Same layout as the customer "Hesap detayı" screen but inside the admin shell. Back link "Müşteriye dön". Account "Euro hesabı", "Kullanılabilir bakiye" €0,00. "Para gönder", "Para yatır", "Para çek" disabled. Field row "Hesap no" 1000000012, "Para birimi" EUR, "Açılış" 09 Ara 2026, "Durum" chip "Pasif", and a small secondary button "Aktifleştir". Info banner "Hesap pasif. Para hareketi yapılamaz, geçmiş görüntülenebilir.". Tabs "İşlem geçmişi" | "Hesap ekstresi" with one deposit row.

18. Mutabakat, tutarsızlık bulundu. Copy screen "Mutabakat" but: red banner "Tutarsızlık bulundu, ayrıntılar aşağıda. Son kontrol 10 Ara 2026 03:00."; check 1 has a red cancel icon with the word "Kaldı" and detail "1000000003: bakiye 1.250,00, defter 1.200,00"; check 3 "Kaldı" with "TRX20261208-00000039, TRX20261208-00000040"; the other two "Geçti". TRY "Defter toplamı" shows ₺50,00 with an error icon and "Fark var" chip.

19. İşlem detayı, başarısız (right drawer over "Tüm işlemler"). "İşlem no" TRX20261208-00000039, "Tür" Para çekme, "Durum" chip "Başarısız", "Tutar" ₺2.000,00, "Gönderen" 1000000004, "Alıcı" Kasa (para çekme), "Oluşturulma" and "Sonuçlanma" 08 Ara 2026 17:45, "Neden" Yetersiz bakiye. Section "Defter kaydı" shows an amber banner "İşlem başarısız olduğu için deftere kayıt yazılmadı ve bakiye değişmedi." instead of a T-account.
```

---

## Batch 5: Mobile (4 screens)

Switch the device to Mobile in Stitch before sending this batch. If the project does not allow mixed devices, open a new project and import the same `DESIGN.md`.

```text
Create the mobile (390px) versions of 4 customer screens. Copy the fonts, colors, chips, logo and ledger rules from the desktop customer screens. Light theme only. All text in Turkish exactly as quoted.

MOBILE SHELL: 56px top bar with the logo mark, wordmark "Hesap Defteri" and a menu icon button on the right. Bottom tab bar with "Hesaplarım" (account_balance_wallet), "Raporlar" (bar_chart), "Profilim" (person); active tab petrol with a filled icon.

20. Giriş. The petrol brand panel becomes a short header with the logo and the tagline "Her kuruşun iki tarafı var. Biri çıkarken diğeri girer, toplam hep sıfırdır."; below it the form "Giriş yap", "Kullanıcı adı", "Şifre" and a full-width "Giriş yap" button; language toggle "TR EN ES" at the top right.

21. Hesaplarım. Totals "₺36.750,50 toplam, $1.200,00 toplam" under the title, full-width "Hesap aç" button, accounts as ruled rows: "Vadesiz" 1000000001 ₺26.000,00; "Birikim" 1000000002 ₺10.750,50 with chip "Pasif"; "Dolar" 1000000003 $1.200,00.

22. Hesap detayı. "Vadesiz", "Kullanılabilir bakiye", ₺26.000,00 with the double rule; three equal buttons "Para gönder", "Para yatır", "Para çek"; facts as a two-column list; tabs "İşlem geçmişi" | "Hesap ekstresi"; a "Filtrele" button (filter_list) instead of the filter bar; history as stacked rows: description and date left, amount right with "−" or "+", status chip under the amount.

23. Para gönder (full-screen sheet). Title "Para gönder" with a close icon, context "Vadesiz, 1000000001. Bakiye ₺26.000,00.", fields "Alıcı hesap numarası", "Tutar" (large, suffix "TRY"), "Açıklama (isteğe bağlı)", sticky bottom primary button "Gönder".
```

---

## State variants (one prompt each)

Select the named screen on the canvas, duplicate it, and send the prompt for the copy. Each one makes a single targeted change.

1. **Para yatır** (on screen 6; repeat with "Para çek" and "Çek" for the withdraw dialog):
   ```text
   This is a targeted edit. Change the title to "Para yatır", remove the "Alıcı hesap numarası" field, set "Tutar" to "42.500,00" and "Açıklama (isteğe bağlı)" to "Maaş", and change the primary button to "Yatır". Keep everything else.
   ```
2. **Para gönder, başarılı** (on screen 6):
   ```text
   This is a targeted edit. Replace the form with a green success banner (check_circle): "₺4.500,00 gönderildi. İşlem no: TRX20261210-00000004" with the reference in bold mono, and a single primary button "Tamam". Keep the title and everything else.
   ```
3. **Para gönder, kaydedilmiş başarısızlık** (on screen 6):
   ```text
   This is a targeted edit. Keep the filled form editable and add a red banner (error icon) above the actions: "Hesap bakiyesi bu tutar için yeterli değil. İşlem TRX20261210-00000008 numarasıyla başarısız olarak kaydedildi. Gerekirse bilgileri değiştirip yeni bir işlem olarak gönderebilirsiniz." Keep everything else.
   ```
4. **Para gönder, sonuç belirsiz** (on screen 6):
   ```text
   This is a targeted edit. Disable all fields (values stay visible, greyed), add a red banner: "Sunucuya ulaşılamadı. Bağlantınızı kontrol edin. Aynı işlemi güvenle yeniden gönderebilirsiniz, para yalnızca bir kez hareket eder." and change the primary button label to "Tekrar gönder". Keep everything else.
   ```
5. **Para gönder, alıcı bulunamadı** (on screen 6):
   ```text
   This is a targeted edit. Set "Alıcı hesap numarası" to "1999999999", give the field a red border and an error icon with helper "Bu numarayla bir hesap bulunamadı.". Keep everything else.
   ```
6. **Hesaplarım, boş** (on screen 2):
   ```text
   This is a targeted edit. Remove the totals line and all account rows. In the panel show one 48px outlined account_balance_wallet icon in grey, the title "Henüz hesap yok" and the text "Para yatırmak ve transfer yapmak için bir hesap açın.", plus a primary button "Hesap aç". Keep everything else.
   ```
7. **İşlem geçmişi, filtreye uyan yok** (on screen 3):
   ```text
   This is a targeted edit. Set the filter "Durum" to "Beklemede" and "En az tutar" to "100.000". Replace the table rows and pagination with a centred empty state: filter_list icon, "Bu filtrelere uyan işlem yok", and a text button "Filtreleri temizle". Keep everything else.
   ```
8. **Hesap detayı, müşteri, pasif hesap** (on screen 3):
   ```text
   This is a targeted edit. Change the account to "Birikim" 1000000002 ₺10.750,50, set "Durum" to chip "Pasif", disable "Para gönder", "Para yatır" and "Para çek", and add a blue info banner under the facts row: "Hesap pasif. Para hareketi yapılamaz, geçmiş görüntülenebilir.". Keep everything else.
   ```
9. **Giriş, hatalı bilgi** (on screen 1):
   ```text
   This is a targeted edit. Fill "Kullanıcı adı" with "ayse" and show a masked password, then add a red banner above the button: "Kullanıcı adı veya şifre hatalı.". Keep everything else.
   ```

---

## Consistency fix (when screens drift)

Shift-select the screens that drifted and send:

```text
Make the top bar (customer screens) or the sidebar (admin screens), logo position, page padding, table header style, status chips and fonts identical across all selected screens, using the "Hesap detayı, İşlem geçmişi" screen as the reference. Keep the light theme and all Turkish text exactly as it is. Change nothing else.
```

If English text slips in:

```text
Switch all copy and button text on this screen to Turkish, using the exact labels already used on the other screens. Change nothing else.
```

---

## Dark theme (last step, optional)

Stitch keeps one color mode per theme. Once the light screens are final, duplicate the project, set the theme to Dark in Edit Theme, and send:

```text
Convert the selected screens to the dark theme of the same design system: page #0E171B, surface #142127, raised surfaces and sidebar #1B2B32, dividers #2B3D45, input borders #6B8089, text #E3EAF0, secondary #A4B4BA, tertiary #93A3AA, primary #6FB4C7 with #0A2A33 button labels, links and logo #7DC0D2, selected fill #17363F, ochre axis #E0A43A, success #74C79B on #163728, danger #F2958B on #3C1D1A, warning #E6B460 on #3A2B12. Keep layout, Turkish text, chips and ledger rules unchanged.
```
