# ADR-0003 — UX-NAV-01: Galeri merkezli açılış

- **Tarih:** 2026-10-31
- **Durum:** **ACCEPTED (yalnız kullanıcı onaylı başlangıç tercihi)**; alt sekme sayısı ve stil öneri düzeyinde.
- **Karar sahibi:** Kullanıcı, UX-NAV-01=A.
- **Bağlam:** Ürün hem galeri hem yerel akıllı analiz içeriyor; kullanıcı ilk açılışta galeriyi görmeyi tercih etti.

## Bağlayıcı karar
Uygulama uygun izin varsa doğrudan medya galerisini açacak. Akıllı düzenleme, kategoriler ve kişiler ayrı erişilebilir alanlar olarak sunulacak. Model veya ağ yokluğu temel galeri erişimini durdurmayacak. Uygulama arka planda AI analizini izinsiz tetiklemeyecek (T-05).

## Uygulama önerisi / kullanıcı kararı olmayan ayrıntılar
Kompakt ekranda Material3 dört alt hedef: `Galeri | Akıllı | Kategoriler | Kişiler`. Üstte global arama ve ayarlar. Çevrimdışı model yönetimi, yedek, tanı ve Silinecekler ikincil rotalardır. Bunlar `DRAFT` ve iyileştirilebilir; kullanıcı onaylı kesin sekme sayısı veya marka teması değildir.

## Güvenlik ve test
Galeri gezinmesi/öneri seçimi hiçbir şekilde medya taşıma yetkisi değildir. Fiziksel move ayrı onay ve Android izin akışı gerektirir; T-01, ST-01 ve T-13'e bağlı. Galeri-first/ekran state/back/AI model yokluğu/erişilebilirlik UI kabul testleri `docs/UX_ACCEPTANCE_MATRIX_v2_6.md` içinde UX-21..40.

## Alternatifler
B: Akıllı panel açılışı ve C: Galeri/AI eşit öncelikli başlangıç. Kullanıcı A'yı seçtiğinden reddedildi; gelecekte değişiklik yeni insan kararı ister.

## Durum ve kanıt
Plan belgesi güncellendi; Compose uygulaması, emülatör ve gerçek cihaz testi `NOT RUN`. Git commit yok. Kaynak: https://developer.android.com/develop/ui/compose/components/navigation-bar
