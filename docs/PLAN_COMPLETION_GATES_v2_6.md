# PLAN COMPLETION GATES — v2.6 / Codex öncesi kalan işler

**Statü:** Yalnız planlama; gerçek repo/derleme/cihaz/CI yok. Onaylı sayım: 36 F/T/D, ST-01=C, DIST-01=A, UX-NAV-01=A = 39. UI test ID `UX-01` yeni karar ID değildir.

| Gate | Ölçülebilir teslim | Bugünkü durum | Kimin işi / kapanış sınırı |
|---|---|---|---|
| PL-1 | Ana şartname 39 kararı çelişkisiz kapsar | BELGELENDİ; son insan incelemesi AÇIK | Planlama |
| PL-2 | Kullanılacak her CODE/MODEL/TOKENIZER/ASSET için upstream SHA, lisans, ağırlık kökeni, SHA256, review | KISMİ; çoğu aday REVIEW_PENDING | Araştırma + Codex öncesi çekirdek aday analizi; nihai ürün kapısı cihaz deneyi |
| PL-3 | 12 ana UX görünüm, hata/izin/geri yükleme ve 40 test, galeri-first UX-ARCH-01 | BELGELENDİ; görsel stil/sekme sayısı taslak | Planlama (davranış kapanışı) |
| PL-4 | Sınırlar: UI-read-only; move approval; model-space; DB+backup migrations | TASLAK; koddan önce ADR, P0 etkisi incelenir | Planlama + Codex sözleşme uygulaması |
| PL-5 | G1 kararlı araç sürüm adayları, kesin Android/Kotlin/AGP/Compose uyumu | ADAY; temiz Gradle derleme YOK | Planlama sürüm kanıtı; Codex ilk build ile VERIFIED |
| PL-6 | Worker-agnostic AGENTS, task DAG, worklog/handoff, dependency/CI gate | BELGELENDİ; repo yok | Planlama ve Codex repo başlatma |
| PL-7 | M0 salt-sentetik test veri planı, MediaStore ST-01 A/B, şifreli restore, runtime benchmark | TASLAK/PLANLI; fiziksel test YOK | Codex M0 testi; planın bitmesine fiziksel kanıt şart değil |

## Zorunlu durdurma kapıları
- İlk gerçek medya taşıma: ST-01 gerçek cihaz sentetik başarı, hedefi kullanıcının nihai seçimi, OS izni, journal, P0 regresyon, kontrollü küçük gerçek deneme; aksi takdirde KAPALI.
- Yüz/semantik özelliklerini 'tamamlandı' sunma: lisansı uygun model, cihaz kalite/gizlilik, TR benchmark; aksi takdirde TEST GEREKİYOR.
- Herkese dağıtım: DIST-01 yalnız kişisel; REL-01 insan kararı yoksa YASAK.
- Kimliği belirsiz bir URI üzerinde ikinci move: UNKNOWN reconcile olmadan YASAK.

## Codex'e verilecek ilk görev
`DEV-00`: Belgeleri oku; çalışan özel Git deposunu oluştururken AGENTS/ADR/WORKLOG/HANDOFF/dependency kayıtlarını yerleştir; cihaz/gerçek medyaya dokunmadan toolchain + boş dört Gradle modülü + smoke build/test; KANITLANMADI statülerini kendi başına yükseltme. Uygulama kodlama aşaması kullanıcı 'başla' diyene kadar başlamaz.
