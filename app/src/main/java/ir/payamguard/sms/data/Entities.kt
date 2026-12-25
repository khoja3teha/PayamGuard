package ir.payamguard.sms.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "filter_rules")
data class FilterRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String, // "BLOCK_SENDER", "BLOCK_KEYWORD", "ALLOW_SENDER"
    val pattern: String,
    val action: String = "QUARANTINE", // "QUARANTINE", "ARCHIVE", "DELETE"
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "quarantined_messages")
data class QuarantinedMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val address: String,
    val body: String,
    val timestamp: Long,
    val reason: String,
    val score: Int
)

@Entity(tableName = "contact_preferences")
data class ContactPreferenceEntity(
    @PrimaryKey val normalizedAddress: String,
    val isPinned: Boolean = false,
    val bubbleEnabled: Boolean = false,
    val isMuted: Boolean = false,
    val isArchived: Boolean = false,
    val notifOnlyMode: Boolean = false,
    val chatBubbleColor: String = "DEFAULT",
    val groupMembers: String = ""
)

@Entity(tableName = "starred_messages")
data class StarredMessageEntity(
    @PrimaryKey val messageKey: String,
    val address: String,
    val body: String,
    val timestamp: Long
)

@Entity(tableName = "learned_tokens")
data class LearnedTokenEntity(
    @PrimaryKey val token: String,
    val spamCount: Int = 0,
    val hamCount: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "scheduled_sms")
data class ScheduledSmsEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val address: String,
    val displayName: String,
    val body: String,
    val scheduledAt: Long,
    val status: String = "PENDING", // "PENDING", "SENT", "CANCELLED", "FAILED"
    val createdAt: Long = System.currentTimeMillis(),
    val deleteAfterSend: Boolean = false,
    val batchId: String = ""
)

@Entity(tableName = "trashed_sms")
data class TrashedSmsEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val originalSmsId: Long = 0L,
    val address: String,
    val displayName: String,
    val body: String,
    val originalDate: Long,
    val smsType: Int = 1,
    val read: Boolean = true,
    val categoryTag: String = "MANUAL",
    val deletedAt: Long = System.currentTimeMillis(),
    val expiresAt: Long = System.currentTimeMillis() + 30L * 86_400_000L
)
