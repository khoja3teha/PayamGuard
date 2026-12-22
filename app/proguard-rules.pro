# Amessages (ir.amessages.sms) ProGuard / R8 Rules
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,Exceptions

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
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class * { *; }
-keep @androidx.room.Dao interface * { *; }

# Keep app data, domain, sms, and ViewModel classes safely under R8
-keep class ir.payamguard.sms.data.** { *; }
-keep class ir.payamguard.sms.domain.** { *; }
-keep class ir.payamguard.sms.sms.** { *; }
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keep class * extends androidx.lifecycle.AndroidViewModel {
    <init>(...);
}
-keepclassmembers enum * {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep Kotlin Metadata / Coroutines / Compose safely
-keep class kotlin.Metadata { *; }
-dontwarn kotlin.jvm.internal.**
-dontwarn kotlinx.coroutines.**
-dontwarn org.jetbrains.annotations.**
-dontwarn androidx.compose.**
