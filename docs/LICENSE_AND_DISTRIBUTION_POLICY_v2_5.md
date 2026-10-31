# Yerel Akıllı Galeri — Lisans, Dağıtım ve Bağımlılık Kabul Politikası v2.5

**Tarih:** 31 Ekim 2026  
**Karar:** DIST-01=A, **ONAYLI** — başlangıçta yalnız kişisel kullanım  
**Durum:** Mimari/planlama belgesi; hukuki görüş veya gerçek uygulama testi değildir.  
**Sahip:** `worker_id=planning-licensing-worker` · commit `none`

## 1. Amaç

Proje şimdilik yalnız kullanıcı Xiaomi 14T cihazında çalışsın. Kod için Git kullanılacak, fakat **otomatik olarak halka yayınlanmayacak**. İlk deponun private kurulması bir **geçici güvenlik varsayımıdır**; kullanıcı açıkça özel repo tercihinde bulunmuş sayılmaz. Yayımlanma ihtimali göz önünde bulundurularak dış bileşenler kaynağıyla birlikte kayıt altında tutulur. Bugün kendi uygulama koduna MIT, GPL, Apache lisansı atamayız; durum `UNDECIDED`.

## 2. Prensipler

- **Özel GPL kullanımında** GPL'li uygulamayı değiştirmek tek başına halka kaynak açmayı zorunlu kılmaz; dağıtımda farklı şartlar doğabilir. GNU GPL FAQ: https://www.gnu.org/licenses/gpl-faq.en.html
- **AGPL'nin ağ etkileşimi hükmü** özellikle modifiye AGPL yazılımının ağ üzerinden kullanılması durumunda ayrıca incelenir. Offline Android uygulaması bir ağ servisi gibi varsayılamaz; ayrıntılı kullanım şekli belirleyicidir.
- **Apache-2.0** kodunda lisans/NOTICE/atıf gereksinimleri kontrol edilir: https://www.apache.org/foundation/license-faq
- **No license ≠ open source.** Kaynak görünür fakat yeniden kullanım izni yok olabilir: https://choosealicense.com/no-license/
- **Code != weights != tokenizer != dataset != bundled assets.** Bunların lisansları birbirine aktarılmaz.
- **Model ağırlıklarının bireysel kullanım hakkı** dahi kısıtlanmış olabilir; "research-only" etiketi, her kişisel projeyi otomatik kapsamaz. Belirsizlikte `BLOCKED` ve yazılı inceleme.
- Kaynak kodu kopyalama veya bağımlılık ekleme kararı `AGENTS.md` + ADR + kaynak kaydı gerektirir. Sırf çalışıyor diye izin verilmez.
- Belge/CI/Git geçmişine kullanıcı fotoğrafları, yüz vektörleri, kurtarma parolası, token, özel klasör yolu sokulmaz.

## 3. Kabul algoritması (yalnız planlama prosedürü)

**A. Kimlik:** tam URL, eser türü, exact release/commit, hash, upstream sahibi, maintainer ve lisansın hangi dosyayı kapsadığı.  
**B. Hukuk:** lisans metni, SPDX ifadesi veya özel şartlar; üçüncü taraf README'nin tek satırlık lisans ibaresi yeterli olmayabilir; model kartı ve ağırlık dosyaları dahil.  
**C. Teknik:** Android ABI/minSdk, offline çalışabilme, RAM/disk, veriyi dışarı gönderme ve bağımlılık ağ trafiği.  
**D. Güvenlik:** imza/checksum kaynağı, güncel CVE/issue, transitive graph, indirilen arşiv güvenliği ve veri erişimi.  
**E. Karar:** `ALLOWED`, `REVIEW_PENDING`, `BLOCKED`. İzin yoksa hiçbir bileşen şablon APK'ya dahil edilmez.  
**F. Yayın kontrolü:** DIST-01 kalkmadan/REL-01 insan onayı olmadan APK/Git repo/model ağırlığı kamuya verilmez.

## 4. Sınıf kuralları

| Sınıf | Varsayılan karar | Not |
|---|---|---|
| Resmî AndroidX/Jetpack + kimliği doğrulanmış Maven paketi | REVIEW_PENDING | Lisans/derleme/sürüm doğrulandıktan sonra ALLOWED |
| MIT / BSD / Apache açık lisanslı kütüphane | REVIEW_PENDING | NOTICE, transitive, security; otomatik ALLOWED değil |
| GPL / AGPL uygulama kaynağı | REFERENCE_ONLY | Kod kopyası için ayrı analiz + ADR gerekir; kişisel kullanım genel izni kabul testi yerine geçmez |
| Apache/MIT lisanslı model ağırlığı | REVIEW_PENDING | Model kartı, tam dosya/revizyon, tokenizer, lisans ve mobil performans doğrula |
| NC / research-only ağırlık | BLOCKED_BY_DEFAULT | Yalnız ayrıca açık kullanım izni/tutarlı hukuki inceleme ile deney alanında değerlendirilebilir; dağıtım kataloğuna otomatik girmez |
| Lisans yok / belirsiz / sahibi bilinmeyen model | BLOCKED | İzin gelmeden kod/model yok |
| Google Play Services'e bağlı yalnız çevrimiçi runtime | NOT_DEFAULT | Offline hedefiyle uyum ve lisans kontrolü gerekir |

## 5. Sabitlenmiş kaynak / bağımlılık kontrolü

- Gradle Wrapper + version catalog + tam sürüm; dinamik `+` ve hareketli `SNAPSHOT` üretim gereksinimine aykırı.
- Geliştirme sırasında `gradle/verification-metadata.xml` ve dependency locking uygulanacak. **Bu dosyalar henüz oluşturulmadı.**
- Gradle doğrulamasında SHA-256 dosyanın değişmediğini doğrular; kaynağın güvenilirliği için ayrıca upstream imza, anahtar ve güvenilir kanal gerekli olabilir.
- `docs/DEPENDENCY_REGISTER.tsv` her adayı içerir. Başlangıçtaki `REVIEW_PENDING` örnekleri **onaylı kütüphane seçimi değildir**.
- Model katalog manifesti: `model-id`, `revision`, `weight-hash`, `tokenizer-id`, `license`, `source`, `runtime-abi`, `embedding-space-id`, `review-status`, `redistribution-allowed?`.
- Private repo, private CI ve yerel notlar bile gizli gerçek medya/anahtar için depo değildir.

## 6. REL-01 yayın açılış kapısı (şimdilik beklemede)

Yeni insan kararı olmadan public Git, başkasına APK/Model, F-Droid/Play yayını yok. İleride açılacak yayın şartları: (1) uygulamanın özgün lisansı, (2) otomatik NOTICE/telif içeriği, (3) model yeniden dağıtım ve data rights, (4) transitive/SBOM, (5) secret scan, (6) Android izin ve privacy disclosure, (7) kullanıcı açık onayı. APK yalnız kendi cihazına kurulursa bu kapı dağıtım süreci olarak zorunlu değil, ama güvenlik ve bileşen kullanım izni kapıları geçerlidir.

## 7. Kaynaklar

- https://www.gnu.org/licenses/gpl-faq.en.html
- https://choosealicense.com/no-license/
- https://spdx.dev/learn/handling-license-info/
- https://www.apache.org/foundation/license-faq
- https://docs.gradle.org/current/userguide/dependency_verification.html
- https://docs.gradle.org/current/userguide/dependency_locking.html
- https://docs.github.com/en/repositories/managing-your-repositorys-settings-and-features/managing-repository-settings/setting-repository-visibility

**Ölçüm ve kanıt sınırı:** Sürüm/commit bazında her dış bileşen için hak doğrulaması henüz yapılmamıştır. Android derleme, APK incelemesi, CI, Git yayını yoktur.
