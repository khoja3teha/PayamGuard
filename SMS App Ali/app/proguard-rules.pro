# Keep Room entities & DAOs
-keep class ir.payamguard.sms.data.** { *; }
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**
