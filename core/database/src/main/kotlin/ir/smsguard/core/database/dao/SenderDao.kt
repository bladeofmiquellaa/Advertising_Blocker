package ir.smsguard.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import ir.smsguard.core.database.entity.AllowedSenderEntity
import ir.smsguard.core.database.entity.BlockedSenderEntity
import ir.smsguard.core.database.entity.SenderReputationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SenderDao {
    @Query("SELECT * FROM sender_reputations WHERE senderKey = :key")
    suspend fun reputation(key: String): SenderReputationEntity?

    @Query("SELECT * FROM sender_reputations WHERE senderKey = :key")
    fun observeReputation(key: String): Flow<SenderReputationEntity?>

    @Upsert
    suspend fun upsertReputation(entity: SenderReputationEntity)

    @Query("SELECT * FROM sender_reputations WHERE (:query = '' OR displayName LIKE '%' || :query || '%' OR senderKey LIKE '%' || :query || '%') ORDER BY lastSeen DESC LIMIT 500")
    fun reputations(query: String): Flow<List<SenderReputationEntity>>

    @Query("SELECT * FROM sender_reputations WHERE autoPromotional = 1 AND (:query = '' OR displayName LIKE '%' || :query || '%' OR senderKey LIKE '%' || :query || '%') ORDER BY promotionalCount DESC LIMIT 500")
    fun autoPromotional(query: String): Flow<List<SenderReputationEntity>>

    @Query("UPDATE sender_reputations SET autoPromotional = 0, autoPromotionalDismissed = 1 WHERE senderKey = :key")
    suspend fun clearAutoPromotional(key: String)

    @Query("DELETE FROM sender_reputations")
    suspend fun clearReputations()

    @Query("SELECT COUNT(*) FROM (SELECT senderKey FROM sender_reputations WHERE autoPromotional = 1 UNION SELECT senderKey FROM blocked_senders)")
    fun promotionalSenderCount(): Flow<Int>

    @Query("SELECT EXISTS(SELECT 1 FROM allowed_senders WHERE senderKey = :key)")
    suspend fun isAllowed(key: String): Boolean

    @Query("SELECT EXISTS(SELECT 1 FROM blocked_senders WHERE senderKey = :key)")
    suspend fun isBlocked(key: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addAllowed(entity: AllowedSenderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addBlocked(entity: BlockedSenderEntity)

    @Query("DELETE FROM allowed_senders WHERE senderKey = :key")
    suspend fun removeAllowed(key: String)

    @Query("DELETE FROM blocked_senders WHERE senderKey = :key")
    suspend fun removeBlocked(key: String)

    @Query("SELECT * FROM allowed_senders WHERE (:query = '' OR displayName LIKE '%' || :query || '%' OR senderKey LIKE '%' || :query || '%') ORDER BY addedAt DESC")
    fun allowed(query: String): Flow<List<AllowedSenderEntity>>

    @Query("SELECT * FROM blocked_senders WHERE (:query = '' OR displayName LIKE '%' || :query || '%' OR senderKey LIKE '%' || :query || '%') ORDER BY addedAt DESC")
    fun blocked(query: String): Flow<List<BlockedSenderEntity>>

    @Query("SELECT senderKey FROM allowed_senders")
    fun allowedKeys(): Flow<List<String>>

    @Query("SELECT senderKey FROM blocked_senders")
    fun blockedKeys(): Flow<List<String>>
}
