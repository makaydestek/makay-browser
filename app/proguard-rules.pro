# Makay Browser - R8

-keepattributes Signature, InnerClasses, EnclosingMethod, *Annotation*

-keep class com.google.gson.** { *; }
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken

-keep class com.makay.browser.MakayBrowserApplication { *; }
-keep class com.makay.browser.MainActivity { *; }
-keep class com.makay.browser.vpn.MakayVpnService { *; }
-keep class com.makay.browser.data.db.** { *; }

-dontwarn androidx.compose.**
-keep class androidx.compose.runtime.** { *; }

-dontwarn kotlin.**
-keep class kotlin.Metadata { *; }

-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
