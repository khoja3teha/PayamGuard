# Amessages (ir.amessages.sms) ProGuard / R8 Rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Keep Android Manifest Components
-keep public class * extends android.app.Application
-keep public class * extends android.app.Activity
-keep public class * extends android.app.Service
-keep public class * extends android.content.BroadcastReceiver
-keep public class * extends android.content.ContentProvider

# Room Database, DAOs, Entities & Local Data Models
-keepclassmembers class * extends androidx.room.RoomDatabase {
    <init>(...);
}
-keep class ir.payamguard.sms.data.** { *; }
-keep class ir.payamguard.sms.sms.** { *; }

# Keep Compose / Kotlin Coroutines / Metadata safely
-dontwarn kotlin.jvm.internal.**
-dontwarn kotlinx.coroutines.**
-dontwarn org.jetbrains.annotations.**
