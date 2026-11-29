package ir.payamguard.sms.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "filter_rules")
data class FilterRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String, // "BLOCK_SENDER", "BLOCK_KEYWORD", "ALLOW_SENDER"
    val pattern: String,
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
    val isMuted: Boolean = false
)
