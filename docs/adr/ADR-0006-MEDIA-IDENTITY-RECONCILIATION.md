# ADR-0006 — MediaStore kimliği, sürüm ve taşımada belirsizlik

**Statü:** PROPOSED; T-01/T-09/T-13/ST-01=C kararlarından türetilen P0 protokol.

## Tasarım kuralı
- `MediaStore._ID`, dosyanın sonsuza kadar geçerli anahtarı değildir. Dahili UUID + volume, URI, media type, size, dateModified, display name, relative path, gerektiğinde content fingerprint ile kademeli eşleştirme gerekir.
- İlk envanter/sorgu **salt okuma**; fingerprint yalnız kimlik belirsizse kontrollü ve enerji bütçesine göre; asla dosya içeriğini değiştirme.
- Mutasyon öncesi `approved_media_uuid`, `observed_media_revision`, `expected_source_volume`, `expected_target`, `consent_state`, `journal_sequence` kalıcı yazılır. İçerik değişti veya medya bulunamadıysa önceki onay geçersizdir.
- Kaynak ve hedef aynı adda başka dosya içeriyorsa overwrite veya otomatik isim değiştirme yok; başarısızlık durumunu kullanıcı görür. T-01 kopyala-doğrula-kaynağı sil fallback'ini yasaklar.
- `UNKNOWN` durumunda tekrar move çağrısı yerine salt-okunur kaynak/hedef/URI reconciliation. İçerik değişimi veya kimlik çakışması çözülemezse insan müdahalesi ve sistemin korumalı duruşu.
- Fiziksel `Silinecekler` dizin düzeni nihai değil; tek DCIM vs Pictures/Movies sentetik gerçek cihaz testinden ve kullanıcı onayından sonra seçilir.

## P0 test kapısı
MediaStore `RELATIVE_PATH` güncellemesi, Android izin akışı, kesinti, name conflict, app restart, inverse move, selective undo; işlem öncesi/sonrası dosya hash/size. Orijinal arşivde deneye geçmeden önce sentetik ve kod incelemesi. Çalıştırılmış test YOK.

Kaynak: https://developer.android.com/reference/kotlin/android/provider/MediaStore.MediaColumns

## v2.9.3 kritik ek: izin değişimi, işlem öncesi tekrar kontrol, ad çakışması
- `READ_MEDIA_VISUAL_USER_SELECTED` kısmi izni, izin iptali veya ayrı depolama hacmine erişilememesi altında görünmeyen dosyalar **silinmiş kabul edilmez**: `ACCESS_REVOKED_OR_MISSING` ve gerekirse `IDENTITY_UNCERTAIN` kullanılır.
- Sistem `createWriteRequest` onayını verdikten **sonra ve her `ContentResolver.update` öncesinde**, URI'nin okunabilirliği, MediaStore satırı, `GENERATION_MODIFIED` (güvenilir/erişilebilir ise), `DATE_MODIFIED`, `SIZE`, isim, volume ve kaynak konum yeniden kontrol edilir. Bilgi eksik/uyuşmazsa yazma kapalıdır. Bu kontroller dış müdahaleyi sıfıra indirme garantisi değildir.
- Hedef ad çakışması güvenilir doğrulanamıyorsa taşıma yapılmaz. OS `update` sonrası `DISPLAY_NAME`, `RELATIVE_PATH`, `SIZE`, volume ve öğe kimliği tekrar okunur; istenmeyen otomatik ad değişimi `MOVE_NAME_CONFLICT_OR_UNEXPECTED_RENAME` / `UNKNOWN` diye raporlanır; **sessiz başarı yazılmaz**. Sistem rename davranışı üreticiye göre farklılaşabilir, sentetik cihaz testi şart.
- Çoklu taşıma atomik değildir: `move_item` düzeyinde `PRE_UPDATE_JOURNALED → UPDATE_DISPATCHED → POST_UPDATE_VERIFIED` veya `UNKNOWN` kalıcı durumu. Çökme sonrası `UNKNOWN` otomatik yeniden taşınmaz.
- İnsan kararı bulunan medya için SHA-256 yedek kimlik kanıtı kuralı ADR-0005 ile aynıdır; farklı içeriğe otomatik etiket taşıma yasaktır.

## BACKUP-PRODUCTION-01 uzlaştırma notu — 2026-12-03

Otomatik yedekleme mevcut snapshot/restore kimlik sözleşmesini değiştirmez. Eksik veya kısmi katalog silinme kanıtı değildir; kategori/karar kayıtları otomatik temizlenmez. Restore tarafındaki exact volume + MediaStore ID + URI + revision/content-proof kapıları korunur; belirsiz kimlik `REVIEW_NEEDED`/atlama olarak kalır ve başka medyaya otomatik bağlanmaz. Bu görev medya içeriği, MediaStore veya move journal üzerinde mutasyon eklemez.
