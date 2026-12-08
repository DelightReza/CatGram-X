# ProGuard rules for FOSS builds to ignore missing Google Play Services classes
# These classes are only available in Google builds (compileOnly in FOSS)

# Ignore missing Google Play Services Cloud Messaging classes
-dontwarn com.google.android.gms.cloudmessaging.**
-dontwarn com.google.android.gms.tasks.**
-dontwarn com.google.firebase.messaging.**
-dontwarn com.google.firebase.installations.**

# Keep Firebase classes that are referenced but not included in FOSS build
-keep class com.google.firebase.messaging.** { *; }
-keep class com.google.android.gms.cloudmessaging.** { *; }
-keep class com.google.firebase.installations.** { *; }

# Ignore missing Google Play Services base classes
-dontwarn com.google.android.gms.common.**
-dontwarn com.google.android.gms.dynamite.**
-dontwarn com.google.android.gms.stats.**

# Ignore any missing Google Play Services classes
-dontwarn com.google.android.gms.**

# Ignore missing ML Kit classes (compileOnly in FOSS)
-dontwarn com.google.mlkit.**
-keep class com.google.mlkit.** { *; }

# Ignore missing Play Core classes (AppUpdater)
-dontwarn com.google.android.play.core.**

# Keep notification reflection code
-keep class org.thunderdog.challegram.telegram.TdlibNotificationStyle { *; }

# Keep Kotlin metadata and prevent optimization issues
-keepattributes *Annotation*,InnerClasses,EnclosingMethod,Signature
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations
-keepattributes RuntimeInvisibleAnnotations,RuntimeInvisibleParameterAnnotations

# Keep Kotlin inline classes and value classes
-keep class kotlin.** { *; }
-keep class kotlinx.** { *; }

# Keep bridge module classes
-keep class tgx.bridge.** { *; }

# Keep extension module classes
-keep class tgx.extension.** { *; }

# Keep all DeviceTokenRetriever implementations
-keep class * implements tgx.bridge.DeviceTokenRetriever { *; }
-keep class * extends tgx.bridge.DeviceTokenRetriever { *; }

# Keep all TokenRetrieverListener implementations
-keep class * implements tgx.bridge.TokenRetrieverListener { *; }

# Keep NativePushService and related classes
-keep class org.thunderdog.challegram.push.NativePushService { *; }
-keep class org.thunderdog.challegram.push.NativePushBootReceiver { *; }

# Prevent optimization of Kotlin property delegates and lateinit
-keepclassmembers class * {
    @kotlin.Metadata *;
}

# Keep all vkryl classes (prevent "value is null" crash and other ProGuard issues)
# vkryl is a local library with Kotlin inline/value classes that must not be stripped
-keep class me.vkryl.** { *; }

# Keep vkryl animator classes explicitly (extra safety)
-keep class me.vkryl.android.animator.** { *; }
-keep class me.vkryl.android.AnimatorUtils { *; }
-keep class me.vkryl.core.MathUtils { *; }
-keep class me.vkryl.core.reference.** { *; }

# Keep GearView and related widget classes
-keep class org.thunderdog.challegram.widget.GearView { *; }

# Keep MainActivity and its inner classes
-keep class org.thunderdog.challegram.MainActivity { *; }
-keepclassmembers class org.thunderdog.challegram.MainActivity {
    *;
}

# Keep all R classes and their fields
-keep class **.R { *; }
-keep class **.R$* { *; }

# Keep drawable resources from being stripped
-keepclassmembers class **.R$drawable {
    public static <fields>;
}