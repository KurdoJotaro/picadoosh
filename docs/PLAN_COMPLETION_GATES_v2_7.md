# PLAN COMPLETION GATES — v2.7

**İnsan onayı:** 39 karar, hiçbiri değişmedi. **Çalışma:** yalnız belge/araştırma. **Çalıştırılan Android/AI/telefon testleri:** HİÇBİRİ.

| Gate | Durum | Çıkış koşulu / kime ait |
|---|---|---|
| PL-1 konsolide şartname | BELGELENDİ | 39 karar mevcut, değişiklikler insan onayına bağlı; nihai insan okuması açık |
| PL-2 third-party lisans ve model pin | **KISMİ / AÇIK** | Şimdiki AI seçenekleri REVIEW_PENDING, bazı research-only weights BLOCKED. Her seçilen model için code/weights/tokenizer SHA, lisans, Android ops ve ölçüm |
| PL-3 UX galeri-first | BELGELENDİ | 12 ekran, 40 UX senaryosu; gerçek tasarım/Compose kontrolü DEV |
| PL-4 port/güvenlik sözleşmeleri | BELGELENDİ — test yok | Model bundle v2.7, 16 SEC test, ADR-0007/8 ve önceki ADR 1–6 |
| PL-5 G1 sürüm matrisi | ADAY / AÇIK | AGP 9.3.1 + Gradle 9.5.0 + JDK17 + Compose aday, built-in Kotlin/Compose plugin kaynakla kontrol; gerçek build gerek |
| PL-6 Worker-agnostic devir | BELGELENDİ | AGENTS/REGISTRY/WORKLOG/HANDOFF; repo yok |
| PL-7 M0 cihaz ve geri yükleme | PLANLI / NOT RUN | sentetik taşıma A/B, cihaz izinleri, yedek password-only restore, TR ve face benchmark |

**Yeni v2.7 kritik kapılar:** `MODEL-01`, `MODEL-02`, `FACE-01`, `SEC-13` istem dışı Auto Backup, `M0-FOLDER-01` test sonrası kullanıcı nihai hedef kararı. **Dağıtım A**: sadece kişisel; model research-only şartlarından ürün geliştirme izni çıkarılamaz.

**DEV-00 için ilk yapılacak:** Tüm belgeleri oku, örnek Git özel repo/smoke build; hiçbir gerçek medya/model ağırlığını sessiz indirme/taşıma; testleri `NOT RUN` dürüstlüğüyle kayıt et; internet yavaş olduğundan gereksiz emülatör/SDK/model paketlerini toplu indirme.
