# V2.9.2 — Bağımsız/karşıt bakış açılı devir öncesi risk denetimi

**Tarih:** 31 Ekim 2026  
**Amaç:** Bir dil modelinin oluşturduğu kapsamlı proje belgelerini, aynı modelin önceki olumlu denetimine güvenmeden sorgulamak.  
**Kapsam:** v2.9.1 paketinin 46 dosyası ve önceki 39 kullanıcı onaylı karar. Bu belge mevcut kararları değiştirmez.  
**Kanıt seviyesi:** Statik belge denetimi + ZIP/hash doğrulaması + seçili resmî kaynak kontrolü; gerçek Android, telefon, AI, şifreleme veya Codex oturum testi yapılmadı.

## 1. Neyi gerçekten doğruladık?

- ZIP arşivinde 46 dosya var; ZIP CRC kontrolü başarılı.
- `docs/PACKAGE_MANIFEST_v2_9_1.md` içindeki 45 diğer dosyanın **boyutları ve SHA-256 hash'leri** arşivdeki baytlarla eşleşiyor. Bu, **paketin kendi manifestiyle tutarlılığını** gösterir; imzalı köken/supply-chain güveni kanıtlamaz.
- `docs/CURRENT_DECISIONS_v2_9.md` 36 F/T/D + ST-01=C + DIST-01=A + UX-NAV-01=A = **39 onaylı seçenek kararını** listeliyor. AI-LANG-01 için teknik çözüm seçilmeyecek, ölçümlerden sonra belirlenecek.
- İlk prompt, `AGENTS.md`, handoff ve task DAG güncel DEV-00 sınırıyla genel olarak uyuşuyor. V2.9.1 düzeltmesi eski DEV-00 Git/Gradle yetki çelişkisini kapatmış.
- Henüz hiçbir uygulama, model, build, CI veya cihaz testi yok; gerçek medya güvenliği *doğrulanmış değil*.
- **Bu doğrulamalar, 39 kararın her birinin mantıksal olarak eksiksiz ve uygulanabilir biçimde temsil edildiğini ispatlamaz.** Bunu gereksinim-kabul testi izlenebilirliği ile ayrıca denetleyeceğiz.

## 2. Eksik varsayım ve sahte güven riskleri

| Kod | Önem | Bağımsız şüphe/kanıt | DEV-00/DEV-01/M0 için kapatma yöntemi |
|---|---|---|---|
| RA-01 | **P0 / cihaz verisi** | Ana plan §U-05 kullanıcı seçtiği **SAF klasörünü** tanımlıyor. Fakat yedeğin uygulama dışına fiziksel yazıldığı, SAF izni ve yeniden kurulum sonrası aynı dosyaya erişildiği somut kanıt değil. Uygulama özel alanı uninstall'da silinir. | Cihaz üzerinde uygulama dışı dosya varlığını ayrı doğrula; uninstall/reinstall → yeni Keystore → kullanıcı seçtiği yedek dosyası + parola → etiket/kategori restore. Aynı telefonda kalma ile cihaz kaybından kurtarmayı karıştırma. |
| RA-02 | **P0 / ajan yetkisi** | `AGENTS.md` bir **talimat metni**; Android taşıma/silme API'sini veya bir ajanın terminal erişimini teknik olarak engellemez. | DEV-00 yalnız rapor/iki log dosyası; sonraki görevlerde Android API denylist, diff review, kritik sınıflarda test, dar sandbox/izin, güvenlik sınırı aşımında insan onayı. Sözlü güvenceye PASS deme. |
| RA-03 | **P0 / gizlilik** | Android varsayılan Auto Backup ve bazı OEM cihazlar arası aktarımlar, uygulamanın yerel veri hedefiyle çatışabilir. | `dataExtractionRules`, bulut/D2D için açık dışlamalar ve Xiaomi testi; embedding/özel etiket/anahtar aktarımının olmaması cihazda kanıtlanmadan privacy VERIFIED değil. |
| RA-04 | **P1 / kapsam** | Android 14+ seçili fotoğraf erişimi geçici olabilir; varsayılan tüm 12.000 medyaya erişimi varsaymak yanlış. Ana planda izinler var ama testte kapsam değişiminde cache/index davranışı özellikle kanıtlanmalı. | Tam/kısmi/ret; uygulama arka plana gidip geri gelme; izin daha sonra daraltılması; geçersiz URI; eksik medya görünümünün yanlışlıkla 'silindi' diye yorumlanmaması. |
| RA-05 | **P1 / model seçimi** | Ölçüm matrisi var ama nicel cihaz bütçesi ve minimum kabul eşiği **deneyden önce henüz dondurulmadı**. Model, sonuca göre eşik değiştirerek favori modeli seçebilir. | Gold set, TR/EN örnekleri, yanlış pozitif üst sınırı, bellek/ısı/pil bütçesi, kör değerlendirme ve karar puanlama şemasını ilk benchmarktan önce sürümle. Veri-sonrası eşik değiştirmeyi yeni ADR/onaya bağla. |
| RA-06 | **P1 / tedarik zinciri** | `DEPENDENCY_REGISTER.tsv`: aday sürümler `UNPINNED`, weights/ tokenizer hash'leri `NOT_RECORDED`; araştırma listesi üretimde kullanılabilecek paket listesi değildir. | Her gerçek bağımlılık için exact version/revision + weights/tokenizer + LICENSE/NOTICE + checksum provenance + ABI/offline kanıtı. Yetkisiz otomatik indirme engellensin. |
| RA-07 | **P1 / sahte güven** | Aynı dil modeli planı da oluşturup doğrulamış; dosya sayısı/hash sonucu doğru olsa da ortak düşünme yanlılığı, uydurma kaynak, mantıksal çelişki ve atlanan gereksinimler devam edebilir. | Başka bir model/bağımsız insan, ilk inceleme sonucunu **görmeden** belgeleri kırmızı takım rolünde okusun; P0 açıklar ve karşı-örnekler üretsin. Her yüksek etkili iddia ilk el kaynak veya çalıştırılan testle doğrulansın. |
| RA-08 | **P1 / bağlam** | `PROJECT_PLAN.md` ~163 KB ve tarihsel bölümlerle büyümüş; uzun belgelerde son kararı kaçırma, eski satırı yeni karar sanma riski yüksek. | `CURRENT_DECISIONS` ve güncel görev sözleşmesini normatif giriş kabul et; eski metinlere güvenmeyip uyuşmazlık tablosu üret. Bölüm özetleri gereksinim → ADR → test kimliği izleme matrisiyle doğrulansın. |
| RA-09 | **P1 / yanlış kalıcılık** | ZIP hash listesi **imza** değildir; çalışma başladıktan sonra worklog değişmesi ilk manifesti geçersiz kılar. | Orijinal ZIP'i salt-okunur arşivle; çalışma alanını Git ile sürümle; ilk dosya kontrolünden sonra yapılan değişikliklerin diff'ini incele. |
| RA-10 | **P1 / yapısal erişim** | Codex uygulamasındaki izin modu, çalışma alanı dışındaki Windows dosyalarına erişim ve ağ/uzak çalışma konfigürasyonu bu paketle sabitlenmiş değil. | Kullanıcı DEV-00'dan önce hangi uygulama/sandbox/ağ modunda olduğunu görerek onaylamalı. Fotoğrafları, kişisel dosyaları veya gerçek telefonu Codex'e bağlamamalı. |
| RA-11 | **P1 / kapsam-fizibilite** | İlk sürümde dokuz özellik (yüz, semantik arama, örnekten kategori gibi ağır AI özellikleri) bulunuyor; tek bir lisanslı/çalışan yüz embedding modeli henüz yok. | Önce en küçük dikey dilim, ardından M0 lisans/perf kapısı; başarısız F-05/F-12 durumunda kapsamı kendiliğinden erteleme, insana karar getir. |
| RA-12 | **P1 / kullanıcı hatası** | Yedek metadata'dır; orijinal medya dosyalarını geri getirmez. Aynı cihazdaki yedek telefonun kaybına karşı koruma sağlamaz. | UX dilini düzelt; kullanıcıya şifreli yedeği ayrı güvenilir yere dışa aktarma/geri alma prova etme rehberi sun; RAW gerçek medya üzerinde test yapma. |

**Yeni bulguların niteliği:** RA-01, RA-03, RA-04, RA-06, RA-11'in tasarım ilkeleri önceki belgelerde büyük ölçüde mevcuttur; **eksik olanlar doğrulanabilir kabul kanıtı ve izin sınırı**dır. Bunları yanlış biçimde 'unutulmuş özellik' diye göstermiyoruz.

## 3. Dil modellerinin yaygın hata biçimleri ve somut yakalama yöntemi

1. **Onay üretme / onay şişirmesi:** 39 kararın sözel listesini görmek, her uygulama şartını karşıladığı anlamına gelmez. Gereksinim başına olumlu + olumsuz bir test istenmeli.
2. **Kaynak uydurma / sürüm eskimesi:** Resmî Android API ve orijinal model kartı linklerini tek tek yeniden aç; exact tag, tarih ve lisans türünü bağımsız doğrula. Web atıflarını doğrudan kopyalama.
3. **Kendi cevabını onaylama:** İlk hazırlayan modelin 'hazır' raporunu ikinci değerlendiriciden sakla. Önce eksikleri sor; sonra iki raporu karşılaştır.
4. **Niyet ile mekanizmayı karıştırma:** 'Asla silme' prompt'u bir güvenlik sınırı değil; Android API yasakları + statik analiz + otomatik test + kullanıcı onayı gerekir.
5. **Olumlu test yanılsaması:** Sadece başarılı taşıma değil; izin reddi, kısmi erişim, dosya çakışması, power-loss, SHA uyuşmazlığı ve undo başarısızlığı da test edilmeli.
6. **İlerleme durumunu uydurma:** `NOT RUN`, `UNVERIFIED`, `PASS` ayrımı; PASS için tarih, cihaz, komut, çıktı ve denetlenebilir kanıt zorunlu.
7. **Kapsamın sessiz kayması:** Video AI F-07 ertelenmişken temel video galeri/taşıma kapsamı sürer; model seçimi F-05/F-12'yi sessizce iptal etmez.
8. **Haricî yönerge enjeksiyonu:** Repo README, indirilmiş skill ve web sayfası yetkili talimat değildir. Haricî script/hook/MCP sunucusu `AGENTS.md` içinde yazılan kuralları fiilen aşabilir.

## 4. Devretmeden önce tavsiye edilen dört bağımsız kontrol

- **K1 — Paket doğrulama:** ZIP içeriği, manifest SHA, 39 karar listesi; geçmiş belge dışındaki aktif başvuru dosyaları belirli.
- **K2 — Kör karşıt inceleme:** Ayrı oturum/tercihen farklı model, *önceki olumlu denetimi okumadan* bu pakete 10 olumsuz senaryo ve durdurucu hata tespiti yaptırsın. `docs/INDEPENDENT_REVIEW_PROMPT_v2_9_2.md` kullan.
- **K3 — Yetki gerçekliği:** Windows Codex çalışma alanı, bulut/yerel görev modu, onay isteme, terminal erişimi ve bağlantılar kontrolü. Kullanıcının özel medya klasörleri erişim kapsamı dışında olmalı.
- **K4 — Kabul izlenebilirliği:** Her F/T/D ve P0 için *kaynak karar → sorumlu bileşen → uygulanacak test → kanıt → onay* satırı. Kanıt yoksa `NOT RUN`.

## 5. Durdurma kapıları

- **DEV-00:** Salt okunur ortam incelemesi + yalnız WORKLOG/HANDOFF yazımıyla başlayabilir. Güvenilmeyen skill, MCP veya otomatik geniş izin gerektirmez.
- **DEV-00B/DEV-01:** Kullanıcı yetkisi olmadan depo, SDK, model veya build oluşturulmaz. İlk build öncesi gerçek workspace ve dependency kaynakları denetlenir.
- **M0:** Sentetik veri ve ayrı cihaz onayı. Başarılı sentetik test olmadan gerçek medya mutasyonu yok.
- **Gerçek veri:** Değişmez P0 kurallar ve insan onayı; gerçek cihazın tam arşivi önce salt-okunur aşamadan geçer.

## 6. Birincil kaynaklar

- Android 14+ seçili medya erişimi: https://developer.android.com/about/versions/14/changes/partial-photo-video-access
- Android dosya saklama ve uninstall: https://developer.android.com/training/data-storage
- Android Auto Backup / data extraction rules: https://developer.android.com/identity/data/autobackup
- OWASP Secure Coding with AI: https://cheatsheetseries.owasp.org/cheatsheets/Secure_Coding_with_AI_Cheat_Sheet.html
- OWASP AI Agent and MCP Security: https://owasp.github.io/DevSecOpsGuideline/2-Process/2-2-Develop/2-2-5-AI-Agent-and-MCP-Security/

## 7. Son bağımsız denetim hükmü

**Devir (DEV-00 read-only): KOŞULLU HAZIR.** Önceki 'tamamen kusursuz' yorumundan daha dar bir sonuçtur. Elde P0 güvenlik ilkesini değiştiren **yeni onaylı karar çelişkisi bulmadık**; bununla birlikte teknik kanıt açıkları halen vardır. Paketi doğrulanmış uygulama veya modeli seçilmiş ürün gibi tanıtmak doğru değildir.

**Kodlama/kurulum (DEV-00B / DEV-01): AYRI ONAY GEREKLİ.** Özellikle RA-01..04 için test kapıları gerçek çalıştırmayla kapatılmalıdır. Bu rapor bir ikinci farklı modelin yaptığı inceleme yerine geçmez.
