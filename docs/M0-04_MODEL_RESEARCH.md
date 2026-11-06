# M0-04 — Yerel çok kipli embedding aday ve güvenlik kaydı

**Tarih:** 2026-11-02
**Worker:** `codex-root-m0-04-20261102`
**Durum (2026-11-03):** M0-04 uygulama/prototip geliştirmesi kullanıcı kabulüyle `CLOSED (USER-VERIFIED PASS)`. EmbeddingGemma 2 hâlâ ölçümden geçmiş yerel prototip adayıdır; nihai ürün/dağıtım kararı ve `AI-LANG-01` insan kararı açık. Gerçek fotoğraf arşivi kalitesi, Xiaomi 14T performansı ve API 35 instrumentation yürütmesi doğrulanmış değildir.

## Kısa karar özeti

1. **Yerel prototip adayı:** Google `EmbeddingGemma 2 text+vision 440M`, resmî LiteRT-LM paketi. Tek paylaşılan görüntü/metin uzayı, 100+ dil ve 128/256/512/768 MRL boyutları sunuyor. Lisans Apache-2.0. Sabit Türkçe sentetik gold set ve API 35 CPU ölçümü kapıyı geçtiği için yalnız yerel Picadoosh prototipine bağlandı; gerçek fotoğraf/Xiaomi/ARM64 ve dağıtım onayı olmadan nihai seçim sayılmaz.
2. **Karşılaştırma adayı:** `clip-ViT-B-32-multilingual-v1` metin kodlayıcısı. Türkçe eğitim dilleri arasında, fakat eşleşen `clip-ViT-B-32` görüntü ağırlıklarının depo kartında açık lisans alanı yok ve doğrulanmış Android paketi bulunmuyor. Bu nedenle ürün entegrasyonu **BLOCKED**, masaüstü kalite karşılaştırması ise lisans sınırı değiştirilmeden araştırma olarak kalır.
3. **İkincil aday:** `google/siglip2-base-patch16-224`. Apache-2.0 ve çok dilli; ancak yaklaşık 1.5 GB ağırlık ile doğrulanmış Picadoosh Android paketi yok. İlk cihaz entegrasyonu için seçilmedi.
4. **Kullanılmayacak hazır katman:** MediaPipe Tasks Retrieval 1.2.0 Apache-2.0 olsa da resmî Tasks gizlilik bildiriminde performans ve kullanım ölçümlerinin Google'a gönderildiği belirtiliyor. Picadoosh'un ağ/telemetri P0 sınırı nedeniyle **BLOCKED**. Doğrudan LiteRT-LM ayrıca AAR/manifest/statik ağ yüzeyi incelemesinden geçmeden `ALLOWED` sayılmaz.

## Sabitlenen upstream kimlikleri

| Bileşen | Revision / sürüm | Beklenen artefakt | Beklenen SHA-256 | Durum |
|---|---|---|---|---|
| EmbeddingGemma 2 kaynak checkpoint | `google/embeddinggemma-2@f9972ac22e696a105c482202646979e33e4b5a1e` | `model.safetensors`, 1,488,915,288 B | `197a32965d4b1105faf060417baa899e193fb73cd401f42ec9295234d5553d79` | Provenans kayıtlı; Android'e konmayacak |
| EmbeddingGemma 2 LiteRT text+vision | `litert-community/...@e301f74d5551b0c2641bd5cb4652a76239d5c5f8` | `embeddinggemma-2-text-vision-440m.litertlm`, 387,710,976 B | `92dcbea108899e5d6e30d919b0744f90d9967e80c67a4ab5503ac16d54f62eb0` | Ignored dosyada boyut+SHA-256 ve API 35 CPU inference `PASS`; APK'ya/Git'e gömülü değil |
| LiteRT-LM Android | Google Maven `0.18.1` | `litertlm-android-0.18.1.aar`, 20,905,360 B | `05c6bdc8acda834efcca12c0ad5d06d2cd8c83e60770f056d8d222f699f3012b` | AAR hash/binary statik denetimi ve API 35 ürün runtime load `PASS`; ARM64 gerçek cihaz `NOT RUN` |
| Multilingual CLIP text | `58edf8cada9e398793dca955574a48cbb7f18be2` | `model.safetensors`, 538,947,416 B | `7b968c...` upstream LFS özeti | Eş görüntü modeli lisansı nedeniyle ürün için `BLOCKED` |
| CLIP ViT-B/32 image | `327ab6726d33c0e22f920c83f2ff9e4bd38ca37f` | `model.safetensors`, 605,157,884 B | `99d28a...` upstream LFS özeti | Ağırlık lisansı `UNVERIFIED` |
| SigLIP2 base 224 | `75de2d55ec2d0b4efc50b3e9ad70dba96a7b2fa2` | `model.safetensors`, 1,500,800,904 B | `612923...` upstream LFS özeti | Android paketi `NOT VERIFIED` |

Kısaltılmış CLIP/SigLIP hashleri model dosyası indirilmeden güvenlik kapısı olarak kullanılmaz. Yalnız tam 64 karakterlik, indirilmiş dosyada yeniden hesaplanmış hash kabul edilir.

## Araç zinciri ve açık uyumsuzluk

- LiteRT-LM `0.18.0` EmbeddingGemma 2 desteğini getirdi; `0.18.1` kaynak derlemedeki EG2 ABI sorununu düzeltti.
- Resmî Kotlin kılavuzu `0.17.0–0.18.1` paketlerinin Kotlin metadata `2.4.0` taşıdığını ve Kotlin tüketici için `2.3+` önerdiğini söylüyor. Proje Kotlin/Compose compiler `2.2.10` kaldı. Runtime, `enableKotlin=false` olan Java `:feature:ai-runtime` derleme sınırından tüketilir; app debug/release ve gerçek API 35 ürün instrumentation derlemesi/çalışması `PASS`. Bu sınır runtime dependency çözümlemesini yalıtmaz: app grafiği Kotlin stdlib/reflect `2.4.0` ve coroutines `1.11.0` kullanır. Uzun dönem uyumluluk riski kayıtlıdır; Kotlin API'sine doğrudan geçiş ayrı araç zinciri incelemesi ister.
- Model çalışma zamanı modele yalnız yerel dosya yoluyla erişecek. Üretim manifestine `INTERNET` eklenmeyecek; model indirme bu M0 geliştirme oturumuna özgü doğrulanmış kaynak adımıdır.
- CPU ilk baseline'dır. GPU/NPU optimizasyonu kalite, ABI, bellek ve cihaz taşınabilirliği ölçülmeden varsayılmaz.

### LiteRT-LM kaynak ve binary yüzeyi denetimi

`v0.18.1` etiketindeki kaynak ağacı resmî GitHub API'si üzerinden özyinelemeli incelendi (1.832 kayıt, sonuç kesilmedi). Ağ/HTTP/analytics/telemetry gönderen bir çalışma zamanı yolu bulunmadı. Eşleşen `litert_lm_metrics.proto` ile `metrics_util.cc/.h` yalnız yerel benchmark süre, token ve tepe bellek değerlerini yapılandırır/serileştirir; bir gönderim istemcisi içermez. Kotlin hedefinin görünen üçüncü taraf bağımlılıkları reflection, Gson ve coroutines ile sınırlıdır.

İndirilen Google Maven AAR'ı ayrıca incelendi: boyut ve SHA-256 yukarıdaki sabitlerle eşleşti; manifest yalnız paket/minSdk bilgisi taşıyor ve izin istemiyor; `arm64-v8a` ile `x86_64` `liblitertlm_jni.so` içeriyor. Her iki native kitaplıkta `socket`, `connect`, `getaddrinfo`, `send`, `recv`, curl/HTTP/SSL/TLS gibi ağ importları bulunmadı. Bağlı dinamik kitaplıklar Android/GLES/EGL/log/dl/m/libc ile sınırlı. Dizelerde görülen statik dokümantasyon/bug URL'leri ağ kodu kanıtı değildir. **Kaynak + statik binary ağ/telemetri yüzeyi PASS**; API 35 load/inference de `PASS`. Ürün manifestinde `INTERNET` yoktur. Ayrı paket/ağ-trafik yakalama deneyi yapılmadığı için “hiç paket çıkmadı” düzeyinde dinamik ağ testi `NOT RUN` kalır.

AAR'ın POM'u Gson `2.14.0`, Kotlin reflect `2.4.0` ve kotlinx-coroutines-android `1.11.0` doğrudan bağımlılıklarını bildirir. Kalite kapısı geçtikten sonra bunlar Java `:feature:ai-runtime` üzerinden ürün prototipi release grafiğine girdi; exact jar hashleri dependency register'da kayıtlıdır. Ayrı `:test-tools:ai-benchmark` üretim app grafiğinde değildir. Ürün ve benchmark manifestlerinde `INTERNET` yoktur; release APK x86_64 ve arm64 runtime kitaplıklarını içerir fakat model ağırlığını, benchmark corpus'unu veya fixture uygulamasını içermez. Apache-2.0 notice/lisans paketleme işi gerçek dağıtım öncesi zorunlu kapıdır; mevcut APK yalnız kişisel yerel prototiptir.

### Ölçüm öncesi karar kapısı

İlk Android koşusu ürün seçimi değil, kontrollü aday ölçümüdür. Aynı 36 sahne ve 60 gold sorguda Türkçe toplam için geçici yeterlilik kapısı `Recall@5 >= 0,70` ve `Recall@10 >= 0,85`; her ana sorgu grubunda `Recall@5 >= 0,50`; tüm vektörler finite, doğru boyutlu ve yeniden normalize edilmiş olmalıdır. Recall@1, MRR, nDCG@10, yükleme/gecikme ve PSS ayrıca ham değerleriyle raporlanır. Bu eşikler sentetik setin gerçek fotoğraf dağılımını temsil ettiği iddiası değildir; kapı geçilse bile otomatik kişisel medya indeksleme yetkisi vermez. Kapı geçilmezse galeri arama UI'si ve kalıcı ürün runtime'ı eklenmez.

Resmî metin biçimi kaynakları birbiriyle tam tutarlı değildir: LiteRT-LM kılavuzu arama sorgusu için `task: search query | text: `, model kartı `task: search result | query: ` önerirken resmî multimodal çapraz-arama örneği ham metin kullanır. Bu belirsizliği gizlemek yerine cihaz benchmark'ı üç biçimi de aynı sabit corpus üzerinde ölçer. Seçim kuralı koşudan önce `TR Recall@5`, sonra `Recall@10`, `MRR`, `nDCG@10` ve sabit kimlik sırası olarak kilitlenmiştir. İngilizce kol, insan tarafından yazılmış aynı gold sorguların kontrolüdür; gerçek bir çevrimdışı TR→EN çeviri hattı değildir ve öyle raporlanmaz.

### Android benchmark izolasyonu

`test-tools:ai-benchmark`, ayrı `testOnly` application ID ile ve AGP 9.5'in modül düzeyi `enableKotlin = false` kapısıyla hazırlandı. Bu modül üretim `:app` dependency grafiğinde değildir ve izni yoktur; mevcut Kotlin/Compose compiler `2.2.10` sürümünü değiştirmez. Aday önce Java instrumentation kodundan ölçüldü; kapıyı geçince aynı Java API sınırı ürün runtime modülünde kullanıldı. Model için kabul edilen tek benchmark konumu benchmark uygulamasının app-private external `models/` dizini, tek dosya adı, tam boyut ve tam SHA-256'dır. İndirme veya dosya oluşturma davranışı modülde bulunmaz.

İzolasyon APK ve test APK'sı exact ignored AAR ile çevrimdışı derlendi. Üretim Kotlin/Compose sürümü değişmeden benchmark grafiğinde Kotlin stdlib/reflect `2.4.0` çözüldü. Pixel 8/API35 x86_64 emülatörde APK'lar kaldırma/data-clear olmadan kuruldu; model yalnız benchmark app-private external dizinine aktarıldı ve cihaz üzerinde exact boyut/hash doğrulandı. İzolasyon testi model öncesi ve sonrası `PASS`; benchmark `1/1 PASS`.

### Pixel 8/API 35 gerçek CPU benchmark sonucu

| Ölçüm | Sonuç |
|---|---:|
| Corpus | 36 özgün sentetik sahne, 60 Türkçe + 60 İngilizce kontrol sorgusu |
| Seçilen sorgu biçimi | `task: search result \| query: ` (önceden sabitlenen seçim politikası) |
| Türkçe Recall@1 / @5 / @10 | `0,8222 / 0,9833 / 0,9833` |
| Türkçe MRR / nDCG@10 | `0,9037 / 0,9218` |
| En düşük Türkçe kategori Recall@5 | ekli/çekimli ifadeler `0,9565`; diğer gruplar `1,0` |
| İngilizce kontrol Recall@1 / @5 / @10 | `0,8889 / 0,9833 / 0,9833` |
| Model yükleme | `6.529 ms` |
| Görüntü embedding (36) | ort. `1.396 ms`, medyan `1.294 ms`, p95 `2.224 ms` |
| Seçilen Türkçe sorgu (60) | ort. `164 ms`, medyan `144 ms`, p95 `330 ms` |
| PSS | başlangıç `34.416 KB`, yükleme sonrası `285.808 KB`, 36 görüntü sonrası `667.163 KB` |

Geçici Türkçe toplam ve kategori kapıları geçti. Sonuç yalnız `sdk_gphone64_x86_64` API 35 emülatörü ve sentetik çizim corpus'u içindir. ARM64, Xiaomi 14T, gerçek fotoğraf dağılımı, GPU/NPU, uzun süreli ısı/pil ve 100–500 gerçek inference `NOT RUN`. İngilizce kol elle yazılmış kontrol metnidir; TR→EN çeviri hattı değildir. GPU/NPU ölçümü, güvenilir CPU yolu kapıyı geçtiği ve ek native/delegate riski gerektireceği için bu prototipte yapılmadı.

Kullanıcı Galeri smoke'unda mor sentetik fixture `mor renkli görsel` sorgusunda ilk sıraya geldi; ancak ürün ilk sürümde indekslenen beş fotoğrafın tamamını gösterdiği için kullanıcı genel sonuçları alakasız buldu. Bu, ranking kapısının sonuç filtreleme/no-match kapısını kanıtlamadığını ortaya çıkardı. Aynı sentetik corpus üzerinde sonradan eklenen skor tanısı, F1-optimum sabit cosine eşiğinde yalnız `precision=0,6667`, `recall=0,6563`, `F1=0,6614` ve `19/60` boş sorgu verdi; pozitif minimum `0,6222` iken negatif maksimum `0,7418` olduğundan sınıflar temiz ayrışmıyor. Bu nedenle sentetiğe aşırı uyumlu sabit eşik ürüne konmadı. Tepe-relative politikalarda yalnız top-1 `precision=0,85`, `recall=0,80`, `F1=0,82`; `top-0,01` ek sonuç politikası `precision=0,74`, `recall=0,84`, `F1=0,79` verdi. `AI-SEARCH-QUALITY-01` kapsamında kullanıcı top-1'in yetersiz olduğunu bildirdiği için skor artık sunum katmanına korunarak taşınır ve varsayılan görünüm bu önceden ölçülmüş dar `top-0,01` bandını, en çok 10 adayla kullanır. En fazla 20 sıralı aday ayrı kullanıcı eylemiyle açılır; UI bunları “kesin eşleşme” olarak sunmaz. Bu recall/precision tercihi yalnız aynı sentetik corpus kanıtıdır ve gerçek fotoğraf kalite doğrulaması yerine geçmez.

### Ürün prototipi bağlantısı

- Java-only `:feature:ai-runtime`, exact doğrulanmış model dosyasını CPU'da açar ve yalnız 256-boyutlu finite/L2 vektör döndürür; API'sinde `Context`, `ContentResolver`, MediaStore, ağ veya mutation yetkisi yoktur.
- Model yalnız Picadoosh app-private external `models/` dizininde exact ad/boyut/SHA ile kabul edilir. Model ve benchmark JSON'u Git-ignore'dır; release APK'ya gömülmez.
- `:feature:ai` indeks dosyası model/revision/runtime/tokenizer/preprocess/dimension/normalization kimliğine bağlı, checksum'lı ve atomik replace ile fail-closed'dur. 500 öğelik deterministik indeks ölçek testi `PASS`; gerçek inference 36 sentetik görüntüyle ölçüldü.
- Galeri mevcut manuel tarama davranışını korur. Model doğrulama, fotoğraf indeksleme, duraklat/devam/iptal ve Türkçe arama yalnız ayrı kullanıcı eylemleriyle başlar. Video indekslenmez; izin/katalog değişiminde aktif iş ve sonuçlar geçersizleşir; stale URI/revizyon/size sonuçları gösterilmez; otomatik retry yoktur. Bounded 500 öğelik katalog tam medya envanteri sayılmaz ve pencere dışındaki kalıcı indeks kayıtlarını silmez; arama güncel katalog kimliklerini cosine limitinden önce non-destructive filtreler. Arama cosine sırasını ve puanı korur; varsayılan görünüm tepe skora `0,01` yakın en çok 10 adayı, kullanıcı açarsa sırası bozulmamış en çok 20 adayı gösterir. Bu sonuçlar kesin sınıflandırma olarak sunulmaz.
- Ürün adaptörü API 35'te model load + bellek içi sentetik JPEG + Türkçe metin için `1/1 PASS`. Galeri UI üzerinden model doğrulama/indeks/arama kullanıcı smoke'u henüz `NOT RUN`.

## Benchmark veri sınırı

`M0-04_BENCHMARK_SCENES.tsv` ve `M0-04_BENCHMARK_QUERIES.tsv`, Picadoosh için sıfırdan tanımlanmış sentetik test setidir. Üretilen raster görseller yalnız benchmark app-cache içinde oluşturulup test sonunda silinir; release APK'ya ve Git'e görüntü olarak eklenmez. Bu çizim seti kişisel veri içermez fakat gerçek fotoğraf dağılımını temsil etmez; cihaz üzerinde nihai ürün kalitesi iddiası için tek başına yeterli değildir.

`AI_SEARCH_QUALITY_PROBES.tsv`, aynı 36 sentetik sahne üzerinde `bina`, `kedi`, `araba`, `deniz`, `orman` kısa Türkçe sorguları için ayrı tanısal gold kümedir. Probe testi gerçek EmbeddingGemma cosine sırasını ve ilk 10 tanısını app-private rapora yazar; MediaStore veya kullanıcı medyası kullanmaz. Test APK derlemesi bu kaydın kapsamındadır; gerçek API 35 yürütmesi ayrıca kanıtlanmadıkça `NOT RUN` kalır.

## AI-SEARCH-QUALITY-01 kullanıcı saha gözlemleri ve erteleme — 2026-11-07

- Pixel 8/API35'te `orman`, `kano`, `kitap`, `siyah beyaz` uygun sonuçlar; `araba` ve `bina` bazı doğru sonuçlar üretti. `kedi` ve `köpek` yanlış sonuçlar verdi. Bazı sorgularda yalnız 1–2 güçlü aday, aynı medyanın dosya kopyalarından tekrar ve genişletilmiş sonuçlarda alakasız aday gözlendi. `114` indeks kaydı ile güncel katalog eşleşmeleri arasındaki farkın nedeni kanıtlanmadı.
- Bunlar kullanıcı tarafından gözlenen gerçek arşiv davranışlarıdır; arşiv-geneli başarı oranı veya model kalite kabulü değildir. Exact beş-sorgu API35 instrumentation probe'u hâlâ `NOT RUN`.
- v0.1 temel özellikleri önceliklidir. Mevcut model korunur; alternatif model karşılaştırması, similarity/eşik optimizasyonu, duplikasyon gruplama ve relevance iyileştirmeleri sonraki kalite aşamasına ertelenir. M0-05 lisans/mahremiyet/güvenlik kapıları değişmez.

## M0-04 uygulama/prototip kapanış kaydı — 2026-11-03

- **Kapanış kapsamı:** Yerel çok kipli runtime benchmark prototipi ve Galeri'deki AI arama deneyimi uygulama düzeyinde tamamlandı. Kullanıcı son sürümde arama sonuçlarının görünmesini, fotoğrafın açılmasını ve Galeri'ye dönülmesini `USER-VERIFIED PASS` olarak bildirdi. Bu kabul arşiv genelindeki alaka/başarı oranını ölçmez.
- **Test araçlarının ayrımı:** M0-02 sentetik taşıma deney ekranı normal Galeri'den kaldırıldı. Deney controller/screen ayrı debug source set ve launcher etkinliğindedir. Debug/release build ve release manifest/sınıf dışlama kontrolü önceki iş kaydında `PASS`; release paketinde bu etkinlik/sınıf/helper package query bulunmaz.
- **Açık release kapıları:** Gerçek fotoğraf arşivi kalite değerlendirmesi `NOT VERIFIED`; Xiaomi 14T/ARM64 hız, bellek ve termal davranışı `NOT RUN`; bu sonuç-rendering düzeltmesine ait exact-fixture API 35 instrumentation yürütmesi `NOT RUN`; dinamik ağ-trafiği ve uzun süreli ısı/pil doğrulaması `NOT RUN`; Apache notice/lisans paketlemesi tamamlanmadığı için dağıtım `BLOCKED`.
- **Kararlar:** 39 onaylı seçenek ve P0 sınırları değişmedi. `AI-LANG-01` A/B/C seçilmeden açık kalır; sentetik benchmark metrikleri gerçek arşiv başarısı veya nihai model seçimi sayılmaz.
- **Kapsam ayrımı:** Bu kapanış `CODEX_TASK_DAG_v2_6.md` ve bu kayıttaki yerel AI arama M0-04 prototipine özeldir. `PROJECT_PLAN.md` §22.3'te tarihsel olarak M0-04 diye etiketlenen metadata yedek/kurtarma P0 gereksinimi bu kapanışla karşılanmış, değiştirilmiş veya kaldırılmış sayılmaz.
- **Kayıt:** Kullanıcı kabulü ve uygulama kapsamındaki kapanış `docs/AGENT_WORKLOG.md` ile `docs/AGENT_HANDOFF.md` içindedir. Bu kayıt M0-04 prototipini kapatır; release/dağıtım uygunluğu ilan etmez.

## Resmî kaynaklar

- https://ai.google.dev/gemma/docs/embeddinggemma/model_card_2
- https://huggingface.co/litert-community/embeddinggemma-2-text-vision-440m-litert-lm
- https://github.com/google-ai-edge/LiteRT-LM/releases/tag/v0.18.1
- https://github.com/google-ai-edge/LiteRT-LM/blob/main/docs/api/kotlin/getting_started.md
- https://developers.google.com/edge/litert-lm/embedding_models
- https://huggingface.co/google/embeddinggemma-2/blob/c3f2237ce16fe33d1bb9dab8692c29c79865bdeb/embedding_gemma2_documentation.md
- https://huggingface.co/sentence-transformers/clip-ViT-B-32-multilingual-v1
- https://huggingface.co/sentence-transformers/clip-ViT-B-32
- https://huggingface.co/google/siglip2-base-patch16-224
- https://developers.google.com/edge/mediapipe/solutions/tasks
