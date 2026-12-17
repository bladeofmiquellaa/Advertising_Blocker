# kotlinx.serialization: keep generated serializers of rule/report models.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class ir.smsguard.** {
    *** Companion;
}
-keepclasseswithmembers class ir.smsguard.** {
    kotlinx.serialization.KSerializer serializer(...);
}
# Never log: strip verbose/debug logging in release builds.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
}
