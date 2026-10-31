# M0 — Xiaomi 14T fizibilite / ölçüm / kalite kapıları (PLAN)

**Hiçbir deney yapılmadı.** Bunlar Codex uygulama evresi için planlanan aşamalardır. Kullanıcının gerçek arşivini mutasyona uğratma yetkisi vermez.

## A. Dört güvenlik kapısı
| Kapı | Deney | Kanıt ve geçme koşulu | Fail durumunda |
|---|---|---|---|
| M0-A | Salt-okunur izin + medya envanter | Android 15/Xiaomi'de izin, kısmi izin, MediaStore ID, video envanteri; izinsiz erişim 0 | AI/taşıma kapalı; UI izin statüsü |
| M0-B | ST-01 tek DCIM ve çift Pictures/Movies, foto/video | Synthetic fixtures; kullanıcı Android izinleri; işlem journal; byte hash, source/target; 16+ senaryo; otomatik delete/trash 0 | Varsayılan seçilmez; no move |
| M0-C | Parolayla kurtarma | Yalnız metadata; app uninstall sonrası Keystore olmadan kurtar; yanlış parola/bozuk dosya reddedilir | Backup restore 'verified' değil |
| M0-D | Yük/pil/ısı | Envanter+embedding kademeli; 12k salt-okunur; cihaz sıcaklığı/CPU/RAM/tepkisellik; riskte pause | throttle/pause + kullanıcıya neden |

## B. AI model/runtime kalite matrisi
Deney seti offline hazırlanmalı: uygun haklara sahip **sentetik veya açık izinli** örnek görseller ve Türkçe sorgular. Gerçek özel galeri, fotoğraf/yüz vektörü, sır/parola CI veya Git'e konulmaz. Örnekler; yazı tahtası, ders notu, ekran görüntüsü, belge, masa, sokak, manzara, insansız günlük nesneler gibi kullanıcıya faydalı sınıfları kapsar; yüz benchmark'ı için izinli/test görseller kullanılır.

| Varyant | Kontrol | Ölçüm | Karar eşiği |
|---|---|---|---|
| ONNX + uygun lisanslı küçük görüntü embedding | CPU/XNNPACK baseline | model disk, load time, peak memory, p50/p95 inference, crash | Deney öncesi eşik politika tanımı; kullanıcıya gerçek ölçüm |
| LiteRT + aynı veya denk export model | çıktı uygunluğu | aynı resim/sorgu sırası, p50/p95, RAM/batarya, operator fallback | kalite bozulması/termal kabul şartı |
| Çok dilli metin ve **eşleşen** görüntü kodlayıcı | TR ders/tahta sorguları | Precision@5 / Recall@10 + yanlış eşleme, normalization | göreli kıyas, hedef gerçek arşivde geçerli diye iddia edilmez |
| Face detection + embedding provider | adsız küme + kullanıcı düzeltme | precision, yanlış birleştirme, local privacy, model weight lisansı | lisans ve mahremiyet P0; veri kaybı 0 |
| Model offline import + manifest | hash/provenance/license/tokenizer | yanlış hash reddi, bozuk dosya rollback, düşük disk | kanıtlanmamış model blok |

Sayısal performans eşiği daha cihaz ölçülmeden uydurulmaz. Deney başlamadan önce işlevsel ve kaynak bütçesi (ör. foreground responsiveness, pause threshold, seçilen tarama süresi penceresi) ayrı deneme protokolüne yazılacak, sonra ham ölçüm ve sürüm/cihaz bilgisiyle raporlanacak.

## C. Kaynak ve arka plan stratejisi
- Tarama **küçük checkpoint'lere** bölünür. WorkManager unique work ve iptal işaretleri kullanımı teknik aday; platformun zamanlama ve pil kısıtları nedeniyle 'her gün saat tam X'te' vaat edilmez.
- kullanıcı duraklatması, telefonun ısınması, alan azlığı veya bellek baskısı ayrı `pause_reason` ile saklanır; açık kullanıcı kontrolü yok sayılmaz.
- T-14: synthetic → küçük gerçek salt-okunur → 12k gerçek read-only → recovery/resilience → kullanıcı kontrollü az sayıda gerçek taşıma; son aşama için ayrı onay ve P0 kapısı.

Resmî kaynaklar: https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/manage-work ; https://developer.android.com/reference/kotlin/android/provider/MediaStore.MediaColumns
