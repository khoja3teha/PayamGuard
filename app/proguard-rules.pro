# PayamGuard / Amessages ProGuard Rules
-keepattributes *Annotation*
-keepclassmembers class * extends androidx.room.RoomDatabase {
    <init>(...);
}
-keep class ir.payamguard.sms.data.** { *; }
-dontwarn kotlin.jvm.internal.**
