# ADR-0009 — Dil bağımsız arama mimarisi ve Türkçe kullanıcı deneyimi

**Status:** ACCEPTED (deneyle seçim yaklaşımı); model, çeviri ve A/B/C teknik rota UNDECIDED. **Date:** 2026-10-31.

## Context
F-12 doğal dil görsel arama, Türkçe kullanıcı etkileşimi ve offline veri mahremiyeti. Türkçe model zorunluluğu kaliteli İngilizce görsel modelleri gereksiz dışlayabilir. Arayüz dili ile encoder dili birbirinden ayrılabilir. Telefonun interneti yavaş, model alanı ve RAM sınırlı.

## Decision process (insan yönlendirmesi; teknik seçim açık)
Türkçe UI ve sorgu deneyimi korunur. Metin+görsel arama modelinin eğitim dili sağlayıcıdan bağımsızdır. Çok dilli TR doğrudan ve cihaz içi TR→EN+EN encoder yolları benchmark ile seçilir. İngilizce kullanıcı arayüzü zorunlu değildir. Yalnız çevrimdışı inference; ilk model paketini açık kullanıcı indirme/USB süreciyle al. 39 önceki onaylı seçenek kararı korunur; AI-LANG-01 bu toplamı artıran bir A/B/C seçimi değildir.

## Technical consequences (öneri, model seçimi değil)
- Portlar `QueryLanguageStrategy`, `OfflineTranslator`, `TextEncoder`, `ImageEncoder`, `SearchIndex`.
- Model/tokenizer/index/provenance revizyon id; vektör uzayı ayrımı. Orijinal Türkçe sorgu ve kullanıcı kategori etiketleri korunur.
- M0 önce A/B/C benchmark, üç yolun lisans ve cihaz maliyeti. Eşleşmeyen model çiftini birleştirme. Çeviriyi zorunlu ilk bağımlılık yapma.
- Çeviri bulunamazsa telefon dışına sorgu yollama; sonuç üretildi yanılsaması yaratma.
- Seçilen çalışma yöntemi ayrı ADR, model manifesti, test kanıtıyla sabitlenir.

## Alternatives
TR-only AI elemesi: daha dar aday havuzu, kullanıcı kararıyla uyuşmaz. Yalnız İngilizce AI + zorunlu çeviri: gereksiz indirme ve ilk açılış engeli; reddedildi. İngilizce UI: kullanıcı onayı yok; reddedildi.

**Verification:** model lisansı ve Android testleri NOT RUN; bu ADR değerlendirme yöntemi için ACCEPTED, somut model/runtime ve A/B/C teknik rota için değil.
