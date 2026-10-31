# Yerel Akıllı Galeri — Codex'e Hazırlık: Model Seçimi, UX, Veri Sözleşmeleri ve Güvenlik

**Tarih:** 31.10.2026  
**Sürüm:** v2.3 · **Tür:** Planlama ve karar önerisi, uygulama kodu değil  
**İlişkili ana belge:** `yerel_akilli_galeri_konsolide_proje_plani_v2_3.md`  
**Onay:** F-01–F-15, T-01–T-14 ve D-01–D-07 önceki 36 onaylı karar aynen korunur. Bu belgedeki diğer hükümler `ÖNERİ/TASLAK/DOĞRULANACAK` statüsündedir; kullanıcı onayı olmadan yeni kesin ürün kararı yaratmaz.

## A. Araştırmanın operasyonel sonucu

- **Ürün mimarisi:** Native Kotlin+Jetpack Compose; 4 başlangıç Gradle modülü korunur. Kaynak kodu doğrudan başka bir galeri projesinden kopyalanmaz; önce lisans incelemesi gerekir.
- **F-03 / F-04 / F-12 için ortak temel:** Görsel kodlayıcıyla fotoğraflar için vektör üretimi; aynı uzaya eşlenmiş metin kodlayıcıyla Türkçe sorgular; kullanıcı tarafından oluşturulan kategoriler pozitif-negatif örnek ve onay geçmişiyle örnek temelli skorlanır. Model eğitimi/ince ayarı şart koşulmaz.
- **F-02:** pHash/dHash yakın görüntü benzerliğinde düşük maliyetli aday çıkarımı; anlamsal benzerlik için ayrıca image embedding. Bu iki ölçüm birbirine eşit değildir. F-01 bayt-kopya dedektörü ilk sürüm kapsamına alınmaz.
- **F-05:** `FaceDetector` + `FaceEmbeddingProvider` + `FaceClusterer` + kullanıcı düzeltmeleri. Sadece yüz tespiti ile insanları isimlere göre gruplama tamamlanmış sayılmaz; farklı kişilerin yanlış birleştirilmesi yüksek etkili hata.
- **F-07:** Videoların ilk sürümde AI anahtar kare sınıflandırması yoktur. Envanter, kaynak klasör filtreleri, küçük resim/metadata görüntüleme, güvenli seçme ve taşıma vardır. Bu ilke korunur.
- **Ağ bağımlılığı:** İlk çalışmada temel işlevler çevrimdışı; modeller kullanıcı onaylı indirme veya USB içe aktarma yoluyla kurulabilir. İndirilen modelin bütünlüğü SHA-256 ile doğrulanır; indirilen modelin dağıtım hakkı ayrı kayıtlıdır.

## B. AI modelleri ve çalışma motoru: seçim yerine deney kapısı

| Aday | Model kaynak durumu | Telefona uygunluk | Ölçülecek ana risk | Sonuç |
|---|---|---|---|---|
| `sentence-transformers/clip-ViT-B-32-multilingual-v1` + eşleşen `clip-ViT-B-32` görsel kodlayıcı | Model kartı Apache-2.0 ve 50+ dil; **çok dilli parça esasen metin kodlayıcıdır**. Görsel kodlayıcı uyumu ayrı doğrulanır | 2 ayrı kodlayıcı nedeniyle boyut ve bellek yükü | TR 'ders tahtası', 'beyaz tahtada yazı', 'sunum', 'ekran görüntüsü', kişi/varyant sorgularında Precision@K | **İlk deneme adayı, seçilmedi** |
| Google `siglip-base-patch16-224` | HF kartında Apache-2.0; taban ağırlıkları büyük (~813 MB safetensors) | Quantization/export gerekli olabilir | Türkçe sorgu kalitesi, dönüşüm başarısı ve cihaz RAM | **Alternatif aday** |
| Google `siglip2-base-patch16-224` | HF kartında Apache-2.0, dosya ~1.5 GB safetensors | Büyük; internet / RAM maliyeti yüksek | Quantization sonrası doğruluk ve RAM; Türkçe / çok dilli sorgu | **Karşılaştırma adayı, varsayılan değil** |
| Apple `ml-mobileclip` orijinal dağıtılan ağırlıkları | Kaynak MIT, model ayrı **araştırma şartlı lisans** | Mobil verimli olsa da hak belirsizliği P0 | Kullanım ve yeniden dağıtım hakkı | **Dağıtımda kullanılmaz; açık yetki olmadan katalogda da yok** |
| InsightFace `buffalo*` ve diğer dağıtılan yüz paketleri | Kod MIT, pretrained ağırlıklar non-commercial research only | Teknik açıdan mobil aday olabilir | Ticari/yeniden dağıtım izni | **Bundled model olarak kullanılmaz; izin gerekir** |
| Qualcomm MobileFaceNet HF varyantı | Model kartında Apache-2.0; 128D ve <1M parametre iddiası | Qualcomm optimizasyonu Xiaomi MediaTek için otomatik avantaj değil | Ağırlık provenance, cihazda çalıştırma/kalite, yanlış birleştirme | **FaceEmbeddingProvider deney adayı; ön onay yok** |
| ML Kit bundled Face Detector / MediaPipe Face Detection | İndirimsiz algılama seçenekleri; yüz embedding üretmez | Yüz bulma/landmark aşamasında pratik | Paket/şartlar ve sıcaklık/örtülme | **Dedektör adayı** |
| ONNX Runtime CPU / XNNPACK | Android kullanım yolu resmi belgede | Stabil CPU taban çizgisi | Bellek, gecikme, dynamic shape, tokenizer | **M0 ana runtime A** |
| LiteRT standalone | Android için standalone runtime | Çeşitli mobil CPU/GPU opsiyonları | Delegate fallback/operatör desteği, dönüşüm farkı | **M0 ana runtime B** |
| ExecuTorch | Android CPU/Vulkan/özel backend seçenekleri | İkinci faz olası | Kurulum/uyum masrafı | **Yedek deney adayı** |

**F-04 uygulama kuralı:** Bir kategori için `positive_ids`, `negative_ids`, `approved_ids`, `rejected_ids`, `model_version`, `threshold`, `updated_at` tutulur. Pozitif embedding prototipleri ve negatif örnek benzerlikleriyle yeniden sıralama önerilir; model ağırlıkları eğitiliyormuş gibi sunulmaz. Metrik kullanıcı geri bildirimine göre değerlendirilir; model değişirse kategori verisi korunur, vektörler yeniden üretilir. Özellikle az sayıda örnekle yanlış pozitifleri gösterip kullanıcı onayı bekleme zorunludur.

**Ölçüm verisi (öneri):** Sadece kullanıcı tarafından seçilmiş 50/200/1000/12.000 (sonuncusu yalnız read-only) öğe, ayrıca telifsiz/sentetik benchmark medyası. Türkçe en az 40 farklı sorgu; 10'u ders/tahta/sunum/screenshot, 10'u nesne, 10'u sahne, 10'u belirsiz/zor negatif. Her sorguda manuel etiketlenmiş uygun fotoğraflar. Precision@5/10, Recall@20, MRR, yanlış pozitif oranı; p50/p95 çıkarım süresi, ilk model yükleme, peak PSS, depolanan vektör bytes, cihaz sıcaklığı/pil, kesintide devam. Eşikler önce baseline ile önerilecek; ölçülmemiş sayısal hız/başarı vaadi yok.

## C. Android sürüm matrisi (31.10.2026 itibarıyla yalnız aday)

| Alan | Aday | Kanıt/uyumluluk | Onay durumu |
|---|---|---|---|
| Android Studio | Rabbit 2 (2026.2.2) | Resmî tablo AGP 7.1–9.5 aralığını destekler | Aday |
| AGP | **9.3.1** | Kotlin 2.4.21 KGP uyumluluk tablosu AGP 9.3.1'e kadar tam destek bildiriyor | Aday; 9.3.2 hata düzeltmesi ayrıca değerlendirilecek |
| Gradle Wrapper | **9.5.0** | AGP 9.3 minimum Gradle 9.5.0; KGP 2.4.21 bu sürümü destekler | Aday |
| JDK | **17** | AGP 9.3 JDK min/default 17 | Aday |
| Kotlin | **AGP built-in Kotlin**; compiler sürümü Gradle çözümlemesinde kayda alınacak | AGP 9.0+ Kotlin'i varsayılan yerleşik sağlar; `org.jetbrains.kotlin.android` pluginini ayrıca ekleme. Bazı Compose/KSP eklentileri bağımlılık sürümleri ayrı inceleme gerektirir | Aday |
| Compose BOM | **2026.09.00** | Resmî Google örneğinde stable BOM | Aday |
| minSdk | **35** | Kullanıcı D-03 kararı | **ONAYLI** |
| targetSdk | **35** ilk iç prototipte | Android 15 davranışlarını test etmek için; dağıtım politikasına ve güncel API gereksinimine göre tekrar kontrol | Aday |
| compileSdk | **35** başlangıç, daha yüksek değer test edilebilir | Minimum hedef 35 iken ileride 36/37 SDK kullanmak ayrıca uyumluluk gerektirir | Aday |

**Kritik ayrım:** Android Studio güncel olması, AGP/Kotlin/Compose kütüphanelerini en yeni sürümlere otomatik yükseltme izni değildir. Uyumluluk matrisi dosyaya alınır, temiz Windows ortamında `gradlew assembleDebug`, `test`, `lint`, instrumented tests çalışınca `VALIDATED` işaretlenir. Adaylar henüz derlenmedi. `org.jetbrains.kotlin.android` ve AGP built-in Kotlin çifte uygulanmamalı. Android 15 `mediaProcessing` FGS zaman sınırı 6 h/24 h; WorkManager limitsiz zaman garantisi vermez.

## D. Dört modül için API / katman sözleşmeleri

```
:app                  UI/Compose, widget, yönlendirme, kullanıcı onayı ekranları
:core:contracts       Pure Kotlin DTO, domain model, port/interface, hata türleri
:core:storage         MediaStore/SAF, Room index, move journal, backup/restore
:feature:ai           ModelCatalog, Onnx/LiteRt adapter, image/face pipeline, similarity
```

**Bağımlılık yönü (öneri):** `contracts` hiçbir Android UI/AI/move bağımlılığı almaz; `storage` yalnız `contracts`a; `feature:ai` yalnız `contracts`a (medyaya erişim izinli `MediaReadPort` aracılığıyla); `app` composition root olarak `contracts`, `storage`, `feature:ai` bağlar. `feature:ai` içinde `move/delete/trash` portu yoktur. Salt Gradle modülü bir güvenlik sandbox'ı değildir; ayrıca API ve statik denetim gerekir.

**Önerilen interface'ler (pseudocode, uygulama kodu değil):**

- `MediaCatalogPort`: `scan(scope, checkpoint)`, `observeChanges`, `getByStableReference` — salt okuma.
- `MediaReadPort`: `openForRead(MediaRef)` — izinli `content://` URI ile; ham dosya yolu üzerinden açma yok.
- `VisualEmbeddingPort`: `embedImage(image, modelId)`, `embedText(text, locale, modelId)`, `embeddingSpaceId` — farklı model uzayları asla karışmaz.
- `FaceAnalysisPort`: `detectFaces`, `embedFaces`; `FaceGroupPort`: `proposeClusters`, `applyUserCorrection`.
- `CategoryLearningPort`: `createCategory`, `addPositive`, `addNegative`, `rankCandidates`, `recordFeedback`.
- `ReviewPort`: `prepareProposal` (önceden işaretli sonuç), `toggleSelection`, `approveBatch`, `rejectBatch`, `getPreview`.
- `MovePort`: `prepareMove`, `requestAndroidWriteConsent`, `executeAuthorizedMove`, `reconcileUnknown`, `requestUndo` — **yalnız storage implementation**; `app` üzerinden explicit kullanıcı eylemi sonrası. Enforce kullanıcı onay token'ı ve journal.
- `BackupPort`: `createEncryptedSnapshot`, `verifyDecryptable`, `listSnapshots`, `restorePreview`, `restoreAfterConfirmation`.
- `ScanControlPort`: `start`, `pause`, `resume`, `disableAuto`, `getProgress`.
- `DiagnosticsPort`: PII-scrubbed olaylar; kullanıcı seçmeden rapor dışa çıkmaz.

`ModelManifest` için minimum: model ID, semantic version, source URL, exact revision, weight SHA-256, license+NOTICE, tokenizer/preprocessor identities, quantization kind, embedding dims, embedding-space version, supported runtime/ABI, minSdk, download size, optional signature, gate status (`REVIEW_PENDING/ALLOWED/BLOCKED`). Provenance eksikse **yükleme/indirme engellenir**.

## E. Varlık ve veritabanı taslağı (Room)

| Varlık | Önemli alanlar | Değişmezlik |
|---|---|---|
| `media_item` | internal UUID, volume, MediaStore ID+URI, type, display name, relative path, size, modified, optional fingerprint, lastSeen, availability | Sadece `_ID` küresel kalıcı kimlik sayılmaz; URI/volume ve doğrulayıcı metadata ile çözümle |
| `media_fingerprint` | mediaUuid, algorithm, hash, sampledFullFlag, computedAt | Bayt hash yalnız gerektiğinde; kullanıcı orijinali yazılmaz |
| `embedding` | mediaUuid, modelId, embeddingSpaceId, dims, quantization, vectorBlob, contentRevision | Yanlış model uzayıyla karşılaştırma engellenir |
| `category` / `category_example` | categoryUUID, title, mediaUUID, positive/negative, userApproved, thresholdRevision | Kategori kullanıcı tercihidir; model yeniden hesaplanabilir |
| `proposal` / `proposal_item` | batchUUID, ruleId, score, defaultSelected, currentSelected, reviewed, state | AI skoru tek başına taşıma izni değildir |
| `person` / `face_record` | personUUID, faceUUID, mediaUUID, bbox, embeddingVersion, clusterId, userLabel, correction | Yüz vektörü özel veri, rapora veya CI'a gönderme |
| `scan_job` / `scan_checkpoint` | jobUUID, scope, stage, cursor, processedCount, status, modelVersion | Kaldığı yerden idempotent devam |
| `move_operation` / `move_item` | opUUID, mediaUUID, sourceVolume/path/name/size, expectedDestination, consentState, pre/post identity, status, error, timestamp | P0 yazma işlemi öncesinde durable journal; UNKNOWN=tekrar yazma değil, önce reconcile |
| `backup_manifest` | snapshotId, createdAt, schemaVersion, cryptoFormatVersion, passwordKdf params, checksum, includedTables, validation | Restore yalnız açık kullanıcı onayı; secret/disk raw path ifşası yok |
| `saved_filter` / `settings` | filter DSL, sort, scan-scope, auto-run toggles, widget mode | Kullanıcı tercihleri korunur |

**Şema kuralı:** Room migration testleri; backup formatı app schema sürümünden bağımsız versioned; metadata bakımı bozulsa bile orijinal medya dokunulmaz.

## F. UX ekranları — ilk taslak navigasyon ve durumlar

1. **İlk açılış ve izinler:** Gizlilik açıklaması (fotoğraflar cihazda), medya erişimi, eksik kapsam bildirimi, model olmadığı durum. Tarama başlamadan kullanıcı kapsamını seçer; otomatik arka plan taraması kullanıcı kapatabilir.
2. **Ana Galeri:** Zamana veya kaynak klasöre göre grid; foto/video ayırımı, filtre/ara/sıralama; medya yok, izin yok, kısmi izin, tarama yarım, indeks eski durumları.
3. **AI Görev Merkezi:** Tarama kapsamı (klasör/tür/motor), başlat/duraklat/devam, otomatik tarama aç-kapat, pil/ısınma nedeniyle otomatik durdurma gerekçesi, tahmini kalan iş (ölçüm varsa), indeks sürümü.
4. **Akıllı Kategoriler:** Hazır kategoriler, kullanıcı tarafından öğretilen kategoriler; pozitif/negatif örnek; kategori önermeleri kullanıcı onayı olmadan dosya taşımaz.
5. **Benzer Fotoğraflar:** Görsel yakınlık ve içerik benzerliği ayrımı; grup ayrıntısı; hangi dosya daha iyi gibi kalitesiz fotoğraf dedektörü hükmü yok (F-10 kapsam dışı).
6. **Kişiler:** Yüz grubunu önizle, ad ver, iki grubu birleştir/ayır, yanlış atamayı düzelt; yüz olmayan fotoğraflarda etiket yok; yanlış birleştirme geri alınabilir metadata işlemi.
7. **Türkçe Arama:** Metin sorgusu; model yoksa anlaşılır boş durum; model sürümü değişince yeniden indeksleme bilgisi; sonuçlar skorla, tarihle, klasörle filtrelenebilir.
8. **Öneri İncelemesi / F-13:** AI önerileri başlangıçta tikli, kullanıcı tek tek tiki kaldırabilir; uzun basma tam önizleme+zoom; aynı ad/aynı dosya tekrar seçimi uyarısı. Alt çubukta net seçili adet ve `Silinecekler'e taşımayı incele` eylemi. İkinci onay ekranında hedef klasör(ler), kaynaklar, dosya adedi, sistem onay diyalogları; iptalde 0 taşıma.
9. **Silinecekler:** Fiziksel klasör(ler) içeriği, kaynağa geri al, işlem geçmişi. `Kalıcı olarak sil` ve Android sistem çöpüne at eylemi hiçbir yerde bulunmaz. Kullanıcı dosyayı başka uygulamayla kaldırdıysa geri almanın imkânsız olabileceği gösterilir.
10. **Güvenlik / Yedek:** Son yedek sonucu, yedek doğrulama tarihi, geri yükleme önizlemesi ve parola, kurtarma deneme ekranı; yanlış parola orijinale etki etmez.
11. **Model Yönetimi:** Lisans, kaynak, disk boyutu, model indir, USB'den al, doğrula, devre dışı bırak; model silme yalnız model kopyalarına uygulanır, medya dosyalarına değil.
12. **Ayarlar / Tanı / Widget:** Başlat/duraklat, bilgi/rapor, opsiyonel dışa aktarma onayı; minimal/ilerleme/tanı widget'ları, aynı durumu izler ve kendi başına yetkisiz işlem başlatmaz.

## G. Güvenli taşıma durum makinesi / kesinti yönetimi

**Varlık işlem durumu:** `PROPOSED → USER_REVIEWED → CONSENT_PENDING → AUTHORIZED → JOURNALED → MOVING → VERIFIED → COMPLETED`. Hata/kesinti dalları: `CANCELLED`, `DENIED`, `FAILED`, `UNKNOWN_NEEDS_RECONCILIATION`. `UNKNOWN` halinde aynı dosyayı tekrar taşıma ya da otomatik eski yerine kopyalama yok. Önce kaynak-hedef metadata, URI, volume, name, size ve gerektiğinde fingerprint kullanarak fiziksel mevcut durum okunur. Hiçbir zaman `delete`, `trash`, `copy-verify-delete` fallback yok. Android çağrısının tamamen atomik olması garanti edilmez; **uygulama journal ve reconciliation düzeyinde idempotent** olmalıdır. Kullanıcı bilinçli bir sonraki işlemi onaylayabilir.

**Yetki sınırı:** Uygulama sahip olmadığı medyayı `createWriteRequest` sistem onayıyla yazmayı deneyebilir. `MANAGE_MEDIA` veya medya üzerinde sınırsız izin gereksinimi varsayılan değildir; kullanıcının onayını gereksiz azaltan özel izinler mimari karar onayı gerektirir. Sistem `createTrashRequest` ve `createDeleteRequest` hiçbir zaman taşıma yerine geçmez.

**Hedef klasör araştırması / henüz kullanıcı kararı değil:** Resmî Android dokümanı görüntüleri `DCIM/` ve `Pictures/`, videoları `DCIM/`, `Movies/`, `Pictures/` içinde tanımlar. Bu yüzden **tek ortak `DCIM/Silinecekler/`** mantıken birincil test adayıdır. `Pictures/Silinecekler/`+`Movies/Silinecekler/` ayrık fiziksel konum ikinci adaydır. Her iki yolun da gerçek Xiaomi üzerinde sentetik foto+video, orijinal sahibi olmayan dosya, isim çakışması, kullanıcı ret/iptal ve undo ile kanıtlanması gerekir; birini otomatik ürün kararı sayma. Kullanıcı tercihinin gerektiği **açık sorulardan biridir**.

## H. Backup / recovery tehdit modeli

- Yedek yalnız metadata, etiket, kullanıcı düzeltmeleri, indeks sürümleri ve move journal içerir; orijinal foto/video baytları yedeklenmez; fotoğraflar bozulursa metadata yedeği onları yeniden oluşturmaz.
- `Android Keystore + recovery password` T-12 gereği: cihaza bağlı otomatik çözme anahtarı ve **cihaz/uygulama kaybından sonra bağımsız çözme** için parolayla türetilmiş anahtar ayrı saklama yollarıdır. Keystore-only encryption yasak; uninstall sonrası Keystore anahtarı yok olur. Yedekte anahtarın şifresiz kopyası bulunmaz.
- KDF: Argon2id veya standart uyumlu alternatif, Android ve bağımsız kurtarma aracında yeniden üretilebilir, belgelendirilmiş parametrelerle; CPU/RAM maliyeti gerçek telefon üzerinde ölçülür. AES-256-GCM gibi kimlik doğrulamalı şifreleme; nonce tekrar kullanımı kesinlikle yok. Salt + KDF + sürüm + şifreli payload + checksum/auth tag + metadata format version her yedekte.
- Planlanan saklama: 3 işlem, 7 günlük, 4 haftalık (T-03). Eski yedeği kaldırma işlemi **yalnız uygulama yedekleri** ile sınırlı; medya kaynağına etkisi yok. Yedeklerin üstüne yazma yok: temp→fsync/durable→atomic replace uygun API ile, ardından bağımsız çözüm doğrulaması ve son saklama temizliği.
- Android Auto Backup / cihazdan cihaza aktarım varsayılan olarak uygulama verisi kapsayabilir; `data-extraction-rules` ve `allowBackup` davranışı doğrulanarak gizli yüz vektörü, anahtar, index ve tanı bilgilerinin buluta çıkması önlenir.
- Kurtarma kabul: uygulama kaldırıldıktan sonra bağımsız parola+şifreli dosya ile **başka telefonda**, Keystore olmadan decrypt; yanlış parola = yazma yok; bozulma = no-op/rapor. Restore aşamasında o telefonda medya eşleştirme yalnız kesin kanıtla; tanınmayan öğeler otomatik fiziksel taşınmaz.

## I. Test kapıları / fault injection / kabul ölçütleri

- **P0:** AI hiçbir koşulda `MovePort` çağırmaz; sistem onayı reddedilirse tüm öneriler kalır, byte değişikliği olmaz. Yarım taşımada `UNKNOWN` ve reconciliation, asla kaynak silme yok. Silme/trash API'lerine başvurulmaz.
- **P0:** 0 dosya kalıcı silme; senaryo kapsamı yalnız uygulama kaynak kodu ve sentetik medya; bunu gerçek kullanıcı ortamında matematiksel garanti olarak sunma. En az 100 sentetik farklı medya/taşıma senaryosu, her varyantın byte hash'leri başlangıç/sonda karşılaştırılır (taşımada path değişir ama bayt aynı kalmalıdır).
- **P0:** 3 farklı yedek olayında create→verify→restore, yanlış parola, kesik dosya, uygulama uninstall, farklı kurulum, eski schema migration, disk dolu. Gizli verilerin CI'a gitmediği static/integration gate.
- **P0:** Her yazma eyleminde `journal exists before effect`, `explicit user approval`, `consent token bound to item set`, `no overwrite on conflict` kuralları test edilir.
- **P1:** 40+ TR sorgu ve 50/200/1000 medya; MRR, Precision@5/10, false positives. Kategoriye 3/5/10 örnekle başlanınca skor ve yanlış pozitif trendi ayrı raporlanır.
- **P1:** Face cluster: farklı kişileri yanlış birleştirmede kullanıcının düzeltmesi kalıcıdır ve model yeniden indekslense korunur; yanlış kümelerin metadata kaydı geri alınabilir; yüz görüntüleri raporda paylaşılmaz.
- **P1:** Telefon ısınma/pil düşük/bellek baskısı/cihaz kilidi/çalışma süresi sonu/sistem process kill; checkpoint idempotency ve kaynak limitleri ölçülür; gerçek donanım olmadan `PASSED` denmez.
- **P1:** ~12.000 medya yalnız read-only envanter/reindex; video AI F-07 ertelendiği için keyframe sınıflandırma performansı ilk sürüm kabul koşulu yapılmaz.
- **P2:** Üç widget'ın yüklenmesi, eski uygulama verisi ve başarısız taramada okunabilir durum sunması; ana uygulamadan bağımsız sürüklenemeyen silme eylemi olmaması.

**Sayısal başarı eşiği:** P0=0 veri kaybı/0 izinsiz değişiklik tüm testlerde kesin; P1 AI skor ve performans hedefleri cihazdan baz ölçümü gelmeden öneri olarak bile 'garanti' sayılmaz. Benchmark veri seti, beklenen sonuçlar ve ölçümler sürümlenir.

## J. Codex/Worker backlog: önce kanıt, sonra kod

| ID | Öncelik | İş ve teslim | Giriş kapısı | Bitiş kanıtı |
|---|---|---|---|---|
| PL-01 | P0 | Kaynak kod / model lisans manifestini tamamla; upsteam revision SHA, tokenizer ve NOTICE | Şimdiki rapor | Bağımlılık politikası, BLOCKED listesi |
| PL-02 | P0 | `Silinecekler` hedef tercihine kullanıcı onayı al | Bu dosya §G | ADR + fiziksel test varyantları |
| PL-03 | P0 | Mimari DTO/port şemaları ile UX durum makinesi taslağını onayla | PL-02 | `docs/architecture/` ve diagram/test grid |
| DEV-00 | P0 | Git + AGENTS.md + worker/handoff/ADR + Gradle katalog/Wrapper | PL/ADR geçişi | Clean checkout, worker identity, changelog |
| DEV-01 | P0 | 4 modüllü boş Android proje ve statik kontrol | DEV-00 | `assembleDebug test lint` çıktı logu |
| M0-01 | P0 | Salt okunur MediaStore envanteri ve kimlik çözümü | DEV-01 | sentetik katalog/izin testleri |
| M0-02 | P0 | MediaStore hedef klasör/izin/test journal spike; sentetik veri | PL-02 + M0-01 | kullanıcı ret/izin/çatışma/hata/undo kanıtı |
| M0-03 | P0 | Encrypted metadata backup+kurtarma | DEV-01 | uninstall/farklı kurulum çözülebilirlik testi |
| M0-04 | P1 | Model manifest/import ve runtime adapter | PL-01+DEV-01 | hash/license gate, offline import smoke |
| M0-05 | P1 | TR embedding ve face detection/embedding karşılaştırma | M0-04 | maliyet/kalite karşılaştırma raporu |
| DEV-02 | P1 | Galeri/filtre/öneri grid Compose | M0-01 | UI+accessibility/instrumented tests |
| DEV-03 | P1 | Kategori öğrenme, yüz düzeltmeleri, TR arama | M0-05 + DEV-02 | sentetik senaryolar, regresyon ve UX testleri |
| DEV-04 | P1 | Backup UI, tanı, widget, tarama scheduler ve kontrollü taşıma | M0-02/03 + DEV-02 | P0 hata enjeksiyonu, cihaz testleri |
| QA-01 | P0 | Gerçek Xiaomi 14T aşamalı T-14 kabul | önce sentetik test ve P0 | tek tek kanıt+imzalanmış kabul raporu |

**Worker kayıt protokolü:** Her worker `task_id`, `worker_id` (sağlayıcıdan bağımsız), UTC timestamp, status, değişen dosyalar, test komutu + çıkış kodu, kaynak link/revizyon, riskler, next owner ve ilgili commit SHA yazar. İnsan adına onay uydurmaz. Aynı dosyadaki eş zamanlı değişiklikleri ayrı branch/PR ile birleştirir. AI modellerinin özel akıl yürütmesini ham olarak kayıt etme gerekliliği yoktur; denetlenebilir gerekçe ve alternatif kararı yeterlidir.

## K. Açık kullanıcı kararı — **tek soru**

**Gerçek `Silinecekler` klasörünün nasıl görünmesini istersin?**

**A (önerilen):** Tüm fotoğraf ve videolar için ortak **`DCIM/Silinecekler/`** fiziksel klasörü öncelikli hedef; gerçek cihaz sentetik testte başarısız olursa işlem durur, kullanıcıya ayrıca seçenek sunulur. T-01 değişmez.

**B:** Fotoğraflar **`Pictures/Silinecekler/`**, videolar **`Movies/Silinecekler/`** altında ayrı fiziksel klasörler; uygulamada tek “Silinecekler” ekranı olarak birleştirilir. Yine cihaz testine bağlıdır.

**C:** Önce A ve B her ikisi için sentetik fizibilite testi; sonra başarılı olanları kullanıcıya ayar olarak sun. Kod başlamadan taslak spesifikasyonu her ikisini destekler; nihai varsayılan daha sonra seçilir.

Bu tercih gereklidir çünkü F-13/T-01'de kullanıcı fiziksel klasör taşıması istemiştir ve hedef klasör davranışı sistem izinleri, geri alma, hedef çakışmaları ve UI metinlerini etkiler. **Hiçbir seçenek çalışmıyorsa uygulama dosyaları olduğu yerde bırakır, başarısızlığı raporlar; kopyala-sil fallback yapılmaz.**

## Birincil kaynak bağlantıları

- https://developer.android.com/training/data-storage/shared/media (medya klasörleri ve createWriteRequest / update)
- https://developer.android.com/reference/kotlin/android/provider/MediaStore.MediaColumns (RELATIVE_PATH ve uygun üst dizin)
- https://developer.android.com/develop/background-work/services/fgs/timeout (Android 15 zaman sınırı)
- https://developer.android.com/identity/data/autobackup (yedek veri çıkarma kuralları)
- https://developer.android.com/build/releases/about-agp (Studio/AGP/Gradle uyumluluğu)
- https://developer.android.com/build/releases/agp-9-3-0-release-notes (AGP 9.3/9.3.1/9.3.2)
- https://developer.android.com/build/migrate-to-built-in-kotlin (AGP 9+ Kotlin)
- https://kotlinlang.org/docs/gradle-configure-project.html (KGP/Gradle/AGP tablosu)
- https://developer.android.com/develop/ui/compose/bom (BOM 2026.09.00)
- https://www.sbert.net/docs/sentence_transformer/pretrained_models.html (çok dilli CLIP iki model bileşeni)
- https://huggingface.co/sentence-transformers/clip-ViT-B-32-multilingual-v1
- https://huggingface.co/google/siglip-base-patch16-224/tree/main
- https://huggingface.co/google/siglip2-base-patch16-224/tree/main
- https://huggingface.co/qualcomm/MobileFaceNet
- https://github.com/deepinsight/insightface/blob/master/README.md
- https://github.com/apple-aiml-research/ml-mobileclip/blob/main/LICENSE_MODELS

**Değişiklik kaydı:** 2026-10-31 · `worker_id=planning-research-assistant` · `role=planning-architecture` · yeni kod/telefon testi/gerçek medya işlemi yok · `commit=none` · 36 F/T/D kararı korunmuştur.
