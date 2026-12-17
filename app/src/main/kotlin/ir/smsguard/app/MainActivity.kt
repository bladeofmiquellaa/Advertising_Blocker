package ir.smsguard.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import ir.smsguard.app.navigation.SmsGuardApp
import ir.smsguard.core.designsystem.theme.SmsGuardTheme
import ir.smsguard.domain.models.AppSettings
import ir.smsguard.domain.models.ThemeMode
import ir.smsguard.domain.repositories.SettingsRepository
import kotlinx.coroutines.flow.map
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val settingsFlow = settingsRepository.settings.map<AppSettings, AppSettings?> { it }
        setContent {
            val settings by settingsFlow.collectAsStateWithLifecycle(initialValue = null)
            val s = settings
            val dark = when (s?.themeMode ?: ThemeMode.SYSTEM) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            SmsGuardTheme(darkTheme = dark, textScale = s?.textScale?.factor ?: 1f) {
                if (s != null) SmsGuardApp(startWithOnboarding = !s.onboardingCompleted, versionName = BuildConfig.VERSION_NAME)
            }
        }
    }
}
