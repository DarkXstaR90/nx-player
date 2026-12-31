# NX Player ProGuard / R8 rules
-keepattributes *Annotation*
-keepattributes Signature

# Media3 / ExoPlayer
-keep class androidx.media3.** { *; }

# Room entities
-keep class com.nxplayer.app.data.room.** { *; }
