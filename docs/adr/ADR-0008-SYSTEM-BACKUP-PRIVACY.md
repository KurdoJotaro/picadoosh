# ADR-0008 — Android sistem yedeği / yerel mahremiyet kapısı

- Durum: **DRAFT**; T-02/T-12/DIST-01 kararlarını değiştirmez.
- Tarih: 2026-10-31
- Sahip: planning-model-security
- Tespit: Android Auto Backup bazı uygulama dosyalarını varsayılan olarak buluta taşıyabilir; `allowBackup=false` Android 12+ OEM D2D davranışını her zaman kapsamayabilir.
- Uygulama görevi: `allowBackup`, `dataExtractionRules` ve platform/OEM gerçek restore yollarını ayrı denetle, foto/yüz/embedding/log/metadata uygulama veri dizini buluta istemsiz gitmesin; yerel şifreli backup kullanıcı denetiminde olsun.
- Ürün kapısı: `SEC-13` geçmeden 'tamamen yerel/gizli' sözünü kesinleştirme.
- Kaynak: https://developer.android.com/identity/data/autobackup
- Test: NOT RUN.

## v2.9.3 ek sistem yedekleme asgari kapısı
- `android:allowBackup` ve `android:dataExtractionRules` (bulut yedeği ve cihazlar arası aktarımı kapsayacak şekilde) yapılandırılmalı ve emulator + Xiaomi üzerinde doğrulanmalıdır. Room DB, yüz embeddingleri, tanılama ve gizli metadata için `getNoBackupFilesDir()` seçeneği ve açık exclude kuralları değerlendirilmeli; **tümünü otomatik olarak taşımak** yerine migrasyon, yedek/kurtarma ve erişilebilirlik etkileri test edilmelidir.
- İşletim sistemi/içerik sağlayıcı/OEM cihaz aktarımının kesin sıfır etkisi yalnız manifest metniyle garanti edilmez; `SEC-13` çalıştırılmadan `PASS` yazılmaz.
