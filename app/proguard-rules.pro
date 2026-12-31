# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# Keep custom View inflated from XML layout
-keep class com.winterfarmer.mysofalizer.HeaderWaveformView { *; }
-keep class com.winterfarmer.mysofalizer.RenderGlowButton { *; }
-keep class com.winterfarmer.mysofalizer.SplashWaveformView { *; }

# Preserve line numbers for readable stack traces
-keepattributes SourceFile,LineNumberTable