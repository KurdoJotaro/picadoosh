# AI-EVALUATION-01 — gerçek model ve açık lisanslı fotoğraf değerlendirmesi

**Tarih:** 2026-12-01 (Europe/Istanbul)
**Worker:** `codex-root-ai-evaluation-01-20261201`
**Durum:** ölçüm tamamlandı; ürün modeli ve AI-LANG-01 teknik seçimi değişmedi.

## Kapsam ve tekrar üretilebilir kanıt

- Yalnız `Picadoosh-DEV04-Disposable-API35-20261121` / API 35 üzerinde, ayrı `test-tools:ai-benchmark` uygulamasında çalışıldı. Korunan `Picadoosh-Synthetic-API35`, Xiaomi 14T, kişisel medya ve Picadoosh'un üretim modeli/indeksi/kararları kullanılmadı.
- Pinned `litert-community/embeddinggemma-2-text-vision-440m-litert-lm`, revision `e301f74d5551b0c2641bd5cb4652a76239d5c5f8`, 387.710.976 bayt, SHA-256 `92DCBEA108899E5D6E30D919B0744F90D9967E80C67A4AB5503AC16D54F62EB0`. Yerel dosya ve disposable kopya doğrulandı. Model ağırlığı indirilmedi veya Git'e eklenmedi.
- [Kaynak ve SHA manifesti](AI_EVALUATION_DATASET_v1.tsv): 20 COCO val2017 fotoğrafı (annotation license 4, CC BY 2.0), 9 Wikimedia Commons public-domain, 4 Wikimedia Commons CC0 görseli. COCO metadata'sı [açık annotation aynasından](https://github.com/eembc/mlmark/blob/main/datasets/COCO2017/annotations/instances_val2017.json) alındı; yerel JSON SHA-256 `E8C7F7908F1D7278341FAE127D0DA654F102F11BD7B21D8AEEFA635B8C810B6F`. 33 görüntünün tamamı test uygulamasının kendi alanında SHA ile doğrulandı. COCO'da baskın nesne seçimi ve örneklerin gözle incelenmesi yapıldı; bu yine de küçük ve tam etiketli olmayan bir örneklemdir. Fotoğraf dosyaları yalnız geçici yerel klasör ve disposable AVD'dedir, Git'te değildir. CC BY kaynak bağlantıları manifesttedir.
- [Ham sonuç](AI_EVALUATION_RESULTS_v1.json): 15 Türkçe/İngilizce eş sorgu çifti, iki arşiv dışı sorgu, fotoğraf-prototip önerileri, süre ve PSS. Aynı 33 görsel ile dört Android koşusunda 32 sorgunun Top-10 sıralaması ve skorları aynıydı. Ölçüm testi kalite eşiğini zorla PASS yapmaz; yalnız model, fixture bütünlüğü ve metrik üretimini doğrular.
- Üretimle aynı `task: search result | query: ` metin öneki, 256 boyutlu L2-normalize embedding, cosine/dot sıralaması ve Android görsel ön işlemesi (2048 kenar sınırı, beyaz alpha zemini, JPEG 92) kullanıldı. Test kopyası ile üretim ön işleme kodunun eşitliği statik olarak incelendi; test doğrudan Picadoosh UI/MediaStore arama yolunu çalıştırmadı.

## Mevcut AI hattı

440M LiteRT artefaktı metin ve görseli ortak uzaya gömer; bu dosyanın video/ses embedding desteği yoktur. Tokenizer model konteynerindedir; uygulama 256 boyut ve image soft-token 70 kullanır. Runtime tek motor üzerinden `synchronized` erişir. `LocalVectorIndex` geçerli kimlik/revizyonu Top-K öncesi filtreler, 10.000 yazma kapasitesini ve model/vector-space kimliğini korur. Kategori önerisi kabul edilmiş örneklerin normalize prototipine göre sıralanır; ret prototipi skoru düşürür, mutlak güven olasılığı veya onaylı seçicilik eşiği yoktur. F-15 kaynak kapsamı indeks adayı, arama ve kategori önerisi çözümlemesinde uygulanır. Bu görev üretim modelini, indeksi, kullanıcı kararlarını veya medya dosyalarını değiştirmedi.

## Kalite sonucu

| 15 eş sorgunun makro ortalaması | Türkçe | İngilizce |
| --- | ---: | ---: |
| Precision@5 | 0,400 | 0,467 |
| Recall@5 | 0,822 | 0,978 |
| MRR@10 | 0,786 | 1,000 |

- `kedi`, `köpek`, `araba`, `otobüs`, `pizza`, `dağ`, `sahil`, `orman` örneklerinde her iki dilde ilgili fotoğraf ilk sırada bulundu. `bina`: Türkçe ilk 10'da ilgili iki fotoğrafın hiçbiri yok; İngilizce ilk sırada ilgili fotoğraf var. `pasta`: Türkçe ilk ilgili sıra 5, İngilizce 1. `belge` ve `ekran görüntüsü` Türkçede daha zayıf. Ham dosyada sorgu bazlı Top-10 ve skorlar var.
- Arşiv dışı `uzay mekiği` / `space shuttle` sorgularında da yüksek görünen Top-1 skorları üretildi. Cosine skoru olasılık değildir; sonuçların kesin eşleşme gibi sunulmaması gerekir. Önceki kullanıcının gerçek arşivde `kedi/köpek` yanlış eşleşme gözlemi bu küçük değerlendirme ile kapanmaz.
- Tek pozitif örnekli, bağımsız test bölümündeki kategori-prototip Precision@5: kedi 0,40; köpek 0,40; araba 0,40; pizza 0,40; orman 0,20. Kedi örneğinde yanlış ekran görüntüsü pozitif fotoğrafların arasına, araba örneğinde yanlış köpek fotoğrafı doğru arabalardan önce girdi. Ayrı ret örneğiyle mevcut göreli sıralama ve sıfırın altındaki adayları göstermeme kuralı karşılaştırıldı: beş kategorinin hiçbirinde Top-5 precision artmadı; bu kural ürün koduna alınmadı. Pozitif/negatif skor aralıkları örtüşüyor; bu veri güvenilir bir otomatik eşik veya kalibrasyon politikası çıkarmaya yetmez. **Önce/sonra ürün seçiciliği iyileşmesi iddia edilmiyor.** Mevcut insan incelemesi/kabul-ret kapısı korunur.
- F-02 yüz-bağımsız görsel benzerlik grupları için mevcut semantik vektörlerin görsel yakınlığı güvenilir biçimde ayırdığı kanıtlanmadı. Yanlış grup üyeliği riski nedeniyle bu görevde otomatik grup UI/algoritması eklenmedi. F-03 hazır kategori taksonomisi/eşik/atama kararı da `BLOCKED` kalır.

## Gecikme ve kaynak

- Disposable x86_64 API 35, CPU: son koşuda görsel embedding p50 **1.468 ms**, p95 **2.254 ms**; Türkçe metin embedding p50 **184 ms**, p95 **304 ms**; İngilizce p50 **182 ms**, p95 **339 ms**. Dört koşuda model yükleme **495–3.251 ms** ve görüntüler sonrasında PSS yaklaşık **617–654 MiB** aralığında değişti. Bu değerler Xiaomi/ARM64, pil, ısı veya uygulama UI süreleri değildir.
- Üretim `LocalVectorIndex` mevcut Windows JVM 10.000 sentetik kayıt testi: indeks dosyası 11.218.972 bayt, yeniden açma 142 ms, arama 148 ms. Android raporundaki `reused_vector_dot_10000_ms=9` yalnız tekrar kullanılan vektörlerle 10.000 dot çarpımı mikro ölçümüdür; gerçek ürün arama gecikmesi değildir. Android'de 10.000 kayıtlı tam uçtan uca arama ve Xiaomi performansı `NOT RUN`.
- Bu kanıtla her karakterde otomatik native inference açılmadı. Mevcut kullanıcı başlatmalı arama, eski sonucu yayınlamayan nesil kapısı ve seri motor erişimi korunur. Disposable gerçek model testi, sıcak sorgunun yüzlerce ms sürdüğünü gösterir; cihazlar arası güvenilir debounce bütçesi doğrulanmadı.

## Alternatifler ve karar

| Aday | Doğrulanmış kaynak bilgisi | Ürün kararı |
| --- | --- | --- |
| Mevcut LiteRT 440M | [Resmî model kartı](https://huggingface.co/litert-community/embeddinggemma-2-text-vision-440m-litert-lm): Apache-2.0, text+image, yaklaşık 388 MB; bu görevde Android CPU ölçüldü | **KEEP, sınırlı ve kullanıcı denetimli.** Temel Galeri/manuel kategori AI'dan bağımsız kalır. |
| EmbeddingGemma 2 740M | [Model ailesi kartı](https://huggingface.co/litert-community/embeddinggemma-2-text-vision-440m-litert-lm): text/image/video/audio, yaklaşık 485 MB LiteRT dosyası | Bu cihazda kalite, RAM ve lisans paketi karşılaştırması `NOT RUN`; otomatik geçiş yok. |
| SigLIP 2 Base | [Google model kartı](https://huggingface.co/google/siglip2-base-patch16-224): Apache-2.0, multilingual image-text retrieval için aday | Android LiteRT paketleme, gerçek Türkçe kalite, bellek ve indeks dönüşümü `NOT VERIFIED`; ağırlık indirilmedi. |
| Multilingual CLIP ViT-B/32 çifti | [Sentence-Transformers kartı](https://huggingface.co/sentence-transformers/clip-ViT-B-32-multilingual-v1): Türkçe dahil 50+ dilde metin, ayrı CLIP görüntü kodlayıcısı gerekir | İki bileşenin ayrı hakları, Android çalışma maliyeti ve ortak artefakt doğrulaması açık; otomatik geçiş yok. |

**AI-LANG-01 açık:** Aynı küçük kümede İngilizce denetim üstün olsa da onaylı gold kapsamı, gerçek kişisel arşiv, ARM64/Xiaomi, çevrimdışı TR→EN paketi/USB yolu, sıcaklık-pil ve lisans/dağıtım kapıları tamamlanmadı. İngilizce UI, zorunlu çeviri, yeni model, indeks dönüştürme veya F-03 atama politikası önerilmedi.

## Doğrulama ve kalan kapılar

- `testDebugUnitTest`: **301/301 PASS**. Mevcut indeks 10k, F-15 kaynak kapsamı, karar/yedek ve arama regresyonları bu pakette tekrar geçti.
- Disposable Android: gerçek fotoğraf değerlendirmesi **4/4 PASS** (aynı tek testin dört koşusu); benchmark izolasyonu **1/1 PASS**; 5 sentetik sorgu probu **1/1 PASS**; tam 36 sahne benchmarkı **1/1 PASS**. İlk denemede güncel kaynak listesi hedef APK'da olmadığı için `FAIL`; hedef APK güncellenince tekrar `PASS`. Önceki sentetik probda cache içindeki fixture kaybı görüldü; test-owned kalıcı `filesDir` ile onarıldı ve tekrar `PASS`.
- Debug/release APK, Android-test APK ve lint: **PASS**, lint 0 hata / debug 17, release 17 uyarı. Yeni üretim izin, ağ, telemetri, medya mutasyonu, model, dependency veya kullanıcı verisi silme yolu eklenmedi.
- Gerçek kullanıcı fotoğrafları, Xiaomi 14T/ARM64, çevrimdışı model transfer deneyinin tamamı, 10k Android tam arama, uzun süreli RAM/ısı/pil, görsel benzerlik grup kullanıcı kabulü: **NOT RUN**. AVD'ler korunur; eski `Pixel_8` yalnız kullanıcı onayıyla silinebilecek adaydır.

**AVD/disk envanteri:** ortak disposable yaklaşık 21,43 GiB; korunan `Picadoosh-Synthetic-API35` yaklaşık 8,36 GiB; eski `Pixel_8` yaklaşık 9,00 GiB. Ölçüm sonrasında C: boş alanı yaklaşık 29,86 GiB. Bu görev yeni AVD oluşturmadı, AVD silmedi veya sıfırlamadı. `Pixel_8` tarihsel test/model kanıtı taşıyabilir; silme ancak ayrı kullanıcı kararıyla yapılır.
