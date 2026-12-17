package ir.smsguard.data.repositories

import androidx.room.withTransaction
import ir.smsguard.core.common.TimeProvider
import ir.smsguard.core.database.SmsGuardDatabase
import ir.smsguard.core.database.entity.DetectionRuleEntity
import ir.smsguard.core.database.entity.RuleGroupEntity
import ir.smsguard.data.mappers.toEnumOr
import ir.smsguard.data.mappers.toEnumOrNull
import ir.smsguard.detection.model.RuleGroup
import ir.smsguard.detection.rules.BuiltInRules
import ir.smsguard.detection.rules.CustomRule
import ir.smsguard.detection.rules.CustomRuleType
import ir.smsguard.domain.models.BuiltInRuleState
import ir.smsguard.domain.models.RuleConfiguration
import ir.smsguard.domain.models.RuleGroupState
import ir.smsguard.domain.repositories.RuleRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onStart
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/** Built-in rules are stored as configurable rows (enabled/weight); custom rules carry their pattern. */
@Singleton
class RuleRepositoryImpl @Inject constructor(
    private val db: SmsGuardDatabase,
    private val time: TimeProvider,
) : RuleRepository {
    private val dao = db.ruleDao()
    private val seeded = AtomicBoolean(false)

    override val configuration: Flow<RuleConfiguration> =
        combine(dao.rules(), dao.groups()) { rules, groups ->
            val byId = rules.associateBy { it.id }
            val builtIn = BuiltInRules.all.map { def ->
                val row = byId[def.id]
                BuiltInRuleState(
                    id = def.id,
                    group = def.group,
                    defaultWeight = def.defaultWeight,
                    weight = row?.weight ?: def.defaultWeight,
                    enabled = row?.enabled ?: true,
                )
            }
            val custom = rules.filter { !it.builtIn }.mapNotNull { row ->
                val type = row.type.toEnumOrNull<CustomRuleType>() ?: return@mapNotNull null
                CustomRule(
                    id = row.id,
                    name = row.name,
                    type = type,
                    pattern = row.pattern.orEmpty(),
                    weight = row.weight,
                    group = row.ruleGroup.toEnumOr(RuleGroup.CUSTOM),
                    enabled = row.enabled,
                )
            }
            val groupCaps = groups.associate { it.name to it.maxContribution }
            RuleConfiguration(
                builtIn = builtIn,
                custom = custom,
                groups = RuleGroup.entries.map { RuleGroupState(it, groupCaps[it.name] ?: it.defaultMaxContribution) },
            )
        }.onStart { ensureSeeded() }.distinctUntilChanged()

    private fun defaultRows(now: Long) = BuiltInRules.all.map {
        DetectionRuleEntity(it.id, true, it.id, null, null, it.defaultWeight, it.group.name, true, now, now)
    }

    private fun defaultGroups() = RuleGroup.entries.map { RuleGroupEntity(it.name, it.defaultMaxContribution) }

    override suspend fun ensureSeeded() {
        if (seeded.get()) return
        val now = time.nowMillis()
        dao.insertRulesIfAbsent(defaultRows(now))
        dao.insertGroupsIfAbsent(defaultGroups())
        seeded.set(true)
    }

    override suspend fun setBuiltInEnabled(id: String, enabled: Boolean) {
        ensureSeeded()
        dao.setEnabled(id, enabled, time.nowMillis())
    }

    override suspend fun setBuiltInWeight(id: String, weight: Int) {
        ensureSeeded()
        dao.setWeight(id, weight.coerceIn(0, 100), time.nowMillis())
    }

    override suspend fun setGroupMax(group: RuleGroup, max: Int) = dao.upsertGroup(RuleGroupEntity(group.name, max.coerceIn(0, 100)))

    override suspend fun upsertCustom(rule: CustomRule) {
        val now = time.nowMillis()
        dao.upsertRule(
            DetectionRuleEntity(
                id = rule.id,
                builtIn = false,
                name = rule.name.take(CustomRule.MAX_NAME_LENGTH),
                type = rule.type.name,
                pattern = rule.pattern,
                weight = rule.weight.coerceIn(CustomRule.MIN_WEIGHT, CustomRule.MAX_WEIGHT),
                ruleGroup = (if (rule.group == RuleGroup.SENDER_REPUTATION) RuleGroup.CUSTOM else rule.group).name,
                enabled = rule.enabled,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    override suspend fun deleteCustom(id: String) = dao.deleteCustom(id)

    override suspend fun restoreDefaults() = dao.resetBuiltIn(defaultRows(time.nowMillis()), defaultGroups())

    override suspend fun replaceFromImport(overrides: Map<String, Pair<Boolean, Int>>, custom: List<CustomRule>) = db.withTransaction {
        ensureSeeded()
        val now = time.nowMillis()
        overrides.forEach { (id, v) ->
            if (BuiltInRules.byId.containsKey(id)) {
                dao.setEnabled(id, v.first, now)
                dao.setWeight(id, v.second.coerceIn(0, 100), now)
            }
        }
        custom.forEach { upsertCustom(it) }
    }
}
