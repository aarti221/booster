# PeakRide R8 / ProGuard rules

# Shizuku AIDL and user service (instantiated via reflection by Shizuku)
-keep class peakride.android.shell.IPeakShell { *; }
-keep class peakride.android.shell.IPeakShell$* { *; }
-keep class peakride.android.shell.PeakShellService { *; }
-keep class rikka.shizuku.** { *; }
-dontwarn rikka.shizuku.**

# Keep Kotlin metadata and enums used with enumValueOf / reflection
-keepattributes RuntimeVisibleAnnotations,RuntimeVisibleParameterAnnotations,Signature,InnerClasses,EnclosingMethod
-keepclassmembers class * extends java.lang.Enum {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Google Mobile Ads
-keep class com.google.android.gms.ads.** { *; }
-dontwarn com.google.android.gms.ads.**
