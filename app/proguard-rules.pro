# Prevent R8 obfuscation and optimization from breaking C++ JNI & Native Python binaries in youtubedl-android
-dontobfuscate
-dontoptimize
-ignorewarnings

# Keep all package classes in VideoDownloader
-keep class com.example.videodownloader.** { *; }
-keepclassmembers class com.example.videodownloader.** { *; }

# Keep all youtubedl-android, FFmpeg, and Python classes, models & native wrappers
-keep class com.yausername.** { *; }
-keepclassmembers class com.yausername.** { *; }
-keep class com.yausername.youtubedl_android.** { *; }
-keepclassmembers class com.yausername.youtubedl_android.** { *; }
-keep class com.yausername.ffmpeg.** { *; }
-keepclassmembers class com.yausername.ffmpeg.** { *; }

-keep class io.github.deniscerri.** { *; }
-keepclassmembers class io.github.deniscerri.** { *; }

# Keep Jackson & JSON parsing dependencies used by youtubedl-android
-keep class com.fasterxml.jackson.** { *; }
-keepclassmembers class com.fasterxml.jackson.** { *; }
-keep class org.json.** { *; }
-keepclassmembers class org.json.** { *; }

# Keep all Native JNI Method Signatures & Attributes
-keepclasseswithmembernames,includedescriptorclasses class * {
    native <methods>;
}

-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,SourceFile,LineNumberTable

# Keep AndroidX Media3 ExoPlayer
-keep class androidx.media3.** { *; }
-keepclassmembers class androidx.media3.** { *; }

# Keep Coil & WorkManager
-keep class coil.** { *; }
-keep class androidx.work.** { *; }
