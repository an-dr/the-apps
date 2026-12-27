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
-keep,includedescriptorclasses class me.agramakov.theapps.**$$serializer { *; }
-keepclassmembers class me.agramakov.theapps.** {
    *** Companion;
}
-keepclasseswithmembers class me.agramakov.theapps.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Reads the layout of its own classes; renaming or removing anything in them breaks it (WallpaperReaders.kt)
-keep class org.lsposed.hiddenapibypass.** { *; }
-dontwarn org.lsposed.hiddenapibypass.**
