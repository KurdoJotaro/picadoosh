# Picadoosh — Yerel Akıllı Galeri

**Kesin proje kimliği:** Uygulama adı `Picadoosh`, private GitHub depo adı `picadoosh`. Yerel çalışma dizini değişmez. DEV-01 yerel geliştirme kimliği olarak namespace ve Android `applicationId` değeri `io.github.kurdojotaro.picadoosh` seçilmiştir. Bu isim kararı mevcut 39 ürün/teknik seçenek kararının sayısını veya içeriğini değiştirmez.

**Sağlayıcıdan bağımsızdır.** AI, insan veya otomasyon worker aynı kurallarla çalışır. Herhangi bir model/IDE/marka için zorunlu özel dosya yoktur. Yerel Git deposu ve dört modüllü Android iskeleti hazırlanmıştır; çalışır orchestrator veya CI yoktur.

## Android iskeleti

- Modüller: `:app`, `:core:contracts`, `:core:storage`, `:feature:ai`.
- Araç zinciri: AGP `9.5.0`, Gradle `9.6.0`, AGP built-in Kotlin/Compose compiler `2.2.10`, Compose BOM `2026.06.01`.
- Android: `minSdk=35`, `compileSdk=35`, `targetSdk=35`; Java/Kotlin bytecode hedefi 17.
- `:app` üç modülü birleştirir; `:core:storage` ve `:feature:ai` yalnız `:core:contracts` yönüne bağımlıdır.
- Galeri, Android’in fotoğraf, video ve seçili medya okuma izinlerini kullanır. Manifest internet izni istemez. Sistem yedeği ve D2D kuralları uygulama verisini dışlar. OEM aktarım davranışı için cihaz doğrulaması gerekir.

Yerel SDK yolu `local.properties` dosyasında tutulur ve Git'e eklenmez. Temel doğrulama komutları:

```powershell
.\gradlew.bat projects
.\gradlew.bat :core:contracts:testDebugUnitTest :app:assembleDebug
```

## Doğru kaynak sırası

1. `AGENTS.md` (kanonik çalışma kuralları)
2. `docs/PROJECT_PLAN.md` (36 onaylı F/T/D kararı ve P0 ilkeleri)
3. `docs/WORKER_PROTOCOL.md` (görev, rol, handoff ve kayıt sözleşmesi)
4. `docs/AGENT_HANDOFF.md` ve `docs/AGENT_WORKLOG.md` (son durum / geçmiş)
5. `docs/WORKER_REGISTRY.md` ve ilgili `docs/adr/`

## Kullanım

- Repo kurulduğunda paketi köke yerleştir. Her worker başlamadan önce kaynakları **fiilen okuduğunu** doğrulasın.
- Görev kartında `worker_id`, `task_id`, kapsam, izinler, kabul kriteri, test ve sahiplik alanları zorunlu olsun.
- Her mantıksal değişiklik için `AGENT_WORKLOG` kaydı ve görev sonunda `AGENT_HANDOFF` güncellemesi oluşturulsun.
- Yalnız incelenen/gerçekten çalıştırılan testler PASS/FAIL; diğerleri NOT RUN olsun.
- Paralel çalışma branch/worktree sahipliği olmadan açılmasın; onaylı F/T/D kararları worker tarafından değiştirilemesin.
- Model/IDE uyum dosyaları yalnız ihtiyaç oluşursa, kanonik belgelere işaret eden **isteğe bağlı köprü** olarak yerel hazırlanabilir.

## Sıradaki somut görev

`DEV-01`: Dört modüllü Android/Compose iskeletinin yerel derleme ve test kanıtını tamamlayıp insan incelemesine sunmak. Sonraki geliştirme aşamaları ayrıca onay gerektirir.


**v2.3:** Also read `docs/PLANLAMA_CODEX_HAZIRLIK_v2_3.md`; proposed components are NOT approved implementation choices.


**v2.4:** Kullanıcının ST-01=C kararı eklendi: iki fiziksel `Silinecekler` yerleşimi M0 gerçek cihaz/sentetik medya testlerinde karşılaştırılacak. Varsayılan klasör **henüz seçilmedi**. Karar için `docs/adr/ADR-0001-SILINECEKLER-TEST-STRATEGY.md` ve `docs/SILINECEKLER_M0_TEST_PROTOKOLU_v2_4.md` okunmalı. Android testleri çalıştırılmadı.


**v2.5 — DIST-01=A:** Başlangıçta yalnız kişisel kullanım; repo için **geçici private güvenlik varsayımı**, public release ve mağaza yayını hedef değil. Kendi uygulama lisansı henüz seçilmedi. Her worker `docs/LICENSE_AND_DISTRIBUTION_POLICY_v2_5.md`, `docs/DEPENDENCY_REGISTER.tsv`, `docs/UX_ACCEPTANCE_MATRIX_v2_5.md` ve `docs/PLAN_COMPLETION_GATES_v2_5.md` okumalı. Bütün F/T/D kararları, ST-01=C ve test kapıları korunur. Bu ZIP bir Android proje deposu değildir.


**v2.6 — UX-NAV-01=A:** Cold start Galeri olarak onaylandı. `docs/UX_NAVIGATION_SPEC_v2_6.md` galeri merkezli bilgi mimarisini, `docs/UX_ACCEPTANCE_MATRIX_v2_6.md` UX-01..40 kabul senaryolarını, `docs/ARCHITECTURE_UX_BOUNDARIES_v2_6.md` P0 UI→move sınırlarını, `docs/CODEX_TASK_DAG_v2_6.md` görevleri içerir. Dört sekme tasarım önerisidir, yeni kullanıcı kararı değildir. Henüz Kod/Android kurulum, test, CI veya Git repo yok. 39 kullanıcı kararı korunur.

**v2.6 teknik ek:** `docs/adr/ADR-0004..0006`, `docs/M0_EXPERIMENT_AND_QUALITY_GATES_v2_6.md` ve gizlilik/geri yükleme sınırlarına bakın. Bunlar teknik PROPOSED belgeleridir, çalışır kod değildir.

**Model/lisans kaydı:** `docs/DEPENDENCY_REGISTER.tsv` yalnızca `REVIEW_PENDING` adayları içerir; otomatik paket/model indirmesi için izin değildir.

### v2.7 planlama eki
`docs/MODEL_ARCHITECTURE_AND_SECURITY_AUDIT_v2_7.md`, `docs/MODEL_BUNDLE_CONTRACT_v2_7.md`, `docs/SECURITY_ACCEPTANCE_MATRIX_v2_7.md`, `docs/PLAN_COMPLETION_GATES_v2_7.md`, `docs/adr/ADR-0007*` / `ADR-0008*` eklendi. Yeni insan kararı yok: 39 onaylı karar korunur. Kod, gerçek derleme, cihaz, model veya taşıma testi yapılmadı.


### v2.8 planının v2.9 ile düzeltilen AI-LANG-01 kaydı (teknik seçim açık)
Türkçe UI şimdilik korunur; teknik model dili A/B/C olarak seçilmemiştir. Çok dilli doğrudan TR ile çevrimdışı TR→EN+EN CLIP arama yolu gerçek Xiaomi benchmarkında kıyaslanır; EN kontrol sorgusu laboratuvar karşılaştırma koludur. Yeni kanonik dosyalar: `docs/AI_LANGUAGE_AND_BENCHMARK_v2_8.md`, `docs/AI_LANGUAGE_BENCHMARK_MATRIX_v2_8.tsv`, `docs/adr/ADR-0009-LANGUAGE-INDEPENDENT-SEARCH.md`, `docs/PLAN_COMPLETION_GATES_v2_8.md`. `docs/DEPENDENCY_REGISTER.tsv` içine 3 aday eklendi; hepsi REVIEW_PENDING. Kullanıcı kod yazılmasını henüz istemedi; tüm gerçek testler NOT RUN.


### v2.9 — düzeltme ve ilk oturum devri
**39 onaylı seçenek kararı**. AI-LANG-01 yöntem tercihi kayıtlı ama A/B/C sonuç seçilmemiş. Kanonik karar listesi `docs/CURRENT_DECISIONS_v2_9.md`; çelişki kayıtları `docs/CONFLICT_AUDIT_v2_9.md`; görev/sınır `docs/CODEX_FIRST_SESSION_RUNBOOK_v2_9.md`; güncel kapanış `docs/PLAN_COMPLETION_GATES_v2_9.md`. Henüz kodlama izni, Git repo, build, kurulum veya telefon testi yok.

## v2.9.1 — Denetlenmiş Codex devri (güncel)

**ÖNCE BU SÜRÜMÜ KULLAN:** `docs/HANDOFF_END_TO_END_AUDIT_v2_9_1.md` dosyası ZIP/handoff denetimi ve düzeltmeleri içerir. İlk, tek kopyalanacak Codex mesajı kökteki **`CODEX_DEV00_FIRST_PROMPT.txt`** içeriğidir. İlk oturum salt-okunur inceleme ve yalnız `docs/AGENT_WORKLOG.md` / `docs/AGENT_HANDOFF.md` güncelleme yetkisiyle sınırlıdır; **DEV-00 Git/SDK/Gradle kurulumu veya uygulama kodlama görevi değildir.** Bunlar `DEV-00B` ve `DEV-01` için daha sonra ayrı izinle yapılır.

`docs/PACKAGE_MANIFEST_v2_9_1.md` ilk teslim anı hash listesidir: WORKLOG/HANDOFF değişirse önceki hash'lerin değişmesi normaldir. Listelenen kaynak dosyalarını DEV-00 güncellemesinden **önce** doğrula. `docs/PROJECT_PLAN.md` içindeki PRD/SRS/SECURITY/TEST_PLAN/RISKS/DEPENDENCIES/USER_GUIDE veya `docs/research`, `docs/benchmarks` gibi henüz bulunmayan yollar **gelecek geliştirme çıktısıdır**. `docs/adr/` mevcut ADR dizinidir. Daha eski görev satırları veya tarihsel notlar güncel yetkiyi genişletemez.

## v2.9.3 denetim sonrası başlangıç
Yeni teslimde önce `START_HERE_v2_9_3.md` ve `docs/AUDIT_TRIAGE_v2_9_3.md` okunmalıdır. Tarihsel `DEV-00 build/repo` ve `40. karar` kayıtları yürürlükten kalkmıştır. İlk prompt pakette bulunur, geliştirme/telefon yetkisi vermez.
