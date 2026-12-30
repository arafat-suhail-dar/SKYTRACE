# Add project specific ProGuard rules here.
-keepattributes *Annotation*
-keepattributes Signature
-keepclassmembers class com.arafat.skytrace.data.** { *; }
-dontwarn org.osmdroid.**
-keep class org.osmdroid.** { *; }
-dontwarn okhttp3.**
-dontwarn retrofit2.**
