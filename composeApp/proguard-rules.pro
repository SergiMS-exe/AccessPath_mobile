# Reglas de ofuscacion/optimizacion para el release de AccessPath.
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions, EnclosingMethod

# Serializacion kotlinx: conservar DTOs, serializers generados y companion.
-keep class org.s3m4su.accesspath.** { *; }
-keepclassmembers class kotlinx.serialization.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Ktor / coroutines / slf4j warnings habituales en Android.
-dontwarn org.slf4j.**
-dontwarn io.ktor.**
-keep class io.ktor.** { *; }

# MapLibre usa JNI y reflexion interna.
-keep class org.maplibre.** { *; }
-dontwarn org.maplibre.**
