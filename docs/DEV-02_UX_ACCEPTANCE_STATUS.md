# DEV-02 UX kabul durumu

**Görev:** DEV-02 — Galeri merkezli navigasyon ve ekran entegrasyonu

**Durum:** Kodlanmış; otomatik kapılar geçti ve temel DEV-02 akışı kullanıcı tarafından doğrulandı. PR [#7](https://github.com/KurdoJotaro/picadoosh/pull/7) `main` hedefiyle açıktır. Ayarlar geri dönüşü, process recreation ve API 35 instrumentation yürütmesi açık olduğundan görev `CLOSED` değildir. Bu kayıt DEV-03/DEV-04 işlevlerini tamamlanmış saymaz.

**Karar sınırı:** UX-NAV-01=A korunur. Dört alt hedef, kanonik belgedeki DRAFT Material3 prototipidir; nihai görsel/tab kararı değildir.

## 40 kabul vakasının sınıflandırması

| ID | Durum | DEV-02 değerlendirmesi / kanıt sınırı |
|---|---|---|
| UX-01 | IMPLEMENTED+PASS | İzin olmadan MediaStore sorgusu yok; gerekçe, ret durumu ve yeniden izin eylemi mevcut. Birim regresyonu var; güncel cihaz kabulü kullanıcıya aittir. |
| UX-02 | IMPLEMENTED+PASS | Galeri modeli beklemeden açılır; foto/video grid, filtre ve sıralama kullanıcı tarafından doğrulandı. |
| UX-03 | IMPLEMENTED+PASS | AI işi yalnız açık kullanıcı eylemiyle başlar; cold-start otomatik tarama yapmaz. |
| UX-04 | ROUTE/CONTRACT ONLY | Duraklat/devam ve checkpoint sözleşmesi vardır; kill/restart kayıp-tekrar yazma kabulü bu görevde yürütülmedi. |
| UX-05 | ROUTE/CONTRACT ONLY | Model eksikliği açık ve otomatik indirme yoktur; indirme/USB içe aktarma UI'si bu görevde geliştirilmedi. |
| UX-06 | DEFERRED | Kişisel kategori öğretme DEV-03 kapsamıdır. |
| UX-07 | DEFERRED | Benzer medya gruplama DEV-03 kapsamıdır. |
| UX-08 | BLOCKED | Kişi/yüz küme altyapısı M0-05'in açık model/lisans kapısına bağlıdır. |
| UX-09 | IMPLEMENTED+PASS | Türkçe yerel arama sonuç üretip medya açıyor (`USER-VERIFIED`). “Bina” sorgusunun alakasız manzara sonucu üretmesi `AI SEARCH RELEVANCE OPEN`; navigasyon hatası değildir ve gerçek arşiv kalitesi açık kapıdır. |
| UX-10 | DEFERRED | AI öneri inceleme grid'i DEV-03 kapsamıdır. |
| UX-11 | IMPLEMENTED+PASS | M0-02 sentetik taşıma; ayrı uygulama onayı, sistem onayı ve journal kapılarıyla doğrulandı. DEV-02 navigasyonu mutasyon başlatmaz. |
| UX-12 | IMPLEMENTED+PASS | ST-01 hedef politikası ve yalnız sentetik fiziksel deney korunur; normal Galeri'de taşıma aracı yoktur. |
| UX-13 | IMPLEMENTED+PASS | M0-02 deterministik ret/çakışma/hata testleri no-delete/no-copy fallback sınırını doğrular. |
| UX-14 | NOT RUN | UNKNOWN/no-retry sözleşmesi ve testleri vardır; gerçek process-kill/reboot kabulü yürütülmedi. |
| UX-15 | IMPLEMENTED+PASS | M0-02 sentetik undo yeni onay, yeni işlem ve çakışma güvenliğiyle doğrulandı. |
| UX-16 | NOT RUN | Şifreli snapshot çekirdeği mevcuttur; gerçek uninstall/reinstall + SAF parola kurtarma kabulü yürütülmedi. |
| UX-17 | ROUTE/CONTRACT ONLY | Metadata retention çekirdeği/testleri vardır; son kullanıcı yedek ekranı DEV-04 kapsamıdır. |
| UX-18 | DEFERRED | Tanılama/incele-sonra-raporla UI'si DEV-04 kapsamıdır. |
| UX-19 | DEFERRED | Widget'lar DEV-04 kapsamıdır. |
| UX-20 | DEFERRED | AI tarama kapsamı klasör yönetimi DEV-03 kapsamıdır. |
| UX-21 | IMPLEMENTED+PASS | Cold-start doğrudan Galeri olarak kullanıcı tarafından doğrulandı; model işi otomatik başlatılmaz. |
| UX-22 | IMPLEMENTED+PASS | Kısmi/iptal izin açık gösterilir; katalog ve AI sonuçları geçersizleşir, yeniden tarama kullanıcı eylemidir. |
| UX-23 | IMPLEMENTED+PASS | Pixel 8/API35'te daha önce sorunlu `foto_17.jpg` ve `foto_17(1).jpg` tam ekran açıldı (`USER-VERIFIED`); exact medya kimliği ve görüntüleyici regresyonları korunur. |
| UX-24 | NOT RUN | Lazy grid ve rota başına küçük saveable state vardır; gerçek büyük arşiv paging, process restart scroll anchor ve performans kabulü yürütülmedi. 500 öğelik pencere tam arşiv diye sunulmaz. |
| UX-25 | IMPLEMENTED+PASS | Galeri/Akıllı/Kategoriler/Kişiler hedeflerinin açılması kullanıcı tarafından doğrulandı; model yokluğu sonuç iddiası üretmez. |
| UX-26 | IMPLEMENTED+PASS | Arama yalnız güncel katalog kimliklerini çözer; sonuç seçimi mevcut salt-okunur görüntüleyiciyi açar, taşıma başlatmaz. |
| UX-27 | IMPLEMENTED+PASS | AI indeksleme açık düğmeyle başlar; açılış ve rota değişimi otomatik iş başlatmaz. |
| UX-28 | IMPLEMENTED+PASS | Model/izin/progress/pause/failure durumları ayrı Türkçe durumlarla gösterilir. Cihaz termal duraklatma doğrulaması bu kapsamda değildir. |
| UX-29 | DEFERRED | Öneri seçim ve TalkBack alternatif eylemleri DEV-03 kapsamıdır. |
| UX-30 | ROUTE/CONTRACT ONLY | M0-02 ikinci onay/journal/OS izin kapıları hazırdır; DEV-03 öneri ekranından üretim bağlantısı yapılmadı. |
| UX-31 | DEFERRED | Benzer/tam kopya ayrımı DEV-03 kapsamıdır; UI sahte grup göstermez. |
| UX-32 | ROUTE/CONTRACT ONLY | Kategoriler rotasının açıldığı ve sahte sonuç üretmediği kullanıcı tarafından doğrulandı; kalıcı kullanıcı etiketleri DEV-03 kapsamıdır. |
| UX-33 | DEFERRED | Kategori örneği/metadata akışı DEV-03 kapsamıdır. |
| UX-34 | DEFERRED | Kategori geri bildirim kalıcılığı DEV-03 kapsamıdır. |
| UX-35 | BLOCKED | Kişiler rotasının açıldığı ve sahte sonuç üretmediği kullanıcı tarafından doğrulandı; gerçek yüz kümesi M0-05 model/lisans kararı olmadan açılamaz. |
| UX-36 | BLOCKED | Kişi bölme/birleştirme M0-05 ve DEV-03 bağımlılıkları nedeniyle uygulanmadı. |
| UX-37 | ROUTE/CONTRACT ONLY | M0-02 güvenli taşıma çekirdeği mevcuttur; normal/release navigasyonda üretim `Silinecekler` ekranı DEV-04'e ertelidir. |
| UX-38 | ROUTE/CONTRACT ONLY | COMMITTED/FAILED/UNKNOWN journal çekirdeği ve no-retry testleri vardır; son kullanıcı geçmiş ekranı DEV-04 kapsamıdır. |
| UX-39 | ROUTE/CONTRACT ONLY | Ayarlar ikincil/global rotası eklenmiştir; Ayarlar geri dönüşü kullanıcı tarafından yürütülmedi (`NOT RUN`). Model/kapsam/yedek/tanı/widget alt ekranları açıkça ertelenmiştir. |
| UX-40 | ROUTE/CONTRACT ONLY | Küçük navigasyon state'i saveable olarak tutulur ve stale medya seçimi reddedilir; gerçek process recreation/death ve proposal DB devamı `NOT RUN`/DEV-03'tür. |

## Açık kabul kapıları

- `PASS (USER-VERIFIED)`: cold-start Galeri; Galeri/Akıllı/Kategoriler/Kişiler hedefleri; sahte kategori/kişi sonucu olmaması; Türkçe AI aramanın sonuç üretmesi; `foto_17.jpg` ve `foto_17(1).jpg` tam ekran açılışı.
- Ayarlar geri dönüşü ve process recreation kullanıcı tarafından yürütülmedi (`NOT RUN`).
- API 35 rota instrumentation yürütmesi cihaz bağlıysa çalıştırılır; bağlı cihaz yoksa `NOT RUN`.
- Büyük arşiv paging/scroll restore, gerçek process-death, gerçek uninstall/reinstall + SAF, Xiaomi 14T ve erişilebilirlik cihaz kabulü bu görevde tamamlanmış sayılmaz.
- `AI SEARCH RELEVANCE OPEN`: “Bina” sorgusunun alakasız manzara sonucu üretmesi ayrı kalite sorunudur; DEV-02 navigasyon kabulünü bozmaz ve bu görevde model/arama algoritması değiştirilmez.
- 500 öğelik bounded katalog penceresi gerçek paging değildir; büyük arşiv kapsamı/performance açık kalır.
- `AI-LANG-01`, gerçek arşiv arama kalitesi, M0-05 model/lisans ve dağıtım kapıları açık kalır.
