# RougePDF R8 / ProGuard keep rules

# Keep PdfBox-Android classes used via reflection for fonts and encryption handlers
-keep class com.tom_roush.pdfbox.** { *; }
-dontwarn com.tom_roush.pdfbox.**
-dontwarn org.bouncycastle.**
-dontwarn java.awt.**
-dontwarn javax.imageio.**

# Keep Kotlin Serialization routes
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.shahmdmahi.rougepdf.**$$serializer { *; }
-keepclassmembers class com.shahmdmahi.rougepdf.** { *** Companion; }
-keepclasseswithmembers class com.shahmdmahi.rougepdf.** { kotlinx.serialization.KSerializer serializer(...); }
