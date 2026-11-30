# Preserve annotations, generics, and Kotlin metadata needed by serialization / Room / Compose.
-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod

# ─── kotlinx.serialization ───────────────────────────────────────────────────
-dontnote kotlinx.serialization.SerializationKt
-keepattributes RuntimeVisibleAnnotations, AnnotationDefault

-keep,includedescriptorclasses class com.vita.healthtracker.**$$serializer { *; }
-keepclassmembers class com.vita.healthtracker.** {
    *** Companion;
}
-keepclasseswithmembers class com.vita.healthtracker.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class **
-keepclasseswithmembers class <1>$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
-if @kotlinx.serialization.Serializable class **
-keep,includedescriptorclasses class <1>$$serializer { *; }

# Keep serialized model packages explicitly (BackupEnvelope, AI models, UpdateRelease, Room entities).
-keep class com.vita.healthtracker.data.backup.** { *; }
-keep class com.vita.healthtracker.data.ai.** { *; }
-keep class com.vita.healthtracker.data.update.** { *; }

# ─── Room Database, DAOs, and Entities ───────────────────────────────────────
-keep class * extends androidx.room.RoomDatabase { *; }
-keep @androidx.room.Entity class * { *; }
-keep class com.vita.healthtracker.data.local.** { *; }
-dontwarn androidx.room.paging.**

# ─── OkHttp & Okio ───────────────────────────────────────────────────────────
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
-keepnames class okhttp3.internal.publicsuffix.PublicSuffixDatabase

# ─── Health Connect ──────────────────────────────────────────────────────────
-keep class androidx.health.connect.client.** { *; }
-keep class androidx.health.platform.client.** { *; }
-dontwarn androidx.health.connect.**
-dontwarn androidx.health.platform.**

# ─── Jetpack Compose & Lifecycle & Coroutines ────────────────────────────────
-keepclassmembers class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-dontwarn androidx.compose.**
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}

# ─── Strip verbose/debug/info Android logging in minified release builds ─────
-assumenosideeffects class android.util.Log {
    public static boolean isLoggable(java.lang.String, int);
    public static int v(...);
    public static int d(...);
    public static int i(...);
}
