# M0-04 — Yerel çok kipli embedding aday ve güvenlik kaydı

**Tarih:** 2026-11-02
**Worker:** `codex-root-m0-04-20261102`
**Durum:** araştırma ve yerel benchmark altyapısı; ürün modeli seçimi henüz yapılmadı.

## Kısa karar özeti

1. **Birincil ölçüm adayı:** Google `EmbeddingGemma 2 text+vision 440M`, resmî LiteRT-LM paketi. Tek paylaşılan görüntü/metin uzayı, 100+ dil ve 128/256/512/768 MRL boyutları sunuyor. Lisans Apache-2.0. Ürün seçimi ancak aynı Türkçe gold set, API 35 cihaz ölçümü ve sıfır-ağ doğrulaması sonrasında yapılabilir.
2. **Karşılaştırma adayı:** `clip-ViT-B-32-multilingual-v1` metin kodlayıcısı. Türkçe eğitim dilleri arasında, fakat eşleşen `clip-ViT-B-32` görüntü ağırlıklarının depo kartında açık lisans alanı yok ve doğrulanmış Android paketi bulunmuyor. Bu nedenle ürün entegrasyonu **BLOCKED**, masaüstü kalite karşılaştırması ise lisans sınırı değiştirilmeden araştırma olarak kalır.
3. **İkincil aday:** `google/siglip2-base-patch16-224`. Apache-2.0 ve çok dilli; ancak yaklaşık 1.5 GB ağırlık ile doğrulanmış Picadoosh Android paketi yok. İlk cihaz entegrasyonu için seçilmedi.
4. **Kullanılmayacak hazır katman:** MediaPipe Tasks Retrieval 1.2.0 Apache-2.0 olsa da resmî Tasks gizlilik bildiriminde performans ve kullanım ölçümlerinin Google'a gönderildiği belirtiliyor. Picadoosh'un ağ/telemetri P0 sınırı nedeniyle **BLOCKED**. Doğrudan LiteRT-LM ayrıca AAR/manifest/statik ağ yüzeyi incelemesinden geçmeden `ALLOWED` sayılmaz.

## Sabitlenen upstream kimlikleri

| Bileşen | Revision / sürüm | Beklenen artefakt | Beklenen SHA-256 | Durum |
|---|---|---|---|---|
| EmbeddingGemma 2 kaynak checkpoint | `google/embeddinggemma-2@f9972ac22e696a105c482202646979e33e4b5a1e` | `model.safetensors`, 1,488,915,288 B | `197a32965d4b1105faf060417baa899e193fb73cd401f42ec9295234d5553d79` | Provenans kayıtlı; Android'e konmayacak |
| EmbeddingGemma 2 LiteRT text+vision | `litert-community/...@e301f74d5551b0c2641bd5cb4652a76239d5c5f8` | `embeddinggemma-2-text-vision-440m.litertlm`, 387,710,976 B | `92dcbea108899e5d6e30d919b0744f90d9967e80c67a4ab5503ac16d54f62eb0` | İndirme ve gerçek hash henüz `NOT RUN` |
| LiteRT-LM Android | Google Maven `0.18.1` | `litertlm-android-0.18.1.aar`, 20,905,360 B | `NOT VERIFIED` | İndirme kapısı bekliyor |
| Multilingual CLIP text | `58edf8cada9e398793dca955574a48cbb7f18be2` | `model.safetensors`, 538,947,416 B | `7b968c...` upstream LFS özeti | Eş görüntü modeli lisansı nedeniyle ürün için `BLOCKED` |
| CLIP ViT-B/32 image | `327ab6726d33c0e22f920c83f2ff9e4bd38ca37f` | `model.safetensors`, 605,157,884 B | `99d28a...` upstream LFS özeti | Ağırlık lisansı `UNVERIFIED` |
| SigLIP2 base 224 | `75de2d55ec2d0b4efc50b3e9ad70dba96a7b2fa2` | `model.safetensors`, 1,500,800,904 B | `612923...` upstream LFS özeti | Android paketi `NOT VERIFIED` |

Kısaltılmış CLIP/SigLIP hashleri model dosyası indirilmeden güvenlik kapısı olarak kullanılmaz. Yalnız tam 64 karakterlik, indirilmiş dosyada yeniden hesaplanmış hash kabul edilir.

## Araç zinciri ve açık uyumsuzluk

- LiteRT-LM `0.18.0` EmbeddingGemma 2 desteğini getirdi; `0.18.1` kaynak derlemedeki EG2 ABI sorununu düzeltti.
- Resmî Kotlin kılavuzu `0.17.0–0.18.1` paketlerinin Kotlin metadata `2.4.0` taşıdığını ve tüketici modülünün Kotlin `2.3+` kullanması gerektiğini söylüyor. Proje Kotlin/Compose compiler `2.2.10`; doğrudan bağımlılık eklenmeden önce kontrollü araç zinciri yükseltmesi veya başka kanıtlı izolasyon gerekir.
- Model çalışma zamanı modele yalnız yerel dosya yoluyla erişecek. Üretim manifestine `INTERNET` eklenmeyecek; model indirme bu M0 geliştirme oturumuna özgü doğrulanmış kaynak adımıdır.
- CPU ilk baseline'dır. GPU/NPU optimizasyonu kalite, ABI, bellek ve cihaz taşınabilirliği ölçülmeden varsayılmaz.

### LiteRT-LM kaynak yüzeyi ön denetimi

`v0.18.1` etiketindeki kaynak ağacı resmî GitHub API'si üzerinden özyinelemeli incelendi (1.832 kayıt, sonuç kesilmedi). Ağ/HTTP/analytics/telemetry gönderen bir çalışma zamanı yolu bulunmadı. Eşleşen `litert_lm_metrics.proto` ile `metrics_util.cc/.h` yalnız yerel benchmark süre, token ve tepe bellek değerlerini yapılandırır/serileştirir; bir gönderim istemcisi içermez. Kotlin hedefinin görünen üçüncü taraf bağımlılıkları reflection, Gson ve coroutines ile sınırlıdır.

Bu sonuç yalnız **kaynak ön denetimi PASS** anlamına gelir. İndirilmiş Google Maven AAR'ının manifesti, sınıf listesi, native kitaplık dizeleri ve gerçek bağımlılık grafiği henüz incelenmediğinden doğrudan LiteRT-LM için sıfır-ağ/telemetri kararı `NOT VERIFIED` kalır. AAR ile model dosyasının beklenen boyut ve hashleri doğrulanmadan Android benchmark modülüne bağlanmaz.

### Ölçüm öncesi karar kapısı

İlk Android koşusu ürün seçimi değil, kontrollü aday ölçümüdür. Aynı 36 sahne ve 60 gold sorguda Türkçe toplam için geçici yeterlilik kapısı `Recall@5 >= 0,70` ve `Recall@10 >= 0,85`; her ana sorgu grubunda `Recall@5 >= 0,50`; tüm vektörler finite, doğru boyutlu ve yeniden normalize edilmiş olmalıdır. Recall@1, MRR, nDCG@10, yükleme/gecikme ve PSS ayrıca ham değerleriyle raporlanır. Bu eşikler sentetik setin gerçek fotoğraf dağılımını temsil ettiği iddiası değildir; kapı geçilse bile otomatik kişisel medya indeksleme yetkisi vermez. Kapı geçilmezse galeri arama UI'si ve kalıcı ürün runtime'ı eklenmez.

### Android benchmark izolasyonu

`test-tools:ai-benchmark`, ayrı `testOnly` application ID ile ve AGP 9.5'in modül düzeyi `enableKotlin = false` kapısıyla hazırlandı. Bu modül üretim `:app` dependency grafiğinde değildir ve izni yoktur; mevcut Kotlin/Compose `2.2.10` sürümünü değiştirmez. LiteRT-LM daha yeni Kotlin metadata taşısa bile aday runtime yalnız Java instrumentation kodundan ölçülebilir. Model için kabul edilen tek konum benchmark uygulamasının app-private external `models/` dizini, tek dosya adı, tam boyut ve tam SHA-256'dır. İndirme veya dosya oluşturma davranışı modülde bulunmaz.

İzolasyon APK ve test APK'sı model/runtime dependency'si olmadan çevrimdışı derlendi. Gerçek cihaz testi, model dosyası ve LiteRT bağımlılığı henüz eklenmediğinden `NOT RUN`; bu iskelet tek başına runtime uyumluluğu veya inference başarısı kanıtı değildir.

## Benchmark veri sınırı

`M0-04_BENCHMARK_SCENES.tsv` ve `M0-04_BENCHMARK_QUERIES.tsv`, Picadoosh için sıfırdan tanımlanmış sentetik test setidir. Üretilen raster görseller yalnız test/benchmark alanında oluşturulur; release APK'ya ve Git'e görüntü olarak eklenmez. Bu çizim seti kişisel veri içermez fakat gerçek fotoğraf dağılımını temsil etmez; cihaz üzerinde gerçek ürün kalitesi iddiası için tek başına yeterli değildir.

## Resmî kaynaklar

- https://ai.google.dev/gemma/docs/embeddinggemma/model_card_2
- https://huggingface.co/litert-community/embeddinggemma-2-text-vision-440m-litert-lm
- https://github.com/google-ai-edge/LiteRT-LM/releases/tag/v0.18.1
- https://github.com/google-ai-edge/LiteRT-LM/blob/main/docs/api/kotlin/getting_started.md
- https://huggingface.co/sentence-transformers/clip-ViT-B-32-multilingual-v1
- https://huggingface.co/sentence-transformers/clip-ViT-B-32
- https://huggingface.co/google/siglip2-base-patch16-224
- https://developers.google.com/edge/mediapipe/solutions/tasks
