# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers @kotlinx.serialization.Serializable class com.domik.karaoke.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.domik.karaoke.**$$serializer { *; }
-keepclasseswithmembers class com.domik.karaoke.** {
    kotlinx.serialization.KSerializer serializer(...);
}
