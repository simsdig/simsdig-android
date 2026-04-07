# ============================================
# Domain Module Consumer ProGuard Rules
# ============================================

# ---- Domain Models (used in serialization/deserialization) ----
-keep class com.android.domain.model.** { *; }

# ---- Domain Enums ----
-keepclassmembers enum com.android.domain.model.** {
    **[] $VALUES;
    public *;
}