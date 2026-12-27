# Makay Browser — Gizlilik Politikası / Veri Beyanı

**Uygulama:** Makay Browser (`com.makay.browser`)  
**Geliştirici:** Murat AKAY / Makay Destek  
**Son güncelleme:** 2026-12-27
**Dağıtım:** Sideload / yerel (Google Play zorunlu değildir)

## Toplanan veriler

| Veri | Nerede | Paylaşım |
|------|--------|----------|
| Yer imleri, geçmiş, Quick Access | Cihaz (Room DB) | Hayır |
| İndirme kayıtları | Cihaz | Hayır |
| Şifreler (şifre yöneticisi) | Cihaz — Android Keystore ile şifreli | Hayır, senkron yok |
| WireGuard yapılandırması | Cihaz — EncryptedSharedPreferences | Hayır |
| Tema / ayarlar | Cihaz | Hayır |
| Yerel JSON yedeği | Kullanıcının seçtiği dosya konumu | Yalnız kullanıcı dışa/içe aktarımı başlatır |
| Güncelleme kontrolü | GitHub API (`makaydestek/makay-browser`) | Sürüm bilgisi |

## Paylaşılmayanlar

- Reklam kimliği satışı yok  
- Analitik SDK yok  
- Bulut hesap / OAuth şu an yok  
- Şifreler başka cihaza veya sunucuya gitmez  

## İzinler (amaç)

- **İnternet:** web tarama, güncelleme denetimi, filtre listesi indirme  
- **Kamera:** QR tarama ve site kamera isteği  
- **Mikrofon / konum:** yalnızca site talep eder ve kullanıcı onay verirse  
- **VPN:** yalnızca kullanıcı WireGuard bağlantısını başlatırsa  
- **Bildirim:** yeni sürüm, tamamlanan indirme ve açık VPN bildirimi. İzin verilmezse uygulama içi uyarılar çalışmaya devam eder.  
- **Depolama (yalnız Android 9 ve altı):** indirilen dosya ve yer imi dışa aktarımı. Android 10+ sürümlerde istenmez.  
- **Biyometrik:** yalnızca gizli mod kilidi için  
- **Bilinmeyen uygulama kurulumu:** yalnızca doğrulanmış güncelleme APK’sı için  
- Uygulama, kullanılmayan medya ve depolama okuma izinleri istemez. İzinlerin nedeni uygulama içinde **Ayarlar → İzinler ve bildirimler** bölümünde açıklanır.

## Güvenlik önlemleri

- R8 / ProGuard ile release küçültme ve ofuskasyon  
- Güncelleme APK: SHA-256 + paket adı + imza doğrulama  
- HTTPS varsayılan; SSL hatalarında bağlantı iptal  
- Korumalı tarama (zararlı host kalıpları)  
- Reklam engelleme, yerleşik kuralları ve reklam engelleme açıkken otomatik güncellenen EasyList ile AdGuard Türkçe listelerini kullanır. Liste indirmelerine gezilen sayfanın adresi eklenmez.
- Akıllı izleme engelleme ayrı ayarlanır. Dengeli ve Sıkı modlar bilinen izleyicileri ve takip parametrelerini filtreler. Sıkı mod ayrıca üçüncü taraf çerezlerini ve HTTPS sayfalarındaki HTTP kaynaklarını sınırlar.
- Gizli mod: geçmiş ve indirme kaydı diske yazılmaz; çıkışta gizli oturumun çerezleri ve site verileri silinir, normal oturum girişleri geri yüklenir. Gizli modda indirilen dosyalar cihazın İndirilenler klasörüne kaydedilir. İsteğe bağlı PIN / biyometrik kilidi vardır.  
- Şifre yöneticisi ekranı ekran görüntüsüne ve uygulama önizlemesine kapatılır.  
- WebView otomatik doldurma kayıtları tutulmaz; Geçmiş → Temizle mevcut form önerilerini de siler.  
- Bulut yedekleme; geçmiş, yer imleri veritabanı, şifreler, VPN yapılandırması ve yerel yer imi yedeği dosyasını kapsamaz.  

## Üçüncü taraf

- GitHub Releases (güncelleme indir)  
- Kullanıcının seçtiği arama motoru / ziyaret edilen siteler kendi gizlilik politikalarına tabidir  
- WireGuard resmi uygulaması (isteğe bağlı tünel aktarımı)

## İletişim

GitHub: https://github.com/makaydestek/makay-browser  

Bu metin uygulama içinde **Ayarlar → Gizlilik politikası** bölümünde de gösterilir.
