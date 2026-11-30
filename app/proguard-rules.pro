# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.alex.calmblocks.**$$serializer { *; }
-keepclassmembers class com.alex.calmblocks.** {
    *** Companion;
}
-keepclasseswithmembers class com.alex.calmblocks.** {
    kotlinx.serialization.KSerializer serializer(...);
}
