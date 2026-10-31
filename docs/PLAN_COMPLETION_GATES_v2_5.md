# Yerel Akıllı Galeri — Planlamayı Kapatma ve Codex Devri Kapıları v2.5

**Yalnız planlama belgesidir.** Uygulama kodu/derleme/emülatör/gerçek telefon testi yok.  
**Onaylı kararlar:** 36 F/T/D + ST-01=C + DIST-01=A. Diğer geçici öneriler `DRAFT`, `CANDIDATE` veya `GATE PENDING`.

## Tamamlananlar

- [x] Ürün/kapsam F-01..F-15 (ilk sürüm/ertelendi/kapsam dışı)
- [x] Teknik güvenlik T-01..T-14 ve geliştirme D-01..D-07
- [x] Sağlayıcıdan bağımsız worker protokolü ve değişiklik/handoff belgeleri — **taslak**, gerçek depoya kurulmadı
- [x] ST-01=C; iki fiziksel `Silinecekler` yerleşimini sentetik cihaz testine bırak
- [x] DIST-01=A; dağıtım başlangıçta hedeflenmez; kodun nihai lisansı seçilmedi
- [x] API port ve veri şeması taslakları; UX hata/izin/kurtarma kabul durum matrisi
- [x] Bağımlılık/model/weights lisans ve yayın politikası — süreç belli, her eser henüz tek tek onaylanmadı

## Kapanması gereken planlama kapıları (Codex'ten önce)

| Kapı | Çıktı | Bitiş kanıtı | Durum |
|---|---|---|---|
| PL-1 | Ana şartname ve 38 kararın tek kaynakta tutarlılığı | Giriş F/T/D, ST-01, DIST-01 sayım ve link denetimi | DOCUMENTED, REVIEW PENDING |
| PL-2 | Kritik aday model / runtime / tokenizer `Dependency Register` | Her aday gerçek upstream revizyonu, lisansı, kaynak URL'si, boyut ve `REVIEW_PENDING/ALLOWED/BLOCKED` | PARTIAL — model kimlikleri, revizyonlar açık |
| PL-3 | Akış UX taslakları, 12 ana ekran + hata/izin durumu | UX-01..20 kabul tablosu, kullanıcı onaylı davranışlarla çelişmez | DOCUMENTED, REVIEW PENDING |
| PL-4 | ADR: güvenli move, model indeksi, yedek şeması, veri geçişi | P0 invariants, state machine, snapshot format version ve migration planı | PARTIAL |
| PL-5 | Geçici toolchain versiyonları + teyit bağlantıları | G1 matrix candidate ve örnek temiz derleme planı; gerçek derleme Codex aşamasında | DOCUMENTED CANDIDATE |
| PL-6 | Codex worker'a tek başlangıç yönlendirmesi | AGENTS, PROJECT_PLAN, WORKER_PROTOCOL, HANDOFF, WORKLOG, ADR, task DAG ve yayın gate'i aynı ZIP'te | DOCUMENTED, REPO NOT BUILT |

## Kod aşamasına bırakılan deneyler (planlama engeli değildir, işlev açma engelidir)

- Gradle ve Android Studio kurulum/temiz derleme.
- Xiaomi 14T'de MediaStore testleri (ST-01 A/B); insanın kesin fiziksel hedef seçimi.
- Şifreli yedeğin uninstall sonrası password-only restore kanıtı.
- AI model performans/Türkçe kalite/yüz embedding lisansı ve yanlış gruplama testleri.
- Android 15/HyperOS batarya/ısı/background/12k arşiv salt-okunur tarama.

## Yeni Codex oturumu için kısa görev tanımı

**Amacın:** Önce `AGENTS.md`, `docs/PROJECT_PLAN.md`, `docs/WORKER_PROTOCOL.md`, `docs/AGENT_HANDOFF.md`, `docs/AGENT_WORKLOG.md`, `docs/adr/`, `docs/LICENSE_AND_DISTRIBUTION_POLICY_v2_5.md`, `docs/DEPENDENCY_REGISTER.tsv` oku. `DIST-01=A` kişisel kullanım; repo private ilk güvenli varsayım, public/publishing yok. T-01/T-13 gizli medyaya dokunma; önce sentetik test ve plandaki kapıları uygulama. Görevin kapsamı dışına çıkma; gerçek test yapmadığını PASS yazma. 

**En güvenli ilk uygulama adımı:** DEV-00: Git/worker kaydı/teknik araç zinciri ve dört boş modül; önce sentetik test, sonra read-only MediaStore. Bu bir planlama önerisidir, burada çalıştırılmadı.
