# ============================================
# Data Module Consumer ProGuard Rules
# ============================================

# ---- Gson ----
-keepattributes Signature
-keepattributes *Annotation*
-dontwarn sun.misc.**
-keep class com.google.gson.** { *; }
-keep class * implements com.google.gson.TypeAdapterFactory
-keep class * implements com.google.gson.JsonSerializer
-keep class * implements com.google.gson.JsonDeserializer
-keepclassmembers,allowobfuscation class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# ---- Retrofit ----
-dontwarn retrofit2.**
-keep class retrofit2.** { *; }
-keepattributes Exceptions
-keepclasseswithmembers class * {
    @retrofit2.http.* <methods>;
}

# ---- OkHttp ----
-dontwarn okhttp3.**
-dontwarn okio.**s
-keep class okhttp3.** { *; }
-keep class okio.** { *; }
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase

# ---- DataStore ----
-keep class androidx.datastore.** { *; }

# ---- Retrofit API Service Interfaces ----
-keep interface com.android.data.source.remote.retrofit.** { *; }

# ---- DTO Request Classes ----
-keep class com.android.data.source.remote.dto.request.** { *; }

# ---- DTO Response Classes ----
-keep class com.android.data.source.remote.dto.response.** { *; }

# ---- Custom Gson Deserializers ----
-keep class com.android.data.source.remote.dto.deserializer.** { *; }

# ---- Mapper Classes ----
-keep class com.android.data.mapper.** { *; }