# M0-02D1 — Fixture sahipliği ve test ortamı

- Tarih: 2026-11-01
- Durum: **YEREL ALTYAPI HAZIR — ANDROID KURULUMU/FIXTURE OLUŞTURMA NOT RUN**
- Kapsam: T-01, T-09, T-13, T-14, ST-01=C, ADR-0001, ADR-0006, ADR-0010

## 1. Instrumentation `context` varsayımının sonucu

Önceki hazırlık notundaki “`:app` androidTest APK'sının `Instrumentation.context`i ayrı UID'den
MediaStore çağrısı yapar” varsayımı güvenli değildir ve M0-02D1 ile düzeltilmiştir.

Test APK'sı ayrı paket olarak kurulsa da Android instrumentation hedef uygulama sürecini yeniden
başlatır ve test kodunu hedef süreç VM'ine enjekte eder. Binder çağıran UID'si `Context` nesnesinin
paketinden değil çalışan süreçten gelir. Bu nedenle Picadoosh'u hedefleyen bir testte test
`Context`inden alınan `ContentResolver`, fixture'ı Picadoosh'tan farklı UID sahipliğinde oluşturduğunu
kanıtlamaz.

Resmî dayanaklar:

- AOSP instrumentation özeti, test thread'inin hedef uygulama süreci VM'inde çalıştığını belirtir:
  https://source.android.com/docs/core/tests/development/instrumentation
- AndroidX test API'si instrumentation ve target context'lerini ayrı gösterir; ayrı context, ayrı
  yürütüm UID'si garantisi vermez:
  https://developer.android.com/training/testing/instrumented-tests/androidx-test-libraries/runner
- MediaProvider gelen Binder UID'sini ve calling package'i birlikte doğrular; normal uzaktaki insert
  çağıranı `OWNER_PACKAGE_NAME` olarak zorlar:
  https://android.googlesource.com/platform/packages/providers/MediaProvider/+/refs/heads/master/src/com/android/providers/media/LocalCallingIdentity.java
  https://android.googlesource.com/platform/packages/providers/MediaProvider/+/refs/heads/master/src/com/android/providers/media/MediaProvider.java

## 2. Seçilen izolasyon

`test-tools:fixture-owner`, Picadoosh'tan bağımsız bir Android application modülüdür:

- application ID: `io.github.kurdojotaro.picadoosh.fixtureowner`
- Picadoosh application ID: `io.github.kurdojotaro.picadoosh`
- Picadoosh APK'sının dependency graph'ına eklenmez.
- `testOnly=true`, `allowBackup=false`; activity, service, provider, receiver ve manifest izni yoktur.
- Ağ, telemetri, MediaStore veya üretim kodu bağımlılığı yoktur.
- Gelecekteki helper instrumentation kendi helper uygulamasını hedefleyeceği için test kodu helper
  sürecinde çalışır. Ayrı Android UID, kurulumdan sonra `Process.myUid`, package UID ve Picadoosh UID
  karşılaştırmasıyla ayrıca doğrulanmadan fixture insert'e geçilmez.

Hazırlanan identity instrumentation testi helper hedef package'inin çalışan süreç UID'si olduğunu ve
test APK context package/UID'sinin ayrı olmasının çalışan Binder UID'sini değiştirmediğini sınar. Bu
turda test APK kurulmadı ve test çalıştırılmadı; sonuç **NOT RUN**.

## 3. Sentetik asset kaynağı ve kilidi

İki payload yalnız bu private test deposu için yerel olarak sıfırdan, düz renkli 32×32 sentetik medya
olarak FFmpeg `7.1.1` ile üretildi; kullanıcı medyası veya üçüncü taraf görsel/video içeriği yoktur.
Build sırasında yeniden üretilmez ve FFmpeg ürün bağımlılığı değildir. Dağıtım hâlâ DIST-01/REL-01
insan karar kapısına tabidir.

| Tür | APK asset'i | Gelecekteki MediaStore adı / kaynak klasörü | Boyut | SHA-256 |
|---|---|---|---:|---|
| JPEG | `picadoosh_fixture_image.jpg` | `PICADOOSH_M0_02D1_FIXTURE_IMAGE.jpg` / `Pictures/PicadooshM0FixtureSource/` | 230 B | `0893A95C6D8FF3ABCAB02C54E6334D556112C79EECCA27A38086E32CA8D3F837` |
| MP4 | `picadoosh_fixture_video.mp4` | `PICADOOSH_M0_02D1_FIXTURE_VIDEO.mp4` / `Movies/PicadooshM0FixtureSource/` | 948 B | `7A6F4A6BE9151EB772ACFD21852FF39E582A2362FAB60D3A85D75FC30F532DF9` |

JVM testi dosya listesini, uzunluğu, hash'i, JPEG SOI/EOI ve MP4 `ftyp` imzasını doğrular. Fixture
oluşturma yetkisi verilirse helper yalnız bu iki kilitli asset'i ve kesin ad/path çiftlerini kabul
etmelidir; kullanıcıdan veya cihaz galerisinden medya seçme yolu eklenmez.

## 4. Gelecekteki sahiplik ve sistem onayı kanıt kapısı

Gerçek fixture oluşturma ayrı onaydan sonra şu sırayla sınanmalıdır:

1. Helper ve Picadoosh APK package/UID değerlerini salt-okunur package manager sorgusuyla kaydet;
   UID'ler eşitse dur.
2. Helper self-instrumentation testini çalıştır; helper target UID'si `Process.myUid()` ile eşleşmezse
   dur.
3. Yalnız helper sürecinden iki kilitli asset için insert + `IS_PENDING` finalize yap. Bu M0-02D1
   kapsamında **uygulanmadı ve çalıştırılmadı**.
4. Exact URI sorgusunda kimlik/path/hash kanıtına ek olarak `OWNER_PACKAGE_NAME` gözlenebilir; ancak
   alan `NULL` olabilir ve Android 14+ package visibility ile filtrelenebilir. Tek güven kökü değildir:
   https://developer.android.com/reference/android/provider/MediaStore.MediaColumns#OWNER_PACKAGE_NAME
5. Picadoosh'un exact URI üzerinde doğrudan yazma yetkisi olmadığı doğrulanır. Android'in kullanıcı
   onay penceresi yalnız Picadoosh'un açık uygulama içi onayından sonra exact URI için açılır.
6. Sistem onayı ret/başarı yolları ayrı kaydedilir. `createWriteRequest` yalnız kullanıcıya erişim
   istemi üretir ve grant Activity yaşam döngüsüne bağlıdır:
   https://developer.android.com/reference/android/provider/MediaStore#createWriteRequest(android.content.ContentResolver,java.util.Collection)

Sistem diyaloğunun gerçekten görünmesi, ret halinde update olmaması ve onay sonrasında yalnız exact
URI'ye geçici yazma erişimi sağlanması API 35 üzerinde çalıştırılmadan **NOT RUN** kalır. Ayrı paket ve
UID, OEM/provider davranışının her cihazda aynı olduğuna tek başına kanıt değildir.

## 5. Bu turda uygulanmayanlar

- Helper veya test APK kurulumu; emulator/telefon/GUI işlemi
- MediaStore insert/update/delete/trash, `IS_PENDING` finalize veya `createWriteRequest`
- Fixture dosyasını cihazda oluşturma veya temizleme
- Fiziksel `RELATIVE_PATH` taşıma, undo, process-kill/fault injection
- Picadoosh üretim manifesti, izni, dependency'si veya davranış değişikliği

Bir sonraki kapı; helper APK kurulumu ve UID doğrulaması, ardından yalnız iki kilitli asset için
test-only insert/finalize yetkisidir. Fiziksel taşıma ve sistem yazma onayı deneyi bunlardan da ayrı
açık onay gerektirir.
