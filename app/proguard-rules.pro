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

# ---- Gson (network DTOs) ----
# Without these, R8 can strip the @SerializedName annotation itself and/or rename DTO
# fields, so Gson silently falls back to matching obfuscated field names and every
# response deserializes to nulls in a minified release build only.
-keepattributes Signature
-keepattributes *Annotation*
-keep class com.google.gson.reflect.TypeToken
-keep class * extends com.google.gson.reflect.TypeToken
-keep class com.android.**.dto.** { *; }
-keep class com.android.**.model.** { *; }

# ---- Compose ----
-dontwarn androidx.compose.**