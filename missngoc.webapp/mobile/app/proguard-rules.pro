# R8 rules for the release build. Retrofit, OkHttp, Moshi codegen, Room, WorkManager and kotlinx-serialization ship
# their own consumer rules; these cover what is specific to this app.

# Moshi: generated adapters are found by name next to each @JsonClass DTO. KotlinJsonAdapterFactory stays as a
# fallback for anything without one, so keep the DTOs' constructors, fields and Kotlin metadata.
-keep class com.missngoc.mobile.data.remote.** { <init>(...); <fields>; }
-keep class kotlin.Metadata { *; }
-keepclassmembers enum com.missngoc.mobile.** { <fields>; }

# Retrofit reads generic return types and suspend signatures by reflection
-keepattributes Signature, InnerClasses, EnclosingMethod, *Annotation*, RuntimeVisibleParameterAnnotations
-keep,allowobfuscation,allowshrinking interface com.missngoc.mobile.data.remote.MissNgocApi
-keep,allowobfuscation,allowshrinking interface com.missngoc.mobile.data.remote.DslApi
-keep,allowobfuscation,allowshrinking class kotlin.coroutines.Continuation

# Type-safe navigation routes and kotlinx-serialization DTOs: keep their generated serializers
-keepclassmembers @kotlinx.serialization.Serializable class com.missngoc.mobile.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclasseswithmembers class com.missngoc.mobile.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Workers are created by class name
-keep class com.missngoc.mobile.work.** extends androidx.work.ListenableWorker { <init>(...); }

# Line numbers in crash reports
-keepattributes SourceFile, LineNumberTable
-renamesourcefileattribute SourceFile
