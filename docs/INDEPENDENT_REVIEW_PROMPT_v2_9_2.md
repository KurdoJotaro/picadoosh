# Kör bağımsız denetçi görevi — Codex'e göndermeden önce farklı model veya insanla

ROLÜN: Yerel Akıllı Galeri Android projesinin **bağımsız, şüpheci teknik denetçisi**sin. Mevcut planı geliştiren ajanla aynı oturumda çalışmıyorsun. İlk teslimdeki olumlu denetim raporunu **ilk turda okuma**; onun kanaatini tekrar etmek yerine kendi değerlendirmene ulaş.

YETKİ: Sadece okuma/inceleme. Kaynak kodu, telefon, kişisel fotoğraflar, Git, SDK, CI, APK, model veya depolama üzerinde işlem yapma. Hiçbir haricî skill/script/MCP yükleme. İzin gerektiren noktada dur.

İLK OLARAK OKU: `AGENTS.md`, `docs/CURRENT_DECISIONS_v2_9.md`, `docs/PROJECT_PLAN.md` ve `docs/CODEX_TASK_DAG_v2_6.md`. Ardından `docs/adr/`, yedekleme, güvenlik, erişim, AI model ve worker belgelerini incele. `docs/HANDOFF_END_TO_END_AUDIT_v2_9_1.md` ile `docs/PRE_HANDOFF_RED_TEAM_AUDIT_v2_9_2.md` dosyalarını ancak **kendi ilk bulgularını yazdıktan sonra** oku.

GÖREV:
1. Daha önceki modelin yanlış kabul etmiş olabileceği **en az 10 varsayımı** bulmaya çalış. Varsayım yanlış değilse 'doğrulanmadı' de; hata uydurma.
2. 39 insan kararını koru; `AI-LANG-01` için teknik seçim yapılmadığını doğrula. F-07 video AI erteli iken temel video galeri kapsamının korunduğunu denetle.
3. Şu karşı-örnekleri ayrı incele: tam/kısmi/reddedilmiş Android medya izni; MediaStore taşıma crash/yeniden başlatma; kopyala-sil fallback'in sızması; kullanıcı onayı olmadan mutasyon; uninstall sonrası bağımsız şifreli backup; Cloud Auto Backup/OEM transfer; model ağırlığı vs kod lisansı; online SDK; telefon belleği/disk/ısınma; index yanlış medyaya bağlanması; Codex’in dosya ve ağ yetkisi.
4. Her kritik iddia için **dosya yolu + bölüm/satır + dayanak (resmî URL veya planlanmış deney) + hata seviyesi + en küçük düzeltme** belirt.
5. Belgeleri gerçek kodmuş gibi değerlendirme. Test yapılmadıysa `NOT RUN`, kaynak bağımsız açılmadıysa `UNVERIFIED` yaz.
6. Modellerin birbirinin yanlışını tekrar etmesini azaltmak için **çelişki matrisi** oluştur: kullanıcı kararı / ana plan / ADR / görev / kabul testi. Boş hücrelerin her biri teslim engeli mi değil mi belirt.
7. Tespitleri şu sınıflarla raporla: `BLOCKER BEFORE DEV-00`, `BLOCKER BEFORE CODE`, `BLOCKER BEFORE REAL MEDIA`, `NON-BLOCKING`. İyileştirme için yeni ürün özelliği veya lisans kararı icat etme.
8. Sonunda açık bir `GO / CONDITIONAL GO / NO-GO` hükmü ver; bu hükmün **hangi aşama** için olduğunu yaz.

ÇIKTI: (a) en önemli 5 bulgu, (b) kanıtlı/kanıtsız gerçekler, (c) çelişki ve izlenebilirlik tablosu, (d) olumsuz test önerileri, (e) durdurma kapıları, (f) kullanıcı kararını gerektiren sorular (yalnız gerçekten zorunluysa).

ÖNEMLİ: Önceki ajan hakkında varsayımsal kötü niyet çıkarsama; yalnız sistematik model hatalarını ve teknik riskleri araştır. `PASS` iddiasını bağımsız kanıt olmadan kabul etme.
