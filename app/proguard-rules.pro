# ACMS Citizen ProGuard / R8 Keep Rules

# Preserve line numbers for crash diagnostics while masking source file names.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Retrofit 2 & Kotlin Coroutines
-keepattributes Signature,InnerClasses,EnclosingMethod
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,AnnotationDefault
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
-dontwarn javax.annotation.**
-dontwarn kotlin.Unit
-dontwarn retrofit2.Platform$Java8
-if interface * { @retrofit2.http.* <methods>; }
-keep,allowobfuscation interface <1>
-if interface * { @retrofit2.http.* <methods>; }
-keep,allowobfuscation interface * extends <1>
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
    <methods>;
}

# OkHttp 4 & Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Moshi Codegen & Kotlin Reflection fallback
-keepclassmembers class * {
    @com.squareup.moshi.FromJson <methods>;
    @com.squareup.moshi.ToJson <methods>;
}
-keep @com.squareup.moshi.JsonClass class * { *; }
-keepclassmembers @com.squareup.moshi.JsonClass class * {
    <init>(...);
}
-keep class com.squareup.moshi.** { *; }
-keep class **JsonAdapter {
    public <init>(com.squareup.moshi.Moshi);
    public <init>(com.squareup.moshi.Moshi, java.lang.reflect.Type[]);
}

# Explicit keep for ACMS API DTOs
-keep class com.example.auth.*Request { *; }
-keep class com.example.auth.*Response { *; }
-keep class com.example.auth.AuthMeUser { *; }
-keep class com.example.auth.AcmsBackendErrorBody { *; }
-keep class com.example.consular.*Request { *; }
-keep class com.example.consular.*Response { *; }
-keep class com.example.data.model.*Response { *; }
-keep class com.example.data.remote.*Dto { *; }
-keep class com.example.data.remote.*Response { *; }
-keep class com.example.registration.** { *; }
-keep class com.example.account.** { *; }
-keep class com.example.cases.** { *; }
-keep class com.example.billing.** { *; }
-keep class com.example.portal.** { *; }
