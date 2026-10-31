# Yerel Akıllı Galeri — UX Davranışı ve Kabul Matrisi v2.5

**Durum:** Tüm satırlar F/T/D ve ST-01'den türeyen **önerilen kabul testleri**; yeni ürün özelliği eklemez. Fiziksel cihazda test edilmedi.  
**P0:** İzinsiz medya hareketi/silme yok, gizlilik ve özgün medya korunur. **P1:** Kullanılabilirlik/fonksiyonellik. **P2:** Görsel incelikler.

| ID | Ekran / Akış | İlk durum / eylem | Kabul davranışı | Öncelik | Test kanıtı |
|---|---|---|---|---|---|
| UX-01 | İlk açılış | Medya izni verilmedi | İzinsiz tarama yok; anlamlı izin gerekçesi; ret ve sonra tekrar seçeneği | P0 | UI + Android izin testi |
| UX-02 | Galeri | Hiç AI modeli yüklü değil | Foto/video envanteri, kaynak klasörleri, temel filtreler çalışabilir; model eksik durumu ayrı | P1 | Emulator + cihaz |
| UX-03 | AI görev merkezi | Otomatik tarama kapalı | İş kendiliğinden başlamaz; kullanıcı açıkça başlatır | P0 | Entegrasyon + kill/restart |
| UX-04 | AI görev merkezi | Tarama duraklatılıyor | Batch/checkpoint tamamlanıp güvenle durur; yeniden başlatınca kayıp/tekrar yazma olmaz | P0 | Sistem kesintisi testi |
| UX-05 | Model yönetimi | Offline model yok | Otomatik model indirme yok; kullanıcı indirme/USB içe aktarmayı ayrı başlatır | P0 | Ağ kapalı / USB simülasyonu |
| UX-06 | Kişisel kategori öğretme | Pozitif/negatif örnek seçildi | Öğrenmenin örnek-benzerlik/geri bildirim olduğu anlaşılır; model eğitildi diye yanıltıcı vaat yok | P1 | UI/algoritma test |
| UX-07 | Benzer fotoğraf grubu | Çok benzer/uzak benzer | Eşiklere göre öneri, grup ve tekil önizleme; F-01 exact duplicate iddiası yok | P1 | Senaryo fixture |
| UX-08 | Kişiler | Yüz aday grupları | Yanlış birleştirme/ayırma düzeltilebilir, isim/görünüm kullanıcı denetiminde; model değişiminde düzeltmeler korunur | P0 | Face fixture + DB migration |
| UX-09 | Türkçe semantik arama | Sorgu ile sonuç | Model sürümü belli; sonuç alakası garanti edilmez, açıklanabilir başarısızlık; yanlış öneri dosyayı taşımaz | P1 | Etiketli TR benchmark |
| UX-10 | Öneri grid'i | AI önerileri ilk açılış | F-13 uyarınca öneriler başlangıçta işaretli; kullanıcı tek tek kaldırabilir; uzun basış önizleme | P0 | Compose UI test |
| UX-11 | Fiziksel taşıma onayı | Çoklu seçim yapılmış | F-13 seçimi kendi başına taşımayı başlatmaz; ayrı işlemi başlat/onayla, Android yazma izni ve T-13 journal gerekir | P0 | İzin ret/kabul sentetik |
| UX-12 | `Silinecekler` | ST-01=C, klasör testi yok | Fiziksel gerçek taşıma kapalı; iki aday test edilip insan onayına kadar otomatik varsayılan yok | P0 | M0-FOLDER-01 |
| UX-13 | Taşıma başarısız | İzin ret/isim çakışması | Kaynak korunur, başarısızlık kullanıcıya belirtilir, no trash/delete/copy fallback | P0 | Fault-injection |
| UX-14 | Taşıma sonucu belirsiz | Crash/reboot | `UNKNOWN` sonrası yeniden kontrol; otomatik ikinci taşıma yok; kullanıcıya anlaşılır durum | P0 | Process kill/reboot |
| UX-15 | Geri alma | Hedefte aynı isim/URI değişti | Seçmeli undo güvenli; çakışmada hedefin üstüne yazmaz | P0 | Sentetik yeniden adlandırma |
| UX-16 | Şifreli yedek | Kurtarma parolası ve Keystore | Keystore kaybı/uninstall sonrası yalnız parolayla metadata kurtarma yolu; önce önizleme, sonra açık onay | P0 | Ayrı kurulum decryption |
| UX-17 | Yedekler | 3/7/4 retention | Sadece uygulama metadata yedeklerinin saklaması; orijinal media diskine dokunma yok | P0 | Clock/storage fixture |
| UX-18 | Tanılama | Hata oldu | PII gizli, kullanıcıya anlaşılır durum; uzaktan rapor kullanıcı incelemeden gönderilmez | P0 | Privacy/redaction test |
| UX-19 | Widget x3 | Uygulama bekliyor/kapalı | Üç widget çalışır; güvenli kısayol davranışı; widget üzerinden doğrudan silme/taşıma yok | P1 | Emulator + Xiaomi |
| UX-20 | Taramadan kapsam dışı klasör | F-15 kapsam filtresi | Kapsam dışı dosya AI analiz edilmez, erişim izinleri açıklanır; media inventory politikası ayrı | P1 | Folder fixture |

## Prototip kabulü için ölçüm/test stratejisi

- P0 senaryolarını **ilk olarak sentetik medya** ile çalıştır; hiçbir gerçek fotoğraf/video üzerinde veri mutasyonu yok.
- `UNKNOWN` / izin iptali ve geri alma için `operation_id`, onaylanan media UUID seti, önce/sonra MediaStore konumları ve hash doğrulaması kayıtlı olsun; gerçek kullanıcı verisi loga çıkmasın.
- `F-07` video AI sınıflandırması ve `F-01` exact duplicate ilk sürüm kabul listesinde **yok**; video envantarı ve onaylı taşıma **var**.
- Model lisans/ABI/runtime kalitesi cihazda kanıtlanmadan AI verimi hakkında yüzde/hız sözü verilmez.
- Erişilebilirlik için odak sırası, ekran okuyucu seçili durum metni, büyük yazı ve düşük renk bağımlılığı ölçülecek (P1 öneri, yeni ürün kararı değil).

**Handoff:** Buradaki UX tablosu teknik kabul taslağıdır; nihai görsel tasarım, ikon/tema/yerleşim henüz kullanıcı tarafından seçilmemiştir. Kod aşamasında gereksiz tasarım kararları için kullanıcıyı bloklamak yerine yerel, erişilebilir Android/Material varsayılanları prototiplenebilir; kullanıcının yazılı onay verdiği UX davranışları değiştirilemez.

## UX-NAV-01 uygulama kabul ekleri (v2.6)

**Aşağıdaki satırlar yeni ürün onayı değil, onaylı Galeri-first davranışını ölçen test taslaklarıdır.** Toplam: önceki UX-01..20 + yeni UX-21..40 = 40 senaryo.

| ID | Akış | Beklenen / tamamlanma kriteri | Test türü | Öncelik |
|---|---|---|---|---|
| UX-21 | Cold start / kullanıcı izni var | Açılış Galeri; model kurulumu başlatılmaz, galeri gösterilir | UI/Emulator | P1 |
| UX-22 | İzin sınırlı veya iptal | Galeri gizli veriyi tahmin etmez, kapsamı açık gösterir, tekrar izin eylemi sunar | Permission/UI | P0 |
| UX-23 | Galeri medya aç | Tek dokunma foto/video detay açar, `Back` aynı konum/sıraya döner | UI/Integration | P1 |
| UX-24 | Galeri büyük liste | Paging/lazy rendering; process restart sonrası seçili filtre/scroll anchor mantıklı şekilde geri gelir | Instrumentation | P1 |
| UX-25 | Arama giriş | Her ana bölümden aramaya ulaşılır; model yoksa semantik sonuç iddiası yok | UI/Offline | P1 |
| UX-26 | Arama sonucu ve filtre | Kaynak türü/kapsam görünür; sorgu sonucu seçimi otomatik taşıma değildir | UI/Integration | P0 |
| UX-27 | AI merkezi tarama düğmesi | `auto_run=false` ise uygulama açıldığında tarama başlamaz; manuel başlatır | Integration | P0 |
| UX-28 | AI durumları | User/device-paused, model missing, permission missing, progress farklı, açık durumlarla gösterilir | State/UI | P1 |
| UX-29 | Öneri seçim semantiği | İlk tikli; tek dokunma seçimi değiştirir; uzun basış önizleme; TalkBack alternatif eylem | UI/Accessibility | P0 |
| UX-30 | Öneri → fiziksel taşıma | İkinci insan onayı, medya/revision hedef özeti ve OS izin adımları olmadan hareket yok | Negative integration | P0 |
| UX-31 | Benzer grubun güveni | 'benzer' ve 'tam kopya' karışmaz; F-01 etkinmiş gibi gösterilmez | UI/fixtures | P1 |
| UX-32 | Kategori liste/etiket | Kullanıcı etiketleri model yokken de korunur; ileri AI önerileri askıda olabilir | Integration | P1 |
| UX-33 | Kategori örnek ekle | Pozitif/negatif örnek eklemek meta veri değiştirir, fotoğrafı taşımaz | Integration | P0 |
| UX-34 | Kategori geri bildirim | Yanlış eşleşme düzeltmesi model revizyonundan sonra korunur; fine-tune iddiası yok | Regression | P1 |
| UX-35 | Yüz kümesi liste | Adsız küme, yanlış öneri ve mahremiyet durumu erişilebilir; veriler log/CI'a sızmaz | Privacy + UI | P0 |
| UX-36 | Kişi detay düzelt | Bölme/birleştirme seçenekleri açık; yanlış gruplama düzeltmesi muhafaza edilir | DB/UI regression | P0 |
| UX-37 | Silinecekler erişimi | Galeri veya Akıllı'dan bulunur; ST-01 testi yoksa taşıma disabled; dosya silme yok | UI/Integration | P0 |
| UX-38 | Taşıma geçmişi / belirsiz | İşlem bazında COMMITTED, FAILED, UNKNOWN gösterilir; UNKNOWN otomatik ikinci move yapmaz | Fault injection | P0 |
| UX-39 | Ayarlar erişimi | Global erişim; model, kapsam, yedek, tanı/widget alt sayfalarına ulaşılır | UI/Nav | P1 |
| UX-40 | Process death ve navigation | Yalnız küçük UI state Bundle'da; proposal selection DB üzerinden devam eder, stale öğeye onay uygulanmaz | Recreate / storage test | P0 |

**Kaynak notu:** Resmî Android Material NavigationBar, 3–5 üst seviye hedefi destekler. Bu nedenle öneri olarak dört ana sekme makul, ancak kesin kullanıcı onayı tab sayısı için verilmedi. Kaynak: https://developer.android.com/develop/ui/compose/components/navigation-bar . Compose saved state büyük Bundle saklamayı önermez: https://developer.android.com/develop/ui/compose/state-saving .
