# ARCH-UX-01 — UI ile veri/AI/medya mutasyonu sözleşmeleri v2.6

**Belge niteliği:** Gereksinim düzeyi arayüz ve durum sınırı; Kotlin uygulaması değildir. Karar: UX-NAV-01=A ONAYLI, dört modüllü mimari D-05 ONAYLI, ayrıntılar DRAFT.

## Girdi/çıktı portları (kavramsal)
| Port / adaptör sözleşmesi | Yalnız okuma / mutasyon | Sorumlu sınır | P0 kontrol |
|---|---|---|---|
| MediaCatalog.observePaged(scope,sort,filter) | read-only | `:core:storage` | İzin kapsamını koru; kısmi erişim açık |
| GalleryState / RouteResolver | UI, no file mutation | `:app` | Başlangıç `Gallery`; AI modeli zorunlu değil |
| SearchIndex.query(text, filters, modelSpace) | read-only | `:feature:ai` + contracts | Yalnız uyumlu indeks; temel metadata araması her zaman korunur |
| MediaCatalog.searchMetadata(query, filters) | read-only | `:core:storage` | Model/embedding olmasa da foto-video, dosya adı, klasör ve tarih araması |
| SelectionBatch.fromUserSelection(mediaIds, revisions) | yalnız UI/metadata | `:app` + contracts | Galerideki fotoğraf/videoları AI önerisinden bağımsız seçilebilir kıl |
| ScanController.start/pause/checkpoint | indeks/metadata yazımı | `:feature:ai` orkestrasyon; storage | İdempotent; otomatik kapalıysa iş yok |
| ProposalRepository.review(batchId, selectionDelta) | yalnız öneri/metadata | `:core:storage` | İlk tikli F-13; öneri asla yetki değil |
| ApprovalGate.requestExplicitConsent(selectionBatchId,itemRevisions,destination) | onay oluşturma | `:app` UI + contracts | Kaynak `USER_SELECTION` veya `AI_PROPOSAL`; revisions/adet/hedef değişiminde önceki onay geçersiz |
| MoveCoordinator.move(approvalToken) | gerçek media move | `:core:storage` | Yazma öncesi journal, OS izin, RELATIVE_PATH; no copy-delete/trash |
| MoveCoordinator.reconcileUnknown(opId) | doğrulama/read-only | `:core:storage` | Belirsizde otomatik tekrar hareket yok |
| UndoCoordinator.undo(operation, selectedIds) | izinli ters media move | `:core:storage` | Yalnız doğrulanmış kaynak/hedef, overwrite yok |
| BackupCoordinator.backup/restore | yalnız metadata koruma | `:core:storage` | Şifreleme, parolayla bağımsız recovery, diff preview |
| DiagnosticsRepository.readRedacted | metaveri read-only | storage/app | özel yüz/media path/log gönderme yok |

`ApprovalGate` için başlangıç kayıt alanları `batch_uuid`, `explicit_confirmation_time`, `approved_media_uuids`, `approved_revisions`, `target_path`, `operation_id`, `consent_state`; token yalnız uygulama seviyesinde yetki taşıyan bir tasarım nesnesidir, Android OS izinlerinin yerine geçmez. Kullanıcı onayı sistemde kalıcı işleme dönüştürülmeden önce eksiksiz item kümesi doğrulanmalı. Taşıma commit başarısı yalnız içerik sağlayıcının ve sonradan yapılan kimlik doğrulamasının gözlemiyle raporlanır.

## Navigasyonun mutasyon sınırı
`Gallery`, `Smart`, `Categories`, `People`, `Search`, `Viewer` sadece okur veya uygulama indeks/etiket metadata'sı değiştirir; doğrudan medya dosyasını taşıyan/çöpe atan çağrı içermez. Tek mutasyon girişi, önceden seçilmiş item revizyonları için **ayrı, açık insan onayı sonrası** MoveCoordinator; işlem başarısızsa orijinal medya korunur. Yanlışlıkla yeniden yönlendirme, widget action veya AI callback onayı oluşturamaz.

## Veri ve durum sürümlendirmesi
- `proposal_batch` / `proposal_item`: `source_scope_revision`, `model_id/space_id`, `suggested_selected=true`, `current_selected`, `reviewed_by_user`, `media_revision`, `decision_timestamp`.
- `navigation_context`: küçük route anahtarları; `view_filters`/`saved_filter` DB; `scan_scope` ve `auto_run` kalıcı settings.
- Öneri paketinin fotoğraflarından biri silinmiş/yeri değişmiş/kimlik belirsizse eski 'selected' işaretinden hareket yetkisi çıkarılmaz, öğe `STALE` olarak incelenir.
- Erişilebilirlik text/semantics altta taşınan state'e dayanır; animasyon bir durum kaynağı değildir.

## Hata sınıflandırması
`NEEDS_MEDIA_PERMISSION`, `PARTIAL_MEDIA_ACCESS`, `MISSING_MODEL`, `INCOMPATIBLE_MODEL`, `SCAN_PAUSED_BY_USER`, `SCAN_PAUSED_BY_DEVICE`, `DESTINATION_UNVERIFIED`, `MOVE_PERMISSION_DENIED`, `MOVE_NAME_CONFLICT`, `MOVE_IDENTITY_UNCERTAIN`, `BACKUP_UNREADABLE`, `RESTORE_REQUIRES_PASSWORD`, `DB_MIGRATION_FAILED`, `SAFE_MODE_ACTIVE`. Bu liste Kotlin enum kararı değil, ekran metni ve test uçları için ürün sözleşmesidir.

## Doğrulama taslağı
- Compose UI: cold start/gallery; nav switch/Back; screen reader/long-press alternative; selection counts; terminal consent screen.
- Integration: process death ve döndürme sırasında proposal selection/filters/scroll anchor; stale id; iznin geri alınması.
- Fault injection: iki kez basılan onay; ani crash; disk dolması; URI/volume değişimi; tanılama redaction.
- P0 real-media protection: test önce synthetic fixtures only; fiziksel hedef ve backup recovery kanıtı olmadan gerçek arşivde mutasyon gate closed.

**Bağlantı:** `docs/UX_NAVIGATION_SPEC_v2_6.md`; `docs/UX_ACCEPTANCE_MATRIX_v2_6.md`; `docs/adr/ADR-0003-GALLERY-FIRST-START.md`.

## 2026-10-31 Red-team sonrası normatif açıklama (RT-01)
- `F-07` ertelense de **manuel seçilmiş video ve fotoğraflar** `S01 Galeri`/klasör görünümünden `SelectionBatch(source=USER_SELECTION)` üretir. AI önerisi `source=AI_PROPOSAL` ile aynı `ApprovalGate` ve son onay ekranından geçer. Hiçbir `SelectionBatch` kendiliğinden taşıma yetkisi değildir. Onay tokenı seçilen öğe/revizyon/hedef/scope ile bağlı olmalı, işlemden hemen önce yeniden doğrulanmalı.
- `S03` global arama model varken de `MediaCatalog.searchMetadata` çıktısını korur. Semantik model yalnız uyumlu fotoğraflara ek sonuç üretir; vektörü olmayan videolar tarih/isim/klasör filtresinde görünür.
- `:feature:ai` içine `Context`/`ContentResolver` medya erişimi için iletilmez; `:core:storage` tarafından açılan salt-okunur `InputStream`/FD ve güvenli decode edilmiş veriler kullanılır. Android SDK sınıflarına erişimi derleyici tek başına engellemediğinden AI modülünde mutasyon çağrılarını yasaklayan statik inceleme + PR testi zorunludur. Bu, işletim sistemi güvenlik sandbox'ı olarak sunulamaz.
- İnsan onayı ile Android `createWriteRequest` sistem onayı ayrı kapılardır. Her bir öğe yazılmadan önce URI erişimi, seçilmiş öğe ve revizyon tekrar doğrulanır. Çoklu taşıma tek atomik işlem değildir; öğe başına kalıcı journal zorunlu.
- Kişi/kategori etiketlerinin model bağımsız kalması değişmez; otomatik kategori prompt dili ve UI adı ayrıca sürümlenir.
