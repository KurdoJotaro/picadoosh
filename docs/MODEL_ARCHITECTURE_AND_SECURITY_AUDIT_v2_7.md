# Yerel Akıllı Galeri — PL-MODEL-01 ve mimari/gizlilik denetimi v2.7

**Tarih:** 31.10.2026 · **Yazar (worker_id):** `planning-model-security` · **Durum:** Planlama / kaynak incelemesi · **Repo/derleme/telefon/AI ölçümü:** YOK.

## 1. Çalışmanın sınırı ve karar hiyerarşisi

Bu rapor 36 F/T/D kararı, `ST-01=C`, `DIST-01=A`, `UX-NAV-01=A` olmak üzere **39 onaylı kararı** değiştirmez. Kullanıcının açık yetkisi olmadan fiziksel medya hareketi, silme, model ağırlığı indirme veya araç kurulumu yapılmaz. `REVIEW_PENDING`, `BLOCKED`, `CANDIDATE` durumu **asla** üretimde onay anlamına gelmez. Tam bir dış Derin Araştırma raporuna erişilmediği için inceleme bu belgedeki birincil kaynaklarla sınırlandırılmıştır.

## 2. Kanıtlanmış teknik sonuçlar ve sınırlamalar

| ID | Bulgular ve kanıt | Mimari sonuç | Statü |
|---|---|---|---|
| R27-01 | sentence-transformers çok dilli CLIP metin kodlayıcısı model kartında **Türkçe (`tr`)** 50+ eğitim dili arasında sayılır. Orijinal CLIP ViT-B/32 görsel kodlayıcısıyla ortak uzaya hizalanır. [Model kartı](https://huggingface.co/sentence-transformers/clip-ViT-B-32-multilingual-v1) ve [dokümantasyon](https://github.com/huggingface/sentence-transformers/blob/main/docs/sentence_transformer/pretrained_models.md). | Tek başına metin modelini yükleme; IMAGE+TEXT+TOKENIZER+preprocess+output norm birlikte sürümlenecek. Türkçe kalite henüz kanıtlanmadı. | CANDIDATE |
| R27-02 | Apple MobileCLIP model ağırlık lisansı **yalnız araştırma amaçlarını** kapsıyor, ürün geliştirmeyi hariç tutuyor. [Lisans](https://github.com/apple-aiml-research/ml-mobileclip/blob/main/LICENSE_MODELS). | Üretim kişisel olsa bile ürün entegrasyon izni varsayma. Kullanıcıya kurulum/otomatik indirme önerilmez; araştırma lisansı için ayrıca hukuk/izin değerlendirmesi. | **BLOCKED (ürün bağımlılığı)** |
| R27-03 | InsightFace kaynak MIT, yayımladığı ön eğitimli ağırlıklar ticari olmayan araştırma kısıtında; [GitHub](https://github.com/deepinsight/insightface). | Önceden eğitilmiş yüz ağırlıkları varsayılan seçilemez. Kod lisansını ağırlığın lisansı diye kaydetme. | **BLOCKED (mevcut weights)** |
| R27-04 | MediaPipe Face Detector yüz bölgesi ve önemli noktaları döndürüyor; kimlik embedding/kümeleme sağlamıyor. [Resmi Android kılavuzu](https://developers.google.com/edge/mediapipe/solutions/vision/face_detector/android). | F-05 için `FaceDetector`, `FaceEmbedder`, `FaceClusterer`, `PersonLabelRepository` ayrı portlar; embedder model/lisans kararı açık. | Dedektör CANDIDATE |
| R27-05 | ONNX Runtime Android CPU/XNNPACK ve NNAPI destekliyor, hızlandırma sonuçları modele ve cihaza bağlı. [Mobil rehber](https://onnxruntime.ai/docs/tutorials/mobile/). | Aynı modelin aynı ön/son işlemesiyle karşılaştırma; NNAPI başarısı kanıt sayılmaz. | CANDIDATE |
| R27-06 | MediaStore `RELATIVE_PATH` güncellenebilir ve alttaki dosyayı taşır; üst dizin medya türüne uygun olmalı. [API referansı](https://developer.android.com/reference/android/provider/MediaStore.MediaColumns). `createWriteRequest` yazma rızası ister; `createTrashRequest` sistem çöpüdür ve silinmeye yol açabilir. [Resmi kılavuz](https://developer.android.com/training/data-storage/shared/media). | `ST-01=C` sentetik A/B testleri; asla kopyala-sil veya sistem çöpüne gönderme. İki kullanıcı onayı ayrımı: uygulama içi işlem onayı + işletim sistemi izni. | ONAYLI strateji; cihaz davranışı NOT RUN |
| R27-07 | Android Auto Backup uygulamanın veritabanı ve dosyalarını buluta yedekleyebilir; `allowBackup=false` bazı Android 12+ üretici cihazlarında cihazdan-cihaza aktarıma etki etmeyebilir. [Resmi belge](https://developer.android.com/identity/data/autobackup). | Yerel-only tasarımda Auto Backup + dataExtractionRules + gerçek cihaz restore/cross-device senaryolarını ayrı denetle; sadece UI'daki `bulut kapalı` ayarı yeterli değil. | P0 tasarım kapısı |
| R27-08 | WorkManager periyodik işlerin tam zamanında çalışmasını garanti etmez; Android 16'da uzun işler job quota tüketebilir. [PeriodicWorkRequest](https://developer.android.com/reference/androidx/work/PeriodicWorkRequest), [long-running workers](https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/long-running). | Günlük yedek *best effort*; son başarılı zamanı ve gecikmeyi açık göster; checkpoint/batch/resume; Android 16 portabilite testi. | P1 tasarım kapısı |
| R27-09 | AGP 9.x varsayılan built-in Kotlin kullanır; `org.jetbrains.kotlin.android` plugin'ini ayrıca uygulamak çatışabilir. [Resmi geçiş](https://developer.android.com/build/migrate-to-built-in-kotlin); AGP 9.3 için Gradle minimum 9.5.0 [AGP sürüm tablosu](https://developer.android.com/build/releases/about-agp). Compose compiler için Kotlin 2+ plugin gerekir [Compose](https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler). | Toolchain adayı korunur, fakat ayrı Kotlin Android plugin'i otomatik ekleme; Compose plugin'ini ve gerçek çözülmüş Kotlin/KSP sürümlerini smoke build ile belgeleyerek kilitle. | G1 compile NOT RUN |

## 3. AI model paketlemesi — normatif tasarım sözleşmesi

`ModelBundle` manifesti ayrı `model_id`, `semantic_version`, `revision_sha`, `artifact_sha256`, `size_bytes`, `license_code`, `license_weights`, `license_tokenizer`, `source_urls`, `paired_encoder_id`, `tokenizer_id`, `preprocess_id`, `embedding_dimension`, `normalization`, `quantization`, `onnx_opset_or_tflite_schema`, `runtime_compat`, `min_sdk`, `abi`, `memory_estimate_unverified`, `distribution_rights`, `offline_activation` alanları içerir. Alanlar boşsa **kurulum/yürütme engellenir**; yalnız araştırma kaydı tutulabilir.

Model indirme kullanıcı başlatır; USB dosyası da aynı hash, lisans ve uyumluluk kontrolünden geçer. **Bilinmeyen dosya deserializasyonu/uzaktan kod çalıştırma**, otomatik model script'i çalıştırma, gizli telemetri veya model kartından otomatik komut alma yoktur. `SHA256` **bütünlük** denetimidir; tek başına güvenilir geliştirici kimliği kanıtı değildir. Pinned upstream ve mümkünse imzalı kaynakla karşılaştırılmalı.

### Vektör ve arama sürümlendirmesi

- Kullanıcı etiketleri, kişi adları, kategori örnekleri ve manuel düzeltmeleri **kalıcı kullanıcı verisi**; embedding ve otomatik tahminler **yeniden üretilebilir önbellek**.
- Her embedding `(media_identity, model_bundle_id, preprocess_revision, vector_dimension, timestamp, data_source)` ile saklanır. Farklı vektör uzayları aynı benzerlik hesabında karıştırılmaz.
- Model güncellenirse yeni indeks ayrı geçici sürümde kurulur; eski indeks read-only kullanılabilir, geçiş doğrulanınca atomik olarak yeni sürüm etkinleştirilir. Eksik disk/RAM durumunda eski çalışan indeks korunur. Kullanıcı düzeltmeleri yeniden indekslemede silinmez.
- *F-04 örnekle öğretme*: Kullanıcının pozitif/negatif örnekleri vektör prototipi/komşulukla saklanır; öğrenme tercihini ağırlık fine-tune zorunluluğuyla eşitleme.
- Türkçe doğal dilde `tahtadaki yazılar` gibi terimler, düşük güvenli sonuç ve sıfır sonuca düşme durumları ölçülür; otomatik taşımaya veya gizli veri dışa aktarımına sebep olamaz.

## 4. Yüz gruplama için ayrı karar kapısı

`FaceDetector` yalnız yüz bölgesi/keypoint, `FaceEmbedder` normalize yüz vektörü, `FaceClusterer` eşik tabanlı grup önerisi, `PeopleRepository` insan etiket ve düzeltmesi sağlar. İnsan tarafından onaylanan kişi adları model güncellemesinde korunur; yanlış birleştirmeyi **geri al / ayır / yeniden birleştir** fonksiyonları gereklidir. Aynı kişinin yanlış eşleşme ve farklı kişilerin yanlış birleştirilmesi için özel değerlendirme seti hazırlanır. Yüz embedding'leri, fotoğraflar, gerçek adlar CI/cloud loglarına çıkmaz.

**Açık engel:** Lisansı ve kökeni doğrulanmış, cihaz üzerinde yeterli kalite gösteren küçük bir yüz embedding modeli **henüz seçilmedi**. F-05 ilk sürüm kapsamından çıkarılmadı; yalnız `M0-FACE-GATE` geçilmeden implementasyon tamamlandı sayılamaz. Böyle bir model bulunamazsa kullanıcıya seçenek ve gerekçesiyle yeni ürün kararı getirilir; ajan kendi başına kapsamı değiştiremez.

## 5. Karşılaştırılacak seçenekler ve benchmark protokolü

| Fonksiyon | Aday A | Aday B | Adayların şimdiki statüsü |
|---|---|---|---|
| Image–Text arama (TR) | `CLIP ViT-B/32 image + multilingual-v1 text` **ve tokenizer** | Lisansı uygun, daha küçük çokdilli image/text modeli bulunup aynı veriyle karşılaştırma | A: REVISION/WEIGHTS REVIEW_PENDING; B: UNSELECTED |
| Çalışma motoru | ONNX Runtime CPU/XNNPACK | LiteRT bağımsız CPU/GPU (uygun dönüşüm varsa) | Her ikisi REVIEW_PENDING; aynı model desteği garanti değil |
| Yüz algılama | MediaPipe Face Detector | Lisansı/çevrimdışılığı doğrulanmış bundled detector | Lisans+APK ölçümü açık |
| Yüz embedding | Lisansı uygun küçük yüz modeli (bulunacak) | Alternatif lisanslı model (bulunacak) | **NO SELECTED WEIGHTS** |
| Görsel benzerlik | Perceptual hash yakınlığını embedding ile birleştiren taslak | Yalnız embedding komşuluğu | F-02 kabul kriteri gerçek foto veri kümesi üzerinde sınanacak |

**Veri seti ve karşılaştırma metodolojisi (öneri, kullanıcı ürün kararı değil):** Sentetik/hak sahipliği belirli test görselleri; kullanıcı rızasıyla küçük cihaz içi gerçek doğrulama kümesi; örn. 50–100 Türkçe sorgu ve pozitif/negatif etiketli en az 250 görsel, küçük/karanlık/rotasyonlu/ekran görüntüsü/tahta kategorileri; kişi testleri için rızalı örnekler. Aynı sorgularla precision@k, recall@k, yanlış pozitif, eşik doğruluğu, p50/p95 inference süresi, peak RSS, AAR/APK boyutu, toplam model/vektör depolama, ısı ve pil düşüşü, 5/30/60 dk eğrisi raporlanır. Bu adetler **kesin onaylanmış kalite eşiği değildir**; gerçek cihaz verisi ve kullanıcı kalite beklentisine göre kabul sınırı ayrıca kararlaştırılır. Tüm cihaz ölçümleri `NOT RUN`.

**12.000 öğe ölçek deneyi:** Önce 100/500/2.000 sentetik görsel, sonra cihazdaki arşiv **salt-okunur** taranır. Her medya öğesinin `URI`-id yeri, decode başarısı, kısa/uzun video yerel metadata'sı ayrılır. Video semantik keyframe sınıflandırma F-07 **ertelenmiştir**; videolara tam kapsam sözü verme. F-11 temel video listesi/klasörleri ayrı yapılır.

## 6. P0 güvenlik tehdidi ve kabul deneyi

| Tehdit/uyumsuzluk | Önleme ve ölçüm | Başarısız olursa |
|---|---|---|
| AI kendi kendine dosya taşır | `:feature:ai`'nin `MoveCoordinator` portuna erişimi yok; alt seviyede izin/onay tokenı, revizyon kontrolü, sentetik negatif test | Mutasyon engellenir |
| Eski onay yeni dosyaya uygulanır | `media_identity`, revizyon, hedef ve onaylanan liste yeniden kontrol; ID belirsizse `UNKNOWN` | Fail closed; kullanıcı incelemesi |
| `RELATIVE_PATH` hedef reddi | ST-01 A/B fotoğraf+video, OEM URI ve OS izin kontrolü, journal önce/sonra; byte karşılaştırması mümkünse hash | Orijinal korunur, hedeften otomatik seçim yok |
| Tekrar butona basma / crash | operation_id ve idempotency key, journal `PENDING→...→VERIFIED` veya `UNKNOWN`; otomatik ikinci move yok | Reconcile read-only |
| Yedek sessiz bozulur | AEAD authentication, header/version/key-id, deneme restore, atomic write + fsync imkânı; backup retention 3/7/4 | Eski doğrulanmış snapshot korunur |
| Uygulama kaldırıldı, Keystore yok | Şifreli metadata yedeği **yalnız kurtarma parolası** ile ayrı cihazda çözülebilmeli; güçlü KDF + rastgele salt + per-backup nonce ve güvenli key wrapping | Kurtarma özellik tamam sayılmaz |
| İstenmeyen bulut yedeği | `allowBackup`, `dataExtractionRules`, adb/cihaz bulut ve D2D davranış denetimi; yalnız kullanıcının seçtiği yedek hedefi | Release gate kapalı |
| Model indirme kod çalıştırır | Sadece izinli artefakt formatı, sıkı parse, boyut/kaynak ve hash, model script yok | Import reddedilir |
| Başka worker temiz kaynak yerine 'test geçti' yazar | log komutu + exit code + tarih + cihaz/ABI; `NOT RUN` zorunlu | İnceleme başarısız |

**Önemli:** T-12'nin kurtarma anahtarı tasarımı, KDF algoritması, parametreleri ve nonce/AEAD kullanımı kriptografik uygulama incelemesi yapılmadan kodlanmış kabul edilmez. Sıfırdan kriptografik primitif icat edilmeyecek.

## 7. 2026-10-31 G1 araç matrisi: aday / doğrulama kapısı

| Parça | Aday/karar | Kanıt sınırı |
|---|---|---|
| Android minSdk | **35 kesin** | D-03; cihaz Android 15; daha alt OS istendiğinde yeni plan |
| AGP | 9.3.1 **aday** | AGP 9.3–Gradle en az 9.5.0; patch sabitleme smoke build sonrası |
| Gradle wrapper | 9.5.0 **aday** | Resmî tablo min 9.5.0; wrapper SHA ve dağıtım doğrulaması geliştirmede |
| Kotlin | AGP9 built-in Kotlin; ayrı KGP versiyonu **otomatik pinleme yok** | Compose compiler plugin ve AGP'nin çözdüğü Kotlin sürümü birlikte ölçülecek; ayrıca `org.jetbrains.kotlin.android` uygulamayın |
| JDK | 17 **aday** | Android Studio gömülü JDK / AGP gereksinimini DEV-00 denetler |
| Compose | BOM 2026.09.00 **aday** | BOM kütüphane versiyonları içindir; Kotlin derleyicisinin yerine geçmez |
| compile/targetSdk | 35 **aday**, yayın gereksinimleri ve API değişimi yeniden kontrol | minSdk ile karıştırılmamalı |
| Native/AI | ARM64 Android AAR, NDK/ABI ve model dönüşümü, işletim sistemi OEM doğrulaması | Xiaomi 14T gerçek test **YOK** |

[AGP sürüm tablosu](https://developer.android.com/build/releases/about-agp) · [AGP built-in Kotlin](https://developer.android.com/build/migrate-to-built-in-kotlin) · [Compose compiler](https://developer.android.com/develop/ui/compose/setup-compose-dependencies-and-compiler) · [Kotlin Gradle](https://kotlinlang.org/docs/gradle-configure-project.html).

## 8. Geliştirme fazına kalması normal olan kanıtlar

- DEV-00 yalnız salt-okunur Windows araç envanteri; DEV-00B ayrı onaylı SDK/depo hazırlığı; DEV-01 gerçek Gradle clean build ve bağımlılık çözümü.
- M0 MediaStore foto+video A/B fiziksel taşıma, izin reddi, crash, journal, geri alma; **nihai fiziksel hedef için kullanıcının ikinci kararı**.
- M0 uygulama uninstall+reinstall, recovery password ile yedek; bakılmadan `BACKUP VERIFIED` deme.
- M0 cihaz üstü ONNX vs LiteRT, TR accuracy ve telefon pil/ısı/RAM ölçümleri; model lisans ve tokenizer SHA.
- M0 yüz embedding yeterlilik testi; başarısız olursa F-05 kapsamına dair kullanıcıya açık karar.

## 9. Kaynakça

Birincil bağlantılar 2. bölüm tablosunda mevcuttur. Her kaynak URL'si daha sonra `artifact_revision_sha` ve okuma tarihiyle bağımlılık defterine kilitlenecektir. Güncel upstream ref sabitlenmeden `ALLOWED` etiketi verilmez. Bu belge hukuk görüşü veya başarılı Android testi değildir.

## v2.9.3 bulgu düzeltmeleri
- `:feature:ai` modül sınırları otomatik OS sandbox değildir; `Context`/`ContentResolver` yerine salt-okunur medya handle'ları verilir, Android mutasyon API'leri statik tarama/PR ile engellenir. Eklentilerin JNI / reflection / transitive çağrıları ayrıca incelenir.
- Google ML Kit model/SDK'ları sıfır izinsiz ağ trafiği şartı altında `REVIEW_PENDING/BLOCKED_FOR_USE` kalır. Google resmî ML Kit şartları SDK'nın tanılama/performans metrikleri gönderdiğini ve sunuculara bağlanabildiğini belirtiyor; **belirli sabit endpoint'e kesin trafik iddiası** bu projede test edilmedi. Bkz. https://developers.google.com/ml-kit/terms ve https://developers.google.com/ml-kit/android-data-disclosure.
- Android Kotlin/AGP/Gradle/Compose sürümleri resmî yayımlanma/uyumluluk tablosu ve çevrimiçi artefakt varlığı bakımından ayrıca kontrol edilir; yine de `clean build PASS` görülmeden `LOCKED` yazılmaz. Kotlin `2.4.21` için https://kotlinlang.org/docs/gradle-configure-project.html.
- Native ML bellek kullanımı JVM heap dışında izlenir (PSS/RSS/native heap/termal); SQLite `CursorWindow` için **2 MB evrensel sabit sınır** varsayılmaz, büyük embeddingler bölümlü/paged okunur ve cihazda test edilir.
- İlk sürümde hazır AI kategorileri için locale-independent category ID + modelin prompt diline göre template sürümü M0'da test edilir.

## v2.9.3 DEV-00 tarihsel terminoloji düzeltmesi
Bu belgede eski `DEV-00` ifadesi Git init, CI, build veya uygulama iskeleti anlamında kullanılmışsa **hükümsüzdür**. Güncel `DEV-00`: yalnız okuma ve izinli handoff/worklog; `DEV-00B`: ayrı insan onayıyla ortam/depo; `DEV-01`: kod/derleme. `CODEX_DEV00_FIRST_PROMPT.txt` izinleri üstündür.
