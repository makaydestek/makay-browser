# Makay Browser — Gizlilik Politikası / Veri Beyanı

**Uygulama:** Makay Browser (`com.makay.browser`)  
**Geliştirici:** Murat AKAY / Makay Destek  
**Son güncelleme:** 2026-11-12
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

- **İnternet:** web tarama, güncelleme, filtre listesi  
- **Kamera:** QR ve site kamera isteği  
- **Mikrofon / konum:** yalnızca site talep ederse  
- **VPN:** WireGuard tüneli (kullanıcı yapılandırması)  
- **Bildirim:** indirme / güncelleme  

## Güvenlik önlemleri

- R8 / ProGuard ile release küçültme ve ofuskasyon  
- Güncelleme APK: SHA-256 + paket adı + imza doğrulama  
- HTTPS varsayılan; SSL hatalarında bağlantı iptal  
- Korumalı tarama (zararlı host kalıpları)  
- Reklam engelleme, yerleşik kuralları ve reklam engelleme açıkken otomatik güncellenen EasyList ile AdGuard Türkçe listelerini kullanır. Liste indirmelerine gezilen sayfanın adresi eklenmez.
- Akıllı izleme engelleme ayrı ayarlanır. Dengeli ve Sıkı modlar bilinen izleyicileri ve takip parametrelerini filtreler. Sıkı mod ayrıca üçüncü taraf çerezlerini ve HTTPS sayfalarındaki HTTP kaynaklarını sınırlar.
- Gizli mod: geçmiş diske yazılmaz; isteğe bağlı PIN / biyometrik  

## Üçüncü taraf

- GitHub Releases (güncelleme indir)  
- Kullanıcının seçtiği arama motoru / ziyaret edilen siteler kendi gizlilik politikalarına tabidir  
- WireGuard resmi uygulaması (isteğe bağlı tünel aktarımı)

## İletişim

GitHub: https://github.com/makaydestek/makay-browser  

Bu metin uygulama içinde **Ayarlar → Gizlilik politikası** bölümünde de gösterilir.
