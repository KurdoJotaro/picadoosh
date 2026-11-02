# M0-02D — Fiziksel taşıma öncesi hazırlık notu

- Tarih: 2026-11-01
- Durum: **ARAŞTIRMA / ÖNERİ — MUTASYON YETKİSİ DEĞİLDİR**
- Kapsam: T-01, T-09, T-13, T-14, ST-01=C, ADR-0001, ADR-0006, ADR-0010

## 1. Instrumentation APK yaşam döngüsü

Projede AGP `9.5.0` kullanılıyor. Bu sürümün resmî kaynak artefaktında
`BooleanOption.ANDROID_TEST_LEAVE_APKS_INSTALLED_AFTER_RUN` şu anahtarla, varsayılan `false` ve
`ApiStage.Stable` olarak tanımlıdır:

`android.injected.androidTest.leaveApksInstalledAfterRun`

AGP, bu değeri cihaz sağlayıcı testinde `keepInstalledApks` girdisine; UTP yürütümünde tersini
`android-test.uninstall-after-tests` girdisine bağlar. AndroidX'in resmî kaynak deposu da test
APK'larını koşu sonunda korumak için aynı özelliği kullanır:
https://android.googlesource.com/platform/frameworks/support/+/eb74b1a4b3527414639994574a201f125aff90f5

M0-02D0'da `:app:connectedDebugAndroidTest` varsayılan ayarla çalıştırıldı ve uygulama daha sonra
kurulu değildi. Ancak geçmiş UTP çıktısında açık bir `uninstall` olay satırı saklanmadı. Bu nedenle
varsayılan AGP temizliği **yüksek güvenli olası neden**, doğrudan olay kaydıyla kanıtlanmış kesin neden
değildir.

Kalıcı proje ayarı eklenmeden önerilen Gradle çağrısı:

```powershell
.\gradlew.bat --offline --no-daemon `
  -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true `
  :app:connectedDebugAndroidTest
```

Bu seçenek yalnız koşu sonu kaldırmayı kontrol eder. İlk kurulum, imza/sürüm değişikliği, AVD reseti,
runner'ın veri temizleme argümanları veya ayrı uninstall işlemi karşısında izinleri koruma garantisi
değildir. İzin durumunu en az etkileyen tekrar akışı: APK'ları bir kez kur → kullanıcı izinleri GUI'de
verir → kurulu test APK'sını `adb shell am instrument` ile çalıştır. Bu doğrudan runner yolu Gradle UTP
HTML/XML rapor yaşam döngüsünü sağlamaz; terminal sonucu ayrıca kaydedilir. AGP yükseltilirse özellik
yeniden doğrulanır.

## 2. Farklı UID'li sentetik fixture sahibi — M0-02D1 düzeltmesi

M0-02D1 resmî Android/AOSP incelemesi, mevcut `:app` androidTest APK'sının yalnız test
`Context`ini kullanmasının farklı çağıran UID sağlamadığını gösterdi. Instrumentation kodu hedef
Picadoosh süreci içinde çalışır; Binder UID'si `Context` paketinden değil süreç kimliğinden gelir.
Bu nedenle önceki aday **reddedildi**; ayrıntılı kanıt `docs/M0-02D1_FIXTURE_OWNERSHIP.md` içindedir.

En küçük güvenli aday, Picadoosh'tan bağımsız application ID/UID ile kurulan ve kendi kendisini
instrument eden `:test-tools:fixture-owner` test-only uygulamasıdır. Üretim Picadoosh APK'sının
dependency graph'ına eklenmez ve üretim izni/özelliği taşımaz.

İnsan ayrıca onaylarsa fixture-owner APK'sı:

1. Yalnız test kaynaklarına gömülü, proje tarafından üretilmiş/lisansı açık küçük JPEG ve MP4
   baytlarını, önceden kaydedilmiş SHA-256 değerleriyle kullanır.
2. Helper ve Picadoosh UID'leri gerçek Android package manager kanıtıyla farklı doğrulandıktan sonra,
   benzersiz test adları ve yalnız test kaynak klasörleriyle MediaStore'a kendi UID'sinden ekler;
   `IS_PENDING` tamamlanması dahil yazma yalnız fixture oluşturma adımıdır.
3. Oluşan somut URI, `_ID`, volume, MIME, size, `DISPLAY_NAME`, `RELATIVE_PATH`, generation ve hash
   kanıtını test çıktısına verir. `OWNER_PACKAGE_NAME` Android 14+ package-visibility nedeniyle tek
   başına güven kökü sayılmaz.
4. Fixture sahibi APK test boyunca kurulu tutulur. Üretim Picadoosh bu öğelerin sahibi olmadığından
   her tek-öğe yazma deneyi Android sistem onayına gitmelidir.

Fixture silme/trash kodu eklenmez. Deney, ayrı ve kaybı kabul edilen AVD snapshot'ında yürütülür;
temizlik kullanıcı tarafından snapshot geri alma veya disposable AVD'yi sıfırlama ile yapılır.

## 3. Tek öğelik A → B taşıma sırası

Her fotoğraf ve video ayrı operation'dır; aynı somut volume, aynı `DISPLAY_NAME`, yalnız
`RELATIVE_PATH` değişimi. Batch, cross-volume, rename, overwrite, copy-delete ve fallback yoktur.
ST-01 seçenek A (`DCIM/Silinecekler`) ile seçenek B (`Pictures/Silinecekler` / `Movies/Silinecekler`)
ayrı fixture'larla ölçülür; sonuç görülmeden varsayılan seçilmez.

1. Exact URI/kimlik/revizyon, kaynak ve hedef çakışması salt okunur doğrulanır.
2. Kullanıcı Picadoosh içinde hedefi ve tek öğeyi açıkça onaylar; approval evidence journal'a yazılır.
3. Yalnız o URI için `MediaStore.createWriteRequest` sistem diyaloğu açılır. Uygulama onayı ile OS
   onayı ayrı olaylardır; sistem token'ı journal'a yazılmaz. Resmî davranış:
   https://developer.android.com/reference/android/provider/MediaStore#createWriteRequest(android.content.ContentResolver,java.util.Collection)
4. Ret/Activity veya süreç kaybı halinde update yapılmaz. OS `RESULT_OK` sonrasında kaynak, volume
   version/generation, revizyon ve hedef çakışması yeniden okunur.
5. Güçlü preflight ve `PRE_UPDATE_JOURNALED` kalıcı olmadan dispatch yoktur. Dispatch marker'ından
   sonra tek `ContentResolver.update` yalnız `RELATIVE_PATH` için denenebilir.
6. API dönüşü tek başına başarı değildir. Kaynak ve hedef tekrar sorgulanır; path/name/size/kimlik ve
   kontrollü fixture hash'i doğrulanır. Beklenmeyen rename, çift görünüm, kayıp görünürlük veya
   çelişki `UNKNOWN`; otomatik ikinci update yoktur.

Android'in diğer uygulamalara ait medyayı değiştirmek için kullanıcı izni istediği ve Android 11+
üzerinde `createWriteRequest` sunduğu resmî açıklama:
https://developer.android.com/training/data-storage/shared/media#update-other-apps-media

## 4. Ret, çökme, çakışma ve geri alma

- **Uygulama onayı reddi:** OS diyaloğu açılmaz; mutasyon yok, pre-dispatch `FAILED/USER_DECLINED`.
- **OS onayı reddi:** Mutasyon yok; kaynak/hedef son durum sorgusu ile korunma kanıtı alınır.
- **Süreç kapanması:** OS onayı Activity yaşam döngüsüne bağlı kabul edilir; restart'ta yeniden
  kullanılmaz. Dispatch öncesi kayıt explicit resume ve yeni onay ister. Dispatch marker'ı sonrası
  sonuç eksikse `UNKNOWN / RECONCILIATION_REQUIRED`; otomatik retry yok.
- **Hedef çakışması:** Prompt/update öncesi durur. Prompt sonrası yeni çakışma preflight'ta durur;
  update sonrası beklenmeyen provider davranışı başarı değil `UNKNOWN` olur.
- **Undo:** Önceki kaydı tersine körlemesine uygulamaz. Yeni operation ID + `undoOf`, yeni uygulama
  onayı, yeni OS onayı ve güncel kaynak/orijinal hedef doğrulaması gerekir. İçerik, kimlik, path veya
  hedef değişmişse undo durur; overwrite/rename/fallback yoktur.

## 5. Kodlama öncesi açık onay gereken kararlar

1. Ayrı `:test-tools:fixture-owner` test-only APK'sının kurulması ve Picadoosh'tan farklı UID
   kimliğinin API 35 üzerinde doğrulanması.
2. Test-only MediaStore insert + `IS_PENDING` finalize işlemi ve gömülü fixture asset/provenance'ı.
3. Disposable AVD/snapshot temizleme yöntemi; uygulama içi delete/trash bulunmaması.
4. ST-01 A ve B deney sırası ile her biri için fotoğraf/video tek-öğe matrisi.
5. Test-only process-kill/fault injection yöntemi ve hangi journal fazlarında tetikleneceği.
6. Fiziksel `RELATIVE_PATH` update, `createWriteRequest` ve undo uygulamasının ayrı M0-02D yetkisi.

Bu kararlar alınmadan fiziksel mutasyon kodu veya fixture yazımı başlamaz.
