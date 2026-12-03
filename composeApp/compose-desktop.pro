-dontoptimize
-dontobfuscate
-dontwarn **
-ignorewarnings

-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

-keep class app.vercel.newwaycommunity.MainKt { *; }

# kotlinx.serialization
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keep,includedescriptorclasses class app.vercel.newwaycommunity.model.**$$serializer { *; }
-keepclassmembers class app.vercel.newwaycommunity.model.** {
    *** Companion;
}
-keepclasseswithmembers class app.vercel.newwaycommunity.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Skiko JNI / AWT
-keep class org.jetbrains.skiko.** { *; }
-keep class org.jetbrains.skia.** { *; }

# Coil 3 + Ktor + OkHttp (ServiceLoader fetchers & engines)
-keep class coil3.** { *; }
-keep class * implements coil3.util.FetcherServiceLoaderTarget { *; }
-keep class * implements coil3.util.DecoderServiceLoaderTarget { *; }
-keep class io.ktor.** { *; }
-keep class * implements io.ktor.client.HttpClientEngineContainer { *; }
-keep class okhttp3.** { *; }
-keep class okio.** { *; }

# Coroutines
-keep class kotlinx.coroutines.Job { *; }
-keep class kotlinx.coroutines.JobSupport { *; }
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}
