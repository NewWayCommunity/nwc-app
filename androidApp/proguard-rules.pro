-dontoptimize
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keepclassmembers class * {
    @com.google.firebase.database.PropertyName <fields>;
    @com.google.firebase.database.PropertyName <methods>;
}

-keep class app.vercel.newwaycommunity.model.** { *; }

-keep class coil.** { *; }
-dontwarn coil.**
