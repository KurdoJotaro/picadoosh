# PLAN COMPLETION GATES — v2.8

**İnsan kararları:** 39 onaylı seçenek kararı (36 F/T/D + ST-01=C + DIST-01=A + UX-NAV-01=A); AI-LANG-01 için teknik rota açık, yöntem onaylı. Önceki 39 değiştirilmedi. **Kapsam:** planlama ve doküman; kod / Android / Xiaomi / AI / çeviri testleri `NOT RUN`.

| Gate | Durum | Kanıt ve gereksinim |
|---|---|---|
| PL-1 insan ürün şartnamesi | ONAYLI KAPSAM / belgelendi | 39 karar ve açık AI-LANG-01; model dilinden bağımsız TR UI, geriye dönük kararlar korunur |
| PL-2 AI model+license manifest | KISMİ / REVIEW_PENDING | Eşleştirilmiş image+TR text, image+EN text, çeviri alternatifleri model artifacts/tokenizer hash, Android format ve hak kontrolü |
| PL-3 UX ve arama davranışı | BELGELENDİ | Galeri-first; TR UI, kaybolmayan orijinal sorgu, 40 önceki UX vaka; yeni M0-AI-LANG testleri |
| PL-4 veri güvenliği | BELGELENDİ / NOT RUN | AI taşıma yapamaz, otomatik dış trafik yok, manuel etiketler indeks sürümünden bağımsız |
| PL-5 Windows Android toolchain | CANDIDATE / NOT RUN | İlk gerçek clean build Codex, kesin AGP Kotlin Compose ve wrapper hash |
| PL-6 Worker handoff | BELGELENDİ | AGENTS, WORKLOG, HANDOFF, ADR-0009 |
| PL-7 M0 telefon | PLANLI / NOT RUN | A/B/C sorgu bench, model ve çeviri offline, A/B Silinecekler fiziksel taşıma, backup restore, yüz model lisansı |

**Ürün planlama ile mühendislik doğrulaması ayrı kapılardır:** Android çalışma sonuçları olmaması tek başına insan şartnamesinin eksikliği değildir. Somut AI model ve çalışma yolu kesin seçilmiş sayılmaz. Kod yazma izni verilmedi.

**Yeni kullanıcı kararı gereksinimi:** Şimdilik yok. Eğer kullanıcı gelecekte yalnız İngilizce arayüz isterse veya A/B/C saha kıyası seçimi ürün kapsamını değiştirirse ayrı onay sor. Fiziksel Silinecekler yeri için ST-01 M0 sonrası karar hâlâ gerekiyor.
