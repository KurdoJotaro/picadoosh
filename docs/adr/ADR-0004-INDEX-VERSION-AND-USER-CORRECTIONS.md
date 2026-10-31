# ADR-0004 — AI indeks alanı/sürüm yalıtımı ve kullanıcı düzeltmelerinin korunması

**Statü:** PROPOSED; mevcut F-02/F-03/F-04/F-05/F-12 kullanıcı kararlarından türemiş uygulama sözleşmesi. Model ağırlığı/runtime hâlâ seçilmedi.

## Karar önerisi
Her vektör indeksi `embedding_space_id` taşımalı; bu kimlik **model ağırlığı revizyonu**, ön/son işleme, tokenizer (metin), görsel çözünürlük, normalize yöntemi, quantization ve vektör boyutuyla ilişkilendirilmeli. Aynı uzaydan olmayan vektörlerin uzaklığı karşılaştırılmaz; farklı model seçilirse yeni embedding tablosu/snapshot oluşturulur. Yeni sonuç kalitesi kanıtlanana kadar eski indeks korunur veya kullanılamaz olarak işaretlenir; yerinde sessiz üzerine yazma yok.

`UserCategory`, `CategoryExample(positive/negative)`, `PersonLabel`, `FaceCorrection`, `SavedFilter` gibi kullanıcı sahipliğindeki kayıtlar model skorlarından ayrı veritabanı varlıklarıdır. Re-embedding, yeniden kümeleme veya model kaldırmada kullanıcı düzeltmeleri silinmez. Yeni modelin sonuçları eski onaylı insan etiketlerini yeniden yorumlamak için gerekirse gözden geçirme durumu oluşturur; otomatik kabul etmez.

## Uyum / sınırlar
- Model indirme ve USB import yalnız kullanıcı eylemi; manifestte kod, model, tokenizer lisansı ayrı doğrulanır (DIST-01); hash ve upstream provenance kontrolü olmadan `ALLOWED` değil.
- Benzer medya F-02; gerçek byte duplicate F-01 ertelendi. Foto AI F-03; video keyframe AI F-07 ertelendi.
- Türkçe arama için multilingual metin kodlayıcısıyla eşleşen görsel kodlayıcı + aynı embedding uzayı doğrulanacak; ayrı iki modelin rastgele birleştirilmesi yasak.
- Yüz algılama yalnız yüz bulur, kimlik embedding/cluster sağlamayabilir; FaceEmbeddingProvider ayrı lisans/benchmark testine bağlı.

## Test ve ölçüm
- Sahte iki model uzayı; karışık uzay sorgusu reddi.
- Model güncelleme / offline import / bozuk tokenizer / yanlış boyut; kullanıcı etiketi ve yüz düzeltmelerinin korunması.
- Sentetik TR sorgu kümesi, `Recall@K`, `Precision@K` ve manuel yanlış pozitif/negatif incelemesi; sayı yüzdeleri henüz ölçülmedi.
- ~12k medya indeksleme, peak RSS, mAh/termal kaynak kullanımı, M0 Xiaomi üzerinde cihaz raporu; burada test NOT RUN.
