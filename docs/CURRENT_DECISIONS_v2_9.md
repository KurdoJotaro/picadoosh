# Geçerli İnsan Kararları ve Teknik Seçim Durumu — v2.9

**Kanoni̇k tarih:** 31 Ekim 2026. **Öncelik:** Bu dosya mevcut onay durumunu verir; `PROJECT_PLAN.md` ayrıntılı gerekçeyi sağlar. Çelişkide kullanıcı tarafından açıkça verilen en son talimat esas alınır; worker çelişkiyi gizlemez, HANDOFF'a BLOCKED notu düşer.

## Proje kimliği — PICADOOSH

- **Kesin uygulama adı:** `Picadoosh`.
- **Kesin GitHub depo adı:** `picadoosh`; görünürlük `Private`.
- **Yerel çalışma dizini:** Mevcut konumunda kalır; ad değişikliği nedeniyle taşınmaz veya yeniden adlandırılmaz. Mutlak kişisel/makine yolu P0 gizlilik kuralı gereği Git kaydına yazılmaz.
- **Android `applicationId`:** Açık; DEV-01 başlamadan önce ayrıca belirlenecek, burada varsayılmaz.
- Bu proje kimliği kaydı 39 onaylı seçenek kararına ek bir ürün/teknik seçenek değildir; karar sayısını değiştirmez.

## Onaylı seçenek kararları — 39

- **F-01..F-15:** 15 özellik kararı, durumları `PROJECT_PLAN.md` içinde. İlk sürüm: F-02/03/04/05/11/12/13/14/15. Ertelenen: F-01/06/07/08/09. Hariç: F-10.
- **T-01..T-14:** 14 teknik karar; özellikle T-01 doğrudan MediaStore RELATIVE_PATH, kullanıcı+OS izni, no delete/trash ve **no copy-verify-delete fallback**. T-12 bağımsız yedek kurtarma; T-14 Xiaomi aşamalı kabul.
- **D-01..D-07:** 7 geliştirme kararı; Kotlin+Compose, API 35 min, dört modül, model bağımsız AI, test/CI.
- **ST-01=C:** Tek `DCIM/Silinecekler` ve çift `Pictures/Silinecekler`+`Movies/Silinecekler` düzenini önce Xiaomi'de **sentetik foto/video** ile karşılaştır. Nihai varsayılan klasör **seçilmedi**. Test sonrası kullanıcıya sun.
- **DIST-01=A:** Başlangıçta kişisel kullanım, mağaza/public APK yayını hedef değil. Private repo **geri alınabilir güvenlik varsayımıdır**, insanın nihai lisans/repo görünürlüğü seçimi değildir.
- **UX-NAV-01=A:** Galeri merkezli açılış. Dört alt sekme **tasarım önerisidir**, kesin sayı değildir.

Toplam: **15 + 14 + 7 + 1 + 1 + 1 = 39**.

## AI-LANG-01 — İnsan yönlendirmesi kayıtlı, teknik seçenek AÇIK

Kullanıcı A/B/C teknik rotalarından hiçbirini kesin seçmedi. Model ararken Türkçeyi **öncelikli ama zorunlu olmayan** ölçüt olarak değerlendir; İngilizce/multilingual modelleri dışlama. Ürün için optimum model + gerekirse yerel çeviri seçimi **kaynak incelemesi ve cihaz üzerinde objektif benchmark sonrası** yapılacak. Türkçe UI mevcut varsayılan olarak sürer; İngilizceye geçiş otomatik ve onaylı değildir. F-12 Türkçe doğal dil araması korunur. Bu yöntem bir talimat/onaydır, **40. A/B/C seçenek kararı değildir**.

## Henüz onaylanmayan teknik sonuçlar

- Nihai AI image/text modeli, face embedding ağırlığı, runtime, tokenizer, translator: `REVIEW_PENDING` veya `BLOCKED`; **hiçbiri kesin seçilmedi**.
- `compileSdk`, `targetSdk`, Android Studio / AGP / Gradle / Kotlin / Compose sürüm kilidi: `CANDIDATE / NOT BUILT`.
- Kalıcı taşıma hedefi: `ST-01 M0 kanıtı + insan onayı` bekler.
- Android resmi Auto Backup / OEM aktarım gizlilik testi ve recovery: `NOT RUN`.
- Uygulamanın kamuya açık lisansı ve dağıtımı: `UNDECIDED`; özel kullanım hedefi devam.
- Uygulama kodu / Git deposu / CI / Android veya Xiaomi testleri: `NOT STARTED/NOT RUN`.

## Güvenlik ve iş akışı önceliği

İnsan onayı > bu geçerli karar listesi > `PROJECT_PLAN.md` güncel normatif hükümler > uygun kabul edilmiş ADR'ler > eski tarihsel kayıtlar. `AGENTS.md` worker davranışı için normatiftir fakat ürün kararını değiştiremez. Eski tarihli `PLAN_COMPLETION_GATES_v2_8.md` ve önceki kayıtların v2.9 öncesi hatalı `AI-LANG-01=A` iddiası düzeltilmiştir.
