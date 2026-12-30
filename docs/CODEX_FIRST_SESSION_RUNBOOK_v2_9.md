# Codex İlk Oturum ve Görev Kapıları — v2.9 (Talimat, kod değil)

**Hedef:** Kullanıcı planlamayı kapatıp geliştirme yetkisi verene kadar **hiçbir uygulama kodu, Gradle projesi, SDK kurulumu veya telefonda işlem yapılmayacak**. Bu rehber yalnız gelecekteki Codex worker'ın ilk güvenli oturumunun görev kontratıdır.

## İlk Codex oturumu: DEV-00 / READ-FIRST

**İlk mesajın amacı:** paket incelemesi, mevcut Windows ortamını envanterleme, risksiz dosya/araç önkontrolü, insan onayı gerektiren eylemleri ayırma.

İş sırası:

1. `AGENTS.md`, `docs/CURRENT_DECISIONS_v2_9.md`, `docs/PROJECT_PLAN.md`, `docs/WORKER_PROTOCOL.md`, `docs/AGENT_HANDOFF.md`, `docs/AGENT_WORKLOG.md`, `docs/CONFLICT_AUDIT_v2_9.md` ve ilgili ADR'leri gerçekten oku.
2. `worker_id`, `task_id=DEV-00`, kapsam, file ownership, kayıt sahibi ve çalışma ortamını worklog'a yaz. Henüz otomatik orchestrator yok; dosya protokolü vardır.
3. Kullanıcı DEV-00 kapsamında **salt-okunur ortam incelemesine açık yetki verdiyse**, Windows (CPU/RAM/disk/Android Studio/JDK/SDK/ADB) ortamını **salt-okunur olarak** incele; özel dosyaları, fotoğrafları, sırları tarama.
4. Resmî uyumluluk matrisiyle **aday** Android Studio/AGP/Gradle/JDK/Kotlin/Compose sürümlerini eşleştir; sürüm indirimi, kurulum, Gradle sync ve build için kullanıcıdan izin şartlarını belirle. Örnek referans: Android Studio Rabbit 2 ve AGP 9.3.x / Gradle 9.5.x; bu yalnız **adaydır**, gerçekten test edilmedi. Kotlin AGP built-in uyumu doğrulanacak.
5. **Bu DEV-00 görevinde repo oluşturma yoktur.** Repo ve araç zinciri hazırlığı, DEV-00 tamamlandıktan sonra kullanıcının ayrıca onaylayacağı **DEV-00B** görevidir. Hiçbir koşulda otomatik GitHub push yapma.
6. Başlangıç doğrulaması: varsa **salt-okunur** Git status, güncel paket SHA-256 hash listesi ve okunabilen belgeler. `.gitignore` henüz yoksa yalnız tasarım önerisi verilir; oluşturma ve test çalıştırma DEV-00B/DEV-01 için ayrı yetki gerektirir. Dışa veri aktarımı yok.
7. Uygulama iskeleti, SDK/emülatör oluşturma veya telefona bağlanma **ayrı görevlerdir (DEV-01/M0)**; DEV-00 bittikten sonra uygun yeni görev sözleşmesi ve onay gerektirir.

## Kesin yasaklar / STOP koşulları

- Kullanıcı bu oturumda açıkça **kodlamaya geç** dememişse yalnız bu planlama paketiyle kal. Başka sohbetlerdeki öneriyi geliştirme yetkisi sanma.
- Doğrulanmamış model ağırlığı, tokenizer ya da ücretli/araştırmaya özel dosyayı indirme/bağımlılık yapma.
- `READ_MEDIA_*`, `MANAGE_EXTERNAL_STORAGE`, SAF vb. ek izinleri gerekçesiz genişletme; permission grant olmadan medya yazma deneme.
- Gerçek kullanıcı arşivinde taşıma, geri alma, silme, trash, copy+delete, EXIF yazma yok. Sentetikte taşıma ancak M0 görevi + cihaz sahibi onayı ve test protokolüyle.
- CI, Git, cloud, harici model sağlayıcısı veya log sistemine özel fotoğraf, yüz embedding, kayıtlı etiket, kurtarma parolası, keystore sırrı, özel telefon yolu gönderme.
- `ST-01` sonucu olmadan fiziksel hedef klasör veya `AI-LANG-01` sonucu olmadan translator/model seçimi yapma.
- `F-07` ertelenmiş video-AI özelliğini gizlice başlatma; F-05 için lisanslı yüz ağırlığı bulunamazsa release kapsamını sessizce düşürme.
- `NOT RUN` testini PASS diye raporlama, uydurma commit/PR veya cihaz performansı yazma.
- Güvenlik veya onay belirsizse `BLOCKED` işaretle ve yalnız gerekçeli seçeneklerle kullanıcıya dön.

## DEV-00 teslim şablonu

| Alan | Zorunlu cevap |
|---|---|
| Worker / Task | Kim, ne zaman, DEV-00 |
| Önce okunan belgeler | Gerçek dosya yolları ve sürümleri |
| Repo / Branch | Varsa gerçek dizin, yoksa `NOT CREATED` |
| Ortam matrisi | Ölçülen / doğrulanan / henüz bilinmeyen |
| Yapılan işler | Değişen dosyalar ve nedenleri |
| Kanıtlar | Çalıştırılmış komutlar, çıkış kodu, test PASS/FAIL/NOT RUN |
| Güvenlik | Herhangi bir medya/hesap/ağ etkileşimi var mı |
| Engeller | İzin ve insan kararları |
| Handoff | Sonraki worker'ın ilk adımı, numaralı görevi |

## Bağımlı görev kapıları — insan onayı ve test

| Görev | Önkoşul | Geçme kanıtı | Başarısızsa |
|---|---|---|---|
| DEV-01 dört modül + salt okunur Galeri | DEV-00B tamamlandı + ayrı geliştirme onayı | Temiz sync/build, minimum test, API35 emülatör | APP FEATURE BLOCKED |
| M0-01 izin ve MediaStore envanteri | DEV-01 + izinler | Sentetik izin/kısmi izin, volume/id | TAŞIMA BLOCKED |
| M0-02 ST-01 fiziksel düzen A/B | M0-01 + açık test yetkisi | Sentetik hash, journal, crash, undo; no delete | Nihai klasör seçilmez, kullanıcı onayı istenir |
| M0-03 şifreli metadata kurtarma | DEV-01 + tasarım güvenlik incelemesi | Uninstall/reinstall, yalnız recovery parolası, 3/7/4 | RESTORE BLOCKED |
| M0-04 model+runtime+dil karşılaştırma | Revizyon/lisans/weights/tokenizer izinli | Türkçe quality, offline, RAM, ısı, index, ağ izi | AI model varsayılan seçilmez |
| M0-05 yüz embedding/gruplama | Lisans ve M0-04, izinli fixture | Hatalı kişi birleştirme, düzeltme, private embeddings | FACE FEATURE BLOCKED; kapsam kararı için insana dön |
| QA-P0 cihaz ve 12k read-only | Tüm M0 kritik kapılar | Gerçek Xiaomi aşamalı kabul, gerçek arşive hiçbir yazı yok | RELEASE BLOCKED |

## Model seçiminin geçme kuralı

A/B/C burada **benchmark kolu**dur, kullanıcının seçtiği ürün alternatifi değildir. Hedef Türkçe sorgular üzerinde kalite farkı + kullanıcıya maliyet/geri dönüş bilgisi; model ağırlıkları/haklar/çevrimdışı çalışma ve RAM/termal kontrol P0. Başarılı adaylar varsa en az kaynak tüketen kabul edilebilir yolu seç; yakın sonuçlarda basit çözümü tercih et. Belirsiz durum M0 raporuna yazılır, ‘kanitlandi’ olarak sunulmaz. Nihai teknoloji kararı ayrı ADR ile kayıt edilir ve kullanıcı gereksinimlerini değiştiremez.

### v2.9.1 denetim açıklaması

İlk Codex promptu [tarihsel kurulum arşivinde](archive/setup/CODEX_DEV00_FIRST_PROMPT.txt) korunur. Yalnız `docs/AGENT_WORKLOG.md` ve `docs/AGENT_HANDOFF.md` yazılabilir. Windows araç envanteri salt-okunur; uygulama kodu, Git depo init, paket/SDK kurulumu, build, emülatör veya telefon işleri yoktur. `docs/PACKAGE_MANIFEST_v2_9_1.md` ZIP tesliminin **değişmez ilk anlık görüntüsünün hash listesidir**. DEV-00'da izinli worklog/handoff güncellendiğinde başlangıç hash'lerinin artık eşleşmemesi normaldir; ilk doğrulamayı değişiklikten önce yap, yeni değişiklikleri ayrı Git geçmişi veya bir sonraki sürüm manifestinde raporla. Başlangıç manifestini keyfî biçimde yeniden yazma.

## v2.9.3 DEV-00 tarihsel terminoloji düzeltmesi
Bu belgede eski `DEV-00` ifadesi Git init, CI, build veya uygulama iskeleti anlamında kullanılmışsa **hükümsüzdür**. Güncel `DEV-00`: yalnız okuma ve izinli handoff/worklog; `DEV-00B`: ayrı insan onayıyla ortam/depo; `DEV-01`: kod/derleme. `CODEX_DEV00_FIRST_PROMPT.txt` izinleri üstündür.
