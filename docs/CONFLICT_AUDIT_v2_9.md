# Plan Belgeleri Çelişki Denetimi — v2.9 (31.10.2026)

## Düzeltilen gerçek çelişki

**CL-01 / HIGH**: v2.8, kullanıcının `AI-LANG-01=A` dediğini ve 40 seçenek kararı olduğunu iddia ediyordu. Kullanıcı **belirsiz, araştırıp testlerle seçelim** dedi. `PROJECT_PLAN`, `AGENTS`, `README`, `HANDOFF`, `WORKLOG`, `ADR-0009`, benchmark belge ve planlama gate'leri bu nedenle düzeltilmiştir. **Doğru sayı 39 onaylı seçenek kararı; bir de AI-LANG-01 yöntem talimatı.** A/B/C harfleri benchmark kolları olmaya devam edebilir, onaylı ürün tercihi değillerdir.

## Tutarlı olduğu doğrulanan sözleşme sınırları

| ID | Bağlayıcı kural | İlk Codex işi için kontrol |
|---|---|---|
| CL-02 | `F-07` video keyframe/AI sınıflama ertelenmiş; video **envanter/görüntüleme/izinli taşıma** kapsamında | Video için AI thumbnail embedding otomatik açılmayacak |
| CL-03 | `F-01` bayt bazlı duplicate araması ertelenmiş; `F-02` görsel benzerlik ilk sürümde | pHash vb. birebir duplicate feature scope creep yapılmayacak |
| CL-04 | `T-01` copy-verify-delete fallback **yasak** | MediaStore başarısızsa orijinal kalsın, bilgi gösterilsin |
| CL-05 | `ST-01=C` iki fiziksel düzen karşılaştırılacak | En uygun görünen klasör bile otomatik varsayılan ilan edilmeyecek |
| CL-06 | `F-13` AI önerileri başlangıçta işaretli; seçili öğe **mutasyon izni değildir** | Ayrı onay + sistem izni + son doğrulama |
| CL-07 | `T-12` Keystore+recovery password hibrit | App uninstall sonrası yalnız kurtarma parolasıyla restore testi zorunlu |
| CL-08 | `D-06` çoklu motor adapter yapısı | İlk MVP'ye tüm runtime'lar yüklenmez; adaylar benchmarkta |
| CL-09 | `DIST-01=A` özel kullanım | Private repo güvenlik varsayımı; dağıtım/lisans kararı ertelendi |
| CL-10 | `UX-NAV-01=A` galeriyle açılış | Dört alt tab onayı **yok** |
| CL-11 | `AI-LANG-01` teknik rota açık | Türkçe zorunlu model lisans filtresi değil; Türkçe arama kalitesi değerlendirilir |
| CL-12 | F-05 yüz gruplama ilk sürüm | Uygun weights/izin yoksa **release BLOCKED**, sessizce kapsamdan çıkarma yok |
| CL-13 | Gerçek özel arşiv, embedding, anahtar, parola CI/Git/log'a gitmez | Sentetik fixtures, data extraction/OEM testi, kontrollü ağ izinleri |
| CL-14 | AGP9 Kotlin ve Gradle eşleşmesi test edilmeden sürüm kilidi yok | Gerçek smoke build; AGP/Kotlin plugin çakışması denetimi |

## Planlama vs. saha kanıtı

- Ürün kararları kullanıcı tarafından belirlenmiş olsa bile `MODEL-01`, `FACE-01`, `M0-MOVE`, `M0-BACKUP`, `M0-PRIVACY`, `TOOLCHAIN` testleri henüz geçmedi.
- Bu testleri burada uydurmak yerine **Codex/M0 kabul kapısı** olarak bıraktık.
- Uygulamanın özellik koduna başlamadan `G0/G1` ve güvenlik iskeleti şarttır.
- Derin araştırma aracının geçmiş tam raporu bu belgeler hazırlanırken erişilebilir değil; araştırma notları doğrudan kaynak kanıtından daha yüksek kesinlik sayılmaz.

## Haricî kanıtlar (31.10.2026, kaynaklarla; uygulama testi değil)

1. Android AGP sürüm tablosu: Android Studio Rabbit 2 AGP 7.1–9.5, AGP 9.3 minimum Gradle 9.5.0: https://developer.android.com/build/releases/about-agp
2. AGP 9.0 ve sonrası built-in Kotlin: https://developer.android.com/build/migrate-to-built-in-kotlin
3. Android 15 foreground service `dataSync/mediaProcessing` toplam altı saat / 24 saat (belirtilen koşullarda): https://developer.android.com/develop/background-work/services/fgs/timeout
4. WorkManager foreground job / Android 16 kota uyarısı: https://developer.android.com/develop/background-work/background-tasks/persistent/how-to/long-running
5. Android Auto Backup `allowBackup=false` OEM cihazdan-cihaza aktarıma yeterli olmayabilir: https://developer.android.com/identity/data/autobackup

**Status:** Doküman statik kontrol ve ZIP doğrulaması `PASS`; hiçbir Android/cihaz/model testi yapılmadı (`NOT RUN`).
