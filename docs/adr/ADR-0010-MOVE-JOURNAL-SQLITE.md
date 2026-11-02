# ADR-0010 — Güvenli taşıma journal'ı için platform SQLite

- Tarih: 2026-11-01
- Durum: **ONAYLI — M0-02B kullanıcı teknoloji talimatı**
- Kapsam: T-01, T-09, T-13, SEC-01..09, ADR-0001, ADR-0006

## Karar

Taşıma ve geri alma işlem journal'ı, Android'in uygulama-özel veritabanı konumunda
`SQLiteOpenHelper` ile tutulur. M0-02B'de Room veya yeni bir üçüncü taraf veritabanı bağımlılığı
eklenmez. Şema sürümü `1` ile başlar; M0-02D0'da güçlü onay, ön kontrol ve son kontrol kanıtları
için veri kaybetmeyen eklemeli migration ile sürüm `2` olur. M0-02D'de yalnız ayrı fixture
uygulamasına ait sentetik öğeyi yetkilendirmek için beklenen/gözlenen sahip paket kanıtı eklemeli
`2 → 3` migration'ıyla kalıcılaştırılır.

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
- `1 → 2` migration yalnız nullable kanıt sütunları ekler. Eski satırlara varsayılan kanıt
  uydurulmaz; null kanıtlı kayıt yeniden snapshot ve onay alınmadan `READY` veya kesin terminal
  sonuç üretemez. Migration tek SQLite transaction'ında çalışır; ara sütun eklemede hata olursa
  sürüm ve önceki şema korunur.
- `2 → 3` migration yalnız nullable onay/preflight/postflight sahip-paket sütunlarını ekler. Eski
  satırda sahiplik kanıtı uydurulmaz; M0 sentetik mutasyon kapısı böyle bir kaydı kabul etmez.
- Android sistem onayı yeniden kullanılabilir token olarak saklanmaz; yalnız olay sonucu ve zamanı
  kaydedilir.

## Gizlilik

Journal gerçek medya binary'si, thumbnail, hash dışı içerik veya sistem yetki token'ı saklamaz.
Kimlik, URI, ad ve göreli yol ileride gerçek medya kullanıldığında hassas metadata sayılır. Veritabanı
app-private kalır; mevcut uygulama `allowBackup=false` ve database dahil cloud/D2D dışlama kurallarını
korur. Gerçek medya aşamasından önce cihaz-at-rest tehdit modeli, log redaksiyonu, saklama süresi ve
gerekiyorsa alan/veritabanı şifreleme kararı ayrıca insan incelemesine sunulur.

## M0-02D0 kanıt kalıcılığı

Sürüm 2; kullanıcı onaylı hedef kimliği, medya türü/MIME, kaynak kimliği ve revizyonu, somut volume
version/generation snapshot'ı, opsiyonel kontrollü sentetik SHA-256 doğrulama durumu ile preflight ve
postflight kanıtlarını operation/item kaydıyla birlikte tutar. Kanıtın yokluğu (`NULL`) ile mevcut
olup uyuşmaması ayrı sonuçlardır. Medya byte'ı ve yeniden kullanılabilir Android izin token'ı
saklanmaz.

## M0-02D fixture sahipliği kanıtı

Sürüm 3, beklenen fixture-owner paketini ve pre/post sorguda gözlenen `OWNER_PACKAGE_NAME` değerini
kalıcı kanıta ekler. Paket adı tek başına yeterli değildir; aynı exact URI/ID/volume, revizyon,
tam sentetik SHA-256 ve somut hedef politikası birlikte eşleşmelidir. Platformun owner sütununu
gizlemesi veya null döndürmesi mutasyon kapısını açmaz.

## Kanıt sınırı

M0-02B'nin başlangıçta yalnız JVM/fake olan kanıtı, M0-02B-V ve M0-02D0'da Pixel 8 Android 15 / API
35 emülatöründeki gerçek platform SQLite testleriyle genişletildi. M0-02D0'da sürüm 1 satırının null
kanıtla sürüm 2'ye migration'ı, güçlü kanıt round-trip'i ve kasıtlı ara migration hatasında transaction
rollback'i gerçek `SQLiteOpenHelper` ile doğrulandı. Helper kapatıp yeniden açma process-restart
simülasyonudur; gerçek process kill ve güç kaybı testi değildir ve `NOT RUN` kalır.
