# Readable crash traces from the obfuscated release build
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# --- App model layer (parsed with Gson by reflection) ---
-keepattributes Signature
-keepattributes *Annotation*
-keepattributes InnerClasses,EnclosingMethod
-keep class com.btvplayer.tv.data.** { *; }

# Gson type tokens (anonymous TypeToken subclasses resolve generics reflectively)
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken { *; }
-keepclassmembers,allowobfuscation class * {
    @com.google.gson.annotations.SerializedName <fields>;
}

# Kotlin metadata read by libraries at runtime
-keep class kotlin.Metadata { *; }
-keepclassmembers class kotlin.Metadata {
    public <methods>;
}

# Enums are looked up by name in several places (playlist type, league keys, statuses)
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# OkHttp / Okio optional platform integrations that are not on Android
-dontwarn okhttp3.internal.platform.**
-dontwarn okhttp3.internal.platform.android.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-dontwarn javax.annotation.**

# Media3 PlayerView is attached to the player from Compose AndroidView
-keep class androidx.media3.ui.PlayerView { <init>(...); }
