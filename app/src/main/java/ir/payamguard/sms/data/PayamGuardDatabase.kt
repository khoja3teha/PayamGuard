package ir.payamguard.sms.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        FilterRuleEntity::class,
        QuarantinedMessageEntity::class,
        ContactPreferenceEntity::class,
        StarredMessageEntity::class,
        LearnedTokenEntity::class,
        ScheduledSmsEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class PayamGuardDatabase : RoomDatabase() {
    abstract fun filterRuleDao(): FilterRuleDao
    abstract fun quarantinedMessageDao(): QuarantinedMessageDao
    abstract fun contactPreferenceDao(): ContactPreferenceDao
    abstract fun starredMessageDao(): StarredMessageDao
    abstract fun learnedTokenDao(): LearnedTokenDao
    abstract fun scheduledSmsDao(): ScheduledSmsDao

    companion object {
        @Volatile
        private var INSTANCE: PayamGuardDatabase? = null

        fun getInstance(context: Context): PayamGuardDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PayamGuardDatabase::class.java,
                    "payamguard.db"
                ).fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
