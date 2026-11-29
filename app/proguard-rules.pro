# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.alhusun.khamsa.**$$serializer { *; }
-keepclassmembers class com.alhusun.khamsa.** { *** Companion; }
-keepclasseswithmembers class com.alhusun.khamsa.** { kotlinx.serialization.KSerializer serializer(...); }
