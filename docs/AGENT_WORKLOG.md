# AGENT WORKLOG — Eklemeli değişiklik ve karar günlüğü

> Her mantıksal değişiklik/görev için kayıt ekleyin. Eski kayıtları yeniden yazmayın; yanlış girişe yeni düzeltme kaydı ekleyin. Bu dosya Git ile sürümlenecek. Kayıtların **karar özeti** ham özel akıl yürütme zinciri değildir.

## Kayıt 0001 — 2026-10-31 — DOC-GOV-001

- **worker_id / rol / execution_mode (model bilgisi isteğe bağlı): OpenAI ChatGPT / ChatGPT / GPT-6 (belge hazırlama)
- **Rol:** Proje planlama ve yönetişim tasarımı
- **Durum:** Dokümantasyon şablonu hazır; canlı Git deposuna entegre değil
- **Değişenler:** Ana plan v1.9; `AGENTS.md`; `docs/AGENT_HANDOFF.md`; `docs/AGENT_WORKLOG.md`; `docs/AGENT_TASK_TEMPLATE.md`; `docs/adr/ADR_TEMPLATE.md`; `CLAUDE.md`; `GEMINI.md`; `.github/copilot-instructions.md`
- **Karar gerekçesi:** Kullanıcının başlangıçtan itibaren Clean Code ve ajanlar arası ortak talimat + atıflı devir teslim talebi.
- **Etkilenen gereksinim:** D-05 (modül mimarisi), D-07 (test otomasyonu), P0 ilkeleri. Onaylı F/T/D kararları değiştirilmedi.
- **Test / doğrulama:** Belge ve ZIP yapısal/bütünlük kontrolü `PASS`; Android/Gradle `NOT RUN`.
- **Git branch/commit/PR:** Yok; dosyalar şablon olarak üretildi.
- **Risk:** Her ajanın otomatik yönerge okuduğu varsayılamaz; ilk oturumda doğrulanmalı.
- **Sonraki adım:** Dosyaları gerçek repo köküne al, Git geçmişini başlat ve ilk ajana okuma kontrolü yaptır.

---



## Kayıt 0002 — 2026-10-31 — DOC-GOV-002

- **worker_id / rol:** `worker-doc-002` / belge ve yönetişim güncelleme
- **Kimlik bilgisi:** model veya araç kimliği protokolün şartı değil; gerekirse meta veri olarak saklanır.
- **Durum:** Taslak paket hazır; gerçek Git deposu yok.
- **Değişenler:** `AGENTS.md`, `docs/PROJECT_PLAN.md` (v2.0), `docs/WORKER_PROTOCOL.md`, `docs/WORKER_REGISTRY.md`, `docs/AGENT_HANDOFF.md`, `docs/AGENT_WORKLOG.md`, görev şablonu, README. Markalı adapter dosyaları yeni paketten çıkarıldı.
- **Gerekçe:** Kullanıcı tüm worker'ların aynı sağlayıcıdan bağımsız protokole uymasını istedi. İnsan onaylı 36 F/T/D kararı değiştirilmedi.
- **Testler:** Dosya yapısı, ana referanslar ve ZIP bütünlük doğrulaması `PASS`; Android/Gradle testleri `NOT RUN`.
- **Git/PR:** Yok.
- **Sonraki iş:** G1 derleme araç zinciri sürümlerini resmî uyumluluk kaynaklarıyla doğrula ve temel örnek derlemeyi gerçekleştir.

## Yeni kayıt şablonu — kopyalayıp doldurun

### Kayıt NNNN — YYYY-MM-DD HH:MM (TZ) — TASK-ID

- **worker_id / rol / execution_mode (model bilgisi isteğe bağlı):
- **Rol / oturum:**
- **Durum:** araştırma | öneri | uygulandı | test edildi | onay bekliyor
- **Değişen dosyalar:**
- **Neden / karar özeti:**
- **İlgili F/T/D ve ADR:**
- **Test komutları ve sonuç:** PASS | FAIL | NOT RUN (gerçek kanıtla)
- **Branch / commit / PR:**
- **Açık riskler / bekleyen karar:**
- **Sonraki adım:**


### 2026-10-31 / worker_id: planning-research-assistant / role: research-reviewer
- Değişiklik: yeni R-06..R-13 kanıt tablosu, kaynak repo ve model ağırlığı lisans ayrıştırması, M0 risk/deney matrisi eklendi.
- Gerekçe: Codex implementasyonu öncesi model lisansı ve MediaStore güvenlik risklerini netleştirmek.
- Değişenler: docs/PROJECT_PLAN.md, docs/RESEARCH_DECISION_NOTES.md, docs/OPEN_SOURCE_AI_AUDIT_v2_2.md, docs/AGENT_HANDOFF.md, docs/AGENT_WORKLOG.md.
- Test: belge bütünlüğü/zip kontrol; uygulama testi YAPILMADI.
- Git commit: yok. İnsan onayı: bekleniyor.


## 2026-10-31 v2.3 | worker_id=planning-research-assistant | commit=none
Research/planning only: source-verified Android media common DCIM directory, modeled AI model pairing, provisional toolchain, UI state machine, backup/restore and Codex backlog. No automated tests executed; no device/media written. User choice pending for physical Silinecekler target.


### Kayıt v2.4 — 2026-10-31 — ST-01 / PL-03
- **worker_id:** `planning-architecture` (model/sağlayıcı kimliği normatif değil)
- **rol:** planlama, teknik güvenlik ve test stratejisi
- **insan kararı:** ST-01=C; A/B fiziksel Silinecekler hedefleri karşılaştırılacak; varsayılan **AÇIK**.
- **değişen dosyalar:** `docs/PROJECT_PLAN.md`, `docs/SILINECEKLER_M0_TEST_PROTOKOLU_v2_4.md`, `docs/adr/ADR-0001-SILINECEKLER-TEST-STRATEGY.md`, `docs/AGENT_HANDOFF.md`, `docs/AGENT_WORKLOG.md`, `README.md`.
- **gerekçe:** T-01 hedef yolu Android medya sınırlarına ve kullanıcı tercihine bağlı; otomatik varsayılan seçmek hatalı olur.
- **kanıt:** Android resmî API ve medya izin dokümanları; test matrisi tasarımı; gerçek cihaz sonucu **YOK**.
- **test:** belge/ZIP integrity `PASS` (üretim sonrası); Kotlin/Android/telefon `NOT RUN`.
- **commit/PR:** yok.
- **sonraki görev:** açık kaynak dağıtım stratejisi ve lisans kararı; sonra PL-03 son güvenlik UX kabul koşulları.


### Kayıt v2.5 — 2026-10-31 — DIST-01/PL-LICENSE-01
- **worker_id:** `planning-licensing-worker`; **role:** planning/license/security; **commit:** none.
- **insan kararı:** DIST-01=A **ONAYLI**; başlangıçta yalnız özel kullanım, public release/mağaza yok. Repo private geçici güvenlik varsayımı; kendi lisansı UNDECIDED.
- **değişiklik:** docs/PROJECT_PLAN.md v2.5; lisans/bağımlılık politikası, bağımlılık kayıt şablonu, ADR-0002, UX/kapanış matrisleri, AGENTS/README/HANDOFF.
- **gerekçe:** Kişisel kullanım ile kamuya dağıtımın hukuki koşullarını ayır; bilinmeyen model ve kod lisansını otomatik izin sayma; future release seçeneğini kapatma.
- **kaynak:** GNU GPL FAQ, Apache Foundation FAQ, choosealicense, Gradle dependency docs, GitHub repo visibility docs.
- **testler:** Belgeler ve ZIP yapısı kontrolü yalnız bu paket üretiminde; Android, Gradle, gerçek Xiaomi, CI `NOT RUN`.
- **sonraki iş:** Model/weights/tokenizer revizyonları bazında lisans registry; UX/ADR boşluklarının son planlama incelemesi.

### Kayıt v2.6 — 2026-10-31 — UX-NAV-01 / PL-UX-01
- **worker_id/rol:** `planning-ux-architecture` / planlama, navigasyon ve güvenlik sözleşmeleri.
- **İnsan kararı:** A = başlangıç galeri, AI/kategori/kişi ayrı erişilebilir. **ONAYLI**; 4 tab/tema/etiket yalnız `DRAFT`.
- **Değişenler:** `AGENTS.md`, `README.md`, `docs/PROJECT_PLAN.md`, `docs/UX_NAVIGATION_SPEC_v2_6.md`, `docs/UX_ACCEPTANCE_MATRIX_v2_6.md`, `docs/ARCHITECTURE_UX_BOUNDARIES_v2_6.md`, `docs/PLAN_COMPLETION_GATES_v2_6.md`, `docs/CODEX_TASK_DAG_v2_6.md`, `docs/adr/ADR-0003-GALLERY-FIRST-START.md`, `docs/AGENT_HANDOFF.md`, `docs/AGENT_WORKLOG.md`.
- **Gerekçe:** Galeri-first cold start ile güvenli AI/öneri/taşıma iş akışlarını, eksik model/izin durumlarını ve Back/state restore sınırlarını netleştirmek.
- **Kaynaklar:** Android NavigationBar/gesture/save state resmî dokümanları; kaynak URL'leri UX şartnamesinde.
- **Test:** İçerik/ZIP yapısal denetimi (paket üretimi sonunda); Kotlin/Android/emülatör/telefon/AI/CI `NOT RUN`.
- **Commit/PR:** Yok; **açık konular:** model/tokenizer revizyon lisansı, G1 toolchain, nihai fiziksel hedef M0 sonrası, tema ve alt nav yalnız öneri.
- **Sonraki iş:** PL-MODEL-01, PL-ARCH-01, PL-G1-01; kullanıcı 'kod yaz' demeden geliştirmeye geçme.

### Ek kayıt v2.6 — PL-ARCH-01/M0-PLAN
- **worker_id:** planning-ux-architecture; ADR-0004/0005/0006 ve M0 kalite kapıları belge taslağı olarak eklendi.
- **Gerekçe:** Model değişiminde kullanıcı verisinin korunması, şifreli yedeğin uninstall sonrası kurtarılması ve MediaStore kimlik belirsizliğinin P0 olarak tanımlanması.
- **Test:** Doküman/ZIP bütünlüğü doğrulanabilir; Android/cihaz/ML `NOT RUN`; commit yok.

### Ek kayıt v2.6 — PL-MODEL-01 (yalnız aday manifest ön doldurma)
- **worker_id:** planning-ux-architecture; 7 CODE/MODEL/PLATFORM aday satırı `docs/DEPENDENCY_REGISTER.tsv` içerisine `REVIEW_PENDING` statüsünde işlendi.
- **Kanıt sınırı:** Upstream revision SHA, artefact hash, yerel cihaz testi, lisans transitive ve model weights kullanım hakkı tamamlanmadı; **hiçbir bağımlılık ALLOWED statüsüne yükseltilmedi.**
- **Kod, Gradle, Android, cihaz ve ML testleri:** `NOT RUN`; commit yok.

### Kayıt v2.7 — 2026-10-31 — PL-MODEL-01/PL-ARCH-01/PRIVACY-01
- **worker_id / rol:** `planning-model-security` / araştırma ve güvenlik planlaması.
- **Değişiklikler:** `docs/PROJECT_PLAN.md`, `docs/MODEL_ARCHITECTURE_AND_SECURITY_AUDIT_v2_7.md`, `docs/MODEL_BUNDLE_CONTRACT_v2_7.md`, `docs/SECURITY_ACCEPTANCE_MATRIX_v2_7.md`, `docs/PLAN_COMPLETION_GATES_v2_7.md`, `docs/DEPENDENCY_REGISTER.tsv`, `docs/adr/ADR-0007*`, `docs/adr/ADR-0008*`, AGENTS, README, HANDOFF ve DAG.
- **Gerekçe:** TR encoder eşleşmesi, weights lisansı, yüz kimlik grubuna model ihtiyacı, Android Auto Backup riskleri, AGP9/Kotlin ve WorkManager portability.
- **Kaynak:** `MODEL_ARCHITECTURE_AND_SECURITY_AUDIT_v2_7.md` bölüm 2.
- **Testler:** paket zip/belge bütünlük doğrulaması yapılacak; Android/Gradle/AI/Xiaomi/backup/CI **NOT RUN**.
- **Commit/PR:** yok. Yeni insan kararı: yok (39 korunur).
- **Sonraki görev:** planlama kapanış + gerçek Codex DEV-00 smoke build, model ve privacy M0 gate; yazılım geliştirmeye ancak insan 'başla' derse geç.


### 2026-10-31 — AI-LANG-01 / PL-AI-LANG-01 — v2.8
- `worker_id=planning-language-architecture`; rol: araştırma, ürün kararı kaydı ve benchmark planlama; `commit=none`; kaynak: kullanıcı AI-LANG-01 için deneyle optimumu seçme talimatı (v2.9 düzeltmesi; A/B/C onayı yok).
- Önceki 39 karar korunarak 40. karar kaydedildi. Türkçe UI ≠ AI model dili; hybrid benchmark A/B/C, isteğe bağlı D, model/translator mismatch ve offline risk kontrolleri eklendi.
- Değişen dosyalar: AGENTS.md, README.md, docs/PROJECT_PLAN.md, docs/AI_LANGUAGE_AND_BENCHMARK_v2_8.md, docs/AI_LANGUAGE_BENCHMARK_MATRIX_v2_8.tsv, docs/adr/ADR-0009-LANGUAGE-INDEPENDENT-SEARCH.md, docs/PLAN_COMPLETION_GATES_v2_8.md, docs/DEPENDENCY_REGISTER.tsv, docs/AGENT_WORKLOG.md, docs/AGENT_HANDOFF.md. Dışarıda konsolide v2.8 ve benchmark/kapanış dosyaları.
- Kaynaklar: Sentence-Transformers model kartları, Helsinki-NLP OPUS-MT model kartı ve Google ML Kit on-device translation docs; bağlantılar benchmark belgesinde.
- Test: plan/dosya/ZIP tutarlılık denetimi bu paket üretiminde; **Android/Gradle/model inference/cihaz/ML Kit offline/telefon/CI NOT RUN**. Commit/PR yok.
- Sonraki: Codex'e geçmeden model lisans ve manifest revizyon kanıtı; gerçek build/benchmark M0; no silent SDK/model imports/downloads.


## 2026-10-31 — PL-AUDIT-01 (v2.9 karar ve devir tutarlılığı)

- `worker_id=planning-consistency-audit`; `role=planning/review`; `git_commit=none`; kaynak: kullanıcının son net AI-LANG-01 yönlendirmesi (teknik seçenek belirsiz).
- Değişiklik: `AI-LANG-01=A` yanlış kayıtları düzeltilerek 39 onaylı seçenek kararı ve ayrı yöntem talimatı ayrıştırıldı; plan, ADR, handoff, README, AGENTS, benchmark belgeleri tutarlı hâle getirildi. Yeni CURRENT_DECISIONS / CONFLICT_AUDIT / CODEX_FIRST_SESSION_RUNBOOK / PLAN_COMPLETION_GATES eklendi.
- Testler: paket üzerinde statik içerik, tutarlı sayı ve ZIP CRC+hash doğrulaması `PASS`; Android/CI/AI/telefon/Gradle `NOT RUN`.
- Sonraki iş: yalnız kullanıcı geliştirme yetkisi verdikten sonra DEV-00.

### 2026-10-31 / PL-AUDIT-02 / planning-final-handoff-audit
- İş: Orijinal v2.9 teslim paketinin uçtan uca statik kontrolü; 44 ZIP dosyası, 43 manifest hash'i, 39 karar kimliği, dış belge kopya eşitlikleri, DEV-00 görev/yetki uyumu.
- Belgeler: README, CODEX_TASK_DAG_v2_6, CODEX_FIRST_SESSION_RUNBOOK_v2_9, AGENT_HANDOFF, AGENT_WORKLOG; yeni HANDOFF_END_TO_END_AUDIT_v2_9_1, CODEX_DEV00_FIRST_PROMPT ve yeni teslim manifesti.
- Gerekçe: Eski DAG'ın DEV-00 yetki çelişkisini gidermek; ilk promptu ZIP içinde tek pakette toplamak; manifestin değişmez ilk anlık görüntü olduğunu açıklamak.
- Statik denetim: PASS (yerel ZIP ve dosyalar); Android/Gradle/Xiaomi/AI/backup/CI: NOT RUN. Commit/PR: none. Sonraki görev: DEV-00 / READ-FIRST (yalnız açık yetkiyle).

### ERRATA / RECONCILIATION — 2026-10-31, worker_id=independent-audit-triage, task_id=AUDIT-TRIAGE-v2.9.3
Önceki tarihsel kayıtta yer alan “40. karar kaydedildi” ifadesi hatalıydı. Yürürlükte **39 onaylı seçenek kararı** bulunmaktadır. `AI-LANG-01` çözüm rotası A/B/C seçilmemiş; yöntem/benchmark ilkesi onaylanmış, teknik seçim AÇIK'tır. Önceki satır, audit traceability için değiştirilmedi; bu errata güncel yorumdur. Kaynak: bağımsız red-team raporu; test `NOT RUN`.

### Kayıt DEV-00 — 2026-10-31 15:31 (+03:00, Europe/Istanbul) — DEV-00 / READ-FIRST

- **worker_id / rol / execution_mode:** `codex-root-dev00-20261031` / READ-FIRST denetim worker'ı / Codex Desktop, PowerShell, Windows.
- **Görev sözleşmesi:** Salt-okunur paket, karar, manifest ve geliştirme ortamı incelemesi. Yazma yetkisi yalnız `docs/AGENT_WORKLOG.md` ve `docs/AGENT_HANDOFF.md`. Branch/worktree: `none`; proje Git deposu değil. Durum: `READY_FOR_REVIEW`; ürün/teknoloji önerileri insan tarafından onaylanmış sayılmaz.
- **Okunan kanonik kaynaklar:** `AGENTS.md`, `README.md`, `START_HERE_v2_9_3.md`, `CODEX_DEV00_FIRST_PROMPT.txt`, `docs/CURRENT_DECISIONS_v2_9.md`, `docs/PROJECT_PLAN.md`, `docs/WORKER_PROTOCOL.md`, önceki HANDOFF/WORKLOG, runbook, conflict audit, task DAG, v2.9.3 audit/düzeltme kayıtları, zorunlu model/gizlilik/bağımlılık kayıtları ve `ADR-0001..0009`.
- **Karar doğrulaması:** 15 F + 14 T + 7 D + ST-01=C + DIST-01=A + UX-NAV-01=A = **39** onaylı seçenek kararı `PASS`. `AI-LANG-01` A/B/C seçimi değildir; ölçüme dayalı yöntem onaylı, teknik rota açık. Galeri-first, no delete/trash/copy-delete, ayrı açık kullanıcı+OS onayı, offline/gizlilik, yedek/kurtarma ve bütün P0 kapıları korundu.
- **Paket/manifest kanıtı:** `docs/PACKAGE_MANIFEST_v2_9_3.md` içindeki 53 dosyanın teslim-anı byte uzunluğu ve SHA-256 değeri, izinli kayıt değişikliklerinden önce PowerShell `Get-FileHash -Algorithm SHA256` ile karşılaştırıldı: `53/53 PASS`, `0 FAIL`. Manifest dahil gerçek paket `54` dosya; manifest dışı veya eksik dosya `0`; dizinler yalnız `docs/` ve `docs/adr/`. v2.9.1/v2.9.2 manifestleri tarihsel olduğu için güncel doğrulama ölçütü yapılmadı.
- **Salt-okunur ortam sonucu:** Windows 11 Home `10.0.26300` / build `26300`, 64-bit; Intel Core i7-12700H, 14 fiziksel çekirdek/20 mantıksal işlemci; RAM `15.63 GiB`; C: `952.89 GiB`, boş `140.97 GiB` (`14.8%`). Git `2.50.1.windows.1` `PASS`; Git metadata/repo `ABSENT`. ADB `1.0.41`, platform-tools `36.0.2-14143358` `PASS` (yalnız `adb version`; cihaz sorgusu/bağlantısı yok). Android Studio, JDK/Javac, Android SDK, sdkmanager, emulator, Gradle ve Kotlin bulunamadı: DEV-01 hazırlığı `FAIL / MISSING PREREQUISITE`, kurulum bu görevde `NOT RUN`.
- **Araç matrisi önerisi:** Yerel belgelerdeki Rabbit 2 `2026.2.2` + AGP `9.3.x` (aday `9.3.1`) + Gradle `9.5.x` (aday `9.5.0`) + JDK 17, AGP 9 built-in Kotlin yaklaşımı ve Compose/Kotlin uyumu yalnız `CANDIDATE / NOT VERIFIED`. `minSdk=35` onaylı; `compileSdk`/`targetSdk`, Kotlin ve Compose BOM kilidi açık. Ayrı Kotlin Android plugin'i otomatik eklenmez. Resmî çevrimiçi matris ve clean build bu DEV-00'da yapılmadı.
- **Test/komut durumu:** Belge okuma ve dosya envanteri `PASS`; v2.9.3 manifest `PASS`; OS/CPU/RAM/disk/Git/araç envanteri `PASS`; araç zinciri kullanılabilirliği Android Studio/JDK/SDK için `FAIL` (bulunamadı). Android/Gradle/build/CI/emülatör/telefon/model/AI/backup/MediaStore/medya testleri `NOT RUN`. Haricî güncel sürüm araştırması `NOT VERIFIED`; ağ erişimi yapılmadı.
- **Değişen dosyalar:** Yalnız `docs/AGENT_WORKLOG.md` ve `docs/AGENT_HANDOFF.md`; DEV-00 kanıtı ve devir özeti. Uygulama/Gradle/Git/manifest/ADR değişikliği yok.
- **Git / commit / PR:** Git deposu yok; commit/PR yok ve uydurulmadı.
- **Gizlilik/güvenlik:** Özel kullanıcı dosyaları, fotoğraflar, belgeler, hesaplar ve sırlar taranmadı. Ağ, bulut, telefon, emülatör veya medya etkileşimi yapılmadı. ADB yalnız yerel sürüm bilgisini yazdırdı.
- **Riskler / bekleyen onay:** Eksik Studio/JDK/SDK/Gradle ortamı; 16 GiB sınıfı RAM ile Studio+emülatör eşzamanlı kaynak baskısı; C: boş alan oranı `%14.8`; bağımsız ADB'nin tam SDK/toolchain yerine geçmemesi; kesin sürüm matrisi ve AGP/Kotlin/Compose uyumu henüz derlenmedi. Model/runtime/translator/face weights, Auto Backup/D2D, ST-01 hedefi ve tüm cihaz kanıtları açık.
- **Sonraki adım:** DEV-00 sonucu insan incelemesi. Yalnız ayrı onayla `DEV-00B`: resmî sürüm matrisi doğrulaması, disk/RAM bütçesi, Android Studio/JDK/SDK kurulumu ve yerel private Git hazırlığı. DEV-00B geçmeden ve ayrıca `DEV-01` kod/derleme onayı verilmeden uygulama iskeleti veya build başlatılmaz.

### Kayıt DEV-00B — 2026-10-31 16:18 (+03:00, Europe/Istanbul) — Geliştirme Ortamı ve Yerel Git Hazırlığı

- **worker_id / rol / execution_mode:** `codex-root-dev00b-20261031` / geliştirme ortamı ve yerel Git hazırlık worker'ı / Codex Desktop, PowerShell, Windows.
- **Görev sözleşmesi ve durum:** Kullanıcının açık DEV-00B onayıyla resmî araç zinciri araştırması, Android Studio + minimal SDK kurulumu, yerel Git deposu ve `.gitignore` hazırlığı yapıldı. Durum `COMPLETED / WAITING_FOR_DEV-01_APPROVAL`. Uygulama/Gradle projesi, Kotlin/Compose kaynak kodu, emulator, telefon, model ve uzak repo kapsam dışı tutuldu.
- **Yeniden okunan yönetişim:** `AGENTS.md`, `START_HERE_v2_9_3.md`, `docs/CURRENT_DECISIONS_v2_9.md`, `docs/AGENT_HANDOFF.md`. 39 onaylı seçenek kararı korundu; `AI-LANG-01` benchmark yöntemi onaylı fakat A/B/C teknik seçimi açık. Galeri-first, fiziksel taşıma için ayrı açık kullanıcı+OS onayı, no delete/trash/copy-delete, offline/gizlilik/recovery ve bütün P0 kapıları değişmedi.
- **Resmî sürüm doğrulaması:** Android Studio stable `Rabbit 2 | 2026.2.2` ve Windows dağıtımı `2026.2.2.8`; Google Maven metadata'da son kararlı AGP `9.5.0`; AGP 9.5 gereksinimi Gradle `9.6.0`, Build Tools `36.0.0`, en az JDK 17. AGP 9 built-in Kotlin etkin; `org.jetbrains.kotlin.android` uygulanmamalı. AGP 9.5.0 resmî POM'u built-in Kotlin/KGP `2.2.10` gösteriyor. Compose compiler plugin adayı bu sürümle eşleşen `2.2.10` olmalı. API 35 için son doğrulanmış Compose BOM adayı `2026.06.01` (Compose `1.11.4`, AAR metadata `minCompileSdk=35`); `2026.08.00`/Compose 1.12.0 ve sonrası `compileSdk 37` ister ve kurulu minimal SDK ile uyumlu değildir.
- **Kurulan araçlar:** `C:\Program Files\Android\Android Studio` altında Android Studio `2026.2.2.8`, build `AI-262.10968.63.2622.16730706`; bundled JBR OpenJDK `25.0.4` (`25.0.4+-16339643-b508.27`). Ayrı JDK kurulmadı. `C:\Android\Sdk` altında command-line tools `22.0`, `platforms;android-35` revizyon 2 ve `build-tools;36.0.0` kuruldu. `platform-tools`, emulator, NDK ve system image kurulmadı.
- **İndirme bütünlüğü:** Resmî Studio EXE SHA-256 `260AF2D6220F1B7239EEF0BCE4970F9E444C881D42ED994C4FC0C68B07EF85F8` `PASS`; command-line tools ZIP SHA-256 `90AE805D20434428BFFCB699C290860F19BB5F66A67E6B330067E3DE801FB04A` `PASS`. Doğrulanan geçici indirmeler ve Codex AppData sanallaştırması nedeniyle başarısız olan ilk SDK kopyası temizlendi; kalıcı `C:\Android\Sdk` tekrar doğrulandı.
- **Kurulum anomalileri:** Studio silent installer süreci `1223` döndürdü (`FAIL` süreç sonucu), fakat registry kaydı, ürün metadata'sı, `studio64.exe` ve JBR bağımsız olarak bulundu (`PASS`, kurulum mevcut). İlk AppData SDK platform denemesi `EXIT=1` (`FAIL`) ve kalıcı kurulum sayılmadı; kullanıcı onayıyla sanallaştırılmayan `C:\Android\Sdk` yoluna tekrar kurulum `EXIT=0` (`PASS`). `sdkmanager` deprecation ve JBR native-access uyarıları risk kaydıdır, paket kurulum hatası değildir.
- **Mevcut ADB:** Kullanıcının bağımsız `[LOCAL_PATH_REDACTED]\platform-tools\adb.exe` kurulumu değişmedi; ADB `1.0.41`, platform-tools `36.0.2-14143358` `PASS`. Cihaz sorgusu/bağlantısı yapılmadı. SDK içine yeni `platform-tools` kurulmadı. Yerel makine yolu DEV-00C güvenlik ön kontrolünde, ilk commit öncesinde maskelendi.
- **Yerel Git:** Proje kökünde `git init -b main` `PASS`; branch `main`, commit yok, remote yok. Android/Gradle/IDE çıktıları, imza/sır dosyaları ve gerçek medya/yedek/model/embedding alanlarını dışlayan `.gitignore` oluşturuldu; örnek ignore kontrolü `PASS`. `git add`, commit, uzak repo ve push yapılmadı.
- **Disk/RAM:** Başlangıç C: boş alanı yaklaşık `140.97 GiB` (`14.8%`); geçici dosya temizliği sonrası `135.79 GiB` (`14.3%`). Kalıcı Studio yaklaşık `3.32 GiB`, SDK yaklaşık `0.40 GiB`; net boş alan değişimi yaklaşık `-5.18 GiB`. RAM `15.63 GiB`, son ölçümde boş yaklaşık `4.67 GiB`; Studio/emulator birlikte çalıştırılmadı.
- **Değişen dosyalar / sistem:** Yeni `.gitignore`; güncellenen `docs/AGENT_WORKLOG.md` ve `docs/AGENT_HANDOFF.md`; yeni yerel `.git/`; kurulan Studio ve minimal SDK. Başka proje belgesi/karar/ADR/manifest değiştirilmedi.
- **Test ve doğrulamalar:** Resmî sürüm/matris araştırması `PASS`; EXE/ZIP hashleri `PASS`; Studio ürün/JBR dosyaları `PASS`; SDK kurulu paket listesi `PASS`; yasak paket yokluğu `PASS`; mevcut ADB korunumu `PASS`; Git init/ignore/remote-yok kontrolü `PASS`. v2.9.3 teslim manifestiyle son karşılaştırmada beklenen kayıt değişiklikleri dışındaki `51/51` dosya `PASS`; yalnız izinli `AGENT_WORKLOG.md` ve `AGENT_HANDOFF.md` teslim-anı hashinden farklı. Gradle wrapper, sync, clean build, Kotlin/Compose derlemesi, Android/CI/emulator/telefon/MediaStore/medya/AI/model/backup testleri `NOT RUN`. DEV-01 araç kombinasyonu gerçek build ile henüz doğrulanmadığı için smoke-build sonucu `NOT VERIFIED`.
- **Branch / commit / PR:** Yerel `main`; commit/PR yok. GitHub/uzak repo yok.
- **Açık riskler / bekleyen karar:** C: boş oranı yalnız `%14.3`; 16 GiB sınıfı RAM; JBR 25 Gradle 9.6 tarafından desteklense de AGP'nin belgelenen minimum/default JDK'sı 17 olduğundan ilk smoke build zorunlu; Compose BOM `2026.06.01` bilinçli API 35 pini ve güncel BOM değildir; SDK manager CLI deprecation uyarısı; `compileSdk=35`/`targetSdk=35` önerisi henüz kullanıcı onaylı teknik karar değildir. Yeni SDK yolu DEV-01'de `local.properties` ile açıkça bağlanmalıdır.
- **Sonraki adım:** Dur. Kullanıcı ayrıca DEV-01 onayı verirse Gradle wrapper `9.6.0`, AGP `9.5.0`, built-in Kotlin `2.2.10`, Compose compiler plugin `2.2.10`, Compose BOM `2026.06.01`, `compileSdk/targetSdk/minSdk=35`, Build Tools `36.0.0`, Gradle runtime olarak bundled JBR 25 ve JVM bytecode target 17 ile yalnız temel dört modüllü iskelet/smoke build hazırlanır. DEV-01 onayı olmadan proje veya kod oluşturulmaz.

### Kayıt DEV-00C — 2026-10-31 16:26 (+03:00, Europe/Istanbul) — Private GitHub Deposu Ön Kontrolü

- **worker_id / rol / execution_mode:** `codex-root-dev00c-20261031` / yerel Git ve güvenli private-remote hazırlık denetimi / Codex Desktop, PowerShell, Windows.
- **Görev sözleşmesi ve durum:** Yalnız yerel repo, gönderim adayları, `.gitignore`, gizli bilgi/boyut ve GitHub güvenlik ayarı araştırması; yazma yalnız WORKLOG/HANDOFF güvenlik kaydı. Durum `READY_FOR_REVIEW / WAITING_FOR_REMOTE_CREATE_AND_INITIAL_PUSH_APPROVAL`. Stage, commit, remote, GitHub depo, kimlik doğrulama, push, CI ve DEV-01 yapılmadı.
- **Yönetişim/kararlar:** `AGENTS.md`, `docs/CURRENT_DECISIONS_v2_9.md`, `docs/WORKER_PROTOCOL.md`, güncel HANDOFF/WORKLOG yeniden okundu. 39 onaylı seçenek kararı ve açık `AI-LANG-01` korundu; bütün P0, privacy/offline, no-delete/no-copy-delete ve açık kullanıcı+OS onay kapıları değişmedi.
- **Yerel Git durumu:** Repo `main`; `HEAD`/commit yok; remote `0`; stage edilmiş dosya yok. Git kimliği name/e-mail olarak yapılandırılmış, değerler rapora alınmadı; commit signing kapalı. GitHub CLI kurulu değil ve kurulmadı.
- **Gönderim kümesi:** `git ls-files --others --exclude-standard` ile `55` untracked, ignore edilmeyen metin dosyası; yaklaşık `0.47 MiB`. Türler: `51 .md`, `2 .tsv`, `1 .txt`, `1 .gitignore`. En büyük dosya `docs/PROJECT_PLAN.md` `163052` byte; büyük/binary/model/medya/yedek artefaktı yok.
- **Gizlilik taraması:** GitHub/AWS/Google/OpenAI/Slack biçimli yüksek güvenli token, private-key header, credential assignment, credential URL, e-posta ve hassas dosya adı taramaları `PASS / NONE`. Bir makineye özgü ADB yolu `docs/AGENT_WORKLOG.md` içinde bulundu; ilk commit öncesinde `[LOCAL_PATH_REDACTED]` ile maskelendi. Tekrar taraması `PASS / NONE`. Kullanıcı dizinlerinin geri kalanı taranmadı.
- **`.gitignore` denetimi:** Gradle/build, Android local config, IDE `.idea`, signing/env, log ve mevcut root-private dizin/model uzantıları temel olarak `PASS`. Ancak güvenli ilk push için `FAIL / HARDENING REQUIRED`: `google-services.json`, service-account/credential JSON, dışarı kopyalanmış APK/AAB, GGUF/CKPT/PB/PTE/model/tokenizer, heap dump, DB/SQLite/backup, `.DS_Store`, VS Code/Fleet örnekleri korunmuyor. Ayrıca `media/` ve `models/` gibi köke sabitlenmemiş kurallar gelecekte `app/src/.../media` veya `.../models` kaynak paketlerini yanlışlıkla ignore ediyor. İlk commit öncesi kurallar köke sabitlenecek ve eksik türler eklenecek; bu görevde `.gitignore` değiştirilmedi.
- **Private depo önerisi:** Ad `yerel-akilli-galeri`; empty private repository, GitHub tarafında README/`.gitignore`/license ekleme yok; ilk anda tek owner, collaborator yok, Actions tamamen disabled, Pages/Discussions/Wiki/Projects kapalı, varsayılan branch push sonrası `main`. Uygun plan varsa ruleset ile force-push ve branch deletion engeli + linear history; CI/status-check/PR approval zorunluluğu şimdilik yok. Secret Protection yalnız hesap/plan elverirse; yerel tarama her durumda zorunlu.
- **Önerilen ilk aktarım akışı:** Önce `.gitignore` hardening ve tekrar tarama; gözden geçirilmiş 55 dosyayı stage et; cached name/stat/diff/secret/size denetimi; `chore: establish project governance baseline` yerel commit; GitHub'da boş private repo oluştur; Actions kapalı ve visibility private doğrula; credential içermeyen HTTPS/SSH remote ekle; remote URL/visibility kontrolü; yalnız açık kullanıcı onayıyla `git push -u origin main`. Token URL'ye veya dosyaya yazılmaz.
- **Sürekli senkronizasyon önerisi:** Her görev için `task/<TASK-ID>-<slug>` branch/worktree; başlangıçta status/ff-only sync; izinli dosyalar; test+WORKLOG+HANDOFF aynı mantıksal commit; staged diff/secret/size kontrolü; `READY_FOR_REVIEW`; insan onayı sonrası push/manuel PR; force-push yok. CI/Actions ayrıca onaylanana kadar kapalı.
- **Test/kanıt:** Repo/branch/HEAD/remote/stage kontrolü `PASS`; aday liste/tür/boyut ve NUL/binary kontrolü `PASS`; yüksek güvenli secret/e-posta/credential URL taraması `PASS`; makine yolu taraması ilkinde `FAIL`, izinli redaksiyon sonrası tekrar `PASS / NONE`; `.gitignore` temel kapsama `PASS`, hardening kapısı `FAIL`; GitHub visibility/settings yalnız resmî dokümanla `VERIFIED AS RECOMMENDATION`, gerçek repo ayarı `NOT RUN`. Commit/push/remote/Actions/build/Android/emulator/telefon/medya/model/CI `NOT RUN`.
- **Değişen dosyalar:** Yalnız `docs/AGENT_WORKLOG.md` ve `docs/AGENT_HANDOFF.md`; bu kayıt ve yerel yol redaksiyonu. `.gitignore` dahil başka dosya değiştirilmedi.
- **Branch / commit / PR:** `main`; commit/PR/remote yok.
- **Sonraki adım / onay:** Ön kontrol raporunu kullanıcı inceler. Açık onay olmadan `.gitignore` hardening, stage, commit, GitHub repo oluşturma, ayar değiştirme veya push yapılmaz; DEV-01'e geçilmez.

### Kayıt DEV-00C-APPLY — 2026-10-31 16:26 (+03:00, Europe/Istanbul) — PICADOOSH kimliği ve ilk commit hazırlığı

- **worker_id / rol:** `codex-root-dev00c-20261031` / private GitHub başlangıç uygulaması ve güvenlik denetimi.
- **İnsan kararı:** Kesin proje/uygulama adı `Picadoosh`, GitHub depo adı `picadoosh`, visibility `Private`; yerel çalışma dizini taşınmayacak; Android `applicationId` DEV-01 öncesinde ayrıca belirlenecek. Bu kimlik kaydı 39 seçenek kararını değiştirmez.
- **Uygulanan yerel değişiklikler:** Güncel README ve `AGENTS.md` başlığı Picadoosh kimliğine geçirildi; `docs/CURRENT_DECISIONS_v2_9.md` içine kimlik bölümü eklendi. Mutlak workspace yolu P0 kişisel-yol yasağı nedeniyle Git metnine alınmadı. Tarihsel plan/ADR sürümleri topluca yeniden yazılmadı.
- **`.gitignore` hardening:** Private root dizinleri köke sabitlendi; Android/Gradle/IDE çıktıları, credential/signing dosyaları, dış APK/AAB, model/tokenizer artefaktları, root DB/backup, dump ve OS izleri eklendi. İncelenmiş sentetik fixture yolları açık negation kurallarıyla yeniden dahil edildi; source package/test kaynaklarının yanlış ignore edilmemesi test edilecek.
- **Commit kimliği:** Yerel Git kimliği `Killua0-0 <76758434+Killua0-0@users.noreply.github.com>`; GitHub noreply biçiminde. GitHub hesap sahibi web oturumu üzerinden henüz doğrulanmadığı için remote oluşturma/push kapısı açık değildir.
- **GitHub erişim durumu:** GitHub CLI yok. Codex in-app browser GitHub oturumu logged-out; mevcut Zen Browser erişimi computer-use tarafından onaylanmadı. Hesap sahibi doğrulanmadan repo oluşturulmayacak ve push yapılmayacak.
- **Durum/test:** `.gitignore` hassas örnekleri `22/22 PASS`; Kotlin/source/sentetik fixture trackable örnekleri `8/8 PASS`. `55` adayın tamamı metin, toplam yaklaşık `0.47 MiB`, en büyük `163052` byte; yasak medya/model/backup/key dosya türü, yüksek güvenli secret, credential assignment veya makine yolu `NONE / PASS`. Tek e-posta GitHub noreply commit kimliğidir. Stage `55/55 PASS`; cached secret `NONE`, blob `55`, `>1 MiB = 0`. Tam import `git diff --cached --check` yalnız tarihsel Markdown hard-break sonlarındaki iki boşluğu raporladı; güvenlik bulgusu değildir ve tarihsel içerik korunmuştur. Güncel değişen dosyalar ayrıca kontrol edilecek. Initial commit sıradaki yerel kapıdır; GitHub repo/Private/Actions/push `NOT RUN`.
- **Sonraki adım:** Yerel güvenlik kapıları ve ilk commit; sonra kullanıcı GitHub oturum erişimini sağlarsa hesap sahibi doğrulaması. Repo oluşturma final eylemi computer-use gereği ayrıca eylem-anı onayı ister. DEV-01 yok.

### Kayıt DEV-00C-LOCAL-COMMIT — 2026-10-31 16:55 (+03:00, Europe/Istanbul)

- **worker_id / durum:** `codex-root-dev00c-20261031` / `REMOTE_BLOCKED — GITHUB ACCOUNT NOT VERIFIED`.
- **İlk yerel commit:** `c63b5012a5ce2360af214e3f588c223f71bdc2f4` — `chore: establish Picadoosh governance baseline`; author/committer `Killua0-0 <76758434+Killua0-0@users.noreply.github.com>`; `55` dosya, `4123` insertions.
- **Commit öncesi kanıt:** Ignore `22/22 PASS`, source/synthetic trackable `8/8 PASS`, cached secret `NONE`, staged blob `55`, `>1 MiB = 0`, güncel değişen dosyalar `git diff --cached --check PASS`. Tam tarihsel importta yalnız mevcut Markdown hard-break trailing-space bildirimleri vardı; içerik yeniden yazılmadı.
- **Git durumu:** Commit sonrası çalışma ağacı temiz; branch `main`; remote yok; push yok.
- **GitHub engeli:** GitHub in-app tarayıcı oturumu logged-out. Mevcut Zen Browser penceresine computer-use erişimi onaylanmadı. Bu nedenle kişisel hesap sahibi ile commit kimliği eşleştirilemedi; `picadoosh` repo oluşturma, Private/Actions doğrulama ve push `NOT RUN`.
- **Güvenlik kararı:** Hesap sahibi tahmin edilmeyecek; kullanıcı GitHub oturumuna erişim sağlayıp devam talimatı vermeden remote işlem yok. Repo oluşturma eylemi öncesinde ayrıca computer-use eylem-anı onayı istenecek.
- **DEV-01:** `NOT RUN`; ayrıca kullanıcı onayı bekler.

### Kayıt DEV-00C-COMPLETE — 2026-10-31 17:05 (+03:00, Europe/Istanbul)

- **worker_id / rol / durum:** `codex-root-dev00c-20261031` / private GitHub depo hazırlığı ve ilk güvenli senkronizasyon / `COMPLETED — WAITING_FOR_NEXT_USER_APPROVAL`.
- **Yönetişim:** 39 onaylı seçenek kararı ve bütün P0 sınırları değişmedi. `AI-LANG-01` ölçüme dayalı açık teknik rota olarak kaldı. Android uygulama/Gradle kaynak kodu, DEV-01, model, emülatör, telefon ve medya işlemleri `NOT RUN`.
- **GitHub kimliği:** Web oturumundaki güncel hesap `KurdoJotaro`; GitHub kullanıcı ID'si `76758434`. Kullanıcı, eski `Killua0-0` noreply commit kimliğinin kendisine ait olduğunu doğruladı; mevcut commit geçmişi yeniden yazılmadı. Gelecek commitler için repo-yerel kimlik `KurdoJotaro <76758434+KurdoJotaro@users.noreply.github.com>` olarak ayarlandı.
- **Uzak depo:** `https://github.com/KurdoJotaro/picadoosh`; boş depo olarak oluşturuldu, GitHub tarafından README/license/`.gitignore` eklenmedi. General ayarlarında `This repository is currently private` görüldü: `Private PASS`. Actions ayarı `Disable actions` olarak kaydedildi, başarı bildirimi alındı ve sayfa yeniden yüklemesinden sonra seçimin kalıcı olduğu doğrulandı: `PASS`. Workflow/CI/Pages kurulmadı veya etkinleştirilmedi.
- **Son güvenlik düzeltmesi:** İlk yeniden kontrolde varsayımsal `secrets/token.txt` yolu ignore edilmedi: `FAIL`, bu nedenle push yapılmadan duruldu. Kullanıcı onayıyla `.gitignore` içine köke sabitlenmiş `/secrets/` eklendi. Tekrar testinde beklenen hassas yollar `22/22 PASS`; kaynak ve sentetik fixture yolları `8/8 PASS`.
- **Gönderim kümesi ve taramalar:** `55` izlenen dosya, `492647` byte; en büyük dosya `docs/PROJECT_PLAN.md` `163052` byte; `>1 MiB = 0`. Beklenmeyen worktree girdisi, yasak medya/model/backup/key uzantısı, binary/NUL, yüksek güvenli secret imzası, credential assignment veya makineye özgü mutlak yol yok: tümü `PASS / NONE`. `git diff --check PASS` (yalnız satır sonu dönüşüm uyarısı, içerik hatası değil).
- **Commitler:** İlk temel commit `c63b5012a5ce2360af214e3f588c223f71bdc2f4`; remote kapı kaydı `4d7af58050239cae4f9a16c5e9d4dc70f7642e10`; `/secrets/` düzeltmesi `aae267cf1b5b8794a138ca641c711519cf209743`. Force-push, amend veya geçmiş yeniden yazımı yapılmadı.
- **İlk push kanıtı:** `git push -u origin main` `PASS`; ilk uzak `main` ve yerel HEAD `aae267cf1b5b8794a138ca641c711519cf209743` olarak birebir eşleşti. `origin` credential içermeyen HTTPS URL'sidir. Bu tamamlanma kaydı ayrı bir dokümantasyon commit'iyle push edilip yeniden hash karşılaştırmasına tabi tutulacaktır.
- **Değişen dosyalar:** Bu son mantıksal kayıtta yalnız `docs/AGENT_WORKLOG.md` ve `docs/AGENT_HANDOFF.md`; önceki onaylı düzeltmede yalnız `.gitignore`. Başka karar/ADR/uygulama dosyası değiştirilmedi.
- **Test durumu:** Git/ignore/secret/size/binary/path/remote hash, Private ve Actions kontrolleri `PASS`. Android/Gradle/build/Compose/CI/emülatör/telefon/MediaStore/medya/model/AI/backup ve cihaz testleri `NOT RUN`.
- **Sonraki adım:** DEV-00C burada biter. Kullanıcı ayrıca yeni görev/onay vermeden DEV-01, Gradle iskeleti veya uygulama kodlaması başlatılmaz.

### Kayıt DEV-01 — 2026-11-01 03:27 (+03:00, Europe/Istanbul) — Android proje iskeleti ve ilk derleme

- **worker_id / rol / execution_mode:** `codex-root-dev01-20261101` / Android iskelet ve ilk yerel derleme worker'ı / Codex Desktop, PowerShell, Windows.
- **Görev sözleşmesi ve durum:** Kullanıcının açık DEV-01 onayıyla yalnız dört modüllü Kotlin/Jetpack Compose iskeleti, minimum Galeri boş durumu, Gradle wrapper, yerel build/test/lint ve gerekli kayıtlar oluşturuldu. Durum `COMPLETED_LOCAL / READY_FOR_REVIEW / NO_PUSH`. DEV-02, M0, telefon, emülatör, gerçek medya, AI modeli, uzak push/PR/merge kapsam dışı kaldı.
- **Başlangıç kapısı:** `main`, `origin/main` ve bildirilen `3c9a8fcbaabeeaee2fafac8ef7149d75df38c137` birebir eşleşti; worktree temizdi. Görev dalı `task/DEV-01-project-skeleton` oluşturuldu. İlk sandbox içi dal yazımı `.git` kilidi nedeniyle `FAIL`; aynı yetkili işlem yerel Git yazma izniyle `PASS` oldu, dosya kaybı oluşmadı.
- **Yönetişim ve kararlar:** `AGENTS.md`, `START_HERE_v2_9_3.md`, `docs/CURRENT_DECISIONS_v2_9.md`, `docs/CODEX_TASK_DAG_v2_6.md`, `docs/ARCHITECTURE_UX_BOUNDARIES_v2_6.md`, `docs/WORKER_PROTOCOL.md`, güncel HANDOFF/WORKLOG, `MODEL_BUNDLE_CONTRACT`, `SECURITY_ACCEPTANCE_MATRIX`, dependency register, UX belgeleri ve ilgili ADR-0002/0003/0008 yeniden incelendi. 39 onaylı karar değişmedi; `AI-LANG-01` teknik seçimi açık kaldı.
- **Oluşturulan yapı:** `:app`, `:core:contracts`, `:core:storage`, `:feature:ai`. `:app` üç alt modülü birleştirir; storage ve AI yalnız contracts yönüne bağımlıdır. `:feature:ai` içinde Android `Context`, `ContentResolver`, MediaStore veya mutasyon kodu yoktur. Namespace/applicationId `io.github.kurdojotaro.picadoosh`; bu DEV-01 yerel kimliğidir ve ileride değiştirilmesi Android tarafından farklı uygulama kimliği sayılabilir.
- **UI kapsamı:** Cold-start sözleşmesi `GALLERY`; Compose ekranında görünür `Picadoosh`, `Galeri`, boş durum ve erişim istenmediğini belirten Türkçe metinler vardır. Sahte medya, AI, kişi, arama veya taşıma davranışı eklenmedi.
- **Gerçek araç zinciri:** AGP `9.5.0`; wrapper Gradle `9.6.0`; AGP resmî POM/buildEnvironment ile built-in Kotlin `2.2.10`; Compose compiler plugin `2.2.10`; Compose BOM `2026.06.01` → UI/Foundation `1.11.4`, Material3 `1.4.0`; Activity Compose `1.10.1`; `min/compile/targetSdk=35`; Build Tools `36.0.0`; Java/Kotlin bytecode 17. Gradle runtime Android Studio JBR `25.0.4`. `org.jetbrains.kotlin.android` uygulanmadı. Gradle'ın kendi DSL gömülü Kotlin `2.3.21` sürümü uygulama derleyici sürümü değildir.
- **Wrapper bütünlüğü:** Resmî `gradle-9.6.0-bin.zip` SHA-256 `bbaeb2fef8710818cf0e261201dab964c572f92b942812df0c3620d62a529a01` ile `PASS`; wrapper property aynı özeti içerir. İlk wrapper komutu indirme sürerken çıktı vermedi; sabit geçici yol denemesi kilitli dosyada `FAIL`, özgün işlem tamamlanınca hash ve wrapper görevi `PASS`. Geçmiş/çıktı uydurulmadı.
- **Bağımlılık kaydı:** Gradle, AGP, Kotlin Compose plugin, Compose BOM, Activity Compose ve JUnit doğrudan DEV-01 girdileri `docs/DEPENDENCY_REGISTER.tsv` içine yerel geliştirme/test ile sınırlı statüde eklendi. Lisans kanıtı ve sabit sürümler kayıtlı; tam transitive/hash/release incelemesi `PENDING`, dağıtım onayı yok.
- **Manifest/gizlilik:** Kaynak manifestinde `uses-permission` yoktur. Birleştirilmiş APK yalnız AndroidX'in uygulamaya özel `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` imza iznini içerir; `INTERNET`, medya, geniş depolama veya konum izni yok. `allowBackup=false`, `fullBackupContent=false` ve cloud-backup + device-transfer için tüm uygulama alanlarını dışlayan `dataExtractionRules` eklendi. Bu yalnız güvenli başlangıç ayarıdır; ADR-0008/SEC-13 uyarınca OEM D2D ve Xiaomi gerçek restore davranışı `NOT RUN` ve gizlilik iddiası kesinleşmedi.
- **Beklenmeyen ortam değişikliği:** AGP derleme sırasında bağımsız mevcut ADB'yi değiştirmeden `C:\Android\Sdk` içine SDK `platform-tools 37.0.1` paketini otomatik kurdu. SDK ADB sürümü `37.0.1-15733141`; cihaz listesi/bağlantısı yapılmadı. Emülatör, sistem görüntüsü, NDK ve model kurulmadı. C: boş alanı derleme öncesi yaklaşık `136.03 GiB`, kontroller sonunda `133.43 GiB`. Canlı RAM sorguları yerel API erişim hatası nedeniyle `NOT VERIFIED`; önceki DEV-00B toplam RAM kaydı değiştirilmedi.
- **Gerçek komut/sonuç:** `gradlew --version` `PASS`; `gradlew projects` `PASS` ve dört modülü tanıdı; `:core:contracts:testDebugUnitTest :core:storage:assembleDebug :feature:ai:assembleDebug :app:assembleDebug` `PASS` (`115` görev); düzeltme sonrası aynı hedefler + `:app:lintDebug` `PASS` (`166` görev, `7` warning); `buildEnvironment` AGP/KGP sürümleri `PASS`; `:app:dependencies --configuration debugRuntimeClasspath` çözümlenen Compose sürümleri `PASS`. Android Studio GUI sync `NOT RUN`; Gradle configuration/model `projects` ile `PASS`.
- **APK:** `app/build/outputs/apk/debug/app-debug.apk` üretildi; `28,836,734` byte; SHA-256 `577A890DF8DB4B4CC5F4E3CAC8021FDCB3472D1B4B59DAABD10F31B3990344A4`. APK build çıktısıdır ve `.gitignore` ile Git dışında kalır.
- **Lint:** Görev sonucu `PASS`, hata yok; `7` warning kaldı. Altısı bilinçli API35/sabit sürüm güncellik uyarılarıdır. `ObsoleteLintCustomCheck`, Activity Compose'un transitive lifecycle lint denetimlerinden ikisini geçersiz Kotlin API nedeniyle atladı; bu nedenle lint kapsamı tam değildir ve sonraki bağımlılık güncelleme kapısında ele alınmalıdır. Eksik ikon uyarısı düzeltildi.
- **Git/güvenlik taraması:** Commit öncesi `27` aday, `88,008` byte; en büyük dosya wrapper JAR `48,462` byte; beklenmeyen build/IDE/APK/model/medya/yedek yok. Yüksek güvenli secret, private key, credential assignment, kişisel mutlak yol bulgusu `NONE`; `local.properties` ve APK/build çıktısı ignore `PASS`; kaynak izlenebilirliği `PASS`; `git diff --check` içerik hatası yok (yalnız Windows LF→CRLF uyarısı). Stage/commit bu kayıt yazılırken henüz yapılmadı; yerel commit hash'i son handoff/final raporda verilir. Push/PR/merge `NOT RUN`.
- **Cihaz/ürün testleri:** Emülatör, telefon, uygulama açılışı, instrumentation, gerçek/sentetik medya, MediaStore, taşıma, silme, backup/restore, AI/model ve offline çalışma cihaz testi `NOT RUN`. Derleme başarısı cihazda açılış kanıtı değildir.
- **Değişen dosyalar:** Gradle root/wrapper/version catalog; dört modülün build/manifest/minimum kaynakları; `README.md`; `docs/DEPENDENCY_REGISTER.tsv`; `docs/AGENT_WORKLOG.md`; `docs/AGENT_HANDOFF.md`. Yerel ve ignore edilen `local.properties` Git'e dahil edilmez.
- **Risk/sonraki adım:** Kullanıcı DEV-01 commit ve raporunu inceler. Lint'te atlanan lifecycle kontrolü, SDK 35 pinlerinin gelecekte güncellenmesi, dependency transitive/hash incelemesi, gerçek Android Studio sync ve SEC-13 cihaz/OEM yedek testi açıktır. Açık onay olmadan push, DEV-02, cihaz/emülatör, medya veya AI çalışması yok.

### Kayıt DEV-01-COMMIT — 2026-11-01 03:30 (+03:00, Europe/Istanbul)

- **worker_id / task:** `codex-root-dev01-20261101` / `DEV-01`.
- **Yerel ana commit:** `984622c336ba7176ac8a69908ac26942dcc2ae07` — `feat: establish Picadoosh Android project skeleton`; 29 dosya, 779 ekleme, 20 silme.
- **Commit kapısı:** staged dosya `29`; yasak build/IDE/APK/model/medya/yedek türü `0`; `>1 MiB` blob `0`; secret/kişisel yol taraması `PASS`; cached diff check `PASS`.
- **Dal/uzak durum:** `task/DEV-01-project-skeleton`, `origin/main` tabanına göre yalnız yerelde `1` commit önde. Push/PR/merge `NOT RUN`.
- **Bu kayıt:** Ana commit hash'ini denetlenebilir biçimde kaydeden follow-up dokümantasyon değişikliğidir; kendi commit hash'i final raporda Git geçmişinden verilir, self-reference hash uydurulmaz.

### Düzeltme DEV-01-APK — 2026-11-01 03:32 (+03:00, Europe/Istanbul)

- Önceki DEV-01 kaydındaki `28,836,734` byte / `577A890...` değeri ikon ve görünür uygulama başlığı eklenmeden önceki ilk başarılı APK'ya aittir; final artefakt değeri değildir.
- Düzeltmelerden sonra yeniden çalışan `:app:assembleDebug` çıktısı `29,312,556` byte ve SHA-256 `4A45AF96B22F2CFF91F623412E8AD8777629E5E039BBB5A9F7BEE46EC568B618` olarak doğrulandı.
- Build çıktısı Git'e alınmadı; bu düzeltme yalnız nihai kanıtı doğru ve denetlenebilir tutar.

### Kayıt DEV-01-GIT-SYNC — 2026-11-01 03:34 (+03:00, Europe/Istanbul)

- **worker_id / rol / task:** `codex-root-dev01-sync-20261101` / private GitHub görev dalı güvenli senkronizasyonu / `DEV-01-GIT-SYNC`.
- **Kapsam/kararlar:** Kullanıcının DEV-01 yerel kabulü ve yalnız görev dalı push onayıyla çalışıldı. 39 onaylı karar ve açık `AI-LANG-01` değişmedi. PR/merge/force-push/CI/DEV-02/M0/cihaz/medya/AI kapsam dışı tutuldu.
- **Başlangıç Git kapısı:** Dal `task/DEV-01-project-skeleton`, worktree temiz, yerel HEAD `a79e032599c4acce916b781f57e7d6fd737a1c0d`, `origin/main` `3c9a8fcbaabeeaee2fafac8ef7149d75df38c137`; üç commit doğrusal ve korunmuş: `984622c336ba7176ac8a69908ac26942dcc2ae07`, `1a69c3958105cb750e97b42d742eea88d704841a`, `a79e032599c4acce916b781f57e7d6fd737a1c0d`.
- **GitHub ayar doğrulaması:** GitHub web oturumunda General sayfası `This repository is currently private`: `PASS`. Actions General sayfasında `Disable actions` seçili ve workflow çalışamayacağı açıklaması görünür: `PASS`. Ayarlara yazma yapılmadı.
- **Gönderim güvenliği:** HEAD'de `80` tracked dosya; yasak build/IDE/local.properties/APK/AAB/credential/key/private-media/model/backup türü `0`; yüksek güvenli secret taraması `PASS`; kişisel mutlak yol taraması `PASS`; `>1 MiB` blob `0`; en büyük blob `docs/PROJECT_PLAN.md` `163052` byte. `.gitignore` local/build/secrets/models/media/backups/env/keystore örnekleri `PASS`; uygulama kaynağı ve sentetik test fixture yolları trackable `PASS`.
- **İlk push:** Uzak görev dalı önceden yoktu. `git push --set-upstream origin task/DEV-01-project-skeleton` `PASS`; ardından uzak görev dalı ve yerel HEAD `a79e032599c4acce916b781f57e7d6fd737a1c0d` eşleşti. Uzak `main` aynı hashte kaldı. GitHub'ın gösterdiği PR önerisi takip edilmedi; PR oluşturulmadı.
- **Lint warning tam listesi (`7`):** `ObsoleteLintCustomCheck` — `androidx.lifecycle.lint.LifecycleRuntimeIssueRegistry` geçersiz Kotlin API referansı nedeniyle atlandı; `OldTargetApi` — target 35 en güncel platform değil; `AndroidGradlePluginVersion` — Gradle `9.8.2` daha yeni; `GradleDependency` — `compileSdk 37` daha yeni; `GradleDependency` — Compose BOM `2026.09.00` daha yeni; `GradleDependency` — Activity Compose `1.13.0` daha yeni; `NewerVersionAvailable` — Compose compiler plugin `2.4.21` daha yeni.
- **Atlanan iki lint denetimi:** `UnsafeLifecycleWhenUsage` ve `RepeatOnLifecycleWrongUsage`. Bu durum `PASS` lint görevinin kapsam eksikliğidir; gizlenmedi, sürüm yükseltmesi veya kapsam dışı kod değişikliği yapılmadı.
- **Değişen dosyalar:** Yalnız `docs/AGENT_WORKLOG.md` ve `docs/AGENT_HANDOFF.md`; senkronizasyon ve lint izlenebilirlik kaydı. Kayıt commit'i aynı dalda oluşturulup tekrar güvenlik taraması sonrası push edilir; kesin final hash kullanıcı raporunda Git geçmişinden verilir.
- **Sonraki adım:** Kayıt commit'i güvenli biçimde görev dalına senkronize edilir, yerel/uzak HEAD ve temiz worktree doğrulanır; ardından durulur.

### Kayıt DEV-01-SMOKE-CLOSE — 2026-11-01 06:03 (+03:00, Europe/Istanbul)

- **worker_id / rol / task:** `codex-root-dev01-smoke-20261101` / kullanıcı GUI kanıtını doğru sınıflandırma ve yönetişim kapanışı / `DEV-01-SMOKE`.
- **Görev durumu:** `DONE — USER-VERIFIED GUI SMOKE RECORDED — NO PUSH`. Bu kapanışta ajan yeni GUI, emülatör, cihaz veya otomatik test çalıştırmadı; yalnız kullanıcı tarafından bildirilen sonuçları kaydetti ve kalıcı GUI çalışma sınırını belgeledi.
- **Kullanıcı tarafından doğrulanan GUI kanıtı:** Android Studio Rabbit 2 açıldı; mevcut Picadoosh proje klasörü açıldı; Android Studio GUI Gradle Sync `BUILD SUCCESSFUL` ile `PASS`; `:app`, `:core:contracts`, `:core:storage`, `:feature:ai` modülleri Studio tarafından tanındı. Pixel 8 / Android 15 / API 35 / x86_64 emülatörü kullanıcı tarafından kuruldu ve Android ana ekranına ulaştı. `app` yapılandırmasıyla Picadoosh açıldı; `Picadoosh`, `Galeri` ve Türkçe boş galeri metinleri kullanıcı tarafından paylaşılan ekran görüntüsünde görüldü. Bu sonuçların tümü `PASS (USER-VERIFIED)` olup ajan tarafından çalıştırılmış test kanıtı değildir.
- **NOT RUN sınırları:** Gerçek Xiaomi 14T testi, gerçek medya, MediaStore, AI/model, yedekleme/restore ve fiziksel taşıma/silme testleri `NOT RUN`. Bu kapanış bunlar için destek veya gizlilik iddiası oluşturmaz.
- **Kalıcı çalışma kuralı:** `AGENTS.md` ve `docs/WORKER_PROTOCOL.md` içine GUI/Computer Use yasağı eklendi. Sonraki worker'lar Android Studio, emülatör, Windows ayarları, telefon veya GitHub web arayüzünü kontrol etmeyecek; kullanıcıya sıralı talimat verip sonucu bekleyecek. Kapsam içi kaynak düzenleme, terminal, Gradle, Git ve otomatik test yetkileri ile mevcut onay kapıları değişmedi.
- **Kararlar ve güvenlik:** 15 F + 14 T + 7 D + ST-01=C + DIST-01=A + UX-NAV-01=A = 39 onaylı seçenek kararı değişmedi. `AI-LANG-01` A/B/C teknik seçimi açık kaldı. Galeri-first, offline/gizlilik, no-delete/no-trash/no-copy-delete, ayrı açık kullanıcı+OS taşıma onayı, recovery ve bütün P0 sınırları korundu.
- **Başlangıç Git kanıtı:** `task/DEV-01-project-skeleton`, HEAD ve upstream `c24e3936e5f2339411f3a3820757d813cbdefb2e`, ayrışma `0/0`. Kullanıcının Studio/Gradle işlemi sonrasında izlenmeyen `gradle/gradle-daemon-jvm.properties` oluştu; Gradle yapılandırmasına dokunmama sınırı nedeniyle dosya değiştirilmedi, stage edilmedi ve bu kapanış commit'ine alınmadı.
- **Değişen dosyalar:** `AGENTS.md`, `docs/WORKER_PROTOCOL.md`, `docs/AGENT_WORKLOG.md`, `docs/AGENT_HANDOFF.md`. Uygulama kodu, Gradle sürümü/yapılandırması, manifest, izinler ve karar dosyaları değiştirilmedi.
- **Belge doğrulaması:** Değişiklik diff'i, yalnız izinli dört belgeyi içeren stage kümesi, secret/credential/kişisel mutlak yol/yasak medya-model-yedek türü/büyük blob taraması ve `git diff --check` kapanış commit'inden önce çalıştırılır. Android/Gradle/emülatör testi ajan tarafından yeniden çalıştırılmayacaktır.
- **Commit / uzak işlem:** Yerel belge commit'i bu kayıttan sonra yalnız mevcut görev dalında oluşturulacaktır; kesin hash nihai raporda Git geçmişinden verilir. Push, PR, merge ve geçmiş yeniden yazımı `NOT RUN`.
- **Sonraki adım:** DEV-01-SMOKE kapanışından sonra dur. Kullanıcının ayrı onayı olmadan DEV-02, M0, yeni GUI/cihaz testi, push, PR veya merge başlatma.

### Kayıt DEV-01-GRADLE-SYNC — 2026-11-01 06:08 (+03:00, Europe/Istanbul)

- **worker_id / rol / task:** `codex-root-dev01-gradle-sync-20261101` / Gradle Daemon JVM ölçütü incelemesi ve güvenli görev dalı senkronizasyonu / `DEV-01-GRADLE-SYNC`.
- **Başlangıç Git kapısı:** Dal `task/DEV-01-project-skeleton`; beklenen ve gerçek HEAD `1d88e7cf70985360f5d54e445ef7188d10718ca5`; upstream `c24e3936e5f2339411f3a3820757d813cbdefb2e`; ayrışma yerel `1` ileri / `0` geri. Yalnız `gradle/gradle-daemon-jvm.properties` izlenmiyordu.
- **Dosyanın kaynağı ve kararı:** Dosyanın `#This file is generated by updateDaemonJvm` başlığı ve Gradle'ın resmî Daemon JVM criteria biçimi eşleşir. Android Studio/Gradle GUI çalışması sırasında mevcut daemon JVM sürümünden üretilmiş olmasıyla tutarlıdır. Gradle resmî belgesi bu dosyanın wrapper benzeri biçimde sürüm kontrolüne alınmasını önerir. Dosya değiştirilmeden projeye eklenecektir.
- **JVM anlamı:** `toolchainVersion=25`, yalnız Gradle Daemon çalışma JVM'sini Java 25 ile uyumlu bir kurulum olarak belirler; kriter `JAVA_HOME` ve `org.gradle.java.home` üzerinde önceliklidir. Vendor ölçütü yoktur (`any vendor`). Gradle 9.6, Java 25 üzerinde çalışmayı destekler; AGP 9.5'in belgelenen minimum/default JDK değeri 17'dir. Uygulama derleme hedefleri ayrı kalır: Java source/target ve Kotlin `jvmTarget` 17 doğrulandı.
- **URL/gizlilik incelemesi:** Platform matrisindeki bütün indirme yönlendirmeleri HTTPS `api.foojay.io` alanına gider. Foojay resolver, Gradle belgelerinde örneklenen ve Gradle sahibi resmî plugin ile sağlanan Disco API mekanizmasıdır. Dosyada yerel makine yolu, kullanıcı adı, credential, token, private key veya medya/model/yedek verisi yoktur. Opaque `ids/.../redirect` değerleri herkese açık artefakt yönlendirmeleridir, gizli bilgi değildir.
- **Taşınabilirlik ve risk:** Yerel uyumlu Java 25 bulunursa otomatik indirme yapılmaz; mevcut Android Studio JBR `25.0.4` seçildi. Uyumlu yerel Java 25 bulunmayan başka bir platformda bu URL'ler auto-provisioning için JDK indirebilir. Bu görevde başka JDK indirilmedi; bütün doğrulamalar `--offline` ile çalıştırıldı.
- **Resmî kaynaklar:** Gradle Daemon JVM criteria ve VCS önerisi `https://docs.gradle.org/current/userguide/gradle_daemon.html`; Java 25 çalışma uyumu `https://docs.gradle.org/current/userguide/compatibility.html`; Foojay resolver ve toolchain/bytecode ayrımı `https://docs.gradle.org/current/userguide/toolchains.html`; AGP 9.5 uyumluluğu `https://developer.android.com/build/releases/agp-9-5-0-release-notes`.
- **Gerçek terminal testleri:** Bundled JBR `25.0.4` sürüm kontrolü `PASS`. `gradlew --offline --no-daemon --version` `PASS`: Gradle `9.6.0`, Launcher JVM JBR `25.0.4`, Daemon JVM `Compatible with Java 25 ... from gradle/gradle-daemon-jvm.properties`. `gradlew --offline --no-daemon projects` `PASS`: `:app`, `:core:contracts`, `:core:storage`, `:feature:ai`. `:core:contracts:testDebugUnitTest :core:storage:assembleDebug :feature:ai:assembleDebug :app:assembleDebug` `PASS`, `115` görev (`7 executed`, `108 up-to-date`). GUI/emülatör/telefon testi bu görevde `NOT RUN`.
- **Değişen dosyalar:** Yeni `gradle/gradle-daemon-jvm.properties`; güncellenen `docs/AGENT_WORKLOG.md` ve `docs/AGENT_HANDOFF.md`. Gradle/AGP/Kotlin/Compose sürümü, uygulama kodu, manifest ve izinler değiştirilmedi.
- **Kararlar/P0:** 39 onaylı seçenek kararı ve bütün P0 sınırları değişmedi; `AI-LANG-01` teknik rota açık. Gerçek medya, MediaStore, AI/model ve yedekleme işlemleri `NOT RUN`.
- **Commit/push sonucu:** Stage kümesi yalnız üç beklenen dosyaydı; diff, secret/path/type/boyut, build-output ve ignore taramaları ile `git diff --check` `PASS`. Yapılandırma commit'i `ec32ebc4b3239e3b7f73023296722175fcd8c211` oluşturuldu. Push öncesi uzak görev dalı `c24e3936e5f2339411f3a3820757d813cbdefb2e` idi; normal push `PASS`, ardından yerel/upstream/GitHub HEAD `ec32ebc4b3239e3b7f73023296722175fcd8c211` ve ayrışma `0/0` doğrulandı. Force-push yok; `main` değişmedi.
- **Kapanış kaydı:** Bu gerçek push sonucunu içeren WORKLOG/HANDOFF güncellemesi ayrı belge commit'iyle aynı görev dalına senkronize edilir. Self-reference hash dosyaya uydurulmaz; nihai belge commit'i ile son yerel/uzak HEAD final raporda verilir.
- **Sonraki adım:** Kapanış belge commit'ini güvenlik kapılarıyla senkronize edip nihai HEAD/temiz worktree doğrulamasından sonra dur; PR/merge/DEV-02/M0 başlatma.

### Kayıt DEV-01-MERGE-BLOCKER-FIX — 2026-11-01 (+03:00, Europe/Istanbul)

- **worker_id / rol / task:** `codex-root-dev01-modefix-20261101` / DEV-01 merge engeli için Git dosya modu düzeltmesi ve görev dalı senkronizasyonu / `DEV-01-MERGE-BLOCKER-FIX`.
- **Yetki ve kapsam:** Kullanıcının açık onayıyla yalnız `gradlew` Git çalıştırma biti, buna ait WORKLOG/HANDOFF kaydı, düşük maliyetli Gradle yapılandırma kontrolü ve mevcut görev dalı push'u kapsama alındı. PR, merge, `main`, force-push, GUI, cihaz, DEV-02/M0 ve özellik geliştirme kapsam dışı kaldı.
- **Başlangıç kapısı:** Dal `task/DEV-01-project-skeleton`, beklenen ve gerçek HEAD `47f1be0cbe9e666d04dc06ed3acf633ad16ddc58`, worktree temiz ve upstream ile eşleşiyordu: `PASS`.
- **Düzeltme:** `git update-index --chmod=+x gradlew` uygulandı. Git modu `gradlew: 100644 → 100755`; `gradlew.bat: 100644` olarak kaldı. `gradlew` blob kimliği düzeltme öncesi ve sonrası `249efbb032ce46a80c687c0723eb172e85f6a136`; script içeriği değişmedi: `PASS`.
- **Git metadata doğrulaması:** `git ls-files --stage gradlew gradlew.bat`, `git diff --cached --summary` ve `git diff --cached --check` beklenen tek mod değişikliğini doğruladı: `PASS`. Linux/macOS üzerinde `./gradlew` gerçek çalıştırma deneyi `NOT RUN`; bu görev yalnız Git executable metadata doğrulaması sağlar.
- **Gradle kontrolü:** Windows üzerinde mevcut JBR 25 ve `gradlew.bat` ile `--offline --no-daemon projects` çalıştı; root `Picadoosh` ile `:app`, `:core:contracts`, `:core:storage`, `:feature:ai` tanındı ve `BUILD SUCCESSFUL`: `PASS`. Yeni derleme, lint, GUI, emülatör, telefon veya medya testi `NOT RUN`.
- **Kararlar ve güvenlik:** 39 onaylı seçenek kararı, bütün P0 sınırları ve açık `AI-LANG-01` değişmedi. Uygulama/Gradle script içeriği, sürümler, manifest, izinler, medya, model ve yedekleme davranışı değiştirilmedi.
- **Değişen dosyalar:** Git modu dışında içeriği değişmeyen `gradlew`; kayıt için `docs/AGENT_WORKLOG.md` ve `docs/AGENT_HANDOFF.md`.
- **Commit/push sonucu:** `c1f7f3925d01ce8984cdc5b2d8a2993e4b085ac3` (`fix: mark Gradle wrapper executable`) oluşturuldu. GitHub API ile `KurdoJotaro/picadoosh` için `private=true`, `visibility=private`, Actions `enabled=false` doğrulandı. Canlı uzak kapıda görev dalı `47f1be0cbe9e666d04dc06ed3acf633ad16ddc58`, `main` `3c9a8fcbaabeeaee2fafac8ef7149d75df38c137` idi; normal push `PASS`, ardından yerel/upstream görev dalı `c1f7f3925d01ce8984cdc5b2d8a2993e4b085ac3` eşleşti. Force-push, PR veya merge yapılmadı; `main` değişmedi.
- **Sonraki adım:** Bu gerçek sonucu içeren WORKLOG/HANDOFF kapanış kaydı ayrı belge commit'iyle aynı görev dalına senkronize edilir; kesin final HEAD nihai raporda verilir. Ardından dur; DEV-02/M0 veya başka geliştirme başlatma.

### Kayıt M0-01 — 2026-11-01 (+03:00, Europe/Istanbul) — Android medya izinleri ve salt-okunur katalog deneyi

- **worker_id / rol / task / durum:** `codex-root-m0-01-20261101` / Android medya izinleri ve salt-okunur MediaStore deney geliştiricisi / `M0-01` / `READY_FOR_REVIEW_LOCAL — MANUAL EMULATOR CHECKPOINT PENDING`.
- **Başlangıç ve merge kaydı:** Kullanıcı PR #1'i squash merge ile birleştirdi. GitHub API ve fetch kanıtında PR `MERGED`, kaynak `task/DEV-01-project-skeleton`, hedef `main`, squash commit `3b9c87cf367d11528bf1c0aa088f623e4de66774`; yerel `main` yalnız fast-forward ile aynı hashe getirildi. M0-01 dalı temiz/eşleşen `main` üzerinden `task/M0-01-media-permissions` olarak açıldı.
- **Kapsam/kabul:** M0-A/M0-01 yalnız salt-okunur izin+katalog, foto/video MediaStore ID ve volume, tam/kısmi/reddedilmiş/değişmiş erişim, boş koleksiyon ve kayıp URI güvenli durumlarını kapsar. M0-02 taşıma, Xiaomi/gerçek medya, `RELATIVE_PATH`, write/delete/trash/copy-delete, AI/model ve arka plan taraması kapsam dışıdır.
- **Resmî Android stratejisi:** API 35 için `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `READ_MEDIA_VISUAL_USER_SELECTED` tek açık kullanıcı eyleminde istenir. Durum kalıcı depoya yazılmaz; her `onResume` dönüşünde yeniden okunur. Önceki katalog otomatik kullanılmaz, yeniden açık tarama istenir. Photo Picker tekil/çoklu kullanıcının seçtiği URI'leri depolama izni olmadan paylaşmak içindir; Picadoosh'un kendi galeri/katalog görünümü için MediaStore tam/kısmi izin akışı ayrı amaç taşır. Kaynaklar: `https://developer.android.com/about/versions/14/changes/partial-photo-video-access`, `https://developer.android.com/training/data-storage/shared/media`, `https://developer.android.com/training/data-storage/shared/photo-picker`, `https://developer.android.com/training/permissions/requesting`.
- **Uygulama:** `:core:contracts` Android bağımsız izin kapsamı/değişim ve katalog sonuç sözleşmeleri; `:core:storage` Android'e özgü salt-okunur permission reader + sınırlı MediaStore image/video query + URI okunabilirlik probu; `:app` Galeri-first minimum deney ekranı ve açık izin/tarama düğmeleri. İlk açılışta otomatik izin istemi veya katalog sorgusu yok. `:feature:ai` değişmedi ve Android medya erişimi almadı.
- **Güvenli veri sınırı:** Katalog en fazla 100 görünür öğeyi bellekte tutar; `_ID`, `VOLUME_NAME`, content URI, tür, ad, MIME, boyut ve değiştirilme zamanı okur; fiziksel `DATA`/`RELATIVE_PATH` istemez. `SecurityException` erişim kaybı olarak `ACCESS_REVOKED_OR_MISSING` durumuna dönüşür ve öğe silinmiş sayılmaz. Sorgu boşsa başarılı boş sonuç; null/diğer hata sahte boşluk yerine `QueryFailed`.
- **Lifecycle lint değerlendirmesi:** Lint'in `UnsafeLifecycleWhenUsage` ve `RepeatOnLifecycleWrongUsage` kontrolleri transitive lifecycle lint registry uyumsuzluğu nedeniyle hâlâ atlanıyor. Yeni kod lifecycle coroutine API'leri kullanmaz; izin durumu doğrudan `ComponentActivity.onResume()` ile yeniden okunur. Eksik lint kapsamı gizlenmedi ve bağımlılık yükseltmesi yapılmadı.
- **Gerçek otomatik test:** `gradlew --offline --no-daemon --rerun-tasks :core:contracts:testDebugUnitTest :core:storage:testDebugUnitTest :app:assembleDebug :app:lintDebug` `PASS`, `BUILD SUCCESSFUL`, 170 görev. JVM unit toplam `9/9 PASS`: başlangıç Galeri `1`, izin kapsamı/geçişi `2`, sahte katalog/izin/boş/kayıp URI `6`; failure/error/skipped `0`. APK `28,913,287` byte, SHA-256 `95F4D34AA8D2992A00D88F2949FC57BBBD35EDE258ED9CEADA286002805DCE2E`.
- **Lint sonucu:** `PASS`, `0 errors, 6 warnings`: `ObsoleteLintCustomCheck`, `OldTargetApi`, daha yeni compileSdk, Compose BOM, Activity Compose ve Compose compiler bildirimleri. Atlanan iki lifecycle kontrolü yukarıda kayıtlıdır. Build sırasında bir native library'nin strip edilemediği ve olduğu gibi paketlendiği bilgi mesajı görüldü; build başarısız olmadı.
- **Manifest/APK güvenliği:** Kaynak ve APK'da yalnız `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `READ_MEDIA_VISUAL_USER_SELECTED`; APK'da ayrıca AndroidX uygulamaya özel `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`. `INTERNET`, geniş depolama, write, konum izni yok. Statik taramada `ContentResolver.update/delete`, createDelete/createTrash, `RELATIVE_PATH`, copy-delete, ağ istemcisi ve AI modülü Android medya erişimi `NONE / PASS`.
- **Test edilmeyenler:** GUI/emülatör izin diyalogları, sentetik medya yükleme/katalog sonucu, ayarlardan izin değiştirme, gerçek URI açma, Xiaomi 14T, gerçek medya, MediaStore yazma/taşıma/silme, AI/model ve backup `NOT RUN`. Emülatör manuel kontrolü kullanıcı checkpoint'idir; otomatik PASS sayılmadı.
- **Değişen dosyalar:** app manifest/MainActivity/Galeri deney UI/stringleri; yeni contracts izin+katalog sözleşmeleri/testi; storage Kotlin yapılandırması, Android salt-okunur adaptör, saf servis ve sahte veri testleri; bu WORKLOG ve HANDOFF. Yeni üçüncü taraf bağımlılık eklenmedi.
- **Kararlar/P0:** 39 onaylı karar korunur; `AI-LANG-01` açık. Galeri-first, no automatic permission/scan, no delete/trash/copy-delete, ayrı açık kullanıcı kapısı, offline/gizlilik ve sentetik-first sınırları değişmedi.
- **Git/sonraki adım:** Yalnız `task/M0-01-media-permissions`; yerel incelemeye hazır commit bu kayıt sonrasında oluşturulur, hash nihai raporda verilir. Push/PR/merge yok. Sonraki kapı kullanıcının API 35 emülatöründe yalnız sıfırdan üretilmiş sentetik görsel/video ile manuel izin matrisi testidir; M0-02/gerçek cihaz için ayrı onay gerekir.

### Kayıt M0-01-MANUAL-REVIEW — 2026-11-01 (+03:00, Europe/Istanbul)

- **worker_id / rol / task / durum:** `codex-root-m0-01-manual-review-20261101` / kullanıcı manuel kanıtını sınıflandırma, test boşluğu analizi ve hedefli otomatik test / `M0-01-MANUAL-REVIEW` / `READY_FOR_REVIEW_LOCAL — NO PUSH`.
- **Başlangıç kapısı:** `task/M0-01-media-permissions`, beklenen ve gerçek HEAD `ce2dfa320dac78a771e0c1da7b1877f87b46d2dd`, temiz worktree: `PASS`. 39 karar/P0 korundu; `AI-LANG-01` açık.
- **Kullanıcı kanıtı:** Pixel 8 / Android 15 / API 35 emülatöründe ilk açılışta otomatik izin yok, izinsiz tarama disabled, kullanıcı eylemiyle sistem izin penceresi, ret sonrası erişim kapalı, kısmi fotoğraf erişiminde `3/4`, tam fotoğrafta `4/4`, MediaStore ID/tür/volume görünümü, izin değişimi algısı, yalnız düğmeyle katalog yenileme, ayarlardan revoke sonrası önceki kataloğun gizlenmesi ve video ret/kısmi/tam akışları `PASS (USER-VERIFIED)`. Tekrarlı ret sonrası sistem penceresinin yeniden görünmemesi `OBSERVED (USER-VERIFIED)`; ajan GUI/emülatör çalıştırmadı.
- **Fixture sapması:** Dört test görseli Google üzerinden indirilen doğa fotoğrafları; video file-examples.com üzerinden doğrudan emülatöre indirilen yaklaşık 18 MB, 1920×1080, 30 saniye MP4 idi. Xiaomi kişisel medyası değil ve yalnız salt-okunur izole emülatörde kullanıldı; ancak özel üretilmiş sentetik/provenance-kilitli fixture değildir. İçerik Git/rapor/CI'a alınmadı. İzin semantiği için yeniden test zorunlu görülmedi; tekrar üretilebilir fixture/lisans ve M0-02 mutasyon kapısı açısından sapma açık kalır.
- **Mevcut otomatik kapsam:** `empty visible collection is a successful empty result` boş koleksiyon; `permission loss during query is explicit` sorgu `SecurityException`; `stale or inaccessible uri is not reported as deleted` erişilemeyen URI; permission snapshot testleri denied/selected/images/videos/mixed/full ve grant/revoke/scope değişimini doğrular. Üretim `onResume` kodu görünür kataloğu `RefreshRequired` yapar; bu davranış kullanıcı revoke testiyle doğrulandı fakat ayrı Activity/instrumentation otomasyonu yok.
- **Eklenen hedefli testler:** `video-only access never queries images`; `mixed full-image and selected access queries both types`; `non-security query failure is not reported as an empty collection`; `revoked permission while opening a cached uri is access loss`. Üretim kodu, manifest ve mimari değiştirilmedi.
- **Gerçek otomatik sonuç:** `gradlew --offline --no-daemon --rerun-tasks :core:contracts:testDebugUnitTest :core:storage:testDebugUnitTest` `PASS`, `BUILD SUCCESSFUL`, 32 görev. Contracts `3/3`, storage `10/10`, toplam `13/13`; failure/error/skipped `0`. Bu turda uygulama üretim kodu değişmediği için assemble/lint yeniden çalıştırılmadı (`NOT RUN`); önceki M0-01 commit kanıtı assemble `PASS`, lint `0 error/6 warning` olarak korunur.
- **Senaryo sonucu:** Boş koleksiyon `PASS (FAKE UNIT)`; kayıp/inaccessible URI `PASS (FAKE UNIT)`; revoke sonrası eski URI `PASS (FAKE UNIT SecurityException)`, gerçek Android eski URI açma `NOT RUN`; genel query failure boş sayılmıyor `PASS (FAKE UNIT)`; SecurityException erişim kaybı `PASS (FAKE UNIT)`; foto/video ayrı ve mixed sorgu kapsamı `PASS (FAKE UNIT)`; geçici katalog kimliğinin kalıcı güven sayılmaması `PASS (USER-VERIFIED revoke + CODE REVIEW)`, ayrı instrumentation `NOT RUN`.
- **Açık risk/defer:** Tekrarlı ret sonrası sistem diyaloğu açılmıyorsa mevcut ekran güvenli biçimde taramayı kapalı tutar, ancak uygulama ayarlarına yönlendiren özel UX yok; bu M0-01 güvenlik blocker'ı değil, sonraki izin UX incelemesinde ele alınabilir. API 35 emülatöründe tamamen boş koleksiyon, gerçek stale URI açma ve provider hata enjeksiyonu manuel olarak çalıştırılmadı. Xiaomi/gerçek medya/M0-02 yok.
- **Değişen dosyalar:** Yalnız `core/storage/.../ReadOnlyMediaCatalogServiceTest.kt`, `docs/AGENT_WORKLOG.md`, `docs/AGENT_HANDOFF.md`. Yerel güvenlik kontrolü ve commit sonrası dur; push/PR/merge yok.

### Kayıt M0-01-URI-RACE-FIX — 2026-11-01 (+03:00, Europe/Istanbul)

- **worker_id / rol / task / durum:** `codex-root-m0-01-fix-20261101` / URI hata sınıflandırması ve asenkron katalog sonucu geçersizleştirme düzelticisi / `M0-01-URI-RACE-FIX` / `READY_FOR_REVIEW_LOCAL — NO PUSH`.
- **Başlangıç kapısı:** `task/M0-01-media-permissions`, beklenen ve gerçek HEAD `bbaaa81e2db084d944b1dfb33cfe5f783a87a3fd`, temiz worktree: `PASS`. `main` değiştirilmedi; yalnız raporlanan iki bulgu ve hedefli regresyon kapsamı uygulandı.
- **Bulgu A / kök neden ve düzeltme:** Android `openFileDescriptor(uri, "r")` kayıp URI için `FileNotFoundException` üretebilir; bu checked exception önceki `SecurityException`/`RuntimeException` yakalamasına girmiyordu. `checkReadability` artık yalnız `SecurityException` ve `FileNotFoundException` için `ACCESS_REVOKED_OR_MISSING` üretir. Genel `RuntimeException` yakalaması kaldırıldı; beklenmeyen programlama hataları gizlenmez. Null descriptor yolu `false` üzerinden aynı güvenli sonuca gider; gerçek descriptor `use` ile kapanır. Sorgu hatası/boş koleksiyon ayrımı değiştirilmedi.
- **Bulgu B / kök neden ve düzeltme:** İzin boolean'ları aynı kalırken kısmi seçim kümesi değişebilir ve devam eden eski sorgu sonradan UI durumunu ezebilirdi. Yeni ana-thread `CatalogRequestGate`, her taramaya monoton nesil verir; yeni tarama, izin seçme akışı, permission callback, `onResume` ve `onDestroy` önceki nesilleri geçersiz kılar. MainActivity yalnız güncel neslin başarı/hata sonucunu `publishIfCurrent` ile yayımlar; geç sonuç loading veya katalog durumunu değiştiremez. Otomatik MediaStore sorgusu eklenmedi.
- **Regresyonlar:** Storage'a gerçek `FileNotFoundException`, `SecurityException`, null-descriptor karşılığı, genel sorgu hatası ayrımı ve beklenmeyen readability hatasının gizlenmemesi kapsamı; app'e scope değişimi, yeni taramanın eskisini geçmesi, revoke sonrası geç sonuç, aynı permission boolean'larıyla partial selection değişimi ve geç hatanın yeni başarıyı bozmaması için deterministik nesil testleri eklendi. Rastgele sleep/zamanlama yok.
- **Gerçek test:** `:core:contracts:testDebugUnitTest :core:storage:testDebugUnitTest :app:testDebugUnitTest` çevrimdışı `PASS`: contracts `3/3`, storage `12/12`, app `5/5`, toplam `20/20`; failure/error/skipped `0`. `projects` dört modülü tanıdı; contracts/storage/AI AAR + app debug APK ve `:app:lintDebug` `PASS`. APK `28,936,302` byte, SHA-256 `8807DAED5CCCFB32BF0EC14F29DA039F743CF5B002D4D36776998FF6618BDAA2`.
- **Lint:** `0 error / 6 warning`; `ObsoleteLintCustomCheck`, `OldTargetApi`, compileSdk, Compose BOM, Activity Compose ve Compose compiler bildirimleri. `UnsafeLifecycleWhenUsage` ile `RepeatOnLifecycleWrongUsage` hâlâ registry uyumsuzluğu nedeniyle atlanıyor. Düzeltme yeni lifecycle/coroutine API'si kullanmadı.
- **Güvenlik:** Kaynak ve APK izinleri yalnız `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `READ_MEDIA_VISUAL_USER_SELECTED` ve AndroidX uygulamaya özel receiver izni. Statik taramada update/delete/trash/write/`RELATIVE_PATH`, ağ/telemetri, background scan, persistable URI ve `:feature:ai` medya erişimi yok. Secret, kişisel yol/medya, model, yedek, build çıktısı ve >1 MiB değişen dosya yok; `git diff --check PASS`.
- **Değişen dosyalar:** `app/build.gradle.kts`; `MainActivity.kt`; yeni `CatalogRequestGate.kt` ve beş JVM testi; storage servis ve testi; WORKLOG/HANDOFF. JUnit mevcut version catalog kaydıyla yalnız app test kapsamına bağlandı; yeni harici sürüm/üretim bağımlılığı veya Android izni yok.
- **Kararlar / kanıt sınırı / Git:** 39 karar ve P0 sınırları korundu; `AI-LANG-01` açık. GUI, emülatör, telefon, gerçek medya ve gerçek Android stale URI deneyi `NOT RUN`; düzeltme unit+build+static review kanıtıdır. Yerel commit bu kayıt sonrası oluşturulur; push/PR/merge/force-push yok. Sonraki adım kullanıcı kod incelemesi ve ayrı senkronizasyon onayıdır.

### Kayıt M0-01-PR-REVIEW-SYNC — 2026-11-01 (+03:00, Europe/Istanbul)

- **worker_id / rol / task / durum:** `codex-root-m0-01-pr-review-20261101` / bağımsız düzeltme incelemesi, güvenlik kapısı ve görev dalı senkronizasyonu / `M0-01-PR-REVIEW-SYNC` / `READY_TO_PR — BRANCH PUSH PASS — NO PR`.
- **Başlangıç:** `task/M0-01-media-permissions`, beklenen ve gerçek HEAD `c3f6a6b21fde06c705cf247538fc2787762a8ac6`, temiz worktree `PASS`; yerel ve `origin/main` `3b9c87cf367d11528bf1c0aa088f623e4de66774`, değişmedi.
- **Bağımsız kod kararı:** URI zinciri `AndroidReadOnlyMediaCatalog.checkReadability → ReadOnlyMediaCatalogService → AndroidMediaStoreQuerySource.canOpen → openFileDescriptor(..., "r")?.use` olarak doğrulandı. Null descriptor güvenli false; `SecurityException`/`FileNotFoundException` erişim kaybı; beklenmeyen runtime okunabilirlik hatası dışarı taşar; query runtime ayrı `QueryFailed`, empty ile karışmaz. Bulgu A kapalı, blocker yok.
- **Yarış zinciri:** `CatalogRequestGate` yalnız main-thread çağrılarında kullanılıyor. Yeni tarama `beginRequest`; izin düğmesi/callback, `onResume` ve `onDestroy` `invalidate`; background sonucu `runOnUiThread` içinde tek `publishIfCurrent` kapısından sonra permission tekrar kontrolü ve bütün sonuç/loading yazmalarını yapar. Main looper sıralaması nedeniyle gate kontrolü ile state yazımı arasına başka lifecycle/user event giremez. Aynı boolean'lı partial reselection dahil eski başarı/hata/loading yeni state'i ezemez; otomatik query yok. Bulgu B kapalı, blocker yok.
- **Sınıflandırma:** `BLOCKER: none`. `IMPORTANT:` beş app JVM testi gate semantiğini deterministik doğrular ancak `MainActivity` lifecycle entegrasyonunu otomatik çalıştırmaz; entegrasyon bu tur code-review kanıtıdır ve mevcut basit main-thread bağlantıda merge engeli sayılmadı. `DEFERRED:` gerçek Android stale URI/provider fault, tamamen boş emülatör koleksiyonu, Xiaomi ve tekrarlı-ret ayarlar UX'i; hepsi önceki sınırlarla `NOT RUN`/açık.
- **Tekrar doğrulama:** Çevrimdışı `--rerun-tasks` ile contracts `3/3`, storage `12/12`, app `5/5`, toplam `20/20 PASS`; failure/error/skipped `0`. `projects`, dört modül AAR/APK build ve lint `PASS` (`0 error/6 warning`). İki lifecycle lint denetimi registry uyumsuzluğuyla atlanıyor; yeni lifecycle API yok. Bu tur APK `28,913,287` byte / SHA-256 `84A949DB2E6C21D079F2C2721EA8B3CB1A73D35CE212B0955F743056CB21CF20`.
- **Güvenlik:** `git diff --check PASS`; tracked >1 MiB, credential, kişisel yol, medya/model/yedek/build çıktısı yok. Kaynak izinleri yalnız üç visual-media read izni. Statik taramada write/update/delete/trash/`RELATIVE_PATH`, internet/ağ/telemetri, background scan, persistable URI ve AI medya erişimi yok.
- **GitHub kapısı/push:** GitHub API: `KurdoJotaro/picadoosh`, `private=true`, `visibility=private`, default `main`, Actions `enabled=false`. Uzak görev dalı push öncesi yoktu. Normal `git push --set-upstream origin task/M0-01-media-permissions` `PASS`; yerel/upstream/uzak HEAD `c3f6a6b21fde06c705cf247538fc2787762a8ac6`, ayrışma `0/0`. Force-push, PR, merge ve `main` push yok.
- **Kapanış:** Bu gerçek sonucu içeren WORKLOG/HANDOFF yalnız-belge commit'iyle aynı görev dalına normal push edilir; kesin final HEAD nihai raporda verilir. 39 karar/P0 korundu, `AI-LANG-01` açık. Sonraki adım kullanıcı PR onayıdır; ajan PR oluşturmaz ve M0-02/DEV-02 başlatmaz.

### Kayıt M0-01-CLOSURE-DOC — 2026-11-01 (+03:00, Europe/Istanbul)

- **worker_id / rol / task / durum:** `codex-root-m0-01-closure-doc-20261101` / M0-01 merge sonrası kanonik dokümantasyon kapanışı / `M0-01-CLOSURE-DOC` / `READY_TO_PR — CLOSURE DOCUMENTATION PREPARED — OFFICIAL CLOSED AFTER MERGE`.
- **Başlangıç ve kapsam:** Temiz, eşleşen `main` / `origin/main` `dc3349962310fb975cbe1bc2730b8e61d90284ad`, ayrışma `0/0`. Güncel `main` üzerinden yeni `docs/M0-01-closure` dalı açıldı. Yalnız `docs/AGENT_WORKLOG.md` ve `docs/AGENT_HANDOFF.md` değiştirildi; kod, manifest, Gradle, test ve yapılandırma değişmedi.
- **PR #2 / squash merge:** `https://github.com/KurdoJotaro/picadoosh/pull/2` GitHub API ve Git topolojisiyle `MERGED`; hedef `main`, kaynak `task/M0-01-media-permissions`. Squash commit `dc3349962310fb975cbe1bc2730b8e61d90284ad`; önceki `main` `3b9c87cf367d11528bf1c0aa088f623e4de66774`; görev dalı HEAD `8dd02972e3513e849c7d5ff3492351c5561d347a`. Squash commit tek ebeveynle eski `main`e bağlı ve ağaç kimliği görev dalı ağacıyla eşleşti.
- **Yerel senkronizasyon:** Yerel `main`, yalnız fast-forward ile `origin/main`e getirildi; yerel/uzak HEAD eşleşmesi ve ayrışma `0/0`, temiz worktree `PASS`. M0-01 görev dalı yerel ve uzakta silinmeden korundu. GitHub repo `Private`; Actions `Disabled`.
- **Önceki Codex test kanıtı:** Contracts `3/3 PASS`, storage `12/12 PASS`, app `5/5 PASS`, toplam `20/20 PASS`; failure/error/skipped `0`. APK/AAR build `PASS`; lint `0 error / 6 warning`. Bunlar bu dokümantasyon görevinde yeniden çalıştırılmadı; önceki doğrulanmış terminal kanıtıdır.
- **Son kullanıcı kanıtı:** Pixel 8 / Android 15 / API 35 üzerinde tam erişimde `4 fotoğraf + 1 video`; kısmi erişime geçince eski beş kaydın gizlenmesi; yalnız kullanıcı başlatmalı taramayla seçili `2 fotoğraf + 1 video`; izin tamamen kaldırılınca eski kayıtların kaybolması ve tarama düğmesinin devre dışı kalması `PASS (USER-VERIFIED)`. Son üç regresyon adımı kullanıcı doğrulamasıdır; ajan GUI/emülatör testi gibi gösterilmez.
- **Kod/güvenlik durumu:** Dört modül, salt-okunur MediaStore sınırı, kayıp URI hata yönetimi ve `CatalogRequestGate` düzeltmeleri squash commit içinde. Otomatik arka plan taraması, update/delete/trash/move veya diğer medya mutasyonu ve yeni ağ/telemetri yok. 39 onaylı karar değişmedi; `AI-LANG-01` açık.
- **Açık kontroller:** Gerçek Android stale URI açma, provider hata enjeksiyonu, tamamen boş emülatör medya koleksiyonu ve Xiaomi 14T doğrulaması `NOT RUN`. Tekrarlı izin reddinden sonra sistem ayarlarına özel yönlendirme UX'i ertelendi. `UnsafeLifecycleWhenUsage` ve `RepeatOnLifecycleWrongUsage`, lifecycle lint registry uyumsuzluğu nedeniyle atlandı; tamamlanmış test sayılmaz.
- **Durum ayrımı:** `M0-01 implementation: COMPLETE`; `PR #2: MERGED`; `main synchronization: COMPLETE`; `closure documentation: READY_TO_PR / merge pending`. Bu dokümantasyon dalı `main`e merge edilmeden kanonik durum koşulsuz `M0-01 CLOSED` değildir. Kapanış PR'si merge edildiğinde `M0-01 CLOSED` geçerli olur.
- **Belge kontrolü / Git:** UTF-8/Markdown yapısı `PASS`; diff yalnız iki izinli kayıt dosyası; `git diff --check PASS`; secret, kişisel veri ve yerel yol taraması `PASS / NONE`. Tek dokümantasyon commit'i yalnız `docs/M0-01-closure` dalına normal push edilir; PR/merge/force-push ve `main` push yok. Sonraki adım kullanıcı tarafından dokümantasyon PR'sinin oluşturulmasıdır; M0-02/DEV-02 başlatılmaz.
