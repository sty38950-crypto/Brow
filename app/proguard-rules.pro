# WebView
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# Kotlinx Serialization
-keep class kotlinx.serialization.** { *; }
-keepclassmembers class * {
    @kotlinx.serialization.** *;
}

# Leanback
-keep class androidx.leanback.** { *; }

# WorkManager
-keep class androidx.work.** { *; }

# Keep WebViewClient and related
-keep class android.webkit.** { *; }

# Keep our classes
-keep class com.lightbrowser.** { *; }

# Optimize
-optimizations !code/simplification/arithmetic