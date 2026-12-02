-keepattributes *Annotation*,Signature
-keep class com.nebula.nebulaos.MainActivity { *; }
-keep class com.nebula.nebulaos.MainActivity$* { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}
-keep class com.nebula.nebulaos.PythonBridge { *; }
-keep class com.chaquo.python.** { *; }
-dontwarn com.chaquo.python.**
-dontwarn android.webkit.**
