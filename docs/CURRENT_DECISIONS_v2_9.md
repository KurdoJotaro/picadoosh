# Geçerli İnsan Kararları ve Teknik Seçim Durumu — v2.9

**İlk karar kaydı:** 31 Ekim 2026. **Güncel özet:** PR #25 sonrası. **Öncelik:** Bu dosya mevcut onay durumunu verir; `PROJECT_PLAN.md` ayrıntılı gerekçeyi sağlar. Çelişkide kullanıcı tarafından açıkça verilen en son talimat esas alınır; worker çelişkiyi gizlemez, HANDOFF'a BLOCKED notu düşer.

## Proje kimliği — PICADOOSH

- **Kesin uygulama adı:** `Picadoosh`.
- **Kesin GitHub depo adı:** `picadoosh`; görünürlük `Private`.
- **Yerel çalışma dizini:** Mevcut konumunda kalır; ad değişikliği nedeniyle taşınmaz veya yeniden adlandırılmaz. Mutlak kişisel/makine yolu P0 gizlilik kuralı gereği Git kaydına yazılmaz.
- **Android `applicationId`:** `io.github.kurdojotaro.picadoosh`.
- Bu proje kimliği kaydı 39 onaylı seçenek kararına ek bir ürün/teknik seçenek değildir; karar sayısını değiştirmez.

## Onaylı seçenek kararları — 39

- **F-01..F-15:** 15 özellik kararı, durumları `PROJECT_PLAN.md` içinde. İlk sürüm: F-02/03/04/05/11/12/13/14/15. Ertelenen: F-01/06/07/08/09. Hariç: F-10.
- **T-01..T-14:** 14 teknik karar; özellikle T-01 doğrudan MediaStore RELATIVE_PATH, kullanıcı+OS izni, no delete/trash ve **no copy-verify-delete fallback**. T-12 bağımsız yedek kurtarma; T-14 Xiaomi aşamalı kabul.
- **D-01..D-07:** 7 geliştirme kararı; Kotlin+Compose, API 35 min, dört modül, model bağımsız AI, test/CI.
- **ST-01=A:** Sentetik Xiaomi karşılaştırmasından sonra kullanıcı fotoğraf ve video için ortak `DCIM/Silinecekler/` hedefini seçti. C tarihsel karşılaştırma aşamasıdır. Gerçek medya aktivasyonu kapalıdır. [ADR-0011](adr/ADR-0011-ST-01-FOLDER-RESULT.md)
- **DIST-01=A:** Başlangıçta kişisel kullanım, mağaza/public APK yayını hedef değil. Private repo **geri alınabilir güvenlik varsayımıdır**, insanın nihai lisans/repo görünürlüğü seçimi değildir.
- **UX-NAV-01=A:** Galeri merkezli açılış. Dört alt sekme **tasarım önerisidir**, kesin sayı değildir.

Toplam: **15 + 14 + 7 + 1 + 1 + 1 = 39**.

## AI-LANG-01 — İnsan yönlendirmesi kayıtlı, teknik seçenek AÇIK

Kullanıcı A/B/C teknik rotalarından hiçbirini kesin seçmedi. Model ararken Türkçeyi **öncelikli ama zorunlu olmayan** ölçüt olarak değerlendir; İngilizce/multilingual modelleri dışlama. Ürün için optimum model + gerekirse yerel çeviri seçimi **kaynak incelemesi ve cihaz üzerinde objektif benchmark sonrası** yapılacak. Türkçe UI mevcut varsayılan olarak sürer; İngilizceye geçiş otomatik ve onaylı değildir. F-12 Türkçe doğal dil araması korunur. Bu yöntem bir talimat/onaydır, **40. A/B/C seçenek kararı değildir**.

## Teknik durum ve açık kapılar

- Android uygulaması ve özel Git deposu aktiftir. Android API 35, AGP 9.5.0, Gradle 9.6.0 ve Kotlin/Compose 2.2.10 kullanılır. D-01–D-07 tarihsel karar metni korunur. Beş üretim modülü ve ayrı test araçları [README](../README.md) içinde listelenir.
- Yerel arama mevcut EmbeddingGemma prototipini kullanır. Nihai model/çeviri rotası (AI-LANG-01), F-02 gerçek arşiv kalitesi, F-03 hazır kategori politikası ve F-05/M0-05 açık.
- T-02/T-03/T-12 ve SEC-12 için doğrulanmış kapsam ile Move/Undo kanıtları [HANDOFF](AGENT_HANDOFF.md) içinde. SEC-13/OEM D2D, üretim SAF zamanlaması, güç kesintisi ve gerçek medya taşıma aktivasyonu açık.
- Resmî imzalama, lisans ve dağıtım onayları açık. GitHub Actions kapalı, CI `NOT RUN`.

## Güvenlik ve iş akışı önceliği

İnsan onayı > bu geçerli karar listesi > `PROJECT_PLAN.md` güncel normatif hükümler > uygun kabul edilmiş ADR'ler > eski tarihsel kayıtlar. `AGENTS.md` worker davranışı için normatiftir fakat ürün kararını değiştiremez. Eski tarihli `PLAN_COMPLETION_GATES_v2_8.md` ve önceki kayıtların v2.9 öncesi hatalı `AI-LANG-01=A` iddiası düzeltilmiştir.
