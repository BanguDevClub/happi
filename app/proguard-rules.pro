# Kotlin serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.cassiofernando.happi.**$$serializer { *; }
-keepclassmembers class com.cassiofernando.happi.** {
    *** Companion;
}
-keepclasseswithmembers class com.cassiofernando.happi.** {
    kotlinx.serialization.KSerializer serializer(...);
}
