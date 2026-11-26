# QA-01 — Android dayanıklılık ve cihaz kabulü

Taban `origin/main=6d9b8a641c0429643469f8632567fad72df982cf`, görev dalı `task/QA-01`. GitHub doğrulamasında PR #12–15 birleşmiş, depo private ve Actions kapalıydı. CI `NOT RUN`.

## Kanıt matrisi

Hedefli API 35 koşularında 51 farklı test `PASS`. İki eski salt-okunur fixture testi kendi exact fixture önkoşulunu karşılamadığı için `NOT RUN`. Bu toplam, tüm projedeki her instrumentation testinin çalıştırıldığı anlamına gelmez.

| Alan | Bu görevdeki kanıt | Açık doğrulama |
|---|---|---|
| Galeri sayfalama | Android 15/API 35 disposable AVD'de 12.000 gerçek sentetik JPEG, iki yönlü üretim katalog sorgusu, 200'lü sayfalar, benzersiz kimlikler ve ilk/orta/son URI erişimi. 0/1/199/200/201/601/614/1.000/10.000/12.000 fiziksel kayıt sayım noktaları. | 12k karışık gerçek arşiv, uzun çift yönlü kaydırma, placeholder davranışı, gerçek video oranı, GUI jank ve scroll kabulü. |
| AI ve kategoriler | Android'de sentetik 10k vektör kapasite/arama/reopen/checkpoint 4/4; denetleyici pause/resume/cancel/recreate 5/5 (kontrollü runtime); JPEG/WebP giriş hazırlama 1/1. JVM'de global Top-K, 10k/12k kapsam ayrımı, Galeri filtresi/pencere bağımsızlığı ve stale kimlik. SQLite ve JVM'de atomik karar/rollback, kısmi katalog ve idempotency. | Gerçek model inference latansı ve cihazda indeksleme, arka planda süren gerçek inference, arama kalitesi ve 12k kullanıcı arşivi `NOT RUN`. |
| Lifecycle | Android Activity recreate, STARTED→RESUMED ve yatay/dikey konfigürasyon 1/1. App-private test durumu/indeksi ayrı çağrılarda 2/2, arada canlı uygulama PID'si ve `am force-stop` sonrası yokluğu doğrulandı. Üç medya izni geri alınınca gerçek Android katalog kapısı 1/1 ve izinler yeniden verildi. | OS bellek baskısıyla öldürme, yarım yazım anında process ölümü, SAF ekranı açıkken recreation, güç kesintisi ve HyperOS process killer `NOT RUN`. |
| Compose rotaları | Navigasyon/recreation, boş filtre kurtarma ve 611 sentetik metadata öğesiyle derin Viewer/Back scroll anchor/offset 3/3. | Kullanıcı GUI kabulü ve OEM erişilebilirlik ağacı. |
| Yedek ve Move/Undo | Android SQLite/journal/şifreli yedek paketi 28/28. Salt-okunur hedef/URI/revision kontrolleri. SAF ve JPEG/MP4 Move/Undo sistem onayları ilgili DEV PR'larında kullanıcı tarafından doğrulanmıştı. | Bu görevde SAF GUI, yanlış parola/bozuk dosya GUI, yeni Move/Undo mutasyonu, sistem onayı, uninstall/reinstall ve OEM D2D `NOT RUN`. Önceki DEV kanıtları QA-01 koşusu olarak sayılmaz. |
| Widget ve tanılama | Android izole durum ve kayıtlı provider 2/2. JVM redaksiyon ve route sözleşmeleri. | Launcher yeniden oluşturma, izin geçişleri, update gecikmesi ve farklı launcher GUI'si `NOT RUN`. |
| Release | Unsigned release APK üzerinden izin, manifest, kaynak ve payload incelemesi. Üç medya okuma izni ve AndroidX signature izinli iç receiver bildirimi, üç non-exported widget. ProfileInstaller'ın receiver'ı `DUMP` yetkisiyle korunuyor. `allowBackup=false`, legacy backup kapalı, paketlenmiş cloud/D2D XML'inde dokuzar tam domain dışlaması. | Release dağıtımı, OEM D2D işleyişi ve lisans onayı ayrı kapılar. |

## Ölçüm sınırları

- İki fiziksel arşiv koşusunda ilk/ikinci üretim sorgusu DESC için 4,647/5,936 s, ASC için 2,181/2,613 s sürdü. Tek piksellik 12.000 fixture üretimi 425,176/500,750 s sürdü. İkinci koşuda 61 sayfa okundu; 35 örnek thumbnail isteği toplam 226 ms sürdü (ilk koşu 146 ms).
- İkinci koşu PSS: sorgu öncesi 62,37 MiB, iki metadata listesi tutulurken 69,85 MiB, thumbnail örneklemesi sonrası 75,38 MiB. Java heap farkı metadata aşamasında +7,32 MiB, sonraki aşamada +5,26 MiB. Native heap başlangıca göre +0,09 MiB. Fixture insert sırasında bir ara örnekte PSS 62,91 MiB ve RSS 176,14 MiB ölçüldü.
- Aynı disposable debug paketinde temizleme sonrası `am start -W` toplam süreleri: beş gerçek COLD 3.827/4.804/4.813/4.045/3.672 ms (medyan 4.045 ms), üç Android tarafından WARM olarak raporlanan süreç korumalı açılış 595/503/499 ms (medyan 503 ms). Son snapshot PSS 81,94 MiB, RSS 176,91 MiB; meminfo Java/native PSS 15,98/10,75 MiB. Uygulama exit-info sorgusunda ANR, low-memory veya crash eşleşmesi bulunmadı. Frame dağılımı, GC yoğunluğu ve uzun süreli leak ölçümü `NOT RUN`.
- 12k koşusu x86_64 Android 15/API 35 debug uygulama sürecinde yapıldı. Fixture'lar tek piksellik JPEG'ler. Ölçüm katalog sorgusu ve örnek thumbnail decode süresini kapsar. Gerçek megapiksel arşiv, Compose frame time ve kullanıcı scroll hızı için sonuç vermez.
- Katalog ekranı taranan aralığın metadata'sını biriktirir. Thumbnail loader iki iş parçacığı ve heap'e göre 4–32 MiB bitmap LRU kullanır. Katalog testi iki sıralama listesini aynı anda tutar. Ölçülen Java/native/PSS değişimleri farklı zaman noktalarında alınan süreç ölçümleridir. Ayrı ayrı nesne tipi veya bitmap byte sayımı yapılmadı.
- Release paketinde debug geliştirici Activity'si, fixture helper deklarasyonu, model ağırlığı, geniş depolama veya ağ izni gözlenmedi. Yerel LiteRT JNI kütüphanesi mevcut ürün runtime'ıdır. Korunan `Picadoosh-Synthetic-API35` ve Xiaomi 14T üzerinde QA-01 komutu çalıştırılmadı.

## Yeniden çalıştırma

- Fiziksel arşiv: `QaLargeArchiveMediaStoreInstrumentedTest` yalnız `-e qa01Archive disposable` ile etkinleşir ve disposable AVD adını Android üzerinde doğrular. Her koşu yeni bir UUID dizini kullanır. Test yalnız kendi koşu kayıtlarını kaldırır ve temizliği sorguyla doğrular.
- Process kalıcılığı: `QaProcessPersistenceInstrumentedTest#prepareDurableStateBeforeRealProcessStop` için `-e qa01ProcessPhase prepare`. Ardından yalnız disposable pakette `am force-stop`, sonra ayrı instrumentation çağrısında `#verifyDurableStateAfterRealProcessStop` ve `-e qa01ProcessPhase verify`. Bu test tamamlanmış yazımı yeniden açar. Aktif native inference veya açık restore transaction'ı sırasında kesinti testi kapsam dışındadır.
- JVM/build/lint: `gradlew.bat testDebugUnitTest assembleDebug assembleRelease assembleDebugAndroidTest lintDebug lintRelease --offline --no-daemon`. 286/286 JVM geçti. Lint hata sayısı sıfır. Mevcut AndroidX registry uyumsuzluğu nedeniyle `UnsafeLifecycleWhenUsage` ve `RepeatOnLifecycleWrongUsage` yürütülmedi.
- APK SHA-256: debug `CB6CC8BB9D43A55C7FA49DA1B52BC098E4D326BC69BA8F847339282BA2E1B78E` (83.283.563 bayt), unsigned release `C4540327B3CD9F0886AEE95C61876298D088E073F44D3FFEBEE00F84B4F3F6E6` (75.326.275 bayt). Debug hash disposable cihazda kurulu paketle eşleşti.

## Düzeltmeler ve canlandırılmayan senaryolar

- Eski navigasyon testi odaktaki Android erişilebilirlik ağacında Galeri metnini gözlemleyemedi. Navigasyon ve boş filtre testleri artık Activity içindeki gerçek Compose semantiğini kullanıyor. Viewer/Back testi seçimin Compose'a işlendiğini bekliyor. Üç test aynı koşuda geçti. Değişiklikler instrumentation katmanında.
- 12k kurulumunda MediaStore generation değişimi güvenli `RefreshRequired` üretti. Test yalnız bu durumda kısıtlı sayıda yeniden okur. Tek toplu temizleme CursorWindow limitine takıldığı için bu test koşusunun kayıtları yalnız ID projeksiyonuyla, 200'lük gruplarda temizlenir. Son koşu kendi kayıtlarının kalmadığını doğruladı.
- Aktif yazım kesintisi, SAF ve taşıma onay UX'i, kısmi izin seçici, 12k uzun scroll/jank ve gerçek model inference bu koşuda `NOT RUN`. Fiziksel medya sayım noktaları her boyutta ayrı tam Compose kullanıcı akışı olarak yorumlanmaz.

## Squash metni

**Title** `test(qa-01): verify Android archive scale and data durability`

Add a guarded disposable API 35 test for a 12,000-file synthetic MediaStore archive, Activity recreation, and test-only state persistence across process restart. Repair Compose navigation, empty-filter, and viewer-back instrumentation synchronization. Record startup, memory, storage, and release isolation evidence. Verification includes 286 JVM and 51 targeted API 35 passes, offline build and lint, and two fixture-dependent skips. GitHub Actions, Xiaomi/HyperOS acceptance, OEM D2D, and power-loss recovery remain untested.

## Xiaomi 14T / HyperOS — fiziksel cihaz koşusu

- **Ortam:** Xiaomi 14T, arm64-v8a, Android 15/API 35, HyperOS 2.0.208.0.VNEMIXM. QA-01 debug APK, `versionCode=1`, `versionName=0.1.0-dev01`. Android profillerinde kurulu veya saklanmış Picadoosh paketi görülmedi. Uygulamaya özgü harici veri dizini yoktu. SHA-256 ve v2 imza doğrulandı, `adb install -r --user 0` başarılı oldu, kurulu APK SHA-256 aynı.
- **İzin öncesi açılış:** `am start -W` ile COLD 1459/822/867/843/856 ms (medyan 856 ms), WARM 247/210/291 ms (medyan 247 ms). Galeri arşivi bu koşuda yüklenmedi.
- **Başlangıç belleği ve frame örneği:** Warm sonrasında PSS 215,19 MiB ve RSS 295,62 MiB. `gfxinfo` yalnız 10 frame gösterdi, 10'u janky. Bu düşük örneklem kaydırma sonucu vermez. Paket exit-info sorgusunda crash, ANR veya low-memory eşleşmesi bulunmadı.
- **İçerik ve güvenlik:** İlk açılış öncesinde app-private kategori DB ve AI indeks dosyası yoktu. Beklenen model dosyası bulunmadı. ADB medya izni vermedi. Medya kopyalama/değiştirme, otomatik indeks, restore, Move/Undo, fiziksel cihaz instrumentation ve korunan AVD işlemi yapılmadı.
- **Durum:** Kurulum ve izin öncesi açılış `PASS`. Kullanıcı GUI kabulü, Galeri toplamı, 12k gerçek arşiv, scroll/thumbnail ve yük altı PSS/jank `NOT RUN`. Mevcut model/indeks ve kategori verisi bulunmadığından ilgili içerik akışları `NOT RUN`. OEM D2D ve güç kesintisi `NOT RUN`. PR #16, cihaz kabulü tamamlanana kadar açık.

### Kullanıcı kabulü

1. Picadoosh'ta sistemin izin isteğinde paylaşmak istediğin fotoğraf/video okuma kapsamını seç. **Erişilebilir medyayı tara** ile katalog toplamını not et.
2. İki tarih yönünü, başa/sona atlamayı ve birkaç uzun ileri/geri kaydırmayı dene. Ortalardan bir öğe açıp dön ve Galeri konumunu kontrol et.
3. Fotoğraf/Video filtrelerini ve boş sonuç oluşursa Tümü'ne dönüşü dene. Ana ekrana gidip geri dön ve mümkünse bir kez döndür.
4. Ayarlar'daki redakte tanıyı ve launcher'da widget yönlendirmelerini kontrol et. Sonunda Galeri'yi açık bırak.
5. İzin kapsamını, toplamı ve hangi kontrollerin geçtiğini bildir. Takılma varsa tekrarlanabilir adımı belirt. Kişisel medya veya ekran görüntüsü paylaşımı gerekmez.

Gerçek medya Move/Undo, F-03 hazır kategoriler, M0-05/F-05, AI-LANG-01, relevance çalışması ve resmî sürüm onayı mevcut ayrı kapılarında kalır.
