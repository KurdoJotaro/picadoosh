# AI-LANG-01 — Dil bağımsız arama ve offline benchmark şartnamesi (v2.8)

**Tarih:** 2026-10-31  **İnsan yönlendirmesi:** AI-LANG-01 ölçüme dayalı karşılaştırma ONAYLI; A/B/C teknik seçimi AÇIK. **39 eski karar:** DEĞİŞMEDİ. **Onaylı seçenek sayısı:** 39.  **Durum:** tasarım+araştırma; model, uygulama ve telefon benchmarkı NOT RUN.

## 1. Beklenen kullanıcı deneyimi

- Galeri Türkçe açılır; Türkçe kullanıcı etiketleri/arşiv klasör adları değişmeden saklanır.
- `"tahtada integral yazan fotoğraflar"`, `"sınıfta çekilen ders notları"`, `"bilgisayar ekranı"` sorguları için **Türkçe deneyim** hedeflenir; AI'nın çalıştığı dil görünmez ayrıntıdır.
- AI model indirilmemişse kullanıcıya eksik bileşen durumu göster; temel galeri çalışır. Offline destek demek ilk paket indirilmeden tüm AI'ın kullanılabileceği anlamına gelmez.
- İzin/onay olmadan internet isteği, metin/fotoğraf yükleme, model indirme, galeri mutasyonu veya çeviriye ilişkin telemetry yapılmaz.
- Aynı kayıtta farklı vektör uzayları karıştırılmaz; manuel kategori/kişi etiketleri model değiştirilse de korunur.

## 2. Dört karşılaştırma yolu

**A Direct TR:** `clip-ViT-B-32-multilingual-v1` (yalnız metin) + resmî kartla eşleşen ViT-B/32 görüntü kodlayıcısı, tokenization ve normalizasyon sabit. Bu modelin Türkçe listelenmesi **başarı garantisi değildir**.

**B Offline TR→EN:** Yerel, kontrol edilmiş TR→EN çeviri ardından İngilizce CLIP text encoder; A ile **aynı** görsel indeks **yalnız projection head, preprocess, L2 norm, dimension ve benchmark vektörleri birebir doğrulandığında**. Çevirinin sonucu adlar, ekler, bağlam ve özel terimlerde denetlenir.

**C English control:** B ile aynı encoder, TR sorgunun insan tarafından anlam eşdeğerliği kontrol edilmiş EN karşılığı. A ve B arasındaki farkı İngilizce encoder ile çeviri hatası olarak ayrıştırmak için **yalnız ölçüm kolu**.

**D Optional alternate image/text pair:** Daha küçük, lisansı uygun modeller bulunabilir; diğer vektör uzayıysa yeni index ve ayrı skorlama gerektirir. A/B/C skoruyla birleştirme yalnız kalibrasyon+ayrı ADR sonrası.

**Kaynaklar:** https://huggingface.co/sentence-transformers/clip-ViT-B-32-multilingual-v1 (eğitim dilleri `tr`, metin encoder eşleşmesi); https://huggingface.co/sentence-transformers/clip-ViT-B-32 (image/text temel CLIP).

## 3. TR→EN motor adayları

| Aday | Resmî kaynaktan bilinen | Maliyet/engel | Statü |
|---|---|---|---|
| Helsinki-NLP `opus-mt-tr-en` | Hugging Face model kartında Apache-2.0; Marian/MarianMT ailesi; tokenizer ve ağırlıklar mevcut | Model paketindeki `pytorch_model.bin` ~307 MB (onunla birlikte diğer formatları indirmek gerekmez); Android ARM64 backend/tokenizer/export ayrı doğrulama | REVIEW_PENDING |
| Google ML Kit on-device translation | Türkçe/İngilizce dil desteği ve API'si; gerekli modelleri cihaz üzerinde indirme/ yönetme | Kapalı kaynak SDK, ürün şartları ve attribution; ilk kullanımda dinamik paket indirme, USB offline import garanti değil; basit çeviri için uygun, alan terimlerini yanlış çevirebilir | REVIEW_PENDING, koşullu alternatif |
| Çeviri yok | A kolu doğrudan TR arama | Yeterli doğruluk halinde model, bant genişliği, bellek avantajı | Her zaman baseline |

Kaynaklar: https://huggingface.co/Helsinki-NLP/opus-mt-tr-en/tree/main , https://developers.google.com/ml-kit/language/translation/android , https://developers.google.com/ml-kit/language/translation . **Not:** HF deposunun toplam ~617 MB görünmesi aynı modelin birden çok formatını kapsar; Android'e konacak paket boyutu olarak alınmaz. Her gerçek APK/indirilebilir model paketi ancak dönüştürülüp ölçülünce raporlanır.

## 4. Benchmark verisi ve standardizasyon

- **Öneri:** 60–100 Türkçe sorgu / EN anlam çiftleri; 300–500 hakları bilinen/sentetik değerlendirme görseli. Kullanıcı arşivindeki gönüllü cihaz içi 50–100 görsel ek kalite kontrolü olabilir; hiçbir özel görsel iş istasyonuna/CI'a otomatik yüklenmez.
- Sorgu sınıfları: `tahta`, `ders notları`, el yazısı, matematik/kimya gibi konu benzerlikleri, ekran görüntüsü, kedi, sokak, karanlık/uzak fotoğraf, olumsuz sorgu veya belirsiz sorgular, eşanlamlı, ekli/çekimli TR kelimeler, doğru çeviri başarısızlıkları. OCR ertelendiğinden tahta üzerindeki **tam yazı içeriğinin** semantik embedding ile doğru aranacağı vaat edilmez.
- Her sorgu için en az iki değerlendirici yaklaşımı: pozitif/negatif/ambiguous etiket; anlaşmazlık kaydı. Aynı orijinal veya burst grubunun hem görev öğretme hem değerlendirme tarafında olmaması için ayırma.
- **Eşit veri:** Görüntü decode/resize/normalization, veri kümesi, top-k, kullanılan hızlandırıcı ve soğuk/sıcak rejim kayıtlı. Aynı encoder index ortak kullanılabiliyorsa A/B/C için tek görsel index; aksi durumda 'aynı index' varsayımı geçersiz.

## 5. Ölçümler ve rapor formatı

| Ölçüm | A | B | C | Kabul kanıtı |
|---|---|---|---|---|
| Precision@5 / Recall@10 / nDCG@10 | NOT RUN | NOT RUN | NOT RUN | Her sorgu türü + toplam, aynı gold labels |
| Alan bazında hata (tahta, ders, ekli TR) | NOT RUN | NOT RUN | NOT RUN | Yanlış pozitif/negatif örneklerinin kimliksiz raporu |
| Çeviri hata oranı / anlam kayması | N/A | NOT RUN | N/A | Kaynak ve çıktı karşılaştırması, özel metin maskeleme |
| Sorgu p50/p95 + ilk model yükleme | NOT RUN | NOT RUN | NOT RUN | ms; warm/cold, cihaz firmware |
| peak PSS/RSS ve eş zamanlı model RAM | NOT RUN | NOT RUN | NOT RUN | MB, tek motor bellek ve parça unload |
| Model ağırlıkları + tokenizer + index depolaması | NOT RUN | NOT RUN | NOT RUN | MiB; gerçek paket/format/hash |
| Cihaz ısınması/pil değişimi | NOT RUN | NOT RUN | NOT RUN | Aynı şarj/koşul, uzun iş kontrolü |
| Tamamen çevrimdışı test | NOT RUN | NOT RUN | NOT RUN | İlk kurulum/USB paket şartı, sonra ağ kapalı sorgu |
| Güvenlik/metadata sızıntısı | NOT RUN | NOT RUN | NOT RUN | Network-trace, log/CI kontrolü |
| Model değişimi/reindex + manuel düzeltmeler | NOT RUN | NOT RUN | NOT RUN | İndeks sürüm/öznitelik tutarlılığı |

**Seçim gate:** Lisans+tokenizer+weights ve bağımlılık denetimi; Android ARM64 çalışabilirlik; tamamen cihaz içi işlem; P0 doğrulama; kalite farkı ve maliyet. Karar test öncesinde A/B'ye kesinleştirilmez. A yeterliyse gereksiz translator kurma; B seçilirse çeviri **opsiyonel paket** olabilir, USB import yolu bağımsız test edilecek. Kullanıcı deneyimini kötüleştiren çeviriye açık düzeltme/yeniden deneme mekanizması tasarımında yer verilir.

## 6. Mimari portlar (taslak, kod değil)

- `QueryLanguageStrategy`: sorguyu `TextEncodingRequest` biçimine getirir; orijinal metin ve locale değişmeden kalır.
- `OfflineTranslator`: `translate(text, sourceLocale, targetLocale)` ve `Unavailable`/`ModelMissing`/`Unsupported`/`Failed` ayrık tipleri.
- `TextEncoder`: `encode(request, vectorSpaceId)`; `ImageEncoder`: `encode(mediaRef, vectorSpaceId)`.
- `SearchIndex`: sadece uyumlu `VectorSpaceId` üzerinden arama yapar; `vectorSpaceId` model kimliği + preprocess/tokenizer revision/normalization/dimension içerir.
- `SearchSessionProvenance`: hangi query strategy, translator revision, text encoder, görsel encoder, index revision ve latency kullanıldığı. **Sadece cihaz içi**, günlüklerde gerçek kullanıcı sorgusu tutma.
- Sorumluluk sınırı `:feature:ai` içinde; hiçbir portun fiziksel move/delete yetkisi yok. Çeviriyi bir AI modeline göre değil görev kontratına göre çağır.

## 7. ADR ve worker teslim görevleri

1. `PL-AI-LANG-01` yenilemeli model/license audit (yalnız plan+lisans); `ADR-0009` ölçüme dayalı değerlendirme yaklaşımını uygular; ürün için nihai model yolu onaylanmış değildir.
2. `DEV-00B/DEV-01` ayrı onaylı güvenli repo/sürüm/CI iskeleti; **model yükleme/cihaz işi başlamaz**.
3. `M0-AI-LANG-01` A/B/C kalite; `-02` ağ kapalı çalışma, USB import; `-03` RAM/boyut/ısı; `-04` modeli kaldırınca fallback; `-05` kullanıcı düzeltmelerinin korunması.
4. M0 sonrası ölçülmüş sonuçla model ve gerektiğinde çeviri seçimini ayrı `ADR-0010` kayıt ve lisans manifestine yaz. İnsan tarafından onaylanan kapsam/dil kararını değiştirme.

## 8. Kanıtlar ve açık riskler

Kaynak kartında lisans etiketi **kaynak dosyası, tokenizer ağırlığı, çevrilmiş model, açık kaynak statüsü ve Android üzerinde çalışmayı tek başına doğrulamaz**. PINNED revision / SHA / lisans yükümlülükleri / test edilmemiş format için `REVIEW_PENDING` korunur. GPU/NPU performansı ve gerçek indeksleme süresi **bilinmiyor**. İngilizce model daha iyi sonuç vermeyebilir; Türkçe search kalitesi karşılaştırılacak.

**Provenans:** `worker_id=planning-language-architecture`; `task_id=AI-LANG-01/PL-AI-LANG-01`; 2026-10-31; `commit=none`; sadece belge araştırması, Android/ML/Xiaomi **NOT RUN**.

## v2.9.3 DEV-00 tarihsel terminoloji düzeltmesi
Bu belgede eski `DEV-00` ifadesi Git init, CI, build veya uygulama iskeleti anlamında kullanılmışsa **hükümsüzdür**. Güncel `DEV-00`: yalnız okuma ve izinli handoff/worklog; `DEV-00B`: ayrı insan onayıyla ortam/depo; `DEV-01`: kod/derleme. `CODEX_DEV00_FIRST_PROMPT.txt` izinleri üstündür.
