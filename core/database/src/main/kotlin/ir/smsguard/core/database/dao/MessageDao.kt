package ir.smsguard.core.database.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import ir.smsguard.core.database.entity.DetectionResultEntity
import ir.smsguard.core.database.entity.MatchedRuleEntity
import ir.smsguard.core.database.entity.MessageRecordEntity
import ir.smsguard.core.database.entity.UserFeedbackEntity
import kotlinx.coroutines.flow.Flow

private const val HISTORY_COLUMNS = """
    m.id AS id, m.sender AS sender, m.senderKey AS senderKey, m.packageName AS packageName, m.body AS body,
    m.bodyStored AS bodyStored, m.receivedAt AS receivedAt, r.id AS resultId, r.classification AS classification,
    r.rawScore AS rawScore, r.finalScore AS finalScore, r.contentScore AS contentScore, r.threshold AS threshold,
    r.sensitivity AS sensitivity, r.protectionCategory AS protectionCategory, r.reputationScore AS reputationScore,
    r.reputationContribution AS reputationContribution, r.decisionReason AS decisionReason,
    r.dismissalStatus AS dismissalStatus, r.protectionMode AS protectionMode, r.mainRuleId AS mainRuleId,
    r.mainRuleLabel AS mainRuleLabel, r.feedback AS feedback
"""

private const val HISTORY_FILTER = """
    WHERE (:query = '' OR m.body LIKE '%' || :query || '%' OR m.sender LIKE '%' || :query || '%')
    AND (:senderKey IS NULL OR m.senderKey = :senderKey)
    AND (:onlyDismissed = 0 OR r.dismissalStatus = 'DISMISSED')
    AND (:allClassifications = 1 OR r.classification IN (:classifications))
    AND r.finalScore BETWEEN :minScore AND :maxScore
    AND (:fromMillis IS NULL OR m.receivedAt >= :fromMillis)
    AND (:toMillis IS NULL OR m.receivedAt <= :toMillis)
    ORDER BY
        CASE WHEN :sort = 0 THEN m.receivedAt END DESC,
        CASE WHEN :sort = 1 THEN m.receivedAt END ASC,
        CASE WHEN :sort = 2 THEN r.finalScore END DESC,
        CASE WHEN :sort = 3 THEN r.finalScore END ASC,
        m.id DESC
"""

@Dao
interface MessageDao {
    @Query("SELECT EXISTS(SELECT 1 FROM message_records WHERE fingerprint = :fingerprint)")
    suspend fun exists(fingerprint: String): Boolean

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMessage(entity: MessageRecordEntity): Long

    @Insert
    suspend fun insertResult(entity: DetectionResultEntity): Long

    @Insert
    suspend fun insertMatchedRules(entities: List<MatchedRuleEntity>)

    @Insert
    suspend fun insertFeedback(entity: UserFeedbackEntity)

    @Query("UPDATE detection_results SET dismissalStatus = :status WHERE messageId = :messageId")
    suspend fun updateDismissalStatus(messageId: Long, status: String)

    @Query("UPDATE detection_results SET feedback = :feedback WHERE messageId = :messageId")
    suspend fun updateFeedback(messageId: Long, feedback: String)

    @Query("SELECT $HISTORY_COLUMNS FROM message_records m INNER JOIN detection_results r ON r.messageId = m.id WHERE m.id = :id")
    suspend fun get(id: Long): HistoryRow?

    @Query("SELECT $HISTORY_COLUMNS FROM message_records m INNER JOIN detection_results r ON r.messageId = m.id WHERE m.id = :id")
    fun observe(id: Long): Flow<HistoryRow?>

    @Query("SELECT * FROM matched_rules WHERE resultId = :resultId ORDER BY appliedWeight DESC, id ASC")
    suspend fun matchedRules(resultId: Long): List<MatchedRuleEntity>

    @Query("SELECT * FROM matched_rules WHERE resultId = :resultId ORDER BY appliedWeight DESC, id ASC")
    fun observeMatchedRules(resultId: Long): Flow<List<MatchedRuleEntity>>

    @Query("SELECT $HISTORY_COLUMNS FROM message_records m INNER JOIN detection_results r ON r.messageId = m.id $HISTORY_FILTER")
    fun history(
        query: String,
        senderKey: String?,
        onlyDismissed: Boolean,
        allClassifications: Boolean,
        classifications: List<String>,
        minScore: Int,
        maxScore: Int,
        fromMillis: Long?,
        toMillis: Long?,
        sort: Int,
    ): PagingSource<Int, HistoryRow>

    @Query("SELECT $HISTORY_COLUMNS FROM message_records m INNER JOIN detection_results r ON r.messageId = m.id ORDER BY m.receivedAt DESC, m.id DESC LIMIT :limit")
    fun recent(limit: Int): Flow<List<HistoryRow>>

    @Query("SELECT $HISTORY_COLUMNS FROM message_records m INNER JOIN detection_results r ON r.messageId = m.id WHERE m.receivedAt >= :fromMillis ORDER BY m.receivedAt DESC LIMIT :limit")
    suspend fun snapshot(fromMillis: Long, limit: Int): List<HistoryRow>

    @Query("SELECT m.fingerprint AS fingerprint, r.classification AS classification FROM message_records m INNER JOIN detection_results r ON r.messageId = m.id WHERE m.fingerprint IN (:fingerprints)")
    suspend fun classificationOf(fingerprints: List<String>): List<FingerprintClassificationRow>

    @Query("DELETE FROM message_records WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM message_records")
    suspend fun deleteAll()

    @Query("DELETE FROM message_records WHERE receivedAt < :millis")
    suspend fun deleteOlderThan(millis: Long): Int

    @Query(
        """
        SELECT MAX(m.sender) AS sender, COUNT(*) AS count FROM message_records m
        INNER JOIN detection_results r ON r.messageId = m.id
        WHERE r.classification = 'PROMOTIONAL' AND m.receivedAt >= :fromMillis AND m.senderKey IS NOT NULL
        GROUP BY m.senderKey ORDER BY count DESC LIMIT :limit
        """,
    )
    fun topPromotionalSenders(fromMillis: Long, limit: Int): Flow<List<SenderCountRow>>

    @Query(
        """
        SELECT MAX(m.sender) AS sender, COUNT(*) AS count FROM message_records m
        INNER JOIN detection_results r ON r.messageId = m.id
        WHERE r.classification = 'PROMOTIONAL' AND m.receivedAt >= :fromMillis AND m.senderKey IS NOT NULL
        GROUP BY m.senderKey ORDER BY count DESC LIMIT :limit
        """,
    )
    suspend fun topPromotionalSendersSnapshot(fromMillis: Long, limit: Int): List<SenderCountRow>

    @Query(
        """
        SELECT mr.ruleId AS ruleId, MAX(mr.label) AS label, COUNT(*) AS count FROM matched_rules mr
        INNER JOIN detection_results r ON mr.resultId = r.id
        INNER JOIN message_records m ON m.id = r.messageId
        WHERE mr.appliedWeight > 0 AND mr.kind IN ('RULE', 'CUSTOM_RULE') AND m.receivedAt >= :fromMillis
        GROUP BY mr.ruleId ORDER BY count DESC LIMIT :limit
        """,
    )
    fun topRules(fromMillis: Long, limit: Int): Flow<List<RuleCountRow>>

    @Query(
        """
        SELECT mr.ruleId AS ruleId, MAX(mr.label) AS label, COUNT(*) AS count FROM matched_rules mr
        INNER JOIN detection_results r ON mr.resultId = r.id
        INNER JOIN message_records m ON m.id = r.messageId
        WHERE mr.appliedWeight > 0 AND mr.kind IN ('RULE', 'CUSTOM_RULE') AND m.receivedAt >= :fromMillis
        GROUP BY mr.ruleId ORDER BY count DESC LIMIT :limit
        """,
    )
    suspend fun topRulesSnapshot(fromMillis: Long, limit: Int): List<RuleCountRow>

    /** Inserts a message with its result and matched rules. Returns null if the fingerprint already exists. */
    @Transaction
    suspend fun insertDetection(
        message: MessageRecordEntity,
        result: (messageId: Long) -> DetectionResultEntity,
        rules: (resultId: Long) -> List<MatchedRuleEntity>,
    ): Long? {
        val messageId = insertMessage(message)
        if (messageId <= 0) return null
        val resultId = insertResult(result(messageId))
        val matched = rules(resultId)
        if (matched.isNotEmpty()) insertMatchedRules(matched)
        return messageId
    }
}
