package ir.smsguard.detection.rules

import ir.smsguard.detection.model.RuleGroup
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Portable JSON format used to import and export detection rules. */
@Serializable
data class RuleExport(
    @SerialName("format") val format: String = FORMAT,
    @SerialName("version") val version: Int = VERSION,
    @SerialName("builtInOverrides") val builtInOverrides: List<BuiltInOverrideDto> = emptyList(),
    @SerialName("customRules") val customRules: List<CustomRule> = emptyList(),
) {
    companion object {
        const val FORMAT = "sms-guard-rules"
        const val VERSION = 1
    }
}

@Serializable
data class BuiltInOverrideDto(val id: String, val enabled: Boolean, val weight: Int)

object RuleTransfer {
    const val MAX_IMPORTED_RULES = 500
    const val MAX_FILE_CHARS = 512 * 1024

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun export(data: RuleExport): String = json.encodeToString(RuleExport.serializer(), data)

    sealed interface ImportResult {
        data class Success(val data: RuleExport, val rejectedRules: Int) : ImportResult
        data class Failure(val error: ImportError) : ImportResult
    }

    enum class ImportError { TOO_LARGE, MALFORMED, UNSUPPORTED_FORMAT, TOO_MANY_RULES }

    /** Parses and validates an imported file. Invalid individual rules are dropped and counted. */
    fun import(text: String): ImportResult {
        if (text.length > MAX_FILE_CHARS) return ImportResult.Failure(ImportError.TOO_LARGE)
        val parsed = try {
            json.decodeFromString(RuleExport.serializer(), text)
        } catch (e: Exception) {
            return ImportResult.Failure(ImportError.MALFORMED)
        }
        if (parsed.format != RuleExport.FORMAT || parsed.version > RuleExport.VERSION) {
            return ImportResult.Failure(ImportError.UNSUPPORTED_FORMAT)
        }
        if (parsed.customRules.size + parsed.builtInOverrides.size > MAX_IMPORTED_RULES) {
            return ImportResult.Failure(ImportError.TOO_MANY_RULES)
        }
        var rejected = 0
        val validCustom = parsed.customRules.filter { rule ->
            val ok = rule.name.isNotBlank() && rule.name.length <= CustomRule.MAX_NAME_LENGTH &&
                rule.weight in CustomRule.MIN_WEIGHT..CustomRule.MAX_WEIGHT &&
                rule.group != RuleGroup.SENDER_REPUTATION &&
                CustomRuleCompiler.compile(rule) is CustomRuleCompiler.Result.Ok
            if (!ok) rejected++
            ok
        }
        val validOverrides = parsed.builtInOverrides.filter { o ->
            val ok = BuiltInRules.byId.containsKey(o.id) && o.weight in 0..100
            if (!ok) rejected++
            ok
        }
        return ImportResult.Success(parsed.copy(customRules = validCustom, builtInOverrides = validOverrides), rejected)
    }
}
