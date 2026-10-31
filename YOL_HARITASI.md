# Makay Browser — Yol Haritası (uygulama durumu)

Referans: [Samsung Browser](https://play.google.com/store/apps/details?id=com.sec.android.app.sbrowser&hl=tr)
GitHub: [makaydestek/makay-browser](https://github.com/makaydestek/makay-browser)

## Ekosistem uyumu

- [x] Kotlin + Compose + AGP 8.7 / Gradle 8.9
- [x] VERSION.txt + APK-Hazirla + GitHub güncelleme
- [x] Makay logo / splash / Hakkında (Murat AKAY)

## Kritik tamamlanan (öncelik sprinti)

- [x] WebView: dosya seçici, kamera/mikrofon, konum, SSL iptal, çoklu pencere
- [x] Varsayılan tarayıcı (RoleManager + APP_BROWSER)
- [x] Çerez / önbellek / geçmiş / indirme kaydı temizleme
- [x] İndirme yöneticisi: başlat / durum / iptal / aç
- [x] Sekme kalıcılığı (SessionStore; gizli mod diske yazılmaz)
- [x] Gizli mod PIN + biyometrik
- [x] Korumalı tarama (yerleşik zararlı host/kalıp)
- [x] Genişletilmiş reklam/izleyici host listesi
- [x] QR kamera tarama (CameraX + ML Kit)

## A–H özet

- [x] A Temel tarama
- [x] B Yer imleri / geçmiş / Quick Access
- [x] C Gizlilik (VPN hâlâ iskelet)
- [x] D Eklentiler / kişiselleştirme (menü sürükle UI sonraya)
- [x] E Medya / içerik (PiP jestleri sonraya)
- [x] F Sekme grupları + kalıcılık
- [x] G Yerel asistan (bulut AI sonraya)
- [x] H Hesap yedek + güncelleme (bulut sync sonraya)

## Kalan (sonraki sprint)

1. WireGuard gerçek VPN + kill-switch
2. Chromium / GeckoView motor seçeneği
3. EasyList uzaktan güncelleme
4. Menü sürükle-bırak UI
5. Video PiP / jest kontrolleri
6. Bulut senkron / AI API
7. İlk GitHub Release yayınlama (`APK-Hazirla.bat`)
