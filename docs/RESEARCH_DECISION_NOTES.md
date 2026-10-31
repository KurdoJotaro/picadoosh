

## 21. Araştırma sonrası teknik karar ayrıştırması (v2.1 — 31.10.2026)

**Kanıt durumu:** Önceki derin araştırmanın tam raporuna bu derlemede erişilemedi. Bu bölüm o raporun doğrulanmış özeti **değildir**. Açıkça listelenen resmî kaynaklarla kontrol edilen bilgileri, mevcut onaylı kararlarla birleştiren **araştırma takip / değerlendirme taslağıdır**. Açık kaynak depolarının son commit, lisans, model ağırlığı ve Android çalışabilirlik durumları bu sürümde tek tek doğrulanmadı. Hiçbir ürün özelliği veya önceki F/T/D kararı otomatik değiştirilmedi.

### 21.1 Kanıta dayalı teknik kapılar

| ID | Bulgu/yorum | Kanıt durumu | Sonraki adım |
|---|---|---|---|
| R-01 | MediaStore `createWriteRequest` API 30+ öğeler için kullanıcı yazma yetkisi isteyebilir. Bu, `RELATIVE_PATH` ile bütün Xiaomi dizinlerinin güvenle taşınabildiği anlamına **gelmez**. | Android resmî belgelerinde API varlığı KANITLANDI; fiziksel hedef yol hareketi DOĞRULANACAK | Sentetik resim/video ile izin kabul, ret, hedef klasör kısıtı, reboot ve dosya bütünlüğü testleri |
| R-02 | MediaStore sistem çöp kutusu (`createTrashRequest`) kalıcı silinme zamanlamasına tabidir; kullanıcı istediği fiziksel `Silinecekler` klasörü ile aynı şey değildir. | Resmî Android belge KANITLANDI | Sistem trash özelliğini T-01 yerine **kullanma** |
| R-03 | ONNX Runtime Android destekler; CPU / XNNPACK temel ölçüm, NNAPI cihaz ve modele bağlı deney olabilir. | ONNX resmî belge KANITLANDI | AI motoru, embedding ve arama kalitesi için sentetik/izinli veri benchmark; model lisansını ayrıca kontrol et |
| R-04 | Android WorkManager uzun süren cihaz içi ML işine izin veren long-running worker örnekleri verir; işletim sistemi işin sonsuza dek sürmesini garanti etmez. | Android resmî belge KANITLANDI | Duraklat/devam, checkpoint, kota, bildirim ve Xiaomi pil kısıtları testi |
| R-05 | Kotlin 2+ Compose Compiler Gradle plugin Kotlin sürümüyle aynı sürümde olur; AGP 9+ built-in Kotlin yaklaşımı kullanır. | Kotlin/JetBrains belgelerinde KANITLANDI | G1'de sürüm kombinasyonu sabitle, örnek derleme ve CI kanıtı olmadan 'kesin' işaretleme |

**Birincil kaynaklar:**
- Android shared media permissions, write/trash requests: https://developer.android.com/training/data-storage/shared/media
- Android MediaStore API: https://developer.android.com/reference/android/provider/MediaStore
- Android WorkManager long-running workers: https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/long-running
- ONNX Runtime mobile: https://onnxruntime.ai/docs/tutorials/mobile/
- Kotlin Compose compiler migration: https://kotlinlang.org/docs/compose-compiler-migration-guide.html
- JetBrains AGP 9 Kotlin integration: https://blog.jetbrains.com/kotlin/2026/01/update-your-projects-for-agp9/

### 21.2 Bileşen aday listesi — seçim değil

| Alan | Araştırılacak adaylar | Lisans/performans statüsü | Önerilen seçim yöntemi |
|---|---|---|---|
| Galeri UX / kaynak yönetimi | Aves, Fossify Gallery, Ente Photos, Memoria, Immich | Her deponun güncel lisansı ve katkı lisansları **DOĞRULANACAK** | Kod kopyalamadan UX ve veri akışlarını karşılaştır; Android uygulaması ile sunucu kodlarını ayır |
| Yerel AI inference | ONNX Runtime Android, LiteRT, MediaPipe, ExecuTorch | İlgili motor/API/model dönüşümü/ABI lisansları **DOĞRULANACAK** | Basit CPU başlangıcı; aynı model ve görselle medyan/p95 süre/RAM/termal kıyas |
| Görsel-metin embedding | CLIP, SigLIP, MobileCLIP türevleri, çok dilli görsel-metin adayları | **Ağırlık ve eğitim/veri lisansı ayrı DOĞRULANACAK** | Türkçe ve ders tahtası görselleri için ölçümlü geri çağırma/yanlış eşleşme testi |
| Yüz gruplama | Android yüz tespit araçları ve mobil embedding modelleri | Model ağırlıklarının mahremiyet/lisansı **DOĞRULANACAK** | Telefon dışına veri çıkmadan yanlış birleştirme/ayırma, silme ve geri düzeltme testleri |
| Benzer fotoğraf | pHash/dHash ve embedding tabanlı benzerlik | Açık kaynak implementasyon lisansı **DOĞRULANACAK** | Yakın duplikasyon/sahne benzerliği ayrı eşiklerle test |
| Medya kimliği ve indeks | MediaStore + Room/SQLite, gerektiğinde hash/fingerprint | API doğrulaması ve OEM hareketlilik **DOĞRULANACAK** | Aynı isimli dosya, yol değişimi, yeniden indeksleme, SD/harici klasör durumları |

**Kırmızı çizgi:** GPL/AGPL lisanslı kodu 'örnek' diye ticari ya da açık kaynak geleceği belirsiz projeye doğrudan kopyalamak yok; kod, model ağırlığı ve gerekiyorsa veri seti izinleri ayrı incelenir. Kullanılacak tüm üçüncü taraf paketleri sürüm/sha256/lisans/kaynak kaydı ile onaylanır.

### 21.3 İlk Codex/Worker görev sırası (plan; uygulama değil)

1. **P-01 Kaynak denetim tablosu:** Repo URL, commit/release tarihi, LICENSE, kod/weights uyumu, Android kullanım yolu; `VERIFIED/UNVERIFIED`.
2. **P-02 G1 araç zinciri:** JDK, Gradle Wrapper, AGP, Kotlin, Compose BOM, compile/target/minSdk ve Android Studio; resmî kaynak, paket kilitleme, temiz makinede örnek derleme.
3. **P-03 Android izin ve taşıma tehdit modeli:** `Silinecekler` konumu; fotoğraf/video fiziksel hareketi; kullanıcı onayı/iptali; orijinal korunması; T-01 gereği kopyala-sil fallback yasak.
4. **P-04 AI deney matrisi:** küçük, orta, büyük modeller; offline indirme ve USB import; Türkçe sorgu, ilk tarama ve incremental tarama; RAM/termal/pil eşikleri için ölçüm.
5. **P-05 UX ekran akışları ve hata durumları:** Önceden seçilmiş AI önerileri, tekil iptal, büyük önizleme, toplu işlem, çevrimdışı model yokluğu, işlemin yarım kalması ve kurtarma.
6. **P-06 G0/G2 repo hazırlığı:** Marka-bağımsız worker protokolü, task ID, yazar, test kanıtı ve handoff doğrulama; Clean Code/güvenlik gate'leri.
7. **P-07 M0 sahada kabul:** İlk olarak sentetik veri; gerçek medya üzerinde yalnız okuma; sadece kullanıcıca onaylı küçük seçki üzerinde kontrollü taşıma.

### 21.4 Planlama bitiş koşulu

Planlama ancak (a) araştırma kaynak/uyumluluk denetim tablosu, (b) UX davranış ve hata akışları, (c) veri/veritabanı ve güvenli işlem sözleşmeleri, (d) G1 sürüm seçimi ve kilitleme, (e) ölçülebilir M0 kabul planı, (f) Codex görev/ADR/handoff başlangıç paketi tamamlanıp kullanıcı tarafından onaylandığında **TAMAMLANDI** olur. Fiziksel cihazda başarım ispatı kodlama/M0 aşamasındadır; planın bitiş şartı değildir.


## v2.2 Yeni birincil kaynak denetimi

Ayrıntılı kayıt: `docs/OPEN_SOURCE_AI_AUDIT_v2_2.md`. 36 onaylı karar değişmedi. MobileCLIP kaynak kodu MIT fakat Apple model ağırlıkları araştırma amaçlı. InsightFace MIT kod fakat halka sunulan ön-eğitimli modeller araştırma amaçlı. MediaStore `RELATIVE_PATH` uygun kök dizin koşulu ve Android 15 `mediaProcessing` altı saat sınırı planlandı.
