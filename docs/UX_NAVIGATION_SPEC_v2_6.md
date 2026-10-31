# UX-ARCH-01 — Galeri merkezli ekran ve gezinme şartnamesi v2.6

**31.10.2026 · Belge statüsü: UX-NAV-01=A ONAYLI / ayrıntı yerleşimleri DRAFT (uygulanabilir öneri).**

## 0. Doğruluk / yetki sınırı
- **Kullanıcı kararı (ONAYLI):** Uygulama galeriye açılır; AI, kategoriler ve kişiler kolay erişilir ayrı alanlardır. Bu karar `UX-NAV-01=A` olarak adlandırılır. `UX-01` ise mevcut test senaryosu ID'sidir; karıştırılmayacak.
- **Önerilen teknik düzen (DRAFT):** Kompakt telefonda dört alt bölüm `Galeri | Akıllı | Kategoriler | Kişiler`; üstte global arama ve ayarlar. Dört sayısı, sekme etiketleri, sıralama, tema, simge, sayfa yerleşimi nihai insan kararı değildir.
- **Ürün gerçeği:** ST-01=C; tek DCIM ve iki ayrı Pictures/Movies dizini test edilecek. Hiçbirine taşıma yapılacağı garanti edilmez. DIST-01=A, kişisel kullanım ve ilk depo özel.
- **F-07 video AI analizi ertelendi; F-01 tam dosya duplikasyonu ertelendi; F-09 kategoriye göre fiziksel klasör taşıma ertelendi.** Videolar salt-okunur galeri/envanter/kaynak grubu, manuel onaylı `Silinecekler` taşımasında yer alır. AI öngörülerinde kapsama dışında tutulmaları kullanıcıya açıklanır.

## 1. Bilgi mimarisi / navigasyon haritası

```text
App Start
 ├─ İlk açılış / izin gerekçesi [yalnız gerekli olduğunda]
 └─ GALERİ [başlangıç; birincil tab]
     ├─ Tarih akışı / Kaynak klasörleri / filtre-ara-sırala / kayıtlı filtreler
     ├─ Medya görüntüleyici [foto/video, ileri-geri, bilgi]
     ├─ Global Türkçe arama [AI modeli varsa semantik; yoksa temel arama]
     ├─ Silinecekler [fiziksel hedef, statü ve geri alma]
     └─ İşlem geçmişi [taşıma/journal]
 ├─ AKILLI [tab]
     ├─ Tarama ve ilerleme / başlat-duraklat
     ├─ Benzerlik grupları [F-02]
     ├─ Öneri inceleme grid'i [F-13]
     └─ Öneri detay → son kullanıcının taşıma onayı → sistem izni → doğrulama
 ├─ KATEGORİLER [tab]
     ├─ AI hazır kategoriler [F-03]
     ├─ Kişisel kategori listesi [F-04]
     ├─ Kategori oluştur/düzenle, pozitif/negatif örnek, eşik, geri bildirim
     └─ Sonuç inceleme grid'i (medya mutasyon yetkisi yok)
 ├─ KİŞİLER [tab]
     ├─ Yüz grupları ve isimlendirme [F-05]
     └─ Kişi detayı / yanlış eşleşmeyi böl/birleştir / isim düzelt
 └─ ÜST ARAÇLAR / AYARLAR [ikincil]
     ├─ Model yönetimi (doğrulanmış import ve isteğe bağlı indirme)
     ├─ Tarama kapsamı / pil ve otomatik çalıştırma ayarları [F-15/T-05/T-11]
     ├─ Şifreli metadata yedek ve geri yükleme [T-02,T-03,T-12]
     ├─ Tanılama / güvenli mod / incele-sonra-raporla [T-04,T-07]
     └─ Widget bilgisi (üç tür) [T-06]
```

**Gezinme invariantları**
1. App cold-start: izin mevcutsa `Galeri`; yoksa kısa, reddedilebilir izin açıklaması; AI model yokluğu galeri açılışını engellemez.
2. Global arama her ana sekmeden erişilebilir. Kullanıcının seçtiği filtre ve kapsam arama çubuğunda görünür; sessiz kapsam genişletme olmaz.
3. Ana sekmeler birbirine bağlı kalır; sekme değiştirmek öneri onayı ya da dosya işlemi başlatmaz.
4. Sekme içi ayrıntılar `Back` ile bir üst düzeye döner; Android sistem geri işleviyle uyumlu davranır. Çıkıştan önce kaydedilmemiş kullanıcı düzeltmesi varsa kaybolmayı engelleyen uyarı göster.
5. `Silinecekler` ve 'Geri al', medya üzerinde işlem yetkisi sağlayan güvenlik kapısını atlayamaz; widget veya AI'dan doğrudan mutasyon yok.
6. İlk sürüm sadece Xiaomi 14T'yi hedefler; tablet ve katlanır cihaz düzenleri hazırlıklı ancak doğrulanmış değil. Gelecekte window size class ile rail kullanılabilir.

## 2. Ana ekran tel-kafes (metinsel; kod / mockup değildir)

```text
[Yerel Akıllı Galeri]                     [Ara]  [Ayarlar]
[Fotoğraf/Video] [Klasörler] [Filtrele] [Sırala]
[Toplam: 12.000 civarı medya, gerçek indekslenme durumuna göre sayı]
[Grid: son medyalar ve tarih bölmeleri; video oynatma simgesi ve süre]
[Hata/kısmi izin/model yok durumu: bağlamsal kısa mesaj, kapatılabilir]
[Galeri]    [Akıllı]    [Kategoriler]    [Kişiler]
```

Sayılar mevcut MediaStore erişimine göre hesaplanır. Cihazda gerçekten görülebilen kapsam 12.000'in altında kalırsa UI bunu ayrı gösterir; 12.000 sabit değer olarak kodlanmaz. Görsel galeri temel işlevleri için AI model kurulması veya ağ bağlantısı gerekli değildir. Büyük thumbnail paketlerini bir anda belleğe yükleme; paginasyon/lazy grid kullan.

## 3. Ekran kataloğu — 12 ana görünüm + görev alt akışları

| ID | Görünüm | Ana eylemler | Kısıt ve istisnalar | Test referansı |
|---|---|---|---|---|
| S01 | Galeri / zaman-kaynak | Grid, foto-video filtre, klasör görünümü, sıralama, kayıtlı filtre, **manuel çoklu foto/video seçimi → son taşıma onayı** | Yalnız erişilebilir MediaStore medya; geçici izin kaybında örtük tarama yok; AI zorunlu değil | UX-01,02,20,21,22 |
| S02 | Medya detay / oynatıcı | Tam ekran önizleme, sonraki/önceki, metadata, kaynağa dönüş | Sadece görüntüleme; medya değiştirici kontrol burada varsayılan değil | UX-23,24 |
| S03 | Global arama | Türkçe doğal dil, **model açıkken de** dosya adı/klasör/tarih/video için temel metadata araması, sonuç listesi | Model yoksa semantik açıkça kapalı; yanlış sonuç fiziksel işlem başlatamaz | UX-09,25,26 |
| S04 | Akıllı görev merkezi | Mevcut tarama, ilerleme, duraklat/devam, AI özelliklerine git | Otomatik tarama off'a saygı; termal/kapasite nedeniyle duraklama açıklanır | UX-03,04,27,28 |
| S05 | Öneri inceleme | F-13 varsayılan tikli grid, tekil seçim kaldırma, uzun basış önizleme | Seçim tek başına hareket yetkisi değil; boş seçimde işlem eylemi yok | UX-10,11,29,30 |
| S06 | Benzer medya grupları | Grupları listeler, tek tek görsel karşılaştırma, incelemeye aktar | Eşleşmeyi 'kesin kopya' iddiasıyla sunma; F-01 ayrı | UX-07,31 |
| S07 | Kategoriler | Hazır ve kullanıcı tanımlı kategorileri ayır, sonuçları aç | AI/model yoksa placeholder, insan etiketleri korunur | UX-06,32 |
| S08 | Kategori öğretme | Ad oluştur, olumlu/olumsuz örnek, eşik dene, geri bildirim | Model ağırlığı fine-tune edildi iddiası yok; örnek/similarity profili | UX-06,33,34 |
| S09 | Kişiler | Yüz küme listesi; isimli/adsız durum; manuel düzelt | Yüz verisi log/cloud/CI'a çıkmaz | UX-08,35 |
| S10 | Kişi detayı | İsimlendirme, yanlış eşleşme ayırma, doğru kümeye katma | Onaylı düzeltmeler model tekrar indeksinde yok olmaz | UX-08,36 |
| S11 | Silinecekler ve geçmiş | Fiziksel hedefe taşınmış öğeleri göster, journal, güvenli geri alma | ST-01 testleri+onay bitmeden gerçek taşıma disabled, silme yok | UX-12..15,37,38 |
| S12 | Ayarlar merkezi | Modeller, tarama kapsamı, yedek, tanılama, widget alt sayfaları | Varsayılan automatic indirme/yüksek yük yok, gizlilik sözleşmesi | UX-05,16..19,39 |

**Ayarlar alt akışları (ana sekme değildir):** `A1 Model ve tokenizer yönetimi`, `A2 tarama kapsamı/otomatik çalışma`, `A3 yedek oluştur/kurtar`, `A4 tanılama/güvenli mod`, `A5 widget/kullanıcı yardımı`. Gerektiğinde 12'den fazla gerçek ekran olabilir; 12 sayısı ürün ekran bütçesi değil, işlevsel gruplamadır.

## 4. Kritik etkileşim sözleşmeleri

### 4.1 Galeri açılışı, ilk izin ve model yokluğu
`INIT → ACCESS_CHECK → [MEDIA_VISIBLE | PERMISSION_DENIED | PARTIAL_ACCESS | EMPTY_LIBRARY]`. İlk ekranda iznin neden istendiği, ret sonrası yine ne yapılabildiği ve daha sonra tekrar deneme yolu bulunur. Android seçili fotoğraflarla sınırlı erişim varsa, erişilebilir medya sayısı ile kapsamın sınırlı olduğu gösterilir; mevcut iznin tüm galeriyi kapsadığı iddia edilmez. Model yokluğu yalnız AI kartlarını etkiler, Galeri'yi değil. AI modelleri kendiliğinden indirilmez.

### 4.2 Öneri grid'i ve onay sınırı
- `PROPOSAL_READY`: öneri üyeleri **ilk görüntülemede seçili** (F-13); kullanıcı bilgilendirilir, otomatik dosya işlemi yok.
- Tek dokunma: sadece seçim işaretini değiştirir; uzun basış: tam ekran önizleme; ekran okuyucu için aynı önizleme ayrı açık eylemle erişilebilir olmalıdır.
- `EDITING_SELECTION`: kullanıcı kapsamı azaltır/artırır; üstte görünür sayım, görünür toplam ve kategorik filtre açık. Seçilmemişleri gizlemek kullanıcı isteğine bağlı.
- `REVIEWED`: ayrı `Seçilileri Silinecekler'e taşımayı incele` eylemi; son onay ekranında **tam adet, hedef fiziksel konum, kaynak hacim/kapsam, 'silinmez taşınır' açıklaması** sunulur. Sistemin ayrıca izin istemesi kullanıcı onayının yerine geçmez.
- `CONFIRMATION_PENDING → SYSTEM_PERMISSION_PENDING → JOURNALED → MOVE_REQUESTED → VERIFYING → [COMMITTED | FAILED | UNKNOWN]`. Adet veya medya revizyonu değişmişse yeniden son onay istenir; yeni eklenen AI önerileri eskiden verilen onaya dahil edilmez.
- Fiziksel hedef henüz kanıtlanmamışsa `MOVE_UNAVAILABLE` ve test bekleniyor açıklaması gösterilir; kullanıcıya sahte 'taşındı' bildirimi verilmez.
- Taşıma kesintiliyse öğe bazında başarı/başarısız/belirsiz sayıları; belirsiz öğe için ikinci hareket yok, önce durum kontrolü. Yalnız insanın onayladığı journal girdilerinde seçmeli geri alma.
- `cancel` öneri seçiminden çıkabilir; halihazırda sistem tarafından işlenen taşıma atomik olarak geri dönecek diye vaat edilmez. Her öğenin gerçekleşmiş durumuna göre geri alma ayrıdır.

### 4.3 AI tarama kontrolü
- `NO_MODEL / READY / RUNNING / PAUSING / PAUSED / THROTTLED / WAITING_PERMISSION / FINISHED / ERROR_RECOVERABLE / ERROR_BLOCKING` durumları kullanıcıya Türkçe ve farklı anlama gelen metinlerle sunulur.
- Başlat ve duraklat komutları idempotent; ısı/enerji/disk sebebiyle bekleyiş açıkça belirtilir. Arka plan otomatik kapalıysa uygulama kendiliğinden yeni tarama başlatmaz.
- Basit ilerleme birimi `taranmış / taranması uygun` medya sayısı, ama kaynak/erişim değişimi sebebiyle tahmini olabilir. Süre tahmini vaat edilmez.
- İşlenen fotoğraflar, basit video envanteri ve ertelenmiş video AI analizi ayrı raporlanır.

### 4.4 Kategoriler / kişisel örnek öğretme
- Kategori oluşturma `DRAFT → EXAMPLES_ADDED → PREVIEW_RESULTS → SAVED`; pozitif/negatif örnek geri bildirimi `category_example` içinde ilişkilendirilir.
- Eşik veya model değiştirilince sonuçlar yeniden puanlanabilir; kullanıcının elle verdiği kategori etiketi/küme düzeltmesi otomatik silinmez.
- Kullanıcı 'eğit' sözünü kullansa bile UI model ağırlıklarının yeniden eğitildiği iddiasında bulunmaz: 'örneklere göre benzerlerini bul' yazılır.
- Negatif örnek bulunmadığında özellik yine çalışabilir; doğruluk vaadi yok.

### 4.5 Yüzler ve gizlilik
`DETECTED → SUGGESTED_CLUSTER → USER_LABELED/USER_CORRECTED`. Kullanıcı adsız grupları görür, isimler isteğe bağlıdır. Birleştirme/ayırma işlemi önizlenir ve iptal edilebilir. Yanlış birleşme testleri ve sürüm değişiminde insan düzeltmelerini önceliklendirme zorunlu. Gerçek yüz fotoğraf/vektörleri yalnız yerel cihazda; uzaktan otomatik tanılama yok.

### 4.6 Yedek / kurtarma / güvenli mod
- `BACKUP_NOT_CONFIGURED → TARGET_SELECTED → KEY_READY → BACKUP_IN_PROGRESS → VERIFIED / FAILED` ve saklama politikası `3 operasyon, 7 günlük, 4 haftalık`.
- `RESTORE_SELECTED → PASSWORD_VERIFIED → PREVIEW_DIFF → USER_CONFIRM → RESTORING → VERIFIED / FAILED/SAFE_MODE`. Bilinmeyen şema/crypto sürümünde onaysız veri üstüne yazma yok. Uninstall sonrası Keystore kaybolabileceği için kurtarma parolasıyla bağımsız çözebilme sahada test edilmeden özelliği tamamlandı sayma.
- Yedek **orijinal medya dosyalarını içermez**; yalnız uygulama indeks/etiket/ayar/journal için tanımlanmış metadata.

## 5. UI durum kalıcılığı ve güvenlik
- `rememberSaveable`/`SavedStateHandle` yalnız küçük `route`, `query`, `selectedFilterId`, `proposalBatchId`, `scrollAnchorId` gibi bilgileri tutar; **binlerce medya ID'si veya fotoğraf/embedding Blob** Android Bundle içine konulmaz.
- Önemli seçimlerin ve kullanıcı düzeltmelerinin kalıcılığı Room vb. yerel depoda işlenir; process death sonrasında `proposalBatchId` üzerinden yeniden yükle ve mevcut envanterle doğrula. Kaydedilmemiş geçici form içerikleri için çıkış uyarısı.
- UI modülleri mutasyon yetkisi olan depolama implementasyonunu doğrudan atlayamaz; ayrı `ApprovedMoveRequest` sözleşmesi yalnız kayıtlı kullanıcı onayı ile üretilebilir; data katmanı bu onayı tekrar kontrol eder. **Bu tasarımsal bariyer OS seviyesinde izolasyon değildir**.
- Kullanıcı rızası ekranında seçilmiş medya adetleri ve fiziksel hedef gösterilmeli, her başarısız öğe sebebi kaydedilmeli; gerçek fotoğraf dosyası veya özel yol tanılama ekranına yazılmamalıdır.
- Sistem izinleri yalnız gerekli sırada istenir; izin reddi veya yalnız seçili fotoğraflara erişim (varsa) açıkça gösterilir. Storage model destek durumu cihazda test edilecek.

## 6. UX davranışına göre kalite kriterleri
- Görsel hiyerarşi: galeri ana odak, AI sekmesi kolay erişilir ama zorla pop-up yok; arka plan taraması açıkça kullanıcı kontrolünde.
- Türkçe terimler: `Öneri`, `Seçili`, `İncele`, `Silinecekler'e taşı`, `Taşıma sonucu belirsiz`, `Geri al`. Uygulama 'sil' düğmesini hiç sunmaz.
- Erişilebilirlik: yalnız renk ile seçim bildirimi yok; seçili öğeler `seçili/seçili değil` semantiği, ekranda sayı; long-press alternatifi, 1.3x+ ölçek testleri, TalkBack odak dizisi, yatay/dikey durum testleri.
- Boş/hata durumları: `İzin yok`, `Seçili fotoğraflara erişim`, `Albüm boş`, `Model yok`, `Model lisansı onaylanmadı`, `Yetersiz disk`, `Tarama durdu`, `Yedek kurtarma gerekiyor`, `Taşıma yetkisi yok`, `Dosya kaybolmuş/kimliği belirsiz` farklı mesaj ve eylemlerle sunulur.
- Animasyonlar işlevsel olmalı; onay ve taşınma durumunu yalnız animasyonla anlatma. Önemli durum değişikliği ekran okuyucuya da yansıtılır.
- UI taslağı kullanıcı onaylı F/T/D ve UX-NAV-01 kararlarını uygulamak için öneridir, yeni ürünü zorla belirleyen onay yerine geçmez.

## 7. Dayanaklar ve açık noktalar
- Android NavigationBar: 3–5 eşdeğer üst seviye hedefe uygun. https://developer.android.com/develop/ui/compose/components/navigation-bar
- Android düzen/navigasyon önerileri: https://developer.android.com/design/ui/mobile/guides/layout-and-content/layout-and-nav-patterns
- Compose uzun basış `combinedClickable`: https://developer.android.com/develop/ui/compose/touch-input/pointer-input/understand-gestures
- Compose save state ve büyük Bundle uyarısı: https://developer.android.com/develop/ui/compose/state-saving
- **AÇIK:** Sekme sayısı/adları, ekranın görsel teması, UI tasarım mockup'ı; ilk prototip için Material3 varsayılanları uygulanabilir, fakat kullanıcı kararları gibi sunulamaz.
- **AÇIK:** ST-01 sonunda varsayılan fiziksel klasör; M0 sentetik cihaz deneyi ve insan onayı beklenir.
- **AÇIK:** Çok dilli arama modelinin doğru TR kalitesi, yüz modelinin teknik ve lisans uygunluğu, araç zinciri temiz derleme.

## v2.9.3 tamamlayıcı erişim ve güvenlik sözleşmesi
- S01'de manuel çoklu seçim ile S05'teki AI önerilerinden seçim **aynı açık kullanıcı onayı ve sistem izni kapısına** bağlanır. S01 veya bildirim/widget doğrudan `MoveCoordinator` çağıramaz.
- Arama iki kanallıdır: indeks/AI erişilebilir olduğunda semantik sonuçlar **eklenir**, temel MediaStore/metadata sonuçları hiçbir zaman kaldırılmaz. `F-07` ertelenmişken videolar temel filtre/arama sonuçlarında kalır.
- `PARTIAL_MEDIA_ACCESS` durumunda görünmeyen medya silindi diye yorumlanmaz. Kullanıcıya kapsam ve yeniden seçim olanağı gösterilir. Erişim kaybında geri alma/taşıma güvenle durur.
