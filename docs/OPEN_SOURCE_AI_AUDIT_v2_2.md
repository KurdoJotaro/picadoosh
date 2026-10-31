# Yerel Akıllı Galeri — Açık Kaynak, AI Motoru ve Android Güvenliği Araştırma Denetimi

**Sürüm:** 2.2 · **Tarih:** 31.10.2026 · **Kayıt türü:** Tasarım/araştırma, geliştirme değil  
**Hedef:** Xiaomi 14T, Android 15+, yerel ve mahremiyet odaklı galeri; ~9.800 fotoğraf ve ~2.200 video.  
**İlgili onaylı kararlar:** F-01–F-15, T-01–T-14, D-01–D-07; **hiçbiri değiştirilmiyor**.

> **Kanıt sınırı:** Önceden istenmiş Derin Araştırma raporunun *tam metni* bu oturumda erişilebilir değildi. Aşağıdaki denetim 31.10.2026 tarihinde erişilebilen birincil proje depoları, model lisansları ve resmî Android/motor belgeleri üzerinden **bağımsız olarak** yapıldı. Bu liste model veya uygulamanın gerçek Xiaomi 14T üzerinde test edildiği anlamına gelmez. Repo LICENSE bilgisi, her bileşenin ve model ağırlığının lisansını otomatik olarak kapsamaz. Canlı başlıklar/depoda görünen sürümler için sabit commit SHA ve yayımlama tarihi henüz kilitlenmedi.

## 1. Yönetici özeti

**Önerilen temel:** Doğal Kotlin/Jetpack Compose ile bağımsız uygulama. Tek kod tabanı; mevcut uygulamaları *UX ve teknik tasarım referansı* olarak kullan. İlk AI fizibilite testi için CPU ile çalışan **ONNX Runtime Android / XNNPACK** ve **bağımsız paketlenen LiteRT** ayrı aday; en başarılı lisans-uyumlu ağırlık ve tokenizer bulunmadan kesin AI motoru seçme. Üçüncü aday ExecuTorch ancak ilk gündeki karmaşıklığı artırmamak için M0'da ancak gerekli olursa. AI sağlayıcı/adaptör bağımsız arayüz, fakat **aynı anda bütün motorları APK'ya koyma**.

**Büyük lisans riski:** Apple ML-MobileCLIP kaynak kodu MIT; Apple'ın yayımladığı bazı araştırma model ağırlıkları `LICENSE_MODELS` gereği yalnız bilimsel/akademik araştırma için. **Ürün geliştirmede/kullanıcıya dağıtımda varsayılan kullanıma onay yok.** InsightFace kodu MIT; açık kaynak ön-eğitimli yüz modelleri genellikle ticari olmayan araştırma şartlı. `jina-clip-v2` CC-BY-NC-4.0; çok büyük (~865M parametre). Bu modeller referans olabilir ama **varsayılan uygulama model kataloğuna alınamaz**; çalışma hakkı ve uygunluk ayrı onay gerektirir.

**Büyük platform riski:** `MediaStore.MediaColumns.RELATIVE_PATH` üzerinden `ContentResolver.update` gerçekten fiziksel dosyayı taşır; hedef **türüne uygun üst dizin** altında olmalıdır. Tüm fotoğraf ve videoların tek fiziksel `/Silinecekler/` klasörüne taşınabildiği kanıtlanmadı. Test adayı olarak `Pictures/Silinecekler/` ve `Movies/Silinecekler/` seçeneği (arayüzde ortak sanal “Silinecekler”) değerlendirilecek; **kullanıcı onayına açık tasarım sorusu**. T-01 gereği kopyala-doğrula-kaynağı sil yöntemi yok. Android sistem `createTrashRequest` işlemi T-01'in yerini tutmaz.

**Arka plan riski:** Android 15 hedefleyen `mediaProcessing`/`dataSync` ön plan servislerine arka planda toplam 6 saat/24 saat sınırı uygulanır. Tek seferde 12.000 öğenin kesintisiz taranmasını varsayma; kalıcı checkpoint, idempotent küçük partiler, kullanıcı kontrolü ve güvenli duraklama gerekir. WorkManager sistem sınırlarından muaf değildir.

## 2. Açık kaynak depoları — rol ve denetim tablosu

**Terminoloji:** `KANITLANDI` yalnızca kaynakta bulunan iddia/özelliği ifade eder. `ADAY` = seçilmedi; `DENENECEK` = telefon testini bekliyor.

| Repo / kaynak | Yaklaşım ve kapsam | Kaynak lisansı (doğrulanabilen) | Projeye uygulanışı | Not / risk |
|---|---|---|---|---|
| [Aves](https://github.com/deckerst/aves) | Flutter Android galeri; HEIC, video, EXIF, harita, karmaşık medya tipleri, filtre/arama; F-Droid'de Eylül 2026 paketi | BSD-3-Clause | **Yalnız tasarım+metadata davranışları;** Kotlin'e doğrudan aktarılamaz | Bazı özellikler ağ kullanır; bizim çevrimdışı sınırımız geçerli. Uygulama başlı başına Kotlin/Compose değildir. |
| [Fossify Gallery](https://github.com/FossifyOrg/Gallery) | Kotlin Android galeri; dosya, albüm, seçim, taşımalar | GPL-3.0-only | **Tasarım referansı**; kod kopyalamadan önce ayrı lisans incelemesi | GPL kodunun projeye alınması tüm dağıtım koşullarını etkileyebilir. |
| [Lumen Gallery](https://github.com/Heitzlni/lumen-gallery) | Fossify tabanlı on-device MobileCLIP + ONNX, OCR ve arama | GPL-3.0-or-later (repo beyanı) | **ML entegrasyon deseni referansı** | “MobileCLIP MIT” ifadesi ağırlık lisansının serbest olduğunu kanıtlamaz; Apple `LICENSE_MODELS` ayrı. |
| [Memoria](https://github.com/raslenabb12/Memoria) | Android, MobileCLIP/TFLite, görselle ve metinle fotoğraf arama; önerilen akıllı albümler, termal kontrollü indeks | Apache-2.0 (repo beyanı) | **En yakın teknik örnek;** model/encoder ve indeks akışlarını incele; kod alma kararı beklesin | Kullanıcıya ilan edilen metin dilleri EN, AR, FR, RU, ES; Türkçe kalite kanıtlanmadı. İçerdiği model dosyalarının kökeni/lisansı ayrı denetlenmeli. |
| [Lavender Photos](https://f-droid.org/en/packages/com.kaii.photos/) | Android galeri, etiket, medya taşıma/çöp kutusu, Immich entegrasyonu | GPL-3.0-only | **UX davranışı referansı** | Sistem çöp kutusu bizim Silinecekler klasörümüze eşdeğer değil. |
| [Photok](https://github.com/leonlatsch/Photok) | Kotlin şifreli özel medya kasası, kurtarma ve şifreli yedek | Apache-2.0 (açık kaynak çekirdek) | **Backup ve şifreleme UX referansı** | “Orijinalleri sil” seçeneği var; bu davranışı **kesinlikle alma**. Uygulamanın açık kaynak olmayan paket varyantları olabilir. |
| [Ente](https://github.com/ente/ente) | Şifreli bulut fotoğraf platformu; Android dahil Flutter istemciler | AGPL-3.0 repo beyanı | **Kripto ve kurtarma tasarım öğrenimi** | Mimarisi bulut/sunucu merkezli; tek cihaz native Android'e kod aktarmayı gerekçelendirmez. |
| [Immich](https://github.com/immich-app/immich) | Flutter istemci, sunucu ve AI servisli fotoğraf/video yönetimi | AGPL-3.0 | **Arama, albüm, kişi-küme UX araştırması** | Bir sunucunun yapabildiği işin offline telefonda aynı hızda çalıştığı varsayılamaz. |
| [LibrePhotos](https://github.com/LibrePhotos/librephotos) | Django+ONNX+OpenCLIP+FAISS altyapısı; Expo mobil istemci; yüz/semantik arama | MIT (repo beyanı) | **AI pipeline ve indeks mantığı için referans** | Sunucu bağımlı mimari; verilen gereksinim 8GB+ RAM tavsiyesi telefon başarım kanıtı değil. |
| CleanSweep, TIDY, GalleryMind ve benzer adlar | Ön araştırmada aday olarak geçen adlar | **Bu turda özgün depo/lisans yeterince doğrulanamadı** | **Seçim yapılmadı** | Ad benzerliğine dayanıp kod/mimari alınmaz; doğru repo URL, lisans ve Android uyumluluğu bulunmalı. |

**Kod entegrasyon kararı:** Bu denetimde **hiçbir galeri uygulamasından kaynak kodu alma onayı verilmedi**. `Apache-2.0`, `MIT`, `BSD` dahi olsalar tek tek lisans/NOTICE, katkı dosyaları, telif, bağımlılıklar, üçüncü taraf modeller ve özgün commit işaretlenmeli. GPL/AGPL kapsamı dağıtımdan önce ayrıca değerlendirilmelidir. Şimdilik bileşenlerin yalnız kavramsal davranışı araştırılır.

## 3. AI motorları — karşılaştırma

| Motor / yol | Android'de nasıl | Güçlü yan | Sınırlama | Bu proje için |
|---|---|---|---|---|
| [ONNX Runtime Android](https://onnxruntime.ai/docs/tutorials/mobile/) | CPU, XNNPACK; NNAPI seçeneği | Android/ONNX ekosistemi, CPU ile tutarlı temel deney | NNAPI operatör kapsamı ve performansı model+cihaza bağlı; CPU fallback bazen yavaşlatır | **M0 öncelikli aday A** |
| [LiteRT bağımsız](https://developers.google.com/edge/litert/android/gpu) | TFLite model + CPU/GPU delegate; APK içinde runtime | TFLite ekosistemi, mobil verimlilik, Play Services olmadan da paketlenebilir | Yeni ve eski API geçişleri; dönüşüm/doğruluk, tek cihazda GPU uyumu ölçülmeli | **M0 öncelikli aday B** |
| LiteRT Play Services | Runtime sistemde; 2026'da güncellenen CompiledModel/GPU yaklaşımı | APK boyutu azaltma imkânı | Kurulumda ve ilk kullanımda servis sürümüne bağımlılık; offline/Google'sız dağıtım hedefinde ayrı bağımlılık | **Alternatif, varsayılan seçilmedi** |
| [ExecuTorch](https://docs.pytorch.org/executorch/stable/using-executorch-android.html) | Android AAR; XNNPACK CPU, Vulkan; MediaTek NeuroPilot gibi donanım backend'leri | MediaTek NPU araştırması için özgün aday | Model export/operatör/API olgunluk ve model sürüm eşleştirmesi; daha fazla bakım yükü | **İkinci faz M0 adayı**, NPU garanti değil |
| [MediaPipe](https://github.com/google-ai-edge/mediapipe) | Android on-device ön işleme/görüş görevleri | Yüz algılama/landmark işlerinde yararlı | Yüz **tanıma ve kişiye göre kümeleme** için tek başına yeterli değil | **Yüz dedektör adayı** |
| [ML Kit bundled face detection](https://developers.google.com/ml-kit/vision/face-detection/android) | APK ile statik yüklenen yüz algılama modeli | İlk çalıştırmada indirme gerektirmez | Yüz embedding/kimlik gruplama API'si değildir; Google paket kullanım koşulları ayrıca gözden geçirilmeli | **Yüz dedektör adayı** |

**Uygulama ilkesi:** `AiRuntime`/`EmbeddingProvider` arayüzü ile model seçimi veri katmanından ayrılır. Başlangıçta tek motor aktif olur. Model değişimi embedding boyutu/versiyonu ve tokenizer sözleşmesini etkiler; eski kullanıcı etiketleri korunur, hesaplanan vektörler yeni modelle yeniden üretilir. **“Android NNAPI var = Xiaomi NPU kesin çalışır” denmez.**

## 4. Modeller ve lisans kapısı

| Model/ailesi | Doğrulanmış bilgi | Risk / karar |
|---|---|---|
| [Apple ML-MobileCLIP](https://github.com/apple-aiml-research/ml-mobileclip) | Repo `LICENSE` yazılım kodu MIT; `LICENSE_MODELS` model ve türevlerine araştırma/akademik kullanım şartı koyuyor | **Üretime hazır model değil.** Lisans açıkça uygun değilse paketleme, katalog veya otomatik indirme yok. Lumen/Memoria türevlerinin yeniden dağıtım hakları ayrıca araştırılmalı. |
| [CLIP-ViT-B-32-multilingual-v1](https://huggingface.co/sentence-transformers/clip-ViT-B-32-multilingual-v1) | Model kartında Apache-2.0 ve 50+ dil için metin/görsel ortak uzay beyanı | **Türkçe arama aday**, ancak model zinciri, Türkçenin kapsamı, Android TFLite/ONNX export ve RAM/latency **doğrulanmadı**. |
| [jina-clip-v2](https://jina.ai/models/jina-clip-v2/) | CC-BY-NC-4.0; yaklaşık 865M parametre; çok dilli | **Mobil ilk paket için önceliksiz / yeniden dağıtım ve ticari kullanım kısıtlı**; güçlü telefon kaynakları tüketebilir. |
| [InsightFace](https://github.com/deepinsight/insightface) açık modeller | Kod MIT; geliştiricinin sağladığı yüz ön-eğitimli model ağırlıkları ticari olmayan araştırma için | **Resmî pretrained ağırlıkları doğrudan seçme.** Ayrı açık lisanslı küçük mobil yüz embedding modeli ara. |
| Diğer SigLIP/CLIP/OpenCLIP ve mobil türevler | Genel model ailesi ve araştırma adayları | **Kesin kimlik, model kartı, dosya lisansı ve Türkçe başarımı olmadan seçim yok.** |

**Zorunlu `ModelManifest` alanları (tasarım):** modelId, upstreamRepo, upstreamRevision, fileSHA256, runtime, supportedAbi, tensorShape, embeddingDimension, tokenizerId + tokenizerVersion, preprocessingVersion, licenseCode, licenseWeights, licenseDatasetIfApplicable, userFacingNotice, sizeBytes, memoryBudgetCandidate, languageClaims, benchmarkStatus, redistributionApproval. Lisans alanı boşsa yükle/dağıt engellenir. USB import dahi **rastgele çalıştırılabilir kod** veya keyfi native library kabul etmez; yalnız doğrulanmış model formatları/sürüm sınırları, dosya boyutu ve checksum ile yükler.

## 5. Medya organizasyonu ve izin güvenliği — kanıt + operasyon

1. [Android MediaColumns `RELATIVE_PATH`](https://developer.android.com/reference/kotlin/android/provider/MediaStore.MediaColumns): update ile fiziksel hareketi destekler. Hedef, medya türüne uygun kök dizin altında olmalıdır; örneğin ses dosyası Pictures'a taşınamaz.
2. [Android shared media](https://developer.android.com/training/data-storage/shared/media): Başka uygulamaların oluşturduğu medya için `MediaStore.createWriteRequest` gruplu yazma izni isteyebilir. `createTrashRequest` sistem çöp kutusuna gönderir ve otomatik silinebilir; **bizim fiziksel Silinecekler klasörümüz değildir**. `createDeleteRequest` kesin yasak.
3. [Android partial photo access](https://developer.android.com/about/versions/14/changes/partial-photo-video-access): Kullanıcı sınırlı foto/video seçebilir. Eksik medya erişimini “galeri boş” sayma, izin/yeniden seçme ekranı göster.
4. [Android SAF](https://developer.android.com/training/data-storage/shared/documents-files): Kullanıcı seçtiği klasöre erişebilir, fakat bazı kök, Downloads ve Android/data/obb kısıtları vardır. SAF, T-01 fiziksel taşımasını kopyala/sil ile değiştirmez.
5. **Fiziksel `Silinecekler` hedefi açık:** `Pictures/Silinecekler/` (fotoğraf) + `Movies/Silinecekler/` (video) önerisi platform kısıtlarını aşmak için adaydır. Tek ortak fiziksel klasör **test edilmedi**. Kullanıcı onayı olmadan hedef tasarım kararı verme.
6. Dosya kimliği: `MediaStore` URI + volume + generation/version, boyut, mime, tarih, görüntü meta verisi; şüpheli durumlarda hash. Taşıma sonrası URI değişebilir; konum güncellemesi ve yeniden eşleştirme güvenli yapılır. Medya kayboldu varsayımıyla silme yok.
7. Taşıma işlem günlüğü: `PREPARED → USER_APPROVED → COMMITTED/FAILED/UNKNOWN`; onay öncesi kaynak bilgisi ve hedef planı yazılır. Provider'ın güncellemesi döndükten sonra yeniden sorgu, aynı anda iki yerde kaynak varmış gibi yorumlamama; yanlış hedef/kesişen isim/izin reddi -> dur, kullanıcıya bildir. Bilinmeyen durum `UNKNOWN` manuel inceleme, **otomatik ikinci taşıma yok**.
8. Geri alma: sadece gerçekten başarılı işlem, URI/kimlik doğrulama ve yeni açık kullanıcı onayı; hedefte ad çakışırsa üzerine yazma yok; güvenli işlem mümkün değilse “geri alma başarısız, dosya korundu”.
9. **T-01 değişmedi:** kopyala→doğrula→sil, doğrudan `File.delete`, `ContentResolver.delete`, `createTrashRequest`, `createDeleteRequest` yok.

## 6. İş zamanlaması, veri, güvenlik ve cihaz taşınabilirliği

- [Android 15 foreground-service timeout](https://developer.android.com/develop/background-work/services/fgs/timeout): `mediaProcessing`/`dataSync` için toplam altı saat/24 saat; buna dayanarak tek dev tarama görevi tasarlanmaz. WorkManager ile çok adımlı, kalıcı checkpoint ve ihtiyaç duyulursa kullanıcı başlatımlı ön plan seansı tasarla; yürütme garantisi yok.
- [ONNX Runtime mobile](https://onnxruntime.ai/docs/tutorials/mobile/): öncelik CPU baseline; GPU/NPU ancak kanıtlandıktan sonra. Tarama sırasında ekran kapatma, uygulama kapatma, pil tasarrufu ve termal yükseliş test edilir.
- [Android Room](https://developer.android.com/jetpack/androidx/releases/room): SQLite üstünde veri erişim katmanı; etiket/kişi eşlemesi ve işlem journalı transactional; embedding'ler versiyonlu türetilmiş indeks. O anki resmî sayfada 2.8.5 stable (2026-09-09) görünmektedir; **tüm araç zinciri versiyonu henüz sabit değil**.
- Önerilen kök modüller **onaylı D-05 ile aynı**: `:app` UI/widgets, `:core:contracts` P0 interface/test doubles, `:core:storage` MediaStore/Room/backup/move, `:feature:ai` embedding/detection/adapters. Tekil arayüzlerin `contracts` içinde olması tek başına API yetki sınırı **değildir**; gerçek IO yetkisi verilmemeli. `:feature:ai` içinden media update/delete/SAF move erişimi yasak; AI yalnız `Uri` veya stream için okuma yetkisi alır.
- Şifreli metadata yedeği: bütünlük/authenticated encryption, Keystore + kullanıcı kurtarma parolası yoluyla bağımsız açılabilir üst anahtar, Android kaldır-yeniden kur döngüsünde ayrı recovery protokolü. Parolanın saklanmadığı ve key kaybı testleri zorunlu; yedek fotoğraf/video içeriği içermez. Test edilmeden “kurtarılabilir” denmez.
- P0 özel veri: kullanıcı fotoğrafı, yüz crop'ları/embedding, dosya yolları, indeks, anahtarlar, yedekler, diagnostiğe otomatik eklenmez; CI sadece sentetik veri. Ağ izni ihtiyaç ve kullanıcı onayı ilkesi, varsayılan bağlantısız AI.
- Portabilite: OEM izin ekranları, dosya provider kısıtları, decode/HEIC/Motion Photos, GPU/NNAPI/NPU davranışı, pil yönetimi farklıdır. Xiaomi 14T tek telefon kanıtı, diğer telefon garantisi değildir.

## 7. Yapay zekâ işlevlerinin kapsam uyumu

| İşlev | İlk sürüm | Yaklaşım | Önemli ayrım |
|---|---|---|---|
| F-02 benzer fotoğraf | Evet | Embedding komşuluğu + opsiyonel perceptual hash ile alt-kümeler; kullanıcı review | pHash tek başına semantik benzerliği vermez. Bayt düzeyinde F-01 kopya tespiti ertelenmiştir. |
| F-03 hazır kategoriler | Evet | Lisanslı image/text embedding, etiket/tanım prototipleri, sınıf ayrımı | Çoklu nesne var; “AI kesin doğru” beyanı yok. |
| F-04 örnekle kişisel kategori | Evet | Pozitif örnek prototip/centroid, negatif örneklerle margin, threshold, geri bildirim | “Model ağırlıklarının yeniden eğitilmesi” şart değil; kullanıcı düzeltmesi kalıcıdır. |
| F-05 yüz gruplama | Evet | Offline face detector + **ayrı** uygun lisanslı face embedding + ihtiyatlı clustering ve manuel split/merge | ML Kit face detection kişi kimliği tanıma değildir. Yanlış kişi birleştirmesi hassas hata. |
| F-12 Türkçe arama | Evet | Çok dilli görsel-metin aynı ortak uzayı; kalite kötü ise lisanslı yerel çeviri adaptörü **yalnız aday** | Memoria'nın pazarladığı beş dil arasında Türkçe yok; hiçbir model şu an başarıyla ölçülmedi. |
| F-07 video AI keyframe | Hayır, ertelendi | [Android `MediaMetadataRetriever`](https://developer.android.com/reference/android/media/MediaMetadataRetriever) ile ileride seçilen zamanlarda ölçeklenmiş kare | İlk sürümde video envater/klasör/grup/taşıma **var**; videoların AI semantik indekslenmesi yok. |
| F-06 OCR | Hayır, ertelendi | İleride bundled ML Kit text recognition vs alternatif | İlk sürüme yanlışlıkla eklenmeyecek. |

**Gelecekte video keyframe teknik taslağı (F-07 ertelendi):** kısa videodan 1–2, uzun videodan zamana bölünmüş 3–6 kare aday; saniye başına yoğun decode yapma; çoklu frame embedding aggregate ve temsilî kareyi kullanıcıya açıkça göster. 2.200 video için güç/memory/işlem maliyeti ölçülmeden kabul kriteri kesinleşmez.

## 8. M0 deney protokolü — başlangıç sırası ve çıkış kapıları

| Deney ID | Test | Veri / koşul | Kanıt / kabul kapısı |
|---|---|---|---|
| M0-01 | Medya yetki matrisi | Sentetik JPEG/HEIC/PNG/MP4; farklı kaynak uygulamalar/klasörler; erişim tam/kısmi/reddedildi | Erişim yokken veri yokluğu değil “izin sınırlı”; değişiklik onay isteminde ret sonrası hiç dosya taşıma yok |
| M0-02 | Doğrudan taşıma | Sentetik foto+video, dosya adı çakışması, uygunsuz hedef path, yeniden başlatma, izin reddi | Sadece onaylı `RELATIVE_PATH` update; başarılıysa tek beklenen fiziksel hedef; başarısızsa özgün mevcut, değişiklik journalda; otomatik silme sıfır |
| M0-03 | Kesinti/işlem journal | `PREPARED`, onay, provider update sırasında süreci öldür, yeniden çalıştır | `UNKNOWN` güvenli inceleme; sessiz çift taşıma/üzerine yazma/silme yok |
| M0-04 | Backup/restore | Şifreli metadata, yanlış parola, kesik yedek, uygulama kaldır-yeniden kur | Önceki sağlam yedek korunur; orijinal media değişmez; yalnız şifre/parola ile doğrulanmış restore |
| M0-05 | AI runtime benchmark | Aynı sentetik+izinli küçük veri: CPU ONNX/XNNPACK vs bundled LiteRT; model/tokenizer girişleri eşit veya açıkça farklı | median/p95 ms/resim, RSS/peak RAM, uygulama paket ek boyutu, sıcaklık/pil, çökme, model boyutu ve kaliteyle karşılaştırma raporu; cihazda ölçülmemiş “hızlı” iddiası yok |
| M0-06 | Türkçe retrieval | Kullanıcının izin verdiği/üretilmiş 50+ Türkçe sorgu; özellikle tahta/defter/ders ve olumsuzlar | Recall@k, MRR/nDCG, false positive, kullanıcı “uygun/uygunsuz” değerlendirme; eşikler ilk ölçümle ve kullanıcı onayıyla belirlenir |
| M0-07 | Yüz doğruluğu | Sentetik/izinli ve yüz kişisel mahremiyeti gözetilen set | Yanlış kişi birleşmesi, split/merge düzeltme, indeks temizleme, varsayılan ihtiyatlı threshold |
| M0-08 | Kaynak/arka plan koruması | Telefon ısınmış/pil azalmış/ekran kapalı/Xiaomi pil kısıtlı/cihaz yeniden başlatılmış | Sınırlama öncesi checkpoint, güvenli duraklama, tekrar başlama; orijinal dosyaya yazma yok |
| M0-09 | Ölçek | Önce sentetik, sonra küçük gerçek test, sonra 12k arşiv **yalnız salt okunur** | Süre/termal/memory/aşama başı ölçüm; işlem performansı henüz bilinmiyor |
| M0-10 | Worker/CI kalite kapısı | Sentetik dosya, kırılan bir P0 testini kasıtlı koştur | Test başarısızlığı PR'ı durdurur; özel veri CI'ya çıkmaz; değişiklik kaydı ve handoff zorunlu |

Bunlar **önerilen kabul yöntemleri**; cihaz üzerinde ölçüm yapılmadan sayısal başarı hedefleri rastgele sabitlenmez.

## 9. Risk defteri

| Risk | Şiddet | Koruma / sahibi | Karar |
|---|---|---|---|
| M-01: MobileCLIP model ağırlıkları yanlışlıkla MIT sayılır | P0 lisans | Model manifest, kod/weights ayrımı, insan lisans kontrolü | **Ağırlıkları varsayılan dağıtma: YASAK** |
| M-02: InsightFace açık modeller ürün içine alınır | P0 lisans | LICENSE/MODEL.LICENSE kontrolü | **Doğrudan ekleme: YASAK** |
| M-03: tek `Silinecekler` path her medya türünde çalışmaz | P0 veri | Foto/video ayrı fiziksel hedef adayları, M0-02 | **AÇIK / user UX onayı gerek** |
| M-04: OEM MEDIASTORE update kabul etmez veya yanlış hareket | P0 veri | Journal, doğrulama, fail-closed | **Gerçek cihaz test kapısı** |
| M-05: `createTrashRequest` yanlışlıkla çağrılır | P0 veri | Statik API yasak listesi, unit/instrumented tests | **YASAK** |
| M-06: AI kategorisi yanlış pozitif seçer | P1 UX/veri | Varsayılan işaret önerileri, büyük önizleme, açık kullanıcı onayı | **F-13 ile korunur** |
| M-07: iki runtime ve çok sayıda model bellek tüketir | P1 kaynak | Tek aktif motor, model unload, sınırlar ve benchmark | **Test kapısı** |
| M-08: Türkçe arama zayıf veya model ağır | P1 ürün | Lisanslı çok dilli model testi, Türkçe ground-truth | **AÇIK** |
| M-09: yüzler yanlış eşleşir ve kişisel veri sızar | P0 mahremiyet | Offline embedding, kullanıcı split/merge, hassas log yok | **Test kapısı** |
| M-10: Ajan AGENTS.md dışına çıkar / lisans ihlali | P0 süreç | Worker registry, worklog, ADR, review, CI gates | **Zorunlu** |
| M-11: Yedek silme/kurtarma başarısız | P0 veri | Sağlam backup retention, uninstall/reinstall test | **Test kapısı** |
| M-12: Android 15 FGS süresi ve HyperOS throttling | P1 süre/kararlılık | Checkpoint, küçük batch, duraklat | **Test kapısı** |

## 10. Codex/worker için önerilen öncelikli görevler (henüz yürütülmeyecek)

| ID | Çıktı | Kabul şartı | Öncelik |
|---|---|---|---|
| PL-01 | Repo ve model kaynak envanteri + SHA/license kilidi | Her `selected` bağımlılık için kod/model lisansı ve URL kaydı | P0 |
| PL-02 | Model uyumluluk matrisi ve Turkçe test datası sözleşmesi | En az iki teknik alternatif, model/weights izinleri kontrol edilmiş | P0 |
| PL-03 | Android media movement threat model + test senaryoları | `RELATIVE_PATH` hedefleri foto+video; tam ret/kesinti/sıra testi; yasak API listesi | P0 |
| PL-04 | UX state machine ekran spesifikasyonu | Galeri, tarama, öneri, seçimi kaldır, önizleme, taşıma onayı, duraklatma, backup restore, widget | P0 |
| PL-05 | Room şema ve migration sözleşmeleri | User labels as source-of-truth, AI vectors versioned cache, journal transitions | P0 |
| PL-06 | G1 toolchain exact versions | Gradle/Kotlin/AGP/JDK/Compose/SDK uyumlu ve örnek projede **gerçekten** derlenmiş | P0 |
| PL-07 | G0 AGENTS.md / ADR / handoff ve CI tehdit modeli | Sağlayıcı bağımsız worker kimliği; her değişim worklog, test kanıtı | P0 |
| M0-01… | Cihaz deneylerini yürütme | Ölçümler/screenshot/log özel veri içermiyor, açık kullanıcı kontrolü | Geliştirme fazı |

Önerilen ADR'ler: `ADR-MEDIA-MOVE-RELATIVE-PATH`, `ADR-AI-RUNTIME-PORT`, `ADR-MODEL-LICENSE-GATE`, `ADR-USER-TEACHABLE-CLASSIFICATION`, `ADR-FACE-GROUPING-PRIVACY`, `ADR-EMBEDDING-VERSIONING`, `ADR-BACKUP-RECOVERY`, `ADR-WORKER-AUDIT-TRAIL`.

## 11. Açık tasarım soruları

1. **Fiziksel Silinecekler**: Android'in üst-klasör kısıtı nedeniyle `Pictures/Silinecekler` + `Movies/Silinecekler` ve UI'de tek albüm kabul edilir mi? Yoksa tek fiziksel klasör şartı ağır basar mı? M0 birinci seçeneğin mümkünlüğünü kanıtlayacak.
2. Türkçe semantik aramanın minimum kabul kalitesi ve hazırlayacağımız yerel değerlendirme setinin yapısı.
3. G0/M0'da uygulama geliştirilecek mi yoksa sadece Codex'e hazırlık mı? Mevcut kullanıcı yönlendirmesine göre **bu sohbet yalnız planlama ve teslim**.
4. Kaynak lisansı: uygulamanın nihai OSS lisansı henüz **onaylanmadı**; sırf bu nedenle GPL/AGPL kod aktarımı yapılmayacak.
5. Tam dış kaynak raporu hâlâ belgeye dahil değil; bu bağımsız denetim o raporla eşlenebilir.

## 12. Birincil kaynaklar (31.10.2026 erişim denetimi)

- https://github.com/deckerst/aves ; https://f-droid.org/en/packages/deckers.thibault.aves.libre/
- https://github.com/FossifyOrg/Gallery ; https://f-droid.org/en/packages/org.fossify.gallery/
- https://github.com/Heitzlni/lumen-gallery
- https://github.com/raslenabb12/Memoria
- https://f-droid.org/en/packages/com.kaii.photos/
- https://github.com/leonlatsch/Photok ; https://photok.app/faq/
- https://github.com/ente/ente ; https://github.com/immich-app/immich
- https://github.com/LibrePhotos/librephotos
- https://github.com/apple-aiml-research/ml-mobileclip/blob/main/LICENSE ; https://github.com/apple-aiml-research/ml-mobileclip/blob/main/LICENSE_MODELS ; https://github.com/apple-aiml-research/ml-mobileclip/blob/main/LICENSE_DATA
- https://huggingface.co/sentence-transformers/clip-ViT-B-32-multilingual-v1
- https://jina.ai/models/jina-clip-v2/
- https://github.com/deepinsight/insightface ; https://github.com/deepinsight/insightface/blob/master/model_zoo/README.md
- https://onnxruntime.ai/docs/tutorials/mobile/ ; https://onnxruntime.ai/docs/execution-providers/Xnnpack-ExecutionProvider.html ; https://onnxruntime.ai/docs/execution-providers/NNAPI-ExecutionProvider.html
- https://developers.google.com/edge/litert/android/gpu ; https://developers.googleblog.com/smaller-apps-and-faster-gpu-inference-with-litert-in-google-play-services/
- https://docs.pytorch.org/executorch/stable/using-executorch-android.html ; https://github.com/pytorch/executorch
- https://github.com/google-ai-edge/mediapipe ; https://developers.google.com/ml-kit/vision/face-detection/android
- https://developer.android.com/reference/kotlin/android/provider/MediaStore.MediaColumns
- https://developer.android.com/training/data-storage/shared/media ; https://developer.android.com/about/versions/14/changes/partial-photo-video-access
- https://developer.android.com/training/data-storage/shared/documents-files
- https://developer.android.com/develop/background-work/services/fgs/timeout
- https://developer.android.com/jetpack/androidx/releases/room
- https://developer.android.com/reference/android/media/MediaMetadataRetriever

**Değişiklik kaydı:** 2026-10-31 · `worker_id: planning-research-assistant`, `role: research-reviewer`, `status: draft-for-user-review`. Güvenlik/ürün kararlarına dokunulmadı. Kaynak doğrulaması ve açık riskler belgelendi. Commit SHA: yok (henüz proje Git deposu oluşturulmadı).
