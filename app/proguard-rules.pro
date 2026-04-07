# ============================================
# SIMSDIG ProGuard Rules
# ============================================

# ---- Debugging (keep line numbers for crash reports) ----
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# ---- Kotlin ----
-dontwarn kotlin.**
-keep class kotlin.Metadata { *; }
-keepclassmembers class kotlin.Metadata {
    public <methods>;
}

# ---- Kotlin Coroutines ----
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

# ---- Koin DI ----
-keep class org.koin.** { *; }
-keepclassmembers class * {
    @org.koin.core.annotation.* <methods>;
}

# ---- Coil (Image Loading) ----
-dontwarn coil3.**

# ---- Lottie ----
-dontwarn com.airbnb.lottie.**
-keep class com.airbnb.lottie.** { *; }

# ---- Vico Charts ----
-dontwarn com.patrykandpatrick.vico.**

# ---- Play Services Location ----
-keep class com.google.android.gms.location.** { *; }

# ---- WebView ----
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# ---- Compose ----
-dontwarn androidx.compose.**