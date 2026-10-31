# Yerel Akıllı Galeri — Fiziksel Silinecekler Kararı ve M0 Test Sözleşmesi v2.4

**ST-01 = ONAYLI:** Kullanıcı **C** seçti: A tek `DCIM/Silinecekler/` ve B `Pictures/Silinecekler/` + `Movies/Silinecekler/` tasarımlarının her ikisi gerçek Xiaomi 14T üzerinde yalnız sentetik medya ile denenir. **Varsayılan hedef henüz kararlaştırılmadı.** A veya B başka cihazlarda otomatik çalışır diye varsayılmaz. Kopyala-sil yok, silme yok, sistem trash yok. Her hareket ayrı kullanıcı onaylı doğrudan MediaStore isteği olarak yapılır.

**Durum:** Yalnız tasarım; test `NOT RUN`. Ayrıntılı tablo ve durum makinesi `docs/PROJECT_PLAN.md` §24.

## Test çıktısı ve karar kapısı

| Görev | Çıktı | Kritik koşul |
|---|---|---|
| M0-FOLDER-01 | A/B foto+video, izin/çatışma/reboot/undo/abrupt kill sonuç matrisi | Eksik test için PASS yazma |
| ADR-FOLDER-RESULT | Hangi hedefin hangi medya türünde çalıştığını anlatan gerçek kanıtlar | Varsayılan konumu insan belirler; test otomatik karar değildir |
| UI-SILINECEKLER | Öğelerin gerçek fiziksel konumu ve taşınma durumu | Sistemin çöp kutusu ile karıştırma |
| QA-FOLDER | İçerik hash kontrolü ve unknown reconciliation | Otomatik tekrar yok, overwrite yok, delete/trash yok |

## Kaynaklar

- https://developer.android.com/training/data-storage/shared/media
- https://developer.android.com/reference/android/provider/MediaStore.MediaColumns
