# Makay Browser - R8 (güvenlik + sideload kararlılığı)

-keepattributes Signature, InnerClasses, EnclosingMethod, *Annotation*, SourceFile, LineNumberTable

# Gson
-keep class com.google.gson.** { *; }
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken
-keepclassmembers,allowobfuscation class * {
  @com.google.gson.annotations.SerializedName <fields>;
}

# Domain / model
-keep class com.makay.browser.data.db.** { *; }
-keep class com.makay.browser.password.SavedCredential { *; }
-keep class com.makay.browser.vpn.WireGuardConfig { *; }
-keep class com.makay.browser.browser.ExtensionItem { *; }
-keep class com.makay.browser.update.AvailableUpdate { *; }
-keep class com.makay.browser.browser.SessionStore$SavedSession { *; }
-keep class com.makay.browser.browser.SessionStore$SavedTab { *; }
-keepclassmembers class com.makay.browser.browser.SessionStore$SavedSession { <fields>; }
-keepclassmembers class com.makay.browser.browser.SessionStore$SavedTab { <fields>; }
# D28: Gson ile yansımalı okunan yedek paketi — R8 alan adlarını değiştirirse
# farklı sürüm/cihazdan alınan yedek okunamıyordu.
-keep class com.makay.browser.account.MakayAccountRepository$SyncBundle { *; }
-keepclassmembers class com.makay.browser.account.MakayAccountRepository$SyncBundle { <fields>; }

# Manifest bileşenleri
-keep class com.makay.browser.MakayBrowserApplication { *; }
-keep class com.makay.browser.MainActivity { *; }
-keep class com.makay.browser.vpn.MakayVpnService { *; }
-keep class com.makay.browser.ui.QrScanActivity { *; }
-keep class com.makay.browser.ui.VideoPlayerActivity { *; }

# Security-crypto / Tink
# KeysDownloader isteğe bağlı Google HTTP Client + Joda kullanır; APK'da yoktur.
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn javax.annotation.concurrent.**
-dontwarn androidx.security.crypto.**
-dontwarn com.google.crypto.tink.**
-dontwarn com.google.api.client.**
-dontwarn com.google.api.client.http.**
-dontwarn com.google.api.client.http.javanet.**
-dontwarn org.joda.time.**
-keep class androidx.security.crypto.** { *; }
-keep class com.google.crypto.tink.** { *; }

# Media3 / ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# CameraX / ML Kit
-keep class androidx.camera.** { *; }
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**
-dontwarn com.google.android.gms.**

# WebView JS bridge güvenliği — public WebView sınıflarını koru
-keepclassmembers class * extends android.webkit.WebViewClient { public *; }
-keepclassmembers class * extends android.webkit.WebChromeClient { public *; }
-keepclassmembers class com.makay.browser.browser.MakayJsBridge {
    @android.webkit.JavascriptInterface <methods>;
}

# Compose
-dontwarn androidx.compose.**
-keep class androidx.compose.runtime.** { *; }

# Kotlin
-dontwarn kotlin.**
-keep class kotlin.Metadata { *; }
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Biometric
-keep class androidx.biometric.** { *; }
