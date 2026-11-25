# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# kotlinx.serialization runtime & generated serializers
-keepattributes *Annotation*,InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class org.edranor.omnix_pulse.data.**$$serializer { *; }
-keepclassmembers class org.edranor.omnix_pulse.data.** {
    *** Companion;
}

# Ktor ServiceLoader engine discovery (OkHttp) / Coroutines / ZXing
-keep class * implements io.ktor.client.HttpClientEngineContainer {
    <init>();
}
-keep class io.ktor.client.engine.okhttp.OkHttpEngineContainer {
    <init>();
}
-dontwarn io.ktor.**
-dontwarn kotlinx.coroutines.**
-dontwarn com.google.zxing.**