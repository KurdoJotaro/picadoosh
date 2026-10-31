# ADR-0007 — AI Model Bundle, vektör uzayı ve lisans kabul sınırı

- Durum: **DRAFT / incelenecek uygulama sözleşmesi**; mevcut D-06 ONAYLI, model kesin seçimi AÇIK.
- Tarih: 2026-10-31
- Sahip: planning-model-security
- Bağlı: F-02/03/04/05/12, D-05/06/07, DIST-01=A
- Karar: Her model+tokenizer+weights ve preprocess revision, bağımsız manifest. Uygunsuz/revision bilinmeyen ağırlık varsayılan yüklenmez. Vektör uzayı değişiminde geçiş/yeniden indeksleme kullanıcı etiketlerini korur. Uygulama AI bileşeni medya mutasyonu yapamaz.
- Açık: Nihai görüntü+metin modeli, yüz embedder, runtime, tokenizer hash ve kalite eşikleri gerçek cihaz/izin/lisans testlerinden sonra seçilir.
- Kaynak: docs/MODEL_ARCHITECTURE_AND_SECURITY_AUDIT_v2_7.md
- Kanıt: Uygulama/cihaz testi YOK.

## v2.9.3 ek model eşleşme ve hazır kategori sözleşmesi
- Her image/text encoder çiftinde model ağırlığı/revision, projection head, vektör boyutu, görüntü preprocess, text tokenizer, L2 norm ve similarity metriği eşleşmeden ortak indeks kullanılamaz. A ve B benchmark rotalarının tek görsel indeksi paylaşması **koşullu hipotezdir**, kanıtlanmış varsayım değildir.
- `F-03` hazır kategori etiketleri için `category_id` (dilden bağımsız), UI Türkçe gösterim, modelin beklediği prompt dili ve prompt template version birbirinden ayrılır. Örn. `CLASS_WHITEBOARD` → UI `Tahta`, EN/TR prompt ise seçilen model uyumluluğuna bağlı; kategori listesi ve eşikler M0'da doğrulanır.
- `F-05` lisans ve kökeni onaylı yüz embedding ağırlığı bulmadan etkinleştirilemez. Belirsizlikte özellik `MODEL_UNAVAILABLE` olarak gösterilir; kullanıcı onaylı kapsam sessizce kaldırılmaz.
