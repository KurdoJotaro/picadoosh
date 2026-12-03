# ADR-0005 — Şifreli metadata yedekleme, uygulama kaldırma sonrası kurtarma

**Statü:** PROPOSED teknik sözleşme; T-02/T-03/T-04/T-12 onaylı ürün kararlarından türemiş; kriptografik algoritma ve KDF parametreleri henüz seçilmedi.

## Zorunlu yetenek
- Orijinal foto/video kopyalanmaz; yalnız uygulama verisi (`user tags, categories, corrections, move journal, app settings` ve geri yükleme için gerekli metadata) yedeklenir. Sıradan indeksin yeniden üretilebilen bazı bölümleri ihtiyaç/alan/mahremiyet değerlendirmesiyle seçimli olabilir; kullanıcı kararları kaybolmaz.
- Otomatik yedekler önemli işlem sonrası ve günlük, saklama: son 3 işlem, 7 günlük, 4 haftalık (T-02/03). Android periyodik işin tam saatini garanti etmediği için `scheduledAt` ve `completedAt` ayrı kaydedilir; hiç gerçekleşmediyse başarı yazılmaz.
- Yedek, Android Keystore'a bağlı normal açma anahtarı ve **uygulama kaldırılınca da bağımsız kurtarılabilen** parola temelli şifre çözme mekanizmasıyla erişilebilir olmalıdır (T-12). Kurtarma parolası kaybolursa çözme garantisi verilmez. İşlem, parolayı loga/CI'a yazamaz.
- İçerik önce geçici doğrulanmış snapshot, sonra doğrulanabilir manifest ve bağımsız restore kanıtıyla `VERIFIED` olur. Sürüm `schema_version`, `backup_format_version`, `encryption_format_version`, `kdf_id`, `kdf_params`, `salt`, `nonce`, `content_digest`, `created_at`, `included_entities`, `key_material_policy`, `restore_source` gibi alanları tanımlanır; AES-GCM + memory-hard password KDF (Argon2id, scrypt, PBKDF2 benchmarkları) **aday**dır; uygun Android uygulaması ve güvenilir bağımlılık incelemesi yapılmadan algoritma seçilmiş sayılmaz.
- Geri yükleme: kaynağı kullanıcı seçer → şifre doğrulama → imza/AEAD, şema ve manifest doğrulama → farklılık önizleme → insan onayı → işlem öncesi yedek → atomik ya da telafi edilebilir DB restore → yeniden katalog reconcile → doğrulama. URI/path kaydı orijinal fiziksel dosyayı geri yüklemeyi garanti etmez.
- Kurtarma sahte testleri: yeni yükleme/Keystore yok; yanlış parola; bozuk ciphertext; yarım yazım; disk dolu; şema gelecekte; iki farklı yedek rotasyonu; interrupted restore; yüz düzeltmesi/öğretilen kategori geri gelmesi; hiçbir aşamada fotoğraf dosyası mutasyonu olmaması.

## P0 kapısı
**Yeni Android kurulumunda yalnız kurtarma parolası ve dosya ile geri yükleme başarıyla test edilmeden** T-12 tamamlandı sayılmayacak. Şifreleme API ve kütüphane lisans/supply-chain denetimi ayrı. Gerçek cihaz/uygulama testi NOT RUN.

## v2.9.3 kritik ek: yedek içindeki medya kimliği ve kurtarılabilirlik
- İnsan kararı taşıyan öğelerde (`F-04` onaylı kullanıcı etiketi, `F-05` kişi/yüz düzeltmesi, `T-13` move journal), geri yükleme için kimlik kanıtı gerekir. Erişilebilir medya için karar anında veya **yedek VERIFIED sayılmadan önce** SHA-256 içerik özeti ve yeterli eşleştirme metadata'sı kaydedilmelidir. İçerik okunamıyorsa yedek, o öğenin eşleştirilebilirliğini `INCOMPLETE_IDENTITY` olarak işaretler; tam geri yükleme iddiasında bulunmaz. Bütün arşive duplicate scan (`F-01`) açılmaz.
- Aynı içeriğe sahip birden fazla medya (gerçek duplikalar) veya fotoğrafın sonradan düzenlenmiş olması halinde **hash tek başına benzersiz kimlik değildir**: `AMBIGUOUS` / `CHANGED` öğeler kullanıcının açık incelemesine bırakılır; başka dosyaya otomatik etiket atanmaz. Yanlış fotoğrafa etiket bağlamamaktansa öğe çözümlenmemiş kalır.
- SAF üzerinden kullanıcı seçtiği uygulama-dışı kalıcı hedefe yedek yazılması, uninstall/reinstall sonrasında dosyanın kalması, salt kurtarma parolasıyla açılması ve yüz/kategori etiketlerinin doğru medyaya bağlanması **M0 testiyle** kanıtlanmadan `VERIFIED` kullanılamaz.
- KDF/AEAD algoritması, sürüm, salt/nonce, bütünlük ve parametre maliyetleri `PL-CRYPTO-01` ile seçilir; bu belgede belirlenmiş varsayılmaz.

## BACKUP-PRODUCTION-01 uygulama kanıtı — 2026-12-03

- Onaylı T-12 davranışının aday uygulaması, yeni dış kripto bağımlılığı eklemeden platform JCA ile v2 hibrit zarf üretir: rastgele 256-bit master anahtar, yedek-başına rastgele veri anahtarı, birbirinden ayrı AES-256-GCM nonce'ları ve kurtarma parolası için PBKDF2-HMAC-SHA256 / 600.000 iterasyon. Master anahtarın cihazdaki kopyası Android Keystore AES-GCM anahtarıyla mühürlenir; parola veya açık anahtar kalıcı yazılmaz. Mevcut v1 parola-only zarf okunmaya devam eder.
- Otomatik yedek; tek snapshot'tan proof/payload/summary üretir, `.partial` dosyayı kapatır, geri okur, SHA-256 ve decrypt eşitliğini doğrular, ardından final adını verir ve registry'ye kaydeder. Kurulumda hem yerel master hem parola kurtarma yolu aynı plaintext'i doğrulamadan etkinleşmez.
- JVM'de yerel anahtar, password-only recovery, wrong password/key, ciphertext/header bozulması, v1 uyumluluk, parola rotasyonu ve kesinti yolları `PASS`. Android Keystore anahtar silme + yalnız parola ile kurtarma instrumentation ve gerçek SAF uninstall/reinstall kullanıcı kabulü henüz `NOT RUN`; bu nedenle ADR statüsü `PROPOSED` ve P0 T-12 kabul kapısı açık kalır.
