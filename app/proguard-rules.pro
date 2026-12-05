# ProGuard rules for Nova Player

# Keep Media3 classes
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Keep libVLC classes
-keep class org.videolan.vlc.** { *; }
-dontwarn org.videolan.vlc.**

# Keep Room entities
-keep class com.nova.player.data.VideoState { *; }
-keep class com.nova.player.data.Bookmark { *; }
-keep class com.nova.player.data.NovaDao { *; }

# Keep engine classes
-keep class com.nova.player.engine.** { *; }

# Keep UI classes
-keep class com.nova.player.ui.** { *; }

# Keep DataStore
-keep class androidx.datastore.preferences.** { *; }

# Keep Coil
-keep class coil.** { *; }
-dontwarn coil.**

# Keep native libraries
-keep class org.videolan.** { *; }
-keep class androidx.media3.exoplayer.** { *; }

# Don't obfuscate model classes used with JSON
-keepnames class com.google.gson.** { *; }

# Reflection for libVLC
-keep class org.videolan.libvlc.** { *; }

# JNI
-keepclasseswithmembers class * {
    native <methods>;
}
