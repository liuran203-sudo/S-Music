# QuickJS wrapper uses JNI callbacks; keep its classes and members.
-keep class com.whl.quickjs.** { *; }
-keepclassmembers class * implements com.whl.quickjs.wrapper.JSCallFunction { *; }
-dontwarn com.whl.quickjs.**

# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Keep LX preload asset untouched; it is loaded by name from assets.
