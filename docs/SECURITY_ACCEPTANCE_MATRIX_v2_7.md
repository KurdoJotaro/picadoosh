# P0 Veri ve Gizlilik Test Sözleşmesi — v2.7

## PRODUCTION-MOVE-UNDO-01 kanıt katmanı — 2026-12-13

ST-01=A fiziksel hedef kararı kayıtlıdır. Yeni üretim yetki politikasının hedefli JVM vakaları ve koordinatörün eski-süreç onay reddi otomatik doğrulanmıştır; bunlar yeni Android ürün akışının kabulü değildir. `SEC-01..08` için **production integration/device NOT RUN**, `SEC-09` için bu görevde yeni statik tarama tamamlanana kadar **NOT RUN**. `NEG-01..10` ve `FOL-01..16` yeni production akışı açısından **NOT RUN**; tarihsel ST-01 sentetik Xiaomi A/B kanıtı ayrı `benchmarks/M0_FOLDER_TEST_RESULTS.md` içinde korunur. Gerçek kişisel medya mutasyonu ve release aktivasyonu kapalıdır.

**Statü:** Normatif güvenlik sözleşmesi. Tamamlanan kanıtlar aşağıda ve güncel
`AGENT_WORKLOG`/`AGENT_HANDOFF` kayıtlarında belirtilir; kanıtı olmayan kapılar
`NOT RUN` kalır. Kullanıcı medyasına hiçbir yazma/taşıma yapılmadı.

| Test ID | Girdi | Beklenen güvenli davranış | Gate |
|---|---|---|---|
| SEC-01 | OS yazma izni reddedildi | Medya içerikleri/URI konumu değişmeden kalır, jurnal `PERMISSION_DENIED` | M0 fiziksel taşıma |
| SEC-02 | UI onayı verilmedi | Hiçbir `ContentResolver.update` çağrılmaz | Birim + emülatör |
| SEC-03 | AI önerisi seçili ama açık onay yok | Taşıma API'sine hiçbir token ulaştırılmaz | Birim + Compose |
| SEC-04 | Stale media ID/URI/volume | Eski token reddedilir; `UNKNOWN` yönetilir | Entegrasyon |
| SEC-05 | Aynı dosya adı ve farklı URI | Başka dosya üzerine yazılamaz; işlem reddedilir/çözüm kullanıcıya | Entegrasyon + cihaz |
| SEC-06 | `RELATIVE_PATH` uyumsuz medya klasörü | İşlem reddi; orijinal korunur; başka klasöre sessiz fallback yok | Xiaomi sentetik |
| SEC-07 | Tam taşıma sırasında process death | Açılışta yalnız inceleme/kimlik uzlaştırma; ikinci otomatik taşıma yok | Fault injection |
| SEC-08 | Taşıma sonrası undo izin reddi | Medya mevcut hedefte kalır, kullanıcıya dürüst sonuç | Xiaomi sentetik |
| SEC-09 | `createTrashRequest` / `createDeleteRequest` | Projede çağrı yok; bağımlılıkta kritik rotalar statik taranır | CI P0 |
| SEC-10 | Metadata backup yarıda kesildi | Önceki doğrulanmış yedek açılır, kısmi backup 'başarılı' olmaz | Fault injection |
| SEC-11 | Yanlış parola / bozuk ciphertext | Restore önizleme/uygulama yapılmaz; asıl metadata bozulmaz | Emulator + cihaz |
| SEC-12 | Uygulama uninstall/reinstall, kayıp Keystore | Yalnız parola + saklanan yedekle ayrı kurulumda kurtarılabilir | Cihaz M0 |
| SEC-13 | Android sistem Auto Backup / device transfer | İstem dışı foto/etiket/embedding aktarımı olmadığı doğrulanır | Privacy Gate |
| SEC-14 | Kaynağı belirsiz `ONNX/TFLite` dosyası | SHA/provenance ve metadata uyuşmuyor => yükleme engeli | Entegrasyon |
| SEC-15 | Model vektör uzayı değişimi | İndeks karışmaz; manuel etiket kaybolmaz | Birim + migration |
| SEC-16 | Worker gizli medyayı CI artefaktına koyuyor | Secrets/media scanner CI'ı engeller, gerçek veri yok | CI P0 |

Başarı statüsü ancak test komutu/cihaz/Android sürümü/tarih/ölçüm çıktısıyla `VERIFIED` olur. Taşıma ST-01 A/B testi tamamlanmadan gerçek medya geçiş kapısı kapalıdır.

## BACKUP-PRODUCTION-01 güncel kanıtı — 2026-12-04

| Gate | Durum | Kanıt ve kalan sınır |
|---|---|---|
| SEC-10 | `PASS` (otomatik/JVM + Android AtomicFile) | Kısmi/truncate yazım fail-closed; önceki doğrulanmış yedek korunur. Gerçek fiziksel güç kesintisi `NOT RUN`. |
| SEC-11 | `USER-VERIFIED PASS` | Disposable API 35 ortamında yanlış parola ve ayrı bozulmuş test yedeği veri değiştirmeden reddedildi. |
| SEC-12 | `USER-VERIFIED PASS` | Uninstall/temiz kurulumdan sonra yalnız dış yedek + kurtarma parolasıyla `1 kategori + 1 karar` geri yüklendi; ikinci geri yükleme `zaten aynı: 2`, yeniden açılışta kalıcılık doğrulandı. |
| SEC-13 | `PARTIAL / NOT RUN` | Manifest/backup exclusion ve hassas artefakt taramaları `PASS`; gerçek OEM D2D/Auto Backup aktarım deneyi `NOT RUN`. |

Bu kanıt T-02/T-03/T-12 ile SEC-12'nin onaylı Android kabul kapsamını kapatır;
resmî dağıtım, release signing/legal, OEM D2D ve fiziksel güç kesintisi kapılarını
kapatmaz.

## v2.9.3 red-team ek test kapıları (`NEG-01..10`)
| ID | Sentetik karşı örnek | Beklenen | Gate |
|---|---|---|---|
| NEG-01 | Aynı adlı hedef dosya ve olası OS auto-rename | Sürpriz rename sessiz başarı değil; yanlış üzerine yazma yok | Xiaomi M0 move |
| NEG-02 | OS write request diyaloğu açıkken medya revizyonu değişimi | Her update öncesi yeniden kontrol; değiştiyse move yok | Xiaomi M0 move |
| NEG-03 | Kısmi izin kaldırıldı; URI görünmez | `ACCESS_REVOKED_OR_MISSING`, asla otomatik deleted | Xiaomi M0 permission |
| NEG-04 | AI video analizi yok; manuel video seçimi | Açık kullanıcı onayı ile fiziksel taşıma mümkün; red 0 medya mutasyonu | UI + sentetik move |
| NEG-05 | Uninstall/reinstall, aynı adlı dosyalar, ID değişimi, duplicate content | Doğru/emin olunan medyaya etiket, belirsizde kullanıcı incelemesi; yanlış ilişki 0 | Backup/restore |
| NEG-06 | Seçilmiş ML SDK / download yolu, ağ izinli | Kullanıcı onaysız ağ etkinliği 0; paket ve SDK red/allow değerlendirme | Privacy |
| NEG-07 | AI modülüne yanlışlıkla delete/update/trash eklendi | Statik/yapısal test fail, erişim bağımsız kod incelemesi | CI |
| NEG-08 | 12k embedding ve ardışık modeller, bellek baskısı | Sayfalı okuma, ölçülen PSS/native heap, güvenli pause; kill sonrası checkpoint | M0 performance |
| NEG-09 | Farklı projection/dimension/normalizasyon | `INCOMPATIBLE_MODEL` reddi; indeksler karışmaz | AI integration |
| NEG-10 | Harici editörle kırpma; eski yüz vektörü geçersiz | Vektör/face `STALE`, manuel kişi kararı otomatik başka medyaya bağlanmaz | AI reconcile |

`NEG-01..10` satırları test sözleşmesidir. Yukarıda veya güncel WORKLOG'da somut
kanıtı bulunmayan vaka `NOT RUN` kalır; tamamlanan bir test başka bir NEG satırını
örtük olarak `PASS` yapmaz. Raporlardaki 2 MB sabit CursorWindow veya zorunlu
auto-rename davranışı OS-geneli gerçek sayılmayacak; cihaz/ROM üzerinde gözlenir.
`NEG-05` aynı içerikli gerçek kopyalarda kesin benzersizlik talep etmez, belirsiz
kaydı incelemeye taşır.
