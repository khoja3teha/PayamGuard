package ir.payamguard.sms.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FilterRuleDao {
    @Query("SELECT * FROM filter_rules ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<FilterRuleEntity>>

    @Query("SELECT * FROM filter_rules")
    suspend fun getAll(): List<FilterRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(rule: FilterRuleEntity)

    @Delete
    suspend fun delete(rule: FilterRuleEntity)

    @Query("DELETE FROM filter_rules WHERE type = :type AND pattern = :pattern")
    suspend fun deleteByTypeAndPattern(type: String, pattern: String)
}

@Dao
interface QuarantinedMessageDao {
    @Query("SELECT * FROM quarantined_messages ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<QuarantinedMessageEntity>>

    @Query("SELECT * FROM quarantined_messages ORDER BY timestamp DESC")
    suspend fun getAll(): List<QuarantinedMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(message: QuarantinedMessageEntity)

    @Delete
    suspend fun delete(message: QuarantinedMessageEntity)

    @Query("DELETE FROM quarantined_messages")
    suspend fun clearAll()

    @Query("DELETE FROM quarantined_messages WHERE timestamp < :cutoffTs")
    suspend fun deleteOlderThan(cutoffTs: Long): Int
}

@Dao
interface ContactPreferenceDao {
    @Query("SELECT * FROM contact_preferences")
    fun observeAll(): Flow<List<ContactPreferenceEntity>>

    @Query("SELECT * FROM contact_preferences WHERE normalizedAddress = :address LIMIT 1")
    suspend fun getByAddress(address: String): ContactPreferenceEntity?

    @Query("SELECT * FROM contact_preferences")
    suspend fun getAll(): List<ContactPreferenceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(pref: ContactPreferenceEntity)
}

@Dao
interface StarredMessageDao {
    @Query("SELECT * FROM starred_messages ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<StarredMessageEntity>>

    @Query("SELECT * FROM starred_messages")
    suspend fun getAll(): List<StarredMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: StarredMessageEntity)

    @Query("DELETE FROM starred_messages WHERE messageKey = :key")
    suspend fun deleteByKey(key: String)
}

@Dao
interface LearnedTokenDao {
    @Query("SELECT * FROM learned_tokens ORDER BY spamCount DESC")
    fun observeAll(): Flow<List<LearnedTokenEntity>>

    @Query("SELECT * FROM learned_tokens")
    suspend fun getAll(): List<LearnedTokenEntity>

    @Query("SELECT * FROM learned_tokens WHERE token = :token LIMIT 1")
    suspend fun getByToken(token: String): LearnedTokenEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: LearnedTokenEntity)

    @Query("DELETE FROM learned_tokens")
    suspend fun clearAll()
}

@Dao
interface ScheduledSmsDao {
    @Query("SELECT * FROM scheduled_sms ORDER BY scheduledAt ASC")
    fun observeAll(): Flow<List<ScheduledSmsEntity>>

    @Query("SELECT * FROM scheduled_sms ORDER BY scheduledAt ASC")
    suspend fun getAll(): List<ScheduledSmsEntity>

    @Query("SELECT * FROM scheduled_sms WHERE status = 'PENDING' ORDER BY scheduledAt ASC")
    suspend fun getPending(): List<ScheduledSmsEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: ScheduledSmsEntity): Long

    @Query("UPDATE scheduled_sms SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String)

    @Query("SELECT * FROM scheduled_sms WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ScheduledSmsEntity?

    @Query("DELETE FROM scheduled_sms WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM scheduled_sms WHERE status != 'PENDING'")
    suspend fun clearCompleted()

    @Delete
    suspend fun delete(item: ScheduledSmsEntity)
}

@Dao
interface TrashedSmsDao {
    @Query("SELECT * FROM trashed_sms ORDER BY deletedAt DESC")
    fun observeAll(): Flow<List<TrashedSmsEntity>>

    @Query("SELECT * FROM trashed_sms ORDER BY deletedAt DESC")
    suspend fun getAll(): List<TrashedSmsEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<TrashedSmsEntity>)

    @Query("DELETE FROM trashed_sms WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM trashed_sms WHERE expiresAt <= :nowMs")
    suspend fun deleteExpired(nowMs: Long): Int

    @Query("DELETE FROM trashed_sms")
    suspend fun clearAll()
}
