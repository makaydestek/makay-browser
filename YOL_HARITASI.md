# Makay Browser — Yol Haritası

GitHub: https://github.com/makaydestek/makay-browser  
Release: https://github.com/makaydestek/makay-browser/releases/tag/1.0.1

## Karar özeti (2026-10-31)

| Konu | Karar |
|------|--------|
| VPN | **WireGuard** (Android standardı). GoodbyeDPI yalnızca Windows — eklenmez |
| Chromium | Gerek yok (WebView yeterli) |
| EasyList uzak | Gerek yok — liste APK güncellemesi ile (diğer Makay uygulamaları gibi) |
| Video PiP | HTML5 URL → ExoPlayer + PiP ✓ |
| Bulut / OAuth | Beklemede |
| Keystore | Cleaner ile aynı mekanizma (`keystore/` + `local.properties`) ✓ |
| Cihaz testi | Uygulama olgunlaşınca |

## Release 1.0.1 kontrolü

- [x] Assetler: `MakayBrowser_v1.0.1.apk` + `.sha256` + `-mapping.txt` (Cleaner formatı)
- [x] SHA-256 doğrulandı (eşleşiyor)
- [x] `VERSION.txt` = 1.0.1
- [x] Güncelleme API: `makaydestek/makay-browser`

## Bu sprintte eklenenler

- [x] WireGuard .conf kaydı + resmi uygulama ile bağlanma
- [x] Video PiP (ExoPlayer)
- [x] Yerel şifre yöneticisi (Keystore, senkron yok)
- [x] ProGuard/R8 sertleştirme
- [x] Gizlilik politikası (`PRIVACY.md` + uygulama içi)
- [x] Release keystore (`makay-browser-release.jks`)

## Sonraki (isteğe bağlı)

- Gömülü WireGuard go-tunnel (NDK)
- Menü sürükle-sırala UI
- Bulut senkron / AI (OAuth sonrası)

## Karşılaştırma sonrası uygulanabilir geliştirmeler

- WebView renderer kapanırsa etkilenen sekme temizlenip yenilenir; kullanıcıya bildirim gösterilir.
- Sekme panelinde arama, alan adına göre gruplama/sıralama ve son kapatılan sekmeyi geri açma bulunur.
- Gizlilik panosunda son engellenen alan adları görünür; açık site için reklam engelleme istisnası kalıcı kaydedilir.
- Yerel asistan, metin içindeki bilgilendirici cümleleri seçerek özetler, kısa/orta/detaylı özet sunar ve seçilen metni ilişkili sayfa bağlamıyla açıklar. İçerik sunucuya gönderilmez.
- Ana sayfa yükleme hataları için yeniden deneme ve harici tarayıcı seçenekleri eklendi; ayarlarda WebView sürümü ve güncelleme sayfası gösterilir.
- Hesap ekranı gerçek bulut oturumu olmadığını açıkça belirtir; yer imleri ve Hızlı Erişim bağlantıları JSON dosyasına aktarılıp içe alınabilir.
- Eklentiler ekranı, Makay WebView'e dışarıdan tarayıcı eklentisi yüklenemediğini açıklar ve AdGuard / Firefox uBlock Origin seçeneklerine yönlendirir.
- AdGuard Android'in yerel VPN kullanması nedeniyle WireGuard ile eşzamanlı çalışamayacağı kullanıcıya bildirilir. uBlock Origin Lite, Makay'a eklenmiş bir eklenti olarak sunulmaz.
