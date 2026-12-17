package ir.smsguard.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import ir.smsguard.core.database.entity.DetectionRuleEntity
import ir.smsguard.core.database.entity.RuleGroupEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RuleDao {
    @Query("SELECT * FROM detection_rules ORDER BY builtIn DESC, createdAt ASC")
    fun rules(): Flow<List<DetectionRuleEntity>>

    @Query("SELECT * FROM rule_groups")
    fun groups(): Flow<List<RuleGroupEntity>>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRulesIfAbsent(rules: List<DetectionRuleEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertGroupsIfAbsent(groups: List<RuleGroupEntity>)

    @Upsert
    suspend fun upsertRule(rule: DetectionRuleEntity)

    @Upsert
    suspend fun upsertGroup(group: RuleGroupEntity)

    @Query("UPDATE detection_rules SET enabled = :enabled, updatedAt = :now WHERE id = :id")
    suspend fun setEnabled(id: String, enabled: Boolean, now: Long)

    @Query("UPDATE detection_rules SET weight = :weight, updatedAt = :now WHERE id = :id")
    suspend fun setWeight(id: String, weight: Int, now: Long)

    @Query("DELETE FROM detection_rules WHERE id = :id AND builtIn = 0")
    suspend fun deleteCustom(id: String)

    @Query("DELETE FROM detection_rules WHERE builtIn = 0")
    suspend fun deleteAllCustom()

    @Query("DELETE FROM detection_rules WHERE builtIn = 1")
    suspend fun deleteAllBuiltIn()

    @Query("DELETE FROM rule_groups")
    suspend fun deleteAllGroups()

    @Transaction
    suspend fun resetBuiltIn(rules: List<DetectionRuleEntity>, groups: List<RuleGroupEntity>) {
        deleteAllBuiltIn()
        deleteAllGroups()
        insertRulesIfAbsent(rules)
        insertGroupsIfAbsent(groups)
    }
}
