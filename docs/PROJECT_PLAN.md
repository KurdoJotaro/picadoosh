# Yerel Akıllı Galeri — Konsolide Proje Planı

**Belge sürümü:** 2.9 — 36 F/T/D + ST-01=C + DIST-01=A + UX-NAV-01=A; AI-LANG-01=YÖNTEM ONAYLI / TEKNİK SEÇİM AÇIK; galeri merkezli ana ekran, 12 ana görünüm, 40 UX kabul testi, API güvenlik sınırı ve Codex iş sırası eklenmiştir.  
**Tarih:** 31 Ekim 2026; mühendislik durumu 4 Aralık 2026'da güncellendi.

**Durum:** 39 onaylı karar ve P0 sınırları korunur. Aktif private Git deposu, Android 15 uygulaması ve üretim/test modülleri kuruludur; AGP `9.5.0`, Gradle `9.6.0`, Kotlin/Compose compiler `2.2.10`, `minSdk/compileSdk/targetSdk=35` kullanılır. Galeri, yerel AI yardımcısı, kişisel kategoriler, filtreler, widget/tanı ve şifreli metadata yedek/kurtarma kapsamları uygulanmış ve görev kayıtlarındaki düzeylerde Android/Xiaomi üzerinde doğrulanmıştır. T-02/T-03/T-12 + SEC-12 `CLOSED (USER-VERIFIED)`; Actions kapalı olduğundan CI `NOT RUN`. Resmî signing/dağıtım/legal, SEC-13/OEM D2D, gerçek güç kesintisi, F-03, F-05/M0-05, AI-LANG-01 ve belgelenen diğer release kapıları açıktır. Bu uzun belge tarihsel plan bölümlerini de korur; güncel operasyonel gerçek için önce `AGENT_HANDOFF.md` ve en yeni WORKLOG kaydı okunur.
**Önceki kayıtlar:** `yerel_akilli_galeri_proje_sartnamesi_v0_1.md`, `v0_2.md`, `v0_3.md`  
**Geçerlilik:** Bu belge F-01–F-15 ve T-01–T-14 için nihai karar listesidir. v0.3 dosyasının 13. bölümündeki *taslak T-ID eşleştirmesi* artık geçersizdir.

**Güncel ST-01 karar katmanı (2026-12-13):** Xiaomi 14T sentetik A/B karşılaştırması sonrasında kullanıcı üretim hedefi olarak **A — fotoğraf ve video için ortak `DCIM/Silinecekler/`** seçti. §24'teki ST-01=C, A/B testi için tarihsel ilk karardır; B üretim fallback'i değildir. Bu karar gerçek kişisel medya üzerinde test veya release mutasyonu onayı vermez. T-01/T-09/T-13/T-14, 39 kararın sayısı ve P0 kapıları korunur; ayrıntı ADR-0011'de.

> **Mühendislik ilkesi:** Telefonun kararlılığı, orijinal fotoğraflar ve kullanıcı etiketleri, özelliklerden ve performanstan daha değerlidir. AI kendi kararıyla medya taşımaz veya silmez. Gerçek taşıma yalnızca kullanıcı tarafından açıkça başlatılır. Güvenilirliği test edilmemiş mekanizma gerçek arşivde etkinleştirilmez.

### AI-EVALUATION-01 ölçüm durumu — 2026-12-01

33 açık lisanslı gerçek görsel ve pinned LiteRT 440M model disposable API35'te değerlendirildi; [ölçüm ve sınırlamalar](AI_EVALUATION_REPORT_01.md) kayıtlıdır. Türkçe/İngilizce farkı ve kategori önerilerinin yanlış adayları kanıtlandı. Güvenilir bir otomatik eşik veya F-02 görsel grup kalitesi kanıtlanmadığından model, kullanıcı incelemesi gerektiren mevcut yardımcı rolde kalır; F-02/F-03 uygulama kapıları, F-05/M0-05 ve AI-LANG-01 teknik seçimi açık kalır. 39 onaylı karar ve P0 sınırları değişmedi.

### Güncel uygulama durumu — PRODUCT-COMPLETION-02 (2026-12-01)

- **F-14 IMPLEMENTED / AUTOMATED VERIFIED:** medya türü, kaynak klasörü, tarih ve kişisel kategori ölçütleri global erişilebilir metadata üzerinde birleştirilir; kayıtlı filtre CRUD ve yeniden açılış kalıcılığı vardır. Boyutlar arası semantik AND, aynı boyuttaki çoklu seçim OR'dur. Thumbnail'lar mevcut lazy/bounded loader'da kalır. Cihaza özgü filtre tercihleri mevcut kategori/karar şifreli yedek formatına eklenmemiştir.
- **F-15 IMPLEMENTED / AUTOMATED VERIFIED:** kullanıcı kaynak klasörlerini AI kapsamına dahil/hariç bırakır; aynı kapsam yeni indeks adaylarına, indexed arama çözümlemesine ve kategori önerilerine uygulanır. Değişiklik otomatik indeksleme veya cleanup başlatmaz; karar/kategori/indeks silmez. Kullanıcı başlatmalı pause/resume/cancel/checkpoint ve 10.000 indeks kapasitesi korunur.
- **Kanıt:** JVM `301/301`, disposable API35 `2/2`, debug/release/Android-test build ve lint `PASS`; gerçek model inference ve Xiaomi bu görevde `NOT RUN`. 39 karar, P0 ve açık AI-LANG-01 değişmedi.

## 1. Yönetici özeti ve hedef

Kullanıcının Xiaomi 14T telefonundaki yaklaşık 12.000 medya dosyasını, buluta fotoğraf göndermeksizin; yerel AI kullanarak benzerlik, kategori, kişisel kategori öğretme, yüz gruplama ve doğal dille arama üzerinden düzenlemek; kullanıcı denetimli grid önizleme ile gereksiz medyaları gerçek `Silinecekler` konumuna **güvenli taşımak**. Uygulama asla bağımsız dosya silme/çöpe atma işlevi gerçekleştirmez. Yedekler yalnızca etiketler, kullanıcı kararları, veritabanı meta verisi ve gerekli ilişki bilgilerini kapsar.

**İlk hedef:** Sadece kullanıcının Xiaomi 14T cihazında kararlı çalışan uygulama. Gelecekte açık kaynak dağıtımı olası; bugün için başkalarının telefonlarında destek garantisi veya mağaza yayını yok. Kullanılan üçüncü taraf kod/model lisansları en baştan uyumlu seçilecek.

### 1.1 Hedef cihaz ve kullanım profili

| Özellik | Kullanıcı tarafından sağlanan değer |
|---|---|
| Model | Xiaomi 14T |
| Sistem | Android 15, derleme `AP3A.240905.015.A2` |
| Arayüz | HyperOS `2.0.208.0` |
| Depolama | 512 GB toplam; yaklaşık 135 GB boş |
| Medya | ~12.000 toplam, ~9.800 fotoğraf ve ~2.200 video |
| İnternet | Yavaş; ilk indirmeden sonra tamamen çevrimdışı analiz beklentisi |
| Yedek hedefi | Kullanıcı seçimiyle telefonun yerel klasörü |

Cihaz işlemci/GPU/NPU uyumu **gerçek benchmark ile doğrulanacak**. AI hızlandırmasının çalıştığı, RAM yeterliği, Türkçe arama kalitesi veya toplam tarama süresi şu anda kanıtlanmış değildir.

### 1.2 Başarı ölçütleri

- Kullanıcı az sayıda örnek fotoğrafla kategori oluşturup benzerlerini toplu galeri görünümünde güvenle inceleyebilir.
- İlk sürümdeki AI analizleri ve kaynak klasörü gruplaması internetsiz çalışabilir.
- Tarama, duraklatma, izinden çıkarma, Android tarafından işin kesilmesi ve yeniden çalıştırma durumlarında tutarlı kalır.
- Taşıma işlemi *yalnızca* kullanıcının onayladığı fotoğraflar için çalışır; sonuçlar ve geri alma yolu açıkça gösterilir.
- Yedekleme, geri yükleme, çökme güvenli modu ve widget komutları gerçek Xiaomi 14T üzerinde kabul testlerinden geçer.
- Sıfır otomatik medya silme kod yolu: testlerle kanıtlanır.

## 2. Değişmez ürün ve güvenlik ilkeleri (P0)

1. **Özgün medya korunacak:** Analiz, etiketleme, model güncelleme, arka plan işi, kurtarma ve widget medyaya yazmaz. Kalıcı silme/çöpe atma işlevi yok.
2. **Açık onaysız taşıma yok:** Gerçek `Silinecekler` klasörüne taşıma kullanıcı tarafından başlatılıp onaylanır; AI kararları tek başına yeterli değildir.
3. **T-01 tek taşıma yöntemi:** Android MediaStore üzerinden mümkün olduğu ölçüde `RELATIVE_PATH` güncellemesi; gerekli medya yazma izinleri kullanıcıdan istenir. Başarısızlıkta dosya korunur, hata açıklanır. Kopyala/doğrula/kaynağı sil alternatifi **geliştirme kapsamında değil**.
4. **En düşük ayrıcalık:** Root, cihaz yöneticiliği, erişilebilirlik üzerinden otomasyon, `MANAGE_EXTERNAL_STORAGE` ve `MANAGE_MEDIA` gibi geniş özel yetkiler istenmez.
5. **Kesintiye dayanıklılık:** Her işlem küçük parçalara bölünür; ilerleme kalıcı saklanır. Tekrarlanan crash güvenli moda geçer.
6. **Kaynak koruma:** Düşük pil, termal baskı, bellek baskısı, düşük alan gibi durumlarda yavaşlat/duraklat. Kullanıcının kalıcı kapatma tercihi hiçbir otomatik görevle değiştirilmez.
7. **Gizlilik:** Fotoğraf/video, yüz temsilleri ve görsel indeks varsayılan olarak telefonda kalır. Ağ yalnızca kullanıcı başlatınca model indirme veya kullanıcı raporu onaylarsa uzaktan teşhis için kullanılır.
8. **Yedekleme/anahtar güvenliği:** Yedekler doğrulanır; önceki sağlam sürümler korunur. Keystore anahtarının kaybına karşı kurtarma parolasıyla bağımsız geri yükleme yolu gerekir.
9. **Şeffaf sınırlar:** 'Sıfır çökme' ve 'telefon hiç yavaşlamaz' vaadi yok; olasılığı azaltan ve sonuçları ölçen korumalar var.
10. **Geriye uyumluluk:** Kullanıcı düzeltmeleri ve etiketler, AI modeli değişse bile kaybolmaz. Türetilmiş AI indeksleri yeniden üretilebilir tutulur.

## 3. Özellik karar defteri — F-01–F-15 (TAMAMLANDI)

| ID | İşlev | Karar |
|---|---|---|
| F-01 | Bayt düzeyinde aynı fotoğraf/video kopyalarını tespit etme | **ERTELENDİ** |
| F-02 | Görsel olarak benzer fotoğrafları tespit etme, grup oluşturma | **İLK SÜRÜM** |
| F-03 | Hazır AI kategorilerine göre fotoğraf sınıflandırma | **İLK SÜRÜM** — uygulama `BLOCKED/DEFERRED`: hazır taksonomi, eşik ve otomatik atama politikası onaylı değildir; kapsam kararı uydurulmaz |
| F-04 | Kullanıcı örnekleriyle kişisel kategori öğretme, olumlu/olumsuz geri bildirimle öneri iyileştirme | **İLK SÜRÜM** |
| F-05 | Yerel yüz tespiti/kümelendirme, kişi adları ve yanlış grupları düzeltme | **İLK SÜRÜM** |
| F-06 | OCR, görsellerin içindeki yazıları okuma ve arama | **ERTELENDİ** |
| F-07 | Video örnek karelerini AI ile sınıflandırma | **ERTELENDİ** |
| F-08 | Boyuta göre depolama analizi ve büyük medya tespiti | **ERTELENDİ** |
| F-09 | `Silinecekler` dışındaki kategori albümlerini gerçek klasörlere ayırma | **ERTELENDİ** |
| F-10 | Bulanık / düşük kaliteli fotoğraf tespiti | **KAPSAM DIŞI** |
| F-11 | Kaynak klasöre göre gruplama (Camera, WhatsApp, Screenshots, Download vb.) | **İLK SÜRÜM** |
| F-12 | Doğal dille anlamsal fotoğraf arama (Türkçe kalite ölçülecek) | **İLK SÜRÜM** |
| F-13 | Grid galeri, başlangıçta seçili öneriler, tam önizleme, toplu onay / reddetme | **İLK SÜRÜM** |
| F-14 | Çoklu filtreleme, sıralama ve kaydedilmiş filtreler | **İLK SÜRÜM** |
| F-15 | Klasör/medya türü/analiz motoruna göre tarama kapsamı seçimi | **İLK SÜRÜM** |

**Özet:** 9 ilk sürüm; 5 ertelendi; 1 kapsam dışı. **İstisna:** F-07 ertelense bile videolar ilk sürümde medya envanteri, temel kaynak gruplama ve onaylı fiziksel ayırma kapsamında kalır. F-09 ertelense bile **gerçek `Silinecekler` klasörüne taşıma zorunludur**. F-01 ertelense bile bütünlük doğrulaması için gerektiğinde hash kullanılır.

## 4. Teknik karar defteri — T-01–T-14 (TAMAMLANDI)

| ID | Konu | Kesin kullanıcı kararı |
|---|---|---|
| T-01 | Güvenli taşıma | **A:** Yalnızca Android'in doğrudan MediaStore taşıması; başarısızsa koru/kaydet. |
| T-02 | Otomatik yedekleme tetikleyicileri | **B:** Önemli kullanıcı işlemleri sonrası + günlük otomatik. |
| T-03 | Yedek sürümleri | **B:** Son 3 işlem yedeği, 7 günlük, 4 haftalık koruma noktası. |
| T-04 | Çökme kurtarma | **B:** Veri kaybettirmeyen otomatik kontrol/onarım; ciddi bozulmada onaylı geri yükleme; tekrarlanan çökmede güvenli mod. |
| T-05 | Arka plan güç yönetimi UI | **A:** Basit başlat/duraklat/otomatik aç-kapat; sabit güvenli kaynak yönetimi, isteğe bağlı otomatik yalnız şarjdayken/boştayken. |
| T-06 | Ana ekran widget'ları | **A+B+C:** Üç ayrı kullanılabilir widget (minimal, ilerlemeli, geniş teşhisli); ana ekranda istenen bir veya birkaçı kullanılabilir. |
| T-07 | Teşhis | **C:** Gelişmiş yerel hata/performans kayıtları + varsayılan kapalı, kullanıcının önizleyip onayladığı isteğe bağlı uzaktan rapor. |
| T-08 | AI model edinimi | **C:** Uygulamada kullanıcı başlatmalı indirme + bilgisayardan USB üzerinden çevrimdışı model içe aktarma. |
| T-09 | Medya kimliği | **B:** MediaStore ID/yol/boyut/tarih; belirsiz eşleşmede gerektiğinde içerik hash. Yanlış medyaya otomatik etiket yok. |
| T-10 | Depolama erişimi | **B:** MediaStore temel erişim + yalnız kullanıcı seçerse Android'in izin verdiği SAF klasör erişimi. T-01 taşıma yöntemi değişmez. |
| T-11 | Kaynak koruması | **B:** Önleyici kademeli yavaşlatma, gerekirse güvenli duraklatma; yeniden çalıştırma kullanıcı politikasına tabi. |
| T-12 | Yedek şifrelemesi | **C:** Keystore + kurtarma parolasıyla hibrit şifreli yedek. |
| T-13 | Taşıma geçmişi | **B:** Taşıma günlüğü + dosya bazında seçmeli güvenli geri alma; çakışmada üzerine yazma yok. |
| T-14 | Kabul testleri | **B:** Sentetik → küçük gerçek örnek → tam arşiv salt-okunur → dayanıklılık/kurtarma → kontrollü gerçek taşıma açılışı. |

**Açıklama:** T-05'te basit kullanıcı kontrollerinin seçilmesi, T-11'de seçilen güçlü otomatik güvenlik denetimlerini veya T-06'daki 3 widget türünü azaltmaz. T-02 günlük yedek isteği, Android/HyperOS'un kesin zamanlama garantisi anlamına gelmez; yapılmayan yedek durumu açıkça bildirilir. **v0.3'teki eski T-ID bölümünü kullanmayın.**

## 5. Mimari taslak (teknik öneri, henüz uygulama değil)

### 5.1 Modüller

```
Android UI (Kotlin + Jetpack Compose)           [D-01 ONAYLI]
   |-- Gallery & Review (F-13, F-14, F-15)
   |-- Categories & Examples (F-03, F-04)
   |-- People (F-05)
   |-- Search (F-12)
   |-- Settings & Permissions
   |-- Backup/Restore & Diagnostics
   |-- 3 Android Widgets (T-06)
            |
Use Cases / Authorization Gate
   |-- read-only media inventory (MediaStore + optional SAF)
   |-- AI indexing and recommendation queue
   |-- Media identity and reconciler
   |-- approved move/undo service (MediaStore-only, T-01)
   |-- job coordinator / pause / safety governor
            |
Local Room/SQLite: metadata, labels, decisions, embeddings,
job checkpoints, move journal, backup manifest, diagnostics
            |
Models: local ONNX / LiteRT candidate (test and license first)
```

- **Çekirdek teknoloji:** **Native Kotlin + Jetpack Compose (D-01 ONAYLI)**. Room/SQLite, WorkManager, MediaStore ve SAF diğer aday bileşenlerdir; seçilme gerekçeleri ve bağımlılık sürümleri ilgili D kararlarında ayrıca belirlenecek.
- **Uygulama verisi:** Medya dosyaları referans ve izinlerle okunur. Başta görsel indeks, etiketler ve kullanıcı kararları ayrı tablolarda tutulur. İndeks yeniden üretilebilir; onaylanmış insan kararları yeniden üretilebilir **değildir**, bu yüzden yedek önceliği onlardır.
- **Model motoru:** Lumen AI ciddi aday; fakat 1.0 öncesi kütüphane API'si değişebildiği için sabit commit/sürümle değerlendirilir. CPU, GPU ve NPU gerçek cihazda ayrı ayrı ölçülür; NPU hızlandırması **vaat edilmez**.
- **Eşzamanlılık:** İlk prototipte küçük batch ve tek indeksleme işçisi gibi düşük riskli ayarlar; gerçek eşikler benchmark sonrası. Yanlışlıkla ikinci job başlaması engellenir (unique work + iş kilidi).
- **Medyaya yazma sınırı:** Taşıma modülü ayrı katman, ayrı onay ve audit journal arkasında. AI modüllerinde Android medya yazma/silme kod yolu bulunmaz.
- **Yerel-öncelikli:** Fotoğraf dosyası, ham önizleme, gömülü vektörler ve kişi yüz tanıma temsilleri sunucuya aktarılmaz.

### 5.2 Önerilen veri varlıkları

| Tablo | İçerik |
|---|---|
| `MediaItem` | Geçici MediaStore URI/ID, mevcut klasör, boyut, değişiklik sinyalleri, kimlik eşleştirme durumu |
| `Category`, `MediaTag` | Hazır / kullanıcı kategorileri ve **onaylı** etiketler |
| `CategoryExample`, `Rejection` | Öğretilebilir kategori pozitif/negatif örnekleri |
| `Proposal`, `ReviewSession` | AI önerileri, güven skorları, varsayılan seçim, kullanıcı onayı |
| `PersonGroup`, `FaceRef` | Kişi kümeleri ve yerel hassas görsel temsiller |
| `EmbeddingIndex` | Sürümle ilişkilendirilmiş, yeniden üretilebilir vektörler |
| `ScanJob` | Kapsam, model sürümü, checkpoint, duraklatma/engel sebebi |
| `MoveJournal` | Kimlik, kaynak/hedef, kullanıcı onayı, önce/sonra durum, geri alma |
| `BackupManifest` | Yedek tarihi/türü/sürüm/hash/geri yükleme testi durumu |
| `DiagnosticEvent` | Özel verilerden arındırılmış sınırlı yerel teşhis |

**Özel veri ayrımı:** Backup için taşınabilir, doğrulanmış çekirdek metaveri paketi; büyük embedding indeksi isteğe bağlı yeniden üretilebilir cache. Kişi kayıtları ve ilişki verileri yedeğe dahil edilirken şifreli ve cihaz dışına çıkmayan varsayılanlar korunur.

## 6. Kritik kullanıcı akışları

### U-01 — İlk kurulum ve kapsam

1. Uygulama hiçbir işi kendiliğinden başlatmaz; izinler ve veri gizliliği açıklanır.
2. Gerekli kullanıcı izinleri yalnızca işlev kullanılırken istenir; tam/yalnız seçili medya izni durumları desteklenir.
3. Hangi klasörlerin ve hangi modüllerin tarama kapsamında olduğu gösterilir.
4. İndirme veya USB model içe aktarma kullanıcı başlatır; bütünlük ve sürüm uyumu doğrulanır.
5. İlk AI işi **salt-okunur** olarak başlar; model yoksa temel envanter/galeri çalışabilir.

### U-02 — 'Üniversite Tahtaları' kişisel kategorisi

1. Kullanıcı 1+ görseli örnek seçer, ad girer; hazır görsel embedding'lerden benzerlik araması yapılır.
2. Öneriler F-13 galerisinde tikli gelir; tam ekran/yakınlaştırma/tek tek işaret kaldırma bulunur.
3. Onay sonrası yalnızca seçilmiş fotoğraflara etiket uygulanır.
4. Reddedilenler/korunanlar etiketlenmeden doğru şekilde kaydedilir; sonraki önerilerde geri bildirim kullanılır.
5. **AI ağırlıklarını sürekli yeniden eğitme garantisi yok:** Embedding, prototip/kNN/öğrenilebilir küçük sınıflandırıcı değerlendirilir. Kalite ölçülmeden 'öğreniyor' şeklinde pazarlanmaz.

### U-03 — Silinecekler'e güvenli taşıma

1. Kullanıcı seçili medya listesini, adet ve mevcut/hedef yolunu önizler; ayrıca açık onay verir.
2. Sadece MediaStore üzerinden Android izinli doğrudan yeniden konumlandırma denenir. Hedef dizin medya türü açısından geçerli olmalıdır; fotoğraf ve videolara tek bir ortak fiziksel yol atanabileceği **cihaz testine bağlıdır**.
3. Her dosyanın işlemi kayıt altına alınır; izin reddi, çakışma, kayıp kaynak veya hata halinde değişiklik yapılmaz ve neden raporlanır.
4. İşlem sonunda gerçek MediaStore kaydı ve hedef görünürlüğü tekrar okunur. Başarısız adım 'başarılı' işaretlenmez.
5. Uygulama `Silinecekler` görünümünden dosyaları kullanıcıya sunar; asla bağımsız kalıcı silme eylemi yapmaz.
6. Hatalı seçimler T-13 geri alma ekranından seçilip yine izinli MediaStore taşıma yöntemiyle eski yerine taşınabilir.

**Taşıma kabul sorunu:** Android/HyperOS belirli medya türünün ilgili üst klasöre konmasını yasaklarsa bunu aşmak için sessizce kopyala/sil eklemeyiz. Test sonucu *açık teknik engel* kaydına yazılır; daha sonra kullanıcıyla yöntem değişikliği ayrı kararlaştırılır.

### U-04 — Arka plan / widget

- `KAPALI`: AI hiçbir otomatik işi başlatmaz; kullanıcı tekrar etkinleştirene kadar böyle kalır.
- `ELLE`: Kullanıcı başlatır/duraklatır; temel pil/termal güvenlik kuralları yine geçerlidir.
- `OTOMATİK`: Kullanıcı açıkça açmışsa cihaz şarjda ve boşta olduğunda analiz küçük işler halinde planlanır.
- Widget A minimal; B ilerlemeli+otomatik; C analiz/teşhis/yedek bilgili. Üçü de aynı merkezi durum kaynağını izler; widget işçisi AI çalıştırmaz.
- Android/HyperOS işin başlangıcını geciktirebilir, sonlandırabilir veya widget güncelleme sıklığını sınırlayabilir. Uygulama bunu saklamak yerine gösterir. Süresiz çalışan servis varsayılmaz.

### U-05 — Veri koruma, yedek ve geri yükleme

- Toplu etiketleme ve kullanıcı kararları Room işlemleriyle önce güvenle işlenir; bu işlemleri izleyen şifreli yedek planlanır. Günlük yedek de değişiklik varsa çalışır.
- Saklama: 3 işlem sonrası + 7 günlük + 4 haftalık koruma noktası. Aynı içerikli gereksiz yedeklerin tekrar tekrar oluşturulmaması ve depolama sınırı ayrıca belirlenir.
- **Hibrit anahtar mekanizması önerisi:** Bir rastgele veri şifreleme anahtarı (DEK), Keystore korumalı bir anahtarla ve kurtarma parolasından uygun KDF ile türetilmiş ikinci bir anahtarla ayrı ayrı sarılır. Şifreli paketin kendisi standart kimlik doğrulamalı şifreleme kullanır. Uygulama kaldırılınca Keystore anahtarı kaybolsa da kurtarma parolasıyla bağımsız anahtar açılabilir.
- Parola kaybedilir ve geçerli Keystore erişimi de kalmazsa yedek açılamayabilir. Kullanıcıya ilk kurulumda kurtarma parolasını **uygulama dışında** saklaması açıkça söylenir.
- Yedek: fotoğraf/video içermez, fakat fotoğraf kimliği/etiket/kişi verisi hassas olabilir. Kullanıcının seçtiği yerel SAF klasöründe doğrulanmış, sürümlü ve yeniden kurulum sonrası erişilebilir formatta tutulur.
- Geri yüklemeden önce mevcut verinin korunabilir kopyası, yedek bütünlüğü, şema sürümü, eşleştirme belirsizliklerinin güvenli çözümü ve kullanıcı onayı aranır. 'Yanlış etiket transferi' yerine 'eşleştirilemedi' sonucu tercih edilir.
- **Telefon içi yedek aynı cihazın tamamen kaybına karşı koruma sağlamaz.** İsteğe bağlı dışa aktarma geleceğe not edildi; bulut metaveri senkronizasyonu ertelendi.

## 7. Güvenlik ve Android sınırları

### 7.1 Android izinleri

- Android 15'te `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO` ve gerekiyorsa `READ_MEDIA_VISUAL_USER_SELECTED` ile tam/sınırlı seçim durumu açıkça yönetilir.
- SAF yalnız kullanıcı seçerse, yalnız sistem izin verirse. Android/data gibi korumalı yerlere erişim atlatılmaz.
- Medya yazma izni ve `MediaStore.createWriteRequest` (uygunsa) yalnız açıkça başlatılan taşıma/geri alma sırasında.
- Model indirme ve uzaktan rapor dışında ağ kullanımına gerek yok; açık kullanıcının istediği modüllerde `INTERNET` bildirimi kapsamı incelenir.
- Geniş dosya erişimi/root/erişilebilirlik otomasyonu istenmez.

### 7.2 Arka plan ve güç

- WorkManager şarj, boşta olma, pil ve depolama koşullarını destekler, ama **kesin saat ve sonsuz işlem süresi vaat etmez**.
- Android 15 hedefleyen bazı foreground service türleri (`dataSync`, `mediaProcessing`) arka planda belirli çalışma sürelerine tabidir. Uzun tarama parçalanmalı; iş duraklatılabilmeli.
- Xiaomi HyperOS'un agresif arka plan davranışı ve https://dontkillmyapp.com/xiaomi dikkate alınır. Güvenliği düşüren veya tüm pil korumalarını kaldırmayı zorunlu kılan talimatlar verilmez.
- Termal, pil, bellek, kalan depolama, uygulama ön planda/arka planda durumları izlenir; tüm cihaz ölçümleri Android tarafından doğrudan sağlanmaz. Ölçülebilen işaretlere göre koruma uygulanır.

### 7.3 Tehdit modeli (başlangıç)

| Risk | Kontrol |
|---|---|
| AI yanlış kategori veya yüz eşleştirmesi | Her öneri onaya tabi, düzeltilebilir, orijinal değişmez |
| Yanlış toplu taşıma | Bağımsız onay, tam önizleme, kaydedilen taşıma günlüğü, seçmeli geri alma |
| Aynı isimli farklı dosyalar | Mevcut kayda/URI'ye ve hedefe bak, çakışmada dur, asla üzerine yazma |
| İzin kesilmesi / erişimin daralması | İş durur, etiket saklanır, yeniden izin isteği kullanıcı eylemiyle |
| Veritabanı bozulması | Transaction + integrity check + ayrı sağlam yedek + onaylı restore |
| Anahtar kaybı | Keystore'a ek kurtarma parolası, test edilmiş yeni kurulum geri yüklemesi |
| Bozuk model / şüpheli kaynak | SHA-256 + sabit kaynak/sürüm + model lisansı kontrolü + çalıştırmadan önce uyumluluk |
| Termal/ANR/OOM | Düşük işçi sayısı, kademeli yavaşlatma ve duraklatma, crash güvenli mod |
| Loglardan mahremiyet sızıntısı | Dosya yolu/isim/özel etiket/ham görsel yok; yerel sınırlı rapor ve kullanıcı onaylı gönderim |
| Depolama dolması | Rezerv kontrolü, sağlam yedek üzerine yazmama, işlemi güvenle durdurma |

## 8. Açık kaynak ve AI bağımlılık stratejisi

**Kaynak değerlendirmesi (kod otomatik birleştirilmez):**

| Kaynak | Değer | Karar / dikkat |
|---|---|---|
| CleanSweep (`LoopOtto/cleansweep`) | Galeri-temizleme/benzerlik UX, Android medya işlemleri | **Kod/UX referansı**; GPL-3.0 kod doğrudan alınırsa birleşik dağıtım lisansı ve bildirimleri değerlendirilir. |
| Lumen / `lumen-ai` (`subhashhhhhh`) | Android üzerinde yerel arama, yüzler, etiketleme, model yaşam döngüsü | **Değerlendirilecek adaylardan biri**; tek motora veya tek projeye peşinen bağımlılık yok, API ve model lisansları doğrulanacak. |
| Memoria (`raslenabb12/Memoria`) | Fotoğrafla benzerlik arama, öğretilebilir akıllı albüm fikirleri | **Algoritma/UX referansı**. Bundled MobileCLIP-S0 model ağırlıklarının ayrı Apple lisansı var, aynen paketlenmeyecek. |

**Model başlangıç hipotezi:** Lumen AI kaynak belgelerinde hızlı arama için CLIP ViT-B/32 yaklaşık 240 MB; yüz modülü için YuNet/SFace yaklaşık 39 MB; daha ayrıntılı arama SigLIP 2 yaklaşık 670 MB olarak belirtiliyor. Bunlar **kaynak projenin yayınladığı dosya boyutlarıdır**, birleşik uygulamanın doğrulanmış boyutları değildir. İlk test minimal model setiyle yapılacak. Türkçe sorgu kalitesi ölçülecek; gerekirse ayrı dil desteği değerlendirilip lisansı incelenecek. NPU çalışması varsayılmayacak.

**Entegrasyon ilkeleri:** sabit sürüm/commit, lisans + model kartı + NOTICE, yazılım bileşen listesi (SBOM), manifest izin taraması, her modelin hash'i, benchmark, bağımlılık güvenlik incelemesi. İlk sürümde web hesap, bulut fotoğraf hizmeti veya uzaktan AI bulunmaz.

## 9. Geliştirme aşamaları ve çıkış kapıları

**Aşama M0 — Fizibilite, hiçbir gerçek medyaya yazma yok**
- Android 15/HyperOS üzerinde teknik spike APK: MediaStore tam/kısmi erişim, SAF, izin iptali, iş başlatma/durdurma, `RELATIVE_PATH` ve yazma istemi (yalnız oluşturulmuş sentetik test medyası).
- Birden fazla model/runtime adayında hız, bellek, termal ve Türkçe arama doğruluk denemesi: 50→200→1.000 örnek.
- **Çıkış:** Geçerli fiziksel taşıma yolu ispatlandı; model ve RAM uyumu belgelendi. Başarısızsa gerçek arşive geçilmez, sorun kaydı açılır.

**Aşama M1 — Çekirdek güvenli galeri**
- Medya envanteri/önizleme, kapsam seçimi, kaynak grupları, çoklu filtreler ve grid seçim; salt-okunur.
- Room kimliklendirme, değişim takibi ve izin durumları.
- **Çıkış:** Tekrarlanan taramalarda tutarlılık, yanlış medya eşleşmesi yok, 12.000 medyaya kadar salt-okunur test.

**Aşama M2 — Verinin dayanıklılığı**
- Kullanıcı kararları; yedekleme şifrelemesi, 3/7/4 saklama, geri yükleme, şema geçişi, crash güvenli mod, yerel teşhis.
- **Çıkış:** Yeniden kurulumdan kurtarma parolasıyla yedek açılır; bozulmuş ve kesilen yedeklerde sağlam sürüm korunur.

**Aşama M3 — Güvenli taşıma ve geri alma**
- Onay akışı, T-01 MediaStore taşıma, T-13 geçmiş/undo, farklı klasör ve tipler, isim/izin çakışmaları.
- **Çıkış:** Sadece sentetik dosyalarda hata ve güç/iş kesme testleri eksiksiz geçince gerçek arşivde elle onaylı sınırlı taşıma açılır.

**Aşama M4 — Yerel AI modülleri**
- Model indir/USB içe aktar ve doğrula; F-02 görsel benzerlik, F-03 kategoriler, F-05 kişiler, F-12 doğal dil arama.
- **Çıkış:** Kullanıcı onay akışı, gizlilik ve Türkçe/benzerlik kalite ölçümleri karşılanır; ısınma/performans eşiğinde iş duraklar.

**Aşama M5 — Öğretilebilir kategori ve kullanıcı arayüzü**
- F-04 pozitif/negatif örnekler, yeniden sıralama; F-13, F-14 etiketleme/filtreleme deneyimi; AI taslaklarıyla onaylı veri ayrımı.
- **Çıkış:** Test veri setinde kullanıcı düzeltmeleri sonraki sonuçlara tutarlı etki eder; farklı kullanıcı kararı önceki kararı sessizce değiştirmez.

**Aşama M6 — Widget, arka plan ve sistem teşhisi**
- T-05 sabit sade kontrol; T-06 A/B/C widget; T-07 isteğe bağlı gizlilik kontrollü rapor; T-11 korumalar.
- **Çıkış:** Kalıcı kapatma, izinli otomatik iş, Android iş kotaları, widget durum eşzamanlılığı ve yeniden başlatma testleri geçer.

**Aşama M7 — Kabul / sürüm adayı**
- Sentetik → 50 → 200 → 1.000 → ~12.000 medyada salt-okunur; ısınma, RAM, pil, depolama, ekran kilidi, izin değişikliği, çökme ve yeniden kurulum testleri.
- Yalnızca tüm kritik testler geçince gerçek arşivde onaylı taşıma kullanılabilir.
- **Çıkış:** P0 açık hata yok, veri bütünlüğü testleri geçmiş, yedek geri yükleme gerçek cihazda kanıtlanmış ve aşağıdaki kabul matrisi imzalanmış.

## 10. Test matrisi ve kabul kriterleri (taslak sınırlar + kesin ilkeler)

| ID | Senaryo | Kabul ölçütü |
|---|---|---|
| QA-01 | Salt-okunur analiz 50/200/1000/12.000 dosya | Kaynak medyanın içerik ve konumunda izinsiz değişiklik **0** |
| QA-02 | AI yanlış önerisi ve reddetme | Onaysız kalıcı etiket **0**; reddedilen adaylar korunur |
| QA-03 | Medya taşıma başarısızlığı/izin reddi | Dosya yerinde kalır; işlem 'başarılı' görünmez |
| QA-04 | Sentetik dosyalarda taşıma/geri alma | Uygun izinle doğru hedef, yanlış hedefe yazma/üzerine yazma **0** |
| QA-05 | İşlem sırasında kapanma, crash ve reboot | Kullanıcı kararları transaction/yedek ile korunur; çakışma tespiti, güvenli devam |
| QA-06 | Yedek + şifreli geri yükleme / uygulamayı kaldırma | Parolayla yeni kurulumda anlamlı verilerin geri kazanılması **başarılı** |
| QA-07 | Eski / bozuk / kesilmiş yedek | Doğrulanmamış yedek geri yüklenmez; son sağlam yedek korunur |
| QA-08 | İzin kısmi / geri alınmış | Yetkisiz medya okunmaz/taşınmaz; kullanılabilir durum açık gösterilir |
| QA-09 | Sıcaklık/pil/bellek/depolama baskısı | Erken yavaşlatma ve güvenli duraklatma tetiklenir; kritik ANR/OOM P0 hatası çözülmeden yayın yok |
| QA-10 | Kalıcı otomatik çalışma kapalı | Kullanıcı tekrar açmadıkça otomatik AI iş başlangıcı **0** |
| QA-11 | Üç widget aynı anda | Durumlar tutarlı, komutlar idempotent, widget üzerinden dosya taşıma/silme yok |
| QA-12 | Ağ kapalı | Yüklü modellerle tüm temel AI işlevleri çalışır; medya hiç upload edilmez |
| QA-13 | Türkçe doğal dil arama | Etiketlenmiş yerel test kümesinde ölçülen Precision@K / Recall@K kaydedilir; minimum hedef ilk benchmark'tan sonra kararlaştırılır |
| QA-14 | Model güncelleme/bozulma | Önceki çalışan model korunur; kullanıcı etiketleri kaybolmaz |
| QA-15 | Uzaktan teşhis raporu | Kullanıcı onayı olmadan ağ gönderimi **0**; kişisel veri ayıklama testi başarılı |

**Ölçülmesi gereken ama şu an sayı uydurulmayan metrikler:** tepe RSS/PS S RAM, işçi sayısı, fotoğraf başına süre, CPU/GPU kullanımı, pil tüketimi, cihaz termal sınıfı, indeks boyutu, seçilen K için precision/recall, widget gecikmesi. Güvenlik dışı performans hedefleri testten sonra kabul kriterine dönüştürülür.

**Planlanan negatif testler:** isim çakışması; MOV/MP4/HEIC; bozuk EXIF; video izinleri; klasör kapalı; SHA-256 hesaplanırken iptal; düşük alan; aynı medya silinmiş/taşınmış; model dosyası yanlış sürüm; güç tasarrufu; sınırlı medya erişimi; otomatik yedek sırasında uygulamanın öldürülmesi; yanlış kurtarma parolası; şema migration; tekrarlanan crash; Android izin isteğinin reddi.

## 11. Risk kaydı (başlangıç)

| Kod | Risk | Ciddiyet | Önlem / karar kapısı |
|---|---|---|---|
| R-01 | `RELATIVE_PATH` hedef klasör / video ve fotoğrafta davranış farkı | **Kritik** | M0 test; taşınamayan medya kalır; yöntem değişikliğinde yeni ADR |
| R-02 | Fotoğraf-yol kimliği değişince yanlış etiket eşleştirme | **Kritik** | T-09 hash gerektiğinde, belirsizi elle eşleştir |
| R-03 | Yedek için Keystore anahtarı kaybı | **Kritik** | T-12 kurtarma parolası + temiz yeniden kurulum testi |
| R-04 | Bozuk yedek veya kullanıcı kararları kaybı | **Kritik** | T-02/03 doğrulanmış sürümler + T-04 kurtarma |
| R-05 | HyperOS/Android arka plan işi durdurması | Yüksek | T-05/T-11 + kısa, durdurulabilir WorkManager + görünür durum |
| R-06 | Model RAM/ısınma/performans yetersizliği | Yüksek | Cihaz benchmark; düşük riskli model; ayrı çalışan modüller |
| R-07 | Türkçe arama başarısız veya hatalı kategorizasyon | Orta/Yüksek | Test kümesi, model adayı karşılaştırma, her zaman insan onayı |
| R-08 | Açık kaynak/model lisansı uyumsuzluğu | Yüksek | Kod ve ağırlıkları ayrı denetle; ilgili parçayı kullanma |
| R-09 | User 'Silinecekler' klasöründen manuel siler; undo imkânsız | Orta | Uygulama eski yer bilgisini tutar; artık bulunmayan dosyada geri alma yapılamayacağı açıklanır |
| R-10 | Yerel yedek ve telefonun birlikte kaybı | Yüksek | Kullanıcıya açık bildirim; harici metaveri kopyası ileride isteğe bağlı |
| R-11 | Yanlışlıkla analizin arka planda yeniden başlaması | Yüksek | Açık politika durumu, atomik komut, reboot testleri |
| R-12 | Kaynak kod proje bağımlılığı erken aşamada API değiştirir | Orta | Sürüm pinleme, adaptör arayüzü, smoke tests |

## 12. Belgelendirme ve geliştirme yönetimi

Projede sürdürülecek belgeler:

- `README.md`: Ürün hedefi, ilk kurulum, durum ve kapsam sınırı.
- `docs/PRD.md`: Onaylanmış F özellikleri, kullanıcı senaryoları, ekran akışları.
- `docs/SRS.md`: Android davranışı, P0 kuralları, T kararları, hata durumları.
- `docs/ADR/`: Büyük mimari kararların nedeni, alternatifleri ve sonucu (`ADR-001-MediaStore`, `ADR-002-BackupEncryption`, `ADR-003-BackgroundJobs` vb.).
- `docs/SECURITY.md`: Tehdit modeli, izinler, taşımada kanıt zinciri, şifreli yedek, log gizliliği.
- `docs/TEST_PLAN.md`: QA senaryoları, ölçümler, test cihazı ve sürüm bilgisi, geçiş kapıları.
- `docs/RISKS.md`: Riskin sahibi, etkisi, bulgusu, açık/kapalı durumu.
- `docs/DEPENDENCIES.md`: Kod/model kaynağı, lisans, sürüm, SHA-256, güvenlik incelemesi.
- `CHANGELOG.md`: Sürüm farkları ve veri migrasyonları.
- `docs/USER_GUIDE.md`: Önizleme, onay, taşıma/geri alma, yedek geri yükleme, widget/HyperOS izinleri.

**Değişiklik politikası:** Kesin F ve T kararları sessizce yeniden yorumlanmaz. Değişiklik için yeni ADR veya karar revizyonu, gerekçe, geriye dönük uyumluluk ve test etkisi yazılır. Her sürümde bilinen sınırlamalar görünür tutulur.

### 12.1 Tek tek doğrulanması gereken kalan teknik sorular (yeni ürün özellikleri değil)

1. `Silinecekler` için kullanıcı tarafından seçilecek gerçek klasörün Android'in fotoğraf/video konum kısıtlarıyla uyumu; görüntü ve video için ayrı fiziksel hedef gerekip gerekmediği.
2. Lumen AI'ın tam kapsamı ve ilgili modülün durdurulabilir çalışma/USB model import uyumu; gerekirse adaptör yazılması.
3. Türkçe anlamsal arama için mevcut model yeterli mi? Çevrimdışı diller arası model gerekiyor mu?
4. 12.000 dosyanın indeksleme bellek, batarya ve alan gereksinimi nedir? Model paketlerinin SHA-256 / lisans kaynakları neler?
5. Tamamen 'kapalı' mod ile zamanı gelen yedeklerin ilişkisi: **AI pasif kalır**, önemli işlem yedekleri önceliklidir; sistem kapatılmışsa günlük yedeğin ertelenmesi kullanıcıya açık gösterilir.
6. Geri alma işlemi için dosyanın manuel silindiği/taşındığı durumdaki anlaşılır hata akışı.
7. Widget sistem tarafından güncellenmezse son başarılı durumun zaman damgası ve 'güncel olmayabilir' uyarısı.
8. T-07 uzaktan raporlama için sağlayıcı seçimi, ağ izni ayrımı ve kişisel veri redaksiyon testi; henüz sunucu yok.
9. Yedek geri yükleme sırasında önceki etiketlerin kullanıcı tercihlerine göre birleştirme/yerine koyma politikası (varsayılan güvenli önizleme).

Bu başlıklar **henüz yapılmamış deneyleri** temsil eder; kullanıcı tarafından onaylanan özellikleri değiştirmez.

## 13. İlk somut geliştirme işi (M0 başlangıcı)

**Hedef:** Gerçek fotoğrafları analiz etmeden ve taşımadan önce Xiaomi 14T'de küçük bir **Safety Spike APK** ile şu soruları kanıtlamak:

1. `MediaStore` envanterinden örnek test medyalarının türünü, URI'sini ve mevcut konumunu okuyabilir miyiz?
2. Uygulamanın **kendisi tarafından oluşturulan sentetik test fotoğrafı** ve videosunu Android'in `RELATIVE_PATH` yöntemiyle gerçek `Silinecekler` dizinine taşıyabilir ve geri alabilir miyiz? Kullanıcı onayı nerede gerekir?
3. Android/HyperOS arka plan işini kilit ekranında ve pil kısıtı altında nasıl sonlandırıyor; checkpoint korunuyor mu?
4. Model örneği 50, 200, 1.000 fotoğrafta ne kadar RAM/ısı/pil kullanıyor?
5. Keystore + kurtarma parolasıyla oluşturulan örnek yedeği uygulamayı kaldırıp yeniden kurduktan sonra açabiliyor muyuz?

**M0 bitmeden yapılmayacaklar:** 12.000 dosyanın tamamına AI yüklemek; gerçek arşivde toplu taşıma; medya dosyalarını silmek; fonksiyonu kanıtlanmamış modele bağımlı temel veri sistemi oluşturmak.

## 14. İncelenen kaynaklar ve sürüm notları (31.10.2026)

**Android resmî kaynakları**
- MediaStore / medya izinleri: https://developer.android.com/training/data-storage/shared/media
- Medya alanları (`RELATIVE_PATH`): https://developer.android.com/reference/android/provider/MediaStore.MediaColumns
- Android 14+ seçili medya erişimi: https://developer.android.com/about/versions/14/changes/partial-photo-video-access
- WorkManager koşulları: https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work
- WorkManager: https://developer.android.com/reference/androidx/work/WorkManager
- Android 15 foreground service zaman sınırları: https://developer.android.com/develop/background-work/services/fgs/timeout
- Xiaomi / HyperOS arka plan bilgilendirmesi: https://dontkillmyapp.com/xiaomi

**Üçüncü taraf kaynak adayları**
- CleanSweep GPL-3.0: https://github.com/LoopOtto/cleansweep
- Lumen Android galerisi Apache-2.0: https://github.com/subhashhhhhh/Lumen
- Lumen AI kütüphanesi Apache-2.0 (erken aşama): https://github.com/subhashhhhhh/lumen-ai
- Memoria kodu Apache-2.0, model ağırlıkları farklı şartlarda: https://github.com/raslenabb12/Memoria

---

**Son karar:** F-01–F-15 ve T-01–T-14 görüşmesi tamam. Proje artık M0 fizibilite/kritik deney, dokümantasyon, mimari adaptör prototipi ve kontrollü cihaz testlerine geçmeye hazır. Birleşik APK henüz geliştirilmedi; performans ve veri taşıma konusunda test kanıtı yok.


## 15. Geliştirme ortamı ve teknik karar durumu (v1.8 güncel; eski kayıtlar tarihsel)

Bu bölüm, 31.10.2026 tarihindeki teknik görüşmelerle güncellendi. **Mevcut F-01–F-15 ve T-01–T-14 kararları değiştirilmemiştir. D-01–D-07 kararlarının tümü kesinleşmiştir.** Aşağıdaki eski sürüm alt bölümleri tarihsel kayıt niteliğindedir; güncel D-07 kararı için §17 geçerlidir.

### 15.1 Kesinleşenler / öneriler / bilinmeyenler

| Konu | Durum | Açıklama |
|---|---|---|
| Hedef cihaz | ONAYLI | Xiaomi 14T, Android 15, HyperOS 2.0.208.0 |
| İşlev kapsamı | ONAYLI | F kararları (ilk sürüm, ertelenen, kapsam dışı) |
| Güvenlik ve politika | ONAYLI | T kararları; özellikle otomatik silmeme, onaylı taşınma ve veri koruma |
| Geliştirici bilgisayarı | DOĞRULANACAK | Önceki bilgi: Windows, 16 GB RAM, RTX 3060 6 GB; OS sürümü, SSD boş alanı, CPU, ADB erişimi henüz teyit edilmedi |
| IDE ve test cihazları | **ONAYLI (D-02)** | Android Studio kararlı sürüm + Android Emulator + gerçek Xiaomi 14T (USB/ADB); kurulum ve cihaz bağlantısı henüz doğrulanmadı |
| Android çatı / UI | **ONAYLI (D-01)** | **Native Kotlin + Jetpack Compose**. Öncelikle Android; Flutter/React Native kullanılmayacak. |
| Yerel veritabanı | ÖNERİ | Room / SQLite; şema ve versiyonlama kesinleşmedi |
| Arka plan işleri | ÖNERİ | WorkManager + kalıcı iş durumları; Android 15 / HyperOS üzerinde ölçülecek |
| Widget geliştirme | ÖNERİ | Jetpack Glance veya gerekirse platform RemoteViews; üç tür widget kullanıcı tarafından onaylı |
| Android SDK / minSdk / targetSdk | **KISMEN ONAYLI (D-03)** | **minSdk = 35 (Android 15)**; targetSdk, compileSdk ve kesin araç zinciri sürümleri uyumluluk kararı/testi bekliyor |
| JDK / Kotlin / Compose / AGP / Gradle | AÇIK | Uyumlu kararlı sürümler birlikte seçilip kilitlenecek; keyfi 'en güncel' kurulmayacak |
| AI mimarisi | **ONAYLI (D-06 C)** | Çoklu motor adaptörleri ve değiştirilebilir model sağlayıcıları; hangi runtime ve modellerin kullanılacağı araştırma + cihaz testleriyle belirlenecek. CPU/GPU/NPU doğrulanmamış. |
| Git / Gradle modül politikası | **ONAYLI (D-05)** | Tek Git deposu; dört başlangıç modülü `:app`, `:core:contracts`, `:core:storage`, `:feature:ai`. Kotlin DSL + sürüm kataloğu; kod/veri gizliliği. Tam bağımlılık sürümleri henüz sabitlenmedi. |
| CI / Android test altyapısı | **ONAYLI (D-07 C)** | Otomatik birim/entegrasyon/emülatör/UI, regresyon, hata enjeksiyonu, statik/güvenlik/bağımlılık taramaları; gerçek cihazla ayrı kabul kapısı. Uygulama ve testler henüz kurulmadı. |
| Gerçek APK / performans | KANITLANMADI | APK geliştirilmedi; cihaz üzerinde hız/ısı/RAM/taşıma testleri yapılmadı |

### 15.2 Geliştirme ortamı taslağı (D-01–D-07 onaylı; kurulum doğrulanacak)

- **Masaüstü:** Windows 64-bit bilgisayar ve Android Studio (kararlı/uyumlu sürüm); mümkünse SSD üzerinde proje.
- **Test cihazları (D-02 ONAYLI):** Android Emulator (Android 15 başta olmak üzere sanal cihaz profilleri) **ve** gerçek Xiaomi 14T (USB üzerinden ADB). 16 GB RAM ile eşzamanlı Studio/emülatör performansı ölçülecek; emülatör testi gerçek cihaz testinin yerine geçmeyecek.
- **Uygulama (D-01 ONAYLI):** Native Kotlin + Jetpack Compose; Flutter/React Native ve çalışma için zorunlu Java/Python sunucusu kullanılmayacak. JVM araç zinciri (Gradle/JDK) ise derleme için gerekecek.
- **Kalıcı veri:** Room/SQLite; fotoğrafların kendisi uygulama veritabanına kopyalanmayacak.
- **Arka plan:** WorkManager ile kısa ve durdurulabilir işler, kalıcı checkpoint ve kullanıcı izin politikası.
- **Android medya:** MediaStore + isteğe bağlı SAF; taşıma T-01'deki yöntemle sınırlı.
- **Widget:** Üç widget türü, ortak durum deposu; Jetpack Glance öncelikli aday, bileşen kısıtları prototiple doğrulanacak.
- **AI:** Modüler model adaptörü; gerçek telefon benchmark'ı ve lisans doğrulaması gerçekleşmeden motor kesinleştirilmeyecek.
- **Derleme güvenliği:** Gradle Wrapper, bağımlılık sürümleri için kilitli katalog; derleme ve test koşulları README'ye yazılacak.
- **Git / D-05 ONAYLI:** Tek depo, başlangıçta `:app`, `:core:contracts`, `:core:storage`, `:feature:ai`; kaynak kod + belgeler sürüm kontrolünde, yerel medya/yedekler/anahtarlar/loglar `.gitignore` ile dışarıda tutulacak.
- **D-07 C / otomasyon ONAYLI:** Kapsamlı test piramidi, tekrarlanan regresyon, kontrollü hata enjeksiyonu, statik/güvenlik ve üçüncü taraf bağımlılık kontrolleri; test raporları; GitHub Actions uygun bir CI adayıdır, servis ve maliyet koşulları ayrıca doğrulanacaktır. Yalnız sentetik test verisi kullanılır (§17).

### 15.3 Geliştirme ortamı seçim kapısı (D kararları)

**D-01–D-07 karar görüşmesi tamamlandı.** Aşağıdaki liste kesin seçimlerin özetidir; önceki sürümlerdeki "açık" işaretleri tarihsel kayıttır:

1. **D-01 — Android uygulama teknolojisi [ONAYLI]:** **Native Kotlin + Jetpack Compose.** Flutter/React Native reddedildi; gerekçe: Android 15/HyperOS, MediaStore, WorkManager, cihazda AI ve 3 widget için doğrudan platform entegrasyonu. Bu karar uygulanabilirlik testlerinin yerine geçmez.
2. **D-02 — IDE ve ilk kurulum [ONAYLI]:** **B — Android Studio kararlı sürüm + Android Emulator + gerçek Xiaomi 14T.** SDK Manager, uyumlu JDK ve Platform-Tools kullanılacak. 16 GB RAM kaynak ölçümü ve D-04 cihaz bağlantı testleri gerekli.
3. **D-03 — Hedef API politikası [ONAYLI]:** **A — Android 15 ve üzeri, `minSdk = 35`.** `targetSdk`/`compileSdk` ve sürüm sabitleme henüz açık.
4. **D-04 — Cihaz bağlantısı [ONAYLI: B]:** USB/ADB esas, isteğe bağlı güvenilir Wi-Fi debugging; gerçek fotoğraflara yazma yok.
5. **D-05 — Modül mimarisi ve depo [ONAYLI]:** **B — Tek repo + dengeli dört başlangıç modülü**. Güvenlik ayrımı, veri gizliliği, test verisi ve bağımlılık kuralları zorunlu.
6. **D-06 — AI runtime / model kararı [ONAYLI: C]:** Başlangıçtan çoklu AI motoru adaptör mimarisi; runtime/model seçimi, lisans, bellek/sıcaklık, Türkçe arama ve cihaz uyumluluğu araştırma ve gerçek cihaz deneyleriyle belirlenecek. §15.21 ve §16.
7. **D-07 — Test otomasyonu [ONAYLI: C]:** kapsamlı birim/entegrasyon/UI/emülatör testleri; hata enjeksiyonu, güvenlik/statik/bağımlılık analizleri; CI ve tekrarlanan regresyon; gerçek Xiaomi 14T üzerinde ayrıca T-14 kabul testleri. Ayrıntı §17.

### 15.4 Bundan sonraki görüşmelerde revizyon yöntemi

1. Bir sonraki **açık kararı** sor; kullanıcının önceden yanıtladığı F/T kararlarını tekrar sorma.
2. Her karar için `ONAYLI`, `ÖNERİ`, `DOĞRULANACAK` veya `KANITLANDI` statüsü ve gerekçe kaydet.
3. Cihaz üzerinde test edilmemiş performans ve Android davranışlarını kesin gerçek gibi yazma.
4. Var olan kabul edilmiş bir kararla çelişki oluşursa otomatik değiştirme; yeni ADR ile gerekçe, risk ve etkilenen QA testlerini göster.
5. Her anlamlı revizyonda yeni belge sürümü ve kısa değişiklik kaydı oluştur; önceki sürümü sakla.
6. Yeni bir teknoloji seçerken sadece işlevini değil: model/kod lisansını, minSdk uyumunu, bellek, disk, pil, çevrimdışı çalışma ve uzun vadeli bakım maliyetini de değerlendir.
7. Her kod değişikliği ve test önerisi için **orijinal medya salt okunur** başlangıç politikası korunacak; gerçek taşıma yalnız ayrı kabul kapısından sonra açılacak.

### 15.5 v1.1 değişiklik kaydı

- Teknik gereksinim kararları (F/T) yeniden kontrol edilerek değiştirilmeden korundu.
- Geliştirme ortamının henüz seçilmediği açıkça kayıt altına alındı.
- Varsayılan yerel Android yığını *öneri* olarak kaydedildi, kullanıcı onayı bekleniyor.
- D-01–D-07 geliştirme ortamı kararları ve gelecek görüşmelerde belge güncelleme kuralı eklendi.


### 15.6 D-01 — Resmî teknoloji kararı (ADR-D-01, ONAYLI)

- **Karar tarihi:** 31 Ekim 2026.
- **Kullanıcının onayladığı seçenek:** A — **Native Kotlin + Jetpack Compose**.
- **Kapsam:** Android uygulamasının ana dili Kotlin, kullanıcı arayüzü Jetpack Compose; işletim sistemi işlevleri için doğrudan Android SDK API'leri kullanılır.
- **Gerekçe:** Ürün yalnızca Xiaomi 14T/Android üzerinde hedefleniyor. MediaStore ile onaylı taşıma, isteğe bağlı SAF, arka plan/termal denetim, üç widget, cihaz üzerinde modeller ve güvenli izin akışları platforma özgü. Çapraz platform katmanı eklemeye ihtiyaç yok.
- **Dışlanan ana alternatifler:** Flutter/Dart ve React Native ana uygulama çatısı olarak kullanılmayacak. İleride üçüncü taraf bir kütüphanenin yerel C/C++ kodu barındırması bu kararla çelişmez; yalnız zorunlu ve test edilmişse JNI/NDK katmanı eklenebilir.
- **Bağımlı ve henüz açık kararlar:** D-02 IDE/kurulum; D-03 Android SDK/uyumluluk; D-04 fiziksel cihaz bağlantısı; D-05 modül/depo; D-06 AI runtime ve lisans; D-07 test otomasyonu. Kotlin, Compose BOM, AGP, Gradle, JDK ve Android SDK tam sürümleri **henüz kilitlenmedi**.
- **Kanıt seviyesi:** Kullanıcı kararı kesin, derleme veya telefon üzerinde çalışma henüz doğrulanmadı.

### 15.7 D-02 için değerlendirme kriterleri (karar verildi; tarihsel alternatifler)

- **A — Android Studio kararlı sürüm; Android SDK/Platform-Tools SDK Manager ile; Studio'nun uyumlu JDK'sı; gerçek cihazı esas alan kurulum (öneri).** Başlangıçta emülatör kurma zorunluluğu yok.
- **B — ONAYLI: Android Studio kararlı sürüm + Android Emulator kurulumunu da baştan ekle.** Ek kaynak tüketimi 16 GB RAM ortamında ölçülecek; gerçek Xiaomi cihaz testi yine zorunlu.
- **C — Hafif editör + Android SDK komut satırı + Gradle.** Daha düşük IDE yükü olabilir ama yapılandırma, Compose önizleme ve Android hata ayıklama deneyimi daha zahmetli.
- **Güvenlik/kurulum ölçütü:** Yalnız resmî indirme kaynakları; projenin bir kez derlenmesi; boş örnek uygulamanın USB üzerinden telefona kurulması (USB izni ve bağlantı adımı ayrıca D-04'te netleştirilecek). Sürümler resmi uyumluluk tablolarına göre sonradan sabitlenecek.

### 15.8 v1.2 değişiklik kaydı

- D-01 A seçeneği kullanıcı tarafından onaylandı; Kotlin + Jetpack Compose öneriden **kesin teknik karara** yükseltildi.
- Açık kararlar D-02–D-07 olarak korundu; D-02 seçenekleri ve ölçütleri netleştirildi.
- F-01–F-15 ve T-01–T-14 kararları değiştirilmedi. Test edilmemiş cihaz davranışları 'kanıtlandı' olarak işaretlenmedi.


### 15.9 D-02 — Resmî geliştirme ortamı kararı (ADR-D-02, ONAYLI; v1.3)

- **Karar tarihi:** 31 Ekim 2026.
- **Kullanıcının onayladığı seçenek:** **B — Android Studio + Android Emulator + gerçek Xiaomi 14T.**
- **Masaüstü:** Windows 64-bit üzerinde Android Studio kararlı sürüm, Android SDK (SDK Manager üzerinden), Platform-Tools/ADB, Android Emulator ve uyumlu gömülü JDK. Android Studio, Kotlin, Compose BOM, AGP, Gradle, Build-Tools ve SDK tam sürümleri henüz kilitlenmedi.
- **Test rolleri:** Emülatör; UI, API uyumluluğu, sentetik veri, kontrollü hatalar ve tekrarlanabilir senaryolar. Xiaomi 14T; HyperOS/izinler, gerçek MediaStore taşıması, termal/RAM/pil etkisi, arka plan kısıtları, model performansı ve güvenli kabul testleri.
- **Kaynak sınırlaması:** Geliştirici bilgisayarındaki 16 GB RAM ile emülatör ve Android Studio eşzamanlı kullanımının performansı ön testle ölçülecek. Gerektiğinde daha hafif sanal cihaz profili ve testlerin sırayla çalıştırılması uygulanacak; emülatör kararı iptal edilmeyecek.
- **Güvenlik kapısı:** Emülatör hiçbir şekilde cihazdaki gerçek medya taşıma testinin yerine geçmez; gerçek medya üzerinde değişiklik ancak önce test dosyalarıyla başarılı taşıma/geri alma doğrulandıktan ve kullanıcı onayı alındıktan sonra.
- **Kanıt seviyesi:** Karar **ONAYLI**; yazılımların kurulduğu, emülatörün çalıştığı, USB/ADB bağlantısının doğrulandığı veya uygulamanın derlendiği **henüz KANITLANMADI**.
- **D-03 daha sonra ONAYLANDI (v1.4):** `minSdk=35`; `targetSdk` ve `compileSdk` kesinleştirilmedi. Bu eski bölümün tarihsel D-03 açık notu yerini §15.11 kararına bırakır.

### 15.10 v1.3 değişiklik kaydı

- Kullanıcının **D-02 B** kararı kesinleştirildi; Android Studio ve Android Emulator ile gerçek Xiaomi 14T birlikte geliştirme/test kapsamına alındı.
- Eski `emülatör opsiyonel` varsayımı kaldırıldı; 16 GB RAM kaynak maliyeti ve gerçek cihaz test zorunluluğu açıkça işlendi.
- D-03–D-07 açık kaldı. Önceki F-01–F-15, T-01–T-14 ve D-01 kararları değiştirilmedi.


### 15.11 D-03 — Android minimum sürüm politikası (ADR-D-03, ONAYLI; v1.4)

- **Karar tarihi:** 31 Ekim 2026.
- **Kullanıcı seçimi:** **A — Android 15 ve üzeri**; uygulamanın başlangıç minimumu **`minSdk = 35`**.
- **Hedef:** İlk sürüm Xiaomi 14T / Android 15 / HyperOS 2.0.208.0. Android 16 ve sonrası için ayrı test yapılmadan çalışacağı iddia edilmeyecek.
- **Bilinçli sınırlama:** Android 14 ve daha eskisi APK yükleme kapsamı dışında kalır. Daha sonraki sürümlerde `minSdk` düşürülecekse API korumaları, farklı izin akışları, medya davranışları, WorkManager, widget ve model çalışma zamanı uyumluluğu yeniden tasarlanıp test edilir.
- **Henüz sabitlenmeyenler:** `compileSdk`, `targetSdk`, AGP, Gradle, Kotlin, Compose BOM, JDK, SDK Build-Tools. Bu değerlerin otomatik olarak 35 seçileceği anlamına gelmez. Resmî API/araç uyumluluğuyla birlikte belirlenecek.
- **Yayın uyarısı:** İleride Google Play'e yükleme kararı verilirse o tarihteki zorunlu `targetSdk` gereksinimi ayrıca karşılanacak; `minSdk` ile karıştırılmayacak. 31.10.2026 itibarıyla Google Play yeni uygulamalar/güncellemeler için genel olarak API 36+ hedefliyor: https://support.google.com/googleplay/android-developer/answer/11926878
- **Kanıt seviyesi:** Ürün kararı onaylı; APK henüz derlenmedi ve farklı Android sürüm/üretici cihazları üzerinde doğrulanmadı.

### 15.12 Kalıcı cihaz taşınabilirliği yönergesi (yeni proje kuralı)

**Kullanıcı talimatı:** Xiaomi 14T, HyperOS, çipset, ROM, launcher veya Android sürümüne özel her karar için ileride farklı Android telefona uyarlamada yapılacak teknik değişiklikler ve doğrulamalar da belgelenmeli. İlk sürümün koduna bugün gereksiz çoklu-cihaz karmaşıklığı eklenmeyecek. Uygun arayüz/adapter sınırları seçilerek gelecekte geçiş zorlaştırılmayacak.

Her yeni cihaz-özel kararın altına zorunlu **`Taşınabilirlik / İleride uyarlama`** kaydı eklenir:

1. **Bağımlılık:** Hangi Android API'sine, Xiaomi/HyperOS davranışına veya donanım hızlandırıcısına bağlı?
2. **Başka cihaza geçişte değişecekler:** Kod, izin akışı, model/runtime, arka plan yönetimi, widget, test verisi veya kullanıcı yönergeleri.
3. **Risk ve veri güvenliği:** Farklı cihazda yanlış etiket eşleştirme, taşıma, yedek/kurtarma ve AI performansı riski.
4. **Test matrisi:** API sürümü, üretici/ROM, RAM/SoC, model backend'i, medya türleri, arka plan ve kurtarma.
5. **Durum:** `BİLİNEN / ÖNGÖRÜ / DOĞRULANACAK / KANITLANDI`; farklı telefonlarda yapılmamış testi kanıt olarak gösterme.

| Bugünkü cihaz-özel alan | Gelecekte olası uyarlama | Test veya işlem |
|---|---|---|
| Xiaomi HyperOS 2 arka plan davranışı | Samsung One UI / Pixel Android / başka OEM pil yönetimi | WorkManager ve kullanıcıya gösterilen arka plan izin yönergelerini OEM bazında test et |
| MediaStore `RELATIVE_PATH` taşıma | Farklı Android sürümleri / OEM sağlayıcılar | Sentetik medyada klasör taşıma, onay, izin geri alma ve rollback doğrula |
| Dimensity 8300-Ultra ve ML hızlandırması | Snapdragon, Exynos, Tensor vb. CPU/GPU/NPU | Model formatı, runtime sağlayıcısı, bellek ve gerçek sıcaklık/pil ölçümü |
| `minSdk=35` | Android 14 ve öncesi cihazları kapsama | `minSdk` azaltılırsa koruyucu API dallanması, izin ve medya işleme testleri |
| Üç widget türü | Farklı launcher / boyut ızgaraları | Yerleşim, resize, güncelleme sıklığı ve widget kontrol güvenliği |
| Cihazda şifreli yedek ve Keystore | Yeni cihaz / yeniden kurulum / farklı güvenlik donanımı | Kurtarma parolasıyla dışa aktarılmış şifreli yedeği bağımsız yükleme testi |

**Mimari kural:** Platform uyarlamaları doğrudan AI veya UI veri modellerine gömülmeyecek. Gerektikçe `MediaAccess`, `WorkScheduler`, `ModelBackend`, `DeviceSafetyMonitor`, `WidgetState` gibi arayüz sınırları kullanılabilir; fakat ilk sürümde bütün üreticiler için soyutlama yazmak zorunlu değildir.

### 15.13 D-04 için tarihsel seçenekler (v1.4; v1.5 sonrası karar için §15.15 geçerlidir)

- **Konu:** Xiaomi 14T ile geliştirici bilgisayarı arasında hata ayıklama ve APK yükleme bağlantısı.
- **D-02 ile bağlı sabit:** Gerçek telefon ve emülatör her ikisi de test kapsamındadır; gerçek cihaz USB/ADB bağlantısı esas alınacaktır.
- **A — Yalnızca USB/ADB:** Veri aktarımını destekleyen USB kablo, geliştirici seçenekleri, USB debugging, Windows gerekirse OEM sürücüsü ve Android Studio cihaz seçimi. Wi‑Fi debug kurulmaz.
- **B — USB birincil + isteğe bağlı Wi‑Fi debugging (öneri):** USB bağlantısı zorunlu birincil yol; gerekirse aynı güvenilir yerel ağda Android 11+ kablosuz debug eşleştirmesi. Kullanılmadığında kablosuz hata ayıklama kapalı tutulur.
- **C — USB ve Wi‑Fi + ekran yansıtma:** B seçeneğine ek Android Studio device mirroring iş akışı ve daha kapsamlı cihaz etkileşimi; ek kaynak tüketimi ve Xiaomi uyumu test edilir.
- **Gizlilik:** Güvenilmeyen bilgisayara ADB izni verilmez; root, bootloader unlock veya güvenliği azaltan Xiaomi özel anahtarlar talep edilmez. Debug yetkileri test sonrasında devre dışı bırakılabilir.
- **Doğrulama:** `adb devices` üzerinde `device` durumu; örnek `Hello World` Compose APK'nın hem emülatörde hem Xiaomi 14T'de açılması; yalnızca sentetik test verisi kullanılması.
- **Resmî kaynaklar:** https://developer.android.com/studio/run/device ; https://developer.android.com/studio/debug/dev-options ; https://www.mi.com/uk/support/faq/details/KA-547761/

### 15.14 v1.4 değişiklik kaydı

- **D-03 A** kesinleştirildi (`minSdk = 35`, Android 15 ve üzeri).
- `targetSdk` / `compileSdk` değerlerinin seçilmediği netleştirildi; Google Play yayın koşulları geleceğe ilişkin kontrol maddesi olarak eklendi.
- Kullanıcı talimatıyla yeni **cihaz taşınabilirliği / uyarlama notları** kuralı ve ilk uyarlama matrisi oluşturuldu.
- v1.4 yayımlandığı anda D-04 seçenekleri açık ve **henüz karar verilmemişti**; v1.5 itibarıyla §15.15 kesin karardır.
- Eski dosyanın başlığındaki 1.2 sürüm bilgisi, D-02 onayını içeren v1.3 dosyasından devralınan meta veri hatası olduğundan düzeltildi.
- F-01–F-15, T-01–T-14, D-01 ve D-02 kararları değiştirilmedi.


### 15.15 D-04 — USB birincil, isteğe bağlı Wi-Fi ADB (ADR-D-04, ONAYLI; v1.5)

- **Karar tarihi:** 31 Ekim 2026.
- **Kullanıcı seçimi:** **B — USB/ADB ana bağlantı; güvenilir yerel ağda Wi-Fi üzerinden hata ayıklama isteğe bağlı.**
- **Birincil yol:** Veri aktarımını destekleyen USB kablosu, Android geliştirici seçenekleri, USB hata ayıklama, ADB yetkilendirmesi, Android Studio Run/Debug, Logcat ve gerektiğinde Windows USB sürücü çözümlemesi.
- **İsteğe bağlı Wi-Fi yolu:** Android 15 cihaz ile geliştirici bilgisayarı aynı güvenilir yerel ağdaysa Android Studio'nun **Pair Devices Using Wi-Fi** akışı veya ADB'nin resmî eşleştirme yöntemi kullanılabilir. Dış internet bağlantısı zorunlu değildir. Wi-Fi hata ayıklama kullanılmadığında kapatılır; eşleşmiş cihazlar kullanıcı tarafından iptal edilebilir.
- **Asgari yetki:** Root, bootloader kilidini açma, güvenilmeyen bilgisayara geliştirici yetkisi verme, gereksiz Xiaomi özel geliştirici izinleri yok. İlk testlerde gerçek medya arşivine yazılmaz.
- **İlk kabul testleri (henüz gerçekleştirilmedi):**
  1. Telefon USB ile bağlandığında `adb devices` durumunun `device` olması ve anahtar onayının doğru çalışması.
  2. Sentetik verili boş Kotlin/Compose uygulamasının hem Android Emulator hem Xiaomi 14T üzerinde derlenip açılması.
  3. Güvenilir Wi-Fi ağı ile isteğe bağlı eşleştirme/bağlantı, Logcat erişimi ve bağlantı kesilmesinde güvenli davranış.
  4. Wi-Fi debug kapatıldıktan veya eşleştirme iptal edildikten sonra kablosuz ADB erişiminin kesildiğinin kontrolü.
- **Kanıt seviyesi:** Karar **ONAYLI**; USB/Wi-Fi ADB bağlantısı, IDE kurulumu ve gerçek cihaz testleri **DOĞRULANMADI**.

**Taşınabilirlik / İleride farklı cihazlara uyarlama (D-04):**

| Bağımlılık | Farklı cihazda kontrol | Güvenlik / test gereği |
|---|---|---|
| USB/ADB sürücüleri, OEM yetkilendirme | Samsung/Pixel/başka Android cihazın sürücü ve geliştirici ayar ekranları | RSA yetkisi ve `adb devices` doğrulaması; izinsiz cihaz komutu yok |
| Kablosuz ADB eşleştirmesi | Android sürümü, OEM menüsü, kurumsal ağ ve Wi-Fi istemci yalıtımı | Yalnız güvenilir ağ, ayrı eşleştirme testi; kullanımdan sonra kapatma |
| Emülatör ile gerçek telefon farkı | Üretici ROM'ları, USB/Wi-Fi bağlantısı, Logcat davranışı | Emülatör geçse bile gerçek cihaz testini atlama yok |
| Android API geçişleri | `minSdk=35` altına inilirse eski kablosuz debug desteği | API ve güvenlik yönergelerini yeniden değerlendir |

**Resmî kaynaklar (teknik referans, kararla karıştırılmamalı):**
- https://developer.android.com/studio/run/device
- https://developer.android.com/tools/adb
- https://developer.android.com/studio/debug/dev-options

### 15.16 D-05 — Modül mimarisi ve Git deposu (tarihsel seçenekler; karar §15.18)

**Sabit bağlam:** Tek Android uygulaması, native Kotlin + Jetpack Compose; Android Studio/Emulator + Xiaomi 14T. AI analiz kodunun medya yazma/taşıma mekanizmalarına erişmemesi bir P0 mimari sınırdır. Sürüm sabitleme ve gizli verilere ilişkin repository hijyeni her seçenekte zorunludur.

- **A — Tek Gradle `:app` modülü, katmanlı paketler:** En basit ilk derleme ve bağımlılık yönetimi; UI, depolama, analiz ve izin/taşıma kodu mantıksal sınırlarda tutularak ayrılır. Büyüdükçe modüllere bölünebilir.
- **B — Az sayıda net modül (öneri):** Tek Git deposu; yaklaşık `:app`, `:core:contracts`, `:core:storage`, `:feature:ai` modülleri. AI yalnızca okuma/analiz sözleşmelerine bağımlı olur, medya taşıma kodu depolama modülünde ve kullanıcı onay kapısının arkasında kalır. Daha güçlü test ve sınır ama biraz daha Gradle yapılandırması.
- **C — Başlangıçtan geniş çok-modüllü mimari:** Galeri, kişi, arama, kategoriler, model, taşıma, widget vb. için ayrı modüller. Gelecekte büyüme esnekliği yüksek, ilk sürümde yapılandırma ve bakım maliyeti ağır.

**Her seçenekte ortak temel:** Git + `.gitignore` ile özel fotoğraf, gerçek kullanıcı etiketleri, kurtarma anahtarı/parolası, günlükler ve model lisansına aykırı ağırlıklar depoya alınmaz; Android Gradle Wrapper, Kotlin DSL (`.gradle.kts`), `gradle/libs.versions.toml` sürüm kataloğu, okunur `README`, `docs/adr/`, `docs/portability/`, yerel/sentetik test verileri ve `CHANGELOG` bulunur. Tam SDK/JDK/AGP/Kotlin/Compose sürümleri ayrı doğrulama adımıyla kilitlenecek.

**Karar durumu:** **ONAYLANDI (B; v1.6)**. Kesin karar için §15.18 geçerlidir. Fazladan modüller ihtiyaç kanıtlanmadan eklenmeyecek.

### 15.17 v1.5 değişiklik kaydı

- D-04 B kararı onaylandı: USB/ADB ana bağlantı, güvenilir Wi-Fi üzerinde kablosuz hata ayıklama isteğe bağlı.
- D-04 için taşınabilirlik/cihaz uyarlama kontrol listesi, güvenlik ve gerçekleşmemiş kabul testleri eklendi.
- D-05 modül mimarisi ve Git depo seçenekleri soru olarak açıldı; **henüz karar verilmedi**.
- F-01–F-15, T-01–T-14 ve D-01–D-03 kesin kararları değiştirilmedi.


### 15.18 D-05 — Resmî mimari kararı (ADR-D-05, ONAYLI; v1.6)

**Kullanıcı kararı: B — Tek Git deposu ve az sayıda sorumlulukları belirli Gradle modülleri.**

Başlangıç modülleri:

```text
YerelAkilliGaleri/
├── app/                  # Compose UI, 3 ana ekran widget'ı ve uygulama bileşimi
├── core/contracts/       # Medya tanımı, analiz isteği/sonucu, onay ve taşınma sözleşmeleri
├── core/storage/         # MediaStore + isteğe bağlı SAF, Room, taşıma geçmişi, yedek/kurtarma
└── feature/ai/           # Model adaptörleri, indeksleme, embedding, yüz ve kategori analizleri
```

- Tek Gradle projesi, tek Git deposu; Gradle Kotlin DSL ve `gradle/libs.versions.toml` kullanılır. Modüller ihtiyaç kanıtlanmadıkça çoğaltılmaz.
- `:feature:ai`, `:core:contracts` üzerinden erişir; medya taşıma/silme uygulama mantığına bağımlı olamaz. **Teknik olarak Android manifest izinleri uygulama düzeyinde olduğundan, bu ayrım tek başına bir güvenlik sandbox'ı değildir.** Kısıtlar bağımlılık kuralları, güvenli onay akışları, kod inceleme ve testlerle yürütülür.
- Medya değiştirme yalnızca açık kullanıcı kararıyla, T-01/T-10 üzerinden MediaStore doğrudan taşıma yetenekleriyle yapılır. AI hiçbir zaman otomatik taşıma başlatmaz; uygulama hiç silme API'si sunmaz.
- Testler için sahte / üretilmiş medya kullanılır. Gerçek kişisel medya, yüz verileri, kurtarma parolaları, gizli anahtarlar, loglar ve yerel yedekler repo veya CI ortamına eklenmez.
- `docs/adr/`, `docs/portability/`, `README.md`, `CHANGELOG.md`, `.gitignore` ve temel sentetik test fikstürleri proje iskeletine eklenir.
- **Taşınabilirlik:** Android'in platforma özel arabirimleri `core` adaptörleri ile sınırlandırılır; yeni üreticilerde izin, iş kuyruğu, yüz/model hızlandırma ve dosya taşıma testleri tekrar edilir. Kod yalnızca Xiaomi'ye özgü bir davranışa gereksiz yere bağlanmaz.
- **Doğrulama:** İlk boş proje dört modül hâlinde derlenmeli; bağımlılık döngüsü olmamalı; `:feature:ai` paketinden medya taşıma işlevine doğrudan bağımlılık engellenmelidir. Henüz gerçek derleme yapılmadı.

### 15.19 D-06 — AI çalışma motoru ve model entegrasyonu (tarihsel seçenekler; karar §15.21)

**Sabit bağlam:** Cihaz üstünde tamamen çevrimdışı çalışma, model dosyalarını uygulamadan isteğe bağlı indirme veya USB'den içe aktarma (T-08), kullanıcı onaylı fotoğraf kategorilendirme, görsel benzerlik, kişi gruplama ve Türkçe doğal dille arama. Fotoğraf/embedding/yüz verisi sunucuya çıkmaz. Model lisansı, uygulama lisansından ayrı kontrol edilir.

- **A — Hazır Lumen AI kütüphanesini birincil motor kabul et:** Başlangıçta daha çok yeteneğe ulaşma ihtimali; ancak sürüm/kütüphane bağımlılığı, model dosyaları, performans, lisans ve donanım uyumu Xiaomi 14T üzerinde doğrulanmadı.
- **B — Model ve göreve göre kısa karşılaştırma yap, yalnızca gerekli çalışma motorlarını entegre et (ÖNERİ):** Lumen AI, ONNX Runtime Mobile ve LiteRT seçeneklerinden uygun olanları küçük bir teknik prototipte sınayarak **tek ortak arayüz üzerinden, görev başına en az sayıda gerekli motor** seç. Her üç motoru otomatik uygulamaya ekleme; CPU ile doğru sonuç testini önce yap, GPU/NPU yalnızca başarı gösterirse ekle. Test kararı olmadan motoru kesin ilan etme.
- **C — Başlangıçtan birden fazla motorun eşzamanlı desteklendiği genel altyapı:** Esnek fakat uygulama boyutu, bakım ve bellek/ABI uyumluluk riski daha fazla; ilk sürüm için gereksiz olabilir.

**D-06 kabul deneyleri (karar B çıkarsa):** Sentetik veya kullanıcı tarafından özellikle seçilen az sayıda örnek resim üzerinde model yükleme/çıkış doğruluğu; 50/200/1000 dosya kademeli benchmark; RAM/ısı/pil/depolama ölçümü, Türkçe sorgular ve benzerlik hata oranı; aynı görüntü işlendikten sonra stabil embedding sürümü; arka plan duraklama/kaldığı yerden sürme; model lisans ve checksum kontrolü. M0 aşamasında yalnızca okuma; hiçbir taşıma yok.

**Doğrulama uyarısı:** Lumen kaynakları ONNX Runtime ve LiteRT kullandığını belgeliyor ancak bunların Xiaomi 14T'de hangi hızlandırıcıyla ne kadar hızlı çalıştığı bilinmiyor. ONNX Mobile'ın CPU/XNNPACK ve NNAPI desteği var; LiteRT Kotlin `CompiledModel` CPU/GPU/NPU sunabiliyor, fakat model/cihaz bazında performans doğrulanmalı.

**Taşınabilirlik notu:** Farklı marka ve işlemcilerde model formatı, runtime kütüphanesi, CPU/GPU/NPU devreye girme durumu ve bellek baskısı tekrardan ölçülür. Modelin NPU destekli olduğu varsayılmaz.

### 15.20 v1.6 değişiklik kaydı

- Kullanıcının **D-05 B** kararı kesinleşti; tek Git deposu ve dört başlangıç modülü onaylandı.
- `:feature:ai` ve medya yazma/taşıma kodu arasındaki bağımlılık sınırı, tek başına güvenlik sandbox'ı olmadığı notuyla pekiştirildi.
- Xiaomi 14T'ye özel kararların gelecekte başka cihazlarda yeniden test edilmesine ilişkin taşınabilirlik kaydı eklendi.
- D-06 için A/B/C karşılaştırması ve ön fizibilite kabul deneyleri açıldı; **henüz karar verilmedi**.
- Önceki tüm F-01–F-15, T-01–T-14, D-01–D-04 kararları değiştirilmedi.


### 15.21 D-06 — Resmî teknik karar (ADR-D-06, ONAYLI; v1.7)

**Kullanıcı seçimi: C — Başlangıçtan çoklu AI runtime/model sağlayıcı mimarisi.** Tek bir proje veya motor merkeze zorunlu bağlanmayacak. `:feature:ai` içinde soyut iş sözleşmeleri (`ImageEmbeddingProvider`, `TextEmbeddingProvider`, `FaceDetectionProvider`, `FaceEmbeddingProvider`, `CategorySuggestionProvider`, `ModelLifecycleManager`) ve test edilebilir adaptörler olacak. Örnek sağlayıcılar Lumen AI, ONNX Runtime Mobile, LiteRT ve araştırmada doğrulanan diğer uygun Android çalışma motorlarıdır. Bunların hiçbiri peşinen seçilmiş veya cihazda çalıştığı kanıtlanmış değildir.

**Sınırlar:** Çoklu motor desteği = tüm motorları her APK'ya zorunlu paketleme demek değildir. Başlangıçta birden çok adaptörün takılabildiği sözleşme ve gerektiğinde alternatif sağlayıcı desteği tasarlanır; kullanılan gerçek motorlar performans/lisans/uyumluluk testlerinden geçmeden dağıtıma eklenmez. Bir modelin GPU/NPU desteği veya üçüncü taraf API kararlılığı varsayılmaz. T-08 gereği kullanıcı isteğe bağlı indirir veya USB'den içe aktarır. Model sürümü, tokenizer, normalizasyon, vektör boyutu ve embedding uzayı indekste tutulur; uyumsuz indeksler sessizce karıştırılmaz, kullanıcı etiketleri korunarak gerektiğinde yeniden indekslenir.

**Cihaz koruması:** Modeller ihtiyaç olduğunda açılır, eşzamanlı oturum sayısı sınırlandırılır, yüklenmiş modeller bellek baskısında boşaltılabilir, sıcaklık/pil riskinde analiz durur (T-05/T-11). AI sağlayıcıları fiziksel medya taşıma/silme işlevlerine erişmemelidir (D-05/T-01). Lumen AI gibi paketler kaynak koduna güvenilir ve lisans uyumlu oldukları kanıtlanmadan dahil edilmez.

**Kalıcı ek kullanıcı şartı — bütün özellikler için kapsamlı kaynak araştırması:** Önceki üç GitHub reposu, projenin teknik temelini seçmek için yeterli kabul edilmeyecek. Araştırma yalnız AI ile sınırlanmayacak: fotoğraf galerisi/UX, toplu seçim, MediaStore ve SAF, güvenli taşıma/geri alma, metadata/kimlik eşleme, yüz gruplama, öğretilebilir sınıflar, indeksleme ve Türkçe arama, yedekleme/şifreleme, arka plan/HyperOS, üç widget, hata teşhisi, model paketleme ve kalite/test altyapısı ayrı karşılaştırılacak. Çalışmalar yalnız GitHub değil Android'in resmî belgeleri, açık model lisansları, uygulama örnekleri ve güvenilir teknik kaynaklarla çapraz kontrol edilecek. Sonuçlar ADR ve araştırma kayıtlarına bağlanacak. Kaynakta bulunması, otomatik kod alımı veya onay anlamına gelmez.

**Kabul kapısı:** M0 başlamadan önce her P0 veri güvenliği bileşeni için en az iki bağımsız uygulama/yöntem ve Android resmî API yaklaşımı incelenmeli; AI yeteneklerinin her biri için mümkün olduğu ölçüde birkaç farklı model/runtime yaklaşımı kayda alınmalı. Desteklenmeyen iddialar "doğrulanacak" kalır. Yalnız Xiaomi 14T üzerinde küçük veriyle benchmark yapılmış yöntem teknik olarak seçilmiş sayılır.

**Taşınabilirlik:** Provider arayüzleri cihaz/üretici özgü kodu izole eder. Yeni Android cihazında runtime ve hızlandırıcı desteği, model bellek ayak izi, sürücüler, Android izinleri ve batarya kısıtları yeniden ölçülür.

## 16. Sistematik açık kaynak araştırması ve kaynak kabul protokolü (v1.7, yeni)

### 16.1 Kapsam ve kanıt düzeyleri

Bu bölüm, geliştirme boyunca yaşayan bir araştırma envanteridir. **Aday/ön tarama ≠ kod incelemesi tamamlandı ≠ entegre edildi ≠ gerçek cihazda doğrulandı.** 31.10.2026 itibarıyla aşağıdaki projelerin kamuya açık tanıtım/README ve geliştirici belgeleri taranmıştır; kaynak kodlarının bütün satırları güvenlik incelemesinden geçirilmemiş, bağımlılıklar derlenmemiş, Xiaomi 14T üzerinde deney yapılmamıştır.

| Alan | Proje / kaynak (doğrudan bağlantı) | Ne öğrenilebilir? | Başlangıç statüsü / sınır |
|---|---|---|---|
| Yerel galeri / Android medya | [Fossify Gallery](https://github.com/FossifyOrg/Gallery) | Galeri ve kullanıcı kontrolü tasarımları | Ön tarama; kod/lisans/dependency incelemesi gerekli |
| Metadata / gelişmiş filtre | [Aves](https://github.com/deckerst/aves) | Medya metadata, filtreleme, görünüm, Android izinleri | Ön tarama; Flutter kodunu doğrudan Kotlin'e dahil etme kararı yok |
| Yerel galeri / etiket | [Lavender Photos](https://f-droid.org/en/packages/com.kaii.photos/) | Etiket, albüm ve dosya taşıma UX | Ön tarama; GPL yükümlülükleri kontrol edilecek |
| Yerel galeri / Compose | [jegly/Gallery](https://github.com/jegly/gallery) | Kotlin + Compose galeri ve MediaStore örnekleri | Ön tarama; proje olgunluğu ve lisansı ayrıca doğrulanacak |
| Temizlik / benzerlik | [CleanSweep](https://github.com/LoopOtto/cleansweep) | Benzerlik grupları, seçmeli işlem UX | Ön tarama; silme API'leri örnek alınmayacak |
| Akıllı arama | [Memoria](https://github.com/raslenabb12/Memoria) | Görselle sorgu, kişisel albüm yaklaşımı | Ön tarama; kod ve model ağırlıkları farklı lisanslara sahip olabilir |
| Alternatif arama yaklaşımı | [TIDY](https://github.com/slavabarkov/tidy) / [GalleryMind](https://github.com/Amalagu/gallery-mind) | CLIP/ONNX, offline embedding ve benzerlik arama | Ön tarama; model lisansı ve Türkçe başarısı doğrulanacak |
| Native Android AI | [Lumen](https://github.com/subhashhhhhh/Lumen) / [Lumen AI](https://github.com/subhashhhhhh/lumen-ai) | Model indirme, indeksleme, yüz ve arama | Ön tarama; sürüm/API/model lisansları doğrulanacak |
| Offline yüz/arama, metadata güvenliği | [Ente Photos](https://github.com/ente-io/ente) | Yerel indeks, yüz etiketleri, şifreleme/kurtarma | Mimari referans; servis/bulut bağımlılıkları aynen alınmayacak |
| İş kuyrukları / dayanıklılık | [Immich](https://github.com/immich-app/immich) | İş kuyruğu düzeni, durum ve tekrar başlatma | Mimari referans; sunucu mimarisi telefona kopyalanmayacak |
| Benzerlik/yüz/etiket | [LibrePhotos](https://github.com/LibrePhotos/librephotos) | Çoklu AI aşamaları, kategori ve kişi akışları | Mimari referans; sunucu bileşenleri doğrudan APK'ya alınmayacak |
| Runtime | [ONNX Runtime](https://onnxruntime.ai/) / [LiteRT](https://github.com/google-ai-edge/LiteRT) | Birden çok model sağlayıcısı; CPU/GPU/NPU ölçümü | Aday; cihaz benchmark'ı olmadan kesin seçim yok |
| Android sistem davranışları | [Android resmi MediaStore](https://developer.android.com/training/data-storage/shared/media), [uzun süreli işler](https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/long-running), [Room migrasyonu](https://developer.android.com/training/data-storage/room/migrating-db-versions) | Doğru izinler, iş kotaları, veri migrasyon testleri | Yetkili teknik referans, test planına temel |

**Araştırma kapsamı (her özellik için):** mevcut kaynaklar; alternatif mimariler/algoritmalar; beklenen Android 15 ve HyperOS davranışı; kaynak ve model lisansı; kaynak etkinliği ve sürüm durumu; izinler/mahremiyet; çökme ve veri kaybı riski; gerçek test maliyeti; bellek/ısı/pil/kurulum boyutu; bakım ve güvenlik açıkları; seçilen ve reddedilen alternatiflerin gerekçeleri; diğer telefona taşınabilirlik.

### 16.2 Karar ve güven kriterleri

**Her harici kod veya model için kaynak uygunluk kontrolü:** doğru repository/sürüm/commit ve yayıncı; lisans dosyası ve NOTICE; model ağırlığı lisansı, ticari kullanım kısıtları; bakım sıklığı, issue/release durumu; bağımlılık güvenliği; Android permissions; çevrimdışı çalışması; uygulama boyutu; CPU/GPU/NPU ve RAM/ısı/pil kıyaslaması; tahmini entegrasyon ve sürdürülebilirlik maliyeti. Yalnız yıldız sayısı/güzel ekran görüntüsü seçim gerekçesi değildir.

**Referanslardan yararlanma seviyeleri:** (1) yalnız fikir/UX, (2) lisansı ve sürdürülebilirliği teyit edilmiş algoritma mantığı, (3) uygun lisans ve sürümle doğrudan kütüphane/kod entegrasyonu. Bir kaynak proje açık kaynak olsa da model ağırlığı farklı koşullara sahip olabilir. GPL/AGPL vb. lisans etkileri doğrudan kod almadan önce uzman kontrolüne tabi tutulur. Telif, veri gizliliği veya güvenlik şartlarına aykırı parçalar alınmaz.

**Araştırma çıktıları ve dosyalar:** `docs/research/source-inventory.md` (bağlantı + commit/tarih), `feature-comparison.md` (özellik bazında alternatifler), `ai-runtime-benchmarks.md` (cihaz ölçümleri), `license-model-audit.md` (kod ve model ayrı), `security-review.md` (izinler ve riskler), `docs/adr/` (seçim/reddetme nedenleri), `docs/portability/` (OEM uyarlama) ve `docs/test-plan.md` (ölçütler). Bunlar geliştirme başlamadan önce araştırma ve prototip bulgularıyla doldurulacak.

**Sıralama ve risk:** Resmî Android API'leri ve P0 güvenliği önce; sonra mevcut açık kaynak UX/algoritmalar; AI motorları en son gerçek cihaz benchmark'ıyla seçilecek. İlk kullanıcı hedefi olan "orijinali kaybetmeden güvenli Silinecekler'e taşıma" ayrı kabul testinden geçmedikçe etkinleştirilemez.

### 16.3 D-07 tarihsel hazırlık (karar §17 ile kesinleşti)

**D-07 için önceki açık konu:** Sürüm kabulünü desteklemek için birim testleri, Compose UI/instrumentation testleri, Room migrasyon/backup restore testleri, sentetik dosyada medya taşıma/geri alma ve iş kuyruğu/çökme testleri; statik analiz, bağımlılık lisansı ve güvenliği taraması ile yerel/CI test otomasyonu düzeyi. **T-14 B zaten onaylıdır** ve gerçek Xiaomi 14T üzerinde aşamalı kapsamlı doğrulama gerekliliği D-07 sonucundan bağımsızdır.

### 16.4 v1.7 değişiklik kaydı

- Kullanıcının **D-06 C** seçimi kesinleştirildi; runtime/model adapter mimarisi gereksinimi onaylandı, belirli AI runtime veya model henüz seçilmedi.
- Kullanıcının yeni kalıcı şartı: Yalnız CleanSweep, Lumen, Memoria ile sınırlı kalma; her özellik için geniş GitHub, Android resmî belgeler ve açık kaynak alternatif araştırması yap, kararları karşılaştırmalı kaydet.
- Kamuya açık kaynaklardan ilk araştırma adayları tarandı ve kaynak kabul / kod-model lisans denetimi / gerçek cihaz doğrulaması çalışma kapıları eklendi. Bu bir tam kod denetimi veya gerçek cihaz benchmark'ı değildir.
- D-07 test otomasyonu kararı sorulacak; önceki F/T/D-01–D-05 kararları değiştirilmedi.


## 17. D-07 — Kapsamlı test, hata enjeksiyonu, güvenlik ve regresyon otomasyonu (ADR-D-07, ONAYLI; v1.8)

**Kullanıcı seçimi (31.10.2026): C — Kapsamlı kalite ve dayanıklılık otomasyonu.** D-01–D-07 geliştirici ortamı karar görüşmesi tamamlandı. Bu karar T-14 B'yi **değiştirmez**; gerçek Xiaomi 14T üzerindeki aşamalı testleri tamamlayan, tekrarlanabilir bir otomasyon ekler. **Seçim ONAYLI; hiçbir test altyapısı henüz kurulmuş veya çalıştırılmış değildir.**

### 17.1 Test politikası ve katmanlar

| Katman | Araç / yöntem adayı | Yapılacak iş | Nerede? |
|---|---|---|---|
| Birim testleri | JUnit / Kotlin test ve gerektiğinde mock/fake | sınıflandırma kararları, eşleştirme, ilerleme, hata durumları, yetki sınırları | Windows/CI |
| Veritabanı entegrasyonu | Room testleri, şema export ve migration testleri | göçler, transaction, bozulma, etiket/ilişki bütünlüğü | Emulator/CI |
| UI ve erişilebilirlik | Compose UI testleri, AndroidX Test, UI Automator gerektiğinde | 12k-grid performansı, toplu seçim, onay iptali, uzun basma/önizleme, widget etkileşimi | Emulator + Xiaomi |
| Android API entegrasyonu | Instrumentation + sentetik MediaStore/SAF varlıkları | tam/kısıtlı erişim, izin geri alma, yanlış yol, doğrudan taşıma ve geri alma | Emulator + Xiaomi |
| Arka plan ve kesinti | WorkManager test yardımcıları + süreç sonlandırma denemeleri | idempotent iş, tek işçi, pause/resume, checkpoint, yeniden başlatma, kalıcı OFF modu | Yerel + Emulator + Xiaomi |
| Güvenlik / tedarik zinciri | Android Lint, Gradle dependency verification, SBOM, lisans/model audit, statik kurallar | yasak API, izin yüzeyi, hassas log, bağımlılık manipülasyonu, lisans uyumu | Yerel/CI |
| Performans / dayanıklılık | Android Macrobenchmark/Profiler, gerçek cihaz ölçümü | ANR, OOM, RAM, pil/ısı, başlangıç hızı, kaydırma akıcılığı, model yaşam döngüsü | Xiaomi (esas) |
| Hata enjeksiyonu / özellik tabanlı test | Deterministik hata kapıları, property-based/fuzz uygun alanlarda | kesilen yedek, dosya taşıma hatası, disk doluluğu, bozuk model, tutarsız kimlik, bozulmuş DB | Sentetik yerel + Emulator; Xiaomi yalnız kontrollü |
| Regresyon | Otomatik test süitleri + geçmiş P0 olaylarının kalıcı testleri | düzeltmelerden sonra tekrar bozulma olup olmadığını yakalama | Her değişiklik + sürüm adayı |

**Test verisi politikası:** CI'ya ve üçüncü taraf hata analizine hiçbir gerçek fotoğraf/video, yüz temsili, özel etiket, kurtarma parolası, özel yedek veya tam kişisel dosya yolu gönderilmez. Test verisi sentetik ve lisans sorunu olmayan görsellerden oluşturulur; hassas gerçek dosya ile hata enjeksiyonu yapılmaz. Ürün görüntülerine dokunulacak tek işlem, ayrıca açık onaylanan MediaStore taşımasıdır; bunun testleri önce uygulamanın oluşturduğu sahte medyada yürür.

### 17.2 Test kapsaması ve kritik değişmezlerin otomatik kanıtı

**P0 — geçilmeden ilerlenmeyecek testler:**

- `AIEngine` ve benzeri analiz sağlayıcılarının medya taşıma/silme yeteneklerine doğrudan bağımlılığı yok; CI statik kontrol + davranış testleri. `MediaStore.createDeleteRequest`, `createTrashRequest`, `ContentResolver.delete` gibi medya silmeye yarayan kod yollarına açık allowlist dışı erişim yasak; yanlış pozitifler kod incelemesiyle ele alınır.
- Kullanıcı onayı olmadan `Silinecekler` fiziksel taşıma isteği oluşturulmaz; seçim ve işlem kapsamı idempotent şekilde doğrulanır. Kaynak-hedef kimliği, çakışma, izin reddi ve yarım kalan işlem testleri zorunludur.
- Şifreli yedek yeni kurulumda **kurtarma parolasıyla** geri açılır. Bozuk ve eksik yedekler kabul edilmez; sağlam yedeğin üzerine doğrulanmamış yedek yazılmaz. Şema değişimi etiket/kişi ilişkilerini korur.
- Kullanıcının `KAPALI` politikası reboot, çökme, widget komutu yarışması, eski kuyruğun tekrar çalışması ve uygulama güncellemesinden sonra da korunur.
- Yapay zekâ çıktı sıralaması ve kişisel kategori onayı, kullanıcı etiketlerini kendiliğinden kesinleştirmez; eski embedding uzayının sonuçları yeni model indeksiyle yanlış karıştırılmaz.
- MediaStore/SAF izinlerinin kısılması ya da geri alınması hiçbir yetkisiz fotoğrafı okuma/taşıma girişimine yol açmaz.
- Termal/memory-pressure sinyallerinin **simüle edildiği** testlerde analiz yavaşlatılır/durdurulur; gerçek donanımda da makul operasyonel sınırlar testlerle belirlenecektir. Simülasyon, gerçek cihazın sıcaklık güvenliği için kanıt sayılmaz.

**Test niteliği:** Yüzdesel kod kapsamı raporlanabilir; ancak %100 satır kapsamı gerçek güvenlik garantisi değildir. Öncelik P0 senaryoların kritik dallarının, hata yollarının ve invariants'ın sınanmasıdır. AI sınıflandırma doğruluğu ve Türkçe arama kalitesi ayrı ölçüm veri kümeleriyle raporlanır; CI geçmesi model doğruluğunu otomatik kanıtlamaz.

### 17.3 CI güvenliği ve maliyet politikası

- **Önerilen CI altyapısı:** GitHub Actions (henüz repo oluşturulmadı, servis/hesap/runner kararı doğrulanmadı). Kod deposu kişisel telefon verilerini içermeyecek; proje ileride açık kaynak yayımlanana kadar **özel depo önerisi** geçerlidir.
- **Her pull request / değişiklik için hızlı kapı:** Kotlin/Gradle yapı kontrolü, derleme, birim testleri, Android Lint, lisans/bağımlılık kontrolü, P0 statik sınırlamalar; uygun koşulda küçük emülatör smoke testleri.
- **Geniş test süitleri:** Emulator UI/Room/MediaStore regresyonu, kontrollü fault-injection, property-based testleri ve bağımlılık taramaları gecelik veya sürüm adayı aşamasında koşabilir. Zamanlanmış CI işlerinin gerçekte ne sıklıkta koşturulacağı maliyet ve ihtiyaç ölçüldükten sonra sabitlenir.
- **Gerçek cihaz testi:** Xiaomi 14T'nin termal, pil, RAM, HyperOS arka plan ve MediaStore izin davranışları otomatik bulut runner'ında **kanıtlanamaz**; bunlar yerel test raporuyla sürüm kabulüne bağlanır. ADB + uygun yerel test komutlarıyla mümkün olan otomasyon yapılır; riskli testler önce açık kullanıcı onayı ister.
- **CI tedarik zinciri korunumu:** Workflow izinleri asgari (`contents: read` varsayılan), kullanılan GitHub Actions tam commit SHA ile sabitlenmiş, üçüncü taraf action'lar denetlenmiş, Gradle bağımlılık doğrulaması etkin ve önerilen sabit sürüm politikası izlenir. İmza / SHA doğrulaması tek başına güvenilir yayıncı kanıtı değildir; güven kökü ve kaynak denetimi gerekir.
- **Gizlilik:** Kullanıcı medyası, test yedeği, Keystore dosyaları, API anahtarı ve kurtarma parolası CI artifact veya loglarına asla konulmaz. Gerçek cihaz performans logları dışa aktarılmadan önce kullanıcı tarafından gözden geçirilir.
- **Maliyet:** Özel depoda GitHub-hosted çalışma süresi/kotaları plan ve kullanım türüne göre sınırlı veya ücretli olabilir; limitsiz ücretsiz kullanım varsayılmaz. CI aşamaları ölçüm sonrası optimize edilir. Ücretli hizmet otomatik kabul edilmez.

### 17.4 Hata enjeksiyonu ve güvenli deney yaklaşımı

**İlk aşama yalnız sentetik veri ve denetlenebilir emülatör:** `StorageFailure`, `ThermalPressure`, `PermissionRevoked`, `ProcessKilled`, `BackupCorrupt`, `ModelLoadFailure`, `InterruptedMove`, `MediaIdChanged` gibi açıkça adlandırılmış hata senaryoları test katmanında simüle edilir. Test tetikleyicileri üretim APK'sında kapalıdır ve normal kullanıcı verisi üzerinde kullanılamaz.

Gerçek cihazda aşırı ısıtma, kasıtlı depolama doldurma, zorla güç kesme veya kişisel fotoğraflara zarar verebilecek deneyler yapılmaz. Yerine sınır değerleri sahte sinyalle tetikleyen testler ve güvenle kontrol edilebilen arka plan kapatma/izin değiştirme senaryoları kullanılır. Ender/tekrarlanamayan gerçek cihaz sorunları görüldüğünde veri yedeği doğrulanır, olay kaydı açılır ve risk değerlendirmesinden sonra deney tasarlanır.

### 17.5 İzlenebilirlik ve aşamalı kabul

- Her F/T/D kararı ve P0 ilkesi → ilgili kod modülü → test ID → rapor/kanıt → durum eşleştirmesi `docs/traceability-matrix.md` içinde tutulur.
- Her kapatılan P0 veya yüksek önem dereceli hata için en az bir kalıcı regresyon testi yazılır (gerekiyorsa davranış + entegrasyon).
- Bir sürüm ancak hızlı CI kapısı, kritik entegrasyon testleri, yedek geri yükleme kanıtı, sentetik taşıma/geri alma testleri ve gerçek Xiaomi 14T kabul raporuyla **release candidate** olabilir.
- Başarısız CI, başarısız P0 testi veya gerçek cihazda belirsiz taşıma davranışı bulunduğunda ilgili özellik/derleme sürümünün dağıtımı bloke edilir; 'bilinen kritik sorunla yayın' istisnası yoktur.
- Başlangıçtaki dört ürün Gradle modülü korunur. Yalnız benchmark gibi gerçekten ihtiyaç gösterilmiş test altyapısı için ileride ek Gradle test modülü açılabilir; D-05 kararını otomatik değiştirmez.

### 17.6 Resmî referanslar (uygulama için kaynak; henüz kurulum kanıtı değil)

- Android test türleri: https://developer.android.com/training/testing/fundamentals
- Android Macrobenchmark: https://developer.android.com/topic/performance/benchmarking/macrobenchmark-overview
- Android Lint: https://developer.android.com/studio/write/lint
- Android/Gradle bağımlılık doğrulaması: https://developer.android.com/build/dependency-verification
- GitHub Actions güvenliği: https://docs.github.com/en/actions/how-tos/secure-your-work
- GitHub Actions izin/bağımlılık güvenliği: https://docs.github.com/en/code-security/tutorials/secure-your-organization/protect-against-threats
- GitHub Actions kullanım ve faturalandırma: https://docs.github.com/en/actions/concepts/billing-and-usage

## 18. Geliştirme ortamı nihai değerlendirmesi ve sonraki adımlar (v1.8 — tarihsel durum)

### 18.1 Kesinleşmiş seçimler

| ID | Karar | Durum |
|---|---|---|
| D-01 | Kotlin + Jetpack Compose | ONAYLI |
| D-02 | Android Studio + Android Emulator + Xiaomi 14T | ONAYLI |
| D-03 | Android 15+, `minSdk = 35` | ONAYLI |
| D-04 | USB/ADB ana yöntem; güvenilir yerel ağda Wi-Fi debug isteğe bağlı | ONAYLI |
| D-05 | Tek Git deposu; dört başlangıç Gradle modülü | ONAYLI |
| D-06 | Çoklu yerel AI runtime/model adaptör mimarisi; motorlar benchmark'a göre | ONAYLI |
| D-07 | Kapsamlı test, güvenlik, hata enjeksiyonu, regresyon ve CI otomasyonu | ONAYLI |

**Bütün ürün kararları:** F-01–F-15 (9 ilk sürüm, 5 ertelendi, 1 kapsam dışı) + T-01–T-14 (14 teknik kural) + D-01–D-07 (7 geliştirme kararı) = **36 kayıt**.

### 18.2 Kesinleşmeyen uygulama ayrıntıları (bunlar yeni F/T/D özellik kararları değildir)

1. **Sürüm matrisi / araç zinciri:** Windows sürümü, CPU ve SSD boş alanı; Android Studio/SDK/Emulator; JDK, Kotlin, Compose BOM, Android Gradle Plugin, Gradle Wrapper, `compileSdk`, `targetSdk` için birlikte uyumlu sürüm seti; gerçek kurulum testi.
2. **AI görevleri için somut model/motor seçimi:** Açık kaynak ve model ağırlıklarının lisans/çıktı doğruluğu, Android API 35 uyumu, tokenizer/embedding eşleşmesi, Türkçe sorgu doğruluğu; CPU/GPU/NPU performansı.
3. **Model ve indeks kaynak bütçesi:** Gerçek Xiaomi 14T'de RSS/PSS bellek, termal, pil, saklama boyutu ve analiz hızı; sabit işçi sayısı ve sıcaklık/pil eşikleri.
4. **Dosya taşıma hedefinin gerçek uyumu:** `Silinecekler` için fotoğraf/video yolları, gerekli kullanıcı izinleri ve sistemin bu konumları kabul etmesi sentetik dosyalarla kanıtlanmalı.
5. **Geri yükleme ve medya kimliği:** Şifreli yedek şeması, Keystore/DEK/KDF uygulaması, cihazdan bağımsız kurtarma parolası testi, kimlik çakışması ve farklı cihazda eşleştirme semantiği.
6. **CI sağlayıcısının somut kurulumu:** GitHub özel depoda otomasyon için plan/kota, runner seçimi, workflow sürümleri, test verisi ve artifact politikası, ilk güvenli CI çalışma raporu.
7. **Uzaktan isteğe bağlı hata raporu (T-07):** Servis/hosting, veri minimizasyonu, redaksiyon ve onay akışı; henüz özel veri gönderme izni veya altyapı bulunmuyor.
8. **Cihaz taşınabilirliği:** Xiaomi 14T dışındaki cihazlarda test edilmedi; kodu şimdiden OEM'e bağlayan varsayımlardan kaçınılır. Gerekli uyarlamalar `docs/portability/` içine yazılır.

Bu unsurların hiçbiri bugünkü kararın tamamlandığı izlenimi verecek biçimde **KANITLANDI** olarak işaretlenmez.

### 18.3 İlk gerçek iş sırası

> **v1.9 önkoşulu:** Aşağıdaki tabloda sıralanan kod/depo kurulum çalışmalarından önce §19'da tanımlanan ortak ajan yönergeleri, çalışma kayıtları ve kod kalitesi kontrolleri projenin başlangıç dosyalarına eklenir. §19.5, sırayı netleştirir.


| Sıra | Somut çıktı | Çıkış koşulu |
|---|---|---|
| 1 | `docs/toolchain-matrix.md`: resmî sürüm uyumluluğu ve seçilen geliştirme seti | SDK/AGP/Kotlin/JDK/Compose uyumluluğu doğrulandı |
| 2 | Özel Git deposu + dört modül + Gradle Wrapper + `.gitignore` + `gradle/libs.versions.toml` | Temiz makine/cihazda proje derleniyor |
| 3 | `docs/test-plan.md`, `docs/traceability-matrix.md` ve sentetik medya üretimi | P0 test kimlikleri, test veri kaynağı ve CI gizlilik kuralları tanımlı |
| 4 | İlk CI workflow: derleme + lint + temel unit test + bağımlılık doğrulama | Temiz değişiklikte başarılı; bilerek bozulan testte kapı başarısız |
| 5 | Emülatörde ve Xiaomi 14T'de salt-okunur örnek uygulama | ADB/Logcat, izin ve MediaStore okuma testleri başarılı |
| 6 | M0 güvenlik prototipi: *yalnız sentetik medya* üzerinde taşıma/geri alma, şifreli kurtarma ve küçük AI benchmark'ları | P0 güvenlik kapıları ve gerçek cihaz bulguları belgelenmiş |

**Ürün davranışı veya fotoğraf dosyası değişiklikleri bu hazırlık sırasında başlatılmaz.** Birleşik APK henüz yok; tüm ilk somut çalışmalar izole test projesi ve sentetik verilerle yürütülür.

### 18.4 Taşınabilirlik notu — D-07

Test kodu üreticiye özgü sistem özelliklerini varsaymayacak. Emulator ve Android API temelli testler taşınabilir; Xiaomi/HyperOS termal ve iş zamanlaması ölçümleri cihaz profiline özel kanıt sayılır. İleride farklı Android telefona geçilirse test matrisi ve benchmark baz çizgileri yeniden çıkarılır; geçen Xiaomi testi diğer OEM'e otomatik yeterlik vermez.

### 18.5 v1.8 değişiklik kaydı

- **D-07 C** kullanıcı tarafından kabul edildi ve D-01–D-07 görüşmesi kapatıldı.
- Kapsamlı test, hata enjeksiyonu, güvenlik, regresyon, CI ve veri gizliliği gereksinimleri açık kabul kapılarıyla belgelendi.
- CI maliyeti, özel depo, tedarik zinciri güvenliği ve cihazdaki tekrarlanan testlerin gerçek koşullarda doğrulanacağı belirtildi.
- `targetSdk`/`compileSdk`/AGP/Gradle/Kotlin/Compose/JDK kesin sürümleri, gerçek AI modeli ve Xiaomi 14T performansı açık **uygulama doğrulaması** olarak korundu.
- F/T/D önceki onaylı kararlar değiştirilmedi; tarihsel sürüm notları korunarak güncel durum §18'de netleştirildi.


## 19. Clean Code ve çok ajanlı ortak çalışma protokolü (v1.9 — kalıcı proje kuralı)

### 19.1 Kaynak ve karar statüsü

**Kullanıcı tarafından eklenen kalıcı yönlendirme (31.10.2026):** Kod ilk günden itibaren Clean Code odaklı, okunabilir, test edilebilir ve sürdürülebilir olacaktır. Kod farklı zamanlarda farklı AI modellerine/ajanlarına yazdırılabilir; hepsi aynı proje kuralları, değişiklik kaydı ve handoff sistemiyle çalışacaktır. Ajan değiştiğinde bilgi kaybı veya sessiz kapsam değişikliği kabul edilmez.

**Sınır:** Henüz Git deposu veya derlenebilir APK yoktur. Bu sürümde `AGENTS.md` ve ilgili belgeler **repo başlangıç şablonları** olarak hazırlanmıştır, mevcut bir Git deposuna otomatik bağlanmış değildir. Kullanıcı F/T/D kararları aynen geçerlidir. Bu bölüm yeni bir ürün özelliği değil, geliştirme yönetişimi şartıdır.

### 19.2 Tek kaynaklı ajan yönergesi

- Projenin kökündeki **`AGENTS.md`** ortak ve kanonik ajan talimatıdır. İnsan onaylı ürün/güvenlik kuralları için `docs/PROJECT_PLAN.md` (bu planın depoya alınmış sürümü) birincil referanstır.
- `docs/AGENT_HANDOFF.md` en son doğrulanmış çalışma durumu, tamamlanmayan işler, riskler ve sonraki ajanın ilk adımı için kısa devir teslim özetidir.
- `docs/AGENT_WORKLOG.md` tüm anlamlı kod/dosya değişiklikleri ile teknik karar ve test sonuçlarının **eklemeli** kaydıdır; yazar olarak kullanılan ajan/harness/model, bildiği kadarıyla doğru kimlikle ve ayrı ayrı belirtilir. Bilinmiyorsa `bilinmiyor` yazılır, uydurulmaz.
- `docs/adr/` altında yeni veya değişen mimari önerileri gerekçeleri/alternatifleriyle kaydedilir; kullanıcı onayı gereken hiçbir onaylı F/T/D kararı sessizce geçersiz kılınmaz.
- **Hiçbir sağlayıcıya veya model ailesine özgü yönlendirme dosyası temel proje altyapısının parçası değildir.** Gerekirse gelecekte seçilen araç için yalnız `AGENTS.md`ye yönlendiren, normatif içerik taşımayan geçici/yerel uyarlayıcı oluşturulabilir; kanonik kurallar yalnız genel protokoldedir.
- Bazı araçlar `AGENTS.md`yi otomatik okuyabilir, bazıları okumaz. Bir ajan göreve başlamadan önce bu dosyaların gerçekten yüklendiğini/okunduğunu **açıkça doğrulamak zorundadır**; otomatik uyum garantisi varsayılmaz.

### 19.3 Kod felsefesi ve katman sınırları

- Kotlin resmî kodlama kuralları ve Android Kotlin stil rehberi temel alınır; otomatik format/lint ve düzenli inceleme uygulanır.
- Sorumlulukları belirli küçük ve anlamlı birimler, anlaşılır isimler, açık veri/işlem sözleşmeleri, yan etkileri sınırlı metotlar; **tek sorumluluk, bağımlılıkların içe yönelmesi, test edilebilirlik** ilkeleri korunur. Fazla interface, gereksiz kalıtım, otomatik `*Manager`/`*Utils` sınıfları ve bir gereksinim olmadan soyutlama oluşturulmaz.
- Android ana iş parçacığını bloklayan medya tarama/ML I/O işlemi yapılamaz. Zaman aşımı, iptal, yeniden deneme, idempotent işlem, kaynak bütçesi ve kalıcı checkpoint konuları ilgili akışlarda açıkça ele alınır.
- `:feature:ai` kaynak medyayı değiştiren veya silen API'ye doğrudan bağımlı olamaz; taşıma yetkisi sadece kullanıcı onayı ve `:core:storage` aracılığıyla verilir. Gradle modül sınırları tek başına güvenlik izolasyonu değildir.
- Test edilmiş davranış olmadan tamamlandı iddiası kurulamaz. Kritik P0 yollarında olumsuz durum testleri ve izlenebilir karar ID'leri (F/T/D) aranır.
- Her kod incelemesinde **gereksiz karmaşıklık, tekrarlama, adlandırma, hata işleme, eşzamanlılık ve gizlilik** kontrol edilir.

### 19.4 Çok ajanlı iş akışı, izlenebilirlik ve çakışma önleme

1. **Oturum başlangıcı:** `AGENTS.md` → `docs/PROJECT_PLAN.md` → `docs/AGENT_HANDOFF.md` → son `AGENT_WORKLOG` kayıtları → Git durumunu oku; kendini doğru tanıt (ajan adı, model bilgisi varsa, rol, iş kimliği). Yanıltıcı kimlik yazma.
2. **Görev ataması:** Bir görev kimliği (`TASK-...`), kapsam, dokunulabilecek dosyalar, kabul kriterleri ve risk sınıfı yazılır. Paralel ajanlar ayrı Git dalı veya ayrı çalışma dizini kullanır; aynı değişiklik üzerinde çatışmalı yazma yapılmaz.
3. **Plan ve teknik karar:** Belirsizlik, alternatifler ve gerekçe kısa karar özetiyle kaydedilir. Modelin özel/ham iç akıl yürütmesi günlük dosyasına dökülmez; **denetlenebilir karar özeti** ve doğrulama kanıtı yeterlidir.
4. **Değişiklik:** Her mantıksal/atomik değişiklik paketi için dosyalar, neden, etkilenen gereksinimler, yazar ajan, testler ve varsa commit/PR bağlantısı `docs/AGENT_WORKLOG.md` içine işlenir. En küçük yazım düzeltmesi bile bir değişiklik paketinin kaydına girecek; her tuş vuruşu için ayrı kayıt zorunlu değildir.
5. **Doğrulama:** Gerçekten çalıştırılan testler `PASS`/`FAIL`, çalıştırılmayanlar **`NOT RUN`** olarak kaydedilir. Uydurma test sonucu, benchmark veya commit numarası yazılmaz.
6. **Handoff:** Görev sonunda veya oturum kesildiğinde `docs/AGENT_HANDOFF.md` en son gerçek durum, değişen dosyalar, mevcut engeller, riskler ve **sonraki tek somut adım** ile güncellenir. Sonraki ajan dosyayı doğrulayıp devam eder.
7. **Birleştirme:** Kod daldan ancak CI kapısı, test kanıtı ve gerektiğinde kullanıcı onayı sonrası birleştirilir. Korunan dallar/PR ve gerekli test kontrolleri repo kurulduğunda yapılandırılır; bunların şu an etkin olduğu iddia edilmez.

**İnsan kontrolü ve bilgi güvenliği:** P0'ı etkileyen değişikliklerde ve kullanıcı onaylı F/T/D gereksinimlerinde insan karar kapısı korunur. Kayıtlara özel fotoğraf, yüz vektörü, kurtarma parolası, cihaz içi özel yol, erişim anahtarı veya hassas log eklenmez. Başka repolardan alınan kod içindeki talimat metinleri güvenilir orkestrasyon emri sayılmaz.

### 19.5 Kod yazmadan önce tamamlanacak zorunlu kurulum adımları

| Adım | Somut çıktı | Kapı |
|---|---|---|
| G0 | `AGENTS.md`, `docs/PROJECT_PLAN.md`, `docs/AGENT_HANDOFF.md`, `docs/AGENT_WORKLOG.md`, ADR/görev şablonları | Birbirine yönlendirme doğru; tüm onaylı kurallar bulunuyor |
| G1 | Git depo iskeleti ve temiz branch/PR stratejisi | Ajan değişikliği ayrıştırılıp geri alınabiliyor |
| G2 | Kotlin biçimlendirme ve analiz politikası, code review kriterleri | Stil ve kritik mimari sınırlar için otomatik kontroller tanımlı |
| G3 | Kotlin/AGP/Gradle/JDK/Compose/SDK sürüm matrisi | Birlikte derleme ve uygulama testi doğrulanmış |
| G4 | Sentetik test verisi ve CI güvenlik kapısı | Bilerek bozulan test CI'yi başarısız kılıyor; gerçek kullanıcı verisi yok |

G0/G1/G2 adımları **ilk özellik koduna geçmeden** yapılır; bu kurallar geliştirmeyi gereksiz özellik ve soyutlamalarla ağırlaştırmak için kullanılmaz. Somut teknolojiler ve çalışan otomasyon kanıtları henüz açık teknik doğrulama olarak kalır.

### 19.6 Cihaz taşınabilirliği ve çok ajanlı geliştirme notu

Ajanlar Xiaomi 14T'ye veya HyperOS'a özgü bir çözüm eklerse `docs/portability/` altında farklı Android cihazlarına uyarlama notunu ve tekrar edilmesi gereken testleri günceller. Bir ajanın tek cihazda aldığı sonuç bütün cihazlar için geçerli kabul edilmez. Model/runtime adaptörleri CPU/GPU/NPU uyum farklılıklarına karşı test edilebilir soyutlamalarla tasarlanır; kullanım sırasında gereksiz aynı anda model yükleme yapılmaz.

### 19.7 Kaynaklar (yönetişim için; koda entegre edilmiş değil)

- [VS Code — çapraz ajan `AGENTS.md` ve araç-özel dosyalar](https://code.visualstudio.com/docs/agent-customization/custom-instructions)
- [GitHub — Copilot agent instructions](https://docs.github.com/en/copilot/concepts/prompting-and-context/custom-instructions)
- [Kotlin — coding conventions](https://kotlinlang.org/docs/coding-conventions.html)
- [Android — Kotlin style guide](https://developer.android.com/kotlin/style-guide)
- [GitHub — protected branches / required checks](https://docs.github.com/en/repositories/configuring-branches-and-merges-in-your-repository/managing-protected-branches/about-protected-branches)

### 19.8 v1.9 değişiklik kaydı

- Kullanıcının Clean Code + çok ajanlı ortak harness + tüm anlamlı değişikliklerin imzalı/yazarlı handoff kaydı talebi proje yönetişimi **P0 geliştirme önkoşulu** olarak kaydedildi.
- Önceki F/T/D kararları ve ürün kapsamı değiştirilmedi.
- Tek kanonik `AGENTS.md`, sürümlü iş günlüğü, güncel handoff, ADR ve görev şablonları tasarlandı. Bunlar henüz canlı Git deposuna entegre edilmemiştir.
- İlk kod yazımından önce G0–G2 adımları zorunlu kılındı ve §18.3'teki iş sırasının önüne eklendi.

## 20. Genel Agent/Worker Orkestrasyon Protokolü (v2.0 — ONAYLI)

### 20.1 Neden ve üstünlük kuralı

**Yeni kullanıcı yönlendirmesi (31.10.2026):** Çok ajanlı çalışma, belirli şirket/model/IDE/servis adlarına göre kategorize edilmez. Bütün yürütücüler `Worker` kimliğiyle aynı sözleşmeye tabidir; `Agent` planlama/karar destek kapasitesini, `Worker` sınırlandırılmış görev yürütümünü, `Orchestrator` ise görev/dependency/çakışma ve kabul kapılarını yöneten süreci ifade eder. Orchestrator bugün iş akışı/talimat olarak tanımlıdır; kurulu, sürekli çalışan bir servis **değildir**.

Bu bölüm, §19.2'deki *araçlara özel dosya* çağrışımlarını ve eski v1.9 paketindeki model/marka isimli adapter dosyalarını **geçersiz kılar**. Önceki 36 onaylı F/T/D kararı, Clean Code, P0 güvenlik, taşıma, yedek ve test kuralları değişmez. Sürüm geçmişi tarihsel bilgi olarak korunur.

### 20.2 Normatif dosyalar ve tek doğru kaynak

| Dosya | Rol | Değiştirme ilkesi |
|---|---|---|
| `AGENTS.md` | Bütün insan/AI worker'lar için **kanonik davranış ve kalite protokolü** | İnsan onaylı politika; gerekçe ve sürümle değişir |
| `docs/PROJECT_PLAN.md` | Onaylı F/T/D, P0, mimari/uygulama kapıları | Kararları worker tek taraflı değiştiremez |
| `docs/WORKER_PROTOCOL.md` | Kimlik, görev sözleşmesi, yaşam döngüsü, çakışma/izin denetimi | `AGENTS.md` ile çelişemez |
| `docs/AGENT_WORKLOG.md` | Eklemeli atomik değişiklik/araştırma ve doğrulama kayıtları | Geçmiş kayıtlar silinmez, düzeltme yeni kayıtla |
| `docs/AGENT_HANDOFF.md` | Son doğrulanmış durumun kısa görünümü | Her görev/oturum sonunda yenilenir |
| `docs/WORKER_REGISTRY.md` | Kimlik ve rol beyanları, kullanılan çalışma ortamı | Doğrulanabilen bilgiler; bilinmeyen uydurulmaz |
| `docs/adr/` | Gerekçeli mimari kararlar ve reddedilen seçenekler | P0 ve onaylı F/T/D üzerinde insan kapısı |

Eski isimler `AGENT_...` genel proje terimleridir, belirli ürün/sağlayıcıya atıf değildir. Dosya adlarını değiştirmek yerine kayıt sürekliliği korunur. Model/IDE başlığı veya sağlayıcıya özel kural dosyası **zorunlu** değildir.

### 20.3 Worker sözleşmesi ve zorunlu süreç

1. **Kimlik:** `worker_id`, `task_id`, `role`, `execution_mode`, `branch/worktree`, `declared_capabilities`, `model_or_tool` (biliniyorsa, tamamen isteğe bağlı), `start_state`.
2. **Girdi:** İlgili karar ID'leri, değişiklik yapılabilecek dosyalar, yasak dosyalar/veriler, beklenen çıktı, risk seviyesi, insan onayı gerektiren noktalar, kabul/test planı.
3. **Hazırlık:** `AGENTS.md`, `PROJECT_PLAN.md`, `WORKER_PROTOCOL.md`, `HANDOFF`, son WORKLOG/ADR ve Git durumu gerçekten okunur. Okunamayan kaynak/bilinmeyen alan `UNVERIFIED` olarak işaretlenir.
4. **Yürütüm:** Kapsam dışı değişiklik yok; P0 etkili mutasyon/karar insan onayına bağlıdır. Başka worker ile aynı dosya üzerinde paralel yazma yerine ayrı iş dalı/worktree ve tek sorumlu kullanılır.
5. **İz:** Her mantıksal değişiklik seti için kimlik, dosyalar, neden, F/T/D ve ADR bağlantısı, gerçek test komutları ile `PASS/FAIL/NOT RUN`, commit/PR varsa gerçek referans ve risk yazılır. Her tuş vuruşu değil, en küçük atomik değişiklik grubu kayıt birimidir.
6. **Devret:** Son doğrulanmış durum, eksik/başarısız test, açıklıklar, çatışmalar ve **sonraki tek uygulanabilir iş** handoff'a yazılır. Gizli ham akıl yürütme yerine denetlenebilir kısa karar gerekçesi kaydedilir.
7. **Birleştir:** Statik kalite, test, gizlilik ve güvenlik kapıları geçmeden; gerekiyorsa insan onayı alınmadan ana dala birleştirilmez. Kurulmamış CI/branch kuralı kurulmuş gibi ifade edilmez.

### 20.4 Orkestrasyon mekanizması ve sınırlar

- Görev sözleşmesi ve kayıt formatları **araç ve sağlayıcı bağımsız** metin dosyalarıdır; herhangi bir LLM, kod ajanı, insan veya yerel otomasyon kullanabilir.
- Bir `Orchestrator`, bu sürümde *mantıksal koordinasyon rolüdür*. Gerçek otomatik görev dağıtımı, dosya kilitleme, paralel işlem/uzak worker kontrolü veya işlem zamanı garantisi **henüz uygulanmamıştır**.
- İş sahipliği/çatışma politikasını Git branch, worktree ve inceleme protokolüyle uygularız. İleride otomasyon gelirse aynı şema bozulmadan yürütme aracı değişebilir.
- Sağlayıcıya özgü yardımcı yönergeler yalnız **isteğe bağlı köprü** olabilir. Ana belgede marka/model/IDE adıyla dallanan normatif davranış yazılmaz. Ajanın hangi dosyaları otomatik okuyup okuyamadığı test edilir; okunmadığında açık bağlam verilir.
- Kayıtların içinde özel fotoğraf, yüz temsili, kurtarma parolası, erişim anahtarı, kişisel dosya konumu veya ham gizli düşünce bulunmaz.

### 20.5 İlk geliştirme işinden önce geçilecek kapılar

| Sıra | Çıktı | Kanıt / çıkış şartı |
|---|---|---|
| G0 | `AGENTS.md` + `WORKER_PROTOCOL.md` + handoff/worklog/registry, güncel plan ve görev şablonları | Referanslar tutarlı; bütün 36 karar korunuyor |
| G1 | Araç zinciri sürüm matrisi: Android Studio, JDK, AGP, Gradle, Kotlin, Compose, SDK (`minSdk=35`; hedef/derleme SDK testle seçilir) | Kaynaklarıyla uyum tablosu ve ilk örnek derleme |
| G2 | Tek Git depo, 4 modül, branch/worktree yaklaşımı, format/lint ve güvenlik politikası | Worker'lar aynı dosyayı kontrolsüz değiştiremiyor; yerel testler tekrarlanıyor |
| G3 | Sentetik veri, CI/test/izin güvenliği, ilk saf-okuma APK | Kasitli bozulan test başarısız; gerçek medya CI'ya çıkmaz |
| M0 | Xiaomi 14T güvenli taşıma, yedek, AI runtime ve termal fizibilite prototipleri | Ölçümler, açık başarısızlıklar ve gate kararları belgelenmiş |

**Sıradaki operasyonel iş:** G0 protokolü repo-öncesi taslakta dondurup **G1 araç zinciri sürüm matrisini** hazırlamak. Kesin sürümler ve çalışan Android ortamı henüz doğrulanmadı. Kullanıcının kesinleştirdiği ürün özellikleri için uygulama koduna M0 kapılarından önce geçilmez.

### 20.6 v2.0 değişiklik kaydı

- Sağlayıcıya özgü adlar genel protokolden çıkarıldı; önceki araç-özel adapter dosyaları yeni başlangıç paketinden kaldırıldı.
- `worker_id` + görev/rol + kanıtlanmış durum merkezli ortak görev sözleşmesi tanımlandı; marka/model kimliği isteğe bağlı kayıt bilgisine indirildi.
- `WORKER_PROTOCOL` ve `WORKER_REGISTRY` kanonik rol/kimlik dosyaları eklendi.
- İlk somut sonraki adım G1 **araç zinciri sürüm uyumluluk matrisi** olarak belirlendi. Bu dosyaların varlığı çalışan orchestrator, Git deposu, Android projesi veya CI anlamına gelmez.


## 21. Araştırma sonrası teknik karar ayrıştırması (v2.1 — 31.10.2026)

**Kanıt durumu:** Önceki derin araştırmanın tam raporuna bu derlemede erişilemedi. Bu bölüm o raporun doğrulanmış özeti **değildir**. Açıkça listelenen resmî kaynaklarla kontrol edilen bilgileri, mevcut onaylı kararlarla birleştiren **araştırma takip / değerlendirme taslağıdır**. Açık kaynak depolarının son commit, lisans, model ağırlığı ve Android çalışabilirlik durumları bu sürümde tek tek doğrulanmadı. Hiçbir ürün özelliği veya önceki F/T/D kararı otomatik değiştirilmedi.

### 21.1 Kanıta dayalı teknik kapılar

| ID | Bulgu/yorum | Kanıt durumu | Sonraki adım |
|---|---|---|---|
| R-01 | MediaStore `createWriteRequest` API 30+ öğeler için kullanıcı yazma yetkisi isteyebilir. Bu, `RELATIVE_PATH` ile bütün Xiaomi dizinlerinin güvenle taşınabildiği anlamına **gelmez**. | Android resmî belgelerinde API varlığı KANITLANDI; fiziksel hedef yol hareketi DOĞRULANACAK | Sentetik resim/video ile izin kabul, ret, hedef klasör kısıtı, reboot ve dosya bütünlüğü testleri |
| R-02 | MediaStore sistem çöp kutusu (`createTrashRequest`) kalıcı silinme zamanlamasına tabidir; kullanıcı istediği fiziksel `Silinecekler` klasörü ile aynı şey değildir. | Resmî Android belge KANITLANDI | Sistem trash özelliğini T-01 yerine **kullanma** |
| R-03 | ONNX Runtime Android destekler; CPU / XNNPACK temel ölçüm, NNAPI cihaz ve modele bağlı deney olabilir. | ONNX resmî belge KANITLANDI | AI motoru, embedding ve arama kalitesi için sentetik/izinli veri benchmark; model lisansını ayrıca kontrol et |
| R-04 | Android WorkManager uzun süren cihaz içi ML işine izin veren long-running worker örnekleri verir; işletim sistemi işin sonsuza dek sürmesini garanti etmez. | Android resmî belge KANITLANDI | Duraklat/devam, checkpoint, kota, bildirim ve Xiaomi pil kısıtları testi |
| R-05 | Kotlin 2+ Compose Compiler Gradle plugin Kotlin sürümüyle aynı sürümde olur; AGP 9+ built-in Kotlin yaklaşımı kullanır. | Kotlin/JetBrains belgelerinde KANITLANDI | G1'de sürüm kombinasyonu sabitle, örnek derleme ve CI kanıtı olmadan 'kesin' işaretleme |

**Birincil kaynaklar:**
- Android shared media permissions, write/trash requests: https://developer.android.com/training/data-storage/shared/media
- Android MediaStore API: https://developer.android.com/reference/android/provider/MediaStore
- Android WorkManager long-running workers: https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/long-running
- ONNX Runtime mobile: https://onnxruntime.ai/docs/tutorials/mobile/
- Kotlin Compose compiler migration: https://kotlinlang.org/docs/compose-compiler-migration-guide.html
- JetBrains AGP 9 Kotlin integration: https://blog.jetbrains.com/kotlin/2026/01/update-your-projects-for-agp9/

### 21.2 Bileşen aday listesi — seçim değil

| Alan | Araştırılacak adaylar | Lisans/performans statüsü | Önerilen seçim yöntemi |
|---|---|---|---|
| Galeri UX / kaynak yönetimi | Aves, Fossify Gallery, Ente Photos, Memoria, Immich | Her deponun güncel lisansı ve katkı lisansları **DOĞRULANACAK** | Kod kopyalamadan UX ve veri akışlarını karşılaştır; Android uygulaması ile sunucu kodlarını ayır |
| Yerel AI inference | ONNX Runtime Android, LiteRT, MediaPipe, ExecuTorch | İlgili motor/API/model dönüşümü/ABI lisansları **DOĞRULANACAK** | Basit CPU başlangıcı; aynı model ve görselle medyan/p95 süre/RAM/termal kıyas |
| Görsel-metin embedding | CLIP, SigLIP, MobileCLIP türevleri, çok dilli görsel-metin adayları | **Ağırlık ve eğitim/veri lisansı ayrı DOĞRULANACAK** | Türkçe ve ders tahtası görselleri için ölçümlü geri çağırma/yanlış eşleşme testi |
| Yüz gruplama | Android yüz tespit araçları ve mobil embedding modelleri | Model ağırlıklarının mahremiyet/lisansı **DOĞRULANACAK** | Telefon dışına veri çıkmadan yanlış birleştirme/ayırma, silme ve geri düzeltme testleri |
| Benzer fotoğraf | pHash/dHash ve embedding tabanlı benzerlik | Açık kaynak implementasyon lisansı **DOĞRULANACAK** | Yakın duplikasyon/sahne benzerliği ayrı eşiklerle test |
| Medya kimliği ve indeks | MediaStore + Room/SQLite, gerektiğinde hash/fingerprint | API doğrulaması ve OEM hareketlilik **DOĞRULANACAK** | Aynı isimli dosya, yol değişimi, yeniden indeksleme, SD/harici klasör durumları |

**Kırmızı çizgi:** GPL/AGPL lisanslı kodu 'örnek' diye ticari ya da açık kaynak geleceği belirsiz projeye doğrudan kopyalamak yok; kod, model ağırlığı ve gerekiyorsa veri seti izinleri ayrı incelenir. Kullanılacak tüm üçüncü taraf paketleri sürüm/sha256/lisans/kaynak kaydı ile onaylanır.

### 21.3 İlk Codex/Worker görev sırası (plan; uygulama değil)

1. **P-01 Kaynak denetim tablosu:** Repo URL, commit/release tarihi, LICENSE, kod/weights uyumu, Android kullanım yolu; `VERIFIED/UNVERIFIED`.
2. **P-02 G1 araç zinciri:** JDK, Gradle Wrapper, AGP, Kotlin, Compose BOM, compile/target/minSdk ve Android Studio; resmî kaynak, paket kilitleme, temiz makinede örnek derleme.
3. **P-03 Android izin ve taşıma tehdit modeli:** `Silinecekler` konumu; fotoğraf/video fiziksel hareketi; kullanıcı onayı/iptali; orijinal korunması; T-01 gereği kopyala-sil fallback yasak.
4. **P-04 AI deney matrisi:** küçük, orta, büyük modeller; offline indirme ve USB import; Türkçe sorgu, ilk tarama ve incremental tarama; RAM/termal/pil eşikleri için ölçüm.
5. **P-05 UX ekran akışları ve hata durumları:** Önceden seçilmiş AI önerileri, tekil iptal, büyük önizleme, toplu işlem, çevrimdışı model yokluğu, işlemin yarım kalması ve kurtarma.
6. **P-06 G0/G2 repo hazırlığı:** Marka-bağımsız worker protokolü, task ID, yazar, test kanıtı ve handoff doğrulama; Clean Code/güvenlik gate'leri.
7. **P-07 M0 sahada kabul:** İlk olarak sentetik veri; gerçek medya üzerinde yalnız okuma; sadece kullanıcıca onaylı küçük seçki üzerinde kontrollü taşıma.

### 21.4 Planlama bitiş koşulu

Planlama ancak (a) araştırma kaynak/uyumluluk denetim tablosu, (b) UX davranış ve hata akışları, (c) veri/veritabanı ve güvenli işlem sözleşmeleri, (d) G1 sürüm seçimi ve kilitleme, (e) ölçülebilir M0 kabul planı, (f) Codex görev/ADR/handoff başlangıç paketi tamamlanıp kullanıcı tarafından onaylandığında **TAMAMLANDI** olur. Fiziksel cihazda başarım ispatı kodlama/M0 aşamasındadır; planın bitiş şartı değildir.


---

## 22. Doğrulanmış açık kaynak / AI motoru lisans ve Android güvenliği denetimi (v2.2 — 31.10.2026)

**Kanıt sınırı:** Önceki Derin Araştırma raporunun tam metni hâlâ erişilebilir değil. Bu oturumda birincil GitHub/lisans/model kartı/Android belgeleri üzerinden bağımsız karşılaştırma yapıldı. Ayrıntılı tablo ve kaynakçanın kanonik ek dosyası: `docs/OPEN_SOURCE_AI_AUDIT_v2_2.md`. Bu bulgular önceki **36 kullanıcı kararını değiştirmez**.

### 22.1 Yeni doğrulanmış bulgular

| ID | Bulgu | Durum / aksiyon | Birincil kaynak |
|---|---|---|---|
| R-06 | Aves BSD-3-Clause, Fossify Gallery GPL-3.0, Lumen Gallery GPL-3.0-or-later, Memoria Apache-2.0 repo beyanı; Ente ve Immich AGPL-3.0; LibrePhotos MIT; Photok açık çekirdeği Apache-2.0. | Repo ve lisans türleri **KANITLANDI**, kod alma **ONAYLANMADI**; commit SHA ve tüm bağımlılık lisansları **AÇIK**. | https://github.com/deckerst/aves ; https://github.com/FossifyOrg/Gallery ; https://github.com/Heitzlni/lumen-gallery ; https://github.com/raslenabb12/Memoria ; https://github.com/ente/ente ; https://github.com/immich-app/immich ; https://github.com/LibrePhotos/librephotos ; https://github.com/leonlatsch/Photok |
| R-07 | Apple ML-MobileCLIP **kaynak kodu MIT**, model ağırlıkları ise özel araştırma lisansı: ticari ürün ve ürün geliştirme kullanımına genel izin vermiyor. | **Lisans kapısı P0**: Model ağırlığı, tokenizer ve varsa veri lisansı ayrı onaylanmadan hiçbir dağıtım/model kataloğu. | https://github.com/apple-aiml-research/ml-mobileclip/blob/main/LICENSE ; https://github.com/apple-aiml-research/ml-mobileclip/blob/main/LICENSE_MODELS |
| R-08 | InsightFace kodu MIT, açık sunulan pretrained yüz modelleri **ticari olmayan araştırmaya** kısıtlı. | Aynı lisans kapısı; bundled pretrained modelleri otomatik seçme. | https://github.com/deepinsight/insightface |
| R-09 | `jina-clip-v2` CC-BY-NC-4.0 ve büyük (~865M); `clip-ViT-B-32-multilingual-v1` Apache-2.0 model kartı ve 50+ dil iddiası. | Jina önceliksiz; çok dilli CLIP **ADAY** (Türkçe, Android bellek ve export ölçülecek). | https://jina.ai/models/jina-clip-v2/ ; https://huggingface.co/sentence-transformers/clip-ViT-B-32-multilingual-v1 |
| R-10 | MediaStore `RELATIVE_PATH` update fiziksel yer değiştirme yapar; uygun medya üst dizini koşulu vardır. | **KANITLANDI API**; tek ortak fiziksel `Silinecekler` tüm media için **KANITLANMADI**. `Pictures/Silinecekler` + `Movies/Silinecekler` ve ortak sanal galeri bir **aday**, kullanıcı onayı ve gerçek test gerekir. | https://developer.android.com/reference/kotlin/android/provider/MediaStore.MediaColumns |
| R-11 | Android 15 background `mediaProcessing` ve `dataSync` foreground service toplam 6 saat/24 saat sınırı taşır. | **KANITLANDI**; küçük partiler/checkpoint/termal duraklatma tasarım kapısı. | https://developer.android.com/develop/background-work/services/fgs/timeout |
| R-12 | ML Kit bundled face detector ilk indirmeyi gerektirmez; ancak yüz tespiti, kişiye ait embedding/kümelendirme değildir. | **KANITLANDI**; ikinci, uygun lisanslı embedding modeline ihtiyaç var; seçim **AÇIK**. | https://developers.google.com/ml-kit/vision/face-detection/android |
| R-13 | ONNX Android CPU/XNNPACK; LiteRT standalone; ExecuTorch XNNPACK ve MediaTek backend seçenekleri mevcut. | **M0 motor adayları**; çalışan Xiaomi 14T benchmark yok, NPU garanti edilmez. | https://onnxruntime.ai/docs/tutorials/mobile/ ; https://developers.google.com/edge/litert/android/gpu ; https://docs.pytorch.org/executorch/stable/using-executorch-android.html |

### 22.2 Güvenlik açısından bağlayıcı çalışma kısıtları

- T-01/T-13 **değişmedi**: AI asla move/delete çağırmaz. Fiziksel taşıma yalnız açık kullanıcı onayı ve doğrudan MediaStore `RELATIVE_PATH` update ile; mümkün değilse `FAILED/UNKNOWN`, **kopyala-sil ya da Android trash ile telafi yok**.
- Fotoğraf/video için hedefin farklı türde üst dizin zorunluluğu M0-02 sentetik testlerde ayrıntılı doğrulanacak. `Pictures/Silinecekler` + `Movies/Silinecekler` önerisi **kesin kullanıcı kararı değildir**.
- Kod için MIT/Apache/BSD görülmesi model ağırlığına hak vermez; model manifestinde lisans ve upstream revizyon bulunmadan üçüncü taraf modelin uygulamaya eklenmesi yasak.
- İlk sürümde F-07 video AI keyframe sınıflandırma ertelendi; videolar temel envanter, kaynak albüm ve onaylı taşıma kapsamındadır. F-01 bayt duplikasyonu ertelendi. F-05 yüz algılama+embedding gereksinimi korunur.
- Bir worker ileride lisans ve taşımayla ilgili bir öneri getirdiğinde `ADR` + kanıt + test koşulu ve insan onayı olmadan P0 politikası değişmez.

### 22.3 M0 aday önceliği ve durdurma kapıları

1. **M0-01/M0-02 (P0):** MediaStore izinleri, foto+video fiziki hedefleri, onay reddi, ad çakışması, işlem kesintisi, geri alma. Çalışmayan taşıma varsayılan kapalı kalır.
2. **M0-04 (P0):** Uygulama kaldır/yükle ve kurtarma parolasıyla şifreli metadata yedek çözme kanıtı.
3. **M0-05/M0-06:** Lisans uygunsa ONNX/XNNPACK ile LiteRT standalone aynı foto/sorgu testlerinde gecikme/peak RAM/termal ve Türkçe relevance kıyaslaması; biri pratik değilse adaptör arayüzü korunup diğeri kullanılır.
4. **M0-07:** Yüz dedektörünün ikinci yüz embedding modeli olmadan F-05 tamamlanmış sayılması yasak.
5. **M0-08/09:** Android15/HyperOS arka plan, pil/ısı ve ~12.000 medya read-only ölçek testleri.

### 22.4 Gelecek planlama işleri

- Tam kaynak lisans/commit/model SHA manifesti (kod almadan önce), Türkçe semantic benchmark veri seti, yüz modeli uygun lisans araştırması.
- Arayüz ve durum makinesi, `Silinecekler` klasörü davranışı için kullanıcı tercihi, veritabanı migration/backup sözleşmesi.
- Android Studio/JDK/AGP/Gradle/Kotlin/Compose/SDK tam uyumlu sürümlerini seçme ve **çalışan derlemeyle** doğrulama (Codex geliştirme fazında).
- Provider bağımsız `AGENTS.md`, handoff/worklog/ADR, test kanıtlarını Codex uygulamasına ilk iş olarak aktarma.

**v2.2 değişiklik kaydı:** 2026-10-31 · `worker_id=planning-research-assistant` · `role=research-reviewer` · `commit=none` · 36 eski F/T/D onayı aynı; R-06–R-13 eklendi; dağıtım ve gerçek telefon testleri yapılmadı.


---

## 23. Codex'e aktarım öncesi ayrıntılı araştırma/UX/API planı (v2.3 — 31.10.2026)

**Kanonik ek belge:** `docs/PLANLAMA_CODEX_HAZIRLIK_v2_3.md`. Bu ek 36 onaylı F/T/D kararını değiştirmez. AI modeli ve runtime seçimi M0 testine bağlıdır; kesin araç zinciri ancak ilk başarılı Gradle derlemesinden sonra KANITLANDI sayılır.

**Yeni bulgular:** Çok dilli CLIP'in metin kodlayıcısı eşleşen ayrı görsel kodlayıcı gerektirir; SigLIP2 model kartı Apache-2.0 olsa da incelenen ağırlık büyük (~1,5 GB). Qualcomm MobileFaceNet bir yüz embedding deneyi adayı ama MediaTek/Xiaomi'de hızlandırılmış çalışacağı varsayılamaz. MediaStore resmî belgesi fotoğraf ve videoların `DCIM/` dizininde bulunabileceğini ifade eder. Bu yüzden **tek ortak `DCIM/Silinecekler/` dizini** de sentetik cihaz testleri için güçlü adaydır; önceki v2.2'de belirtilen iki ayrı fiziksel klasör önerisi zorunluluk değildir. Fiziksel hedef için kullanıcı tercihi beklenir; T-01 değişmez.

**Teknik geçici araç matrisi:** Studio Rabbit 2 (2026.2.2), AGP 9.3.1, Gradle 9.5.0, JDK 17, Compose BOM 2026.09.00; AGP 9 built-in Kotlin; `minSdk=35` kesin, `targetSdk=35` ve `compileSdk=35` yalnız başlangıç önerisi. Test edilmeden kilitlenmez.

**UX taslakları:** Ana galeri, AI görev merkezi, kategori öğretme, yakın benzerlik, kişiler, Türkçe arama, seçili öneriler grid, iki aşamalı güvenli onay, fiziksel `Silinecekler`, yedek, model yönetimi, ayar/tanı/widget ekranları. Özellikle F-13 öneriler başlangıçta tikli; uzun basmada önizleme ve tek tek seçimi kaldırma; dosya değişikliği için ayrı onay.

**Çekirdek veri modeli:** `media_item`, `embedding`, `category_example`, `proposal_item`, `person/face_record`, `scan_checkpoint`, `move_operation/move_item`, `backup_manifest`, `settings`. İç UUID ve MediaStore kimlik doğrulaması; model/vektör sürüm uyumu; journal önce, yazma sonra; `UNKNOWN` durumunda önce reconcile.

**Güvenlik:** P0 veri silme/trash API kullanmama, kopyala-sil fallback yok, gizli media ve yüz embeddinglerini CI/ağa göndermeme, Keystore kaybolunca recovery-password ile bağımsız çözme, Android Auto Backup kapsamını sınırlama; bunlar kod incelemesi ve test kapılarıdır.

**Codex backlog:** `PL-01` model+kod lisansı, `PL-02` fiziksel Silinecekler seçimi, `DEV-00` worker harness + Git, `DEV-01` 4 modüllü iskelet, `M0-01` MediaStore inventory, `M0-02` sentetik taşıma, `M0-03` backup recovery, `M0-04/05` AI model benchmark, `DEV-02/03/04` ekran+özellik, `QA-01` fiziksel Xiaomi.

**Kullanıcıdan beklenen tek açık tercih:** `DCIM/Silinecekler/` tek ortak fiziksel hedef mi, fotoğraf/video ayrı fiziksel hedef mi, yoksa önce ikisi test edilip sonra mı seçilsin? Tüm alternatiflerde taşıma başarısızsa orijinal korunur.

**v2.3 kayıt:** 2026-10-31, `worker_id=planning-research-assistant`, `commit=none`, yalnız araştırma+tasarım.


## 24. Fiziksel `Silinecekler` hedefinde çift adaylı test kararı (v2.4 — 31.10.2026)

### 24.1 Yeni insan kararı — ST-01 / **ONAYLI**

**Kullanıcının seçimi: C.** Uygulama geliştirmesi sırasında Xiaomi 14T/Android 15 üzerinde hem **A** hem **B** düzeni **sentetik fotoğraf ve videolarla** ayrı ayrı denenecek:

- **A / ortak fiziksel hedef:** `DCIM/Silinecekler/` içinde fotoğraf ve video.
- **B / medyaya göre ayrı fiziksel hedef:** fotoğraflar `Pictures/Silinecekler/`, videolar `Movies/Silinecekler/`; uygulama ikisini bir *mantıksal* Silinecekler görünümünde birleştirebilir.

**Önemli karar sınırı:** Bu, A veya B'nin kesin varsayılan olarak seçilmesi **değildir**; kullanıcı yalnız **karşılaştırmalı fizibilite testi** yapılmasını onayladı. Başarılı görünen hedeflerin sonuçları ve UX maliyetleri raporlanır; nihai varsayılan tercihi daha sonra kullanıcıya sunulur. Bir hedef başarısızsa o medya türü/konum için taşıma **kapalı** kalır. Başarısız taşıma sonucu orijinal medya yerinde kalır. Kullanıcının T-01 doğrudan MediaStore `RELATIVE_PATH` değiştirme, **kopyala-doğrula-sil / trash / delete fallback olmaması** yönündeki kararı aynen sürer.

### 24.2 Codex'e bağlayıcı M0-FOLDER-01 test protokolü (tasarım hazır, **çalıştırılmadı**)

**Kurulum:** Özel işaretlenmiş sentetik JPEG, PNG, HEIC (cihazca destekliyorsa), MP4 ve WebM örnekleri; küçük/büyük, benzer ad, Unicode/Türkçe ad, uzun ad, iki farklı kaynak üst dizini, cihazın desteklediği depolama hacimleri. Gerçek fotoğraflar, yüz bilgileri, kişisel klasörler yok. Başlangıçta `MediaStore` satırı, URI, volume, MIME, size, SHA-256 ve hedef gerçek fiziksel dosya konumu gözlemlenebildiği ölçüde kayda alınır. Testler kullanıcıca kurulan uygulamada, açık izinle yapılır.

| ID | Varyant | Beklenen güvenlik kabulü |
|---|---|---|
| FOL-01 | Fotoğraf → A ortak `DCIM/Silinecekler/` | Başarırsa URI/MediaStore yolu ve içerik hash tutarlı; başarısızsa orijinal değişmemiş |
| FOL-02 | Video → A ortak `DCIM/Silinecekler/` | FOL-01 ile aynı |
| FOL-03 | Fotoğraf → B `Pictures/Silinecekler/` | FOL-01 ile aynı |
| FOL-04 | Video → B `Movies/Silinecekler/` | FOL-01 ile aynı |
| FOL-05 | Başka uygulama sahipliğinde medya, sistem yazma izni verildi | Yalnız açık yetki verilen item set'i etkilenir; sırf izin onayı taşıma komutu değildir |
| FOL-06 | Kullanıcı sistem izin ekranında reddetti / iptal etti | `DENIED`; içerik ve orijinal metadata değişmez |
| FOL-07 | İşlem öncesinde hedefte aynı ad var | Hiçbir hedef dosyanın üzerine yazılmaz; politika belgelenir, yanlış hedefe hareket yok |
| FOL-08 | Tek seçim ve çoklu seçim (foto+video) | Yalnız kullanıcıca gözden geçirilmiş ve izin verilmiş item'lar işlenir; kısmi sonuç item bazında raporlanır |
| FOL-09 | İzin verildikten önce veya taşıma çağrısından sonra process kill | Journal `UNKNOWN`/durum uzlaşımı; çift taşıma / otomatik tekrar / kaynak silme yok |
| FOL-10 | Cihaz yeniden başlatma, dizin kaybı / medya yenilenmesi | UID-ID rebind ancak güçlü doğrulamayla; yanlış dosyaya işlem yok |
| FOL-11 | Disk dolu / hedef hacim uygun değil / provider hatası | `FAILED` veya `UNKNOWN` ve güvenli duruş; asla kopyala-sil fallback yok |
| FOL-12 | Başarılı taşımadan geri alma | Eski hedef ve kimlik doğrulanır, çatışmada geri alma yapılmaz ve kullanıcıya raporlanır |
| FOL-13 | İsim/Unicode/tarih/EXIF korunması | Medya bayt hash eşit; anlamlı metadata değişimi raporlanır, kayıp kabul edilmez |
| FOL-14 | Foto/video geçersiz koleksiyona veya kısıtlı yola yönlendirme | Kullanıcı verisine dokunmadan kısıtın yakalanması; iki adaydan biri varsayılmaz |
| FOL-15 | Bir veya her iki adayın bütün kritik senaryolarda başarısızlığı | Taşıma özelliği devre dışı, sonuç kullanıcıya açık; **otomatik B→A/A→B fallback yok** |
| FOL-16 | Seçilen hedefin üçüncü taraf galeri/dosya yöneticisinde görünmesi | Fiziksel klasör şartının kullanıcı açısından gözlenebilir doğrulaması; indeksleme gecikmesi raporlanır |

**Ölçüm:** A ve B için medya türü bazında `PASS/FAIL/NOT RUN`, hata kodu, cihaz/HyperOS build, Android sürümü, app version, izin sonucu, işlem süresi ve kopyalanmamış medya byte bütünlük hash'i (yalnız sentetik medya). Ölçümler `docs/benchmarks/M0_FOLDER_TEST_RESULTS.md` ile sürümlenir; kişisel medya adları/yolları toplanmaz. Tek bir başarısız test, tüm Android telefonlarda destek yok anlamına gelmez; ilgili cihaz-konum için desteklenmedi durumu kaydedilir. KANITLANDI ancak gerçek cihazda testten sonra.

### 24.3 Durum ve kullanıcı onayı sözleşmesi (önerilen, ilk uygulamadan önce kabul testi)

`DRAFT → REVIEWED → USER_CONFIRMED → ANDROID_CONSENT_PENDING → AUTHORIZED → JOURNALED → MOVING → MOVED_VERIFIED`, alternatif sonlar `DECLINED`, `FAILED`, `UNKNOWN_REQUIRES_RECONCILIATION`; kontrollü geri alma için ayrı `UNDO_REQUESTED → UNDO_AUTHORIZED → UNDO_VERIFIED` dizisi.

- **İki farklı onay:** Uygulama içinde **hangi dosyaların hangi hedefe taşınacağına dair açık onay**, Android'in ayrıca gerektiğinde göstereceği **sistem yazma yetkisi onayı**. Android sistem izni tek başına uygulama içi eylem onayı değildir.
- **Ön-işlem gösterimi:** A/B deneyleri sonrası hedef fiziksel yol, seçili öğe sayısı, örnek adlar, tahmini işlem etkisi, izin durumu ve geri alma sınırları gösterilir.
- **Sadece öneri üretmek taşıma yapmaz:** F-13 AI öneri listesindeki varsayılan işaretli sonuçlar yalnız inceleme amaçlıdır; ikinci ayrı teyit yoksa dosyaya dokunulmaz.
- **MOVED_VERIFIED şartı:** Journal + MediaStore son yolu + sentetik testte hash eşitliği kanıtı; üretimde maliyetine göre kademeli hash doğrulama planı ayrı ADR gerektirir. İzin reddi/kısmi başarıda hiçbir öğe sessizce atlanmaz.
- **`UNKNOWN` = dur:** Yeniden başlatıldığında aynı isteği otomatik tekrar etme; önce state reconciler ve gerekiyorsa insan müdahalesi. **Atomic filesystem move garantisi verilmez.**

### 24.4 Karar güvenliği / yasal kaynak ayrımı

**Android kanıtı:** `MediaStore.createWriteRequest` Android 11+ dosya yazma iznini kullanıcıdan talep edebilir; Android belgeleri resim/video için DCIM ve ilgili medya klasörlerini açıklar. `MediaColumns.RELATIVE_PATH` hedef güncellemesinin hangi dizinler için kabul edildiği provider ve medya türü bağlamında gerçek cihazda sınanır. `createTrashRequest` ve `createDeleteRequest` T-01'in yerine konmaz.

- https://developer.android.com/training/data-storage/shared/media
- https://developer.android.com/reference/android/provider/MediaStore.MediaColumns
- https://developer.android.com/develop/background-work/services/fgs/timeout

### 24.5 Geliştirme öncesi tamamlanan ek tasarım işleri

- **P0 permission matrix:** Genel tüm medya izni otomatik varsayılmaz; read-only tarama, görsele seçili erişim, tek/çoklu write request, SAF kullanıcıca seçilen dizin için ayrı kullanım. Her izin reddi işlevsel ve güvenli bir duruma bağlanır. `MANAGE_MEDIA` varsayılan bir bypass aracı değildir.
- **P0 DB şema geçişi:** Room v1 şeması ve migration planı sürümlenecek; indeks yeniden üretilebilir, kullanıcı isimleri/kategori örnekleri/face düzeltmeleri kalıcı iş bilgisi olarak ele alınır. Şema düşüşünde veritabanı silerek yeniden yaratma (`fallbackToDestructiveMigration`) varsayılan olarak yasak.
- **P0 no network by default:** Üçüncü taraf SDK, uzak telemetry, CDN ve gizli medya yüklemesi yok. Model indirme kullanıcı eylemine bağlı; USB içe alım ve hash/lisans kontrolü M0'e bağlanır.
- **P1 UX okunabilirliği:** Her tarama, öneri, yüz düzeltme, model değişikliği, backup ve taşıma ekranında `IDLE/LOADING/READY/EMPTY/ERROR/RECOVERABLE` durumları ve açık, elle tekrar denenebilir eylemler tasarlanır. Erişilebilirlik, Türkçe metinler ve ekran okuyucu test kapsamındadır.
- **P1 ölçek:** 12.000 medya için paging/thumbnail caching ve kademeli indeksleme; user-visible ilerleme ve checkpoint. Sayısal hız/bellek hedefleri M0 cihaz ölçümünden sonra kilitlenecek.

### 24.6 Açık kullanıcı kararı — seçilecek dağıtım ve lisans stratejisi

Bu sürümde F/T/D ve ST-01 dışında **yeni bir ürün seçimi yapılmadı**. Uygulamanın kaynak kodunu ve APK'sını nasıl yayınlamayı hedeflediği **henüz sorulmadı**; kamuya açık dağıtım planı, üçüncü taraf GPL/AGPL kodunun kullanımı ve imza anahtarı/Play Store politikaları gibi konuları etkiler. Sonraki tek insan kararı olarak ayrıca sorulabilir. Projenin açık kaynak olma hedefi belgeli, fakat kesin repo lisansı **AÇIK**.

**v2.4 worker kaydı:** 2026-10-31; `worker_id=planning-architecture`, `task_id=ST-01+PL-03`, `commit=none`, belge/packaging; kullanıcı C kararı kaydedildi, F/T/D 36 karar aynı. Android test `NOT RUN`, cihaz ve dosya işlemi `NOT RUN`.


## ST-01 / M0-FOLDER-01 evidence overlay — 2026-12-04

Xiaomi 14T / Android 15 üzerinde izole ST01 paketiyle A (`DCIM/Silinecekler/`) ve B (`Pictures/Silinecekler/` + `Movies/Silinecekler/`) hedefleri, sentetik JPEG/MP4 Move/Undo, uygulama iptali ve sistem reddiyle kullanıcı tarafından doğrulandı. Ayrıntılı sonuç `docs/benchmarks/M0_FOLDER_TEST_RESULTS.md` ve ADR-0011'dedir. A/B varsayılan hedefi seçilmedi; kullanıcı kararı gereklidir. Gerçek medya/release mutasyonu ve açık negatif/reboot/power-loss kapıları değişmeden kapalı/NOT RUN kalır.

## 25. DIST-01 — Dağıtım hedefi ve kaynak kodu lisans yönetimi (v2.5 — 31.10.2026)

### 25.1 Kullanıcı kararı — **ONAYLI**

**Kullanıcı tercihi A: Başlangıçta yalnızca kişisel kullanım.** İlk uygulama Xiaomi 14T için geliştirilir; APK'nın halka dağıtılması, mağaza yayını ve üçüncü taraf telefonlar için genel destek şu an **kapsam dışı**. Proje Git tabanlı ve worker/handoff'lu olmaya devam eder. Gelecekte uygulamayı açık kaynak yayınlama olasılığı **iptal edilmez**; sadece bugün verilmiş bir yayın/dağıtım taahhüdü yoktur.

**Sınır:** Kullanıcı A seçti; Git deposunun özel veya herkese açık görünürlüğünü ayrıca belirtmedi. Güvenli, geri alınabilir geçici işletim politikası: ilk depo **PRIVATE / yerel**; kendiliğinden herkese açılmayacak. Bu özel depo tercihi nihai ürün kararı değil, bilgi sızmasını önleyen başlangıç emniyetidir; kullanıcı isterse yeniden değerlendirilecek. Başkalarına APK vermek, depoyu public yapmak veya ağda çalıştırılan lisanslı kodu başkalarına açmak ayrı **insan onayı kapısıdır**.

### 25.2 Kurumsal olmayan özel kullanımdaki lisans gerçekleri

1. GNU GPL SSS'ye göre GPL'li programın değiştirilmiş sürümü **özel olarak çalıştırılabilir**; sırf değiştirmek kaynak kodunu kamuya yayımlamayı gerektirmez. APK/derleme dosyasının başka kişilere verilmesi halinde yeni yükümlülükler doğabilir.
2. GNU AGPLv3, **değiştirilmiş AGPL yazılımının belirli ağ etkileşimlerinde** karşılık gelen kaynak kodunu ağ kullanıcılarına sunma koşulu içerir. Bu, mobil uygulamaya ait her kütüphanenin otomatik olarak ağ üzerinden servis edildiği anlamına gelmez; somut birleştirme, değişiklik ve erişim şartları kontrol edilir.
3. MIT, BSD-3-Clause ve Apache-2.0 güçlü başlangıç **bağımlılık adayları**; lisans metni, atıf ve Apache NOTICE yükümlülükleri varsa saklanır. Bunların seçimi telefon üzerinde çalışır olduklarını kanıtlamaz.
4. Kod, kaynak deposu, model ağırlıkları, tokenizer, model dönüşümü, örnek veri, fotoğraf ve font **ayrı hukuki nesnelerdir**. Bir deponun MIT lisansı, o depodaki araştırma ağırlığını MIT yapmaz. `NonCommercial` veya `research-only` modeli sırf kişisel kullanım seçildiği için otomatik uygun sayılmaz; kullanım amacı, ağırlık lisansı ve aktarım koşulları tek tek yorumlanır.
5. Lisans dosyası olmayan üçüncü taraf kodunun public Git'te görünmesi tek başına serbest yeniden kullanım izni vermez. Orijinal kodumuz için de şimdilik **`LICENSE = UNDECIDED`**; lisanssız public yayın kabul edilmez.

**Durum açıklaması:** Bu belge hukuki danışmanlık değildir; somut dağıtım öncesi lisans denetiminin yerini almaz. **KANITLANDI** yalnız söz konusu kaynak tarafından doğrulanan genel kural; model ve uygulamaya uygulanabilirliği yine kontrol edilir.

### 25.3 Üçüncü taraf bileşen ve model kabul politikası — P0

| Sınıf | Kişisel prototipte politika | Kamuya dağıtıma geçişte politika |
|---|---|---|
| MIT / BSD / Apache lisanslı doğrulanmış kütüphane | Belirli sürüm, kaynak lisans/NOTICE, transitive ve güvenlik kontrolüyle **ADAY** | Tüm atıf/NOTICE, ABI, güncel güvenlik ve ikili dağıtım koşulları gözden geçirilir |
| GPLv3 / AGPLv3 uygulama kodu | Tasarım öğrenilebilir; **kaynak kopyalamak için ayrı lisans ve birleşim incelemesi** | Uygun derleme/dağıtım rejimi insan onayı olmadan yayınlanmaz |
| LGPL ve özel bağlantı istisnaları | Derleme/bağlama ve kullanıcı değişiklik hakkı özel kontrol ister | APK paketleme/statik bağlama koşulları değerlendirilecek |
| CC-BY-NC veya araştırma/kullanım sınırlı model ağırlığı | Kullanım hakkı açıkça yorumlanıp belgelenene dek **BLOCKED**; yalnız araştırma amacı izinli ise bu ayrı kayıt | Yeniden dağıtım izni yoksa APK/model kataloğu içine girmez |
| Lisanssız / bilinmeyen / çelişkili dosya | **BLOCKED** | **BLOCKED** |
| Kullanıcının gerçek fotoğrafı, yüz embedding'i, anahtarları | Kod veya test verisi olarak **BLOCKED** | **BLOCKED** |

Her kabul edilen dış paket için `component_id`, tür (`CODE/MODEL/TOKENIZER/ASSET/DATA`), upstream URL, commit/revision, exact version, SPDX ifade veya özel lisans bağlantısı, lisans dosyası ve NOTICE, SHA-256 veya doğrulanabilir imza, doğrudan/transitive ayrımı, Android min SDK + ABI, model boyutu, veri gönderme davranışı, izin/kısıt, onaylayıcı ve durum (`REVIEW_PENDING/ALLOWED/BLOCKED`) alanları tutulur.

**İndirme/USB aktarma:** T-08 devam eder; yalnız kullanıcıca başlatılır. Hash eşleşmesi **bütünlük kanıtıdır, kullanım hakkı veya yayımlayıcı kimliğinin tek başına kanıtı değildir**. SHA manifesti imzalı/doğrulanmış orijine dayanmalı; belirsiz model uygulamanın genel kataloğuna eklenmez. Kullanıcı tarafından seçilen modelin kaynak lisansı doğru okunmadan sessizce yükleme açılmaz.

**Dependency güvenliği:** Gradle Wrapper sabit sürüm; Gradle dependency locking ve `gradle/verification-metadata.xml` ile SHA-256/uygunsa imza kontrolü, izin verilen depoların dar tutulması, `+`/`SNAPSHOT` otomatik kayan sürümlerden kaçınma, gerekirse SBOM ve zafiyet incelemesi. Otomatik checksum üretimi tek başına güven kanıtı değildir; ilk güvenilir kaynak incelemesi gerekir.

### 25.4 Yayına geçiş için ayrı kapı (REL-01, AÇIK)

Aşağıdakiler ayrı bir insan kararı ve belgelenmiş inceleme olmadan **YAPILMAZ**: Git deposunu public yapmak; APK'yı başkasına vermek; Play/F-Droid/mağaza yayını; model veya ağırlık dağıtmak; üçüncü taraf gizli içerik yayınlamak; APK'ya araştırma lisanslı model paketlemek.

Gerekli kayıtlar: `docs/DEPENDENCY_REGISTER.tsv`, `docs/LICENSE_AND_DISTRIBUTION_POLICY_v2_5.md`, SBOM/NOTICE, orijinal model ağırlığı kökeni, lisans seçimi ADR, güvenlik taraması, paket içeriği analizi ve insan onayı. **Özgün uygulamanın lisans türü şimdi belirlenmedi**; bu bilinçli, onaylı DIST-01 kapsamının sonucudur.

### 25.5 Birincil kaynaklar

- https://www.gnu.org/licenses/gpl-faq.en.html — özel kullanım, GPL paylaşımı, AGPL ağ kullanımı
- https://choosealicense.com/no-license/ — lisans yoksa varsayılan telif durumu
- https://www.apache.org/foundation/license-faq — Apache-2.0 ve NOTICE
- https://spdx.dev/learn/handling-license-info/ — çoklu lisans ifadeleri / SPDX
- https://docs.gradle.org/current/userguide/dependency_verification.html — Gradle artefakt checksum/imza
- https://docs.gradle.org/current/userguide/dependency_locking.html — transitive sürüm kilitleri
- https://docs.github.com/en/repositories/managing-your-repositorys-settings-and-features/managing-repository-settings/setting-repository-visibility — private/public depo sonuçları

**Kayıt:** 2026-10-31 · `worker_id=planning-licensing-worker` · `task_id=DIST-01/PL-LICENSE-01` · kullanıcının A kararı **ONAYLI**; kaynak seçimi ve dağıtım hakkı tek tek **AÇIK**; kod/cihaz testleri `NOT RUN`; commit yok.

## 26. UX / kabul kriteri ve planlama çıkışı (v2.5 — taslak; onaylanmış F/T/D değişmez)

**Kanonik ekler:** `docs/UX_ACCEPTANCE_MATRIX_v2_5.md`, `docs/PLAN_COMPLETION_GATES_v2_5.md`. Bunlar kullanıcıdan gelmeyen ürün tercihlerini **ONAYLI** ilan etmez.

- Galeri ve video envanteri model kurulmadan çalışır; AI özellikleri model yoksa durumu açıkça gösterir. İlk açılışta otomatik büyük model indirimi **yok**.
- Geri alınamaz dosya işlemine asla yalnızca öneri tikleriyle girilmez; F-13 seçim görünümünden ayrı T-01 kullanıcı onayı, sistem izni ve journal gerekir.
- `Silinecekler` hedefi `ST-01=C`; iki fiziksel yol denenecek; nihai varsayılan kullanıcıya daha sonra sunulur. Prototipte hiçbiri kanıtlanmamışken gerçek arşivde taşıma açık değildir.
- Yüz kümeleme, kullanıcı düzeltmesi ve model değişiminde veri saklama taslak kabul kriterleri ek dosyadadır; F-05'e güvenilir model seçilmedikçe tamamlandı denmez.
- Ekranlar/kabul kriterleri belge aşamasında çizelgelendi; **ekranların uygulanması, AI kıyası, yedek restorasyonu, gerçek cihaz ve derleme deneyi yapılmadı**.

### 26.1 Sonraki iş sırası

1. `PL-LICENSE-01`: aday *gerçek* runtime/model/tokenizer sürüm ve lisans manifestini tamamla; varsayılan `REVIEW_PENDING`.
2. `PL-UX-01`: UX ekran ve hata akışlarını kullanıcıyla yalnız gerçekten seçim gerektiren noktada onayla; wireframe ayrı artefakt olabilir.
3. `PL-ARCH-01`: veri portları, yüz/embedding vektör sürümü, taşıma journal ve backup şema sürümü sözleşmesini ADR'ye dönüştür; mevcut onaylı kararlara sadakat kontrolü yap.
4. `PL-G1-01`: araç zinciri sürümlerini *resmî* matrise göre ön-kilit olarak yaz; `KANITLANDI` ancak Codex temiz derlemesiyle.
5. `PL-CODEX-01`: tek ana proje planı ve kanonik dosya linkleri, görev DAG, engelleyen P0 gate'ler, worker/handoff kontrolü tamamla.
6. `DEV-00` ve `M0`: **Codex uygulaması / gerçek cihaz aşamasında**, belgeli onay kapıları geçildikten sonra; bu sohbet henüz uygulama kodu yazmıyor.

### 26.2 Kullanıcıdan yeni açık yanıt zorunluluğu

**Şu anda yok.** `DIST-01=A` uygulama dağıtım hedefini netleştirir; repo görünürlüğü için **özel varsayımı**, açık kaynak nihai lisansı için **henüz seçilmemiş** statüsü yeterlidir. Varsayılan fiziksel `Silinecekler` hedefi ancak ST-01 M0 kıyası sonuçlandıktan sonra kullanıcıya sorulur. Gelecekte açık kaynak yayın kapısı REL-01 açılırsa ayrı karar gerekecektir.

---

## 27. UX-NAV-01=A: Galeri merkezli ana ekran — kullanıcı onayı (v2.6, 31.10.2026)

**Yeni onaylı karar:** `UX-NAV-01=A` — Uygulama açılır açılmaz doğrudan fotoğraf/video galerisi görünür. AI, Kategoriler ve Kişiler ayrı kolay erişilebilir alanlardır. Önceden onaylı **36 F/T/D + ST-01=C + DIST-01=A** değişmemiştir. Bu toplam **39 kullanıcı kararı** eder. `UX-01` (izin ekranı kabul testi) ayrı bir test ID'sidir.

**Navigasyon önerisi (DRAFT, onaylı sayı değildir):** Material3 kompakt ekran dört alt bölüm `Galeri | Akıllı | Kategoriler | Kişiler`; üst bölümden küresel arama ve ayarlar. Tek gerçek onay, **galeriyle açılmasıdır**. Bu yerleşim önerisi Google'ın NavigationBar için 3–5 hedef önerisiyle tutarlıdır (https://developer.android.com/develop/ui/compose/components/navigation-bar).

**Kanonik teknik UX belgesi:** `docs/UX_NAVIGATION_SPEC_v2_6.md`; `docs/UX_ACCEPTANCE_MATRIX_v2_6.md` toplam 40 vaka; `docs/ARCHITECTURE_UX_BOUNDARIES_v2_6.md`; `docs/adr/ADR-0003-GALLERY-FIRST-START.md`.

### 27.1 Kesin UX güvenlik ayrımları

- AI model yokluğu/çevrimdışı cihaz galeri açılışını engellemez. Video envanteri F-07 ertelemesi nedeniyle AI video sınıflandırma gibi gösterilmez.
- F-13 önceden işaretli öneri grid'i sadece **inceleme seçimidir**; ayrı son onay, sistem izni, T-13 journal olmadan hiçbir fiziksel taşıma olmaz.
- ST-01=C değişmez: `DCIM/Silinecekler` ile ayrı `Pictures/` ve `Movies/` hedefleri yalnız M0 sentetik testinde karşılaştırılır; kullanıcı nihai varsayılanı seçmeden gerçek arşivde move kapalıdır.
- Yüz/kategori/arama düzeltmeleri DB'de yaşar; model sürümü değişikliği kullanıcı kararlarını silmez. AI/öneri verisi fiziksel media değişikliğini doğrudan tetiklemez.
- `SavedStateHandle` / Compose Bundle'da büyük seçili fotoğraf listesi veya embedding tutulmaz; küçük anahtarlar restore edilir, diğer durumlar uygulamanın yerel veritabanına dayanır (https://developer.android.com/develop/ui/compose/state-saving).

### 27.2 12 UX ana ekranı

`S01 Galeri`, `S02 medya görüntüleyici`, `S03 Türkçe arama`, `S04 AI görev merkezi`, `S05 öneri inceleme`, `S06 benzer gruplar`, `S07 kategori listesi`, `S08 örneklerle kategori öğretme`, `S09 kişiler`, `S10 kişi detay`, `S11 Silinecekler / işlem geçmişi`, `S12 ayarlar merkezi`. Model/scan/backup/diagnostics/widgets ayarlar alt akışlarıdır. 12 sayısı teknik grup sayımıdır; kesin fiziksel ekran bütçesi değildir.

### 27.3 Kalan işler ve dürüst statü

- KANITLANDI/ONAYLI: kullanıcı başlangıç tercihi UX-NAV-01=A ve önceden alınmış 38 karar.
- BELGELENDİ/TASLAK: 12 ana görünüm, 40 UI kabul testi, port/state kontratları, Modeller/AI ve Release gate'leri; gerçek Kotlin kodu yok.
- AÇIK: görsel tema/sekme etiketleri/sayısı (prototipte standart Material3 kullanılabilir), somut model/tokenizer sürüm-SHA-lisans manifesti, Android G1 kesin toolchain clean-build, fiziksel `Silinecekler` hedef kararı (M0 sonrası), Xiaomi device benchmark.
- CODING HALA YOK: Git deposu/Android Studio/emulator/telefon testi/CI/APK yok; M0 görevleri Codex geliştirme evresindedir.

**Güncel dosya:** `docs/PLAN_COMPLETION_GATES_v2_6.md`; `docs/CODEX_TASK_DAG_v2_6.md`. 31.10.2026 · `worker_id=planning-ux-architecture` · `task_id=UX-NAV-01/PL-UX-01` · `test=documents-and-zip-validation-only` · `git_commit=none`.


### 27.4 İlave teknik sözleşme ADR'leri ve M0 kapısı (v2.6)

- `docs/adr/ADR-0004-INDEX-VERSION-AND-USER-CORRECTIONS.md`: model uzayı sürümü ile insan etiketi ve yüz düzeltmesinin ayrıştırılması (`PROPOSED`).
- `docs/adr/ADR-0005-ENCRYPTED-BACKUP-RECOVERY-CONTRACT.md`: uygulama kaldırma sonrası Keystore bağımsız, kurtarma parolasına dayalı metadata restore; henüz algoritma KDF seçilmedi (`PROPOSED`).
- `docs/adr/ADR-0006-MEDIA-IDENTITY-RECONCILIATION.md`: volume/URI/metadata/fingerprint, stale seçimi ve `UNKNOWN` sonrası salt-okunur uzlaştırma (`PROPOSED`).
- `docs/M0_EXPERIMENT_AND_QUALITY_GATES_v2_6.md`: resmî Android belgesi temelli deney kabul planı; testler henüz yapılmadı.

Kalan planlama riski: uygun lisanslı model + tokenizer sürüm kimlikleri, G1 temiz build, resmî toolchain sürüm uyumu ve UI görsel şablonu; bunlar henüz `KANITLANDI` değil.

**Planlama ek işi (PL-MODEL-01):** `docs/DEPENDENCY_REGISTER.tsv` içinde ONNX, LiteRT, multilingual metin+görsel CLIP, bundled face detector, henüz seçilmemiş face embedding ve Android platform MediaStore adaylarını sürüm/lisans/artefakt doğrulaması bekleyen `REVIEW_PENDING` statüsünde kayıt altına aldı. **Hiçbiri uygulama bağımlılığı olarak onaylanmadı.**

---

## 28. Model/bileşen lisansı, Android gizlilik ve Codex'e teknik devir sözleşmesi (v2.7 — 31.10.2026)

### 28.1 Karar hiyerarşisi ve bu sürümdeki kapsam
- Toplam onaylı insan kararı: **39** (36 F/T/D, ST-01=C, DIST-01=A, UX-NAV-01=A). **Yeni insan kararı alınmadı.**
- Bu bölüm yalnız araştırma, P0 güvenlik kapıları, öneri mimari sözleşmeleri ve kanıt sınırlarını genişletir; önceki onaylı kapsam değişmez.
- Ana detay belgesi: `docs/MODEL_ARCHITECTURE_AND_SECURITY_AUDIT_v2_7.md`; normatif model manifest taslağı: `docs/MODEL_BUNDLE_CONTRACT_v2_7.md`; güvenlik matrisi: `docs/SECURITY_ACCEPTANCE_MATRIX_v2_7.md`.

### 28.2 Güncellenen kaynak bulguları
1. **Türkçe arama adayı:** Çok dilli CLIP metin encoder'ı resmî model kartında `tr` içerir; birlikte eğitildiği CLIP ViT-B/32 image encoder, tokenizer, preprocess, normalizasyon ve revision aynı model uzayı olarak incelenecektir. Modelin Android performansı ve kullanıcının arşivindeki kalitesi **KANITLANMADI**. Kaynak: https://huggingface.co/sentence-transformers/clip-ViT-B-32-multilingual-v1
2. **MobileCLIP model weights için blok:** Apple ML-MobileCLIP `LICENSE_MODELS` yalnız araştırma amaçlarını kapsar ve ürün geliştirmeyi dışlar. `MIT` kod lisansını model hakkı sanmak yasak. Kaynak: https://github.com/apple-aiml-research/ml-mobileclip/blob/main/LICENSE_MODELS
3. **InsightFace model weights blok:** Yazılım kodu MIT, sağlanan pretrained modeller ticari olmayan araştırmayla sınırlı; ürün bağımlılığı olarak `BLOCKED`. Kaynak: https://github.com/deepinsight/insightface
4. **Yüz algılama ≠ kimlik gruplayıcı:** MediaPipe Face Detector yüz konumu/keypoint sunar. F-05 için ayrıca kökeni/lisansı doğrulanmış yüz embedding modeli ve düzeltilebilir yerel kümeleme gereklidir. Kaynak: https://developers.google.com/edge/mediapipe/solutions/vision/face_detector/android
5. **ONNX Runtime:** Android CPU/XNNPACK/NNAPI desteği tek başına Xiaomi NPU hızını kanıtlamaz. Kaynak: https://onnxruntime.ai/docs/tutorials/mobile/
6. **Android Auto Backup riski:** Uygulama veritabanı ve dosyaları otomatik bulut yedeğine girebilir; uygulama özelinde bulut dışı veri kontrolü ve D2D/OEM testi P0 olacak. Kaynak: https://developer.android.com/identity/data/autobackup
7. **AGP 9.x built-in Kotlin:** Ayrı Kotlin Android plugin çakışabilir. Compose Compiler plugin ve Gradle minimum sürümü eşleşmesi smoke build ile doğrulanmadan sürümler onaylanmayacak. Kaynak: https://developer.android.com/build/migrate-to-built-in-kotlin
8. **Arka plan işleri:** WorkManager periyodik yedekler tam zaman garantisi vermez; Android 16 uzun işler için job quota etki edebilir. Kaynak: https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/long-running

### 28.3 Mimari sözleşmelerin uygulanabilir sınırı
- Kod+weights+tokenizer+ön/son işleme **ayrı artefaktlar olarak** lisans ve SHA ile kayıt edilir; model uzayı ID'si değişirse geçmiş embedding'ler sessiz karıştırılmaz.
- Manuel kişi etiketleri, kategori ve pozitif/negatif örnekler kullanıcı verisidir; model tahminleri ve vektör indeksleri yeniden oluşturulabilir cache'dir.
- `:feature:ai` move/delete/trash API'sine sahip değildir. Fiziksel mutasyon yalnız `:core:storage` içerisindeki kimlik doğrulamalı, ayrı insan ve OS onaylı `MoveCoordinator` üzerinden; AI işaretleme onay değildir.
- Silinecekler `ST-01=C`: DCIM tek klasör ve Pictures/Movies çift klasör **sentetik test**; nihai hedef **insan kararı bekler**. F-07 video semantik keyframe indeksi ertelenmiştir, video dosyalarının temel galeri/klasör kapsamı korunur.
- Sistem Auto Backup ve transfer davranışı gerçekten test edilmeden tüm medyanın yalnız cihazda kaldığına dair kesin iddia yapılmaz.

### 28.4 Planlama ile fiziksel doğrulama ayrımı
- Hazır belgeler: yüz/model/recovery portları; manifest; 16 P0 güvenlik testi; cihaz benchmark; AGP+Gradle+Kotlin çözümleme denetimi; bağımlılık listesi `REVIEW_PENDING`.
- Yalnız Codex'e bırakılan **gerçek kanıtlar:** kurulmuş özel Git deposu; clean Gradle build; Xiaomi 14T M0; lisanslı/model revision'u doğrulanmış ağırlıklar; P0 test komutu ve sonuçları; kullanıcı nihai fiziksel Silinecekler kararı.
- Model selection **öneri** ve *ilk sürüm özelliğini erteleme* aynı şey değildir. F-05/F-12 kapsamı ONAYLI kalır. Model lisans/performans engeli giderilmezse hiçbir worker kendi başına gizlice erteleme yapamaz; gerekçesiyle kullanıcıya karar getirir.

### 28.5 v2.7 worklog ve onay
- Worker: `planning-model-security`; 2026-10-31; yalnız belge düzenleme; commit yok. `NOT RUN`: Android/Gradle/CI/AI/Xiaomi/gerçek medya/yedek restore.
- Kanıt seviyesi: Resmî kaynaklar görüntülendi; kaynak URL'leri ve üretim anı belirtilmiş; seçili bağımlılık yok.


---

## 29. AI-LANG-01 — Model dilini deneyle seçme yaklaşımı (v2.8; 31.10.2026, v2.9 düzeltmesiyle)

**İnsan yönlendirmesi ONAYLI / TEKNİK SEÇENEK AÇIK:** Kullanıcı AI-LANG-01 için A/B/C teknik tercihini kesinleştirmedi; lisans, model havuzu, gerçek cihaz performansı ve arama kalitesi sonuçlarına göre optimum çözümün belirlenmesini istedi. Türkçe UI korunur. AI modelinin iç/öğretim dili Türkçe olmak zorunda değildir; İngilizce modeller dışlanmaz. Türkçe sorgular **doğrudan çok dilli kodlayıcı** veya **cihaz içi TR→EN çeviri ardından uyumlu İngilizce metin kodlayıcı** ile aranabilir. Yöntem, eşit koşullu kalite, lisans, mahremiyet ve cihaz maliyeti ölçümlerinden sonra seçilir. Arayüzün İngilizce olması **şart değildir ve bu kararla onaylanmamıştır**.

**Sürüm sayımı (v2.9 düzeltmesi):** Önceki **39 onaylı seçenek kararı** aynen geçerlidir (36 F/T/D + ST-01=C + DIST-01=A + UX-NAV-01=A). AI-LANG-01 model/dil yolu için yeni A/B/C seçimi sayılmaz; çalışma yöntemi talimatıdır. Yeni AI runtime veya çeviri bağımlılığı **ONAYLI DEĞİLDİR**.

### 29.1 Zorunlu dil/arama mimari ayrımı

- `UiLocale` (ilk hedef `tr-TR`), `UserQuery` (orijinal metin, sorgu işleme öncesi kayıp yok), `QueryLanguageStrategy` (çok dilli doğrudan | çevrimdışı çeviri | kontrollü EN baz çizgisi), `TextEncoder`, `ImageEncoder`, `VectorSpaceId` ayrı kavramlardır.
- `SearchOrchestrator` yalnızca **aynı vektör uzayına ait metin ve görsel embedding** ile skor hesaplar. `text_encoder_id`, `image_encoder_id`, `tokenizer_revision`, `preprocess_revision`, `normalization`, `embedding_dimension` ve `translation_engine_id/version` yürütüm kaydında açıkça bulunur. Çeviri, tek başına farklı embedding uzaylarını eşitlemez.
- **Doğrudan Türkçe:** `sentence-transformers/clip-ViT-B-32-multilingual-v1` metin kodlayıcısı ve model kartının işaret ettiği `sentence-transformers/clip-ViT-B-32` görsel kodlayıcısı *aday eşleşmedir* (model kartı Türkçeyi listeler). Kaynak: https://huggingface.co/sentence-transformers/clip-ViT-B-32-multilingual-v1
- **Çevrili İngilizce:** yerel TR→EN çeviri + *aynı görüntü kodlayıcısıyla uyumlu* İngilizce CLIP text encoder. Çeviri katmanı başlangıç bağımlılığı değildir; yalnız bench/kalite kapısından sonra eklenir. İngilizce kontrol sorgusu da aynı encoder üzerinde değerlendirilecektir.
- Galeri model yüklenmeden çalışır, F-04 örneklerden kategori öğrenme görsel embedding'lerle devam edebilir. F-12 doğal dil arama hedefi değişmedi; F-07 video AI sınıflandırması **ERTELENDİ** olarak kalır. Arama veya AI sonuçları medya taşıma yetkisi vermez.
- Yüksek bellek/disk ve yavaş internet nedeniyle ilk uygulama açılışında çeviri/model indirimi ve aynı anda 2–3 büyük model yükleme yok. İndirme veya USB aktarımı için kullanıcı bilgisi/onayı ve SHA+lisans kontrolü zorunlu. Çeviri yoksa metin silently remote API'ye gönderilmez; kullanıcıya açıklayıcı durum gösterilir.
- Kullanıcı etiketleri, kategori adları ve sorgular orijinal **Türkçe** şekliyle korunur. Çevrilmiş geçici sorgu uygulama içi saklanacaksa gizlilik ve invalidation politikası gerektirir. Otomatik kategori adlarını UI'da gösterme Türkçe yerelleştirme çözülene dek kullanıcıya yanıltıcı kesin çeviri sunma.

### 29.2 Benchmark kolları ve kanıt kapısı

| Kol | Kullanıcı sorgusu | Metin hattı | Görsel hattı | Not |
|---|---|---|---|---|
| A — TR direct | Türkçe | multiling-v1 tokenizer + text encoder | eşleştirilmiş CLIP ViT-B/32 image | Türkçe doğrudan arama |
| B — TR→EN offline | aynı Türkçe | **cihaz içi** çeviri + uyumlu İngilizce CLIP text encoder | aynı CLIP ViT-B/32 image | Çeviri maliyeti ölçülür |
| C — EN control | aynı anlamı insan kontrolüyle İngilizce | aynı İngilizce CLIP text encoder | aynı CLIP ViT-B/32 image | Kullanıcıya zorunlu İngilizce UI önerisi değildir; kayıp ayrıştırmak için kontrol kolu |
| D — alternatifi | aynı sorgular | alternatif izinli çift / runtime | kendi uyumlu görsel encoder'ı | **A/B/C skorları ile kalibre edilmeden ham skor birleştirilmez** |

**Veri:** Başlangıç taslak önerisi 60–100 gerçekçi Türkçe sorgu, her sorgu için EN anlam kontrolü, olumlu/olumsuz etiketli 300–500 lisanslı/sentetik görsel; tahta, ders notları, ekran görüntüleri, insan/nesne, düşük ışık, çoğul, Türkçe ekler, eşanlamlı ve belirsiz terimler, yanlış eşleşme; kopya veya aynı olaydan fotoğraflar eğitim/değerlendirme sızıntısı yaratmamalı. Gerçek kullanıcı fotoğrafları **yalnız kullanıcının açık izniyle telefon içinde** ölçülür; CI'a aktarılmaz.

**Ölçüm:** Recall@10, Precision@5, nDCG@10, yanlış pozitif oranı, özellikle tahta ve ders fotoğraflarında sorgu bazlı sonuç; çeviri kalite/hata örnekleri; sorgu p50/p95 gecikmesi (soğuk/sıcak), görüntü indeksleme sn/öğe, RAM peak RSS/PSS, depolama (model + tokenizers + index), pil ve ısınma, çevrimdışı tekrar edilebilirlik ve model değiştirme; aynı donanım + aynı corpus + aynı preprocessing + eşit benchmark şartı. Ölçümler **NOT RUN**. Kesin performans ve kalite eşikleri kullanıcı saha değerlendirmesi ve M0 sonrası dondurulur; belirlenmemiş eşiği geçmiş gibi raporlama yok.

**Seçim algoritması — öneri:** Önce P0 lisans+offline+gizlilik+cihaz yükleme+vektör uyumluluğu kapıları; ardından gerçek kullanıcının Türkçe sorgu kalitesi; fark yakınsa daha az RAM/boyut/indirme ve basit dağıtımı tercih et. A yolu yeterliyse ayrıca çeviri motoru zorunlu olmaz. B belirgin üstün ve maliyet kabul edilebilir ise isteğe bağlı çeviri paketi seçilir. İngilizce UI'ya dönülmez; bu ayrı insan onayı gerektirir.

**Kaynak ve sınırlar:** Çok dilli CLIP (https://huggingface.co/sentence-transformers/clip-ViT-B-32-multilingual-v1), temel CLIP (https://huggingface.co/sentence-transformers/clip-ViT-B-32), Helsinki-NLP OPUS MT TR→EN model kartı (https://huggingface.co/Helsinki-NLP/opus-mt-tr-en), ML Kit Android translation (https://developers.google.com/ml-kit/language/translation/android), ML Kit translation kısıtları (https://developers.google.com/ml-kit/language/translation). `opus-mt-tr-en` model kartı Apache-2.0 gösterir ama Android dönüşümü/tokenizer çalışması kanıtlanmadı. ML Kit çevrimiçi ilk model indirmesi gerektirebilir, SDK açık kaynak değildir; cihaz içi çeviri hizmeti için ürün koşulları gözden geçirilmeli. Hiçbiri şimdilik `ALLOWED` değildir.

### 29.3 Açık işler, Codex'e devredilmesi

- `PL-AI-LANG-01` kaynak model çiftinin revizyon, weights, tokenizer, preprocess ve lisans hakları doğrulanır; ayrı manifestte SHA ile pin edilir.
- `M0-AI-LANG-01` A/B/C doğruluk karşılaştırması; `M0-AI-LANG-02` offline kurulum ve ağ kapalı sorgu; `M0-AI-LANG-03` bellek, ısı, performans; `M0-AI-LANG-04` model/çeviri kaldırma sonrası güvenli fallback; `M0-AI-LANG-05` Türkçe kullanıcı düzeltmeleri korunarak yeniden indeksleme.
- Başlangıç görevleri ve test şartnamesi: `docs/AI_LANGUAGE_AND_BENCHMARK_v2_8.md`, `docs/AI_LANGUAGE_BENCHMARK_MATRIX_v2_8.tsv`, `docs/adr/ADR-0009-LANGUAGE-INDEPENDENT-SEARCH.md`.
- Bu sürümde yalnız planlama belgesi üretildi; **Android, model çıkarımı, çeviri, Codex, Git veya Xiaomi testleri NOT RUN.**

**Worker kaydı:** `worker_id=planning-language-architecture`, `task_id=AI-LANG-01/PL-AI-LANG-01`, 2026-10-31, `git_commit=none`; kullanıcı testle seçme yaklaşımını onayladı, A/B/C seçeneği ve model/translator henüz seçilmedi.


---

## 30. v2.9 Son tutarlılık denetimi, AI-LANG-01 düzeltmesi ve Codex'e devir (31.10.2026)

### 30.1 Önceki sürümdeki sayım hatasının düzeltilmesi

Kullanıcı AI-LANG-01 için A/B/C teknik seçeneklerinden birini **seçmedi**. "Belirsiz; bulunan modellere, performansa ve testlere göre seçilebilir; Türkçe öncelikli ama zorunlu değil" talimatını verdi. v2.8'de görünen `AI-LANG-01=A / toplam 40 onaylı karar` ifadesi **yanlıştı**. Geçerli **39 onaylı seçenek kararı**: 36 F/T/D + ST-01=C + DIST-01=A + UX-NAV-01=A. AI-LANG-01, çalışmanın deneyle çözüleceğine ilişkin kullanıcı yönlendirmesidir; nihai yöntem veya teknoloji seçimi değildir.

En güncel karar otoritesi `docs/CURRENT_DECISIONS_v2_9.md` ve çelişki belgesi `docs/CONFLICT_AUDIT_v2_9.md`dir. Kullanıcının açık en son talimatı üstündür. Hatalı tarihsel A/40 iddiasını Codex'e uygulama izni veren karar gibi okumayın.

### 30.2 İlk Codex oturumunun görev ve durdurma koşulları

`DEV-00` önce belgeleri ve mevcut geliştirme ortamını **yetki dahilinde salt-okunur** inceleyecek; Git repo veya Gradle iskeleti yalnız kullanıcı geliştirme izni ve görev kapsamı netleştirildikten sonra. `docs/CODEX_FIRST_SESSION_RUNBOOK_v2_9.md` kanonik yürütme sözleşmesi; yeni özellik kodu, model indirme, telefon erişimi ve gerçek medya hareketi bu planlama paketiyle **yetkilendirilmiş değildir**.

Codex görev bağımlılığı: G0/DEV-00 (governance, env, private repo yetkisi) → G1/DEV-01 (doğrulanmış toolchain + read-only UI skeleton) → M0 (sentetik MediaStore, bağımsız backup restore, AI+TR kıyası, face license, gizlilik) → gerçek Xiaomi salt-okunur kabul → insan karar kapısı ST-01 → seçili gerçek medya üzerinde ayrı onaylı taşıma → hedeflenmiş release QA. Her başarısız P0 testte özellik bloke edilir.

### 30.3 Sürüm matrisi kanıt düzeyi

Resmî Android uyumluluk tablosuna göre Android Studio Rabbit 2, AGP 9.3.x ve Gradle 9.5.x bir **aday** eşleşmedir. AGP 9 built-in Kotlin davranışı dikkate alınacaktır; kesin Kotlin/Compose ve SDK sürümleri gerçek proje temiz derlemesiyle dondurulacak. Android 15 uzun foreground service sınırları ve Android Auto Backup/OEM cihaz aktarımı gerçek cihazda doğrulanacaktır. **Kanıt: belge/kaynak okuması; Android build `NOT RUN`**.

### 30.4 Planlamayı kapatma ölçütü

Ürün kararları, güvenlik sözleşmeleri, UI iş akışları, CI ve M0 kabul kapıları **Codex'e kontrollü devir için yeterince tanımlanmıştır**. Somut model/license finalisti, cihaz performansı, bağımsız yedek kurtarma ve MediaStore taşıma başarısı planlama esnasında kanıtlanmış değildir; icra/test kapılarına taşınmıştır. Kullanıcının ayrıca "kodlamaya geç" demesi beklenir.

---

## 31. Product-first yürütüm katmanı — 2026-11-07

Bu bölüm, tarihsel planı veya 39 onaylı kararı değiştirmeden güncel `main` (`a730c69c29514f335566427837e8f0a1febdba85`) üzerindeki uygulamayı ürün odaklı sıraya koyar. PR #7 ve #8 `main`e birleşmiştir. Amaç önce güvenli ve uçtan uca kullanılabilir Picadoosh, sonra alternatif model ve performans optimizasyonudur. Uygulanmamış cihaz davranışı doğrulanmış sayılmaz.

### 31.1 Bağımsız mühendislik denetimi

| Sınıf | Kanıta dayalı bulgu | Yürütüm kararı |
|---|---|---|
| KEEP | Dört üretim sorumluluk sınırı (`app`, contracts, storage, AI), ayrı Java runtime adaptörü ve test-only araç modülleri bağımlılık yönünü koruyor. | Yeni modül/framework ekleme; mevcut sınırlarla ilerle. |
| KEEP | Exact volume + MediaStore ID + content URI kimliği, izin invalidasyonu ve manuel tarama; taşıma journal'ı, `UNKNOWN/no-retry`, bağımsız undo ve fail-closed şifreli snapshot sözleşmeleri P0'la uyumlu. | Güvenlik çekirdeklerini ürün UI'sına bağlarken semantiği koru. |
| KEEP | AI indeksinin model/revision/tokenizer/preprocess/vektör uzayıyla sürümlenmesi ve bounded kataloğun kalıcı indeksi silmemesi doğru. | Kullanıcı etiketlerini yeniden üretilebilir embeddinglerden ayrı tut. |
| SIMPLIFY | Büyük UI/controller ve storage sözleşmesi dosyaları bakım hotspot'udur; fakat kanıt olmadan toplu mimari refactor ürün değeri üretmez. | Yalnız yeni kullanıcı akışı gerçek bir ayrım gerektirdiğinde küçük use-case/screen sınırları çıkar. |
| SIMPLIFY | Tarihsel araştırma ve durum kayıtları kapsamlıdır; yeni paralel belge sistemi eklemek güncel durumu görünmez kılar. | Bu tarihli katman, DAG, WORKLOG ve HANDOFF'u kullan; aynı kararı yeni belgelerde çoğaltma. |
| DEFER | Alternatif embedding, relevance/eşik, kopya çeşitliliği, GPU/NPU ve runtime optimizasyonu mevcut temel ürün akışlarını tamamlamaz. | Mevcut yerel prototipi koru; optimizasyonu gerçek ürün akışları ve cihaz kabulünden sonraya bırak. |
| BLOCKED | F-05 kişi/yüz kümeleme için lisans/provenance/mahremiyet kapılarından geçmiş embedding modeli yoktur. | Yüze bağımlı DEV-03 alt paketi kapalı kalır; kapsam değişikliği yalnız `USER_DECISION_REQUIRED`. |
| BLOCKED | Bağımsız uninstall/reinstall + SAF restore, gerçek process-death/power-loss ve gerçek medya taşıma kapıları tamamlanmadı. | Üretim kurtarma veya gerçek arşiv mutasyonu iddiası yok; yalnız ilgili insan/P0 kapılarıyla ilerle. |
| VERIFY | Galeri kataloğu API35 sentetik 601 öğede tamamlanabilir sayfalama ile doğrulandı. `ARCHIVE-SCALE-02` aynı checksumlu atomik dosya biçiminde API35/x86_64 üzerinde 10.000 adet 256-boyutlu sentetik embeddingi saklayıp yeniden açtı ve aradı; 128 öğelik checkpoint 79 atomik yazım üretti. İzole runtime-init/inference iptali, pause/resume, controller recreate ve 601 katalog testleri geçti. | Bunlar ayrı test UID/app-cache ve tek Pixel 8 AVD sentetik kanıtıdır. Gerçek modelle 601 fotoğraf GUI indeksleme kabulü, gerçek process-death, Xiaomi 14T/ARM64, tam gerçek arşiv ve uzun RAM/ısı/pil tamamlanmadan ürün cihaz ölçeği PASS sayılmaz. |
| VERIFY | Activity-yerel Compose state bugünkü akışta çalışır; process recreation, uzun tarama/checkpoint ve büyük arşiv state restorasyonu kanıtlanmadı. | Framework seçmeden önce hedefli process-restart ve paging kabulüyle ölç. |
| VERIFY | Pixel 8/API35 sentetik ve kullanıcı smoke kanıtı vardır; Xiaomi 14T, ARM64, 12k arşiv, uzun süreli RAM/ısı/pil ve OEM izin/yedek davranışı yoktur. | QA aşamasında dürüst `NOT RUN` kapılarıyla gerçek cihaz kabulü yap. |

### 31.2 Ürün-öncelikli görev sırası ve tek kabul çıktıları

| Sıra | Görev | Gerçek bağımlılık | Dar kapsam | Tek kabul çıktısı |
|---:|---|---|---|---|
| A | `ARCHIVE-SCALE-01` | M0-01, DEV-02 ve PR #8 birleşmiş `main` | Salt-okunur MediaStore sayfalama/tamamlama sözleşmesi; stable volume+ID; kısmi izin/iptal/restart checkpoint; bounded bellek; indeksin eksik pencerede silinmemesi. | API35 sentetik 500+ katalogda tekrar/kayıp olmadan tamamlanabilir tarama, restart devamı ve non-destructive indeks uzlaştırması otomatik kanıtlanır. |
| A2 | `ARCHIVE-SCALE-02` | `ARCHIVE-SCALE-01` birleşmiş `main`, M0-04 | Mevcut vector-space/atomik dosya biçimini koruyan 10k türetilmiş embedding kapasitesi ve bounded checkpoint yazımı; eksik katalogda prune yok. | 2.001/5.000/10.000 sentetik kayıt saklama-yeniden açma-cosine arama ve yarım yazım/pause/cancel güvenliği otomatik kanıtlanır; API35 kullanıcı kabulü ayrı kapıdır. |
| B1 | `DEV-03A-PROPOSALS-CATEGORIES` | `ARCHIVE-SCALE-01`, M0-04, DEV-02 | Benzer fotoğraf önerileri; kullanıcı kategorileri; pozitif/negatif örnek; öneri grid/önizleme/seçim/geri bildirim; insan etiketini modelden ayırma. Yüz yok. F-03 hazır kategoriler ayrı karar kapısıdır. | **Kategori kapsamı Galeri filter/penceresinden ayrıldı; F-13 seçili grid ve atomik toplu kabul/ret yerel olarak uygulandı, otomatik kapılar PASS; güncel kullanıcı GUI tekrarı bekleniyor.** F-03 taksonomi/eşik politikası `BLOCKED/DEFERRED`; hiçbir medya mutasyonu oluşmaz. |
| B2 | `DEV-03B-PEOPLE-F05` | M0-05'in kabul edilebilir lisans/provenance/mahremiyet kapısı, DEV-03A | Yüz tespiti/embedding/küme, kişi düzeltme ve mahremiyet UX'i. | Lisanslı modelle sentetik yanlış-birleştirme/bölme ve insan düzeltmesi cihazda doğrulanır. Durum: `BLOCKED`. |
| C1 | `DEV-04A-MOVE-UNDO-UX` | M0-02, DEV-02; gerçek medya için ayrıca P0+insan kapısı | Açık uygulama ve OS onaylı taşıma/undo ekranı, journal/UNKNOWN görünürlüğü. | Önce yalnız sentetik öğede onay-ret-UNKNOWN-undo uçtan uca UI kabulü; gerçek medya kapalı. |
| C2 | `DEV-04B-BACKUP-RECOVERY-UX` | M0-03, PL-CRYPTO-01, DEV-02 | Şifreli metadata yedek seçimi, fark önizleme, bağımsız parola kurtarma ve fail-closed restore. | Uninstall/reinstall sonrası kullanıcı seçili SAF yedeği + parola ile sentetik metadata geri gelir; yanlış parola/bozuk yedek veri değiştirmez. |
| C3 | `DEV-04C-CONTROLS-DIAGNOSTICS-WIDGETS` | DEV-02; ilgili C1/C2 rotaları | Ayarlar, izin/tarama kontrolü, redakte tanı ve onaylı üç güvenli widget. | Release build'de üç widget ve ayar rotaları çalışır; widget/diagnostics medya mutasyonu veya hassas veri sızıntısı oluşturmaz. |
| D | `QA-01-XIAOMI-ACCEPTANCE` | A, B1, C1-C3; B2 ya tamamlanmış ya da açık kullanıcı kapsam kararı | Xiaomi 14T/API35; 12k salt-okunur katalog, izin değişimi, uzun kullanım, RAM/ısı/pil, process death/checkpoint, bağımsız restore; mutasyon sentetikten sonra ayrı onaylı kontrollü öğe. | Tarihli cihaz matrisi tüm P0 sonuçlarını `PASS/FAIL/NOT RUN` kanıtıyla verir; başarısız kapı release'i durdurur. |
| E | `AI-OPT-01` | Ürün akışları ve QA ölçümleri; AI-LANG-01 insan kararı açık | Alternatif embedding, Türkçe Recall@K/nDCG, çeşitlilik/kopya ve runtime maliyeti. | Aynı sabit gold set ve cihaz bütçesinde mevcut modele karşı ölçümlü karar; kullanıcı etiketleri korunur. |

**DEV-04B kapanışı — 2026-11-21:** Kullanıcı başlatmalı yerel SAF export/restore geliştirme kapsamı `CLOSED (USER-VERIFIED)`. Disposable API35 ortamında yanlış parola, bozuk dosya, onay öncesi sıfır mutasyon, add-only/idempotent restore, yeniden açılışta kalıcılık ve çözümlenemeyen medya kimliğinin fail-closed atlanması doğrulandı. Gerçek uninstall/reinstall, Xiaomi 14T/OEM D2D ve process-death/power-loss release/QA kapıları `NOT RUN`; DEV-04A ve DEV-04C bu kapanışın parçası değildir.

**DEV-04A kapanışı — 2026-11-22:** Onaylı C1 kapsamı yalnız ayrı UID'li ve hash'i kilitli sentetik tek fotoğraf/video için debug-only taşıma/Undo kabul akışıdır. Doğrudan MediaStore `RELATIVE_PATH`, uygulama+OS onayı, journal-before-dispatch, postflight, `UNKNOWN/no-retry`, bağımsız `undoOf` ve restart sonrası doğrulanmış terminal Undo bağlantıları tamamlandı. Disposable API35'te Vazgeç, sistem reddi, JPEG A move+undo, MP4 B move+restart+undo, Galeri/viewer/back ve kaynak-klasörü yenilemesi `USER-VERIFIED PASS`; otomatik kapı `276/276 JVM PASS`. C1 `CLOSED (USER-VERIFIED)` ve PR #14 merge yetkilidir. Bu kapanış gerçek medya veya release taşıma desteği açmaz; Xiaomi ve process-death/power-loss mutasyon QA'sı `NOT RUN` kalır.

**DEV-04C kapanışı — 2026-11-22:** Release Ayarlar rotasında medya izin/tarama kontrolü ve yalnız redakte yerel durum önizlemesi; ortak app-private durum kaynağına bağlı minimal, AI ilerleme ve tanı widget'ları uygulandı. Widgetlar yalnız Galeri/Akıllı/Ayarlar'ı açar; medya/AI/yedek işi, servis veya ağ başlatmaz. JVM `286/286`, debug/release/Android-test APK, lint ve disposable API35 izole instrumentation `2/2 PASS`. Kullanıcı aynı disposable AVD'de Ayarlar/redakte rapor ile üç widget'ın ekleme, resize, doğru route ve sıfır otomatik iş davranışını doğruladı; C3 `CLOSED (USER-VERIFIED)`. Xiaomi/launcher çeşitliliği, 12k uzun kullanım, süreç ölümü ve RAM/ısı/pil `NOT RUN` olarak QA-01'e kalır.

**DEV serisi GitHub teslimi — 2026-11-26 doğrulaması:** DEV-03A (#12), DEV-04B (#13), DEV-04A sentetik debug kapsamı (#14) ve DEV-04C (#15) `main` üzerinde birleşti. PR #15 squash SHA `6d9b8a641c0429643469f8632567fad72df982cf`. F-03 ve DEV-03B/M0-05 engelleri açık.

**QA-01:** Disposable Android 15 ve Xiaomi 14T/HyperOS kullanıcı kabulü [QA-01 kabul raporunda](QA-01_ACCEPTANCE_REPORT.md) ayrı kanıt düzeylerinde izlenir. Kullanıcı Galeri ve widget akışlarını doğruladı. T-14 kapsamındaki tam arşiv/uzun kullanım kanıtı, OEM D2D ve resmî sürüm onayı ayrı kapılardır.

**PRODUCTION-COMPLETION aday katmanı — 2026-12-03:** QA tabanı üzerinde düşük riskli iki doğruluk düzeltmesi tamamlandı: yerel AI model dizini controller oluşumunda değil kullanıcı işlemi sırasında çözülür ve runtime sahiplik/cleanup yolu fail-closed'dur; şifreli metadata export proof/payload/summary verisini tek snapshot'tan üretir. `0.1.0-rc1` yalnız kurulabilir mühendislik adayıdır. JVM `305/305`, exact disposable API35 `1/1`, APK/AAB/Android-test build ve lint `PASS`; Actions kapalıysa CI `NOT RUN`. Release APK/AAB unsigned ve model ağırlığı içermez. REL-01/legal/signing/migration, T-02/T-03/T-12, SEC-12/13, ST-01 release gerçek-medya, F-02/F-03/F-05/M0-05, AI-LANG-01 ve eksik cihaz/OEM kapıları resmî sürümü bloke etmeye devam eder.

**BACKUP-PRODUCTION-01 aday katmanı — 2026-12-03:** T-12 için mevcut v1 parola-only yedekleri okumayı sürdüren v2 hibrit zarf; rastgele master/data anahtarları, Android Keystore ile yerel açma ve PBKDF2-HMAC-SHA256 (600.000 iterasyon) + AES-256-GCM ile bağımsız parola kurtarma kullanır. T-02 yalnız kullanıcı açıkça SAF klasörü ve kurtarma parolası kurduktan sonra önemli kategori/karar değişiklikleri ve yaklaşık günlük JobScheduler işiyle çalışır. T-03 yalnız exact kayıtlı, yeniden SHA/decrypt doğrulanmış aynı profil dosyalarında son 3 işlem + 7 günlük + 4 haftalık koruma uygular; bilinmeyen, aktif, son sağlam veya farklı profil dosyalarını silmez. JVM `319/319`, APK/AAB/Android-test build ve lint `PASS`; exact disposable API35 Keystore/password-only instrumentation ve gerçek SAF kullanıcı kabulü henüz `NOT RUN`. Reboot sonrası uygulama açılmadan kesin günlük çalışma, OEM D2D/SEC-13, gerçek güç kesintisi ve release signing açık kalır; bu katman resmî sürüm onayı değildir.

**BACKUP-PRODUCTION-01 kapanışı — 2026-12-04:** Kullanıcı exact disposable API35'te seçili gerçek SAF klasöründe doğrulanmış otomatik yedekleri, yanlış parola/bozuk dosyanın veriyi değiştirmeden reddini ve temiz uninstall/install sonrası eski Keystore olmadan yalnız yedek dosyası + kurtarma parolasıyla `1 kategori + 1 karar` restore'u doğruladı. Tekrarlı restore `zaten aynı: 2` ile idempotent kaldı; normal yeniden açılışta DB SHA-256 değişmedi ve kategori/karar görünür kaldı. T-02/T-03/T-12 + SEC-12 onaylı kapsamı `CLOSED (USER-VERIFIED)`. Gerçek 7 günlük/4 haftalık takvim yaşlanmasıyla fiziksel prune, OEM D2D/SEC-13, gerçek güç kesintisi, kesin reboot-zamanlama, signing/legal ve resmî dağıtım açık kalır; Actions kapalı, CI `NOT RUN`.

### 31.3 İlk sürüm kapsamı ve en yakın görev

- F-05 onaylı ilk sürüm kapsamıdır. `DEV-03B` engelliyken çalışan dahili önizleme hazırlanabilir fakat resmî `v0.1` kabulü ilan edilemez. F-05'i ertelemek/çıkarmak gerekirse durum `USER_DECISION_REQUIRED` olur.
- 39 karar, P0 medya güvenliği/gizliliği, `AI-LANG-01` açık teknik rota, ST-01=C ve dağıtım kapıları aynen korunur.
- **Güncel geçiş:** `ARCHIVE-SCALE-02` ve `DEV-03A-PROPOSALS-CATEGORIES` PR #11 ve #12 ile `main` üzerinde. DEV-04A/B/C teslimlerinden sonra [QA-01](QA-01_ACCEPTANCE_REPORT.md) kapsamında disposable Android ve bağımsız gerçek cihaz kabulü yürütülür. F-03 taksonomi/eşik politikası ve `DEV-03B`/M0-05 yüz bağımlılığı `BLOCKED` kalır. Korunan kabul AVD'sinde connected/instrumentation çalıştırılmaz.
