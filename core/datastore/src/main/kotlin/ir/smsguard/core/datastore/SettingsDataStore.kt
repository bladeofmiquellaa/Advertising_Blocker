package ir.smsguard.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import ir.smsguard.detection.model.Sensitivity
import ir.smsguard.domain.models.AppSettings
import ir.smsguard.domain.models.ProtectionMode
import ir.smsguard.domain.models.RetentionPeriod
import ir.smsguard.domain.models.TextScale
import ir.smsguard.domain.models.ThemeMode
import ir.smsguard.domain.repositories.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Preferences DataStore backed settings. Values survive restarts; unknown/corrupt values fall back to defaults. */
@Singleton
class SettingsDataStore @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {

    private object Keys {
        val onboarding = booleanPreferencesKey("onboarding_completed")
        val mode = stringPreferencesKey("protection_mode")
        val sensitivity = stringPreferencesKey("sensitivity")
        val essential = booleanPreferencesKey("essential_protection")
        val packages = stringSetPreferencesKey("monitored_packages")
        val optOut = booleanPreferencesKey("detect_opt_out")
        val discount = booleanPreferencesKey("detect_discount")
        val links = booleanPreferencesKey("detect_links")
        val reputation = booleanPreferencesKey("sender_reputation")
        val learn = booleanPreferencesKey("learn_feedback")
        val theme = stringPreferencesKey("theme_mode")
        val textScale = stringPreferencesKey("text_scale")
        val retention = stringPreferencesKey("retention")
        val storeContent = booleanPreferencesKey("store_content")
        val storeSensitive = booleanPreferencesKey("store_sensitive")
        val lastRetention = longPreferencesKey("last_retention_run")
    }

    override val settings: Flow<AppSettings> = dataStore.data
        .catch { e -> if (e is IOException) emit(emptyPreferences()) else throw e }
        .map(::toSettings)
        .distinctUntilChanged()

    override suspend fun current(): AppSettings = settings.first()

    private fun toSettings(p: Preferences): AppSettings {
        val d = AppSettings()
        return AppSettings(
            onboardingCompleted = p[Keys.onboarding] ?: d.onboardingCompleted,
            protectionMode = enumOr(p[Keys.mode], d.protectionMode),
            sensitivity = enumOr(p[Keys.sensitivity], d.sensitivity),
            essentialProtection = p[Keys.essential] ?: d.essentialProtection,
            monitoredPackages = p[Keys.packages] ?: d.monitoredPackages,
            optOutDetection = p[Keys.optOut] ?: d.optOutDetection,
            discountDetection = p[Keys.discount] ?: d.discountDetection,
            linkDetection = p[Keys.links] ?: d.linkDetection,
            senderReputation = p[Keys.reputation] ?: d.senderReputation,
            learnFromFeedback = p[Keys.learn] ?: d.learnFromFeedback,
            themeMode = enumOr(p[Keys.theme], d.themeMode),
            textScale = enumOr(p[Keys.textScale], d.textScale),
            retention = enumOr(p[Keys.retention], d.retention),
            storeMessageContent = p[Keys.storeContent] ?: d.storeMessageContent,
            storeSensitiveContent = p[Keys.storeSensitive] ?: d.storeSensitiveContent,
            lastRetentionRunEpochDay = p[Keys.lastRetention] ?: d.lastRetentionRunEpochDay,
        )
    }

    private inline fun <reified T : Enum<T>> enumOr(value: String?, default: T): T =
        value?.let { v -> enumValues<T>().firstOrNull { it.name == v } } ?: default

    private suspend fun edit(block: (MutablePreferences) -> Unit) {
        dataStore.edit { block(it) }
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) = edit { it[Keys.onboarding] = completed }
    override suspend fun setProtectionMode(mode: ProtectionMode) = edit { it[Keys.mode] = mode.name }
    override suspend fun setSensitivity(sensitivity: Sensitivity) = edit { it[Keys.sensitivity] = sensitivity.name }
    override suspend fun setEssentialProtection(enabled: Boolean) = edit { it[Keys.essential] = enabled }
    override suspend fun setMonitoredPackages(packages: Set<String>) = edit { it[Keys.packages] = packages }
    override suspend fun setOptOutDetection(enabled: Boolean) = edit { it[Keys.optOut] = enabled }
    override suspend fun setDiscountDetection(enabled: Boolean) = edit { it[Keys.discount] = enabled }
    override suspend fun setLinkDetection(enabled: Boolean) = edit { it[Keys.links] = enabled }
    override suspend fun setSenderReputation(enabled: Boolean) = edit { it[Keys.reputation] = enabled }
    override suspend fun setLearnFromFeedback(enabled: Boolean) = edit { it[Keys.learn] = enabled }
    override suspend fun setThemeMode(mode: ThemeMode) = edit { it[Keys.theme] = mode.name }
    override suspend fun setTextScale(scale: TextScale) = edit { it[Keys.textScale] = scale.name }
    override suspend fun setRetention(retention: RetentionPeriod) = edit { it[Keys.retention] = retention.name }
    override suspend fun setStoreMessageContent(enabled: Boolean) = edit { it[Keys.storeContent] = enabled }
    override suspend fun setStoreSensitiveContent(enabled: Boolean) = edit { it[Keys.storeSensitive] = enabled }
    override suspend fun setLastRetentionRun(epochDay: Long) = edit { it[Keys.lastRetention] = epochDay }

    override suspend fun reset() = edit { prefs ->
        val onboarding = prefs[Keys.onboarding]
        prefs.clear()
        if (onboarding != null) prefs[Keys.onboarding] = onboarding
    }
}
