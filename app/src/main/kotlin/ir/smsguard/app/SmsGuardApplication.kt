package ir.smsguard.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import ir.smsguard.core.common.ApplicationScope
import ir.smsguard.domain.repositories.RuleRepository
import ir.smsguard.domain.usecases.ApplyRetentionPolicyUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class SmsGuardApplication : Application() {
    @Inject lateinit var rules: RuleRepository
    @Inject lateinit var retention: ApplyRetentionPolicyUseCase
    @Inject @ApplicationScope lateinit var scope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        // One-off housekeeping on start; no periodic background workers are scheduled.
        scope.launch {
            runCatching { rules.ensureSeeded() }
            runCatching { retention() }
        }
    }
}
