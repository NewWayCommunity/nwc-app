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

# Coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembers class kotlinx.coroutines.** {
    volatile <fields>;
}
