# Keep kotlinx.serialization DTOs and serializers
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class de.kleinski.greek4geeks.data.dto.** { *; }
-keep,includedescriptorclasses class de.kleinski.greek4geeks.data.local.db.** { *; }
