# Crash reports stay readable; shrinking and optimizing is what makes the app fast
-dontobfuscate
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.quickdrawer.app.**$$serializer { *; }
-keepclassmembers class com.quickdrawer.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.quickdrawer.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Reads the layout of its own classes; renaming or removing anything in them breaks it (ui/Frost.kt)
-keep class org.lsposed.hiddenapibypass.** { *; }
-dontwarn org.lsposed.hiddenapibypass.**
