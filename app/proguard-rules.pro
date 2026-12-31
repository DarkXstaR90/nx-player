# NX Player ProGuard / R8 rules
-keepattributes *Annotation*
-keepattributes Signature
-keepattributes InnerClasses

# Media3 / ExoPlayer
-keep class androidx.media3.** { *; }

# Room entities
-keep class com.nxplayer.app.data.room.** { *; }

# Hilt
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }

# Coil video frame decoder
-keep class coil3.** { *; }
