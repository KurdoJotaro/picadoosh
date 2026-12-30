# AUDIT-TRIAGE v2.9.3 — Bağımsız model raporunun ikinci doğrulaması

**Tür:** Geliştirme öncesi bağımsız red-team raporuna verilen cevap; plan ve güvenlik sözleşmesi düzeltmesi. **39 onaylı seçenek kararı korunur**, `AI-LANG-01` çözümü AÇIK. **Kod, cihaz ve Android testleri NOT RUN.**

## Kanıtla doğrulanan ve düzeltilen bulgular
1. **Gerçek mimari boşluk:** F-07 erteliyken manuel video/foto seçiminin `S01 → ApprovalGate` bağlantısı ve videoları dışlamayan metadata arama gereksinimi eksikti. `ARCHITECTURE_UX_BOUNDARIES`, `UX_NAVIGATION_SPEC` güncellendi.
2. **Yedek–medya kimliği:** `_ID` değişebildiğinden üzerinde insan kararı bulunan erişilebilir medyalar için yedek öncesi SHA-256 ve reconcile kuralı gerekiyordu. **SHA-256 aynı içeriğin birden çok kopyasını ayıramaz**, `AMBIGUOUS` güvenli durumdur. ADR-0005/0006 düzeltildi.
3. **Modül ile sandbox farkı:** Android SDK mutasyon çağrıları AI modülünden derleme düzeyinde kendiliğinden yasak değildir. Salt-okunur medya erişim sözleşmesi, statik tarama ve test kuralı eklendi.
4. **DEV-00 tarihsel çelişkiler ve kararsayısı:** Handoff/worklog kayıtlarında 40 ifadesi ve eski build görev tanımı bulunuyordu. Güncel düzeltme ve worklog errata eklendi; tarihsel kayıt silinmedi.
5. **Kısmi fotoğraf erişimi / sistem backup:** Android resmî kısmi erişim ve Auto Backup davranışları gerçek; `silindi` yerine `ACCESS_REVOKED_OR_MISSING` ve `dataExtractionRules`/no-backup analiz-kabul kapısı belirtildi.
6. **Model/prompt sözleşmesi:** CLIP projection/normalizasyon uyumu, model ağırlık lisansı, hazır kategori dil haritası ve yüz embedding provenance test kapıları eklendi.

## Doğrulanmamış veya aşırı iddialı red-team ifadeleri
- **MediaProvider çatışmada kesin `(1)` isim ekler:** üreticiye bağlı olabilir; bunu gerçekleşmiş olay olarak değil sentetik `NEG-01` testi olarak kabul ediyoruz. `RELATIVE_PATH` update ile gerçek fiziksel taşıma Android tarafından belgelenmiştir.
- **ML Kit mutlaka `firebaselogging-pa.googleapis.com` adresine trafik yollar:** belirli endpoint doğrulanmadı. Fakat Google resmî koşulları kullanım/performans metrikleri gönderildiğini ve sunucu bağlantılarının olabildiğini söylüyor. Kullanıcı onayı dışı sıfır ağ P0 için SDK `BLOCKED_FOR_USE_PENDING_PRIVACY_REVIEW`.
- **Kotlin 2.4.21/AGP 9.3.1 uydurma:** Kotlin 2.4.21 8 Ekim 2026 eklenti kaydında var; resmî Kotlin Gradle uyumluluk matrisi AGP 9.3.1'i kapsar. Yine de **projenin başarılı derlendiği kanıtlanmadı**. Resmî tablolar, plugin artefaktları ve Android Studio gerçek kurulumuyla karşılaştırılacak.
- **CursorWindow daima 2 MB:** evrensel sabit sınır doğrulanmadı; büyük vektörleri paged/chunked okumak ve native heap/PSS ölçmek zorunlu.
- **SHA-256 sonrası yüzde 100 doğru etiket eşleşmesi:** aynı içerikte duplicate dosyalar, düzenleme sonrası değişen içerik veya erişim iptali sebebiyle garanti değil. Belirsiz öğeler otomatik eşleştirilmez.
- **Bütün bulgular kodlamadan önce engeldir:** salt-read-only DEV-00 için çoğu engel değil. Kod yazımı başlamadan önce sözleşme tutarlılığı; gerçek medya üzerinde işlemden önce sentetik M0 kanıtı gereklidir.

## Test ve yetki kapısı
- `DEV-00`: belgeler + Windows ortamı **salt-okunur**, yalnız handoff/worklog kaydı; özel kullanıcı dizini/ağ yetkisi çalışma ortamı kontrolüyle sınırlandırılmalı; prompt metni OS sandbox değildir.
- `DEV-00B/DEV-01`: ayrı kullanıcı onayı + gerçek araç zinciri ve build kanıtı.
- `DEV-02/03`: manuel video yolu, metadata search ve model lisans/gizlilik kapısı.
- `M0/real media`: sentetik isim çakışması, izin iptali, OS onayı sonrası revizyon değişimi, process death, undo, uninstall/restore, sistem backup, native heap testleri; kesin kullanıcı ST-01 klasör onayı olmadan gerçek medya taşıma yok.

## Dış kaynaklar (31 Ekim 2026)
- Android partial photo/video access: https://developer.android.com/about/versions/14/changes/partial-photo-video-access
- Android MediaStore RELATIVE_PATH: https://developer.android.com/reference/android/provider/MediaStore.MediaColumns
- Android Auto Backup / extraction: https://developer.android.com/identity/data/autobackup
- Google ML Kit terms/telemetry: https://developers.google.com/ml-kit/terms
- Google ML Kit data disclosure: https://developers.google.com/ml-kit/android-data-disclosure
- Kotlin Gradle plugin version compatibility: https://kotlinlang.org/docs/gradle-configure-project.html
- Kotlin 2.4.21 plugin listing: https://plugins.gradle.org/plugin/org.jetbrains.kotlin.android/2.4.21

**Kanıt sınırlaması:** Bu denetim belgeleri ve resmî çevrimiçi belgeleri karşılaştırır; testin kod üzerinde başarıldığını doğrulamaz.

**Manifest provenance:** v2.9.1/v2.9.2 listeleri eski ZIP anlık görüntülerine aittir. v2.9.3 ilk teslimi kendi [arşiv manifesti](archive/setup/PACKAGE_MANIFEST_v2_9_3.md) ile doğrulanır.
