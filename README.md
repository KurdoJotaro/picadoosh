# Picadoosh — Yerel Akıllı Galeri

Picadoosh, Android 15+ için çevrimdışı ve gizlilik odaklı bir akıllı galeri uygulamasıdır. Proje aktif bir private Git deposudur; resmî yayın, mağaza dağıtımı veya public lisans kararı henüz verilmemiştir.

## Güncel ürün durumu

- Galeri doğrudan açılır; sayfalı büyük-arşiv kataloğu, global sıralama/filtreleme, hızlı gezinme, thumbnail ve tam ekran viewer çalışır.
- Yerel anlamsal arama, 10.000 kayıtlık türetilmiş indeks, kişisel kategoriler, kullanıcı kararları, kayıtlı/birleşik filtreler ve açık AI kaynak kapsamı uygulanmıştır.
- Model veya indeks bulunmadığında Galeri, viewer, kaynak klasörleri, kişisel kategoriler ve manuel organizasyon çalışmaya devam eder.
- Şifreli metadata yedeği; manuel SAF export/restore ile kullanıcı açıkça kurduğunda önemli işlemler sonrası ve yaklaşık günlük otomatik yedek üretir.
- Yeni v2 yedek biçimi Android Keystore ile yerel açma ve bağımsız kurtarma parolasıyla temiz kurulum sonrası geri yükleme sağlar; v1 parola-only yedekleri okunmaya devam eder.
- T-02/T-03/T-12 ve SEC-12 onaylı kapsamı disposable API 35 üzerinde `USER-VERIFIED`; ayrıntılar [HANDOFF](docs/AGENT_HANDOFF.md), [WORKLOG](docs/AGENT_WORKLOG.md), [PROJECT_PLAN](docs/PROJECT_PLAN.md) ve [ADR-0005](docs/adr/ADR-0005-ENCRYPTED-BACKUP-RECOVERY-CONTRACT.md) içindedir.

Son kod doğrulaması [PR #25](https://github.com/KurdoJotaro/picadoosh/pull/25) kapsamında 344/344 JVM, 9/9 hedefli disposable API 35, APK/AAB ve lint **PASS**. ST-01 A hedefi için seçili dosyanın SHA-256 doğrulaması zorunlu. Gerçek medya aktivasyonu kapalı. CI `NOT RUN`. [Açık kapılar ve devir](docs/AGENT_HANDOFF.md).

## Proje yapısı

Üretim modülleri:

- `:app` — Compose UI, Android entegrasyonu, controller ve platform güvenlik kapıları
- `:core:contracts` — Android'den bağımsız sözleşmeler ve durum modelleri
- `:core:storage` — MediaStore, journal, şifreli metadata ve kalıcı kullanıcı kararları
- `:feature:ai` — Android medya mutasyonundan bağımsız indeks/arama mantığı
- `:feature:ai-runtime` — doğrulanmış yerel LiteRT runtime adaptörü

Test araçları:

- `:test-tools:fixture-owner`
- `:test-tools:ai-benchmark`

Araç zinciri: AGP `9.5.0`, Gradle `9.6.0`, AGP built-in Kotlin/Compose compiler `2.2.10`, Compose BOM `2026.06.01`, Java/Kotlin bytecode `17`, `minSdk/compileSdk/targetSdk=35`.

## Güvenlik sınırları

- Uygulama medyayı kendi başına silmez, çöpe atmaz, kopyala-sil ile taşımaz veya dönüştürmez.
- Fiziksel taşıma yalnız açık uygulama onayı + Android sistem onayıyla ve doğrulanmış kimlik üzerinde yapılabilir; release gerçek-medya kapsamı ayrıca kapalıdır.
- Yedekler fotoğraf/video, model ağırlığı, embedding veya yeniden üretilebilir AI indeksini içermez; yalnız desteklenen kullanıcı metadata'sını taşır.
- Restore önizleme ve açık kullanıcı onayı olmadan veri yazmaz; belirsiz medya kimliği başka fotoğrafa otomatik bağlanmaz.
- INTERNET, telemetri veya geniş dosya yönetim izni yoktur.
- Gerçek medya, model, kullanıcı DB'si, parola, anahtar, token, yerel SDK yolu ve build çıktıları Git'e alınmaz.

## Derleme ve doğrulama

Yerel SDK yolu `local.properties` içinde tutulur ve Git'e eklenmez. Temel komutlar:

```powershell
.\gradlew.bat projects
.\gradlew.bat testDebugUnitTest
.\gradlew.bat assembleDebug assembleRelease bundleRelease assembleDebugAndroidTest
.\gradlew.bat lintDebug lintRelease
```

Gerçekten çalıştırılmayan test `PASS` olarak raporlanmaz. Korunan AVD, telefon, gerçek medya veya kullanıcı kararları görev-spesifik açık izin olmadan kullanılmaz.

## Kanonik kaynak sırası

1. [AGENTS.md](AGENTS.md)
2. [docs/PROJECT_PLAN.md](docs/PROJECT_PLAN.md)
3. [docs/WORKER_PROTOCOL.md](docs/WORKER_PROTOCOL.md)
4. [docs/AGENT_HANDOFF.md](docs/AGENT_HANDOFF.md)
5. [docs/AGENT_WORKLOG.md](docs/AGENT_WORKLOG.md)
6. [docs/CURRENT_DECISIONS_v2_9.md](docs/CURRENT_DECISIONS_v2_9.md)
7. İlgili `docs/adr/` kaydı, görev dalı ve Git durumu

Eski `v2.x` planlama belgeleri tarihsel karar/denetim kaydı olarak korunur; güncel uygulama durumunu tek başlarına temsil etmez.

## Açık release kapıları

- Resmî signing, dağıtım, public lisans ve REL-01/legal kararı
- OEM D2D/SEC-13, gerçek fiziksel güç kesintisi ve 7 günlük/4 haftalık gerçek takvim yaşlanmasıyla retention doğrulaması
- Reboot sonrası uygulama hiç açılmadan kesin günlük zamanlama garantisi bulunmaması
- F-03 hazır AI kategori politikası, F-05/M0-05 yüz kapsamı ve AI-LANG-01 teknik seçimi
- ST-01 release gerçek-medya taşıma kapısı ile eksik OEM/cihaz kabulü

Bir sonraki görev, yalnız güncel [HANDOFF](docs/AGENT_HANDOFF.md) ve kullanıcı talimatıyla belirlenir; tarihsel README görev satırları yetki oluşturmaz.
