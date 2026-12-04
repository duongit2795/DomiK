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

# Ktor server (một số lớp JVM không có trên Android, chỉ dùng ở chế độ dev)
-dontwarn java.lang.management.**
-dontwarn org.slf4j.**
-dontwarn io.netty.**
-dontwarn com.typesafe.**
-dontwarn javax.naming.**
-keep class io.ktor.** { *; }
