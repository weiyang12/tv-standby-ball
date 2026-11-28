# Reflection-based standby strategies must survive shrinking.
-keep class com.tv.autostandby.** { *; }
-keepclassmembers class com.tv.autostandby.** { *; }
-dontwarn android.hardware.input.InputManager
-dontwarn android.os.PowerManager
