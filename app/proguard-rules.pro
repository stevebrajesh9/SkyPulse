# kotlinx.serialization: keep generated serializers and @Serializable models
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.skypulse.flighttracker.**$$serializer { *; }
-keep @kotlinx.serialization.Serializable class com.skypulse.flighttracker.** { *; }
-keepclassmembers class com.skypulse.flighttracker.** {
    *** Companion;
}
-keepclasseswithmembers class com.skypulse.flighttracker.** {
    kotlinx.serialization.KSerializer serializer(...);
}
# Explicit keeps for persisted & telemetry @Serializable models (v4.1.x + v4.2.0)
-keep class com.skypulse.flighttracker.model.Airport { *; }
-keep class com.skypulse.flighttracker.model.FlightStatus { *; }
-keep class com.skypulse.flighttracker.model.DataProviderMode { *; }
-keep class com.skypulse.flighttracker.model.ThemeMode { *; }
-keep class com.skypulse.flighttracker.model.LiveFix { *; }
-keep class com.skypulse.flighttracker.model.AircraftMetadata { *; }
-keep class com.skypulse.flighttracker.model.RouteMetadata { *; }
-keep class com.skypulse.flighttracker.model.AirportWeather { *; }
-keep class com.skypulse.flighttracker.model.Flight { *; }
-keep class com.skypulse.flighttracker.model.AppSettings { *; }
-keep class com.skypulse.flighttracker.data.UpdateManifest { *; }
-keep class com.skypulse.flighttracker.data.LegacyMigration$* { *; }
-keep class com.skypulse.flighttracker.data.SharedFlightPayload { *; }
-keep class com.skypulse.flighttracker.data.SharedFlightPayload$$serializer { *; }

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

# WorkManager & Room (pulled in transitively by Jetpack Glance AppWidget; v4.1.2 fix)
-keep class androidx.work.impl.WorkDatabase { *; }
-keep class androidx.work.impl.WorkDatabase_Impl { *; }
-keep class * extends androidx.room.RoomDatabase {
    public <init>();
}
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# OkHttp / Okio optional platform classes
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
