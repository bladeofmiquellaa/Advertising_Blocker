package ir.smsguard.features.rules

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import ir.smsguard.core.common.IoDispatcher
import ir.smsguard.core.localization.R
import ir.smsguard.detection.model.RuleGroup
import ir.smsguard.detection.normalization.PersianNormalizer
import ir.smsguard.detection.rules.BuiltInOverrideDto
import ir.smsguard.detection.rules.CustomRule
import ir.smsguard.detection.rules.CustomRuleCompiler
import ir.smsguard.detection.rules.RegexSafety
import ir.smsguard.detection.rules.RuleExport
import ir.smsguard.detection.rules.RuleTransfer
import ir.smsguard.domain.models.AppSettings
import ir.smsguard.domain.models.RuleConfiguration
import ir.smsguard.domain.repositories.RuleRepository
import ir.smsguard.domain.repositories.SettingsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject

/** A message for the snackbar: resource id plus already formatted arguments. */
data class UiMessage(val res: Int, val args: List<String> = emptyList())

@HiltViewModel
class RulesViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val repository: RuleRepository,
    settingsRepository: SettingsRepository,
    @IoDispatcher private val io: CoroutineDispatcher,
) : ViewModel() {
    val configuration: StateFlow<RuleConfiguration?> = repository.configuration
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val settings: StateFlow<AppSettings> = settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val _messages = Channel<UiMessage>(Channel.BUFFERED)
    val messages: Flow<UiMessage> = _messages.receiveAsFlow()

    private val normalizer = PersianNormalizer()

    fun setEnabled(id: String, enabled: Boolean) = viewModelScope.launch { repository.setBuiltInEnabled(id, enabled) }
    fun setWeight(id: String, weight: Int) = viewModelScope.launch { repository.setBuiltInWeight(id, weight) }
    fun setGroupMax(group: RuleGroup, max: Int) = viewModelScope.launch { repository.setGroupMax(group, max) }
    fun deleteCustom(id: String) = viewModelScope.launch { repository.deleteCustom(id) }
    fun restoreDefaults() = viewModelScope.launch {
        repository.restoreDefaults()
        _messages.send(UiMessage(R.string.done))
    }

    /** Validates a custom rule; returns an error string resource or null when valid. */
    fun validate(rule: CustomRule): Int? {
        if (rule.name.isBlank()) return R.string.rules_error_name
        return when (val r = CustomRuleCompiler.compile(rule)) {
            is CustomRuleCompiler.Result.Ok -> null
            is CustomRuleCompiler.Result.Error -> errorRes(r.reason)
        }
    }

    fun test(rule: CustomRule, text: String): Boolean? {
        val matcher = (CustomRuleCompiler.compile(rule) as? CustomRuleCompiler.Result.Ok)?.matcher ?: return null
        return try {
            matcher.find(normalizer.normalize(text)).isNotEmpty()
        } catch (e: ir.smsguard.detection.rules.RegexBudgetExceededException) {
            false
        }
    }

    fun save(rule: CustomRule) = viewModelScope.launch {
        repository.upsertCustom(if (rule.id.isBlank()) rule.copy(id = UUID.randomUUID().toString()) else rule)
        _messages.send(UiMessage(R.string.saved))
    }

    fun export(uri: Uri) = viewModelScope.launch {
        val config = configuration.value ?: repository.configuration.first()
        val data = RuleExport(
            builtInOverrides = config.builtIn.filter { it.modified }.map { BuiltInOverrideDto(it.id, it.enabled, it.weight) },
            customRules = config.custom,
        )
        val ok = withContext(io) {
            runCatching {
                context.contentResolver.openOutputStream(uri, "wt")?.use { it.write(RuleTransfer.export(data).toByteArray()) } != null
            }.getOrDefault(false)
        }
        _messages.send(UiMessage(if (ok) R.string.rules_export_success else R.string.error_generic))
    }

    fun import(uri: Uri) = viewModelScope.launch {
        val text = withContext(io) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    val bytes = input.readNBytesCompat(RuleTransfer.MAX_FILE_CHARS * 4 + 1)
                    String(bytes)
                }
            }.getOrNull()
        }
        if (text == null) {
            _messages.send(UiMessage(R.string.rules_import_failed))
            return@launch
        }
        when (val r = RuleTransfer.import(text)) {
            is RuleTransfer.ImportResult.Failure -> _messages.send(UiMessage(R.string.rules_import_failed))
            is RuleTransfer.ImportResult.Success -> {
                repository.replaceFromImport(
                    r.data.builtInOverrides.associate { it.id to (it.enabled to it.weight) },
                    r.data.customRules,
                )
                val count = r.data.builtInOverrides.size + r.data.customRules.size
                _messages.send(UiMessage(R.string.rules_import_success, listOf(count.toString(), r.rejectedRules.toString())))
            }
        }
    }

    private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8 * 1024)
        var total = 0
        while (total < limit) {
            val n = read(buf, 0, minOf(buf.size, limit - total))
            if (n < 0) break
            out.write(buf, 0, n)
            total += n
        }
        return out.toByteArray()
    }

    companion object {
        fun errorRes(reason: RegexSafety.InvalidReason): Int = when (reason) {
            RegexSafety.InvalidReason.EMPTY -> R.string.rules_error_empty
            RegexSafety.InvalidReason.TOO_LONG -> R.string.rules_error_too_long
            RegexSafety.InvalidReason.SYNTAX_ERROR -> R.string.rules_error_syntax
            RegexSafety.InvalidReason.BACK_REFERENCE -> R.string.rules_error_backref
            RegexSafety.InvalidReason.NESTED_QUANTIFIER -> R.string.rules_error_nested
            RegexSafety.InvalidReason.TOO_SLOW -> R.string.rules_error_slow
            RegexSafety.InvalidReason.MATCHES_EMPTY -> R.string.rules_error_matches_empty
        }
    }
}
