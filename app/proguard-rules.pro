# kotlinx.serialization: keep generated serializers for @Serializable models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.skypulse.flighttracker.**$$serializer { *; }
-keepclassmembers class com.skypulse.flighttracker.** {
    *** Companion;
}
-keepclasseswithmembers class com.skypulse.flighttracker.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# ML Kit & Firebase component registrars (instantiated reflectively at startup)
-keep class * implements com.google.firebase.components.ComponentRegistrar {
    public <init>();
}
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**

# MapLibre Native Android (JNI native callbacks & GeoJSON)
-keep class org.maplibre.android.** { *; }
-keep class org.maplibre.geojson.** { *; }
-dontwarn org.maplibre.**

# Keep WebView JS bridge callbacks for AirLabs in-app onboarding
-keepattributes JavascriptInterface
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

# WorkManager & Room (pulled in transitively by Jetpack Glance AppWidget)
-keep class androidx.work.impl.WorkDatabase { *; }
-keep class androidx.work.impl.WorkDatabase_Impl { *; }
-keep class * extends androidx.room.RoomDatabase {
    public <init>();
}

# OkHttp / Okio optional platform classes
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
