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