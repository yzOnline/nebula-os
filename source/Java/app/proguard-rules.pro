-keepattributes *Annotation*,Signature
-keep class com.nebula.nebulaos.MainActivity { *; }
-keep class com.nebula.nebulaos.MainActivity$* { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}
-dontwarn android.webkit.**
