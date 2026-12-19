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
