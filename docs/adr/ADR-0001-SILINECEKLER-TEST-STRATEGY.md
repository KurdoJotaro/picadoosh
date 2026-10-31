# ADR-0001 — Silinecekler fiziksel klasör deneme stratejisi

- Tarih: 2026-10-31
- Durum: **ONAYLI test stratejisi** / **Açık varsayılan hedef**
- İnsan kararı: ST-01 / **C**
- Kapsam: T-01, T-13, T-14, F-13
- Seçenek A: DCIM/Silinecekler (foto+video)
- Seçenek B: Pictures/Silinecekler (foto) + Movies/Silinecekler (video)
- Karar: Her iki seçeneği sentetik medyayla deney; Android/Xiaomi izin ve MediaStore kısıtları nedeniyle sonuç olmadan varsayılan seçme.
- Kesin güvenlik: copy-delete fallback, Android trash, delete, overwrite YASAK. Hatalı/UNKNOWN hareket otomatik tekrar edilmez; orijinal korunur.
- Kanıt: docs/PROJECT_PLAN.md §24 M0-FOLDER-01 sonuçları; henüz NOT RUN.
- Nihai varsayılan: Kullanıcı gerçek sonuçlardan sonra seçer; worker tek taraflı seçmez.
