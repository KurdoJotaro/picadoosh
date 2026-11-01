# ADR-0010 — Güvenli taşıma journal'ı için platform SQLite

- Tarih: 2026-11-01
- Durum: **ONAYLI — M0-02B kullanıcı teknoloji talimatı**
- Kapsam: T-01, T-09, T-13, SEC-01..09, ADR-0001, ADR-0006

## Karar

Taşıma ve geri alma işlem journal'ı, Android'in uygulama-özel veritabanı konumunda
`SQLiteOpenHelper` ile tutulur. M0-02B'de Room veya yeni bir üçüncü taraf veritabanı bağımlılığı
eklenmez. Şema sürümü `1` ile başlar.

## Gerekçe

- Android platformunda zaten bulunan SQLite, yeni bağımlılık ve ağ/tedarik zinciri yüzeyi eklemez.
- Transaction ve benzersiz anahtarlar; operation/item kaydı, iyimser record version kontrolü ve
  fail-closed durum geçişleri için yeterlidir.
- M0-02A saf Kotlin durum makinesi ile platform kalıcılığı ayrı tutulabilir; test fake'i platform
  SQLite davranışının kanıtı sayılmaz.

## Güvenlik ve migration kuralları

- Operation ekleme ile ilk item ekleme; item durum/fazı ile operation özeti aynı transaction içinde
  yazılır. Başarılı transaction bildirimi ani güç kesintisinde fiziksel sektör kalıcılığının mutlak
  garantisi olarak sunulmaz; gerçek Android process-death/power-loss testi ayrı kapıdır.
- `UPDATE_DISPATCHED`, gelecekteki mutasyon çağrısından **önce** kalıcılaştırılması gereken belirsizlik
  sınırıdır. Bu faz görüldüğünde API çağrısı yapılmış veya yapılmamış olabilir; restart yalnız
  `UNKNOWN / RECONCILIATION_REQUIRED` sınıflandırır ve otomatik retry yapmaz.
- Şema bilinmiyorsa `drop/recreate`, otomatik silme veya sessiz sıfırlama yapılmaz. Onaylı migration
  bulunmadan upgrade/downgrade açılışı hata verir. Corruption handler veritabanını otomatik silmez.
- Android sistem onayı yeniden kullanılabilir token olarak saklanmaz; yalnız olay sonucu ve zamanı
  kaydedilir.

## Gizlilik

Journal gerçek medya binary'si, thumbnail, hash dışı içerik veya sistem yetki token'ı saklamaz.
Kimlik, URI, ad ve göreli yol ileride gerçek medya kullanıldığında hassas metadata sayılır. Veritabanı
app-private kalır; mevcut uygulama `allowBackup=false` ve database dahil cloud/D2D dışlama kurallarını
korur. Gerçek medya aşamasından önce cihaz-at-rest tehdit modeli, log redaksiyonu, saklama süresi ve
gerekiyorsa alan/veritabanı şifreleme kararı ayrıca insan incelemesine sunulur.

## Bu paketin kanıt sınırı

M0-02B, saf journal koordinatörünü JVM fake store ile test eder ve SQLite implementasyonunu derler.
Emülatör/telefon yasak olduğundan gerçek Android SQLite transaction, process restart ve corruption
testleri `NOT RUN` kalır; fake test sonucu platform kalıcılık kanıtı değildir.
