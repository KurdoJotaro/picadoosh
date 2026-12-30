# CODEX / AGENT-WORKER BACKLOG v2.6

## PRODUCTION-MOVE-UNDO-01 karar katmanı — 2026-12-13

ST-01 nihai hedefi kullanıcı tarafından **A: `DCIM/Silinecekler/`** olarak seçildi; fotoğraf/video için ortak fiziksel klasör. B yalnız tarihsel sentetik karşılaştırmadır. Üretim Move/Undo ve release activation, ayrı uygulama/kabul ve T-14 kapıları tamamlanana kadar `OPEN/BLOCKED`; gerçek kişisel medya testi `NOT RUN`.

## ST-01 / M0-FOLDER-01 evidence — 2026-12-04

Xiaomi 14T / Android 15 üzerinde izole ST01 paketiyle A ve B hedeflerinde kontrollü sentetik JPEG/MP4 Move/Undo, uygulama iptali ve sistem reddi kullanıcı tarafından doğrulandı. Sonuçlar `docs/benchmarks/M0_FOLDER_TEST_RESULTS.md` ve ADR-0011'de kayıtlıdır. A/B üretim varsayılanı seçilmedi; kullanıcı kararı beklenir. Disposable AVD, gerçek medya/release mutation, process-death/reboot ve diğer açık negatif kapılar `NOT RUN` kalır.

**Başlangıç geliştirme planı (v2.6).** Görevlerin güncel yürütme durumu, tarihli status overlay ve kanonik `HANDOFF`/`WORKLOG` kayıtlarıyla tutulur. Tüm worker'ların görev kapsamı `AGENTS.md`, `WORKER_PROTOCOL.md`, son `HANDOFF` tarafından belirlenir; gerçek test çalıştırılmadığında `NOT RUN`.

## AI-EVALUATION-01 ölçüm katmanı — 2026-12-01

Pinned text+vision model, 33 açık lisanslı gerçek görselde disposable API35 üzerinde ölçüldü; [kanıt ve kaynaklar](AI_EVALUATION_REPORT_01.md). Doğrudan Türkçe arama yararlı örnekler verir fakat İngilizce kontrolünden zayıf ve bazı sorgularda başarısızdır. Kategori önerileri yanlış adayları içerir; bağımsız veriyle eşik/negatif örnek kuralı iyileşmesi kanıtlanmadı. F-02 görsel grup güvenilirliği, F-03 hazır kategori politikası, F-05/M0-05 ve AI-LANG-01 açık kalır; yeni model veya kullanıcı verisi politikası uygulanmadı.

## PRODUCT-COMPLETION-02 durum katmanı — 2026-12-01

`PRODUCT-COMPLETION-01` sonrasında F-14 ve F-15 aynı ürün diliminde tamamlandı. Global birleşik/kayıtlı filtreler ile kullanıcı kontrollü AI kaynak kapsamı mevcut Galeri/Akıllı/Kategoriler akışlarına bağlandı; yeni model, dependency, izin, ağ veya medya mutasyonu eklenmedi. Otomatik kanıt JVM `301/301`, disposable API35 `2/2`, debug/release/Android-test build ve lint `PASS`; gerçek model/Xiaomi `NOT RUN`. F-03, F-05/M0-05 ve AI-LANG-01 bağımsız açık düğümler olarak kalır.

## PRODUCTION-COMPLETION aday katmanı — 2026-12-03

Mevcut ürün kapsamına yeni özellik eklemeden AI runtime yaşam döngüsü ve şifreli yedek snapshot tutarlılığı sertleştirildi; LiteRT lisans/notices release paketine eklendi. `0.1.0-rc1` resmî release değildir. Otomatik kanıt JVM `305/305`, exact disposable API35 `1/1`, debug/release APK, release AAB, Android-test APK ve lint `PASS`; Actions kapalı olduğundan CI `NOT RUN`. Resmî dağıtım, signing, migration, legal/model ve açık P0/cihaz kapıları ayrı görev/insan kararları olarak kalır.

## BACKUP-PRODUCTION-01 durum katmanı — 2026-12-04 — CLOSED (USER-VERIFIED)

T-12 hibrit Keystore + bağımsız parola kurtarma zarfı, T-02 açık opt-in günlük/önemli işlem yedeği ve T-03 doğrulanmış 3 işlem + 7 günlük + 4 haftalık retention aynı metadata snapshot sözleşmesine bağlandı. Otomatik motor `.partial` yazımı, geri okuma, SHA-256 ve iki kurtarma yolunu doğrulamadan kayıt/final başarı yayımlamaz; retention yalnız exact app-owned URI+profil+digest+decrypt kanıtlı adayı siler. JVM `319/319`, debug/release/AAB/Android-test build ve lint `PASS`; exact disposable API35 Keystore/SAF instrumentation `5/5 PASS`. Kullanıcı gerçek SAF tree, otomatik yedek, negatif parola/bozulma, temiz kurulumda password-only `1 kategori + 1 karar` restore, idempotency ve reopen kalıcılığını doğruladı. PR #21 squash-merge edildi (`main=b56a6d508c7721d05cc101b86d7b9812d8109476`). Gerçek 7 günlük/4 haftalık takvim yaşlanmasıyla fiziksel prune, OEM D2D/SEC-13 ve gerçek güç kesintisi `NOT RUN`; resmî release kapısı açık.

| Sıra | ID | Görev | Bağımlılık | Çıktı/gate |
|---|---|---|---|---|
| PL | PL-UX-01 | UX-NAV-01=A, S01–S12, global arama, öneri state, izin ve recovery | Karar A | UX spec + 40 kabul vakası, BELGELENDİ |
| PL | PL-ARCH-01 | App/contracts/storage/ai sınırları, approval gate/Room state | T-01/T-13/D-05 | ADR/port sözleşmeleri, İNCELEME BEKLİYOR |
| PL | PL-MODEL-01 | Runtime, model, tokenizer, lisans/provenance finalistlerini kayıtla | P-01 | Dependency register revizyonları, REVIEW_PENDING |
| DEV | DEV-00 | READ-FIRST: belge ve salt-okunur Windows ortam incelemesi; yalnız WORKLOG/HANDOFF yazılabilir | PL docs + açık DEV-00 yetkisi | Dosya/hash/ortam kontrolü raporu; Git/SDK/Gradle/telefon/model işlemi yok |
| DEV | DEV-00B | Ayrı insan onayından sonra yerel özel Git depo hazırlığı, araç zinciri kurulumu/sürüm matrisi | DEV-00 + açık kurulum/depo yetkisi | Yerel repo, toolchain kanıtı; otomatik push ve gerçek medya erişimi yok |
| DEV | DEV-01 | 4 modül + read-only UI açılış iskeleti | DEV-00B | clean build/test; model indirme yok |
| M0 | M0-01 | MediaStore izin/katalog; sentetik medya | DEV-01 | izin ve ID/volume doğrulama |
| M0 | M0-02 | ST-01 A/B yalnız sentetik taşıma, crash/undo | M0-01, ADR-0001 | dosya hash, journal, permission, insan kararı |
| M0 | M0-03 | Şifreli metadata restore/snapshot | DEV-01 | uninstall/password-only recover, 3/7/4 |
| M0 | M0-04 | Model import/runtime benchmark ve Türkçe arama | PL-MODEL-01, DEV-01 | Prototip uygulaması `CLOSED (USER-VERIFIED)`; gerçek arşiv, Xiaomi 14T, API 35 instrumentation ve dağıtım kapıları açık |
| M0 | M0-05 | Yüz model detection/embedding/küme | M0-04 | yüz düzeltme/mahremiyet/yanlış eşleme |
| DEV | DEV-02 | Galeri-first Nav/Viewer/Search + Akıllı/Kategoriler/Kişiler routes | DEV-01, PL-UX-01 | `IMPLEMENTED — AUTOMATED PASS — USER ACCEPTANCE PENDING`; 40 vaka `DEV-02_UX_ACCEPTANCE_STATUS.md` içinde sınıflı |
| DEV | DEV-03 | Öneri grid/kategori/kişiler AI özellikleri | M0-04/05, DEV-02 | F-02/03/04/05/12/13 doğrulama |
| DEV | DEV-04 | Taşıma (onay kapılı), yedek, tanı, widget | M0-02/03, DEV-02 | T-01..T-14 P0 testleri |
| QA | QA-01 | Gerçek Xiaomi 14T aşamalı kabul | önce sentetik | T-14, P0, 12k read-only ve heat tests |

## Güncel yürütme durumu — 2026-11-07

- **DEV-02:** PR #7 ile `main`e merge edilmiştir. Galeri-first navigasyon, Akıllı arama rotası ve dürüst Kategoriler/Kişiler placeholder'ları kullanıcı tarafından API35'te doğrulandı; Ayarlar geri dönüşü, process recreation ve yürütülmemiş instrumentation kapıları kendi kayıtlarında açık kalır.
- **M0-04:** Yerel arama uygulama/prototipi `CLOSED (USER-VERIFIED PASS)`: kullanıcı sonuç görünürlüğü, fotoğrafı açma ve Galeri'ye dönüşü doğruladı. Bu, gerçek fotoğraf arşivi relevance kabulü değildir. Xiaomi 14T/ARM64 performansı, bu sonuç-rendering değişikliğinin API 35 instrumentation yürütmesi, dinamik ağ/uzun süreli ısı-pil ve dağıtım/lisans kapıları açık kalır. 39 onaylı karar ve açık `AI-LANG-01` değişmedi.
- **AI-SEARCH-QUALITY-01:** PR #8 ile `main`e merge edilmiştir. Cosine sırası/skoru UI'ya taşındı ve bounded katalog filtresi kalıcı indeksi silmeyecek biçimde fail-safe yapıldı. Kullanıcı bazı sorgularda doğru, `kedi/köpek` sorgularında yanlış ve genişletilmiş listede alakasız/kopya sonuçlar gördü; kalite optimizasyonu sonraki sürüme ertelendi. Exact API35 beş-sorgu probe'u `NOT RUN`; gerçek arşiv kalite PASS değildir.
- Bu DAG/model kaydındaki M0-04, yerel AI arama görevidir. `PROJECT_PLAN.md` §22.3'te eski numaralandırmayla M0-04 diye etiketlenen yedek/kurtarma P0 gereksinimi bu kapanışın kapsamı dışındadır ve yürürlükte kalır.
- **Ürün önceliği:** Aşağıdaki 2026-11-07 product-first katmanı eski genel sıraya göre yürütüm önceliğidir. Önce büyük arşiv temeli, sonra yüz modelinden bağımsız DEV-03, ardından DEV-04 ve gerçek cihaz kabulü gelir. `M0-05` açık/engelli kalır; F-05 kapsam değişikliği insan kararı olmadan yapılamaz.

## Product-first yürütüm katmanı — 2026-11-07

Her satır tek kabul çıktısı üretir; bağımsız parçalar gereksiz yere M0-05'e bağlanmaz.

| Sıra | ID | Bağımlılık | Tek kabul çıktısı | Durum |
|---:|---|---|---|---|
| A | `ARCHIVE-SCALE-01` | M0-01, DEV-02, PR #8 | API35 sentetik 500+ katalogda tamamlanabilir sayfalama, restart devamı ve eksik pencere nedeniyle indeks silmeme kanıtı | `CLOSED / PR #10 MERGED` |
| A2 | `ARCHIVE-SCALE-02` | A, M0-04 | 10k türetilmiş embedding için atomik/checkpointli kalıcılık, reopen ve cosine arama; eksik katalogda prune yok | `MERGED / USER ACCEPTANCE RECORDED IN PR #11` |
| B1 | `DEV-03A-PROPOSALS-CATEGORIES` | A, M0-04, DEV-02 | Bağımsız kategori kapsamı; seçili öneri grid'i; atomik insan kabul/ret kararlarının restart/model-space değişiminde korunması; medya mutasyonu sıfır. F-03 hazır taksonomi ayrı karar kapısıdır. | `PR #12 MERGED / F-03 BLOCKED-DEFERRED` |
| B2 | `DEV-03B-PEOPLE-F05` | M0-05 kabul edilebilir model/provenance/mahremiyet, B1 | Sentetik kişi kümesinde yanlış birleştirme/bölme ve kullanıcı düzeltmesi cihaz kanıtı | `BLOCKED` |
| C1 | `DEV-04A-MOVE-UNDO-UX` | M0-02, DEV-02 | Yalnız sentetik öğede uygulama+OS onayı, ret, UNKNOWN ve undo uçtan uca UI kabulü | `CLOSED (USER-VERIFIED) / PR #14 MERGED / 276 JVM PASS / API35 AUTOMATED+GUI PASS`; gerçek medya/release/Xiaomi/process-death QA `NOT RUN` |
| C2 | `DEV-04B-BACKUP-RECOVERY-UX` | M0-03, PL-CRYPTO-01, DEV-02 | Uninstall/reinstall sonrası SAF yedeği+parolayla sentetik metadata restore; yanlış parola/bozuk dosya fail-closed | `CLOSED / 270 JVM PASS / API35 7/7 PASS / SAF USER-VERIFIED / PR #13 MERGED`; gerçek uninstall/reinstall ve OEM/process-death QA `NOT RUN` |
| C3 | `DEV-04C-CONTROLS-DIAGNOSTICS-WIDGETS` | DEV-02; ilgili C1/C2 rotaları | Release'te ayarlar/tarama/tanı ve üç güvenli widget; medya mutasyonu ve hassas veri sızıntısı sıfır | `CLOSED (USER-VERIFIED) / 286 JVM PASS / API35 2/2 PASS / PR #15 MERGED` |
| D | `QA-01-XIAOMI-ACCEPTANCE` | A, B1, C1-C3; B2 veya kullanıcı kapsam kararı | Disposable Android 15 sentetik mühendislik matrisi ve Xiaomi 14T salt-okunur cihaz kabulü | 12k fiziksel sentetik katalog ve Xiaomi 14T 13.587 öğe sayımı/Galeri/widget `PASS`. Tam fiziksel arşiv gezintisi, OEM D2D ve diğer release kapıları [QA-01 raporunda](QA-01_ACCEPTANCE_REPORT.md) ayrı izlenir. |
| E | `AI-OPT-01` | Ürün akışları + QA ölçümü | Sabit gold set/cihaz bütçesinde alternatif model ve relevance ölçümü; kullanıcı etiketleri korunur | `DEFERRED` |

`DEV-03B` engelliyken dahili önizleme üretilebilir fakat F-05 tamamlanmadan veya kullanıcı açık kapsam değişikliği vermeden resmî `v0.1` ilan edilemez (`USER_DECISION_REQUIRED`). 39 karar, P0 ve açık `AI-LANG-01` değişmez.

## Bağımlılık ve ekrana özel güvenlik
- `:app` yalnız UI + onay göstergeleri; `:feature:ai` yalnız embedding/öneri; `:core:storage` move journal/izin/backup; `:core:contracts` dar portlar.
- S01/S02/S03/S04/S06/S07/S08/S09/S10 temel okuma/metadata; S11 move/undo yalnız human approval gate; T-01'in tek uygulanabilir mutasyon yolu.
- Akıllı sekmesi AI'nin galeri açılışını veya medya yazımını bloke etmesine izin vermez.
- Kullanıcının mevcut F/T/D kararını değiştirmek için worker yalnız ADR önerir, otomatik uygulamaz.

## Handoff kontrolü
1. Worker kimliği, task ID, izin verilen dosyalar.
2. Başlangıç repo durumu + son worklog/handoff.
3. Kod belgesel taslak / uygulandı / test edildi ayrımı.
4. Test komutu/kanıt/çıktı, `NOT RUN` dürüstlüğü.
5. P0 güvenlik kapısı ve bekleyen insan onayı.
6. Değiştirilen dosyalar ve sonraki worker'ın ilk adımı.

## v2.7 ek bağımlılıklar / kapılar (önceki görevler korunur)

- `PL-MODEL-02`: model, tokenizer, preprocess, image/text pairing ve hash+license manifestini tamamla; `BLOCKED` ağırlıkları projeye alma. `DEV-03` bundan önce release-eligible değil.
- `PL-CRYPTO-01`: Keystore+password wrapping ve bağımsız uninstall/reinstall restore işini ADR-0008 ile güvenli tasarla, security review.
- `M0-PRIVACY-01`: Android Auto Backup + data extraction/Google Drive/D2D davranışı Xiaomi'de test; `SEC-13` olmadan yerel gizlilik doğrulanmış sayılamaz.
- `M0-FACE-01`: iki yüz embedding adayının köken/lisans/kullanım izni, kaynak RAM/kalite, yanlış eşleme ve düzeltme UX; lisanslı model yoksa kullanıcı karar kapısı.
- `M0-PORT-01`: Android 16+ WorkManager kotası ve yeni platform taşıma testleri; minSdk 35 kararını değiştirmez.

**Fark:** F-07 video AI ertelenmiş; video envanteri ve temel klasör/taşıma destek kapsamı korunuyor.


### v2.8 ek bağımlılık — AI-LANG-01 (teknik seçenek AÇIK; v2.9 düzeltmesi)
- `PL-AI-LANG-01`: ADR-0009 ve model/tokenizer/license manifest; **belge düzeyinde**, kod yazımı yok.
- `DEV-01` clean build ve güvenlik tabanı tamamlandıktan sonra, `M0-AI-LANG-01` A/B/C kalite; `M0-AI-LANG-02` ağ kapalı/USB modeli; `M0-AI-LANG-03` RAM/ısı/latency; `M0-AI-LANG-04` model yok/fallback; `M0-AI-LANG-05` manuel etiketleri koruyan yeniden indeksleme.
- `AI-SEARCH-IMPLEMENT` somut model+translator+runtime kararından **sonra**; Android ve AI gerçek testleri henüz yapılmadı.

### v2.9.1 DEV-00 yetki uyumu (denetim düzeltmesi)

Bu belgedeki `DEV-00` satırı v2.9.1'de **salt-okunur ortam/plan devri** olarak daraltılmıştır. Git kurulumu ve araç zincirini kilitleme **DEV-00B** adlı ayrı, insan onaylı göreve taşınmıştır. `DEV-01` için gereken repo ve derleme altyapısı DEV-00B çıktısıdır. Eski DEV-00 tanımlarını geniş izin olarak yorumlamayın. Bu düzeltme ürünün 39 insan kararını veya M0 güvenlik kapılarını değiştirmez.

## v2.9.3 kanonik görev adı açıklaması
Eski iş planındaki `DEV-00` adı altında geçen Git init / Gradle clean build / CI veya iskelet oluşturma eylemleri **tarihsel taslaktır; yürürlükte değildir**. Güncel sıralama: `DEV-00 = READ-FIRST` (belge ve salt-okunur ortam inceleme; yalnız handoff/worklog yazabilir) → `DEV-00B = ayrı insan onayıyla araç/depo hazırlığı` → `DEV-01 = ilk kod ve temiz derleme`. Herhangi bir tarihsel satır bu kuralla çelişirse yürürlükteki `AGENTS.md` ve güncel karar dosyası önceliklidir. İlk oturum promptu [tarihsel kurulum arşivindedir](archive/setup/CODEX_DEV00_FIRST_PROMPT.txt).
