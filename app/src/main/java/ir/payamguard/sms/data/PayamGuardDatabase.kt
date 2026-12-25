package ir.payamguard.sms.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        FilterRuleEntity::class,
        QuarantinedMessageEntity::class,
        ContactPreferenceEntity::class,
        StarredMessageEntity::class,
        LearnedTokenEntity::class,
        ScheduledSmsEntity::class,
        TrashedSmsEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class PayamGuardDatabase : RoomDatabase() {
    abstract fun filterRuleDao(): FilterRuleDao
    abstract fun quarantinedMessageDao(): QuarantinedMessageDao
    abstract fun contactPreferenceDao(): ContactPreferenceDao
    abstract fun starredMessageDao(): StarredMessageDao
    abstract fun learnedTokenDao(): LearnedTokenDao
    abstract fun scheduledSmsDao(): ScheduledSmsDao
    abstract fun trashedSmsDao(): TrashedSmsDao

    companion object {
        @Volatile
        private var INSTANCE: PayamGuardDatabase? = null

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE scheduled_sms ADD COLUMN deleteAfterSend INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE scheduled_sms ADD COLUMN batchId TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `trashed_sms` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `originalSmsId` INTEGER NOT NULL,
                        `address` TEXT NOT NULL,
                        `displayName` TEXT NOT NULL,
                        `body` TEXT NOT NULL,
                        `originalDate` INTEGER NOT NULL,
                        `smsType` INTEGER NOT NULL,
                        `read` INTEGER NOT NULL,
                        `categoryTag` TEXT NOT NULL,
                        `deletedAt` INTEGER NOT NULL,
                        `expiresAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): PayamGuardDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PayamGuardDatabase::class.java,
                    "payamguard.db"
                ).addMigrations(MIGRATION_5_6)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
