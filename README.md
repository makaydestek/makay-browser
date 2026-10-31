# Makay Browser

Makay ekosistemine uyumlu Android tarayıcı (Samsung Browser kullanım modeli referans).

**GitHub:** [https://github.com/makaydestek/makay-browser](https://github.com/makaydestek/makay-browser)  
**Releases (uygulama güncelleme kaynağı):** [https://github.com/makaydestek/makay-browser/releases](https://github.com/makaydestek/makay-browser/releases)

## Ortak Makay yapısı

| Bileşen | Açıklama |
|---------|----------|
| `VERSION.txt` | Tek sürüm kaynağı (`1.0.0` → versionCode) |
| `APK-Hazirla.bat` | Commit → sürüm artır → release APK → GitHub Release |
| `APK/` | Teslimat: `MakayBrowser_vX.Y.Z.apk` + `.sha256` + mapping |
| Tema | MakayPrimary `#3F8CFF` — Cleaner / Wallpaper ile aynı |
| Güncelleme | Açılış kontrolü + Ayarlar → «Güncelleme kontrol et» → GitHub Releases + SHA-256 |
| Paket | `com.makay.browser` |
| Repo | `makaydestek/makay-browser` |

## Özellik fazları (A–H)

- **A** Temel tarama (WebView, sekmeler, indirme, adres çubuğu)
- **B** Yer imleri, geçmiş, Quick Access
- **C** Gizli mod, reklam/izleyici engelleme, gizlilik panosu, VPN iskeleti
- **D** Eklentiler, tema, araç çubuğu konumu, arama motoru
- **E** Okuyucu, çeviri, video asistanı, sesli okuma, sayfada ara
- **F** Sekme grupları, kayıtlı sayfalar
- **G** Makay Asistan (yerel özet / soru-cevap)
- **H** Makay hesap yedek, uygulama içi güncelleme, TV launcher category

## Derleme

```bat
gradlew.bat assembleDebug
gradlew.bat assembleRelease
```

Yayın: `APK-Hazirla.bat` (git + gh gerekir).

## İmza

`local.properties.example` dosyasını `local.properties` olarak kopyalayın; release keystore yollarını doldurun. Yoksa release debug anahtarıyla imzalanır (diğer Makay uygulamalarıyla aynı davranış).
