# Makay Browser — Yol Haritası

GitHub: https://github.com/makaydestek/makay-browser  
Release: https://github.com/makaydestek/makay-browser/releases/tag/v1.0.90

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

## 1.0.88 sürüm kaydı

- [x] Assetler: `MakayBrowser_v1.0.88.apk` + `.sha256` + `-mapping.txt` (Cleaner formatı)
- [x] SHA-256 doğrulandı (eşleşiyor)
- [x] `VERSION.txt` = 1.0.88
- [x] Güncelleme API: `makaydestek/makay-browser`

> Doğrulama notu: 1.0.88 artefaktları `APK/` içinde tutulmuyor (yalnızca 1.0.90 var) ve GitHub'da 1.0.88 release etiketi görünmüyor; bu kayıt `c59e298` ve `2866fa0` commit'leri ile sürüm geçmişine dayanır. Güncel sürüm 1.0.90.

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

## 1.0.88 sürüm kontrol listesi (tamamlandı)

- [x] `VERSION.txt` sürümü artırıldı ve release keystore `local.properties` içinde tanımlı (`2866fa0` = 1.0.88; `RELEASE_STORE_FILE=keystore/makay-browser-release.jks`)
- [x] `gradlew.bat testDebugUnitTest` tüm testler geçti (release kaydında)
- [x] `gradlew.bat assembleRelease` başarılı; `APK/` klasöründe `.apk`, `.sha256` ve `-mapping.txt` var (release kaydında; bugün `APK/` içinde yalnızca 1.0.90 var)
- [x] SHA-256 dosyası APK ile eşleşiyor (release kaydında)
- [x] Cihazda hızlı kontrol: açılış, arama, geçmiş temizleme, panel alt boşluğu, gizli mod, güncelleme denetimi (release kaydında)
- [x] `PRIVACY.md` ve uygulama içi gizlilik özeti bu sürümdeki izin ve veri davranışıyla uyumlu (release kaydında)
- [x] GitHub Release notunda yalnızca sürüm ve kısa değişiklik özeti var; kişisel veri yok (release kaydında)

## Bulut senkron / OAuth için güvenlik ön koşulları

- OAuth akışı sistem tarayıcısı + PKCE ile yürütülmeli; istemci sırrı APK içine gömülmemeli.
- Erişim ve yenileme jetonları Android Keystore ile şifrelenip EncryptedSharedPreferences içinde tutulmalı, yedekleme dışında kalmalı.
- Sunucu adresi sabit ve HTTPS olmalı; yönlendirme alan adları beyaz listede olmalı.
- Senkron yükü yalnız kullanıcı başlatınca gönderilmeli; şifre kasası ve VPN yapılandırması senkrondan hariç tutulmalı.
- Silme ve çıkış işlemleri yerel veriyi ve jetonları temizlemeli; gizlilik metni güncellenmeli.
- Yayın öncesi bağımsız güvenlik incelemesi ve test hesabıyla uçtan uca deneme yapılmalı.

## Karşılaştırma sonrası uygulanabilir geliştirmeler

- WebView renderer kapanırsa etkilenen sekme temizlenip yenilenir; kullanıcıya bildirim gösterilir.
- Sekme panelinde arama, alan adına göre gruplama/sıralama ve son kapatılan sekmeyi geri açma bulunur.
- Gizlilik panosunda son engellenen alan adları görünür; açık site için reklam engelleme istisnası kalıcı kaydedilir.
- Yerel asistan, metin içindeki bilgilendirici cümleleri seçerek özetler, kısa/orta/detaylı özet sunar ve seçilen metni ilişkili sayfa bağlamıyla açıklar. İçerik sunucuya gönderilmez.
- Ana sayfa yükleme hataları için yeniden deneme ve harici tarayıcı seçenekleri eklendi; ayarlarda WebView sürümü ve güncelleme sayfası gösterilir.
- Hesap ekranı gerçek bulut oturumu olmadığını açıkça belirtir; yer imleri ve Hızlı Erişim bağlantıları JSON dosyasına aktarılıp içe alınabilir.
- Eklentiler ekranı, Makay WebView'e dışarıdan tarayıcı eklentisi yüklenemediğini açıklar ve AdGuard / Firefox uBlock Origin seçeneklerine yönlendirir.
- AdGuard Android'in yerel VPN kullanması nedeniyle WireGuard ile eşzamanlı çalışamayacağı kullanıcıya bildirilir. uBlock Origin Lite, Makay'a eklenmiş bir eklenti olarak sunulmaz.
